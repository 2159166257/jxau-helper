package com.qingmiao.jxau.data

import android.content.Context
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class UJingSession(
    val token: String,
    val userId: Long,
    val mobile: String,
    val nickname: String,
    val college: String,
    val subjectId: Int,
) {
    fun toJson() = JSONObject().put("token", token).put("userId", userId).put("mobile", mobile).put("nickname", nickname).put("college", college).put("subjectId", subjectId)
    companion object {
        fun fromJson(text: String): UJingSession? = runCatching {
            val o = JSONObject(text)
            if (o.optString("token").isBlank()) null else UJingSession(o.getString("token"), o.optLong("userId"), o.optString("mobile"), o.optString("nickname"), o.optString("college"), o.optInt("subjectId"))
        }.getOrNull()
    }
}

data class UJingDeviceType(val id: Int, val name: String, val total: Int, val idle: Int, val waitMinutes: Int = 0)
data class UJingProgram(val id: Int, val typeId: Int, val name: String, val priceFen: Int, val minutes: Int, val description: String, val tags: List<String>, val isDefault: Boolean)
data class UJingOrder(
    val id: Long,
    val deviceName: String,
    val deviceNo: String,
    val storeName: String,
    val status: String,
    val statusText: String,
    val paid: Boolean,
    val createdAt: String,
    val deviceId: String = "",
    val remainSeconds: Long = 0,
    val orderKey: String = "",
    val paused: Boolean = false,
    val workMinutes: Int = 0,
) {
    val statusLabel: String get() = statusText.ifBlank { UJingProtocol.orderStatusLabel(status.toIntOrNull() ?: 0) }
    val isActive: Boolean get() = (status.toIntOrNull() ?: 0) in listOf(10, 17, 20, 21, 22, 24, 29, 30, 35, 40)
    val cancellable: Boolean get() = (status.toIntOrNull() ?: 0) in listOf(10, 17, 20)
}

data class UJingStore(
    val id: String,
    val name: String,
    val address: String = "",
    val distanceMeters: Int = 0,
    val idleCount: Int = -1,
    val totalCount: Int = -1,
)

data class UJingScanResult(
    val qrCode: String = "",
    val deviceId: String = "",
    val deviceTypeId: Int = 0,
    val deviceTypeName: String = "",
    val deviceNo: String = "",
    val storeId: String = "",
    val storeName: String = "",
    val online: Int = 1,
    val createOrderEnabled: Boolean = false,
    val reason: String = "",
    val status: Int = 0,
    val orderId: String = "",
    val moduleType: Int = 0,
) {
    val stateLabel: String
        get() = when {
            online == 0 -> "设备离线"
            createOrderEnabled -> "空闲可用"
            reason.isNotBlank() -> reason
            orderId.isNotBlank() && orderId != "0" -> "占用中 · ${UJingProtocol.orderStatusLabel(status)}"
            else -> UJingProtocol.orderStatusLabel(status)
        }
    val available: Boolean get() = online != 0 && createOrderEnabled
}

class UJingApiException(val code: Int, message: String) : IllegalStateException(message) {
    val isAuthError: Boolean get() = code == 401 || (message as? String)?.contains("登录") == true
}

object UJingProtocol {
    const val CAPTCHA_SIGN_KEY = "T3pAWrBqKzS2GC7LKQbIDN2xkWEYzTS/nrHdYfbTkHU="

    fun captchaSignature(nonce: String, timestampSec: Long): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(CAPTCHA_SIGN_KEY.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return Base64.getEncoder().encodeToString(mac.doFinal("$nonce$timestampSec".toByteArray(Charsets.UTF_8)))
    }

    fun orderStatusLabel(status: Int): String = when (status) {
        10 -> "已预约"; 17 -> "支付中"; 20 -> "已支付"; 21 -> "启动中"; 22 -> "筒自洁启动中"
        24 -> "投放洗涤剂中"; 29 -> "订单保护中"; 30 -> "筒自洁中"; 35 -> "筒自洁完成"; 40 -> "运行中"
        50 -> "已完成"; 51 -> "支付超时"; 52 -> "启动失败"; 53 -> "已取消"; 54 -> "超时未启动"
        60, 61 -> "故障中"; 0 -> "空闲"; else -> "状态 $status"
    }

