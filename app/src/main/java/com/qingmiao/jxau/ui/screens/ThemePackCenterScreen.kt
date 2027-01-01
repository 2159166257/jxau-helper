package com.qingmiao.jxau.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.InstalledThemePack
import com.qingmiao.jxau.data.ThemePackEntry
import com.qingmiao.jxau.data.ThemePackRegistry
import com.qingmiao.jxau.data.ThemePackStore
import com.qingmiao.jxau.data.animeConfigUsesPack
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    val progressMap = remember { mutableStateMapOf<String, Int>() }
    var downloadingIds by remember { mutableStateOf(setOf<String>()) }

    val registryRevision = ThemePackRegistry.revision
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
                onNotify("已安装「${pack.manifest.name}」")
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
                    onNotify("已导入「${pack.manifest.name}」")
                }.onFailure { err ->
                    onNotify("导入失败：" + (err.message ?: "不是有效的主题包 zip"))
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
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

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val onlineSelected = selectedTab == 0
            Surface(
                onClick = { selectedTab = 0 },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                color = if (onlineSelected) QmD.accent() else QmD.card(),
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
                color = if (installedSelected) QmD.accent() else QmD.card(),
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
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 130.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "online_toolbar") {
                    QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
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
                                Text("本地缓存：$timeText · 下载自动校验", color = QmD.sub(), fontSize = 10.5.sp)
                            }
                            TextButton(
                                onClick = { showSourceDialog = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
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
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                            color = QmD.warnBg(),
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
                        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = QmD.accentBg()) {
                            Text(
                                "在线刷新未成功：$errMsg（继续显示当前列表）",
                                color = QmD.sub(),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                item(key = "search_box") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("搜索主题名称 / 作品 / 标签 / 作者", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (topTags.isNotEmpty()) {
                    item(key = "tag_row") {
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

                if (loadingCatalog && catalogPacks.isEmpty()) {
                    item(key = "loading_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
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
                    items(count = 3, key = { index -> "skeleton_$index" }) {
                        PackSkeletonCard()
                    }
                } else if (filteredPacks.isEmpty()) {
                    item(key = "empty_online") {
                        QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("🫧", fontSize = 34.sp)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    if (catalogPacks.isEmpty()) {
                                        catalogError ?: "暂时没拉到在线主题包，可点上方「刷新」重试，或直接本地导入 zip 包"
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
                                            onClick = { selectedTab = 1 },
                                            shape = RoundedCornerShape(50),
                                            color = QmD.accentBg(),
                                        ) {
                                            Text(
                                                "去本地导入",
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
                        )
                    }
                }

                item(key = "advanced_source") {
                    QmCard(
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
                                "支持标准 Jxau 主题包 pack.json 清单（schema: 1）。",
                                color = QmD.faint(),
                                fontSize = 10.5.sp,
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 130.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "import_card") {
                    Surface(
                        onClick = { if (!importing) importLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = QmD.accentBg(),
                        border = BorderStroke(1.2.dp, QmD.accentLine()),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (importing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 2.6.dp,
                                    color = QmD.accent(),
                                )
                            } else {
                                Text("📂", fontSize = 28.sp)
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (importing) "正在导入并校验主题包…" else "📂 本地导入主题包（.zip）",
                                    color = QmD.accent(),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "支持微信 / QQ / 文件管理器里的 zip 主题包，自动校验包体",
                                    color = QmD.sub(),
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }

                if (installedList.isEmpty()) {
                    item(key = "empty_installed") {
                        QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(26.dp)) {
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
                        InstalledPackCard(
                            pack = pack,
                            inUse = isUsingPack(pack.id),
                            onApply = { applyInstalledPack(pack) },
                            onUninstall = { uninstallTarget = pack },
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
                        singleLine = true,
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
                    "确定卸载「${target.manifest.name}」（v${target.manifest.version}）吗？\n卸载后该包的壁纸、贴纸与配色文件将从本机删除。",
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
                            if (animeConfigUsesPack(currentConfig, id) ||
                                currentConfig.background.startsWith("tp_${id}_") ||
                                currentConfig.palette.startsWith("tp_${id}_")
                            ) {
                                onApplyConfig(
                                    currentConfig.copy(
                                        background = "tatami",
                                        palette = "azure",
                                        mascot = "stand_blue",
                                        buttonIcon = "dango",
                                    ),
                                )
                                onNotify("已卸载「$packName」，当前主题已切回默认搭配")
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
}

@Composable
private fun PackSkeletonCard() {
    QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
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
private fun OnlinePackCard(
    entry: ThemePackEntry,
    installedPack: InstalledThemePack?,
    inUse: Boolean,
    downloading: Boolean,
    progressPercent: Int,
    onDownload: () -> Unit,
    onApply: () -> Unit,
) {
    val installedVer = installedPack?.version
    QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(Color(entry.swatch), Color(entry.swatch2)))),
            ) {
                Row(
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    entry.tags.take(2).forEach { tag ->
                        Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.24f)) {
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

                if (inUse) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF059669),
                    ) {
                        Text(
                            "使用中 ✓",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                } else if (installedPack != null) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.28f),
                    ) {
                        Text(
                            "已安装 v$installedVer",
                            color = Color.White,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    if (entry.work.isNotBlank()) {
                        Text(
                            entry.work,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        entry.name,
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (installedVer != null && entry.version > installedVer) {
                    Text("有新版本", color = QmD.warn(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    Text(
                        when {
                            inUse -> "已应用到当前主题"
                            installedPack != null -> "已安装，可直接启用"
                            else -> "主题包商店精选"
                        },
                        color = QmD.faint(),
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (downloading) {
                    Column(modifier = Modifier.width(150.dp), horizontalAlignment = Alignment.End) {
                        Text(
                            if (progressPercent > 0) "下载中 $progressPercent%" else "下载准备中…",
                            color = QmD.accent(),
                            fontSize = 11.5.sp,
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
                } else when {
                    installedPack == null -> {
                        PillButton(text = "下载安装", bg = QmD.accent(), fg = Color.White, onClick = onDownload)
                    }
                    entry.version > (installedVer ?: 0) -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                            PillButton(
                                text = "更新到 v${entry.version}",
                                bg = QmD.accent(),
                                fg = Color.White,
                                onClick = onDownload,
                            )
                        }
                    }
                    else -> {
                        PillButton(
                            text = "一键启用",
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
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun InstalledPackCard(
    pack: InstalledThemePack,
    inUse: Boolean,
    onApply: () -> Unit,
    onUninstall: () -> Unit,
) {
    val previewFile = remember(pack.dirPath) { File(pack.dir, "preview.jpg") }
    val previewBitmap = remember(previewFile.absolutePath, previewFile.lastModified()) {
        if (previewFile.isFile) {
            runCatching { BitmapFactory.decodeFile(previewFile.absolutePath)?.asImageBitmap() }.getOrNull()
        } else {
            null
        }
    }
    val firstPalette = pack.manifest.palettes.firstOrNull()

    QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = pack.manifest.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(firstPalette?.swatch ?: 0xFF6366F1L),
                                        Color(firstPalette?.swatch2 ?: 0xFFF472B6L),
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            pack.manifest.name.take(1),
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))

                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            pack.manifest.name,
                            color = QmD.ink(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "v${pack.manifest.version}",
                            color = QmD.accent(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    val sourceText = if (pack.source == "local") "本地导入" else "在线安装"
                    Text(
                        "${pack.manifest.work.ifBlank { pack.manifest.name }} · $sourceText",
                        color = QmD.sub(),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${pack.manifest.backgrounds.size} 壁纸 · ${pack.manifest.stickers.size} 贴纸 · ${pack.manifest.palettes.size} 配色",
                        color = QmD.faint(),
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
                                .background(Color(pal.swatch))
                                .background(Brush.linearGradient(listOf(Color(pal.swatch), Color(pal.swatch2)))),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        pack.manifest.palettes.joinToString(" / ") { it.label }.take(28),
                        color = QmD.faint(),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (inUse) {
                    Surface(shape = RoundedCornerShape(50), color = QmD.okBg()) {
                        Text(
                            "使用中 ✓",
                            color = QmD.ok(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }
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
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                PillButton(
                    text = "一键启用",
                    bg = QmD.accent(),
                    fg = Color.White,
                    onClick = onApply,
                )
            }
        }
    }
}

