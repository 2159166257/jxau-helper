package com.qingmiao.jxau.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.Context
import androidx.compose.ui.BiasAlignment
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import com.qingmiao.jxau.data.ANIME_CUSTOM_BG_BLUR_FILE
import com.qingmiao.jxau.data.ThemePackRegistry
import com.qingmiao.jxau.data.animeBackgroundOf
import com.qingmiao.jxau.data.AnimeWallpaperMath
import com.qingmiao.jxau.data.animeCharacterBadgeLabel
import com.qingmiao.jxau.data.animeCharacterKey
import com.qingmiao.jxau.data.animeMascotQuips
import com.qingmiao.jxau.data.isPureShowcase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.ANIME_CUSTOM_BG_FILE
import com.qingmiao.jxau.data.AnimePalette
import com.qingmiao.jxau.data.AnimeThemeConfig
import com.qingmiao.jxau.data.animePaletteOf
import com.qingmiao.jxau.data.animeStickerOf
import com.qingmiao.jxau.data.LegacyBuiltinThemeMigration
import com.qingmiao.jxau.ui.theme.LocalQmAnime
import com.qingmiao.jxau.ui.theme.LocalQmDark
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono
import kotlinx.coroutines.delay
import java.io.File
import java.util.Random
import kotlin.math.sin

/**
 * v2.27.0 全屏壁纸层：支持「模糊底·完整显示 / 纯色底·完整显示 / 铺满自由构图」三种比例模式。
 * 静态图片与预模糊底图均放在 drawable-nodpi 本地资源中，零网络请求、离线可用。
 */
@Composable
fun AnimeBackdrop(
    config: AnimeThemeConfig,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimeWallpaperStack(
        config = config,
        dark = dark,
        modifier = modifier,
        showEffects = true,
    )
}

