package com.qingmiao.jxau.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.R
import com.qingmiao.jxau.data.ANIME_BACKGROUNDS
import com.qingmiao.jxau.data.ANIME_BG_SERIES
import com.qingmiao.jxau.data.ANIME_UI_PRESETS
import com.qingmiao.jxau.data.ANIME_WALLPAPER_FITS
import com.qingmiao.jxau.data.AnimeThemeConfig
import com.qingmiao.jxau.data.AnimeWallpaperMath
import com.qingmiao.jxau.data.animeDefaultMascotForSeries
import com.qingmiao.jxau.data.animeStickerOf
import com.qingmiao.jxau.ui.theme.LocalQmAnime
import com.qingmiao.jxau.ui.theme.QmD

/** 全局壁纸速调状态：由 QingmiaoApp 提供，PageHero / 首页顶栏按钮共享同一份面板与纯享状态。 */
class WallpaperPanelState {
    var quickOpen by mutableStateOf(false)
    var pureMode by mutableStateOf(false)
    var requestFullTheme by mutableStateOf(false)
}

val LocalWallpaperPanel = staticCompositionLocalOf<WallpaperPanelState?> { null }

/** 自绘壁纸小图标（画框 + 太阳 + 山峰），不依赖 extended-icons。 */
val QmWallpaperIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "QmWallpaperIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(4.5f, 4.5f)
            lineTo(19.5f, 4.5f)
            curveTo(20.33f, 4.5f, 21f, 5.17f, 21f, 6f)
            lineTo(21f, 18f)
            curveTo(21f, 18.83f, 20.33f, 19.5f, 19.5f, 19.5f)
            lineTo(4.5f, 19.5f)
            curveTo(3.67f, 19.5f, 3f, 18.83f, 3f, 18f)
            lineTo(3f, 6f)
            curveTo(3f, 5.17f, 3.67f, 4.5f, 4.5f, 4.5f)
            close()
            moveTo(3.4f, 16.8f)
            lineTo(8.2f, 12.1f)
            lineTo(11.5f, 15.3f)
            lineTo(15.4f, 11.4f)
            lineTo(20.6f, 16.5f)
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(16.4f, 7.2f)
            curveTo(17.15f, 7.2f, 17.75f, 7.8f, 17.75f, 8.55f)
            curveTo(17.75f, 9.3f, 17.15f, 9.9f, 16.4f, 9.9f)
            curveTo(15.65f, 9.9f, 15.05f, 9.3f, 15.05f, 8.55f)
            curveTo(15.05f, 7.8f, 15.65f, 7.2f, 16.4f, 7.2f)
            close()
        }
    }.build()
}

/** 顶栏专属壁纸小按钮（放在 PageHero trailing 或首页顶栏右侧）。 */
@Composable
fun WallpaperTopButton(modifier: Modifier = Modifier) {
    val panel = LocalWallpaperPanel.current ?: return
    Surface(
        onClick = {
            panel.pureMode = false
            panel.quickOpen = true
        },
        shape = RoundedCornerShape(11.dp),
        color = QmD.accentBg(),
        border = BorderStroke(1.dp, QmD.accentLine()),
        modifier = modifier.size(34.dp).testTag("topbar:wallpaper"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = QmWallpaperIcon,
                contentDescription = "壁纸速调",
                tint = QmD.accent(),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun QuickChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) QmD.accent() else QmD.accentBg().copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (selected) QmD.accent() else QmD.border()),
        modifier = modifier,
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else QmD.ink(),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun CompactToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = QmD.ink(), fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = QmD.accent(),
                uncheckedThumbColor = QmD.sub(),
                uncheckedTrackColor = QmD.border(),
            ),
            modifier = Modifier.height(28.dp),
        )
    }
}

/**
 * 顶部专属壁纸速调面板（全屏浮层形式，任何页面点击顶栏壁纸图标都会弹出，实时作用于全屏壁纸与卡片透明度）。
 */
