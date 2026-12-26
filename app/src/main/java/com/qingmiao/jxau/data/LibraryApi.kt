package com.qingmiao.jxau.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class LibraryApiException(message: String) : Exception(message)

data class LibraryBook(
    val recordId: String,
    val title: String,
    val author: String = "",
    val publisher: String = "",
    val publishYear: String = "",
    val isbn: String = "",
    val callNo: String = "",
    val callNos: List<String> = emptyList(),
    val totalCount: Int = 0,
    val onShelfCount: Int = 0,
    val summary: String = "",
    val docType: String = "图书",
) {
    val hasCopies: Boolean get() = totalCount > 0 || onShelfCount > 0

    fun toJson(): JSONObject = JSONObject()
        .put("recordId", recordId)
        .put("title", title)
        .put("author", author)
        .put("publisher", publisher)
        .put("publishYear", publishYear)
        .put("isbn", isbn)
        .put("callNo", callNo)
        .put("callNos", JSONArray(callNos))
        .put("totalCount", totalCount)
        .put("onShelfCount", onShelfCount)
        .put("summary", summary)
        .put("docType", docType)

    companion object {
        fun fromJson(o: JSONObject): LibraryBook {
            val nos = mutableListOf<String>()
            o.optJSONArray("callNos")?.let { a -> for (i in 0 until a.length()) a.optString(i).trim().takeIf { it.isNotEmpty() }?.let { nos += it } }
            val one = o.optString("callNo").ifBlank { nos.firstOrNull().orEmpty() }
            return LibraryBook(
                recordId = o.optString("recordId").trim(),
                title = o.optString("title").trim(),
                author = o.optString("author").trim(),
                publisher = o.optString("publisher").trim(),
                publishYear = o.optString("publishYear").trim(),
                isbn = o.optString("isbn").trim(),
                callNo = one,
                callNos = if (o.has("callNos") && !o.isNull("callNos")) nos.distinct() else (nos + listOf(one)).filter { it.isNotEmpty() }.distinct(),
                totalCount = o.optInt("totalCount", 0).coerceAtLeast(0),
                onShelfCount = o.optInt("onShelfCount", 0).coerceAtLeast(0),
                summary = o.optString("summary"),
                docType = o.optString("docType", "图书").ifBlank { "图书" },
            )
        }
    }
}

data class LibraryHolding(
    val itemId: String = "",
    val callNo: String = "",
    val locationName: String = "",
    val currentLocationName: String = "",
    val processType: String = "",
    val processTypeCode: String = "",
    val dueDate: String = "",
    val itemPolicyName: String = "",
) {
    val effectiveLocation: String get() = currentLocationName.ifBlank { locationName }.ifBlank { "馆藏位置待定" }

    /** processTypeCode=411（在架）为可借；412 为借出（附应还日期）。 */
    val isAvailable: Boolean get() = processTypeCode == "411" || (processType == "在架" && processTypeCode != "412")
}

data class LibraryLocationSummary(
    val location: String,
    val total: Int,
    val available: Int,
    val callNos: List<String>,
    val note: String = "",
)

data class LibrarySearchResult(
    val numFound: Int,
    val books: List<LibraryBook>,
    val page: Int,
)

data class LibraryBookDetail(
    val book: LibraryBook,
    val holdings: List<LibraryHolding>,
    val totalCount: Int,
    val onShelfCount: Int,
    val locationSummaries: List<LibraryLocationSummary>,
    val publisherInfo: String = "",
    val physicalDesc: String = "",
    val subjects: List<String> = emptyList(),
    val summary: String = "",
)

data class LibraryBookQuery(
    val query: String,
    val field: String = FIELD_KEYWORD,
) {
    companion object {
        const val FIELD_KEYWORD = "keyWord"
        const val FIELD_TITLE = "title"
        const val FIELD_AUTHOR = "author"
        const val FIELD_CALLNO = "callNo"

        val FIELDS: List<Pair<String, String>> = listOf(
            FIELD_KEYWORD to "全部字段",
            FIELD_TITLE to "题名",
            FIELD_AUTHOR to "作者",
            FIELD_CALLNO to "索书号",
        )
    }
}

/** 纯函数：馆藏解析、位置聚合与找书说明生成。 */
object LibraryLogic {
    private val tagRegex = Regex("<[^>]+>")

