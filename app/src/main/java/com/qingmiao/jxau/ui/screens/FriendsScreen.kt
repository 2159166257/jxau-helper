package com.qingmiao.jxau.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.ScheduleTransfer
import com.qingmiao.jxau.data.SharePayload
import com.qingmiao.jxau.data.TimetableShare
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.QrCodeImage
import com.qingmiao.jxau.ui.components.QrShareHelper
import com.qingmiao.jxau.ui.components.QrCameraScannerDialog
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** 统一解析 HM2 / HM1 / jxau:// 深链 / 分享落地页链接 / JSON 文件内容。 */
internal fun decodeFriendTextUnified(text: String): SharePayload {
    val t = text.trim()
    if (t.isEmpty()) throw IllegalArgumentException("请先粘贴课表口令或链接")
    if (t.startsWith("{")) {
        val o = JSONObject(t)
        val arr = o.optJSONArray("courses") ?: throw IllegalArgumentException("文件中没有课程数据")
        val list = mutableListOf<Course>()
        for (i in 0 until arr.length()) {
            runCatching { com.qingmiao.jxau.data.Course.fromJson(arr.getJSONObject(i)) }.getOrNull()?.let { list += it }
        }
        if (list.isEmpty()) throw IllegalArgumentException("未解析出有效课程")
        return SharePayload(o.optString("name").ifBlank { "好友" }.take(20), list.take(200))
    }
    val imported = ScheduleTransfer.decodeAny(t)
    if (imported.courses.isEmpty()) throw IllegalArgumentException("未识别到课程数据，请确认口令完整")
    return SharePayload(imported.name.ifBlank { "好友" }.take(20), imported.courses)
}

