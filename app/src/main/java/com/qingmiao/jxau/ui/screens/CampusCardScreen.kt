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
            title = if (tab == 0) "校园卡与官方校园码" else "我的卡码包",
            subtitle = "官方消费码直连完美校园 · 自用条码本机生成不联网",
            onBack = onDismiss,
        )
        TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("官方校园码 / 一卡通") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("我的卡码包") })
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
        } else {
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
