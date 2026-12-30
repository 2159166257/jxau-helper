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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.qingmiao.jxau.data.CardLedgerEntry
import com.qingmiao.jxau.data.CardLedgerParser
import com.qingmiao.jxau.data.CardLedgerStore
import com.qingmiao.jxau.data.CategorySpend
import com.qingmiao.jxau.data.LifeCostReport
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.computeAllPowerInsights
import com.qingmiao.jxau.data.summarizePowerBills
import com.qingmiao.jxau.ui.components.BarcodeImage
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground
import com.qingmiao.jxau.ui.theme.QmMono
import java.util.Locale
import kotlin.math.roundToInt

/** 快照仅有度数而缺少电费时的参考居民电价（元/度），仅用于明确标注的本地估算。 */
private const val POWER_REFERENCE_TARIFF = 0.62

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
    var tab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val clipboard = androidx.compose.ui.platform.LocalClipboard.current
    val safeTab = tab.coerceIn(0, 3)
    LaunchedEffect(initialTab) { tab = initialTab.coerceIn(0, 3) }
    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero(
            title = when (safeTab) {
                0 -> "校园卡与官方校园码"
                1 -> "我的卡码包"
                2 -> "校园卡本地记账"
                else -> "生活费管家"
            },
            subtitle = "官方消费码直连完美校园 · 自用条码本机生成 · 本地账本仅本机保存",
            onBack = onDismiss,
        )
        ScrollableTabRow(selectedTabIndex = safeTab, containerColor = MaterialTheme.colorScheme.background, edgePadding = 12.dp) {
            Tab(selected = safeTab == 0, onClick = { tab = 0 }, text = { Text("官方校园码 / 一卡通") })
            Tab(selected = safeTab == 1, onClick = { tab = 1 }, text = { Text("我的卡码包") })
            Tab(selected = safeTab == 2, onClick = { tab = 2 }, text = { Text("消费账本") })
            Tab(selected = safeTab == 3, onClick = { tab = 3 }, text = { Text("生活费") })
        }
        if (safeTab == 0) {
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
        } else if (safeTab == 1) {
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
        } else if (safeTab == 2) {
            CardLedgerTab(context = context, onNotify = onNotify)
        } else {
            LifeCostTab(state = state, onNotify = onNotify, onOpenLedger = { tab = 2 })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardLedgerTab(context: android.content.Context, onNotify: (String) -> Unit) {
    val store = remember { CardLedgerStore(context) }
    var entries by remember { mutableStateOf(store.entries()) }
    var openingText by remember { mutableStateOf(if (store.openingBalance > 0) "%.2f".format(store.openingBalance) else "") }
    var monthlyBudget by remember { mutableStateOf(store.monthlyBudget) }
    var budgetText by rememberSaveable { mutableStateOf(if (store.monthlyBudget > 0.0) "%.2f".format(store.monthlyBudget) else "") }
    var entryCategory by rememberSaveable { mutableStateOf("") }
    var filterCategory by rememberSaveable { mutableStateOf("全部") }
    var editingCategoryId by remember { mutableStateOf<String?>(null) }
    var dateText by rememberSaveable { mutableStateOf(java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date())) }
    var titleText by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var isIncome by rememberSaveable { mutableStateOf(false) }
    var importText by rememberSaveable { mutableStateOf("") }
    var showImport by rememberSaveable { mutableStateOf(false) }
    val currentMonth = remember { java.text.SimpleDateFormat("yyyy-MM", Locale.US).format(java.util.Date()) }
    val monthReport = remember(entries, monthlyBudget, currentMonth) {
        LifeCostReport.monthlyReport(entries, monthlyBudget, currentMonth)
    }
    val summary = remember(entries, openingText, monthlyBudget) {
        val open = openingText.toDoubleOrNull()?.coerceIn(0.0, 100000.0) ?: 0.0
        val income = entries.filter { it.isIncome }.sumOf { it.amount }
        val expense = entries.filterNot { it.isIncome }.sumOf { it.amount }
        com.qingmiao.jxau.data.CardLedgerSummary(open, income, expense, open + income - expense, monthReport.expense)
    }
    val filterOptions = remember(entries) {
        listOf("全部") + (LifeCostReport.CATEGORIES + entries.map { LifeCostReport.categorize(it) }).distinct()
    }
    val filteredEntries = remember(entries, filterCategory) {
        if (filterCategory == "全部") entries else entries.filter { LifeCostReport.categorize(it) == filterCategory }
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("本月预算与额度", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Pill("账本预算", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 10)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it.filter { c -> c.isDigit() || c == '.' }.take(10) },
                        label = { Text("月预算（元，0 未设置）") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = {
                        val value = budgetText.toDoubleOrNull() ?: 0.0
                        if (!value.isFinite() || value < 0.0) {
                            onNotify("预算需为不小于 0 的数字")
                            return@Button
                        }
                        store.monthlyBudget = value
                        monthlyBudget = store.monthlyBudget
                        onNotify(if (monthlyBudget > 0.0) "账本月预算已保存为 ¥%.2f".format(monthlyBudget) else "已关闭账本月预算限制")
                    }, shape = RoundedCornerShape(12.dp)) { Text("保存预算", fontSize = 13.sp) }
                }
                if (monthReport.budget > 0.0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("预算使用 ${(monthReport.usageRatio * 100).roundToInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (monthReport.usageRatio > 1.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        Text("预算 ¥%.2f".format(monthReport.budget), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    LinearProgressIndicator(
                        progress = { monthReport.usageRatio.toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                        color = if (monthReport.usageRatio > 1.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (monthReport.remainingBudget >= 0.0) "剩余可用 ¥%.2f".format(monthReport.remainingBudget)
                            else "已超支 ¥%.2f".format(-monthReport.remainingBudget),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (monthReport.remainingBudget >= 0.0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                        )
                        Text("预计月底支出 ¥%.2f".format(monthReport.forecastMonthExpense), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Text("未设置账本预算：输入金额保存后可查看预算进度与剩余额度。预计月底校园卡支出 ¥%.2f。".format(monthReport.forecastMonthExpense), fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
                }
                Text("账本预算仅作用于校园卡本地账本，与「生活」页的月生活费预算分开保存、互不影响。", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Text("消费分类（默认自动识别）", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = entryCategory.isBlank(), onClick = { entryCategory = "" }, label = { Text("自动识别", fontSize = 12.sp) })
                    LifeCostReport.CATEGORIES.forEach { cat ->
                        FilterChip(selected = entryCategory == cat, onClick = { entryCategory = cat }, label = { Text(cat, fontSize = 12.sp) })
                    }
                }
                OutlinedTextField(value = titleText, onValueChange = { titleText = it.take(30) }, label = { Text("商户/说明（如 一食堂午餐）") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("金额（元）") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = dateText, onValueChange = { dateText = it.take(10) }, label = { Text("日期") }, singleLine = true, modifier = Modifier.width(118.dp), shape = RoundedCornerShape(12.dp))
                }
                Button(onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (amt == null || amt <= 0.0) { onNotify("请输入有效金额"); return@Button }
                    val normalizedDate = LifeCostReport.normalizeDate(dateText.trim())
                    if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(normalizedDate)) { onNotify("日期格式应为 yyyy-MM-dd"); return@Button }
                    store.add(CardLedgerEntry(date = normalizedDate, title = titleText.trim().ifBlank { if (isIncome) "充值/收入" else "校园卡消费" }, amount = amt, isIncome = isIncome, source = "manual", category = entryCategory))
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
                    Text("把完美校园/校园卡 H5 的交易明细文字复制粘贴到下方，每行一条（含日期与金额，如「2026-12-01 一食堂 -15.50」「2026-12-02 微信充值 +100」）。无法识别的行会被忽略，不会凭空生成。导入后按关键词自动归类，可在列表中修改分类。", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
                    OutlinedTextField(value = importText, onValueChange = { importText = it.take(8000) }, placeholder = { Text("粘贴账单文本…") }, minLines = 3, maxLines = 6, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        val parsed = CardLedgerParser.parseText(importText)
                        if (parsed.isEmpty()) { onNotify("未识别到含金额的记录，请检查格式"); return@Button }
                        store.addAll(parsed)
                        entries = store.entries(); importText = ""; showImport = false
                        onNotify("已导入 ${parsed.size} 条本地记录（来源标注：粘贴导入）")
                    }, shape = RoundedCornerShape(12.dp)) { Text("识别并导入 ${if (importText.isBlank()) 0 else CardLedgerParser.parseText(importText).size} 条") }
                }
            }
        }

        if (monthReport.categories.isNotEmpty()) {
            QmCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("本月分类占比", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Text("合计 ¥%.2f".format(monthReport.expense), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    monthReport.categories.forEach { item -> CategorySpendRow(item = item, barColor = MaterialTheme.colorScheme.primary) }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("账本记录（${filteredEntries.size}）", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            if (entries.isNotEmpty()) TextButton(onClick = { store.clear(); entries = store.entries(); onNotify("本地账本记录已清空") }) { Text("清空账本", color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            filterOptions.forEach { option ->
                FilterChip(selected = filterCategory == option, onClick = { filterCategory = option }, label = { Text(option, fontSize = 12.sp) })
            }
        }
        if (entries.isEmpty()) {
            Text("暂无本地记录。点击上方「记一笔」或「从账单文本导入」。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (filteredEntries.isEmpty()) {
            Text("分类「$filterCategory」下暂无记录，可切换上方筛选标签。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            filteredEntries.groupBy { LifeCostReport.normalizeDate(it.date).take(7).ifBlank { "未知日期" } }.forEach { (month, list) ->
                Text(month, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                list.forEach { e ->
                    val category = LifeCostReport.categorize(e)
                    QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(e.title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box {
                                        Surface(
                                            onClick = { editingCategoryId = e.id },
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Text("$category ▾", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                        }
                                        DropdownMenu(expanded = editingCategoryId == e.id, onDismissRequest = { editingCategoryId = null }) {
                                            DropdownMenuItem(
                                                text = { Text("自动识别", fontSize = 12.sp) },
                                                onClick = { store.setCategory(e.id, ""); entries = store.entries(); editingCategoryId = null },
                                            )
                                            LifeCostReport.CATEGORIES.forEach { cat ->
                                                DropdownMenuItem(
                                                    text = { Text(cat, fontSize = 12.sp) },
                                                    onClick = { store.setCategory(e.id, cat); entries = store.entries(); editingCategoryId = null },
                                                )
                                            }
                                        }
                                    }
                                    Text("${e.date} · ${if (e.source == "import") "粘贴导入" else "手动录入"}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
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

/**
 * 第 4 个页签「生活费」：合并校园卡本月支出与照明/空调电费预测，给出预算对比、电表详情与分类月度报告。
 * 总预算使用 LifeSettings.monthlyBudget（生活费设置），校园卡账本预算使用 CardLedgerStore.monthlyBudget，二者分开展示。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LifeCostTab(state: PersistedState, onNotify: (String) -> Unit, onOpenLedger: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember { CardLedgerStore(context) }
    var ledgerEntries by remember { mutableStateOf(store.entries()) }
    var ledgerBudget by remember { mutableStateOf(store.monthlyBudget) }
    val currentMonth = remember { java.text.SimpleDateFormat("yyyy-MM", Locale.US).format(java.util.Date()) }
    val today = remember { java.time.LocalDate.now() }
    val daysInMonth = remember { today.lengthOfMonth() }
    val remainingDays = (daysInMonth - today.dayOfMonth + 1).coerceAtLeast(1)

    val cardReport = remember(ledgerEntries, ledgerBudget, currentMonth) {
        LifeCostReport.monthlyReport(ledgerEntries, ledgerBudget, currentMonth, todayDay = today.dayOfMonth)
    }
    val powerInsights = remember(state) { computeAllPowerInsights(state) }
    val powerBill = remember(state) { summarizePowerBills(state) }
    val powerCostFromBill = powerBill.totalForecastMonthCost > 0.0
    val powerForecastCost = if (powerCostFromBill) powerBill.totalForecastMonthCost else powerBill.totalForecastMonthKwh * POWER_REFERENCE_TARIFF
    val totalForecastOutlay = cardReport.expense + powerForecastCost
    val lifeBudget = state.lifeSettings.monthlyBudget.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
    val budgetRatio = if (lifeBudget > 0.0) totalForecastOutlay / lifeBudget else 0.0
    val budgetLeft = lifeBudget - totalForecastOutlay

    val overviewCategories = remember(cardReport, powerForecastCost, totalForecastOutlay) {
        if (totalForecastOutlay <= 0.0) {
            emptyList()
        } else {
            val grouped = linkedMapOf<String, Pair<Double, Int>>()
            cardReport.categories.forEach { grouped[it.category] = it.amount to it.count }
            if (powerForecastCost > 0.005) {
                val prev = grouped["水电缴费"] ?: (0.0 to 0)
                grouped["水电缴费"] = (prev.first + powerForecastCost) to prev.second
            }
            grouped.map { (cat, pair) ->
                CategorySpend(category = cat, amount = pair.first, count = pair.second, share = (pair.first / totalForecastOutlay).coerceIn(0.0, 1.0))
            }.sortedByDescending { it.amount }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        QmCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("本月生活费总览", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Pill("本地估算", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 10)
                }
                Text("$currentMonth · 校园卡本月支出 + 水电预计月支出 = 本月预计总开销", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    LedgerStat("校园卡本月支出", "¥%.2f".format(cardReport.expense), Modifier.weight(1f))
                    LedgerStat("水电预计支出", "¥%.2f".format(powerForecastCost), Modifier.weight(1f))
                    LedgerStat("本月预计总开销", "¥%.2f".format(totalForecastOutlay), Modifier.weight(1f))
                }
                if (lifeBudget > 0.0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("生活费预算使用 ${(budgetRatio * 100).roundToInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (budgetRatio > 1.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        Text("生活费月预算 ¥%.2f".format(lifeBudget), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    LinearProgressIndicator(
                        progress = { budgetRatio.toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                        color = if (budgetRatio > 1.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (budgetLeft >= 0.0) "预计预算内剩余 ¥%.2f".format(budgetLeft) else "预计超出生活费预算 ¥%.2f".format(-budgetLeft), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (budgetLeft >= 0.0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                        Text("本月剩余 $remainingDays 天", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Text("尚未设置生活费月预算（可在「生活」页调整 monthlyBudget 后在此对比总开销）。", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "口径说明：生活费总预算取「生活」页设置（¥%.2f）；校园卡账本预算独立保存在账本中（当前 %s）。".format(lifeBudget, if (ledgerBudget > 0.0) "¥%.2f".format(ledgerBudget) else "未设置"),
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp,
                )
                Text(
                    if (powerCostFromBill) "水电预计支出按已采集月电费线性外推。" else if (powerForecastCost > 0.0) "水电预计支出缺少电费单价，按参考电价 %.2f 元/度 × 预计度数估算。".format(POWER_REFERENCE_TARIFF) else "暂无水电电费预测数据。",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        ledgerEntries = store.entries()
                        ledgerBudget = store.monthlyBudget
                        onNotify("已刷新本地账本数据")
                    }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("刷新账本数据", fontSize = 12.sp) }
                    Button(onClick = onOpenLedger, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("记一笔 / 管账本", fontSize = 12.sp) }
                }
            }
        }

        QmCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("双表合并月账单", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(powerBill.summaryLine.ifBlank { "暂无照明/空调电表合并账单数据，绑定并查询电表后自动生成。" }, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurface, lineHeight = 18.sp)
                if (powerBill.hasData) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        LedgerStat("本月已用度数", "%.1f 度".format(powerBill.totalMonthKwh), Modifier.weight(1f))
                        LedgerStat("月底预计度数", "%.1f 度".format(powerBill.totalForecastMonthKwh), Modifier.weight(1f))
                        LedgerStat("预计电费", "¥%.2f".format(powerForecastCost), Modifier.weight(1f))
                    }
                    Text("合并账单统计主表数量：${powerBill.items.size} 块（按来源去重，避免多房间重复累加）", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("本地估算，以学校结算与官方账单为准", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
            }
        }

        Text("照明/空调电表详情", fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 2.dp))
        if (powerInsights.isEmpty()) {
            QmCard(Modifier.fillMaxWidth()) {
                Text("暂无电表快照数据。前往「生活」页绑定并查询照明或空调电表后，这里会按 (来源, 房间) 分别展示每块电表的剩余电量、日均用电与耗尽日期。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
            }
        } else {
            powerInsights.forEach { p ->
                QmCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.roomName.ifBlank { p.roomKey.ifBlank { "未命名电表" } }, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text(powerSourceLabel(p.source), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (p.lowBalance) {
                                Pill("电量偏低", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, fontSize = 10)
                            } else {
                                Pill("正常", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 10)
                            }
                        }
                        LedgerInfoLine("剩余电量", p.latestBalance?.let { "%.2f %s".format(it, if (p.unit == "CNY") "元" else "度") } ?: "--")
                        LedgerInfoLine("日均用电", p.dailyAverage?.let { "%.2f 度/天".format(it) } ?: "样本积累中")
                        LedgerInfoLine("预计还能用", p.daysLeft?.let { "%.1f 天".format(it) } ?: "--")
                        LedgerInfoLine("预计耗尽日期", p.depletionDateLabel ?: "样本不足，待更多快照")
                        LedgerInfoLine("本月已用", listOfNotNull(p.monthKwh?.let { "%.1f 度".format(it) }, p.monthCost?.let { "¥%.2f".format(it) }).joinToString(" / ").ifBlank { "--" })
                        LedgerInfoLine("月底预计", listOfNotNull(p.forecastMonthKwh?.let { "%.1f 度".format(it) }, p.forecastMonthCost?.let { "¥%.2f".format(it) }).joinToString(" / ").ifBlank { "--" })
                    }
                }
            }
        }

        QmCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("本月分类统计", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                if (overviewCategories.isEmpty()) {
                    Text("本月暂无校园卡消费与水电预估开销，记账后自动生成占比条形图。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text("含校园卡本月支出与水电预计支出的构成（合计 ¥%.2f）".format(totalForecastOutlay), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    overviewCategories.forEach { item -> CategorySpendRow(item = item, barColor = MaterialTheme.colorScheme.tertiary) }
                }
                if (cardReport.topTitles.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text("高频消费 Top：", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    cardReport.topTitles.forEach { (title, amount) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("¥%.2f".format(amount), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        QmCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("月度报告说明", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                val topCategoryText = overviewCategories.firstOrNull()?.let { "${it.category}（占比 ${(it.share * 100).roundToInt()}%）" } ?: "暂无"
                Text(
                    buildString {
                        append("$currentMonth 月度小结：校园卡本月已支出 ¥%.2f".format(cardReport.expense))
                        append("、本月充值/收入 ¥%.2f".format(cardReport.income))
                        append("，预计月底校园卡支出约 ¥%.2f".format(cardReport.forecastMonthExpense))
                        append("；照明/空调月底预计电费约 ¥%.2f，合并本月预计总开销约 ¥%.2f。".format(powerForecastCost, totalForecastOutlay))
                        append("当前最大开销项为 $topCategoryText。")
                        if (lifeBudget > 0.0) {
                            append(if (budgetLeft >= 0.0) "按生活费月预算 ¥%.2f 计算，预计仍有结余 ¥%.2f。".format(lifeBudget, budgetLeft) else "按生活费月预算 ¥%.2f 计算，预计超支 ¥%.2f，建议适当控制餐饮与商超开销。".format(lifeBudget, -budgetLeft))
                        }
                    },
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface, lineHeight = 19.sp,
                )
                Text(
                    "本页所有金额、分类占比、日均用电与月底预测均基于本机本地账本与电表快照推算，未连接银行或支付系统。本地估算，以学校结算与官方账单为准。",
                    fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun powerSourceLabel(source: String): String = when (source) {
    "cloud_aircon" -> "云缴费 · 空调电表（$source）"
    "lighting" -> "照明电表（$source）"
    "energy" -> "智慧能源（$source）"
    "wanxiao" -> "完美校园电表（$source）"
    else -> "电表来源：$source"
}

@Composable
private fun LedgerInfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun CategorySpendRow(item: CategorySpend, barColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${item.category}（${item.count} 笔）", fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(String.format(Locale.US, "¥%.2f · %d%%", item.amount, (item.share * 100).roundToInt()), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearProgressIndicator(
            progress = { item.share.toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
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
