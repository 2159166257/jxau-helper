package com.qingmiao.jxau.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
        val expected = manifest.sha256.trim().lowercase()
        require(expected.matches(Regex("[0-9a-f]{64}"))) { "更新清单缺少有效的 SHA-256 摘要，已拒绝下载" }
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        // 只保留当前待安装包，避免旧版本 APK 残留在缓存目录。
        dir.listFiles()?.filter { it.isFile && it.name.endsWith(".apk", true) }?.forEach { it.delete() }
        val safeVersion = manifest.versionName.trim().replace(Regex("[^0-9A-Za-z._-]"), "_").take(40).ifBlank { "unknown" }
        val out = File(dir, "jiangnong-helper-$safeVersion.apk")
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
            if (!hash.equals(expected, true)) {
                out.delete()
                throw IllegalArgumentException("安装包 SHA-256 校验失败，已删除下载文件")
            }
            verifyApk(context, out)
            onProgress(100)
            return out
        }
    }

    /**
     * 下载完成后、安装前都调用：校验 APK 可解析、包名一致、签名证书与当前已安装应用一致。
     * 校验失败会删除文件并抛出异常，绝不把未经验证的 APK 交给系统安装器。
     */
    fun verifyApk(context: Context, file: File) {
        if (!file.exists() || file.length() <= 0L) {
            file.delete()
            throw IllegalArgumentException("安装包不存在或为空，已删除下载文件")
        }
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archive: PackageInfo? = runCatching { pm.getPackageArchiveInfo(file.absolutePath, flags) }.getOrNull()
        if (archive == null) {
            file.delete()
            throw IllegalArgumentException("安装包无法解析，已删除下载文件")
        }
        if (archive.packageName != context.packageName) {
            file.delete()
            throw IllegalArgumentException("安装包包名与当前应用不一致，已删除下载文件")
        }
        val expected = signerDigests(pm.getPackageInfo(context.packageName, flags))
        val actual = signerDigests(archive)
        if (expected.isEmpty() || actual.isEmpty() || expected.intersect(actual).isEmpty()) {
            file.delete()
            throw IllegalArgumentException("安装包签名证书与当前应用不一致，已删除下载文件")
        }
    }

    @Suppress("DEPRECATION")
    private fun signerDigests(info: PackageInfo): Set<String> {
        val out = mutableSetOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo ?: return out
            val signatures = if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory
            signatures?.forEach { out += sha256Hex(it.toByteArray()) }
        } else {
            info.signatures?.forEach { out += sha256Hex(it.toByteArray()) }
        }
        return out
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
