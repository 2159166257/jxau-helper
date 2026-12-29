package com.qingmiao.jxau.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartClassroomTest {
    private fun slot(day: Int, start: Int, end: Int, vararg weeks: Int) = ClassroomSlot(day, start, end, weeks.toSet())

    private fun periodState(
        kind: CurrentClassEngine.Kind = CurrentClassEngine.Kind.IN_CLASS,
        targetStart: Int = 3,
        courses: List<Course> = emptyList(),
        day: Int = 3,
        week: Int = 10,
    ) = CurrentClassEngine.PeriodState(
        kind = kind,
        periodNumber = targetStart - 1,
        week = week,
        effectiveDay = day,
        isRestDay = false,
        naturalDay = day,
        dateText = "2026-12-02",
        currentCourses = courses.filter { it.start < targetStart && it.end >= targetStart - 1 && kind == CurrentClassEngine.Kind.IN_CLASS },
        nextCourses = courses.filter { it.start >= targetStart },
        nextPeriodNumber = targetStart,
        currentEndMinutes = null,
        nextStartMinutes = null,
        targetStartPeriod = targetStart,
        targetEndPeriod = targetStart,
        minutesToNext = 10,
        minutesLeftInClass = null,
        nowMinutes = 0,
    )

    @Test
    fun contiguousFreeEnd_stopsAtOccupiedPeriod() {
        val slots = mapOf(
            "二教101" to listOf(slot(3, 5, 6, 10), slot(3, 3, 3, 9)), // 第3节有课只在第9周；第10周3-4空闲、5-6占用
            "二教102" to listOf(slot(3, 1, 12, 10)),
        )
        assertEquals(4, SmartClassroom.contiguousFreeEnd(slots, "二教101", 3, 3, 10, 12))
        assertEquals(2, SmartClassroom.contiguousFreeEnd(slots, "二教102", 3, 3, 10, 12))
        assertEquals(2, SmartClassroom.contiguousFreeEnd(slots, "不存在", 3, 3, 10, 12))
    }

    @Test
    fun recommendContinuous_prefersFavoriteAndSameBuildingAndLongRuns() {
        val slots = mapOf(
            "二教101" to listOf(slot(3, 7, 8, 10)), // 3-6 空闲
            "二教102" to listOf(slot(3, 5, 12, 10)), // 3-4 空闲
            "五教201" to listOf<ClassroomSlot>(), // 3-8 全空
            "五教202" to listOf<ClassroomSlot>(),
        )
        val buildings = mapOf("二教101" to "二教", "二教102" to "二教", "五教201" to "五教", "五教202" to "五教")
        val current = Course(name = "高数", room = "二教101", day = 3, start = 1, end = 2, weeks = (1..16).toList())
        val state = periodState(kind = CurrentClassEngine.Kind.IN_CLASS, targetStart = 3, courses = listOf(current))
        val recs = SmartClassroom.recommendContinuous(
            state = state, roomSlots = slots, roomBuildings = buildings,
            favoriteBuildings = listOf("五教"), favoriteRooms = emptyList(), limit = 10,
        )
        assertTrue(recs.isNotEmpty())
        // state 将 current 归入 currentCourses，同楼栋二教101（3-6）应优先于五教
        val first = recs.first()
        assertEquals("二教101", first.room)
        assertTrue(first.sameBuildingAsCurrent)
        assertTrue(first.reason.contains("同楼直达"))
        // 同当前教学楼的二教102（虽只空 2 节）优先于非本楼的五教201（空 5 节），方便下课直接就近自习
        assertTrue(recs.indexOfFirst { it.room == "二教102" } < recs.indexOfFirst { it.room == "五教201" })
        // 收藏教室置顶
        val fav = SmartClassroom.recommendContinuous(state, slots, buildings, favoriteBuildings = emptyList(), favoriteRooms = listOf("五教202"))
        assertEquals("五教202", fav.first().room)
        assertTrue(fav.first().favorite)
    }

    @Test
    fun recommendContinuous_returnsEmptyWhenNextPeriodIsBusy() {
        val slots = mapOf("二教101" to listOf<ClassroomSlot>())
        val busy = Course(name = "英语", day = 3, start = 3, end = 4, weeks = listOf(10))
        val state = periodState(kind = CurrentClassEngine.Kind.BREAK, targetStart = 3, courses = listOf(busy))
        val recs = SmartClassroom.recommendContinuous(state, slots, mapOf("二教101" to "二教"))
        assertEquals(0, recs.size)
    }

    @Test
    fun recommendContinuous_respectsNextCourseWindow() {
        val slots = mapOf("二教101" to listOf<ClassroomSlot>(), "二教102" to listOf<ClassroomSlot>())
        val next = Course(name = "线代", day = 3, start = 7, end = 8, weeks = listOf(10))
        val state = periodState(kind = CurrentClassEngine.Kind.BREAK, targetStart = 3, courses = listOf(next))
        val recs = SmartClassroom.recommendContinuous(state, slots, mapOf("二教101" to "二教", "二教102" to "二教"))
        assertEquals(2, recs.size)
        // 连续空闲应止于第 6 节（第 7 节有课）
        assertEquals(3, recs.first().fromPeriod)
        assertEquals(6, recs.first().toPeriod)
        assertEquals(4, recs.first().freePeriods)
    }

    @Test
    fun heatmap_aggregatesFreeRoomsPerBuildingBlock() {
        val slots = mapOf(
            "二教101" to listOf(slot(3, 3, 4, 10)),
            "二教102" to emptyList(),
            "五教201" to listOf(slot(3, 1, 12, 10)),
        )
        val buildings = mapOf("二教101" to "二教", "二教102" to "二教", "五教201" to "五教")
        val rows = SmartClassroom.heatmap(slots, buildings, listOf("二教", "五教"), day = 3, week = 10)
        assertEquals(2, rows.size)
        val erjiao = rows.first { it.building == "二教" }
        assertEquals(2, erjiao.totalRooms)
        assertEquals(6, erjiao.cells.size) // 1-2,3-4,...,11-12
        val block3to4 = erjiao.cells.first { it.startPeriod == 3 && it.endPeriod == 4 }
        assertEquals(1, block3to4.freeRooms) // 二教101 3-4有课，二教102 空闲
        assertFalse(block3to4.freeRatio != 0.5)
        val block1to2 = erjiao.cells.first { it.startPeriod == 1 && it.endPeriod == 2 }
        assertEquals(2, block1to2.freeRooms)
        val wujiao = rows.first { it.building == "五教" }
        assertEquals(0, wujiao.cells.sumOf { it.freeRooms })
    }
}