    fun formatRemain(remainSeconds: Long, workMinutes: Int = 0): String {
        val sec = when {
            remainSeconds > 0 -> remainSeconds
            workMinutes > 0 -> workMinutes * 60L
            else -> return ""
        }
        val m = sec / 60
        val s = sec % 60
        return if (m >= 60) "${m / 60}小时${m % 60}分钟" else if (s > 0) "${m}分${s}秒" else "${m}分钟"
    }

    fun optBoolFlexible(o: JSONObject, key: String): Boolean = when (val v = o.opt(key)) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v.equals("true", true) || v == "1"
        else -> false
    }

    fun parseOrdersArray(data: Any?): List<UJingOrder> {
        val arr: JSONArray = when (data) {
            is JSONArray -> data
            is JSONObject -> data.optJSONArray("list") ?: data.optJSONArray("orders") ?: data.optJSONArray("records") ?: data.optJSONArray("content") ?: data.optJSONArray("data")
            else -> null
        } ?: return emptyList()
        val out = mutableListOf<UJingOrder>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optLong("orderId", o.optLong("id", 0L))
            val key = if (o.has("orderId")) o.optString("orderId") else o.optString("id")
            val st = if (o.has("status")) o.opt("status")?.toString().orEmpty() else ""
            out += UJingOrder(
                id = id,
                deviceName = o.optString("deviceTypeName").ifBlank { o.optString("deviceName") },
                deviceNo = o.optString("deviceNo"),
                storeName = o.optString("storeName"),
                status = st,
                statusText = o.optString("statusRemark"),
                paid = o.optInt("payFlag") == 1 || (st.toIntOrNull() ?: 0) >= 20,
                createdAt = o.optString("createAt").ifBlank { o.optString("createdAt") },
                deviceId = o.optString("deviceId"),
                remainSeconds = o.optLong("remainTime", 0L),
                orderKey = key,
                paused = optBoolFlexible(o, "isPauseStatus"),
                workMinutes = o.optInt("workTime", 0),
            )
        }
        return out
    }

    fun parseStores(rootData: Any?): List<UJingStore> {
        val arr: JSONArray = when (rootData) {
            is JSONArray -> rootData
            is JSONObject -> rootData.optJSONArray("storeList") ?: rootData.optJSONArray("stores") ?: rootData.optJSONArray("list")
            else -> null
        } ?: return emptyList()
        val out = mutableListOf<UJingStore>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val info = item.optJSONObject("storeInfo") ?: item
            val id = info.optString("storeId").ifBlank { info.optString("id") }.ifBlank { item.optString("id") }
            if (id.isBlank()) continue
            val tags = item.optJSONArray("deviceTags") ?: item.optJSONArray("tags")
            var idle = info.optInt("idleNum", -1)
            var total = info.optInt("totalNum", -1)
            if (idle < 0 && tags != null) {
                idle = 0; total = 0
                for (j in 0 until tags.length()) {
                    val t = tags.optJSONObject(j) ?: continue
                    idle += t.optInt("idleNum", 0)
                    total += t.optInt("totalNum", 0)
                }
            }
            out += UJingStore(
                id = id,
                name = info.optString("storeName").ifBlank { info.optString("name") }.ifBlank { item.optString("name") },
                address = info.optString("address").ifBlank { item.optString("address") },
                distanceMeters = (item.optDouble("distance", 0.0)).toInt().let { if (it < 0) 0 else it },
                idleCount = idle,
                totalCount = total,
            )
        }
        return out.distinctBy { it.id }
    }
}

