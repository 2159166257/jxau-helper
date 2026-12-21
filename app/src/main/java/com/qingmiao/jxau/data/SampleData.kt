package com.qingmiao.jxau.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * 离线演示数据。所有姓名、成绩、地点均为虚构示例，进入正式教务同步后会被真实数据覆盖。
 */
object SampleData {
    private fun c(
        name: String,
        room: String,
        teacher: String,
        day: Int,
        start: Int,
        end: Int,
        weeks: List<Int>,
        color: Int,
        credits: Double? = null,
        note: String = "",
    ) = Course(
        name = name,
        room = room,
        teacher = teacher,
        day = day,
        start = start,
        end = end,
        weeks = weeks,
        colorIndex = color,
        credits = credits,
        note = note,
        source = Course.SOURCE_MANUAL,
    )

    fun build(): PersistedState {
        val today = LocalDate.now()
        val y = if (today.monthValue >= 8) today.year else today.year - 1
        val all16 = (1..16).toList()
        val courses = listOf(
            c("高等数学B（上）", "教学楼A-201", "陈明远", 1, 1, 2, all16, 0, 5.0, "演示课程 · 理工基础"),
            c("大学英语Ⅲ", "人文楼B-305", "周予安", 1, 3, 4, all16, 1, 2.0, "演示课程 · 大学外语"),
            c("程序设计基础", "信息楼C-402", "刘知行", 1, 5, 6, all16, 2, 4.0, "演示课程 · 专业基础"),
            c("大学生职业生涯规划", "教学楼A-305", "顾南乔", 1, 9, 10, (1..12).toList(), 9, 1.0, "演示课程 · 通识教育"),
            c("普通化学", "理学楼A-108", "林清和", 2, 1, 2, (1..14).toList(), 4, 3.5, "演示课程 · 自然科学"),
            c("中国近现代史纲要", "人文楼B-201", "许文澜", 2, 3, 4, all16, 5, 3.0, "演示课程 · 思想政治"),
            c("大学体育Ⅲ", "北区田径场", "郑向阳", 2, 5, 6, all16, 6, 1.0, "演示课程 · 公共体育"),
            c("线性代数", "理学楼A-203", "何思齐", 3, 1, 2, all16, 7, 3.0, "演示课程 · 理工基础"),
            c("形势与政策", "人文楼B-102", "叶知秋", 3, 3, 4, (8..15).toList(), 8, 0.5, "演示课程 · 思想政治"),
            c("程序设计基础实验", "信息楼C-306", "刘知行", 3, 5, 6, (4..16 step 2).toList(), 2, 1.0, "演示课程 · 实验课（双周）"),
            c("创新创业基础", "创客空间201", "苏禾", 3, 7, 8, (1..8).toList(), 9, 1.0, "演示课程 · 前八周"),
            c("合唱艺术", "艺术楼音乐厅", "江一帆", 3, 9, 10, all16, 3, 1.0, "演示课程 · 校本选修"),
            c("马克思主义基本原理", "人文楼B-205", "秦书远", 4, 1, 2, all16, 0, 3.0, "演示课程 · 思想政治"),
            c("农业资源与环境导论", "农学楼D-201", "宋清川", 4, 3, 4, (1..12).toList(), 1, 2.0, "演示课程 · 江农特色通识"),
            c("普通化学实验", "理学楼B-105", "林清和", 4, 5, 6, (2..14 step 2).toList(), 4, 1.0, "演示课程 · 实验课（双周）"),
            c("人工智能导论", "信息楼C-401", "程一川", 4, 7, 8, all16, 5, 2.0, "演示课程 · 校本选修"),
            c("概率论与数理统计", "理学楼A-205", "沈观澜", 5, 1, 2, all16, 6, 3.0, "演示课程 · 理工基础"),
            c("植物学基础", "农学楼D-103", "温知夏", 5, 3, 4, (1..14).toList(), 7, 2.0, "演示课程 · 自然科学"),
            c("中国茶文化", "人文楼B-303", "白露", 5, 5, 6, (9..16).toList(), 8, 1.0, "演示课程 · 校本选修"),
        )

        val grades = listOf(
            GradeRecord(semester = "${y}1", courseName = "高等数学B（上）", scoreText = "92", usualScore = "94", examScore = "91", credits = 5.0, category = "必修", hours = "80"),
            GradeRecord(semester = "${y}1", courseName = "大学英语Ⅲ", scoreText = "88", usualScore = "90", examScore = "87", credits = 2.0, category = "必修", hours = "32"),
            GradeRecord(semester = "${y}1", courseName = "程序设计基础", scoreText = "94", usualScore = "96", examScore = "93", credits = 4.0, category = "必修", hours = "64"),
            GradeRecord(semester = "${y}1", courseName = "普通化学", scoreText = "85", usualScore = "88", examScore = "83", credits = 3.5, category = "必修", hours = "56"),
            GradeRecord(semester = "${y}1", courseName = "中国近现代史纲要", scoreText = "90", usualScore = "92", examScore = "89", credits = 3.0, category = "必修", hours = "48"),
            GradeRecord(semester = "${y}1", courseName = "大学体育Ⅲ", scoreText = "优秀", usualScore = "优秀", examScore = "优秀", credits = 1.0, category = "必修", hours = "32"),
            GradeRecord(semester = "${y}1", courseName = "线性代数", scoreText = "87", usualScore = "89", examScore = "86", credits = 3.0, category = "必修", hours = "48"),
            GradeRecord(semester = "${y - 1}2", courseName = "思想道德与法治", scoreText = "91", usualScore = "93", examScore = "90", credits = 3.0, category = "必修", hours = "48"),
            GradeRecord(semester = "${y - 1}2", courseName = "大学物理B", scoreText = "83", usualScore = "85", examScore = "82", credits = 4.0, category = "必修", hours = "64"),
            GradeRecord(semester = "${y - 1}2", courseName = "生物统计", scoreText = "86", usualScore = "88", examScore = "85", credits = 2.5, category = "必修", hours = "40"),
            GradeRecord(semester = "${y - 1}2", courseName = "计算机导论", scoreText = "95", usualScore = "96", examScore = "94", credits = 3.0, category = "必修", hours = "48"),
            GradeRecord(semester = "${y - 1}2", courseName = "有机化学", scoreText = "79", usualScore = "84", examScore = "76", credits = 3.5, category = "必修", hours = "56"),
            GradeRecord(semester = "${y - 1}2", courseName = "大学体育Ⅱ", scoreText = "良好", usualScore = "良好", examScore = "良好", credits = 1.0, category = "必修", hours = "32"),
        )

        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        fun examTime(days: Int, hour: Int, minute: Int): String = LocalDateTime.of(today.plusDays(days.toLong()), java.time.LocalTime.of(hour, minute)).format(fmt)
        val exams = listOf(
            ExamRecord(name = "高等数学B（上）", time = examTime(6, 9, 0), room = "教学楼A-201", invigilator = "陈明远、李清", type = "闭卷考试", audience = "软件工程2601班", category = "必修"),
            ExamRecord(name = "大学英语Ⅲ", time = examTime(9, 14, 30), room = "人文楼B-305", invigilator = "周予安", type = "闭卷考试", audience = "2026级本科", category = "必修"),
            ExamRecord(name = "程序设计基础", time = examTime(13, 9, 0), room = "信息楼C-402", invigilator = "刘知行、程一川", type = "上机考试", audience = "软件工程2601班", category = "必修"),
        )

        val now = ZonedDateTime.now()
        fun ts(daysAgo: Int, hour: Int, minute: Int): Long = now.minusDays(daysAgo.toLong())
            .withHour(hour).withMinute(minute).withSecond(0).withNano(0).toInstant().toEpochMilli()
        val ledger = listOf(
            LedgerEntry(type = LedgerType.INCOME, category = "生活费", amount = 1800.0, note = "本月生活费到账", timestamp = now.withDayOfMonth(1).withHour(8).withMinute(30).withSecond(0).withNano(0).toInstant().toEpochMilli()),
            LedgerEntry(type = LedgerType.EXPENSE, category = "餐饮", amount = 15.5, note = "早餐 · 豆浆油条", timestamp = ts(0, 7, 40)),
            LedgerEntry(type = LedgerType.EXPENSE, category = "餐饮", amount = 28.0, note = "午餐 · 食堂自选", timestamp = ts(0, 12, 10)),
            LedgerEntry(type = LedgerType.EXPENSE, category = "交通", amount = 4.0, note = "校园公交", timestamp = ts(1, 18, 20)),
            LedgerEntry(type = LedgerType.EXPENSE, category = "学习", amount = 32.8, note = "笔记本与中性笔", timestamp = ts(2, 15, 30)),
            LedgerEntry(type = LedgerType.EXPENSE, category = "购物", amount = 68.0, note = "宿舍生活用品", timestamp = ts(3, 19, 45)),
            LedgerEntry(type = LedgerType.EXPENSE, category = "娱乐", amount = 25.0, note = "周末电影", timestamp = ts(5, 20, 0)),
        )
        val todos = listOf(
            TodoItem(title = "高数作业：定积分习题", category = "学习", dueDate = today.toString(), done = false, createdAt = ts(1, 20, 0)),
            TodoItem(title = "周末社团招新表", category = "社团", dueDate = today.minusDays(1).toString(), done = false, createdAt = ts(3, 19, 0)),
            TodoItem(title = "归还图书馆借阅的书", category = "学习", dueDate = today.plusDays(1).toString(), done = false, createdAt = ts(2, 12, 0)),
            TodoItem(title = "宿舍大扫除与换床单", category = "生活", dueDate = today.plusDays(3).toString(), done = false, createdAt = ts(1, 9, 0)),
            TodoItem(title = "整理桌面与下周计划", category = "生活", dueDate = "", done = true, createdAt = ts(4, 21, 0)),
        )

        return PersistedState(
            profile = StudentProfile(
                studentId = "20260000",
                name = "小满",
                className = "软件工程2601班（演示）",
                major = "软件工程",
                college = "计算机与信息工程学院",
            ),
            semester = SemesterInfo(
                academicYear = "$y-${y + 1}",
                termName = "$y-${y + 1}学年第一学期",
                currentWeek = 10,
                totalWeeks = 20,
                currentXq = "${y}1",
                planXq = "${y}2",
            ),
            courses = courses,
            grades = grades,
            exams = exams,
            ledgerEntries = ledger,
            todos = todos,
            countdowns = listOf(
                CountdownEvent(title = "大学英语四级（演示目标）", targetDate = java.time.LocalDate.now().plusDays(178).toString(), template = "cet4", note = "离线演示日期，非官方考试安排，可编辑或删除"),
                CountdownEvent(title = "大学英语六级（演示目标）", targetDate = java.time.LocalDate.now().plusDays(178).toString(), template = "cet6", note = "离线演示日期，非官方考试安排，可编辑或删除"),
            ),
            lifeSettings = LifeSettings(monthlyBudget = 1500.0),
            settings = AppSettings(
                darkMode = "system",
                semesterStartDate = DateUtils.startDateForCurrentWeek(10),
                totalWeeks = 20,
            ),
            isDemo = true,
            lastSyncAt = System.currentTimeMillis(),
            warnings = emptyList(),
        )
    }
}
