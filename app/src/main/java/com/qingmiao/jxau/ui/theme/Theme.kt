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
    "orange" -> if (dark) AccentPalette(Color(0xFFD9A48F), Color(0xFF49271C), Color(0xFF583226), Color(0xFFF2D8CD), Color(0xFF2E201B), Color(0xFF3B2720), Color(0xFF493129))
    else AccentPalette(Color(0xFF9C6049), Color.White, Color(0xFFF3E3DD), Color(0xFF3F2117), Color(0xFF754839), Color(0xFF845341), Color(0xFF936450))
    "gold" -> if (dark) AccentPalette(Color(0xFFD4BD86), Color(0xFF3B2F14), Color(0xFF493B1D), Color(0xFFF0E4C8), Color(0xFF262217), Color(0xFF322C1D), Color(0xFF403825))
    else AccentPalette(Color(0xFF866E3C), Color.White, Color(0xFFF1EBDD), Color(0xFF352A15), Color(0xFF65512D), Color(0xFF736039), Color(0xFF816E47))
    "blue" -> if (dark) AccentPalette(Color(0xFFA4C3D3), Color(0xFF15313F), Color(0xFF263E49), Color(0xFFD7E8F0), Color(0xFF18252C), Color(0xFF22343D), Color(0xFF2D4652))
    else AccentPalette(Color(0xFF4B6F83), Color.White, Color(0xFFE0EBF0), Color(0xFF1D3440), Color(0xFF35505F), Color(0xFF416071), Color(0xFF4E7082))
    "pink" -> if (dark) AccentPalette(Color(0xFFD7AAB7), Color(0xFF44232D), Color(0xFF54303B), Color(0xFFF3DAE1), Color(0xFF2B1C20), Color(0xFF382329), Color(0xFF472E36))
    else AccentPalette(Color(0xFF8D5F70), Color.White, Color(0xFFF1E3E8), Color(0xFF3B1F2A), Color(0xFF684555), Color(0xFF765061), Color(0xFF845E6F))
    else -> if (dark) AccentPalette(Color(0xFF93C7B0), Color(0xFF0F2E22), Color(0xFF214237), Color(0xFFCFECDD), Color(0xFF13241D), Color(0xFF1A3027), Color(0xFF223D32))
    else AccentPalette(Color(0xFF356B59), Color.White, Color(0xFFE1EFE8), Color(0xFF17382C), Color(0xFF2A5849), Color(0xFF306351), Color(0xFF376F5C))
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF356B59),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1EFE8),
    onPrimaryContainer = Color(0xFF17382C),
    secondary = Color(0xFF887250),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0EBDD),
    onSecondaryContainer = Color(0xFF3D3019),
    tertiary = Color(0xFF52747A),
    onTertiary = Color.White,
    background = Color(0xFFF5F7F3),
    onBackground = Color(0xFF1C2822),
    surface = Color(0xFFFCFDFB),
    onSurface = Color(0xFF1C2822),
    surfaceVariant = Color(0xFFECF1EC),
    onSurfaceVariant = Color(0xFF62716A),
    outline = Color(0xFFC8D2CB),
    error = Color(0xFFA9443A),
    onError = Color.White,
    errorContainer = Color(0xFFF8E2DE),
    onErrorContainer = Color(0xFF4A1610),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF93C7B0),
    onPrimary = Color(0xFF0F2E22),
    primaryContainer = Color(0xFF214237),
    onPrimaryContainer = Color(0xFFCFECDD),
    secondary = Color(0xFFD5BE94),
    onSecondary = Color(0xFF3B2D16),
    secondaryContainer = Color(0xFF493B23),
    onSecondaryContainer = Color(0xFFF2E2C5),
    tertiary = Color(0xFF9AC4CA),
    onTertiary = Color(0xFF003737),
    background = Color(0xFF0F1613),
    onBackground = Color(0xFFE3EAE5),
    surface = Color(0xFF16201B),
    onSurface = Color(0xFFE3EAE5),
    surfaceVariant = Color(0xFF1D2923),
    onSurfaceVariant = Color(0xFFA6B5AC),
    outline = Color(0xFF3A4A42),
    error = Color(0xFFEDB0A7),
    onError = Color(0xFF5C1A12),
    errorContainer = Color(0xFF61231D),
    onErrorContainer = Color(0xFFF8DAD5),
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
    val Gold = Color(0xFFD8C48E)
    val DeepGreen = Color(0xFF2F6654)
    val Leaf = Color(0xFF4F8A72)
    val Cream = Color(0xFFF7F5EC)
    val ErrorRed = Color(0xFFB45A4E)
    val SuccessGreen = Color(0xFF3E8A6A)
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
