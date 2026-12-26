package com.qingmiao.jxau.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** v2.6.0 新增纯逻辑的回归测试：GPA、今日聚合、小组件快照、ICS 导出、更新清单与电费接口约定。 */
class UpgradeTest {
    private val today = LocalDate.of(2026, 9, 7) // 周一

    private fun course(
        name: String = "高等数学",
        day: Int = 1,
        start: Int = 1,
        end: Int = 2,
        weeks: List<Int> = listOf(1, 2),
        room: String = "A101",
    ) = Course(name = name, room = room, teacher = "张老师", day = day, start = start, end = end, weeks = weeks)

    private fun state(
        courses: List<Course> = emptyList(),
        todos: List<TodoItem> = emptyList(),
        exams: List<ExamRecord> = emptyList(),
        countdowns: List<CountdownEvent> = emptyList(),
        readings: List<ElectricityReading> = emptyList(),
        threshold: Double = 10.0,
        settings: AppSettings = AppSettings(semesterStartDate = "2026-09-07", totalWeeks = 20),
    ) = PersistedState(
        courses = courses,
        todos = todos,
        exams = exams,
        countdowns = countdowns,
        electricityReadings = readings,
        lifeSettings = LifeSettings(lowBalanceThreshold = threshold),
        settings = settings,
    )

    private fun grade(name: String, score: String, credits: Double, semester: String = "2025-2026-1") =
        GradeRecord(semester = semester, courseName = name, scoreText = score, credits = credits)

    // ---------- GPA ----------

    @Test
    fun gradePoint4_mapsBoundaries() {
        val expected = mapOf(
            100.0 to 4.0, 90.0 to 4.0, 89.9 to 3.7, 85.0 to 3.7, 84.0 to 3.3, 82.0 to 3.3,
            81.0 to 3.0, 78.0 to 3.0, 77.0 to 2.7, 75.0 to 2.7, 74.0 to 2.3, 72.0 to 2.3,
            71.0 to 2.0, 68.0 to 2.0, 67.0 to 1.5, 64.0 to 1.5, 63.0 to 1.0, 60.0 to 1.0, 59.9 to 0.0, 0.0 to 0.0,
        )
        expected.forEach { (score, point) -> assertEquals("score=$score", point, gradePoint4(score), 1e-9) }
    }

    @Test
    fun gradePoint5_isLinearAboveSixtyAndClamped() {
        assertEquals(0.0, gradePoint5(59.99), 1e-9)
        assertEquals(1.0, gradePoint5(60.0), 1e-9)
        assertEquals(3.5, gradePoint5(85.0), 1e-9)
        assertEquals(4.2, gradePoint5(92.0), 1e-9)
        assertEquals(5.0, gradePoint5(100.0), 1e-9)
        assertEquals(5.0, gradePoint5(130.0), 1e-9)
    }

    @Test
    fun computeGradeStats_addsCreditWeightedGpa() {
        val stats = computeGradeStats(
            listOf(
                grade("高数", "92", 3.0),
                grade("英语", "85", 2.0),
                grade("体育", "58", 1.0),
                grade("选修", "优秀", 2.0),
            ),
        )
        // 仅百分制且有学分的课程参与绩点：(4.0*3 + 3.7*2 + 0*1) / 6
        assertEquals((4.0 * 3 + 3.7 * 2) / 6.0, stats.gpa4!!, 1e-9)
        assertEquals((4.2 * 3 + 3.5 * 2) / 6.0, stats.gpa5!!, 1e-9)
        assertEquals(7.0, stats.earnedCredits, 1e-9)
        assertEquals(4, stats.totalCourses)
        assertEquals(3, stats.numericCourses)
        assertEquals(1, stats.failedCourses)
        assertEquals((92.0 * 3 + 85.0 * 2 + 58.0 * 1) / 6.0, stats.weightedAverage!!, 1e-9)
    }

