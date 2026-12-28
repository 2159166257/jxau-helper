package com.qingmiao.jxau.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URL
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit

/** 教务处公开栏目（免登录）。 */
data class JwcColumn(
    val slug: String,
    val label: String,
    val path: String,
    val page2Path: String? = null,
) {
    companion object {
        val DEFAULT_COLUMNS = listOf(
            JwcColumn("tzgg", "通知公告", "tzgg.htm", "tzgg/26.htm"),
            JwcColumn("jwxw", "教务新闻", "jwxw.htm", "jwxw/26.htm"),
            JwcColumn("bgs", "办公室", "list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1111", "list.jsp?totalpage=4&PAGENUM=2&urltype=tree.TreeTempUrl&wbtreeid=1111"),
            JwcColumn("jxyx", "教学运行", "list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1121", "list.jsp?totalpage=4&PAGENUM=2&urltype=tree.TreeTempUrl&wbtreeid=1121"),
            JwcColumn("xjgl", "学籍管理", "list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1131", "list.jsp?totalpage=4&PAGENUM=2&urltype=tree.TreeTempUrl&wbtreeid=1131"),
            JwcColumn("sjgl", "实践管理", "list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1141", "list.jsp?totalpage=4&PAGENUM=2&urltype=tree.TreeTempUrl&wbtreeid=1141"),
            JwcColumn("jsgl", "教室管理", "list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1151", "list.jsp?totalpage=4&PAGENUM=2&urltype=tree.TreeTempUrl&wbtreeid=1151"),
            JwcColumn("jcgl", "教材管理", "list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1161", "list.jsp?totalpage=4&PAGENUM=2&urltype=tree.TreeTempUrl&wbtreeid=1161"),
            JwcColumn("jxyj", "教学研究", "list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1171", "list.jsp?totalpage=4&PAGENUM=2&urltype=tree.TreeTempUrl&wbtreeid=1171"),
            JwcColumn("jyjs", "教育技术", "list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1181", "list.jsp?totalpage=4&PAGENUM=2&urltype=tree.TreeTempUrl&wbtreeid=1181"),
        )
        val WBTREE_LABELS = mapOf(
            "1111" to "办公室", "1121" to "教学运行", "1131" to "学籍管理", "1141" to "实践管理",
            "1151" to "教室管理", "1161" to "教材管理", "1171" to "教学研究", "1181" to "教育技术",
        )
    }
}

data class JwcNotice(
    val id: String,
    val title: String,
    val category: String,
    val categorySlug: String,
    val url: String,
    val publishedAt: String,
    val read: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("category", category)
        .put("categorySlug", categorySlug)
        .put("url", url)
        .put("publishedAt", publishedAt)
        .put("read", read)

    companion object {
        fun fromJson(o: JSONObject) = JwcNotice(
            id = o.optString("id"),
            title = o.optString("title"),
            category = o.optString("category", "通知公告"),
            categorySlug = o.optString("categorySlug", "tzgg"),
            url = o.optString("url"),
            publishedAt = o.optString("publishedAt"),
            read = o.optBoolean("read", false),
        )
    }
}

data class JwcAttachment(val name: String, val url: String)

data class JwcNoticeDetail(
    val content: String,
    val attachments: List<JwcAttachment> = emptyList(),
)

