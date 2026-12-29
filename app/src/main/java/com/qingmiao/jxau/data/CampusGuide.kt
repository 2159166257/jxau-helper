package com.qingmiao.jxau.data

/** 校园办事指南条目：纯本地整理，链接指向江西农业大学官方站点，具体以学校最新通知为准。 */
data class GuideEntry(
    val id: String,
    val title: String,
    val category: String,
    val summary: String,
    val steps: List<String>,
    val location: String = "",
    val url: String = "",
    val keywords: String = "",
)

object CampusGuide {
    const val PORTAL = "https://portal.jxau.edu.cn/"
    const val JWC = "https://jwc.jxau.edu.cn/"
    const val LIBRARY = "https://library.jxau.edu.cn/"
    const val ZIZHU = "https://zizhu.jxau.edu.cn/"
    const val JOBS = "http://jxndjy.jxau.edu.cn/"
    const val ARCHIVE = "https://dangan.jxau.edu.cn/"
    const val GRAD = "https://yanjiusheng.jxau.edu.cn/"
    const val INTERNATIONAL = "https://gjjl.jxau.edu.cn/"
    const val VPN = "https://webvpnnew.jxau.edu.cn/"
    const val CAMPUS_CARD = "https://www.17wanxiao.com/"

    val CATEGORIES = listOf("全部", "教务学习", "事务办理", "生活服务", "成长发展")

