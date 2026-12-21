package com.qingmiao.jxau.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.qingmiao.jxau.data.AppSettings
import com.qingmiao.jxau.data.CampusRepository
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.JxauApiException
import com.qingmiao.jxau.data.PeriodTime
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = CampusRepository(application)
    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    init {
        val saved = repo.load()
        _ui.value = if (saved != null) {
            UiState(loaded = true, persisted = saved, onboarding = false, hasSession = repo.hasSavedCredential())
        } else {
            UiState(loaded = true)
        }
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
                selectedWeek = null,
                notice = "已进入演示模式：课程、成绩与考试均为示例数据",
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
                val outcome = repo.refresh(_ui.value.persisted)
                _ui.update {
                    it.copy(
                        persisted = outcome.state,
                        syncing = false,
                        selectedWeek = null,
                        notice = if (outcome.warnings.isEmpty()) {
                            "已同步 ${outcome.state.courses.size} 条课程记录"
                        } else {
                            "同步完成，另有 ${outcome.warnings.size} 项提示可在「我的」查看"
                        },
                    )
                }
            } catch (e: Exception) {
                val expired = e is JxauApiException && e.sessionExpired
                _ui.update {
                    it.copy(
                        syncing = false,
                        showLogin = if (expired) true else it.showLogin,
                        loginError = if (expired) "教务登录已过期，请重新登录" else it.loginError,
                        notice = if (expired) null else "同步失败：${e.toUserMessage()}",
                    )
                }
            }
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
    }

    fun deleteCourse(courseId: String) {
        _ui.update { state ->
            val removed = state.persisted.courses.firstOrNull { it.id == courseId }
            val persisted = state.persisted.copy(courses = state.persisted.courses.filterNot { it.id == courseId })
            repo.save(persisted)
            state.copy(persisted = persisted, notice = removed?.let { "已删除《${it.name}》" } ?: "课程已删除")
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

    fun exportBackup(): String = _ui.value.persisted.toJson().toString(2)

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
        repo.save(imported)
        _ui.update {
            it.copy(
                persisted = imported,
                onboarding = false,
                selectedWeek = null,
                notice = "备份已恢复：${imported.courses.size} 门课程、${imported.grades.size} 条成绩",
            )
        }
        return true
    }

    fun logout() {
        repo.clearAll()
        _ui.value = UiState(loaded = true, onboarding = true)
    }

    @Suppress("unused")
    private fun pretty(json: JSONObject): String = json.toString(2)
}
