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

/** v2.19.0 新增能力的纯 JVM 契约回归：校历倒计时、教务通知解析与订阅、课表变更 diff、精确课前闹钟、体测评分、全局搜索。 */
class ReleaseV219Test {

    private fun jwCourse(
        id: String,
        name: String,
        day: Int = 1,
        start: Int = 1,
        end: Int = 2,
        room: String = "惟义楼101",
        teacher: String = "张老师",
        weeks: List<Int> = (1..16).toList(),
        source: String = Course.SOURCE_JW,
    ) = Course(id = id, name = name, room = room, teacher = teacher, day = day, start = start, end = end, weeks = weeks, source = source)

    // ---------------- ① 2026-2027 官方校历与倒计时 ----------------

    @Test
    fun schoolCalendarWeekBoundariesAndTerms() {
        assertEquals("2026-08-31", SchoolCalendar.TERM1_START_MONDAY)
        assertEquals("2027-02-22", SchoolCalendar.TERM2_START_MONDAY)
        assertEquals("2026-2027-1" to 1, SchoolCalendar.todayWeekInfo(LocalDate.parse("2026-08-31")))
        assertEquals("2026-2027-1" to 2, SchoolCalendar.todayWeekInfo(LocalDate.parse("2026-09-07")))
        assertEquals("2026-2027-1" to 20, SchoolCalendar.todayWeekInfo(LocalDate.parse("2027-01-17")))
        assertNull(SchoolCalendar.todayWeekInfo(LocalDate.parse("2027-01-18")))
        assertNull(SchoolCalendar.todayWeekInfo(LocalDate.parse("2027-02-21")))
        assertEquals("2026-2027-2" to 1, SchoolCalendar.todayWeekInfo(LocalDate.parse("2027-02-22")))
        assertNull(SchoolCalendar.todayWeekInfo(LocalDate.parse("2027-07-12")))
        assertNull(SchoolCalendar.todayWeekInfo(LocalDate.parse("2026-08-30")))

        assertEquals(SchoolCalendar.TERM1_START_MONDAY, SchoolCalendar.suggestedSemesterStart(LocalDate.parse("2027-01-31")))
        assertEquals(SchoolCalendar.TERM2_START_MONDAY, SchoolCalendar.suggestedSemesterStart(LocalDate.parse("2027-02-01")))

        for (e in SchoolCalendar.EVENTS) {
            val s = DateUtils.parseDate(e.startDate)
            assertNotNull("事件 ${e.id} 起始日期非法", s)
            if (e.endDate.isNotBlank()) {
                val end = DateUtils.parseDate(e.endDate)
                assertNotNull("事件 ${e.id} 结束日期非法", end)
                assertFalse("事件 ${e.id} 起止颠倒", s!!.isAfter(end))
            }
        }
        assertTrue(SchoolCalendar.EVENTS.any { it.id == "winter_vac" && it.startDate == "2027-01-18" })
        assertTrue(SchoolCalendar.EVENTS.any { it.id == "spring_fest" && it.startDate == "2027-02-06" })
        assertTrue(SchoolCalendar.EVENTS.any { it.id == "summer_vac" && it.startDate == "2027-07-12" })
    }

    @Test
    fun schoolCalendarCountdownStatusesAndHeadlines() {
        val before = SchoolCalendar.countdowns(LocalDate.parse("2026-09-30"))
        val national = before.first { it.event.id == "national_day" }
        assertEquals("upcoming", national.status)
        assertEquals(1L, national.daysUntil)
        assertEquals("还有 1 天", national.headline)

        val sameDay = SchoolCalendar.countdowns(LocalDate.parse("2026-10-01")).first { it.event.id == "national_day" }
        assertEquals("ongoing", sameDay.status)
        assertEquals("就是今天", sameDay.headline)

        val winterStart = SchoolCalendar.countdowns(LocalDate.parse("2027-01-18")).first { it.event.id == "winter_vac" }
        assertEquals("ongoing", winterStart.status)
        assertEquals("进行中 · 剩 31 天", winterStart.headline)

        val winterLast = SchoolCalendar.countdowns(LocalDate.parse("2027-02-18")).first { it.event.id == "winter_vac" }
        assertEquals("最后一天", winterLast.headline)

        val passedOnly = SchoolCalendar.countdowns(LocalDate.parse("2026-10-09"), includePassed = true)
        val passedNd = passedOnly.first { it.event.id == "national_day" }
        assertEquals("passed", passedNd.status)
        assertEquals(0L, passedNd.daysRemaining)
        assertTrue(passedOnly.none { it.event.id == "winter_vac" && it.status == "passed" })
        assertTrue(passedOnly.indexOfFirst { it.status != "passed" } >= 0)
        assertTrue(passedOnly.filter { it.status != "passed" }.lastIndex < passedOnly.indexOfFirst { it.status == "passed" })
    }

