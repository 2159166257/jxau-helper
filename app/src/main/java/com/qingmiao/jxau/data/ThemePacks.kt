package com.qingmiao.jxau.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile

const val THEME_PACK_SCHEMA = 1
/** 在线下载与本地导入包体上限 120MB。 */
const val THEME_PACK_MAX_BYTES: Long = 120L * 1024L * 1024L
/** 解压后未压缩总字节上限 300MB（防 zip bomb）。 */
const val THEME_PACK_MAX_UNCOMPRESSED: Long = 300L * 1024L * 1024L
const val THEME_PACK_MAX_SINGLE_ENTRY: Long = 80L * 1024L * 1024L
const val THEME_PACK_MAX_ZIP_ENTRIES = 500
const val THEME_PACK_MAX_MANIFEST_BYTES = 2L * 1024L * 1024L

const val DEFAULT_THEME_PACK_CATALOG_URL =
    "https://cdn.jsdelivr.net/gh/2159166257/jxau-helper@v2.34.0/theme-packs/index.json"

val DEFAULT_THEME_PACK_CATALOG_MIRRORS = listOf(
    DEFAULT_THEME_PACK_CATALOG_URL,
    "https://cdn.jsdelivr.net/gh/2159166257/jxau-helper@main/theme-packs/index.json",
    "https://raw.githubusercontent.com/2159166257/jxau-helper/v2.34.0/theme-packs/index.json",
    "https://github.com/2159166257/jxau-helper/releases/download/theme-packs-v1/index.json",
    "https://raw.githubusercontent.com/2159166257/jxau-helper/main/theme-packs/index.json",
)

/** 主题包 ID 与运行时全量 key 规则。 */
object ThemePackIds {
    private val ID_RE = Regex("^[a-z0-9][a-z0-9_-]{1,39}$")
    private val PACK_KEY_RE = Regex("^tp_[a-z0-9_-]{1,60}$")
    private val SERIES_RE = Regex("^tp_[a-z0-9][a-z0-9_-]{1,39}$")

    fun isValidId(id: String): Boolean = id.matches(ID_RE)
    fun seriesOf(id: String): String = "tp_$id"
    fun fullKey(id: String, local: String): String = "tp_${id}_$local"
    fun localKeyOf(full: String): String = if (full.startsWith("tp_")) full.substringAfter('_', full) else full

    /** 仅做字符串结构判定（不依赖注册表），保证冷启动 / 包未安装时配置回读不误判为非法。 */
    fun isPackKeySyntax(key: String): Boolean = key.matches(PACK_KEY_RE)

    /** 从 "tp_<id>" 系列 key 提取主题包 id。 */
    fun packIdOfSeries(series: String): String? =
        if (series.matches(SERIES_RE)) series.removePrefix("tp_").takeIf { isValidId(it) } else null
}

