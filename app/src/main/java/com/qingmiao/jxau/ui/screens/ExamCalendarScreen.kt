package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.ExamCalendarEngine
import com.qingmiao.jxau.data.ExamCalendarStore
import com.qingmiao.jxau.data.ExamPlanItem
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono
import java.time.LocalDate
import java.util.UUID

/**
 * 考试考证日历：合并自定义考试/考证、校历考试周窗口与历年规律参考窗口。
 * 参考窗口均明确标注「参考窗口，以官方公告为准」，不伪装成已发布精确日期。
 */
@Composable
fun ExamCalendarScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { ExamCalendarStore(context) }
    var custom by remember { mutableStateOf(store.items()) }
    var showReferences by remember { mutableStateOf(true) }
    var showAdd by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("考试") }
    var date by remember { mutableStateOf(LocalDate.now().plusDays(14).toString()) }
    var timeText by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf("") }
    val uriHandler = LocalUriHandler.current
    val today = remember { LocalDate.now() }
    val merged = remember(custom, showReferences, today) { ExamCalendarEngine.mergeItems(custom, showReferences, today) }
    val upcoming = merged.filter { (it.daysLeft(today) ?: Long.MAX_VALUE) >= 0 }
    val kindLabels = listOf("考试", "四六级", "计算机", "考研", "考证", "其他")

    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = "考试 · 考证日历",
            subtitle = "课表/自定义考试 + 校历考试周 + 考证参考窗口",
            onBack = onBack,
            trailing = {
                Surface(onClick = { showAdd = !showAdd }, shape = RoundedCornerShape(11.dp), color = QmD.accentBg(), contentColor = QmD.accent()) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (showAdd) Icons.Rounded.Close else Icons.Rounded.Add, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(if (showAdd) "收起" else "添加", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
        )
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = QmD.accentBg(), modifier = Modifier.fillMaxWidth()) {
                Text("校历考试周为全校区间，单科考场请以教务排考通知为准；四六级、计算机、考研等窗口按往年规律整理，仅供备考规划，报名与考试时间以官方公告为准。", color = QmD.sub(), fontSize = 10.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(10.dp))
            }
            Spacer(Modifier.height(8.dp))
            if (showAdd) {
                QmCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("添加考试 / 考证", color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = title, onValueChange = { title = it.take(40) }, label = { Text("名称（如：高等数学期末 / 四级笔试）") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            kindLabels.forEach { k ->
                                Surface(onClick = { kind = k }, shape = RoundedCornerShape(50), color = if (kind == k) QmD.accent() else QmD.borderSoft(), contentColor = if (kind == k) Color.White else QmD.sub()) {
                                    Text(k, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = date, onValueChange = { date = it.take(10) }, label = { Text("日期 yyyy-MM-dd") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1.15f))
                            OutlinedTextField(value = timeText, onValueChange = { timeText = it.take(20) }, label = { Text("时间（可空）") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = location, onValueChange = { location = it.take(40) }, label = { Text("地点 / 考场（可空）") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = note, onValueChange = { note = it.take(100) }, label = { Text("备注（可空）") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        if (formError.isNotBlank()) Text(formError, color = QmD.danger(), fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            val parsed = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
                            when {
                                title.trim().isBlank() -> formError = "请填写考试名称"
                                parsed == null -> formError = "日期格式需为 yyyy-MM-dd，例如 2027-01-10"
                                else -> {
                                    val item = ExamPlanItem(UUID.randomUUID().toString(), title.trim(), kind, parsed.toString(), timeText.trim(), location.trim(), false, note.trim())
                                    custom = store.add(item)
                                    title = ""; timeText = ""; location = ""; note = ""; formError = ""; showAdd = false
                                }
                            }
                        }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(44.dp)) { Text("保存到考试日历", fontWeight = FontWeight.Bold) }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("即将到来（${upcoming.size}）", color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("显示参考窗口", color = QmD.sub(), fontSize = 11.sp)
                Spacer(Modifier.width(4.dp))
                Switch(checked = showReferences, onCheckedChange = { showReferences = it }, modifier = Modifier.height(28.dp))
            }
            if (upcoming.isEmpty()) {
                Text("暂无即将到来的考试，点右上角「添加」记录你的期末考试或考证计划。", color = QmD.sub(), fontSize = 12.sp, modifier = Modifier.padding(vertical = 24.dp))
            }
            upcoming.forEach { item ->
                val left = item.daysLeft(today) ?: 0L
                val pillColors = when {
                    item.official -> QmD.accentBg() to QmD.accent()
                    item.kind == "校历" -> QmD.borderSoft() to QmD.sub()
                    else -> QmD.okBg() to QmD.ok()
                }
                QmCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Column(Modifier.width(50.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (left == 0L) "今天" else "${left}天", color = if (left <= 3) QmD.danger() else QmD.accent(), fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
                            Text("${item.date.take(4)}.${item.date.drop(5)}", color = QmD.faint(), fontSize = 8.5.sp, fontFamily = QmMono)
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.title, color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(5.dp))
                                Pill(item.kind, pillColors.first, pillColors.second, fontSize = 9)
                            }
                            val meta = listOf(item.timeText, item.location).filter { it.isNotBlank() }.joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(meta, color = QmD.sub(), fontSize = 10.5.sp, lineHeight = 15.sp)
                            }
                            if (item.note.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(item.note, color = QmD.faint(), fontSize = 10.sp, lineHeight = 14.sp)
                            }
                            if (item.official) {
                                Spacer(Modifier.height(5.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { runCatching { uriHandler.openUri("https://jwc.jxau.edu.cn/tzgg.htm") } }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 9.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) { Text("教务通知", fontSize = 10.sp) }
                                    OutlinedButton(onClick = { runCatching { uriHandler.openUri("https://cet-bm.neea.edu.cn/") } }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 9.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) { Text("四六级官网", fontSize = 10.sp) }
                                    OutlinedButton(onClick = { runCatching { uriHandler.openUri("https://yz.chsi.com.cn/") } }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 9.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) { Text("研招网", fontSize = 10.sp) }
                                }
                            }
                        }
                        if (!item.official) {
                            IconButton(onClick = { custom = store.remove(item.id) }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.Delete, "删除", tint = QmD.faint(), modifier = Modifier.size(16.dp)) }
                        }
                    }
                }
            }
            Text("提示：在「设置 → 提醒开关」开启「考证/考试日历提醒」后，临考 14 天内会由后台每日检查并本地通知（每天最多提醒一次同一条目）。", color = QmD.faint(), fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp, bottom = 30.dp))
        }
    }
}