/** 确保相册自定义壁纸拥有对应的预模糊底图（低分辨率 + 三次盒式模糊，全机型秒级生成）。 */
suspend fun ensureCustomWallpaperBlur(context: Context) {
    withContext(Dispatchers.IO) {
        runCatching {
            val srcFile = File(context.filesDir, ANIME_CUSTOM_BG_FILE)
            val blurFile = File(context.filesDir, ANIME_CUSTOM_BG_BLUR_FILE)
            if (!srcFile.exists()) return@runCatching
            if (blurFile.exists() && blurFile.length() > 512L && blurFile.lastModified() >= srcFile.lastModified()) {
                return@runCatching
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(srcFile.absolutePath, bounds)
            val bh = if (bounds.outHeight > 0) bounds.outHeight else 1920
            val bw = if (bounds.outWidth > 0) bounds.outWidth else 1080
            val sample = maxOf(bw / 240, bh / 420).coerceAtLeast(1)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = BitmapFactory.decodeFile(srcFile.absolutePath, opts) ?: return@runCatching
            val tw = 96
            val th = ((raw.height.toFloat() / raw.width.toFloat()) * tw).toInt().coerceIn(48, 240)
            val scaled = Bitmap.createScaledBitmap(raw, tw, th, true)
            val px = IntArray(tw * th)
            scaled.getPixels(px, 0, tw, 0, 0, tw, th)
            val blurred = AnimeWallpaperMath.boxBlurRgba(px, tw, th, radius = 7, passes = 3)
            val outBmp = Bitmap.createBitmap(blurred, tw, th, Bitmap.Config.ARGB_8888)
            FileOutputStream(blurFile).use { out ->
                outBmp.compress(Bitmap.CompressFormat.JPEG, 84, out)
            }
            if (scaled != raw) scaled.recycle()
            raw.recycle()
        }
    }
}

/**
 * 共用壁纸图层栈：全屏背景与主题工坊 / 快捷面板的实时预览框都调用它，确保「所见即所得」。
 */
@Composable
fun AnimeWallpaperStack(
    config: AnimeThemeConfig,
    dark: Boolean,
    modifier: Modifier = Modifier,
    showEffects: Boolean = true,
) {
    val palette = animePaletteOf(config.palette)
    val bgDef = animeBackgroundOf(config.background)
    val context = LocalContext.current
    val fit = AnimeWallpaperMath.sanitizeFit(config.wallpaperFit)
    val pure = config.isPureShowcase()
    val effectiveBgKey = LegacyBuiltinThemeMigration.resolveInstalledFullKey(config.background, "bg")
        .let { ThemePackRegistry.background(it)?.key ?: it }
    val bgPack = ThemePackRegistry.packOfKey(effectiveBgKey)
        ?: LegacyBuiltinThemeMigration.bgPack[config.background]?.let { ThemePackRegistry.pack(it) }
    val packBgKey = when {
        ThemePackRegistry.background(effectiveBgKey) != null -> effectiveBgKey
        bgPack != null -> com.qingmiao.jxau.data.ThemePackIds.fullKey(bgPack.manifest.id, config.background)
        else -> effectiveBgKey
    }
    val isStarry = config.background == "starry"
    val isSolid = config.background == "none" || config.background.isBlank()

    val baseBrush = if (dark) {
        Brush.linearGradient(listOf(Color(palette.darkHeroStart), Color(palette.darkHeroMid), Color(palette.darkHeroEnd)))
    } else {
        Brush.linearGradient(listOf(Color(palette.lightHeroStart), Color(palette.lightHeroMid), Color(palette.lightHeroEnd)))
    }
    val primary = Color(if (dark) palette.darkPrimary else palette.lightPrimary)

    // 主题包壁纸（本地文件：主图 + 可复用的包内模糊图 / 主图放大模糊）
    val packFile = remember(packBgKey, ThemePackRegistry.revision) {
        if (isStarry || isSolid || config.background == "custom") null
        else bgPack?.bgFile(packBgKey) ?: ThemePackRegistry.backgroundFile(packBgKey)
    }
    val packBlurFile = remember(packBgKey, ThemePackRegistry.revision) {
        if (isStarry || isSolid || config.background == "custom") null
        else bgPack?.bgBlurFile(packBgKey) ?: ThemePackRegistry.backgroundBlurFile(packBgKey)
    }
    val packBitmap = rememberPackImageBitmap(packFile?.absolutePath, stamp = ThemePackRegistry.revision)
    val packBlurBitmap = rememberPackImageBitmap(packBlurFile?.absolutePath, stamp = ThemePackRegistry.revision)

    // 自定义壁纸与自定义模糊底图
    val customFile = remember(context.filesDir.absolutePath) { File(context.filesDir, ANIME_CUSTOM_BG_FILE) }
    val customBlurFile = remember(context.filesDir.absolutePath) { File(context.filesDir, ANIME_CUSTOM_BG_BLUR_FILE) }
    val customBitmap = remember(customFile, config.customBgStamp, config.background) {
        if (config.background != "custom" || !customFile.exists()) null
        else decodeSampledFile(customFile.absolutePath, 1600, 2400)
    }
    val customBlurBitmap = remember(customBlurFile, config.customBgStamp, config.background) {
        if (config.background != "custom" || !customBlurFile.exists()) null
        else decodeSampledFile(customBlurFile.absolutePath, 512, 512)
    }

    // 若进入主题时自定义模糊底尚未生成，在后台自动补齐
    LaunchedEffect(config.background, config.customBgStamp) {
        if (config.background == "custom" && customFile.exists()) {
            ensureCustomWallpaperBlur(context)
        }
    }

    val hasMainImage = when {
        isStarry || isSolid -> false
        config.background == "custom" -> customBitmap != null
        else -> packBitmap != null
    }

    Box(modifier = modifier.fillMaxSize().background(baseBrush)) {
        // 1. 底层：动态星空 或 模糊底 / 纯色底
        if (isStarry) {
            StarryBackdrop(dark = dark, palette = palette)
        } else if (!isSolid && fit == AnimeWallpaperMath.BLUR_FILL && hasMainImage) {
            if (config.background == "custom") {
                val bmp = customBlurBitmap ?: customBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.Low,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else if (packBitmap != null || packBlurBitmap != null) {
                val bmp = packBlurBitmap ?: packBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.Low,
                        modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.12f; scaleY = 1.12f },
                    )
                }
            }
            // 模糊底层色彩晕染（与当前主题配色呼应）
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(palette.swatch).copy(alpha = if (dark) 0.28f else 0.24f),
                                Color(if (dark) 0xFF08111E else 0xFFFFFFFF).copy(alpha = if (pure) 0.04f else 0.14f),
                                Color(palette.swatch2).copy(alpha = if (dark) 0.24f else 0.18f),
                            ),
                        ),
                    ),
            )
        } else if (fit == AnimeWallpaperMath.PAPER_FIT && !isSolid && hasMainImage) {
            // 纯色底模式：柔和主题纸白 / 石墨渐变，完整衬托原画
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(palette.swatch).copy(alpha = if (dark) 0.16f else 0.12f),
                                Color(if (dark) palette.darkHeroStart else palette.lightHeroMid).copy(alpha = 0.92f),
                                Color(if (dark) palette.darkHeroEnd else palette.lightHeroStart).copy(alpha = 0.95f),
                            ),
                        ),
                    ),
            )
        }

        // 2. 前景主壁纸：按 wallpaperFit 决定 Crop / Fit，焦点与缩放实时生效
        if (hasMainImage && !isStarry && !isSolid) {
            val contentScale = if (fit == AnimeWallpaperMath.CROP) ContentScale.Crop else ContentScale.Fit
            val bias = AnimeWallpaperMath.alignmentBias(fit, config.wallpaperFocusX, config.wallpaperFocusY)
            val alignment = BiasAlignment(bias.first, bias.second)
            val panFrac = AnimeWallpaperMath.panFraction(fit, config.wallpaperFocusX, config.wallpaperFocusY)
            val zoom = AnimeWallpaperMath.clampZoom(config.wallpaperZoom)
            val pivotX = config.wallpaperFocusX.coerceIn(0f, 1f)
            val pivotY = config.wallpaperFocusY.coerceIn(0f, 1f)
            val layerMod = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    transformOrigin = TransformOrigin(pivotX, pivotY)
                    translationX = panFrac.first * size.width
                    translationY = panFrac.second * size.height
                }
            if (config.background == "custom") {
                customBitmap?.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        contentScale = contentScale,
                        alignment = alignment,
                        filterQuality = FilterQuality.High,
                        modifier = layerMod,
                    )
                }
            } else if (packBitmap != null) {
                packBitmap.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        contentScale = contentScale,
                        alignment = alignment,
                        filterQuality = FilterQuality.High,
                        modifier = layerMod,
                    )
                }
            }
        }

        // 3. 柔光遮罩（支持跟随明暗 / 主题主色 / 暖色 / 冷色 / 自定义色调）
        val scrimAlpha = AnimeWallpaperMath.scrimAlpha(fit, config.scrim, pure)
        val effectiveScrimColor = when (config.scrimTint) {
            "primary" -> primary
            "warm" -> if (dark) Color(0xFF2D241B) else Color(0xFFFFE8C8)
            "cool" -> if (dark) Color(0xFF0E2233) else Color(0xFFD8EEFF)
            "custom" -> Color(config.scrimTintColor and 0xFFFFFFFFL)
            else -> if (dark) Color(0xFF08111E) else Color.White
        }
        if (scrimAlpha > 0.001f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to effectiveScrimColor.copy(alpha = scrimAlpha * 0.85f),
                            0.5f to effectiveScrimColor.copy(alpha = scrimAlpha),
                            1f to effectiveScrimColor.copy(alpha = (scrimAlpha * 1.15f).coerceAtMost(0.88f)),
                        ),
                    ),
            )
        }

        // 4. 极轻的主题色氛围过渡（纯享态几乎完全透明）
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            primary.copy(alpha = if (pure) 0.02f else (if (dark) 0.10f else 0.06f)),
                            Color.Transparent,
                            primary.copy(alpha = if (pure) 0.02f else (if (dark) 0.08f else 0.05f)),
                        ),
                    ),
                ),
        )

        val effectiveParticle = when {
            !showEffects || pure -> "off"
            config.particleStyle != "bubbles" -> config.particleStyle
            else -> if (config.bubblesEnabled || config.particleStyle == "bubbles") "bubbles" else "off"
        }
        if (effectiveParticle != "off") {
            AnimeParticlesLayer(
                style = effectiveParticle,
                intensity = config.particleIntensity,
                speed = config.particleSpeed,
                config = config,
                dark = dark,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * 可交互的壁纸构图预览框：直接用手指拖动平移焦点、双指捏合缩放，实时写回 config。
 * 在主题工坊和全局壁纸速控面板中复用，背后整屏壁纸也会同步刷新（所见即所得）。
 */
@Composable
fun WallpaperInteractivePreview(
    config: AnimeThemeConfig,
    dark: Boolean,
    onChange: (AnimeThemeConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latest by rememberUpdatedState(config)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(QmD.card())
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoomChange, _ ->
                    val cur = latest
                    val (nx, ny) = AnimeWallpaperMath.focusAfterDrag(
                        cur.wallpaperFocusX,
                        cur.wallpaperFocusY,
                        pan.x,
                        pan.y,
                        size.width.toFloat(),
                        size.height.toFloat(),
                    )
                    val nz = AnimeWallpaperMath.clampZoom(cur.wallpaperZoom * zoomChange)
                    if (nx != cur.wallpaperFocusX || ny != cur.wallpaperFocusY || nz != cur.wallpaperZoom) {
                        onChange(
                            cur.copy(
                                wallpaperFocusX = nx,
                                wallpaperFocusY = ny,
                                wallpaperZoom = nz,
                            ),
                        )
                    }
                }
            },
    ) {
        AnimeWallpaperStack(
            config = config,
            dark = dark,
            modifier = Modifier.matchParentSize(),
            showEffects = false,
        )
        // 底部提示胶囊
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(0xFF0B0F19).copy(alpha = 0.55f),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
        ) {
            Text(
                text = "单指拖动构图 · 双指缩放 · 实时同步全屏",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

/** 动态「魔国星空」：渐变夜空 + 柔光星云 + 闪烁星辰与金色星尘（纯 Canvas 绘制，无图片）。 */
@Composable
private fun StarryBackdrop(dark: Boolean, palette: AnimePalette) {
    val infinite = rememberInfiniteTransition(label = "starry")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 11000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val p1 = Color(palette.darkPrimary)
    val p2 = Color(palette.darkContainer)
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                if (dark) listOf(Color(0xFF071226), Color(0xFF0E1B3A), Color(0xFF1A2447))
                else listOf(Color(0xFF9AD7FF), Color(0xFFBCE6FF), Color(0xFFE9F6FF)),
            ),
        )
        drawCircle(
            color = p1.copy(alpha = if (dark) 0.16f else 0.20f),
            radius = size.width * 0.58f,
            center = Offset(size.width * 0.12f, size.height * 0.22f),
        )
        drawCircle(
            color = p2.copy(alpha = if (dark) 0.28f else 0.20f),
            radius = size.width * 0.52f,
            center = Offset(size.width * 0.92f, size.height * 0.64f),
        )
        val rnd = Random(20261230L)
        repeat(120) {
            val x = rnd.nextFloat() * size.width
            val y = rnd.nextFloat() * size.height
            val baseR = (1.2f + rnd.nextFloat() * 3.0f) * density
            val seed = rnd.nextFloat() * 6.28f
            val tw = (sin(phase * 1.6f + seed) + 1f) / 2f
            drawCircle(
                color = Color.White.copy(alpha = (if (dark) 0.35f else 0.55f) + 0.55f * tw),
                radius = baseR,
                center = Offset(x, y),
            )
        }
        repeat(26) {
            val x = rnd.nextFloat() * size.width
            val y = rnd.nextFloat() * size.height
            val r = (4f + rnd.nextFloat() * 7f) * density
            val seed = rnd.nextFloat() * 6.28f
            val tw = (sin(phase + seed) + 1f) / 2f
            drawCircle(
                color = Color(0xFFFDE68A).copy(alpha = 0.35f + 0.5f * tw),
                radius = r * (0.7f + 0.6f * tw),
                center = Offset(x, y),
            )
        }
    }
}

