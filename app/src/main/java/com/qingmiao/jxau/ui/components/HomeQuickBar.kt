package com.qingmiao.jxau.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.qingmiao.jxau.data.AppSettings
import com.qingmiao.jxau.data.HomeQuickAction
import com.qingmiao.jxau.data.HomeQuickActionCatalog
import com.qingmiao.jxau.ui.theme.LocalQmAnime
import com.qingmiao.jxau.ui.theme.QmD

/** iconKey → 已在工程中使用的 Material 图标（全部保证存在）。 */
fun homeQuickIcon(iconKey: String): ImageVector = when (iconKey) {
    "calendar" -> Icons.Rounded.CalendarMonth
    "clock" -> Icons.Rounded.AccessTime
    "event" -> Icons.Rounded.Event
    "swap" -> Icons.Rounded.Refresh
    "share" -> Icons.Rounded.Share
    "layers" -> Icons.Rounded.Layers
    "edit" -> Icons.Rounded.Edit
    "sync" -> Icons.Rounded.Sync
    "timer" -> Icons.Rounded.Timer
    "star" -> Icons.Rounded.Star
    "check" -> Icons.Rounded.CheckCircle
    "notice" -> Icons.Rounded.Campaign
    "assignment" -> Icons.AutoMirrored.Rounded.Assignment
    "run" -> Icons.Rounded.DirectionsRun
    "search" -> Icons.Rounded.Search
    "room" -> Icons.Rounded.MeetingRoom
    "book" -> Icons.AutoMirrored.Rounded.MenuBook
    "card" -> Icons.Rounded.CreditCard
    "qr" -> Icons.Rounded.QrCode2
    "box" -> Icons.Rounded.LocalShipping
    "water" -> Icons.Rounded.LocalDrink
    "grid" -> Icons.Rounded.GridView
    "location" -> Icons.Rounded.LocationOn
    "bolt" -> Icons.Rounded.Bolt
    "snow" -> Icons.Rounded.Info
    "light" -> Icons.Rounded.AutoAwesome
    "school" -> Icons.Rounded.School
    "money" -> Icons.Rounded.AccountBalanceWallet
    "fitness" -> Icons.Rounded.EmojiEvents
    "people" -> Icons.Rounded.Group
    "palette" -> Icons.Rounded.AutoAwesome
    "person" -> Icons.Rounded.Person
    "apps" -> Icons.Rounded.Apps
    "cloud" -> Icons.Rounded.CloudDownload
    "login" -> Icons.Rounded.Person
    "bug" -> Icons.Rounded.Settings
    "shield" -> Icons.Rounded.Shield
    else -> Icons.Rounded.Star
}

/**
 * 首页「一目功能栏」：默认置顶展示在首页顶部，用户可自选常用功能、自由排序、调列数与紧凑模式。
 * 点击任意图标通过 onOpenRoute(item.routeKey) 直达对应页面。
 */
