package com.qingmiao.jxau.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 某分类在统计周期内的支出金额、笔数与占比（share ∈ 0..1，总支出 ≤ 0 时为 0）。 */
data class CategorySpend(
    val category: String,
    val amount: Double,
    val count: Int,
    val share: Double,
)

/**
 * 月度预算与分类报表（纯 Kotlin 数据模型，不依赖 Android Context）。
 *
 * @property month 归一化后的月份（yyyy-MM）
 * @property budget 月预算（元），≤ 0 表示未设置
 * @property expense 当月支出合计
 * @property income 当月收入合计
 * @property remainingBudget 剩余预算额度：budget > 0 时为 budget - expense（超支时为负），budget ≤ 0（未设置）时为 0.0
 * @property usageRatio 预算使用率 expense / budget：budget > 0 时计算（可 > 1 表示超支），budget ≤ 0 时为 0.0
 * @property forecastMonthExpense 按已过天数线性外推的月底预计支出
 */
data class MonthlyBudgetReport(
    val month: String,
    val budget: Double,
    val expense: Double,
    val income: Double,
    val remainingBudget: Double,
    val usageRatio: Double,
    val forecastMonthExpense: Double,
    val categories: List<CategorySpend>,
    val topTitles: List<Pair<String, Double>>,
)

/**
 * 生活费/校园卡账本分类与月度报表纯函数工具。
 * 不读取 SharedPreferences、不访问网络，供 Android UI 与本地 JVM 单元测试共用。
 */
object LifeCostReport {
    val CATEGORIES = listOf("餐饮美食", "校园超市", "水电缴费", "交通出行", "生活日用", "学习娱乐", "充值收入", "其他")

    private val AUTO_CATEGORIES = setOf("", "auto", "automatic", "自动", "自动识别")

    // 按优先级从高到低匹配，先超市/水电/交通/日用，避免「超市饮料」「电费充值」等被误判成餐饮或充值收入。
    private val EXPENSE_RULES: List<Pair<String, List<String>>> = listOf(
        "校园超市" to listOf("超市", "便利店", "商店", "百货", "小卖部", "商超", "便利"),
        "水电缴费" to listOf("电费", "照明", "空调", "水费", "热水", "电力", "水电"),
        "交通出行" to listOf("公交", "地铁", "打车", "单车", "哈啰", "滴滴", "车票", "交通", "校车", "高铁", "火车"),
        "生活日用" to listOf("洗发", "洗衣", "洗浴", "理发", "日用", "纸巾", "文具", "宿舍用品", "快递", "打印", "复印", "洗澡"),
        "餐饮美食" to listOf(
            "食堂", "餐厅", "餐饮", "餐", "饭", "早餐", "早饭", "午饭", "午餐", "晚饭", "晚餐", "夜宵", "宵夜",
            "面", "粉", "粥", "包子", "馒头", "奶茶", "咖啡", "饮料", "饮", "小吃", "外卖", "肯德基", "麦当劳", "蜜雪", "水果", "豆浆",
        ),
        "学习娱乐" to listOf("教材", "考试", "报名", "电影", "会员", "游戏", "娱乐", "学习", "书籍", "书店", "书", "资料", "课程", "四六级", "考研"),
    )

    private val DATE_RE = Regex("""(\d{4})\s*[-/.]\s*(\d{1,2})\s*[-/.]\s*(\d{1,2})""")
    private val MONTH_RE = Regex("""(\d{4})\s*[-/.年]\s*(\d{1,2})""")
    private val MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM", Locale.US)

    /** 将 yyyy/M/d、yyyy.M.d 等日期归一化为 yyyy-MM-dd；无法识别时返回去空白后的原文。 */
    fun normalizeDate(raw: String): String {
        val trimmed = raw.trim()
        val m = DATE_RE.find(trimmed) ?: return trimmed
        val y = m.groupValues[1].toIntOrNull() ?: return trimmed
        val mon = m.groupValues[2].toIntOrNull() ?: return trimmed
        val d = m.groupValues[3].toIntOrNull() ?: return trimmed
        if (mon !in 1..12 || d !in 1..31) return trimmed
        return String.format(Locale.US, "%04d-%02d-%02d", y, mon, d)
    }

