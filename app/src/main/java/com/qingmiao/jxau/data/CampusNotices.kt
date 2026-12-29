package com.qingmiao.jxau.data

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.CoroutineWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 江农学生资助管理中心官方通知订阅（zizhu.jxau.edu.cn，维普站点）。
 * 另附招生就业服务网等官方直达入口；就业网公告由前端动态渲染，这里仅提供官网入口不抓取。
 */
data class CampusNotice(val id: String, val title: String, val category: String, val url: String, val publishedAt: String, val read: Boolean = false) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("title", title).put("category", category).put("url", url).put("publishedAt", publishedAt).put("read", read)
    companion object {
        fun fromJson(o: JSONObject) = CampusNotice(
            id = o.optString("id"), title = o.optString("title"), category = o.optString("category"),
            url = o.optString("url"), publishedAt = o.optString("publishedAt"), read = o.optBoolean("read", false),
        )
    }
}

data class CampusNoticeDetail(val content: String, val attachments: List<JwcAttachment> = emptyList())

object CampusNoticeSources {
    const val BASE = "https://zizhu.jxau.edu.cn/"
    val LIST_PAGES: List<Pair<String, String>> = listOf(
        "资助通知" to "https://zizhu.jxau.edu.cn/jqtz.htm",
        "公示公告" to "https://zizhu.jxau.edu.cn/gsgg.htm",
        "工作动态" to "https://zizhu.jxau.edu.cn/gzdt.htm",
        "资助政策" to "https://zizhu.jxau.edu.cn/zzzc.htm",
    )
    val QUICK_LINKS: List<Pair<String, String>> = listOf(
        "毕业生就业信息网" to CampusGuide.JOBS,
        "学生资助管理中心" to CampusGuide.ZIZHU,
        "国际交流处" to CampusGuide.INTERNATIONAL,
        "档案馆" to CampusGuide.ARCHIVE,
    )
}

object CampusNoticeParser {
    private val anchorRegex = Regex("""(?is)<a\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""")
    private val infoRegex = Regex("""info/(\d+)/(\d+)\.htm""")
    private val liRegex = Regex("""(?is)<li\b[^>]*>.*?</li>""")
    private val dateRegex = Regex("""(\d{4})[-/.年](\d{1,2})[-/.月](\d{1,2})""")

    fun parseList(html: String, category: String, baseUrl: String = CampusNoticeSources.BASE): List<CampusNotice> {
        val out = LinkedHashMap<String, CampusNotice>()
        // 使用 li 分块以获取发布日期；回退到全局 anchor。
        val blocks = liRegex.findAll(html).map { it.value }.toList().ifEmpty { listOf(html) }
        for (block in blocks) {
            val a = anchorRegex.find(block) ?: continue
            val href = a.groupValues[1].trim()
            if (!infoRegex.containsMatchIn(href)) continue
            val m = infoRegex.find(href)!!
            val title = JwcNoticeParser.cleanText(a.groupValues[2]).ifBlank {
                Regex("""title\s*=\s*["']([^"']+)["']""").find(a.value)?.groupValues?.get(1).orEmpty()
            }
            if (title.length < 3 || title == "更多") continue
            val d = dateRegex.find(block)
            val date = if (d != null) {
                "%04d-%02d-%02d".format(d.groupValues[1].toIntOrNull() ?: 0, d.groupValues[2].toIntOrNull() ?: 0, d.groupValues[3].toIntOrNull() ?: 0)
            } else ""
            val id = "zizhu_${m.groupValues[2]}"
            if (id !in out) {
                out[id] = CampusNotice(id, title.take(120), category, JwcNoticeParser.resolveUrl(href, baseUrl), date)
            }
        }
        return out.values.sortedWith(compareByDescending<CampusNotice> { it.publishedAt }.thenByDescending { it.id.substringAfterLast('_').toLongOrNull() ?: 0L })
    }

