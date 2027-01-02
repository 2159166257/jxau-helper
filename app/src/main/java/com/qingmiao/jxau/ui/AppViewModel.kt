package com.qingmiao.jxau.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.qingmiao.jxau.BuildConfig
import com.qingmiao.jxau.data.BackupSnapshot
import com.qingmiao.jxau.data.AppSettings
import com.qingmiao.jxau.data.CrashLogBuffer
import com.qingmiao.jxau.data.CampusRepository
import com.qingmiao.jxau.data.DriftRecord
import com.qingmiao.jxau.data.UpstreamDrift
import com.qingmiao.jxau.data.CampusServiceEntry
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.EncryptedBackup
import com.qingmiao.jxau.data.ElectricitySnapshot
import com.qingmiao.jxau.data.appendElectricitySnapshot
import com.qingmiao.jxau.data.JxauApiException
import com.qingmiao.jxau.data.JxauUpstreamException
import com.qingmiao.jxau.data.LedgerEntry
import com.qingmiao.jxau.data.LedgerType
import com.qingmiao.jxau.data.LifeSettings
import com.qingmiao.jxau.data.FriendTimetable
import com.qingmiao.jxau.data.PeriodTime
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.SecureStore
import com.qingmiao.jxau.data.SharePayload
import com.qingmiao.jxau.data.SyncStatusStore
import com.qingmiao.jxau.data.TodoItem
import com.qingmiao.jxau.data.UpdateManager
import com.qingmiao.jxau.data.UpdateUiState
import com.qingmiao.jxau.data.sha256Hex
import com.qingmiao.jxau.data.UJingApi
import com.qingmiao.jxau.data.UJingProtocol
import com.qingmiao.jxau.data.UJingScanResult
import com.qingmiao.jxau.data.UJingStore
import com.qingmiao.jxau.data.UJingDeviceType
import com.qingmiao.jxau.data.UJingProgram
import com.qingmiao.jxau.data.UJingSecureStore
import com.qingmiao.jxau.data.UJingSession
import com.qingmiao.jxau.data.UJingOrder
import com.qingmiao.jxau.data.ParcelItem
import com.qingmiao.jxau.data.ParcelParser
import com.qingmiao.jxau.data.ElectricityReading
import com.qingmiao.jxau.data.CountdownEvent
import com.qingmiao.jxau.data.countdownDays
import com.qingmiao.jxau.data.WanxiaoMeter
import com.qingmiao.jxau.data.WanxiaoPowerApi
import com.qingmiao.jxau.data.WanxiaoRoom
import com.qingmiao.jxau.data.JxauEnergyApi
import com.qingmiao.jxau.data.EnergyRoom
import com.qingmiao.jxau.data.EnergySummary
import com.qingmiao.jxau.data.CloudLightingApi
import com.qingmiao.jxau.data.CloudLightingParser
import com.qingmiao.jxau.data.LightingBinding
import com.qingmiao.jxau.data.LightingNode
import com.qingmiao.jxau.data.XxtWork
import com.qingmiao.jxau.data.XuexitongApi
import com.qingmiao.jxau.data.XxtSecureStore
import com.qingmiao.jxau.data.ClassroomApi
import com.qingmiao.jxau.data.ClassroomLogic
import com.qingmiao.jxau.data.ClassroomRoom
import com.qingmiao.jxau.data.CalendarSync
import com.qingmiao.jxau.data.ConflictChoice
import com.qingmiao.jxau.data.MergeConflict
import com.qingmiao.jxau.data.PrivacyAuditReport
import com.qingmiao.jxau.data.PrivacyCenter
import com.qingmiao.jxau.data.ThreeWayMerge
import com.qingmiao.jxau.data.LogSanitizer
import com.qingmiao.jxau.data.DEFAULT_NAV_ORDER
import com.qingmiao.jxau.data.DEFAULT_UPDATE_MANIFEST_URL
import com.qingmiao.jxau.data.BackgroundScheduler
import com.qingmiao.jxau.data.NotificationCenter
import com.qingmiao.jxau.data.isUpdateNewer
import com.qingmiao.jxau.data.buildBackupZip
import com.qingmiao.jxau.data.readBackupZip
import com.qingmiao.jxau.data.formatMoney
import com.qingmiao.jxau.data.toUserMessage
import com.qingmiao.jxau.data.ExternalOpen
import com.qingmiao.jxau.data.FeedbackBuilder
import com.qingmiao.jxau.data.FeedbackDraft
import com.qingmiao.jxau.data.FeedbackSender
import com.qingmiao.jxau.data.FeedbackUiState
import com.qingmiao.jxau.data.QQ_MAIL_WEB_URL
import com.qingmiao.jxau.data.WEB3FORMS_HOME_URL
import com.qingmiao.jxau.data.candidateManifestUrls
import com.qingmiao.jxau.data.friendlyErrorText
import com.qingmiao.jxau.data.friendlyUpdateError
import com.qingmiao.jxau.data.isUpdateVersionSkipped
import com.qingmiao.jxau.data.reduceUpdateOnCheckSuccess
import com.qingmiao.jxau.data.shouldAutoCheckUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class UiState(
    val loaded: Boolean = false,
    val persisted: PersistedState = PersistedState(),
    val onboarding: Boolean = true,
    val showLogin: Boolean = false,
    val syncing: Boolean = false,
    val loginLoading: Boolean = false,
    val loginError: String? = null,
    val notice: String? = null,
    val hasSession: Boolean = false,
    val selectedWeek: Int? = null,
    val update: UpdateUiState = UpdateUiState(),
    val feedback: FeedbackUiState = FeedbackUiState(),
    val ujing: UJingUi = UJingUi(),
    val power: PowerUi = PowerUi(),
    val xxt: XxtUi = XxtUi(),
    val classrooms: ClassroomUi = ClassroomUi(),
    val diagnostic: DiagnosticUi = DiagnosticUi(),
    val crashLogs: List<CrashLogBuffer.CrashEntry> = emptyList(),
    val driftRecords: List<DriftRecord> = emptyList(),
    val privacy: PrivacyAuditReport? = null,
    val privacyBusy: Boolean = false,
    val pendingMerge: PendingMergeUi? = null,
)

data class PendingMergeUi(
    val incoming: PersistedState,
    val sourceLabel: String,
    val conflicts: List<MergeConflict>,
    val choices: Map<String, ConflictChoice> = emptyMap(),
    val fromBackupRestore: Boolean = false,
)

data class DiagnosticUi(
    val sources: List<com.qingmiao.jxau.data.SyncSourceStatus> = emptyList(),
    val secureSessions: Map<String, Boolean> = emptyMap(),
)

data class ClassroomUi(
    val loading: Boolean = false,
    val queried: Boolean = false,
    val emptyRooms: List<String> = emptyList(),
    val checked: Int = 0,
    val week: Int = 1,
    val endWeek: Int = 1,
    val weekLabel: String = "",
    val truncated: Boolean = false,
    val availableBuildings: List<String> = emptyList(),
    val selectedBuildings: List<String> = emptyList(),
    val day: Int = 1,
    val start: Int = 1,
    val end: Int = 12,
    val error: String? = null,
    val roomBuildings: Map<String, String> = emptyMap(),
    val progressText: String = "",
    val partial: Boolean = false,
    val term: String = "",
    val lastFetchedAt: Long = 0L,
    val multiDayQueried: Boolean = false,
    val multiDayLabels: List<String> = emptyList(),
    val multiDayShortLabels: List<String> = emptyList(),
    val multiDayRows: List<com.qingmiao.jxau.data.CrossDayRoomRow> = emptyList(),
    val multiDayChecked: Int = 0,
    val multiDayNote: String = "",
    val dateQueryLabel: String = "",
)

data class XxtUi(
    val loggedIn: Boolean = false,
    val loading: Boolean = false,
    val phone: String = "",
    val works: List<XxtWork> = emptyList(),
    val error: String? = null,
)

data class UJingUi(
    val loggedIn: Boolean = false,
    val mobile: String = "",
    val busy: Boolean = false,
    val awaitingCode: Boolean = false,
    val nickname: String = "",
    val college: String = "",
    val subjectId: Int = 0,
    val subjectName: String = "",
    val balanceFen: Int = 0,
    val giftFen: Int = 0,
    val storeId: String = "",
    val storeName: String = "",
    val deviceTypes: List<UJingDeviceType> = emptyList(),
    val selectedTypeId: Int? = null,
    val programs: List<UJingProgram> = emptyList(),
    val history: List<UJingOrder> = emptyList(),
    val runningOrders: List<UJingOrder> = emptyList(),
    val stores: List<UJingStore> = emptyList(),
    val scanResult: UJingScanResult? = null,
    val confirmingCancelId: String? = null,
    val runningText: String = "",
    val message: String? = null,
)

data class PowerUi(
    val account: String = "",
    val querying: Boolean = false,
    val rooms: List<WanxiaoRoom> = emptyList(),
    val meter: WanxiaoMeter? = null,
    val message: String? = null,
    val energyPhone: String = "",
    val energyBusy: Boolean = false,
    val energyRooms: List<EnergyRoom> = emptyList(),
    val energyUserId: Int = 0,
    val energy: EnergySummary? = null,
    val energyMessage: String? = null,
    val energyCostType: Int = 0,
    val lightingBinding: com.qingmiao.jxau.data.LightingBinding = com.qingmiao.jxau.data.LightingBinding(),
    val lightingAreas: List<com.qingmiao.jxau.data.LightingNode> = emptyList(),
    val lightingBuildings: List<com.qingmiao.jxau.data.LightingNode> = emptyList(),
    val lightingLevels: List<com.qingmiao.jxau.data.LightingNode> = emptyList(),
    val lightingRooms: List<com.qingmiao.jxau.data.LightingNode> = emptyList(),
    val lightingArea: com.qingmiao.jxau.data.LightingNode? = null,
    val lightingBuild: com.qingmiao.jxau.data.LightingNode? = null,
    val lightingLevel: com.qingmiao.jxau.data.LightingNode? = null,
    val lightingBusy: Boolean = false,
    val lightingKwh: Double? = null,
    val lightingUpdatedAt: Long = 0L,
    val lightingMessage: String? = null,
    val airconBinding: com.qingmiao.jxau.data.LightingBinding = com.qingmiao.jxau.data.LightingBinding.defaultAircon(),
    val airconAreas: List<com.qingmiao.jxau.data.LightingNode> = emptyList(),
    val airconBuildings: List<com.qingmiao.jxau.data.LightingNode> = emptyList(),
    val airconLevels: List<com.qingmiao.jxau.data.LightingNode> = emptyList(),
    val airconRooms: List<com.qingmiao.jxau.data.LightingNode> = emptyList(),
    val airconArea: com.qingmiao.jxau.data.LightingNode? = null,
    val airconBuild: com.qingmiao.jxau.data.LightingNode? = null,
    val airconLevel: com.qingmiao.jxau.data.LightingNode? = null,
    val airconBusy: Boolean = false,
    val airconKwh: Double? = null,
    val airconUpdatedAt: Long = 0L,
    val airconMessage: String? = null,
    val cloudRefreshing: Boolean = false,
)