@Composable
fun WallpaperQuickPanelOverlay(
    config: AnimeThemeConfig,
    dark: Boolean,
    onChange: ((AnimeThemeConfig) -> AnimeThemeConfig) -> Unit,
    onEnterPure: () -> Unit,
    onOpenFullTheme: () -> Unit,
    onDismiss: () -> Unit,
) {
    com.qingmiao.jxau.data.ThemePackRegistry.revision
    var selectedSeries by remember(config.background) {
        val current = com.qingmiao.jxau.data.animeBackgroundOf(config.background).series
        val allSeries = com.qingmiao.jxau.data.allAnimeBgSeries()
        mutableStateOf(if (allSeries.any { it.key == current }) current else "rimuru")
    }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 64.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(24.dp),
            color = if (dark) Color(0xF21A2638) else Color(0xF7FFFFFF),
            shadowElevation = 16.dp,
            border = BorderStroke(1.2.dp, QmD.accentLine()),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 650.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("壁纸速调 · 实时生效", color = QmD.ink(), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Text("全屏任意页面通用 · 一键纯享欣赏原图", color = QmD.sub(), fontSize = 11.sp)
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = QmD.borderSoft().copy(alpha = 0.6f),
                        modifier = Modifier.size(28.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("✕", color = QmD.sub(), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 一键纯享 + 完整工坊
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    RimuruJellyButton(
                        text = "✨ 一键纯享壁纸",
                        onClick = {
                            onEnterPure()
                        },
                        stickerKey = config.buttonIcon,
                        modifier = Modifier.weight(1.25f).testTag("quickwallpaper:pure"),
                    )
                    Surface(
                        onClick = {
                            onDismiss()
                            onOpenFullTheme()
                        },
                        shape = RoundedCornerShape(50),
                        color = QmD.accentBg(),
                        border = BorderStroke(1.dp, QmD.accentLine()),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("完整主题工坊 ›", color = QmD.accent(), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 全局信息 UI 透明度（实时调低/调高）
                val pct = (config.cardOpacity * 100).toInt()
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("信息界面透明度", color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (pct >= 96) "100% 不透明" else "${pct}% 不透明（壁纸透出）",
                        color = QmD.accent(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Slider(
                    value = config.cardOpacity.coerceIn(0.05f, 1f),
                    onValueChange = { v ->
                        val nv = ((v * 100).toInt() / 100f).coerceIn(0.05f, 1f)
                        onChange { it.copy(cardOpacity = nv, globalUiOpacity = true) }
                    },
                    valueRange = 0.05f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = QmD.accent(),
                        activeTrackColor = QmD.accent(),
                        inactiveTrackColor = QmD.border(),
                    ),
                    modifier = Modifier.fillMaxWidth().height(28.dp).testTag("quickwallpaper:opacity"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                    ANIME_UI_PRESETS.forEach { (pkey, plabel, vals) ->
                        QuickChip(
                            text = plabel,
                            selected = kotlin.math.abs(config.cardOpacity - vals.first) < 0.03f,
                            onClick = {
                                onChange {
                                    it.copy(
                                        cardOpacity = vals.first,
                                        scrim = vals.second,
                                        globalUiOpacity = true,
                                        cardStyle = if (vals.first < 0.3f) "clean" else it.cardStyle,
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                CompactToggle(
                    label = "全局信息 UI 跟随透明（含系统默认卡片）",
                    checked = config.globalUiOpacity,
                    onChange = { v -> onChange { it.copy(globalUiOpacity = v) } },
                )
                CompactToggle(
                    label = "底部 Dock 跟随透明度",
                    checked = config.dockFollowOpacity,
                    onChange = { v -> onChange { it.copy(dockFollowOpacity = v) } },
                )

                // 壁纸比例适配模式
                Text("壁纸显示比例", color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ANIME_WALLPAPER_FITS.forEach { (fkey, flabel) ->
                        val shortLabel = when (fkey) {
                            "blur_fill" -> "模糊底·完整"
                            "paper_fit" -> "纯色底·完整"
                            else -> "铺满·构图"
                        }
                        QuickChip(
                            text = shortLabel,
                            selected = config.wallpaperFit == fkey,
                            onClick = { onChange { it.copy(wallpaperFit = fkey) } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (config.wallpaperFit == AnimeWallpaperMath.CROP &&
                    config.background !in listOf("none", "starry")
                ) {
                    WallpaperInteractivePreview(
                        config = config,
                        dark = dark,
                        onChange = { next -> onChange { next } },
                        modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(14.dp)),
                    )
                }

                // 壁纸快速切换（按系列）
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("快速换壁纸", color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Text("点选自动搭配同系列配色", color = QmD.faint(), fontSize = 10.sp)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(com.qingmiao.jxau.data.allAnimeBgSeries(), key = { it.key }) { s ->
                        QuickChip(
                            text = s.label,
                            selected = selectedSeries == s.key,
                            onClick = { selectedSeries = s.key },
                        )
                    }
                }
                val seriesWalls = com.qingmiao.jxau.data.allAnimeBackgrounds().filter {
                    it.series == selectedSeries && it.key != "custom" &&
                        (it.drawableName != null || (it.packId.isNotBlank() && com.qingmiao.jxau.data.ThemePackRegistry.backgroundFile(it.key) != null))
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(seriesWalls, key = { it.key }) { bg ->
                        val sel = config.background == bg.key
                        val thumbRes = animeBackgroundRes(bg.key)
                        val packThumbPath = bg.packId.takeIf { it.isNotBlank() }?.let {
                            com.qingmiao.jxau.data.ThemePackRegistry.backgroundFile(bg.key)?.absolutePath
                        }
                        val packThumb = rememberPackImageBitmap(packThumbPath, inSampleSize = 4)
                        Column(
                            modifier = Modifier
                                .width(74.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (sel) 2.dp else 1.dp,
                                    color = if (sel) QmD.accent() else QmD.border(),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .background(QmD.card())
                                .clickable {
                                    val sp = com.qingmiao.jxau.data.suggestedPaletteForBgSeries(bg.series)
                                    val rimuruPals = setOf("azure", "slime", "sakura", "maou", "mint")
                                    val nextPack = com.qingmiao.jxau.data.ThemePackRegistry.packBySeries(bg.series)
                                    onChange { cfg ->
                                        cfg.copy(
                                            background = bg.key,
                                            palette = if (bg.series == "rimuru" && cfg.palette in rimuruPals) cfg.palette else (sp ?: cfg.palette),
                                            buttonIcon = when {
                                                nextPack != null -> nextPack.defaultButtonKey()
                                                cfg.buttonIcon.startsWith("tp_") -> animeDefaultMascotForSeries(bg.series)
                                                else -> cfg.buttonIcon
                                            },
                                            mascot = if (bg.series in setOf("rimuru", "miku", "furina", "rem", "sunna", "slime") || nextPack != null) {
                                                if (animeStickerOf(cfg.mascot).series != bg.series) animeDefaultMascotForSeries(bg.series) else cfg.mascot
                                            } else {
                                                cfg.mascot
                                            },
                                        )
                                    }
                                },
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                                if (packThumb != null) {
                                    Image(
                                        bitmap = packThumb,
                                        contentDescription = bg.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else if (thumbRes != null) {
                                    Image(
                                        painter = painterResource(thumbRes),
                                        contentDescription = bg.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                if (sel) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(18.dp)
                                            .background(QmD.accent(), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("✓", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text(
                                bg.label,
                                color = if (sel) QmD.accent() else QmD.ink(),
                                fontSize = 10.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                // 柔光遮罩微调
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("壁纸柔光遮罩", color = QmD.sub(), fontSize = 11.5.sp)
                    Slider(
                        value = config.scrim.coerceIn(0f, 0.85f),
                        onValueChange = { v -> onChange { it.copy(scrim = ((v * 100).toInt() / 100f).coerceIn(0f, 0.85f)) } },
                        valueRange = 0f..0.85f,
                        modifier = Modifier.weight(1f).padding(start = 10.dp).height(24.dp),
                    )
                    Text("${(config.scrim * 100).toInt()}%", color = QmD.accent(), fontSize = 11.sp, fontFamily = com.qingmiao.jxau.ui.theme.QmMono)
                }
            }
        }
    }
}

/**
 * 纯享展示壁纸模式：隐藏全部信息界面，只保留底部超小半透明控制胶囊（上一张 / 退出纯享 / 下一张）。
 * 不会修改用户已保存的卡片不透明度设置，退出后原样恢复。
 */
@Composable
fun PureWallpaperOverlay(
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onExit: () -> Unit,
) {
    BackHandler(onBack = onExit)
    Box(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        // 拦截所有触摸，防止点到下方不可见的按钮
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 40.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xB81B2638))
                .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(50))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PurePillButton(text = "‹ 上一张", onClick = onPrev)
            PurePillButton(text = "退出纯享", onClick = onExit, primary = true)
            PurePillButton(text = "下一张 ›", onClick = onNext)
        }
    }
}

@Composable
private fun PurePillButton(text: String, onClick: () -> Unit, primary: Boolean = false) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (primary) QmD.accent() else Color(0x26FFFFFF),
        modifier = Modifier.testTag("purewallpaper:$text"),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = if (primary) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
