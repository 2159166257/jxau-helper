package com.qingmiao.jxau.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.ANIME_BACKGROUNDS
import com.qingmiao.jxau.data.ANIME_CUSTOM_BG_FILE
import com.qingmiao.jxau.data.AnimePalette
import com.qingmiao.jxau.data.AnimeThemeConfig
import com.qingmiao.jxau.data.animePaletteOf
import com.qingmiao.jxau.data.animeStickerOf
import com.qingmiao.jxau.ui.theme.LocalQmAnime
import com.qingmiao.jxau.ui.theme.LocalQmDark
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono
import kotlinx.coroutines.delay
import java.io.File
import java.util.Random
import kotlin.math.sin

/**
 * v2.26.0 全屏二次元壁纸层：
 * 渐变主题底 → 插画 / 动态星空 / 相册自定义图 → 柔光遮罩 → 漂浮史莱姆气泡与星尘。
 * 静态图片均为 drawable-nodpi 本地资源，零网络请求、离线可用。
 */
@Composable
fun AnimeBackdrop(
    config: AnimeThemeConfig,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = animePaletteOf(config.palette)
    val bgDef = ANIME_BACKGROUNDS.firstOrNull { it.key == config.background } ?: ANIME_BACKGROUNDS.first()
    val context = LocalContext.current
    val baseBrush = if (dark) {
        Brush.linearGradient(listOf(Color(palette.darkHeroStart), Color(palette.darkHeroMid), Color(palette.darkHeroEnd)))
    } else {
        Brush.linearGradient(listOf(Color(palette.lightHeroStart), Color(palette.lightHeroMid), Color(palette.lightHeroEnd)))
    }
    val primary = Color(if (dark) palette.darkPrimary else palette.lightPrimary)

    Box(modifier.fillMaxSize().background(baseBrush)) {
        when (config.background) {
            "tatami", "icecream", "sunset", "sea" -> {
                val res = animeBackgroundRes(config.background)
                if (res != null) {
                    val alignment = when {
                        bgDef.alignEnd -> Alignment.CenterEnd
                        bgDef.alignTop -> Alignment.TopCenter
                        else -> Alignment.Center
                    }
                    Image(
                        painter = painterResource(res),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = alignment,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            "starry" -> StarryBackdrop(dark = dark, palette = palette)
            "custom" -> {
                val file = File(context.filesDir, ANIME_CUSTOM_BG_FILE)
                val bitmap = remember(file.exists(), file.lastModified(), config.customBgStamp) {
                    runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
                }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            else -> { /* 主题纯色：保留渐变底 + 气泡 */ }
        }

        // 柔光遮罩：保证文字与卡片在繁复插画上依然清晰可读
        val scrim = config.scrim.coerceIn(0.15f, 0.80f)
        val scrimBase = if (dark) Color(0xFF08111E) else Color.White
        val topAlpha = if (config.background == "none") 0.05f else scrim * 0.78f
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to scrimBase.copy(alpha = topAlpha),
                        0.40f to scrimBase.copy(alpha = scrim),
                        1f to scrimBase.copy(alpha = (scrim + 0.10f).coerceAtMost(0.92f)),
                    ),
                ),
        )

        // 主题色氛围晕染
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            primary.copy(alpha = if (dark) 0.12f else 0.08f),
                            Color.Transparent,
                            primary.copy(alpha = if (dark) 0.10f else 0.07f),
                        ),
                    ),
                ),
        )

        if (config.bubblesEnabled) {
            SlimeBubblesLayer(config = config, dark = dark, modifier = Modifier.fillMaxSize())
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

/** 缓慢上浮的史莱姆气泡与高光，给静态壁纸增加一丝灵动。 */
@Composable
private fun SlimeBubblesLayer(config: AnimeThemeConfig, dark: Boolean, modifier: Modifier = Modifier) {
    val palette = animePaletteOf(config.palette)
    val infinite = rememberInfiniteTransition(label = "bubbles")
    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 16000, easing = LinearEasing), RepeatMode.Restart),
        label = "bubbleProgress",
    )
    Canvas(modifier = modifier) {
        val rnd = Random(5201314L + palette.key.hashCode())
        repeat(16) {
            val x = rnd.nextFloat() * size.width
            val baseY = rnd.nextFloat() * size.height
            val r = (14f + rnd.nextFloat() * 42f) * density
            val speed = 0.35f + rnd.nextFloat() * 0.8f
            val drift = sin((t * 6.28318f * speed) + it) * 24f * density
            val raw = baseY - t * speed * size.height * 1.15f
            val y = ((raw % size.height) + size.height) % size.height
            val alpha = if (dark) 0.09f + 0.11f * rnd.nextFloat() else 0.11f + 0.12f * rnd.nextFloat()
            val color = Color(if (it % 2 == 0) palette.swatch else palette.swatch2)
            drawCircle(color.copy(alpha = alpha), radius = r, center = Offset(x + drift, y))
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.9f),
                radius = r * 0.34f,
                center = Offset(x + drift - r * 0.30f, y - r * 0.30f),
            )
            drawCircle(
                color = color.copy(alpha = alpha * 0.65f),
                radius = r * 0.94f,
                center = Offset(x + drift, y),
                style = Stroke(width = 1.6f * density),
            )
        }
    }
}