private const val CLOUD_AIRCON_SOURCE = "cloud_aircon"
private const val CLOUD_SOURCE_LIGHTING = "lighting"

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = CampusRepository(application)
    private val updateManager = UpdateManager()
    private val feedbackSender = FeedbackSender(application)
    private val feedbackPrefs = application.getSharedPreferences("jxau_feedback_prefs", Context.MODE_PRIVATE)
    private val ujingApi = UJingApi()
    private val ujingStore = UJingSecureStore(application)
    private val wanxiaoApi = WanxiaoPowerApi()
    private val energyApi = JxauEnergyApi()
    private val lightingApi = com.qingmiao.jxau.data.CloudLightingApi()
    private val lightingStore = com.qingmiao.jxau.data.CloudLightingStore(application)
    private val airconStore = com.qingmiao.jxau.data.CloudLightingStore(application, "aircon")
    private val xxtStore = XxtSecureStore(application)
    private var xxtApi: XuexitongApi? = null
    private val classroomApi = ClassroomApi()
    private var ujingSession: UJingSession? = null
    private val statusStore = SyncStatusStore(application)
    private val privacyCenter = PrivacyCenter(application)
    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    init {
        val saved = repo.load()
        _ui.value = if (saved != null) {
            UiState(loaded = true, persisted = saved, onboarding = false, hasSession = repo.hasSavedCredential())
        } else {
            UiState(loaded = true)
        }
        // v2.30.0：自动检查统一走 6 小时节流 + 6 小时前 lastUpdateAutoCheckAt 持久化判断（手动检查不受限）
        onAppForeground()
        runCatching { com.qingmiao.jxau.data.MorningBriefingScheduler.sync(getApplication(), saved?.settings ?: _ui.value.persisted.settings) }
        runCatching {
            val healed = com.qingmiao.jxau.data.ThemePackConfigSnapshot.healMissing(getApplication(), _ui.value.persisted.settings.animeTheme)
            if (healed.second) updateAnimeTheme(notice = "已恢复原主题配置（主题包已卸载）") { healed.first }
        }
        if (saved != null && repo.hasSavedCredential()) {
            viewModelScope.launch {
                val renewed = repo.autoRenewIfNeeded()
                if (renewed) refreshDiagnostic()
            }
        }
        ujingSession = ujingStore.load()
        ujingSession?.let { s -> viewModelScope.launch { refreshUJing(s) } }
        val savedPower = saved?.lifeSettings
        if (savedPower != null && savedPower.wanxiaoAccount.isNotBlank()) {
            viewModelScope.launch { performWanxiaoQuery(savedPower.wanxiaoAccount) }
        }
        if (savedPower != null && savedPower.energyPhone.isNotBlank() && savedPower.energyRoomId.isNotBlank()) {
            viewModelScope.launch { performEnergyQuery(savedPower.energyPhone, savedPower.energyRoomId) }
        }
        val savedXxt = xxtStore.load()
        if (!savedXxt.isNullOrBlank()) { xxtApi = XuexitongApi(savedXxt); _ui.update { it.copy(xxt = it.xxt.copy(loggedIn = true)) }; xxtRefresh() }
        _ui.update { it.copy(diagnostic = it.diagnostic.copy(sources = statusStore.snapshot(SyncStatusStore.DEFAULT_LABELS))) }
        refreshSecureSessionFlags()
        val savedDraft = runCatching {
            val raw = feedbackPrefs.getString("draft_json", "").orEmpty()
            if (raw.isBlank()) null else FeedbackDraft.fromJson(JSONObject(raw))
        }.getOrNull() ?: FeedbackDraft()
        val savedKey = feedbackPrefs.getString("access_key", "").orEmpty()
        val lastDirect = feedbackPrefs.getLong("last_direct_at", 0L)
        _ui.update {
            it.copy(feedback = it.feedback.copy(draft = savedDraft, customAccessKey = savedKey, lastDirectSubmitAt = lastDirect))
        }
    }

    fun refreshDiagnostic() {
        _ui.update {
            it.copy(
                diagnostic = it.diagnostic.copy(sources = statusStore.snapshot(SyncStatusStore.DEFAULT_LABELS)),
                crashLogs = CrashLogBuffer.snapshot(),
                driftRecords = UpstreamDrift.driftRecords(UpstreamDrift.load(getApplication())),
            )
        }
        refreshSecureSessionFlags()
    }

    fun diagnosticReportText(): String = CrashLogBuffer.renderDiagnosticReport(
        BuildConfig.VERSION_NAME,
        _ui.value.diagnostic.sources,
        CrashLogBuffer.snapshot(),
    ) + buildString {
        val drift = UpstreamDrift.driftRecords(UpstreamDrift.load(getApplication()))
        appendLine()
        appendLine("【上游协议漂移预警】")
        if (drift.isEmpty()) appendLine("暂无疑似漂移接口")
        drift.forEach { d ->
            appendLine("- ${d.label}（${d.endpoint}）：连续失败 ${d.consecutiveFailures} 次；结构指纹 ${d.structureHash.ifBlank { "未知" }}；最近检查 ${CrashLogBuffer.formatTime(d.lastCheckedAt)}；${d.lastError}")
        }
    }

    fun clearCrashLogs() {
        CrashLogBuffer.clear(getApplication())
        UpstreamDrift.save(getApplication(), emptyMap())
        refreshDiagnostic()
    }

    private fun refreshSecureSessionFlags() {
        val flags = mapOf(
            "教务" to (!SecureStore(getApplication()).getSecret().isNullOrBlank()),
            "学习通" to (!xxtStore.load().isNullOrBlank()),
            "U净" to (ujingStore.load() != null),
        )
        _ui.update { it.copy(diagnostic = it.diagnostic.copy(secureSessions = flags)) }
    }

    fun consumeNotice() = _ui.update { it.copy(notice = null) }

    fun notify(message: String) = _ui.update { it.copy(notice = message) }

    fun openLogin() = _ui.update { it.copy(showLogin = true, loginError = null) }

    fun closeLogin() {
        if (_ui.value.loginLoading) return
        _ui.update { it.copy(showLogin = false, loginError = null) }
    }

    fun enterDemo() {
        val demo = repo.enterDemo()
        _ui.update {
            it.copy(
                persisted = demo,
                onboarding = false,
                showLogin = false,
                loginLoading = false,
                loginError = null,
                selectedWeek = null,
                notice = "已进入离线模式：课表与成绩为演示数据，可在「我的」随时登录真实教务",
            )
        }
    }

    fun login(studentId: String, password: String, rememberPassword: Boolean) {
        if (_ui.value.loginLoading) return
        viewModelScope.launch {
            _ui.update { it.copy(loginLoading = true, loginError = null) }
            try {
                val outcome = repo.loginAndSync(studentId, password, rememberPassword, _ui.value.persisted)
                _ui.update {
                    it.copy(
                        persisted = outcome.state,
                        onboarding = false,
                        showLogin = false,
                        hasSession = true,
                        selectedWeek = null,
                        loginLoading = false,
                        loginError = null,
                        notice = if (outcome.warnings.isEmpty()) {
                            "同步完成：${outcome.state.courses.size} 条课程记录已更新"
                        } else if (outcome.state.courses.isEmpty()) {
                            "登录成功，已建立教务会话；首次数据同步未完成，可稍后在首页下拉刷新重试"
                        } else {
                            "同步完成，另有 ${outcome.warnings.size} 项提示可在「我的」查看"
                        },
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(loginLoading = false, loginError = e.toUserMessage()) }
            }
        }
    }

    fun sync() {
        val current = _ui.value
        if (current.syncing) return
        if (current.persisted.isDemo) {
            _ui.update { it.copy(notice = "当前为演示数据，登录教务后可同步真实课表") }
            return
        }
        if (!current.hasSession) {
            openLogin()
            return
        }
        viewModelScope.launch {
                _ui.update { it.copy(syncing = true) }
            try {
                val beforeState = _ui.value.persisted
                val outcome = repo.refresh(beforeState)
                var scheduleChangeCount = 0
                if (!beforeState.isDemo && !outcome.upstreamIssue) {
                    val changes = com.qingmiao.jxau.data.ScheduleDiff.diff(beforeState.courses, outcome.state.courses)
                    if (changes.isNotEmpty()) {
                        scheduleChangeCount = changes.size
                        runCatching {
                            com.qingmiao.jxau.data.ScheduleChangeStore(getApplication()).add(changes, "手动同步教务课表")
                            val alert = com.qingmiao.jxau.data.ScheduleDiff.buildAlert(changes, System.currentTimeMillis())
                            if (alert != null) {
                                NotificationCenter(getApplication()).postAlerts(listOf(alert), System.currentTimeMillis(), outcome.state.settings)
                            }
                        }
                    }
                }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { com.qingmiao.jxau.data.ClassAlarmScheduler(getApplication()).syncFromState(outcome.state) }
                    runCatching {
                        val jwcStore = com.qingmiao.jxau.data.JwcNoticeStore(getApplication())
                        val fetched = com.qingmiao.jxau.data.JwcNoticeApi().fetchNotices()
                        val matched = jwcStore.ingest(fetched)
                        jwcStore.recordSync()
                        if (jwcStore.subscribeEnabled && "jwc" in outcome.state.settings.alertKinds && matched.isNotEmpty()) {
                            NotificationCenter(getApplication()).postAlerts(
                                matched.take(2).map { n ->
                                    com.qingmiao.jxau.data.CampusAlert(
                                        id = "jwc:${n.id}", kind = "jwc", title = "教务处 · ${n.category}",
                                        body = n.title, route = "jwc", priority = 3,
                                    )
                                },
                                System.currentTimeMillis(),
                                outcome.state.settings,
                            )
                        }
                    }
                }
                if (outcome.upstreamIssue) {
                    NotificationCenter(getApplication()).postAlerts(
                        listOf(
                            com.qingmiao.jxau.data.CampusAlert(
                                id = "upstream:sync:${System.currentTimeMillis() / 600000}",
                                kind = "upstream",
                                title = "教务上游疑似变更，已回退缓存",
                                body = outcome.warnings.lastOrNull { it.contains("上游") || it.contains("保护") } ?: "教务部分数据异常，已保留上次同步结果",
                                route = "diagnostics",
                                priority = 4,
                            ),
                        ),
                        System.currentTimeMillis(),
                        outcome.state.settings,
                    )
                }
                _ui.update {
                    it.copy(
                        persisted = outcome.state,
                        syncing = false,
                        selectedWeek = null,
                        notice = when {
                            outcome.upstreamIssue -> "已同步，部分数据源触发上游保护并已保留原数据（详情见同步诊断）"
                            scheduleChangeCount > 0 -> "已同步课表，检测到 $scheduleChangeCount 处调课/变动（详见「调课记录与课前闹钟」）"
                            outcome.warnings.isEmpty() -> "已同步 ${outcome.state.courses.size} 条课程记录"
                            else -> "同步完成，另有 ${outcome.warnings.size} 项提示可在「同步诊断」查看"
                        },
                    )
                }
            } catch (e: Exception) {
                val expired = e is JxauApiException && e.sessionExpired
                statusStore.recordFailure(
                    SyncStatusStore.SOURCE_JW,
                    SyncStatusStore.DEFAULT_LABELS.getValue(SyncStatusStore.SOURCE_JW),
                    LogSanitizer.mask(e.toUserMessage()),
                    upstreamChanged = e is JxauUpstreamException,
                )
                _ui.update {
                    it.copy(
                        syncing = false,
                        showLogin = if (expired) true else it.showLogin,
                        loginError = if (expired) "教务登录已过期，请重新登录" else it.loginError,
                        notice = if (expired) null else "同步失败：${e.toUserMessage()}",
                    )
                }
            }
            refreshDiagnostic()
        }
    }

    fun saveCourse(course: Course) {
        _ui.update { state ->
            val old = state.persisted.courses
            val newCourses = if (old.any { it.id == course.id }) old.map { if (it.id == course.id) course else it } else old + course
            val persisted = state.persisted.copy(courses = newCourses.distinctBy { it.id })
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已保存《${course.name}》")
        }
        refreshClassAlarmsAsync()
    }

    fun deleteCourse(courseId: String) {
        _ui.update { state ->
            val removed = state.persisted.courses.firstOrNull { it.id == courseId }
            val persisted = state.persisted.copy(courses = state.persisted.courses.filterNot { it.id == courseId })
            repo.save(persisted)
            state.copy(persisted = persisted, notice = removed?.let { "已删除《${it.name}》" } ?: "课程已删除")
        }
        refreshClassAlarmsAsync()
    }

    /** 用多课表档案中的课程整体替换当前课表（保留原课程 id 以防重复）。 */
    fun replaceCourses(courses: List<Course>) {
        _ui.update { state ->
            val persisted = state.persisted.copy(courses = courses.distinctBy { it.id })
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已切换到所选课表档案（${courses.size} 门）")
        }
        refreshClassAlarmsAsync()
    }

    /** 从分享码/二维码/好友课表导入课程：合并（去重同时间槽）或整体替换。 */
    fun importCoursesIntoTimetable(imported: List<Course>, replace: Boolean = false) {
        if (imported.isEmpty()) return
        _ui.update { state ->
            val merged = com.qingmiao.jxau.data.ScheduleTransfer.merge(state.persisted.courses, imported, replace)
            val persisted = state.persisted.copy(courses = merged.merged)
            repo.save(persisted)
            val msg = if (replace) "已导入 ${merged.merged.size} 个节次并替换原课表"
                      else "已合并导入：新增 ${merged.added} 个节次（当前共 ${merged.merged.size} 个节次）"
            state.copy(persisted = persisted, notice = msg)
        }
        refreshClassAlarmsAsync()
    }

    private fun refreshClassAlarmsAsync() {
        val snapshot = _ui.value.persisted
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.qingmiao.jxau.data.ClassAlarmScheduler(getApplication()).syncFromState(snapshot) }
        }
    }

    fun selectWeek(week: Int?) = _ui.update { it.copy(selectedWeek = week?.coerceIn(1, it.persisted.settings.totalWeeks.coerceAtLeast(1))) }

    fun setCurrentWeek(targetWeek: Int) {
        _ui.update { state ->
            val settings = state.persisted.settings
            val week = targetWeek.coerceIn(1, settings.totalWeeks.coerceAtLeast(1))
            val newSettings = settings.copy(semesterStartDate = DateUtils.startDateForCurrentWeek(week))
            val persisted = state.persisted.copy(
                settings = newSettings,
                semester = state.persisted.semester.copy(currentWeek = week),
            )
            repo.save(persisted)
            state.copy(persisted = persisted, selectedWeek = null, notice = "已把当前教学周校准为第 $week 周")
        }
        refreshClassAlarmsAsync()
    }

    fun setSemesterStartDate(startDate: String) {
        if (startDate.isBlank()) return
        val computedWeek = DateUtils.currentWeek(
            _ui.value.persisted.settings.copy(semesterStartDate = startDate),
            _ui.value.persisted.semester.currentWeek,
        ).coerceIn(1, _ui.value.persisted.settings.totalWeeks.coerceAtLeast(1))
        _ui.update { state ->
            val newSettings = state.persisted.settings.copy(semesterStartDate = startDate)
            val persisted = state.persisted.copy(
                settings = newSettings,
                semester = state.persisted.semester.copy(currentWeek = computedWeek),
            )
            repo.save(persisted)
            state.copy(persisted = persisted, selectedWeek = null, notice = "已按校历设置学期起始日：$startDate")
        }
        refreshClassAlarmsAsync()
    }

    fun setTotalWeeks(weeks: Int) {
        _ui.update { state ->
            val current = state.persisted.settings.totalWeeks
            val target = weeks.coerceIn(1, 30)
            if (target == current) return@update state
            val settings = state.persisted.settings.copy(totalWeeks = target, periodTimes = state.persisted.settings.periodTimes)
            val persisted = state.persisted.copy(settings = settings, semester = state.persisted.semester.copy(totalWeeks = target))
            repo.save(persisted)
            val week = state.selectedWeek?.coerceAtMost(target)
            state.copy(persisted = persisted, selectedWeek = week, notice = "学期总周数已设为 $target 周")
        }
        refreshClassAlarmsAsync()
    }

    fun setPeriodTime(index: Int, start: String, end: String) {
        _ui.update { state ->
            val current = state.persisted.settings
            if (index !in current.periodTimes.indices) return@update state
            val list = current.periodTimes.toMutableList()
            list[index] = PeriodTime(start, end)
            val persisted = state.persisted.copy(settings = current.copy(periodTimes = list))
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "第 ${index + 1} 节上课时间已更新")
        }
        refreshClassAlarmsAsync()
    }

    fun resetPeriodTimes() {
        _ui.update { state ->
            val persisted = state.persisted.copy(settings = state.persisted.settings.copy(periodTimes = com.qingmiao.jxau.data.DEFAULT_PERIOD_TIMES))
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已恢复默认参考作息")
        }
    }

    fun setDarkMode(mode: String) {
        if (mode !in setOf("system", "light", "dark")) return
        _ui.update { state ->
            val persisted = state.persisted.copy(settings = state.persisted.settings.copy(darkMode = mode))
            repo.save(persisted)
            state.copy(persisted = persisted)
        }
    }

    fun setAccent(name: String) {
        if (name !in setOf("green", "orange", "gold", "blue", "pink")) return
        _ui.update { state ->
            val persisted = state.persisted.copy(settings = state.persisted.settings.copy(accentName = name))
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "强调色主题已切换")
        }
    }

    /** v2.26.0 二次元主题（萌王利姆路）：配置随设置统一持久化，支持随时开启/关闭与分项微调。 */
    fun updateAnimeTheme(notice: String = "", transform: (com.qingmiao.jxau.data.AnimeThemeConfig) -> com.qingmiao.jxau.data.AnimeThemeConfig) {
        _ui.update { state ->
            val next = transform(state.persisted.settings.animeTheme)
            val persisted = state.persisted.copy(settings = state.persisted.settings.copy(animeTheme = next))
            repo.save(persisted)
            state.copy(persisted = persisted, notice = notice.ifBlank { state.notice })
        }
    }

    /** 一键启用/停用二次元主题（首次启用默认选苍蓝配色 + 榻榻米双史莱姆背景）。 */
    fun setAnimeThemeEnabled(enabled: Boolean) {
        updateAnimeTheme(
            notice = if (enabled) "萌王利姆路主题已开启" else "已恢复经典外观",
        ) { it.copy(enabled = enabled) }
    }

    /** 保存个人主页自定义：仅更新展示与隐私开关，不触碰教务原始字段，也不清空本机其他数据。 */
    fun saveProfile(profile: com.qingmiao.jxau.data.StudentProfile, notice: String = "个人资料已保存") {
        _ui.update { state ->
            val sanitized = profile.sanitized()
            if (sanitized == state.persisted.profile) return@update state
            val persisted = state.persisted.copy(profile = sanitized)
            repo.save(persisted)
            state.copy(persisted = persisted, notice = notice)
        }
    }

    fun moveNavTab(index: Int, delta: Int) {
        _ui.update { state ->
            val list = state.persisted.settings.navOrder.toMutableList()
            val target = index + delta
            if (index !in list.indices || target !in list.indices) return@update state
            val item = list.removeAt(index)
            list.add(target, item)
            val persisted = state.persisted.copy(settings = state.persisted.settings.copy(navOrder = list))
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "底部导航顺序已更新")
        }
    }

    fun resetNavOrder() {
        _ui.update { state ->
            val persisted = state.persisted.copy(settings = state.persisted.settings.copy(navOrder = DEFAULT_NAV_ORDER))
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已恢复默认导航顺序")
        }
    }

    fun setUpdateManifestUrl(url: String) {
        _ui.update { state ->
            val persisted = state.persisted.copy(settings = state.persisted.settings.copy(updateManifestUrl = url.trim()))
            repo.save(persisted)
            // 只保存地址配置，绝不重置 update 状态（避免正在下载的进度或已下载好的安装包被意外清掉）
            state.copy(persisted = persisted, notice = if (url.isBlank()) "已恢复默认官方更新源" else "更新地址已保存")
        }
    }

    fun setAutoUpdateCheck(enabled: Boolean) {
        _ui.update { state ->
            val persisted = state.persisted.copy(settings = state.persisted.settings.copy(autoUpdateCheck = enabled, autoUpdateConfigured = true))
            repo.save(persisted)
            state.copy(persisted = persisted, notice = if (enabled) "已开启自动检查更新（最多每 6 小时一次，手动检查不限）" else "已关闭自动检查更新")
        }
    }

    /** 后台同步与本地提醒开关：关闭后取消周期任务，开启后重新调度并立即评估一次本地提醒。 */
    fun setBackgroundSync(enabled: Boolean) {
        val app = getApplication<Application>()
        _ui.update { state ->
            val persisted = state.persisted.copy(settings = state.persisted.settings.copy(backgroundSync = enabled))
            repo.save(persisted)
            state.copy(persisted = persisted, notice = if (enabled) "已开启后台同步与提醒" else "已关闭后台同步与提醒")
        }
        if (enabled) BackgroundScheduler.scheduleSync(app) else BackgroundScheduler.cancelSync(app)
    }

    fun addFriend(payload: SharePayload) {
        _ui.update { state ->
            val friend = FriendTimetable(name = payload.name, courses = payload.courses)
            val persisted = state.persisted.copy(friends = state.persisted.friends + friend)
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已导入好友「${friend.name}」的 ${friend.courses.size} 门课程")
        }
    }

    fun deleteFriend(id: String) {
        _ui.update { state ->
            val persisted = state.persisted.copy(friends = state.persisted.friends.filterNot { it.id == id })
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已删除好友课表")
        }
    }

    fun listBackups(): List<BackupSnapshot> = repo.listBackups()

    fun createManualBackup() {
        val state = _ui.value.persisted
        val snap = runCatching { repo.createBackup(state, "manual") }.getOrElse {
            statusStore.recordFailure(SyncStatusStore.SOURCE_BACKUP, SyncStatusStore.DEFAULT_LABELS.getValue(SyncStatusStore.SOURCE_BACKUP), it.toUserMessage())
            refreshDiagnostic()
            _ui.update { s -> s.copy(notice = "快照创建失败：${it.toUserMessage()}") }
            return
        }
        runCatching { statusStore.recordSuccess(SyncStatusStore.SOURCE_BACKUP, SyncStatusStore.DEFAULT_LABELS.getValue(SyncStatusStore.SOURCE_BACKUP)) }
        refreshDiagnostic()
        _ui.update { it.copy(notice = if (snap != null) "已创建手动快照" else "今日已有自动快照，如需另存请使用「导出 JSON / zip」") }
    }

    fun restoreBackup(snapshot: BackupSnapshot) {
        val restored = repo.readBackup(snapshot) ?: run {
            _ui.update { it.copy(notice = "快照文件损坏，未恢复") }
            return
        }
        repo.createBackup(_ui.value.persisted, "before-restore")
        startMergeOrApply(restored, "快照 ${DateUtils.formatTimestampFull(snapshot.createdAt)}", fromBackupRestore = true)
    }

    /** 若本地与待导入数据存在双方都修改且不同的条目，弹出冲突确认；否则直接合并。 */
    private fun startMergeOrApply(incoming: PersistedState, sourceLabel: String, fromBackupRestore: Boolean = false) {
        val local = _ui.value.persisted
        val commonBase = PersistedState(
            courses = local.courses.filter { l -> incoming.courses.any { com.qingmiao.jxau.data.ThreeWayMerge.courseKey(it) == com.qingmiao.jxau.data.ThreeWayMerge.courseKey(l) && it == l } },
            todos = local.todos.filter { l -> incoming.todos.any { it.id == l.id && it == l } },
            ledgerEntries = local.ledgerEntries.filter { l -> incoming.ledgerEntries.any { it.id == l.id && it == l } },
            countdowns = local.countdowns.filter { l -> incoming.countdowns.any { it.id == l.id && it == l } },
        )
        val (merged, conflicts) = ThreeWayMerge.mergeIntoState(commonBase, local, incoming)
        if (conflicts.isEmpty()) {
            applyMergedState(merged, "已合并「$sourceLabel」：课程 ${merged.courses.size} 门、成绩 ${merged.grades.size} 条")
        } else {
            _ui.update {
                it.copy(
                    pendingMerge = PendingMergeUi(incoming, sourceLabel, conflicts, emptyMap(), fromBackupRestore),
                    notice = "检测到 ${conflicts.size} 项冲突，请选择保留方式",
                )
            }
        }
    }

    fun resolvePendingMerge(choices: Map<String, ConflictChoice>) {
        val pending = _ui.value.pendingMerge ?: return
        val local = _ui.value.persisted
        val commonBase = PersistedState(
            courses = local.courses.filter { l -> pending.incoming.courses.any { com.qingmiao.jxau.data.ThreeWayMerge.courseKey(it) == com.qingmiao.jxau.data.ThreeWayMerge.courseKey(l) && it == l } },
            todos = local.todos.filter { l -> pending.incoming.todos.any { it.id == l.id && it == l } },
            ledgerEntries = local.ledgerEntries.filter { l -> pending.incoming.ledgerEntries.any { it.id == l.id && it == l } },
            countdowns = local.countdowns.filter { l -> pending.incoming.countdowns.any { it.id == l.id && it == l } },
        )
        val (merged, _) = ThreeWayMerge.mergeIntoState(commonBase, local, pending.incoming, choices)
        applyMergedState(merged, "已按你的选择完成三方合并")
    }

    fun overwritePendingMerge() {
        val pending = _ui.value.pendingMerge ?: return
        val target = pending.incoming.copy(settings = _ui.value.persisted.settings)
        applyMergedState(target, "已用「${pending.sourceLabel}」覆盖当前数据")
    }

    fun dismissPendingMerge() = _ui.update { it.copy(pendingMerge = null) }

    private fun applyMergedState(target: PersistedState, message: String) {
        val current = _ui.value.persisted
        if (!current.isDemo && (target.courses.isNotEmpty() || current.courses.isNotEmpty())) {
            runCatching { repo.createBackup(current, "before-restore") }
        }
        val finalState = target.copy(settings = current.settings.copy(
            targetCredits = if (target.settings.targetCredits > 0) target.settings.targetCredits else current.settings.targetCredits,
        ))
        repo.save(finalState)
        _ui.update {
            it.copy(persisted = finalState, onboarding = false, selectedWeek = null, pendingMerge = null, notice = message)
        }
    }

    fun refreshPrivacyAudit() {
        viewModelScope.launch {
            _ui.update { it.copy(privacyBusy = true) }
            val report = withContext(Dispatchers.IO) { privacyCenter.runAudit() }
            _ui.update { it.copy(privacy = report, privacyBusy = false) }
        }
    }

    fun cleanPrivacyStorage() {
        viewModelScope.launch {
            _ui.update { it.copy(privacyBusy = true) }
            val result = withContext(Dispatchers.IO) { privacyCenter.cleanCacheAndOldBackups() }
            val report = withContext(Dispatchers.IO) { privacyCenter.runAudit() }
            _ui.update { it.copy(privacy = report, privacyBusy = false, notice = "已释放 ${PrivacyCenter.formatBytes(result.first)} 缓存，清理 ${result.second} 份旧自动备份") }
        }
    }

    fun migratePrivacyEncryption() {
        viewModelScope.launch {
            _ui.update { it.copy(privacyBusy = true) }
            val ok = withContext(Dispatchers.IO) { privacyCenter.migratePlaintextToKeystore() }
            val report = withContext(Dispatchers.IO) { privacyCenter.runAudit() }
            _ui.update {
                it.copy(
                    privacy = report,
                    privacyBusy = false,
                    notice = if (ok) "已将本机明文快照与备份一键迁移为 Keystore AES-256-GCM 加密" else "迁移未完成：Keystore 不可用或存在损坏备份，原有数据保持不变",
                )
            }
        }
    }

    fun openAccessibilitySettings(): Boolean = privacyCenter.openAccessibilitySettings()

    fun privacyReportText(): String {
        val r = _ui.value.privacy ?: privacyCenter.runAudit()
        return buildString {
            appendLine("江农helper v${BuildConfig.VERSION_NAME} 隐私自检报告")
            appendLine("评分：${r.score}/100 · 时间：${DateUtils.formatTimestampFull(r.lastCheckedAt)}")
            r.items.forEach { appendLine("[${it.status}] ${it.title}：${it.detail}") }
            appendLine()
            appendLine(diagnosticReportText())
        }
    }

    fun syncCoursesToCalendar(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { CalendarSync.writeToSystemCalendar(getApplication(), _ui.value.persisted) } }
            result.onSuccess {
                notify(if (it == 0) "当前没有可写入的课程，请先同步或添加课程" else "已将 $it 节课写入系统日历（自动跳过重复写入）")
                onDone(it)
            }.onFailure {
                val msg = it.message ?: "日历写入失败"
                notify(if (msg.contains("Permission") || msg.contains("permission")) "请先授予日历读写权限后再试" else msg.take(90))
            }
        }
    }

    fun deleteBackup(snapshot: BackupSnapshot) {
        repo.deleteBackup(snapshot)
        _ui.update { it.copy(notice = "已删除快照") }
    }

    /** 恢复前展示当前与快照之间的条数差异，避免误覆盖。 */
    fun restoreDiff(snapshot: BackupSnapshot): String {
        val target = repo.readBackup(snapshot) ?: return "快照文件无法读取"
        val current = _ui.value.persisted
        fun line(label: String, now: Int, then: Int): String? {
            val delta = then - now
            return if (delta == 0) null else "$label ${if (delta > 0) "+" else ""}$delta（当前 $now → 快照 $then）"
        }
        val lines = listOfNotNull(
            line("课程", current.courses.size, target.courses.size),
            line("成绩", current.grades.size, target.grades.size),
            line("账单", current.ledgerEntries.size, target.ledgerEntries.size),
            line("待办", current.todos.size, target.todos.size),
            line("好友课表", current.friends.size, target.friends.size),
            line("倒计时", current.countdowns.size, target.countdowns.size),
        )
        return if (lines.isEmpty()) "当前数据与快照各分类条数一致，但内容可能不同" else lines.joinToString("\n")
    }

    fun exportEncryptedBackup(password: String): String = EncryptedBackup.encrypt(exportBackup(), password)

    /** 导入口令加密备份；错误口令返回 false，不触碰当前数据。 */
    fun importEncryptedBackup(text: String, password: String): Boolean {
        val plain = runCatching { EncryptedBackup.decrypt(text, password) }.getOrNull()
        if (plain == null) {
            notify("备份口令错误或加密文件已损坏，未导入")
            return false
        }
        return importBackup(plain)
    }

    /** 统一清除某个凭证门面：教务、学习通、U净；同时清理对应的内存会话。 */
    fun clearSecureSession(key: String) {
        when (key) {
            "教务" -> {
                repo.clearSessionOnly()
                _ui.update { it.copy(hasSession = false) }
            }
            "学习通" -> {
                xxtStore.clear()
                xxtApi = null
                _ui.update { it.copy(xxt = XxtUi()) }
            }
            "U净" -> {
                ujingStore.clear()
                ujingSession = null
                _ui.update { it.copy(ujing = UJingUi()) }
            }
            else -> return
        }
        refreshSecureSessionFlags()
        notify("已清除「$key」本机登录凭据")
    }

    fun clearAllSessions() {
        clearSecureSession("教务")
        clearSecureSession("学习通")
        clearSecureSession("U净")
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        _ui.update { state ->
            val settings = transform(state.persisted.settings)
            val persisted = state.persisted.copy(settings = settings)
            repo.save(persisted)
            state.copy(persisted = persisted)
        }
        refreshClassAlarmsAsync()
        runCatching { com.qingmiao.jxau.data.MorningBriefingScheduler.sync(getApplication(), _ui.value.persisted.settings) }
    }

    fun setMorningBriefHour(hour: Int) = updateSettings { it.copy(morningBriefHour = hour.coerceIn(0, 23)) }

    fun sendTestMorningBriefing(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val msg = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { com.qingmiao.jxau.data.MorningBriefingScheduler.sendTestNow(getApplication()) }
                    .getOrElse { "发送测试早报失败：${it.message ?: "未知错误"}" }
            }
            onResult(msg)
        }
    }

    fun setAlertKind(kind: String, enabled: Boolean) = updateSettings { s ->
        val set = s.alertKinds.toMutableSet()
        if (enabled) set += kind else set -= kind
        s.copy(alertKinds = com.qingmiao.jxau.data.DEFAULT_ALERT_KINDS.filter { it in set })
    }

    fun setQuietHours(start: Int, end: Int) = updateSettings { it.copy(quietStartHour = start, quietEndHour = end) }

    fun setClassBeforeMinutes(minutes: Int) = updateSettings { it.copy(classBeforeMinutes = minutes.coerceIn(0, 60)) }

    fun setBackupReminderDays(days: Int) = updateSettings { it.copy(backupReminderDays = days.coerceIn(0, 30)) }

    fun setTargetCredits(credits: Double) = updateSettings { it.copy(targetCredits = credits.coerceIn(0.0, 500.0)) }

    fun saveCustomServices(entries: List<CampusServiceEntry>) = updateSettings { it.copy(customServices = entries.take(20)) }

    fun resetCustomServices() = updateSettings { it.copy(customServices = emptyList()) }

    fun checkUpdate() {
        viewModelScope.launch { performUpdateCheck(manual = true) }
    }

    /** 回前台触发自动检查：内部按持久化的 lastUpdateAutoCheckAt 做 6 小时节流，手动点「检查更新」不受限。 */
    fun onAppForeground() {
        if (!_ui.value.persisted.settings.autoUpdateEnabled) return
        if (_ui.value.update.checking || _ui.value.update.downloading) return
        viewModelScope.launch { performUpdateCheck(manual = false) }
    }

    fun dismissUpdateDialog() {
        _ui.update { it.copy(update = it.update.copy(dialogVisible = false)) }
    }

    private suspend fun performUpdateCheck(manual: Boolean) {
        if (_ui.value.update.checking || _ui.value.update.downloading) return
        val app = getApplication<Application>()
        val settings = _ui.value.persisted.settings
        val now = System.currentTimeMillis()
        if (!manual) {
            val allow = shouldAutoCheckUpdate(
                lastAutoCheckAt = settings.lastUpdateAutoCheckAt,
                now = now,
                enabled = settings.autoUpdateEnabled,
                checking = _ui.value.update.checking,
                downloading = _ui.value.update.downloading,
            )
            if (!allow) return
            val persisted = appStateWithLastAutoCheck(_ui.value.persisted, now)
            withContext(Dispatchers.IO) { repo.save(persisted) }
            _ui.update { it.copy(persisted = persisted) }
        }
        _ui.update { it.copy(update = it.update.copy(checking = true, message = if (manual) "正在检查更新…" else it.update.message)) }

        val candidates = candidateManifestUrls(settings.updateManifestUrl)
        var lastError: Exception? = null
        var fetched: com.qingmiao.jxau.data.UpdateManifest? = null
        for (candidate in candidates) {
            try {
                val (m, _) = withContext(Dispatchers.IO) { updateManager.checkWithCache(app, candidate) }
                fetched = m
                break
            } catch (e: Exception) {
                lastError = e
            }
        }
        val manifest = fetched
        if (manifest == null) {
            _ui.update {
                if (manual) {
                    val tip = friendlyUpdateError(lastError ?: IllegalStateException("网络异常"))
                    it.copy(update = it.update.copy(checking = false, message = tip), notice = tip)
                } else {
                    // 后台/自动检查失败保持静默，绝不把常驻报错条甩给用户
                    it.copy(update = it.update.copy(checking = false))
                }
            }
            return
        }
        val newer = isUpdateNewer(manifest, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
        val skipped = isUpdateVersionSkipped(manifest, settings.skippedVersionCode, settings.skippedVersionName)
        _ui.update { state ->
            val msg = when {
                newer -> null
                manual -> "当前已是最新版本 v${BuildConfig.VERSION_NAME}"
                else -> null
            }
            val reduced = reduceUpdateOnCheckSuccess(state.update, manifest, newer, manual, msg)
            val showDialog = newer && reduced.dialogVisible && (manual || !skipped)
            state.copy(update = reduced.copy(dialogVisible = showDialog))
        }
    }

    private fun appStateWithLastAutoCheck(persisted: PersistedState, now: Long): PersistedState =
        persisted.copy(settings = persisted.settings.copy(lastUpdateAutoCheckAt = now))

    fun skipUpdateVersion() {
        val manifest = _ui.value.update.manifest ?: return
        val code = manifest.versionCode ?: 0
        val name = manifest.versionName.trim().removePrefix("v")
        _ui.update { state ->
            val persisted = state.persisted.copy(
                settings = state.persisted.settings.copy(skippedVersionCode = code, skippedVersionName = name),
            )
            repo.save(persisted)
            // 保留 manifest 与下载进度，只关闭弹窗并记录跳过键
            state.copy(persisted = persisted, update = state.update.copy(dialogVisible = false), notice = "已跳过 v$name，自动检查不再提示该版本")
        }
    }

    fun unskipUpdateVersion() {
        _ui.update { state ->
            val persisted = state.persisted.copy(
                settings = state.persisted.settings.copy(skippedVersionCode = 0, skippedVersionName = ""),
            )
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已取消跳过，后续发现新版本会正常弹窗提醒")
        }
    }

    fun downloadUpdate() {
        val manifest = _ui.value.update.manifest ?: return
        if (_ui.value.update.downloading) return
        if (!manifest.sha256.matches(Regex("[0-9a-f]{64}", RegexOption.IGNORE_CASE))) {
            _ui.update { it.copy(update = it.update.copy(message = "更新清单缺少有效的 SHA-256，已拒绝下载")) }
            return
        }
        _ui.update { it.copy(update = it.update.copy(downloading = true, progress = 0, message = null)) }
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val file = withContext(Dispatchers.IO) {
                    updateManager.download(manifest, app) { p -> _ui.update { it.copy(update = it.update.copy(progress = p)) } }
                }
                // 下载后按当前清单再次核验磁盘文件摘要，防止下载与安装之间被替换。
                val actual = withContext(Dispatchers.IO) { sha256Hex(file.readBytes()) }
                require(actual.equals(manifest.sha256, true)) { "安装包 SHA-256 复核失败，请重新下载" }
                _ui.update { it.copy(update = it.update.copy(downloading = false, progress = 100, downloadedApk = file.absolutePath, message = null)) }
            } catch (e: Exception) {
                _ui.update { it.copy(update = it.update.copy(downloading = false, progress = 0, downloadedApk = null, message = "下载失败：${friendlyUpdateError(e)}")) }
            }
        }
    }

    fun installDownloadedUpdate() {
        val path = _ui.value.update.downloadedApk ?: return
        val app = getApplication<Application>()
        try {
            val file = java.io.File(path)
            if (!file.exists()) { _ui.update { it.copy(notice = "安装包已不存在，请重新下载") }; return }
            // 安装前再次校验签名与包名，防止缓存文件在下载后被替换。
            runCatching { updateManager.verifyApk(app, file) }
                .onFailure { e ->
                    val reason = e.message?.take(120) ?: "签名不一致"
                    _ui.update { it.copy(update = it.update.copy(downloadedApk = null, message = "安装包校验失败：$reason，请重新下载")) }
                    return
                }
            if (!app.packageManager.canRequestPackageInstalls()) {
                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                app.startActivity(intent)
                _ui.update { it.copy(notice = "请允许本应用安装未知应用，返回后再次点击安装") }
                return
            }
            updateManager.install(app, file)
        } catch (e: Exception) {
            _ui.update { it.copy(notice = "打开安装器失败：${friendlyErrorText(e, "请检查是否允许安装未知来源应用后重试")}") }
        }
    }

    // ---------------- 问题反馈中心（收件邮箱 2159166257@qq.com） ----------------

    fun effectiveFeedbackAccessKey(): String =
        _ui.value.feedback.customAccessKey.trim()
            .ifBlank { BuildConfig.WEB3FORMS_ACCESS_KEY.trim() }
            .ifBlank { com.qingmiao.jxau.data.BUNDLED_WEB3FORMS_ACCESS_KEY.trim() }

    fun updateFeedbackDraft(draft: FeedbackDraft) {
        val sanitized = draft.copy(description = draft.description.take(4000), contact = draft.contact.take(120))
        _ui.update { it.copy(feedback = it.feedback.copy(draft = sanitized, resultMessage = null, resultOk = false)) }
        viewModelScope.launch(Dispatchers.IO) {
            feedbackPrefs.edit().putString("draft_json", sanitized.toJson().toString()).apply()
        }
    }

    fun saveFeedbackAccessKey(key: String) {
        val clean = key.trim()
        _ui.update {
            it.copy(
                feedback = it.feedback.copy(customAccessKey = clean, resultMessage = null, resultOk = false),
                notice = if (clean.isBlank()) "已清除本机直发密钥，仍可使用免配置发送方式" else "直发密钥已保存到本机",
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            feedbackPrefs.edit().putString("access_key", clean).apply()
        }
    }

    fun feedbackDiagnosticReport(includeCrashes: Boolean): String = CrashLogBuffer.renderDiagnosticReport(
        versionName = BuildConfig.VERSION_NAME,
        sources = statusStore.snapshot(SyncStatusStore.DEFAULT_LABELS),
        crashes = if (includeCrashes) CrashLogBuffer.snapshot() else emptyList(),
    )

    private fun currentDiagnosticForFeedback(includeCrashes: Boolean): String? =
        feedbackDiagnosticReport(includeCrashes = includeCrashes)

    fun sendFeedbackDirect() {
        val fb = _ui.value.feedback
        if (fb.sending) return
        val err = FeedbackBuilder.validate(fb.draft)
        if (err != null) {
            _ui.update { it.copy(feedback = it.feedback.copy(resultOk = false, resultMessage = err)) }
            return
        }
        val key = effectiveFeedbackAccessKey()
        if (!FeedbackBuilder.isValidAccessKey(key)) {
            val msg = "尚未绑定免登录直发密钥（Access Key）。可在下方填写一次 Key，或直接使用「用本机邮件 App 发送」「QQ 邮箱网页版」「复制反馈正文」（均已自动填好收件邮箱 2159166257@qq.com）。"
            _ui.update { it.copy(feedback = it.feedback.copy(resultOk = false, resultMessage = msg), notice = "直发密钥未配置，推荐使用下方免配置发送方式") }
            return
        }
        val now = System.currentTimeMillis()
        val remain = FeedbackBuilder.cooldownRemainingMs(fb.lastDirectSubmitAt, now)
        if (remain > 0L) {
            _ui.update { it.copy(feedback = it.feedback.copy(resultOk = false, resultMessage = "刚刚已提交过反馈，请 ${remain / 1000 + 1} 秒后再试（防止重复轰炸邮箱）")) }
            return
        }
        _ui.update { it.copy(feedback = it.feedback.copy(sending = true, resultMessage = null, resultOk = false)) }
        viewModelScope.launch {
            val diag = withContext(Dispatchers.IO) { currentDiagnosticForFeedback(fb.draft.includeDiagnostic && fb.draft.includeCrashes) }
            val res = feedbackSender.sendDirect(key, fb.draft, diag.takeIf { fb.draft.includeDiagnostic }, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
            if (res.ok) {
                feedbackPrefs.edit().putLong("last_direct_at", now).apply()
            }
            _ui.update {
                it.copy(
                    feedback = it.feedback.copy(
                        sending = false,
                        resultOk = res.ok,
                        resultMessage = res.message,
                        lastDirectSubmitAt = if (res.ok) now else it.feedback.lastDirectSubmitAt,
                    ),
                    notice = res.message.take(120),
                )
            }
        }
    }

    private fun feedbackBodies(includeCrashesForMail: Boolean): Triple<String, String, String> {
        val draft = _ui.value.feedback.draft
        val diag = if (draft.includeDiagnostic) currentDiagnosticForFeedback(includeCrashesForMail && draft.includeCrashes) else null
        val subject = FeedbackBuilder.buildSubject(draft, BuildConfig.VERSION_NAME)
        val full = FeedbackBuilder.buildFullBody(draft, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, diag)
        val compact = FeedbackBuilder.buildCompactBody(
            draft, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE,
            if (diag != null) "完整诊断摘要已随反馈内容复制到剪贴板，可粘贴补充" else "完整描述见邮件正文",
        )
        return Triple(subject, full, compact)
    }

    fun sendFeedbackViaEmailApp(imageUris: List<Uri> = emptyList()) {
        val err = FeedbackBuilder.validate(_ui.value.feedback.draft)
        if (err != null) {
            _ui.update { it.copy(feedback = it.feedback.copy(resultOk = false, resultMessage = err), notice = err) }
            return
        }
        val app = getApplication<Application>()
        viewModelScope.launch {
            val (subject, full, compact) = withContext(Dispatchers.IO) { feedbackBodies(includeCrashesForMail = imageUris.isEmpty()) }
            val (mailto, _) = FeedbackBuilder.mailtoUriString(subject, full, compact)
            val files = withContext(Dispatchers.IO) {
                val list = mutableListOf<java.io.File>()
                if (_ui.value.feedback.draft.includeDiagnostic) {
                    runCatching { list += feedbackSender.writeDiagnosticFile(full) }
                }
                runCatching { list += feedbackSender.stageImageAttachments(imageUris) }
                list
            }
            val providerUris = feedbackSender.toProviderUris(files)
            val message = withContext(Dispatchers.Main) {
                ExternalOpen.launchFeedbackEmail(app, subject, full, compact, mailto, providerUris)
            }
            _ui.update { it.copy(feedback = it.feedback.copy(resultOk = true, resultMessage = message)) }
        }
    }

    fun copyFeedbackAll() {
        val err = FeedbackBuilder.validate(_ui.value.feedback.draft)
        if (err != null) {
            _ui.update { it.copy(feedback = it.feedback.copy(resultOk = false, resultMessage = err)) }
            return
        }
        val (subject, full, _) = feedbackBodies(includeCrashesForMail = true)
        val text = "收件邮箱：2159166257@qq.com\n邮件主题：$subject\n\n$full"
        val app = getApplication<Application>()
        val ok = ExternalOpen.copyText(app, "江农helper反馈单", text)
        _ui.update {
            it.copy(
                feedback = it.feedback.copy(
                    resultOk = ok,
                    resultMessage = if (ok) "完整反馈单已复制到剪贴板！收件邮箱 2159166257@qq.com 也已一并写入，可直接到 QQ 邮箱/微信粘贴发送。" else "复制失败，请重试或使用邮件 App 发送",
                ),
                notice = if (ok) "反馈正文已复制，收件邮箱：2159166257@qq.com" else "复制失败",
            )
        }
    }

    fun openQqMailForFeedback() {
        copyFeedbackAll()
        val app = getApplication<Application>()
        ExternalOpen.openUrl(app, QQ_MAIL_WEB_URL) { msg -> _ui.update { it.copy(notice = msg) } }
        _ui.update { it.copy(notice = "已打开 QQ 邮箱网页版并复制反馈内容（收件人填写 2159166257）") }
    }

    fun openGitHubIssueForFeedback() {
        val err = FeedbackBuilder.validate(_ui.value.feedback.draft)
        if (err != null) {
            _ui.update { it.copy(feedback = it.feedback.copy(resultOk = false, resultMessage = err)) }
            return
        }
        val (subject, full, compact) = feedbackBodies(includeCrashesForMail = false)
        val (url, truncated) = FeedbackBuilder.githubIssueUrl(subject, full, compact)
        ExternalOpen.copyText(getApplication(), "完整反馈正文", full)
        val msg = if (truncated) "正在打开 GitHub 新建 Issue 页面（标题与摘要已预填；完整正文已复制到剪贴板，可在输入框粘贴补充）" else "正在打开 GitHub 新建 Issue 页面（标题与正文已预填）"
        _ui.update { it.copy(notice = msg, feedback = it.feedback.copy(resultOk = true, resultMessage = msg)) }
        ExternalOpen.openUrl(getApplication(), url) { m -> _ui.update { it.copy(notice = m) } }
    }

    fun openWeb3FormsSite() {
        ExternalOpen.openUrl(getApplication(), WEB3FORMS_HOME_URL) { m -> _ui.update { it.copy(notice = m) } }
    }

    fun saveLedgerEntry(entry: LedgerEntry) {
        _ui.update { state ->
            val old = state.persisted.ledgerEntries
            val updated = if (old.any { it.id == entry.id }) old.map { if (it.id == entry.id) entry else it } else old + entry
            val persisted = state.persisted.copy(ledgerEntries = updated)
            repo.save(persisted)
            val action = if (entry.type == LedgerType.EXPENSE) "支出" else "收入"
            state.copy(persisted = persisted, notice = "已记一笔$action ${formatMoney(entry.amount)}")
        }
    }

    fun deleteLedgerEntry(entryId: String) {
        _ui.update { state ->
            val removed = state.persisted.ledgerEntries.firstOrNull { it.id == entryId }
            val persisted = state.persisted.copy(ledgerEntries = state.persisted.ledgerEntries.filterNot { it.id == entryId })
            repo.save(persisted)
            state.copy(persisted = persisted, notice = removed?.let { "已删除一笔${if (it.type == LedgerType.EXPENSE) "支出" else "收入"}" } ?: "记录已删除")
        }
    }

    fun setMonthlyBudget(amount: Double) {
        if (amount.isNaN() || amount.isInfinite() || amount < 0.0 || amount > 9_999_999.0) {
            _ui.update { it.copy(notice = "请输入 0–9,999,999 之间的预算金额") }
            return
        }
        _ui.update { state ->
            val persisted = state.persisted.copy(lifeSettings = state.persisted.lifeSettings.copy(monthlyBudget = amount))
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "本月生活费预算已设为 ${formatMoney(amount)}")
        }
    }

    fun saveTodo(todo: TodoItem) {
        _ui.update { state ->
            val old = state.persisted.todos
            val updated = if (old.any { it.id == todo.id }) old.map { if (it.id == todo.id) todo else it } else old + todo
            val persisted = state.persisted.copy(todos = updated)
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "待办已保存")
        }
    }

    fun toggleTodo(todoId: String) {
        _ui.update { state ->
            val target = state.persisted.todos.firstOrNull { it.id == todoId } ?: return@update state
            val updated = state.persisted.todos.map { if (it.id == todoId) it.copy(done = !it.done) else it }
            val persisted = state.persisted.copy(todos = updated)
            repo.save(persisted)
            state.copy(persisted = persisted, notice = if (target.done) "已恢复待办：${target.title}" else "已完成：${target.title}")
        }
    }

    fun deleteTodo(todoId: String) {
        _ui.update { state ->
            val persisted = state.persisted.copy(todos = state.persisted.todos.filterNot { it.id == todoId })
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "待办已删除")
        }
    }

    fun ujingSetMobile(value: String) {
        _ui.update { it.copy(ujing = it.ujing.copy(mobile = value.filter { c -> c.isDigit() }.take(11), message = null)) }
    }

    fun ujingSendCode() {
        val mobile = _ui.value.ujing.mobile
        if (!mobile.matches(Regex("1\\d{10}"))) { _ui.update { it.copy(ujing = it.ujing.copy(message = "请输入正确的 11 位手机号")) }; return }
        if (_ui.value.ujing.busy) return
        _ui.update { it.copy(ujing = it.ujing.copy(busy = true, message = null)) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { ujingApi.sendCaptcha(mobile) }
                _ui.update { it.copy(ujing = it.ujing.copy(busy = false, awaitingCode = true, message = "验证码已发送，请查看手机短信")) }
            } catch (e: Exception) {
                _ui.update { it.copy(ujing = it.ujing.copy(busy = false, message = e.message?.take(100) ?: "验证码发送失败")) }
            }
        }
    }

    fun ujingLogin(code: String) {
        val mobile = _ui.value.ujing.mobile
        if (code.trim().length < 4) { _ui.update { it.copy(ujing = it.ujing.copy(message = "请输入短信验证码")) }; return }
        if (_ui.value.ujing.busy) return
        _ui.update { it.copy(ujing = it.ujing.copy(busy = true, message = null)) }
        viewModelScope.launch {
            try {
                val session = withContext(Dispatchers.IO) { ujingApi.login(mobile, code.trim()) }
                ujingSession = session
                ujingStore.save(session)
                _ui.update { it.copy(ujing = it.ujing.copy(loggedIn = true, awaitingCode = false, busy = true, nickname = session.nickname, college = session.college, subjectId = session.subjectId, message = null)) }
                refreshUJing(session)
            } catch (e: Exception) {
                _ui.update { it.copy(ujing = it.ujing.copy(busy = false, message = e.message?.take(120) ?: "登录失败")) }
            }
        }
    }

    fun ujingRefresh() {
        val s = ujingSession ?: return
        if (_ui.value.ujing.busy) return
        _ui.update { it.copy(ujing = it.ujing.copy(busy = true, message = null)) }
        viewModelScope.launch { refreshUJing(s) }
    }

    private suspend fun refreshUJing(session: UJingSession) {
        try {
            val snapshot = withContext(Dispatchers.IO) {
                val bal = ujingApi.balance(session.token, session.subjectId)
                val orders = runCatching { ujingApi.history(session.token) }.getOrDefault(emptyList())
                val runList = runCatching { ujingApi.runningOrders(session.token) }.getOrDefault(emptyList())
                val stores = runCatching { ujingApi.nearbyStores(session.token) }.getOrDefault(emptyList())
                val prev = _ui.value.ujing
                var storeId = prev.storeId
                var storeName = prev.storeName
                if (storeId.isBlank()) {
                    val recent = runCatching { ujingApi.devicePrograms(session.token, orders.firstOrNull { it.deviceId.isNotBlank() }?.deviceId ?: "") }.getOrNull()
                    if (recent != null && recent.optString("storeId").isNotBlank()) {
                        storeId = recent.optString("storeId")
                        storeName = recent.optString("storeName")
                    }
                }
                if (storeId.isBlank()) {
                    val jxauStore = stores.firstOrNull { it.name.contains("江农") || it.name.contains("江西农业大学") } ?: stores.firstOrNull()
                    if (jxauStore != null) { storeId = jxauStore.id; storeName = jxauStore.name }
                }
                var types = listOf<UJingDeviceType>()
                var programs = listOf<UJingProgram>()
                var selected: Int? = null
                if (storeId.isNotBlank()) {
                    types = runCatching { ujingApi.storeDeviceTypes(session.token, storeId) }.getOrDefault(emptyList())
                    selected = types.firstOrNull { it.id == prev.selectedTypeId }?.id ?: types.firstOrNull { it.id == 9 }?.id ?: types.firstOrNull()?.id
                    if (selected != null) programs = runCatching { ujingApi.storePrograms(session.token, storeId, selected) }.getOrDefault(emptyList())
                }
                Quad(bal, orders, runList, stores) to (("$storeId|$storeName") to Triple(types, selected to programs, true))
            }
            val bal = snapshot.first.first; val orders = snapshot.first.second; val runList = snapshot.first.third
            val stores = snapshot.first.fourth
            val storeParts = snapshot.second.first.split("|", limit = 2)
            val runningText = if (runList.isNotEmpty()) {
                runList.joinToString("；") { o ->
                    val rem = UJingProtocol.formatRemain(o.remainSeconds, o.workMinutes)
                    "${o.storeName} · ${o.deviceName} ${o.deviceNo} · ${o.statusLabel}" + (if (rem.isNotBlank()) "（剩余 $rem）" else "") + (if (o.paused) "【已暂停】" else "")
                }
            } else "当前没有进行中的洗衣或烘干订单"
            _ui.update { state ->
                state.copy(ujing = state.ujing.copy(
                    busy = false, loggedIn = true, nickname = session.nickname.ifBlank { state.ujing.nickname }, college = session.college.ifBlank { state.ujing.college },
                    subjectId = session.subjectId, subjectName = bal.optString("serviceSubjectName"), balanceFen = bal.optInt("rechargeBalance") + bal.optInt("giftBalance") + bal.optInt("channelBalance"), giftFen = bal.optInt("giftBalance"),
                    history = orders, runningOrders = runList, runningText = runningText, stores = stores,
                    storeId = storeParts.getOrElse(0) { "" }, storeName = storeParts.getOrElse(1) { "" },
                    deviceTypes = snapshot.second.second.first, selectedTypeId = snapshot.second.second.second.first, programs = snapshot.second.second.second.second,
                    message = state.ujing.message?.takeIf { it.startsWith("订单") },
                ))
            }
        } catch (e: Exception) {
            val expired = (e as? com.qingmiao.jxau.data.UJingApiException)?.isAuthError == true || e.message?.contains("登录已失效") == true
            _ui.update { it.copy(ujing = it.ujing.copy(busy = false, message = "U净数据刷新失败：${e.message?.take(100) ?: "网络异常"}")) }
            if (expired) ujingLogout()
        }
    }

    private class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    fun ujingSelectType(typeId: Int) {
        val s = ujingSession ?: return
        val storeId = _ui.value.ujing.storeId
        if (storeId.isBlank()) return
        _ui.update { it.copy(ujing = it.ujing.copy(selectedTypeId = typeId, programs = emptyList(), busy = true, message = null)) }
        viewModelScope.launch {
            try {
                val programs = withContext(Dispatchers.IO) { ujingApi.storePrograms(s.token, storeId, typeId) }
                _ui.update { it.copy(ujing = it.ujing.copy(busy = false, programs = programs)) }
            } catch (e: Exception) {
                _ui.update { it.copy(ujing = it.ujing.copy(busy = false, message = e.message?.take(100) ?: "读取程序失败")) }
            }
        }
    }

    fun ujingSelectStore(storeId: String) {
        val s = ujingSession ?: return
        val st = _ui.value.ujing.stores.firstOrNull { it.id == storeId } ?: return
        if (_ui.value.ujing.busy) return
        _ui.update { it.copy(ujing = it.ujing.copy(storeId = st.id, storeName = st.name, busy = true, deviceTypes = emptyList(), programs = emptyList(), message = null)) }
        viewModelScope.launch {
            try {
                val (types, programs, selected) = withContext(Dispatchers.IO) {
                    val t = ujingApi.storeDeviceTypes(s.token, st.id)
                    val sel = t.firstOrNull { it.id == 9 }?.id ?: t.firstOrNull()?.id
                    val p = if (sel != null) ujingApi.storePrograms(s.token, st.id, sel) else emptyList()
                    Triple(t, p, sel)
                }
                _ui.update { it.copy(ujing = it.ujing.copy(busy = false, deviceTypes = types, programs = programs, selectedTypeId = selected)) }
            } catch (e: Exception) {
                _ui.update { it.copy(ujing = it.ujing.copy(busy = false, message = "读取门店失败：${e.message?.take(100) ?: "网络异常"}")) }
            }
        }
    }

    fun ujingScanCode(code: String) {
        val s = ujingSession ?: return
        if (code.isBlank()) { _ui.update { it.copy(ujing = it.ujing.copy(message = "请粘贴二维码链接或机身编号")) }; return }
        if (_ui.value.ujing.busy) return
        _ui.update { it.copy(ujing = it.ujing.copy(busy = true, scanResult = null, message = null)) }
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) { ujingApi.scanWasher(s.token, code) }
                val extras = withContext(Dispatchers.IO) {
                    val types = if (r.storeId.isNotBlank()) runCatching { ujingApi.storeDeviceTypes(s.token, r.storeId) }.getOrDefault(emptyList()) else emptyList()
                    val programs = if (r.deviceId.isNotBlank()) {
                        runCatching { ujingApi.parsePrograms(ujingApi.devicePrograms(s.token, r.deviceId), r.deviceTypeId) }.getOrDefault(emptyList())
                    } else if (r.storeId.isNotBlank() && r.deviceTypeId > 0) {
                        runCatching { ujingApi.storePrograms(s.token, r.storeId, r.deviceTypeId) }.getOrDefault(emptyList())
                    } else emptyList()
                    Pair(types, programs)
                }
                _ui.update { state ->
                    val hasStore = r.storeId.isNotBlank() && extras.first.isNotEmpty()
                    state.copy(ujing = state.ujing.copy(
                        busy = false,
                        scanResult = r,
                        deviceTypes = if (hasStore) extras.first else state.ujing.deviceTypes,
                        storeId = if (hasStore) r.storeId else state.ujing.storeId,
                        storeName = if (r.storeName.isNotBlank()) r.storeName else state.ujing.storeName,
                        selectedTypeId = if (hasStore && r.deviceTypeId > 0) r.deviceTypeId else state.ujing.selectedTypeId,
                        programs = if (extras.second.isNotEmpty()) extras.second else state.ujing.programs,
                        message = if (hasStore) "已识别机身，下方可直接查看对应机型与洗衣价格" else r.stateLabel,
                    ))
                }
            } catch (e: Exception) {
                _ui.update { it.copy(ujing = it.ujing.copy(busy = false, message = "扫码查询失败：${e.message?.take(110) ?: "请检查链接或编号"}")) }
            }
        }
    }

    fun ujingClearScan() = _ui.update { it.copy(ujing = it.ujing.copy(scanResult = null, confirmingCancelId = null)) }

    fun ujingRequestCancel(orderId: String) {
        _ui.update { state ->
            val next = if (state.ujing.confirmingCancelId == orderId) null else orderId
            state.copy(ujing = state.ujing.copy(confirmingCancelId = next))
        }
    }

    fun ujingConfirmCancel(orderId: String) {
        val s = ujingSession ?: return
        if (_ui.value.ujing.busy) return
        _ui.update { it.copy(ujing = it.ujing.copy(busy = true, confirmingCancelId = null, message = null)) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { ujingApi.cancelOrder(s.token, orderId) }
                refreshUJing(s)
                _ui.update { it.copy(ujing = it.ujing.copy(message = "订单已取消，预付款将由 U净 原路退回")) }
            } catch (e: Exception) {
                _ui.update { it.copy(ujing = it.ujing.copy(busy = false, message = "取消失败：${e.message?.take(110) ?: "设备可能已启动"}")) }
            }
        }
    }

    fun ujingLogout() {
        ujingSession = null
        ujingStore.clear()
        _ui.update { it.copy(ujing = UJingUi(loggedIn = false, mobile = it.ujing.mobile)) }
    }

    fun addParcelsFromText(raw: String): Boolean {
        val parsed = ParcelParser.parseBatch(raw)
        if (parsed.isEmpty()) {
            _ui.update { it.copy(notice = "未识别到取件码，请确认短信中包含「取件码」或「凭取件码」") }
            return false
        }
        _ui.update { state ->
            val existing = state.persisted.parcels.map { it.pickupCode to it.station }.toSet()
            val fresh = parsed.filterNot { it.pickupCode to it.station in existing }
            if (fresh.isEmpty()) return@update state.copy(notice = "这些取件码已在待取件列表中")
            val persisted = state.persisted.copy(parcels = fresh + state.persisted.parcels)
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已添加 ${fresh.size} 条取件信息（仅本机保存）")
        }
        return true
    }

    fun toggleParcel(id: String) {
        _ui.update { state ->
            val persisted = state.persisted.copy(parcels = state.persisted.parcels.map { if (it.id == id) it.copy(picked = !it.picked) else it })
            repo.save(persisted)
            state.copy(persisted = persisted, notice = if (persisted.parcels.firstOrNull { it.id == id }?.picked == true) "已标记为已取件" else "已恢复为待取件")
        }
    }

    fun deleteParcel(id: String) {
        _ui.update { state ->
            val persisted = state.persisted.copy(parcels = state.persisted.parcels.filterNot { it.id == id })
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已删除取件信息")
        }
    }

    fun archiveOldParcels(days: Int = 3): Int {
        val cutoff = System.currentTimeMillis() - days.toLong() * 86_400_000L
        var archived = 0
        _ui.update { state ->
            val pending = state.persisted.parcels.filter { !it.picked && it.createdAt < cutoff }
            archived = pending.size
            if (pending.isEmpty()) return@update state.copy(notice = "没有超过 $days 天的待取件需要归档")
            val persisted = state.persisted.copy(parcels = state.persisted.parcels.map { p ->
                if (!p.picked && p.createdAt < cutoff) p.copy(picked = true) else p
            })
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已自动归档 $archived 条超期取件码（可在已取件列表恢复）")
        }
        return archived
    }

    fun addElectricityReading(balance: Double, note: String) {
        if (balance.isNaN() || balance < 0 || balance > 100000) { _ui.update { it.copy(notice = "请输入有效的电费余额") }; return }
        _ui.update { state ->
            val persisted = state.persisted.copy(electricityReadings = state.persisted.electricityReadings + ElectricityReading(balance = balance, note = note.trim()))
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已记录电费余额 ¥${"%.2f".format(balance)}")
        }
    }

    fun deleteElectricityReading(id: String) {
        _ui.update { state ->
            val persisted = state.persisted.copy(electricityReadings = state.persisted.electricityReadings.filterNot { it.id == id })
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已删除电费记录")
        }
    }

    fun setLowBalanceThreshold(value: Double) {
        if (value.isNaN() || value < 0) return
        _ui.update { state ->
            val persisted = state.persisted.copy(lifeSettings = state.persisted.lifeSettings.copy(lowBalanceThreshold = value))
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "低余额提醒阈值已设为 ¥${"%.2f".format(value)}")
        }
    }

    fun saveCountdown(event: CountdownEvent): Boolean {
        if (event.title.isBlank() || countdownDays(event.targetDate) == null) {
            _ui.update { it.copy(notice = "请填写目标名称与有效日期（YYYY-MM-DD）") }
            return false
        }
        _ui.update { state ->
            val exists = state.persisted.countdowns.any { it.id == event.id }
            val list = if (exists) state.persisted.countdowns.map { if (it.id == event.id) event else it } else state.persisted.countdowns + event
            val persisted = state.persisted.copy(countdowns = list)
            repo.save(persisted)
            state.copy(persisted = persisted, notice = if (exists) "倒计时已更新" else "已添加倒计时：${event.title}")
        }
        return true
    }

    fun deleteCountdown(id: String) {
        _ui.update { state ->
            val persisted = state.persisted.copy(countdowns = state.persisted.countdowns.filterNot { it.id == id })
            repo.save(persisted)
            state.copy(persisted = persisted, notice = "已删除倒计时")
        }
    }

    fun wanxiaoQuery(account: String) {
        val acc = account.trim().filter(Char::isDigit)
        if (acc.length < 6) { _ui.update { it.copy(power = it.power.copy(message = "请输入学号（完美校园智能水电按学号查询）")) }; return }
        if (_ui.value.power.querying) return
        viewModelScope.launch { performWanxiaoQuery(acc) }
    }

    fun wanxiaoRefresh() {
        val acc = _ui.value.power.account.ifBlank { _ui.value.persisted.lifeSettings.wanxiaoAccount }.ifBlank { _ui.value.persisted.profile.studentId }
        if (acc.isBlank()) { _ui.update { it.copy(power = it.power.copy(message = "请先输入学号查询绑定房间")) }; return }
        if (_ui.value.power.querying) return
        viewModelScope.launch { performWanxiaoQuery(acc) }
    }

    private suspend fun performWanxiaoQuery(account: String) {
        _ui.update { it.copy(power = it.power.copy(account = account, querying = true, message = null)) }
        try {
            val rooms = withContext(Dispatchers.IO) { wanxiaoApi.boundRooms(account) }
            val savedVerify = _ui.value.persisted.lifeSettings.wanxiaoRoomVerify
            val pick = rooms.firstOrNull { it.verify == savedVerify } ?: rooms.singleOrNull()
            if (rooms.isEmpty()) {
                _ui.update { it.copy(power = it.power.copy(querying = false, rooms = emptyList(), meter = null, message = "没有查到该学号绑定的完美校园水电房间。请先在完美校园官方小程序「智能水电」绑定宿舍，或稍后重试。")) }
            } else if (pick != null) {
                _ui.update { it.copy(power = it.power.copy(rooms = rooms)) }
                performWanxiaoMeter(account, pick)
            } else {
                _ui.update { it.copy(power = it.power.copy(querying = false, rooms = rooms, meter = null, message = "该学号绑定了多个水电房间，请选择要查询的宿舍")) }
            }
        } catch (e: Exception) {
            _ui.update { it.copy(power = it.power.copy(querying = false, message = "完美校园查询失败：${e.message?.take(140) ?: "网络异常"}")) }
        }
    }

    fun wanxiaoSelectRoom(room: WanxiaoRoom) {
        val acc = _ui.value.power.account
        if (acc.isBlank() || _ui.value.power.querying) return
        viewModelScope.launch { performWanxiaoMeter(acc, room) }
    }

    private suspend fun performWanxiaoMeter(account: String, room: WanxiaoRoom) {
        _ui.update { it.copy(power = it.power.copy(querying = true, message = null)) }
        try {
            val meter = withContext(Dispatchers.IO) { wanxiaoApi.meter(account, room) }
            _ui.update { state ->
                val now = System.currentTimeMillis()
                val existing = state.persisted.electricityReadings
                val lastAuto = existing.lastOrNull { it.source == "wanxiao" && it.note == meter.roomName }
                val reading = ElectricityReading(id = lastAuto?.id ?: java.util.UUID.randomUUID().toString(), balance = meter.remainingKwh, recordedAt = now, note = meter.roomName, unit = "kWh", source = "wanxiao")
                val sameDay = lastAuto != null && java.time.Instant.ofEpochMilli(lastAuto.recordedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == java.time.LocalDate.now()
                val readings = if (lastAuto != null && sameDay) existing.map { if (it.id == lastAuto.id) reading else it } else existing + reading
                val snapshot = ElectricitySnapshot.fromMeter(meter, now)
                val persisted = state.persisted.copy(
                    electricityReadings = readings,
                    electricitySnapshots = appendElectricitySnapshot(state.persisted.electricitySnapshots, snapshot),
                    lifeSettings = state.persisted.lifeSettings.copy(wanxiaoAccount = account, wanxiaoRoomVerify = meter.roomVerify, wanxiaoRoomName = meter.roomName),
                )
                repo.save(persisted)
                try {
                    SyncStatusStore(getApplication()).recordSuccess(SyncStatusStore.SOURCE_POWER, SyncStatusStore.DEFAULT_LABELS.getValue(SyncStatusStore.SOURCE_POWER), now)
                } catch (_: Exception) {}
                state.copy(persisted = persisted, power = state.power.copy(querying = false, meter = meter, message = null), notice = "完美校园电量已更新：${"%.2f".format(meter.remainingKwh)} 度")
            }
        } catch (e: Exception) {
            try {
                SyncStatusStore(getApplication()).recordFailure(SyncStatusStore.SOURCE_POWER, SyncStatusStore.DEFAULT_LABELS.getValue(SyncStatusStore.SOURCE_POWER), e.message?.take(160)?.ifBlank { "手动查询电表失败，已保留上次数据" } ?: "手动查询电表失败，已保留上次数据")
            } catch (_: Exception) {}
            _ui.update { it.copy(power = it.power.copy(querying = false, message = "查询电表失败：${e.message?.take(140) ?: "网络异常"}")) }
        }
    }

    /** 空调电费查询入口：支持手机号、公众号链接/文本里的手机号、以及 roomId+userId 参数链接。 */
    fun energyQuery(input: String) {
        val t = input.trim()
        if (t.isEmpty()) { _ui.update { it.copy(power = it.power.copy(energyMessage = "请输入空调电费绑定手机号，或粘贴公众号房间链接")) }; return }
        val ru = com.qingmiao.jxau.data.EnergyInputParser.parseRoomAndUser(t)
        val phone = com.qingmiao.jxau.data.EnergyInputParser.parsePhone(t) ?: if (t.length == 11) t.filter(Char::isDigit) else ""
        when {
            !phone.matches(Regex("1\\d{10}")) && ru != null -> { energyQueryByIds(ru.first, ru.second); return }
            phone.matches(Regex("1\\d{10}")) -> { energyQueryPhone(phone); return }
            com.qingmiao.jxau.data.EnergyInputParser.isStudentId(t) -> {
                _ui.update { it.copy(power = it.power.copy(energyMessage = "你输入的是 ${t.length} 位学号（${t.take(6)}…）。空调电费平台绑定的是「手机号」，不支持直接用学号查。请填在「江农智慧能源」公众号绑定的 11 位手机号，或用下方「链接 / ID 直查」；若想免登录查照明电费，请看下方「照明电费」卡片。")) }
                return
            }
            else -> _ui.update { it.copy(power = it.power.copy(energyMessage = "请输入绑定空调电费的 11 位手机号，或粘贴公众号房间链接")) }
        }
    }

    private fun energyQueryPhone(phone: String) {
        if (_ui.value.power.energyBusy) return
        _ui.update { it.copy(power = it.power.copy(energyPhone = phone, energyBusy = true, energyMessage = null)) }
        viewModelScope.launch {
            try {
                val (user, rooms) = withContext(Dispatchers.IO) { energyApi.bind(phone) }
                val savedRoom = _ui.value.persisted.lifeSettings.energyRoomId
                val pick = rooms.firstOrNull { it.roomId == savedRoom } ?: rooms.singleOrNull()
                _ui.update { it.copy(power = it.power.copy(energyUserId = user.userId, energyRooms = rooms)) }
                if (pick != null) performEnergyQuery(phone, pick.roomId, pick) else _ui.update { it.copy(power = it.power.copy(energyBusy = false, energyMessage = "该手机号绑定了 ${rooms.size} 个房间，请点选下方要查询的宿舍")) }
            } catch (e: Exception) {
                _ui.update { it.copy(power = it.power.copy(energyBusy = false, energyMessage = e.message?.take(200) ?: "空调电费查询失败")) }
            }
        }
    }

    fun energyQueryByIds(roomId: String, userId: Int) {
        if (_ui.value.power.energyBusy) return
        _ui.update { it.copy(power = it.power.copy(energyBusy = true, energyMessage = null, energyUserId = userId)) }
        viewModelScope.launch { performEnergyQuery("", roomId, null, forceUserId = userId) }
    }

    fun energyQueryDirectText(text: String) {
        val ru = com.qingmiao.jxau.data.EnergyInputParser.parseRoomAndUser(text)
        if (ru == null) {
            _ui.update { it.copy(power = it.power.copy(energyMessage = "没能从这段文本里识别出 roomId 和 userId。请在「江农智慧能源」公众号打开房间详情页，复制浏览器地址栏或分享链接粘贴进来（形如 …roomId=123&userId=456）。")) }
            return
        }
        energyQueryByIds(ru.first, ru.second)
    }

    fun energySetCostType(costType: Int) {
        val ct = costType.coerceIn(0, 3)
        if (ct == _ui.value.power.energyCostType && _ui.value.power.energy != null) return
        val ls = _ui.value.persisted.lifeSettings
        val saved = ls.copy(energyCostType = ct)
        repo.save(_ui.value.persisted.copy(lifeSettings = saved))
        _ui.update { it.copy(persisted = it.persisted.copy(lifeSettings = saved), power = it.power.copy(energyCostType = ct)) }
        if (ls.energyRoomId.isNotBlank()) energyRefresh()
    }

    fun energySelectRoom(room: EnergyRoom) {
        if (_ui.value.power.energyBusy) return
        viewModelScope.launch { performEnergyQuery(_ui.value.power.energyPhone, room.roomId, room) }
    }

    fun energyRefresh() {
        if (_ui.value.power.energyBusy) return
        val ls = _ui.value.persisted.lifeSettings
        val rid = ls.energyRoomId.ifBlank { _ui.value.power.energy?.roomName?.let { ls.energyRoomId }.orEmpty() }
        if (rid.isBlank()) { energyQuery(_ui.value.power.energyPhone); return }
        val uid = _ui.value.power.energyUserId.takeIf { it > 0 } ?: ls.energyUserId
        if (uid <= 0) {
            val phone = _ui.value.power.energyPhone.ifBlank { ls.energyPhone }
            energyQueryPhone(phone)
            return
        }
        viewModelScope.launch { performEnergyQuery("", rid, null, forceUserId = uid) }
    }

    private suspend fun performEnergyQuery(phone: String, roomId: String, knownRoom: EnergyRoom? = null, forceUserId: Int = 0) {
        val ct = _ui.value.power.energyCostType.coerceIn(0, 3)
        _ui.update { it.copy(power = it.power.copy(energyBusy = true, energyMessage = null)) }
        try {
            val result = withContext(Dispatchers.IO) {
                var uid = forceUserId.takeIf { it > 0 } ?: _ui.value.power.energyUserId
                var rooms = _ui.value.power.energyRooms
                val canDirect = knownRoom != null || (uid > 0 && rooms.none { it.roomId == roomId })
                if (uid <= 0 || (rooms.isEmpty() && knownRoom == null && !canDirect)) {
                    val p = phone.ifBlank { _ui.value.persisted.lifeSettings.energyPhone }
                    val paired = energyApi.bind(p); uid = paired.first.userId; rooms = paired.second
                }
                val room = knownRoom ?: rooms.firstOrNull { it.roomId == roomId }
                    ?: EnergyRoom(roomId, _ui.value.persisted.lifeSettings.energyRoomName.ifBlank { "宿舍 $roomId" }, _ui.value.persisted.lifeSettings.energyRoomName)
                val summary = energyApi.summary(room, uid, ct).let { s ->
                    s.copy(sixMonth = energyApi.sixMonth(room.roomId, uid, ct))
                }
                Triple(uid, rooms, summary)
            }
            _ui.update { state ->
                val now = System.currentTimeMillis()
                val existing = state.persisted.electricityReadings
                val last = existing.lastOrNull { it.source == "energy" && it.note == result.third.roomName }
                val reading = ElectricityReading(id = last?.id ?: java.util.UUID.randomUUID().toString(), balance = result.third.capacityKwh, recordedAt = now, note = result.third.roomName, unit = "kWh", source = "energy")
                val sameDay = last != null && java.time.Instant.ofEpochMilli(last.recordedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == java.time.LocalDate.now()
                val readings = if (last != null && sameDay) existing.map { if (it.id == last.id) reading else it } else existing + reading
                val snapshot = ElectricitySnapshot.fromEnergy(result.third, roomId, now)
                val effectivePhone = phone.ifBlank { state.persisted.lifeSettings.energyPhone }
                val persisted = state.persisted.copy(
                    electricityReadings = readings,
                    electricitySnapshots = appendElectricitySnapshot(state.persisted.electricitySnapshots, snapshot),
                    lifeSettings = state.persisted.lifeSettings.copy(energyPhone = effectivePhone, energyRoomId = roomId, energyRoomName = result.third.roomName, energyUserId = result.first, energyCostType = ct),
                )
                repo.save(persisted)
                state.copy(persisted = persisted, power = state.power.copy(energyBusy = false, energyPhone = effectivePhone, energyCostType = ct, energyUserId = result.first, energyRooms = result.second, energy = result.third, energyMessage = null), notice = "空调电费已更新：${result.third.roomName}")
            }
        } catch (e: Exception) {
            _ui.update { it.copy(power = it.power.copy(energyBusy = false, energyMessage = com.qingmiao.jxau.data.EnergyInputParser.friendlyError(e))) }
        }
    }

    // —— 照明电费（云缴费 6990 免登录四级联选） ——
    fun initLightingDefaults() {
        if (_ui.value.power.lightingAreas.isNotEmpty() || _ui.value.power.lightingBusy) return
        val ls = _ui.value.persisted.lifeSettings
        val binding = lightingStore.binding().let { saved ->
            if (saved.isBound) saved else LightingBinding(
                schoolCode = ls.lightingSchoolCode.ifBlank { "284" },
                payProId = ls.lightingPayProId.ifBlank { "6990" },
                businessType = ls.lightingBusinessType.ifBlank { "2" },
                roomVerify = ls.lightingRoomVerify,
                roomName = ls.lightingRoomName,
            )
        }
        val cachedAreas = lightingStore.cachedNodes("areas_${binding.schoolCode}_${binding.payProId}")
        _ui.update { state ->
            val lastKwh = lightingStore.lastKwh().takeIf { it.isFinite() }
            state.copy(power = state.power.copy(
                lightingBinding = binding,
                lightingAreas = cachedAreas,
                lightingKwh = if (binding.isBound) lastKwh else state.power.lightingKwh,
                lightingUpdatedAt = lightingStore.lastKwhAt(),
            ))
        }
        if (cachedAreas.isEmpty() && binding.roomVerify.isBlank()) lightingLoadAreas(force = false)
    }

    fun lightingLoadAreas(force: Boolean = true) {
        if (_ui.value.power.lightingBusy) return
        val ls = _ui.value.persisted.lifeSettings
        val school = ls.lightingSchoolCode.ifBlank { "284" }
        val pay = ls.lightingPayProId.ifBlank { "6990" }
        val biz = ls.lightingBusinessType.ifBlank { "2" }
        val cacheKey = "areas_${school}_$pay"
        val cached = lightingStore.cachedNodes(cacheKey)
        if (!force && cached.isNotEmpty()) {
            _ui.update { it.copy(power = it.power.copy(lightingAreas = cached, lightingMessage = null)) }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(power = it.power.copy(lightingBusy = true, lightingMessage = if (force) "正在刷新校区列表…" else "正在连接云缴费平台…")) }
            try {
                val list = withContext(Dispatchers.IO) { lightingApi.areas(school, pay, biz) }
                lightingStore.saveNodes(cacheKey, list)
                _ui.update { it.copy(power = it.power.copy(lightingAreas = list, lightingBusy = false, lightingMessage = if (list.isEmpty()) "平台未返回校区列表" else null)) }
            } catch (e: Exception) {
                _ui.update { it.copy(power = it.power.copy(lightingBusy = false, lightingMessage = e.message?.take(180) ?: "照明平台连接失败")) }
            }
        }
    }

    fun lightingSelectArea(area: com.qingmiao.jxau.data.LightingNode, force: Boolean = false) {
        val cur = _ui.value.power.lightingBinding
        val cacheKey = "build_${cur.schoolCode}_${cur.payProId}_${area.id}"
        val cached = lightingStore.cachedNodes(cacheKey)
        _ui.update { it.copy(power = it.power.copy(lightingArea = area, lightingBuild = null, lightingLevel = null, lightingBuildings = if (!force) cached else emptyList(), lightingLevels = emptyList(), lightingRooms = emptyList(), lightingMessage = null)) }
        if (!force && cached.isNotEmpty()) return
        if (_ui.value.power.lightingBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(power = it.power.copy(lightingBusy = true, lightingMessage = "加载「${area.name}」楼栋中…")) }
            try {
                val list = withContext(Dispatchers.IO) { lightingApi.buildings(cur.schoolCode, cur.payProId, area.id, cur.businessType) }
                lightingStore.saveNodes(cacheKey, list)
                _ui.update { it.copy(power = it.power.copy(lightingBuildings = list, lightingBusy = false, lightingMessage = null)) }
            } catch (e: Exception) {
                _ui.update { it.copy(power = it.power.copy(lightingBusy = false, lightingMessage = e.message?.take(180) ?: "楼栋加载失败")) }
            }
        }
    }

    fun lightingSelectBuilding(build: com.qingmiao.jxau.data.LightingNode, force: Boolean = false) {
        val cur = _ui.value.power.lightingBinding
        val areaId = _ui.value.power.lightingArea?.id ?: return
        val cacheKey = "lvl_${cur.schoolCode}_${cur.payProId}_${areaId}_${build.id}"
        val cached = lightingStore.cachedNodes(cacheKey)
        _ui.update { it.copy(power = it.power.copy(lightingBuild = build, lightingLevel = null, lightingLevels = if (!force) cached else emptyList(), lightingRooms = emptyList(), lightingMessage = null)) }
        if (!force && cached.isNotEmpty()) return
        if (_ui.value.power.lightingBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(power = it.power.copy(lightingBusy = true, lightingMessage = "加载「${build.name}」楼层中…")) }
            try {
                val list = withContext(Dispatchers.IO) { lightingApi.levels(cur.schoolCode, cur.payProId, areaId, build.id, cur.businessType) }
                lightingStore.saveNodes(cacheKey, list)
                _ui.update { it.copy(power = it.power.copy(lightingLevels = list, lightingBusy = false, lightingMessage = null)) }
            } catch (e: Exception) {
                _ui.update { it.copy(power = it.power.copy(lightingBusy = false, lightingMessage = e.message?.take(180) ?: "楼层加载失败")) }
            }
        }
    }

    fun lightingSelectLevel(level: com.qingmiao.jxau.data.LightingNode, force: Boolean = false) {
        val cur = _ui.value.power.lightingBinding
        val areaId = _ui.value.power.lightingArea?.id ?: return
        val buildId = _ui.value.power.lightingBuild?.id ?: return
        val cacheKey = "room_${cur.schoolCode}_${cur.payProId}_${areaId}_${buildId}_${level.id}"
        val cached = lightingStore.cachedNodes(cacheKey)
        _ui.update { it.copy(power = it.power.copy(lightingLevel = level, lightingRooms = if (!force) cached else emptyList(), lightingMessage = null)) }
        if (!force && cached.isNotEmpty()) return
        if (_ui.value.power.lightingBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(power = it.power.copy(lightingBusy = true, lightingMessage = "加载「${level.name}」房间中…")) }
            try {
                val list = withContext(Dispatchers.IO) { lightingApi.rooms(cur.schoolCode, cur.payProId, areaId, buildId, level.id, cur.businessType) }
                lightingStore.saveNodes(cacheKey, list)
                _ui.update { it.copy(power = it.power.copy(lightingRooms = list, lightingBusy = false, lightingMessage = null)) }
            } catch (e: Exception) {
                _ui.update { it.copy(power = it.power.copy(lightingBusy = false, lightingMessage = e.message?.take(180) ?: "房间加载失败")) }
            }
        }
    }

    fun lightingSelectRoom(room: com.qingmiao.jxau.data.LightingNode) {
        val p = _ui.value.power
        val a = p.lightingArea
        val b = p.lightingBuild
        val lv = p.lightingLevel
        val prev = p.lightingBinding
        val binding = LightingBinding(
            schoolCode = prev.schoolCode,
            payProId = prev.payProId,
            businessType = prev.businessType,
            roomVerify = room.id,
            areaId = a?.id.orEmpty(),
            buildId = b?.id.orEmpty(),
            levelId = lv?.id.orEmpty(),
            areaName = a?.name.orEmpty(),
            buildName = b?.name.orEmpty(),
            levelName = lv?.name.orEmpty(),
            roomName = room.name,
        )
        lightingStore.saveBinding(binding)
        performLightingPersistAndQuery(binding)
    }

    /** 粘贴云缴费缴费链接或「schoolCode payProId roomverify」参数文本直接绑定查询。 */
    fun lightingParseLink(text: String) {
        val parsed = com.qingmiao.jxau.data.CloudLightingParser.parseLinkOrParams(text)
        if (parsed == null) {
            _ui.update { it.copy(power = it.power.copy(lightingMessage = "没能识别链接参数。可粘贴完美校园「学生照明用电缴费」页面链接（含 payProId / schoolcode），或直接四级点选上方校区楼栋。")) }
            return
        }
        if (parsed.payProId == com.qingmiao.jxau.data.LightingBinding.DEFAULT_AIRCON_PROJECT) {
            _ui.update { it.copy(power = it.power.copy(lightingMessage = "识别到项目 6946 是「学生空调用电缴费」，请切到「空调电费」页粘贴此链接")) }
            return
        }
        if (parsed.roomVerify.isNotBlank()) {
            val binding = _ui.value.power.lightingBinding.copy(schoolCode = parsed.schoolCode, payProId = parsed.payProId, businessType = parsed.businessType, roomVerify = parsed.roomVerify, roomName = _ui.value.power.lightingBinding.roomName.ifBlank { "房间 ${parsed.roomVerify}" })
            lightingStore.saveBinding(binding)
            performLightingPersistAndQuery(binding)
        } else {
            val saved = _ui.value.persisted.lifeSettings.copy(lightingSchoolCode = parsed.schoolCode, lightingPayProId = parsed.payProId, lightingBusinessType = parsed.businessType)
            repo.save(_ui.value.persisted.copy(lifeSettings = saved))
            _ui.update { it.copy(persisted = it.persisted.copy(lifeSettings = saved), power = it.power.copy(lightingAreas = emptyList(), lightingArea = null, lightingBuild = null, lightingLevel = null, lightingBuildings = emptyList(), lightingLevels = emptyList(), lightingRooms = emptyList(), lightingBinding = it.power.lightingBinding.copy(schoolCode = parsed.schoolCode, payProId = parsed.payProId, businessType = parsed.businessType), lightingMessage = "已识别项目编号 ${parsed.payProId}（学校 ${parsed.schoolCode}），请重新选择校区和房间")) }
            lightingLoadAreas(force = true)
        }
    }

    fun lightingRefresh() {
        val b = _ui.value.power.lightingBinding.let { cur ->
            if (cur.isBound) cur else cur.copy(roomVerify = _ui.value.persisted.lifeSettings.lightingRoomVerify, roomName = _ui.value.persisted.lifeSettings.lightingRoomName)
        }
        if (!b.isBound) {
            _ui.update { it.copy(power = it.power.copy(lightingMessage = "请先按「校区 → 楼栋 → 楼层 → 房间」点选绑定宿舍后查询")) }
            return
        }
        performLightingPersistAndQuery(b)
    }

    private fun performLightingPersistAndQuery(binding: LightingBinding) {
        if (_ui.value.power.lightingBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(power = it.power.copy(lightingBusy = true, lightingMessage = "正在查询照明电量…", lightingBinding = binding)) }
            try {
                val bLocal: LightingBinding = binding
                val r = withContext(Dispatchers.IO) { lightingApi.query(bLocal.roomVerify, bLocal.schoolCode, bLocal.payProId, bLocal.businessType) }
                val now = System.currentTimeMillis()
                lightingStore.saveLastKwh(r.remainingKwh, now)
                _ui.update { state ->
                    val ls = state.persisted.lifeSettings.copy(
                        lightingRoomVerify = bLocal.roomVerify,
                        lightingRoomName = bLocal.roomName,
                        lightingPathLabel = bLocal.fullLabel,
                        lightingSchoolCode = bLocal.schoolCode,
                        lightingPayProId = bLocal.payProId,
                        lightingBusinessType = bLocal.businessType,
                    )
                    val note = bLocal.fullLabel.ifBlank { "照明电费" }
                    val existing = state.persisted.electricityReadings
                    val last = existing.lastOrNull { it.source == "lighting" && it.note == note }
                    val reading = ElectricityReading(id = last?.id ?: java.util.UUID.randomUUID().toString(), balance = r.remainingKwh, recordedAt = now, note = note, unit = "kWh", source = "lighting")
                    val sameDay = last != null && java.time.Instant.ofEpochMilli(last.recordedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == java.time.LocalDate.now()
                    val readings = if (last != null && sameDay) existing.map { if (it.id == last.id) reading else it } else existing + reading
                    val snapshot = ElectricitySnapshot(
                        source = "lighting",
                        roomKey = bLocal.roomVerify,
                        roomName = bLocal.roomName.ifBlank { note },
                        remainingKwh = r.remainingKwh,
                        capturedAt = now,
                    )
                    val persisted = state.persisted.copy(
                        lifeSettings = ls,
                        electricityReadings = readings,
                        electricitySnapshots = appendElectricitySnapshot(state.persisted.electricitySnapshots, snapshot),
                    )
                    repo.save(persisted)
                    state.copy(
                        persisted = persisted,
                        power = state.power.copy(lightingBusy = false, lightingBinding = bLocal, lightingKwh = r.remainingKwh, lightingUpdatedAt = now, lightingMessage = null),
                        notice = "照明电费已更新：${bLocal.roomName} 剩 ${"%.2f".format(r.remainingKwh)} 度",
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(power = it.power.copy(lightingBusy = false, lightingMessage = e.message?.take(180) ?: "照明查询失败")) }
            }
        }
    }

    // —— 空调电费（云缴费 6946 免登录四级联选，与照明共享同一个网关节流器） ——
    fun initAirconDefaults() {
        if (_ui.value.power.airconAreas.isNotEmpty() || _ui.value.power.airconBusy) return
        val ls = _ui.value.persisted.lifeSettings
        val binding = airconStore.binding().let { saved ->
            if (saved.isBound) saved else com.qingmiao.jxau.data.LightingBinding.defaultAircon().copy(
                schoolCode = ls.cloudAirconSchoolCode.ifBlank { "284" },
                payProId = ls.cloudAirconPayProId.ifBlank { com.qingmiao.jxau.data.LightingBinding.DEFAULT_AIRCON_PROJECT },
                businessType = ls.cloudAirconBusinessType.ifBlank { "2" },
                roomVerify = ls.cloudAirconRoomVerify,
                roomName = ls.cloudAirconRoomName,
            )
        }
        val cachedAreas = airconStore.cachedNodes("areas_${binding.schoolCode}_${binding.payProId}")
        _ui.update { state ->
            val lastKwh = airconStore.lastKwh().takeIf { it.isFinite() }
            state.copy(power = state.power.copy(
                airconBinding = binding,
                airconAreas = cachedAreas,
                airconKwh = if (binding.isBound) lastKwh else state.power.airconKwh,
                airconUpdatedAt = airconStore.lastKwhAt(),
            ))
        }
        if (cachedAreas.isEmpty() && binding.roomVerify.isBlank()) airconLoadAreas(force = false)
    }

    fun airconLoadAreas(force: Boolean = true) {
        if (_ui.value.power.airconBusy) return
        val b0 = _ui.value.power.airconBinding
        val school = b0.schoolCode.ifBlank { "284" }
        val pay = b0.payProId.ifBlank { com.qingmiao.jxau.data.LightingBinding.DEFAULT_AIRCON_PROJECT }
        val biz = b0.businessType.ifBlank { "2" }
        val cacheKey = "areas_${school}_$pay"
        val cached = airconStore.cachedNodes(cacheKey)
        if (!force && cached.isNotEmpty()) {
            _ui.update { it.copy(power = it.power.copy(airconAreas = cached, airconMessage = null)) }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(power = it.power.copy(airconBusy = true, airconMessage = if (force) "正在刷新空调校区列表…" else "正在连接云缴费平台…")) }
            try {
                val list = withContext(Dispatchers.IO) { lightingApi.areas(school, pay, biz) }
                airconStore.saveNodes(cacheKey, list)
                _ui.update { it.copy(power = it.power.copy(airconAreas = list, airconBusy = false, airconMessage = if (list.isEmpty()) "平台未返回空调校区列表" else null)) }
            } catch (e: Exception) {
                _ui.update { it.copy(power = it.power.copy(airconBusy = false, airconMessage = e.message?.take(180) ?: "空调平台连接失败")) }
            }
        }
    }

    fun airconSelectArea(area: com.qingmiao.jxau.data.LightingNode, force: Boolean = false) {
        val cur = _ui.value.power.airconBinding
        val cacheKey = "build_${cur.schoolCode}_${cur.payProId}_${area.id}"
        val cached = airconStore.cachedNodes(cacheKey)
        _ui.update { it.copy(power = it.power.copy(airconArea = area, airconBuild = null, airconLevel = null, airconBuildings = if (!force) cached else emptyList(), airconLevels = emptyList(), airconRooms = emptyList(), airconMessage = null)) }
        if (!force && cached.isNotEmpty()) return
        if (_ui.value.power.airconBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(power = it.power.copy(airconBusy = true, airconMessage = "加载「${area.name}」楼栋中…")) }
            try {
                val list = withContext(Dispatchers.IO) { lightingApi.buildings(cur.schoolCode, cur.payProId, area.id, cur.businessType) }
                airconStore.saveNodes(cacheKey, list)
                _ui.update { it.copy(power = it.power.copy(airconBuildings = list, airconBusy = false, airconMessage = null)) }
            } catch (e: Exception) {
                _ui.update { it.copy(power = it.power.copy(airconBusy = false, airconMessage = e.message?.take(180) ?: "楼栋加载失败")) }
            }
        }
    }

    fun airconSelectBuilding(build: com.qingmiao.jxau.data.LightingNode, force: Boolean = false) {
        val cur = _ui.value.power.airconBinding
        val areaId = _ui.value.power.airconArea?.id ?: return
        val cacheKey = "lvl_${cur.schoolCode}_${cur.payProId}_${areaId}_${build.id}"
        val cached = airconStore.cachedNodes(cacheKey)
        _ui.update { it.copy(power = it.power.copy(airconBuild = build, airconLevel = null, airconLevels = if (!force) cached else emptyList(), airconRooms = emptyList(), airconMessage = null)) }
        if (!force && cached.isNotEmpty()) return
        if (_ui.value.power.airconBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(power = it.power.copy(airconBusy = true, airconMessage = "加载「${build.name}」楼层中…")) }
            try {
                val list = withContext(Dispatchers.IO) { lightingApi.levels(cur.schoolCode, cur.payProId, areaId, build.id, cur.businessType) }
                airconStore.saveNodes(cacheKey, list)
                _ui.update { it.copy(power = it.power.copy(airconLevels = list, airconBusy = false, airconMessage = null)) }
            } catch (e: Exception) {
                _ui.update { it.copy(power = it.power.copy(airconBusy = false, airconMessage = e.message?.take(180) ?: "楼层加载失败")) }
            }
        }
    }

    fun airconSelectLevel(level: com.qingmiao.jxau.data.LightingNode, force: Boolean = false) {
        val cur = _ui.value.power.airconBinding
        val areaId = _ui.value.power.airconArea?.id ?: return
        val buildId = _ui.value.power.airconBuild?.id ?: return
        val cacheKey = "room_${cur.schoolCode}_${cur.payProId}_${areaId}_${buildId}_${level.id}"
        val cached = airconStore.cachedNodes(cacheKey)
        _ui.update { it.copy(power = it.power.copy(airconLevel = level, airconRooms = if (!force) cached else emptyList(), airconMessage = null)) }
        if (!force && cached.isNotEmpty()) return
        if (_ui.value.power.airconBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(power = it.power.copy(airconBusy = true, airconMessage = "加载「${level.name}」房间中…")) }
            try {
                val list = withContext(Dispatchers.IO) { lightingApi.rooms(cur.schoolCode, cur.payProId, areaId, buildId, level.id, cur.businessType) }
                airconStore.saveNodes(cacheKey, list)
                _ui.update { it.copy(power = it.power.copy(airconRooms = list, airconBusy = false, airconMessage = null)) }
            } catch (e: Exception) {
                _ui.update { it.copy(power = it.power.copy(airconBusy = false, airconMessage = e.message?.take(180) ?: "房间加载失败")) }
            }
        }
    }

    fun airconSelectRoom(room: com.qingmiao.jxau.data.LightingNode) {
        val p = _ui.value.power
        val a = p.airconArea
        val b = p.airconBuild
        val lv = p.airconLevel
        val prev = p.airconBinding
        val binding = com.qingmiao.jxau.data.LightingBinding(
            schoolCode = prev.schoolCode,
            payProId = prev.payProId,
            businessType = prev.businessType,
            roomVerify = room.id,
            areaId = a?.id.orEmpty(),
            buildId = b?.id.orEmpty(),
            levelId = lv?.id.orEmpty(),
            areaName = a?.name.orEmpty(),
            buildName = b?.name.orEmpty(),
            levelName = lv?.name.orEmpty(),
            roomName = room.name,
        )
        airconStore.saveBinding(binding)
        performAirconPersistAndQuery(binding)
    }

    /** 粘贴云缴费空调缴费链接或「schoolCode payProId roomverify」参数文本直接绑定查询。 */
    fun airconParseLink(text: String) {
        val parsed = com.qingmiao.jxau.data.CloudLightingParser.parseLinkOrParams(text)
        if (parsed == null) {
            _ui.update { it.copy(power = it.power.copy(airconMessage = "没能识别链接参数。可粘贴完美校园「学生空调用电缴费」页面链接（含 payProId=6946 / schoolcode / roomverify），或直接四级点选上方校区楼栋。")) }
            return
        }
        if (parsed.payProId == com.qingmiao.jxau.data.LightingBinding.DEFAULT_LIGHTING_PROJECT) {
            _ui.update { it.copy(power = it.power.copy(airconMessage = "识别到项目 6990 是「学生照明用电缴费」，请切到「照明电费」页粘贴此链接")) }
            return
        }
        if (parsed.roomVerify.isNotBlank()) {
            val cur = _ui.value.power.airconBinding
            val binding = cur.copy(
                schoolCode = parsed.schoolCode,
                payProId = parsed.payProId,
                businessType = parsed.businessType,
                roomVerify = parsed.roomVerify,
                roomName = cur.roomName.ifBlank { "房间 ${parsed.roomVerify}" },
            )
            airconStore.saveBinding(binding)
            performAirconPersistAndQuery(binding)
        } else {
            val saved = _ui.value.persisted.lifeSettings.copy(
                cloudAirconSchoolCode = parsed.schoolCode,
                cloudAirconPayProId = parsed.payProId,
                cloudAirconBusinessType = parsed.businessType,
            )
            repo.save(_ui.value.persisted.copy(lifeSettings = saved))
            _ui.update { it.copy(
                persisted = it.persisted.copy(lifeSettings = saved),
                power = it.power.copy(
                    airconAreas = emptyList(), airconArea = null, airconBuild = null, airconLevel = null,
                    airconBuildings = emptyList(), airconLevels = emptyList(), airconRooms = emptyList(),
                    airconBinding = it.power.airconBinding.copy(schoolCode = parsed.schoolCode, payProId = parsed.payProId, businessType = parsed.businessType),
                    airconMessage = "已识别项目编号 ${parsed.payProId}（学校 ${parsed.schoolCode}），请重新选择校区和房间",
                ),
            ) }
            airconLoadAreas(force = true)
        }
    }

    fun airconRefresh() {
        val b = _ui.value.power.airconBinding.let { cur ->
            if (cur.isBound) cur else cur.copy(
                roomVerify = _ui.value.persisted.lifeSettings.cloudAirconRoomVerify,
                roomName = _ui.value.persisted.lifeSettings.cloudAirconRoomName,
            )
        }
        if (!b.isBound) {
            _ui.update { it.copy(power = it.power.copy(airconMessage = "请先按「校区 → 楼栋 → 楼层 → 房间」点选绑定宿舍空调电表后查询")) }
            return
        }
        performAirconPersistAndQuery(b)
    }

    private fun performAirconPersistAndQuery(binding: com.qingmiao.jxau.data.LightingBinding) {
        if (_ui.value.power.airconBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(power = it.power.copy(airconBusy = true, airconMessage = "正在查询空调电量…", airconBinding = binding)) }
            try {
                val r = withContext(Dispatchers.IO) { lightingApi.query(binding.roomVerify, binding.schoolCode, binding.payProId, binding.businessType) }
                val now = System.currentTimeMillis()
                applyCloudQueryResult(binding, r.remainingKwh, CLOUD_AIRCON_SOURCE, now)
                _ui.update { it.copy(notice = "空调电费已更新：${binding.roomName} 剩 ${"%.2f".format(r.remainingKwh)} 度") }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _ui.update { it.copy(power = it.power.copy(airconBusy = false, airconMessage = e.message?.take(180) ?: "空调查询失败")) }
            }
        }
    }

    /** 把云缴费（照明 6990 / 空调 6946）成功读数写入读数记录与快照，并按 source 隔离持久化。 */
    private fun applyCloudQueryResult(
        binding: com.qingmiao.jxau.data.LightingBinding,
        remainingKwh: Double,
        source: String,
        now: Long,
    ) {
        val isAircon = source == CLOUD_AIRCON_SOURCE
        if (isAircon) airconStore.saveLastKwh(remainingKwh, now) else lightingStore.saveLastKwh(remainingKwh, now)
        _ui.update { state ->
            val s = state.persisted
            val ls = if (isAircon) s.lifeSettings.copy(
                cloudAirconRoomVerify = binding.roomVerify,
                cloudAirconRoomName = binding.roomName,
                cloudAirconPathLabel = binding.fullLabel,
                cloudAirconSchoolCode = binding.schoolCode,
                cloudAirconPayProId = binding.payProId,
                cloudAirconBusinessType = binding.businessType,
            ) else s.lifeSettings.copy(
                lightingRoomVerify = binding.roomVerify,
                lightingRoomName = binding.roomName,
                lightingPathLabel = binding.fullLabel,
                lightingSchoolCode = binding.schoolCode,
                lightingPayProId = binding.payProId,
                lightingBusinessType = binding.businessType,
            )
            val note = binding.fullLabel.ifBlank { if (isAircon) "空调电费" else "照明电费" }
            val existing = s.electricityReadings
            val last = existing.lastOrNull { it.source == source && it.note == note }
            val reading = ElectricityReading(
                id = last?.id ?: java.util.UUID.randomUUID().toString(),
                balance = remainingKwh,
                recordedAt = now,
                note = note,
                unit = "kWh",
                source = source,
            )
            val sameDay = last != null && java.time.Instant.ofEpochMilli(last.recordedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == java.time.LocalDate.now()
            val readings = if (last != null && sameDay) existing.map { if (it.id == last.id) reading else it } else existing + reading
            val snapshot = ElectricitySnapshot(
                source = source,
                roomKey = binding.roomVerify,
                roomName = binding.roomName.ifBlank { note },
                remainingKwh = remainingKwh,
                capturedAt = now,
            )
            val persisted = s.copy(
                lifeSettings = ls,
                electricityReadings = readings,
                electricitySnapshots = appendElectricitySnapshot(s.electricitySnapshots, snapshot),
            )
            repo.save(persisted)
            val power = if (isAircon) {
                state.power.copy(airconBusy = false, airconBinding = binding, airconKwh = remainingKwh, airconUpdatedAt = now, airconMessage = null)
            } else {
                state.power.copy(lightingBusy = false, lightingBinding = binding, lightingKwh = remainingKwh, lightingUpdatedAt = now, lightingMessage = null)
            }
            state.copy(persisted = persisted, power = power)
        }
    }

    /** 双电表一键刷新：依次刷新已绑定的空调（6946）与照明（6990），共用 2.5s 网关节流。 */
    fun cloudRefreshAll() {
        if (_ui.value.power.cloudRefreshing) return
        val ls = _ui.value.persisted.lifeSettings
        val p = _ui.value.power
        val airconBound = p.airconBinding.isBound || ls.cloudAirconRoomVerify.isNotBlank()
        val lightingBound = p.lightingBinding.isBound || ls.lightingRoomVerify.isNotBlank()
        if (!airconBound && !lightingBound) {
            _ui.update { it.copy(notice = "还没有绑定宿舍电表：请在「空调电费」或「照明电费」页按校区 → 楼栋 → 楼层 → 房间点选绑定") }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(power = it.power.copy(cloudRefreshing = true), notice = null) }
            val parts = mutableListOf<String>()
            val errors = mutableListOf<String>()
            try {
                if (airconBound) {
                    val p2 = _ui.value.power
                    val b = p2.airconBinding.takeIf { it.isBound } ?: p2.airconBinding.copy(
                        roomVerify = ls.cloudAirconRoomVerify,
                        roomName = ls.cloudAirconRoomName,
                    )
                    try {
                        val r = withContext(Dispatchers.IO) { lightingApi.query(b.roomVerify, b.schoolCode, b.payProId, b.businessType) }
                        applyCloudQueryResult(b, r.remainingKwh, CLOUD_AIRCON_SOURCE, System.currentTimeMillis())
                        parts += "空调 ${"%.2f".format(r.remainingKwh)} 度"
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        _ui.update { it.copy(power = it.power.copy(airconMessage = e.message?.take(180) ?: "空调查询失败")) }
                        errors += "空调：${e.message?.take(120) ?: "查询失败"}"
                    }
                }
                if (lightingBound) {
                    val p2 = _ui.value.power
                    val b = p2.lightingBinding.takeIf { it.isBound } ?: p2.lightingBinding.copy(
                        roomVerify = ls.lightingRoomVerify,
                        roomName = ls.lightingRoomName,
                    )
                    try {
                        val r = withContext(Dispatchers.IO) { lightingApi.query(b.roomVerify, b.schoolCode, b.payProId, b.businessType) }
                        applyCloudQueryResult(b, r.remainingKwh, CLOUD_SOURCE_LIGHTING, System.currentTimeMillis())
                        parts += "照明 ${"%.2f".format(r.remainingKwh)} 度"
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        _ui.update { it.copy(power = it.power.copy(lightingMessage = e.message?.take(180) ?: "照明查询失败")) }
                        errors += "照明：${e.message?.take(120) ?: "查询失败"}"
                    }
                }
            } finally {
                _ui.update { it.copy(power = it.power.copy(cloudRefreshing = false)) }
            }
            val ok = if (parts.isNotEmpty()) "已刷新 " + parts.joinToString(" · ") else ""
            val err = if (errors.isNotEmpty()) "（${errors.joinToString("；")}）" else ""
            _ui.update { it.copy(notice = (ok + err).ifBlank { "刷新未完成" }) }
        }
    }

    fun exportBackup(): String = _ui.value.persisted.toJson().toString(2)

    fun xxtSetPhone(value: String) { _ui.update { it.copy(xxt = it.xxt.copy(phone = value.filter(Char::isDigit).take(11), error = null)) } }

    fun xxtLoginSms(code: String) {
        val phone = _ui.value.xxt.phone
        if (!phone.matches(Regex("1\\d{10}"))) { _ui.update { it.copy(xxt = it.xxt.copy(error = "请输入学习通绑定手机号")) }; return }
        if (code.trim().length < 4) { _ui.update { it.copy(xxt = it.xxt.copy(error = "请输入学习通短信验证码")) }; return }
        if (_ui.value.xxt.loading) return
        _ui.update { it.copy(xxt = it.xxt.copy(loading = true, error = null)) }
        viewModelScope.launch {
            try {
                val api = XuexitongApi()
                val ok = withContext(Dispatchers.IO) { api.loginSms(phone, code.trim()) }
                if (!ok) { _ui.update { it.copy(xxt = it.xxt.copy(loading = false, error = "学习通验证码无效或已过期，请在官方 App 重新获取")) }; return@launch }
                xxtApi = api; xxtStore.save(api.cookies)
                val works = withContext(Dispatchers.IO) { api.fetchWorks() }
                _ui.update { it.copy(xxt = it.xxt.copy(loggedIn = true, loading = false, works = works, error = null), notice = "学习通已连接，读取到 ${works.size} 条作业") }
            } catch (e: Exception) { _ui.update { it.copy(xxt = it.xxt.copy(loading = false, error = e.message?.take(120) ?: "学习通登录失败")) } }
        }
    }

    fun xxtRefresh() {
        val api = xxtApi ?: return
        if (_ui.value.xxt.loading) return
        _ui.update { it.copy(xxt = it.xxt.copy(loading = true, error = null)) }
        viewModelScope.launch {
            try {
                val works = withContext(Dispatchers.IO) { api.fetchWorks() }
                xxtStore.save(api.cookies)
                _ui.update { it.copy(xxt = it.xxt.copy(loggedIn = true, loading = false, works = works, error = null), notice = "学习通作业已更新") }
            } catch (e: Exception) { _ui.update { it.copy(xxt = it.xxt.copy(loading = false, error = e.message?.take(120) ?: "作业读取失败")) } }
        }
    }

    fun xxtLogout() {
        xxtApi = null; xxtStore.clear(); _ui.update { it.copy(xxt = XxtUi(), notice = "已退出学习通并清除本机会话") }
    }

    /** 按指定日历日期 + 节次区间直接查询空教室（自动处理校历周次、调休补课与假期提示）。 */
    fun queryClassroomsByDate(
        dateIso: String,
        start: Int,
        end: Int,
        autoAdjust: Boolean = true,
        weeksInput: String = "",
        selectedBuildings: Set<String> = emptySet(),
    ) {
        val date = com.qingmiao.jxau.data.ClassroomDateQuery.parseIsoDate(dateIso)
        if (date == null) {
            _ui.update { it.copy(classrooms = it.classrooms.copy(error = "日期格式不正确，请重新选择日期")) }
            return
        }
        val cur = _ui.value
        if (start !in 1..12 || end !in start..12) {
            _ui.update { it.copy(classrooms = it.classrooms.copy(error = "请选择有效的节次区间")) }
            return
        }
        val hs = runCatching { com.qingmiao.jxau.data.HolidayAdjustStore(getApplication()) }.getOrNull()
        val rules = if (hs?.enabled == true) hs.rules() else emptyMap()
        val wOverrides = if (hs?.enabled == true) hs.weekOverrides() else emptyMap()
        val skipBreaks = hs?.enabled == true && hs.skipOfficialBreaks
        val plan = com.qingmiao.jxau.data.ClassroomDateQuery.plan(
            date = date,
            startPeriod = start,
            endPeriod = end,
            settings = cur.persisted.settings,
            fallbackWeek = cur.persisted.semester.currentWeek,
            holidayRules = rules,
            weekOverrides = wOverrides,
            skipOfficialBreaks = skipBreaks,
            autoAdjust = autoAdjust,
        )
        val totalWeeks = cur.persisted.settings.totalWeeks.coerceIn(1, ClassroomLogic.MAX_WEEKS)
        val effWeeksInput = weeksInput.ifBlank { plan.week.coerceIn(1, totalWeeks).toString() }
        val timeLabel = com.qingmiao.jxau.data.ClassroomDateQuery.periodRangeText(start, end, cur.persisted.settings.periodTimes)
        val label = "${plan.summary} · $timeLabel"
        queryEmptyClassrooms(
            day = plan.queryDay,
            start = start,
            end = end,
            weeksInput = effWeeksInput,
            selectedBuildings = selectedBuildings,
            dateQueryLabel = label,
            weekSourceLabel = if (weeksInput.isBlank()) "所选日期自动校历周次" else null,
        )
    }

    fun queryEmptyClassrooms(
        day: Int,
        start: Int,
        end: Int,
        weeksInput: String = "",
        selectedBuildings: Set<String> = emptySet(),
        dateQueryLabel: String = "",
        weekSourceLabel: String? = null,
    ) {
        val cur = _ui.value
        if (cur.classrooms.loading) return
        if (cur.persisted.isDemo) { _ui.update { it.copy(classrooms = it.classrooms.copy(error = "当前是演示数据，请先登录真实教务账号")) }; return }
        val sem = cur.persisted.semester
        if (day !in 1..7 || start !in 1..12 || end !in start..12) { _ui.update { it.copy(classrooms = it.classrooms.copy(error = "请选择有效的星期和节次")) }; return }

        val totalWeeks = cur.persisted.settings.totalWeeks.coerceIn(1, ClassroomLogic.MAX_WEEKS)
        // 默认跟随本地校历校准后的当前周，而不是教务返回的学期静态周次（教务 currentWeek 在调休/过期后常不准）。
        val currentWeek = DateUtils.currentWeek(cur.persisted.settings, sem.currentWeek).coerceIn(1, totalWeeks)
        val targetWeeks: Set<Int>
        val firstWeek: Int
        val lastWeek: Int
        when (val parsed = ClassroomLogic.parseWeekExpression(weeksInput, totalWeeks)) {
            is ClassroomLogic.WeekParse.Error -> {
                _ui.update { it.copy(classrooms = it.classrooms.copy(loading = false, error = parsed.message)) }
                return
            }
            is ClassroomLogic.WeekParse.Ok -> {
                val set = parsed.weeks ?: setOf(currentWeek)
                targetWeeks = set
                firstWeek = set.minOrNull() ?: currentWeek
                lastWeek = set.maxOrNull() ?: currentWeek
            }
        }
        val sourceLabel = weekSourceLabel ?: (if (weeksInput.isBlank()) "校历校准当前周" else "手动指定周次")
        val weekLabel = ClassroomLogic.weekCheckMessage(firstWeek, lastWeek, totalWeeks, sourceLabel) +
            (if (targetWeeks.size > 1 && lastWeek - firstWeek + 1 != targetWeeks.size) "（非连续周，每一周均需无课）" else "")

        _ui.update {
            it.copy(classrooms = it.classrooms.copy(
                loading = true, error = null, day = day, start = start, end = end,
                week = firstWeek, endWeek = lastWeek, weekLabel = weekLabel, dateQueryLabel = dateQueryLabel,
                progressText = "正在连接教务并读取教室树…",
                selectedBuildings = selectedBuildings.filter { b -> b.isNotBlank() },
            ))
        }
        viewModelScope.launch {
            try {
                val cacheStore = com.qingmiao.jxau.data.ClassroomCacheStore(getApplication<android.app.Application>())
                val session = withContext(Dispatchers.IO) {
                    runCatching { repo.classroomSession() }
                }.getOrNull()
                if (session == null) {
                    _ui.update { it.copy(classrooms = it.classrooms.copy(loading = false, progressText = "", error = "教务登录已失效或未登录，请先在「我的 → 登录教务」重新登录后再试（本页筛选条件已保留）")) }
                    return@launch
                }
                var lastProgressEmit = 0L
                val fetched = try {
                    withContext(Dispatchers.IO) {
                        classroomApi.fetchRoomSlots(
                            session.first, session.second, sem.currentXq,
                            selectedBuildings = selectedBuildings,
                            cache = cacheStore,
                            timeBudgetMs = 150_000L,
                            maxParallel = 6,
                        ) { done, total ->
                            val nowMs = System.currentTimeMillis()
                            if (done == total || nowMs - lastProgressEmit > 450L) {
                                lastProgressEmit = nowMs
                                _ui.update { st ->
                                    st.copy(classrooms = st.classrooms.copy(
                                        progressText = "正在拉取教室课表 $done / $total 间…（已自动缓存，下次秒出）",
                                    ))
                                }
                            }
                        }
                    }
                } catch (e: com.qingmiao.jxau.data.ClassroomSessionException) {
                    _ui.update { it.copy(classrooms = it.classrooms.copy(loading = false, progressText = "", error = "教务登录已过期，请先在「我的 → 登录教务」重新登录后再试（本页筛选条件已保留）")) }
                    return@launch
                }
                val persistedNow = _ui.value.persisted
                val eval = ClassroomLogic.evaluate(
                    roomSlots = fetched.roomSlots,
                    treeNodes = fetched.treeNodes,
                    day = day, start = start, end = end,
                    targetWeeks = targetWeeks,
                    selectedBuildings = selectedBuildings,
                    favoritesBuildings = persistedNow.favoriteBuildings,
                    maxRooms = Int.MAX_VALUE,
                    roomBuildings = fetched.roomBuildings,
                    allBuildings = fetched.buildings,
                )
                val orderedAll = ClassroomLogic.orderEmptyRooms(
                    eval.rooms.filterNot { it.occupied }.map { it.name },
                    persistedNow.favoriteRooms,
                    persistedNow.favoriteBuildings,
                    fetched.roomBuildings,
                )
                val ordered = orderedAll.take(500)
                _ui.update { state ->
                    val mergedBuildings = (fetched.buildings + state.classrooms.availableBuildings).distinct()
                    val sortedBuildings = ClassroomLogic.sortBuildings(mergedBuildings, persistedNow.favoriteBuildings)
                    val partialNote = if (fetched.partial) " · 部分教室暂未拉完，再次查询可继续补齐" else ""
                    state.copy(
                        classrooms = state.classrooms.copy(
                            loading = false, queried = true, emptyRooms = ordered, checked = eval.totalMatched,
                            truncated = orderedAll.size > ordered.size, availableBuildings = sortedBuildings,
                            selectedBuildings = selectedBuildings.filter { b -> b.isNotBlank() },
                            roomBuildings = fetched.roomBuildings,
                            progressText = "",
                            partial = fetched.partial,
                            term = fetched.term,
                            lastFetchedAt = System.currentTimeMillis(),
                            weekLabel = weekLabel + partialNote,
                        ),
                        notice = if (eval.totalMatched == 0) "未获取到所选范围的教室课表，请确认教务权限或切换楼栋重试"
                        else "教务课表已更新（${fetched.term}）：检查 ${eval.totalMatched} 间，空闲 ${orderedAll.size} 间",
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(classrooms = it.classrooms.copy(loading = false, progressText = "", error = e.message?.take(180) ?: "空教室查询失败")) }
            }
        }
    }

    /**
     * v2.33.0：多天连看空教室——只拉取一次教务教室课表缓存，本地按连续 N 天的日期逐日求值，
     * 输出「教室 × 日期」矩阵和「多天均空闲」交集，避免每天重复联网请求。
     * 参数：startOffsetDays 从今天起偏移（0=今天、1=明天）；daysCount 天数（1..7）；start/end 节次；weeksInput 周次；selectedBuildings 楼栋筛选。
     */
    fun queryMultiDayClassrooms(
        startOffsetDays: Int,
        daysCount: Int,
        start: Int,
        end: Int,
        weeksInput: String = "",
        selectedBuildings: Set<String> = emptySet(),
        startDateIso: String = "",
    ) {
        val cur = _ui.value
        if (cur.classrooms.loading) return
        if (cur.persisted.isDemo) {
            _ui.update { it.copy(classrooms = it.classrooms.copy(error = "当前是演示数据，请先登录真实教务账号")) }
            return
        }
        val customStart = com.qingmiao.jxau.data.ClassroomDateQuery.parseIsoDate(startDateIso)
        if (start !in 1..12 || end !in start..12 || daysCount !in 1..7 || (customStart == null && startOffsetDays !in 0..30)) {
            _ui.update { it.copy(classrooms = it.classrooms.copy(error = "请选择有效的起始日期、天数和节次")) }
            return
        }
        val sem = cur.persisted.semester
        val totalWeeks = cur.persisted.settings.totalWeeks.coerceIn(1, ClassroomLogic.MAX_WEEKS)
        val hs = runCatching { com.qingmiao.jxau.data.HolidayAdjustStore(getApplication()) }.getOrNull()
        val holidayRules = if (hs?.enabled == true) hs.rules() else emptyMap()
        val skipOfficialBreaks = hs?.enabled == true && hs.skipOfficialBreaks
        val today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Shanghai"))
        val firstDate = customStart ?: today.plusDays(startOffsetDays.toLong())
        val dates = (0 until daysCount).map { firstDate.plusDays(it.toLong()) }
        // 跨周时把覆盖到的校历周次合并进目标周次集合，保证每一周该时段都无课才算空
        val defaultWeeks = dates.map { d ->
            com.qingmiao.jxau.data.HolidayAdjust.effectiveWeek(cur.persisted.settings, sem.currentWeek, d, hs?.weekOverrides() ?: emptyMap()).coerceIn(1, totalWeeks)
        }.toSet()
        val targetWeeks: Set<Int> = when (val parsed = ClassroomLogic.parseWeekExpression(weeksInput, totalWeeks)) {
            is ClassroomLogic.WeekParse.Error -> {
                _ui.update { it.copy(classrooms = it.classrooms.copy(loading = false, error = parsed.message)) }
                return
            }
            is ClassroomLogic.WeekParse.Ok -> parsed.weeks ?: defaultWeeks
        }
        val sourceLabel = if (weeksInput.isBlank()) "所选日期覆盖周次" else "手动指定周次"
        val sortedWeeks = targetWeeks.sorted()
        val weekLabel = ClassroomLogic.weekCheckMessage(sortedWeeks.first(), sortedWeeks.last(), totalWeeks, sourceLabel) +
            (if (sortedWeeks.size > 1 && sortedWeeks.last() - sortedWeeks.first() + 1 != sortedWeeks.size) "（非连续周）" else "")

        val dowNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        val effDows = dates.map { d ->
            val eff = com.qingmiao.jxau.data.HolidayAdjust.effectiveDayOfWeek(d, holidayRules, skipOfficialBreaks)
            if (eff in 1..7) eff else d.dayOfWeek.value
        }
        val labels = dates.mapIndexed { i, d ->
            val naturalDow = d.dayOfWeek.value
            val tag = when {
                com.qingmiao.jxau.data.HolidayAdjust.effectiveDayOfWeek(d, holidayRules, skipOfficialBreaks) == com.qingmiao.jxau.data.HolidayAdjust.OFF -> "（放假·按${dowNames[effDows[i] - 1]}查）"
                effDows[i] != naturalDow -> "（调休按${dowNames[effDows[i] - 1]}）"
                else -> ""
            }
            "${d.monthValue}/${d.dayOfMonth} ${dowNames[d.dayOfWeek.value - 1]}$tag"
        }
        val shortLabels = dates.map { "${it.monthValue}/${it.dayOfMonth}" }

        _ui.update {
            it.copy(classrooms = it.classrooms.copy(
                loading = true, error = null, start = start, end = end,
                week = sortedWeeks.first(), endWeek = sortedWeeks.last(), weekLabel = weekLabel,
                progressText = "正在连接教务并读取教室课表…",
                selectedBuildings = selectedBuildings.filter { b -> b.isNotBlank() },
            ))
        }
        viewModelScope.launch {
            try {
                val cacheStore = com.qingmiao.jxau.data.ClassroomCacheStore(getApplication<android.app.Application>())
                val session = withContext(Dispatchers.IO) { runCatching { repo.classroomSession() }.getOrNull() }
                if (session == null) {
                    _ui.update { it.copy(classrooms = it.classrooms.copy(loading = false, progressText = "", error = "教务登录已失效或未登录，请先重新登录后再试（本页筛选条件已保留）")) }
                    return@launch
                }
                var lastProgressEmit = 0L
                val fetched = try {
                    withContext(Dispatchers.IO) {
                        classroomApi.fetchRoomSlots(
                            session.first, session.second, sem.currentXq,
                            selectedBuildings = selectedBuildings,
                            cache = cacheStore,
                            timeBudgetMs = 150_000L,
                            maxParallel = 6,
                        ) { done, total ->
                            val nowMs = System.currentTimeMillis()
                            if (done == total || nowMs - lastProgressEmit > 450L) {
                                lastProgressEmit = nowMs
                                _ui.update { st -> st.copy(classrooms = st.classrooms.copy(progressText = "正在拉取教室课表 $done / $total 间…（只拉一次，多天本地计算）")) }
                            }
                        }
                    }
                } catch (e: com.qingmiao.jxau.data.ClassroomSessionException) {
                    _ui.update { it.copy(classrooms = it.classrooms.copy(loading = false, progressText = "", error = "教务登录已过期，请先重新登录后再试（本页筛选条件已保留）")) }
                    return@launch
                }
                val persistedNow = _ui.value.persisted
                val perDayRooms = effDows.map { d ->
                    val eval = ClassroomLogic.evaluate(
                        roomSlots = fetched.roomSlots, treeNodes = fetched.treeNodes,
                        day = d, start = start, end = end, targetWeeks = targetWeeks,
                        selectedBuildings = selectedBuildings, favoritesBuildings = persistedNow.favoriteBuildings,
                        maxRooms = Int.MAX_VALUE, roomBuildings = fetched.roomBuildings, allBuildings = fetched.buildings,
                    )
                    ClassroomLogic.orderEmptyRooms(eval.rooms.filterNot { it.occupied }.map { it.name }, persistedNow.favoriteRooms, persistedNow.favoriteBuildings, fetched.roomBuildings)
                }
                val rows = ClassroomLogic.crossDayRoomRows(perDayRooms, fetched.roomBuildings, persistedNow.favoriteRooms, persistedNow.favoriteBuildings)
                val allFree = ClassroomLogic.crossDayIntersection(rows, persistedNow.favoriteRooms, persistedNow.favoriteBuildings, fetched.roomBuildings).size
                _ui.update { st ->
                    val mergedBuildings = (fetched.buildings + st.classrooms.availableBuildings).distinct()
                    val sortedBuildings = ClassroomLogic.sortBuildings(mergedBuildings, persistedNow.favoriteBuildings)
                    st.copy(
                        classrooms = st.classrooms.copy(
                            loading = false, progressText = "", multiDayQueried = true,
                            multiDayLabels = labels, multiDayShortLabels = shortLabels,
                            multiDayRows = rows.take(800), multiDayChecked = rows.size,
                            availableBuildings = sortedBuildings, roomBuildings = fetched.roomBuildings,
                            partial = fetched.partial, term = fetched.term, lastFetchedAt = System.currentTimeMillis(),
                            weekLabel = weekLabel + (if (fetched.partial) " · 部分教室暂未拉完，可再次查询补齐" else ""),
                            multiDayNote = "连续 ${dates.size} 天 · 每天均空闲 $allFree 间 · 覆盖 ${targetWeeks.size} 个教学周",
                        ),
                        notice = "多天连看完成：共 ${dates.size} 天，每天均空闲 $allFree 间（已检查 ${rows.size} 间教室）",
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(classrooms = it.classrooms.copy(loading = false, progressText = "", error = e.message?.take(180) ?: "多天连看查询失败")) }
            }
        }
    }

    /** 进入空教室页时后台预取一级楼栋名（1 次请求），让楼栋筛选 Chip 立即出现全部 34 个真实楼栋。 */
    fun loadClassroomBuildings() {
        if (_ui.value.persisted.isDemo) return
        viewModelScope.launch {
            try {
                val session = withContext(Dispatchers.IO) { runCatching { repo.classroomSession() }.getOrNull() } ?: return@launch
                val buildings = withContext(Dispatchers.IO) {
                    runCatching { classroomApi.fetchBuildingsOnly(session.first, session.second) }.getOrDefault(emptyList())
                }
                if (buildings.isNotEmpty()) {
                    val fav = _ui.value.persisted.favoriteBuildings
                    _ui.update { st ->
                        val merged = (fav.filter { it in buildings } + buildings + st.classrooms.availableBuildings).distinct()
                        st.copy(classrooms = st.classrooms.copy(availableBuildings = merged))
                    }
                }
            } catch (_: Exception) {
                // 楼栋预取失败不打断页面，用户点「一键查询」仍会走完整拉取与报错提示
            }
        }
    }

    fun toggleFavoriteBuilding(building: String) {
        val name = building.trim()
        if (name.isEmpty()) return
        _ui.update { state ->
            val cur = state.persisted.favoriteBuildings
            val next = if (name in cur) cur - name else (cur + name).take(50)
            val persisted = state.persisted.copy(favoriteBuildings = next)
            repo.save(persisted)
            state.copy(persisted = persisted)
        }
    }

    fun toggleFavoriteRoom(room: String) {
        val name = room.trim()
        if (name.isEmpty()) return
        _ui.update { state ->
            val cur = state.persisted.favoriteRooms
            val next = if (name in cur) cur - name else (cur + name).take(200)
            val persisted = state.persisted.copy(favoriteRooms = next)
            repo.save(persisted)
            val ordered = ClassroomLogic.orderEmptyRooms(state.classrooms.emptyRooms, next, state.persisted.favoriteBuildings)
            state.copy(persisted = persisted, classrooms = state.classrooms.copy(emptyRooms = ordered))
        }
    }

    fun exportBackupZip(): ByteArray = buildBackupZip(exportBackup(), BuildConfig.VERSION_NAME)

    fun importBackupZip(bytes: ByteArray): Boolean {
        val json = runCatching { readBackupZip(bytes) }.getOrNull()
        if (json == null) {
            _ui.update { it.copy(notice = "备份包校验失败：格式损坏或 SHA-256 不一致") }
            return false
        }
        return importBackup(json)
    }

    fun importBackup(text: String): Boolean {
        if (text.length > 5_000_000) {
            _ui.update { it.copy(notice = "备份文件过大，未导入") }
            return false
        }
        val imported = PersistedState.fromJson(text)
        if (imported == null) {
            _ui.update { it.copy(notice = "备份文件格式不正确，未导入") }
            return false
        }
        if (_ui.value.persisted.courses.isNotEmpty() || _ui.value.persisted.ledgerEntries.isNotEmpty()) {
            repo.createBackup(_ui.value.persisted, "import")
        }
        startMergeOrApply(imported, "导入的备份文件")
        return true
    }

    fun logout() {
        repo.clearAll()
        NotificationCenter(getApplication()).clearAll()
        statusStore.clear()
        xxtApi = null
        ujingSession = null
        _ui.value = UiState(loaded = true, onboarding = true)
    }

    @Suppress("unused")
    private fun pretty(json: JSONObject): String = json.toString(2)
}
