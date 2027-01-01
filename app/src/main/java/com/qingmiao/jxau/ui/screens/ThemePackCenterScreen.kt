package com.qingmiao.jxau.ui.screens

import com.qingmiao.jxau.data.ThemePackConfigSnapshot

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.qingmiao.jxau.data.InstalledThemePack
import com.qingmiao.jxau.data.ThemePackEntry
import com.qingmiao.jxau.data.ThemePackStore
import com.qingmiao.jxau.data.animeConfigFallbackOnUninstall
import com.qingmiao.jxau.data.animeConfigUsesPack
import com.qingmiao.jxau.data.hasThemePackUpdate
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.RimuruSticker
import com.qingmiao.jxau.ui.components.rememberPackPreviewImage
import com.qingmiao.jxau.ui.theme.LocalQmDark
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun solidPanelColor(alpha: Float = 0.95f): Color =
    if (LocalQmDark.current) Color(0xFF131C2E).copy(alpha = alpha) else Color(0xFFFFFFFF).copy(alpha = alpha)

/** 不随壁纸透明度滑块变得看不清的实色容器（v2.32.0 可读性修复）。 */
@Composable
private fun SolidPanel(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    color: Color = solidPanelColor(),
    borderColor: Color = QmD.border(),
    contentPadding: PaddingValues = PaddingValues(14.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Surface(
        modifier = modifier.then(clickMod),
        shape = shape,
        color = color,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(Modifier.padding(contentPadding)) { content() }
    }
}

@Composable
private fun ImportBannerContent(importing: Boolean, onImport: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = QmD.accent().copy(alpha = 0.14f),
            modifier = Modifier.size(46.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (importing) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.4.dp, color = QmD.accent())
                } else {
                    Text("📂", fontSize = 22.sp)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (importing) "正在导入并校验主题包…" else "本地导入主题包（.zip）",
                color = QmD.ink(),
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "微信 / QQ / 群文件 / 网盘下载的 zip 直接装 · 自动校验包体",
                color = QmD.sub(),
                fontSize = 11.sp,
                lineHeight = 15.sp,
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(shape = RoundedCornerShape(50), color = QmD.accent()) {
            Text(
                if (importing) "导入中" else "选择 zip",
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun ThemePackCenterScreen(
    currentConfig: com.qingmiao.jxau.data.AnimeThemeConfig,
    onApplyConfig: (com.qingmiao.jxau.data.AnimeThemeConfig) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { ThemePackStore.get(context) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var installedList by remember { mutableStateOf(store.installedPacks()) }
    var catalogPacks by remember { mutableStateOf(store.cachedCatalog()?.packs.orEmpty()) }
    var loadingCatalog by remember { mutableStateOf(false) }
    var fromCache by remember { mutableStateOf(store.lastCatalogFromCache) }
    var catalogError by remember { mutableStateOf<String?>(null) }

    var query by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var showSourceDialog by remember { mutableStateOf(false) }
    var uninstallTarget by remember { mutableStateOf<InstalledThemePack?>(null) }
    var detailPackId by remember { mutableStateOf<String?>(null) }

    val progressMap = remember { mutableStateMapOf<String, Int>() }
    var downloadingIds by remember { mutableStateOf(setOf<String>()) }

    val registryRevision = com.qingmiao.jxau.data.ThemePackRegistry.revision
    LaunchedEffect(registryRevision) {
        installedList = store.installedPacks()
    }

    suspend fun loadCatalog(force: Boolean) {
        if (loadingCatalog) return
        loadingCatalog = true
        catalogError = null
        try {
            val r = store.fetchCatalog(force = force)
            fromCache = store.lastCatalogFromCache
            r.onSuccess { catalog ->
                catalogPacks = catalog.packs
            }.onFailure { err ->
                val cached = store.cachedCatalog()
                if (cached != null && catalogPacks.isEmpty()) {
                    catalogPacks = cached.packs
                    fromCache = true
                }
                catalogError = err.message ?: "暂时连不上主题包源"
            }
            if (force && r.isSuccess && !store.lastCatalogFromCache) {
                onNotify("主题包清单已刷新（${r.getOrNull()?.packs?.size ?: 0} 套）")
            }
        } finally {
            loadingCatalog = false
        }
    }

    LaunchedEffect(Unit) {
        installedList = store.installedPacks()
        loadCatalog(force = false)
    }

    fun isUsingPack(packId: String): Boolean {
        val prefix = "tp_${packId}_"
        return currentConfig.background.startsWith(prefix) || currentConfig.palette.startsWith(prefix)
    }

    fun applyInstalledPack(pack: InstalledThemePack) {
        if (!isUsingPack(pack.manifest.id)) {
            ThemePackConfigSnapshot.save(context, pack.manifest.id, currentConfig)
        }
        onApplyConfig(pack.manifest.applyTo(currentConfig))
        onNotify("已启用「${pack.manifest.name}」主题包")
    }

    fun startDownload(entry: ThemePackEntry) {
        if (entry.id in downloadingIds) return
        downloadingIds = downloadingIds + entry.id
        progressMap[entry.id] = 0
        scope.launch {
            val r = store.downloadAndInstall(entry) { _, _, pct ->
                progressMap[entry.id] = pct
            }
            downloadingIds = downloadingIds - entry.id
            progressMap.remove(entry.id)
            installedList = store.installedPacks()
            r.onSuccess { pack ->
                if (animeConfigUsesPack(currentConfig, pack.manifest.id)) {
                    onApplyConfig(pack.manifest.applyTo(currentConfig))
                    onNotify("已更新并重新应用「${pack.manifest.name}」v${pack.manifest.version}")
                } else {
                    onNotify("已安装「${pack.manifest.name}」")
                }
            }.onFailure { err ->
                onNotify("下载失败：" + (err.message ?: "网络异常"))
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                importing = true
                val r = store.importFromUri(uri)
                importing = false
                installedList = store.installedPacks()
                r.onSuccess { pack ->
                    if (animeConfigUsesPack(currentConfig, pack.manifest.id)) {
                        onApplyConfig(pack.manifest.applyTo(currentConfig))
                        onNotify("已重新导入并应用「${pack.manifest.name}」")
                    } else {
                        onNotify("已导入「${pack.manifest.name}」")
                    }
                }.onFailure { err ->
                    onNotify("导入失败：" + (err.message ?: "不是有效的主题包 zip"))
                }
            }
        }
    }

    val launchImport = { if (!importing) importLauncher.launch(arrayOf("*/*")) }

    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        Box(Modifier.fillMaxWidth().background(solidPanelColor(0.94f))) {
            PageHero(
                title = "主题包中心",
                subtitle = "在线主题商店 · 本地 zip 导入 · 整套二次元主题一键换装",
                onBack = onBack,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = QmD.accentBg(),
                    border = BorderStroke(1.dp, QmD.borderSoft()),
                ) {
                    Text(
                        "已装 ${installedList.size}",
                        color = QmD.accent(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(solidPanelColor(0.94f))
                .padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val onlineSelected = selectedTab == 0
            Surface(
                onClick = { selectedTab = 0 },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                color = if (onlineSelected) QmD.accent() else solidPanelColor(0.98f),
                border = BorderStroke(1.dp, if (onlineSelected) QmD.accent() else QmD.border()),
            ) {
                Box(Modifier.fillMaxWidth().padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "🌐 在线主题包",
                        color = if (onlineSelected) Color.White else QmD.ink(),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            val installedSelected = selectedTab == 1
            Surface(
                onClick = {
                    selectedTab = 1
                    installedList = store.installedPacks()
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                color = if (installedSelected) QmD.accent() else solidPanelColor(0.98f),
                border = BorderStroke(1.dp, if (installedSelected) QmD.accent() else QmD.border()),
            ) {
                Box(Modifier.fillMaxWidth().padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "📦 已安装（${installedList.size}）",
                        color = if (installedSelected) Color.White else QmD.ink(),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }

        if (selectedTab == 0) {
            val topTags = remember(catalogPacks) {
                catalogPacks.flatMap { it.tags }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .map { it.key }
                    .take(10)
            }
            val filteredPacks = remember(catalogPacks, query, selectedTag) {
                val q = query.trim()
                catalogPacks.filter { e ->
                    val matchTag = selectedTag == null || selectedTag in e.tags
                    val matchQuery = q.isEmpty() ||
                        e.name.contains(q, ignoreCase = true) ||
                        e.work.contains(q, ignoreCase = true) ||
                        e.author.contains(q, ignoreCase = true) ||
                        e.tagline.contains(q, ignoreCase = true) ||
                        e.tags.any { it.contains(q, ignoreCase = true) }
                    matchTag && matchQuery
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 150.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // v2.32.0：本地导入不再藏在「已安装」标签页里，在线商店顶部直接可见
                item(key = "quick_import_top") {
                    SolidPanel(
                        modifier = Modifier.fillMaxWidth(),
                        color = if (LocalQmDark.current) Color(0xFF17263D).copy(alpha = 0.97f) else Color(0xFFF0F4FF).copy(alpha = 0.97f),
                        borderColor = QmD.accentLine(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
                        onClick = launchImport,
                    ) {
                        ImportBannerContent(importing = importing, onImport = launchImport)
                    }
                }

                item(key = "online_toolbar") {
                    SolidPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "主题包商店 · ${catalogPacks.size} 套可用",
                                    color = QmD.ink(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                val updatedMs = store.catalogUpdatedAt()
                                val timeText = if (updatedMs > 0L) {
                                    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(updatedMs))
                                } else {
                                    "尚未缓存"
                                }
                                Text("本地缓存：$timeText · 下载自动校验 SHA-256", color = QmD.sub(), fontSize = 10.5.sp)
                            }
                            TextButton(
                                onClick = { showSourceDialog = true },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            ) {
                                Text("主题源", color = QmD.sub(), fontSize = 12.sp)
                            }
                            Surface(
                                onClick = { if (!loadingCatalog) scope.launch { loadCatalog(force = true) } },
                                shape = RoundedCornerShape(50),
                                color = QmD.accentBg(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                ) {
                                    if (loadingCatalog) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 1.8.dp,
                                            color = QmD.accent(),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                    }
                                    Text(
                                        if (loadingCatalog) "刷新中" else "🔄 刷新",
                                        color = QmD.accent(),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                if (fromCache) {
                    item(key = "cache_banner") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = QmD.warnBg().copy(alpha = 0.97f),
                            border = BorderStroke(1.dp, QmD.warn().copy(alpha = 0.3f)),
                        ) {
                            Text(
                                "当前显示离线缓存清单（网络连不上新源），已安装包与本地导入仍可正常使用",
                                color = QmD.warn(),
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            )
                        }
                    }
                }

                val errMsg = catalogError
                if (errMsg != null && !fromCache && catalogPacks.isNotEmpty()) {
                    item(key = "err_banner") {
                        SolidPanel(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
                            Text(
                                "在线刷新未成功：$errMsg（继续显示当前列表）",
                                color = QmD.sub(),
                                fontSize = 11.sp,
                            )
                        }
                    }
                }

                // v2.32.0：搜索框 + 标签 chip 放进同一个高对比实色面板，壁纸再花也清晰可读
                item(key = "search_panel") {
                    SolidPanel(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = solidPanelColor(0.97f),
                        contentPadding = PaddingValues(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = { Text("搜索主题名称 / 作品 / 标签 / 作者", fontSize = 12.sp, color = QmD.sub()) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedTextColor = QmD.ink(),
                                    unfocusedTextColor = QmD.ink(),
                                    focusedBorderColor = QmD.accent(),
                                    unfocusedBorderColor = QmD.border(),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (topTags.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val allSelected = selectedTag == null
                                    Surface(
                                        onClick = { selectedTag = null },
                                        shape = RoundedCornerShape(50),
                                        color = if (allSelected) QmD.accent() else QmD.accentBg(),
                                        border = BorderStroke(1.dp, if (allSelected) QmD.accent() else QmD.accentLine()),
                                    ) {
                                        Text(
                                            "全部",
                                            color = if (allSelected) Color.White else QmD.accent(),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                    topTags.forEach { tag ->
                                        val sel = selectedTag == tag
                                        Surface(
                                            onClick = { selectedTag = if (sel) null else tag },
                                            shape = RoundedCornerShape(50),
                                            color = if (sel) QmD.accent() else QmD.accentBg(),
                                            border = BorderStroke(1.dp, if (sel) QmD.accent() else QmD.accentLine()),
                                        ) {
                                            Text(
                                                "#$tag",
                                                color = if (sel) Color.White else QmD.accent(),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (loadingCatalog && catalogPacks.isEmpty()) {
                    item(key = "loading_header") {
                        SolidPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = QmD.accent(),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("正在连接主题包源，拉取在线清单…", color = QmD.sub(), fontSize = 12.sp)
                            }
                        }
                    }
                    items(count = 3, key = { index -> "skeleton_$index" }) {
                        PackSkeletonCard()
                    }
                } else if (filteredPacks.isEmpty()) {
                    item(key = "empty_online") {
                        SolidPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("🫧", fontSize = 34.sp)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    if (catalogPacks.isEmpty()) {
                                        catalogError ?: "暂时没拉到在线主题包，可点上方「刷新」重试，或直接用本地导入 zip 包"
                                    } else {
                                        "没有找到匹配的主题包，换个关键词或标签试试"
                                    },
                                    color = QmD.sub(),
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    textAlign = TextAlign.Center,
                                )
                                if (catalogPacks.isEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Surface(
                                            onClick = { scope.launch { loadCatalog(force = true) } },
                                            shape = RoundedCornerShape(50),
                                            color = QmD.accent(),
                                        ) {
                                            Text(
                                                "重新拉取",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            )
                                        }
                                        Surface(
                                            onClick = launchImport,
                                            shape = RoundedCornerShape(50),
                                            color = QmD.accentBg(),
                                        ) {
                                            Text(
                                                "本地导入 zip",
                                                color = QmD.accent(),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(items = filteredPacks, key = { entry -> "online_${entry.id}" }) { entry ->
                        val installedPack = installedList.firstOrNull { it.id == entry.id }
                        OnlinePackCard(
                            entry = entry,
                            installedPack = installedPack,
                            inUse = isUsingPack(entry.id),
                            downloading = entry.id in downloadingIds,
                            progressPercent = progressMap[entry.id] ?: 0,
                            onDownload = { startDownload(entry) },
                            onApply = { if (installedPack != null) applyInstalledPack(installedPack) },
                            onDetail = { detailPackId = entry.id },
                        )
                    }
                }

                item(key = "advanced_source") {
                    SolidPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        onClick = { showSourceDialog = true },
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "⚙️ 高级：自定义主题源地址",
                                        color = QmD.ink(),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    val custom = store.customCatalogUrl()
                                    Text(
                                        if (custom.isBlank()) "当前使用官方默认源（点此设置第三方 / 自建主题源）" else "当前：$custom",
                                        color = QmD.sub(),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text("设置 ›", color = QmD.accent(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "支持标准 Jxau 主题包 pack.json 清单（schema: 1），主题包格式支持 preview / previewHd 封面字段。",
                                color = QmD.faint(),
                                fontSize = 10.5.sp,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 150.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "import_card") {
                    SolidPanel(
                        modifier = Modifier.fillMaxWidth(),
                        color = if (LocalQmDark.current) Color(0xFF17263D).copy(alpha = 0.97f) else Color(0xFFF0F4FF).copy(alpha = 0.97f),
                        borderColor = QmD.accentLine(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
                        onClick = launchImport,
                    ) {
                        ImportBannerContent(importing = importing, onImport = launchImport)
                    }
                }

                if (installedList.isEmpty()) {
                    item(key = "empty_installed") {
                        SolidPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(26.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("🎒", fontSize = 36.sp)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "暂无已安装主题包，去在线商店挑一套或点上方导入本地 zip 包吧～",
                                    color = QmD.sub(),
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(12.dp))
                                Surface(
                                    onClick = { selectedTab = 0 },
                                    shape = RoundedCornerShape(50),
                                    color = QmD.accent(),
                                ) {
                                    Text(
                                        "去在线商店逛逛",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(items = installedList, key = { pack -> "installed_${pack.id}" }) { pack ->
                        val entry = catalogPacks.firstOrNull { it.id == pack.id }
                        InstalledPackCard(
                            pack = pack,
                            entry = entry,
                            inUse = isUsingPack(pack.id),
                            downloading = pack.id in downloadingIds,
                            progressPercent = progressMap[pack.id] ?: 0,
                            onApply = { applyInstalledPack(pack) },
                            onUpdate = { if (entry != null) startDownload(entry) },
                            onUninstall = { uninstallTarget = pack },
                            onDetail = { detailPackId = pack.id },
                        )
                    }
                }
            }
        }
    }

    if (showSourceDialog) {
        var urlInput by remember { mutableStateOf(store.customCatalogUrl()) }
        AlertDialog(
            onDismissRequest = { showSourceDialog = false },
            title = { Text("自定义主题源地址", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("清单地址（留空使用官方源）", fontSize = 12.sp) },
                        placeholder = { Text("https://example.com/theme-packs/index.json", fontSize = 11.sp) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "提示：留空使用官方源；自定义源需为 https:// 开头的 JSON 清单地址。",
                        color = QmD.sub(),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                    )
                    Text(
                        "支持标准 Jxau 主题包 pack.json 清单（schema: 1）。保存后立即按新源刷新。",
                        color = QmD.faint(),
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = urlInput.trim()
                        runCatching { store.setCustomCatalogUrl(trimmed) }
                            .onSuccess {
                                showSourceDialog = false
                                onNotify(if (trimmed.isEmpty()) "已恢复官方默认主题源" else "自定义主题源已保存")
                                scope.launch { loadCatalog(force = true) }
                            }
                            .onFailure { err ->
                                onNotify(err.message ?: "主题源地址无效（需 https://）")
                            }
                    },
                ) {
                    Text("保存", color = QmD.accent(), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            runCatching { store.setCustomCatalogUrl("") }
                            showSourceDialog = false
                            onNotify("已清除自定义源，恢复官方源")
                            scope.launch { loadCatalog(force = true) }
                        },
                    ) {
                        Text("清除自定义源", color = QmD.warn(), fontSize = 12.sp)
                    }
                    TextButton(onClick = { showSourceDialog = false }) {
                        Text("取消", color = QmD.sub())
                    }
                }
            },
        )
    }

    val target = uninstallTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { uninstallTarget = null },
            title = { Text("卸载主题包", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    buildString {
                        append("确定卸载「${target.manifest.name}」（v${target.manifest.version}）吗？\n卸载后该包的壁纸、贴纸与配色文件将从本机删除。")
                        if (animeConfigUsesPack(currentConfig, target.id)) {
                            append("\n\n当前有素材正在使用该包：会自动恢复为你启用该包之前的配色/壁纸快照（若未捕获过快照则换回内置默认款），你单独搭配的其他设置将保留。")
                        }
                    },
                    color = QmD.sub(),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = target.id
                        val packName = target.manifest.name
                        uninstallTarget = null
                        val r = store.uninstall(id)
                        r.onSuccess {
                            installedList = store.installedPacks()
                            val snapshot = ThemePackConfigSnapshot.load(context, id)
                            val nextConfig = ThemePackConfigSnapshot.configAfterUninstall(currentConfig, id, snapshot)
                            ThemePackConfigSnapshot.clear(context, id)
                            if (nextConfig != currentConfig) {
                                onApplyConfig(nextConfig)
                                onNotify(if (snapshot != null) "已卸载「$packName」，已恢复启用前的配色/壁纸" else "已卸载「$packName」，仅替换该包素材为默认搭配")
                            } else {
                                onNotify("已卸载「$packName」")
                            }
                        }.onFailure { err ->
                            onNotify("卸载失败：" + (err.message ?: "未知错误"))
                        }
                    },
                ) {
                    Text("确认卸载", color = QmD.danger(), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { uninstallTarget = null }) {
                    Text("取消", color = QmD.sub())
                }
            },
        )
    }

    val activeDetailId = detailPackId
    val detailInstalled = installedList.firstOrNull { it.id == activeDetailId }
    val detailEntry = catalogPacks.firstOrNull { it.id == activeDetailId }
    if (activeDetailId != null && (detailInstalled != null || detailEntry != null)) {
        PackDetailDialog(
            packId = activeDetailId,
            entry = detailEntry,
            installedPack = detailInstalled,
            inUse = isUsingPack(activeDetailId),
            downloading = activeDetailId in downloadingIds,
            progressPercent = progressMap[activeDetailId] ?: 0,
            onDismiss = { detailPackId = null },
            onDownload = { entry -> startDownload(entry) },
            onApply = { pack -> applyInstalledPack(pack) },
        )
    }
}

@Composable
private fun PackSkeletonCard() {
    SolidPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(QmD.accentBg()),
            )
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth(0.7f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(QmD.borderSoft()))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth(0.45f).height(32.dp).clip(RoundedCornerShape(50)).background(QmD.accentBg()))
        }
    }
}

@Composable
private fun BoxScope.BannerBadgesAndText(
    name: String,
    work: String,
    tags: List<String>,
    topRightText: String,
    topRightColor: Color,
    onOpenDetail: () -> Unit,
) {
    Row(
        modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tags.take(2).forEach { tag ->
            Surface(shape = RoundedCornerShape(50), color = Color(0xB8101828)) {
                Text(
                    tag,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }

    Surface(
        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
        shape = RoundedCornerShape(50),
        color = topRightColor,
    ) {
        Text(
            topRightText,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }

    // 底部恒定深色渐变遮罩：文字绝不直接压在明亮封面上
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(80.dp)
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color(0xCC0B1220), Color(0xEB0B1220)),
                ),
            ),
    )

    Row(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            if (work.isNotBlank()) {
                Text(
                    work,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(1.dp))
            Text(
                name,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            onClick = onOpenDetail,
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.20f),
        ) {
            Text(
                "详情 ›",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun DownloadProgressBlock(progressPercent: Int) {
    Column(modifier = Modifier.width(118.dp), horizontalAlignment = Alignment.End) {
        Text(
            if (progressPercent > 0) "下载中 $progressPercent%" else "下载准备中…",
            color = QmD.accent(),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(5.dp))
        if (progressPercent > 0) {
            LinearProgressIndicator(
                progress = { (progressPercent.coerceIn(0, 100)) / 100f },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                color = QmD.accent(),
                trackColor = QmD.accentBg(),
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                color = QmD.accent(),
                trackColor = QmD.accentBg(),
            )
        }
    }
}

@Composable
private fun OnlinePackCard(
    entry: ThemePackEntry,
    installedPack: InstalledThemePack?,
    inUse: Boolean,
    downloading: Boolean,
    progressPercent: Int,
    onDownload: () -> Unit,
    onApply: () -> Unit,
    onDetail: () -> Unit,
) {
    val installedVer = installedPack?.version
    val previewBmp = rememberPackPreviewImage(entry.preview, entry.previewHd)
    val hasUpdate = hasThemePackUpdate(entry, installedPack)

    SolidPanel(modifier = Modifier.fillMaxWidth(), color = solidPanelColor(0.96f), contentPadding = PaddingValues(12.dp)) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(Color(entry.swatch), Color(entry.swatch2))))
                    .clickable(onClick = onDetail),
            ) {
                if (previewBmp != null) {
                    Image(
                        bitmap = previewBmp,
                        contentDescription = entry.name + " 封面",
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(0f, -0.5f),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        entry.name.take(2),
                        color = Color.White.copy(alpha = 0.18f),
                        fontSize = 60.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                val topRightText = when {
                    hasUpdate -> "可更新 v$installedVer → v${entry.version}"
                    inUse -> "使用中 ✓"
                    installedPack != null -> "已安装 v$installedVer"
                    else -> "v${entry.version}"
                }
                val topRightColor = when {
                    hasUpdate -> Color(0xFFD97706)
                    inUse -> Color(0xFF059669)
                    else -> Color(0xB8101828)
                }
                BannerBadgesAndText(
                    name = entry.name,
                    work = entry.work,
                    tags = entry.tags,
                    topRightText = topRightText,
                    topRightColor = topRightColor,
                    onOpenDetail = onDetail,
                )
            }

            Spacer(Modifier.height(9.dp))
            Text(
                "v${entry.version} · ${entry.bgCount} 壁纸 · ${entry.stickerCount} 贴纸 · ${entry.paletteCount} 配色 · ${String.format(Locale.US, "%.1f", entry.size / 1048576.0)} MB",
                color = QmD.sub(),
                fontSize = 11.sp,
            )
            val subInfo = listOf(entry.tagline, entry.author.takeIf { it.isNotBlank() }?.let { "作者：$it" } ?: "")
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (subInfo.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(subInfo, color = QmD.faint(), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    onClick = onDetail,
                    shape = RoundedCornerShape(50),
                    color = QmD.accentBg(),
                    border = BorderStroke(1.dp, QmD.accentLine().copy(alpha = 0.6f)),
                ) {
                    Text(
                        "详情预览",
                        color = QmD.accent(),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                    )
                }
                Spacer(Modifier.weight(1f))

                if (downloading) {
                    DownloadProgressBlock(progressPercent)
                } else when {
                    installedPack == null -> {
                        PillButton(text = "下载安装", bg = QmD.accent(), fg = Color.White, onClick = onDownload)
                    }
                    hasUpdate -> {
                        Surface(
                            onClick = onApply,
                            shape = RoundedCornerShape(50),
                            color = QmD.accentBg(),
                        ) {
                            Text(
                                "启用",
                                color = QmD.accent(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        PillButton(
                            text = "更新 v${entry.version}",
                            bg = QmD.accent(),
                            fg = Color.White,
                            onClick = onDownload,
                        )
                    }
                    else -> {
                        PillButton(
                            text = if (inUse) "已启用 ✓" else "一键启用",
                            bg = if (inUse) QmD.accentBg() else QmD.accent(),
                            fg = if (inUse) QmD.accent() else Color.White,
                            onClick = onApply,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstalledPackCard(
    pack: InstalledThemePack,
    entry: ThemePackEntry?,
    inUse: Boolean,
    downloading: Boolean,
    progressPercent: Int,
    onApply: () -> Unit,
    onUpdate: () -> Unit,
    onUninstall: () -> Unit,
    onDetail: () -> Unit,
) {
    val previewFile = remember(pack.dirPath) { File(pack.dir, "preview.jpg") }
    val previewBmp = rememberPackPreviewImage(
        primaryUrl = entry?.preview.orEmpty(),
        fallbackUrl = entry?.previewHd.orEmpty(),
        localFilePath = if (previewFile.isFile) previewFile.absolutePath else "",
    )
    val firstPalette = pack.manifest.palettes.firstOrNull()
    val hasUpdate = entry != null && hasThemePackUpdate(entry, pack)

    SolidPanel(modifier = Modifier.fillMaxWidth(), color = solidPanelColor(0.96f), contentPadding = PaddingValues(12.dp)) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(firstPalette?.swatch ?: 0xFF6366F1),
                                Color(firstPalette?.swatch2 ?: 0xFFF472B6),
                            ),
                        ),
                    )
                    .clickable(onClick = onDetail),
            ) {
                if (previewBmp != null) {
                    Image(
                        bitmap = previewBmp,
                        contentDescription = pack.manifest.name,
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(0f, -0.5f),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                BannerBadgesAndText(
                    name = pack.manifest.name,
                    work = pack.manifest.work.ifBlank { pack.manifest.name },
                    tags = pack.manifest.palettes.take(2).map { it.label },
                    topRightText = if (inUse) "使用中 ✓" else "已安装 v${pack.version}",
                    topRightColor = if (inUse) Color(0xFF059669) else Color(0xB8101828),
                    onOpenDetail = onDetail,
                )
            }

            if (pack.manifest.palettes.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    pack.manifest.palettes.take(6).forEach { pal ->
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(pal.swatch), Color(pal.swatch2)))),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "${pack.manifest.backgrounds.size} 壁纸 · ${pack.manifest.stickers.size} 贴纸 · " +
                            pack.manifest.palettes.joinToString(" / ") { it.label }.take(22),
                        color = QmD.faint(),
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (hasUpdate && entry != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    onClick = onUpdate,
                    enabled = !downloading,
                    shape = RoundedCornerShape(12.dp),
                    color = QmD.warnBg(),
                    border = BorderStroke(1.dp, QmD.warn().copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (downloading) "正在更新（$progressPercent%）…" else "🔼 发现新版本 v${pack.version} → v${entry.version} · 点击更新",
                            color = QmD.warn(),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = onDetail,
                    shape = RoundedCornerShape(50),
                    color = QmD.accentBg(),
                ) {
                    Text(
                        "详情预览",
                        color = QmD.accent(),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = onUninstall,
                    shape = RoundedCornerShape(50),
                    color = QmD.dangerBg(),
                    border = BorderStroke(1.dp, QmD.danger().copy(alpha = 0.25f)),
                ) {
                    Text(
                        "卸载",
                        color = QmD.danger(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
                PillButton(
                    text = if (inUse) "已启用 ✓" else "一键启用",
                    bg = if (inUse) QmD.accentBg() else QmD.accent(),
                    fg = if (inUse) QmD.accent() else Color.White,
                    onClick = onApply,
                )
            }
        }
    }
}

@Composable
private fun PillButton(
    text: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = bg) {
        Text(
            text = text,
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
        )
    }
}

/** v2.32.0：主题包详情预览弹窗（高清封面 + 配色 + 专属 Dock + 角色台词 + 下载/更新/启用）。 */
@Composable
private fun PackDetailDialog(
    packId: String,
    entry: ThemePackEntry?,
    installedPack: InstalledThemePack?,
    inUse: Boolean,
    downloading: Boolean,
    progressPercent: Int,
    onDismiss: () -> Unit,
    onDownload: (ThemePackEntry) -> Unit,
    onApply: (InstalledThemePack) -> Unit,
) {
    val manifest = installedPack?.manifest
    val title = manifest?.name ?: entry?.name.orEmpty()
    val work = manifest?.work?.ifBlank { manifest.name } ?: entry?.work ?: entry?.name.orEmpty()
    val author = manifest?.author?.ifBlank { null } ?: entry?.author
    val tagline = manifest?.tagline?.ifBlank { null } ?: entry?.tagline
    val description = manifest?.description?.ifBlank { null }
    val version = manifest?.version ?: entry?.version ?: 1
    val bgCount = manifest?.backgrounds?.size ?: entry?.bgCount ?: 0
    val stickerCount = manifest?.stickers?.size ?: entry?.stickerCount ?: 0
    val paletteCount = manifest?.palettes?.size ?: entry?.paletteCount ?: 1
    val quips = manifest?.quips?.takeIf { it.isNotEmpty() } ?: entry?.quips.orEmpty()
    val previewFile = installedPack?.let { File(it.dir, "preview.jpg") }
    val localPath = if (previewFile != null && previewFile.isFile) previewFile.absolutePath else ""
    val hdUrl = entry?.previewHd.orEmpty().ifBlank { entry?.preview.orEmpty() }
    val thumbUrl = entry?.preview.orEmpty()

    val heroBmp = rememberPackPreviewImage(
        primaryUrl = if (localPath.isBlank()) hdUrl else "",
        fallbackUrl = thumbUrl,
        localFilePath = localPath,
    )
    val cardBg = if (LocalQmDark.current) Color(0xFF101827) else Color.White
    val mutedBg = if (LocalQmDark.current) Color(0xFF192438) else Color(0xFFF4F6FC)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 760.dp),
            shape = RoundedCornerShape(26.dp),
            color = cardBg,
            border = BorderStroke(1.dp, QmD.accentLine()),
            shadowElevation = 16.dp,
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(228.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(entry?.swatch ?: manifest?.palettes?.firstOrNull()?.swatch ?: 0xFF6366F1L),
                                    Color(entry?.swatch2 ?: manifest?.palettes?.firstOrNull()?.swatch2 ?: 0xFFF472B6L),
                                ),
                            ),
                        ),
                ) {
                    if (heroBmp != null) {
                        Image(
                            bitmap = heroBmp,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            alignment = BiasAlignment(0f, -0.3f),
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(110.dp)
                            .background(
                                Brush.verticalGradient(listOf(Color.Transparent, Color(0xE60B1220))),
                            ),
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                        shape = RoundedCornerShape(50),
                        color = Color(0xB8101828),
                    ) {
                        Text(
                            if (installedPack != null) "已安装主题包 · v$version" else "在线主题包详情 · v$version",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    Surface(
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(34.dp),
                        shape = CircleShape,
                        color = Color(0xB8101828),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("✕", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        if (work.isNotBlank() && work != title) {
                            Text(work, color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(2.dp))
                        }
                        Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val desc = description ?: tagline
                    if (!desc.isNullOrBlank()) {
                        Text(desc, color = QmD.ink(), fontSize = 13.sp, lineHeight = 20.sp)
                    }
                    val meta = listOfNotNull(
                        author?.takeIf { it.isNotBlank() }?.let { "作者：$it" },
                        entry?.size?.takeIf { it > 0L }?.let { String.format(Locale.US, "%.1f MB", it / 1048576.0) },
                        installedPack?.takeIf { it.source == "local" }?.let { "本地导入" },
                    ).filter { !it.isNullOrBlank() }.joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(meta, color = QmD.sub(), fontSize = 11.5.sp)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        DetailStatTile("$bgCount", "壁纸", mutedBg, Modifier.weight(1f))
                        DetailStatTile("$stickerCount", "贴纸", mutedBg, Modifier.weight(1f))
                        DetailStatTile("$paletteCount", "配色", mutedBg, Modifier.weight(1f))
                        DetailStatTile(if (manifest != null) "${quips.size}" else "✦", "专属台词", mutedBg, Modifier.weight(1f))
                    }

                    // 配色色板
                    if (manifest != null && manifest.palettes.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("包含配色（${manifest.palettes.size} 套）", color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            manifest.palettes.chunked(2).forEach { rowPals ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    rowPals.forEach { pal ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = mutedBg,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .clip(CircleShape)
                                                        .background(Brush.linearGradient(listOf(Color(pal.swatch), Color(pal.swatch2)))),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Column {
                                                    Text(pal.label, color = QmD.ink(), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                    Text(pal.tagline, color = QmD.faint(), fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                    if (rowPals.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else if (entry != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(22.dp).clip(CircleShape).background(Color(entry.swatch)))
                            Box(Modifier.size(22.dp).clip(CircleShape).background(Color(entry.swatch2)))
                            Text("主题代表色板 · 安装后解锁全部 ${entry.paletteCount} 套配色", color = QmD.sub(), fontSize = 11.sp)
                        }
                    }

                    // 专属 Dock 预览
                    if (manifest != null) {
                        val dockLocals = manifest.resolvedDockLocals
                        if (dockLocals.isNotEmpty() && manifest.stickers.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("专属 Dock 导航图标", color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    dockLocals.take(4).forEach { local ->
                                        val spec = manifest.stickers.firstOrNull { it.local == local }
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = mutedBg,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                            ) {
                                                RimuruSticker(
                                                    key = manifest.full(local),
                                                    modifier = Modifier.size(38.dp),
                                                    circular = true,
                                                    contentScale = ContentScale.Crop,
                                                    alignment = Alignment.TopCenter,
                                                )
                                                Spacer(Modifier.height(3.dp))
                                                Text(
                                                    (spec?.label ?: "贴纸").take(4),
                                                    color = QmD.sub(),
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 角色专属台词预览
                        if (quips.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("角色专属看板娘台词（共 ${quips.size} 句）", color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                quips.take(4).forEachIndexed { idx, q ->
                                    val stKey = if (manifest.stickers.isNotEmpty()) {
                                        manifest.full(manifest.stickers[idx % manifest.stickers.size].local)
                                    } else manifest.full(manifest.resolvedDefaultMascotLocal)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(shape = CircleShape, color = QmD.accentBg(), modifier = Modifier.size(36.dp)) {
                                            Box(contentAlignment = Alignment.Center) {
                                                RimuruSticker(key = stKey, modifier = Modifier.size(32.dp), circular = true, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Surface(shape = RoundedCornerShape(12.dp), color = mutedBg, modifier = Modifier.weight(1f)) {
                                            Text(q, color = QmD.ink(), fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (installedPack != null && inUse) {
                        Text("✓ 当前主题正在使用该包主题搭配", color = QmD.ok(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    when {
                        downloading -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                LinearProgressIndicator(
                                    progress = { (progressPercent.coerceIn(0, 100)) / 100f },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                                    color = QmD.accent(),
                                    trackColor = QmD.accentBg(),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("正在下载并校验包体 ${if (progressPercent > 0) "$progressPercent%" else "…"}", color = QmD.accent(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        installedPack == null && entry != null -> {
                            Surface(
                                onClick = { onDownload(entry) },
                                shape = RoundedCornerShape(50),
                                color = QmD.accent(),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                    Text("立即下载安装（${String.format(Locale.US, "%.1f", entry.size / 1048576.0)} MB）", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                        installedPack != null -> {
                            val hasUpdate = entry != null && hasThemePackUpdate(entry, installedPack)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    onClick = { onApply(installedPack) },
                                    shape = RoundedCornerShape(50),
                                    color = if (hasUpdate) QmD.accentBg() else QmD.accent(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            if (hasUpdate) "先用当前版本" else "一键应用到当前主题",
                                            color = if (hasUpdate) QmD.accent() else Color.White,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                }
                                if (hasUpdate && entry != null) {
                                    Surface(
                                        onClick = { onDownload(entry) },
                                        shape = RoundedCornerShape(50),
                                        color = QmD.accent(),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                            Text("更新到 v${entry.version}", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailStatTile(value: String, label: String, bg: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(14.dp), color = bg, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, color = QmD.accent(), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(2.dp))
            Text(label, color = QmD.sub(), fontSize = 10.5.sp)
        }
    }
}
