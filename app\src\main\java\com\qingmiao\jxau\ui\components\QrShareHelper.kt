package com.qingmiao.jxau.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.DecodeHintType
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.InvertedLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeReader
import java.io.File
import java.io.FileOutputStream

/** 二维码生成、相册解码、图片/文本分享工具（全部本地处理，不上传图片）。 */
object QrShareHelper {

    fun encodeQr(content: String, size: Int = 640): Bitmap? = encodeQrMatrix(content, size)

    /** 用 MultiFormatWriter 直接出 BitMatrix，控制纠错级别与边距，便于识别。 */
    fun encodeQrMatrix(content: String, size: Int = 640): Bitmap? {
        val text = content.trim()
        if (text.isEmpty() || text.length > 4000) return null
        return runCatching {
            val hints = mapOf(
                com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M,
                com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8",
                com.google.zxing.EncodeHintType.MARGIN to 1,
            )
            val matrix: BitMatrix = com.google.zxing.MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
            val w = matrix.width
            val h = matrix.height
            val pixels = IntArray(w * h)
            for (y in 0 until h) {
                val off = y * w
                for (x in 0 until w) {
                    pixels[off + x] = if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
                }
            }
            Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }

    /** 读取 Uri 并按上限采样解码，防止超大相册原图 OOM。 */
    fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int = 1800): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim && sample < 64) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, opts)
            }
        }.getOrNull()
    }

    /** 多策略解码（普通二值化 / 全局直方图 / 反色），适配深色模式截图、微信二维码卡片等。 */
    fun decodeQrFromBitmap(src: Bitmap): String? {
        val w = src.width
        val h = src.height
        if (w < 16 || h < 16) return null
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.CHARACTER_SET to "UTF-8",
        )
        val luma = RGBLuminanceSource(w, h, pixels)
        val binaries = listOf(
            com.google.zxing.BinaryBitmap(HybridBinarizer(luma)),
            com.google.zxing.BinaryBitmap(GlobalHistogramBinarizer(luma)),
            com.google.zxing.BinaryBitmap(HybridBinarizer(InvertedLuminanceSource(luma))),
        )
        for (binary in binaries) {
            val result = runCatching { QRCodeReader().decode(binary, hints) }.getOrNull()
            if (!result?.text.isNullOrBlank()) return result?.text
        }
        return null
    }

    fun decodeQrFromUri(context: Context, uri: Uri): String? {
        val bmp = decodeSampledBitmap(context, uri) ?: return null
        return try {
            decodeQrFromBitmap(bmp)
        } finally {
            bmp.recycle()
        }
    }

    /**
     * 直接从 YUV_420_888 的 Y 平面亮度数据解码二维码（相机扫码用，无需创建 Bitmap）。
     * rowStride 通常带填充，先按行拷贝成紧凑平面再交给 ZXing 多策略识别。
     */
    fun decodeYPlane(yPlane: ByteArray, width: Int, height: Int, rowStride: Int = width): String? {
        if (width < 32 || height < 32 || rowStride < width) return null
        if (yPlane.size < rowStride * height) return null
        val packed = if (rowStride == width) yPlane else ByteArray(width * height).also { dst ->
            for (row in 0 until height) {
                System.arraycopy(yPlane, row * rowStride, dst, row * width, width)
            }
        }
        val source = com.google.zxing.PlanarYUVLuminanceSource(packed, width, height, 0, 0, width, height, false)
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.CHARACTER_SET to "UTF-8",
        )
        val binaries = listOf(
            com.google.zxing.BinaryBitmap(HybridBinarizer(source)),
            com.google.zxing.BinaryBitmap(GlobalHistogramBinarizer(source)),
            com.google.zxing.BinaryBitmap(HybridBinarizer(InvertedLuminanceSource(source))),
        )
        for (binary in binaries) {
            val text = runCatching { QRCodeReader().decode(binary, hints) }.getOrNull()?.text
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    fun copyText(context: Context, label: String, text: String): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
        }.isSuccess
    }

    /** 将二维码 PNG 写入 cacheDir/exports/（file_paths.xml 已授权）并通过 FileProvider 分享。 */
    fun shareQrImage(context: Context, bitmap: Bitmap, title: String): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "schedule_qr_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "分享课表二维码").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }

    fun shareText(context: Context, subject: String, text: String): Boolean {
        return runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(send, subject).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }

    fun shareIcsFile(context: Context, ics: String, fileName: String): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeText(ics, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/calendar"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "导出连休日历 (.ics)").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }
}

@Composable
fun QrCodeImage(
    content: String,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 210.dp,
) {
    val bmp = remember(content) { QrShareHelper.encodeQrMatrix(content, 640) }
    Box(
        modifier = modifier
            .size(sizeDp + 24.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val b = bmp
        if (b != null) {
            Image(
                bitmap = b.asImageBitmap(),
                contentDescription = "二维码",
                modifier = Modifier.size(sizeDp),
            )
        }
    }
}
