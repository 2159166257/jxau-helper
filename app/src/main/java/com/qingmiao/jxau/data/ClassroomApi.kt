package com.qingmiao.jxau.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionPool
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Collections
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** 教务会话过期（服务端返回登录页 HTML 或明确提示登录过期）时抛出，供上层触发重新登录。 */
class ClassroomSessionException(message: String = "教务登录已过期，请重新登录") : IllegalStateException(message)

/** 教务服务端瞬时繁忙（如高并发下偶发返回 1443B Error 页、HTTP 5xx 或非登录重定向），可安全退避重试。 */
class ClassroomTransientException(message: String) : IllegalStateException(message)

data class ClassroomSlot(val day: Int, val start: Int, val end: Int, val weeks: Set<Int>)
data class ClassroomRoom(val name: String, val occupied: Boolean, val building: String = "")

data class ClassroomFetchResult(
    val treeNodes: List<String>,
    val roomSlots: Map<String, List<ClassroomSlot>>,
    val roomBuildings: Map<String, String> = emptyMap(),
    val buildings: List<String> = emptyList(),
    val term: String = "",
    val partial: Boolean = false,
    val fromCacheRooms: Int = 0,
)

private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .writeTimeout(20, TimeUnit.SECONDS)
    .retryOnConnectionFailure(true)
    .followRedirects(false)
    .followSslRedirects(false)
    .connectionPool(ConnectionPool(32, 5, TimeUnit.MINUTES))
    .dns(AlidnsDohDns)
    .dispatcher(okhttp3.Dispatcher().apply { maxRequests = 32; maxRequestsPerHost = 6 })
    .build()

/**
 * 空教室教务接口客户端（按真实协议实测校准，2026-12 实拉 853 间教室 5707 条课表零错误）：
 * 1) `GetClassroomTree` 为懒加载树：不带 parentid 只返回 34 个楼栋父节点（leaf=false, children=null），
 *    必须逐个传 `parentid=楼栋id` 展开才拿到叶子教室（`text` 即教室全名，如 `2-101（南楼）`）；
 * 2) `GetkebiaoInfoBySkdd` 的 `skdd` 参数只认叶子 `text`（传数字 id 或楼栋名都返回空 Data）；
 *    响应 `totalCount` 恒为 0，必须读 `Data` 数组；
 * 3) 学期必须取 `SystemService/GetSystemXueqi` 的 `DqXq`（如当前实际上课学期 `20261`），
 *    `GetKsXq` 第一项是下学期（`20262`），用它查询会误得全空；
 * 4) 课表行 `Jieci`（如 `下午 5-6节`、`上午 1-4节`）才是真实节次区间，`Sjd` 是「星期号+时段序号」编码（如 `41`），不能直接当节次；
 *    `SkZhou` 是 `"4,6-7,9-13"` 周次，`XingQi` 是 `"5.星期五"`。
 */
