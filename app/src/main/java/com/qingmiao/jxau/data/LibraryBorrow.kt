package com.qingmiao.jxau.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class LibraryBorrowRecord(
    val id: String,
    val title: String,
    val dueDate: String, // yyyy-MM-dd
    val barcode: String = "",
    val note: String = "",
    val returned: Boolean = false,
) {
    val isValidDate: Boolean get() = DateUtils.parseDate(dueDate) != null

    fun daysLeft(today: LocalDate = LocalDate.now()): Long? {
        val d = DateUtils.parseDate(dueDate) ?: return null
        return ChronoUnit.DAYS.between(today, d)
    }

    fun isOverdue(today: LocalDate = LocalDate.now()): Boolean {
        val left = daysLeft(today) ?: return false
        return left < 0 && !returned
    }

    fun urgencyLabel(today: LocalDate = LocalDate.now()): String {
        if (returned) return "已归还"
        val left = daysLeft(today) ?: return "日期待定"
        return when {
            left < 0L -> "已逾期 ${-left} 天"
            left == 0L -> "今天到期"
            else -> "剩 $left 天到期"
        }
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("dueDate", dueDate)
        .put("barcode", barcode)
        .put("note", note)
        .put("returned", returned)

    companion object {
        fun fromJson(o: JSONObject): LibraryBorrowRecord = LibraryBorrowRecord(
            id = o.optString("id"),
            title = o.optString("title"),
            dueDate = o.optString("dueDate"),
            barcode = o.optString("barcode"),
            note = o.optString("note"),
            returned = o.optBoolean("returned", false),
        )
    }
}

/**
 * 借阅文本解析（纯 Kotlin）：支持从图书馆「我的借阅」网页/公众号复制的文本、表格（制表符）或手动粘贴的书名+日期。
 * 不代存图书馆密码，不伪造学校借阅接口返回。
 */
object LibraryBorrowParser {
    private val dateRe = Regex("""(\d{4})[-/.年](\d{1,2})[-/.月](\d{1,2})日?""")
    private val dueKeywordRe = Regex("""(应还|到期|归还|截止)[^0-9]{0,6}""")
    private val relativeDaysRe = Regex("""(?:剩余|还有)\s*(\d+)\s*天""")
    private val barcodeRe = Regex("""\b(\d{7,14})\b""")
    private val noisePrefixRe = Regex("""^(?:\d+[、.)．\s]+|题名[:：]|书名[:：]|图书[:：]|名称[:：])""")
    private val dateOnlyTokenRe = Regex("""^(\d{4}[-/.年]\d{1,2}[-/.月]\d{1,2}日?|\d{1,2}[-/.]\d{1,2}|\d{7,14}|已还|未还|在借|可续借|不可续借|续借中)$""")

    fun parse(text: String, today: LocalDate = LocalDate.now()): List<LibraryBorrowRecord> {
        if (text.isBlank()) return emptyList()
        val result = LinkedHashMap<String, LibraryBorrowRecord>()
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim().replace(Regex("""\s+"""), " ")
            if (line.isEmpty() || line.length < 5) continue
            val hasDueWord = dueKeywordRe.containsMatchIn(line)
            if (line.length < 80 && !hasDueWord && listOf("借阅日期", "应还日期", "索书号", "条码号", "序号 题名").any { line.contains(it) }) continue

            val dates = dateRe.findAll(line).mapNotNull { m ->
                val y = m.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                val mo = m.groupValues[2].toIntOrNull() ?: return@mapNotNull null
                val d = m.groupValues[3].toIntOrNull() ?: return@mapNotNull null
                runCatching { LocalDate.of(y, mo, d) }.getOrNull()?.let { it to m.range }
            }.toList()

            var due: LocalDate? = null
            if (dates.isNotEmpty()) {
                // 优先取“应还/到期”字样之后的第一个日期，否则取该行最后一个日期（借阅页通常先列借出日期再列应还日期）
                val dueMatch = dueKeywordRe.findAll(line).lastOrNull()
                due = if (dueMatch != null) {
                    dates.firstOrNull { it.second.first >= dueMatch.range.last }?.first ?: dates.last().first
                } else dates.last().first
            } else {
                val rm = relativeDaysRe.find(line)
                if (rm != null && hasDueWord || (rm != null && line.contains("到期"))) {
                    val days = rm?.groupValues?.get(1)?.toIntOrNull()
                    if (days != null) due = today.plusDays(days.toLong())
                }
            }
            val d = due ?: continue

            // 提取书名
            var title = ""
            val bookQuote = Regex("""《([^》]{1,100})》""").find(line)
            if (bookQuote != null) {
                title = bookQuote.groupValues[1]
            } else {
                // 按制表符/分号优先拆列；否则按空格拆，剔除纯日期、纯条码、状态列
                val cols = if (rawLine.contains('\t')) rawLine.split('\t') else line.split(Regex("""\s{2,}|[;；]"""))
                val candidates = (if (cols.size >= 2) cols else line.split(' ')).map { it.trim() }.filter { col ->
                    col.isNotBlank() &&
                        !dateRe.matches(col) &&
                        !dateOnlyTokenRe.matches(col) &&
                        !col.contains("到期") &&
                        !col.contains("应还") &&
                        !col.contains("日期") &&
                        !col.startsWith("http") &&
                        !barcodeRe.matches(col)
                }
                title = candidates.maxByOrNull { col -> col.count { it.code > 127 } * 3 + col.length } ?: ""
                if (title.isBlank() || title.length < 2) {
                    // 兜底：去掉日期、条码、纯数字、标点后截取前 60 字
                    var clean = line
                    for (dm in dates) clean = clean.replace(dateRe, " ")
                    clean = noisePrefixRe.replaceFirst(clean.trim(), "")
                    clean = clean.replace(barcodeRe, " ")
                    title = clean.trim(' ', '-', '|', '：', ':', '，', ',').take(60)
                }
            }
            title = title.trim().trim('"', '\'', '“', '”', '《', '》').trim()
            if (title.length < 2 || title.length > 100) continue
            val bc = barcodeRe.find(line)?.groupValues?.get(1).orEmpty()
            val key = "${title}::$d"
            if (!result.containsKey(key)) {
                result[key] = LibraryBorrowRecord(
                    id = "lb_${key.hashCode().toUInt().toString(16)}",
                    title = title,
                    dueDate = d.toString(),
                    barcode = bc,
                )
            }
        }
        return result.values.toList().sortedBy { it.dueDate }
    }
}

class LibraryBorrowStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var remindDaysBefore: Int
        get() = prefs.getInt("remind_days_before", 3).coerceIn(0, 30)
        set(v) { prefs.edit().putInt("remind_days_before", v.coerceIn(0, 30)).apply() }

    fun all(): List<LibraryBorrowRecord> {
        val arr = runCatching { JSONArray(prefs.getString("items_json", "[]")) }.getOrDefault(JSONArray())
        val list = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(LibraryBorrowRecord::fromJson) }
        return list.filter { it.title.isNotBlank() }.distinctBy { it.id }
    }

    private fun saveAll(list: List<LibraryBorrowRecord>) {
        val arr = JSONArray()
        list.take(300).forEach { arr.put(it.toJson()) }
        prefs.edit().putString("items_json", arr.toString()).apply()
    }

    fun upsert(record: LibraryBorrowRecord) {
        val cleanTitle = record.title.trim().take(100)
        if (cleanTitle.isBlank() || !record.isValidDate) return
        val clean = record.copy(title = cleanTitle, dueDate = DateUtils.parseDate(record.dueDate)!!.toString())
        val list = all().toMutableList()
        val idx = list.indexOfFirst { it.id == clean.id }
        if (idx >= 0) list[idx] = clean else list += clean
        saveAll(list)
    }

    fun importParsed(parsed: List<LibraryBorrowRecord>): Pair<Int, Int> {
        val list = all().toMutableList()
        var added = 0
        var updated = 0
        for (r in parsed) {
            val existIdx = list.indexOfFirst { !it.returned && (it.id == r.id || (it.title == r.title && it.dueDate == r.dueDate)) }
            if (existIdx >= 0) {
                if (list[existIdx].copy(barcode = r.barcode.ifBlank { list[existIdx].barcode }) != list[existIdx]) updated++
                list[existIdx] = list[existIdx].copy(barcode = r.barcode.ifBlank { list[existIdx].barcode })
            } else {
                list += r
                added++
            }
        }
        saveAll(list)
        return added to updated
    }

    fun markReturned(id: String, returned: Boolean = true) {
        saveAll(all().map { if (it.id == id) it.copy(returned = returned) else it })
    }

    fun delete(id: String) {
        saveAll(all().filterNot { it.id == id })
    }

    fun dueAlerts(today: LocalDate = LocalDate.now()): List<CampusAlert> {
        val window = remindDaysBefore
        return all().filter { !it.returned }.mapNotNull { r ->
            val left = r.daysLeft(today) ?: return@mapNotNull null
            if (left in 0L..window.toLong() || left < 0L) {
                CampusAlert(
                    id = "library_due:${r.id}:${r.dueDate}",
                    kind = "library",
                    title = if (left < 0) "图书已逾期 ${-left} 天 · 请尽快归还" else if (left == 0L) "今天有图书到期" else "图书即将到期（剩 $left 天）",
                    body = "${r.title} · 应还日期 ${r.dueDate}，点击去查看借阅清单或续借",
                    route = "library?tab=borrow",
                    priority = if (left <= 0L) 4 else 3,
                )
            } else null
        }
    }

    companion object {
        const val PREFS_NAME = "jxau_library_borrows"
    }
}

