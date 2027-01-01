package com.qingmiao.jxau.ui.screens

import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.BuildConfig
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.ALERT_KIND_LABELS
import com.qingmiao.jxau.data.CampusServiceEntry
import com.qingmiao.jxau.data.DEFAULT_ALERT_KINDS
import com.qingmiao.jxau.data.PeriodTime
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.StudentProfile
import com.qingmiao.jxau.data.UpdateUiState
import com.qingmiao.jxau.data.animePaletteOf
import com.qingmiao.jxau.data.ANIME_STICKERS
import com.qingmiao.jxau.data.animeCharacterKey
import com.qingmiao.jxau.data.animeCharacterLabel
import com.qingmiao.jxau.data.animeDefaultMascotForSeries
import com.qingmiao.jxau.ui.components.RimuruSticker
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground
import com.qingmiao.jxau.ui.theme.QmMono
import java.time.LocalDate
import java.io.ByteArrayOutputStream

private data class CampusService(val name: String, val description: String, val url: String, val icon: ImageVector, val tint: Color, val iconKey: String, val tintKey: String)

private val campusServices = listOf(
    CampusService("教务系统", "课表 · 成绩 · 选课", "https://jwgl.jxau.edu.cn/", Icons.Rounded.School, Color(0xFF1E9E6A), "school", "accent"),
    CampusService("教务处", "通知公告 · 教学安排", "https://jwc.jxau.edu.cn/", Icons.Rounded.Campaign, Color(0xFFD99A2B), "menu", "blue"),
    CampusService("学校官网", "江农新闻 · 学校概况", "https://www.jxau.edu.cn/", Icons.Rounded.Public, Color(0xFF4C8FD9), "language", "green"),
    CampusService("融合门户", "办事大厅 · 智慧江农", "https://portal.jxau.edu.cn/", Icons.Rounded.Apps, Color(0xFF8A72D6), "dashboard", "orange"),
    CampusService("WebVPN", "校外访问校内资源", "https://webvpnnew.jxau.edu.cn/", Icons.Rounded.Lock, Color(0xFF3AAEA4), "vpn", "gold"),
    CampusService("图书馆", "借阅 · 座位预约 · 电子资源", "https://lib.jxau.edu.cn/", Icons.Rounded.School, Color(0xFF2D8F6B), "book", "pink"),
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
    onExportZip: () -> ByteArray,
    onImport: (String) -> Boolean,
    onImportZip: (ByteArray) -> Boolean,
    onNotify: (String) -> Unit,
    onOpenBackup: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenFeedback: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onSyncCalendar: () -> Unit = {},
    onOpenEncryptedBackup: (String, String?) -> Unit,
    onSetAccent: (String) -> Unit,
    onOpenAnimeTheme: () -> Unit = {},
    onSaveCustomServices: (List<CampusServiceEntry>) -> Unit = {},
    onResetCustomServices: () -> Unit = {},
    onSetAlertKind: (String, Boolean) -> Unit = { _, _ -> },
    onSetQuietHours: (Int, Int) -> Unit = { _, _ -> },
    onSetClassBeforeMinutes: (Int) -> Unit = {},
    onSetBackupReminderDays: (Int) -> Unit = {},
    onSetParcelReminderHours: (Int) -> Unit = {},
    onSetMorningBriefHour: (Int) -> Unit = {},
    onTestMorningBriefing: ((String) -> Unit) -> Unit = {},
    onMoveNavTab: (Int, Int) -> Unit,
    onResetNavOrder: () -> Unit,
    onCheckUpdate: () -> Unit,
    onSetUpdateUrl: (String) -> Unit,
    onSetAutoUpdate: (Boolean) -> Unit,
    onSkipUpdate: () -> Unit,
    onUnskipUpdate: () -> Unit = {},
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onSetBackgroundSync: (Boolean) -> Unit,
    onExportIcs: () -> Unit,
    update: UpdateUiState,
    onSaveProfile: (StudentProfile, String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val currentWeek = DateUtils.currentWeek(state.settings, state.semester.currentWeek)
    var showPeriods by rememberSaveable { mutableStateOf(false) }
    var showLogoutConfirm by rememberSaveable { mutableStateOf(false) }
    var showServiceEditor by rememberSaveable { mutableStateOf(false) }
    var editingPeriod by remember { mutableStateOf<Int?>(null) }
    var updateUrl by rememberSaveable(state.settings.updateManifestUrl) { mutableStateOf(state.settings.updateManifestUrl) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onSetBackgroundSync(true) else onNotify("未授予通知权限：后台同步仍会运行，但不会弹出提醒")
    }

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
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes == null) onNotify("读取备份文件失败")
            else if (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) onImportZip(bytes)
            else {
                val text = String(bytes, Charsets.UTF_8).trim()
                if (com.qingmiao.jxau.data.EncryptedBackup.isEncrypted(text)) onOpenEncryptedBackup("import", text)
                else onImport(text)
            }
        }
    }
    val zipExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            val ok = runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(onExportZip()) } != null }.getOrDefault(false)
            onNotify(if (ok) "zip 备份已导出，包含 manifest 与 SHA-256 校验" else "导出 zip 失败，请重试")
        }
    }

    Box(Modifier.fillMaxSize().qmAnimePageBackground()) {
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
                    onSaveProfile = onSaveProfile,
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
            item(key = "anime_theme_entry") {
                val animeCfg = state.settings.animeTheme
                val palette = animePaletteOf(animeCfg.palette)
                QmCard(
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    onClick = onOpenAnimeTheme,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        listOf(Color(palette.swatch), Color(palette.swatch2)),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            RimuruSticker(
                                key = if (animeCfg.enabled) animeDefaultMascotForSeries(animeCharacterKey(animeCfg)) else "chibi_mask",
                                modifier = Modifier.size(52.dp),
                                contentDescription = animeCharacterLabel(animeCfg),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (animeCfg.enabled) "${animeCharacterLabel(animeCfg)} · 二次元主题" else "二次元主题 · 萌王与千夏",
                                    color = QmD.ink(),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Spacer(Modifier.width(6.dp))
                                Surface(shape = RoundedCornerShape(50), color = QmD.accentBg()) {
                                    Text(
                                        if (animeCfg.enabled) "已开启" else "NEW",
                                        color = QmD.accent(),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (animeCfg.enabled) "当前：${palette.label} · 点我进入主题工坊微调"
                                else "萌王 / 初音 / 芙宁娜 / 蕾姆 / 千夏 · 10 套配色 + ${ANIME_STICKERS.size} 款贴纸与看板娘",
                                color = QmD.sub(),
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = QmD.accent())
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
                        Text("明暗模式与强调色自由组合，导航顺序也可自定义", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Spacer(Modifier.height(16.dp))
                        Text("强调色", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(9.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf("green" to ("靛蓝" to Color(0xFF4F46E5)), "orange" to ("琥珀橙" to Color(0xFFB45309)), "gold" to ("麦金" to Color(0xFFA16207)), "blue" to ("远山蓝" to Color(0xFF1D4ED8)), "pink" to ("樱粉" to Color(0xFFBE185D))).forEach { (key, pair) ->
                                val selected = state.settings.accentName == key
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onSetAccent(key) }) {
                                    Surface(shape = CircleShape, color = pair.second, border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent), modifier = Modifier.size(38.dp)) {
                                        Box(contentAlignment = Alignment.Center) { if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(pair.first, fontSize = 10.sp, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("底部导航顺序", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            TextButton(onClick = onResetNavOrder) { Text("恢复默认", fontSize = 12.sp) }
                        }
                        val labels = mapOf("home" to "首页", "timetable" to "课表", "grades" to "成绩", "life" to "生活", "mine" to "我的")
                        state.settings.navOrder.forEachIndexed { index, id ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.weight(1f).height(38.dp)) {
                                    Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) { Text("${index + 1}. ${labels[id] ?: id}", style = MaterialTheme.typography.bodyMedium) }
                                }
                                IconButton(onClick = { onMoveNavTab(index, -1) }, enabled = index > 0, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.KeyboardArrowUp, "上移") }
                                IconButton(onClick = { onMoveNavTab(index, 1) }, enabled = index < state.settings.navOrder.lastIndex, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.KeyboardArrowDown, "下移") }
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
                        Text("支持 JSON 与带 SHA-256 校验的 zip 备份；自动保留最近 3 份快照，备份不包含账号密码和登录会话。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { exportLauncher.launch("qingmiao-jxau-backup-${LocalDate.now()}.json") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(46.dp),
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("导出 JSON", fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = { zipExportLauncher.launch("hamburger-school-backup-${LocalDate.now()}.zip") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(46.dp),
                            ) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("导出 zip", fontSize = 13.sp)
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "application/zip", "text/plain", "application/octet-stream")) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(46.dp),
                            ) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("导入 JSON / zip", fontSize = 12.5.sp)
                            }
                            Button(
                                onClick = onOpenBackup,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(46.dp),
                            ) {
                                Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("自动备份管理", fontSize = 12.5.sp)
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { onOpenEncryptedBackup("export", null) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(44.dp),
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("口令加密导出", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = onOpenDiagnostics,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(44.dp),
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("同步诊断 / 凭据", fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onOpenPrivacy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(44.dp),
                            ) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("隐私自检中心", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = onSyncCalendar,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(44.dp),
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("课表写入系统日历", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            item(key = "alert_settings") {
                AlertSettingsCard(
                    state = state,
                    onSetAlertKind = onSetAlertKind,
                    onSetQuietHours = onSetQuietHours,
                    onSetClassBeforeMinutes = onSetClassBeforeMinutes,
                    onSetBackupReminderDays = onSetBackupReminderDays,
                    onSetParcelReminderHours = onSetParcelReminderHours,
                    onSetMorningBriefHour = onSetMorningBriefHour,
                    onTestMorningBriefing = onTestMorningBriefing,
                )
            }
            item(key = "update") {
                QmCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("版本与更新", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(2.dp))
                                Text("当前 v${com.qingmiao.jxau.BuildConfig.VERSION_NAME} · versionCode ${com.qingmiao.jxau.BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.CloudDownload, null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("默认使用内置的官方 GitHub Releases 更新源；也可填写自己的 HTTPS 更新清单 JSON 或公开 GitHub Release API 地址，留空即恢复默认。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
                        Spacer(Modifier.height(9.dp))
                        OutlinedTextField(value = updateUrl, onValueChange = { updateUrl = it.take(500) }, label = { Text("更新清单地址") }, placeholder = { Text("https://example.com/update.json") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { onSetUpdateUrl(updateUrl) }, shape = RoundedCornerShape(13.dp)) { Text("保存地址") }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = onCheckUpdate, enabled = !update.checking && !update.downloading, shape = RoundedCornerShape(13.dp)) {
                                if (update.checking) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Spacer(Modifier.width(6.dp)) }
                                Text(if (update.checking) "检查中…" else "检查更新")
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("每 6 小时最多自动检查一次（避免限流），手动检查不限", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Switch(checked = state.settings.autoUpdateEnabled, onCheckedChange = onSetAutoUpdate)
                        }
                        update.message?.let { msg ->
                            Spacer(Modifier.height(6.dp))
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) { Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(10.dp), lineHeight = 18.sp) }
                        }
                        update.manifest?.takeIf { update.newer }?.let { m ->
                            Spacer(Modifier.height(10.dp))
                            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(13.dp)) {
                                    Text("发现新版本 v${m.versionName}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    Spacer(Modifier.height(4.dp))
                                    Text("大小 ${if (m.size > 0) String.format("%.2f MB", m.size / 1048576.0) else "未提供"} · SHA-256 ${m.sha256.take(16).ifBlank { "未提供（将拒绝安装）" }}…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    m.notes.take(8).forEach { Text("· $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(top = 3.dp)) }
                                    if (update.downloading) {
                                        Spacer(Modifier.height(9.dp))
                                        LinearProgressIndicator(progress = { update.progress / 100f }, modifier = Modifier.fillMaxWidth())
                                        Text("正在下载并校验 ${update.progress}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(top = 4.dp))
                                    }
                                    Spacer(Modifier.height(9.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (update.downloadedApk == null) Button(onClick = onDownloadUpdate, enabled = !update.downloading && m.sha256.matches(Regex("[0-9a-f]{64}", RegexOption.IGNORE_CASE)), shape = RoundedCornerShape(12.dp)) { Text(if (update.downloading) "下载中…" else if (update.message?.startsWith("下载失败") == true) "重试下载" else "下载并校验") }
                                        else Button(onClick = onInstallUpdate, shape = RoundedCornerShape(12.dp)) { Text("验证通过 · 安装更新") }
                                        TextButton(onClick = onSkipUpdate, enabled = !update.downloading) { Text("跳过此版本") }
                                    }
                                    val curSkippedName = state.settings.skippedVersionName.removePrefix("v")
                                    val isCurSkipped = (curSkippedName.isNotBlank() && curSkippedName == m.versionName.removePrefix("v")) ||
                                        (m.versionCode != null && state.settings.skippedVersionCode == m.versionCode)
                                    if (isCurSkipped) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                                            Text("已跳过此版本的自动弹窗提醒", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f), modifier = Modifier.weight(1f))
                                            TextButton(onClick = onUnskipUpdate) { Text("取消跳过", fontSize = 12.sp) }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onOpenFeedback,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.fillMaxWidth().testTag("mine:updateFeedback"),
                        ) {
                            Icon(Icons.Rounded.Feedback, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("更新或安装遇到问题？一键反馈给作者", fontSize = 13.sp)
                        }
                    }
                }
            }
            item(key = "background") {
                QmCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("后台同步与提醒", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(2.dp))
                                Text("每 6 小时同步一次教务数据，并检查学习通作业", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.Schedule, null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("作业与考试临近、待办到期、成绩更新、电费余额不足时发送本机通知。需要先登录教务并授予通知权限（Android 13 及以上）。所有提醒都在本机计算，不上传任何数据。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("启用后台同步与本地通知", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Switch(
                                checked = state.settings.backgroundSync,
                                onCheckedChange = { enabled ->
                                    val needsPermission = enabled && Build.VERSION.SDK_INT >= 33 &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    if (needsPermission) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else onSetBackgroundSync(enabled)
                                },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = onExportIcs, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("导出课表 .ics（含课前 15 分钟提醒）")
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("导入系统日历或其他日历应用后，可设置课前提醒；每节课按教学周展开。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item(key = "services_header") {
                Box(Modifier.padding(horizontal = 20.dp).padding(top = 2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            SectionHeader("校园服务", subtitle = "常用官方入口，可自定义")
                        }
                        TextButton(onClick = { showServiceEditor = true }) { Text("编辑") }
                    }
                }
            }
            item(key = "services_grid") {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    state.settings.effectiveServices.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { service ->
                                ServiceTile(
                                    service = campusServices.firstOrNull { it.name == service.name }?.let {
                                        CampusService(service.name, service.description, service.url, it.icon, it.tint, service.iconKey, service.tintKey)
                                    } ?: CampusService(service.name, service.description, service.url, Icons.Rounded.Public, QmD.accent(), service.iconKey, service.tintKey),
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
                            Text("关于江农helper", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text("v${BuildConfig.VERSION_NAME}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(
                            "江农helper 是面向江西农业大学学生的原生校园助手。课表、成绩与考试由本机直连学校教务系统；待办、取件、电费记录等只保存在本机，不经过第三方服务器。设计上采用低饱和配色、留白与简洁卡片，让关键信息更清晰。非学校官方应用。",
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
            item(key = "feedback_entry") {
                QmCard(
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("mine:feedbackCard"),
                    contentPadding = PaddingValues(16.dp),
                    onClick = onOpenFeedback,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Feedback, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("问题反馈 · 联系作者", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(3.dp))
                            Text("一键反馈 Bug 与建议至 2159166257@qq.com · 自动脱敏与诊断摘要", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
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
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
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
            icon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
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

    if (showServiceEditor) {
        CustomServicesDialog(
            current = state.settings.effectiveServices,
            onDismiss = { showServiceEditor = false },
            onSave = { entries ->
                onSaveCustomServices(entries)
                showServiceEditor = false
            },
            onReset = {
                onResetCustomServices()
                showServiceEditor = false
            },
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
    onSaveProfile: (StudentProfile, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = state.profile
    var showEdit by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(QmD.card())
            .border(1.dp, QmD.border(), RoundedCornerShape(20.dp))
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(profile = profile, size = 58, fontSize = 24f)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(profile.preferredName, color = QmD.ink(), fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (state.isDemo) QmD.warnBg() else QmD.okBg(),
                    ) {
                        Text(
                            when {
                                state.isDemo -> "演示模式"
                                hasSession -> "● 已连接教务"
                                else -> "待登录"
                            },
                            color = if (state.isDemo) QmD.warn() else QmD.ok(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                if (profile.bio.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(profile.bio, color = QmD.sub(), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(4.dp))
                val line = listOf(profile.shownStudentId, profile.shownClassName).filter { it.isNotBlank() }.joinToString(" · ")
                if (line.isNotBlank()) {
                    Text(line, color = QmD.sub(), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val sub = listOf(profile.shownCollege, profile.shownMajor).filter { it.isNotBlank() }.distinct().joinToString(" · ")
                if (sub.isNotBlank() && sub != profile.shownClassName) {
                    Spacer(Modifier.height(2.dp))
                    Text(sub, color = QmD.faint(), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (profile.hasPrivacyHide) {
                    Spacer(Modifier.height(4.dp))
                    Text("已开启隐私隐藏，仅影响本机展示与分享", color = QmD.accent(), fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { showEdit = true },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(42.dp),
        ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("编辑个人主页", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = if (state.isDemo || !hasSession) onLogin else onSync,
            enabled = !syncing,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = QmD.accent(), contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(46.dp),
        ) {
            if (syncing) {
                CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp, color = Color.White)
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
            color = QmD.sub(),
            fontSize = 10.5.sp,
            lineHeight = 15.sp,
        )
    }
    if (showEdit) {
        ProfileEditSheet(
            initial = profile,
            onDismiss = { showEdit = false },
            onSave = { updated ->
                showEdit = false
                onSaveProfile(updated, if (updated == profile) "个人资料未变化" else "个人主页已更新")
            },
        )
    }
}

/**
 * 圆形头像：优先显示本机保存的相册头像（JPEG Base64），无头像时用昵称/姓名首字兜底。
 * 解码结果按 Base64 字符串缓存，避免每次重组重复解码。
 */
@Composable
internal fun ProfileAvatar(profile: StudentProfile, size: Int, fontSize: Float, modifier: Modifier = Modifier) {
    val bitmap = remember(profile.avatarBase64) {
        runCatching {
            val bytes = Base64.decode(profile.avatarBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    Surface(
        shape = CircleShape,
        color = QmD.accentBg(),
        contentColor = QmD.accent(),
        modifier = modifier.size(size.dp),
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size.dp).clip(CircleShape),
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Text(profile.avatarInitial, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
            }
        }
    }
}

/** 从相册选一张图 → 居中裁剪并缩成 256×256 JPEG，Base64 后保存，体积可控且不上传。 */
private fun encodeAvatarFromUri(context: Context, uri: android.net.Uri): String? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
    val decoded = resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return null
    val side = minOf(decoded.width, decoded.height)
    if (side <= 0) return null
    val squared = Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
    val scaled = if (side > 256) Bitmap.createScaledBitmap(squared, 256, 256, true) else squared
    val out = ByteArrayOutputStream()
    var quality = 82
    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
    while (out.size() > StudentProfile.MAX_AVATAR_BASE64_CHARS * 3 / 4 && quality > 40) {
        out.reset()
        quality -= 10
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
    }
    if (squared !== decoded) squared.recycle()
    if (scaled !== squared) scaled.recycle()
    decoded.recycle()
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileEditSheet(
    initial: StudentProfile,
    onDismiss: () -> Unit,
    onSave: (StudentProfile) -> Unit,
) {
    val context = LocalContext.current
    var nickname by rememberSaveable(initial) { mutableStateOf(initial.nickname) }
    var bio by rememberSaveable(initial) { mutableStateOf(initial.bio) }
    var avatarBase64 by rememberSaveable(initial) { mutableStateOf(initial.avatarBase64) }
    var hideName by rememberSaveable(initial) { mutableStateOf(initial.hideName) }
    var hideStudentId by rememberSaveable(initial) { mutableStateOf(initial.hideStudentId) }
    var hideClassName by rememberSaveable(initial) { mutableStateOf(initial.hideClassName) }
    var hideCollege by rememberSaveable(initial) { mutableStateOf(initial.hideCollege) }
    var avatarError by rememberSaveable { mutableStateOf<String?>(null) }
    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val encoded = runCatching { encodeAvatarFromUri(context, uri) }.getOrNull()
            if (encoded != null) {
                avatarBase64 = encoded
                avatarError = null
            } else {
                avatarError = "读取相册图片失败，请换一张图片重试"
            }
        }
    }
    val draft = initial.copy(
        nickname = nickname,
        bio = bio,
        avatarBase64 = avatarBase64,
        hideName = hideName,
        hideStudentId = hideStudentId,
        hideClassName = hideClassName,
        hideCollege = hideCollege,
    ).sanitized()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("编辑个人主页", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("头像、昵称与隐私开关只保存在本机数据库与用户主动导出的备份中，不会上传到服务器。", style = MaterialTheme.typography.bodySmall, color = QmD.sub(), lineHeight = 18.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProfileAvatar(profile = draft, size = 64, fontSize = 26f)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = { pickAvatar.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("从相册选择头像", fontSize = 13.sp)
                    }
                    if (avatarBase64.isNotBlank()) {
                        TextButton(onClick = { avatarBase64 = ""; avatarError = null }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("恢复默认头像", fontSize = 12.sp)
                        }
                    }
                }
            }
            if (avatarError != null) {
                Text(avatarError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedTextField(
                value = nickname,
                onValueChange = { nickname = it.take(StudentProfile.MAX_NICKNAME_LENGTH) },
                label = { Text("昵称") },
                placeholder = { Text(initial.displayName.ifBlank { "江农同学" }) },
                supportingText = { Text("${nickname.length}/${StudentProfile.MAX_NICKNAME_LENGTH} · 留空则显示教务姓名") },
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(StudentProfile.MAX_BIO_LENGTH) },
                label = { Text("个性签名（可选）") },
                placeholder = { Text("例如：今天也要好好上课") },
                supportingText = { Text("${bio.length}/${StudentProfile.MAX_BIO_LENGTH}") },
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            HorizontalDivider(Modifier.padding(vertical = 2.dp))
            Text("隐私显示", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("仅影响个人主页、校园卡码包与好友课表分享的展示；学号仍可在登录页和后勤查询中正常使用，不会丢失。", style = MaterialTheme.typography.bodySmall, color = QmD.sub(), lineHeight = 17.sp)
            ProfilePrivacySwitch("隐藏真实姓名", "显示为昵称；未设置昵称时显示「江农同学」", hideName) { hideName = it }
            ProfilePrivacySwitch("隐藏学号", "个人主页与校园卡页面不再显示学号", hideStudentId) { hideStudentId = it }
            ProfilePrivacySwitch("隐藏班级", "隐藏班级信息，用于截图晒图", hideClassName) { hideClassName = it }
            ProfilePrivacySwitch("隐藏学院与专业", "隐藏学院、专业两条信息", hideCollege) { hideCollege = it }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(13.dp), modifier = Modifier.weight(1f)) { Text("取消") }
                Button(onClick = { onSave(draft) }, shape = RoundedCornerShape(13.dp), modifier = Modifier.weight(1f)) { Text("保存", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun ProfilePrivacySwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = QmD.sub(), lineHeight = 15.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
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

@Composable
private fun CustomServicesDialog(
    current: List<CampusServiceEntry>,
    onDismiss: () -> Unit,
    onSave: (List<CampusServiceEntry>) -> Unit,
    onReset: () -> Unit,
) {
    var entries by rememberSaveable { mutableStateOf(current.map { Triple(it.name, it.description, it.url) }) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑校园服务入口") },
        text = {
            Column {
                Text("名称、说明与 HTTPS 网址；最多 20 项，留空名称可删除该行。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                entries.forEachIndexed { index, (name, desc, url) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            OutlinedTextField(value = name, onValueChange = { v -> entries = entries.toMutableList().also { it[index] = it[index].copy(first = v.take(24)) } }, label = { Text("名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(4.dp))
                            OutlinedTextField(value = desc, onValueChange = { v -> entries = entries.toMutableList().also { it[index] = it[index].copy(second = v.take(40)) } }, label = { Text("说明") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(4.dp))
                            OutlinedTextField(value = url, onValueChange = { v -> entries = entries.toMutableList().also { it[index] = it[index].copy(third = v.take(200)) } }, label = { Text("网址") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        Spacer(Modifier.width(4.dp))
                        TextButton(onClick = { entries = entries.toMutableList().also { it.removeAt(index) } }) { Text("删") }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                }
                TextButton(onClick = { if (entries.size < 20) entries = entries + Triple("", "", "https://") }) { Text("+ 添加入口") }
                if (error != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cleaned = entries.filter { it.first.isNotBlank() }.map { (name, desc, url) ->
                    val matched = campusServices.firstOrNull { it.name == name.trim() }
                    CampusServiceEntry(
                        name = name.trim(),
                        description = desc.trim(),
                        url = url.trim(),
                        iconKey = matched?.iconKey ?: "language",
                        tintKey = matched?.tintKey ?: "accent",
                    )
                }
                val bad = cleaned.firstOrNull { !it.url.startsWith("https://") }
                when {
                    bad != null -> error = "「${bad.name}」网址需以 https:// 开头"
                    cleaned.isEmpty() -> error = "至少保留一个入口"
                    else -> onSave(cleaned)
                }
            }) { Text("保存") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onReset) { Text("恢复默认") }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}

@Composable
private fun AlertSettingsCard(
    state: PersistedState,
    onSetAlertKind: (String, Boolean) -> Unit,
    onSetQuietHours: (Int, Int) -> Unit,
    onSetClassBeforeMinutes: (Int) -> Unit,
    onSetBackupReminderDays: (Int) -> Unit,
    onSetParcelReminderHours: (Int) -> Unit = {},
    onSetMorningBriefHour: (Int) -> Unit = {},
    onTestMorningBriefing: ((String) -> Unit) -> Unit = {},
) {
    val s = state.settings
    var briefTestMsg by remember { mutableStateOf<String?>(null) }
    val enabled = remember(s.alertKinds) { s.alertKinds.toSet() }
    var quietStart by rememberSaveable(s.quietStartHour) { mutableStateOf(formatTime(s.quietStartHour * 60)) }
    var quietEnd by rememberSaveable(s.quietEndHour) { mutableStateOf(formatTime(s.quietEndHour * 60)) }
    var quietError by remember { mutableStateOf<String?>(null) }
    QmCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column {
            Text("提醒设置", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text("按类型开关提醒，并设置免打扰时段与提醒提前量。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            DEFAULT_ALERT_KINDS.forEach { kind ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(ALERT_KIND_LABELS[kind] ?: kind, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = kind in enabled, onCheckedChange = { onSetAlertKind(kind, it) })
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("免打扰时段", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = quietStart,
                    onValueChange = { quietStart = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5); quietError = null },
                    label = { Text("开始") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = quietEnd,
                    onValueChange = { quietEnd = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5); quietError = null },
                    label = { Text("结束") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            if (quietError != null) {
                Spacer(Modifier.height(4.dp))
                Text(quietError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = {
                val a = DateUtils.parseMinutes(quietStart)
                val b = DateUtils.parseMinutes(quietEnd)
                when {
                    a == null || b == null -> quietError = "时间格式应为 HH:mm"
                    a / 60 == b / 60 -> quietError = "开始与结束小时不能相同"
                    else -> {
                        quietError = null
                        onSetQuietHours(a / 60, b / 60)
                    }
                }
            }) { Text("保存免打扰时段") }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            StepperRow("上课前提醒", "${s.classBeforeMinutes} 分钟", 0, 60, 5) { onSetClassBeforeMinutes(it) }
            StepperRow("备份过期提醒", if (s.backupReminderDays <= 0) "关闭" else "${s.backupReminderDays} 天", 0, 30, 1) { onSetBackupReminderDays(it) }
            StepperRow("取件超时提醒", if (s.parcelReminderHours <= 0) "关闭" else "${s.parcelReminderHours} 小时未取提醒", 0, 96, 12) { onSetParcelReminderHours(it) }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            StepperRow("每日早报推送时间", "${s.morningBriefHour}:00（到点自动拉取教务考试后推送）", 0, 23, 1) { onSetMorningBriefHour(it) }
            Spacer(Modifier.height(4.dp))
            OutlinedButton(onClick = { onTestMorningBriefing { msg -> briefTestMsg = msg } }, modifier = Modifier.fillMaxWidth()) {
                Text("立即发送一条测试早报")
            }
            briefTestMsg?.let { msg ->
                Spacer(Modifier.height(4.dp))
                Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun StepperRow(label: String, value: String, min: Int, max: Int, step: Int, onChange: (Int) -> Unit) {
    var current by rememberSaveable(label, value) { mutableStateOf(value) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(current, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(
            onClick = {
                val n = (value.filter { it.isDigit() }.toIntOrNull() ?: min) - step
                onChange(n.coerceIn(min, max))
            },
            modifier = Modifier.size(36.dp),
            contentPadding = PaddingValues(0.dp),
            shape = CircleShape,
        ) { Text("−") }
        Spacer(Modifier.width(6.dp))
        OutlinedButton(
            onClick = {
                val n = (value.filter { it.isDigit() }.toIntOrNull() ?: min) + step
                onChange(n.coerceIn(min, max))
            },
            modifier = Modifier.size(36.dp),
            contentPadding = PaddingValues(0.dp),
            shape = CircleShape,
        ) { Text("+") }
    }
}
