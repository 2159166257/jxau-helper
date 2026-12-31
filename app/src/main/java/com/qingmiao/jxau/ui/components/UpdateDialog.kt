package com.qingmiao.jxau.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qingmiao.jxau.BuildConfig
import com.qingmiao.jxau.data.UpdateUiState

/**
 * 全局新版本更新弹窗：进入 App 或回前台且距上次检查超过间隔时自动检测，发现新版本后弹出。
 * 覆盖欢迎页 / 登录页 / 首页等所有路由；下载与校验在 ViewModel 中进行，关闭弹窗不中断下载。
 * 「跳过此版本」持久化记录被跳过的版本，自动检查不再弹窗打扰，手动检查仍可查看与下载。
 */
@Composable
fun UpdateDialog(
    update: UpdateUiState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onSkip: () -> Unit = {},
) {
    val m = update.manifest ?: return
    if (!update.newer) return
    val sizeText = if (m.size > 0L) String.format("%.2f MB", m.size / 1048576.0) else "未知"
    val cleanedNotes = m.notes.asSequence()
        .map { it.replace(Regex("^#{1,6}\\s*"), "").replace("**", "").replace("`", "").trim() }
        .filter { it.isNotBlank() && !it.startsWith("```") }
        .take(8)
        .toList()

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("update:dialog"),
        icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Text(
                "发现新版本 v${m.versionName}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "当前版本 v${BuildConfig.VERSION_NAME} · 安装包 $sizeText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (m.sha256.isNotBlank()) "内置下载将自动校验 SHA-256 与签名一致性" else "将使用系统包管理器校验安装包签名",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (cleanedNotes.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("更新内容", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    cleanedNotes.forEach { line ->
                        val item = line.removePrefix("- ").removePrefix("* ").removePrefix("• ").trim()
                        Text(
                            "• $item",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = MaterialTheme.typography.bodyMedium.lineHeight,
                        )
                    }
                }
                if (update.downloading) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { update.progress.coerceIn(0, 100) / 100f },
                        modifier = Modifier.fillMaxWidth().testTag("update:progress"),
                    )
                    Text(
                        "正在下载并校验 ${update.progress}%（可点「后台下载」继续使用 App）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (update.downloadedApk != null && !update.downloading) {
                    Text(
                        "安装包已下载并通过校验，点击下方「立即安装」继续。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
                update.message?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (update.downloadedApk != null) onInstall() else onDownload() },
                enabled = !update.downloading && (update.downloadedApk != null || m.sha256.isNotBlank()),
                modifier = Modifier.testTag(if (update.downloadedApk != null) "update:install" else "update:download"),
            ) {
                Text(
                    when {
                        update.downloading -> "下载中…"
                        update.downloadedApk != null -> "立即安装"
                        update.message?.startsWith("下载失败") == true -> "重试下载"
                        else -> "立即更新"
                    }
                )
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!update.downloading && update.downloadedApk == null) {
                    TextButton(onClick = onSkip, modifier = Modifier.testTag("update:skip")) {
                        Text("跳过此版本", style = MaterialTheme.typography.bodySmall)
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("update:later")) {
                    Text(if (update.downloading) "后台下载" else "稍后再说")
                }
            }
        },
    )
}