@Composable
fun FriendsScreen(
    state: PersistedState,
    onImport: (SharePayload) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
    notify: (String) -> Unit,
    initialImportCode: String = "",
    initialOpenQr: Boolean = false,
    initialOpenScan: Boolean = false,
    onMergeToMyCourses: (List<Course>, Boolean) -> Unit = { _, _ -> },
    onOpenTimetableQrShare: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var codeText by rememberSaveable { mutableStateOf(initialImportCode) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyQr by remember { mutableStateOf(false) }

    // 待确认导入预览
    var pendingImport by remember { mutableStateOf<SharePayload?>(null) }
    // 二维码展示弹窗（内容为 HM2 或深链）
    var qrDialog by remember { mutableStateOf<Pair<String, String>?>(null) } // title to content
    // 相机实时扫码弹窗（Camera2 + ZXing 本地解码）
    var scanDialog by remember { mutableStateOf(false) }

    fun presentCode(raw: String) {
        runCatching { decodeFriendTextUnified(raw) }
            .onSuccess { pendingImport = it; error = null }
            .onFailure { error = it.message ?: "口令解析失败，请检查是否复制完整" }
    }

    // 深链直达（jxau://schedule?code=... 经 MainActivity 转成 friends?code=...）
    LaunchedEffect(initialImportCode) {
        val raw = initialImportCode.trim()
        if (raw.isNotEmpty()) {
            codeText = raw
            presentCode(raw)
        }
    }

    // 打开时直接进入“我的课表二维码”
    LaunchedEffect(initialOpenQr) {
        if (initialOpenQr) {
            val meName = state.profile.nickname.ifBlank { state.profile.name.ifBlank { "我的课表" } }
            val code = ScheduleTransfer.encodeWebQr(meName, state.courses)
                ?: ScheduleTransfer.encodeCompact(meName, state.courses)
            qrDialog = "我的课表二维码（${state.courses.size} 个节次）" to code
        }
    }

    // 打开时直接进入相机扫码
    LaunchedEffect(initialOpenScan) {
        if (initialOpenScan) scanDialog = true
    }

    val qrGalleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busyQr = true
        scope.launch {
            val text = withContext(Dispatchers.IO) { QrShareHelper.decodeQrFromUri(ctx, uri) }
            busyQr = false
            if (text.isNullOrBlank()) {
                notify("未从该图片识别到二维码，请换一张清晰的截图或照片")
            } else {
                codeText = text
                presentCode(text)
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
            }
            if (text.isNullOrBlank()) {
                notify("读取文件失败")
            } else {
                codeText = text
                presentCode(text)
            }
        }
    }

    fun ownShareCode(): Pair<String, String> {
        val owner = state.profile.nickname.ifBlank { state.profile.name.ifBlank { "我的课表" } }
        val compact = ScheduleTransfer.encodeCompact(owner, state.courses)
        val qrCode = ScheduleTransfer.encodeWebQr(owner, state.courses) ?: compact.take(2200)
        return compact to qrCode
    }

    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = "好友课表与分享",
            subtitle = "二维码扫一扫 · 深链直达 · 口令/文件互导 · 共同空闲",
            onBack = onDismiss,
        )

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QmCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("分享我的课表", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = QmD.ink())
                        Pill("${state.courses.size} 节次", QmD.accentBg(), QmD.accent())
                    }
                    Text("好友用微信/系统相机扫码可直接拉起江农helper 进入导入预览；也可识别相册二维码或复制口令。", fontSize = 12.sp, color = QmD.sub(), lineHeight = 18.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val (compact, qrCode) = ownShareCode()
                                qrDialog = "我的课表二维码" to qrCode
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("课表二维码") }
                        OutlinedButton(
                            onClick = {
                                val (compact, _) = ownShareCode()
                                QrShareHelper.copyText(ctx, "课表口令", compact)
                                notify("已复制 HM2 课表口令")
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("复制口令") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val (compact, _) = ownShareCode()
                                val link = ScheduleTransfer.webLanding(compact)
                                QrShareHelper.shareText(ctx, "分享我的江农课表", "快来同步我的课表！点击链接打开江农helper 直接导入：\n$link")
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("发深链给好友") }
                        OutlinedButton(
                            onClick = { onOpenTimetableQrShare() },
                            modifier = Modifier.weight(1f),
                        ) { Text("高清长图") }
                    }
                }
            }

            SectionHeader(title = "导入好友 / 同学课表", subtitle = "支持 HM2、HM1、深链与二维码图片")
            QmCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = codeText,
                        onValueChange = { codeText = it.take(300000); error = null },
                        label = { Text("粘贴课表口令 / 链接（HM2:…、HM1-…、jxau://…）") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    error?.let { Text(it, color = QmD.danger(), fontSize = 12.sp) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { presentCode(codeText) },
                            modifier = Modifier.weight(1f),
                        ) { Text("解析并导入") }
                        OutlinedButton(
                            enabled = !busyQr,
                            onClick = {
                                qrGalleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(if (busyQr) "识别中…" else "相册识码") }
                    }
                    OutlinedButton(
                        onClick = { scanDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("相机扫码导入") }
                    OutlinedButton(
                        onClick = { importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("从 .json 课表文件导入") }
                }
            }

            SectionHeader(title = "我的好友课表", subtitle = "已存 ${state.friends.size} 位好友，点开可对比共同空闲")

            if (state.friends.isEmpty()) {
                QmCard {
                    Text("还没有添加好友课表。把同学的二维码用「相册识码」扫一下，或粘贴 TA 发来的口令即可保存对比。", fontSize = 13.sp, color = QmD.sub(), lineHeight = 20.sp)
                }
            }

            state.friends.forEach { friend ->
                QmCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(friend.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = QmD.ink(), modifier = Modifier.weight(1f))
                            Pill("${friend.courses.size} 节次", QmD.accentBg(), QmD.accent())
                        }
                        val names = friend.courses.map { it.name }.distinct().take(8).joinToString("、")
                        Text(if (names.isBlank()) "（暂无课程）" else names, fontSize = 12.sp, color = QmD.sub())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                pendingImport = SharePayload(friend.name, friend.courses)
                            }) { Text("合并到我的课表", fontSize = 12.sp) }
                            TextButton(onClick = { onDelete(friend.id) }) {
                                Text("删除", fontSize = 12.sp, color = QmD.danger())
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    // 二维码展示弹窗
    qrDialog?.let { (title, content) ->
        val link = when {
            content.startsWith("http") -> content
            content.startsWith("HM2:") -> ScheduleTransfer.webLanding(content)
            else -> content
        }
        AlertDialog(
            onDismissRequest = { qrDialog = null },
            title = { Text(title, fontSize = 15.sp) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    QrCodeImage(content = content, sizeDp = 205.dp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (content.startsWith("http")) "二维码长度 ${content.length} 字符 · 微信/系统相机扫码直达落地页"
                        else "二维码长度 ${content.length} 字符 · 精简 HM2 口令（可用相册/相机识码）",
                        fontSize = 11.sp, color = QmD.sub(), lineHeight = 16.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val bmp = QrShareHelper.encodeQrMatrix(content, 640)
                    if (bmp != null && QrShareHelper.shareQrImage(ctx, bmp, title)) {
                        notify("正在打开系统分享面板发送二维码")
                    } else {
                        notify("生成二维码图片失败，已改为复制口令")
                        QrShareHelper.copyText(ctx, "课表口令", content)
                    }
                }) { Text("分享图片") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        QrShareHelper.copyText(ctx, "课表深链", link)
                        notify("已复制课表导入链接")
                    }) { Text("复制链接") }
                    TextButton(onClick = { qrDialog = null }) { Text("关闭") }
                }
            },
        )
    }

    // 相机实时扫码弹窗（识别到二维码自动进入导入预览）
    if (scanDialog) {
        QrCameraScannerDialog(
            title = "相机扫码导入课表",
            onResult = { text ->
                scanDialog = false
                codeText = text
                presentCode(text)
            },
            onDismiss = { scanDialog = false },
            onPickGallery = {
                scanDialog = false
                qrGalleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
    }

    // 导入预览与去向选择弹窗
    pendingImport?.let { p ->
        val added = ScheduleTransfer.merge(state.courses, p.courses, replace = false)
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("${p.name} 的课表（${p.courses.size} 个节次）", fontSize = 15.sp) },
            text = {
                Text(
                    "与我的课表对比：预计新增 ${added.added} 个节次、覆盖同位课程 ${added.updated} 个。\n\n" +
                        "• 合并到我的课表：保留现有课程，只补充缺少的时间槽；\n" +
                        "• 替换我的课表：用这份课表整体替换当前课表；\n" +
                        "• 存为好友课表：不改动我的课表，仅保存用于共同空闲对比。",
                    fontSize = 13.sp,
                    color = QmD.ink(),
                    lineHeight = 20.sp,
                )
            },
            confirmButton = {
                Column {
                    TextButton(onClick = {
                        onMergeToMyCourses(p.courses, false)
                        notify("已将 ${p.courses.size} 个节次合并到我的课表")
                        pendingImport = null
                    }) { Text("合并到我的课表") }
                    TextButton(onClick = {
                        onMergeToMyCourses(p.courses, true)
                        notify("已用 ${p.name} 的课表替换我的课表")
                        pendingImport = null
                    }) { Text("替换我的课表（谨慎）", color = QmD.danger()) }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onImport(p)
                        notify("已保存好友 ${p.name} 的课表")
                        pendingImport = null
                    }) { Text("存为好友") }
                    TextButton(onClick = { pendingImport = null }) { Text("取消") }
                }
            },
        )
    }
}
