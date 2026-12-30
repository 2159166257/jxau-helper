package com.qingmiao.jxau.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.qingmiao.jxau.R
import com.qingmiao.jxau.data.ANIME_CUSTOM_BTN_FILE
import java.io.File

/** 二次元主题内置贴纸 key → drawable-nodpi 资源（透明 WebP）。 */
fun animeStickerRes(key: String): Int? = when (key) {
    "dango" -> R.drawable.rimuru_dango
    "bubble" -> R.drawable.rimuru_bubble
    "chibi_mask" -> R.drawable.rimuru_chibi_mask
    "chibi_witch" -> R.drawable.rimuru_chibi_witch
    "head_hug" -> R.drawable.rimuru_head_hug
    "head_mask" -> R.drawable.rimuru_head_mask
    "surprise" -> R.drawable.rimuru_surprise
    "sit_slime" -> R.drawable.rimuru_sit_slime
    "stand_blue" -> R.drawable.rimuru_stand_blue
    "stand_black" -> R.drawable.rimuru_stand_black
    "water" -> R.drawable.rimuru_water
    "sword" -> R.drawable.rimuru_sword
    "miko" -> R.drawable.rimuru_miko
    "maou" -> R.drawable.rimuru_maou
    "duo" -> R.drawable.rimuru_duo
    "maou_dark" -> R.drawable.rimuru_maou_dark
    else -> null
}

/** 二次元主题内置背景 key → drawable-nodpi 资源（JPG）。 */
fun animeBackgroundRes(key: String): Int? = when (key) {
    "tatami" -> R.drawable.rimuru_bg_tatami
    "icecream" -> R.drawable.rimuru_bg_icecream
    "sunset" -> R.drawable.rimuru_bg_sunset
    "sea" -> R.drawable.rimuru_bg_sea
    else -> null
}

/**
 * 渲染一枚萌王 / 史莱姆贴纸。
 * [circular] 为 true 时按圆形裁切（适合头像与 Dock 图标）；[key] 为 "custom" 时读取相册自选按键图案。
 */
@Composable
fun RimuruSticker(
    key: String,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
    contentDescription: String? = null,
) {
    val clipped = if (circular) modifier.clip(CircleShape) else modifier
    if (key == "custom") {
        val context = LocalContext.current
        val file = File(context.filesDir, ANIME_CUSTOM_BTN_FILE)
        val bitmap = remember(file.exists(), file.lastModified()) {
            runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                contentScale = if (circular) ContentScale.Crop else ContentScale.Fit,
                modifier = clipped,
            )
            return
        }
    }
    val res = animeStickerRes(key) ?: animeStickerRes("dango") ?: return
    Image(
        painter = painterResource(res),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = clipped,
    )
}
