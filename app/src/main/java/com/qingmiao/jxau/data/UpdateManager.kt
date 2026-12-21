package com.qingmiao.jxau.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class UpdateUiState(
    val checking: Boolean = false,
    val manifest: UpdateManifest? = null,
    val newer: Boolean = false,
    val message: String? = null,
    val downloading: Boolean = false,
    val progress: Int = 0,
    val downloadedApk: String? = null,
)

class UpdateManager {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS).build()

    fun check(url: String): UpdateManifest {
        val target = url.trim()
        require(target.startsWith("https://")) { "更新地址必须使用 HTTPS" }
        val req = Request.Builder().url(target).header("Accept", "application/vnd.github+json, application/json").header("User-Agent", "JiangnongHelper/${com.qingmiao.jxau.BuildConfig.VERSION_NAME}").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalArgumentException("更新服务器返回 HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            return parseUpdateManifest(body)
        }
    }

    fun download(manifest: UpdateManifest, context: Context, onProgress: (Int) -> Unit): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, "hamburger-school-${manifest.versionName}.apk")
        val req = Request.Builder().url(manifest.url).header("User-Agent", "JiangnongHelper/${com.qingmiao.jxau.BuildConfig.VERSION_NAME}").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalArgumentException("下载失败：HTTP ${resp.code}")
            val body = resp.body ?: throw IllegalArgumentException("下载响应为空")
            val total = body.contentLength().takeIf { it > 0 } ?: manifest.size
            val digest = MessageDigest.getInstance("SHA-256")
            var done = 0L
            var lastPercent = -1
            body.byteStream().use { input ->
                FileOutputStream(out).use { fos ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        fos.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        done += n
                        val p = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
                        if (p != lastPercent) { lastPercent = p; onProgress(p) }
                    }
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            if (manifest.sha256.isNotBlank() && !hash.equals(manifest.sha256, true)) {
                out.delete()
                throw IllegalArgumentException("安装包 SHA-256 校验失败，已删除下载文件")
            }
            onProgress(100)
            return out
        }
    }

    fun install(context: Context, file: File) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
