package com.qingmiao.jxau.data

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * 更新清单拉取与安装包下载的纯 JVM 实现（不依赖 Android 框架类，便于 MockWebServer 契约测试）。
 * [allowLoopbackHttp] 仅供本地单元测试连接 127.0.0.1/localhost 的 MockWebServer，正式路径始终强制 HTTPS。
 */
object UpdateDownloader {
    private val sha256Pattern = Regex("[0-9a-f]{64}")
    private val loopbackHosts = setOf("127.0.0.1", "localhost", "::1")
    private const val MAX_APK_BYTES = 200L * 1024 * 1024
    private const val MAX_REDIRECTS = 3

    fun requireAllowedUrl(raw: String, field: String, allowLoopbackHttp: Boolean): String {
        val target = raw.trim()
        val isHttps = target.startsWith("https://", ignoreCase = true)
        val loopbackOk = allowLoopbackHttp && target.startsWith("http://", ignoreCase = true) &&
            runCatching { java.net.URI(target).host?.lowercase() in loopbackHosts }.getOrDefault(false)
        require(isHttps || loopbackOk) { "${field}必须使用 HTTPS" }
        return target
    }

    fun fetchManifest(
        client: OkHttpClient,
        url: String,
        userAgent: String = "JiangnongHelper",
        allowLoopbackHttp: Boolean = false,
        maxRedirects: Int = MAX_REDIRECTS,
    ): UpdateManifest {
        val target = requireAllowedUrl(url, "更新地址", allowLoopbackHttp)
        val req = Request.Builder().url(target)
            .header("Accept", "application/vnd.github+json, application/json")
            .header("User-Agent", userAgent)
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.isRedirect) {
                require(maxRedirects > 0) { "更新清单重定向次数过多" }
                val location = resp.header("Location")?.trim().orEmpty()
                require(location.isNotBlank()) { "更新清单重定向缺少 Location" }
                val resolved = resp.request.url.resolve(location)?.toString().orEmpty()
                return fetchManifest(client, resolved, userAgent, allowLoopbackHttp, maxRedirects - 1)
            }
            if (!resp.isSuccessful) throw IllegalArgumentException("更新服务器返回 HTTP ${resp.code}")
            val body = resp.body?.string()?.take(256 * 1024).orEmpty()
            return parseUpdateManifest(body)
        }
    }

    fun targetFile(dir: File, manifest: UpdateManifest): File {
        val safeVersion = manifest.versionName.trim().replace(Regex("[^0-9A-Za-z._-]"), "_").take(40).ifBlank { "unknown" }
        return File(dir, "jiangnong-helper-$safeVersion.apk")
    }

    /** 流式下载并校验 SHA-256；哈希不符立即删除文件并抛异常。返回写入的文件（尚未做签名校验）。 */
    fun downloadToFile(
        client: OkHttpClient,
        manifest: UpdateManifest,
        dir: File,
        allowLoopbackHttp: Boolean = false,
        maxRedirects: Int = MAX_REDIRECTS,
        onProgress: (Int) -> Unit,
    ): File {
        val expected = manifest.sha256.trim().lowercase()
        require(expected.matches(sha256Pattern)) { "更新清单缺少有效的 SHA-256 摘要，已拒绝下载" }
        val url = requireAllowedUrl(manifest.url, "更新下载地址", allowLoopbackHttp)
        if (manifest.size > MAX_APK_BYTES) throw IllegalArgumentException("安装包大小超过 200 MB 上限，已拒绝下载")
        dir.mkdirs()
        // 只保留当前待安装包，避免旧版本 APK 残留在缓存目录。
        dir.listFiles()?.filter { it.isFile && it.name.endsWith(".apk", true) }?.forEach { it.delete() }
        val out = targetFile(dir, manifest)
        val downloadClient = client.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
        var curUrl = url
        var hops = 0
        while (true) {
            val req = Request.Builder().url(curUrl).header("User-Agent", "JiangnongHelper").build()
            val resp = downloadClient.newCall(req).execute()
            if (resp.isRedirect) {
                val code = resp.code
                val location = resp.header("Location")?.trim().orEmpty()
                resp.close()
                require(hops < maxRedirects) { "安装包下载重定向次数过多" }
                require(location.isNotBlank()) { "安装包下载重定向缺少 Location" }
                val resolved = resp.request.url.resolve(location)?.toString().orEmpty()
                curUrl = requireAllowedUrl(resolved, "更新下载地址", allowLoopbackHttp)
                hops++
                continue
            }
            resp.use { r ->
                if (!r.isSuccessful) throw IllegalArgumentException("下载失败：HTTP ${r.code}")
                val body = r.body ?: throw IllegalArgumentException("下载响应为空")
                val total = body.contentLength().takeIf { it > 0 } ?: manifest.size
                if (total > MAX_APK_BYTES) throw IllegalArgumentException("安装包大小超过 200 MB 上限，已拒绝下载")
                val digest = MessageDigest.getInstance("SHA-256")
                var done = 0L
                var lastPercent = -1
                try {
                    body.byteStream().use { input ->
                        FileOutputStream(out).use { fos ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                done += n
                                if (done > MAX_APK_BYTES) {
                                    out.delete()
                                    throw IllegalArgumentException("安装包大小超过 200 MB 上限，已拒绝下载")
                                }
                                fos.write(buf, 0, n)
                                digest.update(buf, 0, n)
                                val p = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
                                if (p != lastPercent) { lastPercent = p; onProgress(p) }
                            }
                        }
                    }
                } catch (t: Throwable) {
                    out.delete()
                    throw t
                }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                if (manifest.size > 0L && done != manifest.size) {
                    out.delete()
                    throw IllegalArgumentException("安装包大小与更新清单不一致，已删除下载文件")
                }
                if (!hash.equals(expected, true)) {
                    out.delete()
                    throw IllegalArgumentException("安装包 SHA-256 校验失败，已删除下载文件")
                }
                onProgress(100)
                return out
            }
        }
    }
}
