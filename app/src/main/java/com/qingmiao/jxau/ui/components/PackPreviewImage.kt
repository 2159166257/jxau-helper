package com.qingmiao.jxau.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * v2.32.0：主题包封面预览图加载器（无新增第三方依赖）。
 * - 三级缓存：内存 LruCache（按字节 24MB）→ cacheDir/theme_previews 磁盘缓存 → 网络下载；
 * - 支持主图加载失败自动尝试备用地址（如 jsDelivr 缩略图失败后回退 Release 高清原图）；
 * - 体积上限 6MB、边长采样压缩到 1440px 以内，仅允许 HTTPS（测试允许本机回环 HTTP）。
 */
object PackPreviewLoader {

    const val MAX_IMAGE_BYTES: Long = 6L * 1024L * 1024L
    const val MAX_BITMAP_SIDE: Int = 1440
    private const val MEM_CACHE_BYTES: Int = 24 * 1024 * 1024
    const val CACHE_DIR_NAME: String = "theme_previews"

    private val memoryCache = object : LruCache<String, Bitmap>(MEM_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount.coerceAtLeast(1)).coerceAtMost(MEM_CACHE_BYTES)
    }

    @Volatile
    private var testClient: OkHttpClient? = null

    internal fun overrideClientForTest(client: OkHttpClient?) {
        testClient = client
    }

    internal fun clearMemoryForTest() {
        memoryCache.evictAll()
    }

    private val client: OkHttpClient
        get() = testClient ?: OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

    /** 仅允许 https://（host 非空且不含 @ 或空格），或测试用 http://localhost / http://127.0.0.1。 */
    fun isAllowedImageUrl(raw: String): Boolean {
        val u = raw.trim()
        val lower = u.lowercase()
        return when {
            lower.startsWith("https://") -> {
                val authority = lower.removePrefix("https://").substringBefore('/').substringBefore('?').substringBefore('#')
                authority.isNotBlank() && !authority.contains('@') && !authority.contains(' ') && authority != ":"
            }
            lower.startsWith("http://") -> {
                val authority = lower.removePrefix("http://").substringBefore('/').substringBefore('?').substringBefore('#')
                if (authority.contains('@')) return false
                val host = authority.substringBefore(':').trim('[', ']')
                host == "localhost" || host == "127.0.0.1"
            }
            else -> false
        }
    }

    /** 磁盘缓存文件名（稳定 sha1，无特殊字符）。 */
    fun diskCacheName(url: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(url.trim().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) } + ".img"
    }

    fun peekMemory(primaryUrl: String, fallbackUrl: String = ""): Bitmap? {
        for (u in listOf(primaryUrl, fallbackUrl)) {
            if (u.isNotBlank()) {
                memoryCache.get(u.trim())?.let { return it }
            }
        }
        return null
    }

    fun decodeSampled(file: File): Bitmap? {
        if (!file.isFile || file.length() <= 0L || file.length() > MAX_IMAGE_BYTES) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > MAX_BITMAP_SIDE || bounds.outHeight / sample > MAX_BITMAP_SIDE) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    suspend fun load(context: Context, primaryUrl: String, fallbackUrl: String = ""): Bitmap? = withContext(Dispatchers.IO) {
        val candidates = listOf(primaryUrl, fallbackUrl).map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (candidates.isEmpty()) return@withContext null
        val dir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
        val http = client

        for (url in candidates) {
            memoryCache.get(url)?.let { return@withContext it }
            if (!isAllowedImageUrl(url)) continue

            val cacheFile = File(dir, diskCacheName(url))
            if (cacheFile.isFile && cacheFile.length() > 0L) {
                val cached = decodeSampled(cacheFile)
                if (cached != null) {
                    memoryCache.put(url, cached)
                    return@withContext cached
                }
                runCatching { cacheFile.delete() }
            }

            val tmp = File(dir, cacheFile.name + "." + System.nanoTime() + ".tmp")
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "JxauHelper-ThemePack/2.32")
                    .header("Accept", "image/*,*/*;q=0.8")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body ?: return@use
                    if (body.contentLength() > MAX_IMAGE_BYTES) return@use
                    body.byteStream().use { input ->
                        tmp.outputStream().use { output ->
                            val buf = ByteArray(16 * 1024)
                            var total = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                total += n
                                if (total > MAX_IMAGE_BYTES) throw IOException("预览图体积超过上限")
                                output.write(buf, 0, n)
                            }
                            output.flush()
                            if (total <= 0L) return@use
                        }
                    }
                }
                if (tmp.isFile && tmp.length() in 1..MAX_IMAGE_BYTES) {
                    val decoded = decodeSampled(tmp)
                    if (decoded != null) {
                        runCatching {
                            if (cacheFile.exists()) cacheFile.delete()
                            tmp.renameTo(cacheFile)
                        }
                        memoryCache.put(url, decoded)
                        return@withContext decoded
                    }
                }
            } catch (_: Throwable) {
                // 尝试下一个备用源
            } finally {
                runCatching { if (tmp.exists()) tmp.delete() }
            }
        }
        null
    }
}

/** 读取在线预览图（带内存+磁盘缓存与备用地址），或读取本地已安装预览图文件。 */
@Composable
fun rememberPackPreviewImage(
    primaryUrl: String,
    fallbackUrl: String = "",
    localFilePath: String = "",
): ImageBitmap? {
    val context = LocalContext.current
    val initial = rememberInitialPackBitmap(primaryUrl, fallbackUrl, localFilePath)
    val bmp by produceState<ImageBitmap?>(initialValue = initial, primaryUrl, fallbackUrl, localFilePath) {
        if (localFilePath.isNotBlank()) {
            value = withContext(Dispatchers.IO) {
                PackPreviewLoader.decodeSampled(File(localFilePath))?.asImageBitmap()
            }
            return@produceState
        }
        if (primaryUrl.isBlank() && fallbackUrl.isBlank()) {
            value = null
            return@produceState
        }
        value = PackPreviewLoader.load(context, primaryUrl, fallbackUrl)?.asImageBitmap()
    }
    return bmp
}

@Composable
private fun rememberInitialPackBitmap(primaryUrl: String, fallbackUrl: String, localFilePath: String): ImageBitmap? {
    return androidx.compose.runtime.remember(primaryUrl, fallbackUrl, localFilePath) {
        if (localFilePath.isNotBlank()) {
            PackPreviewLoader.decodeSampled(File(localFilePath))?.asImageBitmap()
        } else {
            PackPreviewLoader.peekMemory(primaryUrl, fallbackUrl)?.asImageBitmap()
        }
    }
}
