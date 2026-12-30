package com.qingmiao.jxau.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.math.abs

open class JxauApiException(message: String, val sessionExpired: Boolean = false) : Exception(message)

class JxauUpstreamException(message: String) : JxauApiException(message)

data class LoginResult(val cookie: String, val cookieName: String, val uuid: String = "")

data class TermOption(val code: String, val label: String)

private data class RawResponse(
    val code: Int,
    val body: String,
    val setCookies: List<String>,
)

/**
 * 江西农业大学教务管理信息系统（jwgl.jxau.edu.cn）客户端。
 * 登录与查询均在本机直连学校系统，不经过任何中转服务。
 */
class JxauApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .dns(AlidnsDohDns)
        .build(),
    private val baseOverride: String? = null,
) {
    private val base = (baseOverride ?: "https://jwgl.jxau.edu.cn/").let { if (it.endsWith('/')) it else "$it/" }
    private val userAgent = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36 JiangnongHelper/1.1"
    private val emptyBody = ByteArray(0).toRequestBody("application/x-www-form-urlencoded".toMediaType())

    private fun url(path: String, pathArgs: List<String> = emptyList(), query: Map<String, String> = emptyMap()): HttpUrl {
        val builder = base.toHttpUrl().newBuilder()
        path.trim('/').split('/').filter { it.isNotBlank() }.forEach { builder.addPathSegment(it) }
        pathArgs.forEach { builder.addPathSegment(it) }
        query.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build()
    }

    private val sessionClient: OkHttpClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private class HttpOut(val code: Int, val body: String, val setCookies: List<String>, val location: String?)

    private fun rawHttp(method: String, url: HttpUrl, cookie: String? = null, referer: String = base, form: Map<String, String>? = null, follow: Boolean = false): HttpOut {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", if (form != null) "application/json, text/plain, */*" else "application/json, text/javascript, */*; q=0.01")
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Origin", base.trimEnd('/'))
            .header("Referer", referer)
            .apply { if (!cookie.isNullOrBlank()) header("Cookie", cookie) }
        when {
            method == "POST" && form != null -> {
                val fb = FormBody.Builder()
                form.forEach { (k, v) -> fb.add(k, v) }
                reqBuilder.post(fb.build())
            }
            method == "POST" -> reqBuilder.post(emptyBody)
            else -> reqBuilder.get()
        }
        val httpClient = if (follow) client else sessionClient
        httpClient.newCall(reqBuilder.build()).execute().use { response ->
            return HttpOut(response.code, response.body?.string().orEmpty(), response.headers("Set-Cookie"), response.header("Location"))
        }
    }

    private fun exchange(method: String, url: HttpUrl, cookie: String? = null): RawResponse {
        val out = rawHttp(method, url, cookie, follow = true)
        return RawResponse(out.code, out.body, out.setCookies)
    }

    /** 合并 Set-Cookie 到 Cookie 请求头（同名覆盖），处理登录响应同时下发多个 Cookie 的情况。 */
    private fun mergeCookies(existing: String, setCookies: List<String>): String {
        val map = LinkedHashMap<String, String>()
        existing.split(';').map { it.trim() }.filter { it.contains('=') }.forEach { kv ->
            val k = kv.substringBefore('=').trim(); if (k.isNotEmpty()) map[k] = kv
        }
        setCookies.forEach { raw ->
            val kv = raw.substringBefore(';').trim()
            if (kv.contains('=') && !kv.startsWith("=")) map[kv.substringBefore('=').trim()] = kv
        }
        return map.values.joinToString("; ")
    }

    fun extractUuid(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val m = Regex("""/Main/Index/([a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{12})""").find(text)
            ?: Regex("""(?<![a-fA-F0-9-])([a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{12})(?![a-fA-F0-9-])""").find(text)
        return m?.groupValues?.get(1)
    }

    /** 通过已持有的 ASP.NET_SessionId 拉取主页面，从跳转地址或页面链接中解析业务 UUID。 */
    suspend fun resolveSessionUuid(cookie: String): String = withContext(Dispatchers.IO) {
        val target = url("Main/Index")
        var curUrl: HttpUrl = target
        var cookieNow = cookie
        var lastBody = ""
        for (hop in 0 until 6) {
            val out = rawHttp("GET", curUrl, cookieNow, referer = base, follow = false)
            cookieNow = mergeCookies(cookieNow, out.setCookies)
            lastBody = out.body
            val fromLoc = out.location?.let { curUrl.resolve(it)?.toString() }?.let(::extractUuid)
            val fromUrl = extractUuid(curUrl.toString())
            val fromHtml = extractUuid(out.body)
            val found = fromLoc ?: fromUrl ?: fromHtml
            if (found != null) {
                // 返回同时合并了跳转链路新 Cookie 的会话 Cookie 头与 uuid
                return@withContext "$found|$cookieNow"
            }
            val loc = out.location
            if (loc != null && out.code in listOf(301, 302, 303, 307, 308)) {
                val next = curUrl.resolve(loc)
                if (next == null || !next.host.contains("jxau.edu.cn")) break
                curUrl = next
                continue
            }
            break
        }
        throw JxauApiException("教务登录状态已失效，请重新登录", sessionExpired = lastBody.contains("登录") || true)
    }

    private fun parseObject(body: String, code: Int, action: String): JSONObject {
        val text = body.trimStart('\uFEFF', ' ', '\r', '\n', '\t')
        if (!text.startsWith("{")) {
            val expired = body.contains("登录信息丢失") || body.contains("登录超时") || body.contains("请重新登录")
            if (expired) throw JxauApiException("教务登录已过期，请重新登录", sessionExpired = true)
            throw JxauApiException("查询${action}失败：教务系统返回了网页（HTTP $code），接口可能正在维护")
        }
        return try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw JxauApiException("查询${action}失败：教务系统返回的数据格式异常")
        }
    }

    private fun requireOk(root: JSONObject, action: String) {
        val ok = root.optBoolean("Result", false) || root.optBoolean("success", false) || root.optBoolean("Success", false)
        if (!ok) {
            val msg = pick(root, "Message", "message", "Msg").ifBlank { "查询${action}失败" }
            if (msg.contains("登录") || msg.contains("会话") || msg.contains("超时")) {
                throw JxauApiException("教务登录已过期，请重新登录", sessionExpired = true)
            }
            throw JxauApiException(msg)
        }
    }

    private fun dataArray(root: JSONObject): JSONArray {
        root.optJSONArray("Data")?.let { return it }
        root.optJSONArray("data")?.let { return it }
        root.optJSONArray("rows")?.let { return it }
        root.optJSONArray("list")?.let { return it }
        val obj = root.optJSONObject("Data") ?: root.optJSONObject("data")
        if (obj != null) {
            for (key in listOf("rows", "list", "items", "data", "Data")) {
                obj.optJSONArray(key)?.let { return it }
            }
        }
        return JSONArray()
    }

    suspend fun login(username: String, password: String): LoginResult = withContext(Dispatchers.IO) {
        val u = username.trim()
        if (u.isBlank() || password.isBlank()) throw JxauApiException("请输入学号和密码")
        val loginPageUrl = url("User/Login").toString()
        // 1) 预热登录页会话 Cookie（部分部署校验 ASP.NET_SessionId / 防伪上下文）
        var preCookie = ""
        runCatching {
            val pre = rawHttp("GET", url("User/Login"), referer = base, follow = false)
            preCookie = mergeCookies("", pre.setCookies)
        }

        // 2) 首次按 query 参数提交（兼容旧版教务接口）
        val queryUrl = url("User/UserLoginForCline", query = mapOf("username" to u, "password" to password))
        var first = rawHttp("POST", queryUrl, preCookie, referer = loginPageUrl, follow = false)
        var lastPostUrl: HttpUrl = queryUrl
        var outcome = parseLoginAttempt(first)
        var cookieStr = mergeCookies(preCookie, first.setCookies)
        val firstIsRedirect = first.code in listOf(301, 302, 303, 307, 308)

        // 3) 若疑似参数未绑定（Message 为 null/空 或返回 HTML 页面）而非明确密码错误，则用 form 表单重试一次，避免误判密码错误
        if (!outcome.success && !firstIsRedirect && (outcome.bindingSuspect || !outcome.isJson)) {
            val formUrl = url("User/UserLoginForCline")
            val second = rawHttp(
                "POST", formUrl, cookieStr, referer = loginPageUrl,
                form = mapOf("username" to u, "password" to password), follow = false,
            )
            lastPostUrl = formUrl
            val secondOutcome = parseLoginAttempt(second)
            val secondIsRedirect = second.code in listOf(301, 302, 303, 307, 308)
            // 第一次失败若是疑似未绑定/非 JSON，采纳第二次的真实结果（无论是成功还是明确的错误文案）；
            // 若第二次又是非 JSON，但第一次是明确非 JSON，同样记录第二次以展示对应提示。
            if (secondOutcome.success || secondIsRedirect || outcome.bindingSuspect || !outcome.isJson || first.code in listOf(401, 403)) {
                first = second
                outcome = secondOutcome
                cookieStr = mergeCookies(cookieStr, second.setCookies)
            }
        }

        // 教务登录成功常以 302 Location: /Main/Index/{uuid} 返回（body 为空、非 JSON），同样视为登录成功
        if (!outcome.success && first.code !in listOf(301, 302, 303, 307, 308)) {
            if (first.code in listOf(401, 403)) throw JxauApiException("登录未成功：请核对学号与密码")
            if (!outcome.isJson) {
                val tip = if (outcome.body.contains("WebVPN") || outcome.body.contains("校外")) {
                    "教务接口返回跳转网页，校外访问请通过学校 WebVPN 登录"
                } else {
                    "教务登录接口返回了网页（HTTP ${first.code}），可能正在维护或当前网络受限（教务系统通常仅限校园网直连）"
                }
                throw JxauApiException(tip)
            }
            throw JxauApiException(outcome.message.ifBlank { "登录未成功：请核对学号与密码，或稍后重试" })
        }

        cookieStr = mergeCookies(cookieStr, first.setCookies)
        if (cookieStr.isBlank()) throw JxauApiException("登录响应未返回会话 Cookie，请稍后重试")

        // 从登录跳转链（302 Location -> /Main/Index/{uuid}）或 HTML 里提取业务 UUID
        var uuid: String? = extractUuid(first.location) ?: extractUuid(outcome.body)
        if (uuid == null) {
            var cur = first.location?.let { lastPostUrl.resolve(it) } ?: url("Main/Index")
            for (hop in 0 until 5) {
                val out = rawHttp("GET", cur, cookieStr, referer = base, follow = false)
                cookieStr = mergeCookies(cookieStr, out.setCookies)
                uuid = extractUuid(out.location?.let { cur.resolve(it)?.toString() }) ?: extractUuid(cur.toString()) ?: extractUuid(out.body)
                if (uuid != null) break
                if (out.location != null && out.code in listOf(301, 302, 303, 307, 308)) {
                    val next = cur.resolve(out.location)
                    if (next == null || !next.host.contains("jxau.edu.cn")) break
                    cur = next
                } else break
            }
        }
        val cookieName = cookieStr.substringBefore('=').trim()
        LoginResult(cookie = cookieStr, cookieName = cookieName, uuid = uuid.orEmpty())
    }

    private class LoginAttempt(
        val success: Boolean,
        val message: String,
        val isJson: Boolean,
        val bindingSuspect: Boolean,
        val body: String,
    )

    private fun parseLoginAttempt(resp: HttpOut): LoginAttempt {
        val bodyText = resp.body.trim()
        val isJson = bodyText.startsWith("{")
        if (!isJson) return LoginAttempt(false, "", isJson = false, bindingSuspect = true, body = bodyText)
        val root = runCatching { JSONObject(bodyText) }.getOrNull()
        val success = root != null && (root.optBoolean("success", false) || root.optBoolean("Result", false) || root.optBoolean("Success", false))
        val rawMessage = root?.let { pick(it, "Message", "message", "Msg") }.orEmpty()
        val bindingSuspect = rawMessage.isBlank() || rawMessage.equals("null", true) || rawMessage.contains("对象") || rawMessage.contains("参数")
        return LoginAttempt(success, rawMessage, isJson = true, bindingSuspect = bindingSuspect, body = bodyText)
    }

    /** 供已登录会话解析 UUID（含旧版本存储的 Credential 升级）。 */
    suspend fun ensureSession(cookie: String, knownUuid: String = ""): Pair<String, String> {
        if (knownUuid.isNotBlank()) return knownUuid to cookie
        val resolved = resolveSessionUuid(cookie).split('|', limit = 2)
        return resolved[0] to resolved.getOrElse(1) { cookie }
    }

    private fun sessionUrl(tail: String, uuid: String): HttpUrl = url(tail, pathArgs = listOf(uuid))

    private fun sessionPost(tail: String, uuid: String, cookie: String, form: Map<String, String>, refererPage: String = tail, action: String): JSONObject {
        val ref = "$base${refererPage.trim('/')}/$uuid"
        val out = rawHttp("POST", sessionUrl(tail, uuid), cookie, referer = ref, form = form, follow = true)
        val trimmed = out.body.trimStart('\uFEFF', ' ', '\r', '\n', '\t')
        if (trimmed.startsWith("<")) {
            val expired = trimmed.contains("登录信息丢失") || trimmed.contains("请先登录") || trimmed.contains("登录超时") || trimmed.contains("请重新登录") || trimmed.contains("cas/login")
            if (expired) throw JxauApiException("教务登录已过期，请重新登录", sessionExpired = true)
            val perm = if (trimmed.contains("没有权限")) "接口缺少必需参数或无权限访问" else "教务返回网页而非数据"
            throw JxauApiException("查询${action}失败：${perm}（HTTP ${out.code}）")
        }
        // 裸数组直接包装为 { Data: [...] } 交给统一解析
        if (trimmed.startsWith("[")) {
            return try { JSONObject().put("Result", true).put("Data", JSONArray(trimmed)) } catch (e: Exception) { throw JxauApiException("查询${action}失败：数据格式异常") }
        }
        return parseObject(out.body, out.code, action)
    }

    private fun fetchAllRows(tail: String, uuid: String, cookie: String, baseForm: Map<String, String>, pageSize: Int, refererPage: String = tail, action: String): JSONArray {
        val collected = JSONArray()
        val seenFirst = mutableSetOf<String>()
        var start = 0
        var page = 0
        while (page < 20) {
            val form = LinkedHashMap(baseForm).apply { put("start", start.toString()); put("limit", pageSize.toString()) }
            val root = sessionPost(tail, uuid, cookie, form, refererPage, action)
            if (action == "个人信息" && root.has("Data")) {
                // 学籍接口 Result 实测为 false 但 Data 完整，跳过 requireOk
            } else {
                requireOk(root, action)
            }
            val rows = dataArray(root)
            if (rows.length() == 0) break
            val firstKey = rows.optJSONObject(0)?.toString().orEmpty()
            if (page > 0 && firstKey.isNotEmpty() && firstKey in seenFirst) break
            seenFirst += firstKey
            for (i in 0 until rows.length()) collected.put(rows.opt(i))
            if (rows.length() < pageSize) break
            start += pageSize
            page++
        }
        return collected
    }

    /** 拉取可选学期列表（第一项为当前学期）。 */
    suspend fun getTerms(uuid: String, cookie: String): List<TermOption> = withContext(Dispatchers.IO) {
        val arr = fetchAllRows("Common/BaseData/GetKsXq", uuid, cookie, emptyMap(), 50, "Main/Index", "学期信息")
        val out = LinkedHashMap<String, String>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val code = pick(o, "Key", "Value", "Xq", "DqXq")
            val label = pick(o, "Value", "Text", "Name", "Key")
            if (code.isNotBlank() && out[code] == null) out[code] = label.ifBlank { code }
        }
        if (out.isEmpty()) throw JxauApiException("教务未返回可用学期列表")
        out.map { TermOption(it.key, it.value) }
    }

    suspend fun getSystemInfo(uuid: String = "", cookie: String = ""): SemesterInfo = withContext(Dispatchers.IO) {
        // 先读教务当前系统学期 GetSystemXueqi：DqXq 才是本学期（如 20261）；GetKsXq 第一项往往是下学期（如 20262）。
        runCatching {
            val response = exchange("GET", base.toHttpUrl().newBuilder().addPathSegment("SystemService").addPathSegment("GetSystemXueqi").build(), cookie.ifBlank { null })
            val body = response.body.trim()
            if (!body.startsWith("<")) {
                val root = parseObject(body, response.code, "学期信息")
                if (root.optBoolean("Result", false) || root.optBoolean("success", false)) {
                    val item = dataArray(root).optJSONObject(0)
                    if (item != null) {
                        val xqCode = pick(item, "DqXq", "Xq").trim()
                        if (xqCode.length == 5 && xqCode.all(Char::isDigit)) {
                            val term = pick(item, "DqXqqc", "DqXQMC", "Xqmc").ifBlank { DateUtils.semesterLabel(xqCode) }
                            val week = pick(item, "SkZhou", "SKZHOU", "DqZhou").toIntOrNull()?.coerceIn(1, 30) ?: 1
                            val plan = pick(item, "DqpkXq", "DqPkXq").ifBlank { xqCode }
                            return@withContext SemesterInfo(
                                academicYear = Regex("""\d{4}-\d{4}""").find(term)?.value ?: xqCode,
                                termName = term,
                                currentWeek = week,
                                totalWeeks = maxOf(20, week),
                                currentXq = xqCode,
                                planXq = plan,
                                schoolName = pick(item, "XxName").ifBlank { "江西农业大学" },
                            )
                        }
                    }
                }
            } else if (uuid.isNotBlank()) {
                throw JxauApiException("教务登录已过期，请重新登录", sessionExpired = true)
            }
        }.onFailure { e ->
            if (e is JxauApiException && e.sessionExpired) throw e
        }

        if (uuid.isNotBlank() && cookie.isNotBlank()) {
            try {
                val terms = getTerms(uuid, cookie)
                val first = terms.first()
                val (academicYear, termLabel) = formatTermCode(first.code, first.label)
                return@withContext SemesterInfo(
                    academicYear = academicYear,
                    termName = termLabel,
                    currentWeek = 1,
                    totalWeeks = 20,
                    currentXq = first.code,
                    planXq = terms.getOrNull(1)?.code ?: first.code,
                )
            } catch (e: JxauApiException) {
                if (e.sessionExpired) throw e
            }
        }
        throw JxauApiException("教务系统未返回当前学期信息")
    }

    /** 只读探测当前教务会话是否仍然有效（用于空教室查询前自动续期判断）。 */
    suspend fun isSessionAlive(uuid: String, cookie: String): Boolean {
        if (cookie.isBlank() || uuid.isBlank()) return false
        return runCatching {
            val url = base.toHttpUrl().newBuilder().addPathSegment("SystemService").addPathSegment("GetSystemXueqi").build()
            val r = exchange("GET", url, cookie)
            if (r.code !in 200..299) return@runCatching false
            val body = r.body.trim()
            if (!body.startsWith("{")) return@runCatching false
            val o = runCatching { JSONObject(body) }.getOrNull() ?: return@runCatching false
            (o.optBoolean("Result", false) || o.optBoolean("success", false)) &&
                !dataArray(o).optJSONObject(0)?.optString("DqXq").isNullOrBlank()
        }.getOrDefault(false)
    }

    suspend fun getUserInfo(uuid: String, cookie: String, studentId: String): StudentProfile = withContext(Dispatchers.IO) {
        val rows = fetchAllRows("XueJiManage/XueJiManage/GetUserInfo", uuid, cookie, emptyMap(), 20, "XueJiManage/XueJiManage/Index", "个人信息")
        val item = rows.optJSONObject(0) ?: throw JxauApiException("未查询到个人信息")
        StudentProfile(
            studentId = pick(item, "Xh", "XH", "StudentId").ifBlank { studentId.trim() },
            name = pick(item, "Xm", "XM", "Name"),
            className = pick(item, "Bjmc", "Bj", "BJMC", "ClassName"),
            major = pick(item, "Zymc", "ZyMc", "ZYMC", "Major"),
            college = pick(item, "Yxmc", "YxMc", "YXMC", "Department", "College"),
        )
    }

    suspend fun getTimetable(uuid: String, cookie: String, xq: String): List<Course> = withContext<List<Course>>(Dispatchers.IO) {
        val root = JSONObject().put("Data", fetchAllRows("PaikeManage/KebiaoInfo/GetStudentKebiaoByXq", uuid, cookie, mapOf("xq" to xq), 1000, "PaikeManage/KebiaoInfo/StudentKebiao", "课表"))
        val parsed = parseCourses(root)
        UpstreamDetector.detectCourses(root, parsed.size)?.let { throw JxauUpstreamException(it.removePrefix(UpstreamDetector.WARNING_TAG)) }
        return@withContext parsed
    }

    suspend fun getGrades(uuid: String, cookie: String): List<GradeRecord> = withContext<List<GradeRecord>>(Dispatchers.IO) {
        val root = JSONObject().put("Data", fetchAllRows("SystemManage/CJManage/GetXsCjByXh", uuid, cookie, emptyMap(), 100, "SystemManage/PersonalScoreLookFor/PersonalScoreLookFor", "成绩"))
        val parsed = parseGrades(root)
        UpstreamDetector.detectGrades(root, parsed.size)?.let { throw JxauUpstreamException(it.removePrefix(UpstreamDetector.WARNING_TAG)) }
        return@withContext parsed
    }

    suspend fun getExams(uuid: String, cookie: String, xq: String): List<ExamRecord> = withContext<List<ExamRecord>>(Dispatchers.IO) {
        val rows = fetchAllRows("PaiKaoManage/KaoShiAnPaiChaXunManage/GetKaoShiInfo_Student", uuid, cookie, mapOf("Xq" to xq, "xq" to xq), 200, "PaiKaoManage/KaoShiAnPaiChaXunManage/Index", "考试安排")
        val root = JSONObject().put("Data", rows)
        val parsed = parseExams(root)
        UpstreamDetector.detectExams(root, parsed.size)?.let { throw JxauUpstreamException(it.removePrefix(UpstreamDetector.WARNING_TAG)) }
        return@withContext parsed
    }

    companion object {
        private fun dataArrayStatic(root: JSONObject): JSONArray {
            root.optJSONArray("Data")?.let { return it }
            root.optJSONArray("data")?.let { return it }
            root.optJSONArray("rows")?.let { return it }
            root.optJSONArray("list")?.let { return it }
            val obj = root.optJSONObject("Data") ?: root.optJSONObject("data")
            if (obj != null) {
                for (k in listOf("rows", "list", "items", "data", "Data")) {
                    obj.optJSONArray(k)?.let { return it }
                }
            }
            return JSONArray()
        }

        private fun pick(o: JSONObject, vararg keys: String): String {
            for (k in keys) {
                if (o.has(k) && !o.isNull(k)) {
                    val s = o.optString(k, "").trim()
                    if (s.isNotEmpty() && !s.equals("null", true)) return s
                }
            }
            return ""
        }

        /** 解析教务系统的周次表达式，例如 "1-16周"、"1-15单周"、"2-16双周"、"1-8,10-12"。 */
        fun parseWeeks(raw: String): List<Int> {
            if (raw.isBlank()) return emptyList()
            var text = raw.trim()
                .replace('，', ',')
                .replace('、', ',')
                .replace('；', ',')
                .replace(';', ',')
                .replace('－', '-')
                .replace('—', '-')
                .replace('–', '-')
                .replace('~', '-')
                .replace('～', '-')
                .replace("至", "-")
                .replace("第", "")
                .replace("周", "")
                .replace(" ", "")
            // 只保留数字、连字符、逗号和单双标记，去掉括号等说明文字。
            text = text.replace(Regex("[^0-9,\\-单双]"), "")
            val result = sortedSetOf<Int>()
            text.split(',').filter { it.isNotBlank() }.forEach { part ->
                val odd = part.contains("单")
                val even = part.contains("双")
                val clean = part.replace("单", "").replace("双", "")
                val range = Regex("^(\\d{1,2})-(\\d{1,2})$").matchEntire(clean)
                if (range != null) {
                    var a = range.groupValues[1].toInt()
                    val b = range.groupValues[2].toInt()
                    if (a > b) return@forEach
                    if (odd && a % 2 == 0) a += 1
                    if (even && a % 2 == 1) a += 1
                    var w = a
                    while (w <= b) {
                        if (w in 1..30) result += w
                        w += if (odd || even) 2 else 1
                    }
                } else {
                    clean.toIntOrNull()?.let { if (it in 1..30) result += it }
                }
            }
            return result.toList()
        }

        fun parseDay(raw: String): Int {
            val s = raw.trim()
            if (s.isEmpty()) return 0
            val names = listOf("一" to 1, "二" to 2, "三" to 3, "四" to 4, "五" to 5, "六" to 6, "日" to 7, "天" to 7)
            val cn = listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日", "星期天", "周一", "周二", "周三", "周四", "周五", "周六", "周日", "周天")
            val t = s.replace(" ", "")
            if (cn.any { t.contains(it) } || t.startsWith("周")) {
                names.forEach { (name, value) -> if (t.endsWith(name)) return value }
            }
            Regex("[1-7]").find(t)?.let { return it.value.toInt() }
            names.forEach { (name, value) -> if (t.contains(name)) return value }
            return 0
        }

        /** 解析节次，例如 "1-2"、"第3-4节"、"0102"，返回 开始节..结束节。 */
        fun parsePeriods(raw: String): Pair<Int, Int>? {
            val s = raw.trim()
            if (s.isEmpty()) return null
            Regex("(\\d{1,2})\\s*[-~—至]\\s*(\\d{1,2})").find(s)?.let { m ->
                val a = m.groupValues[1].toInt()
                val b = m.groupValues[2].toInt()
                if (a in 1..12 && b in 1..12) return a.coerceAtMost(b) to a.coerceAtLeast(b)
            }
            val digits = s.filter { it.isDigit() }
            if (digits.length == 4) {
                val a = digits.substring(0, 2).toInt()
                val b = digits.substring(2, 4).toInt()
                if (a in 1..12 && b in 1..12) return a.coerceAtMost(b) to a.coerceAtLeast(b)
            }
            Regex("(\\d{1,2})").find(s)?.let { m ->
                val a = m.groupValues[1].toInt()
                if (a in 1..12) return a to a
            }
            return null
        }

        /**
         * 清理教务教师字段：真实返回常带工号前缀（"6615.张栩宁、6229.祝超超、6397.李洪涛"），
         * 部分记录多教师无分隔粘连，统一拆分为姓名并以顿号连接。
         */
        fun cleanTeacherNames(raw: String): String {
            val s = raw.trim()
            if (s.isEmpty()) return ""
            val byWorkId = Regex("\\d{2,8}\\s*[.、．]([^0-9、，,;；\\s]+)")
                .findAll(s)
                .map { it.groupValues[1].trim('(', ')', '（', '）') }
                .filter { it.isNotEmpty() }
                .toList()
            val names = if (byWorkId.isNotEmpty()) {
                byWorkId
            } else {
                s.split(Regex("[、，,;；/\\s]+"))
                    .map { it.replace(Regex("^\\d{2,8}[.、．]?"), "").trim() }
                    .filter { it.isNotEmpty() }
            }
            return names.distinct().joinToString("、")
        }

        private fun cleanInvigilators(raw: String): String =
            raw.split(Regex("[,，、;；/\\s]+")).map { it.trim() }.filter { it.isNotEmpty() && it != "未定" }.distinct().joinToString("、")

        /** 课程名优先取 Kcmc；Ksbname 常带教学班号（如 "中国近现代史纲要5106班"），去掉尾部班号作为兜底。 */
        private fun cleanExamName(item: JSONObject): String {
            val kcmc = pick(item, "Kcmc", "KcMc", "CourseName")
            if (kcmc.isNotBlank()) return kcmc
            val raw = pick(item, "Ksbname", "Ksmc", "ExamName", "KsKcmc")
            return raw.replace(Regex("\\d{3,6}班$"), "").trim()
        }

        /** 规范化教务考试字符串："2027-1-5第19周星期二上午9：00-11：00" → "2027-01-05 09:00-11:00（周二 · 第19周）"。 */
        fun formatExamTime(rawTime: String, ksday: String = "", kszhou: String = ""): String {
            val s = DateUtils.normalizeClockText(rawTime)
            val dateRegex = Regex("(\\d{4})[-/.年](\\d{1,2})[-/.月](\\d{1,2})日?")
            val dm = dateRegex.find(s) ?: dateRegex.find(ksday)
            if (dm == null) {
                if (s.isBlank() || s == "未定" || s == "未排") return ""
                return s
            }
            val date = runCatching {
                java.time.LocalDate.of(dm.groupValues[1].toInt(), dm.groupValues[2].toInt(), dm.groupValues[3].toInt())
            }.getOrNull() ?: return ""
            val tail = if (dateRegex.find(s) != null) s.substring(dm.range.last + 1) else s
            val range = Regex("(\\d{1,2}):(\\d{2})\\s*-\\s*(\\d{1,2}):(\\d{2})").find(tail)
            fun adjustHour(h: Int): Int {
                val period = when {
                    tail.contains("晚上") || tail.contains("晚") -> 12
                    tail.contains("下午") -> 12
                    tail.contains("中午") -> 12
                    else -> 0
                }
                return when {
                    period == 12 && h in 1..11 -> h + 12
                    else -> h
                }
            }
            val timePart = if (range != null) {
                val h1 = adjustHour(range.groupValues[1].toInt()).toString().padStart(2, '0')
                val m1 = range.groupValues[2]
                val h2 = adjustHour(range.groupValues[3].toInt()).toString().padStart(2, '0')
                val m2 = range.groupValues[4]
                "$h1:$m1-$h2:$m2"
            } else {
                val t = Regex("(\\d{1,2}):(\\d{2})").find(tail)
                if (t != null) "${adjustHour(t.groupValues[1].toInt()).toString().padStart(2, '0')}:${t.groupValues[2]}" else ""
            }
            val canonicalSimple = Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}-\\d{2}:\\d{2}").matches(s.trim()) &&
                s.trim().startsWith(date.toString()) && s.substring(11) == timePart
            if (canonicalSimple) return s.trim()
            val weekText = Regex("第(\\d{1,2})周").find(rawTime)?.groupValues?.get(1)?.toIntOrNull()?.let { "第${it}周" }
                ?: kszhou.trim().takeIf { it.matches(Regex("\\d{1,2}")) }?.let { "第${it.toInt()}周" }
                ?: ""
            val weekday = DateUtils.weekdayShort(date.dayOfWeek.value)
            val suffix = listOfNotNull(weekday.takeIf { it.isNotBlank() }, weekText.takeIf { it.isNotEmpty() })
                .joinToString(" · ")
            return date.toString() + (if (timePart.isNotEmpty()) " $timePart" else "") + (if (suffix.isNotEmpty()) "（$suffix）" else "")
        }

        /** 把教务学期码（如 20261、2025-20262、2026-2027-1）规范为学年与显示名。 */
        fun formatTermCode(code: String, label: String = ""): Pair<String, String> {
            val c = code.trim()
            val m = Regex("""^(\d{4})(\d)$""").matchEntire(c)
            if (m != null) {
                val y1 = m.groupValues[1].toInt()
                val termNum = m.groupValues[2].toInt()
                val yearText = "$y1-${y1 + 1}"
                return yearText to "${yearText}学年 第${termNum}学期"
            }
            val m2 = Regex("""^(\d{4})-(\d{4})-(\d)$""").matchEntire(c)
            if (m2 != null) {
                val yearText = "${m2.groupValues[1]}-${m2.groupValues[2]}"
                return yearText to "${yearText}学年 第${m2.groupValues[3]}学期"
            }
            if (label.isNotBlank()) return label.substringBefore("学年").let { it to label }
            return "" to c.ifBlank { "当前学期" }
        }

        /** 课程行节次：优先 SjdText/Jieci/Jc 区间，其次 Sjd 大节号（1..6 -> (s-1)*2+1..s*2）。 */
        private fun coursePeriods(item: JSONObject): Pair<Int, Int>? {
            val direct = parsePeriods(pick(item, "Jieci", "JieCi", "Jc", "Skjc", "SjdText"))
            if (direct != null && direct.first != direct.second) return direct
            val sjd = pick(item, "Sjd", "sjd").toIntOrNull()
            if (sjd != null && sjd in 1..6) return (sjd - 1) * 2 + 1 to sjd * 2
            return direct ?: parsePeriods(pick(item, "Jieci", "JieCi", "Jc", "Skjc", "SjdText"))
        }

        fun parseCourses(root: JSONObject): List<Course> {
            val arr = dataArrayStatic(root)
            val out = LinkedHashMap<String, Course>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val name = pick(item, "KcMc", "Kcmc", "KCNAME", "CourseName", "KcName")
                if (name.isBlank()) continue
                val day = parseDay(pick(item, "XingQi", "XQJ", "xqj", "Skxq", "WeekDay", "Week"))
                if (day !in 1..7) continue
                val (start, end) = coursePeriods(item) ?: continue
                val rawWeeks = pick(item, "SkZhou", "Skzhou", "ZhouCi", "Kczhou", "SkZc", "Weeks")
                var weeks = parseWeeks(rawWeeks)
                if (weeks.isEmpty()) weeks = (1..20).toList()
                val room = pick(item, "Skdd", "Skddmc", "Jsmc", "Classroom", "Room")
                val teacher = cleanTeacherNames(pick(item, "Rkls", "Rkjs", "Teacher", "Jsxm", "Rkjsxm"))
                val key = listOf(name, day, start, end, room, teacher, weeks.joinToString(",")).joinToString("|")
                if (out.containsKey(key)) continue
                val credit = pick(item, "Xf", "Credit", "KcXf").toDoubleOrNull()
                out[key] = Course(
                    name = name,
                    room = room,
                    teacher = teacher,
                    day = day,
                    start = start,
                    end = end,
                    weeks = weeks,
                    colorIndex = abs(key.hashCode()) % 10,
                    credits = credit,
                    note = pick(item, "KcXz", "Kclb", "KcLb", "Note"),
                    source = Course.SOURCE_JW,
                )
            }
            return out.values.toList()
        }

        fun parseGrades(root: JSONObject): List<GradeRecord> {
            val arr = dataArrayStatic(root)
            val out = mutableListOf<GradeRecord>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val name = pick(item, "Kcmc", "KcMc", "CourseName", "KcName")
                if (name.isBlank()) continue
                out += GradeRecord(
                    semester = pick(item, "Xq", "XNXQ", "Semester", "Xqmc"),
                    courseName = name,
                    scoreText = pick(item, "Zpcj", "ZpCj", "ZongPing", "Cj", "Score", "Zcj"),
                    usualScore = pick(item, "Pscj", "PsCj"),
                    examScore = pick(item, "Kscj", "KsCj"),
                    makeupScore = pick(item, "Bkcj", "BkCj"),
                    retakeScore = pick(item, "Cxcj", "CxCj", "Cxcj2"),
                    credits = pick(item, "Xf", "Credit", "KcXf", "CreditValue").toDoubleOrNull() ?: 0.0,
                    category = pick(item, "Kclb", "KcXz", "Category", "KcLb"),
                    hours = pick(item, "Xs", "Zxs", "Hours"),
                )
            }
            return out
        }

        fun parseExams(root: JSONObject): List<ExamRecord> {
            val arr = dataArrayStatic(root)
            val out = mutableListOf<ExamRecord>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val name = cleanExamName(item)
                if (name.isBlank()) continue
                val rawTime = pick(item, "KsSj", "Kssj", "KssjText", "ExamTime", "Ksrq")
                val ksday = pick(item, "Ksday").takeIf { it.matches(Regex("\\d{4}[-/.年]\\d{1,2}[-/.月]\\d{1,2}")) }.orEmpty()
                val kszhou = pick(item, "Kszhou")
                val type = pick(item, "Khfs").ifBlank { pick(item, "Kslb", "KsLb", "ExamType") }
                val dateHint = ksday.ifBlank { formatExamTime(rawTime, ksday, "").substringBefore(' ') }
                out += ExamRecord(
                    name = name,
                    time = formatExamTime(rawTime, ksday, kszhou),
                    room = pick(item, "Ksdd", "KsDd", "ExamRoom", "Ksbname", "Kszw").let { if (it.length < 200) it else "" },
                    invigilator = cleanInvigilators(pick(item, "Jkls", "JkJs", "Invigilator")),
                    type = type,
                    audience = pick(item, "Ksdx", "KsDx", "Audience"),
                    category = pick(item, "Kclb", "KcLb", "Category"),
                    dateHint = dateHint.takeIf { it.matches(Regex("\\d{4}-\\d{1,2}-\\d{1,2}")) || it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }.orEmpty(),
                )
            }
            return out
        }
    }
}

fun Throwable.toUserMessage(): String = when (this) {
    is JxauApiException -> message ?: "教务系统请求失败"
    is SocketTimeoutException -> "连接教务系统超时：教务系统（jwgl.jxau.edu.cn）通常仅限校园网直连。请连接校园网 Wi-Fi 后重试；若在校外/使用流量，请先访问学校 WebVPN（webvpnnew.jxau.edu.cn）或切换至校园网。"
    is ConnectException -> "无法连接教务服务器：教务系统通常仅限校园网访问。请切换至校园网 Wi-Fi 重试，或在校外先通过学校 WebVPN（webvpnnew.jxau.edu.cn）访问。"
    is UnknownHostException -> "无法解析教务服务器地址：请检查网络连接或 DNS 设置后重试"
    is SSLException -> "与教务系统建立安全连接失败，请检查网络代理或稍后重试"
    is IOException -> "网络异常：${message?.take(80) ?: "请检查网络后重试"}"
    else -> message?.take(120)?.ifBlank { "操作失败，请稍后重试" } ?: "操作失败，请稍后重试"
}
