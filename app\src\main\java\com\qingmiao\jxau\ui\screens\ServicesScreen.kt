package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono

private data class ServiceEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val group: String,
    val status: String = "",
)

private val SERVICE_GROUPS = listOf(
    "ACADEMIC" to "学业教务",
    "LIFE" to "生活消费",
    "AFFAIRS" to "办事服务",
    "SYSTEM" to "系统设置",
)

private val SERVICE_CATEGORIES = listOf("全部功能", "学业", "生活", "办事", "系统")

private fun buildServiceEntries(state: PersistedState): List<ServiceEntry> = listOf(
    ServiceEntry("grades", "成绩单", "学分绩点与学期趋势", Icons.AutoMirrored.Rounded.Assignment, "ACADEMIC", "${state.grades.size} 门"),
    ServiceEntry("exams", "考试安排", "考场与监考信息", Icons.AutoMirrored.Rounded.FactCheck, "ACADEMIC", "${state.exams.size} 场"),
    ServiceEntry("timetable", "课程表", "本周课程与时间流", Icons.Rounded.CalendarMonth, "ACADEMIC", "${state.courses.size} 门"),
    ServiceEntry("classroom", "空教室", "按节次查找空闲教室", Icons.Rounded.MeetingRoom, "ACADEMIC", "查询"),
    ServiceEntry("xxt", "学习通作业", "课程作业聚合只读", Icons.Rounded.AutoStories, "ACADEMIC", "聚合"),
    ServiceEntry("library", "图书馆馆藏", "免登录查馆藏与找书", Icons.Rounded.LocalLibrary, "ACADEMIC", "检索"),
    ServiceEntry("gqek", "赣青二课", "第二课堂学分学时", Icons.Rounded.School, "ACADEMIC", "只读"),
    ServiceEntry("friends", "好友课表", "二维码/口令导入与共同空闲", Icons.Rounded.Group, "ACADEMIC", "${state.friends.size} 位"),
    ServiceEntry("jwc", "教务处通知", "十栏目聚合 · 关键词订阅", Icons.Rounded.Campaign, "ACADEMIC", "订阅"),
    ServiceEntry("school_calendar", "校历与倒计时", "2026-2027 官方校历原图", Icons.Rounded.DateRange, "ACADEMIC", "校历"),
    ServiceEntry("schedule_changes", "调课与课前闹钟", "课表变动记录 · 精确闹钟", Icons.Rounded.Notifications, "ACADEMIC", "提醒"),
    ServiceEntry("timetable_share", "课表分享图", "高清长图与二维码口令分享", Icons.Rounded.Share, "ACADEMIC", "长图"),
            ServiceEntry("split_bill", "宿舍 AA 分摊", "均摊/按份 · 最小笔数清账", Icons.Rounded.Group, "LIFE", "算账"),
    ServiceEntry("holiday_adjust", "调休放假日历", "放假停课 · 补课周次重排", Icons.Rounded.DateRange, "ACADEMIC", "调休"),
            ServiceEntry("free_calendar", "无课日历连休", "月历看空闲 · 智能找连休窗口", Icons.Rounded.DateRange, "ACADEMIC", "连休"),
    ServiceEntry("now_class", "当前上课胶囊", "状态栏教室 · 课间推空教室", Icons.Rounded.Schedule, "ACADEMIC", "实时"),
    ServiceEntry("library_borrow", "借阅到期提醒", "还书倒计时 · 一键加待办", Icons.Rounded.LocalLibrary, "ACADEMIC", "借阅"),
    ServiceEntry("credit_audit", "毕业学分审计", "学分桶与毕业缺口估算", Icons.Rounded.School, "ACADEMIC", "自查"),
    ServiceEntry("exam_calendar", "考证/考试日历", "四六级/考研/教资/计算机等考试节点", Icons.Rounded.School, "ACADEMIC", "日历"),
    ServiceEntry("campus_notices", "学生资助通知", "我校学工处资助类通知聚合", Icons.Rounded.Notifications, "ACADEMIC", "订阅"),
    ServiceEntry("timetable_profiles", "多课表档案", "保存/切换学期课表与三套视图风格", Icons.Rounded.Share, "ACADEMIC", "档案"),
    ServiceEntry("campus_directory", "校园黄页与地图", "快递/报修/校医院电话 · 离线示意地图", Icons.Rounded.Place, "LIFE", "离线"),
    ServiceEntry("campus_directory?tab=map", "校园地图（离线示意）", "标注教学楼/食堂/图书馆相对方位", Icons.Rounded.Place, "LIFE", "示意"),
    ServiceEntry("fitness", "体测与乐跑", "国标体测评分 · 乐跑记账", Icons.Rounded.DirectionsRun, "LIFE", "自测"),
    ServiceEntry("fitness_run", "GPS 乐跑轨迹", "实时配速 · 分段 · 本地轨迹（非官方）", Icons.Rounded.DirectionsRun, "LIFE", "自测"),
    ServiceEntry("sports_notice", "体育部与体测通知", "体测通知订阅 · 场馆公告", Icons.Rounded.Notifications, "LIFE", "订阅"),
    ServiceEntry("electricity", "宿舍电费", "空调电费 · 照明免登查询", Icons.Rounded.Bolt, "LIFE", "电费"),
    ServiceEntry("electricity?focus=aircon", "空调电费", "云缴费免登录 · 四级点选", Icons.Rounded.Bolt, "LIFE", "空调"),
    ServiceEntry("electricity?focus=lighting", "照明电费", "云缴费免登录 · 四级点选", Icons.Rounded.Bolt, "LIFE", "照明"),
    ServiceEntry("ujing", "U净洗衣", "门店空闲 · 扫码查机", Icons.Rounded.LocalLaundryService, "LIFE", "实时"),
    ServiceEntry("huishui", "惠生活798", "饮水设备只读镜像", Icons.Rounded.LocalDrink, "LIFE", "只读"),
    ServiceEntry("parcels", "取件助手", "批量短信 · 导航与条码", Icons.Rounded.LocalShipping, "LIFE", "${state.parcels.count { !it.picked }} 件"),
    ServiceEntry("campus_card", "校园卡与校园码", "一卡通入口与卡码条码", Icons.Rounded.QrCode2, "LIFE", "直达"),
    ServiceEntry("campus_card?tab=2", "校园卡本地记账", "手动/粘贴账单文本导入本地账本", Icons.Rounded.AccountBalanceWallet, "LIFE", "本机"),
    ServiceEntry("life", "账本与待办", "月度预算、记账与待办", Icons.Rounded.AccountBalanceWallet, "LIFE", "${state.todos.count { !it.done }} 条"),
    ServiceEntry("countdown", "考试倒计时", "四六级 / 考研 / 自定义", Icons.Rounded.EmojiEvents, "LIFE", "${state.countdowns.size} 个"),
    ServiceEntry("smartxg", "智慧学工", "请假记录与学工消息", Icons.Rounded.TaskAlt, "AFFAIRS", "只读"),
    ServiceEntry("fusion", "融合门户", "统一认证内置页", Icons.Rounded.Cloud, "AFFAIRS", "内置"),
    ServiceEntry("url:https://jwgl.jxau.edu.cn/", "教务系统", "课表 · 成绩 · 选课", Icons.Rounded.School, "AFFAIRS", "网页"),
    ServiceEntry("url:https://jwc.jxau.edu.cn/", "教务处", "通知公告与教学安排", Icons.Rounded.Language, "AFFAIRS", "网页"),
    ServiceEntry("url:https://www.jxau.edu.cn/", "学校官网", "江农新闻与学校概况", Icons.Rounded.Language, "AFFAIRS", "网页"),
    ServiceEntry("url:https://webvpnnew.jxau.edu.cn/", "WebVPN", "校外访问校内资源", Icons.Rounded.Lock, "AFFAIRS", "网页"),
    ServiceEntry("backup", "备份与恢复", "本地快照 · 导出导入", Icons.Rounded.Backup, "SYSTEM", "本地"),
    ServiceEntry("mine", "外观与主题", "明暗模式与强调色", Icons.Rounded.Palette, "SYSTEM", "设置"),
    ServiceEntry("mine", "应用更新", "检查新版本与安装", Icons.Rounded.SystemUpdate, "SYSTEM", "更新"),
)

