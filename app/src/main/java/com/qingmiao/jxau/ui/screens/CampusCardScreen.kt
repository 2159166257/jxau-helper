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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.ui.components.BarcodeImage
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono

/**
 * 校园卡与校园码说明与入口：
 * - 官方校园码（付款/消费码）由「完美校园」官方小程序/App 动态签名生成，第三方伪造会导致刷不出且存在盗刷风险，
 *   本应用绝不生成伪造的消费码，而是直接内嵌官方完美校园 WebView 与官方 App 跳转。
 * - 学号卡、借书证条码等自用静态卡面在本机生成条码（ZXing），方便图书馆/身份核对时快速出示。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampusCardScreen(
    state: PersistedState,
    initialTab: Int = 0,
    onOpenOfficialWeb: (String) -> Unit,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val clipboard = androidx.compose.ui.platform.LocalClipboard.current
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        PageHero(
            title = when (tab) { 0 -> "校园卡与官方校园码"; 1 -> "我的卡码包"; else -> "校园卡本地记账" },
            subtitle = "官方消费码直连完美校园 · 自用条码本机生成 · 本地账本仅本机保存",
            onBack = onDismiss,
        )
        TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("官方校园码 / 一卡通") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("我的卡码包") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("消费账本") })
        }
        if (tab == 0) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
                QmCard(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.QrCode, null, tint = MaterialTheme.colorScheme.primary) } }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) { Text("江农官方校园码", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Text("食堂就餐、商超消费、宿舍门禁请认准完美校园官方动态码", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            Pill("官方通道", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Spacer(Modifier.height(11.dp))
                        Text("为避免伪码导致扣款失败或账号风险，本应用不自行伪造消费码，而是内置官方页面或拉起官方应用：", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { onOpenOfficialWeb("https://www.17wanxiao.com/") }, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("在内置浏览器打开完美校园官网", fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = {
                            val opened = runCatching {
                                val pm = context.packageManager
                                val pkgs = listOf("com.wanxiao.android", "com.newcapec.mobile.nanchang")
                                var intent = pkgs.firstNotNullOfOrNull { pm.getLaunchIntentForPackage(it) }
                                if (intent == null) intent = context.packageManager.getLaunchIntentForPackage("com.tencent.mm")
                                intent?.let { context.startActivity(it); true } ?: false
                            }.getOrDefault(false)
                            if (!opened) uriHandler.openUri("https://www.17wanxiao.com/")
                        }, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) { Text("打开完美校园 App（未安装则用微信）") }
                    }
                }
                Spacer(Modifier.height(12.dp))
                QmCard(Modifier.fillMaxWidth()) {
                    Column {
                        Text("一卡通常用功能入口", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        val links = listOf(
                            Triple("完美校园 H5 充值与账单", "校园卡线上充值、交易流水与失卡挂失", "https://www.17wanxiao.com/"),
                            Triple("智慧江农 · 融合门户", "一卡通官方服务、证明打印与办事大厅", "https://portal.jxau.edu.cn/"),
                            Triple("融合门户办事大厅", "教务、学工、财务与后勤线上服务", "https://portal.jxau.edu.cn/"),
                        )
                        links.forEach { (title, sub, url) ->
                            Surface(onClick = { onOpenOfficialWeb(url) }, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp)) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium); Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("提示：完美校园登录、支付密码与短信验证均在官方 HTTPS 页面内完成，应用不截获密码或 Cookie 到本地存储。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp, modifier = Modifier.padding(bottom = 28.dp))
            }
        } else if (tab == 1) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
                CardWalletCard(
                    title = "江西农业大学 · 学生证号卡",
                    subtitle = when {
                        state.profile.hideStudentId -> "已开启隐私隐藏：学号不在卡面显示"
                        state.profile.studentId.isNotBlank() -> state.profile.studentId
                        else -> "尚未绑定学号（登录教务后自动填入）"
                    },
                    code = state.profile.shownStudentId,
                    format = BarcodeFormat.CODE_128,
                    note = "仅作学号出示与自助终端手工核对，不可代替学校官方校园码消费",
                    onCopy = { clipboard.nativeClipboard.setPrimaryClip(android.content.ClipData.newPlainText("学号", it)); onNotify("学号已复制") },
                )
                Spacer(Modifier.height(12.dp))
                LibraryCardWallet(profileName = state.profile.preferredName, studentId = state.profile.shownStudentId)
                if (state.profile.hideStudentId) {
                    Spacer(Modifier.height(6.dp))
                    Text("已在个人主页开启学号隐藏，卡码包不会展示学号条码；如需出示请在个人主页关闭该开关。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
                }
                Spacer(Modifier.height(14.dp))
                Text("卡码包数据只保存在本机；消费、门禁与借书权限以学校官方系统与卡片实物为准。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp, modifier = Modifier.padding(bottom = 28.dp))
            }
        } else {
            CardLedgerTab(context = context, onNotify = onNotify)
        }
    }
}

@Composable
private fun CardLedgerTab(context: android.content.Context, onNotify: (String) -> Unit) {
    val store = remember { com.qingmiao.jxau.data.CardLedgerStore(context) }
    var entries by remember { mutableStateOf(store.entries()) }
    var openingText by remember { mutableStateOf(if (store.openingBalance > 0) "%.2f".format(store.openingBalance) else "") }
    var dateText by rememberSaveable { mutableStateOf(java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())) }
    var titleText by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var isIncome by rememberSaveable { mutableStateOf(false) }
    var importText by rememberSaveable { mutableStateOf("") }
    var showImport by rememberSaveable { mutableStateOf(false) }
    val summary = remember(entries, openingText) {
        val open = openingText.toDoubleOrNull()?.coerceIn(0.0, 100000.0) ?: 0.0
        val income = entries.filter { it.isIncome }.sumOf { it.amount }
        val expense = entries.filterNot { it.isIncome }.sumOf { it.amount }
        val month = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date())
        com.qingmiao.jxau.data.CardLedgerSummary(open, income, expense, open + income - expense, entries.filterNot { it.isIncome }.filter { it.date.startsWith(month) }.sumOf { it.amount })
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        QmCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("本地只读消费账本", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Pill("仅本机保存", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 10)
                }
                Text(
                    "说明：目前学校校园卡没有公开的免登录余额/流水查询接口，本页只做个人本地记账：可手动录入或粘贴账单文本导入，绝不连接支付网关、不保存支付密码/验证码、不编造余额数据。实际余额与流水请以完美校园官方页面为准。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    LedgerStat("期初余额", "¥%.2f".format(summary.openingBalance), Modifier.weight(1f))
                    LedgerStat("累计充值/收入", "¥%.2f".format(summary.totalIncome), Modifier.weight(1f))
                    LedgerStat("累计消费", "¥%.2f".format(summary.totalExpense), Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("推算余额 ¥%.2f（非官方数据）".format(summary.estimatedBalance), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("本月消费 ¥%.2f".format(summary.monthExpense), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        QmCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("记一笔", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = openingText, onValueChange = { openingText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("期初余额（元，可选）") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                )
                if (openingText.toDoubleOrNull() != null) {
                    TextButton(onClick = {
                        val v = openingText.toDoubleOrNull() ?: 0.0
                        store.openingBalance = v
                        onNotify("期初余额已保存（仅本机）")
                    }) { Text("保存期初余额", fontSize = 12.sp) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !isIncome, onClick = { isIncome = false }, label = { Text("消费") })
                    FilterChip(selected = isIncome, onClick = { isIncome = true }, label = { Text("充值/收入") })
                }
                OutlinedTextField(value = titleText, onValueChange = { titleText = it.take(30) }, label = { Text("商户/说明（如 一食堂午餐）") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("金额（元）") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = dateText, onValueChange = { dateText = it.take(10) }, label = { Text("日期") }, singleLine = true, modifier = Modifier.width(118.dp), shape = RoundedCornerShape(12.dp))
                }
                Button(onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (amt == null || amt <= 0.0) { onNotify("请输入有效金额"); return@Button }
                    if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(dateText.trim())) { onNotify("日期格式应为 yyyy-MM-dd"); return@Button }
                    store.add(com.qingmiao.jxau.data.CardLedgerEntry(date = dateText.trim(), title = titleText.trim().ifBlank { if (isIncome) "充值/收入" else "校园卡消费" }, amount = amt, isIncome = isIncome, source = "manual"))
                    entries = store.entries(); titleText = ""; amountText = ""
                    onNotify("已记入本地账本")
                }, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth()) { Text("保存这笔记录") }
            }
        }

        QmCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("从账单文本导入（可选）", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { showImport = !showImport }) { Text(if (showImport) "收起" else "展开粘贴") }
                }
                if (showImport) {
                    Text("把完美校园/校园卡 H5 的交易明细文字复制粘贴到下方，每行一条（含日期与金额，如「2026-12-01 一食堂 -15.50」「2026-12-02 微信充值 +100」）。无法识别的行会被忽略，不会凭空生成。", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
                    OutlinedTextField(value = importText, onValueChange = { importText = it.take(8000) }, placeholder = { Text("粘贴账单文本…") }, minLines = 3, maxLines = 6, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        val parsed = com.qingmiao.jxau.data.CardLedgerParser.parseText(importText)
                        if (parsed.isEmpty()) { onNotify("未识别到含金额的记录，请检查格式"); return@Button }
                        store.addAll(parsed)
                        entries = store.entries(); importText = ""; showImport = false
                        onNotify("已导入 ${parsed.size} 条本地记录（来源标注：粘贴导入）")
                    }, shape = RoundedCornerShape(12.dp)) { Text("识别并导入 ${if (importText.isBlank()) 0 else com.qingmiao.jxau.data.CardLedgerParser.parseText(importText).size} 条") }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("账本记录（${entries.size}）", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            if (entries.isNotEmpty()) TextButton(onClick = { store.clear(); entries = store.entries(); onNotify("本地账本记录已清空") }) { Text("清空账本", color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        }
        if (entries.isEmpty()) {
            Text("暂无本地记录。点击上方「记一笔」或「从账单文本导入」。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            entries.groupBy { it.date.substring(0, 7) }.forEach { (month, list) ->
                Text(month, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                list.forEach { e ->
                    QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(e.title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                Text("${e.date} · ${if (e.source == "import") "粘贴导入" else "手动录入"}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text((if (e.isIncome) "+" else "-") + "¥%.2f".format(e.amount), fontWeight = FontWeight.Bold, color = if (e.isIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            TextButton(onClick = { store.remove(e.id); entries = store.entries() }) { Text("删", fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LedgerStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun CardWalletCard(title: String, subtitle: String, code: String, format: BarcodeFormat, note: String, onCopy: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = QmD.card(), border = androidx.compose.foundation.BorderStroke(1.dp, QmD.border()), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
            if (code.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                        BarcodeImage(content = code, format = format, height = if (format == BarcodeFormat.QR_CODE) 170.dp else 86.dp)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(code, fontFamily = QmMono, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    TextButton(onClick = { onCopy(code) }) { Text("复制", fontSize = 12.sp) }
                }
            }
            Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun LibraryCardWallet(profileName: String, studentId: String) {
    var customBarcode by rememberSaveable { mutableStateOf("") }
    val clipboard = androidx.compose.ui.platform.LocalClipboard.current
    var showQr by remember { mutableStateOf(false) }
    Column {
        Text("自定义借书证 / 门卡条码", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        OutlinedTextField(value = customBarcode, onValueChange = { customBarcode = it.take(40) }, label = { Text("输入借书证号或卡面条码数字") }, placeholder = { Text(studentId.ifBlank { "例如 2023123456" }) }, singleLine = true, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        val value = customBarcode.trim().ifBlank { studentId.trim() }
        if (value.isNotEmpty()) {
            CardWalletCard(title = "自用条码卡 · ${profileName.ifBlank { "江农学子" }}", subtitle = "把实体借书证/借阅条码录入后出示", code = value, format = if (showQr) BarcodeFormat.QR_CODE else BarcodeFormat.CODE_128, note = "本机 ZXing 生成静态条码，仅辅助自助设备识别", onCopy = { clipboard.nativeClipboard.setPrimaryClip(android.content.ClipData.newPlainText("条码", it)) })
            TextButton(onClick = { showQr = !showQr }) { Text(if (showQr) "切换为条形码（推荐扫码枪）" else "切换为二维码", fontSize = 12.sp) }
        } else {
            Text("输入条码号或先登录教务同步学号后即可生成自用条码。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
