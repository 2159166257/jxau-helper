package com.qingmiao.jxau.data

/**
 * 首页「一目功能栏」纯逻辑目录（v2.34.0）。
 * 所有 routeKey 均为 QingmiaoApp.openRouteKey 支持的真实路由 key，保证点击必达。
 */
data class HomeQuickAction(
    val routeKey: String,
    val label: String,
    val iconKey: String,
    val category: String,
    val desc: String,
)

object HomeQuickActionCatalog {
    const val MAX_PINNED = 25
    const val MIN_COLUMNS = 4
    const val MAX_COLUMNS = 5

    val CATEGORIES = listOf("学习教务", "课程考试", "校园生活", "宿舍缴费", "工具个性")

    val ALL: List<HomeQuickAction> = listOf(
        // 课程考试
        HomeQuickAction("timetable", "我的课表", "calendar", "课程考试", "本周课表与学期周次"),
        HomeQuickAction("now_class", "此刻上课", "clock", "课程考试", "当前/下一节课提醒"),
        HomeQuickAction("exams", "考试安排", "event", "课程考试", "考试时间与考场"),
        HomeQuickAction("exam_calendar", "考试日历", "calendar", "课程考试", "考试倒计时日历"),
        HomeQuickAction("schedule_changes", "调停课", "swap", "课程考试", "调课与停课通知"),
        HomeQuickAction("timetable_share", "课表分享", "share", "课程考试", "分享课表给同学"),
        HomeQuickAction("timetable_profiles", "多套课表", "layers", "课程考试", "多学期/多套课表切换"),
        HomeQuickAction("editor", "添加课程", "edit", "课程考试", "手动添加自定义课程"),
        HomeQuickAction("calendar_sync", "日历同步", "sync", "课程考试", "同步系统日历提醒"),
        HomeQuickAction("school_calendar", "校历查询", "event", "课程考试", "校历学期安排"),
        HomeQuickAction("holiday_adjust", "调休设置", "swap", "课程考试", "节假日调休自动识别"),
        HomeQuickAction("countdown", "放假倒计时", "timer", "课程考试", "距离假期还有多少天"),
        // 学习教务
        HomeQuickAction("grades", "成绩查询", "star", "学习教务", "学分绩点与成绩明细"),
        HomeQuickAction("credit_audit", "学分审核", "check", "学习教务", "毕业学分达成检查"),
        HomeQuickAction("jwc", "教务通知", "notice", "学习教务", "教务处最新公告"),
        HomeQuickAction("xxt", "学习通", "assignment", "学习教务", "超星学习通作业课程"),
        HomeQuickAction("gqek", "评教查询", "star", "学习教务", "教务评教快捷入口"),
        HomeQuickAction("campus_notices", "校园通知", "notice", "学习教务", "学校官方通知汇总"),
        HomeQuickAction("sports_notice", "体育通知", "run", "学习教务", "体育部通知与赛事"),
        HomeQuickAction("search", "全局搜索", "search", "学习教务", "搜课程、成绩与功能"),
        // 校园生活
        HomeQuickAction("classrooms", "空教室", "room", "校园生活", "按日期时段查空教室"),
        HomeQuickAction("free_calendar", "空闲日历", "calendar", "校园生活", "班级/个人空闲时段"),
        HomeQuickAction("library", "图书馆", "book", "校园生活", "馆藏查询与图书馆服务"),
        HomeQuickAction("library_borrow", "我的借阅", "book", "校园生活", "在借图书与到期提醒"),
        HomeQuickAction("campus_card", "校园卡", "card", "校园生活", "校园卡余额与流水"),
        HomeQuickAction("campus_code", "校园码", "qr", "校园生活", "校园码亮码通行"),
        HomeQuickAction("parcels", "快递查询", "box", "校园生活", "包裹物流轨迹跟踪"),
        HomeQuickAction("ujing", "U净洗衣", "water", "校园生活", "洗衣设备状态与预约"),
        HomeQuickAction("life", "校园生活", "star", "校园生活", "生活服务聚合页"),
        HomeQuickAction("services", "服务大厅", "grid", "校园生活", "全部校园服务导航"),
        HomeQuickAction("campus_directory", "校园黄页", "location", "校园生活", "常用电话与校内地点"),
        // 宿舍缴费
        HomeQuickAction("electricity", "宿舍电费", "bolt", "宿舍缴费", "电费余额与快速充值"),
        HomeQuickAction("aircon", "空调查询", "snow", "宿舍缴费", "空调电费与状态"),
        HomeQuickAction("lighting", "照明电费", "light", "宿舍缴费", "宿舍照明电费查询"),
        HomeQuickAction("huishui", "惠水服务", "water", "宿舍缴费", "校园用水服务"),
        HomeQuickAction("smartxg", "智慧学工", "school", "宿舍缴费", "学工系统快捷入口"),
        HomeQuickAction("split_bill", "AA 记账", "money", "宿舍缴费", "宿舍聚餐账单分摊"),
        // 运动健康与个性
        HomeQuickAction("fitness", "体测成绩", "fitness", "工具个性", "体质健康测试成绩"),
        HomeQuickAction("fitness_run", "校园跑", "run", "工具个性", "校园跑里程与打卡"),
        HomeQuickAction("friends", "好友课表", "people", "工具个性", "查看好友课程安排"),
        HomeQuickAction("anime_theme", "主题工坊", "palette", "工具个性", "二次元工坊与主题商店"),
        HomeQuickAction("mine", "我的设置", "person", "工具个性", "个人设置与账号"),
        HomeQuickAction("fusion", "融合门户", "apps", "工具个性", "学校融合门户"),
        HomeQuickAction("backup", "数据备份", "cloud", "工具个性", "备份与恢复数据"),
        HomeQuickAction("login", "账号登录", "login", "工具个性", "统一身份认证登录"),
        HomeQuickAction("diagnostics", "运行诊断", "bug", "工具个性", "网络与接口自检"),
        HomeQuickAction("privacy", "隐私说明", "shield", "工具个性", "隐私与权限说明"),
    )

