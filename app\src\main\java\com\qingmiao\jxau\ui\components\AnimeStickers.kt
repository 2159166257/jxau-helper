package com.qingmiao.jxau.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.qingmiao.jxau.R
import com.qingmiao.jxau.data.ANIME_CUSTOM_BTN_FILE
import java.io.File

/** 按目标最大宽高做 inJustDecodeBounds 采样解码，防止 4K 壁纸 / 高清贴纸整图载入导致 OOM。 */
fun decodeSampledFile(path: String, maxWidth: Int = 1600, maxHeight: Int = 2400): androidx.compose.ui.graphics.ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    val bw = if (bounds.outWidth > 0) bounds.outWidth else maxWidth
    val bh = if (bounds.outHeight > 0) bounds.outHeight else maxHeight
    var sample = 1
    while (bw / (sample * 2) >= maxWidth || bh / (sample * 2) >= maxHeight) sample *= 2
    if (sample <= 1 && (bw > maxWidth * 2 || bh > maxHeight * 2)) {
        sample = minOf(bw / maxWidth, bh / maxHeight).coerceAtLeast(1)
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
    BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
}.getOrNull()

/** 读取主题包本地图片（壁纸或贴纸），支持采样压缩与文件更新时间戳缓存。 */
@Composable
fun rememberPackImageBitmap(
    path: String?,
    stamp: Any? = 0L,
    inSampleSize: Int = 0,
): androidx.compose.ui.graphics.ImageBitmap? {
    if (path.isNullOrBlank()) return null
    val file = remember(path) { File(path) }
    val mtime = file.lastModified()
    return remember(path, mtime, stamp, inSampleSize) {
        if (!file.exists() || !file.isFile) null
        else runCatching {
            val sample = if (inSampleSize > 1) {
                inSampleSize
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                val maxSide = maxOf(bounds.outWidth, bounds.outHeight, 1)
                (maxSide / 1600).coerceAtLeast(1)
            }
            val opts = BitmapFactory.Options().apply { this.inSampleSize = sample.coerceAtLeast(1) }
            BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
        }.getOrNull()
    }
}

