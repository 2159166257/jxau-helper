package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qingmiao.jxau.data.BackupSnapshot
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.backupTriggerLabel
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground

@Composable
fun BackupManagerScreen(
    loadBackups: () -> List<BackupSnapshot>,
    onCreate: () -> Unit,
    onRestore: (BackupSnapshot) -> Unit,
    onDelete: (BackupSnapshot) -> Unit,
    restoreDiff: (BackupSnapshot) -> String = { "" },
    onDismiss: () -> Unit,
) {
    var refresh by remember { mutableIntStateOf(0) }
    val snapshots = remember(refresh) { loadBackups() }
    var pendingRestore by remember { mutableStateOf<BackupSnapshot?>(null) }
    val diffText = remember(pendingRestore) { pendingRestore?.let(restoreDiff).orEmpty() }
    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero("备份管理", "自动保留最近 3 份每日/同步快照；恢复前会再保留一份保护快照", onBack = onDismiss)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
            Button(onClick = { onCreate(); refresh++ }, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("立即创建手动快照", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(13.dp))
            if (snapshots.isEmpty()) QmCard(Modifier.fillMaxWidth()) { Text("还没有快照。修改课表、账单或待办后会自动生成；也可以点上方按钮立即备份。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            snapshots.forEach { snap ->
                QmCard(Modifier.fillMaxWidth().padding(bottom = 9.dp), contentPadding = PaddingValues(14.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(12.dp), color = if (snap.isAuto) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(38.dp)) { androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.History, null, tint = if (snap.isAuto) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary) } }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) { Text(backupTriggerLabel(snap.trigger), style = MaterialTheme.typography.titleSmall); Spacer(Modifier.width(6.dp)); Pill(if (snap.isAuto) "自动" else "手动/保护", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant) }
                                Text(DateUtils.formatTimestampFull(snap.createdAt) + " · v" + snap.appVersion.ifBlank { "—" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                        Text("${snap.courses} 门课程 · ${snap.grades} 条成绩 · ${snap.ledger} 笔账单 · ${snap.todos} 条待办 · ${snap.size / 1024} KB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = { onDelete(snap); refresh++ }) { Icon(Icons.Rounded.Delete, "删除快照", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                            Spacer(Modifier.width(4.dp))
                            TextButton(onClick = { pendingRestore = snap }) { Icon(Icons.Rounded.Restore, null, Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("恢复此快照") }
                        }
                    }
                }
            }
            Text("自动快照保存在应用私有目录，不占用公共存储；退出登录/清除本机数据时会一并清除。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp, bottom = 22.dp))
        }
    }
    val pending = pendingRestore
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("恢复到此快照？") },
            text = {
                Column {
                    Text("将用 ${DateUtils.formatTimestampFull(pending.createdAt)} 的「${backupTriggerLabel(pending.trigger)}」覆盖当前数据。恢复前会自动保留当前状态到「恢复前保护」快照。")
                    if (diffText.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text("数据差异", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(diffText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { onRestore(pending); pendingRestore = null; refresh++; onDismiss() }) { Text("恢复", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("取消") } },
        )
    }
}

/** 口令加密备份导出/导入对话框：口令至少 6 位，错误口令不会破坏现有数据。 */
@Composable
fun EncryptedBackupDialog(
    mode: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val isExport = mode == "export"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isExport) "导出加密备份" else "导入加密备份") },
        text = {
            Column {
                Text(
                    text = if (isExport) "用口令加密当前数据（PBKDF2 + AES-256-GCM），请妥善保存口令，遗失后无法找回。" else "输入导出时使用的口令以解密并导入备份。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = password, onValueChange = { password = it; error = null }, label = { Text("备份口令") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                if (isExport) {
                    OutlinedTextField(value = confirm, onValueChange = { confirm = it; error = null }, label = { Text("确认口令") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    password.length < 6 -> error = "口令至少 6 位"
                    isExport && password != confirm -> error = "两次输入的口令不一致"
                    else -> onSubmit(password)
                }
            }) { Text("确定", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
