package com.qingmiao.jxau.data

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit

/**
 * 江西农业大学军事体育部（junti.jxau.edu.cn）公开通知与体测栏目聚合与订阅。
 * 实测列表项结构：<li id="line_u6_0"><span>2023/05/09</span><a href="../info/1441/4759.htm">体质测试免测申请表</a></li>
 * 详情正文与教务处同为维普/网站建设系统模板（vsb_content / v_news_content），可直接复用 JwcNoticeParser.parseDetail。
 */
data class SportsColumn(val slug: String, val label: String, val url: String) {
    companion object {
        val DEFAULT_COLUMNS = listOf(
            SportsColumn("tc", "体测通知与政策", "https://junti.jxau.edu.cn/tcgz/tcgz1.htm"),
            SportsColumn("jsjh", "竞赛计划", "https://junti.jxau.edu.cn/jsgz/jsjh.htm"),
            SportsColumn("ssyw", "赛事要闻", "https://junti.jxau.edu.cn/jsgz/ssyw.htm"),
            SportsColumn("cghd", "场馆活动", "https://junti.jxau.edu.cn/cggz/cghd.htm"),
        )
    }
}

object SportsNoticeParser {
    private val liRegex = Regex("""(?is)<li\b[^>]*\bid\s*=\s*["']line_u\d+_\d+["'][^>]*>(.*?)</li>""")
    private val spanDateRegex = Regex("""(?is)<span[^>]*>\s*(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})\s*</span>""")
    private val anchorRegex = Regex("""(?is)<a\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""")
    private val titleAttrRegex = Regex("""(?is)\btitle\s*=\s*["']([^"']+)["']""")
    private val infoIdRegex = Regex("""/info/(\d+)/(\d+)\.htm""")
    private val wbnewsRegex = Regex("""[?&]wbnewsid=(\d+)""")

    fun normalizeDate(rawY: String, rawM: String, rawD: String): String {
        val y = rawY.toIntOrNull() ?: return ""
        val m = rawM.toIntOrNull() ?: return ""
        val d = rawD.toIntOrNull() ?: return ""
        if (m !in 1..12 || d !in 1..31) return ""
        return "%04d-%02d-%02d".format(y, m, d)
    }

    fun parseList(html: String, columnLabel: String, categorySlug: String, baseUrl: String): List<JwcNotice> {
        val baseForResolve = if (baseUrl.endsWith('/')) baseUrl else baseUrl
        val out = LinkedHashMap<String, JwcNotice>()
        for (m in liRegex.findAll(html)) {
            val inner = m.groupValues[1]
            val a = anchorRegex.find(inner) ?: continue
            val href = a.groupValues[1].trim()
            if (href.isBlank() || href == "#" || href.startsWith("javascript:", true)) continue
            val fullUrl = runCatching { JwcNoticeParser.resolveUrl(href, baseForResolve) }.getOrDefault(href)
            if (fullUrl.isBlank() || fullUrl.startsWith("javascript:", true)) continue
            val infoMatch = infoIdRegex.find(fullUrl)
            val wbMatch = wbnewsRegex.find(fullUrl)
            val id = when {
                infoMatch != null -> "sport_${infoMatch.groupValues[2]}"
                wbMatch != null -> "sport_${wbMatch.groupValues[1]}"
                else -> "sport_url_${fullUrl.hashCode().toUInt().toString(16)}"
            }
            val attrTitle = titleAttrRegex.find(a.value)?.groupValues?.get(1).orEmpty()
            val rawTitle = attrTitle.ifBlank { a.groupValues[2] }
            val title = JwcNoticeParser.cleanText(rawTitle)
            if (title.isBlank() || title == "更多" || title.length < 3) continue
            val dateMatch = spanDateRegex.find(inner)
            val dateText = if (dateMatch != null) {
                normalizeDate(dateMatch.groupValues[1], dateMatch.groupValues[2], dateMatch.groupValues[3])
            } else {
                val anyDate = Regex("""(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})""").find(inner)
                if (anyDate != null) normalizeDate(anyDate.groupValues[1], anyDate.groupValues[2], anyDate.groupValues[3]) else ""
            }
            if (!out.containsKey(id)) {
                out[id] = JwcNotice(
                    id = id,
                    title = title,
                    category = columnLabel,
                    categorySlug = categorySlug,
                    url = fullUrl,
                    publishedAt = dateText,
                    read = false,
                )
            }
        }
        return out.values.sortedByDescending { it.publishedAt }
    }
}

