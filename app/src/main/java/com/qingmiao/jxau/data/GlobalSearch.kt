package com.qingmiao.jxau.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

data class SearchHit(
    val id: String,
    val group: String, // 动作 / 功能 / 课程 / 待办 / 考试 / 成绩 / 快递 / 通知
    val title: String,
    val subtitle: String,
    val route: String, // internal route key or action:xxx
    val score: Int = 0,
)

/**
 * 全局搜索与快捷指令引擎（纯 Kotlin）：
 * - 支持自然语言指令：“明天有什么课 / 今天课表 / 周三有什么课 / 这周空教室 / 还有几天放假 / 还有多少作业 / 绩点多少”
 * - 支持中文/拼音首字母搜索课程、成绩、待办、考试、快递、校历、课表变更历史与 App 内全部页面入口。
 */
object GlobalSearch {

    private val SERVICE_ALIASES = listOf(
        Triple("home", "首页", "首页 主页 home"),
        Triple("timetable", "课程表", "课表 课程 上课 timetable kb"),
        Triple("grades", "成绩查询", "成绩 绩点 平均分 排名 gpa cj"),
        Triple("life", "校园生活", "生活 水电 电费 校园卡 一卡通 完美校园 乐跑 sh"),
        Triple("mine", "我的设置", "我的 设置 提醒 数据 备份 导出 sz"),
        Triple("jwc", "教务处通知", "教务 通知 公告 教务处 tzgg jwc"),
        Triple("school_calendar", "校历与倒计时", "校历 放假 寒暑假 开学 期末考试 周次 倒计时 xl"),
        Triple("services", "服务大厅", "服务 大厅 全部服务 空教室 学习通 u净 快递 fw"),
        Triple("schedule_changes", "课表变更记录", "调课 换教室 课表变动 变更 记录 bg"),
        Triple("fitness", "体测与乐跑", "体测 体质 健康 引体 肺活量 50米 800 1000 乐跑 跑步 校园跑 tc lp"),
        Triple("timetable_share", "分享本周课表长图", "课表图片 长图 导出图片 分享课表 截图 tz"),
        Triple("classroom", "空教室查询", "空教室 自习 找教室 教室 kjs"),
        Triple("exam", "考试安排", "考试 考场 座位 期末 ks"),
        Triple("xxt", "学习通", "学习通 超星 作业 签到 章节 课程 xxt"),
        Triple("ujing", "U净洗衣", "洗衣 u净 洗衣机 洗衣服 yj"),
        Triple("parcel", "快递取件", "快递 包裹 取件码 驿站 菜鸟 kd"),
        Triple("wanxiao", "完美校园/水电", "水电 电费 水费 一卡通 余额 校园卡 wx"),
        Triple("aircon", "空调电费", "空调 空调电费 智慧能源 空调余额 房间空调 云缴费 6946 kt ktgd"),
        Triple("lighting", "照明电费", "照明 照明电费 灯光 云缴费 免登录 房间电度 zd zmgd"),
        Triple("campus_code", "校园码", "校园码 付款码 二维码 亮码 qm"),
        Triple("friends", "好友课表", "好友 课表对比 同课 hy"),
        Triple("calendar_sync", "日历同步与 .ics 导出", "日历 同步到日历 ics 导出日历 rl"),
        Triple("countdown", "我的倒计时", "倒计时 纪念日 四六级 考研 生日 djs"),
        Triple("grades_stats", "成绩分析与目标学分", "绩点 学分 均分 重修 目标学分 gj"),
        Triple("library", "图书馆馆藏检索", "图书馆 馆藏 找书 检索 书目 tsj ts"),
        Triple("library_borrow", "我的借阅与到期提醒", "借阅 还书 图书到期 续借 借书 jy"),
        Triple("credit_audit", "毕业学分审计", "学分审计 毕业学分 培养方案 学分要求 xy"),
        Triple("holiday_adjust", "调休放假日历", "调休 放假 补课 节假日 日历 tj"),
        Triple("sports_notice", "体育部与体测通知", "体育部 体测通知 运动会 体育竞赛 ty"),
        Triple("now_class", "现在上课与课间空教室", "当前上课 正在上课 下一节 课间空教室 zk"),
        Triple("holiday_adjust", "调休与放假设置", "调休 放假 补课 补周 节假日 假期 hdj"),
        Triple("now_class", "当前上课与空教室胶囊", "状态栏 胶囊 当前上课 课间 下一节空教室 现在上什么课 zskj"),
        Triple("library_borrow", "图书借阅与座位计时", "借书 还书 借阅到期 图书归还 座位计时 暂离 ts"),
        Triple("sports_notice", "体育部与体测通知", "体育 体测通知 体育部 竞赛 场馆 跑步比赛 ty"),
        Triple("exam_calendar", "考证/考试日历", "考证 考试日历 四六级 考研 教师资格证 教资 计算机等级 考试时间"),
        Triple("campus_notices", "学生资助通知", "资助 学工处 通知 奖学金 助学金 助学贷款 勤工助学 绿色通道 zz"),
        Triple("campus_directory", "校园黄页与地图", "黄页 电话 校医院 报修 保卫处 快递 地图 校园地图 地址 方位 示意"),
        Triple("campus_directory?tab=map", "校园地图（离线示意）", "地图 校园地图 教学楼 食堂 图书馆 校医院 方位示意"),
        Triple("timetable_profiles", "多课表档案", "课表档案 多课表 课表风格 周网格 切换课表 保存课表"),
        Triple("fitness_run", "GPS 乐跑轨迹", "gps 轨迹 跑步 乐跑 配速 分段 计圈 轨迹图"),
        Triple("campus_card?tab=2", "校园卡本地记账", "校园卡 记账 账本 消费 明细 账单 导入"),
        Triple("credit_audit", "毕业学分审计", "毕业学分 培养方案 学分够不够 学分审计 还差多少学分 xf"),
        Triple("sports_notice", "体育部与体测通知", "体质健康测试通知 运动会 体测成绩标准"),
    ).distinctBy { it.first }