    // ---------------- ② 教务处通知列表/正文/附件解析与订阅去重 ----------------

    @Test
    fun jwcColumnsAndNoticeJsonRoundTrip() {
        val cols = JwcColumn.DEFAULT_COLUMNS
        assertEquals(10, cols.size)
        assertEquals(10, cols.map { it.slug }.distinct().size)
        assertEquals(10, cols.mapNotNull { it.page2Path }.distinct().size)
        assertTrue(cols.all { it.path.contains("wbtreeid=") || it.path.endsWith(".htm") })
        assertEquals("教学运行", JwcColumn.WBTREE_LABELS["1121"])

        val n = JwcNotice("14561", "关于期末考试安排的通知", "通知公告", "tzgg", "https://jwc.jxau.edu.cn/info/1471/14561.htm", "2026-12-05", true)
        assertEquals(n, JwcNotice.fromJson(n.toJson()))
        assertEquals(n.copy(read = false), JwcNotice.fromJson(n.copy(read = false).toJson()))
    }

    @Test
    fun jwcParseListHandlesDatesTreeIdsAndDedupe() {
        val html = """
            <html><body>
            <ul>
              <li class="news">
                <span class="day">05</span><span class="year">2026.12</span>
                <div class="news_title"><a href="info/1471/14561.htm" title="关于2027年元旦放假安排的通知">关于2027年元旦放假安排的通知</a></div>
              </li>
              <li class="news">
                <span class="day">3</span><span class="year">2026.12</span>
                <div class="news_title"><a href="list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1121&wbnewsid=991" title="教学运行周次调整说明">教学运行周次调整说明</a></div>
              </li>
              <li class="news">
                <a href="info/1471/14561.htm" title="重复条目应去重">重复条目</a><span>2026-12-05</span>
              </li>
              <li class="news"><a href="javascript:void(0)" title="无效链接">无效链接</a></li>
            </ul>
            </body></html>
        """.trimIndent()
        val list = JwcNoticeParser.parseList(html, "通知公告", "https://jwc.jxau.edu.cn/tzgg.htm")
        // 两个 URL 不同（info/1471/14561.htm 与 javascript 过滤）+ 重复 href 去重：
        // 第 1 条与第 3 条 href 都是 info/1471/14561.htm，id 都是 14561，因此合并为 2 条。
        assertEquals(2, list.size)
        val top = list.first { it.id == "14561" }
        assertEquals("https://jwc.jxau.edu.cn/info/1471/14561.htm", top.url)
        assertTrue(top.publishedAt == "2026-12-05")
        val run = list.first { it.id == "991" }
        assertEquals("教学运行", run.category)
        assertEquals("1121", run.categorySlug)
        assertEquals("2026-12-03", run.publishedAt)
        assertEquals("https://jwc.jxau.edu.cn/list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1121&wbnewsid=991", run.url)
        assertTrue(list.first().publishedAt >= list.last().publishedAt)
    }

