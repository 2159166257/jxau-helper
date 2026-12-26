package com.qingmiao.jxau.data

import android.content.Context
import com.qingmiao.jxau.BuildConfig

class CampusRepository(context: Context) {
    private val api = JxauApi()
    private val store = LocalStore(context)
    private val secure = SecureStore(context)
    private val backups = BackupStore(context)
    private var credential: Credential? = secure.getSecret()?.let { Credential.fromJson(it) }
    private var sessionPassword: String? = null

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

    /** 仅在本机复用已加密保存的教务会话，供空教室只读查询使用。 */
    fun classroomSession(): Pair<String, String>? = credential?.let { it.cookieName to it.cookie }

    fun enterDemo(): PersistedState {
        val demo = SampleData.build()
        store.save(demo)
        return demo
    }

    suspend fun loginAndSync(studentId: String, password: String, rememberPassword: Boolean, previous: PersistedState): SyncOutcome {
        val id = studentId.trim()
        if (id.isBlank() || password.isBlank()) throw JxauApiException("请输入学号和密码")
        val login = api.login(id, password)
        val newCredential = Credential(
            username = id,
            cookie = login.cookie,
            cookieName = login.cookieName,
            password = if (rememberPassword) password else "",
        )
        credential = newCredential
        sessionPassword = password
        val saved = secure.putSecret(newCredential.toJson().toString())
        return fetchAll(
            login, previous, id,
            extraWarnings = if (saved) emptyList() else listOf("登录凭据未能写入系统安全存储，本次会话关闭后可能需要重新登录"),
        )
    }

    suspend fun refresh(current: PersistedState): SyncOutcome {
        val cred = credential ?: throw JxauApiException("请先登录教务账号")
        return try {
            fetchAll(LoginResult(cred.cookie, cred.cookieName), current, cred.username)
        } catch (e: JxauApiException) {
            val password = sessionPassword ?: credential?.password.orEmpty()
            if (e.sessionExpired && password.isNotBlank()) {
                val login = api.login(cred.username, password)
                val renewed = cred.copy(cookie = login.cookie, cookieName = login.cookieName)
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
        val system = api.getSystemInfo()
        val warnings = extraWarnings.toMutableList()

        // 课表是核心数据：失败时直接反馈，不覆盖旧课表。
        // 已登录状态下重新同步时保留用户手动添加的课程；演示数据不混入真实课表。
        val remoteCourses = api.getTimetable(login.cookieName, login.cookie, system.currentXq)
        val courses = mergeSyncedCourses(previous, remoteCourses)

        val profile = try {
            api.getUserInfo(login.cookieName, login.cookie, username)
        } catch (e: JxauApiException) {
            if (e.sessionExpired) throw e
            warnings += "个人信息未取到，已使用学号显示"
            StudentProfile(studentId = username, name = previous.profile.name.takeIf { !previous.isDemo }.orEmpty())
        }

        val grades = try {
            api.getGrades(login.cookieName, login.cookie)
        } catch (e: JxauApiException) {
            if (e.sessionExpired) throw e
            warnings += "成绩暂未取到：${e.message}"
            if (!previous.isDemo) previous.grades else emptyList()
        }

        val exams = try {
            api.getExams(login.cookieName, login.cookie, system.currentXq)
        } catch (e: JxauApiException) {
            if (e.sessionExpired) throw e
            warnings += "考试安排暂未取到：${e.message}"
            if (!previous.isDemo) previous.exams else emptyList()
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
            profile = profile,
            semester = semester,
            courses = courses,
            grades = grades,
            exams = exams,
            ledgerEntries = if (!previous.isDemo) previous.ledgerEntries else emptyList(),
            todos = if (!previous.isDemo) previous.todos else emptyList(),
            friends = if (!previous.isDemo) previous.friends else emptyList(),
            parcels = if (!previous.isDemo) previous.parcels else emptyList(),
            electricityReadings = if (!previous.isDemo) previous.electricityReadings else emptyList(),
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
        return SyncOutcome(state, warnings)
    }

    fun clearAll() {
        credential = null
        sessionPassword = null
        secure.clear()
        store.clear()
        backups.clear()
    }
}

data class SyncOutcome(val state: PersistedState, val warnings: List<String>)