/** 首页「萌王利姆路」主题入口横幅：展示当前看板娘贴纸，点击进入主题工坊。 */
@Composable
fun RimuruHomeBanner(onOpenTheme: () -> Unit, modifier: Modifier = Modifier) {
    val anime = LocalQmAnime.current
    if (!anime.enabled || !anime.homeBannerEnabled) return
    val mascot = animeStickerOf(anime.mascot)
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
                        listOf(QmD.accentBg().copy(alpha = 0.94f), QmD.card().copy(alpha = 0.92f)),
                    ),
                )
                .padding(start = 15.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Surface(shape = RoundedCornerShape(50), color = QmD.accent().copy(alpha = 0.14f)) {
                    Text(
                        "RIMURU TEMPEST · 萌王利姆路",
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
            RimuruSticker(
                key = anime.mascot,
                modifier = Modifier.height(64.dp).widthIn(max = 74.dp).padding(start = 4.dp),
                contentDescription = mascot.label,
            )
        }
    }
}

private val RIMURU_QUIPS = listOf(
    "唔姆~ 今天也要加油哦！",
    "江农的课表，就交给我来守护！",
    "魔国联邦助手指令：记得多喝水～",
    "天气这么好，一起去吃冰淇淋吧！",
    "史莱姆模式启动，电量已充满～",
)

/**
 * 屏幕右下角悬浮看板娘：点一下换一句台词，点上方小标签进入主题工坊换装。
 * 仅在二次元主题启用且开启看板娘时显示；不拦截自身区域外任何点击。
 */
@Composable
fun RimuruMascotCorner(
    config: AnimeThemeConfig,
    onOpenTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!config.enabled || !config.mascotEnabled) return
    val dark = LocalQmDark.current
    val mascot = animeStickerOf(config.mascot)
    var quipIndex by remember { mutableIntStateOf(-1) }
    var talking by remember { mutableStateOf(false) }
    LaunchedEffect(talking, quipIndex) {
        if (talking) {
            delay(4600)
            talking = false
        }
    }
    Box(modifier = modifier, contentAlignment = Alignment.BottomEnd) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(end = 12.dp, bottom = 6.dp),
        ) {
            AnimatedVisibility(
                visible = talking,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
            ) {
                Surface(
                    onClick = { talking = false },
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp),
                    color = QmD.card().copy(alpha = if (dark) 0.94f else 0.96f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, QmD.accentLine()),
                    shadowElevation = 4.dp,
                ) {
                    Text(
                        text = RIMURU_QUIPS[quipIndex.coerceIn(0, RIMURU_QUIPS.lastIndex)],
                        color = QmD.ink(),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            RimuruSticker(
                key = config.mascot,
                modifier = Modifier
                    .height(82.dp)
                    .width(84.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        quipIndex = if (quipIndex < 0) 0 else (quipIndex + 1) % RIMURU_QUIPS.size
                        talking = true
                    },
                contentDescription = "看板娘 ${mascot.label}，点一下对话",
            )
            Spacer(Modifier.height(4.dp))
            Surface(
                onClick = onOpenTheme,
                shape = RoundedCornerShape(50),
                color = QmD.card().copy(alpha = 0.90f),
                border = androidx.compose.foundation.BorderStroke(1.dp, QmD.accentLine()),
            ) {
                Text(
                    "萌王 · 换装",
                    color = QmD.accent(),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp),
                )
            }
        }
    }
}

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
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color.White.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center,
            ) {
                RimuruSticker(key = stickerKey, modifier = Modifier.size(22.dp), circular = true)
            }
            Spacer(Modifier.width(8.dp))
            Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}
