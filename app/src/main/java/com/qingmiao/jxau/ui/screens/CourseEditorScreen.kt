package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.DEFAULT_PERIOD_TIMES
import com.qingmiao.jxau.data.PeriodTime
import com.qingmiao.jxau.data.WeekMode
import com.qingmiao.jxau.data.weekModeFor
import com.qingmiao.jxau.data.weeksFor
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.COURSE_COLOR_COUNT
import com.qingmiao.jxau.ui.theme.courseColor
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground

@Composable
fun CourseEditorScreen(
    initial: Course?,
    totalWeeks: Int,
    periodTimes: List<PeriodTime>,
    onSave: (Course) -> Unit,
    onDismiss: () -> Unit,
) {
    val isEdit = initial != null
    val initialWeeks = initial?.weeks?.distinct()?.sorted().orEmpty()
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var room by rememberSaveable(initial?.id) { mutableStateOf(initial?.room.orEmpty()) }
    var teacher by rememberSaveable(initial?.id) { mutableStateOf(initial?.teacher.orEmpty()) }
    var creditsText by rememberSaveable(initial?.id) { mutableStateOf(initial?.credits?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty()) }
    var note by rememberSaveable(initial?.id) { mutableStateOf(initial?.note.orEmpty()) }
    var day by rememberSaveable(initial?.id) { mutableStateOf(initial?.day ?: 1) }
    var startPeriod by rememberSaveable(initial?.id) { mutableStateOf(initial?.start ?: 1) }
    var endPeriod by rememberSaveable(initial?.id) { mutableStateOf(initial?.end ?: 2) }
    var startWeek by rememberSaveable(initial?.id) { mutableStateOf(initialWeeks.minOrNull() ?: 1) }
    var endWeek by rememberSaveable(initial?.id) { mutableStateOf((initialWeeks.maxOrNull() ?: minOf(16, totalWeeks)).coerceAtMost(totalWeeks)) }
    var modeName by rememberSaveable(initial?.id) { mutableStateOf(weekModeFor(initialWeeks).name) }
    var colorIndex by rememberSaveable(initial?.id) { mutableStateOf(initial?.colorIndex ?: 0) }
    var error by remember { mutableStateOf<String?>(null) }

    val weeks = remember(startWeek, endWeek, modeName) { weeksFor(startWeek, endWeek, WeekMode.valueOf(modeName)) }
    val previewCourse = remember(weeks) { Course(name = "", day = 1, start = 1, end = 1, weeks = weeks) }
    val startTime = periodTimes.getOrNull(startPeriod - 1)?.start ?: DEFAULT_PERIOD_TIMES.getOrNull(startPeriod - 1)?.start.orEmpty()
    val endTime = periodTimes.getOrNull(endPeriod - 1)?.end ?: DEFAULT_PERIOD_TIMES.getOrNull(endPeriod - 1)?.end.orEmpty()

    fun save() {
        val trimmedName = name.trim()
        val credit = creditsText.trim().toDoubleOrNull()
        when {
            trimmedName.isBlank() -> error = "请填写课程名称"
            creditsText.isNotBlank() && (credit == null || credit < 0.0 || credit > 30.0) -> error = "学分请输入 0–30 之间的数字，或留空"
            startPeriod > endPeriod -> error = "结束节次不能早于开始节次"
            startWeek > endWeek -> error = "结束周不能早于开始周"
            weeks.isEmpty() -> error = "所选周次范围内没有符合条件的周，请调整起止周或单双周类型"
            else -> {
                error = null
                val base = initial ?: Course(name = trimmedName, day = day, start = startPeriod, end = endPeriod)
                onSave(
                    base.copy(
                        name = trimmedName,
                        room = room.trim(),
                        teacher = teacher.trim(),
                        day = day.coerceIn(1, 7),
                        start = startPeriod.coerceIn(1, 12),
                        end = endPeriod.coerceIn(startPeriod.coerceIn(1, 12), 12),
                        weeks = weeks,
                        colorIndex = colorIndex.coerceIn(0, COURSE_COLOR_COUNT - 1),
                        credits = credit,
                        note = note.trim(),
                        source = initial?.source ?: Course.SOURCE_MANUAL,
                    ),
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .qmAnimePageBackground()
            .imePadding(),
    ) {
        PageHero(
            title = if (isEdit) "编辑课程" else "添加课程",
            subtitle = "课程修改只保存在本机，可随时调整",
            onBack = onDismiss,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (error != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, lineHeight = 18.sp)
                    }
                }
            }

            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column {
                    Text("基本信息", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40); error = null },
                        label = { Text("课程名称 *") },
                        placeholder = { Text("例如：高等数学B（上）") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it.take(32) },
                        label = { Text("上课地点") },
                        placeholder = { Text("例如：教学楼A-201") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = teacher,
                            onValueChange = { teacher = it.take(30) },
                            label = { Text("任课教师") },
                            placeholder = { Text("选填") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.4f),
                        )
                        OutlinedTextField(
                            value = creditsText,
                            onValueChange = { input ->
                                creditsText = input.filter { it.isDigit() || it == '.' }.take(5)
                                error = null
                            },
                            label = { Text("学分") },
                            placeholder = { Text("选填") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.8f),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(200) },
                        label = { Text("备注") },
                        placeholder = { Text("课程类别、考试方式、待办提醒……") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column {
                    Text("上课时间", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("星期", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        (1..7).forEach { d ->
                            val selected = day == d
                            Surface(
                                onClick = { day = d },
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        listOf("一", "二", "三", "四", "五", "六", "日")[d - 1],
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OptionPicker(
                            label = "开始节次",
                            value = startPeriod,
                            options = (1..12).toList(),
                            suffix = "节",
                            modifier = Modifier.weight(1f),
                            onSelect = { picked ->
                                startPeriod = picked
                                if (endPeriod < picked) endPeriod = picked
                                error = null
                            },
                        )
                        OptionPicker(
                            label = "结束节次",
                            value = endPeriod,
                            options = (startPeriod..12).toList(),
                            suffix = "节",
                            modifier = Modifier.weight(1f),
                            onSelect = { endPeriod = it; error = null },
                        )
                    }
                    Spacer(Modifier.height(9.dp))
                    Text(
                        "第 $startPeriod-$endPeriod 节 · $startTime – $endTime（作息可在「我的」中调整）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column {
                    Text("上课周次", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OptionPicker(
                            label = "开始周",
                            value = startWeek,
                            options = (1..totalWeeks.coerceAtLeast(1)).toList(),
                            suffix = "周",
                            modifier = Modifier.weight(1f),
                            onSelect = { picked ->
                                startWeek = picked
                                if (endWeek < picked) endWeek = picked
                                error = null
                            },
                        )
                        OptionPicker(
                            label = "结束周",
                            value = endWeek,
                            options = (startWeek..totalWeeks.coerceAtLeast(1)).toList(),
                            suffix = "周",
                            modifier = Modifier.weight(1f),
                            onSelect = { endWeek = it; error = null },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(WeekMode.ALL to "全部周", WeekMode.ODD to "单周", WeekMode.EVEN to "双周").forEach { (m, label) ->
                            val selected = modeName == m.name
                            Surface(
                                onClick = { modeName = m.name; error = null },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).height(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            if (weeks.isEmpty()) "当前设置没有可用周次，请调整。"
                            else "共 ${weeks.size} 周上课 · ${previewCourse.weeksLabel()}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        )
                    }
                }
            }

            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column {
                    Text("颜色标记", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    (0 until COURSE_COLOR_COUNT).chunked(5).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            row.forEach { idx ->
                                val selected = colorIndex == idx
                                val palette = courseColor(idx)
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else palette.accent.copy(alpha = 0.35f),
                                            shape = CircleShape,
                                        )
                                        .padding(4.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent)
                                        .clickable { colorIndex = idx },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = "已选择", tint = Color.White, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                            if (row.size < 5) {
                                repeat(5 - row.size) { Spacer(Modifier.size(42.dp)) }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 12.dp) {
            Button(
                onClick = { save() },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .height(52.dp),
            ) {
                Text(if (isEdit) "保存修改" else "添加到课表", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun OptionPicker(
    label: String,
    value: Int,
    options: List<Int>,
    suffix: String,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth().height(54.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(1.dp))
                    Text("第 $value $suffix", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                }
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 280.dp),
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text("第 $option $suffix") },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp),
                )
            }
        }
    }
}
