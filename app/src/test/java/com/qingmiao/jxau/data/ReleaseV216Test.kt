package com.qingmiao.jxau.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** v2.16.0 教务洞察、U净提醒、小组件生活摘要与提醒开关回归测试。 */
class ReleaseV216Test {
    private fun grade(
        name: String,
        score: String,
        credits: Double = 3.0,
        category: String = "专业必修",
    ) = GradeRecord(
        courseName = name,
        scoreText = score,
        credits = credits,
        category = category,
    )

    private fun course(
        id: String,
        name: String,
        day: Int,
        start: Int,
        end: Int,
        weeks: List<Int> = listOf(1, 2, 3),
    ) = Course(
        id = id,
        name = name,
        day = day,
        start = start,
        end = end,
        weeks = weeks,
    )

    @Test
    fun gpaScopesAndRetakeFlags() {
        val grades = listOf(
            grade("高等数学", "90", 5.0),
            grade("通识导论", "60", 2.0, category = "通识核心"),
            grade("数据结构", "80", 4.0),
            grade("数据结构（补考）", "70", 4.0),
            grade("大学物理", "45", 3.0),
        )
        val all = AcademicInsights.computeGpa(grades, AcademicInsights.GpaScope.ALL)
        val credited = AcademicInsights.computeGpa(grades, AcademicInsights.GpaScope.CREDITED)
        val major = AcademicInsights.computeGpa(grades, AcademicInsights.GpaScope.MAJOR)
        assertEquals(5, all.courses)
        assertEquals(18.0, all.credits, 0.001)
        assertEquals(5, credited.courses)
        assertEquals(18.0, credited.credits, 0.001)
        assertEquals(4, major.courses)
        assertEquals(16.0, major.credits, 0.001)
        assertTrue((major.weightedAverage ?: 0.0) > (all.weightedAverage ?: 0.0))
        assertEquals(1, AcademicInsights.failedGrades(grades).size)
        assertEquals(1, AcademicInsights.retakeGrades(grades).size)
        assertTrue(AcademicInsights.isGeneralEducation(grades[1]))
        assertFalse(AcademicInsights.isGeneralEducation(grades[0]))
        assertEquals("数据结构", AcademicInsights.courseKey("数据结构（补考）"))
        assertEquals(1, AcademicInsights.gradeGroups(grades).size)
    }

    @Test
    fun courseConflictDetectionRespectsWeeksAndOverlap() {
        val courses = listOf(
            course("a", "高等数学", 1, 1, 4, listOf(1, 3)),
            course("b", "大学英语", 1, 3, 4, listOf(1, 2)),
            course("c", "体育", 1, 5, 6, listOf(1)),
        )
        val conflicts = AcademicInsights.detectCourseConflicts(courses)
        assertEquals(1, conflicts.size)
        assertEquals(1, conflicts[0].week)
        assertEquals(3, conflicts[0].start)
        assertEquals(4, conflicts[0].end)
        assertTrue(conflicts[0].description.contains("高等数学"))
        assertTrue(conflicts[0].description.contains("大学英语"))
    }

    @Test
    fun ujingFinishAlertUsesRunningOrdersAndSettingToggle() {
        val now = 1_800_000_000_000L
        val order = UJingOrder(
            id = 1L,
            deviceName = "洗衣机 3 号",
            deviceNo = "W3",
            storeName = "东区自助洗衣房",
            status = "40",
            statusText = "洗涤中",
            paid = true,
            createdAt = "2026-12-27 09:50",
            deviceId = "d3",
            remainSeconds = 300,
            orderKey = "key1",
        )
        val alerts = AlertEvaluator.evaluate(
            state = PersistedState(),
            works = emptyList(),
            today = LocalDate.of(2026, 12, 27),
            time = LocalTime.of(10, 0),
            now = now,
            lastBackupAt = Long.MAX_VALUE,
            ujingRunningOrders = listOf(order),
        )
        val ujing = alerts.firstOrNull { it.kind == "ujing" }
        assertNotNull(ujing)
        assertTrue(ujing!!.title.contains("5 分钟"))
        assertTrue(ujing.body.contains("东区自助洗衣房"))
        assertEquals("ujing", ujing.route)

        val disabled = PersistedState().settings.copy(alertKinds = DEFAULT_ALERT_KINDS.filter { it != "ujing" })
        assertFalse(disabled.alertKinds.contains("ujing"))
        assertTrue("ujing" in ALERT_KIND_LABELS)
    }

    @Test
    fun widgetSnapshotIncludesPowerAndPendingParcels() {
        val now = 1_800_000_000_000L
        val state = PersistedState(
            electricityReadings = listOf(
                ElectricityReading(balance = 80.8, recordedAt = now, unit = "kWh", source = "完美校园"),
            ),
            parcels = listOf(
                ParcelItem(pickupCode = "A-101", station = "菜鸟驿站", createdAt = now, picked = false),
                ParcelItem(pickupCode = "B-202", station = "菜鸟驿站", createdAt = now, picked = true),
            ),
        )
        val snap = buildWidgetSnapshot(state, LocalDateTime.of(2026, 12, 27, 10, 0))
        assertTrue(snap.lifeSummary.contains("电量"))
        assertTrue(snap.lifeSummary.contains("待取 1 件"))
        assertFalse(snap.lifeSummary.contains("待取 2 件"))
    }
}