    val ENTRIES: List<GuideEntry> = listOf(
        GuideEntry(
            "jwc_office", "教务处办事入口", "教务学习",
            "学籍、成绩、课表、选课、考试等教务事项的统一入口。",
            listOf("打开教务处官网或融合门户", "在“业务系统/办事指南”选择对应事项", "按通知要求准备材料并在规定时间内办理"),
            "教务处（以官网办公地点为准）", JWC, "教务 教务处 学籍 成绩 选课 考试 证明",
        ),
        GuideEntry(
            "transcript", "中英文成绩单 / 在读证明", "教务学习",
            "出国、考研、求职、评奖等常需在读证明或成绩单。",
            listOf("先到教务处官网查看最新办理指南与模板", "确认是否需要学院盖章、教务处盖章或密封", "部分证明可在融合门户或自助打印终端办理，以教务通知为准"),
            "教务处 / 所在学院教务办", JWC, "成绩单 在读证明 证明 打印 出国 密封",
        ),
        GuideEntry(
            "defer_exam", "缓考 / 免修 / 重修申请", "教务学习",
            "因病、因事无法参加考试，或符合免修、重修条件时办理。",
            listOf("及时向所在学院教务老师咨询申请条件与截止日期", "准备申请表与证明材料（病假需医院证明）", "学院审核后报教务处审批，结果以教务系统为准"),
            "学院教务办 → 教务处", JWC, "缓考 免修 重修 请假 考试 补考",
        ),
        GuideEntry(
            "cet", "大学英语四六级报名与准考证", "教务学习",
            "CET 笔试、口试报名通常在开学后由教务处发布通知。",
            listOf("关注教务处通知与学校公众号通知", "登录全国大学英语四、六级考试报名网完成资格确认与缴费", "考前打印准考证，仔细核对校区、考场与听力安排"),
            "线上报名 · 考场见准考证", JWC, "四六级 CET 四级 六级 英语 准考证 口语",
        ),
        GuideEntry(
            "library_book", "图书馆借书 / 还书 / 续借", "教务学习",
            "馆藏查询、借阅规则、到期提醒与续借。",
            listOf("在江农helper「图书馆」检索馆藏与索书号", "到馆按索书号取书并在借阅台/自助机借阅", "关注应还日期；可续借图书请在到期前办理"),
            "江西农业大学图书馆", LIBRARY, "图书馆 借书 还书 续借 索书号 馆藏",
        ),
        GuideEntry(
            "library_seat", "图书馆座位预约与暂离", "生活服务",
            "在馆自习常使用座位预约与暂离登记，离开记得按时返回释放。",
            listOf("通过图书馆官方预约系统选座签到", "暂离时按要求登记，注意暂离时限", "离开时签退，避免被记违规占用"),
            "江西农业大学图书馆", LIBRARY, "图书馆 座位 预约 暂离 自习 签到",
        ),
        GuideEntry(
            "campus_card", "校园卡充值 / 挂失 / 补办", "事务办理",
            "校园一卡通充值、余额查询、挂失与补卡。",
            listOf("充值/查询可打开完美校园或学校校园卡官方入口", "丢失后第一时间在官方渠道挂失，降低盗刷风险", "补办与解挂按学校卡务中心最新流程办理"),
            "线上 + 校园卡务服务点（以官方说明为准）", CAMPUS_CARD, "校园卡 一卡通 充值 挂失 补办 余额 完美校园",
        ),
        GuideEntry(
            "campus_code", "校园码 / 付款码", "事务办理",
            "食堂、超市等消费场景的校园码亮码入口。",
            listOf("打开江农helper 服务大厅 → 校园码", "登录官方校园码通道并刷新二维码", "仅向商家出示，不截图分享给陌生人"),
            "线上", CAMPUS_CARD, "校园码 付款码 二维码 消费 食堂 超市",
        ),
        GuideEntry(
            "dorm_repair", "宿舍设施报修", "生活服务",
            "水电、门窗、家具等宿舍设施故障报修。",
            listOf("记清宿舍楼栋、房间号与故障情况", "通过学校后勤或融合门户公布的报修入口登记", "保留报修工单号，配合维修人员上门时间"),
            "线上报修（以学校后勤公布入口为准）", PORTAL, "宿舍 报修 水电 门窗 家具 后勤 维修",
        ),
        GuideEntry(
            "leave_school", "离校 / 请假 / 销假", "事务办理",
            "因病、因事离校需按学校和学院规定履行请假手续。",
            listOf("向辅导员说明事由、去向与起止时间", "按要求在学工系统或纸质流程提交请假申请", "按时返校并销假，突发事件及时告知辅导员"),
            "辅导员 / 所在学院", PORTAL, "请假 离校 销假 辅导员 外出",
        ),
        GuideEntry(
            "medical_insurance", "医保报销与校医院就医", "生活服务",
            "在校医院就医、校外转诊与大学生医保报销。",
            listOf("在校医院首诊，需转诊按校医院要求办理", "保留门诊病历、发票、费用清单和转诊单等材料", "按学校医保报销通知的时间与地点统一提交材料"),
            "校医院 / 医保经办通知", PORTAL, "医保 报销 校医院 看病 门诊 住院 转诊",
        ),
        GuideEntry(
            "psychology", "心理咨询预约", "成长发展",
            "学业压力、人际困扰或情绪低落时可预约学校心理咨询。",
            listOf("可通过辅导员、班级心理委员或学校心理健康教育中心公布的渠道预约", "按约定时间前往；紧急情况及时联系辅导员或身边可信任的人", "咨询内容遵循保密原则，具体以心理中心说明为准"),
            "学校心理健康教育中心（以官网通知为准）", PORTAL, "心理 咨询 预约 情绪 压力 焦虑",
        ),
        GuideEntry(
            "zizhu", "奖助学金 / 助学贷款 / 勤工助学", "成长发展",
            "学生资助管理中心发布奖助评审、助学贷款、勤工助学与绿色通道通知。",
            listOf("关注学生资助管理中心通知与江农helper「校园通知」", "按通知准备家庭经济困难认定或奖助申请材料", "提交学院审核，按公示结果与发放安排跟进"),
            "江西农业大学学生资助管理中心", ZIZHU, "资助 奖助学金 奖学金 助学金 助学贷款 勤工助学 困难认定 绿色通道",
        ),
        GuideEntry(
            "jobs", "就业协议 / 招聘 / 档案去向", "成长发展",
            "毕业生就业信息网提供招聘、宣讲会、就业指导与档案查询。",
            listOf("打开江西农业大学毕业生就业信息网完善简历与生源信息", "参加招聘会/宣讲会，签订就业协议按系统流程办理", "毕业前确认档案转递地址，可通过档案查询入口跟踪"),
            "线上 · 招生就业处", JOBS, "就业 招聘 宣讲会 三方 协议 档案 毕业生 求职 简历",
        ),
        GuideEntry(
            "archive", "档案 / 校史 / 成绩证明（档案馆）", "事务办理",
            "档案馆可办理学籍档案查询、成绩证明等业务，具体范围以档案馆说明为准。",
            listOf("查看档案馆官网服务指南并电话/线上确认所需材料", "携带身份证、毕业证等有效证件按预约时间办理", "如需邮寄，按档案馆要求填写地址并保留凭证"),
            "江西农业大学档案馆", ARCHIVE, "档案馆 档案 证明 校史 查询 毕业",
        ),
        GuideEntry(
            "graduate", "研究生招生与培养", "成长发展",
            "研究生招生简章、复试录取与培养通知。",
            listOf("关注研究生院/研究生招生官网最新公告", "按招生简章准备报考、复试与调剂材料", "培养期间选课、开题等按研究生院通知办理"),
            "线上", GRAD, "研究生 考研 硕士 博士 招生 复试 调剂",
        ),
        GuideEntry(
            "international", "国际交流与交换项目", "成长发展",
            "校际交换、联合培养与出国（境）项目通知。",
            listOf("查看国际交流处官网项目通知与申请条件", "提前准备语言成绩、成绩单与推荐材料", "按截止日期提交申请并办理护照签证等手续"),
            "国际交流处", INTERNATIONAL, "国际 交流 交换 留学 出国 项目",
        ),
        GuideEntry(
            "vpn", "WebVPN 校外访问校内资源", "教务学习",
            "在校外访问图书馆数据库和校内业务系统可使用学校 WebVPN。",
            listOf("打开学校 WebVPN 地址", "使用统一身份认证账号登录", "通过 VPN 页面进入图书馆或教务等校内系统"),
            "线上", VPN, "vpn 校外 远程 数据库 图书馆 统一身份认证",
        ),
        GuideEntry(
            "calendar", "校历 / 开学 / 放假时间", "教务学习",
            "查看学校官方校历原图、学期起始与节假日安排。",
            listOf("在江农helper 打开「校历与倒计时」", "查看官方校历原图并校准学期起始日期", "期末考试等以教务处与学院具体安排为准"),
            "线上", JWC, "校历 放假 开学 寒假 暑假 考试 周次",
        ),
    )

    fun search(query: String): List<GuideEntry> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return emptyList()
        val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }
        val scored: List<Pair<GuideEntry, Int>> = ENTRIES.mapNotNull { e ->
            val hay = "${e.title} ${e.category} ${e.summary} ${e.keywords} ${e.location}".lowercase()
            var score = 0
            for (token in tokens) {
                if (hay.contains(token)) score += 10
            }
            if (score > 0) Pair<GuideEntry, Int>(e, score) else null
        }
        return scored.sortedByDescending { it.second }.map { it.first }
    }

    fun all(): List<GuideEntry> = ENTRIES

    fun find(id: String): GuideEntry? = ENTRIES.firstOrNull { it.id == id }
}