    fun search(
        query: String,
        state: PersistedState,
        jwcNotices: List<JwcNotice> = emptyList(),
        limit: Int = 40,
        holidayRules: Map<String, Int> = emptyMap(),
        weekOverrides: Map<String, Int> = emptyMap(),
        skipOfficialBreaks: Boolean = false,
        libraryBorrows: List<LibraryBorrowRecord> = emptyList(),
        sportsNotices: List<JwcNotice> = emptyList(),
    ): List<SearchHit> {
        val raw = query.trim()
        val hits = LinkedHashMap<String, SearchHit>()

        fun add(h: SearchHit, rank: Int) {
            val prev = hits[h.id]
            if (prev == null || rank > prev.score) hits[h.id] = h.copy(score = rank)
        }

        // 0. 指令优先
        for (h in parseCommand(raw, state, holidayRules, weekOverrides, skipOfficialBreaks, libraryBorrows)) add(h, 1000)

        if (raw.isEmpty()) {
            // 空查询推荐
            for ((idx, triple) in SERVICE_ALIASES.withIndex()) {
                add(SearchHit("svc:${triple.first}", "功能导航", triple.second, triple.third, "route:${triple.first}"), 200 - idx)
            }
            state.todos.filter { !it.done }.take(5).forEach { t ->
                add(SearchHit("todo:${t.id}", "待办", t.title, "${t.category} · 截止 ${t.dueDate.ifBlank { "未设" }}", "route:todos"), 180)
            }
            return hits.values.sortedByDescending { it.score }.take(limit)
        }

        val q = normalize(raw)
        val tokens = q.split(' ').filter { it.isNotEmpty() }

        fun matchRank(vararg fields: String): Int {
            var best = -1
            for ((idx, field) in fields.withIndex()) {
                val nf = normalize(field)
                if (nf.isBlank()) continue
                val fieldTokens = nf.split(' ').filter { it.isNotEmpty() }
                var s = 0
                for (t in tokens) {
                    when {
                        nf == t -> s += 120
                        nf.startsWith(t) -> s += 70
                        nf.contains(t) -> s += 50
                        fieldTokens.any { ft -> ft.startsWith(t) } -> s += 40
                        initials(field).contains(t) -> s += 35
                        else -> { s = 0; break }
                    }
                }
                if (s > 0) best = maxOf(best, s - idx)
            }
            return best
        }

        // 1. 服务入口
        for (t in SERVICE_ALIASES) {
            val r = matchRank(t.second, t.third, t.first)
            if (r > 0) add(SearchHit("svc:${t.first}", "功能", t.second, t.third.split(' ').firstOrNull().orEmpty(), "route:${t.first}"), r + 60)
        }

        // 2. 课程
        val currentWeek = DateUtils.currentWeek(state.settings, state.semester.currentWeek)
        val seenCourse = mutableSetOf<String>()
        for (c in state.courses) {
            val r = matchRank(c.name, c.teacher, c.room, "${c.teacher}老师")
            if (r > 0 && seenCourse.add(c.name + c.room)) {
                val activeDays = c.dayLabel()
                add(SearchHit("course:${c.id}", "课程", c.name, "$activeDays · 第${c.start}-${c.end}节 · ${c.room.ifBlank { "未定教室" }}${if (c.teacher.isNotBlank()) " · ${c.teacher}" else ""}", "route:timetable"), r + 45)
            }
            if (seenCourse.size >= 20) break
        }

        // 3. 待办
        for (t in state.todos) {
            val r = matchRank(t.title, t.category)
            if (r > 0) {
                add(SearchHit("todo:${t.id}", "待办", t.title, "${if (t.done) "已完成" else "未完成"} · ${t.dueDate.ifBlank { "无截止日期" }}", "route:todos"), r + 30)
            }
        }

        // 4. 考试
        for (e in state.exams) {
            val r = matchRank(e.name, e.room, e.type)
            if (r > 0) {
                add(SearchHit("exam:${e.id}", "考试", e.name, "${e.time} · ${e.room}", "route:exam"), r + 35)
            }
        }

        // 5. 成绩
        for (g in state.grades) {
            val r = matchRank(g.courseName, g.semester)
            if (r > 0) {
                add(SearchHit("grade:${g.id}", "成绩", g.courseName, "成绩 ${g.scoreText} · 学分 ${g.credits}", "route:grades"), r + 25)
            }
        }

        // 6. 快递
        for (p in state.parcels) {
            val r = matchRank(p.pickupCode, p.station, p.trackingNo, p.carrier)
            if (r > 0) {
                add(SearchHit("parcel:${p.id}", "快递", "${p.station} · ${p.pickupCode}", "${p.carrier} ${if (p.picked) "已取" else "待取"}", "route:parcel"), r + 30)
            }
        }

        // 7. 教务处通知缓存
        for (n in jwcNotices.take(120)) {
            val r = matchRank(n.title, n.category)
            if (r > 0) {
                add(SearchHit("jwc:${n.id}", "教务通知", n.title, "${n.category} · ${n.publishedAt}", "route:jwc?notice=${n.id}"), r + 20)
            }
        }

        // 8. 图书馆借阅清单
        for (b in libraryBorrows.take(80)) {
            val r = matchRank(b.title, b.barcode, "借书 还书")
            if (r > 0) {
                add(SearchHit("borrow:${b.id}", "借阅", b.title, "${b.urgencyLabel()} · 应还 ${b.dueDate}", "route:library_borrow"), r + 25)
            }
        }

        // 9. 体育部/体测通知缓存
        for (n in sportsNotices.take(80)) {
            val r = matchRank(n.title, n.category, "体测 体育")
            if (r > 0) {
                add(SearchHit("sport:${n.id}", "体育通知", n.title, "${n.category} · ${n.publishedAt}", "route:sports_notice?notice=${n.id}"), r + 20)
            }
        }

        return hits.values.sortedByDescending { it.score }.take(limit)
    }

