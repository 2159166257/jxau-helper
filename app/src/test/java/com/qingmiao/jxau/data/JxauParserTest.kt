package com.qingmiao.jxau.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JxauParserTest {
    @Test
    fun parseWeeks_handlesRangesParityAndLists() {
        assertEquals((1..16).toList(), JxauApi.parseWeeks("1-16周"))
        assertEquals((1..15 step 2).toList(), JxauApi.parseWeeks("1-15单周"))
        assertEquals((2..16 step 2).toList(), JxauApi.parseWeeks("2-16双周"))
        assertEquals(listOf(1, 2, 3, 4, 6, 8, 9, 10), JxauApi.parseWeeks("1-4,6,8-10"))
        assertEquals(listOf(1, 3, 5, 7), JxauApi.parseWeeks("第1-8周(单)"))
        assertEquals(listOf(2, 4, 6, 8), JxauApi.parseWeeks("1-8周（双）"))
        assertEquals(listOf(5), JxauApi.parseWeeks("第5周"))
        assertTrue(JxauApi.parseWeeks("").isEmpty())
    }

    @Test
    fun parseDay_handlesStyles() {
        assertEquals(1, JxauApi.parseDay("1.星期一"))
        assertEquals(3, JxauApi.parseDay("星期三"))
        assertEquals(7, JxauApi.parseDay("周日"))
        assertEquals(7, JxauApi.parseDay("星期天"))
        assertEquals(6, JxauApi.parseDay("6"))
        assertEquals(0, JxauApi.parseDay(""))
    }

    @Test
    fun parsePeriods_handlesRangesAndCompactNumbers() {
        assertEquals(1 to 2, JxauApi.parsePeriods("1-2"))
        assertEquals(3 to 4, JxauApi.parsePeriods("第3-4节"))
        assertEquals(1 to 2, JxauApi.parsePeriods("0102"))
        assertEquals(11 to 12, JxauApi.parsePeriods("11-12"))
        assertEquals(5 to 5, JxauApi.parsePeriods("5"))
        assertNull(JxauApi.parsePeriods("未安排"))
    }

    @Test
    fun parseCourses_mapsLegacyJxauFieldsAndDeduplicates() {
        val item1 = JSONObject()
            .put("KcMc", "高等数学B（上）")
            .put("Skdd", "教学楼A-201")
            .put("SkZhou", "1-16周")
            .put("XingQi", "1.星期一")
            .put("Jieci", "1-2")
            .put("Rkls", "陈明远")
            .put("SjdText", "第1-2节")
            .put("Skdx", "2026级本科")
            .put("KkDw", "理学院")
        val item2 = JSONObject(item1.toString())
        val item3 = JSONObject()
            .put("Kcmc", "普通化学实验")
            .put("Skdd", "理学楼B-105")
            .put("SkZhou", "2-14双周")
            .put("XQJ", "4")
            .put("Jc", "0506")
            .put("Rkjs", "林清和")
        val root = JSONObject().put("Result", true).put("Data", JSONArray().put(item1).put(item2).put(item3))

        val result = JxauApi.parseCourses(root)
        assertEquals(2, result.size)
        val first = result.first { it.name == "高等数学B（上）" }
        assertEquals("教学楼A-201", first.room)
        assertEquals("陈明远", first.teacher)
        assertEquals(1, first.day)
        assertEquals(1, first.start)
        assertEquals(2, first.end)
        assertEquals((1..16).toList(), first.weeks)
        assertEquals(Course.SOURCE_JW, first.source)
        val second = result.first { it.name == "普通化学实验" }
        assertEquals(4, second.day)
        assertEquals(5, second.start)
        assertEquals(6, second.end)
        assertEquals((2..14 step 2).toList(), second.weeks)
        assertTrue(first.colorIndex in 0 until 10)
    }

    @Test
    fun parseGrades_readsScoresCreditsAndCategories() {
        val data = JSONArray()
            .put(
                JSONObject()
                    .put("Xq", "20261")
                    .put("Kcmc", "高等数学B（上）")
                    .put("Zpcj", "92")
                    .put("Pscj", "94")
                    .put("Kscj", "91")
                    .put("Xf", "5")
                    .put("Kclb", "必修")
                    .put("Xs", "80"),
            )
            .put(
                JSONObject()
                    .put("Xq", "20261")
                    .put("Kcmc", "大学体育Ⅲ")
                    .put("Zpcj", "优秀")
                    .put("Xf", "1")
                    .put("Kclb", "必修"),
            )
        val result = JxauApi.parseGrades(JSONObject().put("Result", true).put("Data", data))
        assertEquals(2, result.size)
        val math = result[0]
        assertEquals("高等数学B（上）", math.courseName)
        assertEquals("92", math.scoreText)
        assertEquals("94", math.usualScore)
        assertEquals("91", math.examScore)
        assertEquals(5.0, math.credits, 0.0001)
        assertEquals("必修", math.category)
        assertEquals("80", math.hours)
        assertTrue(math.passed)
        assertEquals("优秀", result[1].scoreText)
        assertTrue(result[1].passed)
        assertNull(result[1].numericScore)
    }

    @Test
    fun parseExams_mapsExamFields() {
        val item = JSONObject()
            .put("Ksbname", "高等数学B（上）")
            .put("KsSj", "2026-12-27 09:00-11:00")
            .put("Ksdd", "教学楼A-201")
            .put("Jkls", "陈明远")
            .put("Kslb", "闭卷考试")
            .put("Ksdx", "软件工程2601班")
            .put("Kclb", "必修")
        val result = JxauApi.parseExams(JSONObject().put("Result", true).put("Data", JSONArray().put(item)))
        assertEquals(1, result.size)
        assertEquals("高等数学B（上）", result[0].name)
        assertEquals("2026-12-27 09:00-11:00", result[0].time)
        assertEquals("教学楼A-201", result[0].room)
        assertEquals("陈明远", result[0].invigilator)
        assertEquals("闭卷考试", result[0].type)
        assertNotNull(DateUtils.examDateTime(result[0]))
    }
}
