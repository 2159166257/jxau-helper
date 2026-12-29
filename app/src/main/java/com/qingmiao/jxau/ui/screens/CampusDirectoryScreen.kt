package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.CampusGuide
import com.qingmiao.jxau.data.CampusMap
import com.qingmiao.jxau.data.GuideEntry
import com.qingmiao.jxau.data.MapSpot
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono

/**
 * 校园黄页与办事指南 + 离线校园地图（同一页面双 Tab）：
 * - 黄页/指南全部内置离线可查，入口链接跳转学校官方站点，具体以学校最新通知为准。
 * - 地图为示意图（非精确导航/测绘），坐标仅用于快速辨认相对区域。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampusDirectoryScreen(
    initialTab: Int = 0,
    initialQuery: String = "",
    onBack: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    val uriHandler = LocalUriHandler.current
    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = if (tab == 0) "校园黄页 · 办事指南" else "校园地图（离线示意）",
            subtitle = "黄页/办事流程离线可查 · 地图为示意图非精确测绘",
            onBack = onBack,
        )
        TabRow(selectedTabIndex = tab, containerColor = QmD.paper(), contentColor = QmD.accent()) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("黄页与办事指南") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("校园地图") })
        }
        if (tab == 0) GuideTab(initialQuery, uriHandler::openUri)
        else MapTab(uriHandler::openUri)
    }
}

@Composable
private fun GuideTab(initialQuery: String, openUrl: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var category by rememberSaveable { mutableStateOf("全部") }
    var expandedId by rememberSaveable { mutableStateOf("") }
    val all = remember { CampusGuide.all() }
    val filtered = remember(query, category) {
        val base = if (category == "全部") all else all.filter { it.category == category }
        val q = query.trim().lowercase()
        if (q.isBlank()) base else base.filter { e ->
            "${e.title} ${e.category} ${e.summary} ${e.keywords} ${e.location}".lowercase().contains(q)
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it.take(30) },
            label = { Text("搜索事项（如：成绩单 / 医保 / 图书馆）") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "清空") } },
            singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            CampusGuide.CATEGORIES.forEach { cat ->
                Surface(
                    onClick = { category = cat }, shape = RoundedCornerShape(50),
                    color = if (cat == category) QmD.accent() else QmD.card(),
                    contentColor = if (cat == category) Color.White else QmD.sub(),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (cat == category) QmD.accent() else QmD.border()),
                ) { Text(cat, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("共 ${filtered.size} 条 · 链接直达学校官网，具体以最新官方通知为准", color = QmD.sub(), fontSize = 10.5.sp, modifier = Modifier.padding(bottom = 6.dp))
        filtered.forEach { entry ->
            GuideCard(entry, expanded = expandedId == entry.id, onToggle = { expandedId = if (expandedId == entry.id) "" else entry.id }, openUrl = openUrl)
            Spacer(Modifier.height(8.dp))
        }
        if (filtered.isEmpty()) {
            Text("没有找到相关事项，换个关键词试试（如「在读证明」「奖助学金」「校历」）。", color = QmD.sub(), fontSize = 12.sp, modifier = Modifier.padding(vertical = 24.dp))
        }
        Text("官方常用入口：融合门户 portal.jxau.edu.cn · 教务处 jwc.jxau.edu.cn · 学生资助 zizhu.jxau.edu.cn · 就业网 jxndjy.jxau.edu.cn", color = QmD.faint(), fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp, bottom = 30.dp))
    }
}

@Composable
private fun GuideCard(entry: GuideEntry, expanded: Boolean, onToggle: () -> Unit, openUrl: (String) -> Unit) {
    QmCard(Modifier.fillMaxWidth().clickable(onClick = onToggle)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(entry.title, color = QmD.ink(), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(entry.summary, color = QmD.sub(), fontSize = 11.sp, lineHeight = 16.sp, maxLines = if (expanded) 4 else 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(6.dp))
                Pill(entry.category, QmD.accentBg(), QmD.accent(), fontSize = 9)
            }
            if (expanded) {
                Spacer(Modifier.height(10.dp))
                Text("办理步骤（仅供参考）", color = QmD.ink(), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                entry.steps.forEachIndexed { i, step ->
                    Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.Top) {
                        Text("${i + 1}.", color = QmD.accent(), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp))
                        Text(step, color = QmD.sub(), fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
                    }
                }
                if (entry.location.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text("地点 / 渠道：${entry.location}", color = QmD.sub(), fontSize = 10.5.sp)
                }
                if (entry.url.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { runCatching { openUrl(entry.url) } }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(40.dp)) {
                        Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("打开官方入口", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MapTab(openUrl: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("全部") }
    var selectedId by rememberSaveable { mutableStateOf("bldg2") }
    val spots = remember(query, category) { CampusMap.search(query, category) }
    val selected = remember(selectedId) { CampusMap.SPOTS.firstOrNull { it.id == selectedId } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp)) {
        Surface(shape = RoundedCornerShape(12.dp), color = QmD.accentBg(), modifier = Modifier.fillMaxWidth()) {
            Text("地图为离线示意图（非精确坐标/非导航），仅帮助辨认校区、教学楼、食堂、图书馆、宿舍等大致相对位置。", color = QmD.sub(), fontSize = 10.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(10.dp))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it.take(24) },
            label = { Text("搜索地点（如：二教 / 图书馆 / 食堂 / 快递）") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            CampusMap.CATEGORIES.forEach { cat ->
                Surface(
                    onClick = { category = cat }, shape = RoundedCornerShape(50),
                    color = if (cat == category) QmD.accent() else QmD.card(),
                    contentColor = if (cat == category) Color.White else QmD.sub(),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (cat == category) QmD.accent() else QmD.border()),
                ) { Text(cat, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
            }
        }
        Spacer(Modifier.height(10.dp))
        // 示意地图：北区在上、南区在下、东区在右。
        Surface(shape = RoundedCornerShape(18.dp), color = QmD.card(), border = androidx.compose.foundation.BorderStroke(1.dp, QmD.border()), modifier = Modifier.fillMaxWidth().height(390.dp)) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(10.dp)) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("北区", color = QmD.faint(), fontSize = 9.sp, fontFamily = QmMono)
                        Text("东区 →", color = QmD.faint(), fontSize = 9.sp, fontFamily = QmMono)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("南区", color = QmD.faint(), fontSize = 9.sp, fontFamily = QmMono)
                        Text("示意图 · 非测绘", color = QmD.faint(), fontSize = 9.sp, fontFamily = QmMono)
                    }
                }
                val w = maxWidth
                val h = maxHeight
                spots.forEach { spot ->
                    val isSelected = spot.id == selectedId
                    Box(
                        modifier = Modifier
                            .offset(x = (w - 34.dp) * spot.x.coerceIn(0f, 1f), y = (h - 62.dp) * spot.y.coerceIn(0f, 1f))
                            .size(if (isSelected) 34.dp else 26.dp)
                            .background(
                                when (spot.category) {
                                    "教学" -> QmD.accent()
                                    "生活" -> Color(0xFFC77C1A)
                                    "运动" -> Color(0xFF2B8A9A)
                                    "服务" -> Color(0xFF7A5BC7)
                                    else -> Color(0xFF8C7B6B)
                                },
                                CircleShape,
                            )
                            .border(2.dp, if (isSelected) QmD.ink() else Color.White, CircleShape)
                            .clickable { selectedId = spot.id; if (spot.id !in spots.map { it.id }) category = "全部"; if (query.isNotBlank() && spot.id !in spots.map { it.id }) query = "" },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) Icon(Icons.Rounded.LocationOn, spot.name, tint = Color.White, modifier = Modifier.size(18.dp))
                        else Text(spot.name.take(1), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        selected?.let { spot ->
            Spacer(Modifier.height(10.dp))
            QmCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocationOn, null, tint = QmD.accent(), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(spot.name, color = QmD.ink(), fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Pill(spot.category, QmD.accentBg(), QmD.accent(), fontSize = 9)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(spot.note, color = QmD.sub(), fontSize = 11.5.sp, lineHeight = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { openUrl(CampusGuide.PORTAL) }, shape = RoundedCornerShape(11.dp), modifier = Modifier.weight(1f).height(38.dp)) { Text("融合门户", fontSize = 11.sp) }
                        OutlinedButton(onClick = { openUrl(CampusGuide.JWC) }, shape = RoundedCornerShape(11.dp), modifier = Modifier.weight(1f).height(38.dp)) { Text("教务处", fontSize = 11.sp) }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("校园地点（${spots.size}）", color = QmD.ink(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        spots.forEach { spot ->
            Surface(
                onClick = { selectedId = spot.id }, shape = RoundedCornerShape(12.dp),
                color = if (spot.id == selectedId) QmD.accentBg() else QmD.card(),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (spot.id == selectedId) QmD.accent() else QmD.border()),
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(spot.name, color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(spot.category, color = QmD.sub(), fontSize = 10.sp, fontFamily = QmMono)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.ChevronRight, null, tint = QmD.faint(), modifier = Modifier.size(16.dp))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
