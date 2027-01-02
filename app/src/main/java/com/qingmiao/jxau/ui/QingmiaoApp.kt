package com.qingmiao.jxau.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.AutoAwesome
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.IcsExport
import com.qingmiao.jxau.ui.screens.CourseEditorScreen
import com.qingmiao.jxau.ui.screens.CampusDirectoryScreen
import com.qingmiao.jxau.ui.screens.CampusNoticesScreen
import com.qingmiao.jxau.ui.screens.ExamCalendarScreen
import com.qingmiao.jxau.ui.screens.TimetableProfilesScreen
import com.qingmiao.jxau.ui.screens.RunTrackerScreen
import com.qingmiao.jxau.ui.screens.BackupManagerScreen
import com.qingmiao.jxau.ui.screens.DiagnosticsScreen
import com.qingmiao.jxau.ui.screens.PrivacyCenterScreen
import com.qingmiao.jxau.ui.screens.MergeConflictDialog
import com.qingmiao.jxau.ui.screens.EncryptedBackupDialog
import com.qingmiao.jxau.ui.screens.ExamsScreen
import com.qingmiao.jxau.ui.screens.GradesScreen
import com.qingmiao.jxau.ui.screens.FriendsScreen
import com.qingmiao.jxau.ui.screens.SplitBillScreen
import com.qingmiao.jxau.ui.screens.FreeCalendarScreen
import com.qingmiao.jxau.ui.screens.ServicesScreen
import com.qingmiao.jxau.ui.screens.UJingScreen
import com.qingmiao.jxau.ui.screens.ParcelsScreen
import com.qingmiao.jxau.ui.screens.CampusCardScreen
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
import com.qingmiao.jxau.ui.screens.JwcScreen
import com.qingmiao.jxau.ui.screens.SchoolCalendarScreen
import com.qingmiao.jxau.ui.screens.GlobalSearchScreen
import com.qingmiao.jxau.ui.screens.ScheduleChangesScreen
import com.qingmiao.jxau.ui.screens.TimetableShareScreen
import com.qingmiao.jxau.ui.screens.FitnessScreen
import com.qingmiao.jxau.ui.screens.WelcomeScreen
import com.qingmiao.jxau.ui.screens.HolidayAdjustScreen
import com.qingmiao.jxau.ui.screens.NowClassScreen
import com.qingmiao.jxau.ui.screens.LibraryBorrowScreen
import com.qingmiao.jxau.ui.screens.SportsNoticeScreen
import com.qingmiao.jxau.ui.screens.CreditAuditScreen
import com.qingmiao.jxau.ui.screens.AnimeThemeScreen
import com.qingmiao.jxau.ui.components.AnimeBackdrop
import com.qingmiao.jxau.ui.components.RimuruMascotCorner
import com.qingmiao.jxau.ui.components.RimuruSticker
import com.qingmiao.jxau.ui.components.PureWallpaperOverlay
import com.qingmiao.jxau.ui.components.WallpaperPanelState
import com.qingmiao.jxau.ui.components.WallpaperQuickPanelOverlay
import com.qingmiao.jxau.ui.components.LocalWallpaperPanel
import com.qingmiao.jxau.data.animeDockStickerKeys
import com.qingmiao.jxau.data.animeDefaultMascotForSeries
import com.qingmiao.jxau.data.animeStickerOf
import com.qingmiao.jxau.data.allAnimeBackgrounds
import com.qingmiao.jxau.data.suggestedPaletteForBgSeries
import com.qingmiao.jxau.data.ThemePackRegistry
import com.qingmiao.jxau.ui.theme.LocalQmDark
import com.qingmiao.jxau.ui.theme.LocalQmAnime
import com.qingmiao.jxau.ui.theme.LocalQmBackdrop
import com.qingmiao.jxau.ui.theme.QingmiaoTheme
import com.qingmiao.jxau.ui.theme.QmD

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
    MainTab.EXAMS -> Icons.AutoMirrored.Rounded.Assignment
    MainTab.MINE -> Icons.Rounded.Person
}