/** 漂浮氛围粒子层：气泡 / 樱花 / 星光 / 飘雪 / 甜心，支持密度与速度调节。 */
@Composable
private fun AnimeParticlesLayer(
    style: String,
    intensity: Float,
    speed: Float,
    config: AnimeThemeConfig,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = animePaletteOf(config.palette)
    val dur = (16000f / speed.coerceIn(0.4f, 2.2f)).toInt().coerceIn(4000, 60000)
    val infinite = rememberInfiniteTransition(label = "particles")
    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = dur, easing = LinearEasing), RepeatMode.Restart),
        label = "particleProgress",
    )
    val count = (18f * intensity.coerceIn(0.3f, 2.0f)).toInt().coerceIn(4, 48)
    val alphaScale = intensity.coerceIn(0.3f, 1.6f).coerceAtMost(1.2f)
    Canvas(modifier = modifier) {
        val rnd = Random(5201314L + style.hashCode() + palette.key.hashCode())
        repeat(count) {
            val x = rnd.nextFloat() * size.width
            val baseY = rnd.nextFloat() * size.height
            val sizeSeed = rnd.nextFloat()
            val speed = 0.35f + rnd.nextFloat() * 0.8f
            val phase = rnd.nextFloat() * 6.28318f
            val drift = sin((t * 6.28318f * speed) + phase) * 26f * density
            val fall = style != "bubbles"
            val raw = if (fall) baseY + t * speed * size.height * 1.3f else baseY - t * speed * size.height * 1.15f
            val y = ((raw % size.height) + size.height) % size.height
            val px = x + drift
            val baseAlpha = ((if (dark) 0.14f else 0.18f) + 0.16f * sizeSeed) * alphaScale
            val c1 = Color(if (it % 2 == 0) palette.swatch else palette.swatch2)
            val r = (6f + sizeSeed * 16f) * density
            when (style) {
                "bubbles" -> {
                    val br = r * 2.2f
                    drawCircle(c1.copy(alpha = baseAlpha * 0.6f), radius = br, center = Offset(px, y))
                    drawCircle(Color.White.copy(alpha = baseAlpha * 0.85f), radius = br * 0.30f, center = Offset(px - br * 0.3f, y - br * 0.3f))
                    drawCircle(c1.copy(alpha = baseAlpha * 0.7f), radius = br * 0.94f, center = Offset(px, y), style = Stroke(width = 1.6f * density))
                }
                "sakura" -> {
                    drawCircle(Color(0xFFFFB7C5).copy(alpha = (baseAlpha + 0.12f).coerceAtMost(0.85f)), radius = r * 0.62f, center = Offset(px, y))
                    drawCircle(Color(0xFFFFF0F3).copy(alpha = baseAlpha * 0.7f), radius = r * 0.24f, center = Offset(px - r * 0.18f, y - r * 0.18f))
                }
                "stars" -> {
                    val tw = ((sin(t * 12.566f + phase) + 1f) * 0.5f)
                    val a = (baseAlpha * 0.6f + 0.35f * tw).coerceAtMost(0.95f)
                    val sc = Color(0xFFFDE68A)
                    val len = r * (0.8f + 0.6f * tw)
                    drawLine(sc.copy(alpha = a), Offset(px - len, y), Offset(px + len, y), strokeWidth = 2.4f * density)
                    drawLine(sc.copy(alpha = a), Offset(px, y - len), Offset(px, y + len), strokeWidth = 2.4f * density)
                    drawCircle(sc.copy(alpha = a), radius = r * 0.26f, center = Offset(px, y))
                }
                "snow" -> {
                    drawCircle(Color.White.copy(alpha = (baseAlpha + 0.22f).coerceAtMost(0.9f)), radius = r * 0.42f, center = Offset(px, y))
                }
                "hearts" -> {
                    val hs = r * 0.55f
                    val hc = Color(if (it % 2 == 0) 0xFFFF6B9D else palette.swatch)
                    drawCircle(hc.copy(alpha = baseAlpha + 0.08f), radius = hs, center = Offset(px - hs * 0.7f, y - hs * 0.3f))
                    drawCircle(hc.copy(alpha = baseAlpha + 0.08f), radius = hs, center = Offset(px + hs * 0.7f, y - hs * 0.3f))
                    drawCircle(hc.copy(alpha = baseAlpha + 0.08f), radius = hs * 1.05f, center = Offset(px, y + hs * 0.5f))
                }
                else -> Unit
            }
        }
    }
}