    private fun Course.dayLabel(): String {
        val d = "周" + "一二三四五六日".getOrElse((day - 1).coerceIn(0, 6)) { '一' }
        return d
    }

    private fun normalize(s: String): String = s.lowercase().replace(Regex("""[\p{Punct}，。！？、：；（）【】]"""), " ").replace(Regex("""\s+"""), " ").trim()

    /** 简化的常见汉字声母/首字母映射（覆盖服务与常见课程字，够离线首字母联想用）。 */
    private val PINYIN_INITIAL = mapOf(
        '教' to "j", '务' to "w", '处' to "c", '通' to "t", '知' to "z", '课' to "k", '表' to "b", '程' to "c",
        '成' to "c", '绩' to "j", '查' to "c", '询' to "x", '学' to "x", '校' to "x", '历' to "l", '放' to "f",
        '假' to "j", '暑' to "s", '寒' to "h", '开' to "k", '空' to "k", '教' to "j", '室' to "s", '自' to "z",
        '习' to "x", '体' to "t", '测' to "c", '乐' to "l", '跑' to "p", '步' to "b", '快' to "k", '递' to "d",
        '取' to "q", '件' to "j", '考' to "k", '试' to "s", '排' to "p", '学' to "x", '习' to "x", '超' to "c",
        '星' to "x", '作' to "z", '业' to "y", '洗' to "x", '衣' to "y", '水' to "s", '电' to "d", '费' to "f",
        '校' to "x", '园' to "y", '码' to "m", '好' to "h", '友' to "y", '日' to "r", '倒' to "d", '计' to "j",
        '时' to "s", '首' to "s", '页' to "y", '设' to "s", '置' to "z", '更' to "g", '变' to "b", '调' to "t",
        '高' to "g", '数' to "s", '英' to "y", '语' to "y", '大' to "d", '物' to "w", '理' to "l", '化' to "h",
        '思' to "s", '想' to "x", '道' to "d", '德' to "d", '法' to "f", '马' to "m", '克' to "k", '近' to "j",
        '现' to "x", '代' to "d", '史' to "s", '纲' to "g", '毛' to "m", '概' to "g", '论' to "l", '体' to "t",
        '育' to "y", '计' to "j", '算' to "s", '机' to "j", '网' to "w", '络' to "l", '数' to "s", '据' to "j",
        '结' to "j", '构' to "g", '操' to "c", '系' to "x", '统' to "t", '编' to "b", '原' to "y", '理' to "l",
        '微' to "w", '植' to "z", '动' to "d", '生' to "s", '遗' to "y", '传' to "c", '土' to "t", '壤' to "r",
    )

