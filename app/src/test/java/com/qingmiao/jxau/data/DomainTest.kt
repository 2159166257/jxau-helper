package com.qingmiao.jxau.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DomainTest {
    @Test
    fun courseActivity_andWeekLabels() {
        val all = Course(name = "A", day = 1, start = 1, end = 2, weeks = (1..16).toList())
        assertEquals("1-16周", all.weeksLabel())
        assertTrue(all.activeIn(1))
        assertFalse(all.activeIn(17))
        val odd = all.copy(weeks = (1..15 step 2).toList())
        assertEquals("1-15单周", odd.weeksLabel())
        assertTrue(odd.activeIn(9))
        assertFalse(odd.activeIn(10))
        val evenLab = all.copy(weeks = (4..16 step 2).toList())
        assertEquals("4-16双周", evenLab.weeksLabel())
        val mixed = all.copy(weeks = listOf(1, 2, 3, 5, 8, 9, 10))
        assertEquals("1-3,5,8-10周", mixed.weeksLabel())
        assertEquals(WeekMode.ODD, weekModeFor((1..15 step 2).toList()))
        assertEquals(WeekMode.EVEN, weekModeFor((2..14 step 2).toList()))
        assertEquals(WeekMode.ALL, weekModeFor(listOf(1, 2, 3, 4)))
    }

    @Test
    fun weeksFor_appliesParity() {
        assertEquals((1..8).toList(), weeksFor(1, 8, WeekMode.ALL))
        assertEquals(listOf(1, 3, 5, 7), weeksFor(1, 8, WeekMode.ODD))
        assertEquals(listOf(2, 4, 6, 8), weeksFor(1, 8, WeekMode.EVEN))
        assertTrue(weeksFor(2, 2, WeekMode.ODD).isEmpty())
    }

    @Test
    fun gradeStats_weightedAndFallbackToSimpleAverage() {
        val grades = listOf(
            GradeRecord(courseName = "A", scoreText = "90", credits = 2.0),
            GradeRecord(courseName = "B", scoreText = "80", credits = 3.0),
            GradeRecord(courseName = "C", scoreText = "优秀", credits = 1.0),
            GradeRecord(courseName = "D", scoreText = "55", credits = 2.0),
        )
        val stats = computeGradeStats(grades)
        assertTrue(stats.usesCredits)
        assertEquals(530.0 / 7.0, stats.weightedAverage!!, 0.0001)
        assertEquals(6.0, stats.earnedCredits, 0.0001)
        assertEquals(4, stats.totalCourses)
        assertEquals(1, stats.failedCourses)
        assertEquals(3, stats.numericCourses)
        assertEquals("加权平均分", stats.averageLabel)

        val noCredits = listOf(
            GradeRecord(courseName = "A", scoreText = "90"),
            GradeRecord(courseName = "B", scoreText = "80"),
        )
        val fallback = computeGradeStats(noCredits)
        assertFalse(fallback.usesCredits)
        assertEquals(85.0, fallback.headlineAverage!!, 0.0001)
        assertEquals("平均分", fallback.averageLabel)
    }

    @Test
    fun passRules_coverNumericAndGradeLabels() {
        assertTrue(GradeRecord(courseName = "A", scoreText = "60").passed)
        assertFalse(GradeRecord(courseName = "A", scoreText = "59.5").passed)
        assertTrue(GradeRecord(courseName = "A", scoreText = "良好").passed)
        assertFalse(GradeRecord(courseName = "A", scoreText = "不及格").passed)
        assertFalse(GradeRecord(courseName = "A", scoreText = "不合格").passed)
    }

    @Test
    fun currentWeek_isDerivedFromCalibratedMonday() {
        val monday = LocalDate.of(2026, 12, 21)
        val settings = AppSettings(
            semesterStartDate = DateUtils.startDateForCurrentWeek(10, monday),
            totalWeeks = 20,
        )
        assertEquals("2026-10-19", settings.semesterStartDate)
        assertEquals(10, DateUtils.currentWeek(settings, fallback = 1, today = monday))
        assertEquals(11, DateUtils.currentWeek(settings, fallback = 1, today = monday.plusWeeks(1)))
        assertEquals(1, DateUtils.currentWeek(settings, fallback = 1, today = LocalDate.of(2026, 10, 19)))
        assertEquals(20, DateUtils.currentWeek(settings, fallback = 1, today = LocalDate.of(2027, 6, 1)))
        assertEquals("2026-10-19", DateUtils.dateFor(settings, 1, 0, monday).toString())
        assertEquals("2026-10-25", DateUtils.dateFor(settings, 1, 6, monday).toString())
    }

    @Test
    fun semesterLabels_areReadable() {
        assertEquals("2026-2027学年 第1学期", DateUtils.semesterLabel("20261"))
        assertEquals("2025-2026学年 第2学期", DateUtils.semesterLabel("2025-2026-2"))
        assertEquals("当前学期", DateUtils.semesterLabel(""))
    }

    @Test
    fun backup_roundTripKeepsAllUserData() {
        val sample = SampleData.build()
        val course = Course(
            name = "自定义课程",
            room = "实验楼101",
            teacher = "测试老师",
            day = 5,
            start = 3,
            end = 4,
            weeks = (1..12 step 2).toList(),
            colorIndex = 4,
            credits = 2.5,
            note = "备注",
        )
        val original = sample.copy(courses = sample.courses + course)
        val restored = PersistedState.fromJson(original.toJson().toString(2))
        assertNotNull(restored)
        assertEquals(original.profile, restored!!.profile)
        assertEquals(original.semester, restored.semester)
        assertEquals(original.courses, restored.courses)
        assertEquals(original.grades, restored.grades)
        assertEquals(original.exams, restored.exams)
        assertEquals(original.settings, restored.settings)
        assertEquals(original.isDemo, restored.isDemo)
        assertEquals(original.lastSyncAt, restored.lastSyncAt)
        assertEquals(original.warnings, restored.warnings)
        assertTrue(original.courses.any { it.name == "自定义课程" && it.weeks == (1..12 step 2).toList() })
    }

    @Test
    fun syncMerge_preservesManualCoursesButReplacesRemoteOnes() {
        val manual = Course(name = "我的自习", day = 7, start = 9, end = 10, weeks = (1..16).toList(), source = Course.SOURCE_MANUAL)
        val oldRemote = Course(name = "旧教务课程", day = 1, start = 1, end = 2, source = Course.SOURCE_JW)
        val newRemote = Course(name = "新教务课程", day = 2, start = 3, end = 4, source = Course.SOURCE_JW)
        val realState = PersistedState(courses = listOf(manual, oldRemote), isDemo = false)
        val merged = mergeSyncedCourses(realState, listOf(newRemote))
        assertEquals(listOf("我的自习", "新教务课程"), merged.map { it.name })
        assertFalse(merged.any { it.name == "旧教务课程" })

        val demoState = realState.copy(isDemo = true)
        val fromDemo = mergeSyncedCourses(demoState, listOf(newRemote))
        assertEquals(listOf("新教务课程"), fromDemo.map { it.name })
    }

    @Test
    fun demoData_coversCurrentWeekAndHasValidSlots() {
        val demo = SampleData.build()
        assertEquals(10, DateUtils.currentWeek(demo.settings, demo.semester.currentWeek))
        assertTrue(demo.courses.any { it.activeIn(10) })
        assertTrue(demo.courses.all { it.day in 1..7 && it.start in 1..12 && it.end in it.start..12 })
        val active = demo.courses.filter { it.activeIn(10) }
        active.groupBy { it.day }.forEach { (_, list) ->
            val sorted = list.sortedBy { it.start }
            sorted.zipWithNext().forEach { (a, b) -> assertTrue("重叠课程: ${a.name} / ${b.name}", a.end < b.start) }
        }
        assertEquals(13, demo.grades.size)
        assertEquals(3, demo.exams.size)
    }
}