@Composable
fun HomeQuickBar(
    settings: AppSettings,
    onOpenRoute: (String) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editing by remember { mutableStateOf(false) }
    val keys = remember(settings.homeQuickKeys) { HomeQuickActionCatalog.sanitizeKeys(settings.homeQuickKeys) }
    val cols = HomeQuickActionCatalog.setColumns(settings.homeQuickColumns)
    val compact = settings.homeQuickCompact

    QmCard(
        modifier = modifier.fillMaxWidth().testTag("home_quick_bar"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 11.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(QmD.accentBg()),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.GridView, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text("一目功能栏", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = QmD.ink(), maxLines = 1)
                    if (!compact) {
                        Text("自选常用功能 · 点图标直达", fontSize = 10.sp, color = QmD.sub(), maxLines = 1)
                    }
                }
                Surface(
                    onClick = { editing = true },
                    shape = RoundedCornerShape(50),
                    color = QmD.accentBg(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("自选编辑", fontSize = 11.sp, color = QmD.accent(), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }

            if (keys.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(QmD.accent().copy(alpha = 0.05f))
                        .clickable { editing = true }
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+ 添加常用功能到这里（如空教室、成绩、校园码…）", fontSize = 12.sp, color = QmD.accent())
                }
            } else {
                keys.chunked(cols).forEach { rowItems ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rowItems.forEach { key ->
                            val item = HomeQuickActionCatalog.find(key)
                            if (item != null) {
                                HomeQuickTile(
                                    item = item,
                                    compact = compact,
                                    onClick = { onOpenRoute(item.routeKey) },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                        repeat(cols - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    if (editing) {
        HomeQuickEditorDialog(
            settings = settings,
            onDismiss = { editing = false },
            onUpdateSettings = onUpdateSettings,
        )
    }
}

@Composable
private fun HomeQuickTile(
    item: HomeQuickAction,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val anime = LocalQmAnime.current
    val iconSize = (if (compact) 21f else 25f).dp
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = if (compact) 4.dp else 7.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size((if (compact) 40 else 48).dp)
                .clip(RoundedCornerShape(if (anime.enabled) 15.dp else 13.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(QmD.accent().copy(alpha = 0.18f), QmD.accent().copy(alpha = 0.07f)),
                    ),
                )
                .border(0.6.dp, QmD.accentLine(), RoundedCornerShape(if (anime.enabled) 15.dp else 13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = homeQuickIcon(item.iconKey),
                contentDescription = null,
                tint = QmD.accent(),
                modifier = Modifier.size(iconSize),
            )
        }
        Text(
            text = item.label,
            fontSize = if (compact) 11.sp else 11.5.sp,
            lineHeight = 14.sp,
            color = QmD.ink(),
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomeQuickEditorDialog(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
) {
    val keys = remember(settings.homeQuickKeys) { HomeQuickActionCatalog.sanitizeKeys(settings.homeQuickKeys) }
    var category by remember { mutableStateOf(HomeQuickActionCatalog.CATEGORIES.first()) }
    var query by remember { mutableStateOf("") }

    fun updateKeys(next: List<String>) {
        val clean = HomeQuickActionCatalog.sanitizeKeys(next)
        onUpdateSettings { it.copy(homeQuickKeys = clean) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.88f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("自定义一目功能栏", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                        Text("已选 ${keys.size}/${HomeQuickActionCatalog.MAX_PINNED} 个 · 修改实时生效", fontSize = 11.5.sp, color = QmD.sub())
                    }
                    TextButton(onClick = onDismiss) { Text("完成", fontWeight = FontWeight.Bold) }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("每行列数", fontSize = 12.sp, color = QmD.sub(), modifier = Modifier.weight(1f))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(4, 5).forEach { c ->
                                        val sel = settings.homeQuickColumns == c
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (sel) QmD.accent() else QmD.accent().copy(alpha = 0.09f))
                                                .clickable { onUpdateSettings { it.copy(homeQuickColumns = c) } }
                                                .padding(horizontal = 14.dp, vertical = 6.dp),
                                        ) {
                                            Text("${c} 列", fontSize = 12.sp, color = if (sel) Color.White else QmD.accent(), fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("紧凑模式", fontSize = 13.sp, color = QmD.ink(), fontWeight = FontWeight.Medium)
                                    Text("图标更集中，一屏放更多功能", fontSize = 11.sp, color = QmD.sub())
                                }
                                Switch(checked = settings.homeQuickCompact, onCheckedChange = { v -> onUpdateSettings { it.copy(homeQuickCompact = v) } })
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { updateKeys(HomeQuickActionCatalog.DEFAULT_KEYS) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                ) { Text("恢复默认", fontSize = 12.sp, maxLines = 1) }
                                OutlinedButton(
                                    onClick = { updateKeys(emptyList()) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                ) { Text("清空重选", fontSize = 12.sp, maxLines = 1) }
                            }

                            if (keys.isNotEmpty()) {
                                Text("已选顺序（点「前移 / 后移」调整位置）", fontSize = 12.sp, color = QmD.sub(), fontWeight = FontWeight.Medium)
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    keys.forEachIndexed { idx, k ->
                                        val item = HomeQuickActionCatalog.find(k) ?: return@forEachIndexed
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(QmD.accent().copy(alpha = 0.06f))
                                                .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text("${idx + 1}", fontSize = 11.sp, color = QmD.accent(), fontWeight = FontWeight.Bold, modifier = Modifier.width(20.dp))
                                            Icon(homeQuickIcon(item.iconKey), contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(item.label, fontSize = 13.sp, color = QmD.ink(), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1)
                                            TextButton(
                                                onClick = { updateKeys(HomeQuickActionCatalog.move(keys, idx, idx - 1)) },
                                                enabled = idx > 0,
                                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                                            ) { Text("前移", fontSize = 11.sp, maxLines = 1) }
                                            TextButton(
                                                onClick = { updateKeys(HomeQuickActionCatalog.move(keys, idx, idx + 1)) },
                                                enabled = idx < keys.lastIndex,
                                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                                            ) { Text("后移", fontSize = 11.sp, maxLines = 1) }
                                            IconButton(
                                                onClick = { updateKeys(keys - k) },
                                                modifier = Modifier.size(30.dp),
                                            ) { Icon(Icons.Rounded.Close, contentDescription = "移除 ${item.label}", tint = QmD.sub(), modifier = Modifier.size(16.dp)) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("添加更多功能", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it.take(20) },
                                placeholder = { Text("搜索功能名称，如：空教室 / 电费 / 成绩", fontSize = 12.sp) },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                                trailingIcon = {
                                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Rounded.Close, null, Modifier.size(16.dp))
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                HomeQuickActionCatalog.CATEGORIES.forEach { cat ->
                                    val sel = category == cat
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (sel) QmD.accent() else QmD.accent().copy(alpha = 0.08f))
                                            .clickable { category = cat }
                                            .padding(horizontal = 13.dp, vertical = 7.dp),
                                    ) {
                                        Text(cat, fontSize = 12.sp, color = if (sel) Color.White else QmD.ink(), maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }

                    val candidates = HomeQuickActionCatalog.ALL.filter { item ->
                        (category == item.category || query.isNotBlank()) &&
                            (query.isBlank() || item.label.contains(query, ignoreCase = true) || item.desc.contains(query, ignoreCase = true))
                    }
                    items(candidates.chunked(2)) { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { item ->
                                val added = item.routeKey in keys
                                Surface(
                                    onClick = {
                                        val next = HomeQuickActionCatalog.toggle(keys, item.routeKey)
                                        if (added || next.size <= HomeQuickActionCatalog.MAX_PINNED) updateKeys(next)
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (added) QmD.accent().copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = if (added) androidx.compose.foundation.BorderStroke(1.dp, QmD.accentLine()) else null,
                                ) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(homeQuickIcon(item.iconKey), contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(19.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(item.label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = QmD.ink(), modifier = Modifier.weight(1f), maxLines = 1)
                                        }
                                        Text(item.desc, fontSize = 10.sp, color = QmD.sub(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (added) "✓ 已在功能栏（点击移除）" else "+ 添加到我的功能栏",
                                            fontSize = 10.5.sp,
                                            color = if (added) QmD.accent() else QmD.sub(),
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}
