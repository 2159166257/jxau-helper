package com.qingmiao.jxau.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * 课表二维码/链接/扫码导入（v2.33.0，纯 Kotlin 可单测）：
 * - 在原有 HM1- 口令基础上输出更短的 HM2 压缩码（紧凑数组 + GZIP + Base64URL），二维码密度低、更易扫；
 * - 支持包装成 `jxau://schedule?code=` 深链（微信/系统相机扫到可直接唤起江农helper）；
 * - 兼容解析 HM1-、HM2:、jxau://schedule?code=、纯链接；
 * - 提供「合并去重 / 覆盖替换」两种导入策略的纯函数，返回新增/更新/跳过数量供 UI 预览。
 */
data class ImportedSchedule(
    val name: String,
    val courses: List<Course>,
    val format: String = "HM2",
)

data class MergeScheduleResult(
    val merged: List<Course>,
    val added: Int,
    val updated: Int,
    val skipped: Int,
)

object ScheduleTransfer {
    const val PREFIX_V2 = "HM2:"
    const val DEEP_LINK = "jxau://schedule?code="
    const val WEB_LANDING = "https://2159166257.github.io/jxau-helper/import.html?code="
    private const val MAX_COURSES = 400
    private const val MAX_UNCOMPRESSED = 900_000
    private const val MAX_QR_CHARS = 2200

    /**
     * 紧凑编码：{"n":姓名,"c":[[课程名,教室,老师,周几,起节,止节,[周次...],色号],...]}
     * 不传 id/备注/source（导入后重新生成），显著缩短二维码内容。
     */
    fun encodeCompact(name: String, courses: List<Course>): String {
        val arr = JSONArray()
        courses.take(MAX_COURSES).forEach { c ->
            arr.put(
                JSONArray()
                    .put(c.name.take(60))
                    .put(c.room.take(40))
                    .put(c.teacher.take(40))
                    .put(c.day)
                    .put(c.start)
                    .put(c.end)
                    .put(JSONArray().also { wa -> c.weeks.distinct().sorted().forEach { wa.put(it) } })
                    .put(c.colorIndex)
            )
        }
        val json = JSONObject().put("n", name.take(30)).put("c", arr).toString()
        val gz = ByteArrayOutputStream().use { bos ->
            GZIPOutputStream(bos).use { it.write(json.toByteArray(Charsets.UTF_8)) }
            bos.toByteArray()
        }
        val b64 = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(gz)
        return PREFIX_V2 + b64
    }

    /** 二维码里直接放的内容：超长时优先剔除空教室/老师细节再编码；仍超过 MAX_QR_CHARS 返回 null。 */
    fun encodeForQr(name: String, courses: List<Course>): String? {
        val trimmed = courses.map { c -> c.copy(room = "", teacher = "", note = "", credits = null) }
        val code = encodeCompact(name, trimmed)
        return if (code.length <= MAX_QR_CHARS) code else null
    }

    /**
     * 二维码优先内容：网页落地页链接（微信/系统相机扫码先打开 HTTPS 落地页再唤起 App）。
     * 超长时剔除教室/老师/备注后再编码；仍超过上限时退回纯 HM2 口令（便于相册识码/App 内相机识别）。
     */
    fun encodeWebQr(name: String, courses: List<Course>): String? {
        val full = encodeCompact(name, courses)
        val webFull = webLanding(full)
        if (webFull.length <= MAX_QR_CHARS) return webFull
        val trimmed = courses.map { c -> c.copy(room = "", teacher = "", note = "", credits = null) }
        val slim = encodeCompact(name, trimmed)
        val webSlim = webLanding(slim)
        if (webSlim.length <= MAX_QR_CHARS) return webSlim
        return if (slim.length <= MAX_QR_CHARS) slim else null
    }

    fun deepLink(code: String): String = DEEP_LINK + URLEncoder.encode(code, "UTF-8")

    fun webLanding(code: String): String = WEB_LANDING + URLEncoder.encode(code, "UTF-8")

