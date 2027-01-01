package com.qingmiao.jxau.ui.screens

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
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.ui.ClassroomUi
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.QmCard

/** 一键查询：读取教务教室课表，在本机按目标周次区间计算无课教室，支持楼栋筛选与收藏置顶。 */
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
) {
    val scheme = MaterialTheme.colorScheme
    var queryMode by rememberSaveable { mutableStateOf(0) } // 0=单日精确，1=多天连看
    var startOffset by rememberSaveable { mutableStateOf(1) } // 默认明天开始
    var daysCount by rememberSaveable { mutableStateOf(3) }
    var multiOnlyIntersection by rememberSaveable { mutableStateOf(false) }
    var day by rememberSaveable { mutableStateOf((initialDay ?: defaultDay).coerceIn(1, 7)) }
    var slot by rememberSaveable {
        val s0 = (initialStart ?: 1).coerceIn(1, 12)
        val e0 = (initialEnd ?: 2).coerceIn(s0, 12)
        val idx0 = listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8, 9 to 10, 11 to 12).indexOfFirst { it.first == s0 && it.second == e0 }
        mutableStateOf(if (idx0 >= 0) idx0 else 0)
    }
    var weeksInput by rememberSaveable { mutableStateOf(initialWeek?.toString().orEmpty()) }
    var onlyFavorites by rememberSaveable { mutableStateOf(false) }
    var selectedBuildings by remember { mutableStateOf<Set<String>>(initialBuilding?.takeIf { it.isNotBlank() }?.let { setOf(it) } ?: emptySet()) }
    var startTime by rememberSaveable { mutableStateOf((initialStart ?: 1).coerceIn(1, 12)) }
    var endTime by rememberSaveable { mutableStateOf((initialEnd ?: 2).coerceIn((initialStart ?: 1).coerceIn(1, 12), 12)) }
    val slots = listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8, 9 to 10, 11 to 12)

    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (ui.availableBuildings.isEmpty()) onLoadBuildings()
    }

    androidx.compose.runtime.LaunchedEffect(autoQueryKey, autoQuery) {
        if (autoQuery) {
            kotlinx.coroutines.delay(150)
            onQuery(day, startTime, endTime, weeksInput, selectedBuildings)
        }
    }

    val allBuildings = remember(ui.availableBuildings, favoriteBuildings) {
        (favoriteBuildings + ui.availableBuildings).distinct()
    }
    val favRoomSet = remember(favoriteRooms) { favoriteRooms.toSet() }
    val favBuildingSet = remember(favoriteBuildings) { favoriteBuildings.toSet() }

    fun triggerQuery() = onQuery(day, startTime, endTime, weeksInput, selectedBuildings)

    val displayedRooms = remember(ui.emptyRooms, onlyFavorites, favoriteRooms, favoriteBuildings, ui.roomBuildings) {
        if (!onlyFavorites) ui.emptyRooms
        else ui.emptyRooms.filter { r ->
            r in favoriteRooms || favoriteBuildings.any { b -> r.startsWith(b) || ui.roomBuildings[r] == b }
        }
    }

    Column(Modifier.fillMaxSize().background(scheme.background)) {
        PageHero("空教室", "周次校验 · 楼栋收藏 · 只读教务课表", onBack = onDismiss)

        LazyColumn(
            Modifier.fillMaxSize().testTag("classroom_lazy_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = queryMode == 0, onClick = { queryMode = 0 }, label = { Text("单日精确", fontSize = 12.sp) }, modifier = Modifier.weight(1f))
                        FilterChip(selected = queryMode == 1, onClick = { queryMode = 1 }, label = { Text("多天连看 · 找共同点", fontSize = 12.sp) }, modifier = Modifier.weight(1.4f))
                    }
                    if (queryMode == 0) {
                        Text("星期", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..7).forEach { d ->
                                FilterChip(
                                    selected = day == d,
                                    onClick = { day = d },
                                    label = { Text(listOf("一", "二", "三", "四", "五", "六", "日")[d - 1], fontSize = 12.sp) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    } else {
                        Text("起始日期（自动识别调休）", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("今天" to 0, "明天" to 1, "后天" to 2, "大后天" to 3).forEach { (label, off) ->
                                FilterChip(selected = startOffset == off, onClick = { startOffset = off }, label = { Text(label, fontSize = 12.sp) }, modifier = Modifier.weight(1f))
                            }
                        }
                        Text("连看天数", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(2, 3, 5, 7).forEach { n ->
                                FilterChip(selected = daysCount == n, onClick = { daysCount = n }, label = { Text("${n}天", fontSize = 12.sp) }, modifier = Modifier.weight(1f))
                            }
                        }
                        Text("只拉一次教务课表，本地连算 $daysCount 天：可同时看每天各自的空教室，或一键筛选「这些天每天该时段都空闲」的教室。", fontSize = 11.sp, color = scheme.primary, lineHeight = 17.sp)
                    }
                    Text("节次", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        slots.forEachIndexed { i, p ->
                            FilterChip(selected = startTime == p.first && endTime == p.second, onClick = { startTime = p.first; endTime = p.second; slot = i }, label = { Text("${p.first}-${p.second}", fontSize = 12.sp) })
                        }
                    }
                    Text("自定义跨节次区间", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        (1..12).forEach { p ->
                            FilterChip(
                                selected = startTime == p,
                                onClick = { startTime = p; if (endTime < p) endTime = p },
                                label = { Text("起$p", fontSize = 11.sp) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        (1..12).forEach { p ->
                            FilterChip(
                                selected = endTime == p,
                                onClick = { endTime = p; if (startTime > p) startTime = p },
                                label = { Text("止$p", fontSize = 11.sp) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Text("当前查询：第 $startTime-$endTime 节" + if (endTime - startTime >= 1) "（跨 ${
                        (startTime..endTime).windowed(2).count { (a, b) -> b == a + 1 } + 1
                    } 个预设时段，需逐段都为无课）" else "", fontSize = 11.sp, color = scheme.onSurfaceVariant)

                    OutlinedTextField(
                        value = weeksInput,
                        onValueChange = { weeksInput = it.take(40) },
                        label = { Text("周次（留空=当前第 $currentWeek 周）") },
                        placeholder = { Text("如 6、6-10 或 1,3,5-8") },
                        supportingText = { Text("填写多周时，必须每一周该时段都无课才算空闲") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (allBuildings.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("楼栋筛选（共 ${allBuildings.size} 栋，可多选；不选=全部教室）", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            if (selectedBuildings.isNotEmpty()) {
                                TextButton(onClick = { selectedBuildings = emptySet() }) { Text("清空", fontSize = 12.sp) }
                            }
                        }
                        val presetBuildings = remember(allBuildings) {
                            listOf("二教", "一教", "五教", "博学楼", "厚德楼", "东区主教学楼").filter { b -> allBuildings.any { it == b } }
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = false, onClick = { selectedBuildings = presetBuildings.toSet() }, label = { Text("常用教学楼 (${presetBuildings.size}栋)", fontSize = 11.sp) })
                            FilterChip(selected = false, onClick = { onLoadBuildings() }, label = { Text("刷新楼栋列表", fontSize = 11.sp) })
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            allBuildings.forEach { b ->
                                val fav = b in favBuildingSet
                                val selected = b in selectedBuildings
                                // 选中区域与星标收藏拆成两个平级独立点击区，避免嵌套 clickable 吞掉外层 OnClick 语义
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (selected) scheme.secondaryContainer else scheme.surfaceVariant.copy(alpha = 0.55f))
                                            .border(
                                                1.dp,
                                                if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.5f),
                                                RoundedCornerShape(50),
                                            )
                                            .toggleable(
                                                value = selected,
                                                role = Role.Checkbox,
                                                onValueChange = { nowSelected ->
                                                    selectedBuildings = if (nowSelected) selectedBuildings + b else selectedBuildings - b
                                                },
                                            )
                                            .padding(start = 11.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(b, fontSize = 12.sp, color = if (selected) scheme.onSecondaryContainer else scheme.onSurface)
                                    }
                                    Spacer(Modifier.width(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(50))
                                            .clickable { onToggleFavoriteBuilding(b) }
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

                    Button(
                        onClick = {
                            if (queryMode == 0) triggerQuery()
                            else onQueryMultiDay(startOffset, daysCount, startTime, endTime, weeksInput, selectedBuildings)
                        },
                        enabled = !ui.loading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (ui.loading) { CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)) }
                        Text(if (ui.loading) "正在查询教务教室课表…" else if (queryMode == 0) "一键查询空教室" else "查询连续 $daysCount 天空教室", fontWeight = FontWeight.Medium)
                    }
                    if (ui.loading && ui.progressText.isNotBlank()) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(ui.progressText, color = scheme.primary, fontSize = 12.sp)
                    }
                    ui.error?.let { Text(it, color = scheme.error, fontSize = 12.sp, lineHeight = 18.sp) }
                }
            }

            if (queryMode == 1 && ui.multiDayQueried) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            ui.multiDayNote.ifBlank { "多天连看结果" },
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = scheme.primary,
                        )
                        if (ui.multiDayShortLabels.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                ui.multiDayShortLabels.forEachIndexed { i, lbl ->
                                    Surface(shape = RoundedCornerShape(6.dp), color = scheme.surfaceVariant.copy(alpha = 0.7f)) {
                                        Text(lbl, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp))
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !multiOnlyIntersection, onClick = { multiOnlyIntersection = false }, label = { Text("矩阵·全部", fontSize = 12.sp) })
                            FilterChip(selected = multiOnlyIntersection, onClick = { multiOnlyIntersection = true }, label = { Text("交集·每天均空", fontSize = 12.sp) })
                        }
                        Text(
                            if (multiOnlyIntersection) "仅展示在所选连续 $daysCount 天该时段都无课的教室（方便团队/社团固定活动）" else "✓ = 当天该时段无课；— = 有课或不可用。按连续空闲天数优先排序，点右上角星标收藏教室。",
                            fontSize = 11.sp, color = scheme.onSurfaceVariant, lineHeight = 16.sp,
                        )
                    }
                }
                val multiList = if (multiOnlyIntersection) ui.multiDayRows.filter { it.allDaysFree } else ui.multiDayRows
                if (multiList.isEmpty()) {
                    item { Text(if (multiOnlyIntersection) "这些天没有每天该时段都空着的教室，可切回「矩阵·全部」看部分日期空闲的教室。" else "暂无教室数据", fontSize = 13.sp, color = scheme.onSurfaceVariant) }
                }
                items(multiList.take(300), key = { "md_${it.room}" }) { row ->
                    QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    if (row.building.isNotBlank() && !row.room.startsWith(row.building)) {
                                        Text(row.building, fontSize = 10.sp, color = scheme.primary)
                                    }
                                    Text(row.room, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                }
                                Surface(shape = RoundedCornerShape(50), color = if (row.allDaysFree) scheme.primaryContainer else scheme.surfaceVariant) {
                                    Text("空 ${row.freeCount}/${row.freeFlags.size} 天", fontSize = 11.sp, color = if (row.allDaysFree) scheme.onPrimaryContainer else scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                val isFav = row.room in favRoomSet
                                Icon(
                                    if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = if (isFav) "取消收藏教室" else "收藏教室",
                                    tint = if (isFav) scheme.primary else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp).clickable { onToggleFavoriteRoom(row.room) },
                                )
                            }
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                row.freeFlags.forEachIndexed { idx, ok ->
                                    val lbl = ui.multiDayShortLabels.getOrNull(idx).orEmpty()
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (ok) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceVariant.copy(alpha = 0.45f),
                                    ) {
                                        Text(
                                            "$lbl ${if (ok) "✓" else "—"}",
                                            fontSize = 10.sp,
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

            if (!ui.queried && !ui.loading) {
                item {
                    Text(
                        "默认查询校历校准后的第 $currentWeek 周。结果来自教务「按教室查课表」接口在本机计算；调停课、考试占场或临时借用请以现场与教务通知为准。",
                        color = scheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 19.sp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }

            if (ui.queried) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("空闲 ${displayedRooms.size} 间", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = scheme.primary)
                            Spacer(Modifier.weight(1f))
                            Text("已检查 ${ui.checked} 间教室", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                        if (ui.weekLabel.isNotBlank()) {
                            val termPrefix = if (ui.term.isNotBlank()) "教务学期 ${ui.term} · " else ""
                            Text("$termPrefix${ui.weekLabel}", fontSize = 12.sp, color = scheme.onSurfaceVariant, lineHeight = 17.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !onlyFavorites,
                                onClick = { onlyFavorites = false },
                                label = { Text("全部空教室", fontSize = 12.sp) },
                            )
                            FilterChip(
                                selected = onlyFavorites,
                                onClick = { onlyFavorites = true },
                                label = { Text("只看收藏", fontSize = 12.sp) },
                                leadingIcon = { Icon(Icons.Rounded.BookmarkBorder, null, Modifier.size(15.dp)) },
                            )
                        }
                        if (ui.truncated) {
                            Text("空教室较多，本次仅展示前 ${ui.emptyRooms.size} 间（收藏优先）；可用楼栋筛选缩小范围。", fontSize = 12.sp, color = scheme.tertiary)
                        }
                        if (displayedRooms.isEmpty()) {
                            Text(
                                when {
                                    onlyFavorites -> "该时段暂无收藏楼栋/收藏教室空闲，可切回「全部空教室」查看。"
                                    ui.checked == 0 -> "本次未检查到所选范围内的教室（0 间），请点「刷新楼栋列表」或切换楼栋后重新点击查询。"
                                    else -> "该时段（含所选周次）暂未找到可用空教室，可换一个节次或调整周次再试。"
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
                                            Text(bLabel, fontSize = 10.sp, color = scheme.primary, maxLines = 1)
                                        }
                                        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, maxLines = 2)
                                    }
                                    Icon(
                                        if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = if (isFav) "取消收藏教室" else "收藏教室",
                                        tint = if (isFav) scheme.primary else scheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp).clickable { onToggleFavoriteRoom(name) },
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
}