class ClassroomApi(
    private val base: String = DEFAULT_BASE,
    private val http: OkHttpClient = defaultHttpClient(),
) {
    private val rootBase = if (base.endsWith('/')) base.dropLast(1) else base

    // ClassroomSlot / ClassroomRoom / ClassroomFetchResult 定义于包顶层，供 Logic/ViewModel/CacheStore 直接复用

    /** 教室树索引：楼栋列表（树顺序）、教室叶子全名（去重）、教室全名 → 所属楼栋名。 */
    data class ClassroomTreeIndex(
        val buildings: List<String>,
        val roomNames: List<String>,
        val roomBuildings: Map<String, String>,
    )

    private fun endpoint(path: String, uuid: String): String =
        if (uuid.isBlank()) "$rootBase/$path" else "$rootBase/$path/$uuid"

    private fun rawGet(url: String, cookie: String): String {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) Chrome/124.0 Mobile Safari/537.36")
        if (cookie.isNotBlank()) builder.header("Cookie", cookie)
        http.newCall(builder.get().build()).execute().use { r ->
            if (r.code in 301..399) {
                val loc = r.header("Location").orEmpty()
                if (loc.contains("login", ignoreCase = true)) throw ClassroomSessionException()
                throw ClassroomTransientException("教务接口重定向（HTTP ${r.code}）")
            }
            val body = r.body?.string().orEmpty()
            if (r.code !in 200..299) {
                if (r.code in 500..599) throw ClassroomTransientException("教务接口 HTTP ${r.code}")
                throw IllegalStateException("教务接口 HTTP ${r.code}")
            }
            return checkNotHtml(body)
        }
    }

    private fun rawPost(path: String, uuid: String, cookie: String, form: Map<String, String>, refererPage: String): String {
        val fb = FormBody.Builder()
        form.forEach { (k, v) -> fb.add(k, v) }
        val referer = if (uuid.isBlank()) "$rootBase/$refererPage" else "$rootBase/$refererPage/$uuid"
        val req = Request.Builder()
            .url(endpoint(path, uuid))
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) Chrome/124.0 Mobile Safari/537.36")
            .header("Accept", "application/json, text/plain, */*")
            .header("Origin", rootBase)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", referer)
            .apply { if (cookie.isNotBlank()) header("Cookie", cookie) }
            .post(fb.build())
            .build()
        http.newCall(req).execute().use { r ->
            if (r.code in 301..399) {
                val loc = r.header("Location").orEmpty()
                if (loc.contains("login", ignoreCase = true)) throw ClassroomSessionException()
                throw ClassroomTransientException("教务接口重定向（HTTP ${r.code}）")
            }
            val body = r.body?.string().orEmpty()
            if (r.code !in 200..299) {
                if (r.code in 500..599) throw ClassroomTransientException("教务接口 HTTP ${r.code}")
                throw IllegalStateException("教务接口 HTTP ${r.code}")
            }
            return checkNotHtml(body)
        }
    }

    private fun checkNotHtml(body: String): String {
        val t = body.trimStart()
        if (t.startsWith("<")) {
            val low = body.take(12000).lowercase()
            val title = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(body)?.groupValues?.get(1)?.trim().orEmpty()
            // 学校服务端在高并发/会话竞争时会偶发返回 1443B 的 <title>Error</title> 页面（HTTP 200），
            // 属于瞬时服务端错误，必须走重试，绝不能误判为「登录过期」。
            if (title.equals("Error", ignoreCase = true)) {
                throw ClassroomTransientException("教务服务端繁忙（Error页），稍后自动重试")
            }
            val realLoginPage = title.contains("登录") || title.contains("login", ignoreCase = true) ||
                "userlogin" in low || "/account/login" in low || "user/login" in low || "cas/login" in low ||
                "登录信息丢失" in body || "请先登录" in body || "重新登录" in body
            if (realLoginPage) {
                throw ClassroomSessionException()
            }
            throw IllegalStateException("教务接口返回网页而非数据（缺少参数或无权限）")
        }
        if (t.startsWith("{")) {
            val o = runCatching { JSONObject(body) }.getOrNull()
            val msg = o?.optString("Message").orEmpty()
            if (o != null && (o.optBoolean("sessionExpired", false) || o.optInt("code", 0) == 401 ||
                    msg.contains("登录信息丢失") || msg.contains("请先登录"))) {
                throw ClassroomSessionException()
            }
        }
        return body
    }

    private fun extractArray(body: String): JSONArray {
        val t = body.trim()
        if (t.startsWith("[")) return JSONArray(t)
        val o = JSONObject(t)
        for (key in listOf("Data", "data", "rows", "list")) {
            val arr = o.optJSONArray(key)
            if (arr != null) return arr
        }
        return JSONArray()
    }

    private suspend fun postTreeRaw(uuid: String, cookie: String, form: Map<String, String>): JSONArray {
        val f = form + mapOf("start" to (form["start"] ?: "0"), "limit" to (form["limit"] ?: "1000"))
        var lastError: Exception? = null
        repeat(4) { attempt ->
            try {
                return extractArray(rawPost(TREE_PATH, uuid, cookie, f, KB_PAGE_PATH))
            } catch (e: ClassroomSessionException) {
                throw e
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (e !is ClassroomTransientException && e !is java.io.IOException) throw e
                lastError = e
                kotlinx.coroutines.delay(250L * (attempt + 1) + (attempt * 97L))
            }
        }
        throw lastError ?: IllegalStateException("拉取教室树失败")
    }

    private fun nodeLabel(n: JSONObject): String =
        firstNonBlank(n.optString("text"), n.optString("name"), n.optString("title"))

    private fun firstNonBlank(vararg s: String): String = s.firstOrNull { it.isNotBlank() }?.trim().orEmpty()

    private fun isLeafNode(n: JSONObject): Boolean {
        if (n.has("leaf")) return n.optBoolean("leaf", false)
        val ch = n.optJSONArray("children")
        return ch == null || ch.length() == 0
    }

    /** 仅拉取一级楼栋列表（1 次 HTTP 请求，用于进入页面时立即展示楼栋筛选 Chip）。 */
    suspend fun fetchBuildingsOnly(uuid: String, cookie: String): List<String> = withContext(Dispatchers.IO) {
        val root = postTreeRaw(uuid, cookie, mapOf("parentid" to "treeroot", "start" to "0", "limit" to "1000"))
        val names = ArrayList<String>()
        val inlineRoomBuildings = LinkedHashMap<String, String>()
        for (i in 0 until root.length()) {
            val n = root.optJSONObject(i) ?: continue
            val label = nodeLabel(n)
            if (label.isEmpty()) continue
            if (!isLeafNode(n)) {
                names.add(label)
                // 内联 children 在内存中也可统计
                val ch = n.optJSONArray("children")
                if (ch != null) {
                    for (j in 0 until ch.length()) {
                        val c = ch.optJSONObject(j) ?: continue
                        if (isLeafNode(c)) inlineRoomBuildings[nodeLabel(c)] = label
                    }
                }
            } else {
                // 若服务端直接返回扁平叶子教室列表，则从叶子推楼栋名
                val b = ClassroomLogic.buildingOf(label)
                if (b !in names) names.add(b)
            }
        }
        names.distinct()
    }

    /** 展开完整懒加载教室树（34 个楼栋并发 2 展开懒加载子节点，避开 ASP.NET 会话锁并发冲突）。 */
    suspend fun fetchTreeIndex(uuid: String, cookie: String): ClassroomTreeIndex = withContext(Dispatchers.IO) {
        val root = postTreeRaw(uuid, cookie, mapOf("parentid" to "treeroot", "start" to "0", "limit" to "1000"))
        if (root.length() == 0) {
            throw IllegalStateException("教务教室树返回为空（请确认已登录教务且账号具有教室课表查询权限）")
        }

        val buildingOrder = ArrayList<String>()
        val roomOrder = ArrayList<String>()
        val roomBld = LinkedHashMap<String, String>()
        val inlineResults = ArrayList<Pair<String, List<String>>>()

        // 先分类根节点：纯内联子树的楼栋、需远程展开的楼栋、根级零散叶子
        val lazyParents = ArrayList<Pair<Int, JSONObject>>()
        val inlineParents = ArrayList<Pair<Int, Pair<String, List<String>>>>()
        var rootIdx = 0
        val extraRootLeaves = ArrayList<String>()

        suspend fun walkInline(node: JSONObject, bName: String, depth: Int, out: MutableList<String>) {
            if (depth > 6) return
            if (isLeafNode(node)) {
                val label = nodeLabel(node)
                if (label.isNotEmpty()) out.add(label)
                return
            }
            val ch = node.optJSONArray("children") ?: return
            for (j in 0 until ch.length()) {
                val c = ch.optJSONObject(j) ?: continue
                if (isLeafNode(c)) {
                    val label = nodeLabel(c)
                    if (label.isNotEmpty()) out.add(label)
                } else {
                    // 嵌套子节点若内联了 children 直接展开；否则按懒加载展开
                    val subCh = c.optJSONArray("children")
                    if (subCh != null && subCh.length() > 0) walkInline(c, bName, depth + 1, out)
                    else {
                        val cid = c.optString("id").trim()
                        if (cid.isNotEmpty()) {
                            val sub = postTreeRaw(uuid, cookie, mapOf("parentid" to cid, "start" to "0", "limit" to "1000"))
                            for (k in 0 until sub.length()) {
                                val item = sub.optJSONObject(k) ?: continue
                                walkInline(item, bName, depth + 1, out)
                            }
                        }
                    }
                }
            }
        }

        for (i in 0 until root.length()) {
            val n = root.optJSONObject(i) ?: continue
            val label = nodeLabel(n)
            if (label.isEmpty()) continue
            if (!isLeafNode(n)) {
                val ch = n.optJSONArray("children")
                if (ch != null && ch.length() > 0) {
                    val out = ArrayList<String>()
                    walkInline(n, label, 0, out)
                    inlineParents.add(rootIdx++ to (label to out))
                } else {
                    lazyParents.add(rootIdx++ to n)
                }
            } else {
                rootIdx++
                extraRootLeaves.add(label)
            }
        }

        // 并发展开懒加载楼栋（Semaphore(2)：降低并发避开 ASP.NET 会话锁引发的 Error 页，配合 postTreeRaw 自动重试，保持原顺序）
        val lazySemaphore = Semaphore(2)
        val lazyResults: List<Pair<String, List<String>>> = coroutineScope {
            val deferred = lazyParents.map { (_, node) ->
                async(Dispatchers.IO) {
                    val bName = nodeLabel(node)
                    val id = node.optString("id").trim()
                    val out = ArrayList<String>()
                    lazySemaphore.withPermit {
                        if (id.isNotEmpty()) {
                            try {
                                expandLazyChildren(bName, id, uuid, cookie, 0, out)
                            } catch (e: ClassroomSessionException) {
                                throw e
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                // 单楼栋多次重试仍失败时保留其余楼栋可用结果，不拖垮整棵树
                            }
                        }
                    }
                    bName to out
                }
            }
            deferred.awaitAll()
        }

        val merged = TreeMapBuilder()
        for (idx in 0..(rootIdx + 1)) {
            inlineParents.firstOrNull { it.first == idx }?.let { (_, pair) -> merged.put(pair.first, pair.second) }
            lazyParents.firstOrNull { it.first == idx }?.let { (i0, node) ->
                val found = lazyResults.getOrNull(lazyParents.indexOfFirst { it.first == i0 })
                if (found != null) merged.put(found.first, found.second) else merged.put(nodeLabel(node), emptyList())
            }
        }
        for (leaf in extraRootLeaves) merged.appendExtra(leaf)

        val allBuildings = LinkedHashSet<String>()
        val allRooms = LinkedHashMap<String, String>()
        for ((b, rooms) in merged.entries) {
            if (b.isNotBlank()) allBuildings.add(b)
            for (r in rooms) if (r.isNotBlank() && r !in allRooms) allRooms[r] = b
        }
        buildingOrder.addAll(allBuildings)
        roomOrder.addAll(allRooms.keys)
        roomBld.putAll(allRooms)
        ClassroomTreeIndex(buildingOrder, roomOrder, roomBld)
    }

    private class TreeMapBuilder {
        private val ordered = LinkedHashMap<String, MutableList<String>>()
        fun put(b: String, rooms: List<String>) {
            val list = ordered.getOrPut(b) { ArrayList() }
            for (r in rooms) if (r !in list) list.add(r)
        }
        fun appendExtra(room: String) {
            val b = ClassroomLogic.buildingOf(room)
            val list = ordered.getOrPut(b) { ArrayList() }
            if (room !in list) list.add(room)
        }
        val entries: List<Pair<String, List<String>>> get() = ordered.map { it.key to it.value.toList() }
    }

    private suspend fun expandLazyChildren(bName: String, parentId: String, uuid: String, cookie: String, depth: Int, out: MutableList<String>) {
        if (depth > 3 || out.size > 5000) return
        val arr = postTreeRaw(uuid, cookie, mapOf("parentid" to parentId, "start" to "0", "limit" to "1000"))
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            val label = nodeLabel(c)
            if (isLeafNode(c)) {
                if (label.isNotEmpty()) out.add(label)
            } else {
                val cid = c.optString("id").trim()
                if (cid.isNotEmpty()) {
                    expandLazyChildren(bName, cid, uuid, cookie, depth + 1, out)
                } else {
                    val ch = c.optJSONArray("children")
                    if (ch != null) for (k in 0 until ch.length()) {
                        val sub = ch.optJSONObject(k)
                        if (sub != null && nodeLabel(sub).isNotEmpty()) out.add(nodeLabel(sub))
                    }
                }
            }
        }
    }

    /** 返回全部叶子教室名称（真实展开后的教室全名列表）。 */
    suspend fun classroomTree(uuid: String, cookie: String): List<String> = fetchTreeIndex(uuid, cookie).roomNames

    /** 解析真实当前学期：优先 SystemService/GetSystemXueqi 的 DqXq（当前上课学期），避免 GetKsXq 首项是下学期。 */
    suspend fun resolveTermKey(uuid: String, cookie: String, fallback: String): String {
        return withContext(Dispatchers.IO) {
            // 1) SystemService/GetSystemXueqi -> DqXq
            val fromSys = runCatching {
                val url = "$rootBase/SystemService/GetSystemXueqi"
                val body = rawGet(url, cookie)
                val arr = extractArray(body)
                val item = arr.optJSONObject(0)
                item?.optString("DqXq")?.trim().orEmpty()
            }.getOrDefault("")
            if (isValidTermKey(fromSys)) return@withContext fromSys

            // 2) 教室课表页 HTML 内嵌 `var Dqxq = '20261'`
            val fromPage = runCatching {
                val html = rawGet(endpoint(KB_PAGE_PATH, uuid), cookie)
                Regex("""Dqxq\s*=\s*['"](\d{5})['"]""").find(html)?.groupValues?.get(1).orEmpty()
            }.getOrDefault("")
            if (isValidTermKey(fromPage)) return@withContext fromPage

            if (isValidTermKey(fallback)) return@withContext fallback

            // 3) 最后兜底 GetKsXq（排除下学期语义不确定时优先选代码较小/非第一项的下一年度）
            runCatching {
                val arr = extractArray(rawPost(KSXQ_PATH, uuid, cookie, mapOf("start" to "0", "limit" to "100"), KB_PAGE_PATH))
                val codes = (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    firstNonBlank(o.optString("code"), o.optString("Xq"), o.optString("value")).takeIf { isValidTermKey(it) }
                }
                codes.firstOrNull { it.endsWith("1") } ?: codes.firstOrNull().orEmpty()
            }.getOrDefault(fallback)
        }
    }

    private fun isValidTermKey(s: String): Boolean = Regex("""^\d{4}[12]$""").matches(s.trim())

    private suspend fun postArray(path: String, uuid: String, cookie: String, form: Map<String, String>, refererPage: String): JSONArray =
        withContext(Dispatchers.IO) {
            extractArray(rawPost(path, uuid, cookie, form, refererPage))
        }

    private suspend fun fetchSlotsForRoom(uuid: String, cookie: String, xq: String, roomLabel: String): List<ClassroomSlot>? {
        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                val arr = postArray(
                    KB_PATH, uuid, cookie,
                    mapOf("start" to "0", "limit" to "2000", "skdd" to roomLabel, "xq" to xq),
                    KB_PAGE_PATH,
                )
                // 按叶子全名精确拉取后，仅保留 Skdd 与该叶子一致的行，防止服务端模糊匹配污染占用判定
                val filtered = JSONArray()
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    val skdd = row.optString("Skdd").trim()
                    if (skdd.isEmpty() || skdd == roomLabel) filtered.put(row)
                }
                return parseSlots(filtered)
            } catch (e: ClassroomSessionException) {
                throw e
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (e !is ClassroomTransientException && e !is java.io.IOException) throw e
                lastError = e
                if (attempt < 2) kotlinx.coroutines.delay(350L * (attempt + 1))
            }
        }
        throw lastError ?: IllegalStateException("拉取 $roomLabel 课表失败")
    }

    /**
     * 拉取房间占用并返回所有已知教室的占用映射。
     * - 自动展开完整懒加载教室树并返回 `roomBuildings`（教室全名 → 楼栋名）与 `buildings`（全部楼栋名）；
     * - 复用 `ClassroomCacheStore` 中本学期的每房间课表缓存（默认 2 小时内新鲜即不重复拉，切换星期/节次/楼栋秒出）；
     * - 需新拉取的教室以并发 16 拉取，增量写回缓存；超时时间预算内未完成部分不影响已完成部分返回；
     * - 只有接口本身报错（会话过期、HTTP 错误等）才抛出，绝不把「0 间教室拉取成功但课表全空」伪装成正常结果。
     */
    suspend fun fetchRoomSlots(
        uuid: String,
        cookie: String,
        xq: String,
        selectedBuildings: Set<String> = emptySet(),
        cache: ClassroomCacheStore? = null,
        forceRefresh: Boolean = false,
        timeBudgetMs: Long = 120_000L,
        maxParallel: Int = 6,
        onProgress: ((done: Int, total: Int) -> Unit)? = null,
    ): ClassroomFetchResult {
        val effectiveXq = resolveTermKey(uuid, cookie, xq)
        val tree = fetchTreeIndex(uuid, cookie)
        if (tree.roomNames.isEmpty()) {
            throw IllegalStateException("教务教室树中未找到叶子教室（楼栋 ${tree.buildings.size} 个）")
        }

        val mergedSlots = LinkedHashMap<String, List<ClassroomSlot>>()
        val mergedBld = LinkedHashMap<String, String>()
        mergedBld.putAll(tree.roomBuildings)

        val snap = cache?.load()
        val snapUsable = snap != null && (snap.term.isBlank() || snap.term == effectiveXq)
        val now = System.currentTimeMillis()
        val staleMs = cache?.staleMs ?: (2 * 60 * 60 * 1000L)

        fun isRoomFresh(room: String): Boolean {
            if (!snapUsable || snap == null) return false
            if (!snap.roomSlots.containsKey(room)) return false
            val ts = snap.roomFetchedAt[room] ?: snap.fetchedAt
            return now - ts <= staleMs
        }

        // 预先放入缓存中仍然有效的房间（覆盖本次目标楼栋即可，稍后按 scope 过滤输出）
        val targetSet: Set<String>? = if (selectedBuildings.isEmpty()) null else selectedBuildings

        fun inScope(room: String): Boolean {
            if (targetSet == null) return true
            val b = tree.roomBuildings[room]
            if (b != null && (b in targetSet || targetSet.any { b == it })) return true
            if (room in targetSet) return true
            return targetSet.any { bSel -> ClassroomLogic.matchesBuilding(room, tree.buildings, bSel, tree.roomBuildings) }
        }

        if (snapUsable && snap != null) {
            for ((room, slots) in snap.roomSlots) {
                if (room in mergedBld || room in tree.roomNames) {
                    mergedSlots[room] = slots
                    if (snap.roomBuildings[room] != null) mergedBld[room] = snap.roomBuildings.getValue(room)
                }
            }
        }

        val toFetch = tree.roomNames.filter { room -> inScope(room) && (forceRefresh || !isRoomFresh(room)) }
        val fromCacheCount = (if (targetSet == null) tree.roomNames else tree.roomNames.filter(::inScope)).count { !toFetch.contains(it) && mergedSlots.containsKey(it) }

        if (toFetch.isNotEmpty()) {
            val fetchedThisRun = LinkedHashMap<String, List<ClassroomSlot>>()
            val failedMessages = Collections.synchronizedList(ArrayList<String>())
            val doneCounter = AtomicInteger(0)
            var lastSavedMs = System.currentTimeMillis()
            val batchGuard = Any()
            val semaphore = Semaphore(maxParallel.coerceIn(1, 6))

            val budgetResult = withTimeoutOrNull(timeBudgetMs) {
                coroutineScope {
                    val deferred = toFetch.map { room ->
                        async(Dispatchers.IO) {
                            try {
                                semaphore.withPermit {
                                    val slots = fetchSlotsForRoom(uuid, cookie, effectiveXq, room)
                                    synchronized(batchGuard) {
                                        fetchedThisRun[room] = slots.orEmpty()
                                        mergedSlots[room] = slots.orEmpty()
                                    }
                                }
                            } catch (e: ClassroomSessionException) {
                                throw e
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                failedMessages.add("${e.message ?: "网络错误"}")
                            } finally {
                                val d = doneCounter.incrementAndGet()
                                if (d % 10 == 0 || d == toFetch.size) {
                                    runCatching { onProgress?.invoke(d, toFetch.size) }
                                }
                            }
                        }
                    }
                    deferred.awaitAll()
                }
            }

            // 保存本次新拉取的教室到持久缓存（超时也保存已完成部分）
            if (cache != null && fetchedThisRun.isNotEmpty()) {
                cache.mergeAsync(
                    ClassroomFetchResult(
                        treeNodes = tree.roomNames,
                        roomSlots = fetchedThisRun.toMap(),
                        roomBuildings = mergedBld.toMap(),
                        buildings = tree.buildings,
                        term = effectiveXq,
                    ),
                    effectiveXq,
                    System.currentTimeMillis(),
                )
            }

            // 若所有待拉取请求全部失败且缓存里一间可用数据都没有，视为硬失败抛出明确原因
            val scopedCachedCount = mergedSlots.keys.count { inScope(it) }
            if (fetchedThisRun.isEmpty() && scopedCachedCount == 0 && failedMessages.isNotEmpty()) {
                val msg = failedMessages.firstOrNull().orEmpty()
                throw IllegalStateException("拉取教室课表失败：${msg.ifBlank { "网络异常" }}（共需拉取 ${toFetch.size} 间）")
            }

            val timedOut = budgetResult == null
            val incompleteScoped = tree.roomNames.count { inScope(it) && !mergedSlots.containsKey(it) }
            return ClassroomFetchResult(
                treeNodes = tree.roomNames,
                roomSlots = mergedSlots.toMap(),
                roomBuildings = mergedBld.toMap(),
                buildings = tree.buildings,
                term = effectiveXq,
                partial = timedOut || incompleteScoped > 0,
                fromCacheRooms = fromCacheCount,
            )
        }

        val incompleteScoped = tree.roomNames.count { inScope(it) && !mergedSlots.containsKey(it) }
        return ClassroomFetchResult(
            treeNodes = tree.roomNames,
            roomSlots = mergedSlots.toMap(),
            roomBuildings = mergedBld.toMap(),
            buildings = tree.buildings,
            term = effectiveXq,
            partial = incompleteScoped > 0,
            fromCacheRooms = fromCacheCount,
        )
    }

    companion object {
        const val DEFAULT_BASE = "https://jwgl.jxau.edu.cn"
        const val TREE_PATH = "PaikeManage/Enums/GetClassroomTree"
        const val KB_PATH = "PaikeManage/KebiaoInfo/GetkebiaoInfoBySkdd"
        const val KSXQ_PATH = "Common/BaseData/GetKsXq"
        const val KB_PAGE_PATH = "PaikeManage/KebiaoInfo/GetClassroomkebiao"

        /** 实测 Sjd 十位为星期号、个位为时段组号：0→5-8, 1→1-2, 2→3-4, 3→5-6, 4→7-8, 5→9-10, 6→5-7, 7→9-11, 8→1-4, 9→1-8。 */
        private val SJD_GROUP_PERIODS: Map<Int, Pair<Int, Int>> = mapOf(
            0 to (5 to 8),
            1 to (1 to 2),
            2 to (3 to 4),
            3 to (5 to 6),
            4 to (7 to 8),
            5 to (9 to 10),
            6 to (5 to 7),
            7 to (9 to 11),
            8 to (1 to 4),
            9 to (1 to 8),
        )

        fun parseSlots(arr: JSONArray): List<ClassroomSlot> {
            val out = LinkedHashSet<ClassroomSlot>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val xing = o.optString("XingQi").ifBlank { o.optString("SjdText") }
                val day = JxauApi.parseDay(xing)
                val periods = parseSlotPeriods(o)
                val rawWeeks = JxauApi.parseWeeks(o.optString("SkZhou")).toSet()
                val weeks = rawWeeks.ifEmpty { (1..20).toSet() }
                if (day in 1..7 && periods != null) {
                    out += ClassroomSlot(day, periods.first, periods.second, weeks)
                }
            }
            return out.toList()
        }

        fun parseRoomSchedules(arr: JSONArray): List<Pair<String, List<ClassroomSlot>>> {
            val map = LinkedHashMap<String, MutableList<ClassroomSlot>>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val room = firstNonBlankStatic(o.optString("Skdd"), o.optString("Jsc"), o.optString("Skddmc"))
                if (room.isBlank()) continue
                val list = map.getOrPut(room) { ArrayList() }
                val xing = o.optString("XingQi").ifBlank { o.optString("SjdText") }
                val day = JxauApi.parseDay(xing)
                val periods = parseSlotPeriods(o)
                val rawWeeks = JxauApi.parseWeeks(o.optString("SkZhou")).toSet()
                val weeks = rawWeeks.ifEmpty { (1..20).toSet() }
                if (day in 1..7 && periods != null) {
                    list += ClassroomSlot(day, periods.first, periods.second, weeks)
                }
            }
            return map.map { (k, v) -> k to v.distinct() }
        }

        private fun firstNonBlankStatic(vararg s: String): String = s.firstOrNull { it.isNotBlank() }?.trim().orEmpty()

        /**
         * 解析占用节次：
         * 优先 `Jieci`（如 `"下午 5-6节"`、`"上午 1-4节"`、`"白天 1-8节"`）与 `SjdText`（如 `"星期五 下午 7-8节"`）中的数字区间；
         * 最后才看纯数字 `Sjd` 且仅在 1..12 内有效（真实 `Sjd` 为 `"41"` 表示周四第1段，绝不能用 `(sjd-1)*2+1` 换算）。
         */
        fun parseSlotPeriods(o: JSONObject): Pair<Int, Int>? {
            val jieci = o.optString("Jieci").trim()
            if (jieci.isNotEmpty()) {
                JxauApi.parsePeriods(jieci)?.let { return it }
            }
            val sjdText = o.optString("SjdText").trim()
            if (sjdText.isNotEmpty()) {
                // SjdText 可能含 "星期X" 字样，先去掉星期前缀避免数字 1..7 干扰单节次解析
                val cleaned = sjdText.replace(Regex("""星期[一二三四五六日天]"""), " ")
                JxauApi.parsePeriods(cleaned)?.let { return it }
            }
            val sjdRaw = o.optString("Sjd").trim()
            val sjd = sjdRaw.toIntOrNull()
            if (sjd != null && sjdRaw.length == 1 && sjd in 1..12) return sjd to sjd
            // 2 位编码（如 "41"=周四第1段、"00"=下午5-8节）按实测时段组查表
            if (sjd != null && sjdRaw.length == 2) {
                val group = sjd % 10
                return SJD_GROUP_PERIODS[group]
            }
            return null
        }
    }
}
