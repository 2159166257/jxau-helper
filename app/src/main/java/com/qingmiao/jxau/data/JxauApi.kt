package com.qingmiao.jxau.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.math.abs

open class JxauApiException(message: String, val sessionExpired: Boolean = false) : Exception(message)

class JxauUpstreamException(message: String) : JxauApiException(message)

data class LoginResult(val cookie: String, val cookieName: String)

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
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build(),
) {
    private val base = "https://jwgl.jxau.edu.cn/"
    private val userAgent = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36 JiangnongHelper/1.1"
    private val emptyBody = ByteArray(0).toRequestBody("application/x-www-form-urlencoded".toMediaType())

    private fun url(path: String, pathArgs: List<String> = emptyList(), query: Map<String, String> = emptyMap()): HttpUrl {
        val builder = base.toHttpUrl().newBuilder()
        path.trim('/').split('/').filter { it.isNotBlank() }.forEach { builder.addPathSegment(it) }
        pathArgs.forEach { builder.addPathSegment(it) }
        query.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build()
    }

    private fun exchange(method: String, url: HttpUrl, cookie: String? = null): RawResponse {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json, text/javascript, */*; q=0.01")
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", base)
            .apply { if (!cookie.isNullOrBlank()) header("Cookie", cookie) }
            .apply { if (method == "POST") post(emptyBody) }
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            return RawResponse(response.code, body, response.headers("Set-Cookie"))
        }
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
        val target = url("User/UserLoginForCline", query = mapOf("username" to username.trim(), "password" to password))
        val response = exchange("POST", target)
        val root = parseObject(response.body, response.code, "登录")
        val success = root.optBoolean("success", false) || root.optBoolean("Result", false) || root.optBoolean("Success", false)
        val pairs = response.setCookies.mapNotNull { raw ->
            raw.substringBefore(';').trim().takeIf { it.contains('=') && !it.startsWith("=") }
        }.distinct()
        if (!success || pairs.isEmpty()) {
            val rawMessage = pick(root, "Message", "message", "Msg")
            val message = when {
                rawMessage.isBlank() || rawMessage.equals("null", true) -> "登录未成功：请核对学号与密码，或稍后重试"
                rawMessage.contains("密码") || rawMessage.contains("账号") || rawMessage.contains("用户") -> rawMessage
                else -> rawMessage
            }
            throw JxauApiException(message)
        }
        LoginResult(cookie = pairs.joinToString("; "), cookieName = pairs.first().substringBefore('='))
    }

    suspend fun getSystemInfo(): SemesterInfo = withContext(Dispatchers.IO) {
        val response = exchange("GET", base.toHttpUrl().newBuilder().addPathSegment("SystemService").addPathSegment("GetSystemXueqi").addPathSegment("").build())
        val root = parseObject(response.body, response.code, "学期信息")
        requireOk(root, "学期信息")
        val item = dataArray(root).optJSONObject(0) ?: throw JxauApiException("教务系统未返回当前学期信息")
        val week = pick(item, "SkZhou", "SKZHOU", "DqZhou").toIntOrNull()?.coerceIn(1, 30) ?: 1
        val term = pick(item, "DqXqqc", "DqXQMC", "Xqmc")
        SemesterInfo(
            academicYear = term.substringBefore("学年").takeIf { it.contains("学年") }.orEmpty(),
            termName = term.ifBlank { DateUtils.semesterLabel(pick(item, "DqXq")) },
            currentWeek = week,
            totalWeeks = maxOf(20, week),
            currentXq = pick(item, "DqXq", "Xq"),
            planXq = pick(item, "DqpkXq", "DqPkXq"),
            schoolName = pick(item, "XxName").ifBlank { "江西农业大学" },
        )
    }

    suspend fun getUserInfo(cookieName: String, cookie: String, studentId: String): StudentProfile = withContext(Dispatchers.IO) {
        val target = url(
            "XueJiManage/XueJiManage/GetUserInfo",
            pathArgs = listOf(cookieName),
            query = mapOf("Xh" to studentId.trim()),
        )
        val raw = exchange("POST", target, cookie)
        val root = parseObject(raw.body, raw.code, "个人信息")
        requireOk(root, "个人信息")
        val item = dataArray(root).optJSONObject(0) ?: throw JxauApiException("未查询到个人信息")
        StudentProfile(
            studentId = pick(item, "Xh", "XH", "StudentId").ifBlank { studentId.trim() },
            name = pick(item, "Xm", "XM", "Name"),
            className = pick(item, "Bjmc", "BJMC", "ClassName"),
            major = pick(item, "Zymc", "ZYMC", "Major"),
            college = pick(item, "Yxmc", "YXMC", "Department", "College"),
        )
    }

    suspend fun getTimetable(cookieName: String, cookie: String, xq: String): List<Course> = withContext<List<Course>>(Dispatchers.IO) {
        val target = url(
            "PaikeManage/KebiaoInfo/GetStudentKebiaoByXq",
            pathArgs = listOf(cookieName),
            query = mapOf("xq" to xq),
        )
        val raw = exchange("POST", target, cookie)
        val root = parseObject(raw.body, raw.code, "课表")
        requireOk(root, "课表")
        val parsed = parseCourses(root)
        UpstreamDetector.detectCourses(root, parsed.size)?.let { throw JxauUpstreamException(it.removePrefix(UpstreamDetector.WARNING_TAG)) }
        return@withContext parsed
    }

    suspend fun getGrades(cookieName: String, cookie: String): List<GradeRecord> = withContext<List<GradeRecord>>(Dispatchers.IO) {
        val target = url("CJManage/GetXsCjByXh", pathArgs = listOf(cookieName))
        val raw = exchange("POST", target, cookie)
        val root = parseObject(raw.body, raw.code, "成绩")
        requireOk(root, "成绩")
        val parsed = parseGrades(root)
        UpstreamDetector.detectGrades(root, parsed.size)?.let { throw JxauUpstreamException(it.removePrefix(UpstreamDetector.WARNING_TAG)) }
        return@withContext parsed
    }

    suspend fun getExams(cookieName: String, cookie: String, xq: String): List<ExamRecord> = withContext<List<ExamRecord>>(Dispatchers.IO) {
        val target = url(
            "KaoShiAnPaiChaXunManage/GetKaoShiInfo_Student",
            pathArgs = listOf(cookieName),
            query = mapOf("xq" to xq, "start" to "0", "limit" to "1000"),
        )
        val raw = exchange("POST", target, cookie)
        val root = parseObject(raw.body, raw.code, "考试安排")
        requireOk(root, "考试安排")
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

        fun parseCourses(root: JSONObject): List<Course> {
            val arr = dataArrayStatic(root)
            val out = LinkedHashMap<String, Course>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val name = pick(item, "KcMc", "Kcmc", "KCNAME", "CourseName", "KcName")
                if (name.isBlank()) continue
                val day = parseDay(pick(item, "XingQi", "XQJ", "xqj", "Skxq", "WeekDay", "Week"))
                if (day !in 1..7) continue
                val periodRaw = pick(item, "Jieci", "JieCi", "Jc", "Skjc", "JieShu", "SjdText")
                val (start, end) = parsePeriods(periodRaw) ?: continue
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
                    room = pick(item, "Ksdd", "KsDd", "ExamRoom", "Kszw"),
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
    is SocketTimeoutException -> "连接教务系统超时，请检查网络后重试"
    is UnknownHostException -> "无法连接教务系统，请检查网络是否可用"
    is SSLException -> "与教务系统建立安全连接失败，请稍后重试"
    is IOException -> "网络异常：${message?.take(80) ?: "请检查网络后重试"}"
    else -> message?.take(120)?.ifBlank { "操作失败，请稍后重试" } ?: "操作失败，请稍后重试"
}
