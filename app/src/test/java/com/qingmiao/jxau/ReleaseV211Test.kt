package com.qingmiao.jxau

import com.qingmiao.jxau.data.EncryptedBackup
import com.qingmiao.jxau.data.ConflictChoice
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.PeriodTime
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.ThreeWayMerge
import com.qingmiao.jxau.data.UpstreamDetector
import com.qingmiao.jxau.data.mergeCoursesSafely
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseV211Test {
    private fun course(id: String, name: String, day: Int = 1, start: Int = 1, source: String = Course.SOURCE_JW, room: String = "A101") =
        Course(id = id, name = name, day = day, start = start, end = start + 1, room = room, teacher = "张老师", source = source)

    @Test
    fun courseWithFreshUuid_mergesToSameBusinessCourseWithoutDuplicates() {
        val prev = PersistedState(courses = listOf(course("old-id", "高数"), Course(id = "m1", name = "手动", day = 2, start = 3, end = 4, source = Course.SOURCE_MANUAL)))
        val remote = listOf(course("brand-new-uuid", "高数"), course("brand-new-uuid2", "英语", day = 3, start = 5))
        val outcome = mergeCoursesSafely(prev, remote)
        assertEquals(2, outcome.courses.count { it.source == Course.SOURCE_JW })
        assertTrue(outcome.courses.any { it.source == Course.SOURCE_MANUAL })
        assertNull(outcome.warning)
    }

    @Test
    fun suddenDropInRemoteCourses_triggersProtectionAndKeepsOldSchedule() {
        val prev = PersistedState(courses = (1..8).map { course("c$it", "课程$it", day = it, start = 1) })
        val outcome = mergeCoursesSafely(prev, listOf(course("r1", "仅一门")))
        assertTrue(outcome.protectedByFallback)
        assertNotNull(outcome.warning)
        assertEquals(8, outcome.courses.count { it.source != Course.SOURCE_MANUAL })
    }

    @Test
    fun demoStateNeverMixesManualCoursesIntoRealSync() {
        val prev = PersistedState(isDemo = true, courses = listOf(Course(id = "m", name = "演示手动", source = Course.SOURCE_MANUAL)))
        val outcome = mergeCoursesSafely(prev, listOf(course("r1", "真课")))
        assertTrue(outcome.courses.none { it.source == Course.SOURCE_MANUAL })
        assertTrue(!outcome.protectedByFallback)
    }

    @Test
    fun upstreamDetector_acceptsNestedRowsAndFlagsSchemaDrift() {
        val okRoot = JSONObject().put("Result", true).put("Data", JSONObject().put("rows", org.json.JSONArray().put(JSONObject().put("Kcmc", "高数"))))
        assertNull(UpstreamDetector.detectCourses(okRoot, 1))
        val wrongType = JSONObject().put("Result", true).put("Data", org.json.JSONArray().put(JSONObject().put("html", "<b>x</b>")).put(JSONObject().put("html", "<b>y</b>")))
        assertNotNull(UpstreamDetector.detectCourses(wrongType, 0))
        val missingList = JSONObject().put("Result", true).put("Message", "接口调整中")
        assertNotNull(UpstreamDetector.detectGrades(missingList, 0))
        assertNull(UpstreamDetector.detectExams(JSONObject().put("Result", true).put("Data", org.json.JSONArray()), 0))
    }

    @Test
    fun threeWayMerge_preservesConcurrentEditsAndCollectsTrueConflicts() {
        val c1 = course("id1", "线代", room = "B101")
        val base = PersistedState(courses = listOf(c1))
        val localEdited = base.copy(courses = listOf(c1.copy(room = "B102")))
        val incomingUnchanged = base.copy(courses = listOf(c1))
        val (autoMerged, conflicts1) = ThreeWayMerge.mergeIntoState(base, localEdited, incomingUnchanged)
        assertEquals(0, conflicts1.size)
        assertEquals("B102", autoMerged.courses.first().room)

        val incomingAlsoEdited = base.copy(courses = listOf(c1.copy(room = "B103")))
        val (_, conflicts2) = ThreeWayMerge.mergeIntoState(base, localEdited, incomingAlsoEdited)
        assertEquals(1, conflicts2.size)
        val (resolved) = ThreeWayMerge.mergeIntoState(base, localEdited, incomingAlsoEdited, mapOf(conflicts2.first().key to ConflictChoice.USE_REMOTE))
        assertEquals("B103", resolved.courses.first().room)
    }

    @Test
    fun backupCrypto_rejectsWrongPassphraseAndRoundTripsUtf8() {
        val plain = """{"semester":{"name":"2026春"},"courses":[]}"""
        val enc = EncryptedBackup.encrypt(plain, "我的口令123456")
        assertTrue(EncryptedBackup.isEncrypted(enc))
        assertEquals(plain, EncryptedBackup.decrypt(enc, "我的口令123456")!!)
        val failed = runCatching { EncryptedBackup.decrypt(enc, "错误口令123") }
        assertTrue(failed.isFailure)
    }

    @Test
    fun calendarDrafts_carryStableUidAndWholeWeeksWithDayOffset() {
        val settings = com.qingmiao.jxau.data.AppSettings(
            semesterStartDate = "2026-09-07",
            periodTimes = List(10) { PeriodTime("08:00", "08:45") },
        )
        val state = PersistedState(settings = settings, courses = listOf(course("c1", "概率论", day = 3, start = 2, room = "C302")))
        val drafts = com.qingmiao.jxau.data.CalendarSync.drafts(state, today = java.time.LocalDate.parse("2026-09-07")).filter { it.description.contains("第1周") }
        assertEquals(1, drafts.size)
        assertTrue(drafts.first().uid.startsWith("course-"))
        // 2026-09-07 is Monday, day=3 -> Wednesday 09-09, 08:00 + 45min offset for period 2
        val dt = java.time.Instant.ofEpochMilli(drafts.first().startMs).atZone(java.time.ZoneId.of("Asia/Shanghai")).toLocalDateTime()
        assertEquals("2026-09-09", dt.toLocalDate().toString())
    }
}