private fun categoryOf(group: String): String = when (group) {
    "ACADEMIC" -> "学业"
    "LIFE" -> "生活"
    "AFFAIRS" -> "办事"
    else -> "系统"
}

/**
 * 方案 D 服务广场：搜索 → 分类 → PINNED 置顶 → 分组模块列表。
 * [onNavigate] 接受路由键：页面 id 或 "url:https://..."。
 */
@Composable
fun ServicesScreen(
    state: PersistedState,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("全部功能") }
    val all = remember(state.grades.size, state.exams.size, state.courses.size, state.friends.size, state.parcels, state.todos, state.countdowns) {
        buildServiceEntries(state)
    }
    val filtered = all.filter { entry ->
        val matchCategory = category == "全部功能" || categoryOf(entry.group) == category
        val q = query.trim()
        matchCategory && (q.isEmpty() || entry.title.contains(q, ignoreCase = true) || entry.subtitle.contains(q, ignoreCase = true))
    }
    val pinnedKeys = listOf("classroom", "library", "parcels", "ujing", "xxt")
    val pinned = pinnedKeys.mapNotNull { key -> all.firstOrNull { it.key == key } }

    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        // 顶栏
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(QmD.paper())
                .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onBack,
                    shape = RoundedCornerShape(11.dp),
                    color = QmD.card(),
                    border = BorderStroke(1.dp, QmD.border()),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = QmD.ink(), modifier = Modifier.size(17.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text("全部服务", color = QmD.ink(), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
                Spacer(Modifier.weight(1f))
                Text(
                    "${all.size} MODULES",
                    color = QmD.sub(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = QmMono,
                    letterSpacing = 0.8.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
            // 搜索框
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = QmD.card(),
                border = BorderStroke(1.dp, QmD.border()),
                modifier = Modifier.fillMaxWidth().height(44.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = QmD.sub(), modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text("搜索课程、功能、服务…", color = QmD.faint(), fontSize = 12.5.sp)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it.take(40) },
                            singleLine = true,
                            textStyle = TextStyle(color = QmD.ink(), fontSize = 13.sp),
                            cursorBrush = SolidColor(QmD.accent()),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Text(
                            "清除",
                            color = QmD.accent(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { query = "" }.padding(4.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            // 分类胶囊
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(SERVICE_CATEGORIES) { cat ->
                    val selected = category == cat
                    Surface(
                        onClick = { category = cat },
                        shape = RoundedCornerShape(9.dp),
                        color = if (selected) QmD.ink() else QmD.card(),
                        border = if (selected) null else BorderStroke(1.dp, QmD.border()),
                    ) {
                        Text(
                            "# $cat",
                            color = if (selected) QmD.card() else QmD.sub(),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = QmMono,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (query.isBlank() && category == "全部功能") {
                item(key = "pinned") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = QmD.card(),
                        border = BorderStroke(1.dp, QmD.border()),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "PINNED · ${pinned.size} 项置顶",
                                    color = QmD.sub(),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = QmMono,
                                    letterSpacing = 1.sp,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    "+ 自定义",
                                    color = QmD.accent(),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = QmMono,
                                    modifier = Modifier.clickable { onNavigate("mine") }.padding(4.dp),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                pinned.forEach { entry ->
                                    Column(
                                        modifier = Modifier.weight(1f).clickable { onNavigate(entry.key) },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(15.dp),
                                            color = QmD.paper(),
                                            border = BorderStroke(1.dp, QmD.border()),
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(entry.icon, contentDescription = entry.title, tint = QmD.ink(), modifier = Modifier.size(21.dp))
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            entry.title,
                                            color = QmD.ink(),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = QmD.faint(), modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("没有找到相关服务", color = QmD.ink(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("换个关键词或切换分类试试", color = QmD.sub(), fontSize = 11.5.sp)
                    }
                }
            }

            SERVICE_GROUPS.forEach { (groupKey, groupName) ->
                val entries = filtered.filter { it.group == groupKey }
                if (entries.isNotEmpty()) {
                    item(key = "group_$groupKey") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = QmD.card(),
                            border = BorderStroke(1.dp, QmD.border()),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        groupKey,
                                        color = QmD.accent(),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = QmMono,
                                        letterSpacing = 1.sp,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(groupName, color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        "${entries.size} 项",
                                        color = QmD.sub(),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = QmMono,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                entries.chunked(2).forEachIndexed { index, rowEntries ->
                                    if (index > 0) {
                                        Box(Modifier.fillMaxWidth().height(1.dp).background(QmD.borderSoft()))
                                    }
                                    Row(Modifier.fillMaxWidth()) {
                                        rowEntries.forEach { entry ->
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable {
                                                        if (entry.key.startsWith("url:")) {
                                                            runCatching { uriHandler.openUri(entry.key.removePrefix("url:")) }
                                                        } else {
                                                            onNavigate(entry.key)
                                                        }
                                                    }
                                                    .padding(vertical = 10.dp, horizontal = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(entry.icon, contentDescription = null, tint = QmD.ink(), modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(7.dp))
                                                Text(
                                                    entry.title,
                                                    color = QmD.ink(),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                if (entry.status.isNotBlank()) {
                                                    Text(
                                                        entry.status,
                                                        color = QmD.faint(),
                                                        fontSize = 9.sp,
                                                        fontFamily = QmMono,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(start = 4.dp),
                                                    )
                                                }
                                            }
                                        }
                                        if (rowEntries.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