    @Test
    fun jwcParseDetailExtractsBodyAttachmentsAndStripsScripts() {
        val html = """
            <html><head><style>.x{color:red}</style><script>var token = "secret_cookie";</script></head>
            <body>
              <div class="header">页眉导航</div>
              <div id="vsb_content" class="v_news_content">
                <p>各位同学：</p>
                <p>2027年1月4日起举行期末考试&nbsp;请提前查看考场。</p>
                <p><a href="/__local/9/C5/AB123.pdf">附件1：期末考试安排表.pdf</a></p>
              </div>
              <script>_showDynClicks("wbnews", 123)</script>
            </body></html>
        """.trimIndent()
        val detail = JwcNoticeParser.parseDetail(html, "https://jwc.jxau.edu.cn")
        assertTrue(detail.content.contains("各位同学"))
        assertTrue(detail.content.contains("请提前查看考场"))
        assertFalse(detail.content.contains("secret_cookie"))
        assertFalse(detail.content.contains("_showDynClicks"))
        assertFalse(detail.content.contains("页眉导航"))
        assertEquals(1, detail.attachments.size)
        assertEquals("https://jwc.jxau.edu.cn/__local/9/C5/AB123.pdf", detail.attachments[0].url)
        assertTrue(detail.attachments[0].name.contains("考试安排表"))
    }

    @Test
    fun jwcSubscriptionBaselineKeywordAndNotifyAllRules() {
        val a = JwcNotice("1", "关于2027年春季学期选课的通知", "通知公告", "tzgg", "https://jwc.jxau.edu.cn/info/1471/1.htm", "2026-12-20")
        val b = JwcNotice("2", "校园摄影大赛征稿启事", "通知公告", "tzgg", "https://jwc.jxau.edu.cn/info/1471/2.htm", "2026-12-21")
        val c = JwcNotice("3", "全国大学英语四六级考试报名通知", "通知公告", "tzgg", "https://jwc.jxau.edu.cn/info/1471/3.htm", "2026-12-22")

        // 首次运行只建基线，不推送存量消息
        val baseline = JwcSubscriptionEngine.decide(listOf(b, a), emptySet(), initialized = false, keywords = JwcSubscriptionEngine.DEFAULT_KEYWORDS)
        assertTrue(baseline.initialized)
        assertTrue(baseline.toNotify.isEmpty())
        assertEquals(setOf("1", "2"), baseline.knownIds.toSet())

        // 第二次轮询：只推关键词命中的增量
        val second = JwcSubscriptionEngine.decide(listOf(c, b, a), baseline.knownIds, baseline.initialized, JwcSubscriptionEngine.DEFAULT_KEYWORDS)
        assertEquals(listOf("3"), second.toNotify.map { it.id })

        // 重复轮询不重复推送
        val third = JwcSubscriptionEngine.decide(listOf(c, b, a), second.knownIds, true, JwcSubscriptionEngine.DEFAULT_KEYWORDS)
        assertTrue(third.toNotify.isEmpty())

        // notifyAll 打开时未命中关键词的新通知也推送
        val allMode = JwcSubscriptionEngine.decide(listOf(b, c), setOf("3"), true, JwcSubscriptionEngine.DEFAULT_KEYWORDS, notifyAll = true)
        assertEquals(listOf("2"), allMode.toNotify.map { it.id })

        // 自定义关键词为空时视为全部订阅
        val emptyKw = JwcSubscriptionEngine.decide(listOf(b), emptySet(), true, emptyList())
        assertEquals(listOf("2"), emptyKw.toNotify.map { it.id })
    }

    // ---------------- ③ 课表变更 Diff（仅教务来源，不误报手动课） ----------------

