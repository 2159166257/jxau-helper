package com.qingmiao.jxau.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.ANIME_MASCOT_BUBBLE_MODES
import com.qingmiao.jxau.data.ANIME_MASCOT_POSITIONS
import com.qingmiao.jxau.data.ANIME_PARTICLE_STYLES
import com.qingmiao.jxau.data.ANIME_SCRIM_TINTS
import com.qingmiao.jxau.data.AnimeColorStudio
import com.qingmiao.jxau.data.AnimeCustomPaletteRegistry
import com.qingmiao.jxau.data.AnimePalette
import com.qingmiao.jxau.data.AnimeRecipeStore
import com.qingmiao.jxau.data.AnimeThemeConfig
import com.qingmiao.jxau.data.LegacyBuiltinThemeMigration
import com.qingmiao.jxau.data.ThemePackRegistry
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.RimuruJellyButton
import com.qingmiao.jxau.ui.theme.QmD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * v2.34.0 二次元工坊「大师自定义」扩展卡片集合：
 * 1. DIY 配色工坊（双主色即时生成 + 壁纸智能取色 + 自制配色管理）
 * 2. 大师进阶控件（圆角 / 描边 / 遮罩 / 粒子 / 看板娘 / 台词 / Dock 等）
 * 3. 配方收藏与分享（本地收藏 + JXAU1 分享码导入导出）
 * 4. 旧版内置主题一键找回横幅（引用旧 key 且对应在线包未安装时提示）
 */

private val DIY_SEED_COLORS = listOf(
    0xFF4F46E5L, 0xFF7C3AEDL, 0xFFEC4899L, 0xFFEF4444L, 0xFFF59E0BL, 0xFF10B981L,
    0xFF06B6D4L, 0xFF3B82F6L, 0xFF6366F1L, 0xFF8B5CF6L, 0xFF14B8A6L, 0xFFF97316L,
    0xFFE11D48L, 0xFF0EA5E9L, 0xFF84CC16L, 0xFFA855F7L, 0xFF111827L, 0xFF64748BL,
)

private val SCRIM_COLORS = listOf(
    0xFF0B0F19L, 0xFF1E293BL, 0xFF334155L, 0xFFFFFFFFL, 0xFFFEF3C7L,
    0xFF4F46E5L, 0xFFEC4899L, 0xFF0EA5E9L, 0xFF10B981L, 0xFF7C3AEDL,
)

private fun paletteFromSeed(key: String, name: String, seedA: Long, seedB: Long): AnimePalette =
    AnimeColorStudio.makePalette(
        key = key,
        label = name.trim().ifBlank { "我的配色" }.take(24),
        tagline = "DIY 双主色 · 即点即改，随时换心情",
        seedPrimary = seedA,
        seedAccent = seedB,
    )

private fun nextDiyKey(prefix: String = "diy"): String =
    prefix + "_" + System.currentTimeMillis().toString(36) + "_" + (0..999).random()

/** 从相册图片 Uri 低分辨率解码像素并生成 3 套壁纸取色候选（IO 线程调用）。 */
private fun extractWallpaperPalettes(context: Context, uri: Uri): List<AnimePalette> {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxSide <= 0) return emptyList()
        var sample = 1
        while (maxSide / sample > 144) sample *= 2
        val bmp = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(
                input,
                null,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                },
            )
        } ?: return emptyList()
        try {
            val w = bmp.width
            val h = bmp.height
            val px = IntArray(w * h)
            bmp.getPixels(px, 0, w, 0, 0, w, h)
            val base = "壁纸取色" + (System.currentTimeMillis() % 10000 / 10)
            AnimeColorStudio.palettesFromWallpaperPixels(px, base)
        } finally {
            runCatching { bmp.recycle() }
        }
    }.getOrDefault(emptyList())
}

@Composable
private fun WorkshopHeader(title: String, subtitle: String) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(title, color = QmD.ink(), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = QmD.sub(), fontSize = 11.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun WorkshopPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: Int = 12,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) QmD.accent() else QmD.accentBg(),
        border = BorderStroke(1.dp, if (selected) QmD.accent() else QmD.border()),
        modifier = modifier.height(36.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text,
                color = if (selected) Color.White else QmD.sub(),
                fontSize = fontSize.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WorkshopSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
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
private fun WorkshopSliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    valueText: String,
    onReset: (() -> Unit)? = null,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = QmD.sub(), fontSize = 11.5.sp, modifier = Modifier.weight(1f))
            Text(valueText, color = QmD.accent(), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            if (onReset != null) {
                TextButton(onClick = onReset, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                    Text("自动", fontSize = 11.sp)
                }
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth().height(30.dp),
        )
    }
}