    fun cleanText(raw: String): String = tagRegex.replace(raw, "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun extractDueDate(processType: String): String =
        Regex("应还日期[:：]\\s*(\\d{4}-\\d{1,2}-\\d{1,2})").find(processType)?.groupValues?.get(1).orEmpty()

    fun isAvailableStatus(processType: String, processTypeCode: String): Boolean {
        if (processTypeCode == "411") return true
        if (processTypeCode == "412") return false
        return processType == "在架" || processType == "可借"
    }

    /** 按「当前所在位置」聚合副本，优先展示有可借复本的馆藏地。 */
    fun summarizeLocations(holdings: List<LibraryHolding>): List<LibraryLocationSummary> =
        holdings.groupBy { it.effectiveLocation }.map { (loc, list) ->
            val available = list.count { it.isAvailable }
            val dueDates = list.filterNot { it.isAvailable }.mapNotNull { it.dueDate.takeIf(String::isNotBlank) }.distinct().sorted()
            val note = when {
                available > 0 -> "${available} 册可借"
                dueDates.isNotEmpty() -> "最早应还 ${dueDates.first()}"
                else -> "暂无可借复本"
            }
            LibraryLocationSummary(
                location = loc,
                total = list.size,
                available = available,
                callNos = list.map { it.callNo }.filter { it.isNotBlank() }.distinct().take(3),
                note = note,
            )
        }.sortedWith(compareByDescending<LibraryLocationSummary> { it.available > 0 }.thenByDescending { it.available }.thenByDescending { it.total }.thenBy { it.location })

    fun buildFindTodoTitle(book: LibraryBook, holding: LibraryHolding? = null): String {
        val call = (holding?.callNo?.takeIf { it.isNotBlank() } ?: book.callNo).let { if (it.isNotBlank()) " · 索书号 $it" else "" }
        return "图书馆找书：${book.title}$call"
    }

    fun buildFindTodoCategory(): String = "学习"

    internal fun parseBooks(root: JSONObject): Pair<Int, List<LibraryBook>> {
        if (root.has("success") && !root.optBoolean("success", true)) {
            val msg = root.optString("message").takeIf { it.isNotBlank() && !it.equals("null", true) } ?: "图书馆检索失败"
            throw LibraryApiException(msg)
        }
        val data = root.optJSONObject("data") ?: throw LibraryApiException(root.optString("message").ifBlank { "图书馆检索失败" })
        val arr = data.optJSONArray("searchResult") ?: JSONArray()
        val numFound = data.optInt("numFound", arr.length())
        val out = ArrayList<LibraryBook>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = optText(o, "recordId")
            if (id.isEmpty() || id == "0") continue
            val titles = stringList(o.opt("callNo"))
            val one = optText(o, "callNoOne").ifBlank { titles.firstOrNull().orEmpty() }
            out += LibraryBook(
                recordId = id,
                title = cleanText(optText(o, "title")).ifBlank { "未命名馆藏" },
                author = cleanText(optText(o, "author")),
                publisher = cleanText(optText(o, "publisher")),
                publishYear = optText(o, "publishYear"),
                isbn = optText(o, "isbn"),
                callNo = one,
                callNos = (titles + one).filter { it.isNotEmpty() }.distinct(),
                totalCount = optIntSafe(o, "physicalCount"),
                onShelfCount = optIntSafe(o, "onShelfCountI"),
                summary = cleanText(optText(o, "adstract", "abstract")),
                docType = optText(o, "docName").ifBlank { "图书" },
            )
        }
        return numFound to out
    }

