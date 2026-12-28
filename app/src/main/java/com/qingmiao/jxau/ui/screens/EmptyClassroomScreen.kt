package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
) {
    val scheme = MaterialTheme.colorScheme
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

    val displayedRooms = remember(ui.emptyRooms, onlyFavorites, favoriteRooms, favoriteBuildings) {
        if (!onlyFavorites) ui.emptyRooms
        else ui.emptyRooms.filter { r -> r in favoriteRooms || favoriteBuildings.any { b -> r.startsWith(b) } }
    }

    Column(Modifier.fillMaxSize().background(scheme.background)) {
        PageHero("空教室", "周次校验 · 楼栋收藏 · 只读教务课表", onBack = onDismiss)

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            Text("楼栋筛选（可多选）", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                            Spacer(Modifier.weight(1f))
                            if (selectedBuildings.isNotEmpty()) {
                                TextButton(onClick = { selectedBuildings = emptySet() }) { Text("清空", fontSize = 12.sp) }
                            }
                        }
                        Text("点星标收藏常用楼栋，收藏楼栋与教室会自动置顶，同步课表也不会丢失。", fontSize = 11.sp, color = scheme.onSurfaceVariant, lineHeight = 16.sp)
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            allBuildings.forEach { b ->
                                val fav = b in favBuildingSet
                                FilterChip(
                                    selected = b in selectedBuildings,
                                    onClick = {
                                        selectedBuildings = if (b in selectedBuildings) selectedBuildings - b else selectedBuildings + b
                                    },
                                    label = { Text(b, fontSize = 12.sp) },
                                    leadingIcon = {
                                        Icon(
                                            if (fav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = if (fav) "取消收藏楼栋" else "收藏楼栋",
                                            tint = if (fav) scheme.primary else scheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp).clickable { onToggleFavoriteBuilding(b) },
                                        )
                                    },
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { triggerQuery() },
                        enabled = !ui.loading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (ui.loading) { CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)) }
                        Text(if (ui.loading) "正在分析教室课表…" else "一键查询空教室", fontWeight = FontWeight.Medium)
                    }
                    ui.error?.let { Text(it, color = scheme.error, fontSize = 12.sp, lineHeight = 18.sp) }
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
                            Text(ui.weekLabel, fontSize = 12.sp, color = scheme.onSurfaceVariant, lineHeight = 17.sp)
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
                                if (onlyFavorites) "该时段暂无收藏楼栋/收藏教室空闲，可切回「全部空教室」查看。" else "该时段（含所选周次）暂未找到可用空教室，可换一个节次或调整周次再试。",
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
                                    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 2)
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
