package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.COUNTDOWN_TEMPLATES
import com.qingmiao.jxau.data.CountdownEvent
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.countdownDays
import com.qingmiao.jxau.data.countdownLabel
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard

@Composable
fun CountdownScreen(state: PersistedState, onSave: (CountdownEvent) -> Boolean, onDelete: (String) -> Unit, onDismiss: () -> Unit) {
    val today = java.time.LocalDate.now()
    var editingId by remember { mutableStateOf<String?>(null) }
    var template by remember { mutableStateOf("cet4") }
    var title by remember { mutableStateOf("大学英语四级") }
    var date by remember { mutableStateOf("") }
    var note by remember { mutableStateOf(COUNTDOWN_TEMPLATES.first().note) }
    var formError by remember { mutableStateOf<String?>(null) }
    val sorted = remember(state.countdowns) {
        state.countdowns.sortedWith(compareBy<CountdownEvent> { (countdownDays(it.targetDate) ?: Long.MAX_VALUE) < 0 }.thenBy { kotlin.math.abs(countdownDays(it.targetDate) ?: Long.MAX_VALUE) })
    }
    val nearest = sorted.firstOrNull { (countdownDays(it.targetDate) ?: -1) >= 0 }
    val nearestDays = nearest?.let { countdownDays(it.targetDate) }
    val theme = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize().background(theme.background)) {
        PageHero("考试倒计时", "四六级、考研、教资、期末与自定义目标 · 天数为本机日期实时计算", onBack = onDismiss)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (editingId == null) "添加倒计时" else "编辑倒计时", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (nearest != null && nearestDays != null) Pill(if (nearestDays == 0L) "今天开考" else "最近 ${nearestDays} 天", theme.primaryContainer, theme.onPrimaryContainer)
                        else Pill("尚未设置目标", theme.surfaceVariant, theme.onSurfaceVariant)
                    }
                    if (nearest != null && nearestDays != null) Text("${nearest.title} · ${countdownLabel(nearestDays)}", style = MaterialTheme.typography.bodySmall, color = theme.primary, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 5.dp))
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        COUNTDOWN_TEMPLATES.forEach { t ->
                            FilterChip(selected = template == t.key, onClick = { template = t.key; if (editingId == null) { title = t.title; note = t.note }; formError = null }, label = { Text(t.title.replace("大学英语", "").replace("考试", "").replace("全国", ""), fontSize = 12.sp) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = title, onValueChange = { title = it.take(30); formError = null }, label = { Text("目标名称 *") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = date, onValueChange = { v -> date = v.filter { it.isDigit() || it == '-' }.take(10); formError = null }, label = { Text("考试 / 目标日期 *") }, placeholder = { Text("YYYY-MM-DD，例如 2027-06-19") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = note, onValueChange = { note = it.take(100) }, label = { Text("备注（选填）") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    formError?.let { Text(it, color = theme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        if (editingId != null) OutlinedButton(onClick = { editingId = null; title = "大学英语四级"; date = ""; note = COUNTDOWN_TEMPLATES.first().note; formError = null }, shape = RoundedCornerShape(14.dp)) { Text("取消编辑") }
                        Button(onClick = {
                            val days = countdownDays(date)
                            if (title.isBlank()) formError = "请填写目标名称"
                            else if (days == null) formError = "日期格式应为 YYYY-MM-DD，并且是真实存在的日期"
                            else if (onSave(CountdownEvent(id = editingId ?: java.util.UUID.randomUUID().toString(), title = title.trim(), targetDate = date, template = template, note = note.trim()))) { editingId = null; date = ""; title = COUNTDOWN_TEMPLATES.first().title; note = COUNTDOWN_TEMPLATES.first().note; formError = null }
                        }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(46.dp)) { Text(if (editingId == null) "保存倒计时" else "保存修改", fontWeight = FontWeight.Bold) }
                    }
                    Text("官方考试日期以教育部考试院、学校教务处正式通知为准。本应用只做本地倒计时，不会把推测日期当作官方安排。", style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant, modifier = Modifier.padding(top = 9.dp), lineHeight = 17.sp)
                }
            }
            Spacer(Modifier.height(15.dp))
            Text("我的目标", style = MaterialTheme.typography.titleMedium)
            if (sorted.isEmpty()) QmCard(Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("还没有倒计时。选择上方的四六级、考研等模板，填入官方公布的考试日期即可开始倒计时。", style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant) }
            sorted.forEach { event ->
                val days = countdownDays(event.targetDate) ?: return@forEach
                val active = days >= 0
                val urgent = active && days <= 14
                QmCard(Modifier.fillMaxWidth().padding(top = 9.dp), contentPadding = PaddingValues(15.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(74.dp)) {
                            if (active) {
                                Text(if (days == 0L) "今天" else "${days}", fontSize = if (days == 0L) 24.sp else 34.sp, fontWeight = FontWeight.ExtraBold, color = if (urgent) theme.error else theme.primary)
                                Text(if (days == 0L) "开考" else "天", fontSize = 11.sp, color = theme.onSurfaceVariant)
                            } else { Text("已过", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = theme.onSurfaceVariant); Text("${-days} 天", fontSize = 11.sp, color = theme.onSurfaceVariant) }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Text(event.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold); if (urgent) { Spacer(Modifier.width(6.dp)); Pill("冲刺中", theme.errorContainer, theme.onErrorContainer) } }
                            Text("${event.targetDate} · ${DateUtils.weekdayFull(java.time.LocalDate.parse(event.targetDate).dayOfWeek.value)} · ${countdownLabel(days)}", style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                            if (event.note.isNotBlank()) Text(event.note, style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp), lineHeight = 16.sp)
                        }
                        IconButton(onClick = { editingId = event.id; template = event.template; title = event.title; date = event.targetDate; note = event.note; formError = null }) { Icon(Icons.Rounded.Edit, "编辑 ${event.title}", tint = theme.primary) }
                        IconButton(onClick = { onDelete(event.id) }) { Icon(Icons.Rounded.Delete, "删除 ${event.title}", tint = theme.onSurfaceVariant) }
                    }
                }
            }
            Text("倒计时每天随设备日期自动更新；数据仅保存在本机并随 JSON/zip 备份。应用未常驻后台，不发送系统通知。", style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 28.dp), lineHeight = 17.sp)
        }
    }
}
