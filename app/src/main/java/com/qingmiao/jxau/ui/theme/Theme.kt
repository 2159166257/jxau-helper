package com.qingmiao.jxau.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.AnimeThemeConfig
import com.qingmiao.jxau.data.animePaletteOf

/** 方案 D「清透仪器舱」设计系统 —— 纸白 / 石墨黑 / 电光靛蓝 / 等宽数字仪表。 */

val LocalQmDark = staticCompositionLocalOf { false }
val LocalQmAccent = staticCompositionLocalOf { accentPalette("indigo", false) }
/** v2.26.0：全局二次元主题配置（默认关闭）。 */
val LocalQmAnime = staticCompositionLocalOf { AnimeThemeConfig() }
/** 全屏二次元壁纸是否正在绘制；为 true 时页面底色/主表面透明以透出壁纸。 */
val LocalQmBackdrop = staticCompositionLocalOf { false }

/** 当前主题主色三元组（主色 / 柔和容器色 / 主色边缘线），供装饰组件取用。 */
@Composable
fun animeAccentPrimary(): Color {
    val cfg = LocalQmAnime.current
    val p = animePaletteOf(cfg.palette)
    return Color(if (LocalQmDark.current) p.darkPrimary else p.lightPrimary)
}

/** 方案 D 固定色板（供 composable 直接取用，不依赖 Material 主题槽位）。 */
object QmD {
    // 浅色 · 冷调纸白
    val Paper = Color(0xFFFAFBFD)
    val White = Color(0xFFFFFFFF)
    val Ink = Color(0xFF0B0F19)
    val Sub = Color(0xFF646B7A)
    val Faint = Color(0xFF9BA3B2)
    val Border = Color(0xFFE6E8EF)
    val BorderSoft = Color(0xFFEEF0F5)
    val Accent = Color(0xFF4F46E5)
    val AccentBg = Color(0xFFEEF0FF)
    val AccentLine = Color(0xFFC7D2FE)
    val AccentSoft = Color(0xFF818CF8)
    val Ok = Color(0xFF059669)
    val OkBg = Color(0xFFECFDF5)
    val OkLine = Color(0xFFA7F3D0)
    val Warn = Color(0xFFB45309)
    val WarnBg = Color(0xFFFEF3C7)
    val Danger = Color(0xFFDC2626)
    val DangerBg = Color(0xFFFEF2F2)

    // 深色 · 石墨舱
    val DarkBg = Color(0xFF0B0F19)
    val DarkSurface = Color(0xFF121826)
    val DarkSurface2 = Color(0xFF1A2130)
    val DarkBorder = Color(0xFF232B3D)
    val DarkBorderSoft = Color(0xFF1D2433)
    val DarkInk = Color(0xFFF2F4F8)
    val DarkSub = Color(0xFF9BA3B2)
    val DarkFaint = Color(0xFF646B7A)
    val DarkAccent = Color(0xFF8B93FF)
    val DarkAccentBg = Color(0xFF1E2148)

    @Composable
    fun ink(): Color = if (LocalQmDark.current) DarkInk else Ink
    @Composable
    fun sub(): Color = if (LocalQmDark.current) DarkSub else Sub
    @Composable
    fun faint(): Color = if (LocalQmDark.current) DarkFaint else Faint
    @Composable
    fun paper(): Color = when {
        LocalQmBackdrop.current -> Color.Transparent
        LocalQmDark.current -> DarkBg
        else -> Paper
    }
    @Composable
    fun card(): Color {
        val anime = LocalQmAnime.current
        val base = if (anime.enabled) {
            if (LocalQmDark.current) Color(0xFF0F1E31) else Color(0xFFFFFFFF)
        } else if (LocalQmDark.current) DarkSurface else White
        // v2.27.0：壁纸展示时让直接引用 QmD.card() 的 Surface / background 也统一变透明（卡片不透明度全局联动）
        return if (anime.enabled && LocalQmBackdrop.current && anime.globalUiOpacity) {
            base.copy(alpha = anime.cardOpacity.coerceIn(0.05f, 1.0f))
        } else base
    }

