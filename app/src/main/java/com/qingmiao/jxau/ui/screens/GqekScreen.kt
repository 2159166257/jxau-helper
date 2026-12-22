package com.qingmiao.jxau.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.GqekApi
import com.qingmiao.jxau.data.GqekCaptcha
import com.qingmiao.jxau.data.GqekSnapshot
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.QmCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 赣青二课：原生验证码登录、学分概览与明细，只读查询。 */
@Composable
fun GqekScreen(onDismiss: () -> Unit) {
    val s = MaterialTheme.colorScheme; val api = remember { GqekApi() }; val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf("6020263072") }; var pwd by remember { mutableStateOf("") }; var cap by remember { mutableStateOf("") }
    var captcha by remember { mutableStateOf<GqekCaptcha?>(null) }; var snap by remember { mutableStateOf<GqekSnapshot?>(null) }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    fun newCaptcha() { scope.launch { runCatching { withContext(Dispatchers.IO) { api.captcha() } }.onSuccess { captcha = it; cap = "" }.onFailure { err = it.message?.take(100) ?: "验证码加载失败" } } }
    LaunchedEffect(Unit) { newCaptcha() }
    Column(Modifier.fillMaxSize().background(s.background)) {
        PageHero("赣青二课", "第二课堂学分与明细 · 只读查询", onBack = onDismiss)
        if (snap == null) Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            QmCard(Modifier.fillMaxWidth()) { Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("登录江西农业大学赣青二课", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                OutlinedTextField(user, { user = it.filter(Char::isDigit).take(20) }, Modifier.fillMaxWidth(), label = { Text("学号") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                OutlinedTextField(pwd, { pwd = it }, Modifier.fillMaxWidth(), label = { Text("赣青二课密码") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(cap, { cap = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f), label = { Text("图形计算结果") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                    captcha?.let { c -> val bm = remember(c.uuid) { BitmapFactory.decodeByteArray(c.image, 0, c.image.size)?.asImageBitmap() }; if (bm != null) Image(bm, "图形验证码，点击刷新", Modifier.size(112.dp, 42.dp).clickable { newCaptcha() }, contentScale = ContentScale.Fit) }
                }
                err?.let { Text(it, color = s.error, fontSize = 12.sp, lineHeight = 18.sp) }
                Button(onClick = { val c = captcha ?: return@Button; if (busy) return@Button; busy = true; err = null; scope.launch { runCatching { withContext(Dispatchers.IO) { val (token, uid) = api.login(user.trim(), pwd, cap, c.uuid); api.credits(token, uid) } }.onSuccess { snap = it }.onFailure { err = it.message?.take(120) ?: "登录失败"; newCaptcha() }; busy = false } }, enabled = !busy && pwd.isNotBlank() && cap.isNotBlank(), modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) { if (busy) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp) else Text("登录并读取学分", fontWeight = FontWeight.Medium) }
                Text("登录在学校官方赣青二课平台完成，验证码每次实时获取；密码和 token 只在本次页面内存中使用，不写入磁盘、备份或日志。", style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant, lineHeight = 17.sp)
            } }
        } else {
            val d = snap!!
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Row(verticalAlignment = Alignment.CenterVertically) { Text("${d.year.ifBlank { "当前学年" }} · 第二课堂", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f)); IconButton(onClick = { snap = null; err = null; newCaptcha() }) { Icon(Icons.Rounded.Refresh, "重新登录", tint = s.primary) } } }
                item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { QmCard(Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) { Column { Text(d.totalCredit, fontSize = 29.sp, fontWeight = FontWeight.SemiBold, color = s.primary); Text("已获学分", style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant) } }; QmCard(Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) { Column { Text(d.totalHour, fontSize = 29.sp, fontWeight = FontWeight.SemiBold, color = s.onSurface); Text("已获学时", style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant) } } } }
                item { Text("学分明细 · ${d.records.size} 条", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 5.dp)) }
                items(d.records) { r -> QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) { Column {
                    Row(verticalAlignment = Alignment.Top) { Text(r.name.ifBlank { "第二课堂记录" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), lineHeight = 20.sp); Spacer(Modifier.width(8.dp)); Text("+${r.credit.ifBlank { r.hour }} 学分", color = s.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.height(5.dp)); Row { Text(r.category.ifBlank { "第二课堂" }, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant, modifier = Modifier.weight(1f)); if (r.time.isNotBlank()) Text(r.time.take(10), style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant) }
                    if (r.detail.isNotBlank()) { Spacer(Modifier.height(4.dp)); Text(r.detail, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant, maxLines = 2, lineHeight = 17.sp) }
                } } }
                item { Button(onClick = { snap = null; err = null; pwd = ""; newCaptcha() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = s.surfaceVariant, contentColor = s.onSurfaceVariant)) { Text("退出赣青二课") } }
                item { Text("数据来自江西农业大学赣青二课官方平台；学分、活动与排名以学校认定为准。只读展示，不报名、不签到。", style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant, lineHeight = 17.sp) }
            }
        }
    }
}