/** 图书馆座位暂离计时：不卡主线程，到点由 AlarmManager 触发 LibrarySeatReceiver 发通知。 */
object LibrarySeatTimer {
    const val PREFS_NAME = "jxau_library_seat"
    const val ACTION_SEAT_DUE = "com.qingmiao.jxau.ACTION_LIBRARY_SEAT_DUE"

    fun setTimer(context: Context, minutes: Int, label: String = "图书馆座位学习"): Long {
        val app = context.applicationContext
        val dueMs = System.currentTimeMillis() + minutes.coerceIn(1, 240) * 60_000L
        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong("due_ms", dueMs).putInt("minutes", minutes).putString("label", label).apply()
        val am = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (am != null) {
            val pi = pendingIntent(app)
            am.cancel(pi)
            try {
                val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
                if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dueMs, pi)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dueMs, pi)
            } catch (_: SecurityException) {
                runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dueMs, pi) }
            }
        }
        return dueMs
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        val am = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        runCatching { am?.cancel(pendingIntent(app, false)) }
    }

    fun dueMs(context: Context): Long =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getLong("due_ms", 0L)

    fun minutes(context: Context): Int =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt("minutes", 20)

    private fun pendingIntent(context: Context, create: Boolean = true): PendingIntent {
        val intent = Intent(context, LibrarySeatReceiver::class.java).setAction(ACTION_SEAT_DUE)
        val flags = (if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE) or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, 92021, intent, flags)
    }
}

class LibrarySeatReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != LibrarySeatTimer.ACTION_SEAT_DUE) return
        val app = context.applicationContext
        val minutes = LibrarySeatTimer.minutes(app)
        val settings = LocalStore(app).load()?.settings ?: AppSettings()
        LibrarySeatTimer.cancel(app)
        NotificationCenter(app).postAlerts(
            listOf(
                CampusAlert(
                    id = "library_seat:${System.currentTimeMillis()}",
                    kind = "library",
                    title = "图书馆座位计时到点（${minutes} 分钟）",
                    body = "暂离时间已到，快回座位看看或确认是否需要重新计时",
                    route = "library_borrow",
                    priority = 4,
                ),
            ),
            System.currentTimeMillis(), settings, force = false,
        )
    }
}