@Composable
fun QingmiaoApp(vm: AppViewModel, route: String? = null, onRouteConsumed: () -> Unit = {}) {
    val ui by vm.ui.collectAsState()
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) vm.onAppForeground()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (ui.persisted.settings.darkMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }

    QingmiaoTheme(
        darkTheme = darkTheme,
        accentName = ui.persisted.settings.accentName,
        animeTheme = ui.persisted.settings.animeTheme,
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }

        val wpPanel = remember { WallpaperPanelState() }
        val animeTheme = ui.persisted.settings.animeTheme
        val switchPureWallpaper: (Int) -> Unit = { delta ->
            val pool = allAnimeBackgrounds().filter {
                (it.drawableName != null && it.key != "custom") || (it.packId.isNotBlank() && ThemePackRegistry.backgroundFile(it.key) != null)
            }
            if (pool.isNotEmpty()) {
                val rawIdx = pool.indexOfFirst { it.key == animeTheme.background }
                val curIdx = if (rawIdx < 0) 0 else rawIdx
                val nextBg = pool[((curIdx + delta) % pool.size + pool.size) % pool.size]
                val seriesPal = suggestedPaletteForBgSeries(nextBg.series) ?: animeTheme.palette
                val rimuruPals = setOf("azure", "slime", "sakura", "maou", "mint")
                val nextPack = ThemePackRegistry.packBySeries(nextBg.series)
                vm.updateAnimeTheme { cur ->
                    cur.copy(
                        background = nextBg.key,
                        palette = if (nextBg.series == "rimuru" && cur.palette in rimuruPals) cur.palette else seriesPal,
                        buttonIcon = when {
                            nextPack != null -> nextPack.defaultButtonKey()
                            cur.buttonIcon.startsWith("tp_") -> animeDefaultMascotForSeries(nextBg.series)
                            else -> cur.buttonIcon
                        },
                        mascot = if (nextBg.series in setOf("rimuru", "miku", "furina", "rem", "sunna", "slime") || nextPack != null) {
                            if (animeStickerOf(cur.mascot).series != nextBg.series) animeDefaultMascotForSeries(nextBg.series) else cur.mascot
                        } else {
                            cur.mascot
                        },
                    )
                }
            }
        }
        CompositionLocalProvider(LocalWallpaperPanel provides wpPanel) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (animeTheme.enabled) {
                AnimeBackdrop(
                    config = if (wpPanel.pureMode) animeTheme.copy(scrim = 0f, bubblesEnabled = false, mascotEnabled = false) else animeTheme,
                    dark = darkTheme,
                    modifier = Modifier.matchParentSize(),
                )
            }
            Surface(
                modifier = Modifier.fillMaxSize().alpha(if (wpPanel.pureMode) 0f else 1f),
                color = if (animeTheme.enabled) Color.Transparent else MaterialTheme.colorScheme.background,
            ) {
            if (!ui.loaded) {
                Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@Surface
            }

            val uriHandler = LocalUriHandler.current
            val appContext = LocalContext.current
            var tabName by rememberSaveable { mutableStateOf(MainTab.HOME.name) }
            val tab = runCatching { MainTab.valueOf(tabName) }.getOrDefault(MainTab.HOME)
            var editorVisible by rememberSaveable { mutableStateOf(false) }
            var editingCourse by remember { mutableStateOf<Course?>(null) }
            var friendsVisible by rememberSaveable { mutableStateOf(false) }
            var friendsInitialCode by rememberSaveable { mutableStateOf("") }
            var friendsOpenQr by rememberSaveable { mutableStateOf(false) }
            var friendsInitialScan by rememberSaveable { mutableStateOf(false) }
            var splitBillVisible by rememberSaveable { mutableStateOf(false) }
            var splitBillInitialShare by rememberSaveable { mutableStateOf("") }
            var freeCalendarVisible by rememberSaveable { mutableStateOf(false) }
            var backupVisible by rememberSaveable { mutableStateOf(false) }
            var ujingVisible by rememberSaveable { mutableStateOf(false) }
            var parcelsVisible by rememberSaveable { mutableStateOf(false) }
            var electricityVisible by rememberSaveable { mutableStateOf(false) }
            var electricityFocus by rememberSaveable { mutableStateOf("") }
            var countdownVisible by rememberSaveable { mutableStateOf(false) }
            var xxtVisible by rememberSaveable { mutableStateOf(false) }
            var classroomVisible by rememberSaveable { mutableStateOf(false) }
            var huishuiVisible by rememberSaveable { mutableStateOf(false) }
            var smartXgVisible by rememberSaveable { mutableStateOf(false) }
            var gqekVisible by rememberSaveable { mutableStateOf(false) }
            var fusionVisible by rememberSaveable { mutableStateOf(false) }
            var fusionInitialUrl by rememberSaveable { mutableStateOf("https://portal.jxau.edu.cn/") }
            var campusCardVisible by rememberSaveable { mutableStateOf(false) }
            var campusCardTab by rememberSaveable { mutableStateOf(0) }
            var libraryVisible by rememberSaveable { mutableStateOf(false) }
            var servicesVisible by rememberSaveable { mutableStateOf(false) }
            var diagnosticVisible by rememberSaveable { mutableStateOf(false) }
            var feedbackVisible by rememberSaveable { mutableStateOf(false) }
            var privacyVisible by rememberSaveable { mutableStateOf(false) }
            var jwcVisible by rememberSaveable { mutableStateOf(false) }
            var schoolCalendarVisible by rememberSaveable { mutableStateOf(false) }
            var searchVisible by rememberSaveable { mutableStateOf(false) }
            var changesVisible by rememberSaveable { mutableStateOf(false) }
            var shareTimetableVisible by rememberSaveable { mutableStateOf(false) }
            var fitnessVisible by rememberSaveable { mutableStateOf(false) }
            var examCalendarVisible by rememberSaveable { mutableStateOf(false) }
            var campusNoticesVisible by rememberSaveable { mutableStateOf(false) }
            var campusDirectoryVisible by rememberSaveable { mutableStateOf(false) }
            var campusDirectoryTab by rememberSaveable { mutableStateOf(0) }
            var campusDirectoryQuery by rememberSaveable { mutableStateOf("") }
            var timetableProfilesVisible by rememberSaveable { mutableStateOf(false) }
            var runTrackerVisible by rememberSaveable { mutableStateOf(false) }
            var jwcInitialNoticeId by rememberSaveable { mutableStateOf<String?>(null) }
            var holidayAdjustVisible by rememberSaveable { mutableStateOf(false) }
            var nowClassVisible by rememberSaveable { mutableStateOf(false) }
            var libraryBorrowVisible by rememberSaveable { mutableStateOf(false) }
            var sportsVisible by rememberSaveable { mutableStateOf(false) }
            var creditAuditVisible by rememberSaveable { mutableStateOf(false) }
            var sportsInitialNoticeId by rememberSaveable { mutableStateOf<String?>(null) }
            var libraryInitialTab by rememberSaveable { mutableStateOf(0) }
            var classroomParams by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
            var animeThemeVisible by rememberSaveable { mutableStateOf(false) }

            val notifyToast: (String) -> Unit = { msg ->
                android.widget.Toast.makeText(appContext, msg, android.widget.Toast.LENGTH_SHORT).show()
            }

            fun resetSubPages() {
                feedbackVisible = false
                editorVisible = false
                animeThemeVisible = false
                friendsVisible = false
                splitBillVisible = false
                freeCalendarVisible = false
                backupVisible = false
                ujingVisible = false
                parcelsVisible = false
                electricityVisible = false
                countdownVisible = false
                xxtVisible = false
                classroomVisible = false
                huishuiVisible = false
                smartXgVisible = false
                gqekVisible = false
                fusionVisible = false
                campusCardVisible = false
                libraryVisible = false
                servicesVisible = false
                diagnosticVisible = false
                privacyVisible = false
                jwcVisible = false
                schoolCalendarVisible = false
                searchVisible = false
                changesVisible = false
                shareTimetableVisible = false
                fitnessVisible = false
                examCalendarVisible = false
                campusNoticesVisible = false
                campusDirectoryVisible = false
                campusDirectoryTab = 0
                campusDirectoryQuery = ""
                timetableProfilesVisible = false
                runTrackerVisible = false
                jwcInitialNoticeId = null
                holidayAdjustVisible = false
                nowClassVisible = false
                libraryBorrowVisible = false
                sportsVisible = false
                creditAuditVisible = false
                sportsInitialNoticeId = null
                libraryInitialTab = 0
                classroomParams = emptyMap()
            }

            LaunchedEffect(wpPanel.quickOpen, wpPanel.pureMode) {
                if (wpPanel.requestFullTheme) {
                    wpPanel.requestFullTheme = false
                    resetSubPages()
                    animeThemeVisible = true
                }
            }

            fun openRouteKey(rawKey: String) {
                val cleaned = rawKey.removePrefix("route:")
                val key = cleaned.substringBefore("?")
                val paramsMap = cleaned.substringAfter("?", "").split("&")
                    .mapNotNull { p ->
                        val kv = p.split("=", limit = 2)
                        if (kv.size == 2 && kv[0].isNotBlank()) {
                            val decoded = runCatching { java.net.URLDecoder.decode(kv[1], "UTF-8") }.getOrDefault(kv[1])
                            kv[0] to decoded
                        } else null
                    }.toMap()
                val param = paramsMap["notice"]
                resetSubPages()
                when (key) {
                    "timetable" -> tabName = MainTab.TIMETABLE.name
                    "grades", "grades_stats" -> tabName = MainTab.GRADES.name
                    "exams", "exam" -> tabName = MainTab.EXAMS.name
                    "life", "todos" -> tabName = MainTab.LIFE.name
                    "calendar_sync" -> tabName = MainTab.MINE.name
                    "mine" -> tabName = MainTab.MINE.name
                    "home" -> tabName = MainTab.HOME.name
                    "jwc" -> { jwcInitialNoticeId = param; jwcVisible = true }
                    "sports_notice", "sports", "sport" -> { sportsInitialNoticeId = param; sportsVisible = true }
                    "school_calendar", "calendar" -> schoolCalendarVisible = true
                    "holiday_adjust", "holiday" -> holidayAdjustVisible = true
                    "now_class", "current_class", "capsule" -> nowClassVisible = true
                    "library_borrow", "borrow" -> libraryBorrowVisible = true
                    "credit_audit", "credits" -> creditAuditVisible = true
                    "schedule_changes" -> changesVisible = true
                    "timetable_share" -> shareTimetableVisible = true
                    "fitness" -> fitnessVisible = true
                    "fitness_run", "gps_run" -> runTrackerVisible = true
                    "exam_calendar", "cert_exam" -> examCalendarVisible = true
                    "campus_notices", "zizhu" -> campusNoticesVisible = true
                    "campus_directory", "directory", "campus_map", "map" -> {
                        campusDirectoryQuery = paramsMap["q"].orEmpty()
                        campusDirectoryTab = if (paramsMap["tab"] == "map" || key == "campus_map" || key == "map") 1 else 0
                        campusDirectoryVisible = true
                    }
                    "timetable_profiles", "profiles" -> timetableProfilesVisible = true
                    "search" -> searchVisible = true
                    "xxt" -> xxtVisible = true
                    "classrooms", "classroom" -> { classroomParams = paramsMap; classroomVisible = true }
                    "parcels", "parcel" -> parcelsVisible = true
                    "ujing" -> ujingVisible = true
                    "campus_card" -> {
                        campusCardTab = paramsMap["tab"]?.toIntOrNull() ?: 1
                        campusCardVisible = true
                    }
                    "campus_code" -> { campusCardTab = 0; campusCardVisible = true }
                    "electricity", "wanxiao" -> { electricityFocus = paramsMap["focus"].orEmpty(); electricityVisible = true }
                    "aircon", "ac_electricity" -> { electricityFocus = "aircon"; electricityVisible = true }
                    "lighting", "light_electricity" -> { electricityFocus = "lighting"; electricityVisible = true }
                    "countdown" -> countdownVisible = true
                    "backup" -> backupVisible = true
                    "library" -> {
                        libraryInitialTab = paramsMap["tab"]?.let { t -> if (t == "borrow") 2 else t.toIntOrNull() } ?: 0
                        libraryVisible = true
                    }
                    "services" -> servicesVisible = true
                    "anime_theme", "anime", "rimuru", "theme_anime" -> animeThemeVisible = true
                    "diagnostics" -> diagnosticVisible = true
                    "privacy" -> privacyVisible = true
                    "friends" -> {
                        friendsInitialCode = paramsMap["code"].orEmpty()
                        friendsOpenQr = paramsMap["openQr"] == "1"
                        friendsInitialScan = paramsMap["scan"] == "1"
                        friendsVisible = true
                    }
                    "split_bill", "split" -> {
                        splitBillInitialShare = paramsMap["share"].orEmpty()
                        splitBillVisible = true
                    }
                    "free_calendar", "freetime", "no_class" -> freeCalendarVisible = true                    "gqek" -> gqekVisible = true
                    "huishui" -> huishuiVisible = true
                    "smartxg" -> smartXgVisible = true
                    "fusion" -> { fusionInitialUrl = "https://portal.jxau.edu.cn/"; fusionVisible = true }
                    "login" -> vm.openLogin()
                    "editor", "add_course" -> { editingCourse = null; editorVisible = true }
                    else -> tabName = MainTab.HOME.name
                }
            }
            val calendarPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
            ) { result ->
                if (result[android.Manifest.permission.WRITE_CALENDAR] == true) {
                    vm.syncCoursesToCalendar()
                } else {
                    vm.notify("未授予日历权限，未写入系统日历；也可使用导出 .ics 日历文件")
                }
            }
            var encryptedBackupMode by rememberSaveable { mutableStateOf<String?>(null) }
            var pendingEncryptedText by rememberSaveable { mutableStateOf<String?>(null) }

            // 通知、桌面小组件、长按快捷方式通过 Intent extra 指定目标页面。
            LaunchedEffect(route) {
                val target = route ?: return@LaunchedEffect
                openRouteKey(target)
                onRouteConsumed()
            }

            when {
                // showLogin 必须排在 onboarding 之前：首次安装未进主页时点欢迎页「登录教务」只置 showLogin=true，
                // 若先匹配 onboarding 会导致登录页永远无法展示；返回时 closeLogin 置 showLogin=false 再回欢迎页。
                ui.showLogin -> {
                    BackHandler(enabled = !ui.loginLoading) { vm.closeLogin() }
                    LoginScreen(
                        loading = ui.loginLoading,
                        error = ui.loginError,
                        initialId = if (!ui.persisted.isDemo) ui.persisted.profile.studentId else "",
                        onBack = vm::closeLogin,
                        onDemo = vm::enterDemo,
                        onSubmit = vm::login,
                        onOpenWeb = {
                            runCatching { uriHandler.openUri("https://jwgl.jxau.edu.cn/") }
                        },
                        onOpenWebVpn = {
                            runCatching { uriHandler.openUri("https://webvpnnew.jxau.edu.cn/") }
                        },
                    )
                }
                ui.onboarding -> {
                    WelcomeScreen(
                        onLogin = vm::openLogin,
                        onDemo = vm::enterDemo,
                    )
                }
                animeThemeVisible -> {
                    BackHandler { animeThemeVisible = false }
                    AnimeThemeScreen(
                        config = ui.persisted.settings.animeTheme,
                        darkTheme = darkTheme,
                        onChange = { next -> vm.updateAnimeTheme { next } },
                        onNotify = { msg -> vm.notify(msg) },
                        onBack = { animeThemeVisible = false },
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
                    BackHandler {
                        friendsVisible = false
                        friendsInitialCode = ""
                        friendsOpenQr = false
                        friendsInitialScan = false
                    }
                    FriendsScreen(
                        state = ui.persisted,
                        onImport = vm::addFriend,
                        onDelete = vm::deleteFriend,
                        onDismiss = {
                            friendsVisible = false
                            friendsInitialCode = ""
                            friendsOpenQr = false
                            friendsInitialScan = false
                        },
                        notify = vm::notify,
                        initialImportCode = friendsInitialCode,
                        initialOpenQr = friendsOpenQr,
                        initialOpenScan = friendsInitialScan,
                        onMergeToMyCourses = { list, replace -> vm.importCoursesIntoTimetable(list, replace) },
                        onOpenTimetableQrShare = { friendsVisible = false; shareTimetableVisible = true },
                    )
                }
                splitBillVisible -> {
                    BackHandler {
                        splitBillVisible = false
                        splitBillInitialShare = ""
                    }
                    SplitBillScreen(
                        initialShare = splitBillInitialShare,
                        onBack = {
                            splitBillVisible = false
                            splitBillInitialShare = ""
                        },
                        notify = vm::notify,
                    )
                }
                freeCalendarVisible -> {
                    BackHandler { freeCalendarVisible = false }
                    FreeCalendarScreen(
                        state = ui.persisted,
                        onBack = { freeCalendarVisible = false },
                    )
                }
                backupVisible -> {
                    BackHandler { backupVisible = false }
                    BackupManagerScreen(
                        loadBackups = vm::listBackups,
                        onCreate = vm::createManualBackup,
                        onRestore = vm::restoreBackup,
                        onDelete = vm::deleteBackup,
                        restoreDiff = vm::restoreDiff,
                        onDismiss = { backupVisible = false },
                    )
                }
                diagnosticVisible -> {
                    BackHandler { diagnosticVisible = false }
                    DiagnosticsScreen(
                        sources = ui.diagnostic.sources,
                        secureSessions = ui.diagnostic.secureSessions,
                        onRefresh = vm::refreshDiagnostic,
                        onClearSession = vm::clearSecureSession,
                        onClearAllSessions = vm::clearAllSessions,
                        onOpenPrivacy = { privacyVisible = true },
                        onDismiss = { diagnosticVisible = false },
                        crashLogs = ui.crashLogs,
                        driftRecords = ui.driftRecords,
                        onExportDiagnostic = {
                            val text = vm.diagnosticReportText()
                            com.qingmiao.jxau.data.ExternalOpen.shareText(appContext, text, "分享脱敏诊断报告（不含个人信息）") { msg -> notifyToast(msg) }
                        },
                        onClearCrashLogs = vm::clearCrashLogs,
                        onOpenFeedback = { diagnosticVisible = false; vm.refreshDiagnostic(); feedbackVisible = true },
                    )
                }
                feedbackVisible -> {
                    BackHandler { feedbackVisible = false }
                    com.qingmiao.jxau.ui.screens.FeedbackScreen(
                        feedback = ui.feedback,
                        effectiveAccessKey = vm.effectiveFeedbackAccessKey(),
                        crashCount = ui.crashLogs.size,
                        diagnosticReportText = { includeCrashes -> vm.feedbackDiagnosticReport(includeCrashes) },
                        onChangeDraft = vm::updateFeedbackDraft,
                        onSaveAccessKey = vm::saveFeedbackAccessKey,
                        onDirectSend = vm::sendFeedbackDirect,
                        onEmailApp = vm::sendFeedbackViaEmailApp,
                        onCopyAll = vm::copyFeedbackAll,
                        onOpenQqMail = vm::openQqMailForFeedback,
                        onOpenGitHub = vm::openGitHubIssueForFeedback,
                        onNotify = notifyToast,
                        onBack = { feedbackVisible = false },
                    )
                }
                privacyVisible -> {
                    BackHandler { privacyVisible = false }
                    PrivacyCenterScreen(
                        report = ui.privacy,
                        busy = ui.privacyBusy,
                        onRefresh = vm::refreshPrivacyAudit,
                        onCleanCacheAndBackups = vm::cleanPrivacyStorage,
                        onMigrateEncryption = vm::migratePrivacyEncryption,
                        onOpenAccessibilitySettings = { runCatching { vm.openAccessibilitySettings() } },
                        onClearAllSessions = { vm.clearAllSessions(); vm.refreshPrivacyAudit() },
                        onExportReport = {
                            val text = vm.privacyReportText()
                            com.qingmiao.jxau.data.ExternalOpen.shareText(appContext, text, "分享隐私自检报告（不含个人信息）") { msg -> notifyToast(msg) }
                        },
                        onOpenDiagnostics = { privacyVisible = false; diagnosticVisible = true },
                        onDismiss = { privacyVisible = false },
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
                        onSelectStore = vm::ujingSelectStore,
                        onScanCode = vm::ujingScanCode,
                        onClearScan = vm::ujingClearScan,
                        onRequestCancel = vm::ujingRequestCancel,
                        onConfirmCancel = vm::ujingConfirmCancel,
                        onDismiss = { ujingVisible = false },
                    )
                }
                parcelsVisible -> {
                    BackHandler { parcelsVisible = false }
                    ParcelsScreen(state = ui.persisted, onAdd = vm::addParcelsFromText, onToggle = vm::toggleParcel, onDelete = vm::deleteParcel, onArchiveOld = vm::archiveOldParcels, onDismiss = { parcelsVisible = false })
                }
                electricityVisible -> {
                    BackHandler { electricityVisible = false }
                    ElectricityScreen(
                        state = ui.persisted,
                        power = ui.power,
                        onQuery = vm::wanxiaoQuery,
                        onRefresh = vm::wanxiaoRefresh,
                        onSelectRoom = vm::wanxiaoSelectRoom,
                        onEnergyQuery = vm::energyQuery,
                        onEnergyRefresh = vm::energyRefresh,
                        onEnergySelectRoom = vm::energySelectRoom,
                        onAdd = vm::addElectricityReading,
                        onDelete = vm::deleteElectricityReading,
                        onThreshold = vm::setLowBalanceThreshold,
                        onDismiss = { electricityVisible = false },
                        onEnergyDirect = vm::energyQueryDirectText,
                        onEnergyCostType = vm::energySetCostType,
                        onLightingLoadAreas = { force -> vm.initLightingDefaults(); if (force || ui.power.lightingAreas.isEmpty()) vm.lightingLoadAreas(force) },
                        onLightingSelectArea = vm::lightingSelectArea,
                        onLightingSelectBuilding = vm::lightingSelectBuilding,
                        onLightingSelectLevel = vm::lightingSelectLevel,
                        onLightingSelectRoom = vm::lightingSelectRoom,
                        onLightingRefresh = vm::lightingRefresh,
                        onLightingParseLink = vm::lightingParseLink,
                        onAirconLoadAreas = { force -> vm.initAirconDefaults(); if (force || ui.power.airconAreas.isEmpty()) vm.airconLoadAreas(force) },
                        onAirconSelectArea = vm::airconSelectArea,
                        onAirconSelectBuilding = vm::airconSelectBuilding,
                        onAirconSelectLevel = vm::airconSelectLevel,
                        onAirconSelectRoom = vm::airconSelectRoom,
                        onAirconRefresh = vm::airconRefresh,
                        onAirconParseLink = vm::airconParseLink,
                        onCloudRefreshAll = vm::cloudRefreshAll,
                        initialFocus = electricityFocus,
                    )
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
                        onQueryMultiDay = { off, n, s, e, w, b -> vm.queryMultiDayClassrooms(off, n, s, e, w, b) },
                        onQueryByDate = { iso, s, e, adj, w, b -> vm.queryClassroomsByDate(iso, s, e, adj, w, b) },
                        onQueryMultiDayFromDate = { iso, n, s, e, w, b -> vm.queryMultiDayClassrooms(0, n, s, e, w, b, startDateIso = iso) },
                        periodTimes = ui.persisted.settings.periodTimes,
                        appSettings = ui.persisted.settings,
                        initialDate = classroomParams["date"]?.takeIf { it.isNotBlank() },
                        onToggleFavoriteBuilding = vm::toggleFavoriteBuilding,
                        onToggleFavoriteRoom = vm::toggleFavoriteRoom,
                        onDismiss = { classroomVisible = false },
                        initialDay = classroomParams["day"]?.toIntOrNull(),
                        initialStart = (classroomParams["start"] ?: classroomParams["s"])?.toIntOrNull(),
                        initialEnd = (classroomParams["end"] ?: classroomParams["e"])?.toIntOrNull(),
                        initialWeek = classroomParams["week"]?.toIntOrNull(),
                        initialBuilding = classroomParams["building"]?.takeIf { it.isNotBlank() },
                        initialRoom = classroomParams["room"]?.takeIf { it.isNotBlank() },
                        autoQuery = classroomParams["auto"] == "1",
                        autoQueryKey = classroomParams.entries.sortedBy { it.key }.joinToString("&") { "${it.key}=${it.value}" },
                        onLoadBuildings = vm::loadClassroomBuildings,
                    )
                }
                huishuiVisible -> {
                    BackHandler { huishuiVisible = false }
                    HuishuiScreen(onDismiss = { huishuiVisible = false })
                }
                smartXgVisible -> {
                    BackHandler { smartXgVisible = false }
                    SmartXgScreen(
                        profile = ui.persisted.profile,
                        onDismiss = { smartXgVisible = false },
                    )
                }
                gqekVisible -> {
                    BackHandler { gqekVisible = false }
                    GqekScreen(onDismiss = { gqekVisible = false })
                }
                campusCardVisible -> {
                    BackHandler { campusCardVisible = false }
                    CampusCardScreen(
                        state = ui.persisted,
                        initialTab = campusCardTab,
                        onOpenOfficialWeb = { url -> campusCardVisible = false; fusionInitialUrl = url; fusionVisible = true },
                        onDismiss = { campusCardVisible = false },
                        onNotify = vm::notify,
                    )
                }
                fusionVisible -> {
                    BackHandler { fusionVisible = false }
                    FusionPortalScreen(onDismiss = { fusionVisible = false }, initialUrl = fusionInitialUrl)
                }
                libraryVisible -> {
                    BackHandler { libraryVisible = false }
                    LibraryScreen(
                        onDismiss = { libraryVisible = false },
                        onAddTodo = { vm.saveTodo(it) },
                        initialTab = libraryInitialTab,
                        settings = ui.persisted.settings,
                    )
                }
                servicesVisible -> {
                    BackHandler { servicesVisible = false }
                    ServicesScreen(
                        state = ui.persisted,
                        onBack = { servicesVisible = false },
                        onNavigate = { key -> openRouteKey(key) },
                    )
                }
                jwcVisible -> {
                    BackHandler { jwcVisible = false }
                    JwcScreen(
                        settings = ui.persisted.settings,
                        onToggleJwcAlert = { on -> vm.setAlertKind("jwc", on) },
                        onBack = { jwcVisible = false },
                        onNotify = notifyToast,
                        initialNoticeId = jwcInitialNoticeId,
                    )
                }
                schoolCalendarVisible -> {
                    BackHandler { schoolCalendarVisible = false }
                    SchoolCalendarScreen(
                        semesterStartDate = ui.persisted.settings.semesterStartDate,
                        onApplySemesterStart = { date -> vm.setSemesterStartDate(date) },
                        onBack = { schoolCalendarVisible = false },
                        onNotify = notifyToast,
                    )
                }
                searchVisible -> {
                    BackHandler { searchVisible = false }
                    GlobalSearchScreen(
                        state = ui.persisted,
                        onBack = { searchVisible = false },
                        onNavigateRoute = { key -> openRouteKey(key) },
                        onQuickAddTodo = { title, dueDate ->
                            vm.saveTodo(com.qingmiao.jxau.data.TodoItem(title = title, category = "学习", dueDate = dueDate))
                            notifyToast("已添加待办：$title")
                        },
                    )
                }
                changesVisible -> {
                    BackHandler { changesVisible = false }
                    ScheduleChangesScreen(
                        state = ui.persisted,
                        syncing = ui.syncing,
                        onSync = { vm.sync() },
                        onSetClassAlert = { on -> vm.setAlertKind("class", on) },
                        onSetLeadMinutes = { mins -> vm.setClassBeforeMinutes(mins) },
                        onBack = { changesVisible = false },
                        onNotify = notifyToast,
                    )
                }
                shareTimetableVisible -> {
                    BackHandler { shareTimetableVisible = false }
                    TimetableShareScreen(
                        state = ui.persisted,
                        initialWeek = ui.selectedWeek ?: ui.persisted.semester.currentWeek,
                        onBack = { shareTimetableVisible = false },
                        onNotify = notifyToast,
                        onOpenImport = {
                            shareTimetableVisible = false
                            friendsInitialCode = ""
                            friendsOpenQr = false
                            friendsInitialScan = true
                            friendsVisible = true
                        },
                    )
                }
                fitnessVisible -> {
                    BackHandler { fitnessVisible = false }
                    FitnessScreen(
                        onBack = { fitnessVisible = false },
                        onNotify = notifyToast,
                        onOpenRun = { runTrackerVisible = true },
                    )
                }
                runTrackerVisible -> {
                    BackHandler { runTrackerVisible = false }
                    RunTrackerScreen(
                        onBack = { runTrackerVisible = false },
                        onNotify = notifyToast,
                    )
                }
                examCalendarVisible -> {
                    BackHandler { examCalendarVisible = false }
                    ExamCalendarScreen(onBack = { examCalendarVisible = false })
                }
                campusNoticesVisible -> {
                    BackHandler { campusNoticesVisible = false }
                    CampusNoticesScreen(onBack = { campusNoticesVisible = false })
                }
                campusDirectoryVisible -> {
                    BackHandler { campusDirectoryVisible = false }
                    CampusDirectoryScreen(
                        initialTab = campusDirectoryTab,
                        initialQuery = campusDirectoryQuery,
                        onBack = { campusDirectoryVisible = false },
                    )
                }
                timetableProfilesVisible -> {
                    BackHandler { timetableProfilesVisible = false }
                    TimetableProfilesScreen(
                        state = ui.persisted,
                        onLoadCourses = { courses -> vm.replaceCourses(courses); notifyToast("已加载多课表档案（${courses.size} 门课程）") },
                        onBack = { timetableProfilesVisible = false },
                        onNotify = notifyToast,
                    )
                }
                holidayAdjustVisible -> {
                    BackHandler { holidayAdjustVisible = false }
                    HolidayAdjustScreen(
                        settings = ui.persisted.settings,
                        courses = ui.persisted.courses,
                        onBack = { holidayAdjustVisible = false },
                        onNotify = notifyToast,
                        onOpenSchoolCalendar = { holidayAdjustVisible = false; schoolCalendarVisible = true },
                    )
                }
                nowClassVisible -> {
                    BackHandler { nowClassVisible = false }
                    NowClassScreen(
                        state = ui.persisted,
                        onBack = { nowClassVisible = false },
                        onNotify = notifyToast,
                        onOpenClassroom = { key -> openRouteKey(key) },
                        onOpenHolidayAdjust = { nowClassVisible = false; holidayAdjustVisible = true },
                    )
                }
                libraryBorrowVisible -> {
                    BackHandler { libraryBorrowVisible = false }
                    LibraryBorrowScreen(
                        state = ui.persisted,
                        onBack = { libraryBorrowVisible = false },
                        onNotify = notifyToast,
                        onAddTodo = { todo -> vm.saveTodo(todo); notifyToast("已加入待办：${todo.title}") },
                    )
                }
                sportsVisible -> {
                    BackHandler { sportsVisible = false }
                    SportsNoticeScreen(
                        settings = ui.persisted.settings,
                        onToggleSportAlert = { on -> vm.setAlertKind("sport", on) },
                        onBack = { sportsVisible = false },
                        onNotify = notifyToast,
                        initialNoticeId = sportsInitialNoticeId,
                    )
                }
                creditAuditVisible -> {
                    BackHandler { creditAuditVisible = false }
                    CreditAuditScreen(
                        state = ui.persisted,
                        onBack = { creditAuditVisible = false },
                        onNotify = notifyToast,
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
                        onOpenFusion = { fusionInitialUrl = "https://portal.jxau.edu.cn/"; fusionVisible = true },
                        onOpenLibrary = { libraryVisible = true },
                        onOpenServices = { servicesVisible = true },
                        onOpenAnimeTheme = { animeThemeVisible = true },
                        onOpenCampusCard = { campusCardTab = 1; campusCardVisible = true },
                        onOpenCampusCode = { campusCardTab = 0; campusCardVisible = true },
                        onOpenDiagnostics = { diagnosticVisible = true },
                        onOpenFeedback = { vm.refreshDiagnostic(); feedbackVisible = true },
                        onOpenPrivacy = { privacyVisible = true },
                        onSyncCalendar = {
                            val ctx = appContext
                            val granted = androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.WRITE_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                vm.syncCoursesToCalendar()
                            } else {
                                calendarPermissionLauncher.launch(arrayOf(android.Manifest.permission.READ_CALENDAR, android.Manifest.permission.WRITE_CALENDAR))
                            }
                        },
                        onOpenEncryptedBackup = { mode, text ->
                            pendingEncryptedText = text
                            encryptedBackupMode = mode
                        },
                        onOpenSearch = { searchVisible = true },
                        onOpenJwc = { openRouteKey("jwc") },
                        onOpenSchoolCalendar = { schoolCalendarVisible = true },
                        onOpenScheduleChanges = { changesVisible = true },
                        onOpenShareTimetable = { shareTimetableVisible = true },
                        onOpenFitness = { fitnessVisible = true },
                        onOpenHolidayAdjust = { openRouteKey("holiday_adjust") },
                        onOpenNowClass = { openRouteKey("now_class") },
                        onOpenSportsNotice = { openRouteKey("sports_notice") },
                        onOpenCreditAudit = { openRouteKey("credit_audit") },
                        onOpenTimetableProfiles = { timetableProfilesVisible = true },
                        onOpenRouteKey = { routeKey -> openRouteKey(routeKey) },
                    )
                }
            }
            val encMode = encryptedBackupMode
            val pendingMerge = ui.pendingMerge
            if (pendingMerge != null) {
                MergeConflictDialog(
                    sourceLabel = pendingMerge.sourceLabel,
                    conflicts = pendingMerge.conflicts,
                    onConfirm = vm::resolvePendingMerge,
                    onOverwrite = vm::overwritePendingMerge,
                    onDismiss = vm::dismissPendingMerge,
                )
            }
            if (encMode != null) {
                EncryptedBackupDialog(
                    mode = encMode,
                    onDismiss = { encryptedBackupMode = null },
                    onSubmit = { password ->
                        if (encMode == "export") {
                            val text = vm.exportEncryptedBackup(password)
                            encryptedBackupMode = null
                            // 通过 Android 系统分享发送加密文本，避免内容落入公共剪贴板
                            val shareCtx = appContext
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, text)
                                putExtra(android.content.Intent.EXTRA_SUBJECT, "江农helper加密备份-${java.time.LocalDate.now()}")
                            }
                            runCatching { shareCtx.startActivity(android.content.Intent.createChooser(intent, "保存加密备份")) }
                                .onFailure { vm.notify("无法调起分享，请重试导出") }
                        } else {
                            val ok = vm.importEncryptedBackup(pendingEncryptedText.orEmpty(), password)
                            pendingEncryptedText = null
                            encryptedBackupMode = null
                            if (ok) vm.notify("加密备份已导入")
                        }
                    },
                )
            }
            }
        }
    
            if (ui.update.dialogVisible && ui.update.manifest != null && ui.update.newer) {
                com.qingmiao.jxau.ui.components.UpdateDialog(
                    update = ui.update,
                    onDismiss = vm::dismissUpdateDialog,
                    onDownload = vm::downloadUpdate,
                    onInstall = vm::installDownloadedUpdate,
                    onSkip = vm::skipUpdateVersion,
                )
            }
            if (wpPanel.quickOpen && animeTheme.enabled && !wpPanel.pureMode) {
                WallpaperQuickPanelOverlay(
                    config = animeTheme,
                    dark = darkTheme,
                    onChange = { transform -> vm.updateAnimeTheme { transform(it) } },
                    onEnterPure = {
                        wpPanel.quickOpen = false
                        wpPanel.pureMode = true
                    },
                    onOpenFullTheme = {
                        wpPanel.quickOpen = false
                        wpPanel.requestFullTheme = true
                    },
                    onDismiss = { wpPanel.quickOpen = false },
                )
            }
            if (wpPanel.pureMode) {
                PureWallpaperOverlay(
                    onPrev = { switchPureWallpaper(-1) },
                    onNext = { switchPureWallpaper(1) },
                    onExit = { wpPanel.pureMode = false },
                )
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
    onOpenServices: () -> Unit,
    onOpenCampusCard: () -> Unit = onOpenServices,
    onOpenCampusCode: () -> Unit = onOpenServices,
    onOpenDiagnostics: () -> Unit,
    onOpenFeedback: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onSyncCalendar: () -> Unit = {},
    onOpenEncryptedBackup: (String, String?) -> Unit,
    onOpenSearch: () -> Unit = onOpenServices,
    onOpenJwc: () -> Unit = onOpenServices,
    onOpenSchoolCalendar: () -> Unit = onOpenCountdown,
    onOpenScheduleChanges: () -> Unit = onOpenServices,
    onOpenShareTimetable: () -> Unit = onOpenServices,
    onOpenFitness: () -> Unit = onOpenServices,
    onOpenHolidayAdjust: () -> Unit = onOpenServices,
    onOpenNowClass: () -> Unit = onOpenServices,
    onOpenSportsNotice: () -> Unit = onOpenServices,
    onOpenCreditAudit: () -> Unit = onOpenServices,
    onOpenTimetableProfiles: () -> Unit = {},
    onOpenAnimeTheme: () -> Unit = {},
    onOpenRouteKey: (String) -> Unit = {},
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
        containerColor = if (LocalQmBackdrop.current) Color.Transparent else MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            DockBar(
                tab = tab,
                onSelectTab = onSelectTab,
                onOpenServices = onOpenServices,
                onOpenAnimeTheme = onOpenAnimeTheme,
            )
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
                    energy = ui.power.energy,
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
                    onOpenUJing = onOpenUJing,
                    onOpenParcels = onOpenParcels,
                    onOpenServices = onOpenServices,
                    onOpenCampusCard = onOpenCampusCard,
                    onOpenCampusCode = onOpenCampusCode,
                    onOpenClassroom = onOpenClassroom,
                    onOpenSearch = onOpenSearch,
                    onOpenJwc = onOpenJwc,
                    onOpenSchoolCalendar = onOpenSchoolCalendar,
                    onOpenChanges = onOpenScheduleChanges,
                    onOpenFitness = onOpenFitness,
                    onOpenNowClass = onOpenNowClass,
                    onOpenHolidayAdjust = onOpenHolidayAdjust,
                    onOpenSportsNotice = onOpenSportsNotice,
                    onOpenCreditAudit = onOpenCreditAudit,
                    onOpenAnimeTheme = onOpenAnimeTheme,
                    onOpenRouteKey = onOpenRouteKey,
                    onUpdateSettings = vm::updateSettings,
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
                    onOpenShare = onOpenShareTimetable,
                    onOpenHolidayAdjust = onOpenHolidayAdjust,
                    onOpenNowClass = onOpenNowClass,
                    onOpenProfiles = onOpenTimetableProfiles,
                )
                MainTab.GRADES -> GradesScreen(
                    state = state,
                    syncing = ui.syncing,
                    onSync = vm::sync,
                    onLogin = vm::openLogin,
                    onOpenCreditAudit = onOpenCreditAudit,
                    onSetTargetCredits = vm::setTargetCredits,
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
                    onOpenDiagnostics = onOpenDiagnostics,
                    onOpenFeedback = onOpenFeedback,
                    onOpenPrivacy = onOpenPrivacy,
                    onSyncCalendar = onSyncCalendar,
                    onOpenEncryptedBackup = onOpenEncryptedBackup,
                    onSetAccent = vm::setAccent,
                    onOpenAnimeTheme = onOpenAnimeTheme,
                    onSaveCustomServices = vm::saveCustomServices,
                    onResetCustomServices = vm::resetCustomServices,
                    onSetAlertKind = vm::setAlertKind,
                    onSetQuietHours = vm::setQuietHours,
                        onSetMorningBriefHour = vm::setMorningBriefHour,
                        onTestMorningBriefing = vm::sendTestMorningBriefing,
                    onSetClassBeforeMinutes = vm::setClassBeforeMinutes,
                    onSetBackupReminderDays = vm::setBackupReminderDays,
                    onSetParcelReminderHours = { h -> vm.updateSettings { it.copy(parcelReminderHours = h) } },
                    onMoveNavTab = vm::moveNavTab,
                    onResetNavOrder = vm::resetNavOrder,
                    onCheckUpdate = vm::checkUpdate,
                    onSetUpdateUrl = vm::setUpdateManifestUrl,
                    onSetAutoUpdate = vm::setAutoUpdateCheck,
                    onSkipUpdate = vm::skipUpdateVersion,
                    onUnskipUpdate = vm::unskipUpdateVersion,
                    onDownloadUpdate = vm::downloadUpdate,
                    onInstallUpdate = vm::installDownloadedUpdate,
                    onSetBackgroundSync = vm::setBackgroundSync,
                    onExportIcs = {
                        runCatching { IcsExport.share(appContext, state) }
                            .onFailure { vm.notify("导出日历失败：${it.message?.take(80) ?: "请重试"}") }
                    },
                    update = ui.update,
                    onSaveProfile = vm::saveProfile,
                )
            }
            val animeCfg = LocalQmAnime.current
            if (animeCfg.enabled && animeCfg.mascotEnabled) {
                RimuruMascotCorner(
                    config = animeCfg,
                    onOpenTheme = onOpenAnimeTheme,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 10.dp),
                )
            }
        }
    }
}

