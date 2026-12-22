package com.qingmiao.jxau.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LocalQmDark = staticCompositionLocalOf { false }
val LocalQmAccent = staticCompositionLocalOf { accentPalette("green", false) }

data class AccentPalette(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
)

fun accentPalette(name: String, dark: Boolean): AccentPalette = when (name) {
    "orange", "gold", "blue", "pink" -> if (dark) AccentPalette(Color(0xFFF2F2F2), Color(0xFF0B0B0B), Color(0xFF262626), Color(0xFFEDEDED), Color(0xFF0B0B0B), Color(0xFF111111), Color(0xFF171717))
    else AccentPalette(Color(0xFF111111), Color.White, Color(0xFFF0F0F0), Color(0xFF111111), Color(0xFF0F0F0F), Color(0xFF151515), Color(0xFF1A1A1A))
    else -> if (dark) AccentPalette(Color(0xFFF2F2F2), Color(0xFF0B0B0B), Color(0xFF262626), Color(0xFFEDEDED), Color(0xFF0B0B0B), Color(0xFF111111), Color(0xFF171717))
    else AccentPalette(Color(0xFF111111), Color.White, Color(0xFFF0F0F0), Color(0xFF111111), Color(0xFF0F0F0F), Color(0xFF151515), Color(0xFF1A1A1A))
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF111111),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF0F0F0),
    onPrimaryContainer = Color(0xFF111111),
    secondary = Color(0xFF111111),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF4F4F4),
    onSecondaryContainer = Color(0xFF111111),
    tertiary = Color(0xFF333333),
    onTertiary = Color.White,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111111),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFF4F4F4),
    onSurfaceVariant = Color(0xFF6B6B6B),
    outline = Color(0xFFD9D9D9),
    error = Color(0xFFB00020),
    onError = Color.White,
    errorContainer = Color(0xFFF5E6E6),
    onErrorContainer = Color(0xFF7A0000),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF2F2F2),
    onPrimary = Color(0xFF0B0B0B),
    primaryContainer = Color(0xFF262626),
    onPrimaryContainer = Color(0xFFEDEDED),
    secondary = Color(0xFFDADADA),
    onSecondary = Color(0xFF151515),
    secondaryContainer = Color(0xFF2B2B2B),
    onSecondaryContainer = Color(0xFFEDEDED),
    tertiary = Color(0xFFBFBFBF),
    onTertiary = Color(0xFF003737),
    background = Color(0xFF0B0B0B),
    onBackground = Color(0xFFF2F2F2),
    surface = Color(0xFF151515),
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = Color(0xFF1F1F1F),
    onSurfaceVariant = Color(0xFFB5B5B5),
    outline = Color(0xFF3A3A3A),
    error = Color(0xFFF0A8A2),
    onError = Color(0xFF5C0000),
    errorContainer = Color(0xFF4A1818),
    onErrorContainer = Color(0xFFF5DEDC),
)

private val QmTypography: Typography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.15).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Medium),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Medium),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.Medium),
    )
}

@Composable
fun QingmiaoTheme(darkTheme: Boolean = isSystemInDarkTheme(), accentName: String = "green", content: @Composable () -> Unit) {
    val accent = accentPalette(accentName, darkTheme)
    val base = if (darkTheme) DarkColors else LightColors
    val scheme = base.copy(
        primary = accent.primary, onPrimary = accent.onPrimary,
        primaryContainer = accent.primaryContainer, onPrimaryContainer = accent.onPrimaryContainer,
    )
    CompositionLocalProvider(LocalQmDark provides darkTheme, LocalQmAccent provides accent) {
        MaterialTheme(
            colorScheme = scheme,
            typography = QmTypography,
            content = content,
        )
    }
}

data class CourseColor(val background: Color, val foreground: Color, val accent: Color)

