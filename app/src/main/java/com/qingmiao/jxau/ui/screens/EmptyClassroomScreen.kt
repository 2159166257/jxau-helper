package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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

/** 一键查询：读取教务教室课表，在本机计算指定星期、节次无课的教室。 */
@Composable
fun EmptyClassroomScreen(ui: ClassroomUi, defaultDay: Int, onQuery: (Int, Int, Int) -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var day by rememberSaveable { mutableStateOf(defaultDay.coerceIn(1, 7)) }
    var slot by rememberSaveable { mutableStateOf(0) }
    val slots = listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8, 9 to 10, 11 to 12)
    Column(Modifier.fillMaxSize().background(scheme.background)) {
        PageHero("空教室", "一键查询 · 当前第 ${ui.week.ifZeroOne()} 周 · 只读教务课表", onBack = onDismiss)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("星期", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..7).forEach { d -> FilterChip(selected = day == d, onClick = { day = d }, label = { Text(listOf("一","二","三","四","五","六","日")[d - 1] + "", fontSize = 12.sp) }, modifier = Modifier.weight(1f)) }
            }
            Text("节次", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                slots.forEachIndexed { i, p -> FilterChip(selected = slot == i, onClick = { slot = i }, label = { Text("${p.first}-${p.second}", fontSize = 12.sp) }) }
            }
            Button(onClick = { onQuery(day, slots[slot].first, slots[slot].second) }, enabled = !ui.loading, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                if (ui.loading) { CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)) }
                Text(if (ui.loading) "正在分析教室课表…" else "一键查询空教室", fontWeight = FontWeight.Medium)
            }
            ui.error?.let { Text(it, color = scheme.error, fontSize = 12.sp, lineHeight = 18.sp) }
        }
        if (!ui.queried && !ui.loading) {
            Text("选择星期和节次后点击查询。结果来自教务系统按教室课表，在本机判断该时段是否有课；调停课或临时占用请以现场和教务通知为准。", color = scheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp))
        }
        if (ui.queried) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("空闲 ${ui.emptyRooms.size} 间", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = scheme.primary)
                Spacer(Modifier.weight(1f)); Text("已检查 ${ui.checked} 间教室", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
            if (ui.emptyRooms.isEmpty()) Text("该时段暂未找到可用空教室，可换一个节次再试。", color = scheme.onSurfaceVariant, modifier = Modifier.padding(22.dp))
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ui.emptyRooms.chunked(2)) { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { name -> QmCard(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 13.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(7.dp).background(scheme.primary, RoundedCornerShape(50))); Spacer(Modifier.width(8.dp)); Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium) } } }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun Int.ifZeroOne(): Int = if (this <= 0) 1 else this