    private fun initials(s: String): String = buildString {
        for (ch in s) when {
            ch in 'a'..'z' || ch in 'A'..'Z' -> append(ch.lowercaseChar())
            else -> PINYIN_INITIAL[ch]?.let { append(it) }
        }
    }

    private fun parseCommand(
        raw: String,
        state: PersistedState,
        holidayRules: Map<String, Int> = emptyMap(),
        weekOverrides: Map<String, Int> = emptyMap(),
        skipOfficialBreaks: Boolean = false,
        libraryBorrows: List<LibraryBorrowRecord> = emptyList(),
    ): List<SearchHit> {
        if (raw.isBlank()) return emptyList()
        val today = LocalDate.now()
        val now = LocalTime.now()
        val out = mutableListOf<SearchHit>()

        if (raw.contains("空调") && (raw.contains("电费") || raw.contains("余额") || raw.contains("电") || raw.length <= 3)) {
            out += SearchHit("cmd:aircon", "快捷指令", "查询宿舍空调电费（免登录）", "云缴费 6946 校区→楼栋→楼层→房间点选即查 · 无需手机号", "route:aircon")
        } else if (raw.contains("照明") && (raw.contains("电费") || raw.contains("电"))) {
            out += SearchHit("cmd:lighting", "快捷指令", "查询宿舍照明电费（免登录）", "无需手机号与密码，校区→楼栋→楼层→房间点选即查", "route:lighting")
        }
        if (raw.contains("考证") || raw.contains("考试日历") || raw.contains("考试时间") || raw.contains("四六级报名") || raw.contains("考研报名")) {
            out += SearchHit("cmd:exam_calendar", "快捷指令", "查看考证/考试日历与报名提醒", "四六级 · 考研 · 教资 · 计算机等级等常见考试节点（参考日期，以官方公告为准）", "route:exam_calendar")
        }
        if (raw.contains("资助") || raw.contains("奖学金") || raw.contains("助学金") || raw.contains("助学贷款") || raw.contains("勤工助学")) {
            out += SearchHit("cmd:campus_notices", "快捷指令", "查看江农学生资助通知", "聚合学工处学生资助类通知，可关键词订阅", "route:campus_notices")
        }
        if (raw.contains("黄页") || raw.contains("校医院") || raw.contains("报修") || raw.contains("保卫处")) {
            out += SearchHit("cmd:campus_directory", "快捷指令", "打开校园黄页与办事指南", "校园常用电话、快递/报修/校医院/教务等办事入口（离线查看）", "route:campus_directory")
        }
        if (raw.contains("校园地图") || raw.contains("地图") || raw.contains("方位")) {
            out += SearchHit("cmd:campus_map", "快捷指令", "查看校园地图（离线示意）", "标注教学楼/食堂/图书馆/校医院等相对方位，非精确测绘", "route:campus_directory?tab=map")
        }
        if (raw.contains("课表档案") || raw.contains("多课表") || raw.contains("课表风格") || raw.contains("周网格")) {
            out += SearchHit("cmd:timetable_profiles", "快捷指令", "管理多课表档案与视图风格", "保存当前课表为档案、一键切换学期/多课表、选择时间流/紧凑/周网格视图", "route:timetable_profiles")
        }
        if (raw.contains("乐跑轨迹") || raw.contains("gps") || raw.contains("配速") || raw.contains("跑步轨迹")) {
            out += SearchHit("cmd:run", "快捷指令", "打开本地 GPS 乐跑轨迹", "实时配速、每公里分段、轨迹预览（个人自用记录，非学校官方成绩）", "route:fitness_run")
        }
        if (raw.contains("校园卡记账") || raw.contains("消费账本") || raw.contains("账单导入")) {
            out += SearchHit("cmd:card_ledger", "快捷指令", "打开校园卡本地记账", "手动录入或粘贴账单文本导入，数据仅本机保存", "route:campus_card?tab=2")
        }

        fun dayFromQuery(q: String): LocalDate? {
            val dow = when {
                q.contains("明天") -> today.plusDays(1).dayOfWeek.value
                q.contains("后天") -> today.plusDays(2).dayOfWeek.value
                q.contains("今天") -> today.dayOfWeek.value
                else -> {
                    val m = Regex("""周([一二三四五六日天1-7])|星期([一二三四五六日天1-7])""").find(q)
                    val ch = m?.groupValues?.get(1)?.ifBlank { null } ?: m?.groupValues?.get(2)?.ifBlank { null }
                    when (ch) {
                        "一", "1" -> 1; "二", "2" -> 2; "三", "3" -> 3; "四", "4" -> 4; "五", "5" -> 5
                        "六", "6" -> 6; "日", "天", "7" -> 7; else -> null
                    }
                }
            } ?: return null
            return today.plusDays(((dow - today.dayOfWeek.value) + 7) % 7L)
        }

        val asksCourses = listOf("有什么课", "课表", "上什么课", "有课吗", "什么课", "哪节课", "几节课").any { raw.contains(it) }
        if (asksCourses) {
            val target = dayFromQuery(raw) ?: today
            val effDay = HolidayAdjust.effectiveDayOfWeek(target, holidayRules, skipOfficialBreaks)
            val week = HolidayAdjust.effectiveWeek(state.settings, state.semester.currentWeek, target, weekOverrides)
            val courses = state.courses.filter { effDay != HolidayAdjust.OFF && it.activeIn(week) && it.day == effDay }
                .sortedBy { it.start }
            val label = when (target) {
                today -> "今天"
                today.plusDays(1) -> "明天"
                else -> "周" + "一二三四五六日"[target.dayOfWeek.value - 1]
            }
            val body = if (courses.isEmpty()) "无排课安排（第 $week 周）" else courses.joinToString("\n") { c ->
                val st = state.settings.periodTimes.getOrNull(c.start - 1)?.start.orEmpty()
                "第${c.start}-${c.end}节${if (st.isNotBlank()) " ($st)" else ""} ${c.name}${if (c.room.isNotBlank()) " @ ${c.room}" else ""}"
            }
            val adjustedTag = if (effDay != target.dayOfWeek.value) "（调休按周${"一二三四五六日"[effDay - 1]}）" else ""
            out += SearchHit("cmd:day_courses", "快捷指令", "${label}${adjustedTag}有 ${courses.size} 门课（第 $week 周）", body, "route:timetable")
        }

        // 自然语言查空教室：「明天空教室」「周三 5-6 节 C 栋空教室」「下午一教空教室」
        if (raw.contains("空教室") || (raw.contains("自习") && (raw.contains("教室") || raw.contains("找")))) {
            val target = dayFromQuery(raw) ?: today
            val week = HolidayAdjust.effectiveWeek(state.settings, state.semester.currentWeek, target, weekOverrides)
            val rangeRegex = Regex("""(\d{1,2})\s*[-~—到至]\s*(\d{1,2})\s*节?""")
            val singleRegex = Regex("""第\s*(\d{1,2})\s*节""")
            val (s, e) = when {
                rangeRegex.find(raw) != null -> {
                    val m = rangeRegex.find(raw)!!
                    val a = m.groupValues[1].toInt().coerceIn(1, 12)
                    val b = m.groupValues[2].toInt().coerceIn(a, 12)
                    a to b
                }
                singleRegex.find(raw) != null -> {
                    val p = singleRegex.find(raw)!!.groupValues[1].toInt().coerceIn(1, 12)
                    p to p
                }
                raw.contains("早八") || raw.contains("第一节") -> 1 to 2
                raw.contains("上午") -> 1 to 4
                raw.contains("下午") -> 5 to 8
                raw.contains("晚上") || raw.contains("晚自习") -> 9 to 12
                else -> {
                    // 默认当前/下一时段（当前时刻未超过时段下课时间）
                    val slots = listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8, 9 to 10, 11 to 12)
                    val curMin = now.hour * 60 + now.minute
                    slots.firstOrNull { (_, ep) ->
                        val endM = DateUtils.parseMinutes(state.settings.periodTimes.getOrNull(ep - 1)?.end.orEmpty())
                        endM != null && endM > curMin
                    } ?: (1 to 2)
                }
            }
            val bMatch = Regex("""([A-Za-z]\d?|[一二三四五六七八九十]+|[1-9]\d?)\s*(?:栋|号楼)""").find(raw)
            val jiaoMatch = Regex("""([一二三四五六七八九十])教""").find(raw)
            val building = when {
                bMatch != null -> bMatch.value.replace(" ", "")
                jiaoMatch != null -> jiaoMatch.groupValues[1] + "教"
                else -> ""
            }
            val label = when (target) {
                today -> "今天"
                today.plusDays(1) -> "明天"
                today.plusDays(2) -> "后天"
                else -> "周" + "一二三四五六日"[target.dayOfWeek.value - 1]
            }
            val bParam = java.net.URLEncoder.encode(building, "UTF-8")
            out += SearchHit(
                "cmd:empty_room",
                "快捷指令",
                "${label}${if (building.isNotBlank()) " · $building" else ""}空教室（第${s}-${e}节）",
                "第 $week 周 · 点击立即联网查询并筛选${if (building.isNotBlank()) building else "全部楼栋"}空闲教室",
                "route:classroom?day=${target.dayOfWeek.value}&start=$s&end=$e&week=$week&auto=1&building=$bParam",
            )
        }

