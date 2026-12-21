package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.computeElectricityTrend
import com.qingmiao.jxau.data.WanxiaoRoom
import com.qingmiao.jxau.data.EnergyRoom
import com.qingmiao.jxau.ui.PowerUi
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.heroBrush
import java.util.Locale

private fun yuan(v: Double) = String.format(Locale.CHINA, "¥%.2f", v)

@Composable
fun ParcelsScreen(state: PersistedState, onAdd: (String) -> Boolean, onToggle: (String) -> Unit, onDelete: (String) -> Unit, onDismiss: () -> Unit) {
    var raw by remember { mutableStateOf("") }
    val pending = state.parcels.filterNot { it.picked }
    val picked = state.parcels.filter { it.picked }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        PageHero("取件助手", "粘贴快递短信，本地解析取件码 · 待取 ${pending.size} 件", onBack = onDismiss)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Inventory2, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp)); Text("粘贴取件短信", style = MaterialTheme.typography.titleMedium) }
                    Spacer(Modifier.height(9.dp))
                    OutlinedTextField(value = raw, onValueChange = { raw = it.take(2000) }, label = { Text("短信内容") }, placeholder = { Text("例如：【菜鸟驿站】您的包裹已到…凭取件码 3-2-1024 到2号货架领取") }, minLines = 3, maxLines = 5, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { if (onAdd(raw)) raw = "" }, enabled = raw.isNotBlank(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(47.dp)) { Text("解析并添加待取件", fontWeight = FontWeight.Bold) }
                    Text("短信只在本机解析与保存，不上传、不读取其他短信；姓名、手机号不会写入结构化的取件字段。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 9.dp), lineHeight = 17.sp)
                }
            }
            Spacer(Modifier.height(15.dp))
            Text("待取件", style = MaterialTheme.typography.titleMedium)
            if (pending.isEmpty()) QmCard(Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("还没有待取件。把驿站短信粘贴到上方即可自动识别驿站、取件码和货架号。", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
            pending.forEach { p ->
                QmCard(Modifier.fillMaxWidth().padding(top = 8.dp), contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Text(p.pickupCode, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary); if (p.shelf.isNotBlank()) { Spacer(Modifier.width(7.dp)); Pill(p.shelf, MaterialTheme.colorScheme.goldSoft(), MaterialTheme.colorScheme.onSecondaryContainer) } }
                            Text(p.station.ifBlank { "驿站待确认" } + if (p.carrier.isNotBlank()) " · ${p.carrier}" else "", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 3.dp))
                            Text("添加于 ${DateUtils.formatTimestamp(p.createdAt)} · 请以驿站实际货架为准", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                        }
                        IconButton(onClick = { onToggle(p.id) }) { Icon(Icons.Rounded.CheckCircle, "标记已取件", tint = MaterialTheme.colorScheme.primary) }
                        IconButton(onClick = { onDelete(p.id) }) { Icon(Icons.Rounded.Delete, "删除取件信息", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
            if (picked.isNotEmpty()) {
                Spacer(Modifier.height(15.dp)); Text("已取件", style = MaterialTheme.typography.titleMedium)
                picked.forEach { p ->
                    QmCard(Modifier.fillMaxWidth().padding(top = 8.dp), contentPadding = PaddingValues(13.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(p.pickupCode, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(p.station.ifBlank { "驿站待确认" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }; TextButton(onClick = { onToggle(p.id) }) { Text("恢复待取") }; IconButton(onClick = { onDelete(p.id) }) { Icon(Icons.Rounded.Delete, "删除", tint = MaterialTheme.colorScheme.onSurfaceVariant) } }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("取件身份码由拼多多、菜鸟等官方 App 动态生成，本应用不保存、不转发身份码；到驿站请打开对应官方 App 出示。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
            Spacer(Modifier.height(26.dp))
        }
    }
}

@Composable
fun ElectricityScreen(
    state: PersistedState,
    power: PowerUi,
    onQuery: (String) -> Unit,
    onRefresh: () -> Unit,
    onSelectRoom: (WanxiaoRoom) -> Unit,
    onEnergyQuery: (String) -> Unit,
    onEnergyRefresh: () -> Unit,
    onEnergySelectRoom: (EnergyRoom) -> Unit,
    onAdd: (Double, String) -> Unit,
    onDelete: (String) -> Unit,
    onThreshold: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val threshold = state.lifeSettings.lowBalanceThreshold
    val autoReadings = state.electricityReadings.filter { it.unit == "kWh" }
    val manualReadings = state.electricityReadings.filter { it.unit != "kWh" }
    val trend = remember(autoReadings, manualReadings, threshold) { computeElectricityTrend(if (autoReadings.isNotEmpty()) autoReadings else manualReadings, threshold) }
    val meter = power.meter
    val usingKwh = autoReadings.isNotEmpty() || meter != null
    var account by rememberSaveable(state.lifeSettings.wanxiaoAccount) { mutableStateOf(state.lifeSettings.wanxiaoAccount.ifBlank { state.profile.studentId }) }
    var energyPhone by rememberSaveable(state.lifeSettings.energyPhone) { mutableStateOf(state.lifeSettings.energyPhone) }
    var balanceText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        PageHero("宿舍电费", "完美校园智能水电自动查询 · 趋势与低余额提醒", onBack = onDismiss)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
            Surface(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.background(heroBrush()).padding(20.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Bolt, null, tint = MaterialTheme.colorScheme.onPrimary); Spacer(Modifier.width(6.dp)); Text(if (usingKwh) "剩余电量" else "当前记录余额", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .8f), style = MaterialTheme.typography.bodySmall) }
                        Text(meter?.let { "${"%.2f".format(it.remainingKwh)} 度" } ?: trend.latest?.let { if (usingKwh) "${"%.2f".format(it.balance)} 度" else yuan(it.balance) } ?: "尚未查询", color = MaterialTheme.colorScheme.onPrimary, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 3.dp))
                        val remainValue = meter?.remainingKwh ?: trend.latest?.balance
                        if (remainValue != null && remainValue <= threshold) Text("低余额提醒：已达到 ${"%.2f".format(threshold)} ${if (usingKwh) "度" else "元"} 阈值，请及时通过完美校园官方渠道充值", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                        else if (remainValue != null) Text("高于提醒阈值 ${"%.2f".format(threshold)} ${if (usingKwh) "度" else "元"}", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .76f), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                        Spacer(Modifier.height(13.dp)); HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .18f)); Spacer(Modifier.height(11.dp))
                        Row(Modifier.fillMaxWidth()) {
                            val weekAvg = meter?.weekUse?.takeIf { it.isNotEmpty() }?.map { it.kwh }?.average()
                            val daily = meter?.todayUse?.takeIf { it > 0 } ?: weekAvg ?: trend.averageDaily
                            StatMini(if (usingKwh) "今日/日均用电" else "日均用电", daily?.let { "${"%.2f".format(it)} ${if (usingKwh) "度" else "元"}" } ?: "待积累", Modifier.weight(1f))
                            val est = if (daily != null && daily > 0 && remainValue != null) remainValue / daily else trend.estimatedDaysLeft
                            StatMini("预计可用", est?.let { "约 ${"%.1f".format(it)} 天" } ?: "待积累", Modifier.weight(1f))
                            StatMini("记录次数", "${state.electricityReadings.size} 次", Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("江农智慧能源 · 自动查询", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Text("绑定手机号查询空调 / 照明电费 · 只读，不提供充值", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp)) }
                        Pill("推荐", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = energyPhone, onValueChange = { energyPhone = it.filter(Char::isDigit).take(11) }, label = { Text("智慧能源平台绑定手机号") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Button(onClick = { onEnergyQuery(energyPhone) }, enabled = !power.energyBusy && energyPhone.length == 11, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(46.dp)) { if (power.energyBusy) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Spacer(Modifier.width(6.dp)) }; Text(if (power.energyBusy) "查询中…" else "绑定并查询", fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = onEnergyRefresh, enabled = !power.energyBusy, shape = RoundedCornerShape(14.dp)) { Text("刷新") }
                    }
                    power.energyMessage?.let { msg -> Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 9.dp)) { Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(10.dp), lineHeight = 18.sp) } }
                    if (power.energyRooms.size > 1 || (power.energyRooms.size == 1 && power.energy == null && power.energyMessage?.contains("多") == true)) {
                        Spacer(Modifier.height(9.dp)); Text("选择要查询的房间", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        power.energyRooms.forEach { room ->
                            val selected = (power.energy?.roomName ?: state.lifeSettings.energyRoomName) == room.fullName
                            Surface(onClick = { onEnergySelectRoom(room) }, enabled = !power.energyBusy, shape = RoundedCornerShape(13.dp), color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 7.dp)) { Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { Text(room.fullName.ifBlank { room.roomName }, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold); if (selected) Pill("当前", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary) } }
                        }
                    }
                    power.energy?.let { e ->
                        Spacer(Modifier.height(12.dp)); HorizontalDivider(); Spacer(Modifier.height(10.dp))
                        Text(e.roomName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.weight(1f)) { Column(Modifier.padding(10.dp)) { Text("剩余电量", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer); Text("${"%.2f".format(e.capacityKwh)} 度", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer) } }
                            Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.weight(1f)) { Column(Modifier.padding(10.dp)) { Text("账户余额", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(yuan(e.balanceYuan), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold) } }
                        }
                        Spacer(Modifier.height(8.dp)); Text("${e.monthLabel.ifBlank { "本月" }}用量：${"%.2f".format(e.monthKwh)} 度 · 电费 ${yuan(e.monthCost)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(3.dp)); Text("计费类型 ${e.costType} · 余额为房间总余额，计费类型影响用量统计；空调与照明具体余额以官方平台为准。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
                    }
                    Text("江农智慧能源平台为 HTTP 接口，仅查询本人绑定房间，不发送学校密码；自动读数按天保存在本机并参与低余额阈值计算。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 9.dp), lineHeight = 17.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("完美校园智能水电（备用线路）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Text("通过完美校园 SWAE 接口查询绑定房间；部分学校/账号未启用", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp)) }
                        Pill("江农 284", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = account, onValueChange = { account = it.filter(Char::isDigit).take(20) }, label = { Text("学号") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Button(onClick = { onQuery(account) }, enabled = !power.querying && account.isNotBlank(), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(46.dp)) { if (power.querying) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Spacer(Modifier.width(6.dp)) }; Text(if (power.querying) "查询中…" else "查询绑定房间与电量", fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = onRefresh, enabled = !power.querying, shape = RoundedCornerShape(14.dp)) { Text("刷新") }
                    }
                    power.message?.let { msg -> Surface(shape = RoundedCornerShape(12.dp), color = if (msg.contains("失败") || msg.contains("没有查到")) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 9.dp)) { Text(msg, style = MaterialTheme.typography.bodySmall, color = if (msg.contains("失败") || msg.contains("没有查到")) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(10.dp), lineHeight = 18.sp) } }
                    if (power.rooms.isNotEmpty()) {
                        Spacer(Modifier.height(11.dp)); Text("已绑定的水电房间", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        power.rooms.forEach { room ->
                            val selected = (meter?.roomVerify ?: state.lifeSettings.wanxiaoRoomVerify) == room.verify
                            Surface(onClick = { onSelectRoom(room) }, enabled = !power.querying, shape = RoundedCornerShape(13.dp), color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 7.dp)) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(room.name.ifBlank { "房间 ${room.verify}" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface); Text("房间标识 ${room.verify} · 当前 ${"%.2f".format(room.odd)} 度", style = MaterialTheme.typography.bodySmall, color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant) }; if (selected) Pill("已绑定", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary) }
                            }
                        }
                    }
                    if (meter != null) {
                        Spacer(Modifier.height(12.dp)); HorizontalDivider(); Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(meter.roomName.ifBlank { state.lifeSettings.wanxiaoRoomName }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold); Text("设备：${meter.deviceName.ifBlank { "智能电表" }} · MAC ${meter.deviceMac.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp)) }; Pill("剩余 ${"%.2f".format(meter.remainingKwh)} 度", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) }
                        Spacer(Modifier.height(8.dp)); Text("今日用电 ${"%.2f".format(meter.todayUse)} 度", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        if (meter.weekUse.isNotEmpty()) {
                            Spacer(Modifier.height(9.dp)); Text("最近每日用电（度）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            meter.weekUse.forEach { u ->
                                val max = meter.weekUse.maxOf { it.kwh }.coerceAtLeast(0.01)
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) { Text(u.day.takeLast(5), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(44.dp)); Box(Modifier.weight(1f).height(7.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(99.dp))) { Box(Modifier.fillMaxWidth((u.kwh / max).toFloat().coerceIn(0.02f, 1f)).height(7.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(99.dp))) }; Spacer(Modifier.width(7.dp)); Text("%.2f".format(u.kwh), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(40.dp)) }
                            }
                        }
                    }
                    Text("查询只读取数据，不会充值或修改电表。自动读数按天保存在本机，低于阈值时在 App 内高亮提醒；本应用未常驻后台，不发送系统通知。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp), lineHeight = 17.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Text("手动记录（备用）", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(9.dp))
                    OutlinedTextField(value = balanceText, onValueChange = { v -> balanceText = v.filter { it.isDigit() || it == '.' }.take(9) }, label = { Text("剩余电费（元）") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = note, onValueChange = { note = it.take(40) }, label = { Text("备注（选填）") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(9.dp))
                    Button(onClick = { val v = balanceText.toDoubleOrNull(); if (v != null) { onAdd(v, note); balanceText = ""; note = "" } }, enabled = balanceText.toDoubleOrNull() != null, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) { Text("记录余额", fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(Modifier.height(13.dp))
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Text("低余额提醒阈值", style = MaterialTheme.typography.titleSmall)
                    Text("在应用内高亮提醒；不读取完美校园，也不会自动充值", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(5.0, 10.0, 20.0, 50.0).forEach { v -> FilterChip(selected = threshold == v, onClick = { onThreshold(v) }, label = { Text(if (usingKwh) "${v.toInt()} 度" else "¥${v.toInt()}") }) } }
                }
            }
            Spacer(Modifier.height(15.dp))
            Text("余额记录", style = MaterialTheme.typography.titleMedium)
            if (state.electricityReadings.isEmpty()) QmCard(Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("还没有读数。请在完美校园官方页面查询宿舍电费后，手动把余额记到这里；两次不同日期的记录即可计算日均用量与预计可用天数。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp) }
            state.electricityReadings.sortedByDescending { it.recordedAt }.forEach { r ->
                QmCard(Modifier.fillMaxWidth().padding(top = 8.dp), contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(if (r.unit == "kWh") "${"%.2f".format(r.balance)} 度" else yuan(r.balance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (r.balance <= threshold) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary); Text((if (r.source == "wanxiao") "完美校园自动 · " else "") + DateUtils.formatTimestampFull(r.recordedAt) + if (r.note.isNotBlank()) " · ${r.note}" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (r.balance <= threshold) Pill("低余额", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                        IconButton(onClick = { onDelete(r.id) }) { Icon(Icons.Rounded.Delete, "删除读数", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
            Text("当前版本为手动读数记录：自动查询完美校园接口仍在后续接入范围，这里不会声称已连接学校电费系统。趋势按相邻两次读数估算，仅供参考，以完美校园实际余额为准。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 28.dp), lineHeight = 17.sp)
        }
    }
}

@Composable private fun StatMini(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) { Text(value, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp); Text(label, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .68f), fontSize = 10.5.sp, modifier = Modifier.padding(top = 2.dp)) }
}

private fun ColorScheme.goldSoft() = secondaryContainer
