package com.qingmiao.jxau.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.Base64

data class SharePayload(val name: String, val courses: List<Course>)

object TimetableShare {
    const val PREFIX = "HM1-"
    private const val MAX_CODE_CHARS = 300_000
    private const val MAX_RAW_BYTES = 600_000

    fun encode(name: String, courses: List<Course>): String {
        val safeName = name.trim().ifBlank { "江农同学" }.take(20)
        val json = JSONObject()
            .put("v", 1)
            .put("name", safeName)
            .put("courses", JSONArray().also { a -> courses.forEach { a.put(it.toJson()) } })
            .toString()
        val raw = ByteArrayOutputStream()
        GZIPOutputStream(raw).use { it.write(json.toByteArray(Charsets.UTF_8)) }
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(raw.toByteArray())
    }

    fun decode(code: String): SharePayload {
        val text = code.trim().replace("\n", "").replace("\r", "").replace(" ", "")
        require(text.startsWith(PREFIX)) { "这不是江农helper的好友课表分享码" }
        require(text.length <= MAX_CODE_CHARS) { "分享码内容过大" }
        val compressed = try {
            Base64.getUrlDecoder().decode(text.removePrefix(PREFIX))
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("分享码格式损坏，请让好友重新复制")
        }
        val bytes = try {
            val input = GZIPInputStream(ByteArrayInputStream(compressed))
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var total = 0
            input.use {
                while (true) {
                    val n = it.read(buf)
                    if (n < 0) break
                    total += n
                    require(total <= MAX_RAW_BYTES) { "分享码解压后内容过大" }
                    out.write(buf, 0, n)
                }
            }
            out.toByteArray()
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("分享码解压失败，可能内容不完整")
        }
        val obj = try { JSONObject(String(bytes, Charsets.UTF_8)) } catch (e: Exception) { throw IllegalArgumentException("分享码内容不是有效的课表") }
        require(obj.optInt("v", 1) == 1) { "分享码版本过新，请升级 App" }
        val arr = obj.optJSONArray("courses") ?: throw IllegalArgumentException("分享码中没有课程")
        require(arr.length() <= 200) { "好友课程数量超过 200 门，已拒绝导入" }
        val courses = mutableListOf<Course>()
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            val item = Course.fromJson(c)
            if (item.name.isNotBlank()) courses += item.copy(source = Course.SOURCE_MANUAL)
        }
        val name = obj.optString("name").trim().ifBlank { "好友" }.take(20)
        return SharePayload(name, courses.distinctBy { listOf(it.name, it.day, it.start, it.end, it.weeks.joinToString(",")) }.take(200))
    }
}

data class CommonSlot(val day: Int, val start: Int, val end: Int, val startTime: String, val endTime: String)

fun commonFreeSlots(
    mine: List<Course>,
    friend: List<Course>,
    week: Int,
    periodTimes: List<PeriodTime> = DEFAULT_PERIOD_TIMES,
): List<CommonSlot> {
    val result = mutableListOf<CommonSlot>()
    for (day in 1..7) {
        val busy = BooleanArray(13)
        (mine + friend).filter { it.day == day && it.activeIn(week) }.forEach { c ->
            for (p in c.start.coerceAtLeast(1)..c.end.coerceAtMost(12)) busy[p] = true
        }
        var p = 1
        while (p <= 12) {
            if (busy[p]) { p++; continue }
            var end = p
            while (end + 1 <= 12 && !busy[end + 1]) end++
            if (end - p + 1 >= 2) {
                result += CommonSlot(
                    day = day, start = p, end = end,
                    startTime = periodTimes.getOrNull(p - 1)?.start.orEmpty(),
                    endTime = periodTimes.getOrNull(end - 1)?.end.orEmpty(),
                )
            }
            p = end + 1
        }
    }
    return result
}

data class UpdateManifest(
    val versionCode: Int?,
    val versionName: String,
    val url: String,
    val size: Long,
    val sha256: String,
    val notes: List<String>,
    val publishedAt: String = "",
)

