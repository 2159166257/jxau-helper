package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate

/**
 * 调休补课规则（纯 Kotlin 核心 + SharedPreferences 存储）。
 * rules: key = ISO 日期（yyyy-MM-dd），value = 0（放假/停课）或 1..7（按周几上课）。
 * weekOverrides: key = ISO 日期，value = 指定第几周（缺省用 DateUtils.currentWeek）。
 * 规则保存在本机，请按教务处/辅导员正式调休通知手动录入，不代表教务系统自动下发。
 */
object HolidayAdjust {
    const val OFF = 0

    fun normalizeRules(raw: Map<String, Int>): Map<String, Int> = buildMap {
        for ((k, v) in raw) {
            val d = DateUtils.parseDate(k.trim()) ?: continue
            if (v in 0..7) put(d.toString(), v)
        }
    }

    fun vacationRanges(): List<Pair<LocalDate, LocalDate>> = SchoolCalendar.EVENTS
        .filter { it.id in setOf("winter_vac", "summer_vac") && it.endDate.isNotBlank() }
        .mapNotNull { e ->
            val s = DateUtils.parseDate(e.startDate)
            val en = DateUtils.parseDate(e.endDate)
            if (s != null && en != null) s to en else null
        }

    fun isOfficialSchoolBreak(date: LocalDate): Boolean = vacationRanges().any { (s, e) -> !date.isBefore(s) && !date.isAfter(e) }

    fun effectiveDayOfWeek(
        date: LocalDate,
        rules: Map<String, Int>,
        skipOfficialBreaks: Boolean = false,
    ): Int {
        val explicit = rules[date.toString()]
        if (explicit != null && explicit in 0..7) return explicit
        if (skipOfficialBreaks && isOfficialSchoolBreak(date)) return OFF
        return date.dayOfWeek.value
    }

    fun effectiveWeek(
        settings: AppSettings,
        fallbackWeek: Int,
        date: LocalDate,
        weekOverrides: Map<String, Int> = emptyMap(),
    ): Int {
        val explicitWeek = weekOverrides[date.toString()]
        return if (explicitWeek != null && explicitWeek in 1..30) explicitWeek
        else DateUtils.currentWeek(settings, fallbackWeek, date)
    }

    fun coursesOn(
        date: LocalDate,
        courses: List<Course>,
        settings: AppSettings,
        fallbackWeek: Int,
        rules: Map<String, Int>,
        weekOverrides: Map<String, Int> = emptyMap(),
        skipOfficialBreaks: Boolean = false,
    ): List<Course> {
        val day = effectiveDayOfWeek(date, rules, skipOfficialBreaks)
        if (day == OFF) return emptyList()
        val week = effectiveWeek(settings, fallbackWeek, date, weekOverrides)
        if (week !in 1..30) return emptyList()
        return courses.filter { it.day == day && it.start in 1..12 && it.end in it.start..12 && it.activeIn(week) }.sortedBy { it.start }
    }

    fun shortDayLabel(day: Int): String = when (day) {
        0 -> "放假"
        in 1..7 -> "周" + "一二三四五六日"[day - 1]
        else -> "周?"
    }

    /** 生成一条调休规则的中文说明，例如 “放假（不上课）” / “按周三课表上课（第 9 周）”。 */
    fun describeRule(date: LocalDate, dayOfWeek: Int, weekOverride: Int?, settings: AppSettings, fallbackWeek: Int, skipOfficialBreaks: Boolean = false): String {
        val eff = effectiveDayOfWeek(date, mapOf(date.toString() to dayOfWeek), false)
        val actualDay = date.dayOfWeek.value
        val week = effectiveWeek(settings, fallbackWeek, date, if (weekOverride != null) mapOf(date.toString() to weekOverride) else emptyMap())
        val base = if (eff == OFF) "放假 / 停课（无课）" else "按${shortDayLabel(eff)}课表上课"
        val tag = when {
            eff == OFF && actualDay == OFF -> base
            eff != OFF && eff != actualDay -> "调休补课 · $base（第 $week 周）"
            eff == OFF -> base
            skipOfficialBreaks && isOfficialSchoolBreak(date) -> "$base（假期内调课）"
            else -> "$base（常规周${shortDayLabel(actualDay)} · 第 $week 周）"
        }
        return tag
    }

