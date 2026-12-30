package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.computeElectricityTrend
import com.qingmiao.jxau.data.computePowerInsight
import com.qingmiao.jxau.data.computeAllPowerInsights
import com.qingmiao.jxau.data.summarizePowerBills
import com.qingmiao.jxau.data.PowerInsight
import com.qingmiao.jxau.data.PowerPoint
import com.qingmiao.jxau.data.PowerReconcile
import com.qingmiao.jxau.data.alertBody
import com.qingmiao.jxau.data.ExpressQueryHelper
import com.qingmiao.jxau.data.JXAU_PARCEL_PRESETS
import com.qingmiao.jxau.data.ParcelParser
import com.qingmiao.jxau.ui.components.BarcodeImage
import com.google.zxing.BarcodeFormat
import com.qingmiao.jxau.data.WanxiaoRoom
import com.qingmiao.jxau.data.EnergyRoom
import com.qingmiao.jxau.data.LightingNode
import com.qingmiao.jxau.data.computeIsolatedElectricityTrend
import com.qingmiao.jxau.ui.PowerUi
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground
import com.qingmiao.jxau.ui.theme.QmMono
import java.util.Locale

private fun yuan(v: Double) = String.format(Locale.CHINA, "¥%.2f", v)

@Composable
fun ParcelsScreen(
    state: PersistedState,
    onAdd: (String) -> Boolean,
    onToggle: (String) -> Unit,
    onDelete: (String) -> Unit,
    onArchiveOld: (Int) -> Int = { 0 },
    onDismiss: () -> Unit,
) {
    var raw by remember { mutableStateOf("") }
    var stationFilter by remember { mutableStateOf("") }
    var codeForBarcode by remember { mutableStateOf<String?>(null) }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val pending = state.parcels.filterNot { it.picked }
        .filter { stationFilter.isBlank() || it.station.contains(stationFilter, ignoreCase = true) }
    val picked = state.parcels.filter { it.picked }
    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero("取件助手", "支持一次粘贴多条短信批量识别 · 驿站导航与取件码条码 · 待取 ${state.parcels.count { !it.picked }} 件", onBack = onDismiss)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Inventory2, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp)); Text("粘贴取件短信", style = MaterialTheme.typography.titleMedium) }
                    Spacer(Modifier.height(9.dp))
                    OutlinedTextField(value = raw, onValueChange = { raw = it.take(6000) }, label = { Text("短信内容（支持一次粘贴多条）") }, placeholder = { Text("例如：【菜鸟驿站】您的包裹已到南区驿站，凭取件码 3-2-1024 领取") }, minLines = 3, maxLines = 7, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { if (onAdd(raw)) raw = "" }, enabled = raw.isNotBlank(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(47.dp)) { Text("批量解析并添加待取件", fontWeight = FontWeight.Bold) }
            val rh = state.settings.parcelReminderHours
            Text("短信只在本机解析与保存，不上传、不读取其他短信；同时提取运单号方便查物流。" + if (rh > 0) "超过 ${rh} 小时未取将推送提醒（可在「我的 → 提醒管理」调整）。" else "超时未取提醒当前已关闭。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 9.dp), lineHeight = 17.sp)
            TextButton(onClick = { onArchiveOld(3) }, contentPadding = PaddingValues(top = 6.dp, bottom = 0.dp, start = 0.dp, end = 0.dp)) {
                Text("归档超过 3 天的待取件码", fontSize = 12.sp)
            }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("常用驿站直达导航", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().padding(top = 7.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterChip(selected = stationFilter.isBlank(), onClick = { stationFilter = "" }, label = { Text("全部 (${state.parcels.count { !it.picked }})", fontSize = 11.sp) })
                JXAU_PARCEL_PRESETS.forEach { preset ->
                    val shortLabel = preset.name.take(5)
                    FilterChip(selected = stationFilter == shortLabel, onClick = { stationFilter = if (stationFilter == shortLabel) "" else shortLabel }, label = { Text(shortLabel, fontSize = 11.sp) })
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                JXAU_PARCEL_PRESETS.forEach { preset ->
                    AssistChip(onClick = { runCatching { uriHandler.openUri(ExpressQueryHelper.mapSearchUrl(preset.name)) } }, label = { Text("导航 · ${preset.name}", fontSize = 11.sp) })
                }
            }
            Spacer(Modifier.height(15.dp))
            Text("待取件", style = MaterialTheme.typography.titleMedium)
            if (pending.isEmpty()) QmCard(Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("还没有待取件。把驿站短信粘贴到上方即可自动识别驿站、取件码和货架号。", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
            pending.forEach { p ->
                val trackNo = p.trackingNo.ifBlank { ParcelParser.findTrackingNo(p.rawText) }
                QmCard(Modifier.fillMaxWidth().padding(top = 8.dp), contentPadding = PaddingValues(14.dp), onClick = { codeForBarcode = if (codeForBarcode == p.id) null else p.id }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Text(p.pickupCode, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary, fontFamily = QmMono); if (p.shelf.isNotBlank()) { Spacer(Modifier.width(7.dp)); Pill(p.shelf, MaterialTheme.colorScheme.goldSoft(), MaterialTheme.colorScheme.onSecondaryContainer) } }
                            Text(p.station.ifBlank { "驿站待确认" } + if (p.carrier.isNotBlank()) " · ${p.carrier}" else "", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 3.dp))
                            Text("添加于 ${DateUtils.formatTimestamp(p.createdAt)} · 点卡片展开取件码条码", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                            if (trackNo.isNotBlank()) Text("运单号：$trackNo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = QmMono, modifier = Modifier.padding(top = 2.dp))
                        }
                        IconButton(onClick = { clipboard.nativeClipboard.setPrimaryClip(android.content.ClipData.newPlainText("取件码", p.pickupCode)) }) { Icon(Icons.Rounded.ContentCopy, "复制取件码", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        IconButton(onClick = { onToggle(p.id) }) { Icon(Icons.Rounded.CheckCircle, "标记已取件", tint = MaterialTheme.colorScheme.primary) }
                        IconButton(onClick = { onDelete(p.id) }) { Icon(Icons.Rounded.Delete, "删除取件信息", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    if (codeForBarcode == p.id) {
                        Spacer(Modifier.height(10.dp))
                        Surface(shape = RoundedCornerShape(12.dp), color = androidx.compose.ui.graphics.Color.White, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                BarcodeImage(content = p.pickupCode.filter { it.isLetterOrDigit() }, format = BarcodeFormat.CODE_128, height = 90.dp, modifier = Modifier.fillMaxWidth())
                                Text("取件码数字条码 · ${p.pickupCode}（部分驿站扫码枪支持识别，或报取件码取件）", fontSize = 10.sp, color = androidx.compose.ui.graphics.Color.DarkGray, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (p.station.isNotBlank()) TextButton(onClick = { runCatching { uriHandler.openUri(ExpressQueryHelper.mapSearchUrl(p.station)) } }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) { Text("地图导航", fontSize = 12.sp) }
                        if (trackNo.isNotBlank()) {
                            TextButton(onClick = { runCatching { uriHandler.openUri(ExpressQueryHelper.kuaidi100Url(p.carrier.ifBlank { ExpressQueryHelper.guessCarrier(trackNo) }, trackNo)) } }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) { Text("查物流", fontSize = 12.sp) }
                            TextButton(onClick = { clipboard.nativeClipboard.setPrimaryClip(android.content.ClipData.newPlainText("运单号", trackNo)) }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) { Text("复制运单", fontSize = 12.sp) }
                        }
                    }
                }
            }
            if (picked.isNotEmpty()) {
                Spacer(Modifier.height(15.dp)); Text("已取件 / 已归档（${picked.size}）", style = MaterialTheme.typography.titleMedium)
                val allCodes = picked.joinToString("\n") { it.pickupCode }
                TextButton(onClick = { clipboard.nativeClipboard.setPrimaryClip(android.content.ClipData.newPlainText("取件码", allCodes)) }, contentPadding = PaddingValues(vertical = 2.dp, horizontal = 0.dp)) {
                    Text("批量复制全部已取/归档取件码", fontSize = 12.sp)
                }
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
    onEnergyDirect: (String) -> Unit = {},
    onEnergyCostType: (Int) -> Unit = {},
    onLightingLoadAreas: (Boolean) -> Unit = {},
    onLightingSelectArea: (LightingNode, Boolean) -> Unit = { _, _ -> },
    onLightingSelectBuilding: (LightingNode, Boolean) -> Unit = { _, _ -> },
    onLightingSelectLevel: (LightingNode, Boolean) -> Unit = { _, _ -> },
    onLightingSelectRoom: (LightingNode) -> Unit = {},
    onLightingRefresh: () -> Unit = {},
    onLightingParseLink: (String) -> Unit = {},
    onAirconLoadAreas: (Boolean) -> Unit = {},
    onAirconSelectArea: (LightingNode, Boolean) -> Unit = { _, _ -> },
    onAirconSelectBuilding: (LightingNode, Boolean) -> Unit = { _, _ -> },
    onAirconSelectLevel: (LightingNode, Boolean) -> Unit = { _, _ -> },
    onAirconSelectRoom: (LightingNode) -> Unit = {},
    onAirconRefresh: () -> Unit = {},
    onAirconParseLink: (String) -> Unit = {},
    onCloudRefreshAll: () -> Unit = {},
    initialFocus: String = "",
) {
    val threshold = state.lifeSettings.lowBalanceThreshold
    val autoReadings = state.electricityReadings.filter { it.unit == "kWh" }
    val manualReadings = state.electricityReadings.filter { it.unit != "kWh" }
    val trend = remember(autoReadings, manualReadings, threshold) { computeIsolatedElectricityTrend(if (autoReadings.isNotEmpty()) autoReadings else manualReadings, threshold) }
    val insight = remember(state.electricitySnapshots, state.electricityReadings, threshold) { computePowerInsight(state) }
    val allInsights = remember(state.electricitySnapshots, threshold) { computeAllPowerInsights(state) }
    val billSummary = remember(state.electricitySnapshots, state.electricityReadings, threshold) { summarizePowerBills(state) }
    val bills = remember(state.electricitySnapshots, state.electricityReadings, insight) {
        PowerReconcile.monthlyBills(state, insight, months = 6)
    }
    val recharges = remember(state.electricitySnapshots, state.electricityReadings, insight) {
        PowerReconcile.rechargeEvents(state, insight)
    }
    val dayDetails = remember(state.electricitySnapshots, state.electricityReadings, insight) {
        PowerReconcile.dayDetails(state, insight)
    }
    var selectedDay by remember { mutableStateOf<String?>(null) }
    var showBills by remember { mutableStateOf(false) }
    val meter = power.meter
    val usingKwh = insight.unit == "kWh" || autoReadings.isNotEmpty() || meter != null
    var account by rememberSaveable(state.lifeSettings.wanxiaoAccount) { mutableStateOf(state.lifeSettings.wanxiaoAccount.ifBlank { state.profile.studentId }) }
    var energyPhone by rememberSaveable(state.lifeSettings.energyPhone) { mutableStateOf(state.lifeSettings.energyPhone) }
    var balanceText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var section by remember { mutableStateOf(when (initialFocus) { "aircon", "energy" -> "aircon"; "lighting" -> "lighting"; else -> "all" }) }
    LaunchedEffect(initialFocus) { section = when (initialFocus) { "aircon", "energy" -> "aircon"; "lighting" -> "lighting"; else -> "all" } }
    var showLegacy by rememberSaveable { mutableStateOf(false) }
    var energyLinkText by rememberSaveable { mutableStateOf("") }
    var showEnergyLink by rememberSaveable { mutableStateOf(false) }
    var lightingLinkText by rememberSaveable { mutableStateOf("") }
    var showLightingLink by rememberSaveable { mutableStateOf(false) }
    var airconLinkText by rememberSaveable { mutableStateOf("") }
    var showAirconLink by rememberSaveable { mutableStateOf(false) }
    var showEnergyExtra by rememberSaveable(section) { mutableStateOf(section == "aircon" || state.lifeSettings.energyPhone.isNotBlank() || power.energy != null) }
    LaunchedEffect(Unit) { onLightingLoadAreas(false); onAirconLoadAreas(false) }

    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero("宿舍电费", "空调电费（云缴费/智慧能源）· 照明电费（云缴费免登录）", onBack = onDismiss)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                FilterChip(selected = section == "all", onClick = { section = "all" }, label = { Text("全部") })
                FilterChip(selected = section == "aircon", onClick = { section = "aircon" }, label = { Text("空调电费") })
                FilterChip(selected = section == "lighting", onClick = { section = "lighting" }, label = { Text("照明电费") })
            }

            if (section == "all") {
                QmCard(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("宿舍双电表速览", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("照明（6990）与空调（6946）是两块独立电表，分开统计更准", style = MaterialTheme.typography.bodySmall, color = QmD.sub(), modifier = Modifier.padding(top = 2.dp))
                            }
                            Pill("双表联动", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.weight(1f)) {
                                Column(Modifier.padding(11.dp)) {
                                    Text("照明电费", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                                    Text(power.lightingKwh?.let { "${"%.2f".format(it)} 度" } ?: "未查询", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = if ((power.lightingKwh ?: 99.0) <= threshold) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, fontFamily = QmMono, modifier = Modifier.padding(top = 3.dp))
                                    Text(power.lightingBinding.roomName.ifBlank { "点我点选照明房间" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { section = "lighting" }.padding(top = 4.dp))
                                }
                            }
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.weight(1f)) {
                                Column(Modifier.padding(11.dp)) {
                                    Text("空调电费（云缴费）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                                    Text(power.airconKwh?.let { "${"%.2f".format(it)} 度" } ?: "未查询", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = if ((power.airconKwh ?: 99.0) <= threshold) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, fontFamily = QmMono, modifier = Modifier.padding(top = 3.dp))
                                    Text(power.airconBinding.roomName.ifBlank { "点我点选空调房间" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { section = "aircon" }.padding(top = 4.dp))
                                }
                            }
                        }
                        Button(
                            onClick = onCloudRefreshAll,
                            enabled = !power.cloudRefreshing && !power.lightingBusy && !power.airconBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        ) {
                            if (power.cloudRefreshing) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Spacer(Modifier.width(6.dp)) }
                            Text(if (power.cloudRefreshing) "正在依次刷新双电表…" else "一键刷新已绑定双电表", fontWeight = FontWeight.Bold)
                        }
                        if (power.cloudRefreshing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (allInsights.isNotEmpty()) {
                    QmCard(Modifier.fillMaxWidth()) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("双电表合并月账单", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("照明 + 空调分路独立估算，再合并本月/月底预计用量与耗尽日期", style = MaterialTheme.typography.bodySmall, color = QmD.sub(), modifier = Modifier.padding(top = 2.dp))
                                }
                                Pill("本地估算", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            allInsights.forEach { item ->
                                val label = when (item.source) {
                                    "cloud_aircon" -> "空调用电"
                                    "lighting" -> "照明用电"
                                    "energy" -> "智慧能源"
                                    else -> item.source
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = QmD.border())
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("$label" + if (item.roomName.isNotBlank()) " · ${item.roomName}" else "", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                                        Text(
                                            buildString {
                                                append("剩余 ${"%.2f".format(item.latestBalance)} ${item.unit}")
                                                item.dailyAverage?.let { append(" · 日均 ${"%.2f".format(it)} 度") }
                                                item.daysLeft?.let { append(" · 预计可用 ") ; append("%.1f".format(it)); append(" 天") }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = QmD.sub(),
                                            modifier = Modifier.padding(top = 2.dp),
                                        )
                                        Text(
                                            buildString {
                                                if (item.depletionDateLabel != null) append("约 ${item.depletionDateLabel} 耗尽")
                                                item.monthKwh?.let { if (isNotEmpty()) append(" · "); append("本月已用 ${"%.1f".format(it)} 度") }
                                                item.forecastMonthKwh?.let { if (isNotEmpty()) append(" · "); append("月底预计 ${"%.1f".format(it)} 度") }
                                                item.forecastMonthCost?.let { append("（约 ${yuan(it)}）") }
                                            }.ifBlank { "样本积累中，暂无趋势" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = QmD.sub(),
                                            modifier = Modifier.padding(top = 2.dp),
                                        )
                                    }
                                    if (item.lowBalance) Pill("偏低", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(billSummary.summaryLine, style = MaterialTheme.typography.bodySmall, color = QmD.ink(), lineHeight = 18.sp)
                            Text("按本机查询快照估算，仅供参考，以学校结算为准", style = MaterialTheme.typography.labelSmall, color = QmD.sub(), modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }

            if (section == "aircon" || section == "all") {
                CloudPickerCard(
                    title = "空调电费（云缴费 6946）",
                    subtitle = "免登录 · 免手机号 · 免密码，按校区楼栋楼层房间点选即查空调电表",
                    badge = "免登录",
                    binding = power.airconBinding,
                    areas = power.airconAreas,
                    buildings = power.airconBuildings,
                    levels = power.airconLevels,
                    rooms = power.airconRooms,
                    area = power.airconArea,
                    build = power.airconBuild,
                    level = power.airconLevel,
                    busy = power.airconBusy || power.cloudRefreshing,
                    kwh = power.airconKwh,
                    updatedAt = power.airconUpdatedAt,
                    message = power.airconMessage,
                    showLink = showAirconLink,
                    linkText = airconLinkText,
                    onToggleLink = { showAirconLink = !showAirconLink },
                    onLinkText = { airconLinkText = it },
                    onRefresh = onAirconRefresh,
                    onLoadAreas = onAirconLoadAreas,
                    onSelectArea = onAirconSelectArea,
                    onSelectBuilding = onAirconSelectBuilding,
                    onSelectLevel = onAirconSelectLevel,
                    onSelectRoom = onAirconSelectRoom,
                    onParseLink = onAirconParseLink,
                    refreshLabel = "刷新空调读数",
                    boundDefaultLabel = "已绑定空调电表",
                    emptyPickHint = "按下面 ① → ② → ③ → ④ 依次点选，点选房间后自动绑定并查询空调剩余电量：",
                    linkOpenLabel = "收起「粘贴链接 / roomverify 直查」",
                    linkClosedLabel = "或粘贴完美校园空调缴费链接一键绑定",
                    footer = "空调走完美校园云缴费公开网关「学生空调用电缴费」（江农 schoolCode=284、payProId=6946、roomverify 形如 8-rx81--2-201K），与照明（6990）是两块独立电表。读数带独立来源标记写入统计，不会与照明混算差值。",
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    onClick = { showEnergyExtra = !showEnergyExtra },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("智慧能源备用通道（手机号 / 公众号链接 / 近 6 月用量）", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            if (power.energy != null) Text("已绑定 ${power.energy?.roomName.orEmpty()}：剩 ${"%.2f".format(power.energy?.capacityKwh ?: 0.0)} 度", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(if (showEnergyExtra) "收起" else "展开", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
                if (showEnergyExtra) {
                QmCard(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("空调电费（江农智慧能源）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("宿舍空调计费平台 · 按绑定手机号查询，也支持公众号链接直查", style = MaterialTheme.typography.bodySmall, color = QmD.sub(), modifier = Modifier.padding(top = 2.dp))
                            }
                            Pill("空调", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = energyPhone,
                            onValueChange = { energyPhone = it.take(80) },
                            label = { Text("绑定手机号（或粘贴公众号链接）") },
                            placeholder = { Text("11 位手机号（非学号）") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(9.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Button(onClick = { onEnergyQuery(energyPhone) }, enabled = !power.energyBusy && energyPhone.isNotBlank(), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(46.dp)) {
                                if (power.energyBusy) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Spacer(Modifier.width(6.dp)) }
                                Text(if (power.energyBusy) "查询中…" else "查询空调电费", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = onEnergyRefresh, enabled = !power.energyBusy, shape = RoundedCornerShape(14.dp)) { Text("刷新") }
                        }
                        TextButton(onClick = { showEnergyLink = !showEnergyLink }, modifier = Modifier.padding(top = 2.dp)) {
                            Text(if (showEnergyLink) "收起「链接直查（免手机号）」" else "不知道绑定手机号？点这里用公众号链接直查", fontSize = 12.sp)
                        }
                        if (showEnergyLink) {
                            Spacer(Modifier.height(4.dp))
                            OutlinedTextField(value = energyLinkText, onValueChange = { energyLinkText = it.take(500) }, label = { Text("粘贴含 roomId 和 userId 的链接或文本") }, minLines = 2, maxLines = 4, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { onEnergyDirect(energyLinkText) }, enabled = energyLinkText.isNotBlank() && !power.energyBusy, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) { Text("识别链接并查询空调", fontWeight = FontWeight.SemiBold) }
                        }
                        power.energyMessage?.let { msg ->
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(10.dp), lineHeight = 18.sp)
                            }
                        }
                        if (power.energyRooms.size > 1 || (power.energyRooms.size == 1 && power.energy == null)) {
                            Spacer(Modifier.height(9.dp)); Text("选择要查询的空调房间", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            power.energyRooms.forEach { room ->
                                val selected = power.energy?.roomName == room.fullName
                                Surface(onClick = { onEnergySelectRoom(room) }, enabled = !power.energyBusy, shape = RoundedCornerShape(13.dp), color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 7.dp)) {
                                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(room.fullName.ifBlank { room.roomName }, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        if (selected) Pill("当前", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                                    }
                                }
                            }
                        }
                        power.energy?.let { e ->
                            Spacer(Modifier.height(12.dp)); HorizontalDivider(); Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(e.roomName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Pill("计费类型 ${e.costType}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.weight(1f)) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text("剩余电量", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Text("${"%.2f".format(e.capacityKwh)} 度", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                }
                                Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.weight(1f)) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text("账户余额", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(yuan(e.balanceYuan), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("${e.monthLabel.ifBlank { "本月" }}空调用量：${"%.2f".format(e.monthKwh)} 度 · 电费 ${yuan(e.monthCost)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(10.dp))
                            Text("切换计费类型核对月用量（不同楼栋编码可能不同）：", style = MaterialTheme.typography.labelSmall, color = QmD.sub())
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                                (0..3).forEach { ct ->
                                    FilterChip(selected = power.energyCostType == ct, onClick = { onEnergyCostType(ct) }, label = { Text("计费 $ct", fontSize = 11.sp) })
                                }
                            }
                            if (e.sixMonth.size > 1) {
                                Spacer(Modifier.height(12.dp))
                                Text("近 ${e.sixMonth.size} 个月用量趋势（度）", style = MaterialTheme.typography.labelMedium, color = QmD.sub(), fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(6.dp))
                                val maxM = e.sixMonth.maxOfOrNull { it.second }?.coerceAtLeast(0.1) ?: 1.0
                                Row(Modifier.fillMaxWidth().height(112.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                                    e.sixMonth.forEach { (label, v) ->
                                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("${"%.0f".format(v)}", style = MaterialTheme.typography.labelSmall, color = QmD.sub(), fontSize = 9.sp)
                                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                                                Box(Modifier.fillMaxWidth(0.72f).height((86 * (v / maxM)).coerceAtLeast(2.0).dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)))
                                            }
                                            Text(label.takeLast(5), style = MaterialTheme.typography.labelSmall, color = QmD.sub(), fontSize = 9.sp, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                        Text("说明：空调电费平台按绑定手机号识别用户，不直接支持学号登录。忘记绑定手机号时可在「江农智慧能源」公众号复制房间链接粘贴到上方；绑定成功后本机记住房间与 userId，以后点「刷新」直接更新。只读查询，不执行充值。", style = MaterialTheme.typography.labelSmall, color = QmD.sub(), modifier = Modifier.padding(top = 10.dp), lineHeight = 17.sp)
                    }
                }
                }
                Spacer(Modifier.height(14.dp))
            }

            if (section == "lighting" || section == "all") {
                CloudPickerCard(
                    title = "照明电费（云缴费 6990）",
                    subtitle = "免登录 · 免手机号 · 免密码，按校区楼栋楼层房间点选即查照明电表",
                    badge = "免登录",
                    binding = power.lightingBinding,
                    areas = power.lightingAreas,
                    buildings = power.lightingBuildings,
                    levels = power.lightingLevels,
                    rooms = power.lightingRooms,
                    area = power.lightingArea,
                    build = power.lightingBuild,
                    level = power.lightingLevel,
                    busy = power.lightingBusy || power.cloudRefreshing,
                    kwh = power.lightingKwh,
                    updatedAt = power.lightingUpdatedAt,
                    message = power.lightingMessage,
                    showLink = showLightingLink,
                    linkText = lightingLinkText,
                    onToggleLink = { showLightingLink = !showLightingLink },
                    onLinkText = { lightingLinkText = it },
                    onRefresh = onLightingRefresh,
                    onLoadAreas = onLightingLoadAreas,
                    onSelectArea = onLightingSelectArea,
                    onSelectBuilding = onLightingSelectBuilding,
                    onSelectLevel = onLightingSelectLevel,
                    onSelectRoom = onLightingSelectRoom,
                    onParseLink = onLightingParseLink,
                    refreshLabel = "刷新照明读数",
                    boundDefaultLabel = "已绑定照明房间",
                    emptyPickHint = "按下面 ① → ② → ③ → ④ 依次点选，点选房间后自动绑定并查询剩余电量：",
                    linkOpenLabel = "收起「粘贴链接 / roomverify 直查」",
                    linkClosedLabel = "或粘贴完美校园照明缴费链接一键绑定",
                    footer = "照明走完美校园云缴费公开网关（默认江农 284 学生照明项目 6990），与空调平台是两套独立电表。已加载的楼栋/楼层列表缓存在本机，减少请求频率，避免触发平台防刷。读数自动进入趋势统计与低余额后台提醒。",
                )
                Spacer(Modifier.height(14.dp))
            }

            if (section == "all") {
            Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth(), color = QmD.card(), border = BorderStroke(1.dp, QmD.border())) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Bolt, null, tint = QmD.accent(), modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("POWER · ${if (usingKwh) "剩余电量" else "当前记录余额"}", color = QmD.sub(), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono) }
                    Text(meter?.let { "${"%.2f".format(it.remainingKwh)} 度" } ?: insight.latestBalance?.let { if (usingKwh) "${"%.2f".format(it)} 度" else yuan(it) } ?: "尚未查询", color = QmD.ink(), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, fontFamily = QmMono, modifier = Modifier.padding(top = 3.dp))
                    val remainValue = meter?.remainingKwh ?: insight.latestBalance
                    val unitLabel = if (usingKwh) "度" else "元"
                    if (insight.lowBalance) Text(
                        "电量提醒：${insight.alertBody().ifBlank { "当前余额偏低，请及时通过完美校园官方渠道充值" }}",
                        color = QmD.danger(), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp), lineHeight = 18.sp,
                    )
                    else if (remainValue != null) Text("电量充足 · 动态阈值 = 日均用量 × 3 天（当前 ${"%.2f".format(threshold)} $unitLabel 兜底）", color = QmD.sub(), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                    Spacer(Modifier.height(13.dp)); HorizontalDivider(color = QmD.borderSoft()); Spacer(Modifier.height(11.dp))
                    Row(Modifier.fillMaxWidth()) {
                        val weekAvg = meter?.weekUse?.takeIf { it.isNotEmpty() }?.map { it.kwh }?.average()
                        val daily = insight.dailyAverage ?: weekAvg ?: trend.averageDaily
                        StatMini("日均用电", daily?.let { "${"%.2f".format(it)} $unitLabel" } ?: "待积累", Modifier.weight(1f))
                        val est = insight.daysLeft ?: if (daily != null && daily > 0 && remainValue != null) remainValue / daily else trend.estimatedDaysLeft
                        StatMini("预计可用", est?.let { "约 ${"%.1f".format(it)} 天" } ?: "待积累", Modifier.weight(1f))
                        StatMini("本周用电", insight.weekKwh?.let { "${"%.2f".format(it)} 度" } ?: "${state.electricitySnapshots.size} 次记录", Modifier.weight(1f))
                    }
                    if (insight.updatedAt > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "上次成功更新 ${DateUtils.formatTimestampFull(insight.updatedAt)}" + when (insight.source) { "energy" -> " · 智慧能源"; "aircon", "cloud_aircon" -> " · 空调电费"; "lighting" -> " · 照明电费"; else -> " · 完美校园" },
                            style = MaterialTheme.typography.labelSmall, color = QmD.sub(),
                        )
                    }
                }
            }
            if (insight.series.isNotEmpty()) {
                var trendDays by rememberSaveable { mutableStateOf(7) }
                val trendSeries = if (trendDays == 30) insight.series30 else insight.series
                val has30 = insight.series30.size > insight.series.size
                Spacer(Modifier.height(14.dp))
                QmCard(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("近 ${if (trendDays == 30) "30" else "7"} 天用电趋势", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    if (trendDays == 30) "最近 ${trendSeries.size} 天每日用量（随查询快照累积）· 单位：度"
                                    else "来自完美校园电表返回的每日用量 · 单位：度",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            insight.monthKwh?.let { Pill("本月 ${"%.1f".format(it)} 度", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) }
                        }
                        if (has30) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                listOf(7 to "近 7 天", 30 to "近 30 天").forEach { (days, label) ->
                                    val selected = trendDays == days
                                    Surface(
                                        onClick = { trendDays = days },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        val detailByDay = dayDetails.associateBy { it.day }
                        PowerTrendBars(trendSeries, detailByDay, selectedDay) { day ->
                            selectedDay = if (selectedDay == day) null else day
                        }
                        selectedDay?.let { day ->
                            val detail = detailByDay[day]
                            Spacer(Modifier.height(8.dp))
                            Surface(shape = RoundedCornerShape(12.dp), color = QmD.accentBg(), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("$day 用电明细", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = QmD.accent())
                                    val rechargeKwh = detail?.rechargeKwh ?: 0.0
                                    Text("当日用电 ${"%.2f".format(detail?.kwh ?: 0.0)} 度" + if (rechargeKwh > 0.0) " · 充值约 ${"%.2f".format(rechargeKwh)} 度" else "", style = MaterialTheme.typography.bodySmall, color = QmD.ink())
                                    if (!detail?.note.isNullOrBlank()) Text(detail.note, style = MaterialTheme.typography.labelSmall, color = QmD.sub(), modifier = Modifier.padding(top = 2.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp)); HorizontalDivider(); Spacer(Modifier.height(9.dp))
                        Row(Modifier.fillMaxWidth()) {
                            val avg = insight.dailyAverage
                            StatMini("日均", avg?.let { "${"%.2f".format(it)} 度" } ?: "—", Modifier.weight(1f))
                            StatMini("预计可用", insight.daysLeft?.let { "${"%.1f".format(it)} 天" } ?: "待积累", Modifier.weight(1f))
                            StatMini("月底预计用量", insight.forecastMonthKwh?.let { "${"%.1f".format(it)} 度" } ?: "待积累", Modifier.weight(1f))
                        }
                        if (insight.usageSurge && insight.surgeDay != null) {
                            Spacer(Modifier.height(9.dp))
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "用电异常提醒：${insight.surgeDay} 用电 ${"%.2f".format(insight.surgeKwh ?: 0.0)} 度，约为前 7 日均值的 ${"%.1f".format(insight.surgeMultiple ?: 0.0)} 倍，请留意电器是否忘记关闭。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp),
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                        if (recharges.isNotEmpty()) {
                            Spacer(Modifier.height(9.dp))
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("充值时间线（共 ${recharges.size} 次，来自相邻查询快照余额上升，仅供参考）", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    recharges.takeLast(5).asReversed().forEach { r ->
                                        Text("${r.day} · 约 ${"%.2f".format(r.deltaKwh)} 度 → 余额 ${"%.2f".format(r.balanceAfter)} 度", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                                    }
                                }
                            }
                        }
                        insight.forecastMonthCost?.let { cost ->
                            Text("按当前日均与本月已用推算，月底电费约 ${yuan(cost)}（仅供参考，以学校结算为准）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp), lineHeight = 17.sp)
                        }
                        if (insight.monthCost != null) {
                            Text("本月已产生电费 ${yuan(insight.monthCost)} · ${insight.monthKwh?.let { "已用 ${"%.2f".format(it)} 度" } ?: ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("月度对账单", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("按本机快照估算每月用电、充值与月底预测 · 以学校结算为准", style = MaterialTheme.typography.bodySmall, color = QmD.sub(), modifier = Modifier.padding(top = 2.dp))
                        }
                        TextButton(onClick = { showBills = !showBills }) { Text(if (showBills) "收起" else "展开") }
                    }
                    if (showBills) {
                        Spacer(Modifier.height(6.dp))
                        bills.forEach { b ->
                            HorizontalDivider(color = QmD.borderSoft())
                            Column(Modifier.padding(vertical = 8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(b.month, fontWeight = FontWeight.Bold, fontFamily = QmMono, color = QmD.ink())
                                    Text("${"%.1f".format(b.kwh)} 度" + (b.cost?.let { " · ${yuan(it)}" } ?: ""), fontWeight = FontWeight.Bold, fontFamily = QmMono, color = QmD.accent())
                                }
                                Text("已覆盖 ${b.daysCovered} 天 · 日均 ${"%.2f".format(b.avgDaily)} 度 · 月底预计 ${"%.1f".format(b.forecastKwh)} 度 · 充值约 ${"%.2f".format(b.rechargeKwh)} 度", style = MaterialTheme.typography.labelSmall, color = QmD.sub(), modifier = Modifier.padding(top = 3.dp))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            } // end if (section == "all") 统计与月账单
            if (section == "all") {
                Row(Modifier.fillMaxWidth().clickable { showLegacy = !showLegacy }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (showLegacy) "收起旧版学号水电接口（已不稳定）" else "展开旧版学号接口（完美校园 SWAE，已不稳定 · 备用）", style = MaterialTheme.typography.bodySmall, color = QmD.sub(), modifier = Modifier.weight(1f))
                }
            }
            if (showLegacy && section == "all") {
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("完美校园智能水电（加密通道）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Text("通过完美校园 SWAE 加密接口只读查询绑定房间；部分学校/账号未启用", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp)) }
                        Pill("江农 284", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = account, onValueChange = { account = it.filter(Char::isDigit).take(20) }, label = { Text("学号") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Button(onClick = { onQuery(account) }, enabled = !power.querying && account.isNotBlank(), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(46.dp)) { if (power.querying) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Spacer(Modifier.width(6.dp)) }; Text(if (power.querying) "查询中…" else "查询绑定房间与电量", fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = onRefresh, enabled = !power.querying, shape = RoundedCornerShape(14.dp)) { Text("刷新") }
                    }
                    power.message?.let { msg ->
                        val isError = msg.contains("失败") || msg.contains("没有查到") || msg.contains("繁忙") || msg.contains("异常") || msg.contains("暂时不可用")
                        Surface(shape = RoundedCornerShape(12.dp), color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 9.dp)) { Text(msg, style = MaterialTheme.typography.bodySmall, color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(10.dp), lineHeight = 18.sp) }
                    }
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
                        val extras = meter.meters.drop(1)
                        if (extras.isNotEmpty()) {
                            Spacer(Modifier.height(11.dp)); HorizontalDivider(); Spacer(Modifier.height(9.dp))
                            Text("该房间其他表计", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            extras.forEach { m ->
                                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 7.dp)) {
                                    Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) { Text(m.name.ifBlank { "智能电表" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); Text("剩余 ${"%.2f".format(m.remainingKwh)} 度", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                                        Text("今日用电 ${"%.2f".format(m.todayUse)} 度" + if (m.deviceMac.isNotBlank()) " · MAC ${m.deviceMac}" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                                    }
                                }
                            }
                        }
                    }
                    Text("查询只读取数据，不会充值或修改电表。自动读数按天保存在本机；开启后台同步后约每 6 小时尝试刷新一次（需系统允许后台运行），电量偏低时由本地通知提醒。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp), lineHeight = 17.sp)
                }
            }
            } // end showLegacy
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
                    Text("低于日均用量 3 天即提醒；上方数值作为兜底阈值，不会自动充值", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(5.0, 10.0, 20.0, 50.0).forEach { v -> FilterChip(selected = threshold == v, onClick = { onThreshold(v) }, label = { Text(if (usingKwh) "${v.toInt()} 度" else "¥${v.toInt()}") }) } }
                }
            }
            Spacer(Modifier.height(15.dp))
            Text("余额记录", style = MaterialTheme.typography.titleMedium)
            if (state.electricityReadings.isEmpty()) QmCard(Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("还没有读数。请在完美校园官方页面查询宿舍电费后，手动把余额记到这里；两次不同日期的记录即可计算日均用量与预计可用天数。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp) }
            state.electricityReadings.sortedByDescending { it.recordedAt }.forEach { r ->
                QmCard(Modifier.fillMaxWidth().padding(top = 8.dp), contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(if (r.unit == "kWh") "${"%.2f".format(r.balance)} 度" else yuan(r.balance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (r.balance <= threshold) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary); Text((when (r.source) { "wanxiao" -> "完美校园自动 · "; "lighting" -> "照明自动 · "; "cloud_aircon" -> "空调云缴费 · "; "energy", "aircon" -> "空调自动 · "; else -> "" }) + DateUtils.formatTimestampFull(r.recordedAt) + if (r.note.isNotBlank()) " · ${r.note}" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (r.balance <= threshold) Pill("低余额", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                        IconButton(onClick = { onDelete(r.id) }) { Icon(Icons.Rounded.Delete, "删除读数", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
            Text("自动读数来自完美校园 / 智慧能源只读接口，按天保存在本机；手动记录作为备用。趋势与月底预测按相邻读数与每日用量估算，仅供参考，以学校实际结算为准。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 28.dp), lineHeight = 17.sp)
        }
    }
}

/** 云缴费四级点选卡片（照明 6990 与空调 6946 共用同一套交互与布局，各自绑定独立状态）。 */
@Composable
private fun CloudPickerCard(
    title: String,
    subtitle: String,
    badge: String,
    binding: com.qingmiao.jxau.data.LightingBinding,
    areas: List<LightingNode>,
    buildings: List<LightingNode>,
    levels: List<LightingNode>,
    rooms: List<LightingNode>,
    area: LightingNode?,
    build: LightingNode?,
    level: LightingNode?,
    busy: Boolean,
    kwh: Double?,
    updatedAt: Long,
    message: String?,
    showLink: Boolean,
    linkText: String,
    onToggleLink: () -> Unit,
    onLinkText: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadAreas: (Boolean) -> Unit,
    onSelectArea: (LightingNode, Boolean) -> Unit,
    onSelectBuilding: (LightingNode, Boolean) -> Unit,
    onSelectLevel: (LightingNode, Boolean) -> Unit,
    onSelectRoom: (LightingNode) -> Unit,
    onParseLink: (String) -> Unit,
    refreshLabel: String,
    boundDefaultLabel: String,
    emptyPickHint: String,
    linkOpenLabel: String,
    linkClosedLabel: String,
    footer: String,
) {
    QmCard(Modifier.fillMaxWidth()) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = QmD.sub(), modifier = Modifier.padding(top = 2.dp))
                }
                Pill(badge, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
            }
            if (binding.isBound) {
                Spacer(Modifier.height(10.dp))
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(binding.roomName.ifBlank { boundDefaultLabel }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
                                Text(binding.fullLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(kwh?.let { "${"%.2f".format(it)} 度" } ?: "查询中…", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer, fontFamily = QmMono)
                                if (updatedAt > 0L) Text("更新于 ${DateUtils.formatTimestampFull(updatedAt).takeLast(11)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 9.sp)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    Button(onClick = onRefresh, enabled = !busy, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text(refreshLabel, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { onLoadAreas(true) }, enabled = !busy, shape = RoundedCornerShape(12.dp)) { Text("刷新校区") }
                }
            } else {
                Spacer(Modifier.height(6.dp))
                Text(emptyPickHint, style = MaterialTheme.typography.bodySmall, color = QmD.sub(), modifier = Modifier.padding(top = 4.dp))
            }

            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 10.dp))

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("① 校区（项目：${binding.payProId}）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { onLoadAreas(true) }, enabled = !busy) { Text("刷新", fontSize = 11.sp) }
            }
            if (areas.isEmpty() && !busy) {
                Text("校区列表未加载，点右上「刷新」拉取校区列表", style = MaterialTheme.typography.labelSmall, color = QmD.sub())
            } else {
                LightingOptionGrid(areas, area?.id, columns = 3) { a -> onSelectArea(a, false) }
            }

            if (area != null) {
                Spacer(Modifier.height(8.dp))
                Text("② 楼栋（${area.name}）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (buildings.isEmpty() && !busy) {
                    Text("该校区暂无楼栋数据，可切换其他校区或稍后重试", style = MaterialTheme.typography.labelSmall, color = QmD.sub())
                } else {
                    LightingOptionGrid(buildings, build?.id, columns = 3) { b -> onSelectBuilding(b, false) }
                }
            }

            if (build != null) {
                Spacer(Modifier.height(8.dp))
                Text("③ 楼层（${build.name}）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (levels.isEmpty() && !busy) {
                    Text("该楼栋暂无楼层数据", style = MaterialTheme.typography.labelSmall, color = QmD.sub())
                } else {
                    LightingOptionGrid(levels, level?.id, columns = 3) { lv -> onSelectLevel(lv, false) }
                }
            }

            if (level != null) {
                Spacer(Modifier.height(8.dp))
                Text("④ 房间（${level.name} · 共 ${rooms.size} 间）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (rooms.isEmpty() && !busy) {
                    Text("该楼层暂无房间数据", style = MaterialTheme.typography.labelSmall, color = QmD.sub())
                } else {
                    LightingOptionGrid(rooms, binding.roomVerify.takeIf { rv -> rooms.any { it.id == rv } }, columns = 4) { r -> onSelectRoom(r) }
                }
            }

            message?.let { msg ->
                val isProgress = msg.endsWith("…") || msg.endsWith("中")
                Surface(shape = RoundedCornerShape(12.dp), color = if (isProgress) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = if (isProgress) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(10.dp), lineHeight = 18.sp)
                }
            }

            TextButton(onClick = onToggleLink) {
                Text(if (showLink) linkOpenLabel else linkClosedLabel, fontSize = 12.sp)
            }
            if (showLink) {
                OutlinedTextField(value = linkText, onValueChange = { onLinkText(it.take(500)) }, label = { Text("缴费链接（含 payProId / roomverify）") }, minLines = 2, maxLines = 4, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Button(onClick = { onParseLink(linkText) }, enabled = linkText.isNotBlank() && !busy, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) { Text("识别链接并查询") }
            }
            Text(footer, style = MaterialTheme.typography.labelSmall, color = QmD.sub(), modifier = Modifier.padding(top = 6.dp), lineHeight = 17.sp)
        }
    }
}

/** 照明四级选择网格：选中高亮实心主题色，未选中浅色卡片，等宽对齐。 */
@Composable
private fun LightingOptionGrid(
    items: List<LightingNode>,
    selectedId: String?,
    columns: Int,
    onPick: (LightingNode) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        items.chunked(columns).forEach { rowItems ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowItems.forEach { item ->
                    val selected = item.id == selectedId
                    Surface(
                        onClick = { onPick(item) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            item.name,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 近 7 / 30 天用电柱状图：纯 Compose 绘制，无第三方图表依赖。30 天时只显示隔几天的日期与用量标签，避免拥挤。 */
@Composable
private fun PowerTrendBars(
    series: List<PowerPoint>,
    details: Map<String, com.qingmiao.jxau.data.PowerDayDetail> = emptyMap(),
    selectedDay: String? = null,
    onSelectDay: (String) -> Unit = {},
) {
    val max = series.maxOfOrNull { it.kwh }?.coerceAtLeast(0.01) ?: 0.01
    val dense = series.size > 10
    val labelEvery = if (dense) 5 else 1
    Row(
        modifier = Modifier.fillMaxWidth().height(132.dp),
        horizontalArrangement = Arrangement.spacedBy(if (dense) 1.5.dp else 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        series.forEachIndexed { index, point ->
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().clickable { onSelectDay(point.day) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text(
                    if (!dense || index == series.lastIndex || index % labelEvery == 0) "%.1f".format(point.kwh) else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = QmD.sub(),
                    fontSize = if (dense) 8.sp else 9.sp,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().height(88.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .fillMaxHeight((point.kwh / max).toFloat().coerceIn(0.03f, 1f))
                            .background(
                                when {
                                    selectedDay == point.day || point.kwh >= max -> MaterialTheme.colorScheme.primary
                                    (details[point.day]?.rechargeKwh ?: 0.0) > 0.0 -> QmD.Warn
                                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                },
                                RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp),
                            ),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (!dense || index == series.lastIndex || index % labelEvery == 0) point.day.takeLast(5) else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = QmD.sub(),
                    fontSize = if (dense) 7.sp else 9.sp,
                    fontFamily = QmMono,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable private fun StatMini(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) { Text(value, color = QmD.ink(), fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = QmMono); Text(label, color = QmD.sub(), fontSize = 10.5.sp, modifier = Modifier.padding(top = 2.dp)) }
}

private fun ColorScheme.goldSoft() = secondaryContainer