    /** 纯享透明模式（cardOpacity < 0.35）下的柔和文字光晕色：叠在文字下方保证壁纸透出时文字依然清晰。 */
    @Composable
    fun legibilityHalo(): Color {
        val anime = LocalQmAnime.current
        if (!anime.enabled || !LocalQmBackdrop.current || anime.cardOpacity >= 0.35f) return Color.Transparent
        return (if (LocalQmDark.current) Color(0xFF07111F) else Color(0xFFFFFFFF)).copy(alpha = 0.55f)
    }
    @Composable
    fun border(): Color {
        val anime = LocalQmAnime.current
        if (anime.enabled) {
            val p = Color(if (LocalQmDark.current) animePaletteOf(anime.palette).darkPrimary else animePaletteOf(anime.palette).lightPrimary)
            val baseA = if (LocalQmDark.current) 0.26f else 0.16f
            val pureBoost = if (LocalQmBackdrop.current && anime.cardOpacity < 0.35f) 0.12f * (1f - anime.cardOpacity / 0.35f) else 0f
            return p.copy(alpha = (baseA + pureBoost).coerceAtMost(0.42f))
        }
        return if (LocalQmDark.current) DarkBorder else Border
    }
    @Composable
    fun borderSoft(): Color {
        val anime = LocalQmAnime.current
        if (anime.enabled) {
            val p = Color(if (LocalQmDark.current) animePaletteOf(anime.palette).darkPrimary else animePaletteOf(anime.palette).lightPrimary)
            return p.copy(alpha = if (LocalQmDark.current) 0.13f else 0.08f)
        }
        return if (LocalQmDark.current) DarkBorderSoft else BorderSoft
    }
    @Composable
    fun accent(): Color {
        val anime = LocalQmAnime.current
        return if (anime.enabled) {
            Color(if (LocalQmDark.current) animePaletteOf(anime.palette).darkPrimary else animePaletteOf(anime.palette).lightPrimary)
        } else if (LocalQmDark.current) DarkAccent else Accent
    }
    @Composable
    fun accentBg(): Color {
        val anime = LocalQmAnime.current
        if (anime.enabled) {
            val c = Color(if (LocalQmDark.current) animePaletteOf(anime.palette).darkContainer else animePaletteOf(anime.palette).lightContainer)
            return if (LocalQmBackdrop.current && anime.globalUiOpacity) {
                c.copy(alpha = (0.24f + anime.cardOpacity.coerceIn(0.05f, 1.0f) * 0.68f).coerceAtMost(1f))
            } else c
        }
        return if (LocalQmDark.current) DarkAccentBg else AccentBg
    }
    @Composable
    fun accentLine(): Color {
        val anime = LocalQmAnime.current
        if (anime.enabled) return accent().copy(alpha = if (LocalQmDark.current) 0.48f else 0.32f)
        return if (LocalQmDark.current) Color(0xFF343A7A) else AccentLine
    }
    @Composable
    fun ok(): Color = if (LocalQmDark.current) Color(0xFF34D399) else Ok
    @Composable
    fun okBg(): Color = if (LocalQmDark.current) Color(0xFF0F2E27) else OkBg
    @Composable
    fun warn(): Color = if (LocalQmDark.current) Color(0xFFFBBF24) else Warn
    @Composable
    fun warnBg(): Color = if (LocalQmDark.current) Color(0xFF3A2E12) else WarnBg
    @Composable
    fun danger(): Color = if (LocalQmDark.current) Color(0xFFF87171) else Danger
    @Composable
    fun dangerBg(): Color = if (LocalQmDark.current) Color(0xFF3B1A1A) else DangerBg
}

/** 等宽数字字体族（系统 monospace，tabular 数字在 Android 默认等宽）。 */
val QmMono: FontFamily = FontFamily.Monospace

data class AccentPalette(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
)