/** 纯 Kotlin HTML 解析器：兼容教务官网维普期刊网-style 的 news_title / news_date 模板。 */
object JwcNoticeParser {
    private val liRegex = Regex("""<li[^>]*class\s*=\s*["'][^"']*\bnews\b[^"']*["'][^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
    private val hrefRegex = Regex("""<a\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
    private val titleAttrRegex = Regex("""title\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    private val titleDivRegex = Regex("""<div[^>]*class\s*=\s*["'][^"']*news_title[^"']*["'][^>]*>([\s\S]*?)</div>""", RegexOption.IGNORE_CASE)
    private val dayRegex = Regex("""<span[^>]*class\s*=\s*["'][^"']*day[^"']*["'][^>]*>\s*(\d{1,2})\s*</span>""", RegexOption.IGNORE_CASE)
    private val yearRegex = Regex("""<span[^>]*class\s*=\s*["'][^"']*year[^"']*["'][^>]*>\s*(\d{4})\.(\d{1,2})\s*</span>""", RegexOption.IGNORE_CASE)
    private val fullDateRegex = Regex("""(\d{4})[-./](\d{1,2})[-./](\d{1,2})""")
    private val wbnewsRegex = Regex("""[?&]wbnewsid=(\d+)""")
    private val infoIdRegex = Regex("""(?:^|/)info/\d+/(\d+)\.htm""")
    private val wbtreeRegex = Regex("""[?&]wbtreeid=(\d+)""")
    private val scriptStyleRegex = Regex("""<(script|style)\b[^>]*>[\s\S]*?</\1>""", RegexOption.IGNORE_CASE)
    private val tagRegex = Regex("""<[^>]+>""")
    private val brRegex = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
    private val blockEndRegex = Regex("""</(p|div|li|tr|h\d)>""", RegexOption.IGNORE_CASE)
    private val anchorRegex = Regex("""<a\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)

    fun decodeEntities(raw: String): String {
        var s = raw
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&ldquo;", "“")
            .replace("&rdquo;", "”")
        val numeric = Regex("""&#(\d{1,5});""")
        s = numeric.replace(s) { m -> m.groupValues[1].toIntOrNull()?.let { runCatching { it.toChar().toString() }.getOrNull() } ?: m.value }
        return s
    }

    fun cleanText(raw: String): String =
        decodeEntities(tagRegex.replace(raw, "")).replace(Regex("""\s+"""), " ").trim()

    fun resolveUrl(href: String, baseUrl: String): String {
        val h = href.trim().replace("&amp;", "&")
        if (h.startsWith("http://", true) || h.startsWith("https://", true)) return h
        // OkHttp HttpUrl.resolve 遵循 RFC 3986，正确处理 ../info/1021/xxx.htm 相对上级目录
        runCatching { baseUrl.toHttpUrl().resolve(h)?.toString() }.getOrNull()?.let { return it }
        val parsed = runCatching { URL(baseUrl) }.getOrNull() ?: return h
        val origin = "${parsed.protocol}://${parsed.host}"
        return if (h.startsWith("/")) origin + h else URI(baseUrl).resolve(h).toString()
    }

    fun parseList(html: String, defaultCategoryLabel: String, baseUrl: String = "https://jwc.jxau.edu.cn/"): List<JwcNotice> {
        val result = LinkedHashMap<String, JwcNotice>()
        for (m in liRegex.findAll(html)) {
            val block = m.groupValues[1]
            val aMatch = hrefRegex.find(block) ?: continue
            val href = aMatch.groupValues[1]
            if (href.contains("javascript:", true) || href.startsWith("#")) continue
            val title = titleAttrRegex.find(block)?.groupValues?.get(1)?.let(::cleanText)?.takeIf { it.isNotBlank() }
                ?: titleDivRegex.find(block)?.groupValues?.get(1)?.let(::cleanText).orEmpty()
            if (title.isBlank()) continue
            val treeId = wbtreeRegex.find(href)?.groupValues?.get(1)
            val label = JwcColumn.WBTREE_LABELS[treeId] ?: defaultCategoryLabel
            val day = dayRegex.find(block)?.groupValues?.get(1)?.toIntOrNull()
            val ym = yearRegex.find(block)
            val published = if (day != null && ym != null) {
                val month = ym.groupValues[2].toIntOrNull() ?: 1
                runCatching { "%04d-%02d-%02d".format(ym.groupValues[1].toInt(), month, day) }.getOrDefault("")
            } else {
                fullDateRegex.find(block)?.let {
                    "%04d-%02d-%02d".format(it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toInt())
                } ?: ""
            }
            val id = wbnewsRegex.find(href)?.groupValues?.get(1)
                ?: infoIdRegex.find(href)?.groupValues?.get(1)
                ?: "u_${href.hashCode().toUInt().toString(16)}"
            if (!result.containsKey(id)) {
                result[id] = JwcNotice(
                    id = id,
                    title = title,
                    category = label,
                    categorySlug = treeId ?: defaultCategoryLabel,
                    url = resolveUrl(href, baseUrl),
                    publishedAt = published,
                )
            }
        }
        return result.values.sortedWith(compareByDescending<JwcNotice> { it.publishedAt }.thenByDescending { it.id.toLongOrNull() ?: 0L })
    }

    private fun extractOuterDiv(html: String, markerIndex: Int): String? {
        if (markerIndex < 0) return null
        val start = html.lastIndexOf("<div", markerIndex, ignoreCase = true)
        if (start < 0) return null
        val tokenRegex = Regex("""<div\b|</div\s*>""", RegexOption.IGNORE_CASE)
        var depth = 0
        for (t in tokenRegex.findAll(html, start)) {
            if (t.value.startsWith("</", ignoreCase = true)) {
                depth--
                if (depth == 0) return html.substring(start, t.range.last + 1)
            } else {
                depth++
            }
        }
        return null
    }

    fun parseDetail(html: String, baseUrl: String = "https://jwc.jxau.edu.cn"): JwcNoticeDetail {
        val clean = scriptStyleRegex.replace(html, "")
        val marker = listOf("id='vsb_content'", "id=\"vsb_content\"", "class='v_news_content'", "class=\"v_news_content\"", "class='wp_articlecontent'", "class=\"wp_articlecontent\"")
            .map { clean.indexOf(it, ignoreCase = true) }
            .firstOrNull { it >= 0 } ?: -1
        val outer = extractOuterDiv(clean, marker) ?: run {
            val bodyStart = clean.indexOf("<body", ignoreCase = true)
            if (bodyStart >= 0) clean.substring(bodyStart) else clean
        }
        val attachments = mutableListOf<JwcAttachment>()
        for (a in anchorRegex.findAll(outer)) {
            val href = a.groupValues[1]
            val text = cleanText(a.groupValues[2])
            val isFile = Regex("""(__local|download\.jsp|DownloadAttachUrl|wbfileid=|\.pdf(\?|$)|\.docx?(\?|$)|\.xlsx?(\?|$)|\.zip(\?|$)|\.rar(\?|$))""", RegexOption.IGNORE_CASE).containsMatchIn(href)
            if (href.startsWith("javascript:", true) || href.startsWith("#")) continue
            if (isFile || text.contains("附件")) {
                val name = text.ifBlank { href.substringAfterLast('/') }
                if (attachments.none { it.url == resolveUrl(href, baseUrl) }) {
                    attachments += JwcAttachment(name.take(120), resolveUrl(href, baseUrl))
                }
            }
        }
        val text = decodeEntities(
            tagRegex.replace(
                blockEndRegex.replace(
                    brRegex.replace(outer, "\n"),
                    "\n",
                ),
                "",
            ),
        )
            .lines()
            .map { it.replace(Regex("""[ \t\u00A0]+"""), " ").trim() }
            .filter { it.isNotEmpty() && !it.startsWith("document.") && !it.contains("_showDynClicks") }
            .joinToString("\n")
            .take(20000)
        return JwcNoticeDetail(content = text, attachments = attachments.take(12))
    }
}

class JwcNoticeApi(
    private val baseUrl: String = "https://jwc.jxau.edu.cn",
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    private fun getHtml(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Linux; Android 14) JNHelper/2.19").get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("教务处网页返回 HTTP ${resp.code}")
            val bytes = resp.body?.bytes() ?: ByteArray(0)
            val head = bytes.take(2048).toByteArray().toString(Charsets.ISO_8859_1)
            val charsetName = Regex("""charset\s*=\s*["']?([\w-]+)""", RegexOption.IGNORE_CASE).find(head)?.groupValues?.get(1)
            val cs = runCatching { if (charsetName != null) Charset.forName(charsetName) else Charsets.UTF_8 }.getOrDefault(Charsets.UTF_8)
            return bytes.toString(cs)
        }
    }

