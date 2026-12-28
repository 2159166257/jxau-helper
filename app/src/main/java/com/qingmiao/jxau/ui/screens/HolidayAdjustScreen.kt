package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.AppSettings
import com.qingmiao.jxau.data.BackgroundScheduler
import com.qingmiao.jxau.data.ClassAlarmScheduler
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.HolidayAdjust
import com.qingmiao.jxau.data.HolidayAdjustStore
import com.qingmiao.jxau.ui.components.EmptyState
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HolidayAdjustScreen(
    settings: AppSettings,
    courses: List<Course>,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    onOpenSchoolCalendar: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val store = remember { HolidayAdjustStore(ctx) }
    val scope = rememberCoroutineScope()

    var refreshTick by remember { mutableIntStateOf(0) }
    val rules = remember(refreshTick) { store.rules() }
    val weekOverrides = remember(refreshTick) { store.weekOverrides() }
    val storeEnabled = remember(refreshTick) { store.enabled }
    val skipBreaks = remember(refreshTick) { store.skipOfficialBreaks }
    val sortedEntries = remember(rules) { rules.entries.sortedBy { it.key } }
    val effectiveRules = if (storeEnabled) rules else emptyMap()
    val effectiveSkip = storeEnabled && skipBreaks

    var selectedDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var chosenDay by remember { mutableIntStateOf(HolidayAdjust.OFF) }
    var weekInput by remember { mutableStateOf("") }
    var bulkText by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }

    fun rescheduleAlarmsAndWidget() {
        scope.launch(Dispatchers.IO) {
            runCatching { ClassAlarmScheduler(ctx).rescheduleFromLocalState() }
            runCatching { BackgroundScheduler.refreshWidget(ctx) }
        }
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = QmD.accent(),
        selectedLabelColor = QmD.card(),
    )

    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = "调休与假期补课",
            subtitle = "本机调休规则 · 同步影响课表与课前闹钟",
            onBack = onBack,
            trailing = {
                HeroIconButton(Icons.Rounded.DateRange, "查看官方校历", onClick = onOpenSchoolCalendar)
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "switches") {
                QmCard(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                tint = QmD.accent(),
                                modifier = Modifier.size(18.dp).padding(top = 1.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "规则保存在本机，请按教务处/辅导员正式调休通知设置，不会自动代表教务下发。",
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = QmD.sub(),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("启用调休规则", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    if (storeEnabled) "已生效：课表显示与课前闹钟按调休规则计算" else "已停用：恢复按自然星期与校历周次上课",
                                    fontSize = 12.sp,
                                    color = QmD.sub(),
                                )
                            }
                            Switch(
                                checked = storeEnabled,
                                onCheckedChange = { checked ->
                                    store.enabled = checked
                                    refreshTick++
                                    rescheduleAlarmsAndWidget()
                                    onNotify(if (checked) "已启用调休规则，课表与课前闹钟同步生效" else "已停用调休规则，恢复常规上课安排")
                                },
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = QmD.border(),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "寒暑假按校历自动无课（课前闹钟同步跳过寒暑假）",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = QmD.ink(),
                                )
                                Spacer(Modifier.height(2.dp))
                                val today = LocalDate.now()
                                val breakHint = if (HolidayAdjust.isOfficialSchoolBreak(today)) "今天处于官方校历寒暑假区间内" else "仅在校历寒暑假起止日期内自动跳过"
                                Text(breakHint, fontSize = 11.sp, color = QmD.sub())
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = skipBreaks,
                                onCheckedChange = { checked ->
                                    store.skipOfficialBreaks = checked
                                    refreshTick++
                                    rescheduleAlarmsAndWidget()
                                    onNotify(if (checked) "已开启寒暑假自动无课，课前闹钟将同步跳过寒暑假" else "已关闭寒暑假自动无课")
                                },
                            )
                        }
                    }
                }
            }

            item(key = "quickAdd") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "快速添加规则",
                        subtitle = "点选日期与当天安排，保存后立即重排闹钟与小组件",
                    )
                    QmCard(Modifier.fillMaxWidth()) {
                        Column {
                            OutlinedTextField(
                                value = selectedDate,
                                onValueChange = { selectedDate = it.trim() },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("目标日期（yyyy-MM-dd）") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val base = DateUtils.parseDate(selectedDate) ?: LocalDate.now()
                                        selectedDate = base.minusDays(1).toString()
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text("前一天", fontSize = 12.sp) }
                                OutlinedButton(
                                    onClick = { selectedDate = LocalDate.now().toString() },
                                    modifier = Modifier.weight(1f),
                                ) { Text("今天", fontSize = 12.sp) }
                                OutlinedButton(
                                    onClick = {
                                        val base = DateUtils.parseDate(selectedDate) ?: LocalDate.now()
                                        selectedDate = base.plusDays(1).toString()
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text("后一天", fontSize = 12.sp) }
                            }

                            Spacer(Modifier.height(10.dp))
                            Text("快速试选日期（点击仅填入日期框，不自动保存）", fontSize = 11.sp, color = QmD.sub())
                            Spacer(Modifier.height(6.dp))
                            val today = LocalDate.now()
                            val nextMondayOffset = ((8 - today.dayOfWeek.value) % 7).let { if (it == 0) 7L else it.toLong() }
                            val quickDates = listOf(
                                "今天" to today.toString(),
                                "明天" to today.plusDays(1).toString(),
                                "后天" to today.plusDays(2).toString(),
                                "下周一" to today.plusDays(nextMondayOffset).toString(),
                                "国庆 2026-10-01" to "2026-10-01",
                                "元旦 2027-01-01" to "2027-01-01",
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                quickDates.forEach { (label, iso) ->
                                    FilterChip(
                                        selected = selectedDate == iso,
                                        onClick = { selectedDate = iso },
                                        label = { Text(label, fontSize = 11.sp) },
                                        colors = chipColors,
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            Text("规则类型", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = QmD.ink())
                            Spacer(Modifier.height(6.dp))
                            val typeOptions = listOf(
                                0 to "放假/停课",
                                1 to "周一",
                                2 to "周二",
                                3 to "周三",
                                4 to "周四",
                                5 to "周五",
                                6 to "周六",
                                7 to "周日",
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                typeOptions.forEach { (value, label) ->
                                    FilterChip(
                                        selected = chosenDay == value,
                                        onClick = { chosenDay = value },
                                        label = { Text(label, fontSize = 12.sp) },
                                        colors = chipColors,
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = weekInput,
                                onValueChange = { input -> weekInput = input.filter { it.isDigit() }.take(2) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("指定第几周课表（选填）") },
                                placeholder = { Text("默认空 = 按校历周次自动算") },
                                supportingText = {
                                    val d = DateUtils.parseDate(selectedDate)
                                    val autoWeek = d?.let { HolidayAdjust.effectiveWeek(settings, 1, it, emptyMap()) }
                                    Text(
                                        if (autoWeek != null && autoWeek in 1..30) "该校历日期自动计算约为第 $autoWeek 周" else "留空则按校历开学日期自动计算周次",
                                        fontSize = 11.sp,
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val parsedDate = DateUtils.parseDate(selectedDate)
                                    val weekOverride = weekInput.toIntOrNull()
                                    when {
                                        parsedDate == null -> onNotify("日期格式不正确，请使用 yyyy-MM-dd（如 2026-10-01）")
                                        weekInput.isNotBlank() && (weekOverride == null || weekOverride !in 1..30) ->
                                            onNotify("指定周次需在 1-30 之间，或留空自动按校历计算")
                                        else -> {
                                            store.putRule(parsedDate.toString(), chosenDay, weekInput.toIntOrNull())
                                            refreshTick++
                                            rescheduleAlarmsAndWidget()
                                            onNotify("已保存 ${parsedDate} 规则：${HolidayAdjust.describeRule(parsedDate, chosenDay, weekOverride, settings, 1, store.skipOfficialBreaks)}")
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("保存这一天规则")
                            }
                        }
                    }
                }
            }

            item(key = "bulkImport") {
                QmCard(Modifier.fillMaxWidth()) {
                    Column {
                        SectionHeader(
                            title = "批量导入规则",
                            subtitle = "粘贴多行调休通知，自动识别日期与放假/补课星期",
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "格式示例（每行一条，# 开头为注释）：\n2026-10-01 放假\n10月9日 上周三\n2027-01-10 5",
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = QmD.sub(),
                            fontFamily = QmMono,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = bulkText,
                            onValueChange = { bulkText = it },
                            modifier = Modifier.fillMaxWidth().height(140.dp),
                            placeholder = { Text("在此粘贴调休通知文本…") },
                            shape = RoundedCornerShape(14.dp),
                        )
                        val previewParsed = remember(bulkText) {
                            HolidayAdjust.parseBulkInput(bulkText, LocalDate.now().year)
                        }
                        if (bulkText.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            if (previewParsed.isEmpty()) {
                                Text("未识别到有效行，请检查日期格式", fontSize = 12.sp, color = QmD.warn())
                            } else {
                                Text(
                                    "预览：识别到 ${previewParsed.size} 条规则（同日期旧规则会被覆盖）",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = QmD.accent(),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    previewParsed.take(6).joinToString("；") { "${it.first} ${HolidayAdjust.shortDayLabel(it.second)}" } +
                                        if (previewParsed.size > 6) " …" else "",
                                    fontSize = 11.sp,
                                    color = QmD.sub(),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val parsed = HolidayAdjust.parseBulkInput(bulkText, LocalDate.now().year)
                                if (parsed.isEmpty()) {
                                    onNotify("未识别到有效行，请检查日期格式")
                                } else {
                                    parsed.forEach { (dateStr, dayValue) ->
                                        store.putRule(dateStr, dayValue, null)
                                    }
                                    refreshTick++
                                    rescheduleAlarmsAndWidget()
                                    onNotify("已导入 ${parsed.size} 条调休规则，课前闹钟与小组件已刷新")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("解析并导入")
                        }
                    }
                }
            }

            item(key = "rulesHeader") {
                SectionHeader(
                    title = "已设置的规则",
                    subtitle = if (storeEnabled) "共 ${rules.size} 条 · 按日期升序 · 下方预览当天实际上课课程"
                    else "共 ${rules.size} 条 · 调休总开关当前已关闭（以下预览为规则本身效果）",
                )
            }

            if (rules.isEmpty()) {
                item(key = "emptyRules") {
                    EmptyState(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "还没有调休规则",
                        description = "在上方选择日期保存单条规则，或批量导入教务处调休通知",
                    )
                }
            } else {
                items(sortedEntries, key = { it.key }) { (dateStr, dayValue) ->
                    val date = remember(dateStr) { DateUtils.parseDate(dateStr) }
                    if (date != null) {
                        val dayCourses = remember(dateStr, dayValue, courses, settings, effectiveRules, weekOverrides, effectiveSkip) {
                            HolidayAdjust.coursesOn(date, courses, settings, 1, effectiveRules, weekOverrides, effectiveSkip)
                        }
                        QmCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.Top) {
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            dateStr,
                                            fontFamily = QmMono,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = QmD.ink(),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Pill(
                                            text = HolidayAdjust.shortDayLabel(dayValue),
                                            containerColor = QmD.accentBg(),
                                            contentColor = QmD.accent(),
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        HolidayAdjust.describeRule(
                                            date,
                                            dayValue,
                                            weekOverrides[dateStr],
                                            settings,
                                            1,
                                            store.skipOfficialBreaks,
                                        ),
                                        fontSize = 13.sp,
                                        color = QmD.ink(),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    if (dayValue == HolidayAdjust.OFF) {
                                        Text("当天安排：放假 / 停课，无课程与课前闹钟", fontSize = 12.sp, color = QmD.sub())
                                    } else if (dayCourses.isEmpty()) {
                                        Text("按该规则当天无排课（周${"一二三四五六日".getOrElse(dayValue - 1) { '一' }}）", fontSize = 12.sp, color = QmD.sub())
                                    } else {
                                        Text("当天课程预览（共 ${dayCourses.size} 门，显示前 3 门）：", fontSize = 11.sp, color = QmD.sub())
                                        Spacer(Modifier.height(2.dp))
                                        dayCourses.take(3).forEach { c ->
                                            Text(
                                                "· ${c.name}（第${c.start}-${c.end}节${if (c.room.isNotBlank()) " · ${c.room}" else ""}）",
                                                fontSize = 12.sp,
                                                color = QmD.ink(),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (dayCourses.size > 3) {
                                            Text("… 另有 ${dayCourses.size - 3} 门课未展开", fontSize = 11.sp, color = QmD.sub())
                                        }
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        store.removeRule(dateStr)
                                        refreshTick++
                                        rescheduleAlarmsAndWidget()
                                        onNotify("已删除 $dateStr 的调休规则并重排课前闹钟")
                                    },
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("删除", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                item(key = "clearAll") {
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("清空全部规则", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            item(key = "bottomSpace") {
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("确认清空全部调休规则？") },
            text = { Text("将删除本机全部 ${rules.size} 条调休规则与指定周次，并立即重排课前闹钟与桌面小组件。此操作不可撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        store.clearAll()
                        refreshTick++
                        rescheduleAlarmsAndWidget()
                        onNotify("已清空全部调休规则并重排课前闹钟")
                    },
                ) { Text("确认清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            },
        )
    }
}