fun accentPalette(name: String, dark: Boolean): AccentPalette {
    if (name.startsWith("anime_")) {
        val p = animePaletteOf(name.removePrefix("anime_"))
        return if (dark) {
            AccentPalette(
                primary = Color(p.darkPrimary), onPrimary = Color(0xFF0B1220),
                primaryContainer = Color(p.darkContainer), onPrimaryContainer = Color(0xFFE8F2FF),
                heroStart = Color(p.darkHeroStart), heroMid = Color(p.darkHeroMid), heroEnd = Color(p.darkHeroEnd),
            )
        } else {
            AccentPalette(
                primary = Color(p.lightPrimary), onPrimary = Color.White,
                primaryContainer = Color(p.lightContainer), onPrimaryContainer = Color(p.lightPrimary),
                heroStart = Color(p.lightHeroStart), heroMid = Color(p.lightHeroMid), heroEnd = Color(p.lightHeroEnd),
            )
        }
    }
    val accent = when (name) {
        "orange" -> Color(0xFFB45309) to Color(0xFFFEF3C7)
        "gold" -> Color(0xFFA16207) to Color(0xFFFEF9C3)
        "blue" -> Color(0xFF1D4ED8) to Color(0xFFDBEAFE)
        "pink" -> Color(0xFFBE185D) to Color(0xFFFCE7F3)
        else -> QmD.Accent to QmD.AccentBg // green / indigo 默认方案 D
    }
    val (light, lightContainer) = accent
    if (dark) {
        val darkMain = when (name) {
            "orange" -> Color(0xFFFBBF24)
            "gold" -> Color(0xFFFDE047)
            "blue" -> Color(0xFF93C5FD)
            "pink" -> Color(0xFFF9A8D4)
            else -> Color(0xFF8B93FF)
        }
        return AccentPalette(
            primary = darkMain, onPrimary = Color(0xFF0B0F19),
            primaryContainer = Color(0xFF1E2148), onPrimaryContainer = Color(0xFFE0E3FF),
            heroStart = Color(0xFF141A2A), heroMid = Color(0xFF101624), heroEnd = Color(0xFF0C111C),
        )
    }
    return AccentPalette(
        primary = light, onPrimary = Color.White,
        primaryContainer = lightContainer, onPrimaryContainer = Color(0xFF3730A3),
        heroStart = Color(0xFFFFFFFF), heroMid = Color(0xFFF8F9FF), heroEnd = Color(0xFFF3F4FF),
    )
}

private val LightColors = lightColorScheme(
    primary = QmD.Accent,
    onPrimary = Color.White,
    primaryContainer = QmD.AccentBg,
    onPrimaryContainer = Color(0xFF3730A3),
    secondary = Color(0xFF334155),
    onSecondary = Color.White,
    secondaryContainer = QmD.BorderSoft,
    onSecondaryContainer = QmD.Ink,
    tertiary = Color(0xFF6366F1),
    onTertiary = Color.White,
    background = QmD.Paper,
    onBackground = QmD.Ink,
    surface = QmD.White,
    onSurface = QmD.Ink,
    surfaceVariant = QmD.BorderSoft,
    onSurfaceVariant = QmD.Sub,
    outline = QmD.Border,
    outlineVariant = QmD.BorderSoft,
    error = QmD.Danger,
    onError = Color.White,
    errorContainer = QmD.DangerBg,
    onErrorContainer = Color(0xFF991B1B),
    surfaceContainerLowest = QmD.White,
    surfaceContainerLow = QmD.White,
    surfaceContainer = QmD.White,
    surfaceContainerHigh = Color(0xFFF5F6FA),
    surfaceContainerHighest = QmD.BorderSoft,
)

private val DarkColors = darkColorScheme(
    primary = QmD.DarkAccent,
    onPrimary = Color(0xFF0B0F19),
    primaryContainer = QmD.DarkAccentBg,
    onPrimaryContainer = Color(0xFFE0E3FF),
    secondary = Color(0xFF9BA3B2),
    onSecondary = Color(0xFF0B0F19),
    secondaryContainer = QmD.DarkSurface2,
    onSecondaryContainer = QmD.DarkInk,
    tertiary = Color(0xFF8B93FF),
    onTertiary = Color(0xFF0B0F19),
    background = QmD.DarkBg,
    onBackground = QmD.DarkInk,
    surface = QmD.DarkSurface,
    onSurface = QmD.DarkInk,
    surfaceVariant = QmD.DarkSurface2,
    onSurfaceVariant = QmD.DarkSub,
    outline = QmD.DarkBorder,
    outlineVariant = QmD.DarkBorderSoft,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF3B1A1A),
    onErrorContainer = Color(0xFFFECACA),
    surfaceContainerLowest = QmD.DarkBg,
    surfaceContainerLow = QmD.DarkSurface,
    surfaceContainer = QmD.DarkSurface,
    surfaceContainerHigh = QmD.DarkSurface2,
    surfaceContainerHighest = Color(0xFF222A3C),
)

