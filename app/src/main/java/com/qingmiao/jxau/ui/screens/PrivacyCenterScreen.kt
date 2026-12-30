package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.PrivacyAuditReport
import com.qingmiao.jxau.data.PrivacyCenter
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground

/** 隐私自检中心：存储加密状态、云备份隔离、备份明文扫描、凭据门面与一键清理。 */
@Composable
fun PrivacyCenterScreen(
    report: PrivacyAuditReport?,
    busy: Boolean,
    onRefresh: () -> Unit,
    onCleanCacheAndBackups: () -> Unit,
    onMigrateEncryption: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onClearAllSessions: () -> Unit,
    onExportReport: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmClean by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    var confirmMigrate by remember { mutableStateOf(false) }
    if (report == null && !busy) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onRefresh() }
    }

    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero("隐私自检中心", "所有检查与清理均在本机执行，不上传任何数据", onBack = onDismiss)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(56.dp), strokeWidth = 4.dp)
                        } else {
                            val color = when {
                                (report?.score ?: 0) >= 90 -> QmD.ok()
                                (report?.score ?: 0) >= 70 -> QmD.warn()
                                else -> QmD.danger()
                            }
                            Surface(shape = RoundedCornerShape(32.dp), color = color.copy(alpha = 0.14f), modifier = Modifier.size(56.dp)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("${report?.score ?: "--"}", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = color)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("本机隐私防护评分", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = QmD.ink())
                        Spacer(Modifier.height(4.dp))
                        Text(
                            report?.let {
                                "Keystore 加密 · 云备份隔离 · 凭据门面 ${it.storedSessionCount} 项 · 备份 ${it.backupsTotal} 份"
                            } ?: "正在扫描本机存储与备份状态…",
                            style = MaterialTheme.typography.bodySmall,
                            color = QmD.sub(),
                            lineHeight = 18.sp,
                        )
                        if (report != null) {
                            Spacer(Modifier.height(4.dp))
                            Text("检查时间 ${DateUtils.formatTimestampFull(report.lastCheckedAt)}", style = MaterialTheme.typography.labelSmall, color = QmD.faint())
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onRefresh, enabled = !busy, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("重新自检", fontSize = 12.5.sp)
                    }
                    Button(onClick = onExportReport, enabled = report != null, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.Shield, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("分享自检报告", fontSize = 12.5.sp)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            SectionHeader("合规自检明细", subtitle = "存储加密、备份隔离与敏感信息保护逐项核验")
            Spacer(Modifier.height(8.dp))
            val items = report?.items.orEmpty()
            if (items.isEmpty() && !busy) {
                QmCard(Modifier.fillMaxWidth()) { Text("尚未生成自检结果，点击上方「重新自检」。", color = QmD.sub()) }
            }
            items.forEach { item ->
                val pass = item.status == "PASS"
                QmCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            if (pass) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (pass) QmD.ok() else QmD.warn(),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.title, fontWeight = FontWeight.SemiBold, color = QmD.ink(), modifier = Modifier.weight(1f))
                                Pill(if (pass) "通过" else "待优化", if (pass) QmD.okBg() else QmD.warnBg(), if (pass) QmD.ok() else QmD.warn())
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(item.detail, style = MaterialTheme.typography.bodySmall, color = QmD.sub(), lineHeight = 18.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            SectionHeader("存储占用与一键清理", subtitle = "网页缓存（H5 门户、学习通等）累计约 ${PrivacyCenter.formatBytes(report?.cacheBytes ?: 0L)}")
            Spacer(Modifier.height(8.dp))
            QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column {
                    Text("清理网页缓存与过期自动备份", fontWeight = FontWeight.SemiBold, color = QmD.ink(), fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "删除内置浏览器缓存与 90 天前的自动快照；完整保留全部手动备份，不删除课表与成绩。",
                        style = MaterialTheme.typography.bodySmall, color = QmD.sub(), lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { confirmClean = true },
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("清理缓存与旧备份", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { confirmLogout = true },
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = QmD.danger()),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("清除全部登录态", fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (report?.hasLegacyPlaintext == true) {
                        OutlinedButton(
                            onClick = { confirmMigrate = true },
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("一键加密迁移明文快照与备份", fontSize = 12.5.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (report?.accessibilityEnabled == true) {
                        OutlinedButton(onClick = onOpenAccessibilitySettings, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Settings, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("无障碍服务已开启 · 前往系统设置关闭", fontSize = 12.5.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedButton(onClick = onOpenDiagnostics, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("进入同步诊断与上游异常详情", fontSize = 12.5.sp)
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (confirmClean) {
        AlertDialog(
            onDismissRequest = { confirmClean = false },
            title = { Text("清理缓存与旧备份？") },
            text = { Text("将清理内置 WebView 缓存、90 天前的历史快照和多余的自动备份，并重新以 Keystore 加密方式写入当前快照。此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = { confirmClean = false; onCleanCacheAndBackups() }) { Text("确认清理") }
            },
            dismissButton = { TextButton(onClick = { confirmClean = false }) { Text("取消") } },
        )
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("清除全部登录态？") },
            text = { Text("将删除本机保存的教务 Cookie/密码、学习通 Cookie 和 U净会话。课表、成绩等已同步数据会保留，下次同步需重新登录。") },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; onClearAllSessions() }) { Text("确认清除", color = QmD.danger()) }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("取消") } },
        )
    }
    if (confirmMigrate) {
        AlertDialog(
            onDismissRequest = { confirmMigrate = false },
            title = { Text("一键加密迁移？") },
            text = { Text("将旧版明文快照与备份逐一使用 Android Keystore AES-256-GCM 重新加密；若 Keystore 不可用会保留原数据并提示失败，不会静默落明文。") },
            confirmButton = {
                TextButton(onClick = { confirmMigrate = false; onMigrateEncryption() }) { Text("开始迁移") }
            },
            dismissButton = { TextButton(onClick = { confirmMigrate = false }) { Text("取消") } },
        )
    }
}
