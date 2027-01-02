package com.qingmiao.jxau.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.R
import com.qingmiao.jxau.ui.theme.QmBrand
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.LocalQmAnime
import com.qingmiao.jxau.ui.theme.LocalQmBackdrop
import com.qingmiao.jxau.ui.theme.LocalQmDark
import com.qingmiao.jxau.ui.theme.heroBrush

@Composable
fun BrandMark(size: Dp = 44.dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_logo),
        contentDescription = "江农helper",
        contentScale = ContentScale.Crop,
        modifier = modifier.size(size).clip(RoundedCornerShape(size * 115f / 512f)),
    )
}

@Composable
fun QmCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    color: Color = Color.Unspecified,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val anime = LocalQmAnime.current
    val backdrop = LocalQmBackdrop.current
    val style = if (anime.enabled) anime.cardStyle else "clean"
    val isDefaultShape = shape == RoundedCornerShape(20.dp)
    val resolvedShape = when {
        anime.enabled && isDefaultShape && anime.cardCornerDp >= 8f -> RoundedCornerShape(anime.cardCornerDp.dp)
        anime.enabled && isDefaultShape && style == "jelly" -> RoundedCornerShape(26.dp)
        anime.enabled && isDefaultShape && style == "glass" -> RoundedCornerShape(22.dp)
        else -> shape
    }
    val resolvedColor = if (color != Color.Unspecified) {
        if (anime.enabled && backdrop && anime.globalUiOpacity && color == QmD.card()) QmD.card() else color
    } else {
        QmD.card()
    }
    val resolvedBorder = when {
        anime.enabled && anime.cardBorderAlpha >= 0f -> {
            if (anime.cardBorderAlpha <= 0.01f) BorderStroke(0.dp, Color.Transparent)
            else BorderStroke(
                width = if (style == "jelly") 1.4.dp else 1.dp,
                color = if (style == "jelly") QmD.accent().copy(alpha = anime.cardBorderAlpha.coerceIn(0.05f, 1f))
                else QmD.accent().copy(alpha = anime.cardBorderAlpha.coerceIn(0.05f, 1f)),
            )
        }
        anime.enabled && style == "jelly" -> BorderStroke(1.4.dp, QmD.accentLine())
        else -> BorderStroke(1.dp, QmD.border())
    }
    val interaction = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Surface(
        modifier = modifier.then(interaction),
        shape = resolvedShape,
        color = resolvedColor,
        shadowElevation = if (anime.enabled && style == "glass") 2.dp else 0.dp,
        tonalElevation = 0.dp,
        border = resolvedBorder,
    ) {
        Box(Modifier.padding(contentPadding)) { content() }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = QmD.ink())
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = QmD.sub())
            }
        }
        if (action != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                Text(action, style = MaterialTheme.typography.labelLarge, color = QmD.accent())
            }
        }
    }
}

@Composable
fun Pill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    fontSize: Int = 11,
) {
    Surface(shape = RoundedCornerShape(50), color = containerColor, contentColor = contentColor, modifier = modifier) {
        Text(
            text = text,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

/**
 * 方案 D 顶栏：冷调纸白底、石墨黑标题、浅边框方形返回钮 + 可插 trailing 图标钮。
 */
@Composable
fun PageHero(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val animeTop = LocalQmAnime.current
    val topBg = if (animeTop.enabled && LocalQmBackdrop.current) {
        QmD.card()
    } else QmD.paper()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(topBg)
            .statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Surface(
                    onClick = onBack,
                    shape = if (LocalQmAnime.current.enabled) RoundedCornerShape(50) else RoundedCornerShape(11.dp),
                    color = QmD.card(),
                    border = BorderStroke(1.dp, QmD.border()),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = QmD.ink(),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = QmD.ink(),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        color = QmD.sub(),
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (animeTop.enabled && LocalWallpaperPanel.current != null) {
                WallpaperTopButton()
                Spacer(Modifier.width(6.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
        }
    }
}

/** 方案 D 方形图标按钮：白底浅边框，石墨黑图标。 */
@Composable
fun HeroIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, enabled: Boolean = true) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = if (LocalQmAnime.current.enabled) RoundedCornerShape(50) else RoundedCornerShape(11.dp),
        color = QmD.card(),
        contentColor = QmD.ink(),
        border = BorderStroke(1.dp, QmD.border()),
        modifier = Modifier.size(34.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = QmD.ink().copy(alpha = if (enabled) 1f else 0.35f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    if (value.isBlank()) return
    Row(modifier = modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(
            label,
            color = QmD.sub(),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(76.dp),
        )
        Text(
            value,
            color = QmD.ink(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = RoundedCornerShape(22.dp), color = QmD.accentBg(), modifier = Modifier.size(68.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(30.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = QmD.ink())
        Spacer(Modifier.height(6.dp))
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            color = QmD.sub(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = 21.sp,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(14.dp))
            TextButton(onClick = onAction) { Text(actionLabel, color = QmD.accent()) }
        }
    }
}

@Composable
fun GoldBadge(text: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(50), color = QmD.accentBg(), modifier = modifier) {
        Text(
            text,
            color = QmD.accent(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun VerticalGap(height: Dp) = Spacer(Modifier.height(height))

@Composable
fun HorizontalGap(width: Dp) = Spacer(Modifier.width(width))