private val QmTypography: Typography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelSmall = base.labelSmall.copy(letterSpacing = 0.3.sp),
    )
}

@Composable
fun QingmiaoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentName: String = "green",
    animeTheme: AnimeThemeConfig = AnimeThemeConfig(),
    content: @Composable () -> Unit,
) {
    val effectiveAccent = if (animeTheme.enabled) "anime_${animeTheme.palette}" else accentName
    val accent = accentPalette(effectiveAccent, darkTheme)
    val base = if (darkTheme) DarkColors else LightColors
    val surfaceAlpha = if (animeTheme.enabled && animeTheme.globalUiOpacity) animeTheme.cardOpacity.coerceIn(0.05f, 1.0f) else 1f
    val scheme = base.copy(
        primary = accent.primary, onPrimary = accent.onPrimary,
        primaryContainer = if (animeTheme.enabled && animeTheme.globalUiOpacity) accent.primaryContainer.copy(alpha = (0.3f + surfaceAlpha * 0.7f).coerceAtMost(1f)) else accent.primaryContainer,
        onPrimaryContainer = accent.onPrimaryContainer,
        outline = if (animeTheme.enabled) accent.primary.copy(alpha = if (darkTheme) 0.26f else 0.16f) else base.outline,
        // v2.27.0：全局壁纸透明度联动 Material3 默认表面（Card/Surface/NavigationBar 等）
        background = if (animeTheme.enabled && animeTheme.globalUiOpacity) base.background.copy(alpha = surfaceAlpha) else base.background,
        surface = if (surfaceAlpha < 1f) base.surface.copy(alpha = surfaceAlpha) else base.surface,
        surfaceVariant = if (surfaceAlpha < 1f) base.surfaceVariant.copy(alpha = (0.3f + surfaceAlpha * 0.7f).coerceAtMost(1f)) else base.surfaceVariant,
        surfaceContainerLow = if (surfaceAlpha < 1f) base.surfaceContainerLow.copy(alpha = surfaceAlpha) else base.surfaceContainerLow,
        surfaceContainer = if (surfaceAlpha < 1f) base.surfaceContainer.copy(alpha = surfaceAlpha) else base.surfaceContainer,
        surfaceContainerHigh = if (surfaceAlpha < 1f) base.surfaceContainerHigh.copy(alpha = (0.4f + surfaceAlpha * 0.6f).coerceAtMost(1f)) else base.surfaceContainerHigh,
    )
    val shapes = if (animeTheme.enabled) {
        when (animeTheme.buttonShape) {
            "soft" -> Shapes(
                small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(22.dp),
            )
            "sharp" -> Shapes(
                small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(10.dp), large = RoundedCornerShape(14.dp),
            )
            else -> Shapes(
                small = RoundedCornerShape(18.dp), medium = RoundedCornerShape(22.dp), large = RoundedCornerShape(28.dp),
            )
        }
    } else Shapes()
    CompositionLocalProvider(
        LocalQmDark provides darkTheme,
        LocalQmAccent provides accent,
        LocalQmAnime provides animeTheme,
        LocalQmBackdrop provides animeTheme.enabled,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = QmTypography,
            shapes = shapes,
            content = content,
        )
    }
}

/** 页面底色：二次元壁纸激活时透明，透出底层壁纸；否则回退 Material 背景色。 */
@Composable
fun Modifier.qmAnimePageBackground(): Modifier =
    this.background(if (LocalQmBackdrop.current) Color.Transparent else MaterialTheme.colorScheme.background)

data class CourseColor(val background: Color, val foreground: Color, val accent: Color)

