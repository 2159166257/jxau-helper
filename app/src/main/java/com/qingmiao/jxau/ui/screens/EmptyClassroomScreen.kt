package com.qingmiao.jxau.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.qingmiao.jxau.data.ClassroomDatePlan
import com.qingmiao.jxau.data.ClassroomDateQuery
import com.qingmiao.jxau.data.DEFAULT_PERIOD_TIMES
import com.qingmiao.jxau.data.HolidayAdjust
import com.qingmiao.jxau.data.HolidayAdjustStore
import com.qingmiao.jxau.data.PeriodTime
import com.qingmiao.jxau.ui.ClassroomUi
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.QmCard
import java.time.LocalDate

/**
 * v2.34.0 空教室全面重排版：
 * - 彻底弃用拥挤截字的 FilterChip 网格，全部改为自绘自适应大胶囊 / 4+3 星期网格 / 3×2 节次时间卡 / 步进器，零截字。
 * - 支持「按具体日期 + 时段（节次或具体几点到几点）」精确查询，自动识别校历周次与调休补课规则。
 * - 支持多天连看从任意选定日期开始。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmptyClassroomScreen(
    ui: ClassroomUi,
    defaultDay: Int,
    currentWeek: Int,
    favoriteBuildings: List<String>,
    favoriteRooms: List<String>,
    onQuery: (Int, Int, Int, String, Set<String>) -> Unit,
    onToggleFavoriteBuilding: (String) -> Unit,
    onToggleFavoriteRoom: (String) -> Unit,
    onDismiss: () -> Unit,
    initialDay: Int? = null,
    initialStart: Int? = null,
    initialEnd: Int? = null,
    initialWeek: Int? = null,
    initialBuilding: String? = null,
    initialRoom: String? = null,
    autoQuery: Boolean = false,
    autoQueryKey: String = "",
    onLoadBuildings: () -> Unit = {},
    onQueryMultiDay: (Int, Int, Int, Int, String, Set<String>) -> Unit = { _, _, _, _, _, _ -> },
    onQueryByDate: (String, Int, Int, Boolean, String, Set<String>) -> Unit = { _, _, _, _, _, _ -> },
    onQueryMultiDayFromDate: (String, Int, Int, Int, String, Set<String>) -> Unit = { _, _, _, _, _, _ -> },
    periodTimes: List<PeriodTime> = DEFAULT_PERIOD_TIMES,
    initialDate: String? = null,
    appSettings: com.qingmiao.jxau.data.AppSettings = com.qingmiao.jxau.data.AppSettings(periodTimes = periodTimes),
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val safeTimes = periodTimes.takeIf { it.size >= 12 } ?: DEFAULT_PERIOD_TIMES

    var queryMode by rememberSaveable { mutableStateOf(if (!initialDate.isNullOrBlank()) 2 else 0) } // 0=按星期，2=按具体日期，1=多天连看
    var startOffset by rememberSaveable { mutableStateOf(1) }
    var customMultiStartIso by rememberSaveable { mutableStateOf("") }
    var daysCount by rememberSaveable { mutableStateOf(3) }
    var multiOnlyIntersection by rememberSaveable { mutableStateOf(false) }
    var day by rememberSaveable { mutableStateOf((initialDay ?: defaultDay).coerceIn(1, 7)) }
    var startTime by rememberSaveable { mutableStateOf((initialStart ?: 1).coerceIn(1, 12)) }
    var endTime by rememberSaveable { mutableStateOf((initialEnd ?: 2).coerceIn((initialStart ?: 1).coerceIn(1, 12), 12)) }
    var weeksInput by rememberSaveable { mutableStateOf(initialWeek?.toString().orEmpty()) }
    var selectedDateIso by rememberSaveable {
        mutableStateOf(ClassroomDateQuery.parseIsoDate(initialDate)?.toString() ?: LocalDate.now().plusDays(1).toString())
    }
    var autoAdjustDate by rememberSaveable { mutableStateOf(true) }
    var clockNote by rememberSaveable { mutableStateOf("") }
    var onlyFavorites by rememberSaveable { mutableStateOf(false) }
    var showDateTimeDialog by rememberSaveable { mutableStateOf(false) }
    var selectedBuildings by remember { mutableStateOf<Set<String>>(initialBuilding?.takeIf { it.isNotBlank() }?.let { setOf(it) } ?: emptySet()) }

    // 读取本机调休与周次覆盖规则（每次进入或回到页面时读取最新值）
    var holidayTick by remember { mutableStateOf(0) }
    val holidayStore = remember(context, holidayTick) { runCatching { HolidayAdjustStore(context) }.getOrNull() }
    val holidayRules = remember(holidayStore, holidayTick) { if (holidayStore?.enabled == true) holidayStore.rules() else emptyMap() }
    val weekOverrides = remember(holidayStore, holidayTick) { if (holidayStore?.enabled == true) holidayStore.weekOverrides() else emptyMap() }
    val skipOfficialBreaks = holidayStore?.enabled == true && holidayStore.skipOfficialBreaks

    val selectedDate = ClassroomDateQuery.parseIsoDate(selectedDateIso) ?: LocalDate.now().plusDays(1)
    val datePlan = remember(selectedDate, startTime, endTime, autoAdjustDate, currentWeek, holidayRules, weekOverrides, skipOfficialBreaks, safeTimes) {
        ClassroomDateQuery.plan(
            date = selectedDate,
            startPeriod = startTime,
            endPeriod = endTime,
            settings = appSettings,
            fallbackWeek = currentWeek,
            holidayRules = holidayRules,
            weekOverrides = weekOverrides,
            skipOfficialBreaks = skipOfficialBreaks,
            autoAdjust = autoAdjustDate,
        )
    }

    LaunchedEffect(Unit) {
        if (ui.availableBuildings.isEmpty()) onLoadBuildings()
    }

    LaunchedEffect(autoQueryKey, autoQuery) {
        if (autoQuery) {
            kotlinx.coroutines.delay(150)
            if (!initialDate.isNullOrBlank()) {
                onQueryByDate(selectedDateIso, startTime, endTime, autoAdjustDate, weeksInput, selectedBuildings)
            } else {
                onQuery(day, startTime, endTime, weeksInput, selectedBuildings)
            }
        }
    }

    val allBuildings = remember(ui.availableBuildings, favoriteBuildings) { (favoriteBuildings + ui.availableBuildings).distinct() }
    val favRoomSet = remember(favoriteRooms) { favoriteRooms.toSet() }
    val favBuildingSet = remember(favoriteBuildings) { favoriteBuildings.toSet() }

    fun triggerQuery() = onQuery(day, startTime, endTime, weeksInput, selectedBuildings)
    fun triggerDateQuery() = onQueryByDate(selectedDateIso, startTime, endTime, autoAdjustDate, weeksInput, selectedBuildings)

    fun openSystemDatePicker(onPicked: (String) -> Unit) {
        val cur = ClassroomDateQuery.parseIsoDate(selectedDateIso) ?: LocalDate.now()
        DatePickerDialog(
            context,
            { _, y, m, d -> onPicked(LocalDate.of(y, m + 1, d).toString()) },
            cur.year, cur.monthValue - 1, cur.dayOfMonth,
        ).show()
    }

    fun openSystemTimeRangePicker(onPickedRange: (Int, Int, String) -> Unit) {
        val firstStart = safeTimes.getOrNull(startTime - 1)?.start ?: "08:00"
        val hm = firstStart.split(":").mapNotNull { it.toIntOrNull() }
        TimePickerDialog(
            context,
            { _, h1, m1 ->
                val t1 = String.format("%02d:%02d", h1, m1)
                val defaultEndMin = h1 * 60 + m1 + 100
                TimePickerDialog(
                    context,
                    { _, h2, m2 ->
                        val t2 = String.format("%02d:%02d", h2, m2)
                        val hit = ClassroomDateQuery.periodsForClockRange(t1, t2, safeTimes)
                        if (hit != null) {
                            onPickedRange(hit.first, hit.second, "时刻 $t1–$t2 → 自动对应第 ${hit.first}-${hit.second} 节")
                        }
                    },
                    (defaultEndMin / 60).coerceIn(0, 23), defaultEndMin % 60, true,
                ).apply { setTitle("选择结束时间（当前开始 $t1）"); show() }
            },
            hm.getOrNull(0) ?: 8, hm.getOrNull(1) ?: 0, true,
        ).apply { setTitle("选择开始上课时间"); show() }
    }

    val displayedRooms = remember(ui.emptyRooms, onlyFavorites, favoriteRooms, favoriteBuildings, ui.roomBuildings) {
        if (!onlyFavorites) ui.emptyRooms
        else ui.emptyRooms.filter { r ->
            r in favoriteRooms || favoriteBuildings.any { b -> r.startsWith(b) || ui.roomBuildings[r] == b }
        }
    }

    Column(Modifier.fillMaxSize().background(scheme.background)) {
        PageHero("空教室", "指定日期时段 · 自动调休换算 · 校区楼栋筛选", onBack = onDismiss)

        LazyColumn(
            Modifier.fillMaxSize().testTag("classroom_lazy_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "query_panel") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // 醒目入口按钮：点击弹出「选择日期 + 时段」大弹窗
                    Surface(
                        onClick = { showDateTimeDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = scheme.primaryContainer.copy(alpha = 0.55f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.primary.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(scheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.DateRange, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("按具体日期 + 时段查空教室", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                Text("选择年月日、节次或「几点到几点」，自动算调休", fontSize = 11.sp, color = scheme.onPrimaryContainer.copy(alpha = 0.85f), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(22.dp))
                        }
                    }

                    // 模式切换：自绘胶囊，绝不截字
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WidePill("按星期", queryMode == 0, { queryMode = 0 }, Modifier.weight(1f), fontSize = 13.sp)
                        WidePill("按具体日期", queryMode == 2, { queryMode = 2 }, Modifier.weight(1.25f), fontSize = 13.sp)
                        WidePill("多天连看", queryMode == 1, { queryMode = 1 }, Modifier.weight(1.1f), fontSize = 13.sp)
                    }

                    when (queryMode) {
                        0 -> {
                            Text("选择星期", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                            WeekdayGrid(selected = day, onSelect = { day = it })
                            WeekField(
                                value = weeksInput,
                                onChange = { weeksInput = it.take(40) },
                                label = "周次（留空=当前 $currentWeek 周）",
                                hint = "如 6、6-10 或 1,3,5-8；填写多周时，必须每一周该时段都无课才算空闲",
                            )
                        }
                        2 -> {
                            DateSelectorInline(
                                selectedDate = selectedDate,
                                plan = datePlan,
                                autoAdjust = autoAdjustDate,
                                onAutoAdjustChange = { autoAdjustDate = it },
                                onSelectDate = { selectedDateIso = it },
                                onOpenCalendar = { openSystemDatePicker { selectedDateIso = it } },
                            )
                            WeekField(
                                value = weeksInput,
                                onChange = { weeksInput = it.take(40) },
                                label = "周次（留空=按该日期校历第 ${datePlan.week} 周自动查）",
                                hint = "一般无需填写，系统会按所选日期的校历周次与调休规则自动计算",
                            )
                        }
                        else -> {
                            Text("起始日期（自动识别调休）", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("今天" to 0, "明天" to 1, "后天" to 2, "大后天" to 3).forEach { (label, off) ->
                                    WidePill(label, customMultiStartIso.isBlank() && startOffset == off, {
                                        startOffset = off; customMultiStartIso = ""
                                    }, Modifier.weight(1f), fontSize = 12.sp, height = 42.dp)
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(scheme.surfaceVariant.copy(alpha = 0.5f))
                                    .clickable { openSystemDatePicker { customMultiStartIso = it } }.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("自定义起始日期：", fontSize = 12.5.sp, color = scheme.onSurfaceVariant)
                                Text(
                                    if (customMultiStartIso.isBlank()) "默认按上方快捷项" else customMultiStartIso,
                                    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = scheme.primary, modifier = Modifier.weight(1f), maxLines = 1,
                                )
                                Text("选日期 ›", fontSize = 12.sp, color = scheme.primary, maxLines = 1)
                            }
                            Text("连看天数", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(2, 3, 5, 7).forEach { n ->
                                    WidePill("${n}天", daysCount == n, { daysCount = n }, Modifier.weight(1f), fontSize = 12.sp, height = 42.dp)
                                }
                            }
                            Text("只拉一次教务课表本地连算：可逐天看，也可一键筛选「这些天每天该时段都空闲」的教室。", fontSize = 11.sp, color = scheme.primary, lineHeight = 16.sp)
                        }
                    }

                    // 时段选择（三种模式共用，大控件完整显示文字与具体上下课时间）
                    PeriodSelectorBlock(
                        start = startTime,
                        end = endTime,
                        times = safeTimes,
                        clockNote = clockNote,
                        onSelectSlot = { s, e -> startTime = s; endTime = e; clockNote = "" },
                        onPickClockRange = {
                            openSystemTimeRangePicker { s, e, note ->
                                startTime = s; endTime = e; clockNote = note
                            }
                        },
                    )

                    if (allBuildings.isNotEmpty()) {
                        BuildingSelector(
                            allBuildings = allBuildings,
                            selectedBuildings = selectedBuildings,
                            favBuildingSet = favBuildingSet,
                            onChangeSelected = { selectedBuildings = it },
                            onToggleFav = onToggleFavoriteBuilding,
                            onLoadBuildings = onLoadBuildings,
                        )
                    }

                    Button(
                        onClick = {
                            when (queryMode) {
                                0 -> triggerQuery()
                                2 -> triggerDateQuery()
                                else -> {
                                    if (customMultiStartIso.isNotBlank()) onQueryMultiDayFromDate(customMultiStartIso, daysCount, startTime, endTime, weeksInput, selectedBuildings)
                                    else onQueryMultiDay(startOffset, daysCount, startTime, endTime, weeksInput, selectedBuildings)
                                }
                            }
                        },
                        enabled = !ui.loading,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (ui.loading) {
                            CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = if (ui.loading) "正在查询教务教室课表…"
                            else if (queryMode == 0) "一键查询空教室"
                            else if (queryMode == 2) "查询这一天这个时段的空教室"
                            else "查询连续 $daysCount 天空教室",
                            fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 1, softWrap = false,
                        )
                    }
                    if (ui.loading && ui.progressText.isNotBlank()) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(ui.progressText, color = scheme.primary, fontSize = 12.sp)
                    }
                    ui.error?.let { Text(it, color = scheme.error, fontSize = 12.sp, lineHeight = 18.sp) }
                }
            }

            if (queryMode == 1 && ui.multiDayQueried) {
                item(key = "multi_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(ui.multiDayNote.ifBlank { "多天连看结果" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = scheme.primary)
                        if (ui.multiDayShortLabels.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                ui.multiDayShortLabels.forEach { lbl ->
                                    Surface(shape = RoundedCornerShape(6.dp), color = scheme.surfaceVariant.copy(alpha = 0.7f)) {
                                        Text(lbl, fontSize = 10.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp))
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WidePill("矩阵 · 全部", !multiOnlyIntersection, { multiOnlyIntersection = false }, Modifier.weight(1f), fontSize = 12.sp, height = 38.dp)
                            WidePill("交集 · 每天均空", multiOnlyIntersection, { multiOnlyIntersection = true }, Modifier.weight(1f), fontSize = 12.sp, height = 38.dp)
                        }
                        Text(
                            if (multiOnlyIntersection) "仅展示在所选连续 $daysCount 天该时段都无课的教室（适合团队/社团固定活动）" else "✓ = 当天该时段无课；— = 有课或不可用。按连续空闲天数优先排序，点右上角星标收藏教室。",
                            fontSize = 11.sp, color = scheme.onSurfaceVariant, lineHeight = 16.sp,
                        )
                    }
                }
                val multiList = if (multiOnlyIntersection) ui.multiDayRows.filter { it.allDaysFree } else ui.multiDayRows
                if (multiList.isEmpty()) {
                    item { Text(if (multiOnlyIntersection) "这些天没有每天该时段都空着的教室，可切回「矩阵 · 全部」看部分日期空闲的教室。" else "暂无教室数据", fontSize = 13.sp, color = scheme.onSurfaceVariant) }
                }
                items(multiList.take(300), key = { "md_${it.room}" }) { row ->
                    QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    if (row.building.isNotBlank() && !row.room.startsWith(row.building)) {
                                        Text(row.building, fontSize = 10.sp, color = scheme.primary, maxLines = 1)
                                    }
                                    Text(row.room, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Surface(shape = RoundedCornerShape(50), color = if (row.allDaysFree) scheme.primaryContainer else scheme.surfaceVariant) {
                                    Text("空 ${row.freeCount}/${row.freeFlags.size} 天", fontSize = 11.sp, maxLines = 1, softWrap = false, color = if (row.allDaysFree) scheme.onPrimaryContainer else scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                val isFav = row.room in favRoomSet
                                Icon(
                                    if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = if (isFav) "取消收藏教室" else "收藏教室",
                                    tint = if (isFav) scheme.primary else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp).clickable { onToggleFavoriteRoom(row.room) },
                                )
                            }
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                row.freeFlags.forEachIndexed { idx, ok ->
                                    val lbl = ui.multiDayShortLabels.getOrNull(idx).orEmpty()
                                    Surface(shape = RoundedCornerShape(6.dp), color = if (ok) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceVariant.copy(alpha = 0.45f)) {
                                        Text(
                                            "$lbl ${if (ok) "✓" else "—"}",
                                            fontSize = 10.sp, maxLines = 1, softWrap = false,
                                            color = if (ok) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!ui.queried && !ui.loading && queryMode != 1) {
                item(key = "intro_hint") {
                    Text(
                        "提示：选「按具体日期」可直接查某年某月某日第几节（或几点到几点）的空教室；结果来自教务「按教室查课表」接口在本机计算，调停课、考试占场或临时借用请以现场与教务通知为准。",
                        color = scheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 19.sp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }

            if (ui.queried) {
                item(key = "result_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (ui.dateQueryLabel.isNotBlank() && queryMode != 1) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = scheme.primary.copy(alpha = 0.10f),
                            ) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.DateRange, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(7.dp))
                                    Text(ui.dateQueryLabel, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = scheme.primary, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("空闲 ${displayedRooms.size} 间", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = scheme.primary)
                            Spacer(Modifier.weight(1f))
                            Text("已检查 ${ui.checked} 间教室", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                        if (ui.weekLabel.isNotBlank()) {
                            val prefix = if (ui.term.isNotBlank()) "教务学期 ${ui.term} · " else ""
                            Text("$prefix${ui.weekLabel}", fontSize = 12.sp, color = scheme.onSurfaceVariant, lineHeight = 17.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WidePill("全部空教室", !onlyFavorites, { onlyFavorites = false }, Modifier.width(120.dp), fontSize = 12.sp, height = 38.dp)
                            WidePill("只看收藏", onlyFavorites, { onlyFavorites = true }, Modifier.width(110.dp), fontSize = 12.sp, height = 38.dp)
                        }
                        if (ui.truncated) {
                            Text("空教室较多，本次仅展示前 ${ui.emptyRooms.size} 间（收藏优先）；可用楼栋筛选缩小范围。", fontSize = 12.sp, color = scheme.tertiary)
                        }
                        if (displayedRooms.isEmpty()) {
                            Text(
                                when {
                                    onlyFavorites -> "该时段暂无收藏楼栋/收藏教室空闲，可切回「全部空教室」查看。"
                                    ui.checked == 0 -> "本次未检查到所选范围内的教室（0 间），请点「刷新楼栋列表」或切换楼栋后重新点击查询。"
                                    else -> "该时段（含所选周次）暂未找到可用空教室，可换一个节次或调整日期/周次再试。"
                                },
                                color = scheme.onSurfaceVariant, fontSize = 13.sp,
                            )
                        }
                    }
                }
                items(displayedRooms.chunked(2)) { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { name ->
                            val isFav = name in favRoomSet
                            QmCard(
                                Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(7.dp).background(scheme.primary, RoundedCornerShape(50)))
                                    Spacer(Modifier.width(6.dp))
                                    Column(Modifier.weight(1f)) {
                                        val bLabel = ui.roomBuildings[name].orEmpty()
                                        if (bLabel.isNotBlank() && !name.startsWith(bLabel)) {
                                            Text(bLabel, fontSize = 10.sp, color = scheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(
                                        if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = if (isFav) "取消收藏教室" else "收藏教室",
                                        tint = if (isFav) scheme.primary else scheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp).clickable { onToggleFavoriteRoom(name) },
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (showDateTimeDialog) {
        Dialog(
            onDismissRequest = { showDateTimeDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.9f),
                shape = RoundedCornerShape(24.dp),
                color = scheme.surface,
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("选择日期与时段", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text("查某年某月某日、某几节（或几点到几点）的空教室", fontSize = 11.5.sp, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { showDateTimeDialog = false }) { Text("关闭") }
                    }
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                DateSelectorInline(
                                    selectedDate = selectedDate,
                                    plan = datePlan,
                                    autoAdjust = autoAdjustDate,
                                    onAutoAdjustChange = { autoAdjustDate = it },
                                    onSelectDate = { selectedDateIso = it },
                                    onOpenCalendar = { openSystemDatePicker { selectedDateIso = it } },
                                )
                                PeriodSelectorBlock(
                                    start = startTime,
                                    end = endTime,
                                    times = safeTimes,
                                    clockNote = clockNote,
                                    onSelectSlot = { s, e -> startTime = s; endTime = e; clockNote = "" },
                                    onPickClockRange = {
                                        openSystemTimeRangePicker { s, e, note -> startTime = s; endTime = e; clockNote = note }
                                    },
                                )
                                if (allBuildings.isNotEmpty()) {
                                    val preset = remember(allBuildings) { listOf("二教", "一教", "五教", "博学楼", "厚德楼", "东区主教学楼").filter { b -> allBuildings.any { it == b } } }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(
                                            onClick = { selectedBuildings = if (selectedBuildings.containsAll(preset)) emptySet() else preset.toSet() },
                                            modifier = Modifier.weight(1f),
                                        ) { Text(if (selectedBuildings.containsAll(preset) && preset.isNotEmpty()) "取消常用教学楼" else "只看常用教学楼(${preset.size}栋)", fontSize = 12.sp, maxLines = 1) }
                                    }
                                }
                            }
                        }
                    }
                    Surface(tonalElevation = 2.dp) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${selectedDate.monthValue}月${selectedDate.dayOfMonth}日 · ${ClassroomDateQuery.periodRangeText(startTime, endTime, safeTimes)}", fontSize = 12.sp, color = scheme.primary, maxLines = 1, softWrap = false)
                            Button(
                                onClick = {
                                    queryMode = 2
                                    showDateTimeDialog = false
                                    triggerDateQuery()
                                },
                                enabled = !ui.loading,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(if (ui.loading) "正在查询教务教室课表…" else "立即查询这一天的空教室", fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ---------------- 防截字基础控件 ---------------- */