/** 首页「萌王利姆路」主题入口横幅：展示当前看板娘贴纸，点击进入主题工坊。 */
@Composable
fun RimuruHomeBanner(onOpenTheme: () -> Unit, modifier: Modifier = Modifier) {
    val anime = LocalQmAnime.current
    if (!anime.enabled || !anime.homeBannerEnabled) return
    val mascot = animeStickerOf(anime.mascot)
    val showSticker = hasStickerAsset(anime.mascot)
    QmCard(
        modifier = modifier.padding(horizontal = 18.dp).fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(0.dp),
        onClick = onOpenTheme,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(QmD.accentBg(), QmD.card()),
                    ),
                )
                .padding(start = 15.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Surface(shape = RoundedCornerShape(50), color = QmD.accent().copy(alpha = 0.14f)) {
                    Text(
                        animeCharacterBadgeLabel(anime),
                        color = QmD.accent(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = QmMono,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text("今天想换成什么风格？", color = QmD.ink(), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    "背景 · 配色 · 按键图案 · 看板娘，点这里都能换",
                    color = QmD.sub(),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }
            if (showSticker) {
                RimuruSticker(
                    key = anime.mascot,
                    modifier = Modifier.height(64.dp).widthIn(max = 74.dp).padding(start = 4.dp),
                    contentDescription = mascot.label,
                )
            }
        }
    }
}

/**
 * 悬浮看板娘：支持位置、大小、镜像、倾角、不透明度、呼吸漂浮、台词模式与专属自定义台词。
 * 仅在二次元主题启用、开启看板娘且当前已安装对应贴纸时显示。
 */
@Composable
fun RimuruMascotCorner(
    config: AnimeThemeConfig,
    onOpenTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!config.enabled || !config.mascotEnabled || config.isPureShowcase()) return
    if (!hasStickerAsset(config.mascot)) return
    val dark = LocalQmDark.current
    val mascot = animeStickerOf(config.mascot)
    val packQuips = remember(config.palette, config.background, ThemePackRegistry.revision) {
        animeMascotQuips(animeCharacterKey(config))
    }
    val customQuips = remember(config.customQuips) { config.customQuipsList() }
    val quips = remember(customQuips, packQuips) { (customQuips + packQuips).distinct().ifEmpty { listOf("今天也要加油哦！") } }
    val align = when (config.mascotPosition) {
        "bottom_start" -> Alignment.BottomStart
        "center_end" -> Alignment.CenterEnd
        "center_start" -> Alignment.CenterStart
        else -> Alignment.BottomEnd
    }
    val startSide = config.mascotPosition.endsWith("start")

    var quipIndex by remember { mutableIntStateOf(-1) }
    var talking by remember { mutableStateOf(false) }
    LaunchedEffect(talking, quipIndex) {
        if (talking) {
            delay(4600)
            talking = false
        }
    }
    LaunchedEffect(config.mascotBubbleMode, quips.size, config.enabled, config.mascotEnabled) {
        if (config.mascotBubbleMode == "auto") {
            delay(3500)
            while (true) {
                quipIndex = (quipIndex + 1).floorMod(quips.size)
                talking = true
                delay(5200)
                talking = false
                delay((13000L..19000L).random())
            }
        } else {
            talking = false
        }
    }

    val floatInfinite = rememberInfiniteTransition(label = "mascotFloat")
    val floatPhase by floatInfinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 3200, easing = LinearEasing), RepeatMode.Restart),
        label = "mascotFloatPhase",
    )
    val floatY = if (config.mascotFloatEnabled) (sin(floatPhase) * 4.5f) else 0f

    Box(modifier = modifier.fillMaxSize(), contentAlignment = align) {
        Column(
            horizontalAlignment = if (startSide) Alignment.Start else Alignment.End,
            modifier = Modifier
                .padding(
                    start = if (startSide) 12.dp else 0.dp,
                    end = if (!startSide) 12.dp else 0.dp,
                    bottom = if (config.mascotPosition.startsWith("bottom")) 6.dp else 0.dp,
                )
                .graphicsLayer {
                    translationX = config.mascotOffsetX * density
                    translationY = config.mascotOffsetY * density
                },
        ) {
            AnimatedVisibility(
                visible = talking && config.mascotBubbleMode != "off" && quips.isNotEmpty(),
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
            ) {
                Surface(
                    onClick = { talking = false },
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp),
                    color = QmD.card().copy(alpha = if (dark) 0.94f else 0.96f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, QmD.accentLine()),
                    shadowElevation = 4.dp,
                    modifier = Modifier.widthIn(max = 230.dp),
                ) {
                    Text(
                        text = quips[quipIndex.coerceIn(0, quips.lastIndex)],
                        color = QmD.ink(),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            val mScale = config.mascotScale.coerceIn(0.55f, 1.9f)
            RimuruSticker(
                key = config.mascot,
                modifier = Modifier
                    .height((82f * mScale).dp)
                    .width((84f * mScale).dp)
                    .graphicsLayer {
                        scaleX = if (config.mascotMirror) -1f else 1f
                        rotationZ = config.mascotRotation
                        alpha = config.mascotOpacity.coerceIn(0.25f, 1f)
                        translationY = floatY * density
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(enabled = config.mascotBubbleMode != "off") {
                        quipIndex = (quipIndex + 1).floorMod(quips.size)
                        talking = true
                    },
                contentDescription = "看板娘 ${mascot.label}，点一下对话",
            )
            if (config.mascotShowBadge) {
                Spacer(Modifier.height(4.dp))
                Surface(
                    onClick = onOpenTheme,
                    shape = RoundedCornerShape(50),
                    color = QmD.card().copy(alpha = 0.90f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, QmD.accentLine()),
                ) {
                    Text(
                        animeCharacterBadgeLabel(config),
                        color = QmD.accent(),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp),
                    )
                }
            }
        }
    }
}

private fun Int.floorMod(m: Int): Int = if (m <= 0) 0 else ((this % m) + m) % m

/** 主题工坊与预览卡共用：纯展示用的小贴纸按钮，呈现「按键图案」。 */
@Composable
fun RimuruJellyButton(
    text: String,
    stickerKey: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val anime = LocalQmAnime.current
    val radius = when (anime.buttonShape) {
        "soft" -> RoundedCornerShape(16.dp)
        "sharp" -> RoundedCornerShape(10.dp)
        else -> RoundedCornerShape(50)
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = radius,
        color = if (enabled) QmD.accent() else QmD.sub().copy(alpha = 0.35f),
        contentColor = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
        modifier = modifier.height(46.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasStickerAsset(stickerKey)) {
                Box(
                    modifier = Modifier
                        .size((26f * anime.buttonIconScale).coerceIn(18f, 34f).dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color.White.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    RimuruSticker(key = stickerKey, modifier = Modifier.size((22f * anime.buttonIconScale).coerceIn(14f, 30f).dp), circular = true)
                }
                Spacer(Modifier.width(8.dp))
            }
            Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}