private data class DockEntry(val tab: MainTab?, val label: String, val icon: ImageVector)

/**
 * 方案 D 悬浮 Dock：首页 / 课表 / 服务 / 我的 + 命令按钮。
 */
@Composable
private fun DockBar(
    tab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onOpenServices: () -> Unit,
    onOpenAnimeTheme: () -> Unit,
) {
    val anime = LocalQmAnime.current
    val animeNav = anime.enabled && anime.navIconsEnabled
    val entries = listOf(
        DockEntry(MainTab.HOME, "首页", Icons.Rounded.GridView),
        DockEntry(MainTab.TIMETABLE, "课表", Icons.Rounded.CalendarMonth),
        DockEntry(null, "服务", Icons.Rounded.Layers),
        DockEntry(MainTab.MINE, "我的", Icons.Rounded.Person),
    )
    val servicesActive = tab == MainTab.LIFE || tab == MainTab.EXAMS
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp),
        shape = RoundedCornerShape(24.dp),
        color = if (anime.enabled && LocalQmBackdrop.current) {
            if (anime.dockFollowOpacity && anime.globalUiOpacity) {
                QmD.card().copy(alpha = anime.cardOpacity.coerceIn(0.15f, 1f))
            } else {
                QmD.card().copy(alpha = 0.95f)
            }
        } else QmD.card().copy(alpha = 0.95f),
        shadowElevation = 10.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, QmD.border()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(if (animeNav) 68.dp else 64.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
        ) {
            entries.forEachIndexed { index, entry ->
                val selected = if (entry.tab != null) tab == entry.tab else servicesActive
                val onClick: () -> Unit = if (entry.tab != null) {
                    { onSelectTab(entry.tab) }
                } else {
                    onOpenServices
                }
                Box(
                    modifier = Modifier
                        .size(width = 54.dp, height = if (animeNav) 60.dp else 46.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (selected) {
                                if (animeNav) QmD.accentBg() else QmD.ink()
                            } else Color.Transparent,
                        )
                        .testTag("dock:${entry.label}")
                        .clickable(onClick = onClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = if (animeNav) androidx.compose.foundation.layout.Arrangement.Center else androidx.compose.foundation.layout.Arrangement.Top,
                    ) {
                        val showLabel = !animeNav || anime.dockShowLabels
                        if (animeNav) {
                            val stickerKey = animeDockStickerKeys(anime).getOrElse(index) { "" }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) QmD.accent().copy(alpha = 0.20f) else QmD.accentBg()),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (stickerKey.isNotBlank()) {
                                    RimuruSticker(
                                        key = stickerKey,
                                        modifier = Modifier.size(32.dp),
                                        circular = true,
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        alignment = Alignment.TopCenter,
                                        contentDescription = null,
                                    )
                                } else {
                                    Icon(entry.icon, contentDescription = entry.label, tint = QmD.accent(), modifier = Modifier.size(20.dp))
                                }
                            }
                        } else {
                            Icon(
                                entry.icon,
                                contentDescription = entry.label,
                                tint = if (selected) Color(if (LocalQmDark.current) 0xFF0F1E31 else 0xFFFFFFFF) else QmD.sub(),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        if (showLabel) {
                            Spacer(Modifier.height(if (animeNav) 3.dp else 2.dp))
                            Text(
                                entry.label,
                                color = if (selected) {
                                    if (animeNav) QmD.accent() else Color(if (LocalQmDark.current) 0xFF0F1E31 else 0xFFFFFFFF)
                                } else QmD.sub(),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (selected) {
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 3.dp)
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(QmD.accent()),
                        )
                    }
                }
            }
            Box(Modifier.width(1.dp).height(26.dp).background(QmD.border()))
            Surface(
                onClick = if (animeNav) onOpenAnimeTheme else onOpenServices,
                shape = RoundedCornerShape(50),
                color = QmD.accentBg(),
                border = androidx.compose.foundation.BorderStroke(1.dp, QmD.accentLine()),
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (animeNav) {
                        val workshopSticker = animeDockStickerKeys(anime).getOrElse(4) { "" }
                        if (workshopSticker.isNotBlank()) {
                            RimuruSticker(
                                key = workshopSticker,
                                modifier = Modifier.size(38.dp),
                                circular = true,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                contentDescription = "二次元主题工坊",
                            )
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = "二次元主题工坊", tint = QmD.accent(), modifier = Modifier.size(19.dp))
                        }
                    } else {
                        Icon(Icons.Rounded.Terminal, contentDescription = "打开服务广场", tint = QmD.accent(), modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }
}

private fun animeStickerCircleOk(key: String): Boolean =
    com.qingmiao.jxau.data.animeStickerOf(key).circleOk
