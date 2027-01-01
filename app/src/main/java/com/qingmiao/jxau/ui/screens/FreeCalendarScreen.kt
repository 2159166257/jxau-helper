package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.FreeDayQualify
import com.qingmiao.jxau.data.FreeDayStatus
import com.qingmiao.jxau.data.FreeTimePlanner
import com.qingmiao.jxau.data.HolidayAdjustStore
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.QrShareHelper
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import java.time.LocalDate

@Composable
fun FreeCalendarScreen(
    state: PersistedState,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val holidayStore = remember { HolidayAdjustStore(ctx) }
    val today = remember { FreeTimePlanner.todayShanghai() }
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    var month by rememberSaveable { mutableIntStateOf(today.monthValue) }
    var selectedDateStr by rememberSaveable { mutableStateOf(today.toString()) }
    var qualifyMode by rememberSaveable { mutableStateOf(FreeDayQualify.ALL_DAY_FREE.name) }
    var minDaysFilter by rememberSaveable { mutableIntStateOf(2) }

    val mode = if (qualifyMode == FreeDayQualify.NO_MORNING_CLASS.name) FreeDayQualify.NO_MORNING_CLASS else FreeDayQualify.ALL_DAY_FREE
    val rules = remember { holidayStore.rules() }
    val weekOverrides = remember { holidayStore.weekOverrides() }
    val skipBreaks = remember { holidayStore.skipOfficialBreaks }
    val fallbackWeek = remember(state.settings.semesterStartDate, state.semester.currentWeek) {
        DateUtils.currentWeek(state.settings, state.semester.currentWeek, today)
    }

    val monthCells = remember(year, month) { FreeTimePlanner.monthGridDates(year, month) }
    val monthInfos = remember(year, month, state.courses, state.settings, rules, weekOverrides, skipBreaks) {
        monthCells.filterNotNull().associateWith { date ->
            FreeTimePlanner.describeDay(
                date = date,
                courses = state.courses,
                settings = state.settings,
                semesterWeek = fallbackWeek,
                holidayRules = rules,
                weekOverrides = weekOverrides,
                skipOfficialBreaks = skipBreaks,
            )
        }
    }

    val breaks = remember(state.courses, state.settings, rules, weekOverrides, skipBreaks, mode, minDaysFilter) {
        FreeTimePlanner.findBreaks(
            from = today,
            daysAhead = 120,
            courses = state.courses,
            settings = state.settings,
            semesterWeek = fallbackWeek,
            holidayRules = rules,
            weekOverrides = weekOverrides,
            skipOfficialBreaks = skipBreaks,
            mode = mode,
            minDays = minDaysFilter,
            maxResults = 10,
        )
    }

    val selectedDate = runCatching { LocalDate.parse(selectedDateStr) }.getOrDefault(today)
    val selectedInfo = remember(selectedDate, state.courses, state.settings, rules, weekOverrides, skipBreaks) {
        FreeTimePlanner.describeDay(
            date = selectedDate,
            courses = state.courses,
            settings = state.settings,
            semesterWeek = fallbackWeek,
            holidayRules = rules,
            weekOverrides = weekOverrides,
            skipOfficialBreaks = skipBreaks,
        )
    }


    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = "无课日历与连休规划",
            subtitle = "看哪天全天没课 · 自动找连休窗口 · 导出日历",
            onBack = onBack,
        )

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QmCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = {
                            val d = LocalDate.of(year, month, 1).minusMonths(1)
                            year = d.year; month = d.monthValue
                        }) { Text("上月") }
                        Text("${year} 年 ${month} 月", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                        OutlinedButton(onClick = {
                            val d = LocalDate.of(year, month, 1).plusMonths(1)
                            year = d.year; month = d.monthValue
                        }) { Text("下月") }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = mode == FreeDayQualify.ALL_DAY_FREE,
                            onClick = { qualifyMode = FreeDayQualify.ALL_DAY_FREE.name },
                            label = { Text("全天无课口径", fontSize = 12.sp) },
                        )
                        FilterChip(
                            selected = mode == FreeDayQualify.NO_MORNING_CLASS,
                            onClick = { qualifyMode = FreeDayQualify.NO_MORNING_CLASS.name },
                            label = { Text("上午无课即可", fontSize = 12.sp) },
                        )
                    }

                    Row(Modifier.fillMaxWidth()) {
                        listOf("一", "二", "三", "四", "五", "六", "日").forEach {
                            Text(it, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, color = QmD.sub(), fontWeight = FontWeight.Bold)
                        }
                    }

                    monthCells.chunked(7).forEach { weekRow ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            weekRow.forEach { d ->
                                if (d == null) {
                                    Box(Modifier.weight(1f).aspectRatio(0.88f))
                                } else {
                                    val info = monthInfos[d]
                                    val (bg, fg) = if (info != null) statusColors(info.status) else (QmD.paper() to QmD.faint())
                                    val isSel = d == selectedDate
                                    val qualifies = info != null && FreeTimePlanner.qualifies(info, mode)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.88f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(bg)
                                            .clickable {
                                                selectedDateStr = d.toString()
                                            }
                                            .padding(2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            "${d.dayOfMonth}",
                                            fontSize = 13.sp,
                                            fontWeight = if (isSel || d == today) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSel) QmD.accent() else fg,
                                        )
                                        Text(
                                            if (info?.status == FreeDayStatus.HOLIDAY_OFF || info?.status == FreeDayStatus.FULL_FREE) "休"
                                            else if (qualifies) "闲"
                                            else if (info?.status == FreeDayStatus.NO_MORNING) "午"
                                            else "",
                                            fontSize = 9.sp,
                                            color = fg,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("● 绿：全天无课", fontSize = 11.sp, color = QmD.ok())
                        Text("● 蓝：上午无课", fontSize = 11.sp, color = QmD.accent())
                        Text("● 黄：部分空闲", fontSize = 11.sp, color = QmD.warn())
                        Text("● 休：法定节假日/寒暑假/调休放假", fontSize = 11.sp, color = QmD.sub())
                    }
                }
            }

            // 选中日期详情
            QmCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("$selectedDate · ${HolidayLabel.shortDay(selectedDate.dayOfWeek.value)}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = QmD.ink())
                        val (bg, fg) = statusColors(selectedInfo.status)
                        Pill(selectedInfo.statusLabel, bg, fg)
                    }
                    Text("第 ${selectedInfo.week} 周" + (if (selectedInfo.ruleNote.isNotBlank()) " · ${selectedInfo.ruleNote}" else ""), fontSize = 12.sp, color = QmD.sub())
                    if (selectedInfo.classes.isEmpty()) {
                        Text("🎉 这一天没有任何课程安排！", fontSize = 13.sp, color = QmD.ok(), fontWeight = FontWeight.Bold)
                    } else {
                        Text("当天课程：", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                        selectedInfo.classes.forEach { c ->
                            Text("• ${c.name}  第${c.start}-${c.end}节  ${c.room}", fontSize = 12.sp, color = QmD.ink())
                        }
                    }
                    if (selectedInfo.freeWindows.isNotEmpty()) {
                        Text("空闲时段：" + selectedInfo.freeWindows.joinToString("；") { "${it.rangeLabel()}(${it.startTime}~${it.endTime})" }, fontSize = 12.sp, color = QmD.sub())
                    }
                }
            }

            SectionHeader(title = "未来 120 天连休推荐", subtitle = "当前口径：${if (mode == FreeDayQualify.ALL_DAY_FREE) "全天无课" else "上午无课"}")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(2 to "≥2 天", 3 to "≥3 天", 4 to "≥4 天").forEach { (d, label) ->
                    FilterChip(selected = minDaysFilter == d, onClick = { minDaysFilter = d }, label = { Text(label, fontSize = 12.sp) })
                }
            }

            if (breaks.isEmpty()) {
                QmCard {
                    Text("未来 120 天没有符合条件的连续窗口，试试降低最小天数或切换为「上午无课即可」。", fontSize = 13.sp, color = QmD.sub())
                }
            } else {
                QmCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        breaks.forEachIndexed { idx, w ->
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(w.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = QmD.ink())
                                    Pill("${w.days} 天", QmD.okBg(), QmD.ok())
                                }
                                Text("${w.start} ~ ${w.end}（${w.reason}）", fontSize = 12.sp, color = QmD.sub())
                            }
                            if (idx < breaks.lastIndex) Spacer(Modifier.height(4.dp))
                        }
                        Button(
                            onClick = {
                                val ics = FreeTimePlanner.toIcs(breaks)
                                QrShareHelper.shareIcsFile(ctx, ics, "jxau_free_breaks_${today}.ics")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("导出为系统日历文件 (.ics)") }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

private object HolidayLabel {
    fun shortDay(d: Int): String = when (d) {
        1 -> "周一"; 2 -> "周二"; 3 -> "周三"; 4 -> "周四"; 5 -> "周五"; 6 -> "周六"; else -> "周日"
    }
}


@androidx.compose.runtime.Composable
    private fun statusColors(s: FreeDayStatus): Pair<Color, Color> = when (s) {
            FreeDayStatus.FULL_FREE -> QmD.okBg() to QmD.ok()
            FreeDayStatus.NO_MORNING -> QmD.accentBg() to QmD.accent()
            FreeDayStatus.PARTIAL_FREE -> QmD.warnBg() to QmD.warn()
            FreeDayStatus.HOLIDAY_OFF -> QmD.accentBg() to QmD.accent()
            FreeDayStatus.BUSY -> QmD.paper() to QmD.faint()
    }