private val LightCourseColors = listOf(
    CourseColor(Color(0xFFF2F2F2), Color(0xFF111111), Color(0xFF333333)),
    CourseColor(Color(0xFFEFEFEF), Color(0xFF111111), Color(0xFF4A4A4A)),
    CourseColor(Color(0xFFF6F6F6), Color(0xFF111111), Color(0xFF2B2B2B)),
    CourseColor(Color(0xFFE9E9E9), Color(0xFF111111), Color(0xFF3D3D3D)),
    CourseColor(Color(0xFFF8F8F8), Color(0xFF111111), Color(0xFF262626)),
    CourseColor(Color(0xFFEDEDED), Color(0xFF111111), Color(0xFF444444)),
    CourseColor(Color(0xFFF5F5F5), Color(0xFF111111), Color(0xFF303030)),
    CourseColor(Color(0xFFF1F1F1), Color(0xFF111111), Color(0xFF3A3A3A)),
    CourseColor(Color(0xFFF9F9F9), Color(0xFF111111), Color(0xFF222222)),
    CourseColor(Color(0xFFECECEC), Color(0xFF111111), Color(0xFF484848)),
)

private val DarkCourseColors = listOf(
    CourseColor(Color(0xFF1A1A1A), Color(0xFFF2F2F2), Color(0xFFBFBFBF)),
    CourseColor(Color(0xFF151515), Color(0xFFF2F2F2), Color(0xFFA8A8A8)),
    CourseColor(Color(0xFF1E1E1E), Color(0xFFF2F2F2), Color(0xFFB5B5B5)),
    CourseColor(Color(0xFF121212), Color(0xFFF2F2F2), Color(0xFFAAAAAA)),
    CourseColor(Color(0xFF202020), Color(0xFFF2F2F2), Color(0xFFBDBDBD)),
    CourseColor(Color(0xFF171717), Color(0xFFF2F2F2), Color(0xFFA5A5A5)),
    CourseColor(Color(0xFF1C1C1C), Color(0xFFF2F2F2), Color(0xFFB3B3B3)),
    CourseColor(Color(0xFF111111), Color(0xFFF2F2F2), Color(0xFFA0A0A0)),
    CourseColor(Color(0xFF222222), Color(0xFFF2F2F2), Color(0xFFC2C2C2)),
    CourseColor(Color(0xFF191919), Color(0xFFF2F2F2), Color(0xFFADADAD)),
)

val COURSE_COLOR_COUNT = 10

@Composable
fun courseColor(index: Int): CourseColor {
    val palette = if (LocalQmDark.current) DarkCourseColors else LightCourseColors
    return palette[((index % palette.size) + palette.size) % palette.size]
}

object QmBrand {
    val Gold = Color(0xFF111111)
    val DeepGreen = Color(0xFF111111)
    val Leaf = Color(0xFF111111)
    val Cream = Color(0xFFFFFFFF)
    val ErrorRed = Color(0xFFB00020)
    val SuccessGreen = Color(0xFF111111)
}

@Composable
fun heroBrush(): Brush {
    val accent = LocalQmAccent.current
    // 极轻的明度过渡，避免高饱和渐变造成视觉疲劳。
    return Brush.linearGradient(listOf(accent.heroStart, accent.heroMid))
}

@Composable
fun gradeTone(scoreText: String, passed: Boolean): Pair<Color, Color> {
    val dark = LocalQmDark.current
    return when {
        !passed -> if (dark) Color(0xFFFFB4AB) to Color(0xFFFFDAD6) else Color(0xFFBA1A1A) to Color(0xFFFFDAD6)
        scoreText.trim().toDoubleOrNull()?.let { it >= 90 } == true ->
            if (dark) Color(0xFF7FD6A9) to Color(0xFF15513A) else Color(0xFF117A52) to Color(0xFFD5F2E0)
        else -> if (dark) Color(0xFFF1C56B) to Color(0xFF5A420D) else Color(0xFFA26512) to Color(0xFFFBEBD0)
    }
}