/** 二次元主题内置贴纸 key → drawable-nodpi 资源（透明 WebP）。 */
fun animeStickerRes(key: String): Int? = when (key) {
        "dango" -> R.drawable.rimuru_dango
        "bubble" -> R.drawable.rimuru_bubble
        "head_hug" -> R.drawable.rimuru_head_hug
        "head_mask" -> R.drawable.rimuru_head_mask
        "surprise" -> R.drawable.rimuru_surprise
        "chibi_mask" -> R.drawable.rimuru_chibi_mask
        "chibi_witch" -> R.drawable.rimuru_chibi_witch
        "miko" -> R.drawable.rimuru_miko
        "duo" -> R.drawable.rimuru_duo
        "sit_slime" -> R.drawable.rimuru_sit_slime
        "stand_blue" -> R.drawable.rimuru_stand_blue
        "stand_black" -> R.drawable.rimuru_stand_black
        "water" -> R.drawable.rimuru_water
        "sword" -> R.drawable.rimuru_sword
        "maou" -> R.drawable.rimuru_maou
        "maou_dark" -> R.drawable.rimuru_maou_dark
        "rimu_crouch" -> R.drawable.rimuru_rimu_crouch
        "rimu_magic" -> R.drawable.rimuru_rimu_magic
        "rimu_coat" -> R.drawable.rimuru_rimu_coat
        "rimu_maid" -> R.drawable.rimuru_rimu_maid
        "rimu_flower" -> R.drawable.rimuru_rimu_flower
        "rimu_pillow" -> R.drawable.rimuru_rimu_pillow
        "rimu_fox" -> R.drawable.rimuru_rimu_fox
        "rimu_scarf" -> R.drawable.rimuru_rimu_scarf
        "rimu_hoodie" -> R.drawable.rimuru_rimu_hoodie
        "rimu_uniform" -> R.drawable.rimuru_rimu_uniform
        "rimu_bowhat" -> R.drawable.rimuru_rimu_bowhat
        "rimu_bighug" -> R.drawable.rimuru_rimu_bighug
        "rimu_curry" -> R.drawable.rimuru_rimu_curry
        "ranga" -> R.drawable.rimuru_ranga
        "miku_star" -> R.drawable.rimuru_miku_star
        "miku_sleep" -> R.drawable.rimuru_miku_sleep
        "miku_classic" -> R.drawable.rimuru_miku_classic
        "miku_winter" -> R.drawable.rimuru_miku_winter
        "miku_fairy" -> R.drawable.rimuru_miku_fairy
        "miku_spring" -> R.drawable.rimuru_miku_spring
        "miku_witch" -> R.drawable.rimuru_miku_witch
        "miku_kimono" -> R.drawable.rimuru_miku_kimono
        "miku_angel" -> R.drawable.rimuru_miku_angel
        "miku_cat" -> R.drawable.rimuru_miku_cat
        "miku_wave" -> R.drawable.rimuru_miku_wave
        "furina_smile" -> R.drawable.rimuru_furina_smile
        "furina_pot" -> R.drawable.rimuru_furina_pot
        "furina_big_hat" -> R.drawable.rimuru_furina_big_hat
        "furina_cake" -> R.drawable.rimuru_furina_cake
        "furina_bubble" -> R.drawable.rimuru_furina_bubble
        "furina_magic" -> R.drawable.rimuru_furina_magic
        "furina_pillow" -> R.drawable.rimuru_furina_pillow
        "furina_parasol" -> R.drawable.rimuru_furina_parasol
        "furina_hug_hat" -> R.drawable.rimuru_furina_hug_hat
        "furina_staff" -> R.drawable.rimuru_furina_staff
        "furina_drops" -> R.drawable.rimuru_furina_drops
        "sunna_megaphone" -> R.drawable.rimuru_sunna_megaphone
        "sunna_cat" -> R.drawable.rimuru_sunna_cat
        "sunna_casual" -> R.drawable.rimuru_sunna_casual
        "sunna_chibi" -> R.drawable.rimuru_sunna_chibi
        "sunna_chibi_cat" -> R.drawable.rimuru_sunna_chibi_cat
        "sunna_cry" -> R.drawable.rimuru_sunna_cry
        "rem_maid" -> R.drawable.rimuru_rem_maid
        "rem_hello" -> R.drawable.rimuru_rem_hello
        "rem_turn" -> R.drawable.rimuru_rem_turn
        "rem_magic" -> R.drawable.rimuru_rem_magic
        "rem_cape" -> R.drawable.rimuru_rem_cape
        "rem_flower" -> R.drawable.rimuru_rem_flower
        "rem_ribbon" -> R.drawable.rimuru_rem_ribbon
        "rem_sisters" -> R.drawable.rimuru_rem_sisters
        "rem_pillow" -> R.drawable.rimuru_rem_pillow
        "slime_cuddle" -> R.drawable.rimuru_slime_cuddle
        "slime_fan" -> R.drawable.rimuru_slime_fan
        "slime_winter" -> R.drawable.rimuru_slime_winter
    else -> null
}

