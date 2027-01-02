package com.qingmiao.jxau.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.qingmiao.jxau.data.ANIME_BUTTON_SHAPES
import com.qingmiao.jxau.data.ANIME_CARD_STYLES
import com.qingmiao.jxau.data.ANIME_CUSTOM_BG_FILE
import com.qingmiao.jxau.data.ANIME_CUSTOM_BTN_FILE
import com.qingmiao.jxau.data.ANIME_WALLPAPER_FITS
import com.qingmiao.jxau.data.AnimeBackground
import com.qingmiao.jxau.data.AnimePalette
import com.qingmiao.jxau.data.AnimeSticker
import com.qingmiao.jxau.data.AnimeThemeConfig
import com.qingmiao.jxau.data.ThemePackRegistry
import com.qingmiao.jxau.data.allAnimeBackgrounds
import com.qingmiao.jxau.data.allAnimeBgSeries
import com.qingmiao.jxau.data.allAnimePalettes
import com.qingmiao.jxau.data.allAnimeStickerSeries
import com.qingmiao.jxau.data.allAnimeStickers
import com.qingmiao.jxau.data.animeCharacterBadgeLabel
import com.qingmiao.jxau.data.animeCharacterLabel
import com.qingmiao.jxau.data.animeDefaultMascotForSeries
import com.qingmiao.jxau.data.animePaletteOf
import com.qingmiao.jxau.data.animeStickerOf
import com.qingmiao.jxau.data.suggestedPaletteForBgSeries
import com.qingmiao.jxau.ui.components.AnimeBackdrop
import com.qingmiao.jxau.data.AnimeWallpaperMath
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.RimuruJellyButton
import com.qingmiao.jxau.ui.components.RimuruSticker
import com.qingmiao.jxau.ui.components.WallpaperInteractivePreview
import com.qingmiao.jxau.ui.components.rememberPackImageBitmap
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * v2.27.0 二次元主题工坊：萌王利姆路 / 初音未来 / 芙宁娜 / 蕾姆 / 史莱姆跨角色主题。
 * 实时预览 + 6 套配色 / 38 张内置壁纸（分角色筛选）+ 动态星空 + 相册自定义 / 3 种卡片风格 /
 * 64 张跨角色贴纸按键图案 / 可自定义看板娘 / 萌图收藏馆。
 */
