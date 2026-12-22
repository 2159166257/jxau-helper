package com.qingmiao.jxau.data

import android.util.Base64
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

data class GqekRecord(val name: String, val category: String, val time: String, val hour: String, val credit: String, val detail: String)
data class GqekSnapshot(val userName: String, val totalHour: String, val totalCredit: String, val year: String, val records: List<GqekRecord>)
data class GqekCaptcha(val uuid: String, val image: ByteArray)

/** 赣青二课原生客户端：按实测协议完成图形验证码、RSA/AES 登录、学分统计与明细只读查询。 */
class GqekApi {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).build()
    private val base = "https://gqhw.jxmediacenter.com/prod-api"
    private val pub = "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQCmPffUpxZgfuSjYy3McBNyKmY9aRTY99hzRhiWqAU5Lj/bYYGnflwODnw7wkde4ypbq/2bXw2/BafmT4cMKvKyoMhezKVd5friYRQVv1d+JIBos649uuKiZEeu+RVfQwV9i7HfzJngMv2fE9TlvfvvNBpQzxyqZmMgGT0Zl319ZwIDAQAB"
    private val alpha = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun rsa(s: String): String { val k = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.decode(pub, Base64.DEFAULT))); val c = Cipher.getInstance("RSA/ECB/PKCS1Padding"); c.init(Cipher.ENCRYPT_MODE, k); return b64(c.doFinal(s.toByteArray())) }
    private fun aes(key: String, data: ByteArray, decrypt: Boolean): ByteArray { val c = Cipher.getInstance("AES/ECB/PKCS5Padding"); c.init(if (decrypt) Cipher.DECRYPT_MODE else Cipher.ENCRYPT_MODE, SecretKeySpec(key.toByteArray(), "AES")); return c.doFinal(data) }
    private fun md5(s: String) = MessageDigest.getInstance("MD5").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
    private fun newKey() = (1..32).map { alpha[SecureRandom().nextInt(alpha.length)] }.joinToString("")
    private fun headers(aes: String, signMsg: String, token: String? = null) = okhttp3.Headers.Builder().add("User-Agent", "Mozilla/5.0").add("X-Client-Type", "app").add("encrypt-flag", rsa(b64(aes.toByteArray()))).add("Signature", rsa(signMsg)).apply { if (token != null) add("Authorization", "Bearer $token") }.build()

    private fun get(path: String, params: String? = null, token: String? = null): JSONObject {
        val aes = newKey(); val ts = System.currentTimeMillis().toString()
        val b = (base + path).toHttpUrl().newBuilder()
        val signMsg: String
        if (params != null) { val enc = b64(aes(aes, params.toByteArray(), false)); b.addQueryParameter("params", enc); signMsg = md5(enc) + "|" + ts } else signMsg = md5("") + "|" + ts
        val req = Request.Builder().url(b.build()).headers(headers(aes, signMsg, token)).get().build()
        client.newCall(req).execute().use { r -> val raw = r.body?.string().orEmpty(); val text = if (r.header("encrypt-response")?.lowercase() == "true") String(aes(aes, Base64.decode(raw, Base64.DEFAULT), true)) else raw; val o = JSONObject(text); if (o.optInt("code", -1) != 200) throw IllegalStateException(o.optString("msg").ifBlank { "请求失败" }); return o }
    }

    fun captcha(): GqekCaptcha { val data = get("/captchaImage").optJSONObject("data") ?: throw IllegalStateException("验证码响应为空"); return GqekCaptcha(data.optString("uuid"), Base64.decode(data.optString("img"), Base64.DEFAULT)) }

    fun login(username: String, password: String, code: String, uuid: String): Pair<String, String> {
        val aes = newKey(); val ts = System.currentTimeMillis().toString(); fun q(s: String) = JSONObject.quote(s)
        val raw = "{\"username\":${q(username)},\"password\":${q(password)},\"code\":${q(code)},\"uuid\":${q(uuid)},\"schoolId\":\"10410\"}"
        val h = headers(aes, md5(raw) + "|" + ts).newBuilder().add("Content-Type", "application/json").build()
        val req = Request.Builder().url("$base/app/login").headers(h).post(b64(aes(aes, raw.toByteArray(), false)).toRequestBody("application/json".toMediaType())).build()
        client.newCall(req).execute().use { r -> val enc = r.body?.string().orEmpty(); val text = if (r.header("encrypt-response")?.lowercase() == "true") String(aes(aes, Base64.decode(enc, Base64.DEFAULT), true)) else enc; val o = JSONObject(text); if (o.optInt("code", -1) != 200) throw IllegalStateException(o.optString("msg").ifBlank { "登录失败" }); val data = o.getJSONObject("data"); val token = data.optString("token"); if (token.isBlank()) throw IllegalStateException("登录成功但未返回 token"); return token to userId(token) }
    }
    private fun userId(token: String): String = get("/getInfo", token = token).optJSONObject("data")?.optJSONObject("user")?.optString("userId") ?: throw IllegalStateException("未取得用户 ID")
    fun credits(token: String, uid: String): GqekSnapshot {
        val st = get("/system/recordDetails/statistics", "userId=$uid", token).optJSONArray("rows")?.optJSONObject(0) ?: JSONObject()
        val rows = get("/system/recordDetails/list", "userId=$uid&pageNum=1&pageSize=50", token).optJSONArray("rows") ?: org.json.JSONArray(); val list = mutableListOf<GqekRecord>()
        for (i in 0 until rows.length()) { val o = rows.optJSONObject(i) ?: continue; list += GqekRecord(o.optString("businessName"), o.optString("classifyName"), o.optString("getTime"), o.optString("classHour"), o.optString("creditHour"), o.optString("affirmDetail")) }
        return GqekSnapshot("", st.optString("classHourTotal", "0"), st.optString("creditHourTotal", "0"), st.optString("yearName"), list)
    }
}
