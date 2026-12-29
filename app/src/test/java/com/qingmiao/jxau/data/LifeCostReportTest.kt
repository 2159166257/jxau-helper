package com.qingmiao.jxau.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** v2.25.0 生活费管家：消费分类、账本 JSON 兼容、月度预算报告与照明/空调合并账单纯 JVM 测试。 */
class LifeCostReportTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun millis(date: String, hour: Int = 12): Long =
        LocalDate.parse(date).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun entry(
        date: String = "2026-01-05",
        title: String = "",
        amount: Double = 10.0,
        isIncome: Boolean = false,
        note: String = "",
        category: String = "",
    ) = CardLedgerEntry(date = date, title = title, amount = amount, isIncome = isIncome, note = note, category = category)

    @Test
    fun `categorize matches keywords and prefers custom category`() {
        assertEquals("餐饮美食", LifeCostReport.categorize(entry(title = "一食堂午餐")))
        assertEquals("餐饮美食", LifeCostReport.categorize(entry(title = "蜜雪冰城奶茶")))
        assertEquals("餐饮美食", LifeCostReport.categorize(entry(title = "南区", note = "晚餐外卖")))
        assertEquals("校园超市", LifeCostReport.categorize(entry(title = "校园超市购物")))
        assertEquals("校园超市", LifeCostReport.categorize(entry(title = "便利店饮料", note = "超市便利")))
        assertEquals("水电缴费", LifeCostReport.categorize(entry(title = "宿舍电费")))
        assertEquals("水电缴费", LifeCostReport.categorize(entry(title = "照明空调缴费")))
        assertEquals("交通出行", LifeCostReport.categorize(entry(title = "公交刷卡")))
        assertEquals("交通出行", LifeCostReport.categorize(entry(title = "哈啰单车骑行")))
        assertEquals("生活日用", LifeCostReport.categorize(entry(title = "图书馆打印复印")))
        assertEquals("生活日用", LifeCostReport.categorize(entry(title = "快递代取")))
        assertEquals("学习娱乐", LifeCostReport.categorize(entry(title = "购买考研教材")))
        assertEquals("其他", LifeCostReport.categorize(entry(title = "无法归类的杂项")))

        // 收入一律归充值收入；自定义分类优先；auto / 自动 / 空白视为自动识别
        assertEquals("充值收入", LifeCostReport.categorize(entry(title = "微信充值", amount = 100.0, isIncome = true)))
        assertEquals("充值收入", LifeCostReport.categorize(entry(title = "校园卡退款", amount = 20.0, isIncome = true)))
        assertEquals("学习娱乐", LifeCostReport.categorize(entry(title = "一食堂午餐", category = "学习娱乐")))
        assertEquals("餐饮美食", LifeCostReport.categorize(entry(title = "一食堂午餐", category = "auto")))
        assertEquals("餐饮美食", LifeCostReport.categorize(entry(title = "一食堂午餐", category = "自动")))
        assertEquals("餐饮美食", LifeCostReport.categorize(entry(title = "一食堂午餐", category = "   ")))
        assertEquals(LifeCostReport.CATEGORIES.toSet().size, LifeCostReport.CATEGORIES.size)
    }

    @Test
    fun `normalizeDate and normalizeMonth accept slash and non padded inputs`() {
        assertEquals("2026-01-05", LifeCostReport.normalizeDate("2026-1-5"))
        assertEquals("2026-01-05", LifeCostReport.normalizeDate(" 2026/1/5 "))
        assertEquals("2026-01", LifeCostReport.normalizeMonth("2026/1"))
        assertEquals("2026-01", LifeCostReport.normalizeMonth("2026-01"))
        assertEquals("", LifeCostReport.normalizeMonth("invalid"))
    }

    @Test
    fun `CardLedgerEntry json roundtrip keeps category and legacy json defaults to empty`() {
        val original = CardLedgerEntry(
            id = "entry-1",
            date = "2026-01-05",
            title = "一食堂午餐",
            amount = 15.5,
            isIncome = false,
            note = "午餐备注",
            source = "import",
            category = "餐饮美食",
        )
        val restored = CardLedgerEntry.fromJson(original.toJson())
        assertEquals(original, restored)
        assertEquals("餐饮美食", original.toJson().getString("category"))

        // 旧版本 JSON 没有 category 字段 -> 默认空串
        val legacy = JSONObject(
            """{"id":"old-1","date":"2026-01-01","title":"旧记录","amount":9.9,"isIncome":false,"note":"","source":"manual"}"""
        )
        assertEquals("", CardLedgerEntry.fromJson(legacy).category)

        // 显式 NULL 或纯空白 category 也安全回落为空串
        val nullCategory = JSONObject(legacy.toString()).put("category", JSONObject.NULL)
        assertEquals("", CardLedgerEntry.fromJson(nullCategory).category)
        val blankCategory = JSONObject(legacy.toString()).put("category", "  ")
        assertEquals("", CardLedgerEntry.fromJson(blankCategory).category)

        // CardLedgerSummary / CardLedgerEntry 原位置参数构造保持可用
        val positionalSummary = CardLedgerSummary(100.0, 200.0, 50.0, 250.0, 40.0)
        assertEquals(40.0, positionalSummary.monthExpense, 1e-9)
        assertEquals(0.0, positionalSummary.monthBudget, 1e-9)
        val positionalEntry = CardLedgerEntry("pos-1", "2026-01-01", "旧构造", 5.0, false, "备注", "manual")
        assertEquals("", positionalEntry.category)
    }

    @Test
    fun `monthlyReport filters month aggregates categories and computes budget and forecast`() {
        val entries = listOf(
            entry(date = "2026-01-05", title = "一食堂午餐", amount = 25.0),
            entry(date = "2026-1-6", title = "校园超市购物", amount = 30.0),
            entry(date = "2026/1/8", title = "一食堂晚餐", amount = 15.0),
            entry(date = "2026-01-09", title = "照明电费", amount = 10.0),
            entry(date = "2026-01-10", title = "微信充值", amount = 200.0, isIncome = true),
            entry(date = "2025-12-31", title = "上月食堂", amount = 99.0),
            entry(date = "2026-02-01", title = "次月公交", amount = 5.0),
        )
        val report = LifeCostReport.monthlyReport(entries, budget = 160.0, month = "2026-01", todayDay = 10)

        assertEquals("2026-01", report.month)
        assertEquals(160.0, report.budget, 1e-9)
        assertEquals(80.0, report.expense, 1e-9)
        assertEquals(200.0, report.income, 1e-9)
        assertEquals(80.0, report.remainingBudget, 1e-9)
        assertEquals(0.5, report.usageRatio, 1e-9)
        assertEquals(80.0 / 10.0 * 31.0, report.forecastMonthExpense, 1e-6)

        assertEquals(3, report.categories.size)
        assertEquals("餐饮美食", report.categories[0].category)
        assertEquals(40.0, report.categories[0].amount, 1e-9)
        assertEquals(2, report.categories[0].count)
        assertEquals(0.5, report.categories[0].share, 1e-9)
        assertEquals("校园超市", report.categories[1].category)
        assertEquals(30.0, report.categories[1].amount, 1e-9)
        assertEquals("水电缴费", report.categories[2].category)

        assertEquals(80.0, report.categories.sumOf { it.amount }, 1e-9)
        assertEquals(1.0, report.categories.sumOf { it.share }, 1e-9)
        assertEquals("校园超市购物" to 30.0, report.topTitles.first())

        // 超支时 remainingBudget 为负、usageRatio 可大于 1
        val over = LifeCostReport.monthlyReport(entries, budget = 60.0, month = "2026-1", todayDay = 10)
        assertEquals("2026-01", over.month)
        assertTrue(over.remainingBudget < 0.0)
        assertTrue(over.usageRatio > 1.0)
        assertEquals(-20.0, over.remainingBudget, 1e-9)
        assertEquals(80.0 / 60.0, over.usageRatio, 1e-9)
    }

    @Test
    fun `monthlyReport handles empty records zero budget and invalid input without NaN`() {
        val empty = LifeCostReport.monthlyReport(emptyList(), budget = 0.0, month = "2026-01", todayDay = null)
        assertEquals(0.0, empty.expense, 1e-9)
        assertEquals(0.0, empty.income, 1e-9)
        assertEquals(0.0, empty.remainingBudget, 1e-9)
        assertEquals(0.0, empty.usageRatio, 1e-9)
        assertEquals(0.0, empty.forecastMonthExpense, 1e-9)
        assertTrue(empty.categories.isEmpty())
        assertTrue(empty.topTitles.isEmpty())

        val nanBudget = LifeCostReport.monthlyReport(
            entries = listOf(
                entry(date = "2026-01-01", title = "退款冲正", amount = -30.0, isIncome = false),
                entry(date = "2026-01-02", title = "NaN 记录", amount = Double.NaN, isIncome = false),
            ),
            budget = Double.NaN,
            month = "not-a-month",
            todayDay = 0,
        )
        assertTrue(nanBudget.budget.isFinite())
        assertTrue(nanBudget.expense.isFinite())
        assertTrue(nanBudget.remainingBudget.isFinite())
        assertTrue(nanBudget.usageRatio.isFinite())
        assertTrue(nanBudget.forecastMonthExpense.isFinite())
        assertTrue(nanBudget.categories.all { it.share.isFinite() && it.share in 0.0..1.0 })
        assertFalse(nanBudget.usageRatio.isNaN())
        assertFalse(nanBudget.forecastMonthExpense.isNaN())
    }

    @Test
    fun `computeAllPowerInsights separates cloud_aircon and lighting with depletion labels`() {
        val now = millis("2026-01-15")
        val airconDaily = (9..15).map { day -> WanxiaoUsage(String.format("2026-01-%02d", day), "", 4.0) }
        val lightingDaily = (9..15).map { day -> WanxiaoUsage(String.format("2026-01-%02d", day), "", 2.0) }
        val snapshots = listOf(
            ElectricitySnapshot(
                source = "cloud_aircon",
                roomKey = "6946",
                roomName = "北区 2 栋 6946 空调",
                remainingKwh = 120.0,
                monthKwh = 60.0,
                monthCost = 36.0,
                capturedAt = now,
                dailyUse = airconDaily,
            ),
            ElectricitySnapshot(
                source = "lighting",
                roomKey = "6990",
                roomName = "北区 2 栋 6990 照明",
                remainingKwh = 50.0,
                monthKwh = 30.0,
                monthCost = 18.0,
                capturedAt = now,
                dailyUse = lightingDaily,
            ),
        )
        val state = PersistedState(electricitySnapshots = snapshots)
        val insights = computeAllPowerInsights(state, now = now, zone = zone)

        assertEquals(2, insights.size)
        val aircon = insights.first { it.source == "cloud_aircon" }
        val lighting = insights.first { it.source == "lighting" }
        assertEquals("6946", aircon.roomKey)
        assertEquals("6990", lighting.roomKey)
        assertEquals(4.0, aircon.dailyAverage ?: -1.0, 1e-6)
        assertEquals(2.0, lighting.dailyAverage ?: -1.0, 1e-6)
        assertEquals(30.0, aircon.daysLeft ?: -1.0, 1e-6)
        assertEquals(25.0, lighting.daysLeft ?: -1.0, 1e-6)
        assertNotNull(aircon.depletionDateLabel)
        assertNotNull(lighting.depletionDateLabel)
        assertTrue(!aircon.depletionDateLabel.isNullOrBlank())
        assertTrue(!lighting.depletionDateLabel.isNullOrBlank())
        assertEquals(60.0, aircon.monthKwh ?: -1.0, 1e-6)
        assertEquals(30.0, lighting.monthKwh ?: -1.0, 1e-6)

        // summarizePowerBills 合并两类电表，输出合并账单文案
        val bill = summarizePowerBills(state, now = now, zone = zone)
        assertTrue(bill.hasData)
        assertEquals(setOf("cloud_aircon", "lighting"), bill.items.map { it.source }.toSet())
        assertEquals(90.0, bill.totalMonthKwh, 1e-6)
        assertEquals(124.0 + 62.0, bill.totalForecastMonthKwh, 1e-6)
        assertEquals(36.0 + 18.0, bill.totalMonthCost, 1e-6)
        assertEquals(36.0 / 15.0 * 31.0 + 18.0 / 15.0 * 31.0, bill.totalForecastMonthCost, 1e-6)
        assertTrue(bill.summaryLine.contains("照明+空调"))
        assertTrue(bill.summaryLine.contains("度"))
        assertTrue(bill.summaryLine.contains("元"))

        // 空状态安全返回
        val emptyBill = summarizePowerBills(PersistedState(), now = now, zone = zone)
        assertFalse(emptyBill.hasData)
        assertTrue(computeAllPowerInsights(PersistedState(), now = now, zone = zone).isEmpty())

        // PowerInsight 直接构造默认 depletionDateLabel 为 null，传入后保留
        val manual = PowerInsight(source = "lighting", roomKey = "r1", depletionDateLabel = "2026-02-01")
        assertEquals("2026-02-01", manual.depletionDateLabel)
        assertEquals(null, PowerInsight().depletionDateLabel)
    }
}
