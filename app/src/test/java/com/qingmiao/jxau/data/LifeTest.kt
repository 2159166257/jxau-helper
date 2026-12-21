package com.qingmiao.jxau.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZonedDateTime

class LifeTest {
    private val now = ZonedDateTime.parse("2026-12-21T12:00:00+08:00[Asia/Shanghai]")

    private fun stamp(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        ZonedDateTime.of(year, month, day, hour, 0, 0, 0, now.zone).toInstant().toEpochMilli()

    @Test
    fun lifeSummary_filtersCurrentMonthAndGroupsExpenses() {
        val entries = listOf(
            LedgerEntry(type = LedgerType.EXPENSE, category = "餐饮", amount = 15.5, note = "早餐", timestamp = stamp(2026, 12, 21, 8)),
            LedgerEntry(type = LedgerType.EXPENSE, category = "餐饮", amount = 28.0, note = "午餐", timestamp = stamp(2026, 12, 21, 12)),
            LedgerEntry(type = LedgerType.EXPENSE, category = "交通", amount = 4.0, note = "公交", timestamp = stamp(2026, 12, 20)),
            LedgerEntry(type = LedgerType.INCOME, category = "生活费", amount = 1800.0, note = "到账", timestamp = stamp(2026, 12, 1)),
            LedgerEntry(type = LedgerType.EXPENSE, category = "餐饮", amount = 100.0, note = "上月", timestamp = stamp(2026, 11, 30)),
        )
        val summary = computeLifeSummary(entries, LifeSettings(monthlyBudget = 1500.0), now)
        assertEquals("2026年12月", summary.monthLabel)
        assertEquals(47.5, summary.monthExpense, 0.0001)
        assertEquals(1800.0, summary.monthIncome, 0.0001)
        assertEquals(1452.5, summary.remaining, 0.0001)
        assertEquals(1500.0, summary.budget, 0.0001)
        assertEquals(11, summary.remainingDays)
        assertEquals(1452.5 / 11.0, summary.dailyAvailable, 0.0001)
        assertFalse(summary.overBudget)
        assertEquals(listOf("餐饮", "交通"), summary.categoryTotals.map { it.category })
        assertEquals(43.5, summary.categoryTotals[0].amount, 0.0001)
        assertEquals(4.0, summary.categoryTotals[1].amount, 0.0001)
        assertEquals(47.5 / 1500.0, summary.budgetProgress.toDouble(), 0.0001)
    }

    @Test
    fun lifeSummary_handlesOverBudgetAndZeroBudget() {
        val entries = listOf(
            LedgerEntry(type = LedgerType.EXPENSE, category = "购物", amount = 260.0, timestamp = stamp(2026, 12, 10)),
        )
        val over = computeLifeSummary(entries, LifeSettings(monthlyBudget = 200.0), now)
        assertTrue(over.overBudget)
        assertEquals(-60.0, over.remaining, 0.0001)
        assertEquals(1f, over.budgetProgress, 0.0001f)
        assertEquals(0.0, over.dailyAvailable, 0.0001)

        val zero = computeLifeSummary(entries, LifeSettings(monthlyBudget = 0.0), now)
        assertFalse(zero.overBudget)
        assertEquals(0f, zero.budgetProgress, 0.0001f)
        assertEquals(-260.0, zero.remaining, 0.0001)
    }

    @Test
    fun moneyFormatting_handlesNegativeAndZero() {
        assertEquals("¥15.50", formatMoney(15.5))
        assertEquals("¥0.00", formatMoney(0.0))
        assertEquals("-¥60.00", formatMoney(-60.0))
        assertEquals("-¥60.00", formatMoneyCompact(-60.0))
    }

    @Test
    fun todoDueInfo_coversNoneUpcomingAndOverdue() {
        val today = LocalDate.of(2026, 12, 21)
        assertEquals(DueTone.NONE, todoDueInfo("", today).tone)
        assertEquals("无截止", todoDueInfo("", today).label)
        assertEquals(DueTone.NONE, todoDueInfo("bad-date", today).tone)
        val overdue = todoDueInfo("2026-12-20", today)
        assertEquals(DueTone.OVERDUE, overdue.tone)
        assertTrue(overdue.label.contains("已逾期"))
        assertEquals("今天截止", todoDueInfo("2026-12-21", today).label)
        assertEquals("明天截止", todoDueInfo("2026-12-22", today).label)
        assertEquals("12月24日截止", todoDueInfo("2026-12-24", today).label)
        assertEquals(DueTone.SOON, todoDueInfo("2026-12-22", today).tone)
        assertEquals(DueTone.NORMAL, todoDueInfo("2026-12-24", today).tone)
        assertEquals("2026-12-24", todoPresetDate(3, today))
    }

    @Test
    fun todoSummary_countsPendingDoneAndOverdue() {
        val today = LocalDate.of(2026, 12, 21)
        val todos = listOf(
            TodoItem(title = "A", dueDate = "2026-12-20", done = false),
            TodoItem(title = "B", dueDate = "2026-12-21", done = false),
            TodoItem(title = "C", dueDate = "2026-12-22", done = true),
            TodoItem(title = "D", done = false),
            TodoItem(title = "E", dueDate = "2026-12-18", done = true),
        )
        val s = computeTodoSummary(todos, today)
        assertEquals(5, s.total)
        assertEquals(3, s.pending)
        assertEquals(2, s.done)
        assertEquals(1, s.overdue)
    }

    @Test
    fun backup_roundTripKeepsLifeData() {
        val entry = LedgerEntry(type = LedgerType.EXPENSE, category = "学习", amount = 32.8, note = "文具", timestamp = stamp(2026, 12, 20, 15))
        val todo = TodoItem(title = "交作业", category = "学习", dueDate = "2026-12-22", done = true, createdAt = stamp(2026, 12, 19))
        val original = PersistedState(
            ledgerEntries = listOf(entry),
            todos = listOf(todo),
            lifeSettings = LifeSettings(monthlyBudget = 1888.5),
            isDemo = true,
        )
        val restored = PersistedState.fromJson(original.toJson().toString())
        assertNotNull(restored)
        assertEquals(original.ledgerEntries, restored!!.ledgerEntries)
        assertEquals(original.todos, restored.todos)
        assertEquals(original.lifeSettings, restored.lifeSettings)
        assertEquals(1888.5, restored.lifeSettings.monthlyBudget, 0.0001)
        assertEquals(LedgerType.EXPENSE, restored.ledgerEntries[0].type)
        assertTrue(restored.todos[0].done)
    }

    @Test
    fun oldBackupWithoutLifeFields_stillLoadsWithDefaults() {
        val sample = SampleData.build()
        val raw = sample.toJson().apply {
            remove("ledger")
            remove("todos")
            remove("lifeSettings")
        }
        val restored = PersistedState.fromJson(raw.toString())
        assertNotNull(restored)
        assertTrue(restored!!.ledgerEntries.isEmpty())
        assertTrue(restored.todos.isEmpty())
        assertEquals(1500.0, restored.lifeSettings.monthlyBudget, 0.0001)
        assertEquals(sample.courses, restored.courses)
        assertEquals(sample.grades, restored.grades)
    }

    @Test
    fun demoData_containsLifeSamples() {
        val demo = SampleData.build()
        assertTrue(demo.ledgerEntries.any { it.type == LedgerType.EXPENSE })
        assertTrue(demo.ledgerEntries.any { it.type == LedgerType.INCOME })
        assertEquals(1500.0, demo.lifeSettings.monthlyBudget, 0.0001)
        assertTrue(demo.todos.any { !it.done })
        val summary = computeTodoSummary(demo.todos, LocalDate.now())
        assertTrue(summary.pending > 0)
        assertTrue(summary.overdue > 0)
    }
}