    @Test
    fun computeGradeStats_withoutCreditsHasNoGpaButKeepsSimpleAverage() {
        val stats = computeGradeStats(listOf(grade("A", "80", 0.0), grade("B", "90", 0.0)))
        assertNull(stats.gpa4)
        assertNull(stats.gpa5)
        assertNull(stats.weightedAverage)
        assertEquals(85.0, stats.simpleAverage!!, 1e-9)
        assertFalse(stats.usesCredits)
        assertEquals(0.0, stats.earnedCredits, 1e-9)

        val empty = computeGradeStats(emptyList())
        assertNull(empty.gpa4)
        assertNull(empty.headlineAverage)
        assertEquals(0, empty.totalCourses)
    }

    @Test
    fun computeSemesterStats_groupsAndSortsNewestFirst() {
        val stats = computeSemesterStats(
            listOf(
                grade("旧课", "70", 2.0, "2024-2025-2"),
                grade("新课A", "95", 3.0, "2025-2026-1"),
                grade("新课B", "80", 1.0, "2025-2026-1"),
                grade("新课C", "优秀", 1.0, "2025-2026-1"),
            ),
        )
        assertEquals(listOf("2025-2026-1", "2024-2025-2"), stats.map { it.semester })
        val latest = stats.first()
        assertEquals(3, latest.courses)
        assertEquals(5.0, latest.earnedCredits, 1e-9)
        // (4.0*3 + 3.0*1) / 4
        assertEquals(3.75, latest.gpa4!!, 1e-9)
        // (4.5*3 + 3.0*1) / 4
        assertEquals(4.125, latest.gpa5!!, 1e-9)
        assertEquals((95.0 * 3 + 80.0) / 4.0, latest.weightedAverage!!, 1e-9)
        assertEquals(2.0, stats[1].gpa4!!, 1e-9)
    }

    // ---------- 今日/本周聚合 ----------

    private fun work(title: String, status: String, remaining: String = "") = XxtWork(
        id = title, title = title, course = "课程", status = status, remaining = remaining, detailUrl = "",
    )

    @Test
    fun todayAgenda_prioritisesUrgentAndUpcomingItems() {
        val s = state(
            todos = listOf(
                TodoItem(title = "逾期报告", dueDate = "2026-09-05"),
                TodoItem(title = "今日实验", dueDate = "2026-09-07"),
                TodoItem(title = "下周作业", dueDate = "2026-09-12"),
                TodoItem(title = "远期目标", dueDate = "2026-10-30"),
                TodoItem(title = "已完成", dueDate = "2026-09-06", done = true),
                TodoItem(title = "无日期", dueDate = ""),
            ),
            exams = listOf(
                ExamRecord(name = "临近考试", time = "2026-09-09 09:00", room = "B202"),
                ExamRecord(name = "远期考试", time = "2026-10-20 09:00"),
            ),
            countdowns = listOf(
                CountdownEvent(title = "四六级", targetDate = "2026-09-08"),
                CountdownEvent(title = "考研", targetDate = "2026-12-20"),
            ),
            readings = listOf(ElectricityReading(balance = 3.0, recordedAt = 1_000L)),
        )
        val agenda = buildTodayAgenda(
            s,
            listOf(work("紧急作业", "待完成", "剩余3小时20分钟"), work("普通作业", "待完成"), work("已交", "已完成")),
            today,
        )
        assertEquals(2, agenda.pendingWorks)
        assertEquals(2, agenda.dueTodos)
        assertEquals(1, agenda.upcomingExams)
        assertEquals(1, agenda.upcomingCountdowns)
        assertEquals(5, agenda.lines.size)
        assertFalse(agenda.isEmpty)
        assertEquals(listOf("学习通作业", "待办逾期", "待办到期", "考试", "倒计时"), agenda.lines.map { it.kind })
        assertTrue(agenda.lines[0].urgent)
        assertEquals("xxt", agenda.lines[0].route)
        assertEquals("已逾期 2 天", agenda.lines[1].detail)
        assertEquals("今天到期", agenda.lines[2].detail)
        assertTrue(agenda.lines[3].urgent)
        assertEquals("9月9日 09:00 · B202", agenda.lines[3].detail)
        assertEquals("exams", agenda.lines[3].route)
        assertEquals("还有 1 天", agenda.lines[4].detail)
        assertEquals("countdown", agenda.lines[4].route)
    }