@Composable
fun AnimeThemeScreen(
    config: AnimeThemeConfig,
    darkTheme: Boolean,
    onChange: (AnimeThemeConfig) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedSticker by remember { mutableStateOf<AnimeSticker?>(null) }
    var bgSeries by remember { mutableStateOf("all") }
    var stickerSeries by remember { mutableStateOf("all") }
    var mascotSeries by remember { mutableStateOf("all") }
    var showPackCenter by remember { mutableStateOf(false) }
    val packRev = ThemePackRegistry.revision

    fun update(transform: (AnimeThemeConfig) -> AnimeThemeConfig) {
        onChange(transform(config))
    }

    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { saveCustomBackground(context, uri) }
                if (ok) {
                    update { it.copy(background = "custom", customBgStamp = System.currentTimeMillis()) }
                    onNotify("自定义背景已保存到本机")
                } else {
                    onNotify("读取图片失败，请换一张图片重试")
                }
            }
        }
    }
    val btnIconPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { saveCustomButtonIcon(context, uri) }
                if (ok) {
                    update { it.copy(buttonIcon = "custom", customIconStamp = System.currentTimeMillis()) }
                    onNotify("自定义按键图案已保存到本机")
                } else {
                    onNotify("读取图片失败，请换一张图片重试")
                }
            }
        }
    }

    val charLabel = animeCharacterLabel(config)
    val charBadge = animeCharacterBadgeLabel(config)
    val bgList = remember(packRev) { allAnimeBackgrounds() }
    val bgSerList = remember(packRev) { allAnimeBgSeries() }
    val stSerList = remember(packRev) { allAnimeStickerSeries() }
    val filteredBgs = remember(bgSeries, packRev) {
        allAnimeBackgrounds().filter {
            bgSeries == "all" || it.series == bgSeries || it.key in listOf("none", "starry", "custom")
        }
    }
    val filteredStickers = remember(stickerSeries, packRev) {
        allAnimeStickers().filter { stickerSeries == "all" || it.series == stickerSeries }
    }
    val filteredMascots = remember(mascotSeries, packRev) {
        allAnimeStickers().filter { !it.circleOk && (mascotSeries == "all" || it.series == mascotSeries) }
    }

    if (showPackCenter) {
        ThemePackCenterScreen(
            currentConfig = config,
            onApplyConfig = { next -> onChange(next.copy(enabled = true)) },
            onNotify = onNotify,
            onBack = { showPackCenter = false },
        )
        return
    }

    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero(
            title = "${charLabel}主题工坊",
            subtitle = "$charBadge · 萌王 / 初音 / 芙宁娜 / 蕾姆 / 千夏 / 史莱姆 跨角色主题打造",
            onBack = onBack,
        ) {
            Surface(
                onClick = onBack,
                shape = RoundedCornerShape(50),
                color = if (config.enabled) QmD.accent() else QmD.accentBg(),
                border = BorderStroke(1.dp, QmD.accentLine()),
            ) {
                Text(
                    if (config.enabled) "主题已开启" else "主题未开启",
                    color = if (config.enabled) Color.White else QmD.accent(),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 0. 主题包中心入口
            item(key = "pack_center_entry") {
                QmCard(
                    modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(0.dp),
                    onClick = { showPackCenter = true },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(QmD.accent(), QmD.accent().copy(alpha = 0.82f), QmD.accent().copy(alpha = 0.66f)),
                                ),
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("✦", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("二次元主题包工坊", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "在线下载 Galgame 主题包 · 本地导入 zip · 一键换装",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.22f)) {
                            Text(
                                "进入 →",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            // 总开关 + 实时预览
            item(key = "master") {
                QmCard(
                    modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("$charLabel · 二次元主题", color = QmD.ink(), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    if (config.enabled) "已全局生效：页面、卡片、按钮与底部导航都会换上二次元主题" else "打开开关即可预览，随时可一键恢复经典外观",
                                    color = QmD.sub(),
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                )
                            }
                            Switch(
                                checked = config.enabled,
                                onCheckedChange = { checked ->
                                    update { it.copy(enabled = checked) }
                                    onNotify(if (checked) "$charLabel 主题已开启" else "已恢复经典外观")
                                },
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        ThemeLivePreview(config = config.copy(enabled = true), darkTheme = darkTheme)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!config.enabled) {
                                RimuruJellyButton(
                                    text = "启用$charLabel 主题",
                                    stickerKey = config.buttonIcon,
                                    onClick = {
                                        update { it.copy(enabled = true) }
                                        onNotify("$charLabel 主题已开启，去首页看看吧～")
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                TextButton(
                                    onClick = {
                                        update { AnimeThemeConfig(enabled = true) }
                                        onNotify("已恢复默认搭配")
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text("恢复默认搭配", fontSize = 12.5.sp) }
                                TextButton(
                                    onClick = {
                                        update { it.copy(enabled = false) }
                                        onNotify("已恢复经典外观")
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text("暂时关闭主题", fontSize = 12.5.sp) }
                            }
                        }
                    }
                }
            }

            // 0.5 旧版内置主题找回提示（仅当引用了未安装的经典迁移包时显示）
            item(key = "legacy_restore") {
                WorkshopLegacyRestoreCard(
                    config = config,
                    onOpenStore = { showPackCenter = true },
                )
            }

            // 0.6 DIY 配色工坊（双主色即时生成 + 壁纸智能取色 + 自制配色管理）
            item(key = "palette_studio") {
                WorkshopPaletteStudioCard(
                    config = config,
                    onApplyConfig = { next -> onChange(next) },
                    onNotify = onNotify,
                )
            }

            // 1. 配色
            item(key = "palettes") {
                val palList = remember(packRev) { allAnimePalettes() }
                SectionCard(title = "主题配色（${palList.size} 套）", subtitle = "内置经典动漫配色 + 已安装主题包专属配色，自动适配浅色 / 深色模式；选中主题包配色会自动联动同包壁纸与看板娘") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        palList.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { palette ->
                                    PaletteTile(
                                        palette = palette,
                                        selected = config.palette == palette.key,
                                        onClick = {
                                            update { cur ->
                                                val pack = ThemePackRegistry.packOfKey(palette.key)
                                                val targetSeries = pack?.manifest?.seriesKey ?: when (palette.key) {
                                                    "miku", "furina", "rem" -> palette.key
                                                    "sunna", "sunna_pink" -> "sunna"
                                                    else -> null
                                                }
                                                if (pack != null) {
                                                    pack.manifest.applyTo(cur).copy(palette = palette.key)
                                                } else if (targetSeries != null && animeStickerOf(cur.mascot).series != targetSeries) {
                                                    cur.copy(palette = palette.key, mascot = animeDefaultMascotForSeries(targetSeries))
                                                } else cur.copy(palette = palette.key)
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 2. 背景
            item(key = "backgrounds") {
                SectionCard(
                    title = "背景壁纸（${bgList.count { (it.drawableName != null && it.key != "custom") || it.packId.isNotBlank() }} 张）",
                    subtitle = "内置角色插画 + 已安装主题包壁纸，本地离线渲染；可调遮罩与构图",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SeriesChip("all", "全部", bgSeries == "all") { bgSeries = "all" }
                            bgSerList.forEach { s ->
                                SeriesChip(s.key, s.label, bgSeries == s.key) { bgSeries = s.key }
                            }
                        }
                        filteredBgs.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { bg ->
                                    BackgroundTile(
                                        bg = bg,
                                        selected = config.background == bg.key,
                                        config = config,
                                        darkTheme = darkTheme,
                                        onClick = {
                                            if (bg.key == "custom") {
                                                if (File(context.filesDir, ANIME_CUSTOM_BG_FILE).exists()) {
                                                    update { it.copy(background = "custom", customBgStamp = System.currentTimeMillis()) }
                                                } else {
                                                    bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                }
                                            } else {
                                                val pack = ThemePackRegistry.packBySeries(bg.series)
                                                val suggested = suggestedPaletteForBgSeries(bg.series)
                                                update {
                                                    if (pack != null) {
                                                        pack.manifest.applyTo(it).copy(background = bg.key, enabled = it.enabled)
                                                    } else {
                                                        val nextPal = if (bg.key in listOf("none", "starry", "custom")) it.palette else (suggested ?: it.palette)
                                                        val targetSeries = when (bg.series) {
                                                            "miku", "furina", "rem", "sunna" -> bg.series
                                                            else -> null
                                                        }
                                                        val nextMascot = if (targetSeries != null && animeStickerOf(it.mascot).series != targetSeries) {
                                                            animeDefaultMascotForSeries(targetSeries)
                                                        } else it.mascot
                                                        it.copy(
                                                            background = bg.key,
                                                            palette = nextPal,
                                                            mascot = nextMascot,
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            shape = RoundedCornerShape(50),
                            color = QmD.accentBg(),
                            border = BorderStroke(1.dp, QmD.accentLine()),
                        ) {
                            Text(
                                "从相册更换自定义壁纸",
                                color = QmD.accent(),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        if (config.background == "custom") {
                            Text("已启用相册壁纸", color = QmD.sub(), fontSize = 11.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("壁纸比例适配（与顶部壁纸速调面板完全联动）", color = QmD.sub(), fontSize = 11.5.sp)
                    Spacer(Modifier.height(5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        ANIME_WALLPAPER_FITS.forEach { (fkey, flabel) ->
                            ChoicePill(
                                text = flabel.substringBefore(" · "),
                                selected = config.wallpaperFit == fkey,
                                onClick = { update { it.copy(wallpaperFit = fkey) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (config.wallpaperFit == AnimeWallpaperMath.CROP && config.background !in listOf("none", "starry")) {
                        Spacer(Modifier.height(10.dp))
                        WallpaperInteractivePreview(
                            config = config,
                            dark = darkTheme,
                            onChange = { next -> onChange(next) },
                            modifier = Modifier.fillMaxWidth().height(168.dp).clip(RoundedCornerShape(16.dp)),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("壁纸柔光遮罩（越高文字越清晰） · ${(config.scrim * 100).toInt()}%", color = QmD.sub(), fontSize = 11.5.sp)
                    Slider(
                        value = config.scrim.coerceIn(0f, 0.85f),
                        onValueChange = { v -> update { it.copy(scrim = (v * 100).toInt() / 100f) } },
                        valueRange = 0f..0.85f,
                        modifier = Modifier.fillMaxWidth().height(32.dp),
                    )
                }
            }

            // 3. 按键图案
            item(key = "button-icons") {
                SectionCard(
                    title = "按键图案（${allAnimeStickers().size} 款跨角色贴纸）",
                    subtitle = "内置萌王 / 初音 / 芙宁娜 / 蕾姆 / 千夏 + 已安装主题包角色贴纸，选一枚作为底部导航首页图标、快捷按钮与主题按钮装饰",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SeriesChip("all", "全部", stickerSeries == "all") { stickerSeries = "all" }
                        stSerList.forEach { (key, label) ->
                            SeriesChip(key, label, stickerSeries == key) { stickerSeries = key }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    ButtonIconGrid(
                        current = config.buttonIcon,
                        stickers = filteredStickers,
                        onSelect = { key ->
                            update { it.copy(buttonIcon = key) }
                            if (key == "custom") {
                                btnIconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("按钮圆角形状", color = QmD.sub(), fontSize = 11.5.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ANIME_BUTTON_SHAPES.forEach { (key, label) ->
                            ChoicePill(
                                text = label,
                                selected = config.buttonShape == key,
                                onClick = { update { it.copy(buttonShape = key) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    SwitchRow(
                        title = "底部导航萌系图标",
                        subtitle = "首页 / 课表 / 服务 / 我的 与右侧按钮换上主题贴纸",
                        checked = config.navIconsEnabled,
                        onCheckedChange = { v -> update { it.copy(navIconsEnabled = v) } },
                    )
                }
            }

            // 3.5 大师进阶控件
            item(key = "master_controls") {
                WorkshopMasterControlsCard(
                    config = config,
                    onApplyConfig = { next -> onChange(next) },
                )
            }

            // 3.6 配方收藏与分享
            item(key = "recipes") {
                WorkshopRecipeCard(
                    config = config,
                    onApplyConfig = { next -> onChange(next) },
                    onNotify = onNotify,
                )
            }

            // 4. 卡片与通透度
            item(key = "cards") {
                SectionCard(title = "卡片与通透度", subtitle = "让信息卡片以不同质感浮在壁纸之上，最低可调至 5% 纯享透明") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ANIME_CARD_STYLES.forEach { (key, label) ->
                            ChoicePill(
                                text = label,
                                selected = config.cardStyle == key,
                                onClick = { update { it.copy(cardStyle = key) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("卡片不透明度 · ${(config.cardOpacity * 100).toInt()}%", color = QmD.sub(), fontSize = 11.5.sp)
                    Slider(
                        value = config.cardOpacity.coerceIn(0.05f, 1.0f),
                        onValueChange = { v -> update { it.copy(cardOpacity = (v * 100).toInt() / 100f) } },
                        valueRange = 0.05f..1.0f,
                        modifier = Modifier.fillMaxWidth().height(32.dp),
                    )
                    SwitchRow(
                        title = "全局联动透明度",
                        subtitle = "关闭后仅卡片透气，文字与页面底色保持清晰（适合低透明度时使用）",
                        checked = config.globalUiOpacity,
                        onCheckedChange = { v -> update { it.copy(globalUiOpacity = v) } },
                    )
                }
            }

            // 5. 看板娘与装饰
            item(key = "mascot") {
                SectionCard(title = "$charLabel 看板娘与装饰", subtitle = "右下角常驻看板娘，点她可以对话；支持 60 款跨角色 Q 版形象") {
                    SwitchRow(
                        title = "看板娘挂件",
                    subtitle = "屏幕右下角悬浮一位 Q 版萌王 / 初音 / 芙宁娜 / 蕾姆 / 千夏角色立绘",
                        checked = config.mascotEnabled,
                        onCheckedChange = { v -> update { it.copy(mascotEnabled = v) } },
                    )
                    if (config.mascotEnabled) {
                        Spacer(Modifier.height(8.dp))
                        Text("选择看板娘形象", color = QmD.sub(), fontSize = 11.5.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SeriesChip("all", "全部", mascotSeries == "all") { mascotSeries = "all" }
                            stSerList.forEach { (key, label) ->
                                SeriesChip(key, label, mascotSeries == key) { mascotSeries = key }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            filteredMascots.chunked(5).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    row.forEach { sticker ->
                                        StickerPickCell(
                                            sticker = sticker,
                                            selected = config.mascot == sticker.key,
                                            onClick = { update { it.copy(mascot = sticker.key) } },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    SwitchRow(
                        title = "史莱姆漂浮气泡",
                        subtitle = "背景上缓缓上浮的果冻气泡与高光，灵动不抢眼",
                        checked = config.bubblesEnabled,
                        onCheckedChange = { v -> update { it.copy(bubblesEnabled = v) } },
                    )
                    SwitchRow(
                        title = "首页主题横幅",
                        subtitle = "在首页显示「今天想换成什么风格？」快捷入口",
                        checked = config.homeBannerEnabled,
                        onCheckedChange = { v -> update { it.copy(homeBannerEnabled = v) } },
                    )
                }
            }

            // 6. 萌图收藏馆
            item(key = "gallery") {
                SectionCard(
                    title = "萌图收藏馆 · ${allAnimeStickers().size} 款跨角色贴纸",
                    subtitle = "点任意一张放大欣赏，并可一键设为按键图案或看板娘",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SeriesChip("all", "全部", stickerSeries == "all") { stickerSeries = "all" }
                            stSerList.forEach { (key, label) ->
                                SeriesChip(key, label, stickerSeries == key) { stickerSeries = key }
                            }
                        }
                        filteredStickers.chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { sticker ->
                                    GalleryCell(
                                        sticker = sticker,
                                        isButtonIcon = config.buttonIcon == sticker.key,
                                        isMascot = config.mascot == sticker.key,
                                        onClick = { selectedSticker = sticker },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }

            item(key = "about") {
                Text(
                    "二次元主题为江农 helper 原创主题功能；内置壁纸与贴纸来自 Safebooru 公开同人图集（含《关于我转生变成史莱姆这档事》萌王利姆路与史莱姆、《VOCALOID》初音未来、《原神》芙宁娜、《Re:从零开始的异世界生活》蕾姆、《绝区零》千夏（Sunna / 妄想天使）等），在线主题包（含千恋万花、魔女的夜宴、灵感满溢的甜蜜创想等 Galgame 角色主题）在设备下载后离线可用，亦可从本地 zip 导入。所有同人素材仅作个人主题装饰，著作权归原作者及各作品版权方所有（包内 pack.json / README.txt 记录来源 ID 与出处）；本功能不收集、不上传任何用户数据。",
                    color = QmD.faint(),
                    fontSize = 10.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }
        }
    }

    selectedSticker?.let { sticker ->
        StickerPreviewDialog(
            sticker = sticker,
            config = config,
            darkTheme = darkTheme,
            onDismiss = { selectedSticker = null },
            onSetButtonIcon = {
                update { it.copy(buttonIcon = sticker.key) }
                onNotify("已把「${sticker.label}」设为按键图案")
                selectedSticker = null
            },
            onSetMascot = {
                update { it.copy(mascot = sticker.key, mascotEnabled = true) }
                onNotify("已把「${sticker.label}」设为看板娘")
                selectedSticker = null
            },
        )
    }
}

@Composable
private fun SeriesChip(key: String, label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) QmD.accent() else QmD.borderSoft().copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (selected) QmD.accent() else QmD.border()),
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else QmD.sub(),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun ThemeLivePreview(config: AnimeThemeConfig, darkTheme: Boolean) {
    val palette = animePaletteOf(config.palette)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(224.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.5.dp, QmD.accentLine(), RoundedCornerShape(22.dp)),
    ) {
        AnimeBackdrop(config = config, dark = darkTheme, modifier = Modifier.matchParentSize())
        Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("jxa", color = QmD.ink(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("//", color = QmD.accent(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("os", color = QmD.ink(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(50), color = QmD.card().copy(alpha = 0.85f)) {
                    Text(
                        "${palette.label} · ${config.backgroundLet()}",
                        color = QmD.accent(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(11.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("第 12 周 · 周四", color = QmD.sub(), fontSize = 9.5.sp)
                        Spacer(Modifier.height(2.dp))
                        Text("高等数学 A", color = QmD.ink(), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(2.dp))
                        Text("08:00 · 三教 302", color = QmD.sub(), fontSize = 9.5.sp)
                    }
                    RimuruSticker(
                        key = config.buttonIcon,
                        modifier = Modifier.size(42.dp),
                        circular = true,
                        contentDescription = null,
                    )
                }
                Spacer(Modifier.height(9.dp))
                RimuruJellyButton(
                    text = "开始上课",
                    stickerKey = config.buttonIcon,
                    onClick = {},
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(QmD.card().copy(alpha = 0.92f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                val navKeys = if (config.navIconsEnabled) {
                    listOf(config.buttonIcon, "head_hug", "bubble", "head_mask")
                } else {
                    emptyList()
                }
                if (navKeys.isNotEmpty()) {
                    navKeys.forEach { key ->
                        RimuruSticker(
                            key = key,
                            modifier = Modifier.size(22.dp).clip(if (key == "head_hug" || key == "head_mask") CircleShape else RoundedCornerShape(6.dp)),
                            circular = key == "head_hug" || key == "head_mask",
                        )
                    }
                } else {
                    Text("经典导航图标", color = QmD.sub(), fontSize = 9.sp)
                }
            }
        }
        if (config.mascotEnabled) {
            RimuruSticker(
                key = config.mascot,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 34.dp).height(58.dp).width(56.dp),
                contentDescription = null,
            )
        }
    }
}

private fun AnimeThemeConfig.backgroundLet(): String =
    allAnimeBackgrounds().firstOrNull { it.key == background }?.label ?: "背景"

@Composable
private fun SectionCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    QmCard(
        modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
    ) {
        Column {
            Text(title, color = QmD.ink(), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = QmD.sub(), fontSize = 11.sp, lineHeight = 15.sp)
            Spacer(Modifier.height(11.dp))
            content()
        }
    }
}

@Composable
private fun PaletteTile(palette: AnimePalette, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) QmD.accentBg() else QmD.borderSoft().copy(alpha = 0.45f))
            .border(if (selected) 1.6.dp else 1.dp, if (selected) QmD.accent() else QmD.border(), shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(palette.swatch), Color(palette.swatch2)))),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(palette.label, color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                Text(palette.tagline, color = QmD.sub(), fontSize = 9.5.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun BackgroundTile(
    bg: AnimeBackground,
    selected: Boolean,
    config: AnimeThemeConfig,
    darkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) QmD.accentBg() else QmD.borderSoft().copy(alpha = 0.4f))
            .border(if (selected) 1.6.dp else 1.dp, if (selected) QmD.accent() else QmD.border(), shape)
            .clickable(onClick = onClick)
            .padding(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.06f)
                .clip(RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            MiniBackgroundPreview(bg = bg, config = config, darkTheme = darkTheme, context = context)
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(QmD.accent()),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(bg.label, color = QmD.ink(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(bg.hint, color = QmD.sub(), fontSize = 8.sp, maxLines = 2, lineHeight = 10.sp)
    }
}

@Composable
private fun MiniBackgroundPreview(bg: AnimeBackground, config: AnimeThemeConfig, darkTheme: Boolean, context: Context) {
    val palette = animePaletteOf(config.palette)
    val customFile = File(context.filesDir, ANIME_CUSTOM_BG_FILE)
    val packPath = ThemePackRegistry.backgroundFile(bg.key)?.absolutePath
    val packThumb = rememberPackImageBitmap(packPath, stamp = ThemePackRegistry.revision, inSampleSize = 4)
    when {
        packThumb != null -> Image(
            bitmap = packThumb,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        bg.key == "custom" && customFile.exists() -> {
            val bmp = remember(customFile.lastModified()) {
                com.qingmiao.jxau.ui.components.decodeSampledFile(customFile.absolutePath, 1440, 1920)
            }
            if (bmp != null) {
                Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                GradientPreview(palette, darkTheme)
            }
        }
        bg.key == "starry" -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF0C1A36), Color(0xFF22356B), Color(0xFF4C3B8A)))),
            contentAlignment = Alignment.Center,
        ) {
            Text("✦  ✧  ✦", color = Color(0xFFFDE68A), fontSize = 15.sp)
            RimuruSticker("dango", Modifier.size(30.dp).align(Alignment.BottomEnd).padding(3.dp))
        }
        else -> {
            GradientPreview(palette, darkTheme)
            RimuruSticker("dango", Modifier.size(30.dp))
        }
    }
}

@Composable
private fun GradientPreview(palette: AnimePalette, darkTheme: Boolean) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(if (darkTheme) palette.darkHeroStart else palette.lightHeroStart),
                        Color(if (darkTheme) palette.darkHeroEnd else palette.lightHeroEnd),
                    ),
                ),
            ),
    )
}

@Composable
private fun ButtonIconGrid(
    current: String,
    stickers: List<AnimeSticker>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stickers.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { sticker ->
                    val selected = current == sticker.key
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) QmD.accentBg() else QmD.borderSoft().copy(alpha = 0.38f))
                            .border(if (selected) 1.6.dp else 1.dp, if (selected) QmD.accent() else QmD.border(), RoundedCornerShape(14.dp))
                            .clickable { onSelect(sticker.key) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(if (sticker.circleOk) CircleShape else RoundedCornerShape(12.dp))
                                .background(QmD.card().copy(alpha = 0.9f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            RimuruSticker(sticker.key, Modifier.size(38.dp), circular = sticker.circleOk)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            sticker.label.take(5),
                            color = if (selected) QmD.accent() else QmD.sub(),
                            fontSize = 8.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            val selected = current == "custom"
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) QmD.accentBg() else QmD.borderSoft().copy(alpha = 0.38f))
                    .border(if (selected) 1.6.dp else 1.dp, if (selected) QmD.accent() else QmD.border(), RoundedCornerShape(14.dp))
                    .clickable { onSelect("custom") }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(QmD.card().copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    RimuruSticker("custom", Modifier.size(34.dp), circular = true, contentDescription = "自定义按键图案")
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("相册自定义按键图案", color = QmD.ink(), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("选一张喜欢的头像 / 表情包，自动裁成圆形图案", color = QmD.sub(), fontSize = 9.5.sp)
                }
            }
        }
    }
}

@Composable
private fun ChoicePill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) QmD.accent() else QmD.borderSoft().copy(alpha = 0.5f),
        border = BorderStroke(1.dp, if (selected) QmD.accent() else QmD.border()),
        modifier = modifier.height(38.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text,
                color = if (selected) Color.White else QmD.sub(),
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = QmD.sub(), fontSize = 10.sp, lineHeight = 13.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun StickerPickCell(sticker: AnimeSticker, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) QmD.accentBg() else QmD.borderSoft().copy(alpha = 0.38f))
            .border(if (selected) 1.6.dp else 1.dp, if (selected) QmD.accent() else QmD.border(), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RimuruSticker(sticker.key, Modifier.height(46.dp).width(44.dp), contentDescription = sticker.label)
        Spacer(Modifier.height(3.dp))
        Text(
            sticker.label.take(4),
            color = if (selected) QmD.accent() else QmD.sub(),
            fontSize = 8.sp,
            maxLines = 1,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun GalleryCell(
    sticker: AnimeSticker,
    isButtonIcon: Boolean,
    isMascot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(QmD.borderSoft().copy(alpha = 0.42f))
            .border(1.dp, QmD.border(), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(horizontal = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            RimuruSticker(sticker.key, Modifier.fillMaxSize(), contentDescription = sticker.label)
        }
        Spacer(Modifier.height(4.dp))
        Text(sticker.label.take(6), color = QmD.ink(), fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (isButtonIcon) TagChip("按键")
            if (isMascot) TagChip("看板")
        }
    }
}

@Composable
private fun TagChip(text: String) {
    Surface(shape = RoundedCornerShape(50), color = QmD.accent().copy(alpha = 0.16f)) {
        Text(
            text,
            color = QmD.accent(),
            fontSize = 7.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun StickerPreviewDialog(
    sticker: AnimeSticker,
    config: AnimeThemeConfig,
    darkTheme: Boolean,
    onDismiss: () -> Unit,
    onSetButtonIcon: () -> Unit,
    onSetMascot: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = QmD.card().copy(alpha = 0.98f),
            border = BorderStroke(1.dp, QmD.accentLine()),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(QmD.accentBg().copy(alpha = 0.85f), QmD.card().copy(alpha = 0.98f)),
                        ),
                    )
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(sticker.label, color = QmD.ink(), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                Text("${sticker.group} · ${sticker.sourceId}", color = QmD.sub(), fontSize = 10.sp)
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.radialGradient(listOf(QmD.accentBg().copy(alpha = 0.9f), QmD.card().copy(alpha = 0.6f)))),
                    contentAlignment = Alignment.Center,
                ) {
                    RimuruSticker(sticker.key, Modifier.fillMaxSize().padding(12.dp), contentDescription = sticker.label)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = onSetButtonIcon,
                        shape = RoundedCornerShape(50),
                        color = QmD.accentBg(),
                        border = BorderStroke(1.dp, QmD.accentLine()),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("设为按键图案", color = QmD.accent(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        onClick = onSetMascot,
                        shape = RoundedCornerShape(50),
                        color = QmD.accent(),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("设为看板娘", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("关闭预览", color = QmD.sub(), fontSize = 12.sp)
                }
            }
        }
    }
}

/** 相册图片 → 居中裁切 JPEG 落盘（最大 1440px），保存到 filesDir/anime_bg_custom.jpg。 */
private fun saveCustomBackground(context: Context, uri: Uri): Boolean {
    return runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        var sample = 1
        while (bounds.outWidth / sample > 2880 || bounds.outHeight / sample > 2880) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return false
        val maxSide = 1440
        val scale = minOf(1f, maxSide.toFloat() / maxOf(decoded.width, decoded.height))
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true)
        } else decoded
        val outFile = File(context.filesDir, ANIME_CUSTOM_BG_FILE)
        outFile.outputStream().use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, 86, out) }
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        true
    }.getOrDefault(false)
}

/** 相册图片 → 居中方形裁切 160×160 PNG（保留透明），保存到 filesDir/anime_btn_custom.png。 */
private fun saveCustomButtonIcon(context: Context, uri: Uri): Boolean {
    return runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        var sample = 1
        while (bounds.outWidth / sample > 640 || bounds.outHeight / sample > 640) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return false
        val side = minOf(decoded.width, decoded.height)
        val squared = Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
        val scaled = if (side > 160) Bitmap.createScaledBitmap(squared, 160, 160, true) else squared
        val outFile = File(context.filesDir, ANIME_CUSTOM_BTN_FILE)
        outFile.outputStream().use { out -> scaled.compress(Bitmap.CompressFormat.PNG, 100, out) }
        if (scaled !== squared) scaled.recycle()
        if (squared !== decoded) squared.recycle()
        decoded.recycle()
        true
    }.getOrDefault(false)
}
