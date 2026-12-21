package com.qingmiao.jxau.data

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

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

data class UJingDeviceType(val id: Int, val name: String, val total: Int, val idle: Int)
data class UJingProgram(val id: Int, val typeId: Int, val name: String, val priceFen: Int, val minutes: Int, val description: String, val tags: List<String>, val isDefault: Boolean)
data class UJingOrder(val id: Long, val deviceName: String, val deviceNo: String, val storeName: String, val status: String, val statusText: String, val paid: Boolean, val createdAt: String, val deviceId: String = "")

class UJingApi {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    private val base = "https://phoenix.ujing.online/api/v1/"
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private fun call(method: String, path: String, code: String, token: String = "", body: JSONObject? = null): JSONObject {
        val b = Request.Builder().url(base + path.trimStart('/'))
            .header("x-app-code", code).header("x-app-version", "2.4.14")
            .header("x-mobile-brand", "HUAWEI").header("x-mobile-model", "HBN-AL00").header("x-mobile-id", "")
            .header("weex-version", "1.1.68").header("accept-encoding", "identity").header("User-Agent", "okhttp/4.3.1")
        if (token.isNotBlank()) b.header("Authorization", "Bearer $token")
        if (method == "POST") b.post((body ?: JSONObject()).toString().toRequestBody(jsonType)) else b.get()
        client.newCall(b.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("U净服务返回 HTTP ${resp.code}")
            val o = runCatching { JSONObject(text) }.getOrElse { throw IllegalStateException("U净返回数据格式异常") }
            if (o.optInt("code", -1) != 0) throw IllegalStateException(o.optString("message").ifBlank { "U净请求未成功（${o.optInt("code")}）" })
            return o
        }
    }

    fun sendCaptcha(mobile: String) {
        val m = mobile.trim()
        require(m.matches(Regex("1\\d{10}"))) { "请输入 11 位手机号" }
        call("GET", "v1/captcha?mobile=$m&type=1&sessionId=AFS_SWITCH_OFF&token=AFS_SWITCH_OFF&sig=AFS_SWITCH_OFF", "ZA")
    }

    fun login(mobile: String, code: String): UJingSession {
        val o = call("POST", "login", "ZA", body = JSONObject().put("mobile", mobile.trim()).put("captcha", code.trim()))
        val d = o.optJSONObject("data") ?: throw IllegalStateException("登录响应缺少用户信息")
        val token = d.optString("token")
        if (token.isBlank()) throw IllegalStateException("登录成功但未返回 token")
        return UJingSession(token, d.optLong("userId"), d.optString("mobile", mobile), d.optString("nickName"), d.optString("college"), d.optInt("serviceSubjectId"))
    }

    fun checkLogin(token: String) = call("GET", "captchaHasLogin", "ZA", token)
    fun balance(token: String, subjectId: Int) = call("GET", "bill/user/balance?serviceSubjectId=$subjectId", "BA", token).optJSONObject("data") ?: JSONObject()
    fun history(token: String): List<UJingOrder> {
        val arr = call("GET", "orders/history", "BA", token).optJSONArray("data") ?: return emptyList()
        val out = mutableListOf<UJingOrder>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out += UJingOrder(o.optLong("orderId"), o.optString("deviceTypeName"), o.optString("deviceNo"), o.optString("storeName"), o.optString("status"), o.optString("statusRemark"), o.optInt("payFlag") == 1, o.optString("createAt"), o.optString("deviceId"))
        }
        return out
    }
    fun running(token: String): JSONObject? = call("GET", "home/order/lastRunning", "BA", token).optJSONObject("data")?.takeIf { it.optLong("orderId") > 0 }
    fun devicePrograms(token: String, deviceId: String) = call("GET", "app/washer/devices/program/info?deviceId=$deviceId", "BA", token).optJSONObject("data") ?: JSONObject()
    fun storeInfo(token: String, storeId: String) = call("GET", "app/washer/store/info?storeId=$storeId", "BA", token).optJSONObject("data") ?: JSONObject()
    fun storePrograms(token: String, storeId: String, typeId: Int): List<UJingProgram> {
        val d = call("GET", "app/washer/devices/program/info?storeId=$storeId&deviceTypeId=$typeId", "BA", token).optJSONObject("data") ?: JSONObject()
        return parsePrograms(d, typeId)
    }
    fun parsePrograms(d: JSONObject, typeId: Int): List<UJingProgram> {
        val arr = d.optJSONArray("deviceWashModel") ?: return emptyList()
        val out = mutableListOf<UJingProgram>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optInt("hide") == 1) continue
            val tags = mutableListOf<String>(); o.optJSONArray("tags")?.let { a -> for (j in 0 until a.length()) tags += a.optString(j) }
            // program/info 的 basePrice 单位为分
            out += UJingProgram(o.optInt("workModelId"), typeId, o.optString("workModelName"), o.optInt("basePrice"), o.optInt("time"), o.optString("description"), tags, o.optBoolean("isDefault"))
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