        if (raw.contains("哪天没课") || raw.contains("哪一天没课") || raw.contains("哪天课少") || raw.contains("哪天课最少") || raw.contains("什么时候没课")) {
            val w = DateUtils.currentWeek(state.settings, state.semester.currentWeek)
            val counts = (1..7).map { d ->
                d to state.courses.count { c -> c.day == d && c.activeIn(w) }
            }
            val minCount = counts.minOf { it.second }
            val freest = counts.filter { it.second == minCount }.joinToString("、") { "周" + "一二三四五六日"[it.first - 1] }
            out += SearchHit("cmd:freetestday", "快捷指令",
                "本周课最少/没课：$freest（$minCount 门）",
                counts.joinToString("  ") { "周" + "一二三四五六日"[it.first - 1] + " " + it.second + "门" },
                "route:timetable")
        }

        if (raw.contains("补周") || raw.contains("调休") || raw.contains("补星期")) {
            val target = dayFromQuery(raw) ?: today
            val effDay = HolidayAdjust.effectiveDayOfWeek(target, holidayRules, skipOfficialBreaks)
            val desc = HolidayAdjust.describeRule(target, effDay, weekOverrides[target.toString()], state.settings, state.semester.currentWeek, skipOfficialBreaks)
            out += SearchHit("cmd:holiday_rule", "快捷指令", desc,
                "调休规则保存在本机，点击查看/修改放假与补课安排", "route:holiday_adjust")
        }

