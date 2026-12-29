package com.qingmiao.jxau.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class CampusDigestTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 20)

    private fun millis(text: String): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun baseSettings() = AppSettings(
        backupReminderDays = 0,
        classBeforeMinutes = 0,
        parcelReminderHours = 0,
        alertKinds = DEFAULT_ALERT_KINDS,
    )

    private fun digestState(settings: AppSettings = baseSettings(), now: Long): PersistedState = PersistedState(
        settings = settings,
        lifeSettings = LifeSettings(lowBalanceThreshold = 10.0),
        electricitySnapshots = listOf(
            ElectricitySnapshot(
                id = "light-low",
                source = "lighting",
                roomKey = "L1",
                roomName = "东区 1 栋 101",
                remainingKwh = 5.0,
                capturedAt = now - 2_000L,
            ),
            ElectricitySnapshot(
                id = "aircon-low",
                source = "cloud_aircon",
                roomKey = "A1",
                roomName = "东区 1 栋 101",
                remainingKwh = 7.0,
                capturedAt = now - 1_000L,
            ),
        ),
    )

    @Test
    fun nextExamSummary_prefersNearestOfficialOrCustomAndFormatsRelativeDay() {
        val exams = listOf(
            ExamRecord(name = "已过期教务考试", time = "2026-12-18 09:00"),
            ExamRecord(name = "教务英语", time = "2026-12-23 09:00"),
        )
        val plans = listOf(
            ExamPlanItem("custom_math", "高等数学竞赛", "考试", "2026-12-21"),
            ExamPlanItem("school_week", "校历考试周", "校历", "2026-12-22", official = true),
            ExamPlanItem("ref_cet", "四级参考窗口", "四六级", "2026-12-20"),
        )
        assertEquals(
            "最近考试：高等数学竞赛 · 明天考试（12月21日）",
            nextExamSummary(exams, plans, today),
        )
        assertEquals(
            "最近考试：英语四级 · 今天开考（12月20日）",
            nextExamSummary(listOf(ExamRecord(name = "英语四级", time = "2026-12-20 09:00")), emptyList(), today),
        )
        assertEquals(
            "最近考试：英语四级 · 3天后（12月23日）",
            nextExamSummary(listOf(ExamRecord(name = "英语四级", time = "2026-12-23 09:00")), emptyList(), today),
        )
    }

    @Test
    fun nextExamSummary_marksReferenceFallbackAndIgnoresExpired() {
        val refs = listOf(
            ExamPlanItem("ref_old", "过期参考", "四六级", "2026-12-19"),
            ExamPlanItem(
                "ref_cet_2026",
                "下半年全国大学英语四六级笔试（参考窗口）",
                "四六级",
                "2026-12-23",
            ),
        )
        val summary = nextExamSummary(emptyList(), refs, today)
        assertTrue(summary.contains("3天后"))
        assertTrue(summary.contains("12月23日"))
        assertTrue(summary.endsWith("（参考）"))
        assertEquals(
            "",
            nextExamSummary(emptyList(), refs.take(1), today),
        )
    }

    @Test
    fun runProgressSummary_formatsPercentAndCompletedState() {
        assertEquals("乐跑自查 18.5/40.0km (46%)", runProgressSummary(18.5, 40.0))
        assertTrue(runProgressSummary(40.0, 40.0).contains("已达标"))
        assertTrue(runProgressSummary(45.0, 40.0).contains("已达标"))
        assertTrue(runProgressSummary(0.0, 0.0).contains("已达标"))
    }

    @Test
    fun powerSnapshotSummary_handlesLightingAirconEnergyFallbackAndEmpty() {
        val lightingOnly = PersistedState(
            electricitySnapshots = listOf(
                ElectricitySnapshot(id = "old-light", source = "lighting", remainingKwh = 10.0, capturedAt = 100L),
                ElectricitySnapshot(id = "new-light", source = "lighting", remainingKwh = 42.5, capturedAt = 200L),
            ),
        )
        assertEquals("照明 42.5度", powerSnapshotSummary(lightingOnly))

        val both = lightingOnly.copy(
            electricitySnapshots = lightingOnly.electricitySnapshots + ElectricitySnapshot(
                id = "aircon",
                source = "cloud_aircon",
                remainingKwh = 61.0,
                capturedAt = 150L,
            ),
        )
        assertEquals("照明 42.5度 · 空调 61.0度", powerSnapshotSummary(both))

        val energyOnly = PersistedState(
            electricitySnapshots = listOf(
                ElectricitySnapshot(id = "energy", source = "energy", remainingKwh = 12.3, capturedAt = 100L),
            ),
        )
        assertEquals("能源 12.3度", powerSnapshotSummary(energyOnly))
        assertEquals("", powerSnapshotSummary(PersistedState()))
    }

    @Test
    fun buildWidgetSnapshot_populatesV225FieldsAndKeepsLegacySemantics() {
        val now = LocalDateTime.of(2026, 12, 21, 9, 5)
        val state = PersistedState(
            courses = listOf(
                Course(name = "高等数学", room = "A101", day = 1, start = 1, end = 2, weeks = listOf(1)),
            ),
            todos = listOf(TodoItem(title = "交报告", dueDate = "2026-12-21")),
            electricitySnapshots = listOf(
                ElectricitySnapshot(source = "lighting", roomKey = "L1", remainingKwh = 42.5, capturedAt = 100L),
                ElectricitySnapshot(source = "cloud_aircon", roomKey = "A1", remainingKwh = 61.0, capturedAt = 200L),
            ),
            settings = baseSettings(),
        )
        val snapshot = buildWidgetSnapshot(
            state = state,
            now = now,
            examItems = listOf(ExamPlanItem("linear", "线性代数补测", "考试", "2026-12-22")),
            runCompletedKm = 18.5,
            runTargetKm = 40.0,
        )

        assertEquals("最近考试：线性代数补测 · 明天考试（12月22日）", snapshot.examText)
        assertEquals("乐跑自查 18.5/40.0km (46%)", snapshot.runText)
        assertEquals("照明 42.5度 · 空调 61.0度", snapshot.powerText)
        assertEquals("上午第3-4节可安排自习", snapshot.studyHintText)
        assertEquals(1, snapshot.todayLines.size)
        assertTrue(snapshot.todayLines.first().contains("高等数学"))
        // 保持既有 footer 语义：正在上的这门课（1-2 节连上）在 09:40 结束前仍作为当前课程显示其起始节时间，仅新增字段不改旧字段
        assertEquals("下一节 08:00 高等数学 · 1 项待办到期", snapshot.footer)
        assertTrue(snapshot.lifeSummary.contains("待取") || snapshot.lifeSummary.isNotBlank())

        val legacyCall = buildWidgetSnapshot(state, now)
        assertEquals("", legacyCall.examText)
        assertEquals("", legacyCall.runText)
        assertEquals(snapshot.todayLines, legacyCall.todayLines)
        assertEquals(snapshot.footer, legacyCall.footer)
    }

    @Test
    fun studyHintSummary_findsNextAfternoonFreePair() {
        val courses = listOf(
            Course(name = "实验课", day = 1, start = 5, end = 6, weeks = listOf(1)),
        )
        val hint = studyHintSummary(
            courses = courses,
            now = LocalDateTime.of(2026, 12, 21, 14, 10),
            periodTimes = DEFAULT_PERIOD_TIMES,
        )
        assertEquals("午后第7-8节可安排自习", hint)
    }

    @Test
    fun buildDigestAlerts_isIdempotentAndIncludesExamPowerAndRunMilestone() {
        val now = millis("2026-12-28T10:00")
        val state = digestState(now = now)
        val examItems = listOf(
            ExamPlanItem("custom_1", "高等数学竞赛", "考试", "2026-12-30"),
            ExamPlanItem("custom_1", "高等数学竞赛", "考试", "2026-12-30"),
            ExamPlanItem("ref_cet", "四级（参考窗口）", "四六级", "2026-12-29"),
        )

        val alerts = buildDigestAlerts(state, examItems, 18.5, 40.0, now)
        assertEquals(alerts.size, alerts.map { it.id }.distinct().size)
        assertEquals(4, alerts.size)

        val examAlert = alerts.single { it.id == "digest_exam:custom_1:2026-12-30" }
        assertEquals("exam_calendar", examAlert.kind)
        assertEquals("exam_calendar", examAlert.route)
        assertTrue(alerts.none { it.id.contains("ref_cet") })

        assertTrue(alerts.any { it.id == "digest_power:lighting:L1:2026-12-28" && it.route == "electricity" })
        assertTrue(alerts.any { it.id == "power:cloud_aircon:A1:2026-12-28" && it.kind == "electricity" })

        val runAlert = alerts.single { it.kind == "run" }
        assertTrue(runAlert.id.startsWith("digest_run:2026-W"))
        assertEquals("fitness", runAlert.route)
        assertTrue(runAlert.body.contains("18.5/40.0km"))
    }

    @Test
    fun buildDigestAlerts_respectsAlertKindSwitchesAndQuietHours() {
        val now = millis("2026-12-28T10:00")
        val examItems = listOf(ExamPlanItem("custom_1", "高等数学竞赛", "考试", "2026-12-30"))

        val disabledSettings = baseSettings().copy(alertKinds = listOf("todo"))
        val disabled = buildDigestAlerts(digestState(disabledSettings, now), examItems, 18.5, 40.0, now)
        assertTrue(disabled.isEmpty())

        val quietSettings = baseSettings().copy(quietStartHour = 22, quietEndHour = 7)
        val late = millis("2026-12-28T23:00")
        val quiet = buildDigestAlerts(digestState(quietSettings, late), examItems, 18.5, 40.0, late)
        assertTrue(quiet.isEmpty())

        val daytime = buildDigestAlerts(digestState(quietSettings, now), examItems, 18.5, 40.0, now)
        assertTrue(daytime.any { it.kind == "exam_calendar" })
        assertTrue(daytime.any { it.kind == "electricity" })
    }

    @Test
    fun buildDigestAlerts_usesAtMostOneReferenceExamWhenNoPreferredExamExists() {
        val now = millis("2026-12-28T10:00")
        val state = PersistedState(settings = baseSettings())
        val items = listOf(
            ExamPlanItem("ref_a", "四级（参考窗口）", "四六级", "2026-12-29"),
            ExamPlanItem("ref_b", "考研（参考窗口）", "考研", "2026-12-30"),
        )
        val alerts = buildDigestAlerts(state, items, 0.0, 40.0, now)
        assertEquals(1, alerts.size)
        assertEquals("digest_exam:ref_a:2026-12-29", alerts.single().id)
        assertTrue(alerts.single().body.contains("参考窗口"))
        assertFalse(alerts.any { it.kind == "run" })
    }
}
