package com.qingmiao.jxau.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.ui.screens.CourseEditorScreen
import com.qingmiao.jxau.ui.screens.ExamsScreen
import com.qingmiao.jxau.ui.screens.GradesScreen
import com.qingmiao.jxau.ui.screens.HomeScreen
import com.qingmiao.jxau.ui.screens.LoginScreen
import com.qingmiao.jxau.ui.screens.MineScreen
import com.qingmiao.jxau.ui.screens.TimetableScreen
import com.qingmiao.jxau.ui.screens.WelcomeScreen
import com.qingmiao.jxau.ui.theme.QingmiaoTheme

enum class MainTab(val label: String) {
    HOME("首页"),
    TIMETABLE("课表"),
    GRADES("成绩"),
    EXAMS("考试"),
    MINE("我的"),
}

private fun tabIcon(tab: MainTab): ImageVector = when (tab) {
    MainTab.HOME -> Icons.Rounded.Home
    MainTab.TIMETABLE -> Icons.Rounded.CalendarMonth
    MainTab.GRADES -> Icons.Rounded.BarChart
    MainTab.EXAMS -> Icons.Rounded.Assignment
    MainTab.MINE -> Icons.Rounded.Person
}

@Composable
fun QingmiaoApp(vm: AppViewModel) {
    val ui by vm.ui.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (ui.persisted.settings.darkMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }

    QingmiaoTheme(darkTheme = darkTheme) {
        val view = LocalView.current
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = !darkTheme
        }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!ui.loaded) {
                Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@Surface
            }

            val uriHandler = LocalUriHandler.current
            var tabName by rememberSaveable { mutableStateOf(MainTab.HOME.name) }
            val tab = runCatching { MainTab.valueOf(tabName) }.getOrDefault(MainTab.HOME)
            var editorVisible by rememberSaveable { mutableStateOf(false) }
            var editingCourse by remember { mutableStateOf<Course?>(null) }

            when {
                ui.onboarding -> {
                    WelcomeScreen(
                        onLogin = vm::openLogin,
                        onDemo = vm::enterDemo,
                    )
                }
                ui.showLogin -> {
                    BackHandler(enabled = !ui.loginLoading) { vm.closeLogin() }
                    LoginScreen(
                        loading = ui.loginLoading,
                        error = ui.loginError,
                        initialId = if (!ui.persisted.isDemo) ui.persisted.profile.studentId else "",
                        onBack = vm::closeLogin,
                        onSubmit = vm::login,
                        onOpenWeb = {
                            runCatching { uriHandler.openUri("https://jwgl.jxau.edu.cn/") }
                        },
                    )
                }
                editorVisible -> {
                    BackHandler {
                        editorVisible = false
                        editingCourse = null
                    }
                    CourseEditorScreen(
                        initial = editingCourse,
                        totalWeeks = ui.persisted.settings.totalWeeks,
                        periodTimes = ui.persisted.settings.periodTimes,
                        onSave = { course ->
                            vm.saveCourse(course)
                            editorVisible = false
                            editingCourse = null
                        },
                        onDismiss = {
                            editorVisible = false
                            editingCourse = null
                        },
                    )
                }
                else -> {
                    BackHandler(enabled = tab != MainTab.HOME) { tabName = MainTab.HOME.name }
                    MainScaffold(
                        ui = ui,
                        vm = vm,
                        tab = tab,
                        onSelectTab = { tabName = it.name },
                        onAddCourse = {
                            editingCourse = null
                            editorVisible = true
                        },
                        onEditCourse = {
                            editingCourse = it
                            editorVisible = true
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MainScaffold(
    ui: UiState,
    vm: AppViewModel,
    tab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onAddCourse: () -> Unit,
    onEditCourse: (Course) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(ui.notice) {
        val message = ui.notice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        vm.consumeNotice()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                MainTab.entries.forEach { item ->
                    val selected = tab == item
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onSelectTab(item) },
                        icon = { Icon(tabIcon(item), contentDescription = item.label) },
                        label = { Text(item.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            val state = ui.persisted
            when (tab) {
                MainTab.HOME -> HomeScreen(
                    state = state,
                    syncing = ui.syncing,
                    onSync = vm::sync,
                    onOpenTimetable = { onSelectTab(MainTab.TIMETABLE) },
                    onOpenGrades = { onSelectTab(MainTab.GRADES) },
                    onOpenExams = { onSelectTab(MainTab.EXAMS) },
                    onOpenMine = { onSelectTab(MainTab.MINE) },
                    onOpenLogin = vm::openLogin,
                )
                MainTab.TIMETABLE -> TimetableScreen(
                    state = state,
                    selectedWeek = ui.selectedWeek,
                    syncing = ui.syncing,
                    onSelectWeek = vm::selectWeek,
                    onAddCourse = onAddCourse,
                    onEditCourse = onEditCourse,
                    onDeleteCourse = { vm.deleteCourse(it.id) },
                    onSync = vm::sync,
                )
                MainTab.GRADES -> GradesScreen(
                    state = state,
                    syncing = ui.syncing,
                    onSync = vm::sync,
                    onLogin = vm::openLogin,
                )
                MainTab.EXAMS -> ExamsScreen(
                    state = state,
                    syncing = ui.syncing,
                    onSync = vm::sync,
                    onLogin = vm::openLogin,
                )
                MainTab.MINE -> MineScreen(
                    state = state,
                    hasSession = ui.hasSession,
                    syncing = ui.syncing,
                    onSync = vm::sync,
                    onLogin = vm::openLogin,
                    onLogout = vm::logout,
                    onSetCurrentWeek = vm::setCurrentWeek,
                    onSetTotalWeeks = vm::setTotalWeeks,
                    onSetDarkMode = vm::setDarkMode,
                    onSetPeriodTime = vm::setPeriodTime,
                    onResetPeriodTimes = vm::resetPeriodTimes,
                    onExport = vm::exportBackup,
                    onImport = vm::importBackup,
                    onNotify = vm::notify,
                )
            }
        }
    }
}