    internal fun parseHoldings(root: JSONObject): List<LibraryHolding> {
        val data = root.optJSONObject("data") ?: return emptyList()
        val arr = data.optJSONArray("list") ?: return emptyList()
        val out = ArrayList<LibraryHolding>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val pt = optText(o, "processType")
            val ptc = optText(o, "processTypeCode")
            out += LibraryHolding(
                itemId = optText(o, "itemId"),
                callNo = optText(o, "callNo"),
                locationName = optText(o, "locationName"),
                currentLocationName = optText(o, "curLocationName"),
                processType = pt,
                processTypeCode = ptc,
                dueDate = extractDueDate(pt),
                itemPolicyName = optText(o, "itemPolicyName"),
            )
        }
        return out
    }

    internal fun parseDetailMeta(root: JSONObject): Triple<String, String, Pair<List<String>, String>> {
        val data = root.optJSONObject("data") ?: return Triple("", "", Pair(emptyList(), ""))
        val beans = data.optJSONArray("bean2List")
        var pubInfo = ""
        var phys = ""
        val subjects = LinkedHashSet<String>()
        var summary = ""
        if (beans != null) {
            for (i in 0 until beans.length()) {
                val b = beans.optJSONObject(i) ?: continue
                val desc = b.optString("description")
                val valText = cleanText(b.optString("fieldVal"))
                when {
                    desc.contains("出版发行") || desc.contains("出版项") -> pubInfo = valText
                    desc.contains("载体形态") -> phys = valText
                    desc.contains("摘要") || desc.contains("简介") || desc.contains("提要") -> if (valText.isNotEmpty()) summary = valText
                    desc.contains("主题") -> valText.split(';', '；').map { it.trim() }.filter { it.isNotEmpty() }.forEach { subjects += it }
                }
            }
        }
        val base = data.optJSONObject("baseMarcInfoDto")
        val pub = pubInfo.ifBlank {
            base?.let { b ->
                listOf(optText(b, "pubPlace"), optText(b, "publisher"), optText(b, "publishYear")).filter { it.isNotEmpty() }.joinToString(" · ")
            }.orEmpty()
        }
        return Triple(pub, phys, Pair(subjects.toList(), summary))
    }

    private fun optText(o: JSONObject, vararg keys: String): String {
        for (k in keys) {
            if (!o.has(k) || o.isNull(k)) continue
            val s = o.optString(k, "").trim()
            if (s.isNotEmpty() && !s.equals("null", true)) return s
        }
        return ""
    }

    private fun optIntSafe(o: JSONObject, key: String): Int {
        if (!o.has(key) || o.isNull(key)) return 0
        return when (val v = o.opt(key)) {
            is Number -> v.toInt().coerceAtLeast(0)
            is String -> v.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
            else -> 0
        }
    }

    private fun stringList(value: Any?): List<String> = when (value) {
        is JSONArray -> (0 until value.length()).mapNotNull { i ->
            value.optString(i).trim().takeIf { it.isNotEmpty() && !it.equals("null", true) }
        }
        is String -> listOf(value.trim()).filter { it.isNotEmpty() && !it.equals("null", true) }
        else -> emptyList()
    }
}

/**
 * 江西农业大学图书馆 OPAC（汇文 libsp 统一检索，mfindjxau.libsp.cn）只读客户端。
 * 无需登录即可检索馆藏目录、在架/借出状态、索书号与当前馆藏位置；不触碰读者个人借阅数据。
 */
