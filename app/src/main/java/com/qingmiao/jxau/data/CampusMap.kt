package com.qingmiao.jxau.data

/**
 * 离线校园导览图（示意坐标，0..1 归一化，非测绘/非精确导航）：
 * 用于快速辨认常见教学、生活地点与办理新生入学的关键位置。
 */
data class MapSpot(
    val id: String,
    val name: String,
    val category: String, // 教学 / 生活 / 运动 / 服务 / 宿舍
    val x: Float,
    val y: Float,
    val note: String,
    val keywords: String = "",
)

object CampusMap {
    val CATEGORIES = listOf("全部", "教学", "生活", "运动", "服务", "宿舍")

    val SPOTS: List<MapSpot> = listOf(
        MapSpot("bldg2", "第二教学楼（二教）", "教学", 0.46f, 0.34f, "南北楼教室分布，以教室名后缀为准；空教室可查「二教」。", "二教 第二教学楼 南楼 北楼 教室"),
        MapSpot("bldg1", "第一教学楼（一教）", "教学", 0.34f, 0.42f, "公共课与考试常用教学楼，教室查询选「一教」。", "一教 第一教学楼 教室"),
        MapSpot("bldg5", "第五教学楼（五教）", "教学", 0.56f, 0.31f, "教室查询选「五教」，实验课可能安排在此。", "五教 第五教学楼 教室"),
        MapSpot("boxue", "博学楼", "教学", 0.41f, 0.49f, "公共课、讲座与部分考试地点，空教室可按楼栋筛选。", "博学楼 教室 考试"),
        MapSpot("east", "东区教学楼", "教学", 0.76f, 0.42f, "东区教室（如 E 开头教室），空教室可选「东区主教学楼」。", "东区 东区主教学楼 E区 教室"),
        MapSpot("library", "图书馆", "教学", 0.50f, 0.48f, "自习、借还书、座位预约；馆藏可在江农helper 检索。", "图书馆 自习 借书 座位"),
        MapSpot("admin", "行政楼 / 教务处", "服务", 0.42f, 0.40f, "教务处办事入口；具体窗口与办公时间以官网通知为准。", "行政楼 教务处 学籍 证明 办事"),
        MapSpot("hospital", "校医院", "服务", 0.30f, 0.59f, "首诊与转诊；医保报销材料请保留发票、病历与清单。", "校医院 医院 医保 看病 门诊"),
        MapSpot("card_center", "校园卡务服务点", "服务", 0.47f, 0.55f, "校园卡挂失补办与咨询，以学校官方服务点公布位置为准。", "校园卡 一卡通 卡务 挂失 补办"),
        MapSpot("canteen_n", "北区食堂", "生活", 0.33f, 0.24f, "北区就餐地点，饭点较拥挤，可错峰。", "食堂 北区 吃饭 餐厅"),
        MapSpot("canteen_e", "东区食堂", "生活", 0.72f, 0.30f, "东区就餐地点。", "食堂 东区 吃饭 餐厅"),
        MapSpot("canteen_s", "南区食堂", "生活", 0.48f, 0.72f, "南区就餐地点。", "食堂 南区 吃饭 餐厅"),
        MapSpot("express", "快递驿站集中区", "服务", 0.59f, 0.56f, "取件以短信/快递平台显示的驿站与货架为准；到件可记入「快递取件」。", "快递 驿站 取件 包裹 菜鸟"),
        MapSpot("stadium", "田径场 / 体育馆", "运动", 0.64f, 0.68f, "早操、体育课、乐跑与体测常用场地；跑步记录可在「步道乐跑」中保存。", "运动场 田径场 体育馆 跑步 乐跑 体测"),
        MapSpot("dorm_n", "北区学生公寓", "宿舍", 0.30f, 0.15f, "北区宿舍（含 rx 楼栋）；照明/空调电费按楼栋楼层房间点选绑定。", "宿舍 北区 公寓 rx"),
        MapSpot("dorm_e", "东区学生公寓", "宿舍", 0.78f, 0.20f, "东区宿舍；电费绑定请先选东区校区对应楼栋。", "宿舍 东区 公寓"),
        MapSpot("dorm_s", "南区学生公寓", "宿舍", 0.47f, 0.82f, "南区宿舍；电费绑定请先选南区校区对应楼栋。", "宿舍 南区 公寓"),
        MapSpot("sports_hall", "大学生活动中心", "生活", 0.52f, 0.60f, "社团活动、讲座与部分校园服务常在此举办，具体以活动通知为准。", "活动中心 社团 讲座"),
    )

    fun search(query: String, category: String = "全部"): List<MapSpot> {
        val q = query.trim().lowercase()
        val base = SPOTS.filter { category == "全部" || it.category == category }
        if (q.isBlank()) return base
        return base.filter { s ->
            val hay = "${s.name} ${s.category} ${s.note} ${s.keywords}".lowercase()
            q.split(Regex("\\s+")).filter { it.isNotBlank() }.all { hay.contains(it) }
        }
    }

    /** 从课程教室/楼栋名推断地图高亮地点（仅仅匹配关键字，不推断具体楼层位置）。 */
    fun spotForRoom(room: String): String? {
        val r = room.trim()
        if (r.isBlank()) return null
        return when {
            r.contains("二教") || r.contains("2-") -> "bldg2"
            r.contains("一教") || r.contains("1-") -> "bldg1"
            r.contains("五教") || r.contains("5-") -> "bldg5"
            r.contains("博学") -> "boxue"
            r.contains("东区") || r.startsWith("E", true) || r.startsWith("e") -> "east"
            else -> null
        }
    }
}
