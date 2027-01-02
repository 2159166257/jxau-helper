package com.qingmiao.jxau.data

import org.json.JSONArray
import java.security.MessageDigest
import org.json.JSONObject
import java.util.UUID

enum class WeekMode { ALL, ODD, EVEN }

data class PeriodTime(val start: String = "08:00", val end: String = "08:45") {
    fun toJson(): JSONObject = JSONObject().put("start", start).put("end", end)

    companion object {
        fun fromJson(o: JSONObject?) = PeriodTime(
            start = o?.optString("start", "08:00")?.ifBlank { "08:00" } ?: "08:00",
            end = o?.optString("end", "08:45")?.ifBlank { "08:45" } ?: "08:45",
        )
    }
}

data class Course(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val room: String = "",
    val teacher: String = "",
    val day: Int,
    val start: Int,
    val end: Int,
    val weeks: List<Int> = (1..16).toList(),
    val colorIndex: Int = 0,
    val credits: Double? = null,
    val note: String = "",
    val source: String = SOURCE_MANUAL,
) {
    fun activeIn(week: Int): Boolean = week in weeks

    fun weeksLabel(): String {
        val w = weeks.distinct().sorted()
        if (w.isEmpty()) return "未设置周次"
        if (w.size >= 3) {
            val oddSeq = w.first() % 2 == 1 && w.zipWithNext().all { (a, b) -> b - a == 2 }
            val evenSeq = w.first() % 2 == 0 && w.zipWithNext().all { (a, b) -> b - a == 2 }
            if (oddSeq) return "${w.first()}-${w.last()}单周"
            if (evenSeq) return "${w.first()}-${w.last()}双周"
        }
        val parts = mutableListOf<String>()
        var i = 0
        while (i < w.size) {
            var j = i
            while (j + 1 < w.size && w[j + 1] == w[j] + 1) j++
            parts += if (i == j) "${w[i]}" else "${w[i]}-${w[j]}"
            i = j + 1
        }
        return parts.joinToString(",") + "周"
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("room", room)
        .put("teacher", teacher)
        .put("day", day)
        .put("start", start)
        .put("end", end)
        .put("weeks", JSONArray(weeks.distinct().sorted()))
        .put("colorIndex", colorIndex)
        .put("credits", credits ?: JSONObject.NULL)
        .put("note", note)
        .put("source", source)

    companion object {
        const val SOURCE_JW = "jw"
        const val SOURCE_MANUAL = "manual"

        fun fromJson(o: JSONObject): Course {
            val weeks = mutableListOf<Int>()
            o.optJSONArray("weeks")?.let { a -> for (i in 0 until a.length()) weeks += a.optInt(i) }
            val cr = if (o.isNull("credits")) null else o.optDouble("credits").takeIf { !it.isNaN() }
            return Course(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                name = o.optString("name"),
                room = o.optString("room"),
                teacher = o.optString("teacher"),
                day = o.optInt("day", 1).coerceIn(1, 7),
                start = o.optInt("start", 1).coerceIn(1, 12),
                end = o.optInt("end", 1).coerceIn(1, 12),
                weeks = weeks.distinct().sorted().ifEmpty { (1..16).toList() },
                colorIndex = o.optInt("colorIndex", 0).coerceIn(0, 9),
                credits = cr,
                note = o.optString("note"),
                source = o.optString("source", SOURCE_MANUAL),
            )
        }
    }
}

fun weeksFor(startWeek: Int, endWeek: Int, mode: WeekMode): List<Int> {
    val from = startWeek.coerceIn(1, 30)
    val to = endWeek.coerceIn(from, 30)
    return (from..to).filter {
        when (mode) {
            WeekMode.ALL -> true
            WeekMode.ODD -> it % 2 == 1
            WeekMode.EVEN -> it % 2 == 0
        }
    }
}

fun weekModeFor(weeks: List<Int>): WeekMode {
    val w = weeks.distinct()
    return when {
        w.isNotEmpty() && w.all { it % 2 == 1 } -> WeekMode.ODD
        w.isNotEmpty() && w.all { it % 2 == 0 } -> WeekMode.EVEN
        else -> WeekMode.ALL
    }
}

/**
 * 合并一次教务同步结果：真实账号下保留用户手动添加的课程，教务课程以本次远端结果为准；
 * 演示数据永远不会混入真实课表。
 */
fun mergeSyncedCourses(previous: PersistedState, remoteCourses: List<Course>): List<Course> =
    mergeCoursesSafely(previous, remoteCourses).courses

data class StudentProfile(
    val studentId: String = "",
    val name: String = "",
    val className: String = "",
    val major: String = "",
    val college: String = "",
    /** 用户自定义昵称，优先于教务姓名显示，也会用于好友课表分享。 */
    val nickname: String = "",
    /** 个性签名，显示在个人主页昵称下方。 */
    val bio: String = "",
    /** 相册头像压缩后的 JPEG Base64，仅保存在本机数据（及用户主动导出的备份）中。 */
    val avatarBase64: String = "",
    val hideName: Boolean = false,
    val hideStudentId: Boolean = false,
    val hideClassName: Boolean = false,
    /** 同时隐藏学院与专业。 */
    val hideCollege: Boolean = false,
) {
    val displayName: String get() = name.ifBlank { "江农同学" }
    /** 页面与分享使用的展示名：昵称 >（隐藏真实姓名时）江农同学 > 教务姓名。 */
    val preferredName: String
        get() = nickname.ifBlank { if (hideName) "江农同学" else displayName }
    val shownStudentId: String get() = if (hideStudentId) "" else studentId
    val shownClassName: String get() = if (hideClassName) "" else className
    val shownCollege: String get() = if (hideCollege) "" else college
    val shownMajor: String get() = if (hideCollege) "" else major
    val hasPrivacyHide: Boolean get() = hideName || hideStudentId || hideClassName || hideCollege
    val hasCustomization: Boolean
        get() = nickname.isNotBlank() || bio.isNotBlank() || avatarBase64.isNotBlank() || hasPrivacyHide

    /** 校徽式默认头像字符：自定义昵称优先，否则取姓名首字。 */
    val avatarInitial: String
        get() = when {
            nickname.isNotBlank() -> nickname.trim().first().toString()
            hideName -> "农"
            name.isNotBlank() -> name.trim().first().toString()
            else -> "农"
        }

    /** 头像等自定义内容只随本地生效：同步教务或导入备份时保留本机的自定义项，教务字段以新数据为准。 */
    fun withCustomizationFrom(local: StudentProfile?): StudentProfile = if (local == null) this else copy(
        nickname = local.nickname,
        bio = local.bio,
        avatarBase64 = local.avatarBase64,
        hideName = local.hideName,
        hideStudentId = local.hideStudentId,
        hideClassName = local.hideClassName,
        hideCollege = local.hideCollege,
    )

    fun toJson(): JSONObject = JSONObject()
        .put("studentId", studentId)
        .put("name", name)
        .put("className", className)
        .put("major", major)
        .put("college", college)
        .put("nickname", nickname)
        .put("bio", bio)
        .put("avatarBase64", avatarBase64)
        .put("hideName", hideName)
        .put("hideStudentId", hideStudentId)
        .put("hideClassName", hideClassName)
        .put("hideCollege", hideCollege)

    /** 去掉首尾空白并限制昵称与头像大小；旧版本 JSON 缺少新字段时保持默认。 */
    fun sanitized(): StudentProfile = copy(
        nickname = nickname.trim().take(MAX_NICKNAME_LENGTH),
        bio = bio.trim().take(MAX_BIO_LENGTH),
        avatarBase64 = avatarBase64.trim().takeIf { it.length <= MAX_AVATAR_BASE64_CHARS }.orEmpty(),
    )

    companion object {
        const val MAX_NICKNAME_LENGTH = 16
        const val MAX_BIO_LENGTH = 40
        const val MAX_AVATAR_BASE64_CHARS = 400_000
        fun fromJson(o: JSONObject?) = StudentProfile(
            studentId = o?.optString("studentId").orEmpty(),
            name = o?.optString("name").orEmpty(),
            className = o?.optString("className").orEmpty(),
            major = o?.optString("major").orEmpty(),
            college = o?.optString("college").orEmpty(),
            nickname = o?.optString("nickname").orEmpty(),
            bio = o?.optString("bio").orEmpty(),
            avatarBase64 = o?.optString("avatarBase64").orEmpty(),
            hideName = o?.optBoolean("hideName", false) ?: false,
            hideStudentId = o?.optBoolean("hideStudentId", false) ?: false,
            hideClassName = o?.optBoolean("hideClassName", false) ?: false,
            hideCollege = o?.optBoolean("hideCollege", false) ?: false,
        ).sanitized()
    }
}

data class SemesterInfo(
    val academicYear: String = "",
    val termName: String = "",
    val currentWeek: Int = 1,
    val totalWeeks: Int = 20,
    val currentXq: String = "",
    val planXq: String = "",
    val schoolName: String = "江西农业大学",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("academicYear", academicYear)
        .put("termName", termName)
        .put("currentWeek", currentWeek)
        .put("totalWeeks", totalWeeks)
        .put("currentXq", currentXq)
        .put("planXq", planXq)
        .put("schoolName", schoolName)

    companion object {
        fun fromJson(o: JSONObject?) = SemesterInfo(
            academicYear = o?.optString("academicYear").orEmpty(),
            termName = o?.optString("termName").orEmpty(),
            currentWeek = o?.optInt("currentWeek", 1)?.coerceIn(1, 30) ?: 1,
            totalWeeks = o?.optInt("totalWeeks", 20)?.coerceIn(1, 30) ?: 20,
            currentXq = o?.optString("currentXq").orEmpty(),
            planXq = o?.optString("planXq").orEmpty(),
            schoolName = o?.optString("schoolName")?.ifBlank { "江西农业大学" } ?: "江西农业大学",
        )
    }
}

data class GradeRecord(
    val id: String = UUID.randomUUID().toString(),
    val semester: String = "",
    val courseName: String = "",
    val scoreText: String = "",
    val usualScore: String = "",
    val examScore: String = "",
    val makeupScore: String = "",
    val retakeScore: String = "",
    val credits: Double = 0.0,
    val category: String = "",
    val hours: String = "",
) {
    val numericScore: Double? get() = scoreText.trim().toDoubleOrNull()
    val passed: Boolean
        get() {
            val n = numericScore
            if (n != null) return n >= 60.0
            val t = scoreText.trim()
            return t.isNotEmpty() && listOf("不及格", "不合格", "未通过", "缺考", "作弊").none { t.contains(it) }
        }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("semester", semester)
        .put("courseName", courseName)
        .put("scoreText", scoreText)
        .put("usualScore", usualScore)
        .put("examScore", examScore)
        .put("makeupScore", makeupScore)
        .put("retakeScore", retakeScore)
        .put("credits", credits)
        .put("category", category)
        .put("hours", hours)

    companion object {
        fun fromJson(o: JSONObject) = GradeRecord(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            semester = o.optString("semester"),
            courseName = o.optString("courseName"),
            scoreText = o.optString("scoreText"),
            usualScore = o.optString("usualScore"),
            examScore = o.optString("examScore"),
            makeupScore = o.optString("makeupScore"),
            retakeScore = o.optString("retakeScore"),
            credits = o.optDouble("credits", 0.0).let { if (it.isNaN()) 0.0 else it },
            category = o.optString("category"),
            hours = o.optString("hours"),
        )
    }
}

data class ExamRecord(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val time: String = "",
    val room: String = "",
    val invigilator: String = "",
    val type: String = "",
    val audience: String = "",
    val category: String = "",
    val dateHint: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("time", time)
        .put("room", room)
        .put("invigilator", invigilator)
        .put("type", type)
        .put("audience", audience)
        .put("category", category)
        .put("dateHint", dateHint)

    companion object {
        fun fromJson(o: JSONObject) = ExamRecord(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            name = o.optString("name"),
            time = o.optString("time"),
            room = o.optString("room"),
            invigilator = o.optString("invigilator"),
            type = o.optString("type"),
            audience = o.optString("audience"),
            category = o.optString("category"),
            dateHint = o.optString("dateHint"),
        )
    }
}

val DEFAULT_PERIOD_TIMES = listOf(
    PeriodTime("08:00", "08:45"),
    PeriodTime("08:55", "09:40"),
    PeriodTime("10:00", "10:45"),
    PeriodTime("10:55", "11:40"),
    PeriodTime("14:00", "14:45"),
    PeriodTime("14:55", "15:40"),
    PeriodTime("16:00", "16:45"),
    PeriodTime("16:55", "17:40"),
    PeriodTime("19:00", "19:45"),
    PeriodTime("19:55", "20:40"),
    PeriodTime("20:50", "21:35"),
    PeriodTime("21:45", "22:30"),
)

val DEFAULT_NAV_ORDER = listOf("home", "timetable", "grades", "life", "mine")
val ACCENT_NAMES = listOf("green", "orange", "gold", "blue", "pink")

/** 提醒类型开关的默认值与展示名；与 CampusAlert.kind 一一对应。 */
val DEFAULT_ALERT_KINDS = listOf("todo", "exam", "countdown", "xxt", "electricity", "grade", "class", "session", "backup", "upstream", "parcel", "ujing", "jwc", "schedule", "period", "library", "sport", "exam_calendar", "campus_notices", "run", "morning_brief")
val ALERT_KIND_LABELS = mapOf(
    "todo" to "待办",
    "exam" to "考试",
    "countdown" to "倒计时",
    "xxt" to "学习通作业",
    "electricity" to "电费余额",
    "grade" to "成绩更新",
    "class" to "上课前提醒",
    "session" to "登录过期",
    "backup" to "备份过期",
    "upstream" to "上游接口异常",
    "parcel" to "取件提醒",
    "ujing" to "U净洗衣完成",
    "jwc" to "教务通知关键词",
    "schedule" to "课表调课/换教室",
    "period" to "课间自动推空教室",
    "library" to "图书借阅到期",
    "sport" to "体育部/体测通知",
    "exam_calendar" to "考证/考试日历提醒",
    "campus_notices" to "学生资助通知",
    "run" to "跑步记录完成",
    "morning_brief" to "每日定时早报（按设定时间拉取最新考试与课表）",
)

/** 可编辑的校园服务入口；iconKey 用于 MineScreen 映射图标，tintKey 映射色板。 */
data class CampusServiceEntry(
    val name: String = "",
    val description: String = "",
    val url: String = "",
    val iconKey: String = "language",
    val tintKey: String = "accent",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("name", name)
        .put("description", description)
        .put("url", url)
        .put("iconKey", iconKey)
        .put("tintKey", tintKey)

    companion object {
        fun fromJson(o: JSONObject): CampusServiceEntry = CampusServiceEntry(
            name = o.optString("name"),
            description = o.optString("description"),
            url = o.optString("url"),
            iconKey = o.optString("iconKey", "language"),
            tintKey = o.optString("tintKey", "accent"),
        )
    }
}

val DEFAULT_CAMPUS_SERVICES = listOf(
    CampusServiceEntry("教务系统", "选课、课表与成绩查询", "https://jwgl.jxau.edu.cn/", "school", "accent"),
    CampusServiceEntry("教务处", "通知公告与教学安排", "https://jwc.jxau.edu.cn/", "menu", "blue"),
    CampusServiceEntry("学校官网", "校园新闻与官方信息", "https://www.jxau.edu.cn/", "language", "green"),
    CampusServiceEntry("融合门户", "统一身份认证与校内应用", "https://portal.jxau.edu.cn/", "dashboard", "orange"),
    CampusServiceEntry("WebVPN", "校外访问校内资源", "https://webvpnnew.jxau.edu.cn/", "vpn", "gold"),
    CampusServiceEntry("图书馆", "馆藏检索与借阅服务", "https://lib.jxau.edu.cn/", "book", "pink"),
    CampusServiceEntry("校园一卡通", "校园卡充值、挂失与官方校园码", "https://www.17wanxiao.com/", "credit_card", "blue"),
)

/** 官方更新源：随 Release 发布的静态 update.json（走 CDN，无 GitHub REST API 60 次/小时共享限流）。 */
const val DEFAULT_UPDATE_MANIFEST_URL = "https://github.com/2159166257/jxau-helper/releases/latest/download/update.json"

data class AppSettings(
    val darkMode: String = "system",
    val accentName: String = "green",
    val navOrder: List<String> = DEFAULT_NAV_ORDER,
    val updateManifestUrl: String = "",
    val skippedVersionCode: Int = 0,
    val skippedVersionName: String = "",
    val lastUpdateAutoCheckAt: Long = 0L,
    val autoUpdateCheck: Boolean = true,
    val autoUpdateConfigured: Boolean = false,
    val backgroundSync: Boolean = true,
    val semesterStartDate: String = "",
    val totalWeeks: Int = 20,
    val periodTimes: List<PeriodTime> = DEFAULT_PERIOD_TIMES,
    val alertKinds: List<String> = DEFAULT_ALERT_KINDS,
    val quietStartHour: Int = -1,
    val quietEndHour: Int = -1,
    val classBeforeMinutes: Int = 10,
    val backupReminderDays: Int = 3,
    val targetCredits: Double = 0.0,
    val customServices: List<CampusServiceEntry> = emptyList(),
    val parcelReminderHours: Int = 24,
    /** v2.19.0 新增 jwc / schedule 开关一次性迁移标记：内存新构建设置默认已迁移；fromJson 遇到缺少该字段的旧 JSON 自动补开关并置 true。 */
    val alertKindsV219Migrated: Boolean = true,
    /** v2.20.0 新增 period / library / sport 开关一次性迁移标记。 */
    val alertKindsV220Migrated: Boolean = true,
    val alertKindsV224Migrated: Boolean = true,
    /** v2.33.0：每日早报提醒开关（默认开启，时间默认 07:00，可在提醒设置中调整或关闭）。 */
    val morningBriefHour: Int = 7,
    /** v2.26.0 新增：二次元主题「萌王利姆路」配置（默认关闭，兼容所有旧备份）。 */
    val animeTheme: AnimeThemeConfig = AnimeThemeConfig(),
    /** v2.34.0 新增：首页一目功能栏自定义功能 routeKey 列表（支持自选/排序/增删）。 */
    val homeQuickKeys: List<String> = HomeQuickActionCatalog.DEFAULT_KEYS,
    /** 首页功能栏每行列数（4 或 5）。 */
    val homeQuickColumns: Int = 5,
    /** 首页功能栏紧凑模式（隐藏副标题、缩小卡片高度）。 */
    val homeQuickCompact: Boolean = true,
) {
    /** 老版本默认关闭自动检查；未显式设置过开关的老用户按新默认开启，用户手动关闭后保持关闭。 */
    val autoUpdateEnabled: Boolean get() = if (autoUpdateConfigured) autoUpdateCheck else true

    /** 用户未自定义时返回官方默认 6 项入口。 */
    val effectiveServices: List<CampusServiceEntry> get() = customServices.ifEmpty { DEFAULT_CAMPUS_SERVICES }

    fun toJson(): JSONObject = JSONObject()
        .put("darkMode", darkMode)
        .put("accentName", accentName)
        .put("navOrder", JSONArray(navOrder))
        .put("updateManifestUrl", updateManifestUrl)
        .put("skippedVersionCode", skippedVersionCode)
        .put("skippedVersionName", skippedVersionName)
        .put("lastUpdateAutoCheckAt", lastUpdateAutoCheckAt)
        .put("autoUpdateCheck", autoUpdateCheck)
        .put("autoUpdateConfigured", autoUpdateConfigured)
        .put("backgroundSync", backgroundSync)
        .put("semesterStartDate", semesterStartDate)
        .put("totalWeeks", totalWeeks)
        .put("periodTimes", JSONArray().also { a -> periodTimes.forEach { a.put(it.toJson()) } })
        .put("alertKinds", JSONArray(alertKinds))
        .put("quietStartHour", quietStartHour)
        .put("quietEndHour", quietEndHour)
        .put("classBeforeMinutes", classBeforeMinutes)
        .put("backupReminderDays", backupReminderDays)
        .put("targetCredits", targetCredits)
        .put("customServices", JSONArray().also { a -> customServices.forEach { a.put(it.toJson()) } })
        .put("parcelReminderHours", parcelReminderHours)
        .put("alertKindsV219Migrated", alertKindsV219Migrated)
        .put("alertKindsV220Migrated", alertKindsV220Migrated)
        .put("alertKindsV224Migrated", alertKindsV224Migrated)
        .put("alertKindsV233Migrated", true)
        .put("morningBriefHour", morningBriefHour.coerceIn(0, 23))
        .put("animeTheme", animeTheme.toJson())
        .put("homeQuickKeys", JSONArray(HomeQuickActionCatalog.sanitizeKeys(homeQuickKeys)))
        .put("homeQuickColumns", HomeQuickActionCatalog.setColumns(homeQuickColumns))
        .put("homeQuickCompact", homeQuickCompact)

    companion object {
        fun fromJson(o: JSONObject?): AppSettings {
            val periods = mutableListOf<PeriodTime>()
            o?.optJSONArray("periodTimes")?.let { a ->
                for (i in 0 until a.length()) periods += PeriodTime.fromJson(a.optJSONObject(i))
            }
            while (periods.size < 12) periods += DEFAULT_PERIOD_TIMES[periods.size]
            val nav = mutableListOf<String>()
            o?.optJSONArray("navOrder")?.let { a -> for (i in 0 until a.length()) nav += a.optString(i) }
            val validNav = if (nav.size == DEFAULT_NAV_ORDER.size && nav.containsAll(DEFAULT_NAV_ORDER)) nav else DEFAULT_NAV_ORDER
            val kindsArray = o?.optJSONArray("alertKinds")
            val kinds = mutableListOf<String>()
            kindsArray?.let { a -> for (i in 0 until a.length()) kinds += a.optString(i) }
            val migrated = o?.optBoolean("alertKindsV219Migrated", false) ?: false
            val baseKinds = when {
                kindsArray == null -> DEFAULT_ALERT_KINDS.filter { it !in listOf("jwc", "schedule") || migrated }
                else -> kinds.filter { it in DEFAULT_ALERT_KINDS }
            }
            val validKindsV219 = if (!migrated) (baseKinds + listOf("jwc", "schedule")).distinct() else baseKinds
            val migratedV220 = o?.optBoolean("alertKindsV220Migrated", false) ?: false
            val validKinds = if (!migratedV220) (validKindsV219 + listOf("period", "library", "sport")).distinct() else validKindsV219
            val migratedV224 = o?.optBoolean("alertKindsV224Migrated", false) ?: false
            val validKindsV224 = if (!migratedV224) (validKinds + listOf("exam_calendar", "campus_notices", "run")).distinct() else validKinds
            val migratedV233 = o?.optBoolean("alertKindsV233Migrated", false) ?: false
            val validKindsV233 = if (!migratedV233) (validKindsV224 + MorningBriefingLogic.KIND).distinct() else validKindsV224
            val services = mutableListOf<CampusServiceEntry>()
            o?.optJSONArray("customServices")?.let { a ->
                for (i in 0 until a.length()) {
                    val entry = CampusServiceEntry.fromJson(a.optJSONObject(i) ?: continue)
                    if (entry.name.isNotBlank() && entry.url.startsWith("http", ignoreCase = true)) services += entry
                }
            }
            val homeQuick = o?.optJSONArray("homeQuickKeys")?.let { arr ->
                val raw = mutableListOf<String>()
                for (i in 0 until arr.length()) raw += arr.optString(i)
                HomeQuickActionCatalog.sanitizeKeys(raw)
            } ?: HomeQuickActionCatalog.DEFAULT_KEYS
            return AppSettings(
                darkMode = o?.optString("darkMode", "system")?.takeIf { it in setOf("system", "light", "dark") } ?: "system",
                accentName = o?.optString("accentName", "green")?.takeIf { it in ACCENT_NAMES } ?: "green",
                navOrder = validNav,
                updateManifestUrl = o?.optString("updateManifestUrl").orEmpty(),
                skippedVersionCode = o?.optInt("skippedVersionCode", 0) ?: 0,
                skippedVersionName = o?.optString("skippedVersionName").orEmpty().take(40),
                lastUpdateAutoCheckAt = (o?.optLong("lastUpdateAutoCheckAt", 0L) ?: 0L).coerceAtLeast(0L),
                autoUpdateCheck = o?.optBoolean("autoUpdateCheck", true) ?: true,
                autoUpdateConfigured = o?.optBoolean("autoUpdateConfigured", false) ?: false,
                backgroundSync = o?.optBoolean("backgroundSync", true) ?: true,
                semesterStartDate = o?.optString("semesterStartDate").orEmpty(),
                totalWeeks = o?.optInt("totalWeeks", 20)?.coerceIn(1, 30) ?: 20,
                periodTimes = periods.take(12),
                alertKinds = validKindsV233,
                quietStartHour = o?.optInt("quietStartHour", -1)?.let { if (it in -1..23) it else -1 } ?: -1,
                quietEndHour = o?.optInt("quietEndHour", -1)?.let { if (it in -1..23) it else -1 } ?: -1,
                classBeforeMinutes = o?.optInt("classBeforeMinutes", 10)?.coerceIn(0, 60) ?: 10,
                backupReminderDays = o?.optInt("backupReminderDays", 3)?.coerceIn(0, 30) ?: 3,
                targetCredits = runCatching { o?.optDouble("targetCredits", 0.0) ?: 0.0 }.getOrDefault(0.0).coerceIn(0.0, 500.0),
                customServices = services.take(20),
                parcelReminderHours = (o?.optInt("parcelReminderHours", 24) ?: 24).coerceIn(0, 168),
                alertKindsV219Migrated = true, // 迁移执行后统一标记为已迁移（o 为 null 的新装场景同样为 true）
                alertKindsV220Migrated = true,
                alertKindsV224Migrated = true,
                morningBriefHour = (o?.optInt("morningBriefHour", 7) ?: 7).coerceIn(0, 23),
                animeTheme = AnimeThemeConfig.fromJson(o?.optJSONObject("animeTheme"))
                    .also { AnimeCustomPaletteRegistry.sync(it.customPalettes) },
                homeQuickKeys = homeQuick,
                homeQuickColumns = HomeQuickActionCatalog.setColumns(o?.optInt("homeQuickColumns", 5) ?: 5),
                homeQuickCompact = o?.optBoolean("homeQuickCompact", true) ?: true,
            )
        }
    }
}

enum class LedgerType { EXPENSE, INCOME }

val EXPENSE_CATEGORIES = listOf("餐饮", "交通", "购物", "学习", "娱乐", "通讯", "医疗", "其他")
val INCOME_CATEGORIES = listOf("生活费", "奖学金", "兼职", "其他")
val TODO_CATEGORIES = listOf("学习", "生活", "社团", "其他")

data class LedgerEntry(
    val id: String = UUID.randomUUID().toString(),
    val type: LedgerType = LedgerType.EXPENSE,
    val category: String = "餐饮",
    val amount: Double = 0.0,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("type", type.name.lowercase())
        .put("category", category)
        .put("amount", amount)
        .put("note", note)
        .put("timestamp", timestamp)

    companion object {
        fun fromJson(o: JSONObject): LedgerEntry {
            val type = runCatching { LedgerType.valueOf(o.optString("type", "expense").uppercase()) }.getOrDefault(LedgerType.EXPENSE)
            return LedgerEntry(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                type = type,
                category = o.optString("category").ifBlank { if (type == LedgerType.EXPENSE) "餐饮" else "生活费" },
                amount = o.optDouble("amount", 0.0).let { if (it.isNaN() || it < 0.0) 0.0 else it },
                note = o.optString("note"),
                timestamp = o.optLong("timestamp", System.currentTimeMillis()),
            )
        }
    }
}

data class TodoItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val category: String = "学习",
    val dueDate: String = "",
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("category", category)
        .put("dueDate", dueDate)
        .put("done", done)
        .put("createdAt", createdAt)

    companion object {
        fun fromJson(o: JSONObject) = TodoItem(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            title = o.optString("title"),
            category = o.optString("category").ifBlank { "学习" },
            dueDate = o.optString("dueDate"),
            done = o.optBoolean("done", false),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        )
    }
}

