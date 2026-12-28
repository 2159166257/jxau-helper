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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.SmartXgApi
import com.qingmiao.jxau.data.SmartXgSnapshot
import com.qingmiao.jxau.data.StudentProfile
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 智慧学工原生只读看板：用户提供本人已登录小程序的有效 token，仅调用 GET 查询接口。 */
@Composable
fun SmartXgScreen(onDismiss: () -> Unit, profile: StudentProfile = StudentProfile()) {
    val scheme = MaterialTheme.colorScheme
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    var token by rememberSaveable { mutableStateOf("") }
    var snap by remember { mutableStateOf<SmartXgSnapshot?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun load(t: String) {
        if (t.isBlank() || loading) return
        loading = true; error = null
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { SmartXgApi(t).fetch() } }
                .onSuccess { snap = it; token = t; error = null }
                .onFailure { error = it.message?.take(140) ?: "学工数据读取失败" }
            loading = false
        }
    }
    Column(Modifier.fillMaxSize().background(scheme.background)) {
        PageHero("智慧学工", "原生只读看板 · 仅查询，不请假/不销假/不签到/不投票", onBack = onDismiss)
        if (token.isBlank()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                QmCard(Modifier.fillMaxWidth()) { Column {
                    Text("绑定本人学工会话", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text("粘贴从你本人已登录的江农智慧学工小程序取得的 Bearer token。它等同于临时登录凭据，请勿分享给他人；本页只在当前运行内存中保存，退出应用后清除。", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, lineHeight = 19.sp)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(input, { input = it.trim() }, Modifier.fillMaxWidth(), label = { Text("学工 token") }, minLines = 3, maxLines = 5, shape = RoundedCornerShape(14.dp))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            scope.launch {
                                runCatching {
                                    clipboard.getClipEntry()?.clipData?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
                                }.onSuccess { input = it }.onFailure { error = "读取剪贴板失败" }
                            }
                        }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text("从剪贴板粘贴", fontSize = 12.sp) }
                        Button(onClick = { load(input.trim()) }, enabled = input.isNotBlank() && !loading, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { if (loading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); else Text("读取学工数据", fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                    }
                    error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = scheme.error, fontSize = 12.sp, lineHeight = 18.sp) }
                } }
                Text("安全说明：只调用用户信息、消息数量、请假记录、消息列表、菜单等 GET 只读接口。不会调用 Leave/Add、Leave/Edit、LeaveCancel/Insert、UpdateRead、投票、评分、签到等写接口。", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, lineHeight = 18.sp)
            }
        } else {
            val s = snap
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            val shownName = when {
                                profile.nickname.isNotBlank() -> profile.nickname
                                profile.hideName -> "已连接学工"
                                else -> s?.profile?.name?.ifBlank { "已连接学工" } ?: "已连接学工"
                            }
                            Text(shownName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            val detail = listOf(
                                if (profile.hideStudentId) "" else s?.profile?.studentNo.orEmpty(),
                                if (profile.hideCollege) "" else s?.profile?.college.orEmpty(),
                                if (profile.hideClassName) "" else s?.profile?.className.orEmpty(),
                            ).filter { it.isNotBlank() }.joinToString(" · ")
                            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else IconButton(onClick = { load(token) }) { Icon(Icons.Rounded.Refresh, "刷新学工数据", tint = scheme.primary) }
                    }
                }
                s?.warnings?.forEach { item { Text("· $it", color = scheme.onSurfaceVariant, fontSize = 12.sp) } }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QmCard(Modifier.weight(1f), contentPadding = PaddingValues(13.dp)) { Column { Text("${s?.unread ?: 0}", fontSize = 25.sp, fontWeight = FontWeight.SemiBold, color = if ((s?.unread ?: 0) > 0) scheme.error else scheme.primary); Text("未读学工消息", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant) } }
                        QmCard(Modifier.weight(1f), contentPadding = PaddingValues(13.dp)) { Column { Text("${s?.leaves?.size ?: 0}", fontSize = 25.sp, fontWeight = FontWeight.SemiBold, color = scheme.primary); Text("请假记录", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant) } }
                        QmCard(Modifier.weight(1f), contentPadding = PaddingValues(13.dp)) { Column { Text("${s?.menus?.size ?: 0}", fontSize = 25.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface); Text("可用服务", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant) } }
                    }
                }
                item { Text("我的请假", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium) }
                val leaves = s?.leaves.orEmpty()
                if (leaves.isEmpty()) item { QmCard(Modifier.fillMaxWidth()) { Text(if (loading) "正在读取请假记录…" else "暂无请假记录，或接口返回字段与第一版解析规则不同。", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) } }
                items(leaves) { l -> QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) { Column { Row(verticalAlignment = Alignment.CenterVertically) { Text(l.range.ifBlank { "请假记录" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f)); if (l.status.isNotBlank()) { val pending = l.status.contains("中") || l.status.contains("待") || l.status.contains("审"); Pill(l.status, if (pending) scheme.errorContainer else scheme.surfaceVariant, if (pending) scheme.onErrorContainer else scheme.onSurfaceVariant) } }; if (l.createdAt.isNotBlank()) { Spacer(Modifier.height(5.dp)); Text("创建时间：${l.createdAt}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) } } } }
                item { Text("学工消息", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp)) }
                val msgs = s?.messages.orEmpty()
                if (msgs.isEmpty()) item { QmCard(Modifier.fillMaxWidth()) { Text(if (loading) "正在读取消息…" else "暂无可展示的消息，或消息接口字段需要进一步适配。", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) } }
                items(msgs.take(30)) { m -> QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) { Column { Row { Text(m.title.ifBlank { m.category.ifBlank { "学工消息" } }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f)); if (m.time.isNotBlank()) Text(m.time.take(16), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant) }; if (m.summary.isNotBlank()) { Spacer(Modifier.height(4.dp)); Text(m.summary, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 3, lineHeight = 18.sp) } } } }
                item { Button(onClick = { token = ""; snap = null; error = null; input = "" }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = scheme.surfaceVariant, contentColor = scheme.onSurfaceVariant)) { Text("清除本次内存会话") } }
                item { Text("数据来自 zhxgservice.jxau.edu.cn 的本人学工账号 GET 接口。token 不写入磁盘、备份或日志；需要更新时重新粘贴有效 token。状态以官方小程序为准。", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, lineHeight = 17.sp) }
            }
        }
    }
}
