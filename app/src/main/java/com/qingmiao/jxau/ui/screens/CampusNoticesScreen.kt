package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.CampusNotice
import com.qingmiao.jxau.data.CampusNoticeDetail
import com.qingmiao.jxau.data.CampusNoticeFetcher
import com.qingmiao.jxau.data.CampusNoticeSources
import com.qingmiao.jxau.data.CampusNoticeStore
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 学生资助管理中心通知订阅（zizhu.jxau.edu.cn），
 * 顶部「官方入口」卡片补充就业网、国际交流处、档案馆等直达（就业网前端动态渲染，仅提供官网入口不抓取）。
 */
@Composable
fun CampusNoticesScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember { CampusNoticeStore(context) }
    var items by remember { mutableStateOf(store.items()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var detailId by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf<CampusNoticeDetail?>(null) }
    var detailLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    fun refresh() {
        if (loading) return
        loading = true; error = ""
        scope.launch {
            val fetched = withContext(Dispatchers.IO) { runCatching { CampusNoticeFetcher.fetchAll() }.getOrNull() }
            if (fetched != null && fetched.isNotEmpty()) {
                val readMap = store.items().associate { it.id to it.read }
                val merged = fetched.map { it.copy(read = readMap[it.id] ?: false) }
                store.save(merged)
                store.markAllSeen(merged.map { it.id }.toSet())
                items = merged
                error = ""
            } else {
                error = "暂时无法连接学生资助管理中心官网，请检查网络后重试（已保留本地缓存）"
            }
            loading = false
        }
    }
    LaunchedEffect(Unit) { if (items.isEmpty()) refresh() }

    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = "校园通知 · 学生资助",
            subtitle = "学生资助管理中心通知订阅 · 另附官方入口",
            onBack = onBack,
            trailing = {
                Surface(onClick = { refresh() }, shape = RoundedCornerShape(11.dp), color = QmD.accentBg(), contentColor = QmD.accent(), enabled = !loading) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Refresh, "刷新", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (loading) "刷新中" else "刷新", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
        )
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp)) {
            val last = store.lastSync()
            Text(
                if (last > 0) "上次同步：${SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(last))} · 每 3 小时后台轮询，首次只建基线不轰炸旧通知" else "尚未同步 · 首次同步只建基线，不推送旧通知",
                color = QmD.faint(), fontSize = 10.sp, lineHeight = 15.sp,
            )
            if (error.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Surface(shape = RoundedCornerShape(10.dp), color = QmD.dangerBg(), modifier = Modifier.fillMaxWidth()) {
                    Text(error, color = QmD.danger(), fontSize = 11.sp, modifier = Modifier.padding(9.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            // 官方直达入口
            QmCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("更多官方入口", color = QmD.ink(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    CampusNoticeSources.QUICK_LINKS.forEach { (name, url) ->
                        Surface(
                            onClick = { runCatching { uriHandler.openUri(url) } },
                            shape = RoundedCornerShape(10.dp), color = QmD.borderSoft(), modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp),
                        ) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(name, color = QmD.ink(), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(url.removePrefix("https://").removePrefix("http://").substringBefore('/'), color = QmD.faint(), fontSize = 9.sp, fontFamily = QmMono)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Rounded.OpenInNew, null, tint = QmD.faint(), modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Text("毕业生就业信息网（jxndjy.jxau.edu.cn）通知公告由前端动态渲染，暂只提供官网直达入口；学生资助管理中心通知为离线缓存+新增订阅。", color = QmD.faint(), fontSize = 9.5.sp, lineHeight = 14.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("学生资助通知（${items.size}）", color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Pill("zizhu.jxau.edu.cn", QmD.accentBg(), QmD.accent(), fontSize = 9)
            }
            Spacer(Modifier.height(6.dp))
            if (items.isEmpty() && !loading) {
                Text("点右上角「刷新」从学生资助管理中心官网获取通知（资助政策、奖助学金、助学贷款、勤工助学、公示公告）。", color = QmD.sub(), fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 20.dp))
            }
            items.forEach { notice ->
                NoticeRow(notice, open = detailId == notice.id, onToggle = {
                    if (detailId == notice.id) {
                        detailId = ""; detail = null
                    } else {
                        detailId = notice.id; detail = null; detailLoading = true
                        items = store.markRead(notice.id)
                        scope.launch {
                            val d = withContext(Dispatchers.IO) { runCatching { CampusNoticeFetcher.fetchDetail(notice.url) }.getOrNull() }
                            if (detailId == notice.id) {
                                detail = d
                                detailLoading = false
                            }
                        }
                    }
                })
                if (detailId == notice.id) {
                    QmCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            if (detailLoading) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = QmD.accent())
                                    Spacer(Modifier.width(8.dp))
                                    Text("正在加载正文...", color = QmD.sub(), fontSize = 11.sp)
                                }
                            } else if (detail == null) {
                                Text("正文加载失败，可点下方按钮在浏览器打开官网原文。", color = QmD.sub(), fontSize = 11.sp)
                            } else {
                                if (detail!!.content.isBlank()) Text("官网正文为图片或需脚本加载，请点下方按钮查看原文。", color = QmD.sub(), fontSize = 11.sp)
                                else Text(detail!!.content.take(3500), color = QmD.ink(), fontSize = 11.5.sp, lineHeight = 18.sp)
                                detail!!.attachments.forEach { att ->
                                    Surface(onClick = { runCatching { uriHandler.openUri(att.url) } }, shape = RoundedCornerShape(10.dp), color = QmD.borderSoft(), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                                        Row(Modifier.padding(horizontal = 9.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.AttachFile, null, tint = QmD.accent(), modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(att.name, color = QmD.accent(), fontSize = 10.5.sp, modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { runCatching { uriHandler.openUri(notice.url) } }, shape = RoundedCornerShape(11.dp), modifier = Modifier.fillMaxWidth().height(38.dp)) {
                                Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("在浏览器打开原文", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
            Text("提醒：在提醒开关中开启「学生资助通知」后，新发布的通知会本地提醒；首次同步只建立基线。内容来自学生资助管理中心官网公开页面，以官网原文为准。", color = QmD.faint(), fontSize = 9.5.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
        }
    }
}

@Composable
private fun NoticeRow(notice: CampusNotice, open: Boolean, onToggle: () -> Unit) {
    Surface(
        onClick = onToggle, shape = RoundedCornerShape(13.dp),
        color = QmD.card(), border = androidx.compose.foundation.BorderStroke(1.dp, if (open) QmD.accent() else QmD.border()),
        modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!notice.read) {
                    Box(Modifier.size(6.dp).background(QmD.accent(), RoundedCornerShape(50)))
                    Spacer(Modifier.width(5.dp))
                }
                Text(notice.title, color = QmD.ink(), fontSize = 12.5.sp, fontWeight = if (notice.read) FontWeight.Medium else FontWeight.Bold, modifier = Modifier.weight(1f), lineHeight = 17.sp)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(notice.category, QmD.accentBg(), QmD.accent(), fontSize = 9)
                Spacer(Modifier.width(7.dp))
                Text(notice.publishedAt.ifBlank { "日期见原文" }, color = QmD.faint(), fontSize = 9.5.sp, fontFamily = QmMono)
                Spacer(Modifier.weight(1f))
                Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = QmD.faint(), modifier = Modifier.size(16.dp))
            }
        }
    }
}
