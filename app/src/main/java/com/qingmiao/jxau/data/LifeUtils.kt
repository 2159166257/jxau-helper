package com.qingmiao.jxau.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

data class CategoryTotal(val category: String, val amount: Double)

data class LifeSummary(
    val monthLabel: String,
    val monthExpense: Double,
    val monthIncome: Double,
    val budget: Double,
    val remaining: Double,
    val budgetProgress: Float,
    val remainingDays: Int,
    val dailyAvailable: Double,
    val categoryTotals: List<CategoryTotal>,
) {
    val overBudget: Boolean get() = budget > 0.0 && remaining < 0.0
}

fun computeLifeSummary(
    entries: List<LedgerEntry>,
    lifeSettings: LifeSettings,
    now: ZonedDateTime = ZonedDateTime.now(),
): LifeSummary {
    val zone = now.zone
    val inMonth = entries.filter {
        val dt = Instant.ofEpochMilli(it.timestamp).atZone(zone)
        dt.year == now.year && dt.monthValue == now.monthValue
    }
    val expenseEntries = inMonth.filter { it.type == LedgerType.EXPENSE }
    val monthExpense = expenseEntries.sumOf { it.amount }
    val monthIncome = inMonth.filter { it.type == LedgerType.INCOME }.sumOf { it.amount }
    val budget = lifeSettings.monthlyBudget.coerceAtLeast(0.0)
    val remaining = budget - monthExpense
    val remainingDays = (now.toLocalDate().lengthOfMonth() - now.dayOfMonth + 1).coerceAtLeast(1)
    val totals = expenseEntries.groupBy { it.category }
        .map { (category, list) -> CategoryTotal(category, list.sumOf { it.amount }) }
        .sortedWith(compareByDescending<CategoryTotal> { it.amount }.thenBy { it.category })
    return LifeSummary(
        monthLabel = "${now.year}年${now.monthValue}月",
        monthExpense = monthExpense,
        monthIncome = monthIncome,
        budget = budget,
        remaining = remaining,
        budgetProgress = if (budget > 0.0) (monthExpense / budget).toFloat().coerceIn(0f, 1f) else 0f,
        remainingDays = remainingDays,
        dailyAvailable = remaining.coerceAtLeast(0.0) / remainingDays,
        categoryTotals = totals,
    )
}

fun formatMoney(amount: Double): String {
    val sign = if (amount < 0.0) "-" else ""
    return sign + "¥" + String.format(Locale.CHINA, "%.2f", abs(amount))
}

fun formatMoneyCompact(amount: Double): String {
    val sign = if (amount < 0.0) "-" else ""
    return sign + "¥" + String.format(Locale.CHINA, "%.2f", abs(amount))
}

fun formatLedgerDate(timestamp: Long, now: ZonedDateTime = ZonedDateTime.now()): String {
    val dt = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
    val time = dt.format(DateTimeFormatter.ofPattern("HH:mm"))
    return when {
        dt.toLocalDate() == now.toLocalDate() -> "今天 $time"
        dt.toLocalDate() == now.toLocalDate().minusDays(1) -> "昨天 $time"
        dt.year == now.year -> "${dt.monthValue}月${dt.dayOfMonth}日 $time"
        else -> "${dt.year}年${dt.monthValue}月${dt.dayOfMonth}日 $time"
    }
}

enum class DueTone { NONE, NORMAL, SOON, OVERDUE }

data class DueInfo(val label: String, val tone: DueTone)

fun todoDueInfo(dueDate: String, today: LocalDate = LocalDate.now()): DueInfo {
    if (dueDate.isBlank()) return DueInfo("无截止", DueTone.NONE)
    val date = runCatching { LocalDate.parse(dueDate) }.getOrNull() ?: return DueInfo("日期格式无效", DueTone.NONE)
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, date)
    return when {
        days < 0 -> DueInfo("已逾期 ${date.monthValue}月${date.dayOfMonth}日", DueTone.OVERDUE)
        days == 0L -> DueInfo("今天截止", DueTone.SOON)
        days == 1L -> DueInfo("明天截止", DueTone.SOON)
        else -> DueInfo("${date.monthValue}月${date.dayOfMonth}日截止", DueTone.NORMAL)
    }
}

data class TodoSummary(val total: Int, val pending: Int, val done: Int, val overdue: Int)

fun computeTodoSummary(todos: List<TodoItem>, today: LocalDate = LocalDate.now()): TodoSummary {
    val overdue = todos.count { !it.done && todoDueInfo(it.dueDate, today).tone == DueTone.OVERDUE }
    return TodoSummary(
        total = todos.size,
        pending = todos.count { !it.done },
        done = todos.count { it.done },
        overdue = overdue,
    )
}

fun todoPresetDate(daysFromToday: Int, today: LocalDate = LocalDate.now()): String =
    today.plusDays(daysFromToday.toLong()).toString()