internal fun isHexColorOrArgb(raw: String): Long? {
    val s = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
    if (s.length !in 6..8 || !s.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
    val v = s.toLongOrNull(16) ?: return null
    return if (s.length == 6) (0xFF000000L or v) else v
}

internal fun optColor(o: JSONObject, key: String, fallback: Long): Long {
    if (!o.has(key) || o.isNull(key)) return fallback
    val raw = o.opt(key) ?: return fallback
    if (raw is Number) return raw.toLong() and 0xFFFFFFFFL
    return isHexColorOrArgb(raw.toString()) ?: fallback
}

internal fun isSafeRelPath(p: String): Boolean {
    if (p.isBlank() || p.length > 180) return false
    if (p.startsWith('/') || p.startsWith('\\') || p.contains('\\')) return false
    if (Regex("^[a-zA-Z]:").containsMatchIn(p)) return false
    val segs = p.split('/')
    if (segs.any { it.isBlank() || it == "." || it == ".." }) return false
    return true
}

internal fun isImageRelPath(p: String, allowJpg: Boolean = true): Boolean {
    if (!isSafeRelPath(p)) return false
    val lower = p.lowercase()
    return lower.endsWith(".webp") || lower.endsWith(".png") || (allowJpg && (lower.endsWith(".jpg") || lower.endsWith(".jpeg")))
}

internal fun jsonArrayToStrings(arr: JSONArray?): List<String> {
    if (arr == null) return emptyList()
    val out = ArrayList<String>(arr.length())
    for (i in 0 until arr.length()) {
        val v = arr.optString(i, "").trim()
        if (v.isNotEmpty()) out.add(v)
    }
    return out
}

internal fun stringsToJsonArray(list: List<String>): JSONArray {
    val arr = JSONArray()
    list.forEach { arr.put(it) }
    return arr
}

/** 远程清单 index.json 中单个主题包条目。 */
data class ThemePackEntry(
    val id: String,
    val name: String,
    val work: String = "",
    val tagline: String = "",
    val author: String = "",
    val version: Int = 1,
    val size: Long = 0L,
    val sha256: String = "",
    val url: String,
    val mirrorUrls: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val bgCount: Int = 0,
    val stickerCount: Int = 0,
    val paletteCount: Int = 1,
    val minAppVersionCode: Int = 1,
    val swatch: Long = 0xFF6366F1,
    val swatch2: Long = 0xFFF472B6,
    /** v2.32.0：商店卡片封面缩略图 URL（HTTPS，可选） */
    val preview: String = "",
    /** v2.32.0：详情弹窗高清封面图 URL（HTTPS，可选） */
    val previewHd: String = "",
    /** v2.32.0：在线详情弹窗台词预览（无需先下载包体即可展示角色台词） */
    val quips: List<String> = emptyList(),
) {
    fun isShaValid(): Boolean = sha256.isBlank() || sha256.matches(Regex("^[0-9a-f]{64}$"))

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("work", work).put("tagline", tagline).put("author", author)
        .put("version", version).put("size", size).put("sha256", sha256).put("url", url)
        .put("mirrorUrls", stringsToJsonArray(mirrorUrls))
        .put("tags", stringsToJsonArray(tags))
        .put("bgCount", bgCount).put("stickerCount", stickerCount).put("paletteCount", paletteCount)
        .put("minAppVersionCode", minAppVersionCode)
        .put("swatch", swatch).put("swatch2", swatch2)
        .put("preview", preview).put("previewHd", previewHd)
        .put("quips", JSONArray().apply { quips.forEach { put(it) } })

    companion object {
        fun fromJson(o: JSONObject?, allowLoopbackHttp: Boolean = false): ThemePackEntry? {
            if (o == null) return null
            val id = o.optString("id", "").trim()
            val name = o.optString("name", "").trim()
            val url = o.optString("url", "").trim()
            val sha = o.optString("sha256", "").trim().lowercase()
            val previewRaw = o.optString("preview", "").trim()
            val previewHdRaw = o.optString("previewHd", "").trim()
            if (!ThemePackIds.isValidId(id) || name.isBlank() || url.length < 8) return null
            if (!isSafeHttpUrl(url, allowLoopbackHttp)) return null
            val mirrors = jsonArrayToStrings(o.optJSONArray("mirrorUrls")).filter { isSafeHttpUrl(it, allowLoopbackHttp) }
            if (sha.isNotEmpty() && !sha.matches(Regex("^[0-9a-f]{64}$"))) return null
            return ThemePackEntry(
                id = id,
                name = name,
                work = o.optString("work", "").trim(),
                tagline = o.optString("tagline", "").trim(),
                author = o.optString("author", "").trim(),
                version = o.optInt("version", 1).coerceAtLeast(1),
                size = o.optLong("size", 0L).coerceAtLeast(0L),
                sha256 = sha,
                url = url,
                mirrorUrls = mirrors,
                tags = jsonArrayToStrings(o.optJSONArray("tags")),
                bgCount = o.optInt("bgCount", 0).coerceAtLeast(0),
                stickerCount = o.optInt("stickerCount", 0).coerceAtLeast(0),
                paletteCount = o.optInt("paletteCount", 1).coerceAtLeast(1),
                minAppVersionCode = o.optInt("minAppVersionCode", 1).coerceAtLeast(1),
                swatch = optColor(o, "swatch", 0xFF6366F1) and 0xFFFFFFFFL,
                swatch2 = optColor(o, "swatch2", 0xFFF472B6) and 0xFFFFFFFFL,
                preview = previewRaw.takeIf { isSafeHttpUrl(it, allowLoopbackHttp) }.orEmpty(),
                previewHd = previewHdRaw.takeIf { isSafeHttpUrl(it, allowLoopbackHttp) }.orEmpty(),
                quips = o.optJSONArray("quips")?.let { arr ->
                    (0 until minOf(arr.length(), 12)).mapNotNull { arr.optString(it, "").trim().take(80).ifBlank { null } }
                }.orEmpty(),
            )
        }
    }
}

internal fun isSafeHttpUrl(u: String, allowLoopbackHttp: Boolean = false): Boolean {
    val lower = u.trim().lowercase()
    if (lower.startsWith("https://")) {
        val authority = lower.removePrefix("https://").substringBefore('/')
        return authority.isNotBlank() && !authority.contains('@') && !authority.contains(' ')
    }
    if (!allowLoopbackHttp || !lower.startsWith("http://")) return false
    val rest = lower.removePrefix("http://")
    val authority = rest.substringBefore('/')
    if (authority.contains('@')) return false
    val host = authority.substringBefore(':').trim('[', ']')
    return host == "localhost" || host == "127.0.0.1"
}

data class ThemePackCatalog(
    val schema: Int = THEME_PACK_SCHEMA,
    val updatedAt: String = "",
    val packs: List<ThemePackEntry> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("schema", schema)
        .put("updatedAt", updatedAt)
        .put("packs", JSONArray().apply { packs.forEach { put(it.toJson()) } })

    companion object {
        fun fromJson(o: JSONObject?, allowLoopbackHttp: Boolean = false): ThemePackCatalog {
            if (o == null) return ThemePackCatalog()
            val rawArr = o.optJSONArray("packs") ?: JSONArray()
            val dedup = LinkedHashMap<String, ThemePackEntry>()
            for (i in 0 until rawArr.length()) {
                val e = ThemePackEntry.fromJson(rawArr.optJSONObject(i), allowLoopbackHttp) ?: continue
                dedup[e.id] = e
            }
            return ThemePackCatalog(
                schema = o.optInt("schema", THEME_PACK_SCHEMA),
                updatedAt = o.optString("updatedAt", ""),
                packs = dedup.values.toList(),
            )
        }
    }
}

/** 包内背景声明（zip 相对路径）。 */
data class ThemePackBgSpec(
    val local: String,
    val label: String,
    val file: String,
    val blurFile: String = "",
    val hint: String = "",
    val alignTop: Boolean = false,
    val alignEnd: Boolean = false,
    val sourceId: String = "",
)

/** 包内贴纸声明（zip 相对路径）。 */
data class ThemePackStickerSpec(
    val local: String,
    val label: String,
    val file: String,
    val circleOk: Boolean = false,
    val group: String = "立绘",
    val sourceId: String = "",
)

/**
 * 主题包清单（包内 pack.json）——与运行时模型解耦：
 * 清单内 key 为本包局部 key，注册进 Registry 时统一加 "tp_<id>_" 前缀，避免与内置 key 冲突。
 */
data class ThemePackManifest(
    val id: String,
    val name: String,
    val badgeLabel: String = "",
    val bannerTitle: String = "",
    val work: String = "",
    val tagline: String = "",
    val description: String = "",
    val author: String = "",
    val version: Int = 1,
    val schema: Int = THEME_PACK_SCHEMA,
    val minAppVersionCode: Int = 1,
    val defaultPaletteLocal: String = "",
    val defaultBackgroundLocal: String = "",
    val defaultMascotLocal: String = "",
    val defaultButtonIconLocal: String = "",
    val dockLocals: List<String> = emptyList(),
    val quips: List<String> = emptyList(),
    val palettes: List<AnimePalette> = emptyList(), // key 为局部 key
    val backgrounds: List<ThemePackBgSpec> = emptyList(),
    val stickers: List<ThemePackStickerSpec> = emptyList(),
) {
    val seriesKey: String get() = ThemePackIds.seriesOf(id)
    fun full(local: String): String = ThemePackIds.fullKey(id, local)

    /** 把局部贴纸 key 归一化为全局 key；若已给全局 key 且属于本包则原样返回。 */
    fun resolveLocalSticker(local: String): String =
        if (local.startsWith("tp_")) local else full(local)

    val resolvedDefaultPaletteLocal: String get() = defaultPaletteLocal.takeIf { d -> palettes.any { it.key == d } } ?: (palettes.firstOrNull()?.key ?: "primary")
    val resolvedDefaultBgLocal: String get() = defaultBackgroundLocal.takeIf { d -> backgrounds.any { it.local == d } } ?: (backgrounds.firstOrNull()?.local ?: "bg1")
    val resolvedDefaultMascotLocal: String get() = defaultMascotLocal.takeIf { m -> stickers.any { it.local == m } } ?: (stickers.firstOrNull()?.local ?: "st1")
    val resolvedDefaultBtnLocal: String get() = defaultButtonIconLocal.takeIf { b -> stickers.any { it.local == b } } ?: resolvedDefaultMascotLocal
    val resolvedDockLocals: List<String> get() {
        val pool = stickers.map { it.local }.distinct()
        val want = (dockLocals.filter { it in pool } + listOf(resolvedDefaultBtnLocal) + pool).distinct().take(4)
        return if (want.size >= 4) want else (want + List(4 - want.size) { pool.firstOrNull() ?: "st1" })
    }

    /** 一键应用本包为当前主题（开启二次元主题、整套换配色+壁纸+看板娘+按键图案）。 */
    fun applyTo(current: AnimeThemeConfig): AnimeThemeConfig = current.copy(
        enabled = true,
        palette = full(resolvedDefaultPaletteLocal),
        background = full(resolvedDefaultBgLocal),
        mascot = full(resolvedDefaultMascotLocal),
        buttonIcon = full(resolvedDefaultBtnLocal),
        navIconsEnabled = true,
        mascotEnabled = true,
        homeBannerEnabled = true,
    )

    fun toJson(): JSONObject {
        val pa = JSONArray()
        palettes.forEach { p ->
            pa.put(
                JSONObject()
                    .put("key", p.key).put("label", p.label).put("tagline", p.tagline)
                    .put("lightPrimary", p.lightPrimary).put("lightContainer", p.lightContainer)
                    .put("darkPrimary", p.darkPrimary).put("darkContainer", p.darkContainer)
                    .put("lightHeroStart", p.lightHeroStart).put("lightHeroMid", p.lightHeroMid).put("lightHeroEnd", p.lightHeroEnd)
                    .put("darkHeroStart", p.darkHeroStart).put("darkHeroMid", p.darkHeroMid).put("darkHeroEnd", p.darkHeroEnd)
                    .put("swatch", p.swatch).put("swatch2", p.swatch2),
            )
        }
        val ba = JSONArray()
        backgrounds.forEach { b ->
            ba.put(
                JSONObject()
                    .put("key", b.local).put("label", b.label).put("file", b.file).put("blurFile", b.blurFile)
                    .put("hint", b.hint).put("alignTop", b.alignTop).put("alignEnd", b.alignEnd).put("sourceId", b.sourceId),
            )
        }
        val sa = JSONArray()
        stickers.forEach { s ->
            sa.put(
                JSONObject()
                    .put("key", s.local).put("label", s.label).put("file", s.file)
                    .put("circleOk", s.circleOk).put("group", s.group).put("sourceId", s.sourceId),
            )
        }
        return JSONObject()
            .put("schema", schema).put("id", id).put("name", name).put("badgeLabel", badgeLabel)
            .put("bannerTitle", bannerTitle).put("work", work).put("tagline", tagline)
            .put("description", description).put("author", author).put("version", version)
            .put("minAppVersionCode", minAppVersionCode)
            .put("defaultPalette", resolvedDefaultPaletteLocal)
            .put("defaultBackground", resolvedDefaultBgLocal)
            .put("defaultMascot", resolvedDefaultMascotLocal)
            .put("defaultButtonIcon", resolvedDefaultBtnLocal)
            .put("dock", stringsToJsonArray(resolvedDockLocals))
            .put("quips", stringsToJsonArray(quips))
            .put("palettes", pa).put("backgrounds", ba).put("stickers", sa)
    }

    companion object {
        fun parse(jsonText: String): ThemePackManifest = fromJson(JSONObject(jsonText))

        fun fromJson(o: JSONObject): ThemePackManifest {
            val id = o.optString("id", "").trim()
            require(ThemePackIds.isValidId(id)) { "主题包 ID 非法：$id" }
            val name = o.optString("name", "").trim()
            require(name.isNotEmpty() && name.length <= 40) { "主题包名称无效" }
            val schema = o.optInt("schema", THEME_PACK_SCHEMA)
            require(schema in 1..THEME_PACK_SCHEMA) { "不支持的主题包格式版本 schema=$schema" }

            val pa = o.optJSONArray("palettes") ?: throw IllegalArgumentException("缺少配色 palettes")
            require(pa.length() in 1..12) { "配色数量需在 1~12 之间" }
            val palettes = ArrayList<AnimePalette>(pa.length())
            val palKeys = HashSet<String>()
            for (i in 0 until pa.length()) {
                val p = pa.optJSONObject(i) ?: throw IllegalArgumentException("配色项格式错误")
                val k = p.optString("key", "").trim()
                require(k.isNotEmpty() && k.length <= 32 && palKeys.add(k)) { "配色 key 重复或非法：$k" }
                palettes.add(
                    AnimePalette(
                        key = k,
                        label = p.optString("label", name).ifBlank { name },
                        tagline = p.optString("tagline", ""),
                        lightPrimary = optColor(p, "lightPrimary", 0xFF4F46E5),
                        lightContainer = optColor(p, "lightContainer", 0xFFEEF0FF),
                        darkPrimary = optColor(p, "darkPrimary", 0xFFA5B4FC),
                        darkContainer = optColor(p, "darkContainer", 0xFF1E2148),
                        lightHeroStart = optColor(p, "lightHeroStart", 0xFFEEF0FF),
                        lightHeroMid = optColor(p, "lightHeroMid", 0xFFF5F6FF),
                        lightHeroEnd = optColor(p, "lightHeroEnd", 0xFFFFFFFF),
                        darkHeroStart = optColor(p, "darkHeroStart", 0xFF1B1F3A),
                        darkHeroMid = optColor(p, "darkHeroMid", 0xFF13172D),
                        darkHeroEnd = optColor(p, "darkHeroEnd", 0xFF0D1020),
                        swatch = optColor(p, "swatch", optColor(p, "lightPrimary", 0xFF4F46E5)) and 0xFFFFFFFFL,
                        swatch2 = optColor(p, "swatch2", 0xFFF472B6) and 0xFFFFFFFFL,
                    ),
                )
            }

            val ba = o.optJSONArray("backgrounds") ?: throw IllegalArgumentException("缺少壁纸 backgrounds")
            require(ba.length() in 1..40) { "壁纸数量需在 1~40 之间" }
            val backgrounds = ArrayList<ThemePackBgSpec>(ba.length())
            val bgKeys = HashSet<String>()
            for (i in 0 until ba.length()) {
                val b = ba.optJSONObject(i) ?: throw IllegalArgumentException("壁纸项格式错误")
                val local = b.optString("key", "").trim()
                val file = b.optString("file", "").trim()
                val blurFile = b.optString("blurFile", "").trim()
                require(local.isNotEmpty() && local.length <= 40 && bgKeys.add(local)) { "壁纸 key 重复或非法：$local" }
                require(isImageRelPath(file, allowJpg = true)) { "壁纸路径非法：$file" }
                require(blurFile.isEmpty() || isImageRelPath(blurFile, allowJpg = true)) { "壁纸模糊底路径非法：$blurFile" }
                backgrounds.add(
                    ThemePackBgSpec(
                        local = local,
                        label = b.optString("label", "壁纸 $i").ifBlank { "壁纸 $i" },
                        file = file,
                        blurFile = blurFile,
                        hint = b.optString("hint", ""),
                        alignTop = b.optBoolean("alignTop", false),
                        alignEnd = b.optBoolean("alignEnd", false),
                        sourceId = b.optString("sourceId", ""),
                    ),
                )
            }

            val sa = o.optJSONArray("stickers") ?: throw IllegalArgumentException("缺少贴纸 stickers")
            require(sa.length() in 1..60) { "贴纸数量需在 1~60 之间" }
            val stickers = ArrayList<ThemePackStickerSpec>(sa.length())
            val stKeys = HashSet<String>()
            for (i in 0 until sa.length()) {
                val s = sa.optJSONObject(i) ?: throw IllegalArgumentException("贴纸项格式错误")
                val local = s.optString("key", "").trim()
                val file = s.optString("file", "").trim()
                require(local.isNotEmpty() && local.length <= 40 && stKeys.add(local)) { "贴纸 key 重复或非法：$local" }
                require(isImageRelPath(file, allowJpg = false)) { "贴纸文件必须是 webp 或 png：$file" }
                stickers.add(
                    ThemePackStickerSpec(
                        local = local,
                        label = s.optString("label", "贴纸 $i").ifBlank { "贴纸 $i" },
                        file = file,
                        circleOk = s.optBoolean("circleOk", false),
                        group = s.optString("group", "立绘"),
                        sourceId = s.optString("sourceId", ""),
                    ),
                )
            }

            return ThemePackManifest(
                id = id,
                name = name,
                badgeLabel = o.optString("badgeLabel", name).ifBlank { name },
                bannerTitle = o.optString("bannerTitle", name).ifBlank { name },
                work = o.optString("work", ""),
                tagline = o.optString("tagline", ""),
                description = o.optString("description", ""),
                author = o.optString("author", ""),
                version = o.optInt("version", 1).coerceAtLeast(1),
                schema = schema,
                minAppVersionCode = o.optInt("minAppVersionCode", 1).coerceAtLeast(1),
                defaultPaletteLocal = o.optString("defaultPalette", palettes.first().key),
                defaultBackgroundLocal = o.optString("defaultBackground", backgrounds.first().local),
                defaultMascotLocal = o.optString("defaultMascot", stickers.first().local),
                defaultButtonIconLocal = o.optString("defaultButtonIcon", stickers.first().local),
                dockLocals = jsonArrayToStrings(o.optJSONArray("dock")),
                quips = jsonArrayToStrings(o.optJSONArray("quips")).filter { it.length <= 120 }.take(20),
                palettes = palettes,
                backgrounds = backgrounds,
                stickers = stickers,
            )
        }
    }
}

/** 已安装并校验完成的主题包（附带运行时全量 key 对象与落盘目录）。 */
data class InstalledThemePack(
    val manifest: ThemePackManifest,
    val dirPath: String,
    val installedAt: Long = System.currentTimeMillis(),
    val source: String = "online",
) {
    val id: String get() = manifest.id
    val dir: File get() = File(dirPath)
    val version: Int get() = manifest.version

    val runtimePalettes: List<AnimePalette> by lazy {
        manifest.palettes.map { it.copy(key = manifest.full(it.key)) }
    }
    val runtimeBackgrounds: List<AnimeBackground> by lazy {
        manifest.backgrounds.map { b ->
            AnimeBackground(
                key = manifest.full(b.local),
                label = b.label,
                drawableName = null,
                hint = b.hint.ifBlank { manifest.name },
                alignEnd = b.alignEnd,
                alignTop = b.alignTop,
                series = manifest.seriesKey,
                sourceId = b.sourceId,
                packId = id,
            )
        }
    }
    val runtimeStickers: List<AnimeSticker> by lazy {
        manifest.stickers.map { s ->
            AnimeSticker(
                key = manifest.full(s.local),
                label = s.label,
                drawableName = "",
                circleOk = s.circleOk,
                group = s.group,
                sourceId = s.sourceId,
                series = manifest.seriesKey,
                packId = id,
            )
        }
    }

    fun defaultPaletteKey(): String = manifest.full(manifest.resolvedDefaultPaletteLocal)
    fun defaultBgKey(): String = manifest.full(manifest.resolvedDefaultBgLocal)
    fun defaultMascotKey(): String = manifest.full(manifest.resolvedDefaultMascotLocal)
    fun defaultButtonKey(): String = manifest.full(manifest.resolvedDefaultBtnLocal)
    fun dockKeys(): List<String> = manifest.resolvedDockLocals.map { manifest.full(it) }

    fun bgFile(bgKey: String): File? {
        val local = bgKey.removePrefix("${manifest.seriesKey}_")
        val spec = manifest.backgrounds.firstOrNull { it.local == local } ?: return null
        return File(dir, spec.file).takeIf { it.isFile && it.length() > 0L }
    }

    fun bgBlurFile(bgKey: String): File? {
        val local = bgKey.removePrefix("${manifest.seriesKey}_")
        val spec = manifest.backgrounds.firstOrNull { it.local == local } ?: return null
        if (spec.blurFile.isBlank()) return null
        return File(dir, spec.blurFile).takeIf { it.isFile && it.length() > 0L }
    }

    fun stickerFile(stKey: String): File? {
        val local = stKey.removePrefix("${manifest.seriesKey}_")
        val spec = manifest.stickers.firstOrNull { it.local == local } ?: return null
        return File(dir, spec.file).takeIf { it.isFile && it.length() > 0L }
    }

    fun quips(): List<String> = manifest.quips.ifEmpty { listOf("${manifest.name}主题已就位，今天也要元气满满！", "记得看课表，别迟到哦～") }
}

/**
 * 主题包运行时注册表：纯内存索引 + Compose revision 状态。
 * UI / 主题函数在组合期间读取 revision（或读取内部状态）即可在下载、导入、卸载后自动刷新。
 */
object ThemePackRegistry {
    private class Snapshot(
        val packs: List<InstalledThemePack>,
        val packById: Map<String, InstalledThemePack>,
        val paletteByKey: Map<String, AnimePalette>,
        val bgByKey: Map<String, AnimeBackground>,
        val stickerByKey: Map<String, AnimeSticker>,
    ) {
        companion object {
            val EMPTY = Snapshot(emptyList(), emptyMap(), emptyMap(), emptyMap(), emptyMap())
        }
    }

    private val lock = Any()
    @Volatile
    private var snap: Snapshot = Snapshot.EMPTY

    /** Compose 状态计数器：每次包集合变化自增，供 UI 触发重组。 */
    var revision by mutableIntStateOf(0)
        private set

    fun replaceAll(packs: List<InstalledThemePack>) {
        synchronized(lock) {
            val ordered = packs.sortedWith(compareBy<InstalledThemePack> { it.manifest.work }.thenBy { it.id })
            snap = Snapshot(
                packs = ordered,
                packById = ordered.associateBy { it.id },
                paletteByKey = ordered.flatMap { it.runtimePalettes }.associateBy { it.key },
                bgByKey = ordered.flatMap { it.runtimeBackgrounds }.associateBy { it.key },
                stickerByKey = ordered.flatMap { it.runtimeStickers }.associateBy { it.key },
            )
            revision += 1
        }
    }

    fun clear() = replaceAll(emptyList())

    fun all(): List<InstalledThemePack> = snap.packs
    fun pack(id: String): InstalledThemePack? = snap.packById[id]
    fun packBySeries(series: String): InstalledThemePack? {
        if (!series.startsWith("tp_")) return null
        return snap.packs.firstOrNull { it.manifest.seriesKey == series }
    }
    fun packOfKey(key: String): InstalledThemePack? {
        if (!key.startsWith("tp_")) return null
        return snap.packs.firstOrNull { key == it.manifest.seriesKey || key.startsWith(it.manifest.seriesKey + "_") }
    }

    fun palette(key: String): AnimePalette? = snap.paletteByKey[key]
    fun background(key: String): AnimeBackground? = snap.bgByKey[key]
    fun sticker(key: String): AnimeSticker? = snap.stickerByKey[key]

    fun backgroundFile(key: String): File? = packOfKey(key)?.bgFile(key)
    fun backgroundBlurFile(key: String): File? = packOfKey(key)?.bgBlurFile(key)
    fun stickerFile(key: String): File? = packOfKey(key)?.stickerFile(key)

    fun allPalettes(): List<AnimePalette> = snap.packs.flatMap { it.runtimePalettes }
    fun allBackgrounds(): List<AnimeBackground> = snap.packs.flatMap { it.runtimeBackgrounds }
    fun allStickers(): List<AnimeSticker> = snap.packs.flatMap { it.runtimeStickers }

    fun allBgSeries(): List<AnimeBgSeries> = snap.packs.map { AnimeBgSeries(it.manifest.seriesKey, it.manifest.name, it.defaultPaletteKey()) }
    fun allStickerSeries(): List<Pair<String, String>> = snap.packs.map { it.manifest.seriesKey to it.manifest.name }

    /** 依据角色或包 key 返回主题包看板娘台词（若 key 属于已安装包）。 */
    fun quipsOf(key: String): List<String>? {
        val direct = packOfKey(key)
        if (direct != null) return direct.quips()
        // 配色全 key 形如 tp_<id>_<localPalette>，packOfKey 已命中系列前缀
        return null
    }
}

/**
 * 主题包 zip 安全解压与校验（纯 JVM，可在 Robolectric/JUnit 单测直接跑）。
 * 拒绝 Zip Slip、反斜杠绝对路径、符号链接特征异常名、超数量与超大解压体积。
 */
object ThemePackZip {
    private const val BUFFER = 64 * 1024

    fun readManifestFromZip(zipFile: File): ThemePackManifest {
        require(zipFile.isFile && zipFile.length() > 0L) { "主题包文件不存在或为空" }
        ZipFile(zipFile).use { zf ->
            val entry = zf.getEntry("pack.json") ?: throw IllegalArgumentException("不是有效的主题包（缺少 pack.json）")
            require(!entry.isDirectory) { "pack.json 格式错误" }
            require(entry.size < 0 || entry.size <= THEME_PACK_MAX_MANIFEST_BYTES) { "pack.json 过大" }
            val bytes = zf.getInputStream(entry).use { ins ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    total += n
                    require(total <= THEME_PACK_MAX_MANIFEST_BYTES) { "pack.json 过大" }
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
            val manifest = ThemePackManifest.parse(String(bytes, Charsets.UTF_8))
            // 校验声明的图片路径确实都存在于包内，且非空
            val declared = mutableListOf<Pair<String, String>>()
            manifest.backgrounds.forEach { b ->
                declared.add(b.file to "壁纸 ${b.label}")
                if (b.blurFile.isNotEmpty()) declared.add(b.blurFile to "壁纸模糊底 ${b.label}")
            }
            manifest.stickers.forEach { s -> declared.add(s.file to "贴纸 ${s.label}") }
            val seen = HashSet<String>()
            for ((path, label) in declared) {
                require(seen.add(path) || true) { "" }
                val e = zf.getEntry(path) ?: throw IllegalArgumentException("主题包缺少文件：$label（$path）")
                require(!e.isDirectory) { "路径不是文件：$path" }
            }
            return manifest
        }
    }

    fun extractTo(zipFile: File, destDir: File): ThemePackManifest {
        val manifest = readManifestFromZip(zipFile)
        val destCanon = destDir.canonicalFile
        if (destDir.exists()) require(destDir.isDirectory) { "解压目录被占用" }
        destDir.mkdirs()
        var totalBytes = 0L
        var count = 0
        ZipFile(zipFile).use { zf ->
            val entries = zf.entries()
            val allowedTop = setOf("pack.json", "preview.jpg", "README.txt")
            while (entries.hasMoreElements()) {
                val e = entries.nextElement()
                val name = e.name
                if (e.isDirectory) continue
                count++
                require(count <= THEME_PACK_MAX_ZIP_ENTRIES) { "主题包内文件数量超限" }
                require(isSafeRelPath(name)) { "不安全的包内路径：$name" }
                val top = name.substringBefore('/')
                val allowed = name in allowedTop ||
                    (top == "bg" && name.count { it == '/' } == 1 && isImageRelPath(name, allowJpg = true)) ||
                    (top == "st" && name.count { it == '/' } == 1 && isImageRelPath(name, allowJpg = false))
                require(allowed) { "主题包含不允许的文件类型：$name" }
                require(e.size <= THEME_PACK_MAX_SINGLE_ENTRY) { "单个文件过大：$name" }

                val outFile = File(destDir, name).canonicalFile
                require(outFile.path.startsWith(destCanon.path + File.separator)) { "检测到越界路径：$name" }
                outFile.parentFile?.mkdirs()
                var written = 0L
                zf.getInputStream(e).use { ins ->
                    BufferedOutputStream(FileOutputStream(outFile)).use { out ->
                        val buf = ByteArray(BUFFER)
                        while (true) {
                            val n = ins.read(buf)
                            if (n < 0) break
                            written += n
                            totalBytes += n
                            require(written <= THEME_PACK_MAX_SINGLE_ENTRY) { "文件解压体积超限：$name" }
                            require(totalBytes <= THEME_PACK_MAX_UNCOMPRESSED) { "主题包解压后体积超限" }
                            out.write(buf, 0, n)
                        }
                    }
                }
            }
        }
        // 解压后再核对声明文件均已落盘且非空
        val needed = manifest.backgrounds.map { it.file } +
            manifest.backgrounds.mapNotNull { it.blurFile.takeIf { p -> p.isNotEmpty() } } +
            manifest.stickers.map { it.file }
        for (rel in needed) {
            val f = File(destDir, rel)
            require(f.isFile && f.length() > 0L) { "解压后文件缺失或为空：$rel" }
        }
        return manifest
    }
}

/** 判断主题配置中是否有元素引用了某主题包。 */
fun animeConfigUsesPack(config: AnimeThemeConfig, packId: String): Boolean {
    if (packId.isBlank()) return false
    val prefix = "tp_${packId}_"
    return config.palette.startsWith(prefix) || config.background.startsWith(prefix) ||
        config.mascot.startsWith(prefix) || config.buttonIcon.startsWith(prefix)
}

/** 商店清单与本地安装版本比较：是否存在更高版本可更新。 */
fun hasThemePackUpdate(entry: ThemePackEntry, installed: InstalledThemePack?): Boolean =
    installed != null && entry.version > installed.version

/**
 * 卸载主题包后的细粒度回退（v2.32.0）：
 * 仅替换仍引用被卸载包前缀 tp_<id>_ 的字段为内置安全值，用户单独搭配的其他字段全部保留；
 * 完全未引用该包时原样返回（含 enabled / cardOpacity 等其他设置绝不动）。
 */
fun animeConfigFallbackOnUninstall(config: AnimeThemeConfig, uninstalledPackId: String): AnimeThemeConfig {
    if (uninstalledPackId.isBlank()) return config
    val prefix = "tp_${uninstalledPackId}_"
    val hitPalette = config.palette.startsWith(prefix)
    val hitBg = config.background.startsWith(prefix)
    val hitMascot = config.mascot.startsWith(prefix)
    val hitBtn = config.buttonIcon.startsWith(prefix)
    if (!hitPalette && !hitBg && !hitMascot && !hitBtn) return config
    return config.copy(
        palette = if (hitPalette) "" else config.palette,
        background = if (hitBg) "none" else config.background,
        mascot = if (hitMascot) "" else config.mascot,
        buttonIcon = if (hitBtn) "" else config.buttonIcon,
    )
}

/** 当某主题包被卸载时，若当前主题仍在引用它，回落到中性纯色与非角色默认（不使用任何内置角色主题）。 */
fun animeConfigFallbackIfUninstalled(config: AnimeThemeConfig, uninstalledPackId: String): AnimeThemeConfig {
    if (!animeConfigUsesPack(config, uninstalledPackId)) return config
    if (ThemePackRegistry.pack(uninstalledPackId) != null) return config
    return config.copy(
        palette = "",
        background = "none",
        mascot = "",
        buttonIcon = "",
    )
}
