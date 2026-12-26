package com.qingmiao.jxau.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class RealDataFixesTest {

    @Test
    fun cleanTeacherNames_stripsWorkIdsAndSplitsConcatenatedNames() {
        assertEquals("何钢", JxauApi.cleanTeacherNames("4676.何钢"))
        assertEquals("张栩宁、祝超超、李洪涛", JxauApi.cleanTeacherNames("6615.张栩宁、6229.祝超超、6397.李洪涛"))
        assertEquals("张栩宁、祝超超", JxauApi.cleanTeacherNames("6615.张栩宁6229.祝超超"))
        assertEquals("张三、李四", JxauApi.cleanTeacherNames("张三,李四"))
        assertEquals("张三", JxauApi.cleanTeacherNames("张三、张三"))
        assertEquals("", JxauApi.cleanTeacherNames(""))
    }

    @Test
    fun parseCourses_realShape_cleansTeacherAndWeeks() {
        val root = JSONObject().put("Result", true).put(
            "Data",
            JSONArray().put(
                JSONObject()
                    .put("KcMc", "大学英语I读写")
                    .put("Rkls", "4676.何钢")
                    .put("SkZhou", "5,7-13")
                    .put("XingQi", "1.星期一")
                    .put("Jieci", "上午 1-2节")
                    .put("Skdd", "5-506（北楼）")
            )
        )
        val list = JxauApi.parseCourses(root)
        assertEquals(1, list.size)
        assertEquals("何钢", list[0].teacher)
        assertEquals("大学英语I读写", list[0].name)
        assertEquals(1, list[0].day)
        assertEquals(1, list[0].start)
        assertEquals(2, list[0].end)
        assertTrue(list[0].activeIn(5))
        assertFalse(list[0].activeIn(6))
        assertTrue(list[0].activeIn(10))
        assertTrue(list[0].activeIn(13))
        assertFalse(list[0].activeIn(14))
        assertFalse(list[0].activeIn(16))
    }

    @Test
    fun formatExamTime_handlesFullWidthColonAndEveningPeriod() {
        val morning = JxauApi.parseExams(
            JSONObject().put(
                "Data",
                JSONArray().put(
                    JSONObject()
                        .put("Kcmc", "中国近现代史纲要")
                        .put("Ksbname", "中国近现代史纲要5106班")
                        .put("KsSj", "2027-1-5第19周星期二上午9：00-11：00")
                        .put("Ksday", "2027-1-5")
                        .put("Kszhou", "19")
                        .put("Ksdd", "5-206（北楼）")
                        .put("Jkls", "贺雪梅,冯薇")
                        .put("Khfs", "考试")
                        .put("Kclb", "公共课")
                )
            )
        ).single()
        assertEquals("中国近现代史纲要", morning.name)
        assertEquals("2027-01-05 09:00-11:00（周二 · 第19周）", morning.time)
        assertEquals("2027-1-5", morning.dateHint)
        assertEquals("贺雪梅、冯薇", morning.invigilator)
        assertEquals("考试", morning.type)
        assertEquals(LocalDateTime.of(2027, 1, 5, 9, 0), DateUtils.examStartDateTime(morning))
        assertEquals(LocalDateTime.of(2027, 1, 5, 11, 0), DateUtils.examEndDateTime(morning))
        assertEquals("09:00 - 11:00", DateUtils.examTimeRange(morning))

        val evening = JxauApi.parseExams(
            JSONObject().put(
                "Data",
                JSONArray().put(
                    JSONObject()
                        .put("Kcmc", "高等数学D1")
                        .put("Ksbname", "高等数学D15106班")
                        .put("KsSj", "2027-1-6第19周星期三晚上7：00-9：00")
                        .put("Ksday", "2027-1-6")
                        .put("Kszhou", "19")
                )
            )
        ).single()
        assertEquals("高等数学D1", evening.name)
        assertEquals(LocalDateTime.of(2027, 1, 6, 19, 0), DateUtils.examStartDateTime(evening))
        assertEquals(LocalDateTime.of(2027, 1, 6, 21, 0), DateUtils.examEndDateTime(evening))
    }

    @Test
    fun parseExams_fallbackNameStripsClassNumberAndKeepsLegacyCanonicalFormat() {
        val fallback = JxauApi.parseExams(
            JSONObject().put("Data", JSONArray().put(JSONObject().put("Ksbname", "大学物理5106班").put("KsSj", "2026-12-27 09:00-11:00")))
        ).single()
        assertEquals("大学物理", fallback.name)
        assertEquals("2026-12-27 09:00-11:00", fallback.time)
    }

    @Test
    fun unscheduledExam_isNotTreatedAsMidnightNorPast() {
        val item = JSONObject()
            .put("Kcmc", "C语言程序设计")
            .put("Ksbname", "C语言程序设计5106班")
            .put("KsSj", JSONObject.NULL)
            .put("Ksday", "未定")
            .put("Kszhou", "未定")
            .put("Kstime", "未定")
            .put("Ksdd", JSONObject.NULL)
            .put("Khfs", "考试")
        val exam = JxauApi.parseExams(JSONObject().put("Data", JSONArray().put(item))).single()
        assertEquals("C语言程序设计", exam.name)
        assertEquals("", exam.time)
        assertEquals("", exam.dateHint)
        assertNull(DateUtils.examStartDateTime(exam))
        assertNull(DateUtils.examEndDateTime(exam))
        assertEquals("考试时间待定".isNotBlank(), true)

        val roundTrip = ExamRecord.fromJson(exam.toJson())
        assertEquals(exam.copy(id = roundTrip.id), roundTrip)

        // 仅有日期没有时间时，也不得伪造 00:00 开考
        val onlyDate = ExamRecord(name = "补考", time = "2027-02-20", dateHint = "2027-02-20")
        assertNull(DateUtils.examStartDateTime(onlyDate))
        assertNull(DateUtils.examEndDateTime(onlyDate))
    }
}