@Composable
private fun SwatchRow(colors: List<Long>, selected: Long, onPick: (Long) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        colors.forEach { c ->
            val sel = c == selected
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(c))
                    .border(
                        width = if (sel) 2.4.dp else 1.dp,
                        color = if (sel) QmD.accent() else QmD.border(),
                        shape = CircleShape,
                    )
                    .clickable { onPick(c) },
                contentAlignment = Alignment.Center,
            ) {
                if (sel) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
        }
    }
}

/** 小色板预览：用 AnimePalette 的浅/深主色与渐变直接绘制，不依赖注册表。 */
@Composable
private fun PaletteSwatchPreview(palette: AnimePalette, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(12.dp)).background(
            Brush.linearGradient(listOf(Color(palette.lightHeroStart), Color(palette.lightHeroMid), Color(palette.lightHeroEnd))),
        ),
    ) {
        Row(
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(Modifier.size(width = 22.dp, height = 14.dp).clip(RoundedCornerShape(4.dp)).background(Color(palette.lightPrimary)))
            Box(Modifier.size(width = 22.dp, height = 14.dp).clip(RoundedCornerShape(4.dp)).background(Color(palette.lightContainer)))
            Box(Modifier.size(width = 22.dp, height = 14.dp).clip(RoundedCornerShape(4.dp)).background(Color(palette.swatch)))
            Box(Modifier.size(width = 22.dp, height = 14.dp).clip(RoundedCornerShape(4.dp)).background(Color(palette.swatch2)))
        }
        Box(
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(width = 26.dp, height = 14.dp)
                .clip(RoundedCornerShape(4.dp)).background(Color(palette.darkPrimary)),
        )
    }
}

// ============================ 1. DIY 配色工坊 ============================

