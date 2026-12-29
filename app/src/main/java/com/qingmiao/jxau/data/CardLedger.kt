package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

/**
 * 校园卡本地只读消费账本：全部数据保存在本机 SharedPreferences，不连接任何银行卡/支付网关，
 * 不保存卡密码、支付密码或验证码。余额由用户录入的期初余额与收支记录推算，仅作个人记账参考。
 */
data class CardLedgerEntry(
    val id: String = UUID.randomUUID().toString(),
    val date: String,
    val title: String,
    val amount: Double,
    val isIncome: Boolean,
    val note: String = "",
    val source: String = "manual",
    val category: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("date", date).put("title", title)
        .put("amount", amount).put("isIncome", isIncome).put("note", note).put("source", source)
        .put("category", category)

    companion object {
        fun fromJson(o: JSONObject) = CardLedgerEntry(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            date = o.optString("date"),
            title = o.optString("title"),
            amount = o.optDouble("amount", 0.0),
            isIncome = o.optBoolean("isIncome", false),
            note = o.optString("note"),
            source = o.optString("source", "manual"),
            category = o.optString("category").let { raw -> if (raw == "null") "" else raw.trim() },
        )
    }
}

/**
 * 账本汇总。前 5 个位置参数顺序保持向后兼容，新增字段只能追加在末尾并给默认值。
 */
data class CardLedgerSummary(
    val openingBalance: Double,
    val totalIncome: Double,
    val totalExpense: Double,
    val estimatedBalance: Double,
    val monthExpense: Double,
    val monthIncome: Double = 0.0,
    val monthBudget: Double = 0.0,
)

object CardLedgerParser {
    private val DATE_RE = Regex("(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})")
    private val AMOUNT_RE = Regex("([+-])?\\s*(\\d+(?:\\.\\d{1,2})?)\\s*(?:元|¥|RMB)?")

    /**
     * 解析从校园卡 H5/完美校园账单复制的纯文本：每行尝试取日期、标题（金额前的文字）与金额。
     * 支持「2026-12-01 食堂消费 -15.50」「12-01 微信充值 +100」等；无法识别的行忽略，不编造记录。
     */
    fun parseText(text: String, fallbackDate: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())): List<CardLedgerEntry> {
        val out = mutableListOf<CardLedgerEntry>()
        text.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { raw ->
            val dateMatch = DATE_RE.find(raw)
            val date = if (dateMatch != null) {
                val y = dateMatch.groupValues[1].take(4)
                val m = dateMatch.groupValues[2].padStart(2, '0')
                val d = dateMatch.groupValues[3].padStart(2, '0')
                "$y-$m-$d"
            } else {
                val short = Regex("""\b(\d{1,2})[/-](\d{1,2})\b""").find(raw)
                if (short != null) fallbackDate.substring(0, 4) + "-" + short.groupValues[1].padStart(2, '0') + "-" + short.groupValues[2].padStart(2, '0') else fallbackDate
            }
            // 去掉日期段再找金额，避免把日期数字误认为金额
            val withoutDate = raw.replace(dateMatch?.value.orEmpty(), "")
            val m = AMOUNT_RE.find(withoutDate) ?: return@forEach
            val sign = m.groupValues[1]
            val value = m.groupValues[2].toDoubleOrNull() ?: return@forEach
            if (value <= 0 || value > 100000) return@forEach
            val isIncome = sign == "+" || raw.contains("充值") || raw.contains("收入") || raw.contains("退款") || raw.contains("补") && sign != "-"
            val title = withoutDate.replace(m.value, "").trim().trim(' ', '-', ':', '，', ',', '·').take(40).ifBlank { if (isIncome) "充值/收入" else "消费" }
            out += CardLedgerEntry(date = date, title = title, amount = value, isIncome = isIncome, source = "import")
        }
        return out
    }
}

class CardLedgerStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    var openingBalance: Double
        get() = prefs.getFloat(KEY_OPENING, 0f).toDouble()
        set(value) { prefs.edit().putFloat(KEY_OPENING, value.coerceIn(0.0, 100000.0).toFloat()).apply() }

    /** 校园卡账本月预算（元），0 表示未设置；与 LifeSettings.monthlyBudget（生活费总预算）相互独立。 */
    var monthlyBudget: Double
        get() = prefs.getFloat(KEY_MONTHLY_BUDGET, 0f).toDouble().let { if (it.isFinite() && it >= 0.0) it else 0.0 }
        set(value) {
            if (value.isFinite() && value >= 0.0) {
                prefs.edit().putFloat(KEY_MONTHLY_BUDGET, value.coerceAtMost(100_000_000.0).toFloat()).apply()
            }
        }

    fun entries(): List<CardLedgerEntry> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_ENTRIES, "[]") ?: "[]")
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(CardLedgerEntry::fromJson) }
            .sortedByDescending { it.date }
    }.getOrDefault(emptyList())

    fun add(entry: CardLedgerEntry) {
        if (entry.amount <= 0.0 || entry.amount > 100000.0) return
        val list = listOf(entry) + entries()
        saveEntries(list)
    }

    private fun saveEntries(list: List<CardLedgerEntry>) {
        val arr = JSONArray()
        list.take(500).forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }

    fun addAll(entries: List<CardLedgerEntry>): Int {
        entries.filter { it.amount > 0.0 }.forEach { e -> add(e) }
        return entries.count { it.amount > 0.0 }
    }

    fun remove(id: String) {
        val arr = JSONArray()
        entries().filterNot { it.id == id }.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }

    /** 更新单条记录的自定义分类（传空串恢复「自动识别」）并立即持久化。 */
    fun setCategory(id: String, category: String) {
        val clean = category.trim()
        val current = entries()
        if (current.none { it.id == id }) return
        saveEntries(current.map { if (it.id == id) it.copy(category = clean) else it })
    }

    fun clear() = prefs.edit().remove(KEY_ENTRIES).apply()

    fun summary(month: String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())): CardLedgerSummary {
        val list = entries()
        val income = list.filter { it.isIncome }.sumOf { it.amount }
        val expense = list.filterNot { it.isIncome }.sumOf { it.amount }
        val normalizedMonth = LifeCostReport.normalizeMonth(month)
        val monthIncome = list.filter { it.isIncome }.filter { LifeCostReport.normalizeDate(it.date).startsWith(normalizedMonth) }.sumOf { it.amount }
        val monthExpense = list.filterNot { it.isIncome }.filter { LifeCostReport.normalizeDate(it.date).startsWith(normalizedMonth) }.sumOf { it.amount }
        return CardLedgerSummary(openingBalance, income, expense, openingBalance + income - expense, monthExpense, monthIncome, monthlyBudget)
    }

    fun monthlyReport(month: String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())): MonthlyBudgetReport =
        LifeCostReport.monthlyReport(entries(), monthlyBudget, month)

    companion object {
        const val PREF = "card_ledger_v224"
        private const val KEY_ENTRIES = "entries"
        private const val KEY_OPENING = "opening_balance"
        private const val KEY_MONTHLY_BUDGET = "monthly_budget"
    }
}
