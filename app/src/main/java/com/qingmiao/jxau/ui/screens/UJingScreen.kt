package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.ui.UJingUi
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.heroBrush
import java.util.Locale

private fun money(fen: Int) = String.format(Locale.CHINA, "¥%.2f", fen / 100.0)

@Composable
fun UJingScreen(
    state: UJingUi,
    onMobile: (String) -> Unit,
    onSendCode: () -> Unit,
    onLogin: (String) -> Unit,
    onRefresh: () -> Unit,
    onSelectType: (Int) -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        PageHero(
            title = "U净洗衣",
            subtitle = if (state.loggedIn) "${state.subjectName.ifBlank { "江西农业大学" }} · ${state.nickname}" else "江农南区 · 洗衣 / 烘干实时查询",
            onBack = onDismiss,
        )
        if (!state.loggedIn) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                QmCard(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.LocalLaundryService, null, tint = MaterialTheme.colorScheme.primary) } }
                            Spacer(Modifier.width(11.dp)); Column { Text("绑定 U净账号", style = MaterialTheme.typography.titleMedium); Text("使用手机号 + 短信验证码，仅在官方 U净接口登录", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(value = state.mobile, onValueChange = onMobile, label = { Text("手机号") }, singleLine = true, enabled = !state.awaitingCode && !state.busy, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        if (state.awaitingCode) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(value = code, onValueChange = { code = it.filter(Char::isDigit).take(8) }, label = { Text("短信验证码") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        }
                        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 9.dp)) }
                        Spacer(Modifier.height(13.dp))
                        if (!state.awaitingCode) Button(onClick = onSendCode, enabled = !state.busy, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) { if (state.busy) { CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp); Spacer(Modifier.width(7.dp)) }; Text("发送短信验证码", fontWeight = FontWeight.Bold) }
                        else Button(onClick = { onLogin(code) }, enabled = !state.busy && code.length >= 4, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) { if (state.busy) { CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp); Spacer(Modifier.width(7.dp)) }; Text("验证码登录", fontWeight = FontWeight.Bold) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                QmCard(Modifier.fillMaxWidth()) { Column { Text("安全说明", style = MaterialTheme.typography.titleSmall); Spacer(Modifier.height(5.dp)); Text("· 验证码与登录 token 只在本机使用，token 用 Android Keystore AES-256-GCM 独立加密。\n· U净会话不进入 JSON/zip 备份，退出登录即删除。\n· 本应用只提供余额、门店设备、程序价格与订单查询，不提供下单、启动或支付；洗衣与付款请使用官方 U净。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp) } }
            }
            return@Column
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
            Surface(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.background(heroBrush()).padding(20.dp)) {
                    Column {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text("U净账户余额", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .8f), fontSize = 12.sp); Text(money(state.balanceFen), color = MaterialTheme.colorScheme.onPrimary, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold) }
                            IconButton(onClick = onRefresh, enabled = !state.busy) { if (state.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Icon(Icons.Rounded.Refresh, "刷新 U净数据", tint = MaterialTheme.colorScheme.onPrimary) }
                        }
                        Text("${state.college} · 主体 ${state.subjectId} · 赠送余额 ${money(state.giftFen)}", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .7f), fontSize = 11.sp)
                        Spacer(Modifier.height(10.dp))
                        Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .13f)) { Text(state.runningText.ifBlank { "当前没有进行中的订单" }, color = MaterialTheme.colorScheme.onPrimary, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(11.dp)) }
                    }
                }
            }
            state.message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(14.dp))
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(state.storeName.ifBlank { "江农南区门店" }, style = MaterialTheme.typography.titleMedium); Text("实时设备空闲数量 · 点击设备类型切换程序", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }; Pill("官方实时", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) }
                    Spacer(Modifier.height(11.dp))
                    state.deviceTypes.forEach { t ->
                        val sel = state.selectedTypeId == t.id
                        Surface(onClick = { onSelectType(t.id) }, shape = RoundedCornerShape(14.dp), color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp)) {
                            Row(Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(t.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge, color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface); Text("共 ${t.total} 台 · ${t.idle} 台空闲", style = MaterialTheme.typography.bodySmall, color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant) }
                                Pill(if (t.idle > 0) "空闲 ${t.idle}" else "暂无空闲", if (t.idle > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, if (t.idle > 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (state.deviceTypes.isEmpty()) Text("该账号暂无可用门店或设备数据", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (state.programs.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("官方程序与价格", style = MaterialTheme.typography.titleMedium)
                Text("价格由 U净实时返回 · 下单与支付尚未启用，不会产生扣款", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 9.dp))
                state.programs.forEach { p ->
                    QmCard(Modifier.fillMaxWidth().padding(bottom = 9.dp), contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) { Text(p.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall); if (p.isDefault) { Spacer(Modifier.width(6.dp)); Pill("默认", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) } }
                                Text("${p.minutes} 分钟 · ${p.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp), lineHeight = 17.sp)
                                if (p.tags.isNotEmpty()) Text(p.tags.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 5.dp))
                            }
                            Spacer(Modifier.width(8.dp)); Text(money(p.priceFen), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                        }
                    }
                }
            }
            if (state.history.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("真实历史订单", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
                QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.history.take(5).forEach { o ->
                            Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("${o.deviceName} ${o.deviceNo} · ${o.storeName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold); Text(o.createdAt.replace("T", " ").removeSuffix("Z"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }; Pill(o.statusText, if (o.paid) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, if (o.paid) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
            Text("会话已使用设备独立 Keystore 密钥加密保存；账单、课程、成绩等本地备份不包含 U净 token。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 28.dp), lineHeight = 17.sp)
            OutlinedButton(onClick = onLogout, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) { Icon(Icons.Rounded.ExitToApp, null, Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("退出 U净并清除本机会话") }
        }
    }
}