    private val BY_KEY: Map<String, HomeQuickAction> = ALL.associateBy { it.routeKey }

    fun find(routeKey: String): HomeQuickAction? = BY_KEY[routeKey]

    val DEFAULT_KEYS: List<String> = listOf(
        "classrooms", "exams", "grades", "now_class", "jwc",
        "campus_card", "electricity", "parcels", "xxt", "countdown",
    )

    /** 清洗用户保存的列表：过滤未知 key、去重、限制上限。 */
    fun sanitizeKeys(keys: Iterable<String>): List<String> {
        val out = LinkedHashSet<String>()
        for (k in keys) {
            val clean = k.trim()
            if (clean in BY_KEY) out.add(clean)
            if (out.size >= MAX_PINNED) break
        }
        return out.toList()
    }

    fun fromCsv(csv: String?): List<String> {
        if (csv.isNullOrBlank()) return DEFAULT_KEYS
        return sanitizeKeys(csv.split(','))
    }

    fun toCsv(keys: List<String>): String = sanitizeKeys(keys).joinToString(",")

    fun toggle(list: List<String>, routeKey: String): List<String> {
        if (routeKey !in BY_KEY) return sanitizeKeys(list)
        return if (routeKey in list) list.filter { it != routeKey } else sanitizeKeys(list + routeKey)
    }

    /** 在已选列表中把 index 处元素移动 delta 位（支持 -1/+1 或与目标交换）。 */
    fun move(list: List<String>, fromIndex: Int, toIndex: Int): List<String> {
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return list
        val mutable = list.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        return mutable
    }

    fun setColumns(cols: Int): Int = cols.coerceIn(MIN_COLUMNS, MAX_COLUMNS)
}
