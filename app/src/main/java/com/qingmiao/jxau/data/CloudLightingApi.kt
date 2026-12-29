package com.qingmiao.jxau.data

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** 云缴费四级节点（校区/楼栋/楼层/房间），其中房间的 [id] 即 roomverify。 */
data class LightingNode(val id: String, val name: String) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name)
}

/** 已绑定的照明房间（免登录直查参数）。 */
data class LightingBinding(
    val schoolCode: String = DEFAULT_LIGHTING_SCHOOL,
    val payProId: String = DEFAULT_LIGHTING_PROJECT,
    val businessType: String = DEFAULT_LIGHTING_BIZ_TYPE,
    val roomVerify: String = "",
    val areaId: String = "",
    val buildId: String = "",
    val levelId: String = "",
    val areaName: String = "",
    val buildName: String = "",
    val levelName: String = "",
    val roomName: String = "",
) {
    val isBound: Boolean get() = roomVerify.isNotBlank()

    val fullLabel: String
        get() = listOf(areaName, buildName, levelName, roomName).filter { it.isNotBlank() }.joinToString(" · ")
            .ifBlank { roomVerify }

    fun toJson(): JSONObject = JSONObject()
        .put("schoolCode", schoolCode)
        .put("payProId", payProId)
        .put("businessType", businessType)
        .put("roomVerify", roomVerify)
        .put("areaId", areaId)
        .put("buildId", buildId)
        .put("levelId", levelId)
        .put("areaName", areaName)
        .put("buildName", buildName)
        .put("levelName", levelName)
        .put("roomName", roomName)

    companion object {
        const val DEFAULT_LIGHTING_SCHOOL = "284"
        const val DEFAULT_LIGHTING_PROJECT = "6990"
        const val DEFAULT_AIRCON_PROJECT = "6946"
        const val DEFAULT_LIGHTING_BIZ_TYPE = "2"

        fun defaultAircon(): LightingBinding = LightingBinding(
            schoolCode = DEFAULT_LIGHTING_SCHOOL,
            payProId = DEFAULT_AIRCON_PROJECT,
            businessType = DEFAULT_LIGHTING_BIZ_TYPE,
        )

        fun fromJson(o: JSONObject?): LightingBinding = if (o == null) LightingBinding() else LightingBinding(
            schoolCode = o.optString("schoolCode", DEFAULT_LIGHTING_SCHOOL).ifBlank { DEFAULT_LIGHTING_SCHOOL },
            payProId = o.optString("payProId", DEFAULT_LIGHTING_PROJECT).ifBlank { DEFAULT_LIGHTING_PROJECT },
            businessType = o.optString("businessType", DEFAULT_LIGHTING_BIZ_TYPE).ifBlank { DEFAULT_LIGHTING_BIZ_TYPE },
            roomVerify = o.optString("roomVerify").orEmpty(),
            areaId = o.optString("areaId").orEmpty(),
            buildId = o.optString("buildId").orEmpty(),
            levelId = o.optString("levelId").orEmpty(),
            areaName = o.optString("areaName").orEmpty(),
            buildName = o.optString("buildName").orEmpty(),
            levelName = o.optString("levelName").orEmpty(),
            roomName = o.optString("roomName").orEmpty(),
        )
    }
}

data class LightingReadResult(
    val remainingKwh: Double,
    val unit: String = "度",
    val description: String = "剩余电量",
)

/** 纯函数：解析、自然排序、链接提取与上游错误文案翻译。 */
object CloudLightingParser {
    private val chineseDigits = mapOf('一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4, '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9, '十' to 10)

    fun friendlyMessage(raw: String, code: Int? = null): String {
        val m = raw.ifBlank { "未知错误" }
        return when {
            m.contains("系统繁忙") || m.contains("系统异常") || m.contains("稍后重试") || code == 403 || code == 429 ->
                "平台防刷保护中，请约 1 分钟后再刷新（频繁切换楼栋容易触发，已为你缓存已选列表）"
            code != null && code in 400..599 -> "云缴费网关暂时不可用（HTTP $code），请稍后重试"
            m.contains("不存在") || m.contains("未找到") || m.contains("无此") -> "平台未找到该房间或项目，请核对校区/楼栋/项目编号"
            m.length <= 80 -> m
            else -> m.take(80) + "…"
        }
    }

