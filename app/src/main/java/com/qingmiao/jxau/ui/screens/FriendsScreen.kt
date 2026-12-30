package com.qingmiao.jxau.ui.screens

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.SharePayload
import com.qingmiao.jxau.data.TimetableShare
import com.qingmiao.jxau.data.commonFreeSlots
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import org.json.JSONArray
import org.json.JSONObject
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground

private fun decodeFriendText(text: String): SharePayload {
    val t = text.trim()
    if (t.startsWith(TimetableShare.PREFIX)) return TimetableShare.decode(t)
    val o = JSONObject(t)
    val arr = o.optJSONArray("courses") ?: throw IllegalArgumentException("文件中没有 courses 列表")
    val list = mutableListOf<Course>()
    for (i in 0 until arr.length()) list += Course.fromJson(arr.getJSONObject(i))
    return SharePayload(o.optString("name").ifBlank { "好友" }.take(20), list.take(200))
}

@Composable
fun FriendsScreen(
    state: PersistedState,
    onImport: (SharePayload) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
    notify: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var codeText by rememberSaveable { mutableStateOf("") }
    var selectedFriendId by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val week = DateUtils.currentWeek(state.settings, state.semester.currentWeek)

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                val root = JSONObject().put("v", 1).put("name", state.profile.preferredName)
                    .put("courses", JSONArray().also { a -> state.courses.forEach { a.put(it.toJson()) } })
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(root.toString(2)) } ?: error("no stream")
            }.isSuccess
            notify(if (ok) "好友课表文件已导出" else "导出好友课表失败")
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                onImport(decodeFriendText(text))
                error = null
            }.onFailure { error = it.message ?: "好友课表文件读取失败" }
        }
    }

    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero("好友课表", "分享课表，自动寻找共同空闲时间 · 第 $week 周", onBack = onDismiss)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(42.dp)) {
                            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Group, null, tint = MaterialTheme.colorScheme.primary) }
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) { Text("分享我的课表", style = MaterialTheme.typography.titleMedium); Text("只包含昵称与 ${state.courses.size} 门课程，不含成绩、学号或账单", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Button(onClick = {
                            val code = TimetableShare.encode(state.profile.preferredName, state.courses)
                            clipboard.nativeClipboard.setPrimaryClip(android.content.ClipData.newPlainText("好友课表分享码", code))
                            notify("好友课表分享码已复制，发给好友即可")
                        }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("复制分享码") }
                        OutlinedButton(onClick = { exportLauncher.launch("hamburger-friend-${state.profile.preferredName}.json") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.FileUpload, null, Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("导出文件") }
                    }
                }
            }
            Spacer(Modifier.height(13.dp))
            SectionHeader("导入好友课表", subtitle = "粘贴分享码，或导入好友发来的 JSON 文件")
            QmCard(Modifier.fillMaxWidth()) {
                Column {
                    OutlinedTextField(value = codeText, onValueChange = { codeText = it.take(300000); error = null }, label = { Text("好友分享码 HM1-…") }, minLines = 2, maxLines = 3, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    if (error != null) { Spacer(Modifier.height(6.dp)); Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Button(onClick = {
                            runCatching { decodeFriendText(codeText).also { onImport(it); codeText = "" } }.onFailure { error = it.message ?: "分享码无效" }
                        }, enabled = codeText.isNotBlank(), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Text("导入分享码") }
                        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.FileDownload, null, Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("选择文件") }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            SectionHeader("我的好友", subtitle = if (state.friends.isEmpty()) "还没有好友课表" else "共 ${state.friends.size} 位 · 点击选择查看共同空闲")
            if (state.friends.isEmpty()) {
                QmCard(Modifier.fillMaxWidth()) { Text("把上面的分享码发给同学，或者粘贴同学发来的分享码即可开始对比课表。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp)) }
            } else {
                state.friends.forEach { friend ->
                    val selected = friend.id == selectedFriendId
                    QmCard(Modifier.fillMaxWidth().padding(bottom = 9.dp), color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f) else MaterialTheme.colorScheme.surface, onClick = { selectedFriendId = if (selected) null else friend.id }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp)) { androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(friend.name.take(1), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold) } }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) { Text(friend.name, style = MaterialTheme.typography.titleMedium); Text("${friend.courses.size} 门课程 · ${DateUtils.formatTimestamp(friend.createdAt)} 导入", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            if (selected) Pill("正在对比", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                            IconButton(onClick = { onDelete(friend.id); if (selected) selectedFriendId = null }) { Icon(Icons.Rounded.Delete, "删除好友", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
            val selected = state.friends.firstOrNull { it.id == selectedFriendId }
            if (selected != null) {
                Spacer(Modifier.height(8.dp))
                SectionHeader("我和 ${selected.name} 的共同空闲", subtitle = "第 $week 周 · 仅统计双方都无课的连续时段（≥2 节）")
                val slots = remember(state.courses, selected.courses, week, state.settings.periodTimes) { commonFreeSlots(state.courses, selected.courses, week, state.settings.periodTimes) }
                if (slots.isEmpty()) QmCard(Modifier.fillMaxWidth()) { Text("本周双方课表排得比较满，没有连续两节以上的共同空闲。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                else QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        slots.forEach { s ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(52.dp)) { Text(DateUtils.weekdayFull(s.day), color = MaterialTheme.colorScheme.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                                Spacer(Modifier.width(10.dp))
                                Column { Text("第 ${s.start}-${s.end} 节 · 连续 ${s.end - s.start + 1} 节", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold); Text("${s.startTime} – ${s.endTime}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
