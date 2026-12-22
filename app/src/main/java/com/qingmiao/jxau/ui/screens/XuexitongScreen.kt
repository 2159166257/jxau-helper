package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.ui.XxtUi
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard

@Composable
fun XuexitongScreen(ui: XxtUi, onPhone: (String) -> Unit, onLogin: (String) -> Unit, onRefresh: () -> Unit, onLogout: () -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var code by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("全部") }
    Column(Modifier.fillMaxSize().background(scheme.background)) {
        PageHero("学习通作业", if (ui.loggedIn) "只读同步 · 共 ${ui.works.size} 条 · 不自动提交作业" else "短信验证码登录 · 课程作业聚合", onBack = onDismiss)
        if (!ui.loggedIn) Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Text("在官方学习通 App 获取验证码", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text("打开学习通 App → 手机号验证码登录 → 输入下方手机号并获取短信验证码，然后填到这里。学习通网页发码前有人机验证，因此不在 App 内自动发码。", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, lineHeight = 19.sp)
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(ui.phone, onPhone, Modifier.fillMaxWidth(), label = { Text("学习通绑定手机号") }, singleLine = true, shape = RoundedCornerShape(14.dp), enabled = !ui.loading)
                    Spacer(Modifier.height(9.dp))
                    OutlinedTextField(code, { code = it.filter(Char::isDigit).take(8); }, Modifier.fillMaxWidth(), label = { Text("短信验证码") }, singleLine = true, shape = RoundedCornerShape(14.dp), enabled = !ui.loading)
                    ui.error?.let { Text(it, color = scheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp), lineHeight = 18.sp) }
                    Spacer(Modifier.height(13.dp))
                    Button(onClick = { onLogin(code) }, enabled = !ui.loading && code.isNotBlank(), modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                        if (ui.loading) { CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp); Spacer(Modifier.width(7.dp)) }
                        Text(if (ui.loading) "登录并读取作业…" else "登录并读取作业", fontWeight = FontWeight.Medium)
                    }
                }
            }
            Text("会话使用独立 Android Keystore AES-256-GCM 加密，只在本机使用，不进入备份。仅读取课程与作业列表，不包含自动答题、提交或修改学习进度。", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, lineHeight = 18.sp)
        } else {
            val pending = ui.works.count { it.pending }; val urgent = ui.works.count { it.urgent }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QmCard(Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) { Column { Text("$pending", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = scheme.primary); Text("未完成", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant) } }
                QmCard(Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) { Column { Text("$urgent", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = if (urgent > 0) scheme.error else scheme.onSurfaceVariant); Text("24 小时内截止", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant) } }
                QmCard(Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) { Column { Text("${ui.works.count { it.done }}", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface); Text("已完成", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant) } }
            }
            Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("全部", "未完成", "已完成").forEach { f -> FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f, fontSize = 12.sp) }) }
                Spacer(Modifier.weight(1f)); IconButton(onClick = onRefresh, enabled = !ui.loading) { if (ui.loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Rounded.Refresh, "刷新作业", tint = scheme.primary) }
            }
            ui.error?.let { Text(it, color = scheme.error, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)) }
            val visible = ui.works.filter { when (filter) { "未完成" -> it.pending; "已完成" -> it.done; else -> true } }.sortedBy { if (it.done) 1 else 0 }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(visible, key = { it.id + it.title }) { w ->
                    QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Column {
                            Row(verticalAlignment = Alignment.Top) {
                                Column(Modifier.weight(1f)) { Text(w.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, color = if (w.done) scheme.onSurfaceVariant else scheme.onSurface, lineHeight = 21.sp); Spacer(Modifier.height(4.dp)); Text(w.course, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
                                Spacer(Modifier.width(8.dp))
                                val (bg, fg) = when (w.status) { "已完成" -> scheme.surfaceVariant to scheme.onSurfaceVariant; "未提交" -> scheme.errorContainer to scheme.onErrorContainer; else -> scheme.secondaryContainer to scheme.onSecondaryContainer }
                                Pill(w.status, bg, fg)
                            }
                            if (w.remaining.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(w.remaining + if (w.urgent) " · 即将截止" else "", color = if (w.urgent) scheme.error else scheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = if (w.urgent) FontWeight.Medium else FontWeight.Normal) }
                        }
                    }
                }
                item { TextButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("退出学习通并清除本机会话", color = scheme.onSurfaceVariant) } }
                item { Text("数据来自你本人学习通账号的作业列表；状态和剩余时间以学习通官方为准。", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, lineHeight = 17.sp) }
            }
        }
    }
}