    /** 将 2026-1 / 2026/01 等月份输入归一化为 yyyy-MM；无法识别时返回空串，避免误匹配账本记录。 */
    fun normalizeMonth(raw: String): String {
        val trimmed = raw.trim()
        val m = MONTH_RE.find(trimmed) ?: return ""
        val y = m.groupValues[1].toIntOrNull() ?: return ""
        val mon = m.groupValues[2].toIntOrNull() ?: return ""
        if (mon !in 1..12) return ""
        return String.format(Locale.US, "%04d-%02d", y, mon)
    }

    /**
     * 推断记录分类：
     * 1. 优先返回用户自定义的非空白 category（"auto"/"自动"/"自动识别" 视为未指定）；
     * 2. 收入记录归为「充值收入」；
     * 3. 按 title + note 关键词优先级匹配支出分类，未命中返回「其他」。
     */
    fun categorize(entry: CardLedgerEntry): String {
        val explicit = entry.category.trim()
        if (explicit.lowercase(Locale.ROOT) !in AUTO_CATEGORIES) return explicit
        if (entry.isIncome) return "充值收入"
        val text = "${entry.title} ${entry.note}".lowercase(Locale.ROOT)
        for ((category, keywords) in EXPENSE_RULES) {
            if (keywords.any { it in text }) return category
        }
        return "其他"
    }

    /**
     * 统计指定月份（yyyy-MM，兼容 yyyy-M）的收支、预算与分类占比。
     *
     * @param todayDay 当月已过天数（1..当月天数），用于 expense / todayDay * daysInMonth 线性外推。
     * 传 null 时：若 month 为当前自然月则取今天日号，否则保守取当月天数（即预测值等于已发生支出）。
     */
    fun monthlyReport(
        entries: List<CardLedgerEntry>,
        budget: Double,
        month: String,
        todayDay: Int? = null,
    ): MonthlyBudgetReport {
        val monthKey = normalizeMonth(month).let { if (it.length > 7 && it[4] == '-') it.take(7) else it }
        val safeBudget = if (budget.isFinite() && budget > 0.0) budget else 0.0
        val yearMonth = runCatching { YearMonth.parse(monthKey, MONTH_FORMATTER) }.getOrNull()
            ?: return MonthlyBudgetReport(monthKey, safeBudget, 0.0, 0.0, 0.0, 0.0, 0.0, emptyList(), emptyList())
        val normalizedKey = String.format(Locale.US, "%04d-%02d", yearMonth.year, yearMonth.monthValue)
        val daysInMonth = yearMonth.lengthOfMonth()
        val today = LocalDate.now()
        val currentKey = String.format(Locale.US, "%04d-%02d", today.year, today.monthValue)
        val defaultElapsed = if (normalizedKey == currentKey) today.dayOfMonth else daysInMonth
        val elapsedDays = (todayDay ?: defaultElapsed).coerceIn(1, daysInMonth)

        val inMonth = entries.filter { entry ->
            entry.amount.isFinite() && normalizeDate(entry.date).startsWith(normalizedKey)
        }
        val expenseEntries = inMonth.filterNot { it.isIncome }
        val expense = expenseEntries.sumOf { it.amount }
        val income = inMonth.filter { it.isIncome }.sumOf { it.amount }

        val remainingBudget = if (safeBudget > 0.0) safeBudget - expense else 0.0
        val usageRatio = if (safeBudget > 0.0) (expense / safeBudget).coerceAtLeast(0.0) else 0.0
        val forecastMonthExpense = (expense / elapsedDays.toDouble() * daysInMonth.toDouble()).coerceAtLeast(0.0)

        val categories = expenseEntries
            .groupBy { categorize(it) }
            .map { (category, list) ->
                val amount = list.sumOf { it.amount }
                CategorySpend(
                    category = category,
                    amount = amount,
                    count = list.size,
                    share = if (expense > 0.0) (amount / expense).coerceIn(0.0, 1.0) else 0.0,
                )
            }
            .sortedWith(compareByDescending<CategorySpend> { it.amount }.thenBy { it.category })

        val topTitles = expenseEntries
            .groupBy { it.title.trim().ifBlank { categorize(it) } }
            .map { (title, list) -> title to list.sumOf { it.amount } }
            .sortedByDescending { it.second }
            .take(5)

        return MonthlyBudgetReport(
            month = normalizedKey,
            budget = safeBudget,
            expense = expense,
            income = income,
            remainingBudget = remainingBudget,
            usageRatio = usageRatio,
            forecastMonthExpense = forecastMonthExpense,
            categories = categories,
            topTitles = topTitles,
        )
    }
}