    @Test
    fun scheduleDiffDetectsRoomTimeTeacherWeeksRemovedAdded() {
        val before = listOf(
            jwCourse("1", "高等数学", day = 1, start = 1, end = 2, room = "A101"),
            jwCourse("2", "大学英语", day = 2, start = 3, end = 4, room = "B202"),
            jwCourse("3", "数据结构", day = 3, start = 5, end = 6, teacher = "王老师"),
            jwCourse("4", "体育", day = 4, start = 7, end = 8, weeks = (1..8).toList()),
            jwCourse("5", "线性代数", day = 5, start = 1, end = 2, room = "C303"),
            jwCourse("m1", "我的自学课", day = 1, start = 9, end = 10, source = Course.SOURCE_MANUAL),
        )
        val after = listOf(
            jwCourse("1", "高等数学", day = 1, start = 1, end = 2, room = "A105"), // 换教室
            jwCourse("2", "大学英语", day = 2, start = 5, end = 6, room = "B202"), // 调时间（同 name+day）
            jwCourse("3", "数据结构", day = 3, start = 5, end = 6, teacher = "赵老师"), // 换老师
            jwCourse("4", "体育", day = 4, start = 7, end = 8, weeks = (3..10).toList()), // 调周次
            // 线性代数停课
            jwCourse("6", "概率论", day = 6, start = 3, end = 4, room = "D101"), // 新增
            jwCourse("m1", "我的自学课改标题", day = 2, start = 7, end = 8, source = Course.SOURCE_MANUAL), // 手动课变动忽略
        )
        val changes = ScheduleDiff.diff(before, after)
        val types = changes.groupBy { it.type }.mapValues { it.value.size }
        assertEquals(mapOf("room" to 1, "time" to 1, "teacher" to 1, "weeks" to 1, "removed" to 1, "added" to 1), types)
        assertTrue(changes.none { it.courseName.contains("自学") })
        assertTrue(changes.none { it.courseName == "线性代数改标题" })
        val roomChange = changes.first { it.type == "room" }
        assertEquals("A101", roomChange.oldText)
        assertEquals("A105", roomChange.newText)
        assertTrue(roomChange.summary().contains("换教室"))
        assertTrue(roomChange.summary().contains("周一"))
        assertEquals(changes.size, changes.distinctBy { "${it.type}|${it.courseName}|${it.day}|${it.start}" }.size)

        // 排序：room 排在最前，added 排在最后
        assertEquals("room", changes.first().type)
        assertEquals("added", changes.last().type)

        assertTrue(ScheduleDiff.diff(before, before).isEmpty())
        assertTrue(ScheduleDiff.diff(emptyList(), listOf(jwCourse("m", "手动", source = Course.SOURCE_MANUAL))).isEmpty())
    }

    @Test
    fun scheduleChangeAlertAndJsonContracts() {
        assertNull(ScheduleDiff.buildAlert(emptyList(), 1_700_000_000_000L))
        val single = listOf(CourseChange("room", "高等数学", 1, 1, 2, "A101", "A102"))
        val alert = ScheduleDiff.buildAlert(single, 1_700_000_000_123L)
        assertNotNull(alert)
        assertEquals("schedule", alert!!.kind)
        assertEquals("schedule_changes", alert.route)
        assertEquals("课表变动提醒", alert.title)
        assertEquals("schedule_diff:${1_700_000_000_123L / 1800_000L}", alert.id)

        val many = single + listOf(
            CourseChange("removed", "体育", 3, 3, 4, "操场", ""),
            CourseChange("teacher", "英语", 2, 3, 4, "甲", "乙"),
            CourseChange("added", "物理", 5, 5, 6, "", "B201 · 5-6节"),
        )
        assertEquals("课表有 3 处调整", ScheduleDiff.buildAlert(many, 1L)!!.title)

        for (c in many) {
            assertEquals(c, CourseChange.fromJson(c.toJson()))
        }
        val rec = ScheduleChangeStore.Record("sc_1", 1_700_000_000_000L, "手动同步", many)
        assertEquals(rec, ScheduleChangeStore.Record.fromJson(rec.toJson()))
        val emptyRec = ScheduleChangeStore.Record.fromJson(JSONObject("""{"id":"x"}"""))
        assertTrue(emptyRec.changes.isEmpty())
    }

    // ---------------- ④ 精确课前闹钟计划器 ----------------

    @Test
    fun classAlarmPlannerComputesExactTriggerAndRespectsRules() {
        val zone = ZoneId.of("Asia/Shanghai")
        val settings = AppSettings(
            semesterStartDate = "2026-08-31",
            totalWeeks = 20,
            classBeforeMinutes = 10,
            periodTimes = listOf(PeriodTime("08:00", "08:45")) + AppSettings().periodTimes.drop(1),
        )
        val nowMs = LocalDateTime.of(2026, 11, 2, 6, 0).atZone(zone).toInstant().toEpochMilli()
        val c = jwCourse("c1", "离散数学", day = 1, start = 1, end = 2, weeks = listOf(10), room = "E205")
        val plans = ClassAlarmPlanner.plan(settings, listOf(c, c), nowMs, horizonDays = 1)
        assertEquals(1, plans.size)
        val p = plans[0]
        assertEquals("离散数学", p.courseName)
        assertEquals("E205", p.room)
        assertEquals(10, p.leadMinutes)
        assertEquals(1, p.startPeriod)
        assertEquals("08:00", p.startTimeText)
        assertEquals("周一", p.dayLabel)
        assertEquals("11-02", p.dateText)
        val expectedMs = LocalDateTime.of(2026, 11, 2, 7, 50).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedMs, p.triggerAtMs)
        assertEquals("class_alarm:2026-11-02:c1:1", p.key)

