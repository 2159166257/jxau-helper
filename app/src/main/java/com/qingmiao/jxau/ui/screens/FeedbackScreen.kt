package com.qingmiao.jxau.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.BuildConfig
import com.qingmiao.jxau.data.AUTHOR_FEEDBACK_EMAIL
import com.qingmiao.jxau.data.AUTHOR_FEEDBACK_QQ
import com.qingmiao.jxau.data.ExternalOpen
import com.qingmiao.jxau.data.FeedbackBuilder
import com.qingmiao.jxau.data.FeedbackCategory
import com.qingmiao.jxau.data.FeedbackDraft
import com.qingmiao.jxau.data.FeedbackUiState
import com.qingmiao.jxau.data.LogSanitizer
import com.qingmiao.jxau.data.WEB3FORMS_HOME_URL
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground

@Composable
fun FeedbackScreen(
    feedback: FeedbackUiState,
    effectiveAccessKey: String,
    crashCount: Int,
    diagnosticReportText: (includeCrashes: Boolean) -> String,
    onChangeDraft: (FeedbackDraft) -> Unit,
    onSaveAccessKey: (String) -> Unit,
    onDirectSend: () -> Unit,
    onEmailApp: (List<Uri>) -> Unit,
    onCopyAll: () -> Unit,
    onOpenQqMail: () -> Unit,
    onOpenGitHub: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val draft = feedback.draft
    var keyInput by rememberSaveable(feedback.customAccessKey) { mutableStateOf(feedback.customAccessKey) }
    var showKeyEditor by rememberSaveable { mutableStateOf(false) }
    val hasKey = FeedbackBuilder.isValidAccessKey(effectiveAccessKey)
    val imageUrisState = remember { mutableStateOf<List<Uri>>(emptyList()) }
    var imageUris by imageUrisState
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && uri !in imageUris) imageUris = (imageUris + uri).take(4)
    }

    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero(
            title = "问题反馈",
            subtitle = "直达作者邮箱 $AUTHOR_FEEDBACK_EMAIL · 内容自动脱敏",
            onBack = onBack,
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Column {
                    Text("1. 选择问题类型", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FeedbackCategory.values().take(4).forEach { c ->
                            FilterChip(
                                selected = draft.category == c,
                                onClick = { onChangeDraft(draft.copy(category = c)) },
                                label = { Text(c.label, fontSize = 12.sp) },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FeedbackCategory.values().drop(4).forEach { c ->
                            FilterChip(
                                selected = draft.category == c,
                                onClick = { onChangeDraft(draft.copy(category = c)) },
                                label = { Text(c.label, fontSize = 12.sp) },
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("2. 描述遇到的问题", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draft.description,
                        onValueChange = { onChangeDraft(draft.copy(description = it.take(4000))) },
                        placeholder = { Text("例如：校园网 Wi-Fi 下登录教务提示密码错误，但网页版能正常登录……（写清操作步骤和看到的提示更容易定位）") },
                        minLines = 4,
                        maxLines = 10,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("feedback:description"),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft.contact,
                        onValueChange = { onChangeDraft(draft.copy(contact = it.take(120))) },
                        label = { Text("联系方式（选填：QQ / 邮箱，方便作者追问细节）") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("附带诊断摘要（自动脱敏）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Switch(
                            checked = draft.includeDiagnostic,
                            onCheckedChange = { onChangeDraft(draft.copy(includeDiagnostic = it)) },
                        )
                    }
                    Text(
                        if (draft.includeDiagnostic) "附上版本号、各数据源最近同步状态与错误摘要${if (draft.includeCrashes) "（含本机 $crashCount 条异常记录）" else ""}；自动隐藏学号、密码、Cookie/Token 等敏感信息。" else "已关闭：只发送你手写的描述。遇到闪退/接口异常建议开启。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp,
                    )
                    if (draft.includeDiagnostic && crashCount > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("同时附带本机异常/崩溃记录摘要", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(
                                checked = draft.includeCrashes,
                                onCheckedChange = { onChangeDraft(draft.copy(includeCrashes = it)) },
                            )
                        }
                    }
                    if (draft.includeDiagnostic) {
                        var preview by remember(draft.includeCrashes) { mutableStateOf<String?>(null) }
                        TextButton(onClick = {
                            preview = if (preview == null) LogSanitizer.mask(diagnosticReportText(draft.includeCrashes), maxChars = 1500) else null
                        }) {
                            Text(if (preview == null) "预览将附带的诊断摘要" else "收起预览", fontSize = 12.sp)
                        }
                        preview?.let { p ->
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f), modifier = Modifier.fillMaxWidth()) {
                                Text(p, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }

                    if (draft.includeDiagnostic || imageUris.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (imageUris.isEmpty()) "截图附件（可选，邮件 App 发送时一并附带）" else "已选 ${imageUris.size}/4 张截图",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (imageUris.isNotEmpty()) {
                                TextButton(onClick = { imageUris = emptyList() }) { Text("清空", fontSize = 12.sp) }
                            }
                            TextButton(
                                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                enabled = imageUris.size < 4,
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("添加截图", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Column {
                    Text("3. 选择发送方式", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("反馈收件邮箱：$AUTHOR_FEEDBACK_EMAIL", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onDirectSend() },
                        enabled = !feedback.sending,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("feedback:directSend"),
                    ) {
                        if (feedback.sending) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("正在发送到作者邮箱…")
                        } else {
                            Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (hasKey) "一键直发到作者邮箱（无需配置邮箱）" else "一键直发到作者邮箱")
                        }
                    }

                    if (!hasKey) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(11.dp)) {
                                Text(
                                    "免登录直发由邮件网关（Web3Forms）承载，App 内无需也不能存放你的邮箱密码或授权码；需先在网页用收件邮箱获取一次免费 Access Key 并填入下方（也可直接用下方四种 100% 免配置方式立即发送）。",
                                    style = MaterialTheme.typography.bodySmall,
                                    lineHeight = 18.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                                    TextButton(onClick = { showKeyEditor = !showKeyEditor }) { Text(if (showKeyEditor) "收起密钥设置" else "填写 Access Key", fontSize = 12.sp) }
                                    TextButton(onClick = {
                                        val ok = ExternalOpen.openUrl(context, WEB3FORMS_HOME_URL)
                                        if (ok) onNotify("在网页输入收件邮箱获取 Key 后填入此处；也可直接点下方 QQ 邮箱/邮件 App 免配置发送")
                                    }) { Text("网页获取 Key", fontSize = 12.sp) }
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (hasKey) "直发密钥已就绪（保存在本机）" else "直发密钥（Access Key）设置",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { showKeyEditor = !showKeyEditor }) { Text(if (showKeyEditor) "收起" else if (hasKey) "更换" else "设置", fontSize = 12.sp) }
                    }
                    if (showKeyEditor) {
                        OutlinedTextField(
                            value = keyInput,
                            onValueChange = { keyInput = it.take(64).trim() },
                            label = { Text("Web3Forms Access Key（UUID）") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (keyInput.isNotBlank() && !FeedbackBuilder.isValidAccessKey(keyInput)) {
                            Text("格式应为 36 位 UUID（例如 xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx）", fontSize = 11.sp, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            OutlinedButton(
                                onClick = { onSaveAccessKey(keyInput); showKeyEditor = false },
                                enabled = keyInput.isBlank() || FeedbackBuilder.isValidAccessKey(keyInput),
                            ) { Text("保存到本机") }
                            TextButton(onClick = {
                                keyInput = ""
                                onSaveAccessKey("")
                                showKeyEditor = false
                            }) { Text("清除本机密钥") }
                        }
                    }

                    feedback.resultMessage?.let { msg ->
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (feedback.resultOk) QmD.okBg() else MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.padding(11.dp), verticalAlignment = Alignment.Top) {
                                if (!feedback.resultOk) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.error)
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    msg,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = if (feedback.resultOk) QmD.ok() else MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("备用发送方式（100% 免密钥，建议直发失败或未配置密钥时直接点这里）：", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = { onEmailApp(imageUris) },
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.fillMaxWidth().testTag("feedback:emailApp"),
                    ) {
                        Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("用本机邮件 App 发送（自动填好收件人与正文）", modifier = Modifier.weight(1f), fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onOpenQqMail() }, shape = RoundedCornerShape(13.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("QQ 邮箱网页版", fontSize = 13.sp)
                        }
                        OutlinedButton(onClick = { onOpenGitHub() }, shape = RoundedCornerShape(13.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("GitHub Issue", fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = {
                        onCopyAll()
                    }, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth().testTag("feedback:copy")) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("复制反馈正文与收件邮箱地址")
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val text = "【收件邮箱】$AUTHOR_FEEDBACK_EMAIL\n\n" +
                                    FeedbackBuilder.buildFullBody(
                                        draft,
                                        BuildConfig.VERSION_NAME,
                                        BuildConfig.VERSION_CODE,
                                        if (draft.includeDiagnostic) diagnosticReportText(draft.includeCrashes) else null,
                                    )
                                ExternalOpen.shareText(
                                    context, text, "分享反馈单（QQ/微信均可粘贴）",
                                    subject = FeedbackBuilder.buildSubject(draft, BuildConfig.VERSION_NAME),
                                ) { onNotify(it) }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("通过 QQ / 微信分享（QQ $AUTHOR_FEEDBACK_QQ）", fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(AUTHOR_FEEDBACK_EMAIL))
                            onNotify("作者邮箱 $AUTHOR_FEEDBACK_EMAIL 已复制，也可加 QQ $AUTHOR_FEEDBACK_QQ")
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text("只复制邮箱地址 / 查看 QQ 号", fontSize = 12.sp)
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        "隐私承诺：反馈只发往作者本人邮箱（2159166257@qq.com）或你主动选择的公开 Issue；不收集通讯录、位置等无关信息，教务密码与学号绝不外发（诊断摘要已脱敏）。",
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