data class FriendTimetable(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "好友",
    val courses: List<Course> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("courses", JSONArray().also { a -> courses.forEach { a.put(it.toJson()) } })
        .put("createdAt", createdAt)

    companion object {
        fun fromJson(o: JSONObject): FriendTimetable {
            val list = mutableListOf<Course>()
            o.optJSONArray("courses")?.let { a -> for (i in 0 until a.length()) list += Course.fromJson(a.getJSONObject(i)) }
            return FriendTimetable(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                name = o.optString("name").ifBlank { "好友" },
                courses = list,
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }
    }
}

data class LifeSettings(
    val monthlyBudget: Double = 1500.0,
    val lowBalanceThreshold: Double = 10.0,
    val wanxiaoAccount: String = "",
    val wanxiaoRoomVerify: String = "",
    val wanxiaoRoomName: String = "",
    val energyPhone: String = "",
    val energyRoomId: String = "",
    val energyRoomName: String = "",
    val energyCostType: Int = 0,
    val energyUserId: Int = 0,
    val lightingRoomVerify: String = "",
    val lightingRoomName: String = "",
    val lightingPathLabel: String = "",
    val lightingSchoolCode: String = "284",
    val lightingPayProId: String = "6990",
    val lightingBusinessType: String = "2",
    val cloudAirconRoomVerify: String = "",
    val cloudAirconRoomName: String = "",
    val cloudAirconPathLabel: String = "",
    val cloudAirconSchoolCode: String = "284",
    val cloudAirconPayProId: String = "6946",
    val cloudAirconBusinessType: String = "2",
) {
    fun toJson(): JSONObject = JSONObject().put("monthlyBudget", monthlyBudget).put("lowBalanceThreshold", lowBalanceThreshold)
        .put("wanxiaoAccount", wanxiaoAccount).put("wanxiaoRoomVerify", wanxiaoRoomVerify).put("wanxiaoRoomName", wanxiaoRoomName)
        .put("energyPhone", energyPhone).put("energyRoomId", energyRoomId).put("energyRoomName", energyRoomName)
        .put("energyCostType", energyCostType).put("energyUserId", energyUserId)
        .put("lightingRoomVerify", lightingRoomVerify).put("lightingRoomName", lightingRoomName).put("lightingPathLabel", lightingPathLabel)
        .put("lightingSchoolCode", lightingSchoolCode).put("lightingPayProId", lightingPayProId).put("lightingBusinessType", lightingBusinessType)
        .put("cloudAirconRoomVerify", cloudAirconRoomVerify).put("cloudAirconRoomName", cloudAirconRoomName)
        .put("cloudAirconPathLabel", cloudAirconPathLabel).put("cloudAirconSchoolCode", cloudAirconSchoolCode)
        .put("cloudAirconPayProId", cloudAirconPayProId).put("cloudAirconBusinessType", cloudAirconBusinessType)

    companion object {
        fun fromJson(o: JSONObject?) = LifeSettings(
            monthlyBudget = o?.optDouble("monthlyBudget", 1500.0)?.let { if (it.isNaN() || it < 0.0) 1500.0 else it } ?: 1500.0,
            lowBalanceThreshold = o?.optDouble("lowBalanceThreshold", 10.0)?.let { if (it.isNaN() || it < 0.0) 10.0 else it } ?: 10.0,
            wanxiaoAccount = o?.optString("wanxiaoAccount").orEmpty(),
            wanxiaoRoomVerify = o?.optString("wanxiaoRoomVerify").orEmpty(),
            wanxiaoRoomName = o?.optString("wanxiaoRoomName").orEmpty(),
            energyPhone = o?.optString("energyPhone").orEmpty(),
            energyRoomId = o?.optString("energyRoomId").orEmpty(),
            energyRoomName = o?.optString("energyRoomName").orEmpty(),
            energyCostType = (o?.optInt("energyCostType", 0) ?: 0).coerceIn(0, 3),
            energyUserId = (o?.optInt("energyUserId", 0) ?: 0).coerceAtLeast(0),
            lightingRoomVerify = o?.optString("lightingRoomVerify").orEmpty(),
            lightingRoomName = o?.optString("lightingRoomName").orEmpty(),
            lightingPathLabel = o?.optString("lightingPathLabel").orEmpty(),
            lightingSchoolCode = o?.optString("lightingSchoolCode").orEmpty().ifBlank { "284" },
            lightingPayProId = o?.optString("lightingPayProId").orEmpty().ifBlank { "6990" },
            lightingBusinessType = o?.optString("lightingBusinessType").orEmpty().ifBlank { "2" },
            cloudAirconRoomVerify = o?.optString("cloudAirconRoomVerify").orEmpty(),
            cloudAirconRoomName = o?.optString("cloudAirconRoomName").orEmpty(),
            cloudAirconPathLabel = o?.optString("cloudAirconPathLabel").orEmpty(),
            cloudAirconSchoolCode = o?.optString("cloudAirconSchoolCode").orEmpty().ifBlank { "284" },
            cloudAirconPayProId = o?.optString("cloudAirconPayProId").orEmpty().ifBlank { "6946" },
            cloudAirconBusinessType = o?.optString("cloudAirconBusinessType").orEmpty().ifBlank { "2" },
        )
    }
}

data class ParcelItem(
    val id: String = UUID.randomUUID().toString(),
    val station: String = "",
    val pickupCode: String = "",
    val shelf: String = "",
    val carrier: String = "",
    val rawText: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val picked: Boolean = false,
    val trackingNo: String = "",
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("station", station).put("pickupCode", pickupCode).put("shelf", shelf).put("carrier", carrier).put("rawText", rawText).put("createdAt", createdAt).put("picked", picked).put("trackingNo", trackingNo)
    companion object {
        fun fromJson(o: JSONObject) = ParcelItem(o.optString("id").ifBlank { UUID.randomUUID().toString() }, o.optString("station"), o.optString("pickupCode"), o.optString("shelf"), o.optString("carrier"), o.optString("rawText"), o.optLong("createdAt", System.currentTimeMillis()), o.optBoolean("picked", false), o.optString("trackingNo"))
    }
}

data class ElectricityReading(
    val id: String = UUID.randomUUID().toString(),
    val balance: Double = 0.0,
    val recordedAt: Long = System.currentTimeMillis(),
    val note: String = "",
    val unit: String = "CNY",
    val source: String = "manual",
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("balance", balance).put("recordedAt", recordedAt).put("note", note).put("unit", unit).put("source", source)
    companion object {
        fun fromJson(o: JSONObject) = ElectricityReading(o.optString("id").ifBlank { UUID.randomUUID().toString() }, o.optDouble("balance", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it }, o.optLong("recordedAt", System.currentTimeMillis()), o.optString("note"), o.optString("unit", "CNY"), o.optString("source", "manual"))
    }
}

data class CountdownEvent(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val targetDate: String = "",
    val template: String = "custom",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("title", title).put("targetDate", targetDate).put("template", template).put("note", note).put("createdAt", createdAt)
    companion object {
        fun fromJson(o: JSONObject) = CountdownEvent(o.optString("id").ifBlank { UUID.randomUUID().toString() }, o.optString("title"), o.optString("targetDate"), o.optString("template", "custom"), o.optString("note"), o.optLong("createdAt", System.currentTimeMillis()))
    }
}

/**
 * 电表读数快照（v2.14.0）：保留每次自动查询的剩余电量、当日用电与上游返回的近日用电明细，
 * 供趋势图与月账单预测使用；与手动 [ElectricityReading] 分开存储，互不覆盖。
 */
data class ElectricitySnapshot(
    val id: String = UUID.randomUUID().toString(),
    /** lighting / energy / wanxiao */
    val source: String = "wanxiao",
    /** 房间稳定标识：完美校园为 roomverify，智慧能源为 roomId */
    val roomKey: String = "",
    val roomName: String = "",
    val remainingKwh: Double = 0.0,
    val todayUse: Double = 0.0,
    val monthKwh: Double = 0.0,
    val monthCost: Double = 0.0,
    val capturedAt: Long = System.currentTimeMillis(),
    val dailyUse: List<WanxiaoUsage> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("source", source)
        .put("roomKey", roomKey)
        .put("roomName", roomName)
        .put("remainingKwh", remainingKwh)
        .put("todayUse", todayUse)
        .put("monthKwh", monthKwh)
        .put("monthCost", monthCost)
        .put("capturedAt", capturedAt)
        .put("dailyUse", JSONArray().also { a ->
            dailyUse.forEach { u -> a.put(JSONObject().put("day", u.day).put("weekday", u.weekday).put("kwh", u.kwh)) }
        })

    companion object {
        private fun safe(v: Double): Double = if (v.isNaN() || v.isInfinite() || v < 0.0) 0.0 else v

        fun fromJson(o: JSONObject): ElectricitySnapshot {
            val daily = mutableListOf<WanxiaoUsage>()
            o.optJSONArray("dailyUse")?.let { a ->
                for (i in 0 until a.length()) {
                    val u = a.optJSONObject(i) ?: continue
                    val kwh = safe(u.optDouble("kwh", 0.0))
                    val day = u.optString("day")
                    if (day.isNotBlank()) daily += WanxiaoUsage(day, u.optString("weekday"), kwh)
                }
            }
            return ElectricitySnapshot(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                source = o.optString("source", "wanxiao").ifBlank { "wanxiao" },
                roomKey = o.optString("roomKey"),
                roomName = o.optString("roomName"),
                remainingKwh = safe(o.optDouble("remainingKwh", 0.0)),
                todayUse = safe(o.optDouble("todayUse", 0.0)),
                monthKwh = safe(o.optDouble("monthKwh", 0.0)),
                monthCost = safe(o.optDouble("monthCost", 0.0)),
                capturedAt = o.optLong("capturedAt", System.currentTimeMillis()),
                dailyUse = daily,
            )
        }

        fun fromMeter(meter: WanxiaoMeter, now: Long = System.currentTimeMillis()): ElectricitySnapshot = ElectricitySnapshot(
            source = "wanxiao",
            roomKey = meter.roomVerify,
            roomName = meter.roomName,
            remainingKwh = safe(meter.remainingKwh),
            todayUse = safe(meter.todayUse),
            capturedAt = now,
            dailyUse = meter.weekUse.filter { it.day.isNotBlank() && it.kwh.isFinite() && it.kwh >= 0.0 }.take(31),
        )

        fun fromEnergy(summary: EnergySummary, roomId: String, now: Long = System.currentTimeMillis()): ElectricitySnapshot = ElectricitySnapshot(
            source = "energy",
            roomKey = roomId,
            roomName = summary.roomName,
            remainingKwh = safe(summary.capacityKwh),
            monthKwh = safe(summary.monthKwh),
            monthCost = safe(summary.monthCost),
            capturedAt = now,
        )
    }
}

data class PersistedState(
    val profile: StudentProfile = StudentProfile(),
    val semester: SemesterInfo = SemesterInfo(),
    val courses: List<Course> = emptyList(),
    val grades: List<GradeRecord> = emptyList(),
    val exams: List<ExamRecord> = emptyList(),
    val ledgerEntries: List<LedgerEntry> = emptyList(),
    val todos: List<TodoItem> = emptyList(),
    val friends: List<FriendTimetable> = emptyList(),
    val parcels: List<ParcelItem> = emptyList(),
    val electricityReadings: List<ElectricityReading> = emptyList(),
    val electricitySnapshots: List<ElectricitySnapshot> = emptyList(),
    val countdowns: List<CountdownEvent> = emptyList(),
    val lifeSettings: LifeSettings = LifeSettings(),
    val settings: AppSettings = AppSettings(),
    val favoriteBuildings: List<String> = emptyList(),
    val favoriteRooms: List<String> = emptyList(),
    val isDemo: Boolean = false,
    val lastSyncAt: Long = 0L,
    val warnings: List<String> = emptyList(),
    val cacheIntegrity: String = "",
) {
    /**
     * 离线缓存完整性摘要：只对课表/成绩/考试/电费快照与设置等核心数据取 SHA-256，
     * 不覆盖备注类字段，避免用户改备注导致误判为缓存损坏。
     */
    fun integrityPayload(): JSONObject = JSONObject()
        .put("profile", profile.toJson())
        .put("semester", semester.toJson())
        .put("courses", JSONArray().also { a -> courses.forEach { a.put(it.toJson()) } })
        .put("grades", JSONArray().also { a -> grades.forEach { a.put(it.toJson()) } })
        .put("exams", JSONArray().also { a -> exams.forEach { a.put(it.toJson()) } })
        .put("electricityReadings", JSONArray().also { a -> electricityReadings.forEach { a.put(it.toJson()) } })
        .put("electricitySnapshots", JSONArray().also { a -> electricitySnapshots.forEach { a.put(it.toJson()) } })
        .put("settings", settings.toJson())

    fun computeIntegrity(): String {
        val payload = integrityPayload().toString().toByteArray(Charsets.UTF_8)
        return MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
    }

    fun withIntegrity(): PersistedState = copy(cacheIntegrity = computeIntegrity())

    fun isIntegrityValid(): Boolean = cacheIntegrity.isBlank() || cacheIntegrity.equals(computeIntegrity(), true)

    fun toJson(): JSONObject = JSONObject()
        .put("schema", 8)
        .put("cacheIntegrity", cacheIntegrity.ifBlank { computeIntegrity() })
        .put("profile", profile.toJson())
        .put("semester", semester.toJson())
        .put("courses", JSONArray().also { a -> courses.forEach { a.put(it.toJson()) } })
        .put("grades", JSONArray().also { a -> grades.forEach { a.put(it.toJson()) } })
        .put("exams", JSONArray().also { a -> exams.forEach { a.put(it.toJson()) } })
        .put("ledger", JSONArray().also { a -> ledgerEntries.forEach { a.put(it.toJson()) } })
        .put("todos", JSONArray().also { a -> todos.forEach { a.put(it.toJson()) } })
        .put("friends", JSONArray().also { a -> friends.forEach { a.put(it.toJson()) } })
        .put("parcels", JSONArray().also { a -> parcels.forEach { a.put(it.toJson()) } })
        .put("electricityReadings", JSONArray().also { a -> electricityReadings.forEach { a.put(it.toJson()) } })
        .put("electricitySnapshots", JSONArray().also { a -> electricitySnapshots.forEach { a.put(it.toJson()) } })
        .put("countdowns", JSONArray().also { a -> countdowns.forEach { a.put(it.toJson()) } })
        .put("lifeSettings", lifeSettings.toJson())
        .put("settings", settings.toJson())
        .put("favoriteBuildings", JSONArray(favoriteBuildings))
        .put("favoriteRooms", JSONArray(favoriteRooms))
        .put("isDemo", isDemo)
        .put("lastSyncAt", lastSyncAt)
        .put("warnings", JSONArray(warnings))

    companion object {
        fun fromJson(text: String): PersistedState? = runCatching {
            val o = JSONObject(text)
            val courses = mutableListOf<Course>()
            o.optJSONArray("courses")?.let { a -> for (i in 0 until a.length()) courses += Course.fromJson(a.getJSONObject(i)) }
            val grades = mutableListOf<GradeRecord>()
            o.optJSONArray("grades")?.let { a -> for (i in 0 until a.length()) grades += GradeRecord.fromJson(a.getJSONObject(i)) }
            val exams = mutableListOf<ExamRecord>()
            o.optJSONArray("exams")?.let { a -> for (i in 0 until a.length()) exams += ExamRecord.fromJson(a.getJSONObject(i)) }
            val ledger = mutableListOf<LedgerEntry>()
            o.optJSONArray("ledger")?.let { a -> for (i in 0 until a.length()) ledger += LedgerEntry.fromJson(a.getJSONObject(i)) }
            val todos = mutableListOf<TodoItem>()
            o.optJSONArray("todos")?.let { a -> for (i in 0 until a.length()) todos += TodoItem.fromJson(a.getJSONObject(i)) }
            val friends = mutableListOf<FriendTimetable>()
            o.optJSONArray("friends")?.let { a -> for (i in 0 until a.length()) friends += FriendTimetable.fromJson(a.getJSONObject(i)) }
            val parcels = mutableListOf<ParcelItem>()
            o.optJSONArray("parcels")?.let { a -> for (i in 0 until a.length()) parcels += ParcelItem.fromJson(a.getJSONObject(i)) }
            val readings = mutableListOf<ElectricityReading>()
            o.optJSONArray("electricityReadings")?.let { a -> for (i in 0 until a.length()) readings += ElectricityReading.fromJson(a.getJSONObject(i)) }
            val snapshots = mutableListOf<ElectricitySnapshot>()
            o.optJSONArray("electricitySnapshots")?.let { a -> for (i in 0 until a.length()) snapshots += ElectricitySnapshot.fromJson(a.getJSONObject(i)) }
            val countdowns = mutableListOf<CountdownEvent>()
            o.optJSONArray("countdowns")?.let { a -> for (i in 0 until a.length()) countdowns += CountdownEvent.fromJson(a.getJSONObject(i)) }
            val warnings = mutableListOf<String>()
            o.optJSONArray("warnings")?.let { a -> for (i in 0 until a.length()) warnings += a.optString(i) }
            val favBuildings = mutableListOf<String>()
            o.optJSONArray("favoriteBuildings")?.let { a -> for (i in 0 until a.length()) a.optString(i).trim().takeIf { it.isNotEmpty() }?.let { if (it !in favBuildings) favBuildings += it } }
            val favRooms = mutableListOf<String>()
            o.optJSONArray("favoriteRooms")?.let { a -> for (i in 0 until a.length()) a.optString(i).trim().takeIf { it.isNotEmpty() }?.let { if (it !in favRooms) favRooms += it } }
            PersistedState(
                profile = StudentProfile.fromJson(o.optJSONObject("profile")),
                semester = SemesterInfo.fromJson(o.optJSONObject("semester")),
                courses = courses,
                grades = grades,
                exams = exams,
                ledgerEntries = ledger,
                todos = todos,
                friends = friends,
                parcels = parcels,
                electricityReadings = readings,
                electricitySnapshots = snapshots,
                countdowns = countdowns,
                lifeSettings = LifeSettings.fromJson(o.optJSONObject("lifeSettings")),
                settings = AppSettings.fromJson(o.optJSONObject("settings")),
                favoriteBuildings = favBuildings.take(50),
                favoriteRooms = favRooms.take(200),
                isDemo = o.optBoolean("isDemo", false),
                lastSyncAt = o.optLong("lastSyncAt", 0L),
                warnings = warnings,
                cacheIntegrity = o.optString("cacheIntegrity"),
            )
        }.getOrNull()
    }
}
