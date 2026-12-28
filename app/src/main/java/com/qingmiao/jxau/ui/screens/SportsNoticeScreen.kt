package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.AppSettings
import com.qingmiao.jxau.data.JwcNotice
import com.qingmiao.jxau.data.JwcNoticeDetail
import com.qingmiao.jxau.data.SportsColumn
import com.qingmiao.jxau.data.SportsNoticeApi
import com.qingmiao.jxau.data.SportsNoticeStore
import com.qingmiao.jxau.data.SportsSubscriptionEngine
import com.qingmiao.jxau.data.scheduleSportsSubscription
import com.qingmiao.jxau.ui.components.EmptyState
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SportsNoticeScreen(
    settings: AppSettings,
    onToggleSportAlert: (Boolean) -> Unit,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    initialNoticeId: String? = null,
) {
    val ctx = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val store = remember { SportsNoticeStore(ctx) }
    val api = remember { SportsNoticeApi() }
    val scope = rememberCoroutineScope()

    var notices by remember { mutableStateOf<List<JwcNotice>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var lastSyncText by remember { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("全部") }
    var onlyUnread by rememberSaveable { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<JwcNotice?>(null) }
    var autoOpenedNoticeId by rememberSaveable { mutableStateOf("") }
    var detailRetry by remember { mutableStateOf(0) }

    var subscribeEnabled by remember { mutableStateOf(store.subscribeEnabled) }
    var notifyAll by remember { mutableStateOf(store.notifyAll) }
    var keywords by remember { mutableStateOf(store.keywords()) }

    fun refreshLastSync() {
        val ts = store.lastSyncAt()
        lastSyncText = if (ts <= 0L) "尚未联网同步" else "上次同步 " + SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(ts))
    }

    fun refresh(manual: Boolean) {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            try {
                val fetched = withContext(Dispatchers.IO) {
                    val list = api.fetchNotices()
                    if (list.isEmpty()) throw IllegalStateException("官网暂未返回通知数据")
                    store.ingest(list)
                    store.recordSync()
                    list
                }
                notices = store.cached()
                refreshLastSync()
                if (manual) onNotify("体育部通知已更新，共 ${fetched.size} 条")
            } catch (e: CancellationException) {
                loading = false
                throw e
            } catch (e: Exception) {
                notices = store.cached()
                refreshLastSync()
                if (notices.isEmpty() || manual) {
                    error = "体育部官网暂时连不上：${e.message ?: "网络超时"}，请稍后再试"
                }
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        notices = store.cached()
        refreshLastSync()
        if (notices.isEmpty()) refresh(manual = false)
    }

    LaunchedEffect(initialNoticeId, notices) {
        if (!initialNoticeId.isNullOrBlank() && autoOpenedNoticeId != initialNoticeId) {
            val found = notices.firstOrNull { it.id == initialNoticeId }
            if (found != null) {
                store.markRead(found.id, true)
                notices = store.cached()
                selected = found.copy(read = true)
                autoOpenedNoticeId = initialNoticeId
            }
        }
    }

    val detailState = produceState<Pair<JwcNoticeDetail?, Boolean>>(Pair(null, false), selected?.url, detailRetry) {
        val n = selected
        if (n == null) {
            value = Pair(null, false)
        } else {
            value = Pair(null, false)
            val cached = withContext(Dispatchers.IO) { runCatching { store.detailCache(n.url) }.getOrNull() }
            if (cached != null) {
                value = Pair(cached, false)
            } else {
                val fetched = runCatching {
                    withContext(Dispatchers.IO) { api.fetchDetail(n.url) }
                }.getOrNull()
                if (fetched != null) {
                    withContext(Dispatchers.IO) { runCatching { store.saveDetail(n.url, fetched) } }
                    value = Pair(fetched, false)
                } else {
                    value = Pair(null, true)
                }
            }
        }
    }
    val detail by detailState

    Box(Modifier.fillMaxSize().background(QmD.paper())) {
        Column(Modifier.fillMaxSize()) {
            PageHero(
                title = "体育部 · 体测与赛事",
                subtitle = "军事体育部官方栏目 · 体测/竞赛/场馆通知",
                onBack = onBack,
                trailing = {
                    HeroIconButton(Icons.Rounded.Refresh, "刷新", onClick = { refresh(true) }, enabled = !loading)
                    Spacer(Modifier.width(6.dp))
                    HeroIconButton(Icons.Rounded.Settings, "订阅设置", onClick = { showSettings = true })
                    Spacer(Modifier.width(6.dp))
                    HeroIconButton(Icons.Rounded.OpenInBrowser, "体育部官网", onClick = {
                        runCatching { uriHandler.openUri("https://junti.jxau.edu.cn/") }
                            .onFailure { onNotify("无法打开浏览器") }
                    })
                },
            )

            val categories = remember { listOf("全部") + SportsColumn.DEFAULT_COLUMNS.map { it.label } }
            val filtered = remember(notices, selectedCategory, onlyUnread, query) {
                val q = query.trim()
                notices.filter { n ->
                    (selectedCategory == "全部" || n.category == selectedCategory) &&
                        (!onlyUnread || !n.read) &&
                        (q.isEmpty() || n.title.contains(q, ignoreCase = true) || n.category.contains(q, ignoreCase = true))
                }
            }
            val unreadCount = notices.count { !it.read }
            val chipColors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = QmD.accent(),
                selectedLabelColor = QmD.card(),
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "sub_banner") {
                    QmCard(contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Campaign, contentDescription = null, tint = QmD.accent())
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            if (subscribeEnabled) "体育通知订阅：已开启" else "体育通知订阅：未开启",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = QmD.ink(),
                                        )
                                        Text(
                                            "订阅关键词 ${keywords.size} 个${if (notifyAll) " · 不限关键词推送" else ""}",
                                            fontSize = 12.sp,
                                            color = QmD.sub(),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                TextButton(onClick = { showSettings = true }) { Text("设置", fontSize = 13.sp) }
                            }
                            HorizontalDivider(color = QmD.border())
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("开启体育通知订阅", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = QmD.ink())
                                    Text("约每 3 小时后台检查一次新通知", fontSize = 11.sp, color = QmD.sub())
                                }
                                Switch(
                                    checked = subscribeEnabled,
                                    onCheckedChange = { on ->
                                        store.subscribeEnabled = on
                                        subscribeEnabled = on
                                        scheduleSportsSubscription(ctx)
                                        if (on) {
                                            onToggleSportAlert(true)
                                            onNotify("首次开启只记录当前基线，之后新发布的体育/体测通知才会推送")
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                if (loading) {
                    item(key = "loading") {
                        QmCard(contentPadding = PaddingValues(14.dp)) {
                            Column {
                                LinearProgressIndicator(Modifier.fillMaxWidth(), color = QmD.accent())
                                Spacer(Modifier.height(8.dp))
                                Text("正在抓取体育部体测、竞赛与场馆栏目…", fontSize = 12.sp, color = QmD.sub())
                            }
                        }
                    }
                }

                if (error != null) {
                    item(key = "error") {
                        QmCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(error!!, color = QmD.warn(), fontSize = 13.sp, lineHeight = 19.sp)
                                OutlinedButton(onClick = { refresh(true) }) { Text("重试") }
                            }
                        }
                    }
                }

                item(key = "search") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("搜索标题或栏目（如：体测、免测、竞赛）") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "清空") }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                    )
                }

                item(key = "category_chips") {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat, maxLines = 1) },
                                colors = chipColors,
                            )
                        }
                    }
                }

                item(key = "unread_row") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = onlyUnread,
                            onClick = { onlyUnread = !onlyUnread },
                            label = { Text("只看未读") },
                            colors = chipColors,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("未读 $unreadCount 条", fontSize = 12.sp, color = QmD.sub())
                        Spacer(Modifier.weight(1f))
                        if (unreadCount > 0) {
                            TextButton(onClick = {
                                store.markAllRead()
                                notices = store.cached()
                            }) { Text("全部标为已读", fontSize = 13.sp) }
                        }
                    }
                }

                item(key = "list_header") {
                    SectionHeader(title = "栏目通知", subtitle = lastSyncText)
                }

                if (filtered.isEmpty() && !loading) {
                    item(key = "empty") {
                        EmptyState(
                            icon = Icons.Rounded.Campaign,
                            title = if (notices.isEmpty()) "暂无体育部通知缓存" else "没有匹配的通知",
                            description = if (notices.isEmpty()) "点击右上角刷新，拉取体育部体测、赛事与场馆通知" else "换个栏目、筛选条件或搜索词试试",
                            actionLabel = if (notices.isEmpty()) "立即同步" else null,
                            onAction = if (notices.isEmpty()) ({ refresh(true) }) else null,
                        )
                    }
                }

                items(filtered, key = { it.id }) { n ->
                    QmCard(
                        onClick = {
                            store.markRead(n.id, true)
                            notices = store.cached()
                            selected = n.copy(read = true)
                        },
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (!n.read) {
                                        Box(Modifier.size(8.dp).background(QmD.accent(), CircleShape))
                                        Pill("新", QmD.accent(), QmD.card(), fontSize = 10)
                                    }
                                    Pill(n.category.ifBlank { "体育部" }, QmD.accentBg(), QmD.accent(), fontSize = 10)
                                    Text(n.publishedAt, fontSize = 12.sp, color = QmD.sub())
                                }
                                Text(
                                    n.title,
                                    fontSize = 15.sp,
                                    fontWeight = if (n.read) FontWeight.Normal else FontWeight.Bold,
                                    color = if (n.read) QmD.sub() else QmD.ink(),
                                    lineHeight = 21.sp,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "查看详情",
                                tint = QmD.sub(),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        val currentSelected = selected
        if (currentSelected != null) {
            val currentRead = notices.firstOrNull { it.id == currentSelected.id }?.read ?: currentSelected.read
            AlertDialog(
                onDismissRequest = { selected = null },
                title = {
                    Text(currentSelected.title, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 23.sp)
                },
                text = {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            "${currentSelected.category} · ${currentSelected.publishedAt}",
                            fontSize = 12.sp,
                            color = QmD.sub(),
                        )
                        HorizontalDivider(color = QmD.border())

                        if (detail.first == null && !detail.second) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                LinearProgressIndicator(Modifier.fillMaxWidth(), color = QmD.accent())
                                Text("正在加载通知正文…", fontSize = 13.sp, color = QmD.sub())
                            }
                        }

                        if (detail.second && detail.first == null) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("详情加载失败，可点下方在浏览器查看", fontSize = 14.sp, color = QmD.warn())
                                OutlinedButton(onClick = { detailRetry++ }) { Text("重试") }
                            }
                        }

                        val d = detail.first
                        if (d != null) {
                            Text(
                                text = d.content.ifBlank { "网页正文暂未解析出来，可点击下方按钮在浏览器查看原文" },
                                fontSize = 14.sp,
                                color = QmD.ink(),
                                lineHeight = 22.sp,
                            )
                            if (d.attachments.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "附件（${d.attachments.size}）",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = QmD.ink(),
                                )
                                d.attachments.forEach { att ->
                                    OutlinedButton(
                                        onClick = {
                                            runCatching { uriHandler.openUri(att.url) }
                                                .onFailure { onNotify("无法打开该附件") }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(att.name, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                runCatching { uriHandler.openUri(currentSelected.url) }
                                    .onFailure { onNotify("无法打开浏览器") }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("在浏览器查看原文", fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(currentSelected.url))
                                onNotify("链接已复制")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("复制链接", fontSize = 13.sp)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { selected = null }) { Text("关闭") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        val nextRead = !currentRead
                        store.markRead(currentSelected.id, nextRead)
                        notices = store.cached()
                        selected = currentSelected.copy(read = nextRead)
                    }) {
                        Text(if (currentRead) "标为未读" else "标为已读")
                    }
                },
            )
        }

        if (showSettings) {
            var kwInput by remember { mutableStateOf(store.keywords().joinToString("\n")) }
            val inputKeywords = remember(kwInput) {
                kwInput.split(Regex("[\\n,，、;；]+")).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            }
            val recommended = remember { SportsSubscriptionEngine.RECOMMENDED_POOL.distinct().take(16) }
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("体育部订阅设置", fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("接收全部体育部新通知（不限关键词）", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = QmD.ink())
                                Text("开启后不按关键词过滤，新发布通知全部参与推送", fontSize = 11.sp, color = QmD.sub())
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = notifyAll,
                                onCheckedChange = {
                                    notifyAll = it
                                    store.notifyAll = it
                                },
                            )
                        }

                        HorizontalDivider(color = QmD.border())
                        Text("订阅关键词（每行一个或用逗号分隔）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                        OutlinedTextField(
                            value = kwInput,
                            onValueChange = { kwInput = it },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                            maxLines = 6,
                            placeholder = { Text("例如：体测、免测、运动会") },
                            shape = RoundedCornerShape(12.dp),
                        )

                        Text("推荐关键词（点击追加，避免重复）", fontSize = 12.sp, color = QmD.sub())
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            recommended.chunked(3).forEach { rowKws ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    rowKws.forEach { kw ->
                                        FilterChip(
                                            selected = kw in inputKeywords,
                                            onClick = {
                                                if (kw !in inputKeywords && inputKeywords.size < 30) {
                                                    kwInput = (inputKeywords + kw).joinToString("\n")
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            label = { Text(kw, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        )
                                    }
                                    repeat(3 - rowKws.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = QmD.border())
                        Text(
                            "另可在『我的→提醒设置→体育部/体测通知』控制系统通知总开关（当前 sport 开关：${if ("sport" in settings.alertKinds) "开" else "关"}）",
                            fontSize = 12.sp,
                            color = QmD.sub(),
                            lineHeight = 18.sp,
                        )
                        if ("sport" !in settings.alertKinds) {
                            OutlinedButton(
                                onClick = { onToggleSportAlert(true) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("同时开启 sport 系统通知提醒", fontSize = 13.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val list = kwInput.split(Regex("[\\n,，、;；]+"))
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                            .take(30)
                        store.saveKeywords(list)
                        keywords = store.keywords()
                        onNotify("体育订阅设置已保存")
                        showSettings = false
                    }) { Text("保存订阅设置") }
                },
                dismissButton = {
                    TextButton(onClick = { showSettings = false }) { Text("取消") }
                },
            )
        }
    }
}
