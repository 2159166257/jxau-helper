package com.qingmiao.jxau.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.MultiFormatWriter
import java.util.EnumMap

/** 纯本机条码/二维码渲染：用 ZXing 把字符串编码成黑白像素矩阵，不上传任何数据。 */
object BarcodeBitmapFactory {
    fun encode(content: String, format: BarcodeFormat, width: Int, height: Int): Bitmap? {
        val text = content.trim()
        if (text.isEmpty() || width <= 0 || height <= 0) return null
        val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java)
        hints[EncodeHintType.MARGIN] = 1
        if (format == BarcodeFormat.QR_CODE) {
            hints[EncodeHintType.ERROR_CORRECTION] = ErrorCorrectionLevel.M
            hints[EncodeHintType.CHARACTER_SET] = "UTF-8"
        }
        val clean = if (format == BarcodeFormat.CODE_128 && !text.matches(Regex("[\\x20-\\x7E]+"))) return null else text
        return runCatching {
            val matrix = MultiFormatWriter().encode(clean, format, width, height, hints)
            val w = matrix.width
            val h = matrix.height
            val pixels = IntArray(w * h)
            val black = android.graphics.Color.BLACK
            val white = android.graphics.Color.WHITE
            for (y in 0 until h) {
                for (x in 0 until w) {
                    pixels[y * w + x] = if (matrix.get(x, y)) black else white
                }
            }
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, w, 0, 0, w, h) }
        }.getOrNull()
    }
}

@Composable
fun BarcodeImage(
    content: String,
    format: BarcodeFormat = BarcodeFormat.CODE_128,
    height: Dp = 84.dp,
    modifier: Modifier = Modifier,
) {
    val bmp = remember(content, format) {
        BarcodeBitmapFactory.encode(content, format, if (format == BarcodeFormat.QR_CODE) 600 else 900, if (format == BarcodeFormat.QR_CODE) 600 else 220)
    }
    if (bmp != null) {
        Box(modifier.background(Color.White).padding(8.dp), contentAlignment = Alignment.Center) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = content,
                modifier = if (format == BarcodeFormat.QR_CODE) Modifier.size(height).align(Alignment.Center) else Modifier.fillMaxWidth().height(height),
            )
        }
    }
}
