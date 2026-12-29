package com.qingmiao.jxau.data

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 统一考试与考证日历：合并课表关联考试提醒、用户自定义考试/考证、校历考试周与公共考证窗口提示。
 * 注：CET/计算机二级/研究生初试等时间为根据历年规律整理的参考窗口，报名与考试以官方通知为准。
 */
data class ExamPlanItem(
    val id: String,
    val title: String,
    val kind: String, // 考试 / 四六级 / 计算机 / 考研 / 校历
    val date: String, // yyyy-MM-dd
    val timeText: String = "",
    val location: String = "",
    val official: Boolean = false,
    val note: String = "",
) {
    fun localDate(): LocalDate? = runCatching { LocalDate.parse(date.take(10)) }.getOrNull()
    fun daysLeft(today: LocalDate = LocalDate.now()): Long? = localDate()?.let { ChronoUnit.DAYS.between(today, it) }

    fun toJson(): org.json.JSONObject = org.json.JSONObject()
        .put("id", id).put("title", title).put("kind", kind).put("date", date)
        .put("timeText", timeText).put("location", location).put("official", official).put("note", note)

    companion object {
        fun fromJson(o: org.json.JSONObject) = ExamPlanItem(
            id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
            title = o.optString("title"),
            kind = o.optString("kind").ifBlank { "考试" },
            date = o.optString("date"),
            timeText = o.optString("timeText"),
            location = o.optString("location"),
            official = o.optBoolean("official", false),
            note = o.optString("note"),
        )
    }
}

object ExamCalendarEngine {
    /** 根据官方校历生成学期考试周窗口；具体科目时间仍以教务排考通知为准。 */
    fun officialExamWindows(today: LocalDate = LocalDate.now()): List<ExamPlanItem> =
        SchoolCalendar.EVENTS.filter { it.kind == "exam" || it.title.contains("考试") }.map { ev ->
            ExamPlanItem(
                id = "cal_exam_${ev.id}",
                title = ev.title,
                kind = "校历",
                date = ev.startDate.take(10),
                timeText = if (ev.endDate.isNotBlank()) "至 ${ev.endDate.take(10)}" else "",
                location = "考场以教务排考通知为准",
                official = true,
                note = "校历考试周区间，非具体单科考场；请在教务系统核对个人排考。",
            )
        }.sortedBy { it.date }

    /** 按年份生成常见国家级考试参考窗口（以官网最终公告为准，避免写成精确无误日期）。 */
    fun annualReferenceEvents(year: Int): List<ExamPlanItem> = listOf(
        ExamPlanItem("ref_ntcet_s_$year", "上半年中小学教师资格笔试（参考窗口）", "考证", "$year-03-08", "", "中国教育考试网", false, "参考窗口，具体日期以中国教育考试网公告为准。"),
        ExamPlanItem("ref_cet_jun_$year", "上半年全国大学英语四六级笔试（参考窗口）", "四六级", "$year-06-13", "上午四级 / 下午六级", "学校考场", false, "口试通常提前一个月；报名与考试日期以教务处通知为准。"),
        ExamPlanItem("ref_ncre_mar_$year", "3月全国计算机等级考试（参考窗口）", "计算机", "$year-03-28", "分批机考", "见准考证", false, "参考窗口，以 NCRE 报名网站与准考证为准。"),
        ExamPlanItem("ref_cet_dec_$year", "下半年全国大学英语四六级笔试（参考窗口）", "四六级", "$year-12-12", "上午四级 / 下午六级", "学校考场", false, "参考窗口，报名与考试日期以教务处通知为准。"),
        ExamPlanItem("ref_npee_$year", "全国硕士研究生招生考试初试（参考窗口）", "考研", "${year + 1}-12-20", "通常 12 月下旬", "报考点见准考证", false, "参考窗口，确切时间以中国研究生招生信息网公告为准。"),
    ).sortedBy { it.date }

    fun mergeItems(custom: List<ExamPlanItem>, includeReferences: Boolean, today: LocalDate = LocalDate.now()): List<ExamPlanItem> {
        val base = custom + officialExamWindows(today)
        val all = if (includeReferences) base + annualReferenceEvents(today.year) + annualReferenceEvents(today.year + 1) else base
        val valid = all.filter { it.localDate() != null }
        return valid.sortedWith(compareBy<ExamPlanItem> { it.localDate() }.thenBy { it.timeText })
    }

    /** 仅返回未来 45 天内、且 kind 不在已忽略类型中的提醒。 */
    fun dueAlerts(custom: List<ExamPlanItem>, alertKinds: Set<String>, today: LocalDate = LocalDate.now()): List<CampusAlert> {
        val kinds = setOf("exam", "exam_calendar")
        if (kinds.none { it in alertKinds }) return emptyList()
        return custom.mapNotNull { item ->
            val left = item.daysLeft(today) ?: return@mapNotNull null
            if (left !in 0..14) return@mapNotNull null
            val label = when (left.toInt()) {
                0 -> "今天考试"
                1 -> "明天考试"
                else -> "还剩 ${left} 天"
            }
            CampusAlert(
                id = "exam_cal_${item.id}_${item.date}_${left}",
                kind = if (item.kind == "考试") "exam" else "exam_calendar",
                title = "考试提醒：${item.title}（$label）",
                body = listOf(item.date, item.timeText, item.location).filter { it.isNotBlank() }.joinToString(" · "),
                route = "exam_calendar",
                priority = if (left <= 1) 3 else 1,
            )
        }
    }
}

class ExamCalendarStore(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun items(): List<ExamPlanItem> {
        val arr = runCatching { org.json.JSONArray(prefs.getString("items", "[]")) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { runCatching { ExamPlanItem.fromJson(it) }.getOrNull() } }
    }

    fun add(item: ExamPlanItem): List<ExamPlanItem> {
        val next = (items().filterNot { it.id == item.id } + item).sortedBy { it.date }
        save(next)
        return next
    }

    fun remove(id: String): List<ExamPlanItem> {
        val next = items().filterNot { it.id == id }
        save(next)
        return next
    }

    private fun save(list: List<ExamPlanItem>) {
        val arr = org.json.JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("items", arr.toString()).apply()
    }

    companion object {
        const val PREF = "exam_calendar_v224"

        @Volatile
        private var scheduled = false

        fun schedule(context: Context) {
            if (scheduled) return
            runCatching {
                val req = androidx.work.PeriodicWorkRequestBuilder<ExamCalendarWorker>(1, java.util.concurrent.TimeUnit.DAYS).build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork("exam_calendar_remind_v224", ExistingPeriodicWorkPolicy.KEEP, req)
                scheduled = true
            }
        }
    }
}

class ExamCalendarWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result = try {
        ExamCalendarStore.schedule(applicationContext)
        val store = ExamCalendarStore(applicationContext)
        val settings = runCatching { LocalStore(applicationContext).load()?.settings }.getOrNull() ?: AppSettings()
        val alerts = ExamCalendarEngine.dueAlerts(store.items(), settings.alertKinds.toSet())
        if (alerts.isNotEmpty()) NotificationCenter(applicationContext).postAlerts(alerts, System.currentTimeMillis(), settings)
        Result.success()
    } catch (_: Exception) {
        Result.retry()
    }
}