class SportsNoticeApi(
    private val baseColumns: List<SportsColumn> = SportsColumn.DEFAULT_COLUMNS,
    private val client: OkHttpClient = OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(18, TimeUnit.SECONDS).retryOnConnectionFailure(true).build(),
) {
    private suspend fun getHtml(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Linux; Android 14) Chrome/120.0 JiangnongHelper").build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
            val bytes = r.body?.bytes() ?: throw IllegalStateException("空响应")
            val ct = r.header("Content-Type").orEmpty()
            val metaCharset = Regex("""(?i)charset=["']?([a-z0-9-]+)""").find(bytes.copyOf(bytes.size.coerceAtMost(2048)).toString(Charsets.ISO_8859_1))?.groupValues?.get(1)
            val cs = runCatching { Charset.forName(metaCharset ?: if (ct.contains("gb", true)) "GBK" else "UTF-8") }.getOrDefault(Charsets.UTF_8)
            String(bytes, cs)
        }
    }

    suspend fun fetchNotices(): List<JwcNotice> = coroutineScope {
        val deferred = baseColumns.map { col ->
            async {
                runCatching {
                    val html = getHtml(col.url)
                    SportsNoticeParser.parseList(html, col.label, col.slug, col.url)
                }.getOrDefault(emptyList())
            }
        }
        deferred.awaitAll().flatten().distinctBy { it.id }.sortedByDescending { it.publishedAt }
    }

    suspend fun fetchDetail(url: String): JwcNoticeDetail = JwcNoticeApi().fetchDetail(url)
}

/** 纯 Kotlin 订阅决策包装：复用教务处订阅引擎保证首次只建基线不轰炸旧闻。 */
object SportsSubscriptionEngine {
    val DEFAULT_KEYWORDS = listOf("体测", "体质", "健康测试", "运动会", "体育", "竞赛", "报名", "免测", "缓测", "补测", "成绩", "阳光体育", "长跑")
    val RECOMMENDED_POOL = DEFAULT_KEYWORDS + listOf("比赛", "田径", "篮球", "足球", "场馆", "开放", "联赛", "选拔", "运动会")

    fun decide(fetched: List<JwcNotice>, previousKnown: Collection<String>, initialized: Boolean, keywords: List<String>, notifyAll: Boolean = false): JwcSubscriptionEngine.PollDecision =
        JwcSubscriptionEngine.decide(fetched, previousKnown, initialized, keywords, notifyAll)
}

class SportsNoticeStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var subscribeEnabled: Boolean
        get() = prefs.getBoolean("subscribe_enabled", false)
        set(v) { prefs.edit().putBoolean("subscribe_enabled", v).apply() }

    var notifyAll: Boolean
        get() = prefs.getBoolean("notify_all", false)
        set(v) { prefs.edit().putBoolean("notify_all", v).apply() }

    fun keywords(): List<String> {
        val raw = prefs.getString("keywords", null) ?: return SportsSubscriptionEngine.DEFAULT_KEYWORDS
        return raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(30)
    }

    fun saveKeywords(list: List<String>) {
        prefs.edit().putString("keywords", list.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(30).joinToString("\n")).apply()
    }

    fun cached(): List<JwcNotice> {
        val arr = runCatching { JSONArray(prefs.getString("cached", "[]")) }.getOrDefault(JSONArray())
        val read = prefs.getStringSet("read_ids", emptySet()).orEmpty()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(JwcNotice::fromJson) }
            .map { if (it.id in read) it.copy(read = true) else it }
            .sortedWith(compareBy<JwcNotice> { it.read }.thenByDescending { it.publishedAt })
    }

    fun saveNotices(list: List<JwcNotice>) {
        val read = prefs.getStringSet("read_ids", emptySet()).orEmpty()
        val arr = JSONArray()
        list.take(200).forEach { arr.put(it.copy(read = it.id in read).toJson()) }
        prefs.edit().putString("cached", arr.toString()).apply()
    }

    fun ingest(fetched: List<JwcNotice>): List<JwcNotice> {
        val prevKnown = prefs.getStringSet("known_ids", emptySet()).orEmpty()
        val init = prefs.getBoolean("baseline_initialized", false)
        val decision = SportsSubscriptionEngine.decide(fetched, prevKnown, init, keywords(), notifyAll)
        val merged = (fetched + cached()).distinctBy { it.id }.take(200)
        saveNotices(merged)
        prefs.edit()
            .putStringSet("known_ids", decision.knownIds.toSet())
            .putBoolean("baseline_initialized", true)
            .apply()
        return decision.toNotify
    }

    fun markRead(id: String, read: Boolean = true) {
        val set = prefs.getStringSet("read_ids", emptySet()).orEmpty().toMutableSet()
        if (read) set += id else set -= id
        prefs.edit().putStringSet("read_ids", set.toList().takeLast(500).toSet()).apply()
    }

    fun markAllRead() {
        val set = prefs.getStringSet("read_ids", emptySet()).orEmpty() + cached().map { it.id }
        prefs.edit().putStringSet("read_ids", set.toList().takeLast(500).toSet()).apply()
    }

    fun detailCache(url: String): JwcNoticeDetail? {
        val obj = runCatching { JSONObject(prefs.getString("details", "{}")) }.getOrDefault(JSONObject())
        val cached = obj.optJSONObject(url.hashCode().toString()) ?: return null
        val c = cached.optString("content")
        if (c.isBlank()) return null
        val atts = mutableListOf<JwcAttachment>()
        cached.optJSONArray("attachments")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                atts += JwcAttachment(o.optString("name"), o.optString("url"))
            }
        }
        return JwcNoticeDetail(c, atts)
    }

    fun saveDetail(url: String, detail: JwcNoticeDetail) {
        val obj = runCatching { JSONObject(prefs.getString("details", "{}")) }.getOrDefault(JSONObject())
        val atts = JSONArray().also { a -> detail.attachments.forEach { a.put(JSONObject().put("name", it.name).put("url", it.url)) } }
        obj.put(url.hashCode().toString(), JSONObject().put("content", detail.content).put("attachments", atts))
        while (obj.length() > 50) obj.remove(obj.keys().next())
        prefs.edit().putString("details", obj.toString()).apply()
    }

    fun lastSyncAt(): Long = prefs.getLong("last_sync", 0L)
    fun recordSync(ts: Long = System.currentTimeMillis()) { prefs.edit().putLong("last_sync", ts).apply() }

    companion object {
        const val PREFS_NAME = "jxau_sports_notices"
        const val WORK_NAME = "jxau_sports_notice_poll"
    }
}

fun scheduleSportsSubscription(context: Context) {
    val store = SportsNoticeStore(context)
    val wm = WorkManager.getInstance(context.applicationContext)
    if (!store.subscribeEnabled) {
        wm.cancelUniqueWork(SportsNoticeStore.WORK_NAME)
        return
    }
    val req = PeriodicWorkRequestBuilder<SportsNoticeWorker>(3, TimeUnit.HOURS).build()
    wm.enqueueUniquePeriodicWork(SportsNoticeStore.WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
}

class SportsNoticeWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val store = SportsNoticeStore(applicationContext)
        if (!store.subscribeEnabled) return Result.success()
        return runCatching {
            val fetched = SportsNoticeApi().fetchNotices()
            val matched = store.ingest(fetched)
            store.recordSync()
            val current = LocalStore(applicationContext).load()
            val settings = current?.settings ?: AppSettings()
            val alerts = matched.take(3).map { n ->
                CampusAlert(
                    id = "sport_sub:${n.id}",
                    kind = "sport",
                    title = "体育部 · ${n.category}",
                    body = n.title,
                    route = "sports_notice?notice=${n.id}",
                    priority = 3,
                )
            }
            NotificationCenter(applicationContext).postAlerts(alerts, System.currentTimeMillis(), settings)
            Result.success()
        }.getOrElse { Result.retry() }
    }
}
