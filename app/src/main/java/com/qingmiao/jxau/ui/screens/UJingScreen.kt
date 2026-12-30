package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import com.qingmiao.jxau.data.UJingProtocol
import com.qingmiao.jxau.ui.UJingUi
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground
import com.qingmiao.jxau.ui.theme.QmMono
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
    onSelectStore: (String) -> Unit = {},
    onScanCode: (String) -> Unit = {},
    onClearScan: () -> Unit = {},
    onRequestCancel: (String) -> Unit = {},
    onConfirmCancel: (String) -> Unit = {},
) {
    var code by remember { mutableStateOf("") }
    var qrInput by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero(
            title = "U净洗衣",
            subtitle = if (state.loggedIn) "${state.subjectName.ifBlank { "江西农业大学" }} · ${state.nickname}" else "江农校区门店 · 扫码查机 / 空闲与价格",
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
                        else {
                            Button(onClick = { onLogin(code) }, enabled = !state.busy && code.length >= 4, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) { if (state.busy) { CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp); Spacer(Modifier.width(7.dp)) }; Text("验证码登录", fontWeight = FontWeight.Bold) }
                            OutlinedButton(onClick = { code = ""; onSendCode() }, enabled = !state.busy, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("没收到？重新发送验证码") }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                QmCard(Modifier.fillMaxWidth()) { Column { Text("安全说明", style = MaterialTheme.typography.titleSmall); Spacer(Modifier.height(5.dp)); Text("· 验证码与登录 token 只在本机使用，token 用 Android Keystore AES-256-GCM 独立加密。\n· U净会话不进入 JSON/zip 备份，退出登录即删除。\n· 验证码使用新版 HMAC 签名通道并自动降级旧通道。\n· 不提供自动扣款、下单或启动；取消仅限「已支付未启动」等可取消状态且需二次确认。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp) } }
            }
            return@Column
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
            Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth(), color = QmD.card(), border = BorderStroke(1.dp, QmD.border())) {
                Column(Modifier.padding(20.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("UJING · 账户余额", color = QmD.sub(), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono); Text(money(state.balanceFen), color = QmD.ink(), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, fontFamily = QmMono) }
                        HeroIconButton(Icons.Rounded.Refresh, "刷新 U净数据", onClick = onRefresh, enabled = !state.busy)
                    }
                    Text("${state.college} · 主体 ${state.subjectId} · 赠送余额 ${money(state.giftFen)}", color = QmD.sub(), fontSize = 11.sp)
                    Spacer(Modifier.height(10.dp))
                    Surface(shape = RoundedCornerShape(13.dp), color = QmD.borderSoft()) { Text(state.runningText.ifBlank { "当前没有进行中的订单" }, color = QmD.sub(), fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(11.dp), lineHeight = 18.sp) }
                    if (state.runningOrders.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        state.runningOrders.forEach { o ->
                            val key = o.orderKey.ifBlank { o.id.toString() }
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${o.deviceTypeNameLabel()} ${o.deviceNo} · ${o.statusLabel}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = QmD.ink())
                                    val rem = UJingProtocol.formatRemain(o.remainSeconds, o.workMinutes)
                                    Text(listOfNotNull(o.storeName.takeIf { it.isNotBlank() }, rem.takeIf { it.isNotBlank() }?.let { "预计剩余 $it" }, if (o.paused) "暂停中" else null).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = QmD.sub())
                                }
                                if (o.cancellable) {
                                    if (state.confirmingCancelId == key) {
                                        Row {
                                            OutlinedButton(onClick = { onRequestCancel(key) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("再想想", fontSize = 12.sp) }
                                            Spacer(Modifier.width(6.dp))
                                            Button(onClick = { onConfirmCancel(key) }, enabled = !state.busy, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("确认取消", fontSize = 12.sp) }
                                        }
                                    } else {
                                        OutlinedButton(onClick = { onRequestCancel(key) }, enabled = !state.busy, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) { Text("取消", fontSize = 12.sp) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            state.message?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp), lineHeight = 17.sp) }
            Spacer(Modifier.height(14.dp))

            // 扫码 / 机身链接状态速查
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.QrCodeScanner, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(7.dp))
                        Column(Modifier.weight(1f)) { Text("扫码查机 · 机身状态速查", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold); Text("粘贴机身二维码链接或编号，先看忙闲、故障原因和这台机器的价格", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = qrInput, onValueChange = { qrInput = it }, label = { Text("二维码链接（q.ujing.com.cn/...）或编号") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onScanCode(qrInput) }, enabled = !state.busy && qrInput.isNotBlank(), shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("查询这台机器", fontSize = 13.sp) }
                        if (state.scanResult != null) OutlinedButton(onClick = { onClearScan() }, shape = RoundedCornerShape(12.dp)) { Text("清除", fontSize = 13.sp) }
                    }
                    state.scanResult?.let { r ->
                        Spacer(Modifier.height(10.dp))
                        Surface(shape = RoundedCornerShape(13.dp), color = if (r.available) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(r.deviceTypeName.ifBlank { "洗衣设备" } + (if (r.deviceNo.isNotBlank()) " #${r.deviceNo}" else ""), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Pill(r.stateLabel, if (r.available) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, if (r.available) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (r.storeName.isNotBlank()) Text(r.storeName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                                if (!r.available && r.reason.isNotBlank()) Text("原因：${r.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 3.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(state.storeName.ifBlank { "选择洗衣门店" }, style = MaterialTheme.typography.titleMedium); Text("实时设备空闲数量 · 点击设备类型切换程序", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }; Pill("官方实时", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) }
                    if (state.stores.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("附近 / 校区洗衣门店（共 ${state.stores.size} 家）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            state.stores.take(30).forEach { st ->
                                val sel = st.id == state.storeId
                                Surface(onClick = { if (!sel) onSelectStore(st.id) }, enabled = !state.busy, shape = RoundedCornerShape(12.dp), color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                                    Column(Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                                        Text(st.name, fontSize = 12.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                        val meta = buildString {
                                            if (st.idleCount >= 0 && st.totalCount > 0) append("空闲 ${st.idleCount}/${st.totalCount}")
                                            if (st.distanceMeters > 0) {
                                                if (isNotEmpty()) append(" · ")
                                                append(if (st.distanceMeters >= 1000) "${"%.1f".format(st.distanceMeters / 1000.0)}km" else "${st.distanceMeters}m")
                                            }
                                        }
                                        if (meta.isNotBlank()) Text(meta, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(11.dp))
                    state.deviceTypes.forEach { t ->
                        val sel = state.selectedTypeId == t.id
                        Surface(onClick = { onSelectType(t.id) }, shape = RoundedCornerShape(14.dp), color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp)) {
                            Row(Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(t.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge, color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface); Text("共 ${t.total} 台 · ${t.idle} 台空闲" + (if (t.idle <= 0 && t.waitMinutes > 0) " · 预计等 ${t.waitMinutes} 分钟" else ""), style = MaterialTheme.typography.bodySmall, color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant) }
                                Pill(if (t.idle > 0) "空闲 ${t.idle}" else "暂无空闲", if (t.idle > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, if (t.idle > 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (state.deviceTypes.isEmpty()) Text(if (state.busy) "正在读取门店设备…" else "该门店暂无可用设备数据，可切换上方其他门店", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (state.programs.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("官方程序与价格", style = MaterialTheme.typography.titleMedium)
                Text("价格由 U净实时返回（含促销价） · 下单与支付请使用官方 U净 App", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 9.dp))
                state.programs.forEach { p ->
                    QmCard(Modifier.fillMaxWidth().padding(bottom = 9.dp), contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) { Text(p.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall); if (p.isDefault) { Spacer(Modifier.width(6.dp)); Pill("默认", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) } }
                                Text("${p.minutes} 分钟" + (if (p.description.isNotBlank()) " · ${p.description}" else ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp), lineHeight = 17.sp)
                                if (p.tags.isNotEmpty()) Text(p.tags.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 5.dp))
                            }
                            Spacer(Modifier.width(8.dp)); Text(money(p.priceFen), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                        }
                    }
                }
            }
            if (state.history.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("最近洗衣记录", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
                QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.history.take(8).forEach { o ->
                            Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("${o.deviceName} ${o.deviceNo} · ${o.storeName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold); Text(o.createdAt.replace("T", " ").removeSuffix("Z"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }; Pill(o.statusLabel, if (o.paid) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, if (o.paid) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
            Text("会话已使用设备独立 Keystore 密钥加密保存；账单、课程、成绩等本地备份不包含 U净 token。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 14.dp), lineHeight = 17.sp)
            OutlinedButton(onClick = onLogout, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) { Icon(Icons.AutoMirrored.Rounded.ExitToApp, null, Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("退出 U净并清除本机会话") }
        }
    }
}

private fun com.qingmiao.jxau.data.UJingOrder.deviceTypeNameLabel(): String = deviceName.ifBlank { "洗衣设备" }