        if (raw.contains("还书") || raw.contains("借的书") || raw.contains("借阅到期") || (raw.contains("图书") && (raw.contains("到期") || raw.contains("还")))) {
            val active = libraryBorrows.filter { !it.returned }.sortedBy { it.dueDate }
            out += SearchHit("cmd:borrows", "快捷指令",
                "在借 ${active.size} 本${active.firstOrNull()?.let { " · 最近应还 ${it.dueDate}" }.orEmpty()}",
                active.take(5).joinToString("\n") { "· ${it.title}（${it.urgencyLabel()}）" }.ifBlank { "暂无记录，可去图书馆『我的借阅』粘贴导入" },
                "route:library_borrow")
        }

        if (raw.contains("现在") && raw.contains("上") && raw.contains("课")) {
            val week = DateUtils.currentWeek(state.settings, state.semester.currentWeek)
            val curMin = now.hour * 60 + now.minute
            val nowCourses = state.courses.filter { c ->
                c.day == today.dayOfWeek.value && c.activeIn(week) && run {
                    val s = DateUtils.parseMinutes(state.settings.periodTimes.getOrNull(c.start - 1)?.start.orEmpty())
                    val e = DateUtils.parseMinutes(state.settings.periodTimes.getOrNull(c.end - 1)?.end.orEmpty())
                    s != null && e != null && curMin in s..e
                }
            }
            out += SearchHit("cmd:now_course", "快捷指令",
                if (nowCourses.isEmpty()) "这会儿没有正在上的课" else "正在上：${nowCourses.joinToString("、") { it.name }}",
                nowCourses.joinToString("\n") { "${it.name} · ${it.room} · 第${it.start}-${it.end}节" }.ifBlank { "打开课表查看今日剩余安排" },
                "route:timetable")
        }

