package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.XxtWork
import com.qingmiao.jxau.data.buildTodayAgenda
import com.qingmiao.jxau.data.computeLifeSummary
import com.qingmiao.jxau.data.computeGradeStats
import com.qingmiao.jxau.data.computeTodoSummary
import com.qingmiao.jxau.data.formatMoney
import com.qingmiao.jxau.ui.components.BrandMark
import com.qingmiao.jxau.ui.components.Dot
import com.qingmiao.jxau.ui.components.GoldBadge
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmBrand
import com.qingmiao.jxau.ui.theme.courseColor
import com.qingmiao.jxau.ui.theme.heroBrush
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.roundToInt

private const val LIVE_UPCOMING = 0
private const val LIVE_ONGOING = 1
private const val LIVE_ENDED = 2
private const val LIVE_UNKNOWN = 3

private data class LiveCourse(
    val course: Course,
    val startMinute: Int?,
    val endMinute: Int?,
    val status: Int,
)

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
) {
    val today = LocalDate.now()
    val now = LocalTime.now()
    val nowMinute = now.hour * 60 + now.minute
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
    val stats = remember(state.grades) { computeGradeStats(state.grades) }
    val weekCourses = remember(state.courses, week) { state.courses.filter { it.activeIn(week) } }
    val nowDateTime = remember { ZonedDateTime.now() }
    val lifeSummary = remember(state.ledgerEntries, state.lifeSettings, nowDateTime) {
        computeLifeSummary(state.ledgerEntries, state.lifeSettings, nowDateTime)
    }
    val todoSummary = remember(state.todos, today) { computeTodoSummary(state.todos, today) }
    val agenda = remember(state, xxtWorks, today) { buildTodayAgenda(state, xxtWorks, today) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "hero") {
            HomeHero(
                state = state,
                week = week,
                today = today,
                items = todayItems,
                nowMinute = nowMinute,
                syncing = syncing,
                onSync = onSync,
                onOpenMine = onOpenMine,
            )
        }

        item(key = "today_header") {
            Box(Modifier.padding(horizontal = 20.dp)) {
                SectionHeader(
                    title = "今日课程",
                    subtitle = if (todayItems.isEmpty()) "今天没有排课，给自己留一点空白"
                    else "${todayItems.size} 节课 · 第 $week 教学周",
                    action = "全部课表",
                    onAction = onOpenTimetable,
                )
            }
        }

        if (todayItems.isEmpty()) {
            item(key = "today_empty") {
                QmCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(48.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("自由安排的一天", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                if (state.courses.isEmpty()) "还没有课程数据，登录教务同步或手动添加课程。"
                                else "可以整理笔记、复盘本周课程，或者到操场走一走。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp,
                            )
                        }
                    }
                }
            }
        } else {
            items(todayItems, key = { "today_${it.course.id}" }) { item ->
                TodayCourseCard(item, nowMinute, Modifier.padding(horizontal = 20.dp), onClick = onOpenTimetable)
            }
        }

        item(key = "metrics") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricCard(
                    value = "${todayItems.size}",
                    unit = "节",
                    label = "今日课程",
                    modifier = Modifier.weight(1f),
                )
                MetricCard(
                    value = "${weekCourses.size}",
                    unit = "门",
                    label = "本周课程",
                    modifier = Modifier.weight(1f),
                )
                MetricCard(
                    value = stats.headlineAverage?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                    unit = if (stats.headlineAverage != null) "分" else "",
                    label = if (stats.usesCredits) "加权均分" else "平均分",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item(key = "agenda") {
            QmCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("今日 · 本周待处理", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${agenda.pendingWorks} 项作业待完成 · ${agenda.dueTodos} 项待办到期 · ${agenda.upcomingExams} 场考试临近",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Rounded.Assignment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    if (agenda.isEmpty) {
                        Spacer(Modifier.height(8.dp))
                        Text("近两周没有紧急事项，保持节奏。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    agenda.lines.forEach { line ->
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    when (line.route) {
                                        "xxt" -> onOpenXxt()
                                        "exams" -> onOpenExams()
                                        "countdown" -> onOpenCountdown()
                                        "electricity" -> onOpenElectricity()
                                        else -> onOpenLife()
                                    }
                                }
                                .padding(vertical = 4.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (line.urgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    line.kind,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (line.urgent) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(line.text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(line.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        item(key = "actions") {
            QmCard(
                modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 14.dp),
            ) {
                Row(Modifier.fillMaxWidth()) {
                    QuickAction(
                        icon = Icons.Rounded.Sync,
                        label = if (state.isDemo) "登录教务" else "同步数据",
                        tint = MaterialTheme.colorScheme.primary,
                        loading = syncing,
                        modifier = Modifier.weight(1f),
                        onClick = if (state.isDemo) onOpenLogin else onSync,
                    )
                    QuickAction(Icons.Rounded.BarChart, "成绩单", QmBrand.Leaf, Modifier.weight(1f), onClick = onOpenGrades)
                    QuickAction(Icons.Rounded.Assignment, "考试安排", Color(0xFFD99A2B), Modifier.weight(1f), onClick = onOpenExams)
                    QuickAction(Icons.Rounded.Restaurant, "生活助手", Color(0xFFD9772B), Modifier.weight(1f), onClick = onOpenLife)
                }
            }
        }

        item(key = "campus_quick_tools") {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QmCard(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    onClick = onOpenLibrary,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.AutoStories,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Column {
                            Text("查馆藏", style = MaterialTheme.typography.titleSmall, fontSize = 13.sp)
                            Text("图书馆找书", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                QmCard(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    onClick = onOpenElectricity,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = Color(0xFFD99A2B),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Column {
                            Text("查电费", style = MaterialTheme.typography.titleSmall, fontSize = 13.sp)
                            Text("宿舍余额与电量", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item(key = "rhythm") {
            WeekRhythmCard(
                state = state,
                week = week,
                today = today,
                modifier = Modifier.padding(horizontal = 20.dp),
                onClick = onOpenTimetable,
            )
        }

        item(key = "countdown_glance") {
            val upcoming = state.countdowns.mapNotNull { event -> com.qingmiao.jxau.data.countdownDays(event.targetDate)?.takeIf { it >= 0 }?.let { Triple(event, it, event.targetDate) } }.sortedBy { it.second }.firstOrNull()
            QmCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), onClick = onOpenCountdown) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(46.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.EventAvailable, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp)) }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("四六级 · 考试倒计时", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (upcoming != null) Text("${upcoming.first.title} · ${upcoming.third}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                        else Text("尚未设置目标，点击添加四级、六级或考研日期", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                    }
                    if (upcoming != null) Column(horizontalAlignment = Alignment.End) { Text(if (upcoming.second == 0L) "今天" else "${upcoming.second}", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = if (upcoming.second <= 14) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary); Text(if (upcoming.second == 0L) "开考" else "天", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    else Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item(key = "life_glance") {
            LifeGlanceCard(
                summary = lifeSummary,
                pendingTodos = todoSummary.pending,
                overdueTodos = todoSummary.overdue,
                modifier = Modifier.padding(horizontal = 20.dp),
                onClick = onOpenLife,
            )
        }

        item(key = "footer") {
            Text(
                if (state.isDemo) "当前为离线演示数据，所有姓名、成绩、地点与生活账单均为示例" else "教务数据来自江西农业大学教务系统 · 最近同步 ${DateUtils.formatTimestamp(state.lastSyncAt)} · 账本与待办保存在本机",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun HomeHero(
    state: PersistedState,
    week: Int,
    today: LocalDate,
    items: List<LiveCourse>,
    nowMinute: Int,
    syncing: Boolean,
    onSync: () -> Unit,
    onOpenMine: () -> Unit,
) {
    val ongoing = items.firstOrNull { it.status == LIVE_ONGOING }
    val upcoming = items.firstOrNull { it.status == LIVE_UPCOMING }
    val allEnded = items.isNotEmpty() && items.all { it.status == LIVE_ENDED }
    val (statusTitle, statusSubtitle, statusIcon) = when {
        ongoing != null -> {
            val remain = ((ongoing.endMinute ?: nowMinute) - nowMinute).coerceAtLeast(0)
            Triple(
                "正在上课 · 剩余 ${DateUtils.formatDuration(remain)}",
                "${ongoing.course.name}${if (ongoing.course.room.isNotBlank()) " · ${ongoing.course.room}" else ""}",
                Icons.Rounded.MenuBook,
            )
        }
        upcoming != null -> {
            val until = ((upcoming.startMinute ?: nowMinute) - nowMinute).coerceAtLeast(0)
            val startTime = state.settings.periodTimes.getOrNull(upcoming.course.start - 1)?.start.orEmpty()
            Triple(
                "下一节 · ${DateUtils.formatDuration(until)}后",
                "${startTime} ${upcoming.course.name}${if (upcoming.course.room.isNotBlank()) " · ${upcoming.course.room}" else ""}",
                Icons.Rounded.Schedule,
            )
        }
        allEnded -> Triple("今日课程已结束", "今天完成了 ${items.size} 节课，辛苦了", Icons.Rounded.School)
        items.isNotEmpty() -> Triple("今日课程", "共有 ${items.size} 节课，具体时间以教务安排为准", Icons.Rounded.Schedule)
        else -> Triple("今天没有课", "给自己留一点空白，或者去图书馆坐坐", Icons.Rounded.WbSunny)
    }
    val displayName = state.profile.displayName
    val avatarText = displayName.firstOrNull()?.toString() ?: "农"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
            .background(heroBrush())
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 22.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(size = 34.dp)
                Spacer(Modifier.width(8.dp))
                Text("江农helper", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                if (state.isDemo) {
                    Spacer(Modifier.width(8.dp))
                    GoldBadge("演示数据")
                }
                Spacer(Modifier.weight(1f))
                if (syncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                }
                HeroIconButton(Icons.Rounded.Refresh, "同步教务数据", onSync, enabled = !syncing)
                Spacer(Modifier.width(10.dp))
                Surface(
                    onClick = onOpenMine,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.18f),
                    contentColor = Color.White,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(avatarText, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "${DateUtils.greeting()}，$displayName",
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(DateUtils.formatDateCN(today), color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                Spacer(Modifier.width(10.dp))
                Dot(QmBrand.Gold, 4.dp)
                Spacer(Modifier.width(10.dp))
                Text("第 $week 周 · ${DateUtils.weekdayShort(today.dayOfWeek.value)}", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            }
            Spacer(Modifier.height(18.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.13f),
                contentColor = Color.White,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f), modifier = Modifier.size(38.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(statusIcon, contentDescription = null, tint = QmBrand.Gold, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(statusTitle, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(2.dp))
                        Text(statusSubtitle, color = Color.White.copy(alpha = 0.76f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayCourseCard(item: LiveCourse, nowMinute: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = item.course
    val palette = courseColor(c.colorIndex)
    val startTime = if (item.startMinute != null) String.format(Locale.US, "%02d:%02d", item.startMinute / 60, item.startMinute % 60) else "--:--"
    val endTime = if (item.endMinute != null) String.format(Locale.US, "%02d:%02d", item.endMinute / 60, item.endMinute % 60) else ""
    val statusText = when (item.status) {
        LIVE_ONGOING -> "上课中"
        LIVE_UPCOMING -> {
            val minutes = ((item.startMinute ?: nowMinute) - nowMinute).coerceAtLeast(1)
            if (minutes >= 60) "${minutes / 60}小时后" else "${minutes}分钟后"
        }
        LIVE_ENDED -> "已结束"
        else -> ""
    }
    val statusContainer = when (item.status) {
        LIVE_ONGOING -> QmBrand.SuccessGreen.copy(alpha = 0.16f)
        LIVE_UPCOMING -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val statusContent = when (item.status) {
        LIVE_ONGOING -> QmBrand.SuccessGreen
        LIVE_UPCOMING -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    QmCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(48.dp)) {
                Text(startTime, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(2.dp))
                Text(if (endTime.isNotBlank()) "至 $endTime" else "时间待定", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(5.dp))
                Text("${c.start}-${c.end}节", fontSize = 10.sp, color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
            Box(Modifier.width(4.dp).height(58.dp).clip(RoundedCornerShape(50)).background(palette.accent))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        c.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (statusText.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Pill(statusText, statusContainer, statusContent)
                    }
                }
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = palette.accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(c.room.ifBlank { "地点待定" }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (c.teacher.isNotBlank()) {
                        Spacer(Modifier.width(10.dp))
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(2.dp))
                        Text(c.teacher, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(value: String, unit: String, label: String, modifier: Modifier = Modifier) {
    QmCard(modifier = modifier, shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                if (unit.isNotBlank()) {
                    Spacer(Modifier.width(2.dp))
                    Text(unit, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun QuickAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = RoundedCornerShape(15.dp), color = tint.copy(alpha = 0.13f), modifier = Modifier.size(46.dp)) {
            Box(contentAlignment = Alignment.Center) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = tint)
                } else {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun WeekRhythmCard(state: PersistedState, week: Int, today: LocalDate, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val counts = remember(state.courses, week) {
        (1..7).map { day -> state.courses.count { it.day == day && it.activeIn(week) } }
    }
    val max = counts.maxOrNull() ?: 0
    val busiest = if (max > 0) counts.indexOf(max) + 1 else 0

    QmCard(modifier = modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("本周节奏", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (max == 0) "本周暂无课程安排"
                        else "本周 ${(1..7).sumOf { counts[it - 1] }} 节课 · 最忙的是${DateUtils.weekdayShort(busiest)}（${max} 节）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("查看", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (1..7).forEach { day ->
                    val isToday = day == today.dayOfWeek.value
                    val count = counts[day - 1]
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isToday -> MaterialTheme.colorScheme.primary
                                        count > 0 -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "$count",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isToday -> MaterialTheme.colorScheme.onPrimary
                                    count > 0 -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                },
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            DateUtils.weekdayShort(day).removePrefix("周"),
                            fontSize = 11.sp,
                            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LifeGlanceCard(
    summary: com.qingmiao.jxau.data.LifeSummary,
    pendingTodos: Int,
    overdueTodos: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    QmCard(modifier = modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(11.dp), color = Color(0xFFD9772B).copy(alpha = 0.15f), modifier = Modifier.size(32.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = Color(0xFFD9772B), modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text("校园生活", style = MaterialTheme.typography.titleMedium)
                    Text("待办、校园工具与生活记录一目了然", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("去看看", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("校园工具", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(3.dp))
                    Text("U净 · 取件 · 电费", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Box(Modifier.width(1.dp).height(44.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)))
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text("待办事项", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("$pendingTodos", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(4.dp))
                        Text("项未完成", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
                    }
                    if (overdueTodos > 0) {
                        Text("含 $overdueTodos 项已逾期", fontSize = 10.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
                    }
                }
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                )
            }
        }
    }
}