        // 已过触发时间 30 秒宽限内的不排
        val lateNow = LocalDateTime.of(2026, 11, 2, 7, 49, 50).atZone(zone).toInstant().toEpochMilli()
        assertTrue(ClassAlarmPlanner.plan(settings, listOf(c), lateNow, horizonDays = 1).isEmpty())

        // 非本周周次不排
        val otherWeek = c.copy(weeks = listOf(11))
        assertTrue(ClassAlarmPlanner.plan(settings, listOf(otherWeek), nowMs, horizonDays = 1).isEmpty())

        // leadMinutesOverride 覆盖默认 10 分钟
        val override = ClassAlarmPlanner.plan(settings, listOf(c), nowMs, horizonDays = 1, leadMinutesOverride = 30)
        assertEquals(30, override.single().leadMinutes)
        assertEquals(LocalDateTime.of(2026, 11, 2, 7, 30).atZone(zone).toInstant().toEpochMilli(), override.single().triggerAtMs)

        // 超出 horizonDays 的不排
        val nextMon = c.copy(id = "c2", day = 1, weeks = listOf(11))
        val oneDayPlans = ClassAlarmPlanner.plan(settings, listOf(nextMon), nowMs, horizonDays = 1)
        assertTrue(oneDayPlans.isEmpty())