        if ((raw.contains("多少") || raw.contains("几")) && (raw.contains("作业") || raw.contains("待办"))) {
            val pending = state.todos.filter { !it.done }
            out += SearchHit("cmd:todos", "快捷指令", "还有 ${pending.size} 项待办未完成",
                pending.take(8).joinToString("\n") { "· ${it.title}${if (it.dueDate.isNotBlank()) "（${it.dueDate}）" else ""}" }.ifBlank { "今日清清爽爽，没有待办事项" },
                "route:todos")
        }

        if (raw.contains("绩点") || raw.contains("均分") || raw.contains("平均分")) {
            val numeric = state.grades.mapNotNull { g -> g.numericScore?.let { it to g.credits.coerceAtLeast(0.0) } }
            val avg = if (numeric.isNotEmpty()) numeric.sumOf { it.first * (if (it.second > 0) it.second else 1.0) } / numeric.sumOf { if (it.second > 0) it.second else 1.0 } else null
            out += SearchHit("cmd:gpa", "快捷指令",
                if (avg != null) "当前加权平均分约 %.1f".format(avg) else "暂无可用数值成绩",
                "共 ${state.grades.size} 门成绩记录，点这里查看完整绩点与学分统计", "route:grades")
        }

        if (raw.contains("放假") || raw.contains("寒假") || raw.contains("暑假")) {
            val c = SchoolCalendar.countdowns(today).firstOrNull { it.event.kind == "holiday" || it.event.id.contains("vac") }
            if (c != null) {
                out += SearchHit("cmd:holiday", "快捷指令", "距离${c.event.title}：${c.headline}",
                    "${c.event.startDate} 开始" + (if (c.event.endDate.isNotBlank()) " 至 ${c.event.endDate}" else "") + " · 点击查看完整校历", "route:school_calendar")
            }
        }

        if (raw.contains("未读") || raw.contains("通知")) {
            if (raw.contains("教务") || raw.contains("通知")) {
                // 通知命中由外部缓存补充，此处提示指令入口
                out += SearchHit("cmd:jwc", "快捷指令", "查看教务处最新通知与订阅", "支持订阅关键词推送，点这里进入教务处聚合页", "route:jwc")
            }
        }

        return out
    }

    val COMMANDS_HINTS = listOf("明天有什么课", "明天 C 栋空教室", "本周哪天没课", "还有几天放假", "还有多少作业", "还书到期")
}