    fun parseDetail(html: String, baseUrl: String): CampusNoticeDetail {
        val d = JwcNoticeParser.parseDetail(html, baseUrl)
        return CampusNoticeDetail(d.content, d.attachments)
    }
}

object CampusNoticeFetcher {
    private val client = OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(18, TimeUnit.SECONDS).build()

    private fun getText(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36").build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            val body = r.body?.bytes() ?: ByteArray(0)
            val ct = r.header("Content-Type").orEmpty().lowercase()
            val charset = when {
                ct.contains("gb2312") || ct.contains("gbk") -> charset("GB18030")
                else -> runCatching { charset("UTF-8") }.getOrDefault(Charsets.UTF_8)
            }
            return String(body, charset)
        }
    }

    fun fetchAll(): List<CampusNotice> {
        val result = LinkedHashMap<String, CampusNotice>()
        for ((cat, url) in CampusNoticeSources.LIST_PAGES) {
            runCatching { getText(url) }.getOrNull()?.let { html ->
                CampusNoticeParser.parseList(html, cat, url).forEach { if (it.id !in result) result[it.id] = it }
            }
        }
        return result.values.sortedWith(compareByDescending<CampusNotice> { it.publishedAt }.thenByDescending { it.id.substringAfterLast('_').toLongOrNull() ?: 0L })
    }

    fun fetchDetail(url: String): CampusNoticeDetail {
        return CampusNoticeParser.parseDetail(getText(url), url)
    }
}

class CampusNoticeStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun items(): List<CampusNotice> {
        val arr = runCatching { JSONArray(prefs.getString("items", "[]")) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { runCatching { CampusNotice.fromJson(it) }.getOrNull() } }
    }

    fun lastSync(): Long = prefs.getLong("last_sync", 0L)
    fun seenIds(): Set<String> = prefs.getStringSet("seen", emptySet())?.toSet() ?: emptySet()
    fun markAllSeen(ids: Set<String>) = prefs.edit().putStringSet("seen", ids).apply()
    fun markRead(id: String): List<CampusNotice> {
        val next = items().map { if (it.id == id) it.copy(read = true) else it }
        save(next)
        return next
    }
    fun save(list: List<CampusNotice>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("items", arr.toString()).putLong("last_sync", System.currentTimeMillis()).apply()
    }

    companion object {
        const val PREF = "campus_notices_v224"
    }
}

class CampusNoticeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val store = CampusNoticeStore(applicationContext)
            val fetched = CampusNoticeFetcher.fetchAll()
            if (fetched.isEmpty()) return@withContext Result.retry()
            val oldSeen = store.seenIds()
            val firstRun = oldSeen.isEmpty()
            val oldReadMap = store.items().associate { it.id to it.read }
            val merged = fetched.map { it.copy(read = oldReadMap[it.id] ?: false) }
            store.save(merged)
            store.markAllSeen(merged.map { it.id }.toSet())
            if (!firstRun) {
                val fresh = merged.filter { it.id !in oldSeen }
                if (fresh.isNotEmpty()) {
                    val settings = runCatching { LocalStore(applicationContext).load()?.settings }.getOrNull() ?: AppSettings()
                    val alerts = fresh.take(3).map {
                        CampusAlert(
                            id = "campus_notice_${it.id}_${it.publishedAt}",
                            kind = "campus_notices",
                            title = "学生资助通知：${it.title}",
                            body = listOf(it.category, it.publishedAt).filter { s -> s.isNotBlank() }.joinToString(" · "),
                            route = "campus_notices",
                            priority = 1,
                        )
                    }
                    NotificationCenter(applicationContext).postAlerts(alerts, System.currentTimeMillis(), settings)
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun schedule(context: Context) {
            runCatching {
                val req = PeriodicWorkRequestBuilder<CampusNoticeWorker>(3, TimeUnit.HOURS).build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork("campus_notices_poll_v224", ExistingPeriodicWorkPolicy.KEEP, req)
            }
        }
    }
}
