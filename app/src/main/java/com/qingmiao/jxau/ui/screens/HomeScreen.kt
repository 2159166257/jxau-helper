package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.BuildConfig
import com.qingmiao.jxau.data.AgendaLine
import com.qingmiao.jxau.data.AppSettings
import com.qingmiao.jxau.ui.components.HomeQuickBar
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.EnergySummary
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.XxtWork
import com.qingmiao.jxau.data.buildTodayAgenda
import com.qingmiao.jxau.data.computeGradeStats
import com.qingmiao.jxau.data.computeLifeSummary
import com.qingmiao.jxau.data.computeTodoSummary
import com.qingmiao.jxau.data.countdownDays
import com.qingmiao.jxau.data.animePaletteOf
import com.qingmiao.jxau.ui.components.RimuruSticker
import com.qingmiao.jxau.ui.components.Dot
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.LocalQmAnime
import com.qingmiao.jxau.ui.theme.LocalQmBackdrop
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.data.AnimeThemeConfig
import com.qingmiao.jxau.data.animeCharacterBadgeLabel
import com.qingmiao.jxau.data.animeCharacterKey
import com.qingmiao.jxau.data.animeMascotQuips
import com.qingmiao.jxau.ui.theme.QmMono
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val LIVE_UPCOMING = 0
private const val LIVE_ONGOING = 1
private const val LIVE_ENDED = 2
private const val LIVE_UNKNOWN = 3