class UJingApi(
    private val base: String = "https://phoenix.ujing.online/api/v1/",
    private val client: OkHttpClient = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).build(),
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    internal fun rawCall(method: String, pathAndQuery: String, code: String, version: String, token: String = "", body: JSONObject? = null): Pair<Int, String> {
        val baseUrl = (if (base.endsWith("/")) base else "$base/").toHttpUrl()
        val url = baseUrl.newBuilder().addPathSegments(pathAndQuery.substringBefore('?').trim('/')).apply {
            if (pathAndQuery.contains('?')) {
                val qs = pathAndQuery.substringAfter('?')
                for (part in qs.split('&')) {
                    if (part.isBlank()) continue
                    val k = part.substringBefore('=')
                    val v = part.substringAfter('=', "")
                    addQueryParameter(java.net.URLDecoder.decode(k, "UTF-8"), java.net.URLDecoder.decode(v, "UTF-8"))
                }
            }
        }.build()
        val b = Request.Builder().url(url)
            .header("x-app-code", code)
            .header("x-app-version", version)
            .header("x-mobile-brand", "HUAWEI")
            .header("x-mobile-model", "HBN-AL00")
            .header("weex-version", "1.1.68")
            .header("accept", "application/json")
            .header("User-Agent", "U jing/2.4.14 (Android; HBN-AL00)")
        if (token.isNotBlank()) b.header("Authorization", "Bearer $token")
        if (method == "POST") b.post((body ?: JSONObject()).toString().toRequestBody(jsonType)) else b.get()
        client.newCall(b.build()).execute().use { resp ->
            return resp.code to (resp.body?.string().orEmpty())
        }
    }

    private fun call(method: String, path: String, code: String, token: String = "", body: JSONObject? = null, version: String = "2.4.14"): JSONObject {
        val (httpCode, text) = rawCall(method, path, code, version, token, body)
        if (httpCode == 401) throw UJingApiException(401, "U净登录已失效，请重新登录")
        if (httpCode !in 200..299) throw IllegalStateException("U净服务返回 HTTP $httpCode")
        if (text.isBlank()) return JSONObject()
        val o = runCatching { JSONObject(text) }.getOrElse {
            throw IllegalStateException("U净返回数据格式异常")
        }
        if (o.length() == 0) return o // 服务端空对象表示静默无结果
        if (o.has("code")) {
            val c = o.optInt("code", -1)
            if (c != 0 && c != 200) {
                val msg = o.optString("message").ifBlank { o.optString("msg") }.ifBlank { "U净请求未成功（code=$c）" }
                throw UJingApiException(c, msg)
            }
        }
        return o
    }

    /** 从响应包中取 data；部分接口 data 为数组或裸对象/裸数组时做宽容包装。 */
    private fun dataObj(o: JSONObject): JSONObject {
        if (!o.has("data")) return o
        return when (val d = o.opt("data")) {
            is JSONObject -> d
            is JSONArray -> JSONObject().put("list", d)
            else -> o
        }
    }

    /** 新版 HMAC 签名验证码优先，若学校/账号侧拒绝则自动回退旧版 AFS_SWITCH_OFF 接口。 */
    fun sendCaptcha(mobile: String) {
        val m = mobile.trim()
        require(m.matches(Regex("1\\d{10}"))) { "请输入 11 位手机号" }
        val nonce = UUID.randomUUID().toString().replace("-", "")
        val ts = System.currentTimeMillis() / 1000
        val sig = java.net.URLEncoder.encode(UJingProtocol.captchaSignature(nonce, ts), "UTF-8")
        try {
            call("GET", "wechat/captcha/create?mobile=$m&type=1&nonce=$nonce&timestamp=$ts&signature=$sig", "BO", version = "1.1.0")
        } catch (e: Exception) {
            call("GET", "captcha?mobile=$m&type=1&sessionId=AFS_SWITCH_OFF&token=AFS_SWITCH_OFF&sig=AFS_SWITCH_OFF", "ZA", version = "2.4.14")
        }
    }

    fun login(mobile: String, code: String): UJingSession {
        val o = call("POST", "login", "ZA", body = JSONObject().put("mobile", mobile.trim()).put("captcha", code.trim()))
        val d = dataObj(o)
        val token = d.optString("token").ifBlank { d.optString("accessToken") }
        if (token.isBlank()) throw IllegalStateException("登录成功但未返回 token")
        return UJingSession(token, d.optLong("userId"), d.optString("mobile", mobile), d.optString("nickName").ifBlank { d.optString("nickname") }, d.optString("college"), d.optInt("serviceSubjectId"))
    }

    fun checkLogin(token: String) = call("GET", "captchaHasLogin", "ZA", token)

    fun balance(token: String, subjectId: Int) = dataObj(call("GET", "bill/user/balance?serviceSubjectId=$subjectId", "BA", token))

    fun history(token: String, page: Int = 1, size: Int = 20): List<UJingOrder> =
        UJingProtocol.parseOrdersArray(call("GET", "orders/history?page=$page&size=$size", "BA", token).let { if (it.has("data")) it.opt("data") else it })

    fun running(token: String): JSONObject? {
        val list = runCatching { runningOrders(token) }.getOrDefault(emptyList())
        if (list.isNotEmpty()) {
            val o = list.first()
            return JSONObject()
                .put("orderId", o.id)
                .put("orderKey", o.orderKey)
                .put("deviceTypeName", o.deviceName)
                .put("deviceNo", o.deviceNo)
                .put("storeName", o.storeName)
                .put("status", o.status.toIntOrNull() ?: 0)
                .put("statusRemark", o.statusLabel)
                .put("remainTime", o.remainSeconds)
        }
        return dataObj(call("GET", "home/order/lastRunning", "BA", token)).takeIf { it.optLong("orderId") > 0 }
    }

    fun runningOrders(token: String): List<UJingOrder> =
        UJingProtocol.parseOrdersArray(call("GET", "orders/running", "BA", token).let { if (it.has("data")) it.opt("data") else it })

    fun orderDetail(token: String, orderId: String): UJingOrder? {
        val key = java.net.URLEncoder.encode(orderId, "UTF-8")
        val d = dataObj(call("GET", "orders/$key/detail?additional=price", "BA", token))
        if (d.length() == 0) return null
        return UJingProtocol.parseOrdersArray(org.json.JSONArray().put(d)).firstOrNull()
    }

    fun cancelOrder(token: String, orderId: String) {
        val key = java.net.URLEncoder.encode(orderId, "UTF-8")
        call("POST", "orders/$key/cancel", "BA", token, body = JSONObject().put("orderId", orderId))
    }

    /** 附近门店：无需历史订单即可发现校区洗衣房（参数名 lont 为 U净 服务端约定拼写）。 */
    fun nearbyStores(token: String, lat: Double = 28.7467, lng: Double = 115.8437, keyword: String = "江西农业大学"): List<UJingStore> {
        val k = java.net.URLEncoder.encode(keyword, "UTF-8")
        val path = "stores/near?lat=$lat&lont=$lng&scope=5000&page=1&size=100&mode=BA&keyword=$k"
        val o = runCatching { call("GET", path, "ZA", token, version = "2.4.18") }
            .getOrElse { call("GET", path, "BA", token, version = "2.4.14") }
        val raw = if (o.has("data")) o.opt("data") else o
        return UJingProtocol.parseStores(raw)
    }

    fun devicePrograms(token: String, deviceId: String) = dataObj(call("GET", "app/washer/devices/program/info?deviceId=$deviceId", "BA", token))
    fun storeInfo(token: String, storeId: String) = dataObj(call("GET", "app/washer/store/info?storeId=$storeId", "BA", token))

    fun storeDeviceTypes(token: String, storeId: String): List<UJingDeviceType> {
        val info = storeInfo(token, storeId)
        val arr = info.optJSONArray("deviceTags") ?: return emptyList()
        val base = (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { UJingDeviceType(it.optInt("deviceTypeId"), it.optString("deviceTypeName"), it.optInt("totalNum"), it.optInt("idleNum")) }
        }
        val waits = runCatching {
            val r = dataObj(call("GET", "devices/reserve?storeId=$storeId", "ZA", token, version = "2.4.18"))
            val devs = r.optJSONArray("devices")
            val map = mutableMapOf<Int, Int>()
            if (devs != null) for (i in 0 until devs.length()) {
                val dev = devs.optJSONObject(i)?.optJSONObject("device") ?: continue
                val name = dev.optString("deviceTypeName")
                base.firstOrNull { it.name == name }?.let { map[it.id] = dev.optInt("waitTime", 0) }
            }
            map
        }.getOrDefault(emptyMap())
        return base.map { it.copy(waitMinutes = waits[it.id] ?: 0) }
    }

    fun storePrograms(token: String, storeId: String, typeId: Int): List<UJingProgram> {
        val d = dataObj(call("GET", "app/washer/devices/program/info?storeId=$storeId&deviceTypeId=$typeId", "BA", token))
        return parsePrograms(d, typeId)
    }

    fun scanWasher(token: String, qrCode: String): UJingScanResult {
        val q = qrCode.trim()
        require(q.isNotEmpty()) { "请粘贴洗衣机二维码链接或机身编号" }
        val o = call("POST", "devices/scanWasherCode", "BA", token, body = JSONObject().put("qrCode", q))
        val d = if (o.has("data")) o.opt("data") else o
        val r = (d as? JSONObject)?.optJSONObject("result") ?: (d as? JSONObject) ?: JSONObject()
        return UJingScanResult(
            qrCode = q,
            deviceId = r.optString("deviceId"),
            deviceTypeId = r.optInt("deviceTypeId"),
            deviceTypeName = r.optString("deviceTypeName"),
            deviceNo = r.optString("deviceNo"),
            storeId = r.optString("storeId"),
            storeName = r.optString("storeName"),
            online = r.optInt("online", 1),
            createOrderEnabled = UJingProtocol.optBoolFlexible(r, "createOrderEnabled"),
            reason = r.optString("reason"),
            status = r.opt("status")?.toString()?.toIntOrNull() ?: 0,
            orderId = if (r.has("orderId")) r.optString("orderId") else "",
            moduleType = r.optInt("moduleType", 0),
        )
    }

    fun parsePrograms(d: JSONObject, typeId: Int): List<UJingProgram> {
        val arr = d.optJSONArray("deviceWashModel") ?: return emptyList()
        val out = mutableListOf<UJingProgram>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optInt("hide") == 1) continue
            val tags = mutableListOf<String>()
            o.optJSONArray("tags")?.let { a ->
                for (j in 0 until a.length()) {
                    val item = a.opt(j)
                    tags += if (item is JSONObject) item.optString("tagName").ifBlank { item.optString("name") } else item.toString()
                }
            }
            val baseFen = o.optInt("basePrice")
            val promoFen = o.optInt("promotionPrice")
            out += UJingProgram(o.optInt("workModelId"), typeId, o.optString("workModelName"), if (promoFen > 0 && promoFen <= baseFen) promoFen else baseFen, o.optInt("time"), o.optString("description").ifBlank { d.optString("warmTip") }, tags, UJingProtocol.optBoolFlexible(o, "isDefault"))
        }
        return out
    }
}

