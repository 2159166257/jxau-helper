package com.qingmiao.jxau.data

import android.content.Context
import android.util.Base64
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class XxtWork(
    val id: String,
    val title: String,
    val course: String,
    val status: String,
    val remaining: String,
    val detailUrl: String,
) {
    val done: Boolean get() = status == "已完成"
    val pending: Boolean get() = !done
    val urgent: Boolean get() = pending && Regex("剩余(\\d+)小时(\\d+)分钟").find(remaining)?.let { it.groupValues[1].toIntOrNull()?.let { h -> h < 24 } ?: false } == true
}

/** 学习通手机号短信登录与作业只读接口；不提交、不修改任何作业。 */
class XuexitongApi(private val saved: String? = null) {
    private val jar = MemoryCookieJar(saved)
    private val client = OkHttpClient.Builder().cookieJar(jar).connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).build()
    private val ua = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/118.0.0.0 Mobile Safari/537.36"
    val cookies: String get() = jar.export()

    private fun enc(text: String): String {
        val key = "u2oh6Vu^HWe4_AES".toByteArray(Charsets.UTF_8)
        val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(key))
        return Base64.encodeToString(c.doFinal(text.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    fun loginPassword(account: String, password: String): Boolean {
        val form = FormBody.Builder().add("fid", "-1").add("uname", enc(account)).add("password", enc(password))
            .add("refer", "https%3A%2F%2Fi.chaoxing.com").add("t", "true").add("forbidotherlogin", "0")
            .add("validate", "").add("doubleFactorLogin", "0").add("independentId", "0").build()
        val req = Request.Builder().url("https://passport2.chaoxing.com/fanyalogin").header("User-Agent", ua).post(form).build()
        client.newCall(req).execute().use { r ->
            val o = runCatching { JSONObject(r.body?.string().orEmpty()) }.getOrNull() ?: return false
            return o.optBoolean("status", false)
        }
    }

    fun loginSms(phone: String, code: String): Boolean {
        val form = FormBody.Builder().add("fid", "-1").add("uname", phone).add("verCode", enc(code))
            .add("refer", "https%3A%2F%2Fi.chaoxing.com").add("doubleFactorLogin", "0").add("independentId", "0").build()
        val req = Request.Builder().url("https://passport2.chaoxing.com/fanyaloginbycode").header("User-Agent", ua).post(form).build()
        client.newCall(req).execute().use { r ->
            val o = runCatching { JSONObject(r.body?.string().orEmpty()) }.getOrNull() ?: return false
            return o.optBoolean("status", false)
        }
    }

    fun fetchWorks(): List<XxtWork> {
        val req = Request.Builder().url("https://mooc1-api.chaoxing.com/mooc-ans/work/stu-work")
            .header("User-Agent", ua).header("Referer", "https://mobilelearn.chaoxing.com/").build()
        client.newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (text.contains("/mlogin") || text.contains("passport2.chaoxing.com/login")) throw IllegalStateException("学习通登录已失效，请重新获取短信验证码")
            return parseWorks(text)
        }
    }

    companion object {
        private val ITEM = Regex("""<li\s+onclick="goTask\(this\);"\s+data="([^"]+)">(.*?)</li>""", RegexOption.DOT_MATCHES_ALL)
        private val TITLE = Regex("""<p[^>]*>(.*?)</p>""", RegexOption.DOT_MATCHES_ALL)
        private val SPAN = Regex("""<span[^>]*>(.*?)</span>""", RegexOption.DOT_MATCHES_ALL)
        private val HREF = Regex("""taskrefId=(\d+)""")
        fun parseWorks(html: String): List<XxtWork> = ITEM.findAll(html).mapNotNull { m ->
            val block = m.groupValues[2]; val title = TITLE.find(block)?.groupValues?.get(1)?.let(::clean) ?: return@mapNotNull null
            val spans = SPAN.findAll(block).map { clean(it.groupValues[1]) }.filter { it.isNotBlank() }.toList()
            val status = spans.firstOrNull { it in listOf("已完成", "待批阅", "未提交", "已过期") } ?: spans.getOrNull(0).orEmpty()
            val course = spans.firstOrNull { it.startsWith("《") }.orEmpty()
            val remaining = spans.firstOrNull { it.startsWith("剩余") }.orEmpty()
            val url = m.groupValues[1].replace("&amp;", "&")
            XxtWork(HREF.find(url)?.groupValues?.get(1) ?: title, title, course, status, remaining, url)
        }.distinctBy { it.title + it.course }.toList()
        private fun clean(raw: String): String = raw.replace(Regex("<[^>]+>"), "").replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").trim()
    }
}

class MemoryCookieJar(saved: String?) : CookieJar {
    private val store = mutableMapOf<String, Cookie>()
    init { if (!saved.isNullOrBlank()) runCatching { val o = JSONObject(saved); o.keys().forEach { k -> val v = o.optJSONObject(k) ?: return@forEach; store[k] = Cookie.Builder().domain(v.getString("domain")).name(k).value(v.getString("value")).path(v.optString("path", "/")).build() } } }
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) { cookies.forEach { store[it.name] = it } }
    override fun loadForRequest(url: HttpUrl): List<Cookie> = store.values.toList()
    fun export(): String { val o = JSONObject(); store.values.forEach { c -> val v = JSONObject().put("domain", c.domain).put("value", c.value).put("path", c.path); o.put(c.name, v) }; return o.toString() }
}

/** 学习通会话独立 AES-256-GCM 加密，不进入任何备份。 */
class XxtSecureStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("jiangnong_xxt_secure", Context.MODE_PRIVATE)
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }; (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance("AES", "AndroidKeyStore"); g.init(android.security.keystore.KeyGenParameterSpec.Builder(ALIAS, android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT).setBlockModes("GCM").setEncryptionPaddings("NoPadding").setKeySize(256).build()); return g.generateKey()
    }
    fun save(cookies: String) = runCatching { val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key()); val raw = c.iv + c.doFinal(cookies.toByteArray()); prefs.edit().putString(KEY, Base64.encodeToString(raw, Base64.NO_WRAP)).apply() }.let { }
    fun load(): String? = runCatching { val raw = Base64.decode(prefs.getString(KEY, null) ?: return null, Base64.NO_WRAP); val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, key(), javax.crypto.spec.GCMParameterSpec(128, raw.copyOfRange(0, 12))); String(c.doFinal(raw.copyOfRange(12, raw.size)), Charsets.UTF_8) }.getOrNull()
    fun clear() { prefs.edit().remove(KEY).apply() }
    companion object { private const val ALIAS = "jiangnong_xxt_session_key"; private const val KEY = "xxt_cookies_v1" }
}
