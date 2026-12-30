package com.qingmiao.jxau.data

import android.content.Context
import com.qingmiao.jxau.BuildConfig

class CampusRepository(private val appContext: Context) {
    private val api = JxauApi()
    private val store = LocalStore(appContext)
    private val secure = SecureStore(appContext)
    private val backups = BackupStore(appContext)
    private var credential: Credential? = secure.getSecret()?.let { Credential.fromJson(it) }
    private var sessionPassword: String? = null

    private fun persistCredential(cred: Credential): Boolean {
        val stamped = cred.withMetadata()
        credential = stamped
        return runCatching { secure.putSecret(stamped.toJson().toString()) }.getOrDefault(false)
    }

    /** 解析并缓存教务会话 UUID 与合并后的 Cookie（兼容旧版未存 uuid 的凭据）。 */
    private suspend fun ensureUuid(cred: Credential): Credential {
        if (cred.uuid.isNotBlank()) return cred
        val (u, mergedCookie) = api.ensureSession(cred.cookie, cred.uuid)
        return persistCredential(cred.copy(uuid = u, cookie = mergedCookie)).let { credential!! }
    }

    fun load(): PersistedState? = store.load()?.let { loaded ->
        if (loaded.isIntegrityValid()) loaded else recoverCacheFromBackups(loaded)
    }

    /** 缓存损坏时按时间倒序扫描本地快照备份，优先恢复摘要一致的完整版本。 */
    private fun recoverCacheFromBackups(fallback: PersistedState): PersistedState {
        val recovered = backups.list().sortedByDescending { it.createdAt }.firstNotNullOfOrNull { snap ->
            runCatching { backups.read(snap) }.getOrNull()?.takeIf { it.isIntegrityValid() }
        }
        val merged = (recovered ?: fallback).copy(
            warnings = (listOf("离线缓存完整性校验失败，已自动恢复最近可用快照") +
                (recovered ?: fallback).warnings).distinct().take(12),
        ).withIntegrity()
        store.save(merged)
        return merged
    }

    fun save(state: PersistedState) {
        val stamped = state.withIntegrity()
        store.save(stamped)
        runCatching { backups.create(stamped, "daily", BuildConfig.VERSION_NAME) }
    }

    fun listBackups(): List<BackupSnapshot> = backups.list()

    fun createBackup(state: PersistedState, trigger: String): BackupSnapshot? =
        runCatching { backups.create(state, trigger, BuildConfig.VERSION_NAME, allowDailyDuplicate = trigger == "manual") }.getOrNull()

    fun readBackup(snapshot: BackupSnapshot): PersistedState? = backups.read(snapshot)

    fun deleteBackup(snapshot: BackupSnapshot) = backups.delete(snapshot)

    fun hasSavedCredential(): Boolean = credential != null

    fun savedUsername(): String = credential?.username.orEmpty()

    /**
     * 获取可用于教室/课表只读接口的有效 (会话UUID, Cookie头)。
     * 先复用本地凭证并探测会话存活；若已过期且本机存有教务密码（或内存中本次登录密码），自动重登并落盘。
     */
    suspend fun classroomSession(): Pair<String, String>? {
        val cred = activeCredential() ?: return null
        val ready = runCatching { ensureUuid(cred) }.getOrDefault(cred)
        if (ready.uuid.isNotBlank() && api.isSessionAlive(ready.uuid, ready.cookie)) {
            return ready.uuid to ready.cookie
        }
        val pwd = sessionPassword?.takeIf { it.isNotBlank() } ?: cred.password.takeIf { it.isNotBlank() }
        if (pwd != null) {
            val refreshed = runCatching {
                val login = api.login(cred.username, pwd)
                val finalLogin = if (login.uuid.isNotBlank()) login else {
                    val (u, merged) = api.ensureSession(login.cookie)
                    login.copy(uuid = u, cookie = merged)
                }
                sessionPassword = pwd
                persistCredential(ready.copy(cookie = finalLogin.cookie, cookieName = finalLogin.cookieName, uuid = finalLogin.uuid))
                finalLogin
            }.getOrNull()
            if (refreshed != null && refreshed.uuid.isNotBlank() && refreshed.cookie.isNotBlank()) {
                return refreshed.uuid to refreshed.cookie
            }
        }
        // 若无密码或重登失败但手里有现成 uuid，最后兜底返回让上层接口自行判断（兼容部分宽松接口）
        return if (ready.uuid.isNotBlank() && ready.cookie.isNotBlank()) ready.uuid to ready.cookie else null
    }