@Composable
private fun WidePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: androidx.compose.ui.unit.TextUnit = 13.sp,
    height: androidx.compose.ui.unit.Dp = 44.dp,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) scheme.primary else scheme.surfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) scheme.onPrimary else scheme.onSurface,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
private fun WeekdayGrid(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(0 until 4, 4 until 7).forEach { range ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                range.forEach { idx ->
                    val d = idx + 1
                    WidePill(labels[idx], selected == d, { onSelect(d) }, Modifier.weight(1f), fontSize = 14.sp, height = 46.dp)
                }
                repeat(4 - range.count()) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun WeekField(value: String, onChange: (String) -> Unit, label: String, hint: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
        placeholder = { Text("如 6、6-10 或 1,3,5-8", fontSize = 13.sp) },
        supportingText = { Text(hint, fontSize = 10.5.sp, lineHeight = 14.sp) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DateSelectorInline(
    selectedDate: LocalDate,
    plan: ClassroomDatePlan,
    autoAdjust: Boolean,
    onAutoAdjustChange: (Boolean) -> Unit,
    onSelectDate: (String) -> Unit,
    onOpenCalendar: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val nextMonday = today.plusDays(((8 - today.dayOfWeek.value) % 7).let { if (it == 0) 7L else it.toLong() })

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("选择日期", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("今天" to today, "明天" to today.plusDays(1), "后天" to today.plusDays(2), "下周一" to nextMonday).forEach { (label, d) ->
                WidePill(label, selectedDate == d, { onSelectDate(d.toString()) }, Modifier.weight(1f), fontSize = 12.sp, height = 42.dp)
            }
        }

        // 大号日期展示卡（点击整卡打开系统日历，绝无小字截断）
        Surface(
            onClick = onOpenCalendar,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = scheme.surfaceVariant.copy(alpha = 0.5f),
            border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DateRange, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${selectedDate.year}年${selectedDate.monthValue}月${selectedDate.dayOfMonth}日", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface, maxLines = 1, softWrap = false)
                    Text(
                        buildString {
                            append(HolidayAdjust.shortDayLabel(selectedDate.dayOfWeek.value))
                            append(" · 校历第 ${plan.week} 周")
                            if (plan.adjusted) append(" · 按${HolidayAdjust.shortDayLabel(plan.queryDay)}上课")
                        },
                        fontSize = 12.sp, color = scheme.primary, maxLines = 1, softWrap = false,
                    )
                }
                Surface(shape = RoundedCornerShape(50), color = scheme.primaryContainer) {
                    Text("打开日历", fontSize = 12.sp, color = scheme.onPrimaryContainer, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(scheme.surfaceVariant.copy(alpha = 0.28f)).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("按校历调休自动换算星期", fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Text("补课日自动改查对应星期课表（如周六补周三课）", fontSize = 10.5.sp, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            Switch(checked = autoAdjust, onCheckedChange = onAutoAdjustChange)
        }

        Surface(shape = RoundedCornerShape(12.dp), color = if (plan.offHoliday) scheme.tertiaryContainer.copy(alpha = 0.6f) else scheme.primary.copy(alpha = 0.08f)) {
            Text(
                plan.hint,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = if (plan.offHoliday) scheme.onTertiaryContainer else scheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            )
        }
    }
}

@Composable
private fun PeriodSelectorBlock(
    start: Int,
    end: Int,
    times: List<PeriodTime>,
    clockNote: String,
    onSelectSlot: (Int, Int) -> Unit,
    onPickClockRange: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val presets = listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8, 9 to 10, 11 to 12)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("选择时段", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(
                onClick = onPickClockRange,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text("按几点到几点选 ›", fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
            }
        }

        // 6 大时段宫格（3 列 × 2 行），显示节次 + 具体上课时间
        presets.chunked(3).forEach { rowSlots ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowSlots.forEach { (s, e) ->
                    val sel = start == s && end == e
                    val t1 = times.getOrNull(s - 1)?.start.orEmpty()
                    val t2 = times.getOrNull(e - 1)?.end.orEmpty()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) scheme.primary else scheme.surfaceVariant.copy(alpha = 0.5f))
                            .border(1.dp, if (sel) scheme.primary else scheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .clickable { onSelectSlot(s, e) }
                            .padding(vertical = 9.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            "第${s}-${e}节",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (sel) scheme.onPrimary else scheme.onSurface,
                            maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                        )
                        Text(
                            "$t1-$t2",
                            fontSize = 10.sp,
                            color = if (sel) scheme.onPrimary.copy(alpha = 0.88f) else scheme.onSurfaceVariant,
                            maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        Text("自定义起止节次", fontSize = 12.sp, color = scheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PeriodStepperCard(
                title = "开始节次",
                value = start,
                timeText = "${times.getOrNull(start - 1)?.start.orEmpty()} 上课",
                canMinus = start > 1,
                canPlus = start < 12,
                onMinus = { val ns = (start - 1).coerceAtLeast(1); onSelectSlot(ns, maxOf(ns, end)) },
                onPlus = { val ns = (start + 1).coerceAtMost(12); onSelectSlot(ns, maxOf(ns, end)) },
                modifier = Modifier.weight(1f),
            )
            PeriodStepperCard(
                title = "结束节次",
                value = end,
                timeText = "${times.getOrNull(end - 1)?.end.orEmpty()} 下课",
                canMinus = end > start,
                canPlus = end < 12,
                onMinus = { onSelectSlot(start, (end - 1).coerceAtLeast(start)) },
                onPlus = { onSelectSlot(start, (end + 1).coerceAtMost(12)) },
                modifier = Modifier.weight(1f),
            )
        }

        val curRangeLabel = ClassroomDateQuery.periodRangeText(start, end, times)
        Text(
            if (clockNote.isNotBlank()) "当前：$clockNote（$curRangeLabel）" else "当前查询：$curRangeLabel（区间内每节均需无课）",
            fontSize = 11.sp, color = if (clockNote.isNotBlank()) scheme.primary else scheme.onSurfaceVariant, lineHeight = 16.sp,
        )
    }
}

@Composable
private fun PeriodStepperCard(
    title: String,
    value: Int,
    timeText: String,
    canMinus: Boolean,
    canPlus: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(scheme.surfaceVariant.copy(alpha = 0.38f))
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(title, fontSize = 11.5.sp, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            StepButton("−", canMinus, onMinus)
            Text(
                "第$value" + "节",
                fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface,
                modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
            )
            StepButton("+", canPlus, onPlus)
        }
        Text(timeText, fontSize = 10.5.sp, color = scheme.primary, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun StepButton(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (enabled) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceVariant.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (enabled) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.4f), maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildingSelector(
    allBuildings: List<String>,
    selectedBuildings: Set<String>,
    favBuildingSet: Set<String>,
    onChangeSelected: (Set<String>) -> Unit,
    onToggleFav: (String) -> Unit,
    onLoadBuildings: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("楼栋筛选（共 ${allBuildings.size} 栋，可多选；不选=全部）", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            if (selectedBuildings.isNotEmpty()) {
                TextButton(onClick = { onChangeSelected(emptySet()) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Text("清空", fontSize = 12.sp)
                }
            }
        }
        val presetBuildings = remember(allBuildings) {
            listOf("二教", "一教", "五教", "博学楼", "厚德楼", "东区主教学楼").filter { b -> allBuildings.any { it == b } }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onChangeSelected(if (selectedBuildings.containsAll(presetBuildings) && presetBuildings.isNotEmpty()) selectedBuildings - presetBuildings.toSet() else (selectedBuildings + presetBuildings)) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
            ) { Text("常用教学楼 (${presetBuildings.size}栋)", fontSize = 11.5.sp, maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = onLoadBuildings,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
            ) { Text("刷新楼栋列表", fontSize = 11.5.sp, maxLines = 1, softWrap = false) }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            allBuildings.forEach { b ->
                val fav = b in favBuildingSet
                val selected = b in selectedBuildings
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) scheme.secondaryContainer else scheme.surfaceVariant.copy(alpha = 0.55f))
                            .border(1.dp, if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .toggleable(
                                value = selected,
                                role = Role.Checkbox,
                                onValueChange = { nowSelected ->
                                    onChangeSelected(if (nowSelected) selectedBuildings + b else selectedBuildings - b)
                                },
                            )
                            .padding(start = 12.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            b,
                            fontSize = 12.sp,
                            color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onToggleFav(b) }
                            .semantics { contentDescription = if (fav) "取消收藏楼栋 $b" else "收藏楼栋 $b" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (fav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = null,
                            tint = if (fav) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
