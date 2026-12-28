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

    /** 解析并缓存教务会话 UUID 与合并后的 Cookie（兼容旧版未存 uuid 的凭据）。 */
    private suspend fun ensureUuid(cred: Credential): Credential {
        if (cred.uuid.isNotBlank()) return cred
        val (u, mergedCookie) = api.ensureSession(cred.cookie, cred.uuid)
        val updated = cred.copy(uuid = u, cookie = mergedCookie)
        credential = updated
        runCatching { secure.putSecret(updated.toJson().toString()) }
        return updated
    }

    fun load(): PersistedState? = store.load()

    fun save(state: PersistedState) {
        store.save(state)
        runCatching { backups.create(state, "daily", BuildConfig.VERSION_NAME) }
    }

    fun listBackups(): List<BackupSnapshot> = backups.list()

    fun createBackup(state: PersistedState, trigger: String): BackupSnapshot? =
        runCatching { backups.create(state, trigger, BuildConfig.VERSION_NAME, allowDailyDuplicate = trigger == "manual") }.getOrNull()

    fun readBackup(snapshot: BackupSnapshot): PersistedState? = backups.read(snapshot)

    fun deleteBackup(snapshot: BackupSnapshot) = backups.delete(snapshot)

    fun hasSavedCredential(): Boolean = credential != null

    fun savedUsername(): String = credential?.username.orEmpty()

    /** 仅在本机复用已加密保存的教务会话，返回 (会话UUID, Cookie头) 供空教室只读查询使用。 */
    suspend fun classroomSession(): Pair<String, String>? {
        val cred = credential ?: return null
        val ready = ensureUuid(cred)
        return ready.uuid to ready.cookie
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
        credential = newCredential
        sessionPassword = password
        val saved = secure.putSecret(newCredential.toJson().toString())
        return fetchAll(
            resolvedLogin, previous, id,
            extraWarnings = if (saved) emptyList() else listOf("登录凭据未能写入系统安全存储，本次会话关闭后可能需要重新登录"),
        )
    }

    suspend fun refresh(current: PersistedState): SyncOutcome {
        val cred = credential ?: throw JxauApiException("请先登录教务账号")
        return try {
            val ready = ensureUuid(cred)
            fetchAll(LoginResult(ready.cookie, ready.cookieName, ready.uuid), current, cred.username)
        } catch (e: JxauApiException) {
            val password = sessionPassword ?: credential?.password.orEmpty()
            if (e.sessionExpired && password.isNotBlank()) {
                val login = api.login(cred.username, password)
                val renewed = cred.copy(cookie = login.cookie, cookieName = login.cookieName, uuid = login.uuid)
                credential = renewed
                secure.putSecret(renewed.toJson().toString())
                fetchAll(login, current, cred.username)
            } else if (e.sessionExpired) {
                throw JxauApiException("教务登录已过期，请重新登录", sessionExpired = true)
            } else throw e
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
        val system = try {
            api.getSystemInfo(effectiveUuid, effectiveCookie)
        } catch (e: JxauApiException) {
            if (!e.sessionExpired) status.recordFailure(SyncStatusStore.SOURCE_JW, jwLabel, e.message.orEmpty(), upstreamChanged = e.message.orEmpty().contains("返回了网页"))
            throw e
        }
        val warnings = extraWarnings.toMutableList()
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
