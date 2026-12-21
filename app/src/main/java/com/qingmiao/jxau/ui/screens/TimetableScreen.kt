package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.qingmiao.jxau.ui.theme.QmBrand
import com.qingmiao.jxau.ui.theme.courseColor
import java.time.LocalDate
import java.util.Locale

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
) {
    val totalWeeks = state.settings.totalWeeks.coerceAtLeast(1)
    val currentWeek = DateUtils.currentWeek(state.settings, state.semester.currentWeek)
    val week = (selectedWeek ?: currentWeek).coerceIn(1, totalWeeks)
    val today = LocalDate.now()
    val listState = rememberLazyListState()
    var detailCourse by remember { mutableStateOf<Course?>(null) }
    var pendingDelete by remember { mutableStateOf<Course?>(null) }

    LaunchedEffect(week, totalWeeks) {
        listState.animateScrollToItem((week - 3).coerceAtLeast(0).coerceAtMost(totalWeeks - 1))
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            PageHero(
                title = "课表",
                subtitle = "${state.semester.termName.ifBlank { "当前学期" }} · 第 $currentWeek 周",
                trailing = {
                    HeroIconButton(Icons.Rounded.Refresh, "同步教务数据", onSync, enabled = !syncing)
                    Spacer(Modifier.width(8.dp))
                    HeroIconButton(Icons.Rounded.Add, "添加课程", onAddCourse)
                },
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { onSelectWeek(week - 1) }, enabled = week > 1) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一周")
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("第 $week 周", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        dateRangeLabel(state, week),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (week != currentWeek) {
                    Surface(
                        onClick = { onSelectWeek(null) },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.height(32.dp),
                    ) {
                        Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text("回到本周", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                } else {
                    Spacer(Modifier.width(48.dp))
                }
                IconButton(onClick = { onSelectWeek(week + 1) }, enabled = week < totalWeeks) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "下一周")
                }
            }

            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            ) {
                items(totalWeeks) { index ->
                    val w = index + 1
                    WeekChip(
                        week = w,
                        selected = w == week,
                        isCurrent = w == currentWeek,
                        onClick = { onSelectWeek(w) },
                    )
                }
            }

            WeekdayHeader(state = state, week = week, today = today)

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
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    TimetableGrid(
                        state = state,
                        week = week,
                        onCourseClick = { detailCourse = it },
                    )
                    Spacer(Modifier.height(20.dp))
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
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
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
                        Modifier
                            .width(6.dp)
                            .height(46.dp)
                            .clip(RoundedCornerShape(50))
                            .background(palette.accent),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(detail.name, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(3.dp))
                        Text(detail.weeksLabel(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    Pill(
                        if (detail.source == Course.SOURCE_JW) "教务同步" else "手动添加",
                        if (detail.source == Course.SOURCE_JW) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        if (detail.source == Course.SOURCE_JW) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                Spacer(Modifier.height(10.dp))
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
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            detailCourse = null
                            onEditCourse(detail)
                        },
                        shape = RoundedCornerShape(15.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("编辑课程")
                    }
                    Button(
                        onClick = {
                            detailCourse = null
                            pendingDelete = detail
                        },
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("删除课程")
                    }
                }
            }
        }
    }

    val deleting = pendingDelete
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            icon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("删除这门课程？") },
            text = {
                Text(
                    "《${deleting.name}》将从本机课表中移除。" +
                        if (deleting.source == Course.SOURCE_JW) "该课程来自教务同步，重新同步后可能再次出现。" else "此操作只影响本机手动课表。",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCourse(deleting)
                        pendingDelete = null
                    },
                ) { Text("删除", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

private fun dateRangeLabel(state: PersistedState, week: Int): String {
    val from = DateUtils.dateFor(state.settings, week, 0) ?: return "可在「我的」中校准教学周"
    val to = from.plusDays(6)
    return "${from.monthValue}月${from.dayOfMonth}日 - ${to.monthValue}月${to.dayOfMonth}日"
}

private fun formatCredit(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

@Composable
private fun WeekChip(week: Int, selected: Boolean, isCurrent: Boolean, onClick: () -> Unit) {
    val container = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = container,
        contentColor = content,
        border = BorderStroke(
            if (isCurrent && !selected) 1.5.dp else 0.5.dp,
            if (isCurrent && !selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.32f),
        ),
        modifier = Modifier.height(38.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("$week", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (isCurrent) {
                Spacer(Modifier.width(3.dp))
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (selected) QmBrand.Gold else MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun WeekdayHeader(state: PersistedState, week: Int, today: LocalDate) {
    val timeColWidth = 34.dp
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val monday = DateUtils.dateFor(state.settings, week, 0)
            Box(Modifier.width(timeColWidth), contentAlignment = Alignment.Center) {
                if (monday != null) {
                    Text("${monday.monthValue}月", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                }
            }
            (0..6).forEach { index ->
                val date = DateUtils.dateFor(state.settings, week, index)
                val isToday = date != null && date == today
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        DateUtils.weekdayShort(index + 1),
                        fontSize = 11.sp,
                        color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            date?.dayOfMonth?.toString() ?: "·",
                            fontSize = 11.sp,
                            color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f), thickness = 0.8.dp)
    }
}

@Composable
private fun TimetableGrid(state: PersistedState, week: Int, onCourseClick: (Course) -> Unit) {
    val rowHeight: Dp = 66.dp
    val timeColWidth: Dp = 34.dp
    val periods = state.settings.periodTimes
    val totalHeight = rowHeight * 12

    Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp).height(totalHeight + 10.dp)) {
        Column(Modifier.fillMaxSize()) {
            repeat(12) { index ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(rowHeight),
                ) {
                    Column(
                        modifier = Modifier.width(timeColWidth).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top,
                    ) {
                        Spacer(Modifier.height(8.dp))
                        Text("${index + 1}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(1.dp))
                        Text(
                            periods.getOrNull(index)?.start ?: "",
                            fontSize = 8.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                        )
                    }
                    Box(Modifier.weight(1f).height(1.dp).padding(top = 0.dp)) {}
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), thickness = 0.6.dp)
            }
        }

        Row(Modifier.fillMaxSize().padding(start = timeColWidth)) {
            (1..7).forEach { day ->
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    if (day >= 6) {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.outline.copy(alpha = 0.045f)))
                    }
                    state.courses
                        .filter { it.day == day && it.start in 1..12 && it.end in it.start..12 }
                        .sortedWith(compareBy<Course> { it.activeIn(week) }.thenBy { it.start }.thenBy { it.end })
                        .forEach { course ->
                            val active = course.activeIn(week)
                            val palette = courseColor(course.colorIndex)
                            val topOffset = rowHeight * (course.start - 1) + 1.5.dp
                            val blockHeight = rowHeight * (course.end - course.start + 1) - 3.dp
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = palette.background,
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = if (active) 0.35f else 0.2f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 1.5.dp)
                                    .offset(y = topOffset)
                                    .height(blockHeight)
                                    .alpha(if (active) 1f else 0.3f)
                                    .clickable { onCourseClick(course) },
                            ) {
                                Column(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 5.dp)) {
                                    Text(
                                        course.name,
                                        color = palette.foreground,
                                        fontSize = 10.sp,
                                        lineHeight = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = if (course.end - course.start + 1 >= 3) 6 else 4,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (course.room.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            "@${course.room}",
                                            color = palette.foreground.copy(alpha = 0.78f),
                                            fontSize = 8.5.sp,
                                            lineHeight = 10.5.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                }
            }
        }
    }
}