class LibraryApi(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val client: OkHttpClient = defaultClient(),
) {
    private val jsonType = "application/json;charset=UTF-8".toMediaType()
    private val origin: String = run {
        val b = baseUrl.trimEnd('/')
        Regex("^(https?://[^/]+)").find(b)?.groupValues?.get(1) ?: DEFAULT_BASE_URL
    }

    private fun headers(): Request.Builder = Request.Builder()
        .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36 JiangnongHelper")
        .header("Accept", "application/json, text/plain, */*")
        .header("groupCode", GROUP_CODE)
        .header("mappingPath", "")
        .header("Origin", origin)
        .header("Referer", "$origin/")

    private fun execute(request: Request, action: String): JSONObject {
        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw LibraryApiException("图书馆${action}失败（HTTP ${response.code}），请稍后重试")
                }
                val obj = runCatching { JSONObject(raw.trimStart('\uFEFF', ' ', '\r', '\n', '\t')) }.getOrNull()
                    ?: throw LibraryApiException("图书馆${action}返回了非 JSON 数据")
                return obj
            }
        } catch (e: LibraryApiException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw LibraryApiException("连接图书馆系统超时，请检查网络后重试")
        } catch (e: UnknownHostException) {
            throw LibraryApiException("无法连接图书馆服务器，请检查网络是否可用")
        } catch (e: IOException) {
            throw LibraryApiException("图书馆网络异常：${e.message?.take(60) ?: "请稍后重试"}")
        }
    }

    suspend fun search(query: String, field: String = LibraryBookQuery.FIELD_KEYWORD, page: Int = 1, rows: Int = 20): LibrarySearchResult =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.isEmpty()) return@withContext LibrarySearchResult(0, emptyList(), page.coerceAtLeast(1))
            require(field in setOf(LibraryBookQuery.FIELD_KEYWORD, LibraryBookQuery.FIELD_TITLE, LibraryBookQuery.FIELD_AUTHOR, LibraryBookQuery.FIELD_CALLNO)) {
                "不支持的检索字段"
            }
            val payload = JSONObject()
                .put("searchField", field)
                .put("searchFieldContent", q)
                .put("page", page.coerceAtLeast(1))
                .put("rows", rows.coerceIn(1, 50))
                .put("platform", 0)
                .put("docCode", JSONArray().put(JSONObject.NULL))
                .put("sortField", "relevance")
                .put("sortClause", "desc")
            val request = headers()
                .url("${baseUrl.trimEnd('/')}/find/unify/search")
                .post(payload.toString().toRequestBody(jsonType))
                .build()
            val root = execute(request, "馆藏检索")
            val (numFound, books) = LibraryLogic.parseBooks(root)
            LibrarySearchResult(numFound, books, page.coerceAtLeast(1))
        }

    suspend fun holdings(recordId: String, expectedTotal: Int = -1): List<LibraryHolding> = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("recordId", recordId)
            .put("page", 1)
            .put("rows", 200)
            .put("isUnify", true)
        val request = headers()
            .url("${baseUrl.trimEnd('/')}/find/physical/groupitems")
            .post(payload.toString().toRequestBody(jsonType))
            .build()
        val root = execute(request, "馆藏位置查询")
        val data = root.optJSONObject("data")
        if (data == null) {
            val msg = root.optString("message")
            val failed = root.has("success") && !root.optBoolean("success", true)
            // 实测无纸本复本的 recordId 会返回 errCode=9999「系统访问中断」+ data:null；已知 0 册时按空馆藏处理。
            if (expectedTotal == 0 || (failed && msg.contains("访问中断"))) {
                return@withContext emptyList()
            }
            if (failed) throw LibraryApiException(msg.ifBlank { "未获取到馆藏位置信息" })
            return@withContext emptyList()
        }
        LibraryLogic.parseHoldings(root)
    }

    suspend fun detail(book: LibraryBook): LibraryBookDetail = withContext(Dispatchers.IO) {
        val holdingsDeferred = holdings(book.recordId, book.totalCount)
        val metaUrl = "${baseUrl.trimEnd('/')}/find/searchResultDetail/getDetail?recordId=${book.recordId}&isUnify=true"
        val metaRoot = try {
            execute(headers().url(metaUrl).get().build(), "书目详情")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val base = metaRoot?.optJSONObject("data")?.optJSONObject("baseMarcInfoDto")
        val (pubInfo, phys, subjectsAndSummary) = metaRoot?.let { LibraryLogic.parseDetailMeta(it) } ?: Triple("", "", Pair(emptyList(), ""))
        val mergedSummary = book.summary.ifBlank { subjectsAndSummary.second }
        fun baseText(key: String): String {
            val b = base ?: return ""
            if (!b.has(key) || b.isNull(key)) return ""
            val v = b.optString(key, "").trim()
            return if (v.isNotEmpty() && !v.equals("null", true)) LibraryLogic.cleanText(v) else ""
        }
        val mergedBook = book.copy(
            author = book.author.ifBlank { baseText("cleanAuthor").ifBlank { baseText("author") } },
            publisher = book.publisher.ifBlank { baseText("publisher") },
            publishYear = book.publishYear.ifBlank { baseText("publishYear") },
            isbn = book.isbn.ifBlank { baseText("isbn") },
            summary = mergedSummary,
        )
        val total = if (holdingsDeferred.isNotEmpty()) holdingsDeferred.size else mergedBook.totalCount
        val onShelf = if (holdingsDeferred.isNotEmpty()) holdingsDeferred.count { it.isAvailable } else mergedBook.onShelfCount
        LibraryBookDetail(
            book = mergedBook.copy(totalCount = total, onShelfCount = onShelf),
            holdings = holdingsDeferred,
            totalCount = total,
            onShelfCount = onShelf,
            locationSummaries = LibraryLogic.summarizeLocations(holdingsDeferred),
            publisherInfo = pubInfo,
            physicalDesc = phys,
            subjects = subjectsAndSummary.first,
            summary = mergedSummary,
        )
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://mfindjxau.libsp.cn"
        const val GROUP_CODE = "200446"
        const val OFFICIAL_HOME_URL = "https://mfindjxau.libsp.cn/#/Home"
        const val UNIFIED_LOGIN_URL =
            "https://unified-auth.chaoxing.com/login_auth/jxau/init?refer=https://findjxau.libsp.cn/find/sso/login/jxau/0?pageType=0%26navigation=1"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
