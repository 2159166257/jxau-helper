package com.qingmiao.jxau.data

import android.content.Context
import android.net.Uri
import com.qingmiao.jxau.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * 二次元主题包管理器（v2.31.0）：
 * - 在线主题商店：拉取远程 index.json（多源回退 + ETag + 本地缓存离线可看）；
 * - 独立包下载：SHA-256 + 大小校验 + Zip Slip / 体积上限防护，原子替换安装目录；
 * - 本地导入：从用户文件选择器（SAF Uri）读取第三方/自制 zip 包直接安装；
 * - 磁盘持久化于 filesDir/theme_packs/installed/<id>/，重启后 JxauApplication 立即恢复注册表。
 */
class ThemePackStore private constructor(private val context: Context) {

    companion object {
        private const val PREFS = "qingmiao_theme_packs"
        private const val KEY_CUSTOM_CATALOG = "custom_catalog_url"
        private const val KEY_CACHE_JSON = "catalog_cache_json"
        private const val KEY_CACHE_ETAG = "catalog_etag"
        private const val KEY_CACHE_AT = "catalog_cache_at"
        private const val KEY_CACHE_SOURCE = "catalog_cache_source"
        private const val KEY_INSTALLED_META = "installed_meta_json"
        const val MAX_CATALOG_BYTES = 2L * 1024L * 1024L

        @Volatile
        private var instance: ThemePackStore? = null

        fun get(context: Context): ThemePackStore = instance ?: synchronized(this) {
            instance ?: ThemePackStore(context.applicationContext).also { instance = it }
        }

        /** 主题包文件体 sha256（流式读取，不一次性载入大 ByteArray）。 */
        internal fun sha256File(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { ins ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val lock = Any()

    /** 是否允许回环 HTTP（仅单元测试 / 本地 MockWebServer 使用，生产始终 HTTPS）。 */
    @Volatile
    internal var allowLoopbackHttp: Boolean = false

    /** 可替换 OkHttp 客户端（单测可注入自定义超时 / 拦截器）。 */
    @Volatile
    var client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val installedRoot: File get() = File(context.filesDir, "theme_packs/installed")
    val cacheRoot: File get() = File(context.cacheDir, "theme_pack_downloads")

    @Volatile
    var lastCatalogFromCache: Boolean = false
        private set

    fun installedPacks(): List<InstalledThemePack> = ThemePackRegistry.all()
    fun installedPack(id: String): InstalledThemePack? = ThemePackRegistry.pack(id)
    fun isInstalled(id: String): Boolean = ThemePackRegistry.pack(id) != null
    fun installedVersion(id: String): Int? = ThemePackRegistry.pack(id)?.version

    /** 扫描 filesDir 并刷新全局注册表。幂等，可在主线程或 IO 线程调用（耗时小）。 */
    @Synchronized
    fun reloadInstalled(): List<InstalledThemePack> {
        val root = installedRoot
        if (!root.exists()) root.mkdirs()
        val loaded = ArrayList<InstalledThemePack>()
        val dirs = root.listFiles { f -> f.isDirectory && ThemePackIds.isValidId(f.name) }?.sortedBy { it.name }.orEmpty()
        for (d in dirs) {
            runCatching {
                val manifestFile = File(d, "pack.json")
                if (!manifestFile.isFile) return@runCatching
                val raw = manifestFile.readText(Charsets.UTF_8)
                require(raw.length <= THEME_PACK_MAX_MANIFEST_BYTES) { "pack.json 过大" }
                val manifest = ThemePackManifest.parse(raw)
                require(manifest.id == d.name) { "目录名与包 ID 不一致" }
                if (manifest.minAppVersionCode > BuildConfig.VERSION_CODE) return@runCatching
                val pack = InstalledThemePack(manifest, d.absolutePath, d.lastModified(), readSourceTag(d))
                val hasBg = pack.runtimeBackgrounds.all { pack.bgFile(it.key) != null }
                val hasSt = pack.runtimeStickers.all { pack.stickerFile(it.key) != null }
                if (hasBg && hasSt) loaded.add(pack)
            }
        }
        ThemePackRegistry.replaceAll(loaded)
        return loaded
    }

    private fun sourceMetaFile(dir: File) = File(dir, ".source")
    private fun readSourceTag(dir: File): String = runCatching {
        sourceMetaFile(dir).readText(Charsets.UTF_8).trim().takeIf { it == "local" || it == "online" } ?: "online"
    }.getOrDefault("online")

    fun customCatalogUrl(): String = prefs.getString(KEY_CUSTOM_CATALOG, "") ?: ""
    fun setCustomCatalogUrl(url: String) {
        val u = url.trim()
        require(u.isEmpty() || isSafeHttpUrl(u, allowLoopbackHttp)) { "主题源地址必须使用 HTTPS" }
        prefs.edit().putString(KEY_CUSTOM_CATALOG, u).apply()
    }

    fun catalogCandidates(): List<String> {
        val custom = customCatalogUrl()
        return (if (custom.isNotBlank()) listOf(custom) else emptyList()) + DEFAULT_THEME_PACK_CATALOG_MIRRORS
    }

    fun cachedCatalog(): ThemePackCatalog? = runCatching {
        val raw = prefs.getString(KEY_CACHE_JSON, null) ?: return null
        ThemePackCatalog.fromJson(JSONObject(raw), allowLoopbackHttp = allowLoopbackHttp).takeIf { it.packs.isNotEmpty() }
    }.getOrNull()

    fun catalogUpdatedAt(): Long = prefs.getLong(KEY_CACHE_AT, 0L)

    /** 拉取在线目录：自定义源优先，随后官方 CDN / Release 附件 / raw 镜像；全失败且有缓存时返回缓存。 */
    suspend fun fetchCatalog(force: Boolean = false): Result<ThemePackCatalog> = withContext(Dispatchers.IO) {
        reloadInstalled()
        val candidates = catalogCandidates()
        val cached = cachedCatalog()
        val lastEtag = prefs.getString(KEY_CACHE_ETAG, null)
        var lastError: Throwable? = null
        for (url in candidates) {
            try {
                val rb = Request.Builder().url(url).header("Accept", "application/json")
                if (!force && cached != null && url == candidates.firstOrNull() && !lastEtag.isNullOrBlank()) {
                    rb.header("If-None-Match", lastEtag)
                }
                val resp = client.newCall(rb.build()).execute()
                resp.use { r ->
                    when {
                        r.code == 304 && cached != null -> {
                            lastCatalogFromCache = true
                            prefs.edit().putLong(KEY_CACHE_AT, System.currentTimeMillis()).apply()
                            return@withContext Result.success(cached)
                        }
                        !r.isSuccessful -> throw IOException("HTTP ${r.code}")
                        else -> {
                            val body = r.body ?: throw IOException("空响应")
                            val bytes = body.bytes()
                            if (bytes.size > MAX_CATALOG_BYTES) throw IOException("主题源清单过大")
                            val parsed = ThemePackCatalog.fromJson(JSONObject(String(bytes, Charsets.UTF_8)), allowLoopbackHttp = allowLoopbackHttp)
                            if (parsed.packs.isEmpty()) throw IOException("主题源暂无可用主题包")
                            lastCatalogFromCache = false
                            prefs.edit()
                                .putString(KEY_CACHE_JSON, parsed.toJson().toString())
                                .putString(KEY_CACHE_ETAG, r.header("ETag").orEmpty())
                                .putLong(KEY_CACHE_AT, System.currentTimeMillis())
                                .putString(KEY_CACHE_SOURCE, url)
                                .apply()
                            return@withContext Result.success(parsed)
                        }
                    }
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        if (cached != null) {
            lastCatalogFromCache = true
            Result.success(cached)
        } else {
            Result.failure(IllegalStateException("暂时连不上主题包源（网络受限或源未就绪），可直接本地导入主题包文件"))
        }
    }

    /** 在线下载并安装某个清单条目（支持 entry.mirrorUrls 自动回退）。 */
    suspend fun downloadAndInstall(
        entry: ThemePackEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit = { _, _, _ -> },
    ): Result<InstalledThemePack> = withContext(Dispatchers.IO) {
        synchronized(lock) {
            try {
                if (entry.minAppVersionCode > BuildConfig.VERSION_CODE) {
                    return@withContext Result.failure(IllegalArgumentException("该主题包需要更新版本的 App（当前版本暂不支持）"))
                }
                if (!entry.isShaValid()) {
                    return@withContext Result.failure(IllegalArgumentException("清单中的校验值格式不正确"))
                }
                val urls = (listOf(entry.url) + entry.mirrorUrls).filter { isSafeHttpUrl(it, allowLoopbackHttp) }.distinct()
                if (urls.isEmpty()) return@withContext Result.failure(IllegalArgumentException("下载地址无效"))

                cacheRoot.mkdirs()
                val tmpZip = File(cacheRoot, "pkg_${entry.id}_${System.currentTimeMillis()}.zip")
                var downloadedOk = false
                var lastErr: Throwable? = null
                try {
                    for (url in urls) {
                        try {
                            downloadUrlToFile(url, tmpZip, entry.size, onProgress)
                            downloadedOk = true
                            break
                        } catch (t: Throwable) {
                            lastErr = t
                            tmpZip.delete()
                            tmpZip.parentFile?.mkdirs()
                        }
                    }
                    if (!downloadedOk) throw (lastErr ?: IOException("下载失败"))

                    if (entry.sha256.isNotBlank()) {
                        val actual = sha256File(tmpZip)
                        if (!actual.equals(entry.sha256, ignoreCase = true)) {
                            tmpZip.delete()
                            throw IllegalArgumentException("主题包校验未通过（SHA-256 不匹配），已删除下载文件")
                        }
                    }
                    val installed = installFromZipFileLocked(tmpZip, expectedId = entry.id, sourceTag = "online")
                    tmpZip.delete()
                    Result.success(installed)
                } finally {
                    if (tmpZip.exists()) tmpZip.delete()
                }
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }
    }

    private fun downloadUrlToFile(
        url: String,
        outFile: File,
        expectedSize: Long,
        onProgress: (Long, Long, Int) -> Unit,
    ) {
        val req = Request.Builder().url(url).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("下载失败（HTTP ${resp.code}）")
            val body = resp.body ?: throw IOException("下载响应为空")
            val total = when {
                body.contentLength() > 0L -> body.contentLength()
                expectedSize > 0L -> expectedSize
                else -> 0L
            }
            val maxBytes = if (expectedSize > 0L) maxOf(expectedSize * 2L, expectedSize + 8L * 1024L * 1024L).coerceAtMost(THEME_PACK_MAX_BYTES) else THEME_PACK_MAX_BYTES
            var count = 0L
            var lastPercent = -1
            outFile.parentFile?.mkdirs()
            body.byteStream().use { ins ->
                FileOutputStream(outFile).use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = ins.read(buf)
                        if (n < 0) break
                        count += n
                        if (count > maxBytes) throw IOException("主题包文件超出体积上限（120MB）")
                        out.write(buf, 0, n)
                        val pct = if (total > 0L) ((count * 100L) / total).toInt().coerceIn(0, 100) else 0
                        if (pct != lastPercent) {
                            lastPercent = pct
                            onProgress(count, total, pct)
                        }
                    }
                    out.fd.sync()
                }
            }
            if (expectedSize > 0L && outFile.length() != expectedSize) {
                throw IOException("下载不完整（${outFile.length()} / $expectedSize 字节）")
            }
        }
    }

    /** 从 SAF Uri 导入本地主题包 zip。 */
    suspend fun importFromUri(uri: Uri): Result<InstalledThemePack> = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val tmpZip = File(cacheRoot, "import_${System.currentTimeMillis()}.zip")
            try {
                cacheRoot.mkdirs()
                val ins = context.contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure(IllegalArgumentException("无法读取所选文件"))
                ins.use { input ->
                    FileOutputStream(tmpZip).use { out ->
                        val buf = ByteArray(32 * 1024)
                        var count = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            count += n
                            if (count > THEME_PACK_MAX_BYTES) {
                                throw IllegalArgumentException("文件过大（超过 120MB），不是有效的主题包")
                            }
                            out.write(buf, 0, n)
                        }
                    }
                }
                Result.success(installFromZipFileLocked(tmpZip, expectedId = null, sourceTag = "local"))
            } catch (t: Throwable) {
                Result.failure(t)
            } finally {
                if (tmpZip.exists()) tmpZip.delete()
            }
        }
    }

    /** 纯文件入口，供单测或内部调用。 */
    @Synchronized
    fun installFromZipFile(zipFile: File, expectedId: String? = null, sourceTag: String = "local"): Result<InstalledThemePack> =
        runCatching { installFromZipFileLocked(zipFile, expectedId, sourceTag) }

    private fun installFromZipFileLocked(zipFile: File, expectedId: String?, sourceTag: String): InstalledThemePack {
        val manifest = ThemePackZip.readManifestFromZip(zipFile)
        if (expectedId != null) {
            require(manifest.id == expectedId) { "主题包内容与清单不匹配（期望 $expectedId，实际 ${manifest.id}）" }
        }
        require(manifest.minAppVersionCode <= BuildConfig.VERSION_CODE) {
            "该主题包需要更高版本的 App 才能使用，请先升级江农helper"
        }
        val existing = ThemePackRegistry.pack(manifest.id)
        if (existing != null && existing.version > manifest.version) {
            throw IllegalArgumentException("已安装更新版本（v${existing.version}），无需降级到 v${manifest.version}")
        }

        // 先解压到临时目录（完整校验通过后再替换正式目录，失败不破坏已有版本）
        val workDir = File(cacheRoot, "unpack_${manifest.id}_${System.currentTimeMillis()}")
        val newTarget = File(installedRoot, "${manifest.id}.staging_${System.currentTimeMillis()}")
        val finalDir = File(installedRoot, manifest.id)
        try {
            if (workDir.exists()) workDir.deleteRecursively()
            ThemePackZip.extractTo(zipFile, workDir)
            // 写入规范化的 pack.json（字段完整），保证重启读取一致
            File(workDir, "pack.json").writeText(manifest.toJson().toString(2), Charsets.UTF_8)

            val root = installedRoot.apply { mkdirs() }
            if (newTarget.exists()) newTarget.deleteRecursively()
            if (!workDir.renameTo(newTarget)) {
                workDir.copyRecursively(newTarget, overwrite = true)
            }
            File(newTarget, ".source").writeText(if (sourceTag == "local") "local" else "online", Charsets.UTF_8)
            val backupOld = File(root, "${manifest.id}.bak_${System.currentTimeMillis()}")
            var hadOld = false
            if (finalDir.exists()) {
                if (!finalDir.renameTo(backupOld)) finalDir.deleteRecursively()
                hadOld = true
            }
            val moved = newTarget.renameTo(finalDir)
            if (!moved) {
                // 跨设备 rename 失败兜底：复制后再切换
                newTarget.copyRecursively(finalDir, overwrite = true)
                newTarget.deleteRecursively()
                require(finalDir.isDirectory) { "安装目录写入失败" }
            }
            if (hadOld && backupOld.exists()) backupOld.deleteRecursively()
        } finally {
            if (workDir.exists()) workDir.deleteRecursively()
            if (newTarget.exists()) newTarget.deleteRecursively()
        }
        reloadInstalled()
        return ThemePackRegistry.pack(manifest.id) ?: throw IllegalStateException("主题包安装后未能加载")
    }

    @Synchronized
    fun uninstall(id: String): Result<Boolean> {
        require(ThemePackIds.isValidId(id)) { "主题包 ID 非法" }
        return runCatching {
            val dir = File(installedRoot, id)
            if (dir.exists()) dir.deleteRecursively()
            reloadInstalled()
            true
        }
    }
}