    suspend fun fetchNotices(): List<JwcNotice> = coroutineScope {
        val deferred = JwcColumn.DEFAULT_COLUMNS.map { col ->
            async(Dispatchers.IO) {
                runCatching {
                    val html = getHtml(resolveListUrl(col.path))
                    JwcNoticeParser.parseList(html, col.label, resolveListUrl(col.path))
                }.getOrDefault(emptyList()) + if (col.page2Path != null) {
                    runCatching {
                        val html2 = getHtml(resolveListUrl(col.page2Path!!))
                        JwcNoticeParser.parseList(html2, col.label, resolveListUrl(col.page2Path!!))
                    }.getOrDefault(emptyList())
                } else emptyList()
            }
        }
        val all = deferred.flatMap { it.await() }
        if (all.isEmpty()) throw IllegalStateException("教务处通知暂时无法获取，请稍后重试")
        all.distinctBy { it.id }
            .sortedWith(compareByDescending<JwcNotice> { it.publishedAt }.thenByDescending { it.id.toLongOrNull() ?: 0L })
            .take(260)
    }

    private fun resolveListUrl(path: String): String =
        if (path.startsWith("http", true)) path else baseUrl.trimEnd('/') + "/" + path.trimStart('/')

    suspend fun fetchDetail(url: String): JwcNoticeDetail = withContext(Dispatchers.IO) {
        val host = runCatching { URL(url).host.lowercase() }.getOrDefault("")
        if (!host.endsWith("jxau.edu.cn")) throw IllegalArgumentException("仅支持查看江农官方网页详情")
        JwcNoticeParser.parseDetail(getHtml(url), url)
    }
}

