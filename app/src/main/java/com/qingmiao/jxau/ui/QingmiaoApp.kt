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
import androidx.compose.material.icons.rounded.Restaurant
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.IcsExport
import com.qingmiao.jxau.ui.screens.CourseEditorScreen
import com.qingmiao.jxau.ui.screens.BackupManagerScreen
import com.qingmiao.jxau.ui.screens.ExamsScreen
import com.qingmiao.jxau.ui.screens.GradesScreen
import com.qingmiao.jxau.ui.screens.FriendsScreen
import com.qingmiao.jxau.ui.screens.UJingScreen
import com.qingmiao.jxau.ui.screens.ParcelsScreen
import com.qingmiao.jxau.ui.screens.ElectricityScreen
import com.qingmiao.jxau.ui.screens.CountdownScreen
import com.qingmiao.jxau.ui.screens.XuexitongScreen
import com.qingmiao.jxau.ui.screens.EmptyClassroomScreen
import com.qingmiao.jxau.ui.screens.HuishuiScreen
import com.qingmiao.jxau.ui.screens.SmartXgScreen
import com.qingmiao.jxau.ui.screens.GqekScreen
import com.qingmiao.jxau.ui.screens.FusionPortalScreen
import com.qingmiao.jxau.ui.screens.LibraryScreen
import com.qingmiao.jxau.ui.screens.HomeScreen
import com.qingmiao.jxau.ui.screens.LifeScreen
import com.qingmiao.jxau.ui.screens.LoginScreen
import com.qingmiao.jxau.ui.screens.MineScreen
import com.qingmiao.jxau.ui.screens.TimetableScreen
import com.qingmiao.jxau.ui.screens.WelcomeScreen
import com.qingmiao.jxau.ui.theme.QingmiaoTheme

enum class MainTab(val id: String, val label: String) {
    HOME("home", "首页"),
    TIMETABLE("timetable", "课表"),
    GRADES("grades", "成绩"),
    LIFE("life", "生活"),
    EXAMS("exams", "考试"),
    MINE("mine", "我的"),
}

private fun tabIcon(tab: MainTab): ImageVector = when (tab) {
    MainTab.HOME -> Icons.Rounded.Home
    MainTab.TIMETABLE -> Icons.Rounded.CalendarMonth
    MainTab.GRADES -> Icons.Rounded.BarChart
    MainTab.LIFE -> Icons.Rounded.Restaurant
    MainTab.EXAMS -> Icons.Rounded.Assignment
    MainTab.MINE -> Icons.Rounded.Person
}