fun parseUpdateManifest(text: String): UpdateManifest {
    val o = try { JSONObject(text.trim()) } catch (e: Exception) { throw IllegalArgumentException("更新清单不是有效的 JSON") }
    // GitHub Releases API 格式
    if (o.has("tag_name") || o.has("assets")) {
        val versionName = o.optString("tag_name").removePrefix("v").ifBlank { o.optString("name").removePrefix("v") }
        val assets = o.optJSONArray("assets")
        var asset: JSONObject? = null
        if (assets != null) for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            if (a.optString("name").endsWith(".apk", true)) { asset = a; break }
        }
        require(versionName.isNotBlank()) { "GitHub Release 缺少版本号" }
        require(asset != null) { "该 Release 没有 APK 附件" }
        val url = asset!!.optString("browser_download_url")
        require(url.startsWith("https://")) { "更新下载地址必须使用 HTTPS" }
        val digest = asset.optString("digest").trim().removePrefix("sha256:").removePrefix("SHA256:").lowercase()
        require(digest.matches(Regex("[0-9a-f]{64}"))) { "该 Release 附件缺少有效的 SHA-256 摘要，已拒绝更新" }
        require(asset.optLong("size", 0L) > 0L) { "该 Release 附件大小异常，已拒绝更新" }
        return UpdateManifest(
            versionCode = null, versionName = versionName, url = url, size = asset.optLong("size", 0L),
            sha256 = digest, notes = o.optString("body").lines().map { it.trim() }.filter { it.isNotEmpty() }.take(30),
            publishedAt = o.optString("published_at"),
        )
    }
    val versionCode = o.optInt("versionCode", 0)
    val versionName = o.optString("versionName").trim()
    val url = o.optString("url").trim()
    val sha256 = o.optString("sha256").trim().lowercase()
    require(versionCode > 0) { "更新清单缺少 versionCode" }
    require(versionName.isNotBlank()) { "更新清单缺少 versionName" }
    require(url.startsWith("https://")) { "更新下载地址必须使用 HTTPS" }
    require(sha256.matches(Regex("[0-9a-f]{64}"))) { "更新清单缺少有效的 SHA-256" }
    val notesArr = o.optJSONArray("notes")
    val notes = if (notesArr != null) (0 until notesArr.length()).map { notesArr.optString(it) }.filter { it.isNotBlank() }
    else o.optString("notes").lines().map { it.trim() }.filter { it.isNotEmpty() }
    return UpdateManifest(versionCode, versionName, url, o.optLong("size", 0L), sha256, notes.take(30), o.optString("publishedAt"))
}

fun isUpdateNewer(manifest: UpdateManifest, currentCode: Int, currentName: String): Boolean {
    val code = manifest.versionCode
    if (code != null) return code > currentCode
    fun parts(v: String) = v.trim().removePrefix("v").substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
    val a = parts(manifest.versionName)
    val b = parts(currentName)
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

fun sha256Hex(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

fun buildBackupZip(backupJson: String, appVersion: String, now: Long = System.currentTimeMillis()): ByteArray {
    val data = backupJson.toByteArray(Charsets.UTF_8)
    val manifest = JSONObject()
        .put("format", "hamburger-school-backup")
        .put("version", 1)
        .put("createdAt", now)
        .put("appVersion", appVersion)
        .put("sha256", sha256Hex(data))
        .put("bytes", data.size)
        .toString(2)
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toByteArray(Charsets.UTF_8)); zip.closeEntry()
        zip.putNextEntry(ZipEntry("backup.json")); zip.write(data); zip.closeEntry()
    }
    return out.toByteArray()
}

fun readBackupZip(bytes: ByteArray): String {
    require(bytes.size <= 20_000_000) { "备份包过大" }
    var manifest: JSONObject? = null
    var data: ByteArray? = null
    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val n = zip.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                require(out.size() <= 12_000_000) { "备份包内文件过大" }
            }
            when (entry.name) {
                "manifest.json" -> manifest = runCatching { JSONObject(String(out.toByteArray(), Charsets.UTF_8)) }.getOrNull()
                "backup.json" -> data = out.toByteArray()
            }
        }
    }
    val m = manifest ?: throw IllegalArgumentException("压缩包里缺少 manifest.json")
    val d = data ?: throw IllegalArgumentException("压缩包里缺少 backup.json")
    require(m.optString("format") == "hamburger-school-backup") { "不是江农helper备份包" }
    require(m.optString("sha256").equals(sha256Hex(d), true)) { "备份包校验失败：SHA-256 不一致" }
    return String(d, Charsets.UTF_8)
}