/** 二次元主题内置背景 key → drawable-nodpi 资源（JPG）。 */
fun animeBackgroundRes(key: String): Int? = when (key) {
        "tatami" -> R.drawable.rimuru_bg_tatami
        "icecream" -> R.drawable.rimuru_bg_icecream
        "sunset" -> R.drawable.rimuru_bg_sunset
        "sea" -> R.drawable.rimuru_bg_sea
        "rimuru_sky_horizon" -> R.drawable.rimuru_bg_rimuru_sky_horizon
        "rimuru_duo_gold" -> R.drawable.rimuru_bg_rimuru_duo_gold
        "rimuru_cape_sky" -> R.drawable.rimuru_bg_rimuru_cape_sky
        "rimuru_uniform_salute" -> R.drawable.rimuru_bg_rimuru_uniform_salute
        "rimuru_cozy_nook" -> R.drawable.rimuru_bg_rimuru_cozy_nook
        "rimuru_smile_close" -> R.drawable.rimuru_bg_rimuru_smile_close
        "rimuru_seaside_sailor" -> R.drawable.rimuru_bg_rimuru_seaside_sailor
        "rimuru_pink_circle" -> R.drawable.rimuru_bg_rimuru_pink_circle
        "rimuru_aqua_wave" -> R.drawable.rimuru_bg_rimuru_aqua_wave
        "rimuru_summer_hat" -> R.drawable.rimuru_bg_rimuru_summer_hat
        "rimuru_desert_cape" -> R.drawable.rimuru_bg_rimuru_desert_cape
        "rimuru_sakura_dango" -> R.drawable.rimuru_bg_rimuru_sakura_dango
        "rimuru_beach_sun" -> R.drawable.rimuru_bg_rimuru_beach_sun
        "rimuru_bubble_blue" -> R.drawable.rimuru_bg_rimuru_bubble_blue
        "rimuru_classroom_back" -> R.drawable.rimuru_bg_rimuru_classroom_back
        "rimuru_miku_deepsea" -> R.drawable.rimuru_bg_rimuru_miku_deepsea
        "rimuru_miku_lolita" -> R.drawable.rimuru_bg_rimuru_miku_lolita
        "rimuru_miku_neko" -> R.drawable.rimuru_bg_rimuru_miku_neko
        "rimuru_miku_splash" -> R.drawable.rimuru_bg_rimuru_miku_splash
        "rimuru_miku_sakura" -> R.drawable.rimuru_bg_rimuru_miku_sakura
        "rimuru_miku_classic" -> R.drawable.rimuru_bg_rimuru_miku_classic
        "rimuru_fur_bubble" -> R.drawable.rimuru_bg_rimuru_fur_bubble
        "rimuru_fur_xmas" -> R.drawable.rimuru_bg_rimuru_fur_xmas
        "rimuru_fur_abyss" -> R.drawable.rimuru_bg_rimuru_fur_abyss
        "rimuru_fur_watercolor" -> R.drawable.rimuru_bg_rimuru_fur_watercolor
        "rimuru_fur_picnic" -> R.drawable.rimuru_bg_rimuru_fur_picnic
        "rimuru_fur_snowcoat" -> R.drawable.rimuru_bg_rimuru_fur_snowcoat
        "rimuru_rem_coffee" -> R.drawable.rimuru_bg_rimuru_rem_coffee
        "rimuru_rem_bride" -> R.drawable.rimuru_bg_rimuru_rem_bride
        "rimuru_rem_pillow" -> R.drawable.rimuru_bg_rimuru_rem_pillow
        "rimuru_rem_butterfly" -> R.drawable.rimuru_bg_rimuru_rem_butterfly
        "rimuru_rem_snow" -> R.drawable.rimuru_bg_rimuru_rem_snow
        "rimuru_rem_gift" -> R.drawable.rimuru_bg_rimuru_rem_gift
        "rimuru_rem_maid" -> R.drawable.rimuru_bg_rimuru_rem_maid
        "sunna_sky_megaphone" -> R.drawable.rimuru_bg_sunna_sky_megaphone
        "sunna_cat_tea" -> R.drawable.rimuru_bg_sunna_cat_tea
        "sunna_pink_mic" -> R.drawable.rimuru_bg_sunna_pink_mic
        "sunna_idol_night" -> R.drawable.rimuru_bg_sunna_idol_night
        "sunna_slate_break" -> R.drawable.rimuru_bg_sunna_slate_break
        "sunna_ocean_breeze" -> R.drawable.rimuru_bg_sunna_ocean_breeze
    else -> null
}