@Composable
fun WorkshopPaletteStudioCard(
    config: AnimeThemeConfig,
    onApplyConfig: (AnimeThemeConfig) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var seedA by remember { mutableStateOf(0xFF4F46E5L) }
    var seedB by remember { mutableStateOf(0xFFEC4899L) }
    var diyName by remember { mutableStateOf("") }
    var candidates by remember { mutableStateOf<List<AnimePalette>>(emptyList()) }
    var extracting by remember { mutableStateOf(false) }

    val preview = remember(seedA, seedB, diyName) { paletteFromSeed("diy_preview", diyName, seedA, seedB) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            extracting = true
            scope.launch {
                val list = withContext(Dispatchers.IO) { extractWallpaperPalettes(context, uri) }
                extracting = false
                if (list.isEmpty()) {
                    onNotify("无法从这张图片提取配色，换一张试试")
                } else {
                    candidates = list
                    onNotify("已从壁纸提取 ${list.size} 套配色候选")
                }
            }
        }
    }

    fun applyAndStore(p: AnimePalette, toast: String) {
        val merged = (config.customPalettes.filterNot { it.key == p.key } + p).take(30)
        AnimeCustomPaletteRegistry.sync(merged)
        onApplyConfig(config.copy(customPalettes = merged, palette = p.key, enabled = true))
        onNotify(toast)
    }

    QmCard(
        modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WorkshopHeader(
                "DIY 配色工坊",
                "自选两个主色即时生成整套浅色 / 深色主题配色（含渐变 Hero 与 12 个语义槽位），也可以从相册壁纸自动取色",
            )

            Text("第一步 · 主色（决定按钮、强调色与主渐变）", color = QmD.ink(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            SwatchRow(DIY_SEED_COLORS, seedA) { seedA = it }
            Text("第二步 · 辅色（决定 Hero 渐变末端与卡片光晕）", color = QmD.ink(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            SwatchRow(DIY_SEED_COLORS, seedB) { seedB = it }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PaletteSwatchPreview(preview, Modifier.weight(1f).height(58.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(width = 46.dp, height = 24.dp).clip(RoundedCornerShape(8.dp)).background(Color(preview.lightPrimary)))
                    Box(Modifier.size(width = 46.dp, height = 24.dp).clip(RoundedCornerShape(8.dp)).background(Color(preview.darkPrimary)))
                }
            }

            OutlinedTextField(
                value = diyName,
                onValueChange = { if (it.length <= 24) diyName = it },
                placeholder = { Text("给这套配色起个名字（可选）", fontSize = 12.sp, color = QmD.sub()) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            RimuruJellyButton(
                text = "保存并应用自制配色",
                stickerKey = config.buttonIcon,
                onClick = {
                    val p = paletteFromSeed(nextDiyKey(), diyName, seedA, seedB)
                    applyAndStore(p, "已保存并应用自制配色「${p.label}」")
                },
                modifier = Modifier.fillMaxWidth(),
            )

            // ---- 壁纸智能取色 ----
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = { if (!extracting) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    shape = RoundedCornerShape(50),
                    color = QmD.accentBg(),
                    border = BorderStroke(1.dp, QmD.border()),
                    modifier = Modifier.height(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            if (extracting) "正在提取配色…" else "从相册壁纸智能取色",
                            color = QmD.accent(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Text("提取 3 套候选，点一下即可应用", color = QmD.sub(), fontSize = 10.5.sp)
            }
            if (candidates.isNotEmpty()) {
                candidates.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { cand ->
                            Column(
                                modifier = Modifier.weight(1f).clickable {
                                    applyAndStore(cand, "已应用壁纸取色「${cand.label}」")
                                },
                            ) {
                                PaletteSwatchPreview(cand, Modifier.fillMaxWidth().height(46.dp))
                                Spacer(Modifier.height(3.dp))
                                Text(cand.label, color = QmD.ink(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                        if (row.size == 2) Spacer(Modifier.weight(1f))
                    }
                }
            }

            // ---- 已保存的 DIY 配色 ----
            val myList = config.customPalettes
            if (myList.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text("我的自制配色（${myList.size} 套，点选即用）", color = QmD.ink(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                myList.forEach { p ->
                    val selected = config.palette == p.key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) QmD.accentBg() else QmD.borderSoft().copy(alpha = 0.35f))
                            .clickable {
                                AnimeCustomPaletteRegistry.sync(config.customPalettes)
                                onApplyConfig(config.copy(palette = p.key, enabled = true))
                                onNotify("已切换到自制配色「${p.label}」")
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PaletteSwatchPreview(p, Modifier.width(70.dp).height(32.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.label, color = QmD.ink(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(p.tagline, color = QmD.sub(), fontSize = 9.5.sp, maxLines = 1)
                        }
                        if (selected) {
                            Icon(Icons.Rounded.Check, null, tint = QmD.accent(), modifier = Modifier.size(16.dp))
                        }
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "删除配色",
                            tint = QmD.sub(),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable {
                                    val next = config.customPalettes.filterNot { it.key == p.key }
                                    AnimeCustomPaletteRegistry.sync(next)
                                    var cfg = config.copy(customPalettes = next)
                                    if (cfg.palette == p.key) cfg = cfg.copy(palette = "")
                                    onApplyConfig(cfg)
                                    onNotify("已删除自制配色「${p.label}」")
                                },
                        )
                    }
                }
            }
        }
    }
}

// ============================ 2. 大师进阶控件 ============================

@Composable
fun WorkshopMasterControlsCard(
    config: AnimeThemeConfig,
    onApplyConfig: (AnimeThemeConfig) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    fun apply(transform: (AnimeThemeConfig) -> AnimeThemeConfig) {
        onApplyConfig(transform(config))
    }

    QmCard(
        modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
        onClick = { expanded = !expanded },
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    WorkshopHeader(
                        "大师自定义 · 进阶",
                        "卡片圆角与描边、壁纸遮罩色调、粒子样式、看板娘大小 / 位置 / 镜像 / 台词、Dock 沉浸模式等全部可调",
                    )
                }
                Text(if (expanded) "收起 ▲" else "展开 ▼", color = QmD.accent(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            if (!expanded) return@Column
            Spacer(Modifier.height(8.dp))

            // 卡片质感
            Text("卡片质感", color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            WorkshopSliderRow(
                title = "卡片圆角",
                value = if (config.cardCornerDp < 0f) 20f else config.cardCornerDp,
                range = 8f..36f,
                onValueChange = { v -> apply { it.copy(cardCornerDp = v) } },
                valueText = if (config.cardCornerDp < 0f) "自动" else "${config.cardCornerDp.toInt()}dp",
                onReset = { apply { it.copy(cardCornerDp = -1f) } },
            )
            WorkshopSliderRow(
                title = "卡片描边强度",
                value = if (config.cardBorderAlpha < 0f) 0.16f else config.cardBorderAlpha,
                range = 0f..1f,
                onValueChange = { v -> apply { it.copy(cardBorderAlpha = v) } },
                valueText = if (config.cardBorderAlpha < 0f) "自动" else "${(config.cardBorderAlpha * 100).toInt()}%",
                onReset = { apply { it.copy(cardBorderAlpha = -1f) } },
            )

            Spacer(Modifier.height(6.dp))
            Text("壁纸遮罩色调", color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ANIME_SCRIM_TINTS.forEach { (key, label) ->
                    WorkshopPill(label, config.scrimTint == key, { apply { it.copy(scrimTint = key) } }, fontSize = 11)
                }
            }
            if (config.scrimTint == "custom") {
                Spacer(Modifier.height(4.dp))
                SwatchRow(SCRIM_COLORS, config.scrimTintColor) { c -> apply { it.copy(scrimTintColor = c) } }
            }

            Spacer(Modifier.height(6.dp))
            Text("漂浮粒子", color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ANIME_PARTICLE_STYLES.forEach { (key, label) ->
                    WorkshopPill(label, config.particleStyle == key, { apply { it.copy(particleStyle = key) } }, fontSize = 11)
                }
            }
            WorkshopSliderRow(
                title = "粒子密度与尺寸",
                value = config.particleIntensity,
                range = 0.3f..2.0f,
                onValueChange = { v -> apply { it.copy(particleIntensity = v) } },
                valueText = String.format("%.2fx", config.particleIntensity),
            )
            WorkshopSliderRow(
                title = "粒子运动速度",
                value = config.particleSpeed,
                range = 0.4f..2.2f,
                onValueChange = { v -> apply { it.copy(particleSpeed = v) } },
                valueText = String.format("%.2fx", config.particleSpeed),
            )

            Spacer(Modifier.height(6.dp))
            Text("看板娘精细调节", color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ANIME_MASCOT_POSITIONS.forEach { (key, label) ->
                    WorkshopPill(label, config.mascotPosition == key, { apply { it.copy(mascotPosition = key) } }, fontSize = 11)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ANIME_MASCOT_BUBBLE_MODES.forEach { (key, label) ->
                    WorkshopPill(label, config.mascotBubbleMode == key, { apply { it.copy(mascotBubbleMode = key) } }, fontSize = 11)
                }
            }
            WorkshopSliderRow(
                title = "看板娘大小",
                value = config.mascotScale,
                range = 0.55f..1.9f,
                onValueChange = { v -> apply { it.copy(mascotScale = v) } },
                valueText = String.format("%.2fx", config.mascotScale),
            )
            WorkshopSliderRow(
                title = "水平偏移",
                value = config.mascotOffsetX,
                range = -120f..120f,
                onValueChange = { v -> apply { it.copy(mascotOffsetX = v) } },
                valueText = "${config.mascotOffsetX.toInt()}dp",
            )
            WorkshopSliderRow(
                title = "垂直偏移",
                value = config.mascotOffsetY,
                range = -280f..160f,
                onValueChange = { v -> apply { it.copy(mascotOffsetY = v) } },
                valueText = "${config.mascotOffsetY.toInt()}dp",
            )
            WorkshopSliderRow(
                title = "倾斜角度",
                value = config.mascotRotation,
                range = -25f..25f,
                onValueChange = { v -> apply { it.copy(mascotRotation = v) } },
                valueText = "${config.mascotRotation.toInt()}°",
            )
            WorkshopSliderRow(
                title = "看板娘不透明度",
                value = config.mascotOpacity,
                range = 0.25f..1.0f,
                onValueChange = { v -> apply { it.copy(mascotOpacity = v) } },
                valueText = "${(config.mascotOpacity * 100).toInt()}%",
            )
            WorkshopSwitchRow("水平镜像", "让角色面向屏幕内侧", config.mascotMirror) { v -> apply { it.copy(mascotMirror = v) } }
            WorkshopSwitchRow("上下呼吸漂浮", "关闭后看板娘静止不动（更省电）", config.mascotFloatEnabled) { v -> apply { it.copy(mascotFloatEnabled = v) } }
            WorkshopSwitchRow("角色小名牌", "看板娘下方显示角色名字", config.mascotShowBadge) { v -> apply { it.copy(mascotShowBadge = v) } }

            Spacer(Modifier.height(4.dp))
            Text("自定义专属台词（每行一条，或用 | 分隔；留空则用主题包自带台词）", color = QmD.sub(), fontSize = 11.sp)
            var quipText by remember(config.customQuips) { mutableStateOf(config.customQuips) }
            OutlinedTextField(
                value = quipText,
                onValueChange = { v ->
                    val t = v.take(3000)
                    quipText = t
                    apply { it.copy(customQuips = t) }
                },
                placeholder = { Text("例如：今天也要元气满满哦！", fontSize = 12.sp, color = QmD.sub()) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(96.dp),
            )

            Spacer(Modifier.height(6.dp))
            WorkshopSliderRow(
                title = "按键贴纸缩放",
                value = config.buttonIconScale,
                range = 0.75f..1.35f,
                onValueChange = { v -> apply { it.copy(buttonIconScale = v) } },
                valueText = String.format("%.2fx", config.buttonIconScale),
            )
            WorkshopSwitchRow("底部 Dock 显示文字标签", "关闭即纯图标沉浸模式", config.dockShowLabels) { v -> apply { it.copy(dockShowLabels = v) } }
        }
    }
}

// ============================ 3. 配方收藏与分享 ============================

@Composable
fun WorkshopRecipeCard(
    config: AnimeThemeConfig,
    onApplyConfig: (AnimeThemeConfig) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val store = remember { AnimeRecipeStore(context) }
    var recipes by remember { mutableStateOf(store.list()) }
    var name by remember { mutableStateOf("") }

    QmCard(
        modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WorkshopHeader(
                "配方收藏与分享 · 最多 20 套",
                "把当前整套主题配置（配色 / 壁纸 / 看板娘 / 粒子 / 卡片质感）存成配方，也能一键复制分享码发给好友导入",
            )
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 24) name = it },
                placeholder = { Text("配方名称（可选）", fontSize = 12.sp, color = QmD.sub()) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(
                    onClick = {
                        recipes = store.save(name, config)
                        onNotify("已收藏配方「${name.trim().ifBlank { "我的配方" }}」")
                    },
                    shape = RoundedCornerShape(50),
                    color = QmD.accent(),
                    modifier = Modifier.weight(1f).height(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("收藏当前配方", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    onClick = {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(config.exportShareCode()))
                        onNotify("分享码已复制到剪贴板")
                    },
                    shape = RoundedCornerShape(50),
                    color = QmD.accentBg(),
                    border = BorderStroke(1.dp, QmD.border()),
                    modifier = Modifier.weight(1f).height(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("复制分享码", color = QmD.accent(), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            TextButton(
                onClick = {
                    val raw = clipboard.getText()?.text.orEmpty().trim()
                    val parsed = AnimeThemeConfig.fromShareCode(raw)
                    if (parsed == null) {
                        onNotify("剪贴板里没有可识别的分享码")
                    } else {
                        AnimeCustomPaletteRegistry.sync(parsed.customPalettes)
                        onApplyConfig(parsed.copy(enabled = true))
                        onNotify("已导入分享码并应用主题配方")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) { Text("从剪贴板导入分享码", fontSize = 12.sp) }

            if (recipes.isNotEmpty()) {
                recipes.forEach { recipe ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(QmD.borderSoft().copy(alpha = 0.35f))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(recipe.name, color = QmD.ink(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(
                                "配色 ${com.qingmiao.jxau.data.animePaletteOf(recipe.config.palette).label}",
                                color = QmD.sub(),
                                fontSize = 9.5.sp,
                                maxLines = 1,
                            )
                        }
                        TextButton(
                            onClick = {
                                AnimeCustomPaletteRegistry.sync(recipe.config.customPalettes)
                                onApplyConfig(recipe.config.copy(enabled = true))
                                onNotify("已应用配方「${recipe.name}」")
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) { Text("应用", fontSize = 11.5.sp) }
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "删除配方",
                            tint = QmD.sub(),
                            modifier = Modifier.size(18.dp).clickable {
                                recipes = store.delete(recipe.name)
                                onNotify("已删除配方「${recipe.name}」")
                            },
                        )
                    }
                }
            }
        }
    }
}

// ============================ 4. 旧版内置主题找回横幅 ============================

@Composable
fun WorkshopLegacyRestoreCard(
    config: AnimeThemeConfig,
    onOpenStore: () -> Unit,
) {
    // 观察注册表 revision 以便安装新包后自动重算
    val packRev = ThemePackRegistry.revision
    val missing = remember(config.palette, config.background, config.mascot, config.buttonIcon, packRev) {
        LegacyBuiltinThemeMigration.legacyPackIdsReferencedBy(config)
    }
    if (missing.isEmpty()) return
    QmCard(
        modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "旧版内置主题已迁移至在线主题包",
                color = QmD.ink(),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                "当前配置引用了：${missing.joinToString("、") { LegacyBuiltinThemeMigration.legacyPackLabel(it) }}（尚未安装）。" +
                    "下载安装对应经典迁移包后，原配色 / 壁纸 / 贴纸会自动 100% 恢复，无需重新设置。",
                color = QmD.sub(),
                fontSize = 11.sp,
                lineHeight = 15.sp,
            )
            Surface(
                onClick = onOpenStore,
                shape = RoundedCornerShape(50),
                color = QmD.accent(),
                modifier = Modifier.height(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                    Text("去主题包中心一键找回", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
