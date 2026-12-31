package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.SyncStatusStore
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground

/** 后台同步诊断 + 凭证门面统一入口：让用户看到每条数据源的真实状态与失败原因。 */
@Composable
fun DiagnosticsScreen(
    sources: List<com.qingmiao.jxau.data.SyncSourceStatus>,
    secureSessions: Map<String, Boolean>,
    onRefresh: () -> Unit,
    onClearSession: (String) -> Unit,
    onClearAllSessions: () -> Unit,
    onDismiss: () -> Unit,
    onOpenPrivacy: () -> Unit = {},
    crashLogs: List<com.qingmiao.jxau.data.CrashLogBuffer.CrashEntry> = emptyList(),
    driftRecords: List<com.qingmiao.jxau.data.DriftRecord> = emptyList(),
    onExportDiagnostic: () -> Unit = {},
    onClearCrashLogs: () -> Unit = {},
    onOpenFeedback: () -> Unit = {},
) {
    var refresh by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero("同步诊断", "查看各数据源最近一次成功/失败时间与原因，并统一管理本机登录凭据", onBack = onDismiss)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onRefresh(); refresh++ },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("刷新状态")
                }
                Button(
                    onClick = { onClearAllSessions(); onRefresh(); refresh++ },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Shield, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("清除全部登录")
                }
            }
            Spacer(Modifier.height(16.dp))
            SectionHeader("后台数据源", subtitle = "每 6 小时自动同步一次，网络异常时保留旧数据")
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenFeedback,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("把问题反馈给作者（邮箱 2159166257@qq.com）")
            }
            Spacer(Modifier.height(8.dp))
            val display = remember(sources, refresh) { sources }
            if (display.isEmpty()) {
                QmCard(Modifier.fillMaxWidth()) {
                    Text("暂无后台运行记录，等待下一次同步或手动同步后即可查看。", color = QmD.sub())
                }
            }
            display.forEach { item ->
                val badgeColor = when {
                    item.upstreamChanged -> QmD.warn()
                    item.lastError.isBlank() -> QmD.accent()
                    else -> QmD.danger()
                }
                val badgeBg = when {
                    item.upstreamChanged -> QmD.warnBg()
                    item.lastError.isBlank() -> QmD.accentBg()
                    else -> QmD.dangerBg()
                }
                QmCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = badgeBg,
                            modifier = Modifier.size(36.dp),
                        ) {
                            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    if (item.lastError.isBlank() && !item.upstreamChanged) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    null,
                                    tint = badgeColor,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.label.ifBlank { SyncStatusStore.DEFAULT_LABELS[item.key] ?: item.key }, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                            val last = if (item.lastSuccessAt > 0L) DateUtils.formatTimestampFull(item.lastSuccessAt) else "尚未成功"
                            Text("最近成功：$last", style = MaterialTheme.typography.bodySmall, color = QmD.sub())
                        }
                        Pill(
                            if (item.upstreamChanged) "上游异常·缓存兜底" else if (item.lastError.isBlank()) "正常" else "有失败",
                            badgeBg,
                            badgeColor,
                        )
                    }
                    if (item.upstreamChanged) {
                        Spacer(Modifier.height(8.dp))
                        Text("已自动回退到上次加密缓存的课表/成绩/考试，旧数据不会被清空；如学校已大范围调课可稍后重新同步。", style = MaterialTheme.typography.bodySmall, color = QmD.warn(), lineHeight = 18.sp)
                    }
                    if (item.lastError.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("失败原因：${item.lastError}", style = MaterialTheme.typography.bodySmall, color = badgeColor)
                        Text("尝试 ${item.attempts} 次 · 失败 ${item.failures} 次 · 最近检查 ${DateUtils.formatTimestampFull(item.lastAttemptAt)}", style = MaterialTheme.typography.labelSmall, color = QmD.sub())
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            QmCard(
                Modifier.fillMaxWidth().clickable(onClick = onOpenPrivacy),
                contentPadding = PaddingValues(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shield, null, tint = QmD.accent(), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("隐私自检中心", fontWeight = FontWeight.SemiBold, color = QmD.ink())
                        Text("检查加密落盘、云备份隔离与一键清理缓存/旧备份", style = MaterialTheme.typography.bodySmall, color = QmD.sub())
                    }
                    Text("›", color = QmD.accent(), fontWeight = FontWeight.Bold)
                }
            }
            if (driftRecords.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                SectionHeader("上游协议漂移预警", subtitle = "连续失败 ≥2 次或检测到结构变化，优先怀疑上游接口调整")
                Spacer(Modifier.height(8.dp))
                driftRecords.forEach { d ->
                    QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${d.label} · ${d.endpoint}", style = MaterialTheme.typography.titleSmall, color = QmD.ink())
                            Pill("连续失败 ${d.consecutiveFailures}", QmD.dangerBg(), QmD.danger())
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("结构指纹：${d.structureHash.ifBlank { "未知" }} · 最近检查 ${DateUtils.formatTimestampFull(d.lastCheckedAt)}", style = MaterialTheme.typography.labelSmall, color = QmD.sub())
                        Text(d.lastError, style = MaterialTheme.typography.bodySmall, color = QmD.warn())
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            SectionHeader("异常日志与诊断导出", subtitle = "最近 ${crashLogs.size} 条脱敏异常；不含 Cookie、密码、token、学号与手机号")
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onExportDiagnostic,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("导出脱敏诊断")
                }
                OutlinedButton(
                    onClick = onClearCrashLogs,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("清空日志")
                }
            }
            Spacer(Modifier.height(8.dp))
            QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                if (crashLogs.isEmpty()) {
                    Text("暂无异常记录，运行状态良好。", style = MaterialTheme.typography.bodySmall, color = QmD.sub())
                } else {
                    crashLogs.takeLast(8).asReversed().forEach { e ->
                        Text(
                            "[${e.level}] ${DateUtils.formatTimestampFull(e.at)} · ${e.source}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (e.level == "FATAL") QmD.danger() else QmD.warn(),
                        )
                        Text(e.message, style = MaterialTheme.typography.bodySmall, color = QmD.ink(), maxLines = 2)
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            SectionHeader("本机登录凭据", subtitle = "使用 Android Keystore 加密保存；清除后需重新登录对应服务")
            Spacer(Modifier.height(8.dp))
            QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 4.dp, horizontal = 14.dp)) {
                secureSessions.forEach { (name, saved) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                            Text(if (saved) "已加密保存" else "未保存", style = MaterialTheme.typography.bodySmall, color = QmD.sub())
                        }
                        if (saved) {
                            TextButton(onClick = { onClearSession(name); onRefresh(); refresh++ }) { Text("清除", color = QmD.danger()) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("说明：同步状态与失败原因仅保存在本机，不随备份导出；明文 HTTP 的服务（如电费查询）请勿在不可信网络下使用。", style = MaterialTheme.typography.labelSmall, color = QmD.sub(), modifier = Modifier.padding(bottom = 24.dp))
        }
    }
}