    /** 统一解析：支持 HM1-、HM2:、jxau://schedule?code=、https://...import.html?code=、带空格换行的复制文本。 */
    fun decodeAny(input: String): ImportedSchedule {
        val text = input.trim().replace("\r", "").replace("\n", "").trim()
        require(text.isNotEmpty()) { "内容为空" }
        require(text.length <= 600_000) { "内容过长，无法识别为课表口令" }
        var body = text
        if (body.contains("code=")) {
            val q = body.substringAfter("code=", "").substringBefore("&").substringBefore("#")
            if (q.isNotBlank()) body = runCatching { URLDecoder.decode(q, "UTF-8") }.getOrDefault(q)
        }
        if (body.startsWith(PREFIX_V2)) {
            val b64 = body.removePrefix(PREFIX_V2).trim().replace(' ', '+')
            val gz = runCatching { java.util.Base64.getUrlDecoder().decode(b64) }
                .recoverCatching { java.util.Base64.getDecoder().decode(b64) }
                .getOrElse { throw IllegalArgumentException("课表码格式损坏（Base64 解码失败）") }
            require(gz.size <= 400_000) { "课表码体积超限" }
            val plain = runCatching {
                GZIPInputStream(gz.inputStream()).use { ins ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(4096)
                    var total = 0
                    while (true) {
                        val n = ins.read(buf)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_UNCOMPRESSED) { "解压数据超限" }
                        out.write(buf, 0, n)
                    }
                    out.toByteArray()
                }
            }.getOrElse { throw IllegalArgumentException("课表码解压失败") }
            val o = runCatching { JSONObject(String(plain, Charsets.UTF_8)) }.getOrElse { throw IllegalArgumentException("课表码内容不是有效 JSON") }
            val name = o.optString("n").ifBlank { "好友" }
            val arr = o.optJSONArray("c") ?: throw IllegalArgumentException("课表码缺少课程列表")
            require(arr.length() <= MAX_COURSES) { "课程数量超过上限（$MAX_COURSES）" }
            val list = (0 until arr.length()).mapNotNull { i ->
                val a = arr.optJSONArray(i) ?: return@mapNotNull null
                val courseName = a.optString(0).trim().take(60)
                if (courseName.isEmpty()) return@mapNotNull null
                val day = a.optInt(3)
                val start = a.optInt(4)
                val end = a.optInt(5)
                if (day !in 1..7 || start !in 1..12 || end !in start..12) return@mapNotNull null
                val weeks = mutableListOf<Int>()
                a.optJSONArray(6)?.let { wa -> for (j in 0 until wa.length()) { val w = wa.optInt(j); if (w in 1..30) weeks += w } }
                Course(
                    name = courseName,
                    room = a.optString(1).trim().take(40),
                    teacher = a.optString(2).trim().take(40),
                    day = day,
                    start = start,
                    end = end,
                    weeks = weeks.distinct().sorted().ifEmpty { (1..16).toList() },
                    colorIndex = ((a.optInt(7) % 10) + 10) % 10,
                    source = Course.SOURCE_MANUAL,
                )
            }
            require(list.isNotEmpty()) { "未解析到有效课程" }
            return ImportedSchedule(name.take(30), list, "HM2")
        }
        // 回退旧 HM1- 口令
        val legacy = TimetableShare.decode(body)
        require(legacy.courses.isNotEmpty()) { "未解析到有效课程" }
        return ImportedSchedule(legacy.name.ifBlank { "好友" }, legacy.courses, "HM1")
    }

    /**
     * 合并策略（默认追加去重）：同「课程名 + 周几 + 开始节 + 结束节」视为同一门课：
     * - 若完全相同（教室/老师/周次也一致）→ skipped
     * - 若仅教室/老师/周次有差异 → 用导入数据更新该课（保留原 id，updated+1）
     * - 其余 → 追加（新 id，added+1）
     * replace=true 时直接用导入列表替换（保留与现有完全一致的课 id），merged = imported。
     */
    fun merge(existing: List<Course>, imported: List<Course>, replace: Boolean = false): MergeScheduleResult {
        if (replace) {
            val byKey = existing.associateBy { keyOf(it) }
            val merged = imported.distinctBy { keyOf(it) }.map { c -> c.copy(id = byKey[keyOf(c)]?.id ?: c.id) }
            return MergeScheduleResult(merged, merged.size, 0, 0)
        }
        val out = existing.toMutableList()
        var added = 0
        var updated = 0
        var skipped = 0
        imported.forEach { inc ->
            val key = keyOf(inc)
            val idx = out.indexOfFirst { keyOf(it) == key }
            if (idx < 0) {
                out += inc
                added++
            } else {
                val old = out[idx]
                val same = old.room == inc.room && old.teacher == inc.teacher && old.weeks.distinct().sorted() == inc.weeks.distinct().sorted()
                if (same) {
                    skipped++
                } else {
                    out[idx] = old.copy(room = inc.room, teacher = inc.teacher, weeks = inc.weeks, note = if (inc.note.isNotBlank()) inc.note else old.note)
                    updated++
                }
            }
        }
        return MergeScheduleResult(out, added, updated, skipped)
    }

    fun keyOf(c: Course): String = "${c.name.trim()}|${c.day}|${c.start}|${c.end}"
}