    @Test
    fun todayAgenda_surfacesLowBalanceAndHandlesQuietDays() {
        val low = buildTodayAgenda(
            state(readings = listOf(ElectricityReading(balance = 3.0, recordedAt = 1_000L))),
            emptyList(), today,
        )
        assertEquals(1, low.lines.size)
        assertEquals("电费", low.lines[0].kind)
        assertEquals("electricity", low.lines[0].route)
        assertTrue(low.lines[0].urgent)
        assertTrue(low.lines[0].detail.contains("3.00"))

        val ok = buildTodayAgenda(
            state(readings = listOf(ElectricityReading(balance = 80.0, recordedAt = 1_000L))),
            emptyList(), today,
        )
        assertTrue(ok.isEmpty)
        assertEquals(0, ok.pendingWorks)
        assertEquals(0, ok.dueTodos)
    }

    // ---------- 小组件快照 ----------

    @Test
    fun widgetSnapshot_showsCurrentWeekAndNextClass() {
        val s = state(
            courses = listOf(
                course(name = "高等数学", day = 1, start = 1, end = 2, weeks = listOf(1, 2)),
                course(name = "大学英语", day = 1, start = 3, end = 4, weeks = listOf(2)),
                course(name = "周二体育", day = 2, start = 5, end = 6, weeks = listOf(1)),
            ),
            todos = listOf(TodoItem(title = "交报告", dueDate = "2026-09-07")),
        )
        val morning = buildWidgetSnapshot(s, LocalDateTime.of(2026, 9, 7, 7, 30))
        assertEquals("9月7日 周一", morning.dateLabel)
        assertEquals("第1周", morning.weekLabel)
        assertEquals(1, morning.lines.size)
        assertTrue(morning.lines[0].contains("高等数学"))
        assertTrue(morning.lines[0].contains("@ A101"))
        assertTrue(morning.footer.contains("下一节"))
        assertTrue(morning.footer.contains("高等数学"))
        assertTrue(morning.footer.contains("1 项待办到期"))

        val evening = buildWidgetSnapshot(s, LocalDateTime.of(2026, 9, 7, 21, 0))
        assertEquals("今日课程已结束 · 1 项待办到期", evening.footer)

        val sunday = buildWidgetSnapshot(s, LocalDateTime.of(2026, 9, 13, 9, 0))
        assertEquals("9月13日 周日", sunday.dateLabel)
        assertEquals("第1周", sunday.weekLabel)
        assertTrue(sunday.lines.isEmpty())
        assertEquals("今天没有课 · 1 项待办到期", sunday.footer)
    }

    // ---------- ICS ----------

    @Test
    fun icsExport_emitsOneEventPerWeekWithReminder() {
        val c = course(name = "高等数学, A班;实验", weeks = listOf(1, 2), room = "A101")
        val ics = IcsExport.build(
            state(courses = listOf(c)),
            today = today,
            generatedAt = Instant.parse("2026-09-01T00:00:00Z"),
        )
        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\n"))
        assertTrue(ics.endsWith("END:VCALENDAR\r\n"))
        assertEquals(2, Regex("BEGIN:VEVENT").findAll(ics).count())
        assertEquals(2, Regex("BEGIN:VALARM").findAll(ics).count())
        assertTrue(ics.contains("UID:${c.id}-w1@qingmiao.jxau"))
        assertTrue(ics.contains("UID:${c.id}-w2@qingmiao.jxau"))
        assertTrue(ics.contains("DTSTART;TZID=Asia/Shanghai:20260907T080000"))
        assertTrue(ics.contains("DTEND;TZID=Asia/Shanghai:20260907T094000"))
        assertTrue(ics.contains("DTSTART;TZID=Asia/Shanghai:20260914T080000"))
        assertTrue(ics.contains("TRIGGER:-PT15M"))
        assertTrue(ics.contains("DTSTAMP:20260901T000000Z"))
        assertTrue(ics.contains("SUMMARY:高等数学\\, A班\\;实验"))
        assertTrue(ics.contains("LOCATION:A101"))
        assertTrue(ics.contains("教师：张老师 · 第1周"))
        // 每个物理行不超过 75 个 UTF-8 字节
        ics.split("\r\n").forEach { line -> assertTrue("line too long: $line", line.toByteArray(Charsets.UTF_8).size <= 75) }
    }

