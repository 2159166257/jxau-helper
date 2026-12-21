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
    "orange" -> if (dark) AccentPalette(Color(0xFFFFB68A), Color(0xFF552000), Color(0xFF7A3614), Color(0xFFFFDCC8), Color(0xFF4A1D0B), Color(0xFF7A3614), Color(0xFFA65425))
    else AccentPalette(Color(0xFFC65F22), Color.White, Color(0xFFFFE0CC), Color(0xFF5A2306), Color(0xFF8F3E12), Color(0xFFC65F22), Color(0xFFE58B5A))
    "gold" -> if (dark) AccentPalette(Color(0xFFF1C56B), Color(0xFF3F2E00), Color(0xFF5A420D), Color(0xFFFFE2A6), Color(0xFF3F2D07), Color(0xFF6B4D0D), Color(0xFF997527))
    else AccentPalette(Color(0xFF9A6A10), Color.White, Color(0xFFFFE8B8), Color(0xFF3C2A00), Color(0xFF6E4A08), Color(0xFF9A6A10), Color(0xFFD2A03C))
    "blue" -> if (dark) AccentPalette(Color(0xFF9CCBFA), Color(0xFF063354), Color(0xFF16456B), Color(0xFFD2E7FF), Color(0xFF0B2740), Color(0xFF16456B), Color(0xFF25689E))
    else AccentPalette(Color(0xFF2D6CA8), Color.White, Color(0xFFD8EAFB), Color(0xFF0D3556), Color(0xFF174A75), Color(0xFF2D6CA8), Color(0xFF5B9BD5))
    "pink" -> if (dark) AccentPalette(Color(0xFFF4A9C0), Color(0xFF571D31), Color(0xFF702D46), Color(0xFFFFD9E4), Color(0xFF461425), Color(0xFF702D46), Color(0xFFA34869))
    else AccentPalette(Color(0xFFB3476B), Color.White, Color(0xFFFCE0E9), Color(0xFF5B1830), Color(0xFF7A2945), Color(0xFFB3476B), Color(0xFFDC7695))
    else -> if (dark) AccentPalette(Color(0xFF7FD6A9), Color(0xFF063822), Color(0xFF15513A), Color(0xFFB5F5D2), Color(0xFF0B2B1E), Color(0xFF14503A), Color(0xFF1F6B4F))
    else AccentPalette(Color(0xFF176B4A), Color.White, Color(0xFFD5F2E0), Color(0xFF0A3B28), Color(0xFF0E5A3C), Color(0xFF1F805A), Color(0xFF3B9C72))
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF176B4A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F2E0),
    onPrimaryContainer = Color(0xFF0A3B28),
    secondary = Color(0xFFB7791F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEBC7),
    onSecondaryContainer = Color(0xFF4B3100),
    tertiary = Color(0xFF2C7A7B),
    onTertiary = Color.White,
    background = Color(0xFFF5F6F0),
    onBackground = Color(0xFF17211B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF17211B),
    surfaceVariant = Color(0xFFEEF1EA),
    onSurfaceVariant = Color(0xFF5F6B63),
    outline = Color(0xFFC6CDC5),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD6A9),
    onPrimary = Color(0xFF063822),
    primaryContainer = Color(0xFF15513A),
    onPrimaryContainer = Color(0xFFB5F5D2),
    secondary = Color(0xFFF1C56B),
    onSecondary = Color(0xFF402D00),
    secondaryContainer = Color(0xFF5A420D),
    onSecondaryContainer = Color(0xFFFFE2A6),
    tertiary = Color(0xFF86D6D4),
    onTertiary = Color(0xFF003737),
    background = Color(0xFF0E1712),
    onBackground = Color(0xFFE3ECE5),
    surface = Color(0xFF15211A),
    onSurface = Color(0xFFE3ECE5),
    surfaceVariant = Color(0xFF1D2B23),
    onSurfaceVariant = Color(0xFFAFC1B5),
    outline = Color(0xFF3D5045),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val QmTypography: Typography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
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
    CourseColor(Color(0xFFDDF3E4), Color(0xFF165A3A), Color(0xFF2E9B68)),
    CourseColor(Color(0xFFDCEEFB), Color(0xFF16527A), Color(0xFF3B9AD9)),
    CourseColor(Color(0xFFFBEBD0), Color(0xFF7A4C08), Color(0xFFD99A2B)),
    CourseColor(Color(0xFFFBE0E6), Color(0xFF8A2845), Color(0xFFE06A8B)),
    CourseColor(Color(0xFFE9E2FB), Color(0xFF4B338A), Color(0xFF8A72D6)),
    CourseColor(Color(0xFFD8F2EE), Color(0xFF135E59), Color(0xFF3AAEA4)),
    CourseColor(Color(0xFFFCE3D5), Color(0xFF82411E), Color(0xFFE58B5A)),
    CourseColor(Color(0xFFE8F1D2), Color(0xFF496415), Color(0xFF8DB33F)),
    CourseColor(Color(0xFFE1E7FB), Color(0xFF2A4384), Color(0xFF607FD6)),
    CourseColor(Color(0xFFF4E9C8), Color(0xFF6B5314), Color(0xFFC2A043)),
)

private val DarkCourseColors = listOf(
    CourseColor(Color(0xFF173D2B), Color(0xFF9BE7BC), Color(0xFF52C58D)),
    CourseColor(Color(0xFF183549), Color(0xFFA8D8F5), Color(0xFF5DB5E8)),
    CourseColor(Color(0xFF423317), Color(0xFFF7D48F), Color(0xFFE8B34F)),
    CourseColor(Color(0xFF422330), Color(0xFFF7B8CB), Color(0xFFE783A2)),
    CourseColor(Color(0xFF2E284A), Color(0xFFD1C6F7), Color(0xFFA994F0)),
    CourseColor(Color(0xFF153D3B), Color(0xFFA4E5DF), Color(0xFF59C8BF)),
    CourseColor(Color(0xFF452B20), Color(0xFFF6C4A9), Color(0xFFEC9A70)),
    CourseColor(Color(0xFF2B3C1B), Color(0xFFCBE5A3), Color(0xFF9FC65E)),
    CourseColor(Color(0xFF222D4A), Color(0xFFBECBF7), Color(0xFF829CEB)),
    CourseColor(Color(0xFF41391D), Color(0xFFEDD99A), Color(0xFFD6B65E)),
)

val COURSE_COLOR_COUNT = 10

@Composable
fun courseColor(index: Int): CourseColor {
    val palette = if (LocalQmDark.current) DarkCourseColors else LightCourseColors
    return palette[((index % palette.size) + palette.size) % palette.size]
}

object QmBrand {
    val Gold = Color(0xFFF4C76B)
    val DeepGreen = Color(0xFF0E5A3C)
    val Leaf = Color(0xFF2E9B68)
    val Cream = Color(0xFFFFF8E8)
    val ErrorRed = Color(0xFFD64545)
    val SuccessGreen = Color(0xFF1E9E6A)
}

@Composable
fun heroBrush(): Brush {
    val accent = LocalQmAccent.current
    return Brush.linearGradient(listOf(accent.heroStart, accent.heroMid, accent.heroEnd))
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