/** 纯函数订阅判定：首次运行只建立基线不推送；之后仅对未见过的新通知按关键词匹配。 */
object JwcSubscriptionEngine {
    val DEFAULT_KEYWORDS = listOf("选课", "考试", "四六级", "补考", "缓考", "放假", "调课", "停课", "毕业", "实践", "重修", "教材")
    val RECOMMENDED_POOL = listOf("选课", "考试", "四六级", "补考", "缓考", "放假", "调课", "停课", "毕业", "实践", "重修", "教材", "奖学金", "推免", "竞赛", "教室", "校历", "成绩", "答辩", "实习")

    data class PollDecision(
        val knownIds: List<String>,
        val initialized: Boolean,
        val toNotify: List<JwcNotice>,
    )

    fun decide(
        fetched: List<JwcNotice>,
        previousKnown: Collection<String>,
        initialized: Boolean,
        keywords: List<String>,
        notifyAll: Boolean = false,
    ): PollDecision {
        val known = previousKnown.toMutableSet()
        val fresh = fetched.filter { it.id !in known }
        val matched = if (!initialized) {
            emptyList()
        } else {
            fresh.filter { n -> notifyAll || keywords.isEmpty() || keywords.any { kw -> kw.isNotBlank() && n.title.contains(kw.trim(), ignoreCase = true) } }
        }
        fetched.forEach { known.add(it.id) }
        return PollDecision(knownIds = known.toList().takeLast(800), initialized = true, toNotify = matched.sortedByDescending { it.publishedAt })
    }
}

class JwcNoticeStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("jxau_jwc_notices", Context.MODE_PRIVATE)

    var subscribeEnabled: Boolean
        get() = prefs.getBoolean("subscribe_enabled", true)
        set(v) { prefs.edit().putBoolean("subscribe_enabled", v).apply() }

    var notifyAll: Boolean
        get() = prefs.getBoolean("notify_all", false)
        set(v) { prefs.edit().putBoolean("notify_all", v).apply() }

    fun keywords(): List<String> {
        val raw = prefs.getString("keywords", null) ?: return JwcSubscriptionEngine.DEFAULT_KEYWORDS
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
            .sortedWith(compareBy<JwcNotice> { it.read }.thenByDescending { it.publishedAt }.thenByDescending { it.id.toLongOrNull() ?: 0L })
    }

    fun saveNotices(list: List<JwcNotice>) {
        val read = prefs.getStringSet("read_ids", emptySet()).orEmpty()
        val arr = JSONArray()
        list.take(260).forEach { arr.put(it.copy(read = it.id in read).toJson()) }
        prefs.edit().putString("cached", arr.toString()).apply()
    }

    fun markRead(id: String, read: Boolean = true) {
        val set = prefs.getStringSet("read_ids", emptySet()).orEmpty().toMutableSet()
        if (read) set += id else set -= id
        prefs.edit().putStringSet("read_ids", set.toList().takeLast(600).toSet()).apply()
    }

    fun markAllRead() {
        val set = prefs.getStringSet("read_ids", emptySet()).orEmpty() + cached().map { it.id }
        prefs.edit().putStringSet("read_ids", set.toList().takeLast(600).toSet()).apply()
    }

    fun detailCache(url: String): JwcNoticeDetail? {
        val obj = runCatching { JSONObject(prefs.getString("details", "{}")) }.getOrDefault(JSONObject())
        val key = url.hashCode().toString()
        val cached = obj.optJSONObject(key) ?: return null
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
        val key = url.hashCode().toString()
        val atts = JSONArray().also { a -> detail.attachments.forEach { a.put(JSONObject().put("name", it.name).put("url", it.url)) } }
        obj.put(key, JSONObject().put("content", detail.content).put("attachments", atts))
        while (obj.length() > 60) obj.remove(obj.keys().next())
        prefs.edit().putString("details", obj.toString()).apply()
    }

    /** 更新缓存并返回本次应推送的通知（纯增量）。 */
    fun ingest(fetched: List<JwcNotice>): List<JwcNotice> {
        val prevKnown = prefs.getStringSet("known_ids", emptySet()).orEmpty()
        val init = prefs.getBoolean("baseline_initialized", false)
        val decision = JwcSubscriptionEngine.decide(fetched, prevKnown, init, keywords(), notifyAll)
        prefs.edit()
            .putStringSet("known_ids", decision.knownIds.toSet())
            .putBoolean("baseline_initialized", decision.initialized)
            .apply()
        saveNotices(fetched)
        return decision.toNotify
    }

    fun lastSyncAt(): Long = prefs.getLong("last_sync", 0L)
    fun recordSync(now: Long = System.currentTimeMillis()) = prefs.edit().putLong("last_sync", now).apply()

    companion object {
        const val WORK_NAME = "jxau_jwc_subscribe"
        const val WORK_NAME_ONCE = "jxau_jwc_subscribe_once"
    }
}

class JwcNoticeWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val store = JwcNoticeStore(context)
        if (!store.subscribeEnabled) return Result.success()
        val settings = runCatching { LocalStore(context).load()?.settings }.getOrNull() ?: AppSettings()
        if ("jwc" !in settings.alertKinds) return Result.success()
        return try {
            val fetched = JwcNoticeApi().fetchNotices()
            val matched = store.ingest(fetched)
            store.recordSync()
            val alerts = matched.take(3).map { n ->
                CampusAlert(
                    id = "jwc:${n.id}",
                    kind = "jwc",
                    title = "教务处 · ${n.category}",
                    body = n.title,
                    route = "jwc?notice=${n.id}",
                    priority = 3,
                )
            }
            NotificationCenter(context).postAlerts(alerts, System.currentTimeMillis(), settings)
            Result.success()
        } catch (e: Exception) {
            CrashLogBuffer.record("WARN", "JwcNoticeWorker", e)
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }
}

fun scheduleJwcSubscription(context: Context) {
    runCatching {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val periodic = PeriodicWorkRequestBuilder<JwcNoticeWorker>(3, TimeUnit.HOURS, 30, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            JwcNoticeStore.WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, periodic,
        )
        val once = OneTimeWorkRequestBuilder<JwcNoticeWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            JwcNoticeStore.WORK_NAME_ONCE, ExistingWorkPolicy.KEEP, once,
        )
    }
}
