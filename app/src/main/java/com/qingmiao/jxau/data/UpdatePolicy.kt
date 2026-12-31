package com.qingmiao.jxau.data

import org.json.JSONObject

/** 自动检查更新最短间隔：6 小时（手动点「检查更新」不受此间隔限制）。 */
const val AUTO_UPDATE_MIN_INTERVAL_MS = 6L * 60 * 60 * 1000L

/** GitHub Releases REST API（每 IP 每小时 60 次共享限流，校园网 NAT 出口容易 403），仅作备用源。 */
const val GITHUB_API_LATEST_RELEASE_URL = "https://api.github.com/repos/2159166257/jxau-helper/releases/latest"

/** CI 随 Release 上传的静态清单地址：走普通下载 CDN 而非 REST API，无 60 次/小时限流，支持 ETag/304。 */
const val STATIC_UPDATE_MANIFEST_URL = "https://github.com/2159166257/jxau-helper/releases/latest/download/update.json"

/** 旧的默认 GitHub API 地址（已保存旧配置的用户自动迁移为双源候选）。 */
const val LEGACY_DEFAULT_MANIFEST_URL = "https://api.github.com/repos/2159166257/jxau-helper/releases/latest"

/**
 * 候选更新源顺序：默认情况下优先静态 update.json（不限流、带 CDN 缓存与 ETag），失败再回退 GitHub API。
 * 用户自定义地址时先试自定义地址，失败后仍回退到官方静态源与 API，避免改错一个 URL 就永远无法更新。
 */
fun candidateManifestUrls(customUrl: String): List<String> {
    val c = customUrl.trim()
    return when {
        c.isBlank() || c == STATIC_UPDATE_MANIFEST_URL || c == DEFAULT_UPDATE_MANIFEST_URL ||
            c == LEGACY_DEFAULT_MANIFEST_URL || c == GITHUB_API_LATEST_RELEASE_URL ->
            listOf(STATIC_UPDATE_MANIFEST_URL, GITHUB_API_LATEST_RELEASE_URL)
        else -> listOf(c, STATIC_UPDATE_MANIFEST_URL, GITHUB_API_LATEST_RELEASE_URL)
    }
}

fun shouldAutoCheckUpdate(
    lastAutoCheckAt: Long,
    now: Long,
    intervalMs: Long = AUTO_UPDATE_MIN_INTERVAL_MS,
    enabled: Boolean = true,
    checking: Boolean = false,
    downloading: Boolean = false,
): Boolean {
    if (!enabled || checking || downloading) return false
    if (lastAutoCheckAt <= 0L || now < lastAutoCheckAt) return true
    return now - lastAutoCheckAt >= intervalMs
}

/** 跳过版本：GitHub API 解析出的 manifest.versionCode 为 null，必须按版本名跳过，双键兼容。 */
fun isUpdateVersionSkipped(manifest: UpdateManifest, skippedVersionCode: Int, skippedVersionName: String): Boolean {
    val name = manifest.versionName.trim().removePrefix("v")
    if (skippedVersionName.isNotBlank() && name == skippedVersionName.trim().removePrefix("v")) return true
    val code = manifest.versionCode
    return code != null && code > 0 && skippedVersionCode > 0 && code == skippedVersionCode
}

/**
 * 更新检查结果归并到现有 UI 状态：绝不重建 UpdateUiState，保留正在进行的下载进度与已下载好的 APK；
 * 只有当检查到不同版本的新包时才清掉旧版本对应的已下载文件引用。
 */
fun reduceUpdateOnCheckSuccess(
    current: UpdateUiState,
    manifest: UpdateManifest,
    newer: Boolean,
    manual: Boolean,
    message: String?,
): UpdateUiState {
    val sameVersion = current.manifest?.versionName == manifest.versionName
    val nextDialog = when {
        !newer -> false
        manual -> true
        !sameVersion -> true
        else -> current.dialogVisible
    }
    val keepDownloaded = current.downloadedApk != null && sameVersion
    return current.copy(
        manifest = manifest,
        newer = newer,
        checking = false,
        message = message,
        downloading = current.downloading && sameVersion,
        progress = if (sameVersion) current.progress else 0,
        downloadedApk = if (keepDownloaded) current.downloadedApk else null,
        dialogVisible = nextDialog,
    )
}

/** 更新错误友好中文提示：绝不把裸英文 socket / SSL 异常甩给用户。 */
fun friendlyUpdateError(e: Throwable): String {
    val raw = e.message.orEmpty()
    val codeMatch = Regex("HTTP\\s+(\\d{3})").find(raw)?.groupValues?.get(1)?.toIntOrNull()
    return when {
        codeMatch == 403 || codeMatch == 429 ->
            "更新服务器访问过于频繁（共享校园网出口易触发限流），已尝试备用源仍受限，请稍后再试"
        codeMatch == 404 ->
            "暂未在更新源找到最新发布包，请稍后再试或前往 GitHub Releases 查看"
        codeMatch != null && codeMatch >= 500 ->
            "更新服务器暂时繁忙（HTTP $codeMatch），请稍后重试"
        e is java.net.SocketTimeoutException || raw.contains("timed out", ignoreCase = true) ->
            "连接更新服务器超时，请检查网络（或切换 Wi-Fi / 流量）后重试"
        e is java.net.UnknownHostException ->
            "当前网络无法解析更新服务器地址，请检查网络连接或 DNS 设置"
        e is java.net.ConnectException ->
            "无法连接更新服务器，请确认网络畅通（部分校园网限制外网访问）后重试"
        e is javax.net.ssl.SSLException ->
            "与更新服务器建立安全连接失败，请检查手机日期时间是否正确"
        raw.isNotBlank() && raw.any { it.code in 0x4E00..0x9FFF } ->
            LogSanitizer.mask(raw.take(110))
        else -> "当前网络无法连接更新服务器，请检查网络后重试"
    }
}

/** 解析 `.sha256` 资产文本（支持 `hash  filename` 或单独 64 位十六进制），取指定文件名对应哈希。 */
fun extractSha256FromChecksumText(text: String, expectedFileName: String = ""): String? {
    val hex64 = Regex("[0-9a-fA-F]{64}")
    val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
    if (expectedFileName.isNotBlank()) {
        for (line in lines) {
            val m = hex64.find(line) ?: continue
            if (line.contains(expectedFileName, ignoreCase = true)) return m.value.lowercase()
        }
    }
    return lines.firstNotNullOfOrNull { line -> hex64.find(line)?.value?.lowercase() }
}

/** 从 GitHub Release JSON 中找出 sha256 校验文件附件的 HTTPS 下载地址（当 asset.digest 字段缺失时兜底）。 */
fun findChecksumAssetUrl(githubReleaseJson: String, apkName: String): String? {
    val o = runCatching { JSONObject(githubReleaseJson) }.getOrNull() ?: return null
    val arr = o.optJSONArray("assets") ?: return null
    var fallback: String? = null
    for (i in 0 until arr.length()) {
        val a = arr.optJSONObject(i) ?: continue
        val name = a.optString("name")
        val url = a.optString("browser_download_url")
        if (!url.startsWith("https://")) continue
        if (expectedAssetMatches(name, apkName)) return url
        if (name.endsWith(".sha256", ignoreCase = true) && fallback == null) fallback = url
    }
    return fallback
}

private fun expectedAssetMatches(assetName: String, apkName: String): Boolean =
    assetName.equals("$apkName.sha256", ignoreCase = true) || assetName.equals("sha256sums.txt", ignoreCase = true)
