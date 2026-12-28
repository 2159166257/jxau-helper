package com.qingmiao.jxau.data

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class ReleaseV220Test {

    private val shanghai: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun ms(date: LocalDate, hour: Int, minute: Int): Long =
        LocalDateTime.of(date, java.time.LocalTime.of(hour, minute)).atZone(shanghai).toInstant().toEpochMilli()

    private fun sampleCourses(): List<Course> = listOf(
        Course(id = "c_mon", name = "高等数学", room = "C101", teacher = "张老师", day = 1, start = 1, end = 2, weeks = listOf(11), source = Course.SOURCE_JW),
        Course(id = "c_tue", name = "大学英语", room = "B203", teacher = "李老师", day = 2, start = 3, end = 4, weeks = listOf(11), source = Course.SOURCE_JW),
        Course(id = "c_manual", name = "自学复盘", room = "图书馆", teacher = "自己", day = 1, start = 5, end = 6, weeks = listOf(11), source = Course.SOURCE_MANUAL),
    )

    // ---------- 1. 调休放假日历 ----------

    @Test
    fun holidayNormalizeAndEffectiveDay() {
        val norm = HolidayAdjust.normalizeRules(mapOf("2026-10-10" to 1, "2026-10-01" to 0, "非法日期" to 2, "2026-10-12" to 99))
        assertEquals(mapOf("2026-10-10" to 1, "2026-10-01" to 0), norm)
        val sat = LocalDate.of(2026, 10, 10) // 周六
        assertEquals(1, HolidayAdjust.effectiveDayOfWeek(sat, mapOf("2026-10-10" to 1)))
        assertEquals(0, HolidayAdjust.effectiveDayOfWeek(LocalDate.of(2026, 10, 1), mapOf("2026-10-01" to 0)))
        assertEquals(6, HolidayAdjust.effectiveDayOfWeek(sat, emptyMap()))
    }

    @Test
    fun holidayOfficialSchoolBreakSkip() {
        val vacation = HolidayAdjust.vacationRanges()
        assertTrue(vacation.isNotEmpty())
        val (s, _) = vacation.first()
        assertTrue(HolidayAdjust.isOfficialSchoolBreak(s))
        assertEquals(HolidayAdjust.OFF, HolidayAdjust.effectiveDayOfWeek(s, emptyMap(), skipOfficialBreaks = true))
        assertEquals(s.dayOfWeek.value, HolidayAdjust.effectiveDayOfWeek(s, emptyMap(), skipOfficialBreaks = false))
        // 显式规则优先于官方寒暑假推断
        assertEquals(3, HolidayAdjust.effectiveDayOfWeek(s, mapOf(s.toString() to 3), skipOfficialBreaks = true))
    }

    @Test
    fun holidayCoursesOnWeekOverrideAndManualExclusionInAlarms() {
        val settings = AppSettings(semesterStartDate = "2026-08-31")
        val sat = LocalDate.of(2026, 10, 10) // 第 6 周周六，补第 11 周周一的课
        val rules = mapOf(sat.toString() to 1)
        val weeks = mapOf(sat.toString() to 11)
        val on = HolidayAdjust.coursesOn(sat, sampleCourses(), settings, fallbackWeek = 6, rules = rules, weekOverrides = weeks)
        assertEquals(listOf("高等数学", "自学复盘"), on.map { it.name })

        val nowMs = ms(LocalDate.of(2026, 10, 9), 20, 0)
        val plans = ClassAlarmPlanner.plan(
            settings, sampleCourses(), nowMs, horizonDays = 2, leadMinutesOverride = 15,
            holidayRules = rules, weekOverrides = weeks,
        ).filter { it.dateText == "10-10" }
        // 课前闹钟覆盖教务课与手动添加的课程，且自动按调休目标日（周一）匹配课程
        assertEquals(2, plans.size)
        assertTrue(plans.any { it.courseName == "高等数学" && it.room == "C101" })
        assertTrue(plans.none { it.dateText == "10-10" && it.courseName == "大学英语" })
        assertEquals(15, plans.first { it.courseName == "高等数学" }.leadMinutes)
        assertTrue(plans.first { it.courseName == "高等数学" }.dayLabel.contains("调休"))
    }

    @Test
    fun holidayAlarmSkipsOffDay() {
        val settings = AppSettings(semesterStartDate = "2026-08-31")
        val mon = LocalDate.of(2026, 11, 16)
        val nowMs = ms(LocalDate.of(2026, 11, 15), 12, 0)
        val baseline = ClassAlarmPlanner.plan(
            settings, sampleCourses(), nowMs, horizonDays = 2, leadMinutesOverride = 10,
            holidayRules = emptyMap(), weekOverrides = mapOf(mon.toString() to 11),
        )
        assertTrue(baseline.any { it.dateText == "11-16" })
        val plans = ClassAlarmPlanner.plan(
            settings, sampleCourses(), nowMs, horizonDays = 2, leadMinutesOverride = 10,
            holidayRules = mapOf(mon.toString() to 0), weekOverrides = mapOf(mon.toString() to 11),
        )
        assertTrue(plans.none { it.dateText == "11-16" })
    }

    @Test
    fun holidayBulkInputAndStorePersistence() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = HolidayAdjustStore(ctx)
        store.clearAll()
        assertTrue(store.rules().isEmpty())

        val parsed = HolidayAdjust.parseBulkInput(
            """
            # 注释行忽略
            2026-10-01 放假
            2026/10/10 补周一
            2026年10月11日 星期3
            2026-10-12 0
            2026-99-99 放假
            """.trimIndent(),
            defaultYear = 2026,
        ).toMap()
        assertEquals(
            mapOf("2026-10-01" to 0, "2026-10-10" to 1, "2026-10-11" to 3, "2026-10-12" to 0),
            parsed,
        )

        store.putRule("2026-10-10", 1, weekOverride = 6)
        store.putRule("2026-10-01", 0)
        assertEquals(1, store.rules()["2026-10-10"])
        assertEquals(0, store.rules()["2026-10-01"])
        assertEquals(6, store.weekOverrides()["2026-10-10"])
        assertNull(store.weekOverrides()["2026-10-01"])
        val dOff = LocalDate.of(2026, 10, 1)
        assertTrue(HolidayAdjust.describeRule(dOff, 0, null, AppSettings(semesterStartDate = "2026-08-31"), 6).contains("放假"))
        store.removeRule("2026-10-10")
        assertNull(store.rules()["2026-10-10"])
        store.clearAll()
        assertTrue(store.rules().isEmpty())
    }

    // ---------- 2. 当前上课与课间空教室引擎 ----------

    @Test
    fun currentClassEngineInClassBreakAndHolidayRest() {
        val settings = AppSettings(semesterStartDate = "2026-08-31")
        val s1 = DateUtils.parseMinutes(settings.periodTimes[0].start)!!
        val s3 = DateUtils.parseMinutes(settings.periodTimes[2].start)!!
        val e2 = DateUtils.parseMinutes(settings.periodTimes[1].end)!!
        val date = LocalDate.of(2026, 11, 16) // 周一
        val weeks = mapOf(date.toString() to 11)

        val inClass = CurrentClassEngine.compute(settings, sampleCourses(), ms(date, s1 / 60, s1 % 60 + 5), weekOverrides = weeks)
        assertEquals(CurrentClassEngine.Kind.IN_CLASS, inClass.kind)
        assertEquals(1, inClass.periodNumber)
        assertEquals("高等数学", inClass.currentCourses.first().name)
        assertEquals(3, inClass.targetStartPeriod)
        assertNotNull(inClass.minutesLeftInClass)

        val breakTime = ms(date, e2 / 60, e2 % 60 + 5)
        assertTrue(e2 + 5 < s3)
        val brk = CurrentClassEngine.compute(settings, sampleCourses(), breakTime, weekOverrides = weeks)
        assertEquals(CurrentClassEngine.Kind.BREAK, brk.kind)
        assertTrue(brk.hasUpcomingPeriod)
        assertEquals(3, brk.targetStartPeriod)

        val roomSlots = mapOf(
            "C101" to listOf(ClassroomSlot(1, 1, 2, setOf(11))), // 1-2 占用，3-4 空
            "B201" to listOf(ClassroomSlot(1, 3, 4, setOf(11))), // 3-4 占用
            "C202" to listOf(ClassroomSlot(1, 3, 6, setOf(10))), // 第10周才占，第11周空
        )
        val free = CurrentClassEngine.nextFreeRooms(brk, roomSlots, emptyList(), limit = 10)
        assertTrue("C101" in free)
        assertTrue("C202" in free)
        assertFalse("B201" in free)

        val rest = CurrentClassEngine.compute(settings, sampleCourses(), breakTime, holidayRules = mapOf(date.toString() to 0), weekOverrides = weeks)
        assertTrue(rest.isRestDay)
        assertFalse(rest.hasUpcomingPeriod)
        val body = CurrentClassEngine.summaryBody(rest, free, roomDataReady = true)
        assertTrue(body.isNotBlank())
    }

    @Test
    fun currentClassTickAlignmentAndStore() {
        val settings = AppSettings(semesterStartDate = "2026-08-31")
        val nowMs = ms(LocalDate.of(2026, 11, 16), 9, 12)
        val next = CurrentClassEngine.nextTickAtMs(settings, nowMs)
        assertTrue(next > nowMs)
        val nextDt = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(next), shanghai)
        // 应落在整节课开始或结束的分钟整点上（秒=0）
        assertEquals(0, nextDt.second)
        val boundary = settings.periodTimes.flatMap { listOf(it.start, it.end) }.mapNotNull { DateUtils.parseMinutes(it) }.toSet()
        assertTrue((nextDt.hour * 60 + nextDt.minute) in boundary)

        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = NowPlayingStore(ctx)
        store.enabled = false
        assertFalse(NowPlayingStore(ctx).enabled)
        store.enabled = true
        assertTrue(NowPlayingStore(ctx).enabled)
        store.enabled = false

        val cacheSnap = ClassroomCacheStore.Snapshot(12345L, "2026-2027-1", listOf("一教"), mapOf("C101" to listOf(ClassroomSlot(1, 1, 2, setOf(11)))))
        val restored = ClassroomCacheStore.Snapshot.fromJsonString(cacheSnap.toJsonString())
        assertNotNull(restored)
        assertEquals(12345L, restored!!.fetchedAt)
        assertEquals(setOf(11), restored.roomSlots["C101"]!!.first().weeks)
    }

    // ---------- 3. 图书借阅到期与座位计时 ----------

    @Test
    fun libraryBorrowParserExtractsDueDateAndTitle() {
        val today = LocalDate.of(2026, 12, 28)
        val text = """
            序号 题名 借阅日期 应还日期
            1 《高等数学（第七版）》 2026-12-01 2026-12-30
            2	线性代数	2026-11-20	2027-01-05	20123456
            3. 大学物理 借阅日期:2026-12-10 应还日期:2027-01-08
            还剩最后一本 到期 还有3天
            """.trimIndent()
        val parsed = LibraryBorrowParser.parse(text, today)
        val titles = parsed.map { it.title }
        assertTrue(parsed.size >= 3)
        assertTrue(titles.any { it.contains("高等数学") })
        assertTrue(parsed.any { it.title == "线性代数" && it.dueDate == "2027-01-05" })
        assertTrue(parsed.any { it.dueDate == "2026-12-31" }) // today + 3 天

        val rec = LibraryBorrowRecord(id = "x", title = "测试书", dueDate = "2026-12-25")
        assertEquals(-3L, rec.daysLeft(today))
        assertTrue(rec.isOverdue(today))
        assertEquals("已逾期 3 天", rec.urgencyLabel(today))
        assertFalse(rec.copy(returned = true).isOverdue(today))
    }

    @Test
    fun libraryBorrowStoreDueAlertsAndPersistence() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = LibraryBorrowStore(ctx)
        store.all().forEach { store.delete(it.id) }
        val today = LocalDate.of(2026, 12, 28)
        store.upsert(LibraryBorrowRecord(id = "b1", title = "逾期书", dueDate = "2026-12-26"))
        store.upsert(LibraryBorrowRecord(id = "b2", title = "明天到期", dueDate = "2026-12-29"))
        store.upsert(LibraryBorrowRecord(id = "b3", title = "远期书", dueDate = "2027-02-01"))
        store.remindDaysBefore = 3

        val alerts = store.dueAlerts(today)
        assertEquals(2, alerts.size)
        assertTrue(alerts.all { it.kind == "library" && it.route == "library?tab=borrow" })
        assertTrue(alerts.any { it.body.contains("逾期书") })

        store.markReturned("b1", true)
        assertEquals(1, store.dueAlerts(today).size)
        assertEquals(3, LibraryBorrowStore(ctx).all().size)
        assertTrue(LibraryBorrowStore(ctx).all().first { it.id == "b1" }.returned)

        val beforeCount = store.all().size
        val (added, _) = store.importParsed(LibraryBorrowParser.parse("1 《C程序设计》 2026-12-10 2026-12-30", today))
        assertEquals(1, added)
        assertEquals(beforeCount + 1, store.all().size)
        // 不合法记录忽略
        store.upsert(LibraryBorrowRecord(id = "bad", title = "", dueDate = "无效"))
        assertTrue(store.all().none { it.id == "bad" })

        store.all().forEach { store.delete(it.id) }

        val seatBefore = System.currentTimeMillis()
        val due = LibrarySeatTimer.setTimer(ctx, 30)
        assertTrue(due - seatBefore in (30 * 60_000L - 5000)..(30 * 60_000L + 5000))
        assertEquals(due, LibrarySeatTimer.dueMs(ctx))
        LibrarySeatTimer.cancel(ctx)
        assertEquals(0L, LibrarySeatTimer.dueMs(ctx))
    }

    // ---------- 4. 毕业学分审计 ----------

    @Test
    fun creditAuditDedupesRetakeAndCategorizes() {
        val buckets = listOf(
            CreditBucket("math", "数学类", 6.0, listOf("数学", "代数"), listOf("数学基础")),
            CreditBucket("eng", "英语类", 4.0, listOf("英语"), listOf("公共英语")),
            CreditBucket("second", "第二课堂", 2.0, emptyList(), listOf("第二课堂")),
        )
        val grades = listOf(
            GradeRecord(courseName = "高等数学", scoreText = "45", credits = 4.0, category = "数学基础", semester = "2025-2026-1"),
            GradeRecord(courseName = "高等数学", scoreText = "82", credits = 4.0, category = "数学基础", semester = "2026-2027-1"),
            GradeRecord(courseName = "大学英语Ⅰ", scoreText = "88", credits = 2.0, category = "公共英语", semester = "2025-2026-1"),
            GradeRecord(courseName = "体育概论", scoreText = "30", credits = 1.0, category = "体育", semester = "2025-2026-1"),
        )
        val courses = listOf(
            Course(name = "线性代数", day = 2, start = 1, end = 2, credits = 3.0),
            Course(name = "概率论", day = 3, start = 1, end = 2, credits = null),
            Course(name = "大学英语Ⅱ", day = 4, start = 1, end = 2, credits = 2.0),
        )
        val res = CreditAuditEngine.audit(grades, courses, buckets, manualSecondCredits = 1.5)
        // 高等数学两次记录只算一次 4 学分（高分），线性代数 3 学分计入在修
        assertEquals(4.0, res.buckets.first { it.bucket.key == "math" }.earned, 0.001)
        assertEquals(3.0, res.buckets.first { it.bucket.key == "math" }.inProgress, 0.001)
        assertEquals(2.0, res.buckets.first { it.bucket.key == "eng" }.earned, 0.001)
        assertEquals(2.0, res.buckets.first { it.bucket.key == "eng" }.inProgress, 0.001)
        assertEquals(1.5, res.buckets.first { it.bucket.key == "second" }.earned, 0.001)
        assertEquals(1, res.failedOnly.size)
        assertEquals("体育概论", res.failedOnly.first().courseName)
        assertEquals(1, res.unestimatedInProgress.size)
        assertEquals("概率论", res.unestimatedInProgress.first().name)
        assertTrue(res.overallGap > 0.0)

        val tpl = CreditAuditEngine.templates()
        assertTrue(tpl.size >= 3)
        assertTrue(tpl.all { it.buckets.isNotEmpty() })

        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = CreditAuditStore(ctx)
        store.selectedTemplateKey = tpl.first().key
        store.resetCurrentTemplate()
        val orig = store.buckets()
        assertTrue(orig.isNotEmpty())
        val b0 = orig.first()
        store.saveBuckets(orig.mapIndexed { i, b -> if (i == 0) b.copy(target = b.target + 1.0) else b })
        assertEquals(b0.target + 1.0, store.buckets().first().target, 0.001)
        store.resetCurrentTemplate()
        assertEquals(b0.target, store.buckets().first().target, 0.001)
        store.manualSecondCredits = 3.5
        assertEquals(3.5, CreditAuditStore(ctx).manualSecondCredits, 0.001)
    }

    // ---------- 5. 体育部与体测通知 ----------

    @Test
    fun sportsNoticeParserMatchesLiveHtmlShape() {
        val html = """
            <html><body>
            <ul class="news-list">
              <li id="line_u10_0"><span>2023/05/09</span><a href="../info/1441/4759.htm">体质测试免测申请表</a></li>
              <li id="line_u10_1"><span>2026-12-20</span><a href="info/1441/5001.htm" title="2026年秋季学期学生体质健康测试补测通知">2026年秋季学期学生体质健康测试补测通知</a></li>
              <li id="line_u10_2"><span>2026-12-21</span><a href="#">无效链接</a></li>
              <li><span>2026-12-21</span><a href="../info/1441/9999.htm">没有 line id 的不匹配</a></li>
            </ul>
            </body></html>
        """.trimIndent()
        val list = SportsNoticeParser.parseList(html, "体测通知与政策", "tc", "https://junti.jxau.edu.cn/tcgz/tcgz1.htm")
        assertEquals(2, list.size)
        assertEquals("sport_5001", list[0].id)
        assertEquals("2026-12-20", list[0].publishedAt)
        assertEquals("sport_4759", list[1].id)
        assertEquals("2023-05-09", list[1].publishedAt)
        assertEquals("https://junti.jxau.edu.cn/info/1441/4759.htm", list[1].url)
        assertEquals("", SportsNoticeParser.normalizeDate("2026", "13", "1"))
    }

    @Test
    fun sportsSubscriptionBaselineAndKeywordFilter() {
        val n1 = JwcNotice(id = "sport_1", title = "关于做好2026年体质测试的通知", category = "体测通知", categorySlug = "tc", url = "https://junti.jxau.edu.cn/info/1441/1.htm", publishedAt = "2026-12-20")
        val n2 = JwcNotice(id = "sport_2", title = "关于图书馆闭馆的通知", category = "综合通知", categorySlug = "zh", url = "https://junti.jxau.edu.cn/info/1441/2.htm", publishedAt = "2026-12-21")
        val kw = listOf("体测", "体质")

        val first = SportsSubscriptionEngine.decide(listOf(n1, n2), emptySet(), initialized = false, keywords = kw)
        assertTrue(first.toNotify.isEmpty())
        assertTrue(first.initialized)

        val second = SportsSubscriptionEngine.decide(listOf(n1, n2), setOf("sport_0"), initialized = true, keywords = kw)
        assertEquals(1, second.toNotify.size)
        assertEquals("sport_1", second.toNotify.first().id)

        val notifyAll = SportsSubscriptionEngine.decide(listOf(n1, n2), setOf("sport_0"), initialized = true, keywords = kw, notifyAll = true)
        assertEquals(2, notifyAll.toNotify.size)

        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = SportsNoticeStore(ctx)
        store.markAllRead()
        assertTrue(SportsNoticeParser.parseList("<ul></ul>", "a", "b", "https://junti.jxau.edu.cn/").isEmpty())
        assertTrue(SportsNoticeStore(ctx).cached().all { it.read })
    }

    // ---------- 6. 全局搜索新指令与设置迁移 ----------

    @Test
    fun globalSearchUnderstandsRoomBorrowAndHolidayCommands() {
        val settings = AppSettings(semesterStartDate = "2026-08-31")
        val state = PersistedState(settings = settings, courses = sampleCourses())
        val rules = mapOf(LocalDate.now().plusDays(1).toString() to 1)

        val roomHits = GlobalSearch.search("明天 C 栋空教室", state, holidayRules = rules)
        val roomHit = roomHits.firstOrNull { it.id == "cmd:empty_room" }
        assertNotNull(roomHit)
        assertTrue(roomHit!!.route.startsWith("route:classroom?"))
        assertTrue(roomHit.route.contains("auto=1"))
        assertTrue(roomHit.route.contains("start=1") || roomHit.route.contains("start="))

        val borrowHits = GlobalSearch.search("图书到期", state)
        assertTrue(borrowHits.any { it.route == "route:library_borrow" })

        val adjustHits = GlobalSearch.search("调休", state)
        assertTrue(adjustHits.any { it.route == "route:holiday_adjust" })

        val navHits = GlobalSearch.search("学分审计", state)
        assertTrue(navHits.any { it.route == "route:credit_audit" })
    }

    @Test
    fun alertKindsV220MigrationAddsOnceAndRespectsUserChoice() {
        val legacy = org.json.JSONObject()
            .put("alertKinds", org.json.JSONArray(listOf("todo", "class")))
        val s = AppSettings.fromJson(legacy)
        assertTrue("period" in s.alertKinds)
        assertTrue("library" in s.alertKinds)
        assertTrue("sport" in s.alertKinds)
        assertTrue(s.alertKindsV220Migrated)
        assertTrue("jwc" in s.alertKinds)
        assertTrue("schedule" in s.alertKinds)

        val off = AppSettings.fromJson(AppSettings(alertKinds = emptyList(), alertKindsV220Migrated = true).toJson())
        assertFalse("period" in off.alertKinds)
        assertFalse("sport" in off.alertKinds)
        assertTrue(DEFAULT_ALERT_KINDS.contains("library"))
    }
}