@Composable
fun QingmiaoApp(vm: AppViewModel, route: String? = null, onRouteConsumed: () -> Unit = {}) {
    val ui by vm.ui.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (ui.persisted.settings.darkMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }

    QingmiaoTheme(darkTheme = darkTheme, accentName = ui.persisted.settings.accentName) {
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
            var friendsVisible by rememberSaveable { mutableStateOf(false) }
            var backupVisible by rememberSaveable { mutableStateOf(false) }
            var ujingVisible by rememberSaveable { mutableStateOf(false) }
            var parcelsVisible by rememberSaveable { mutableStateOf(false) }
            var electricityVisible by rememberSaveable { mutableStateOf(false) }
            var countdownVisible by rememberSaveable { mutableStateOf(false) }
            var xxtVisible by rememberSaveable { mutableStateOf(false) }
            var classroomVisible by rememberSaveable { mutableStateOf(false) }
            var huishuiVisible by rememberSaveable { mutableStateOf(false) }
            var smartXgVisible by rememberSaveable { mutableStateOf(false) }
            var gqekVisible by rememberSaveable { mutableStateOf(false) }
            var fusionVisible by rememberSaveable { mutableStateOf(false) }
            var libraryVisible by rememberSaveable { mutableStateOf(false) }

            // 通知、桌面小组件、长按快捷方式通过 Intent extra 指定目标页面。
            LaunchedEffect(route) {
                val target = route ?: return@LaunchedEffect
                when (target) {
                    "timetable" -> tabName = MainTab.TIMETABLE.name
                    "grades" -> tabName = MainTab.GRADES.name
                    "exams" -> tabName = MainTab.EXAMS.name
                    "life" -> tabName = MainTab.LIFE.name
                    "mine" -> tabName = MainTab.MINE.name
                    "home" -> tabName = MainTab.HOME.name
                    "xxt" -> xxtVisible = true
                    "classrooms" -> classroomVisible = true
                    "parcels" -> parcelsVisible = true
                    "electricity" -> electricityVisible = true
                    "countdown" -> countdownVisible = true
                    "backup" -> backupVisible = true
                    "library" -> libraryVisible = true
                }
                onRouteConsumed()
            }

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
                friendsVisible -> {
                    BackHandler { friendsVisible = false }
                    FriendsScreen(
                        state = ui.persisted,
                        onImport = vm::addFriend,
                        onDelete = vm::deleteFriend,
                        onDismiss = { friendsVisible = false },
                        notify = vm::notify,
                    )
                }
                backupVisible -> {
                    BackHandler { backupVisible = false }
                    BackupManagerScreen(
                        loadBackups = vm::listBackups,
                        onCreate = vm::createManualBackup,
                        onRestore = vm::restoreBackup,
                        onDelete = vm::deleteBackup,
                        onDismiss = { backupVisible = false },
                    )
                }
                ujingVisible -> {
                    BackHandler { ujingVisible = false }
                    UJingScreen(
                        state = ui.ujing,
                        onMobile = vm::ujingSetMobile,
                        onSendCode = vm::ujingSendCode,
                        onLogin = vm::ujingLogin,
                        onRefresh = vm::ujingRefresh,
                        onSelectType = vm::ujingSelectType,
                        onLogout = vm::ujingLogout,
                        onDismiss = { ujingVisible = false },
                    )
                }
                parcelsVisible -> {
                    BackHandler { parcelsVisible = false }
                    ParcelsScreen(state = ui.persisted, onAdd = vm::addParcelsFromText, onToggle = vm::toggleParcel, onDelete = vm::deleteParcel, onDismiss = { parcelsVisible = false })
                }
                electricityVisible -> {
                    BackHandler { electricityVisible = false }
                    ElectricityScreen(state = ui.persisted, power = ui.power, onQuery = vm::wanxiaoQuery, onRefresh = vm::wanxiaoRefresh, onSelectRoom = vm::wanxiaoSelectRoom, onEnergyQuery = vm::energyQuery, onEnergyRefresh = vm::energyRefresh, onEnergySelectRoom = vm::energySelectRoom, onAdd = vm::addElectricityReading, onDelete = vm::deleteElectricityReading, onThreshold = vm::setLowBalanceThreshold, onDismiss = { electricityVisible = false })
                }
                countdownVisible -> {
                    BackHandler { countdownVisible = false }
                    CountdownScreen(state = ui.persisted, onSave = vm::saveCountdown, onDelete = vm::deleteCountdown, onDismiss = { countdownVisible = false })
                }
                xxtVisible -> {
                    BackHandler { xxtVisible = false }
                    XuexitongScreen(ui = ui.xxt, onPhone = vm::xxtSetPhone, onLogin = vm::xxtLoginSms, onRefresh = vm::xxtRefresh, onLogout = vm::xxtLogout, onDismiss = { xxtVisible = false })
                }
                classroomVisible -> {
                    BackHandler { classroomVisible = false }
                    EmptyClassroomScreen(
                        ui = ui.classrooms,
                        defaultDay = java.time.LocalDate.now().dayOfWeek.value,
                        currentWeek = com.qingmiao.jxau.data.DateUtils.currentWeek(ui.persisted.settings, ui.persisted.semester.currentWeek),
                        favoriteBuildings = ui.persisted.favoriteBuildings,
                        favoriteRooms = ui.persisted.favoriteRooms,
                        onQuery = { day, s, e, w, b -> vm.queryEmptyClassrooms(day, s, e, w, b) },
                        onToggleFavoriteBuilding = vm::toggleFavoriteBuilding,
                        onToggleFavoriteRoom = vm::toggleFavoriteRoom,
                        onDismiss = { classroomVisible = false },
                    )
                }
                huishuiVisible -> {
                    BackHandler { huishuiVisible = false }
                    HuishuiScreen(onDismiss = { huishuiVisible = false })
                }
                smartXgVisible -> {
                    BackHandler { smartXgVisible = false }
                    SmartXgScreen(onDismiss = { smartXgVisible = false })
                }
                gqekVisible -> {
                    BackHandler { gqekVisible = false }
                    GqekScreen(onDismiss = { gqekVisible = false })
                }
                fusionVisible -> {
                    BackHandler { fusionVisible = false }
                    FusionPortalScreen(onDismiss = { fusionVisible = false })
                }
                libraryVisible -> {
                    BackHandler { libraryVisible = false }
                    LibraryScreen(
                        onDismiss = { libraryVisible = false },
                        onAddTodo = { vm.saveTodo(it) },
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
                        onOpenFriends = { friendsVisible = true },
                        onOpenBackup = { backupVisible = true },
                        onOpenUJing = { ujingVisible = true },
                        onOpenParcels = { parcelsVisible = true },
                        onOpenElectricity = { electricityVisible = true },
                        onOpenCountdown = { countdownVisible = true },
                        onOpenXxt = { xxtVisible = true },
                        onOpenClassroom = { classroomVisible = true },
                        onOpenHuishui = { huishuiVisible = true },
                        onOpenSmartXg = { smartXgVisible = true },
                        onOpenGqek = { gqekVisible = true },
                        onOpenFusion = { fusionVisible = true },
                        onOpenLibrary = { libraryVisible = true },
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
    onOpenFriends: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenUJing: () -> Unit,
    onOpenParcels: () -> Unit,
    onOpenElectricity: () -> Unit,
    onOpenCountdown: () -> Unit,
    onOpenXxt: () -> Unit,
    onOpenClassroom: () -> Unit,
    onOpenHuishui: () -> Unit,
    onOpenSmartXg: () -> Unit,
    onOpenGqek: () -> Unit,
    onOpenFusion: () -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val appContext = LocalContext.current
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
                val bottomTabs = ui.persisted.settings.navOrder.mapNotNull { id -> MainTab.entries.firstOrNull { it.id == id } }
                bottomTabs.forEach { item ->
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
                    xxtWorks = ui.xxt.works,
                    onSync = vm::sync,
                    onOpenTimetable = { onSelectTab(MainTab.TIMETABLE) },
                    onOpenGrades = { onSelectTab(MainTab.GRADES) },
                    onOpenExams = { onSelectTab(MainTab.EXAMS) },
                    onOpenLife = { onSelectTab(MainTab.LIFE) },
                    onOpenCountdown = onOpenCountdown,
                    onOpenMine = { onSelectTab(MainTab.MINE) },
                    onOpenLogin = vm::openLogin,
                    onOpenXxt = onOpenXxt,
                    onOpenElectricity = onOpenElectricity,
                    onOpenLibrary = onOpenLibrary,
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
                MainTab.LIFE -> LifeScreen(
                    state = state,
                    onSaveLedger = vm::saveLedgerEntry,
                    onDeleteLedger = vm::deleteLedgerEntry,
                    onSetBudget = vm::setMonthlyBudget,
                    onSaveTodo = vm::saveTodo,
                    onToggleTodo = vm::toggleTodo,
                    onDeleteTodo = vm::deleteTodo,
                    onOpenExams = { onSelectTab(MainTab.EXAMS) },
                    onNotify = vm::notify,
                    onOpenFriends = onOpenFriends,
                    onOpenUJing = onOpenUJing,
                    onOpenParcels = onOpenParcels,
                    onOpenElectricity = onOpenElectricity,
                    onOpenCountdown = onOpenCountdown,
                    onOpenXxt = onOpenXxt,
                    onOpenClassroom = onOpenClassroom,
                    onOpenHuishui = onOpenHuishui,
                    onOpenSmartXg = onOpenSmartXg,
                    onOpenGqek = onOpenGqek,
                    onOpenFusion = onOpenFusion,
                    onOpenLibrary = onOpenLibrary,
                )
                MainTab.EXAMS -> ExamsScreen(
                    state = state,
                    syncing = ui.syncing,
                    onSync = vm::sync,
                    onLogin = vm::openLogin,
                    onBack = { onSelectTab(MainTab.HOME) },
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
                    onExportZip = vm::exportBackupZip,
                    onImport = vm::importBackup,
                    onImportZip = vm::importBackupZip,
                    onNotify = vm::notify,
                    onOpenBackup = onOpenBackup,
                    onSetAccent = vm::setAccent,
                    onMoveNavTab = vm::moveNavTab,
                    onResetNavOrder = vm::resetNavOrder,
                    onCheckUpdate = vm::checkUpdate,
                    onSetUpdateUrl = vm::setUpdateManifestUrl,
                    onSetAutoUpdate = vm::setAutoUpdateCheck,
                    onSkipUpdate = vm::skipUpdateVersion,
                    onDownloadUpdate = vm::downloadUpdate,
                    onInstallUpdate = vm::installDownloadedUpdate,
                    onSetBackgroundSync = vm::setBackgroundSync,
                    onExportIcs = {
                        runCatching { IcsExport.share(appContext, state) }
                            .onFailure { vm.notify("导出日历失败：${it.message?.take(80) ?: "请重试"}") }
                    },
                    update = ui.update,
                )
            }
        }
    }
}