    /**
     * 批量文本解析，每行一条，兼容：
     * “2026-10-01 放假”、“10月9日 上周三”、“10-10 3”、“2027-01-18:0”、“9月25日 补周五”。
     */
    fun parseBulkInput(text: String, defaultYear: Int): List<Pair<String, Int>> {
        val out = LinkedHashMap<String, Int>()
        val dateRe = Regex("""(?:(\d{4})\s*[-/年]\s*)?(\d{1,2})\s*[-/月]\s*(\d{1,2})\s*日?""")
        val weekdayWords = mapOf('一' to 1, '二' to 2, '三' to 3, '四' to 4, '五' to 5, '六' to 6, '日' to 7, '天' to 7)
        for (line in text.lineSequence()) {
            val l = line.trim()
            if (l.isEmpty() || l.startsWith("#")) continue
            val m = dateRe.find(l) ?: continue
            val year = m.groupValues[1].toIntOrNull() ?: defaultYear
            val month = m.groupValues[2].toIntOrNull() ?: continue
            val dayNum = m.groupValues[3].toIntOrNull() ?: continue
            val date = runCatching { LocalDate.of(year, month, dayNum) }.getOrNull() ?: continue
            val rest = l.substring(m.range.last + 1)
            val dayValue: Int = when {
                rest.contains("放假") || rest.contains("停课") || rest.contains("休息") || Regex("""(^|[\s:：=])0($|[\s])""").containsMatchIn(rest) -> 0
                else -> {
                    val wm = Regex("""(?:周|星期)([一二三四五六日天1-7])""").find(rest)
                    if (wm != null) {
                        val ch = wm.groupValues[1][0]
                        if (ch.isDigit()) ch.digitToInt().coerceIn(1, 7) else (weekdayWords[ch] ?: 1)
                    } else {
                        val num = Regex("""\d+""").find(rest)?.value?.toIntOrNull()
                        if (num != null && num in 0..7) num else continue
                    }
                }
            }
            out[date.toString()] = dayValue
        }
        return out.toList()
    }
}

class HolidayAdjustStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", true)
        set(v) { prefs.edit().putBoolean("enabled", v).apply() }

    var skipOfficialBreaks: Boolean
        get() = prefs.getBoolean("skip_official_breaks", true)
        set(v) { prefs.edit().putBoolean("skip_official_breaks", v).apply() }

    fun rules(): Map<String, Int> {
        val obj = runCatching { JSONObject(prefs.getString("rules_json", "{}")) }.getOrDefault(JSONObject())
        val out = mutableMapOf<String, Int>()
        for (k in obj.keys()) out[k] = obj.optInt(k, -1)
        return HolidayAdjust.normalizeRules(out)
    }

    fun weekOverrides(): Map<String, Int> {
        val obj = runCatching { JSONObject(prefs.getString("week_overrides_json", "{}")) }.getOrDefault(JSONObject())
        val out = mutableMapOf<String, Int>()
        for (k in obj.keys()) {
            val v = obj.optInt(k, 0)
            if (DateUtils.parseDate(k) != null && v in 1..30) out[k] = v
        }
        return out
    }

    fun putRule(dateIso: String, dayOfWeek: Int, weekOverride: Int? = null) {
        val d = DateUtils.parseDate(dateIso) ?: return
        val rObj = runCatching { JSONObject(prefs.getString("rules_json", "{}")) }.getOrDefault(JSONObject())
        rObj.put(d.toString(), dayOfWeek.coerceIn(0, 7))
        val wObj = runCatching { JSONObject(prefs.getString("week_overrides_json", "{}")) }.getOrDefault(JSONObject())
        if (weekOverride != null && weekOverride in 1..30) wObj.put(d.toString(), weekOverride) else wObj.remove(d.toString())
        prefs.edit().putString("rules_json", rObj.toString()).putString("week_overrides_json", wObj.toString()).apply()
    }

    fun removeRule(dateIso: String) {
        val rObj = runCatching { JSONObject(prefs.getString("rules_json", "{}")) }.getOrDefault(JSONObject())
        rObj.remove(dateIso)
        val wObj = runCatching { JSONObject(prefs.getString("week_overrides_json", "{}")) }.getOrDefault(JSONObject())
        wObj.remove(dateIso)
        prefs.edit().putString("rules_json", rObj.toString()).putString("week_overrides_json", wObj.toString()).apply()
    }

    fun clearAll() {
        prefs.edit().putString("rules_json", "{}").putString("week_overrides_json", "{}").apply()
    }

    companion object {
        const val PREFS_NAME = "jxau_holiday_adjust"
    }
}
