package com.qingmiao.jxau.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** v2.24.0 新增能力纯 JVM 契约回归：本地 GPS 轨迹/分段/热量、校园卡本地账本解析、考证日历、校园黄页。 */
class ReleaseV224Test {
    @Test
    fun runStatsHaversineAndPointFilter() {
        assertEquals(0.0, RunStats.distanceMeters(28.76, 115.83, 28.76, 115.83), 0.01)
        val d = RunStats.distanceMeters(28.7600, 115.8300, 28.7690, 115.8300)
        assertTrue("纬度 0.009 度约 1km，实际 $d", d in 950.0..1050.0)
        val prev = RunPoint(28.7600, 115.8300, 0L, 8f)
        assertFalse(RunStats.shouldAcceptPoint(prev, 28.7601, 115.8300, 2000L, 120f))
        assertFalse(RunStats.shouldAcceptPoint(prev, 28.760001, 115.830001, 3000L, 6f))
        assertFalse(RunStats.shouldAcceptPoint(prev, 28.7700, 115.8300, 4000L, 6f))
        assertTrue(RunStats.shouldAcceptPoint(prev, 28.760006, 115.8300, 4000L, 6f, allowStationary = true))
        assertFalse(RunStats.shouldAcceptPoint(prev, 28.760006, 115.8300, 4000L, 6f))
    }

    @Test
    fun runStatsSplitsPaceAndCalories() {
        // 两个点沿经线相距约 1.1km，10 分钟完成 => 第 1 个整公里分段 + 尾部不足 1km 分段
        val pts = listOf(
            RunPoint(28.7600, 115.8300, 0L, 5f),
            RunPoint(28.7700, 115.8300, 600_000L, 5f),
        )
        val splits = RunStats.computeSplits(pts)
        assertTrue(splits.isNotEmpty())
        assertEquals(1, splits.count { !it.isPartial })
        assertTrue(splits.first().paceSecPerKm in 450..650)
        assertEquals("10:00", RunStats.formatDuration(600_000L))
        assertEquals("5'00\"", RunStats.formatPace(300))
        assertTrue(RunStats.estimateCaloriesKcal(600_000L) > 50)
    }

    @Test
    fun cardLedgerParserHandlesExpenseIncomeAndIgnoresNoise() {
        val parsed = CardLedgerParser.parseText(
            "2026-12-01 一食堂午餐 -15.50\n2026-12-02 微信充值 +100\n没有金额的说明\n2026-12-03 图书馆打印 -2.5元",
            fallbackDate = "2026-12-10",
        )
        assertEquals(3, parsed.size)
        assertEquals(15.5, parsed[0].amount, 0.001)
        assertFalse(parsed[0].isIncome)
        assertTrue(parsed[1].isIncome)
        assertEquals("2026-12-03", parsed[2].date)
        assertTrue(CardLedgerParser.parseText("今天没有交易").isEmpty())
    }

    @Test
    fun examCalendarMergesRefsAndBuildsDueAlerts() {
        val today = LocalDate.of(2026, 12, 1)
        val refs = ExamCalendarEngine.annualReferenceEvents(2026)
        assertTrue(refs.any { it.kind == "四六级" })
        assertTrue(refs.all { it.note.isNotBlank() })
        assertTrue(refs.any { it.note.contains("参考") })
        val custom = listOf(
            ExamPlanItem("c1", "高数期末", "考试", "2026-12-05", "09:00", "二教201"),
            ExamPlanItem("c2", "遥远的考试", "考试", "2027-03-01", "09:00", "二教201"),
        )
        val merged = ExamCalendarEngine.mergeItems(custom, includeReferences = true, today = today)
        assertTrue(merged.any { it.id == "c1" })
        val alerts = ExamCalendarEngine.dueAlerts(custom, setOf("exam_calendar"), today)
        assertEquals(1, alerts.size)
        assertEquals("exam", alerts[0].kind)
        assertEquals("exam_calendar", alerts[0].route)
        assertTrue(ExamCalendarEngine.dueAlerts(custom, setOf("todo"), today).isEmpty())
    }

    @Test
    fun campusGuideSearchMatchesKeywordAndIgnoresUnknown() {
        assertTrue(CampusGuide.search("校医院").isNotEmpty())
        assertTrue(CampusGuide.search("报修 电话").isNotEmpty())
        assertTrue(CampusGuide.search("zzzz不存在的词yyyy").isEmpty())
    }
}