    fun parseNodes(raw: String): List<LightingNode> {
        val o = runCatching { JSONObject(raw) }.getOrElse { throw IllegalStateException(friendlyMessage("网关返回非 JSON")) }
        val rc = o.optString("returncode").uppercase(Locale.ROOT)
        if (rc != "SUCCESS") {
            throw IllegalStateException(friendlyMessage(o.optString("returnmsg").ifBlank { o.optString("msg") }))
        }
        val arr = o.optJSONArray("businessData") ?: return emptyList()
        val out = ArrayList<LightingNode>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val id = when {
                item.has("id") && !item.isNull("id") -> item.optString("id").trim()
                item.has("code") -> item.optString("code").trim()
                else -> ""
            }
            val name = item.optString("name").trim().ifBlank { item.optString("title").trim() }
            if (id.isNotEmpty() && name.isNotEmpty()) out += LightingNode(id, name)
        }
        return naturalSortNodes(out)
    }

    fun parseRoomState(raw: String): LightingReadResult {
        val o = runCatching { JSONObject(raw) }.getOrElse { throw IllegalStateException(friendlyMessage("网关返回非 JSON")) }
        val rc = o.optString("returncode").uppercase(Locale.ROOT)
        if (rc != "SUCCESS") {
            throw IllegalStateException(friendlyMessage(o.optString("returnmsg").ifBlank { o.optString("msg") }))
        }
        val b = o.optJSONObject("businessData") ?: throw IllegalStateException("平台未返回该房间读数，请确认照明房间绑定正确")
        val qStr = b.opt("quantity")?.toString()?.trim().orEmpty()
        val q = qStr.toDoubleOrNull() ?: throw IllegalStateException("平台返回的电量数值无法识别")
        if (!q.isFinite()) throw IllegalStateException("平台返回的电量数值异常")
        return LightingReadResult(
            remainingKwh = q,
            unit = b.optString("quantityunit").ifBlank { "度" },
            description = b.optString("description").ifBlank { "剩余电量" },
        )
    }

    /** 楼层中文数字与楼栋字母编号自然排序：rx51 < rx52 < rx510；一层 < 二层 < 十层 < 十一层。 */
    fun naturalSortNodes(list: List<LightingNode>): List<LightingNode> = list.sortedWith { a, b ->
        val ka = sortKey(a.name)
        val kb = sortKey(b.name)
        if (ka.first != kb.first) ka.first.compareTo(kb.first)
        else if (ka.second != kb.second) ka.second.compareTo(kb.second)
        else a.name.compareTo(b.name, ignoreCase = true)
    }

    private fun sortKey(name: String): Pair<String, Int> {
        val trimmed = name.trim()
        val m = Regex("""\d+""").find(trimmed)
        if (m != null) {
            val num = m.value.toIntOrNull()
            if (num != null) {
                val prefix = trimmed.substring(0, m.range.first).filter { !it.isWhitespace() }
                return (prefix to num)
            }
        }
        if (trimmed.startsWith("B") && trimmed.length >= 2) return ("$" to (0)) // 地下层排最前
        // 中文楼层（一层、二层、十二层）
        val before = trimmed.takeBefore('层').takeLast(3)
        var sum = 0
        var matched = false
        if (before.isNotEmpty() && before.all { it in chineseDigits }) {
            if (before.contains('十')) {
                val parts = before.split('十')
                val tens = if (parts[0].isEmpty()) 1 else chineseDigits[parts[0][0]] ?: 1
                val ones = if (parts.size > 1 && parts[1].isNotEmpty()) chineseDigits[parts[1][0]] ?: 0 else 0
                sum = tens * 10 + ones
            } else {
                sum = chineseDigits[before.last()] ?: 0
            }
            matched = sum > 0
        }
        return if (matched) ("楼层" to sum) else ("名称" to 0)
    }

    private fun String.takeBefore(ch: Char): String = substringBefore(ch)

    /** 解析用户粘贴的完美校园云缴费链接或参数文本。 */
    fun parseLinkOrParams(text: String): LightingLinkParams? {
        val t = text.trim()
        if (t.isEmpty()) return null
        // 优先匹配 ? 与 & 分隔的标准 query（含 URL 编码）
        val pairs = Regex("""[?&]([A-Za-z0-9_]+)=([^&#\s]+)""").findAll(t).map {
            val k = it.groupValues[1]
            val v = runCatching { java.net.URLDecoder.decode(it.groupValues[2], "UTF-8") }.getOrDefault(it.groupValues[2])
            k to v
        }.toMap()
        // item={"id":...} 可能带引号编码
        val school = listOf("schoolcode", "schoolCode", "schoolno", "customerId", "customercode")
            .firstNotNullOfOrNull { k -> pairs[k]?.takeIf { v -> v.matches(Regex("\\d{1,10}")) } }
        val project = listOf("payproid", "payProId")
            .firstNotNullOfOrNull { k -> pairs[k]?.takeIf { v -> v.matches(Regex("\\d{1,10}")) } }
            ?: Regex(""""id"\s*:\s*(\d{1,10})""").find(t)?.groupValues?.get(1)
        val bizType = pairs["businesstype"] ?: pairs["businessType"] ?: "2"
        val roomVerify = pairs["roomverify"] ?: pairs["roomVerify"]
        if (school == null && project == null && roomVerify.isNullOrBlank()) return null
        return LightingLinkParams(
            schoolCode = school ?: LightingBinding.DEFAULT_LIGHTING_SCHOOL,
            payProId = project ?: LightingBinding.DEFAULT_LIGHTING_PROJECT,
            businessType = bizType.ifBlank { "2" },
            roomVerify = roomVerify.orEmpty(),
        )
    }

    fun nodesToJson(list: List<LightingNode>): String = JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()

    fun nodesFromJson(text: String?): List<LightingNode> {
        if (text.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(text)
            val out = ArrayList<LightingNode>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out += LightingNode(o.optString("id"), o.optString("name"))
            }
            out
        }.getOrDefault(emptyList())
    }
}