    @Test
    fun icsExport_skipsUnknownPeriodsAndInvalidWeeks() {
        val ics = IcsExport.build(
            state(
                courses = listOf(
                    course(name = "无时间", start = 99, end = 100, weeks = listOf(1)),
                    course(name = "无周次", weeks = emptyList()),
                    course(name = "正常", weeks = listOf(1, 31, 0)),
                ),
            ),
            today = today,
            generatedAt = Instant.parse("2026-09-01T00:00:00Z"),
        )
        assertEquals(1, Regex("BEGIN:VEVENT").findAll(ics).count())
        assertTrue(ics.contains("SUMMARY:正常"))
    }

    @Test
    fun icsEscapeAndFold_preserveContent() {
        assertEquals("a\\\\b\\;c\\,d\\ne\\nf", IcsExport.escape("a\\b;c,d\ne\nf"))
        val text = "DESCRIPTION:" + "江农helper 课表内容".repeat(30)
        val folded = IcsExport.fold(text)
        assertTrue(folded.contains("\r\n "))
        folded.split("\r\n").forEach { line -> assertTrue(line.toByteArray(Charsets.UTF_8).size <= 75) }
        assertEquals(text, folded.replace("\r\n ", ""))
    }

    // ---------- 更新清单与设置默认值 ----------

    private fun githubRelease(digest: String?, url: String = "https://github.com/2159166257/jxau-helper/releases/download/v2.6.0/app-release.apk"): String {
        val asset = JSONObject()
            .put("name", "app-release.apk")
            .put("browser_download_url", url)
            .put("size", 123456L)
        if (digest != null) asset.put("digest", digest)
        return JSONObject()
            .put("tag_name", "v2.6.0")
            .put("body", "修复\n新增")
            .put("published_at", "2026-12-26T00:00:00Z")
            .put("assets", org.json.JSONArray().put(asset))
            .toString()
    }

    @Test
    fun updateManifest_githubReleaseRequiresValidSha256Digest() {
        val digest = "a".repeat(64)
        val m = parseUpdateManifest(githubRelease("sha256:$digest"))
        assertEquals("2.6.0", m.versionName)
        assertNull(m.versionCode)
        assertEquals(digest, m.sha256)
        assertEquals(123456L, m.size)
        assertEquals(listOf("修复", "新增"), m.notes)
        assertTrue(isUpdateNewer(m, 15, "2.5.1"))
        assertFalse(isUpdateNewer(m, 16, "2.6.0"))
        assertFalse(isUpdateNewer(m, 17, "2.6.0"))

        for (bad in listOf(null, "", "sha256:abc", "md5:" + "a".repeat(32))) {
            val error = runCatching { parseUpdateManifest(githubRelease(bad)) }.exceptionOrNull()
            assertNotNull("digest=$bad should be rejected", error)
            assertTrue(error is IllegalArgumentException)
        }
    }

    @Test
    fun updateManifest_rejectsPlainHttpAndMissingCustomDigest() {
        assertTrue(runCatching { parseUpdateManifest(githubRelease("sha256:" + "b".repeat(64), "http://example.com/app.apk")) }.isFailure)
        val noDigest = JSONObject().put("versionCode", 17).put("versionName", "2.7.0")
            .put("url", "https://example.com/app.apk").toString()
        assertTrue(runCatching { parseUpdateManifest(noDigest) }.isFailure)
        val ok = JSONObject().put("versionCode", 17).put("versionName", "2.7.0")
            .put("url", "https://example.com/app.apk").put("sha256", "c".repeat(64)).toString()
        val m = parseUpdateManifest(ok)
        assertEquals(17, m.versionCode)
        assertTrue(isUpdateNewer(m, 16, "2.6.0"))
    }