@Composable
private fun HomeAnimeBanner(config: AnimeThemeConfig, onClick: () -> Unit) {
    val palette = animePaletteOf(config.palette)
    val surfaceAlpha = if (LocalQmBackdrop.current) config.cardOpacity.coerceIn(0.08f, 1f) else 1f
    val seriesKey = animeCharacterKey(config)
    val quips = animeMascotQuips(if (seriesKey == "slime") "slime" else seriesKey)
    val greeting = quips[LocalDate.now().dayOfMonth % quips.size]
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, QmD.accentLine()),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            QmD.accentBg().copy(alpha = (surfaceAlpha * 0.9f).coerceIn(0.05f, 1f)),
                            QmD.card().copy(alpha = surfaceAlpha),
                            QmD.accentBg().copy(alpha = (surfaceAlpha * 0.7f).coerceIn(0.04f, 1f)),
                        ),
                    ),
                )
                .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Surface(shape = RoundedCornerShape(50), color = QmD.accent()) {
                    Text(
                        "${animeCharacterBadgeLabel(config)} · ${palette.label}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(greeting, color = QmD.ink(), fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
                Spacer(Modifier.height(3.dp))
                Text(
                    "换壁纸 · 配色 · 按键图案 · 看板娘  →",
                    color = QmD.accent(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            RimuruSticker(
                key = config.mascot,
                modifier = Modifier.size(width = 72.dp, height = 76.dp),
                contentDescription = animeCharacterBadgeLabel(config),
            )
        }
    }
}

private data class LiveCourse(
    val course: Course,
    val startMinute: Int?,
    val endMinute: Int?,
    val status: Int,
)

/**
 * 方案 D「清透仪器舱」首页：
 * 品牌状态栏 → 命令搜索 → 时间仪表卡 → 2×2 仪器卡 → 快捷控制矩阵。
 */
@Composable
fun HomeScreen(
    state: PersistedState,
    syncing: Boolean,
    xxtWorks: List<XxtWork> = emptyList(),
    onSync: () -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenGrades: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenLife: () -> Unit,
    onOpenCountdown: () -> Unit,
    onOpenMine: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenXxt: () -> Unit = {},
    onOpenElectricity: () -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    energy: EnergySummary? = null,
    onOpenUJing: () -> Unit = {},
    onOpenParcels: () -> Unit = {},
    onOpenServices: () -> Unit = {},
    onOpenCampusCard: () -> Unit = {},
    onOpenCampusCode: () -> Unit = {},
    onOpenClassroom: () -> Unit = {},
    onOpenSearch: () -> Unit = onOpenServices,
    onOpenJwc: () -> Unit = onOpenServices,
    onOpenSchoolCalendar: () -> Unit = onOpenCountdown,
    onOpenChanges: () -> Unit = onOpenServices,
    onOpenFitness: () -> Unit = onOpenServices,
    onOpenNowClass: () -> Unit = onOpenServices,
    onOpenHolidayAdjust: () -> Unit = onOpenServices,
    onOpenSportsNotice: () -> Unit = onOpenServices,
    onOpenCreditAudit: () -> Unit = onOpenServices,
    onOpenAnimeTheme: () -> Unit = {},
    onOpenRouteKey: (String) -> Unit = {},
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit = {},
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = LocalDateTime.now()
        }
    }
    val today = now.toLocalDate()
    val time = now.toLocalTime()
    val nowMinute = time.hour * 60 + time.minute
    val dayOfWeek = today.dayOfWeek.value
    val week = DateUtils.currentWeek(state.settings, state.semester.currentWeek, today)
    val periods = state.settings.periodTimes

    val todayItems = remember(state.courses, state.settings, week, dayOfWeek, nowMinute) {
        state.courses.filter { it.day == dayOfWeek && it.activeIn(week) }
            .sortedWith(compareBy<Course> { it.start }.thenBy { it.name })
            .map { course ->
                val startMin = periods.getOrNull(course.start - 1)?.let { DateUtils.parseMinutes(it.start) }
                val endMin = periods.getOrNull(course.end - 1)?.let { DateUtils.parseMinutes(it.end) }
                val status = if (startMin == null || endMin == null) LIVE_UNKNOWN
                else if (nowMinute < startMin) LIVE_UPCOMING
                else if (nowMinute <= endMin) LIVE_ONGOING
                else LIVE_ENDED
                LiveCourse(course, startMin, endMin, status)
            }
    }
    val ongoing = todayItems.firstOrNull { it.status == LIVE_ONGOING }
    val nextCourse = todayItems.firstOrNull { it.status == LIVE_UPCOMING || it.status == LIVE_UNKNOWN }
    val stats = remember(state.grades) { computeGradeStats(state.grades) }
    val weekCourses = remember(state.courses, week) { state.courses.filter { it.activeIn(week) } }
    val nowDateTime = remember { ZonedDateTime.now() }
    val lifeSummary = remember(state.ledgerEntries, state.lifeSettings, nowDateTime) {
        computeLifeSummary(state.ledgerEntries, state.lifeSettings, nowDateTime)
    }
    val todoSummary = remember(state.todos, today) { computeTodoSummary(state.todos, today) }
    val agenda = remember(state, xxtWorks, today) { buildTodayAgenda(state, xxtWorks, today) }

    val upcomingEvents = remember(state.countdowns, today) {
        state.countdowns.mapNotNull { event ->
            countdownDays(event.targetDate, today)?.takeIf { it >= 0 }?.let { event to it }
        }.sortedBy { it.second }
    }
    val nearestExam = remember(state.exams, today) {
        state.exams.mapNotNull { exam ->
            DateUtils.examStartDateTime(exam)?.takeIf { !it.isBefore(today.atStartOfDay()) }?.let { exam to it }
        }.minByOrNull { it.second }
    }

    val animeCfg = LocalQmAnime.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(QmD.paper()),
        contentPadding = PaddingValues(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "topbar") {
            HomeTopBar(
                syncing = syncing,
                now = now,
                onSync = onSync,
            )
        }
        item(key = "quick_bar_self") {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                HomeQuickBar(
                    settings = state.settings,
                    onOpenRoute = { key -> onOpenRouteKey(key) },
                    onUpdateSettings = onUpdateSettings,
                )
            }
        }
        item(key = "cmdbar") {
            HomeCommandBar(onClick = onOpenSearch)
        }
        if (animeCfg.enabled && animeCfg.homeBannerEnabled) {
            item(key = "anime_banner") {
                HomeAnimeBanner(
                    config = animeCfg,
                    onClick = onOpenAnimeTheme,
                )
            }
        }
        item(key = "clock_card") {
            ClockInstrumentCard(
                today = today,
                week = week,
                time = time,
                nowMinute = nowMinute,
                ongoing = ongoing,
                nextCourse = nextCourse,
                syncing = syncing,
                onOpenTimetable = onOpenTimetable,
            )
        }
        item(key = "metrics") {
            MetricsGrid(
                stats = stats,
                energy = energy,
                nearestExam = nearestExam,
                upcomingEvents = upcomingEvents,
                weekCourses = weekCourses.size,
                onOpenGrades = onOpenGrades,
                onOpenElectricity = onOpenElectricity,
                onOpenExams = onOpenExams,
                onOpenCountdown = onOpenCountdown,
            )
        }
        item(key = "quick_header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("快捷控制", color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(
                    "全部服务",
                    color = QmD.accent(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = QmMono,
                    modifier = Modifier.clickable(onClick = onOpenServices).padding(4.dp),
                )
            }
        }
        item(key = "quick_grid") {
            QuickGrid(
                state = state,
                energy = energy,
                xxtWorks = xxtWorks,
                agenda = agenda,
                todoPending = todoSummary.pending,
                monthExpense = lifeSummary.monthExpense,
                onOpenClassroom = onOpenClassroom,
                onOpenLibrary = onOpenLibrary,
                onOpenParcels = onOpenParcels,
                onOpenUJing = onOpenUJing,
                onOpenXxt = onOpenXxt,
                onOpenLife = onOpenLife,
                onOpenServices = onOpenServices,
                onOpenMine = onOpenMine,
                onOpenCampusCard = onOpenCampusCard,
                onOpenCampusCode = onOpenCampusCode,
                onOpenJwc = onOpenJwc,
                onOpenSchoolCalendar = onOpenSchoolCalendar,
                onOpenChanges = onOpenChanges,
                onOpenFitness = onOpenFitness,
                onOpenNowClass = onOpenNowClass,
                onOpenHolidayAdjust = onOpenHolidayAdjust,
                onOpenSportsNotice = onOpenSportsNotice,
                onOpenCreditAudit = onOpenCreditAudit,
            )
        }
        item(key = "agenda") {
            HomeAgendaCard(
                agenda = agenda,
                todoPending = todoSummary.pending,
                todoOverdue = todoSummary.overdue,
                onOpenXxt = onOpenXxt,
                onOpenExams = onOpenExams,
                onOpenCountdown = onOpenCountdown,
                onOpenElectricity = onOpenElectricity,
                onOpenLife = onOpenLife,
            )
        }
        item(key = "footer") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp)) {
                if (state.isDemo) {
                    Text(
                        "当前为演示数据 · 登录教务后同步真实课表与成绩",
                        color = QmD.faint(),
                        fontSize = 10.5.sp,
                        fontFamily = QmMono,
                        modifier = Modifier.clickable(onClick = onOpenLogin).padding(vertical = 2.dp),
                    )
                }
                if (state.lastSyncAt > 0) {
                    Text(
                        "LAST SYNC · ${DateUtils.formatTimestamp(state.lastSyncAt)}",
                        color = QmD.faint(),
                        fontSize = 10.sp,
                        fontFamily = QmMono,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeTopBar(syncing: Boolean, now: LocalDateTime, onSync: () -> Unit) {
    val timeText = String.format(Locale.US, "%02d:%02d", now.hour, now.minute)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (LocalQmAnime.current.enabled && LocalQmBackdrop.current) androidx.compose.ui.graphics.Color.Transparent else QmD.paper())
            .statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("jxa", color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
            Text("//", color = QmD.accent(), fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
            Text("os", color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
            Spacer(Modifier.width(8.dp))
            Surface(shape = RoundedCornerShape(50), color = QmD.borderSoft()) {
                Text(
                    "v${BuildConfig.VERSION_NAME}",
                    color = QmD.sub(),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = QmMono,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onSync).padding(4.dp),
            ) {
                Dot(color = if (syncing) QmD.warn() else QmD.ok(), size = 6.dp)
                Spacer(Modifier.width(5.dp))
                Text(
                    if (syncing) "同步中…" else "教务在线 · $timeText",
                    color = QmD.sub(),
                    fontSize = 10.sp,
                    fontFamily = QmMono,
                    fontWeight = FontWeight.Medium,
                )
                if (syncing) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.Refresh, contentDescription = "同步中", tint = QmD.accent(), modifier = Modifier.size(12.dp))
                }
            }
            if (LocalQmAnime.current.enabled && com.qingmiao.jxau.ui.components.LocalWallpaperPanel.current != null) {
                Spacer(Modifier.width(4.dp))
                com.qingmiao.jxau.ui.components.WallpaperTopButton()
            }
        }
    }
}

@Composable
private fun HomeCommandBar(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = QmD.card(),
        border = androidx.compose.foundation.BorderStroke(1.dp, QmD.border()),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(44.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = QmD.sub(), modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "搜索课程、功能、服务…",
                color = QmD.faint(),
                fontSize = 12.5.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(shape = RoundedCornerShape(7.dp), color = QmD.borderSoft()) {
                Text(
                    "⌘ K",
                    color = QmD.sub(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = QmMono,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun ClockInstrumentCard(
    today: LocalDate,
    week: Int,
    time: LocalTime,
    nowMinute: Int,
    ongoing: LiveCourse?,
    nextCourse: LiveCourse?,
    syncing: Boolean,
    onOpenTimetable: () -> Unit,
) {
    val accent = QmD.accent()
    val dateLabel = "${String.format(Locale.US, "%02d.%02d", today.monthValue, today.dayOfMonth)} " +
        "${today.dayOfWeek.name.take(3)} · WEEK $week"
    val clock = String.format(Locale.US, "%02d:%02d", time.hour, time.minute)
    val focus = ongoing ?: nextCourse
    val focusStart = focus?.startMinute
    val focusEnd = focus?.endMinute
    val statusText: String
    val statusBg: Color
    val statusFg: Color
    val minutesInfo: String
    if (ongoing != null && focusStart != null && focusEnd != null) {
        val elapsed = (nowMinute - focusStart).coerceIn(0, focusEnd - focusStart)
        val total = (focusEnd - focusStart).coerceAtLeast(1)
        statusText = "● 上课中 $elapsed/$total min"
        statusBg = QmD.okBg()
        statusFg = QmD.ok()
        minutesInfo = "进行中"
    } else if (nextCourse != null && focusStart != null) {
        val remain = (focusStart - nowMinute).coerceAtLeast(0)
        statusText = "● 即将上课"
        statusBg = QmD.okBg()
        statusFg = QmD.ok()
        minutesInfo = "还有 ${remain} 分钟"
    } else {
        statusText = if (syncing) "● 同步中" else "● 已结束"
        statusBg = QmD.borderSoft()
        statusFg = QmD.sub()
        minutesInfo = "今日无课"
    }
    val nextStartText = if (ongoing != null) {
        nextCourse?.startMinute?.let { String.format(Locale.US, "%02d:%02d", it / 60, it % 60) } ?: "--:--"
    } else {
        nextCourse?.startMinute?.let { String.format(Locale.US, "%02d:%02d", it / 60, it % 60) } ?: "--:--"
    }
    val nextSub = when {
        ongoing != null && nextCourse != null -> "下一节课"
        ongoing != null -> "今天最后一节"
        nextCourse != null -> "下一节课"
        else -> "今日课程"
    }
    val nextDetail = when {
        ongoing != null && nextCourse?.startMinute != null ->
            "in ${(nextCourse.startMinute - nowMinute).coerceAtLeast(0)} min"
        ongoing != null -> "已无后续"
        nextCourse?.startMinute != null -> "in ${(nextCourse.startMinute - nowMinute).coerceAtLeast(0)} min"
        else -> "自由安排"
    }
    val dark = QmD.paper() != QmD.Paper
    val cardStart = QmD.card()
    val cardEnd = if (dark) Color(0xFF121A2A) else Color(0xFFF8F9FF)
    val gridLine = if (dark) Color(0xFF1A2130) else Color(0xFFEEF0F5)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(cardStart, cardEnd))),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val step = 22.dp.toPx()
            val line = gridLine
            var x = step
            while (x < size.width) {
                drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = step
            while (y < size.height) {
                drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, QmD.border(), RoundedCornerShape(20.dp))
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    dateLabel,
                    color = QmD.sub(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = QmMono,
                    letterSpacing = 0.6.sp,
                )
                Spacer(Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(50), color = statusBg) {
                    Text(
                        statusText,
                        color = statusFg,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = QmMono,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    clock,
                    color = QmD.ink(),
                    fontSize = 54.sp,
                    lineHeight = 56.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = QmMono,
                    letterSpacing = (-2).sp,
                )
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 6.dp)) {
                    Text(nextSub, color = QmD.sub(), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        nextStartText,
                        color = accent,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = QmMono,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(nextDetail, color = QmD.sub(), fontSize = 10.sp, fontFamily = QmMono)
                }
            }
            Spacer(Modifier.height(14.dp))
            val focusCourse = focus?.course
            if (focusCourse != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = QmD.card().copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, QmD.border()),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(56.dp).clickable(onClick = onOpenTimetable),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .padding(vertical = 10.dp)
                                .width(3.dp)
                                .height(36.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accent),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                focusCourse.name,
                                color = QmD.ink(),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            val meta = listOfNotNull(
                                focusCourse.room.takeIf { it.isNotBlank() },
                                focusCourse.teacher.takeIf { it.isNotBlank() },
                                focusStart?.let { s -> focusEnd?.let { e -> "${String.format(Locale.US, "%02d:%02d", s / 60, s % 60)}–${String.format(Locale.US, "%02d:%02d", e / 60, e % 60)}" } },
                            ).joinToString(" · ")
                            Text(
                                meta.ifBlank { minutesInfo },
                                color = QmD.sub(),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = QmD.accentBg(),
                            modifier = Modifier.padding(end = 10.dp).size(28.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.NorthEast, contentDescription = "查看课表", tint = accent, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = QmD.card().copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, QmD.border()),
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenTimetable),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.EventAvailable, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "今天没有排课，给自己留一点空白",
                            color = QmD.sub(),
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = QmD.faint(), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricsGrid(
    stats: com.qingmiao.jxau.data.GradeStats,
    energy: EnergySummary?,
    nearestExam: Pair<com.qingmiao.jxau.data.ExamRecord, LocalDateTime>?,
    upcomingEvents: List<Pair<com.qingmiao.jxau.data.CountdownEvent, Long>>,
    weekCourses: Int,
    onOpenGrades: () -> Unit,
    onOpenElectricity: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenCountdown: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            // 加权均分
            QmCard(
                modifier = Modifier.weight(1f).height(116.dp),
                contentPadding = PaddingValues(12.dp),
                onClick = onOpenGrades,
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("加权均分", color = QmD.sub(), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (stats.usesCredits) "加权" else "均分",
                            color = QmD.ok(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = QmMono,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            stats.headlineAverage?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                            color = QmD.ink(),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = QmMono,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("分", color = QmD.sub(), fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Sparkline(
                        values = listOf<Float>(
                            (stats.weightedAverage ?: 0.0).toFloat(),
                            (stats.simpleAverage ?: 0.0).toFloat(),
                            (stats.gpa4?.times(25.0) ?: 0.0).toFloat(),
                            (stats.earnedCredits % 100.0).toFloat(),
                            ((stats.headlineAverage ?: 0.0) + 2.0).coerceAtMost(100.0).toFloat(),
                        ),
                        color = QmD.accent(),
                        modifier = Modifier.fillMaxWidth().height(22.dp),
                    )
                }
            }
            // 宿舍电费
            QmCard(
                modifier = Modifier.weight(1f).height(116.dp),
                contentPadding = PaddingValues(12.dp),
                onClick = onOpenElectricity,
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("宿舍电费", color = QmD.sub(), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        Text(
                            when {
                                energy == null -> "未查"
                                energy.balanceYuan <= 10.0 -> "偏低"
                                else -> "正常"
                            },
                            color = if (energy != null && energy.balanceYuan <= 10.0) QmD.warn() else QmD.ok(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = QmMono,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            energy?.let { String.format(Locale.US, "%.1f", it.balanceYuan) } ?: "--",
                            color = QmD.ink(),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = QmMono,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("元", color = QmD.sub(), fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    MiniBars(
                        energy?.let { (it.balanceYuan / 100.0).toFloat().coerceIn(0.08f, 1f) } ?: 0f,
                        modifier = Modifier.fillMaxWidth().height(22.dp),
                    )
                }
            }
        }
        // 考试倒计时（跨两列）
        QmCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            onClick = if (nearestExam != null) onOpenExams else if (upcomingEvents.isNotEmpty()) onOpenCountdown else onOpenExams,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(10.dp), color = QmD.accentBg(), modifier = Modifier.size(34.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            nearestExam != null -> nearestExam.first.name
                            upcomingEvents.isNotEmpty() -> upcomingEvents.first().first.title
                            else -> "考试倒计时"
                        },
                        color = QmD.ink(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        when {
                            nearestExam != null -> {
                                val dt = nearestExam.second
                                "${dt.monthValue}月${dt.dayOfMonth}日 ${String.format(Locale.US, "%02d:%02d", dt.hour, dt.minute)}" +
                                    (nearestExam.first.room.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
                            }
                            upcomingEvents.isNotEmpty() -> upcomingEvents.first().first.targetDate
                            else -> "还没有考试或倒计时安排"
                        },
                        color = QmD.sub(),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    val days = nearestExam?.let { java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), it.second.toLocalDate()).coerceAtLeast(0) }
                        ?: upcomingEvents.firstOrNull()?.second
                    Text(
                        when {
                            days != null -> "${days}天"
                            else -> "—"
                        },
                        color = QmD.accent(),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = QmMono,
                    )
                    Text(
                        if (days != null) "倒计时" else "暂无",
                        color = QmD.sub(),
                        fontSize = 9.5.sp,
                        fontFamily = QmMono,
                    )
                }
            }
        }
    }
}

@Composable
private fun Sparkline(values: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val min = values.min()
        val max = values.max()
        val range = (max - min).takeIf { it > 0.001f } ?: 1f
        val stepX = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX
            val y = size.height - ((v - min) / range) * (size.height - 4f) - 2f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        val last = values.last()
        val lastY = size.height - ((last - min) / range) * (size.height - 4f) - 2f
        drawCircle(color, radius = 2.5.dp.toPx(), center = Offset(size.width, lastY))
    }
}

@Composable
private fun MiniBars(level: Float, modifier: Modifier = Modifier) {
    val activeColor = QmD.AccentSoft
    val idleColor = QmD.border()
    Canvas(modifier) {
        val bars = 7
        val gap = 3.dp.toPx()
        val barW = (size.width - gap * (bars - 1)) / bars
        for (i in 0 until bars) {
            val h = size.height * (0.35f + 0.65f * ((i + 1) / bars.toFloat()) * (0.4f + 0.6f * level))
            val x = i * (barW + gap)
            val active = i >= bars - 3
            drawRoundRect(
                color = if (active) activeColor else idleColor,
                topLeft = Offset(x, size.height - h),
                size = androidx.compose.ui.geometry.Size(barW, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
            )
        }
    }
}

private data class QuickItem(
    val label: String,
    val icon: ImageVector,
    val status: String,
    val onClick: () -> Unit,
    val comingSoon: Boolean = false,
)

@Composable
private fun QuickGrid(
    state: PersistedState,
    energy: EnergySummary?,
    xxtWorks: List<XxtWork>,
    agenda: com.qingmiao.jxau.data.TodayAgenda,
    todoPending: Int,
    monthExpense: Double,
    onOpenClassroom: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenParcels: () -> Unit,
    onOpenUJing: () -> Unit,
    onOpenXxt: () -> Unit,
    onOpenLife: () -> Unit,
    onOpenServices: () -> Unit,
    onOpenMine: () -> Unit,
    onOpenCampusCard: () -> Unit = onOpenServices,
    onOpenCampusCode: () -> Unit = onOpenServices,
    onOpenJwc: () -> Unit = onOpenServices,
    onOpenSchoolCalendar: () -> Unit = onOpenServices,
    onOpenChanges: () -> Unit = onOpenServices,
    onOpenFitness: () -> Unit = onOpenServices,
    onOpenNowClass: () -> Unit = onOpenServices,
    onOpenHolidayAdjust: () -> Unit = onOpenServices,
    onOpenSportsNotice: () -> Unit = onOpenServices,
    onOpenCreditAudit: () -> Unit = onOpenServices,
) {
    val items = listOf(
        QuickItem("空教室", Icons.Rounded.School, "空闲查询", onOpenClassroom),
        QuickItem("图书馆", Icons.Rounded.AutoStories, "馆藏找书", onOpenLibrary),
        QuickItem("取件码", Icons.Rounded.LocalLaundryService, "${state.parcels.count { !it.picked }} 件待取", onOpenParcels),
        QuickItem("U净洗衣", Icons.Rounded.LocalLaundryService, "空闲与扫码", onOpenUJing),
        QuickItem("作业", Icons.AutoMirrored.Rounded.Assignment, "${agenda.pendingWorks} 项待做", onOpenXxt),
        QuickItem("账本", Icons.Rounded.AccountBalanceWallet, "本月 ¥${String.format(Locale.US, "%.0f", monthExpense)}", onOpenLife),
        QuickItem("校园卡", Icons.Rounded.CreditCard, "一卡通入口", onOpenCampusCard),
        QuickItem("校园码", Icons.Rounded.QrCode2, "官方码直达", onOpenCampusCode),
        QuickItem("教务处", Icons.Rounded.AccountBalanceWallet, "公告与选课", onOpenJwc),
        QuickItem("校历", Icons.Rounded.DateRange, "校历与假期", onOpenSchoolCalendar),
        QuickItem("调休安排", Icons.Rounded.DateRange, "放假与补课", onOpenHolidayAdjust),
        QuickItem("当前上课", Icons.Rounded.EventAvailable, "教室与胶囊", onOpenNowClass),
        QuickItem("调课提醒", Icons.Rounded.Notifications, "变动与闹钟", onOpenChanges),
        QuickItem("体测乐跑", Icons.Rounded.DirectionsRun, "国标自测", onOpenFitness),
        QuickItem("体育通知", Icons.Rounded.EmojiEvents, "体测与场馆", onOpenSportsNotice),
        QuickItem("学分审计", Icons.Rounded.School, "毕业缺口", onOpenCreditAudit),
    )
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.chunked(4).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { item ->
                    Surface(
                        onClick = item.onClick,
                        shape = RoundedCornerShape(16.dp),
                        color = QmD.card(),
                        border = androidx.compose.foundation.BorderStroke(1.dp, QmD.border()),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                item.icon,
                                contentDescription = item.label,
                                tint = if (item.comingSoon) QmD.faint() else QmD.ink(),
                                modifier = Modifier.size(21.dp),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                item.label,
                                color = if (item.comingSoon) QmD.sub() else QmD.ink(),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                            Spacer(Modifier.height(1.dp))
                            Text(
                                item.status,
                                color = QmD.faint(),
                                fontSize = 8.5.sp,
                                fontFamily = QmMono,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeAgendaCard(
    agenda: com.qingmiao.jxau.data.TodayAgenda,
    todoPending: Int,
    todoOverdue: Int,
    onOpenXxt: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenCountdown: () -> Unit,
    onOpenElectricity: () -> Unit,
    onOpenLife: () -> Unit,
) {
    QmCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = PaddingValues(14.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("今日 · 本周待处理", color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(
                    "TODO $todoPending" + if (todoOverdue > 0) " · 逾期 $todoOverdue" else "",
                    color = if (todoOverdue > 0) QmD.danger() else QmD.sub(),
                    fontSize = 9.5.sp,
                    fontFamily = QmMono,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "${agenda.pendingWorks} 项作业待完成 · ${agenda.dueTodos} 项待办到期 · ${agenda.upcomingExams} 场考试临近",
                color = QmD.sub(),
                fontSize = 11.sp,
            )
            if (agenda.isEmpty) {
                Spacer(Modifier.height(10.dp))
                Text("近两周没有紧急事项，保持节奏。", color = QmD.faint(), fontSize = 11.5.sp)
            }
            agenda.lines.take(4).forEachIndexed { index, line ->
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(QmD.borderSoft()))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            when (line.route) {
                                "xxt" -> onOpenXxt()
                                "exams" -> onOpenExams()
                                "countdown" -> onOpenCountdown()
                                "electricity" -> onOpenElectricity()
                                else -> onOpenLife()
                            }
                        }
                        .padding(vertical = 8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (line.urgent) QmD.dangerBg() else QmD.accentBg(),
                    ) {
                        Text(
                            line.kind,
                            color = if (line.urgent) QmD.danger() else QmD.accent(),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = QmMono,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(line.text, color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(line.detail, color = QmD.sub(), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = QmD.faint(), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