        // 学期开始日期为空时不崩溃（currentWeek 回退）
        val noStart = settings.copy(semesterStartDate = "")
        val fallback = ClassAlarmPlanner.plan(noStart, listOf(c.copy(weeks = (1..20).toList())), nowMs, horizonDays = 0)
        assertTrue(fallback.size <= 1)
    }

    // ---------------- ⑤ 体测标准评分、加分与校园跑进度 ----------------

    @Test
    fun fitnessStandardsBmiTablesAndParsing() {
        val maleSpecs = FitnessStandard.items(true)
        val femaleSpecs = FitnessStandard.items(false)
        assertEquals(7, maleSpecs.size)
        assertEquals(1.0, maleSpecs.sumOf { it.weight }, 1e-6)
        assertEquals(1.0, femaleSpecs.sumOf { it.weight }, 1e-6)
        assertEquals("引体向上", maleSpecs.first { it.key == "strength" }.label)
        assertEquals("仰卧起坐", femaleSpecs.first { it.key == "strength" }.label)
        assertEquals("1000 米跑", maleSpecs.first { it.key == "endurance" }.label)
        assertEquals("800 米跑", femaleSpecs.first { it.key == "endurance" }.label)

        assertEquals(100, FitnessStandard.scoreBmi(22.0, true))
        assertEquals(80, FitnessStandard.scoreBmi(25.0, true))
        assertEquals(100, FitnessStandard.scoreBmi(17.5, false))
        assertEquals(80, FitnessStandard.scoreBmi(17.1, false))
        assertEquals(80, FitnessStandard.scoreBmi(17.8, true))
        assertEquals(100, FitnessStandard.scoreBmi(17.9, true))
        assertEquals(60, FitnessStandard.scoreBmi(28.5, false))
        assertNull(FitnessStandard.scoreBmi(5.0, true))
        assertNull(FitnessStandard.scoreBmi(Double.NaN, true))

        assertEquals(100, FitnessStandard.scoreItem("run50", 6.7, true, false))
        assertEquals(90, FitnessStandard.scoreItem("run50", 6.9, true, false))
        assertEquals(60, FitnessStandard.scoreItem("run50", 9.1, true, false))
        assertEquals(0, FitnessStandard.scoreItem("run50", 10.5, true, false))
        assertEquals(100, FitnessStandard.scoreItem("lung", 5040.0, true, false))
        assertEquals(100, FitnessStandard.scoreItem("lung", 3400.0, false, false))
        assertEquals(100, FitnessStandard.scoreItem("endurance", 197.0, true, false))
        assertEquals(100, FitnessStandard.scoreItem("endurance", 196.0, false, true))
        assertNull(FitnessStandard.scoreItem("run50", -1.0, true, false))
        assertEquals(0, FitnessStandard.scoreItem("lung", 0.0, true, false))
    }

    @Test
    fun fitnessParsingBonusEvaluateAndRunProgress() {
        assertEquals(225.0, FitnessStandard.parsePerformance("3:45", true)!!, 1e-6)
        assertEquals(225.0, FitnessStandard.parsePerformance("3：45", true)!!, 1e-6)
        assertEquals(225.0, FitnessStandard.parsePerformance("3分45秒", true)!!, 1e-6)
        assertEquals(225.0, FitnessStandard.parsePerformance("225秒", true)!!, 1e-6)
        assertEquals(225.0, FitnessStandard.parsePerformance("225", true)!!, 1e-6)
        assertEquals(7.5, FitnessStandard.parsePerformance("7.5", false)!!, 1e-6)
        assertNull(FitnessStandard.parsePerformance("", true))
        assertNull(FitnessStandard.parsePerformance("abc", false))

        assertEquals(22.9, FitnessStandard.computeBmi("175", "70")!!, 1e-6)
        assertNull(FitnessStandard.computeBmi("50", "70"))
        assertNull(FitnessStandard.computeBmi("175", "abc"))

        assertEquals(6, FitnessStandard.bonusScore("strength", 25.0, true, false))
        assertEquals(10, FitnessStandard.bonusScore("strength", 30.0, true, false))
        assertEquals(0, FitnessStandard.bonusScore("strength", 18.0, true, false))
        assertEquals(1, FitnessStandard.bonusScore("endurance", 193.0, true, false))
        assertEquals(10, FitnessStandard.bonusScore("endurance", 162.0, true, false))
        assertEquals(0, FitnessStandard.bonusScore("endurance", 210.0, true, false))

        assertEquals("优秀", FitnessStandard.gradeLabel(90.0))
        assertEquals("良好", FitnessStandard.gradeLabel(80.0))
        assertEquals("及格", FitnessStandard.gradeLabel(60.0))
        assertEquals("不及格", FitnessStandard.gradeLabel(59.9))

        val perfectMale = mapOf(
            "lung" to "5100", "run50" to "6.6", "sitReach" to "26.0",
            "jump" to "275", "strength" to "21", "endurance" to "3:12",
        )
        val sum = FitnessStandard.evaluate(perfectMale, male = true, senior = false, heightCm = "175", weightKg = "67.5")
        assertEquals(7, sum.filledCount)
        assertEquals(0, sum.missingCount)
        assertEquals("优秀", sum.grade)
        assertEquals("已完成自测评估", sum.progressLabel)
        assertTrue(sum.estimatedTotal >= 100.0)
        val bmiItem = sum.items.first { it.key == "bmi" }
        assertEquals(100, bmiItem.score)

        val partial = FitnessStandard.evaluate(mapOf("run50" to "8.0"), male = true, senior = false, heightCm = "", weightKg = "")
        assertEquals(1, partial.filledCount)
        assertEquals(6, partial.missingCount)
        assertTrue(partial.progressLabel.contains("非官方体测成绩"))

        var run = RunProgress()
        assertEquals(40.0, run.targetKm, 1e-6)
        assertEquals(run, run.addRecord(0.0))
        assertEquals(run, run.addRecord(-3.0))
        assertEquals(run, run.addRecord(31.0))
        run = run.addRecord(5.0, "2026-12-28").addRecord(1.5, "2026-12-27")
        assertEquals(3.0 + 1.5, run.completedKm, 1e-6) // 单次计入上限 maxKmPerDay=3.0
        assertEquals(2, run.effectiveSessions)
        assertEquals(2, run.notes.size)
        assertEquals(35.5, run.remainingKm, 1e-6)
        assertEquals(run, RunProgress.fromJson(run.toJson()))
        assertEquals(RunProgress(), RunProgress.fromJson(null))
    }

    // ---------------- ⑥ 全局搜索与快捷指令 ----------------

    private fun sampleState() = PersistedState(
        semester = SemesterInfo(currentWeek = 10),
        settings = AppSettings(semesterStartDate = "2026-08-31"),
        courses = listOf(
            jwCourse("1", "高等数学A", day = 1, room = "惟义楼201", teacher = "李老师"),
            jwCourse("2", "数据结构", day = 2, room = "先骕楼305"),
        ),
        grades = listOf(
            GradeRecord(id = "g1", courseName = "高等数学A", scoreText = "90", credits = 4.0),
            GradeRecord(id = "g2", courseName = "大学英语", scoreText = "80", credits = 2.0),
        ),
        todos = listOf(
            TodoItem(id = "t1", title = "学习通第三章测验", done = false, dueDate = "2026-12-30"),
            TodoItem(id = "t2", title = "体测预约", done = false),
            TodoItem(id = "t3", title = "已完成的事", done = true),
        ),
    )

    @Test
    fun globalSearchFindsCoursesServicesAndPinyinInitials() {
        val state = sampleState()
        val byName = GlobalSearch.search("高等数学", state)
        assertTrue(byName.any { it.group == "课程" && it.title.contains("高等数学") })

        val byInitials = GlobalSearch.search("sjjg", state)
        assertTrue(byInitials.any { it.group == "课程" && it.title.contains("数据结构") })

        val byJwc = GlobalSearch.search("jwc", state)
        assertTrue(byJwc.any { it.id == "svc:jwc" && it.route == "route:jwc" })

        val byFitness = GlobalSearch.search("体测", state)
        assertTrue(byFitness.any { it.route == "route:fitness" })

        val byNotice = GlobalSearch.search("奖学金", state, jwcNotices = listOf(
            JwcNotice("9", "关于评定2026年奖学金的通知", "通知公告", "tzgg", "https://jwc.jxau.edu.cn/info/1471/9.htm", "2026-12-10"),
        ))
        assertTrue(byNotice.any { it.title.contains("奖学金") && it.route.contains("jwc") })

        val emptyQuery = GlobalSearch.search("", state)
        assertTrue(emptyQuery.isNotEmpty())
        assertTrue(emptyQuery.size <= 40)
        assertTrue(GlobalSearch.search("的", state, limit = 3).size <= 3)
    }

    @Test
    fun globalSearchCommandAnswersAreGroundedInState() {
        val state = sampleState()
        val todos = GlobalSearch.search("还有多少作业", state)
        assertEquals("快捷指令", todos.first().group)
        assertEquals("还有 2 项待办未完成", todos.first().title)
        assertEquals("route:todos", todos.first().route)

        val gpa = GlobalSearch.search("绩点多少", state)
        assertEquals("快捷指令", gpa.first().group)
        // (90*4 + 80*2) / 6 = 86.666... -> 86.7
        assertEquals("当前加权平均分约 86.7", gpa.first().title)
        assertEquals("route:grades", gpa.first().route)

        val emptyTodos = GlobalSearch.search("还有多少作业", state.copy(todos = state.todos.map { it.copy(done = true) }))
        assertEquals("还有 0 项待办未完成", emptyTodos.first().title)
        assertTrue(emptyTodos.first().subtitle.contains("没有待办"))
    }

    // ---------------- ⑦ 设置迁移一次性补开关且不覆盖用户手动关闭 ----------------

    @Test
    fun jwcRealWorldHtmlContractsFromOfficialSite() {
        // 取自 jwc.jxau.edu.cn 真实模板：content.jsp?urltype=news.NewsContentUrl&wbtreeid=1121&wbnewsid=14911
        val listHtml = """
            <ul>
              <li class="news"><a href="content.jsp?urltype=news.NewsContentUrl&wbtreeid=1121&wbnewsid=14911" target="_blank" title="关于做好2026-2027学年第二学期学生跨校课程选课工作的通知" class="f_between "><div class="news_title text-overflow">关于做好2026-2027学年第二学期学生跨校课程选课工作的通知</div><div class="news_date"><span class="day">17</span><span class="year">2026.12</span></div></a></li>
            </ul>
        """.trimIndent()
        val page1 = JwcNoticeParser.parseList(listHtml, "通知公告", "https://jwc.jxau.edu.cn/tzgg.htm")
        assertEquals(1, page1.size)
        assertEquals("14911", page1[0].id)
        assertEquals("教学运行", page1[0].category)
        assertEquals("2026-12-17", page1[0].publishedAt)
        assertEquals("https://jwc.jxau.edu.cn/content.jsp?urltype=news.NewsContentUrl&wbtreeid=1121&wbnewsid=14911", page1[0].url)

        // 第二页位于 tzgg/26.htm，链接带 ../ 前缀
        val page2Html = listHtml.replace("href=\"content.jsp", "href=\"../content.jsp").replace("wbnewsid=14911", "wbnewsid=14231")
        val page2 = JwcNoticeParser.parseList(page2Html, "通知公告", "https://jwc.jxau.edu.cn/tzgg/26.htm")
        assertEquals(1, page2.size)
        assertEquals("https://jwc.jxau.edu.cn/content.jsp?urltype=news.NewsContentUrl&wbtreeid=1121&wbnewsid=14231", page2[0].url)

        // 详情页真实附件格式 download.jsp?urltype=news.DownloadAttachUrl&owner=...&wbfileid=...，且正文不含附件按钮噪声
        val detailHtml = """
            <html><body>
            <div id='vsb_content' ><div class='v_news_content'>
            <p>各学院：</p><p>请组织学生查看学生选课指导手册（见附件）。</p>
            <p><a href="/system/_content/download.jsp?urltype=news.DownloadAttachUrl&amp;owner=2061071325&amp;wbfileid=E1AC75B77A22D0971A65C354915D60AC">江西省普通高校学分互认管理平台-学生选课指导手册（学生使用）.pdf</a></p>
            </div></div>
            </body></html>
        """.trimIndent()
        val detail = JwcNoticeParser.parseDetail(detailHtml, "https://jwc.jxau.edu.cn/content.jsp?urltype=news.NewsContentUrl&wbtreeid=1121&wbnewsid=14911")
        assertEquals(1, detail.attachments.size)
        assertEquals(
            "https://jwc.jxau.edu.cn/system/_content/download.jsp?urltype=news.DownloadAttachUrl&owner=2061071325&wbfileid=E1AC75B77A22D0971A65C354915D60AC",
            detail.attachments[0].url,
        )
        assertTrue(detail.content.contains("请组织学生查看学生选课指导手册"))
    }

    @Test
    fun alertKindsV219MigrationIsOneShotAndRespectsOptOut() {
        val legacy = JSONObject("""{"alertKinds":["todo","exam","class"]}""")
        val s1 = AppSettings.fromJson(legacy)
        assertTrue("jwc" in s1.alertKinds)
        assertTrue("schedule" in s1.alertKinds)
        assertTrue(s1.alertKindsV219Migrated)
        assertEquals(21, DEFAULT_ALERT_KINDS.size)
        assertTrue(DEFAULT_ALERT_KINDS.contains("jwc") && DEFAULT_ALERT_KINDS.contains("schedule"))
        assertTrue(DEFAULT_ALERT_KINDS.containsAll(listOf("exam_calendar", "campus_notices", "run")))

        // 用户手动关闭 jwc 与 schedule 后保存，再次读取不应补回
        val optedOut = s1.copy(alertKinds = s1.alertKinds - setOf("jwc", "schedule"))
        val s2 = AppSettings.fromJson(JSONObject(optedOut.toJson().toString()))
        assertFalse("jwc" in s2.alertKinds)
        assertFalse("schedule" in s2.alertKinds)
        assertTrue(s2.alertKindsV219Migrated)

        // 全新默认设置包含两个新开关
        assertTrue("jwc" in AppSettings().alertKinds)
        assertTrue("schedule" in AppSettings().alertKinds)
    }
}