    suspend fun classroomTerms(): List<TermOption> {
        val cred = credential ?: return emptyList()
        val ready = ensureUuid(cred)
        return api.getTerms(ready.uuid, ready.cookie)
    }

    fun enterDemo(): PersistedState {
        val demo = SampleData.build()
        store.save(demo)
        return demo
    }

    suspend fun loginAndSync(studentId: String, password: String, rememberPassword: Boolean, previous: PersistedState): SyncOutcome {
        val id = studentId.trim()
        if (id.isBlank() || password.isBlank()) throw JxauApiException("请输入学号和密码")
        val login = api.login(id, password)
        val resolvedLogin = if (login.uuid.isNotBlank()) login else {
            val (u, merged) = api.ensureSession(login.cookie)
            login.copy(uuid = u, cookie = merged)
        }
        val newCredential = Credential(
            username = id,
            cookie = resolvedLogin.cookie,
            cookieName = resolvedLogin.cookieName,
            password = if (rememberPassword) password else "",
            uuid = resolvedLogin.uuid,
        )
        sessionPassword = password
        val saved = persistCredential(newCredential)
        val extraWarnings = if (saved) emptyList() else listOf("登录凭据未能写入系统安全存储，本次会话关闭后可能需要重新登录")
        return try {
            fetchAll(resolvedLogin, previous, id, extraWarnings = extraWarnings)
        } catch (e: Exception) {
            // v2.28.0：登录本身已成功且凭据已落盘——首次同步遇到超时、接口维护或会话探测异常时，
            // 不再把用户挡回登录页；进入 App 保留本地数据并提示稍后下拉刷新。
            val cleanBase = if (previous.isDemo) {
                PersistedState(
                    profile = StudentProfile(studentId = id),
                    settings = previous.settings.copy(semesterStartDate = ""),
                    favoriteBuildings = previous.favoriteBuildings,
                    favoriteRooms = previous.favoriteRooms,
                )
            } else {
                previous.copy(profile = previous.profile.copy(studentId = id))
            }
            val tip = e.toUserMessage().take(80)
            val fallbackWarnings = (extraWarnings + "登录已成功，但首次同步课表暂未完成：$tip。已保留本地数据，可稍后在首页下拉刷新").distinct().take(6)
            val fallback = cleanBase.copy(isDemo = false, warnings = fallbackWarnings, lastSyncAt = previous.lastSyncAt).withIntegrity()
            store.save(fallback)
            runCatching {
                val label = SyncStatusStore.DEFAULT_LABELS[SyncStatusStore.SOURCE_JW].orEmpty()
                SyncStatusStore(appContext).recordFailure(SyncStatusStore.SOURCE_JW, label, e.toUserMessage())
            }
            SyncOutcome(fallback, fallbackWarnings, upstreamIssue = true)
        }
    }

    /** 内存凭据缺失时从 Keystore 重新加载，保证冷启动后的自动续期与会话复用一致。 */
    private fun activeCredential(): Credential? {
        if (credential == null) credential = secure.getSecret()?.let { Credential.fromJson(it) }
        return credential
    }

    /** 主动续期：超过最大会话年龄时先重登，再交给 fetchAll 探测与失败兜底。 */
    private suspend fun renewSession(cred: Credential): LoginResult {
        val ready = ensureUuid(cred)
        if (!SessionRenewalPolicy.mustReauthenticate(ready)) {
            return LoginResult(ready.cookie, ready.cookieName, ready.uuid)
        }
        val password = sessionPassword ?: ready.password
        if (password.isBlank()) throw JxauApiException("教务登录已过期，请重新登录", sessionExpired = true)
        val login = api.login(ready.username, password)
        val finalLogin = if (login.uuid.isNotBlank()) login else {
            val (u, merged) = api.ensureSession(login.cookie)
            login.copy(uuid = u, cookie = merged)
        }
        persistCredential(ready.copy(cookie = finalLogin.cookie, cookieName = finalLogin.cookieName, uuid = finalLogin.uuid))
        return finalLogin
    }