/** U净会话独立加密存储，不进入 JSON/zip 备份，也不与教务 Cookie 混用。 */
class UJingSecureStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("hamburger_ujing_secure", Context.MODE_PRIVATE)
    private fun key(): javax.crypto.SecretKey {
        val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? javax.crypto.SecretKey)?.let { return it }
        val gen = javax.crypto.KeyGenerator.getInstance(android.security.keystore.KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = android.security.keystore.KeyGenParameterSpec.Builder(ALIAS, android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build()
        gen.init(spec); return gen.generateKey()
    }
    fun save(session: UJingSession) = runCatching {
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding"); c.init(javax.crypto.Cipher.ENCRYPT_MODE, key())
        val enc = c.doFinal(session.toJson().toString().toByteArray()); val packed = c.iv + enc
        prefs.edit().putString(KEY, android.util.Base64.encodeToString(packed, android.util.Base64.NO_WRAP)).apply()
    }.let { }
    fun load(): UJingSession? = runCatching {
        val packed = android.util.Base64.decode(prefs.getString(KEY, null) ?: return null, android.util.Base64.NO_WRAP)
        val iv = packed.copyOfRange(0, 12); val enc = packed.copyOfRange(12, packed.size)
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding"); c.init(javax.crypto.Cipher.DECRYPT_MODE, key(), javax.crypto.spec.GCMParameterSpec(128, iv))
        UJingSession.fromJson(String(c.doFinal(enc)))
    }.getOrNull()
    fun clear() { prefs.edit().remove(KEY).apply() }
    companion object { private const val ALIAS = "hamburger_ujing_session_key"; private const val KEY = "ujing_session_v1" }
}