private val LightCourseColors = listOf(
    CourseColor(Color(0xFFEEF0FF), Color(0xFF312E81), Color(0xFF4F46E5)),
    CourseColor(Color(0xFFECFDF5), Color(0xFF064E3B), Color(0xFF059669)),
    CourseColor(Color(0xFFFEF3C7), Color(0xFF78350F), Color(0xFFD97706)),
    CourseColor(Color(0xFFE0F2FE), Color(0xFF075985), Color(0xFF0284C7)),
    CourseColor(Color(0xFFFCE7F3), Color(0xFF831843), Color(0xFFDB2777)),
    CourseColor(Color(0xFFF3E8FF), Color(0xFF4C1D95), Color(0xFF7C3AED)),
    CourseColor(Color(0xFFCCFBF1), Color(0xFF134E4A), Color(0xFF0D9488)),
    CourseColor(Color(0xFFFFE4E6), Color(0xFF881337), Color(0xFFE11D48)),
    CourseColor(Color(0xFFE0E7FF), Color(0xFF1E1B4B), Color(0xFF6366F1)),
    CourseColor(Color(0xFFFEF9C3), Color(0xFF713F12), Color(0xFFCA8A04)),
)

private val DarkCourseColors = listOf(
    CourseColor(Color(0xFF1E2148), Color(0xFFE0E3FF), Color(0xFF8B93FF)),
    CourseColor(Color(0xFF0F2E27), Color(0xFFA7F3D0), Color(0xFF34D399)),
    CourseColor(Color(0xFF3A2E12), Color(0xFFFDE68A), Color(0xFFFBBF24)),
    CourseColor(Color(0xFF0C2A3F), Color(0xFFBAE6FD), Color(0xFF38BDF8)),
    CourseColor(Color(0xFF3B1A2C), Color(0xFFFBCFE8), Color(0xFFF472B6)),
    CourseColor(Color(0xFF2A1B45), Color(0xFFDDD6FE), Color(0xFFA78BFA)),
    CourseColor(Color(0xFF11332F), Color(0xFF99F6E4), Color(0xFF2DD4BF)),
    CourseColor(Color(0xFF3B1A22), Color(0xFFFECDD3), Color(0xFFFB7185)),
    CourseColor(Color(0xFF1E2148), Color(0xFFE0E3FF), Color(0xFF818CF8)),
    CourseColor(Color(0xFF33290E), Color(0xFFFEF08A), Color(0xFFFACC15)),
)

val COURSE_COLOR_COUNT = 10

@Composable
fun courseColor(index: Int): CourseColor {
    val palette = if (LocalQmDark.current) DarkCourseColors else LightCourseColors
    return palette[((index % palette.size) + palette.size) % palette.size]
}

object QmBrand {
    val Gold = Color(0xFF4F46E5)
    val DeepGreen = Color(0xFF059669)
    val Leaf = Color(0xFF4F46E5)
    val Cream = Color(0xFFFAFBFD)
    val ErrorRed = Color(0xFFDC2626)
    val SuccessGreen = Color(0xFF059669)
}

@Composable
fun heroBrush(): Brush {
    val accent = LocalQmAccent.current
    val anime = LocalQmAnime.current
    val a = if (anime.enabled && LocalQmBackdrop.current && anime.globalUiOpacity) {
        (0.22f + anime.cardOpacity.coerceIn(0.05f, 1.0f) * 0.72f).coerceAtMost(1f)
    } else 1f
    return Brush.linearGradient(
        listOf(accent.heroStart.copy(alpha = a), accent.heroMid.copy(alpha = a), accent.heroEnd.copy(alpha = a)),
    )
}

@Composable
fun gradeTone(scoreText: String, passed: Boolean): Pair<Color, Color> {
    val dark = LocalQmDark.current
    return when {
        !passed -> if (dark) Color(0xFFF87171) to Color(0xFF3B1A1A) else Color(0xFFB91C1C) to Color(0xFFFEE2E2)
        scoreText.trim().toDoubleOrNull()?.let { it >= 90 } == true ->
            if (dark) Color(0xFF34D399) to Color(0xFF0F2E27) else Color(0xFF047857) to Color(0xFFECFDF5)
        scoreText.trim().toDoubleOrNull()?.let { it >= 60 } == true ->
            if (dark) Color(0xFFE0E3FF) to Color(0xFF1E2148) else Color(0xFF3730A3) to Color(0xFFEEF0FF)
        else -> if (dark) Color(0xFFFBBF24) to Color(0xFF3A2E12) else Color(0xFFB45309) to Color(0xFFFEF3C7)
    }
}