/** 二次元主题内置壁纸预模糊底 key → drawable-nodpi 资源（避免 getIdentifier 在 release 资源压缩下丢失）。 */
fun animeBackgroundBlurRes(key: String): Int? = when (key) {
    "tatami" -> R.drawable.rimuru_bg_tatami_blur
    "icecream" -> R.drawable.rimuru_bg_icecream_blur
    "sunset" -> R.drawable.rimuru_bg_sunset_blur
    "sea" -> R.drawable.rimuru_bg_sea_blur
    "rimuru_sky_horizon" -> R.drawable.rimuru_bg_rimuru_sky_horizon_blur
    "rimuru_duo_gold" -> R.drawable.rimuru_bg_rimuru_duo_gold_blur
    "rimuru_cape_sky" -> R.drawable.rimuru_bg_rimuru_cape_sky_blur
    "rimuru_uniform_salute" -> R.drawable.rimuru_bg_rimuru_uniform_salute_blur
    "rimuru_cozy_nook" -> R.drawable.rimuru_bg_rimuru_cozy_nook_blur
    "rimuru_smile_close" -> R.drawable.rimuru_bg_rimuru_smile_close_blur
    "rimuru_seaside_sailor" -> R.drawable.rimuru_bg_rimuru_seaside_sailor_blur
    "rimuru_pink_circle" -> R.drawable.rimuru_bg_rimuru_pink_circle_blur
    "rimuru_aqua_wave" -> R.drawable.rimuru_bg_rimuru_aqua_wave_blur
    "rimuru_summer_hat" -> R.drawable.rimuru_bg_rimuru_summer_hat_blur
    "rimuru_desert_cape" -> R.drawable.rimuru_bg_rimuru_desert_cape_blur
    "rimuru_sakura_dango" -> R.drawable.rimuru_bg_rimuru_sakura_dango_blur
    "rimuru_beach_sun" -> R.drawable.rimuru_bg_rimuru_beach_sun_blur
    "rimuru_bubble_blue" -> R.drawable.rimuru_bg_rimuru_bubble_blue_blur
    "rimuru_classroom_back" -> R.drawable.rimuru_bg_rimuru_classroom_back_blur
    "rimuru_miku_deepsea" -> R.drawable.rimuru_bg_rimuru_miku_deepsea_blur
    "rimuru_miku_lolita" -> R.drawable.rimuru_bg_rimuru_miku_lolita_blur
    "rimuru_miku_neko" -> R.drawable.rimuru_bg_rimuru_miku_neko_blur
    "rimuru_miku_splash" -> R.drawable.rimuru_bg_rimuru_miku_splash_blur
    "rimuru_miku_sakura" -> R.drawable.rimuru_bg_rimuru_miku_sakura_blur
    "rimuru_miku_classic" -> R.drawable.rimuru_bg_rimuru_miku_classic_blur
    "rimuru_fur_bubble" -> R.drawable.rimuru_bg_rimuru_fur_bubble_blur
    "rimuru_fur_xmas" -> R.drawable.rimuru_bg_rimuru_fur_xmas_blur
    "rimuru_fur_abyss" -> R.drawable.rimuru_bg_rimuru_fur_abyss_blur
    "rimuru_fur_watercolor" -> R.drawable.rimuru_bg_rimuru_fur_watercolor_blur
    "rimuru_fur_picnic" -> R.drawable.rimuru_bg_rimuru_fur_picnic_blur
    "rimuru_fur_snowcoat" -> R.drawable.rimuru_bg_rimuru_fur_snowcoat_blur
    "rimuru_rem_coffee" -> R.drawable.rimuru_bg_rimuru_rem_coffee_blur
    "rimuru_rem_bride" -> R.drawable.rimuru_bg_rimuru_rem_bride_blur
    "rimuru_rem_pillow" -> R.drawable.rimuru_bg_rimuru_rem_pillow_blur
    "rimuru_rem_butterfly" -> R.drawable.rimuru_bg_rimuru_rem_butterfly_blur
    "rimuru_rem_snow" -> R.drawable.rimuru_bg_rimuru_rem_snow_blur
    "rimuru_rem_gift" -> R.drawable.rimuru_bg_rimuru_rem_gift_blur
    "rimuru_rem_maid" -> R.drawable.rimuru_bg_rimuru_rem_maid_blur
    "sunna_sky_megaphone" -> R.drawable.rimuru_bg_sunna_sky_megaphone_blur
    "sunna_cat_tea" -> R.drawable.rimuru_bg_sunna_cat_tea_blur
    "sunna_pink_mic" -> R.drawable.rimuru_bg_sunna_pink_mic_blur
    "sunna_idol_night" -> R.drawable.rimuru_bg_sunna_idol_night_blur
    "sunna_slate_break" -> R.drawable.rimuru_bg_sunna_slate_break_blur
    "sunna_ocean_breeze" -> R.drawable.rimuru_bg_sunna_ocean_breeze_blur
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
    contentScale: ContentScale? = null,
    alignment: Alignment = Alignment.Center,
) {
    val clipped = if (circular) modifier.clip(CircleShape) else modifier
    if (key == "custom") {
        val context = LocalContext.current
        val file = File(context.filesDir, ANIME_CUSTOM_BTN_FILE)
        val bitmap = remember(file.exists(), file.lastModified()) { decodeSampledFile(file.absolutePath, 512, 512) }
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                contentScale = contentScale ?: (if (circular) ContentScale.Crop else ContentScale.Fit),
                alignment = alignment,
                modifier = clipped,
            )
            return
        }
    }
    // v2.31.0：主题包贴纸（本地 WebP / PNG 文件）
    if (key.startsWith("tp_")) {
        val packFile = com.qingmiao.jxau.data.ThemePackRegistry.stickerFile(key)
        if (packFile != null) {
            val packBitmap = remember(key, packFile.lastModified(), packFile.length()) {
                decodeSampledFile(packFile.absolutePath, 768, 768)
            }
            if (packBitmap != null) {
                Image(
                    bitmap = packBitmap,
                    contentDescription = contentDescription,
                    contentScale = contentScale ?: ContentScale.Fit,
                    alignment = alignment,
                    modifier = clipped,
                )
                return
            }
        }
    }
    val res = animeStickerRes(key) ?: animeStickerRes("dango") ?: return
    Image(
        painter = painterResource(res),
        contentDescription = contentDescription,
        contentScale = contentScale ?: ContentScale.Fit,
        alignment = alignment,
        modifier = clipped,
    )
}
