package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.qingmiao.jxau.data.ConflictChoice
import com.qingmiao.jxau.data.MergeConflict
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.theme.QmD

/** 三方合并冲突解决弹窗：逐项选择保留本地、采用新数据或两者保留。 */
@Composable
fun MergeConflictDialog(
    sourceLabel: String,
    conflicts: List<MergeConflict>,
    onConfirm: (Map<String, ConflictChoice>) -> Unit,
    onOverwrite: () -> Unit,
    onDismiss: () -> Unit,
) {
    val choices = remember { mutableStateMapOf<String, ConflictChoice>().apply { conflicts.forEach { put(it.key, ConflictChoice.KEEP_LOCAL) } } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("发现 ${conflicts.size} 项数据冲突", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "本机与「$sourceLabel」中存在同一项的不同修改。默认保留本机版本；也可一键全部采用新数据，或逐项选择。",
                    style = MaterialTheme.typography.bodySmall,
                    color = QmD.sub(),
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { conflicts.forEach { choices[it.key] = ConflictChoice.KEEP_LOCAL } }, shape = RoundedCornerShape(12.dp)) {
                        Text("全选本地", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(onClick = { conflicts.forEach { choices[it.key] = ConflictChoice.USE_REMOTE } }, shape = RoundedCornerShape(12.dp)) {
                        Text("全选远端", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(onClick = { conflicts.forEach { choices[it.key] = ConflictChoice.KEEP_BOTH } }, shape = RoundedCornerShape(12.dp)) {
                        Text("全部保留", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(12.dp))
                conflicts.forEach { c ->
                    Column(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    ) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Pill(c.category, QmD.accentBg(), QmD.accent())
                            Spacer(Modifier.width(8.dp))
                            Text(c.label, fontWeight = FontWeight.SemiBold, color = QmD.ink(), modifier = Modifier.weight(1f, fill = false))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("本地：${c.localSummary}", style = MaterialTheme.typography.bodySmall, color = QmD.sub())
                        Text("新数据：${c.remoteSummary}", style = MaterialTheme.typography.bodySmall, color = QmD.sub())
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val selected = choices[c.key] ?: ConflictChoice.KEEP_LOCAL
                            listOf(
                                ConflictChoice.KEEP_LOCAL to "保留本地",
                                ConflictChoice.USE_REMOTE to "采用新数据",
                                ConflictChoice.KEEP_BOTH to "两者保留",
                            ).forEach { (opt, label) ->
                                if (selected == opt) {
                                    Button(onClick = { choices[c.key] = opt }, shape = RoundedCornerShape(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                    }
                                } else {
                                    OutlinedButton(onClick = { choices[c.key] = opt }, shape = RoundedCornerShape(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(choices.toMap()) }) { Text("按选择合并", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onOverwrite) { Text("直接覆盖") }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}