    @Test
    fun appSettings_autoUpdateDefaultsOnForOldSnapshotsAndCanBeTurnedOff() {
        assertTrue(AppSettings().autoUpdateEnabled)
        // 旧版本快照没有 autoUpdateConfigured：视为从未手动关闭，默认启用官方更新源。
        assertTrue(AppSettings(autoUpdateCheck = false, autoUpdateConfigured = false).autoUpdateEnabled)
        assertTrue(AppSettings(autoUpdateCheck = true, autoUpdateConfigured = true).autoUpdateEnabled)
        assertFalse(AppSettings(autoUpdateCheck = false, autoUpdateConfigured = true).autoUpdateEnabled)

        val legacy = AppSettings.fromJson(JSONObject().put("darkMode", "system"))
        assertTrue(legacy.autoUpdateCheck)
        assertFalse(legacy.autoUpdateConfigured)
        assertTrue(legacy.autoUpdateEnabled)
        assertTrue(legacy.backgroundSync)
        assertTrue(DEFAULT_UPDATE_MANIFEST_URL.startsWith("https://"))
        assertTrue(DEFAULT_UPDATE_MANIFEST_URL.contains("2159166257/jxau-helper"))

        val off = AppSettings(autoUpdateCheck = false, autoUpdateConfigured = true, backgroundSync = false)
        val restored = AppSettings.fromJson(off.toJson())
        assertFalse(restored.autoUpdateCheck)
        assertTrue(restored.autoUpdateConfigured)
        assertFalse(restored.autoUpdateEnabled)
        assertFalse(restored.backgroundSync)
    }

    // ---------- 电费接口约定 ----------

    @Test
    fun energyLookup_usesUpstreamGetQueryContract() {
        assertEquals("/getWechatUserByPass?phone=13800138000&password=x", JxauEnergyApi.userLookupPath("13800138000"))
        assertTrue(JxauEnergyApi.DEFAULT_BASE.startsWith("http://jxnd.czrxdzonline.cn/"))
    }

    // ---------- v2.9.0 提醒设置与学业进度 ----------

    @Test
    fun alertSettings_roundTripAndQuietHours() {
        val s = AppSettings(
            alertKinds = listOf("todo", "exam"),
            quietStartHour = 22,
            quietEndHour = 7,
            classBeforeMinutes = 15,
            backupReminderDays = 7,
            targetCredits = 160.0,
            customServices = listOf(CampusServiceEntry("测试", "说明", "https://example.com/")),
        )
        val restored = AppSettings.fromJson(s.toJson())
        assertEquals(listOf("todo", "exam"), restored.alertKinds)
        assertEquals(22, restored.quietStartHour)
        assertEquals(7, restored.quietEndHour)
        assertEquals(15, restored.classBeforeMinutes)
        assertEquals(7, restored.backupReminderDays)
        assertEquals(160.0, restored.targetCredits, 1e-9)
        assertEquals(1, restored.customServices.size)
        assertEquals("https://example.com/", restored.customServices.first().url)
        assertTrue(restored.effectiveServices == restored.customServices)
    }

    @Test
    fun academicProgress_usesCreditsAndGpa() {
        val s = state(
            settings = AppSettings(targetCredits = 100.0, semesterStartDate = "2026-09-07", totalWeeks = 20),
        ).copy(grades = listOf(
            grade("高数", "90", 4.0),
            grade("英语", "80", 3.0),
            grade("体育", "优秀", 1.0),
        ))
        val p = AlertEvaluator.academicProgress(s)
        assertEquals(8.0, p.earnedCredits, 1e-9)
        assertEquals(2, p.gradedCourses)
        assertEquals((4.0 * 4.0 + 3.0 * 3.0) / 7.0, p.gpa, 1e-9)
        assertEquals(8, p.progress)
        assertEquals(100.0, p.targetCredits, 1e-9)
    }
}