    suspend fun refresh(current: PersistedState): SyncOutcome {
        val cred = activeCredential() ?: throw JxauApiException("请先登录教务账号")
        return try {
            val ready = renewSession(cred)
            fetchAll(ready, current, cred.username)
        } catch (e: JxauApiException) {
            val password = sessionPassword ?: activeCredential()?.password.orEmpty()
            if (e.sessionExpired && password.isNotBlank()) {
                val login = api.login(cred.username, password)
                val finalLogin = if (login.uuid.isNotBlank()) login else {
                    val (u, merged) = api.ensureSession(login.cookie)
                    login.copy(uuid = u, cookie = merged)
                }
                persistCredential(cred.copy(cookie = finalLogin.cookie, cookieName = finalLogin.cookieName, uuid = finalLogin.uuid))
                fetchAll(finalLogin, current, cred.username)
            } else if (e.sessionExpired) {
                throw JxauApiException("教务登录已过期，请重新登录", sessionExpired = true)
            } else throw e
        }
    }

    /** 冷启动自动续期：仅在已保存会话足够旧或指纹缺失时探测一次；失败不阻塞离线使用。 */
    suspend fun autoRenewIfNeeded(): Boolean {
        val cred = activeCredential() ?: return false
        if (!SessionRenewalPolicy.shouldProbe(cred) && cred.sessionFingerprint == cred.fingerprint()) return false
        return try {
            val ready = ensureUuid(cred)
            val password = sessionPassword ?: ready.password
            if (password.isBlank() && SessionRenewalPolicy.mustReauthenticate(ready)) return false
            api.getSystemInfo(ready.uuid, ready.cookie)
            if (SessionRenewalPolicy.shouldProbe(ready) && password.isNotBlank()) {
                val login = api.login(ready.username, password)
                val finalLogin = if (login.uuid.isNotBlank()) login else {
                    val (u, merged) = api.ensureSession(login.cookie)
                    login.copy(uuid = u, cookie = merged)
                }
                persistCredential(ready.copy(cookie = finalLogin.cookie, cookieName = finalLogin.cookieName, uuid = finalLogin.uuid))
            } else if (ready.sessionFingerprint != ready.fingerprint()) {
                persistCredential(ready)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    private suspend fun fetchAll(
        login: LoginResult,
        previous: PersistedState,
        username: String,
        extraWarnings: List<String> = emptyList(),
    ): SyncOutcome {
        val status = SyncStatusStore(appContext)
        val jwLabel = SyncStatusStore.DEFAULT_LABELS[SyncStatusStore.SOURCE_JW].orEmpty()
        val readyLogin = if (login.uuid.isNotBlank()) login else {
            val (u, merged) = api.ensureSession(login.cookie, login.uuid)
            login.copy(uuid = u, cookie = merged)
        }
        val effectiveUuid = readyLogin.uuid
        val effectiveCookie = readyLogin.cookie
        val warnings = extraWarnings.toMutableList()
        val system = try {
            api.getSystemInfo(effectiveUuid, effectiveCookie)
        } catch (e: Exception) {
            if (e is JxauApiException && e.sessionExpired) {
                status.recordFailure(SyncStatusStore.SOURCE_JW, jwLabel, e.message.orEmpty())
                throw e
            }
            // v2.28.0：登录已成功且 Cookie 已持久化，学期接口偶发异常不再把整次登录判为失败，回退缓存/推算学期继续同步
            status.recordFailure(SyncStatusStore.SOURCE_JW, jwLabel, e.message.orEmpty(), upstreamChanged = e.message.orEmpty().contains("返回了网页"))
            val now = java.time.LocalDate.now()
            val fallbackXq = if (now.monthValue >= 8) "${now.year}1" else "${now.year - 1}2"
            val prevSem = previous.semester
            val fallbackXqFinal = prevSem.currentXq.takeIf { it.length == 5 } ?: fallbackXq
            warnings += "学期信息暂未取到，已按${prevSem.termName.ifBlank { "推算学期" }}继续同步（稍后可在首页下拉刷新）：${e.message}"
            SemesterInfo(
                academicYear = prevSem.academicYear.ifBlank { DateUtils.semesterLabel(fallbackXqFinal).substringBefore("学") },
                termName = prevSem.termName.ifBlank { DateUtils.semesterLabel(fallbackXqFinal) },
                currentWeek = prevSem.currentWeek.coerceAtLeast(1),
                totalWeeks = prevSem.totalWeeks.coerceAtLeast(20),
                currentXq = fallbackXqFinal,
                planXq = prevSem.planXq.ifBlank { fallbackXqFinal },
            )
        }
        var upstreamIssue = false

        // 课表是核心数据：上游结构变更或接口异常时回退上次缓存并告警，绝不清空已有课表。
        val courseMerge = try {
            val remoteCourses = api.getTimetable(effectiveUuid, effectiveCookie, system.currentXq)
            mergeCoursesSafely(previous, remoteCourses)
        } catch (e: JxauUpstreamException) {
            upstreamIssue = true
            status.recordFailure(SyncStatusStore.SOURCE_JW, jwLabel, e.message.orEmpty(), upstreamChanged = true)
            CourseMergeOutcome(
                courses = previous.courses,
                warning = "课表上游疑似变更：${e.message}（已回退上次缓存，共 ${previous.courses.size} 条）",
                protectedByFallback = true,
            )
        } catch (e: JxauApiException) {
            if (e.sessionExpired) throw e
            status.recordFailure(SyncStatusStore.SOURCE_JW, jwLabel, e.message.orEmpty())
            CourseMergeOutcome(
                courses = previous.courses,
                warning = "课表暂未取到，已回退上次缓存：${e.message}",
            )
        } catch (e: Exception) {
            status.recordFailure(SyncStatusStore.SOURCE_JW, jwLabel, e.toUserMessage())
            CourseMergeOutcome(
                courses = previous.courses,
                warning = "课表暂未取到，已回退上次缓存：${e.toUserMessage().take(60)}",
            )
        }
        if (courseMerge.warning != null) warnings += courseMerge.warning
        if (courseMerge.protectedByFallback && !upstreamIssue) upstreamIssue = true
        val courses = courseMerge.courses

        val profile = try {
            api.getUserInfo(effectiveUuid, effectiveCookie, username)
        } catch (e: JxauApiException) {
            if (e.sessionExpired) throw e
            warnings += "个人信息未取到，已使用学号显示"
            StudentProfile(studentId = username, name = previous.profile.name.takeIf { !previous.isDemo }.orEmpty())
        } catch (e: Exception) {
            warnings += "个人信息未取到，已使用学号显示（${e.toUserMessage().take(40)}）"
            StudentProfile(studentId = username, name = previous.profile.name.takeIf { !previous.isDemo }.orEmpty())
        }

        val grades = try {
            api.getGrades(effectiveUuid, effectiveCookie)
        } catch (e: JxauUpstreamException) {
            upstreamIssue = true
            warnings += "成绩上游疑似变更：${e.message}（已回退上次缓存）"
            status.recordFailure(SyncStatusStore.SOURCE_JW, jwLabel, e.message.orEmpty(), upstreamChanged = true)
            if (!previous.isDemo) previous.grades else emptyList()
        } catch (e: JxauApiException) {
            if (e.sessionExpired) throw e
            warnings += "成绩暂未取到，已回退上次缓存：${e.message}"
            if (!previous.isDemo) previous.grades else emptyList()
        } catch (e: Exception) {
            warnings += "成绩暂未取到，已回退上次缓存：${e.toUserMessage().take(60)}"
            if (!previous.isDemo) previous.grades else emptyList()
        }

        val exams = try {
            api.getExams(effectiveUuid, effectiveCookie, system.currentXq)
        } catch (e: JxauUpstreamException) {
            upstreamIssue = true
            warnings += "考试安排上游疑似变更：${e.message}（已回退上次缓存）"
            status.recordFailure(SyncStatusStore.SOURCE_JW, jwLabel, e.message.orEmpty(), upstreamChanged = true)
            if (!previous.isDemo) previous.exams else emptyList()
        } catch (e: JxauApiException) {
            if (e.sessionExpired) throw e
            warnings += "考试安排暂未取到，已回退上次缓存：${e.message}"
            if (!previous.isDemo) previous.exams else emptyList()
        } catch (e: Exception) {
            warnings += "考试安排暂未取到，已回退上次缓存：${e.toUserMessage().take(60)}"
            if (!previous.isDemo) previous.exams else emptyList()
        }

        // 增量同步：与旧课表逐节对比，只把变更部分计为增量；若完全一致则沿用本地 ID，避免列表跳动。
        val previousById = previous.courses.associateBy { it.id }
        val incrementalCourses = courses.map { c ->
            previousById[c.id]?.let { prev -> if (prev == c) prev else c } ?: c
        }

        val baseSettings = if (previous.isDemo) {
            AppSettings(
                darkMode = previous.settings.darkMode,
                semesterStartDate = "",
                totalWeeks = maxOf(20, system.totalWeeks),
                periodTimes = previous.settings.periodTimes,
            )
        } else previous.settings

        val startDate = baseSettings.semesterStartDate.ifBlank { DateUtils.startDateForCurrentWeek(system.currentWeek) }
        val totalWeeks = maxOf(baseSettings.totalWeeks, system.totalWeeks, 20).coerceAtMost(30)
        val settings = baseSettings.copy(semesterStartDate = startDate, totalWeeks = totalWeeks)
        val semester = system.copy(totalWeeks = totalWeeks)
        val state = PersistedState(
            // 教务只提供真实学号、姓名、班级等字段；昵称、头像与隐私开关始终沿用本机设置。
            profile = profile.withCustomizationFrom(previous.profile.takeIf { !previous.isDemo }),
            semester = semester,
            courses = incrementalCourses,
            grades = grades,
            exams = exams,
            ledgerEntries = if (!previous.isDemo) previous.ledgerEntries else emptyList(),
            todos = if (!previous.isDemo) previous.todos else emptyList(),
            friends = if (!previous.isDemo) previous.friends else emptyList(),
            parcels = if (!previous.isDemo) previous.parcels else emptyList(),
            electricityReadings = if (!previous.isDemo) previous.electricityReadings else emptyList(),
            electricitySnapshots = if (!previous.isDemo) previous.electricitySnapshots else emptyList(),
            countdowns = if (!previous.isDemo) previous.countdowns else emptyList(),
            lifeSettings = if (!previous.isDemo) previous.lifeSettings else LifeSettings(),
            settings = settings,
            favoriteBuildings = previous.favoriteBuildings,
            favoriteRooms = previous.favoriteRooms,
            isDemo = false,
            lastSyncAt = System.currentTimeMillis(),
            warnings = warnings,
        )
        store.save(state)
        runCatching { backups.create(state, "sync", BuildConfig.VERSION_NAME) }
        if (upstreamIssue) {
            status.recordFailure(SyncStatusStore.SOURCE_JW, jwLabel, warnings.filter { it.contains("上游") }.joinToString("；").ifBlank { "上游接口异常，已回退缓存" }, upstreamChanged = true)
        } else {
            status.recordSuccess(SyncStatusStore.SOURCE_JW, jwLabel)
        }
        return SyncOutcome(state, warnings, upstreamIssue)
    }

    /** 只清除登录凭据与内存会话，保留已同步课表、成绩与本地快照。 */
    fun clearSessionOnly() {
        credential = null
        sessionPassword = null
        secure.clear()
    }

    fun clearAll() {
        credential = null
        sessionPassword = null
        secure.clear()
        store.clear()
        backups.clear()
    }
}

data class SyncOutcome(val state: PersistedState, val warnings: List<String>, val upstreamIssue: Boolean = false)
