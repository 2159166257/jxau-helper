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
    /** 发现新版本时是否弹出全局更新对话框（v2.28.0 新增，关闭弹窗后下载进度与已下载包仍保留）。 */
    val dialogVisible: Boolean = false,
)

class UpdateManager {
    // 禁用自动重定向：对清单与 APK 的每一跳都强制 HTTPS，防止被降级到明文 HTTP。
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    fun check(url: String): UpdateManifest =
        UpdateDownloader.fetchManifest(client, url, "JiangnongHelper/${com.qingmiao.jxau.BuildConfig.VERSION_NAME}")

    fun download(manifest: UpdateManifest, context: Context, onProgress: (Int) -> Unit): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val out = UpdateDownloader.downloadToFile(client, manifest, dir, onProgress = onProgress)
        verifyApk(context, out)
        onProgress(100)
        return out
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
