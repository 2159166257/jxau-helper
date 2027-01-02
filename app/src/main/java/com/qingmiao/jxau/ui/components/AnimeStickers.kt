package com.qingmiao.jxau.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.qingmiao.jxau.data.ANIME_CUSTOM_BTN_FILE
import com.qingmiao.jxau.data.ThemePackRegistry
import com.qingmiao.jxau.data.resolveStickerKey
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

/**
 * 解析贴纸 key 对应的本地图片文件（仅主题包与相册自定义；v2.34.0 起 APK 内不含角色贴纸资源）。
 */
fun resolveStickerImageFile(key: String, customFile: File): File? {
    if (key == "custom") return customFile.takeIf { it.isFile && it.length() > 0L }
    if (key.isBlank()) return null
    val resolved = resolveStickerKey(key)
    ThemePackRegistry.stickerFile(resolved)?.let { if (it.isFile) return it }
    return null
}

@Composable
fun hasStickerAsset(key: String): Boolean {
    val context = LocalContext.current
    val customFile = remember(context.filesDir.absolutePath) { File(context.filesDir, ANIME_CUSTOM_BTN_FILE) }
    val file = remember(key, customFile.exists(), ThemePackRegistry.revision) {
        resolveStickerImageFile(key, customFile)
    }
    return file != null
}

/**
 * 渲染一枚主题贴纸（全部来自已下载主题包或相册自选）。
 * [key] 为空或对应主题包未安装时不绘制任何角色图片（可选 [placeholderOnMissing] 画柔和圆点占位）。
 */
@Composable
fun RimuruSticker(
    key: String,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
    contentDescription: String? = null,
    contentScale: ContentScale? = null,
    alignment: Alignment = Alignment.Center,
    placeholderOnMissing: Boolean = false,
) {
    val clipped = if (circular) modifier.clip(CircleShape) else modifier
    val context = LocalContext.current
    val customFile = File(context.filesDir, ANIME_CUSTOM_BTN_FILE)
    val file = remember(key, customFile.exists(), customFile.lastModified()) {
        resolveStickerImageFile(key, customFile)
    }
    val stamp = if (file != null) "${file.lastModified()}_${file.length()}" else "none"
    val bitmap = remember(key, stamp) {
        file?.let { decodeSampledFile(it.absolutePath, 768, 768) }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = contentScale ?: ContentScale.Fit,
            alignment = alignment,
            modifier = clipped,
        )
        return
    }
    if (placeholderOnMissing || key.isBlank()) {
        val accent = MaterialTheme.colorScheme.primary
        Box(
            modifier = clipped.background(
                Brush.radialGradient(listOf(accent.copy(alpha = 0.35f), accent.copy(alpha = 0.06f))),
                shape = CircleShape,
            ),
        )
    }
}
