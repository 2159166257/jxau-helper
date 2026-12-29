package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.ui.components.EmptyState
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.InfoRow
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono
import com.qingmiao.jxau.ui.theme.courseColor
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val SLOT_DONE = 0
private const val SLOT_NEXT = 1
private const val SLOT_NORMAL = 2

private data class DaySlot(
    val course: Course,
    val startText: String,
    val endText: String,
    val startMinute: Int?,
    val endMinute: Int?,
    val status: Int,
    val minutesUntil: Int? = null,
)

/**
 * 方案 D「清透仪器舱」课表：
 * 标题 + 周一至周日日期条 + 按时间顺序展开的课程时间流。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
    state: PersistedState,
    selectedWeek: Int?,
    syncing: Boolean,
    onSelectWeek: (Int?) -> Unit,
    onAddCourse: () -> Unit,
    onEditCourse: (Course) -> Unit,
    onDeleteCourse: (Course) -> Unit,
    onSync: () -> Unit,
    onOpenShare: () -> Unit = {},
    onOpenHolidayAdjust: () -> Unit = {},
    onOpenNowClass: () -> Unit = {},
    onOpenProfiles: () -> Unit = {},
) {
    val appCtx = androidx.compose.ui.platform.LocalContext.current
    var tableStyle by remember { mutableStateOf(com.qingmiao.jxau.data.TimetableProfileStore.style(appCtx)) }
    val holidayStore = remember { com.qingmiao.jxau.data.HolidayAdjustStore(appCtx) }
    var holidayRefreshTick by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
            if (ev == androidx.lifecycle.Lifecycle.Event.ON_RESUME) holidayRefreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val holidayRules = remember(holidayStore, holidayRefreshTick) { if (holidayStore.enabled) holidayStore.rules() else emptyMap() }
    val holidayWeeks = remember(holidayStore, holidayRefreshTick) { holidayStore.weekOverrides() }
    val totalWeeks = state.settings.totalWeeks.coerceAtLeast(1)
    val currentWeek = DateUtils.currentWeek(state.settings, state.semester.currentWeek)
    val week = (selectedWeek ?: currentWeek).coerceIn(1, totalWeeks)
    val now = remember { LocalDateTime.now() }
    val today = now.toLocalDate()
    val nowMinute = now.hour * 60 + now.minute
    val weekStart = DateUtils.dateFor(state.settings, week, 0)
    val weekEnd = weekStart?.plusDays(6)
    val weekChipState = rememberLazyListState()
    var detailCourse by remember { mutableStateOf<Course?>(null) }
    var pendingDelete by remember { mutableStateOf<Course?>(null) }
    var selectedDay by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(week, totalWeeks) {
        weekChipState.animateScrollToItem((week - 3).coerceAtLeast(0).coerceAtMost(totalWeeks - 1))
    }

    val days = remember(state.courses, state.settings, week, nowMinute, today, holidayRules, holidayWeeks, holidayStore.skipOfficialBreaks) {
        (1..7).map { day ->
            val date = DateUtils.dateFor(state.settings, week, day - 1)
            if (date == null) return@map Triple(day, null, emptyList<DaySlot>())
            val isToday = date == today
            val effDay = com.qingmiao.jxau.data.HolidayAdjust.effectiveDayOfWeek(date, holidayRules, holidayStore.skipOfficialBreaks)
            val effWeek = com.qingmiao.jxau.data.HolidayAdjust.effectiveWeek(state.settings, state.semester.currentWeek, date, holidayWeeks)
            val items = if (effDay == com.qingmiao.jxau.data.HolidayAdjust.OFF) emptyList() else state.courses
                .filter { it.day == effDay && it.activeIn(effWeek) && it.start in 1..12 && it.end in it.start..12 }
                .sortedWith(compareBy<Course> { it.start }.thenBy { it.end }.thenBy { it.name })
                .map { course ->
                    val startText = state.settings.periodTimes.getOrNull(course.start - 1)?.start.orEmpty()
                    val endText = state.settings.periodTimes.getOrNull(course.end - 1)?.end.orEmpty()
                    val startMinute = DateUtils.parseMinutes(startText)
                    val endMinute = DateUtils.parseMinutes(endText)
                    val status = when {
                        !isToday || startMinute == null || endMinute == null -> SLOT_NORMAL
                        nowMinute > endMinute -> SLOT_DONE
                        nowMinute >= startMinute -> SLOT_NEXT
                        else -> SLOT_NORMAL
                    }
                    val minutesUntil = if (isToday && startMinute != null && nowMinute < startMinute) startMinute - nowMinute else null
                    DaySlot(course, startText, endText, startMinute, endMinute, status, minutesUntil)
                }
            val next = items.firstOrNull { it.status == SLOT_NEXT }
                ?: items.firstOrNull { it.status == SLOT_NORMAL && it.minutesUntil != null }
            Triple(day, date, items.map { if (it === next) it.copy(status = SLOT_NEXT) else it })
        }
    }
    val visibleDays = if (selectedDay == null) days else days.filter { it.first == selectedDay }
    val totalToday = days.firstOrNull { it.second == today }?.third?.size ?: 0

    Box(Modifier.fillMaxSize().background(QmD.paper())) {
        Column(Modifier.fillMaxSize()) {
            PageHero(
                title = "课程时间表",
                subtitle = if (weekStart != null && weekEnd != null) {
                    "WEEK $week / ${weekStart.format(DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.US))} — ${weekEnd.format(DateTimeFormatter.ofPattern("MM.dd", Locale.US))}"
                } else {
                    "${state.semester.termName.ifBlank { "当前学期" }} · 第 $week 周"
                },
                trailing = {
                    HeroIconButton(Icons.Rounded.Layers, "多课表档案", onOpenProfiles)
                    Spacer(Modifier.width(6.dp))
                    HeroIconButton(Icons.Rounded.DateRange, "调休与放假安排", onOpenHolidayAdjust)
                    Spacer(Modifier.width(6.dp))
                    HeroIconButton(Icons.Rounded.Notifications, "当前上课与胶囊", onOpenNowClass)
                    Spacer(Modifier.width(6.dp))
                    HeroIconButton(Icons.Rounded.Share, "分享课表长图", onOpenShare)
                    Spacer(Modifier.width(6.dp))
                    HeroIconButton(Icons.Rounded.Tune, "同步教务数据", onSync, enabled = !syncing)
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        onClick = onAddCourse,
                        shape = RoundedCornerShape(11.dp),
                        color = QmD.accentBg(),
                        contentColor = QmD.accent(),
                        border = BorderStroke(1.dp, QmD.accentLine()),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("课程", fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
                        }
                    }
                },
            )

            // 周次条
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { onSelectWeek(week - 1) }, enabled = week > 1, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一周", tint = QmD.ink(), modifier = Modifier.size(18.dp))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "WEEK $week / $totalWeeks",
                        color = QmD.ink(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = QmMono,
                    )
                    if (week != currentWeek) {
                        Text(
                            "回到本周 $currentWeek",
                            color = QmD.accent(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { onSelectWeek(null) }.padding(vertical = 2.dp),
                        )
                    } else {
                        Text(
                            if (totalToday > 0) "今日 $totalToday 节课" else "今日无课",
                            color = QmD.sub(),
                            fontSize = 10.sp,
                            fontFamily = QmMono,
                        )
                    }
                }
                IconButton(onClick = { onSelectWeek(week + 1) }, enabled = week < totalWeeks, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "下一周", tint = QmD.ink(), modifier = Modifier.size(18.dp))
                }
            }

            LazyRow(
                state = weekChipState,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                items(totalWeeks) { index ->
                    val w = index + 1
                    WeekChip(week = w, selected = w == week, isCurrent = w == currentWeek) { onSelectWeek(w) }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                com.qingmiao.jxau.data.TimetableStyle.entries.forEach { s ->
                    Surface(
                        onClick = { tableStyle = s; com.qingmiao.jxau.data.TimetableProfileStore.setStyle(appCtx, s) },
                        shape = RoundedCornerShape(50),
                        color = if (tableStyle == s) QmD.accentBg() else QmD.card(),
                        contentColor = if (tableStyle == s) QmD.accent() else QmD.sub(),
                        border = BorderStroke(1.dp, if (tableStyle == s) QmD.accent() else QmD.border()),
                    ) { Text(s.label, fontSize = 10.sp, fontWeight = if (tableStyle == s) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) }
                }
                Spacer(Modifier.weight(1f))
                Text("${state.courses.size} 门课", color = QmD.faint(), fontSize = 10.sp, fontFamily = QmMono)
            }

            val conflicts = remember(state.courses) { com.qingmiao.jxau.data.AcademicInsights.detectCourseConflicts(state.courses) }
            if (conflicts.isNotEmpty()) {
                val weekConflicts = conflicts.filter { it.week == week }
                var conflictExpanded by remember { mutableStateOf(false) }
                Surface(
                    onClick = { conflictExpanded = !conflictExpanded },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(13.dp),
                    color = QmD.dangerBg(),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Text(
                            "课表冲突检测：全学期 ${conflicts.size} 处 · 本周 ${weekConflicts.size} 处" + if (conflictExpanded) "" else "（点击展开）",
                            color = QmD.danger(), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        )
                        if (conflictExpanded) {
                            Spacer(Modifier.height(6.dp))
                            (if (weekConflicts.isNotEmpty()) weekConflicts else conflicts.take(6)).forEach {
                                Text("第 ${it.week} 周 ${it.description}", color = QmD.danger(), fontSize = 10.sp, lineHeight = 15.sp)
                            }
                        }
                    }
                }
            }

            // 周一至周日日期条
            Surface(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 6.dp),
                shape = RoundedCornerShape(14.dp),
                color = QmD.borderSoft(),
            ) {
                Row(Modifier.fillMaxWidth().padding(4.dp)) {
                    days.forEach { (day, date, items) ->
                        val isToday = date == today
                        val isSelected = selectedDay == day
                        Surface(
                            onClick = { selectedDay = if (isSelected) null else day },
                            shape = RoundedCornerShape(11.dp),
                            color = if (isSelected || isToday) QmD.card() else Color.Transparent,
                            contentColor = if (isSelected) QmD.accent() else if (isToday) QmD.ink() else QmD.sub(),
                            modifier = Modifier.weight(1f).height(54.dp),
                        ) {
                            Column(
                                Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    DateUtils.weekdayShort(day).uppercase(Locale.US),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = QmMono,
                                    color = if (isSelected) QmD.accent() else QmD.faint(),
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    date?.dayOfMonth?.toString() ?: "·",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = QmMono,
                                )
                                Spacer(Modifier.height(2.dp))
                                Box(
                                    Modifier.size(4.dp).clip(CircleShape).background(
                                        if (items.isEmpty()) Color.Transparent
                                        else if (isSelected || isToday) QmD.accent() else QmD.faint().copy(alpha = 0.5f)
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            if (state.courses.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "本周还是一张白纸",
                        description = "登录教务同步真实课表，或先手动添加一门课程。\n手动添加的课程随时可以编辑和删除。",
                        actionLabel = "手动添加课程",
                        onAction = onAddCourse,
                    )
                }
            } else if (tableStyle == com.qingmiao.jxau.data.TimetableStyle.WEEK_GRID) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 4.dp),
                ) {
                    WeekGridContent(days = days, onCourse = { detailCourse = it })
                    Spacer(Modifier.height(100.dp))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(if (tableStyle == com.qingmiao.jxau.data.TimetableStyle.COMPACT) 6.dp else 14.dp),
                ) {
                    items(visibleDays, key = { "day_${it.first}" }) { (day, date, items) ->
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${DateUtils.weekdayFull(day)} · ${date?.monthValue ?: ""}/${date?.dayOfMonth ?: ""}",
                                    color = QmD.ink(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "${items.size} 节",
                                    color = QmD.faint(),
                                    fontSize = 10.sp,
                                    fontFamily = QmMono,
                                )
                                Spacer(Modifier.weight(1f))
                                if (date == today) {
                                    Pill("TODAY", QmD.okBg(), QmD.ok(), fontSize = 9)
                                }
                            }
                            if (items.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(15.dp),
                                    color = QmD.card(),
                                    border = BorderStroke(1.dp, QmD.borderSoft()),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        "暂无课程 · 自由安排",
                                        color = QmD.faint(),
                                        fontSize = 11.sp,
                                        fontFamily = QmMono,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(if (tableStyle == com.qingmiao.jxau.data.TimetableStyle.COMPACT) 5.dp else 8.dp)) {
                                    items.forEach { slot ->
                                        TimelineSlot(slot = slot, compact = tableStyle == com.qingmiao.jxau.data.TimetableStyle.COMPACT) { detailCourse = slot.course }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val detail = detailCourse
    if (detail != null) {
        val palette = courseColor(detail.colorIndex)
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { detailCourse = null },
            sheetState = sheetState,
            containerColor = QmD.card(),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 26.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.width(5.dp).height(46.dp).clip(RoundedCornerShape(50)).background(palette.accent),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(detail.name, color = QmD.ink(), fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(3.dp))
                        Text(detail.weeksLabel(), color = QmD.sub(), fontSize = 11.sp)
                    }
                    Pill(
                        if (detail.source == Course.SOURCE_JW) "教务同步" else "手动添加",
                        QmD.accentBg(), QmD.accent(),
                    )
                }
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = QmD.border())
                val periodStart = state.settings.periodTimes.getOrNull(detail.start - 1)?.start.orEmpty()
                val periodEnd = state.settings.periodTimes.getOrNull(detail.end - 1)?.end.orEmpty()
                InfoRow("上课时间", "${DateUtils.weekdayFull(detail.day)} 第 ${detail.start}-${detail.end} 节${if (periodStart.isNotBlank()) "  $periodStart-$periodEnd" else ""}")
                InfoRow("上课周次", detail.weeksLabel() + " · 共 ${detail.weeks.size} 周")
                InfoRow("上课地点", detail.room.ifBlank { "待定" })
                InfoRow("任课教师", detail.teacher.ifBlank { "待定" })
                detail.credits?.let { InfoRow("学分", formatCredit(it)) }
                InfoRow("课程备注", detail.note)
                if (detail.source == Course.SOURCE_JW) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "此课程由教务系统同步。编辑或删除只影响本机显示，重新同步后会以教务数据为准。",
                        color = QmD.sub(), fontSize = 10.5.sp, lineHeight = 16.sp,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { detailCourse = null; onEditCourse(detail) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("编辑课程", fontSize = 13.sp)
                    }
                    Button(
                        onClick = { detailCourse = null; pendingDelete = detail },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = QmD.dangerBg(), contentColor = QmD.danger()),
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("删除课程", fontSize = 13.sp)
                    }
                }
            }
        }
    }

    val deleting = pendingDelete
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            icon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = QmD.danger()) },
            title = { Text("删除这门课程？", color = QmD.ink()) },
            text = {
                Text(
                    "《${deleting.name}》将从本机课表中移除。" +
                        if (deleting.source == Course.SOURCE_JW) "该课程来自教务同步，重新同步后可能再次出现。" else "此操作只影响本机手动课表。",
                    color = QmD.sub(),
                )
            },
            confirmButton = {
                TextButton(onClick = { onDeleteCourse(deleting); pendingDelete = null }) {
                    Text("删除", color = QmD.danger(), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消", color = QmD.sub()) } },
            containerColor = QmD.card(),
        )
    }
}

@Composable
private fun WeekGridContent(days: List<Triple<Int, java.time.LocalDate?, List<DaySlot>>>, onCourse: (Course) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(24.dp))
        days.forEach { (day, date, _) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("周${"一二三四五六日".getOrNull(day - 1) ?: ""}", color = QmD.sub(), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                Text(date?.let { "${it.monthValue}/${it.dayOfMonth}" } ?: "·", color = QmD.faint(), fontSize = 8.5.sp, fontFamily = QmMono)
            }
        }
    }
    val byDay = days.associate { it.first to it.third }
    for (period in 1..12) {
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$period", color = QmD.faint(), fontSize = 9.5.sp, fontFamily = QmMono, modifier = Modifier.width(20.dp))
            for (day in 1..7) {
                val slots = byDay[day].orEmpty()
                val slot = slots.firstOrNull { period in it.course.start..it.course.end }
                Box(Modifier.weight(1f).height(if (slot == null) 24.dp else 48.dp).padding(horizontal = 1.5.dp)) {
                    if (slot != null) {
                        val palette = courseColor(slot.course.colorIndex)
                        Surface(
                            onClick = { onCourse(slot.course) },
                            shape = RoundedCornerShape(7.dp),
                            color = palette.background,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (period == slot.course.start) {
                                Column(Modifier.padding(horizontal = 3.dp, vertical = 3.dp)) {
                                    Text(slot.course.name, color = palette.foreground, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 10.sp)
                                    if (slot.course.room.isNotBlank()) Text(slot.course.room, color = palette.foreground.copy(alpha = 0.75f), fontSize = 7.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    } else {
                        Box(Modifier.fillMaxSize().background(QmD.borderSoft().copy(alpha = 0.35f), RoundedCornerShape(5.dp)))
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    Text("点按网格中的课程可查看详情/编辑；第 1-12 节，未排课时显示淡色空格。", color = QmD.faint(), fontSize = 9.5.sp)
}

@Composable
private fun TimelineSlot(slot: DaySlot, compact: Boolean = false, onClick: () -> Unit) {
    val palette = courseColor(slot.course.colorIndex)
    val done = slot.status == SLOT_DONE
    val next = slot.status == SLOT_NEXT
    Row(
        modifier = Modifier.fillMaxWidth().alpha(if (done) 0.62f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.width(44.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                slot.startText.ifBlank { "--:--" },
                color = if (next) QmD.accent() else QmD.ink(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = QmMono,
            )
            Text(
                slot.endText,
                color = QmD.faint(),
                fontSize = 9.sp,
                fontFamily = QmMono,
            )
        }
        Spacer(Modifier.width(10.dp))
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(15.dp),
            color = QmD.card(),
            border = BorderStroke(
                if (next) 1.5.dp else 1.dp,
                if (next) QmD.accent() else QmD.border(),
            ),
            modifier = Modifier.weight(1f),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = if (compact) 6.dp else 10.dp)) {
                Box(
                    Modifier.width(5.dp).height(34.dp).clip(RoundedCornerShape(50)).background(palette.accent),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        slot.course.name,
                        color = QmD.ink(),
                        fontSize = if (compact) 12.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        slot.course.room.ifBlank { null },
                        slot.course.teacher.ifBlank { null },
                        "第 ${slot.course.start}-${slot.course.end} 节",
                    ).joinToString(" · ")
                    Text(
                        meta,
                        color = QmD.sub(),
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                val badge = when {
                    done -> "DONE" to (QmD.borderSoft() to QmD.faint())
                    next -> {
                        val label = slot.minutesUntil?.let { "${it}m 后" } ?: "进行中"
                        label to (QmD.accent() to Color.White)
                    }
                    else -> "第 ${slot.course.start} 节" to (QmD.borderSoft() to QmD.sub())
                }
                Surface(shape = RoundedCornerShape(50), color = badge.second.first, contentColor = badge.second.second) {
                    Text(
                        badge.first,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = QmMono,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekChip(week: Int, selected: Boolean, isCurrent: Boolean, onClick: () -> Unit) {
    val container = if (selected) QmD.ink() else QmD.card()
    val content = if (selected) QmD.card() else QmD.sub()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = container,
        contentColor = content,
        border = BorderStroke(
            if (isCurrent && !selected) 1.5.dp else 1.dp,
            if (isCurrent && !selected) QmD.accent() else QmD.border(),
        ),
        modifier = Modifier.height(34.dp),
    ) {
        Row(Modifier.padding(horizontal = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$week", fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
            if (isCurrent) {
                Spacer(Modifier.width(4.dp))
                Box(Modifier.size(5.dp).clip(CircleShape).background(if (selected) QmD.AccentSoft else QmD.accent()))
            }
        }
    }
}

private fun dateRangeLabel(state: PersistedState, week: Int): String {
    val from = DateUtils.dateFor(state.settings, week, 0) ?: return "可在「我的」中校准教学周"
    val to = from.plusDays(6)
    return "${from.monthValue}月${from.dayOfMonth}日 - ${to.monthValue}月${to.dayOfMonth}日"
}

private fun formatCredit(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
