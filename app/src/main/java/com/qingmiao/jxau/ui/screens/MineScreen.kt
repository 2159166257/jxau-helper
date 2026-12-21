package com.qingmiao.jxau.ui.screens

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.BuildConfig
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.PeriodTime
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmBrand
import com.qingmiao.jxau.ui.theme.heroBrush
import java.time.LocalDate

private data class CampusService(val name: String, val description: String, val url: String, val icon: ImageVector, val tint: Color)

private val campusServices = listOf(
    CampusService("教务系统", "课表 · 成绩 · 选课", "https://jwgl.jxau.edu.cn/", Icons.Rounded.School, Color(0xFF1E9E6A)),
    CampusService("教务处", "通知公告 · 教学安排", "https://jwc.jxau.edu.cn/", Icons.Rounded.Campaign, Color(0xFFD99A2B)),
    CampusService("学校官网", "江农新闻 · 学校概况", "https://www.jxau.edu.cn/", Icons.Rounded.Public, Color(0xFF4C8FD9)),
    CampusService("融合门户", "办事大厅 · 智慧江农", "https://portal.jxau.edu.cn/", Icons.Rounded.Apps, Color(0xFF8A72D6)),
    CampusService("WebVPN", "校外访问校内资源", "https://webvpn.jxau.edu.cn/", Icons.Rounded.Lock, Color(0xFF3AAEA4)),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MineScreen(
    state: PersistedState,
    hasSession: Boolean,
    syncing: Boolean,
    onSync: () -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onSetCurrentWeek: (Int) -> Unit,
    onSetTotalWeeks: (Int) -> Unit,
    onSetDarkMode: (String) -> Unit,
    onSetPeriodTime: (Int, String, String) -> Unit,
    onResetPeriodTimes: () -> Unit,
    onExport: () -> String,
    onImport: (String) -> Boolean,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val currentWeek = DateUtils.currentWeek(state.settings, state.semester.currentWeek)
    var showPeriods by rememberSaveable { mutableStateOf(false) }
    var showLogoutConfirm by rememberSaveable { mutableStateOf(false) }
    var editingPeriod by remember { mutableStateOf<Int?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                    writer.write(onExport())
                } ?: error("无法打开输出文件")
            }.isSuccess
            onNotify(if (ok) "备份已导出，凭据与登录会话不会写入备份" else "导出失败，请重试")
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (text == null) onNotify("读取备份文件失败") else onImport(text)
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "mine_hero") {
                PageHero(
                    title = "我的",
                    subtitle = "账号、课表与成绩数据均保存在这台设备上",
                )
            }
            item(key = "profile") {
                ProfileCard(
                    state = state,
                    hasSession = hasSession,
                    syncing = syncing,
                    onLogin = onLogin,
                    onSync = onSync,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            if (state.warnings.isNotEmpty()) {
                item(key = "warnings") {
                    QmCard(
                        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("同步提示", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                            Spacer(Modifier.height(6.dp))
                            state.warnings.forEach { warning ->
                                Text(
                                    "· $warning",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.padding(vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
            item(key = "semester") {
                QmCard(
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("学期与作息", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    state.semester.termName.ifBlank { DateUtils.semesterLabel(state.semester.currentXq) },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)) {
                                Text(
                                    "第 $currentWeek 周",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        StepperRow(
                            title = "当前教学周",
                            subtitle = "按今天校准，课表与首页同步更新",
                            value = "第 $currentWeek 周",
                            canDecrease = currentWeek > 1,
                            canIncrease = currentWeek < state.settings.totalWeeks,
                            onDecrease = { onSetCurrentWeek(currentWeek - 1) },
                            onIncrease = { onSetCurrentWeek(currentWeek + 1) },
                        )
                        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.24f))
                        StepperRow(
                            title = "学期总周数",
                            subtitle = "决定课表周次选择器的范围",
                            value = "${state.settings.totalWeeks} 周",
                            canDecrease = state.settings.totalWeeks > 1,
                            canIncrease = state.settings.totalWeeks < 30,
                            onDecrease = { onSetTotalWeeks(state.settings.totalWeeks - 1) },
                            onIncrease = { onSetTotalWeeks(state.settings.totalWeeks + 1) },
                        )
                        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.24f))
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showPeriods = true }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f), modifier = Modifier.size(38.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text("上课时间（参考作息）", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(1.dp))
                                Text("12 节课的起止时间，可逐节自定义", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item(key = "appearance") {
                QmCard(
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column {
                        Text("外观主题", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(2.dp))
                        Text("青禾绿日间 / 深林夜间，可跟随系统切换", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("system" to "跟随系统", "light" to "浅色", "dark" to "深色").forEach { (key, label) ->
                                val selected = state.settings.darkMode == key
                                Surface(
                                    onClick = { onSetDarkMode(key) },
                                    shape = RoundedCornerShape(13.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f).height(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item(key = "backup") {
                QmCard(
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column {
                        Text("数据与备份", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(2.dp))
                        Text("课表、成绩、考试与设置可整包导出为 JSON；备份不包含账号密码和登录会话。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { exportLauncher.launch("qingmiao-jxau-backup-${LocalDate.now()}.json") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(46.dp),
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("导出备份", fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(46.dp),
                            ) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("导入备份", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
            item(key = "services_header") {
                Box(Modifier.padding(horizontal = 20.dp).padding(top = 2.dp)) {
                    SectionHeader("校园服务", subtitle = "常用官方入口，一屏直达")
                }
            }
            item(key = "services_grid") {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    campusServices.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { service ->
                                ServiceTile(
                                    service = service,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        runCatching { uriHandler.openUri(service.url) }
                                            .onFailure { onNotify("未找到可用浏览器，无法打开${service.name}") }
                                    },
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            item(key = "about") {
                QmCard(
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("关于青苗校园", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text("v${BuildConfig.VERSION_NAME}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(
                            "延续 qingmiao-campus 初版的想法，为江西农业大学重新打造的原生 Android 校园助手。课表、成绩与考试安排由本机直连学校教务系统获取，不经过第三方服务器；非学校官方应用。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 19.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Kotlin · Jetpack Compose · 本地优先",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            item(key = "logout") {
                OutlinedButton(
                    onClick = { showLogoutConfirm = true },
                    shape = RoundedCornerShape(15.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(if (state.isDemo) "清除演示数据并返回欢迎页" else "退出登录并清除本机数据", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showPeriods) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPeriods = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("上课时间（参考作息）", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(3.dp))
                        Text("默认时间仅供参考，请按实际课表调整；点击任意节次即可编辑。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
                    }
                    TextButton(onClick = onResetPeriodTimes) { Text("恢复默认", fontSize = 12.sp) }
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 470.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(state.settings.periodTimes) { index, period ->
                        Surface(
                            onClick = { editingPeriod = index },
                            shape = RoundedCornerShape(15.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(32.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("${index + 1}", color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.width(11.dp))
                                Text("第 ${index + 1} 节", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                Text("${period.start} – ${period.end}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Rounded.Edit, contentDescription = "编辑", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    val editIndex = editingPeriod
    if (editIndex != null) {
        val period = state.settings.periodTimes.getOrNull(editIndex)
        if (period != null) {
            PeriodEditDialog(
                index = editIndex,
                initial = period,
                onDismiss = { editingPeriod = null },
                onSave = { start, end ->
                    onSetPeriodTime(editIndex, start, end)
                    editingPeriod = null
                },
            )
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            icon = { Icon(Icons.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(if (state.isDemo) "退出演示模式？" else "清除本机数据并退出？") },
            text = {
                Text(
                    if (state.isDemo) "将返回欢迎页并清除本机演示数据。"
                    else "将删除本机保存的课表、成绩、考试、账号与加密凭据，操作不可撤销。如有需要，请先导出备份。",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    },
                ) { Text(if (state.isDemo) "退出演示" else "清除并退出", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showLogoutConfirm = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun ProfileCard(
    state: PersistedState,
    hasSession: Boolean,
    syncing: Boolean,
    onLogin: () -> Unit,
    onSync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = state.profile
    val initial = profile.displayName.firstOrNull()?.toString() ?: "农"
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(heroBrush())
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.18f), contentColor = Color.White, modifier = Modifier.size(58.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(initial, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(profile.displayName, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (state.isDemo) QmBrand.Gold.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.15f),
                    ) {
                        Text(
                            when {
                                state.isDemo -> "演示模式"
                                hasSession -> "已连接教务"
                                else -> "待登录教务"
                            },
                            color = if (state.isDemo) QmBrand.Gold else Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                val line = listOf(profile.studentId, profile.className).filter { it.isNotBlank() }.joinToString(" · ")
                if (line.isNotBlank()) {
                    Text(line, color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val sub = listOf(profile.college, profile.major).filter { it.isNotBlank() }.distinct().joinToString(" · ")
                if (sub.isNotBlank() && sub != profile.className) {
                    Spacer(Modifier.height(2.dp))
                    Text(sub, color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = if (state.isDemo || !hasSession) onLogin else onSync,
            enabled = !syncing,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = QmBrand.DeepGreen),
            modifier = Modifier.fillMaxWidth().height(46.dp),
        ) {
            if (syncing) {
                CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp, color = QmBrand.DeepGreen)
                Spacer(Modifier.width(8.dp))
                Text("正在同步教务数据…", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            } else {
                Icon(
                    when {
                        state.isDemo || !hasSession -> Icons.Rounded.School
                        else -> Icons.Rounded.CloudDone
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    when {
                        state.isDemo -> "登录教务 · 同步真实课表"
                        !hasSession -> "登录教务账号"
                        else -> "立即同步教务数据"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            when {
                state.isDemo -> "当前为离线示例数据，所有姓名、课程、成绩均为虚构"
                state.lastSyncAt > 0 -> "最近同步 ${DateUtils.formatTimestampFull(state.lastSyncAt)} · 共 ${state.courses.size} 条课程、${state.grades.size} 条成绩、${state.exams.size} 场考试"
                else -> "登录后自动同步当前学期课表、成绩与考试安排"
            },
            color = Color.White.copy(alpha = 0.68f),
            fontSize = 10.5.sp,
            lineHeight = 15.sp,
        )
    }
}

@Composable
private fun StepperRow(
    title: String,
    subtitle: String,
    value: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(34.dp), onClick = onDecrease, enabled = canDecrease) {
            Box(contentAlignment = Alignment.Center) {
                Text("−", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (canDecrease) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            }
        }
        Text(value, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.width(68.dp))
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(34.dp), onClick = onIncrease, enabled = canIncrease) {
            Box(contentAlignment = Alignment.Center) {
                Text("+", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (canIncrease) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
private fun ServiceTile(service: CampusService, modifier: Modifier = Modifier, onClick: () -> Unit) {
    QmCard(
        modifier = modifier,
        shape = RoundedCornerShape(19.dp),
        contentPadding = PaddingValues(13.dp),
        onClick = onClick,
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(13.dp), color = service.tint.copy(alpha = 0.14f), modifier = Modifier.size(38.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(service.icon, contentDescription = null, tint = service.tint, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(service.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(service.description, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PeriodEditDialog(index: Int, initial: PeriodTime, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var start by remember { mutableStateOf(initial.start) }
    var end by remember { mutableStateOf(initial.end) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑第 ${index + 1} 节") },
        text = {
            Column {
                Text("使用 24 小时制 HH:mm，例如 08:00。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = start,
                        onValueChange = { start = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5); error = null },
                        label = { Text("开始时间") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = { end = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5); error = null },
                        label = { Text("结束时间") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val startMin = DateUtils.parseMinutes(start)
                    val endMin = DateUtils.parseMinutes(end)
                    when {
                        startMin == null || endMin == null -> error = "时间格式应为 HH:mm，例如 08:00"
                        startMin >= endMin -> error = "结束时间需要晚于开始时间"
                        else -> onSave(formatTime(startMin), formatTime(endMin))
                    }
                },
            ) { Text("保存", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

private fun formatTime(minutes: Int): String = String.format(java.util.Locale.US, "%02d:%02d", minutes / 60, minutes % 60)