data class LightingLinkParams(
    val schoolCode: String,
    val payProId: String,
    val businessType: String = "2",
    val roomVerify: String = "",
)

/**
 * 江农照明电费免登录客户端（完美校园云缴费网关 payProId=6990）。
 * 注意：上游方法名为 samllProgramGetRoom（小写 l 拼写上游如此），bizcontent 为 JSON 字符串。
 * 网关有防刷保护，默认所有请求最小间隔 2.5s，遇“系统繁忙/系统异常”最多退避 6s 重试 1 次。
 */
class CloudLightingApi(
    private val baseUrl: String = DEFAULT_GATEWAY,
    private val minIntervalMs: Long = 2500L,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
    private val clock: () -> Long = System::currentTimeMillis,
    private val timestampText: () -> String = { formatTimestamp(System.currentTimeMillis()) },
) {
    companion object {
        const val DEFAULT_GATEWAY = "https://cloudpaygateway.17wanxiao.com/paygateway/smallpaygateway/trade"
        private val lastCallAt = AtomicLong(0L)

        private fun formatTimestamp(ms: Long): String =
            java.text.SimpleDateFormat("yy-MM-dd HH:mm:ss", Locale.CHINA).apply { timeZone = java.util.TimeZone.getTimeZone("Asia/Shanghai") }.format(java.util.Date(ms))

        fun buildRoomBody(schoolCode: String, payProId: String, businessType: String, optype: Int, areaId: String, buildId: String, levelId: String): JSONObject =
            JSONObject()
                .put("schoolno", schoolCode)
                .put("optype", optype)
                .put("payproid", payProId)
                .put("areaid", areaId.ifBlank { "0" })
                .put("buildid", buildId.ifBlank { "0" })
                .put("unitid", "0")
                .put("levelid", levelId.ifBlank { "0" })
                .put("businesstype", businessType)
                .put("idserial", "")

        fun buildStateBody(schoolCode: String, payProId: String, roomVerify: String, businessType: String): JSONObject =
            JSONObject()
                .put("payproid", payProId)
                .put("schoolcode", schoolCode)
                .put("roomverify", roomVerify)
                .put("businesstype", businessType)

        fun envelope(method: String, biz: JSONObject, ts: String): JSONObject = JSONObject()
            .put("method", method)
            .put("bizcontent", biz.toString())
            .put("timestamp", ts)
            .put("sourceId", 2)
    }

    private fun throttle() {
        if (minIntervalMs <= 0L) return
        synchronized(lastCallAt) {
            val now = clock()
            val wait = minIntervalMs - (now - lastCallAt.get())
            if (wait > 0) sleeper(wait)
            lastCallAt.set(clock())
        }
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .dns(AlidnsDohDns)
            .build()
    }

    private fun post(method: String, biz: JSONObject): String {
        val bodyText = envelope(method, biz, timestampText()).toString()
        var lastError: Exception? = null
        for (attempt in 0..1) {
            throttle()
            val request = Request.Builder()
                .url(baseUrl)
                .post(bodyText.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Accept", "application/json")
                .header("Origin", "https://cloudpaygateway.17wanxiao.com")
                .header("Referer", "https://cloudpaygateway.17wanxiao.com/pay/index.html")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")
                .build()
            try {
                httpClient.newCall(request).execute().use { resp ->
                    val code = resp.code
                    val raw = resp.body?.string().orEmpty()
                    if (code !in 200..299) {
                        val isRetriableHttp = code == 403 || code == 429 || code in 500..599
                        if (isRetriableHttp && attempt == 0) {
                            sleeper(6000L)
                            return@use null
                        }
                        throw IllegalStateException(CloudLightingParser.friendlyMessage(raw, code))
                    }
                    // 若 returncode 非 SUCCESS 且是繁忙/系统异常，或网关直接回了非 JSON 网页，第一次退避 6s 后重试
                    val isBusy = runCatching {
                        val o = JSONObject(raw)
                        o.optString("returncode") != "SUCCESS" &&
                            (o.optString("returnmsg").let { it.contains("繁忙") || it.contains("异常") })
                    }.getOrDefault(raw.trim().let { !it.startsWith("{") && !it.startsWith("[") })
                    if (isBusy && attempt == 0) {
                        sleeper(6000L)
                        return@use null
                    }
                    return raw
                }
            } catch (e: java.io.IOException) {
                lastError = e
                if (attempt == 0) {
                    sleeper(2000L)
                } else {
                    throw IllegalStateException(friendlyNetworkError(e))
                }
            }
        }
        throw lastError ?: IllegalStateException("云缴费请求未完成")
    }

    private fun friendlyNetworkError(e: Throwable): String = when (e) {
        is UnknownHostException -> "无法解析云缴费域名（当前网络 DNS 异常），请切换移动数据/Wi-Fi 或关闭代理 VPN 后重试"
        is SocketTimeoutException -> "连接云缴费服务器超时，平台可能繁忙，请稍后重试"
        else -> "网络连接失败（${(e.message ?: "未知网络原因").take(60)}），请检查网络后重试"
    }

    fun areas(schoolCode: String = LightingBinding.DEFAULT_LIGHTING_SCHOOL, payProId: String = LightingBinding.DEFAULT_LIGHTING_PROJECT, businessType: String = LightingBinding.DEFAULT_LIGHTING_BIZ_TYPE): List<LightingNode> =
        CloudLightingParser.parseNodes(post("samllProgramGetRoom", buildRoomBody(schoolCode, payProId, businessType, 1, "0", "0", "0")))

    fun buildings(schoolCode: String, payProId: String, areaId: String, businessType: String = LightingBinding.DEFAULT_LIGHTING_BIZ_TYPE): List<LightingNode> =
        CloudLightingParser.parseNodes(post("samllProgramGetRoom", buildRoomBody(schoolCode, payProId, businessType, 2, areaId, "0", "0")))

    fun levels(schoolCode: String, payProId: String, areaId: String, buildId: String, businessType: String = LightingBinding.DEFAULT_LIGHTING_BIZ_TYPE): List<LightingNode> =
        CloudLightingParser.parseNodes(post("samllProgramGetRoom", buildRoomBody(schoolCode, payProId, businessType, 3, areaId, buildId, "0")))

    fun rooms(schoolCode: String, payProId: String, areaId: String, buildId: String, levelId: String, businessType: String = LightingBinding.DEFAULT_LIGHTING_BIZ_TYPE): List<LightingNode> =
        CloudLightingParser.parseNodes(post("samllProgramGetRoom", buildRoomBody(schoolCode, payProId, businessType, 4, areaId, buildId, levelId)))

    fun query(roomVerify: String, schoolCode: String = LightingBinding.DEFAULT_LIGHTING_SCHOOL, payProId: String = LightingBinding.DEFAULT_LIGHTING_PROJECT, businessType: String = LightingBinding.DEFAULT_LIGHTING_BIZ_TYPE): LightingReadResult =
        CloudLightingParser.parseRoomState(post("samllProgramGetRoomState", buildStateBody(schoolCode, payProId, roomVerify, businessType)))
}

/** 本地缓存：按 [namespace] 隔离记住已绑定的照明（默认 lighting）或空调（aircon）房间与级联列表。 */
class CloudLightingStore(context: Context, private val namespace: String = "lighting") {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("jxau_cloud_$namespace", Context.MODE_PRIVATE)

    fun binding(): LightingBinding {
        val raw = prefs.getString("binding_json", null)
        if (raw.isNullOrBlank()) {
            return if (namespace == "aircon") LightingBinding.defaultAircon() else LightingBinding()
        }
        return LightingBinding.fromJson(runCatching { JSONObject(raw) }.getOrNull())
    }

    fun saveBinding(b: LightingBinding) {
        prefs.edit().putString("binding_json", b.toJson().toString()).apply()
    }

    fun cachedNodes(key: String): List<LightingNode> = CloudLightingParser.nodesFromJson(prefs.getString("list_$key", null))

    fun saveNodes(key: String, nodes: List<LightingNode>, ts: Long = System.currentTimeMillis()) {
        prefs.edit().putString("list_$key", CloudLightingParser.nodesToJson(nodes)).putLong("ts_$key", ts).apply()
    }

    fun cacheTimestamp(key: String): Long = prefs.getLong("ts_$key", 0L)

    fun lastKwh(): Double = prefs.getString("last_kwh", "")?.toDoubleOrNull() ?: Double.NaN

    fun saveLastKwh(kwh: Double, ts: Long = System.currentTimeMillis()) {
        prefs.edit().putString("last_kwh", kwh.toString()).putLong("last_kwh_ts", ts).apply()
    }

    fun lastKwhAt(): Long = prefs.getLong("last_kwh_ts", 0L)

    fun clearNodes() {
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith("list_") || it.startsWith("ts_") }.forEach { editor.remove(it) }
        editor.apply()
    }
}
