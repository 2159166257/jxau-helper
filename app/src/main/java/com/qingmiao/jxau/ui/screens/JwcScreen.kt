package com.qingmiao.jxau.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.AppSettings
import com.qingmiao.jxau.data.JwcNotice
import com.qingmiao.jxau.data.JwcNoticeApi
import com.qingmiao.jxau.data.JwcNoticeDetail
import com.qingmiao.jxau.data.JwcNoticeStore
import com.qingmiao.jxau.data.JwcSubscriptionEngine
import com.qingmiao.jxau.data.scheduleJwcSubscription
import com.qingmiao.jxau.ui.components.EmptyState
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun JwcScreen(
    settings: AppSettings,
    onToggleJwcAlert: (Boolean) -> Unit,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    initialNoticeId: String? = null,
) {
    val ctx = LocalContext.current
    val store = remember { JwcNoticeStore(ctx) }
    val api = remember { JwcNoticeApi() }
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
            val result = runCatching { withContext(Dispatchers.IO) { api.fetchNotices() } }
            result.onSuccess { fetched ->
                store.saveNotices(fetched)
                store.recordSync()
                notices = store.cached()
                refreshLastSync()
                if (manual) onNotify("教务处通知已更新，共 ${fetched.size} 条")
            }.onFailure { e ->
                notices = store.cached()
                refreshLastSync()
                if (notices.isEmpty() || manual) {
                    error = "教务处官网暂时连不上：${e.message ?: "网络超时"}，请稍后再试"
                }
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        notices = store.cached()
        refreshLastSync()
        val stale = System.currentTimeMillis() - store.lastSyncAt() > 20 * 60 * 1000L
        if (notices.isEmpty() || stale) refresh(manual = false)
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

    val detailState = produceState<Pair<JwcNoticeDetail?, Boolean>>(Pair(null, false), selected?.url) {
        val n = selected
        if (n == null) {
            value = Pair(null, false)
        } else {
            value = Pair(store.detailCache(n.url), true)
            if (value.first == null) {
                value = Pair(
                    runCatching { withContext(Dispatchers.IO) { api.fetchDetail(n.url) } }.onSuccess {
                        store.saveDetail(n.url, it)
                    }.getOrNull(),
                    false,
                )
            }
        }
    }
    val detail by detailState

    BackHandler(enabled = selected != null) { selected = null }

    val currentSelected = selected
    if (currentSelected != null) {
        Box(Modifier.fillMaxSize().background(QmD.paper())) {
            Column(Modifier.fillMaxSize()) {
                PageHero(
                    title = currentSelected.category.ifBlank { "通知详情" },
                    subtitle = currentSelected.publishedAt,
                    onBack = { selected = null },
                    trailing = {
                        HeroIconButton(Icons.Rounded.Share, "分享链接", onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, currentSelected.title)
                                putExtra(Intent.EXTRA_TEXT, "${currentSelected.title}\n${currentSelected.url}")
                            }
                            runCatching { ctx.startActivity(Intent.createChooser(send, "分享教务处通知")) }
                        })
                        HeroIconButton(Icons.Rounded.OpenInBrowser, "浏览器打开", onClick = {
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(currentSelected.url)))
                            }.onFailure { onNotify("无法打开浏览器") }
                        })
                    },
                )
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QmCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill(currentSelected.category, QmD.accentBg(), QmD.accent())
                                Text(currentSelected.publishedAt, fontSize = 12.sp, color = QmD.sub())
                            }
                            Text(currentSelected.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = QmD.ink(), lineHeight = 26.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    val nextRead = !store.cached().firstOrNull { it.id == currentSelected.id }.let { it?.read ?: true }
                                    store.markRead(currentSelected.id, nextRead)
                                    notices = store.cached()
                                    selected = currentSelected.copy(read = nextRead)
                                }) { Text(if (currentSelected.read) "标为未读" else "标为已读") }
                            }
                        }
                    }

                    if (detail.second) {
                        QmCard {
                            Column {
                                LinearProgressIndicator(Modifier.fillMaxWidth(), color = QmD.accent())
                                Spacer(Modifier.height(10.dp))
                                Text("正在加载教务处官网正文…", color = QmD.sub(), fontSize = 13.sp)
                            }
                        }
                    }

                    val d = detail.first
                    if (d != null) {
                        QmCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("正文", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                                Text(
                                    d.content.ifBlank { "网页正文提取为空（可能是纯扫描图片通知），请点击下方按钮在浏览器查看完整原文。" },
                                    fontSize = 15.sp,
                                    color = QmD.ink(),
                                    lineHeight = 25.sp,
                                )
                            }
                        }
                        if (d.attachments.isNotEmpty()) {
                            QmCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("附件 (${d.attachments.size})", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                                    d.attachments.forEach { att ->
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(att.url)))
                                                }.onFailure { onNotify("无法下载该附件") }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(att.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(currentSelected.url)))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.width(18.dp).height(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("在浏览器打开教务处原网页")
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
        return
    }

    val categories = remember(notices) { listOf("全部") + notices.map { it.category }.filter { it.isNotBlank() }.distinct() }
    val filtered = remember(notices, selectedCategory, onlyUnread, query) {
        notices.filter { n ->
            (selectedCategory == "全部" || n.category == selectedCategory) &&
                (!onlyUnread || !n.read) &&
                (query.isBlank() || n.title.contains(query.trim(), ignoreCase = true))
        }
    }
    val unreadCount = notices.count { !it.read }

    Box(Modifier.fillMaxSize().background(QmD.paper())) {
        Column(Modifier.fillMaxSize()) {
            PageHero(
                title = "教务处通知",
                subtitle = "十栏目聚合 · $lastSyncText",
                onBack = onBack,
                trailing = {
                    HeroIconButton(Icons.Rounded.Check, "全部标为已读", onClick = {
                        store.markAllRead()
                        notices = store.cached()
                        onNotify("已全部标为已读")
                    }, enabled = unreadCount > 0)
                    HeroIconButton(Icons.Rounded.Settings, "订阅设置", onClick = { showSettings = true })
                    HeroIconButton(Icons.Rounded.Refresh, "刷新通知", onClick = { refresh(true) }, enabled = !loading)
                },
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "sub_banner") {
                    QmCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Campaign, contentDescription = null, tint = QmD.accent())
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    val effectiveOn = subscribeEnabled && "jwc" in settings.alertKinds
                                    Text(
                                        if (effectiveOn) "后台关键词订阅已开启" else "后台订阅未开启",
                                        fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = QmD.ink(),
                                    )
                                    Text(
                                        if (notifyAll) "推送全部新通知" else "关键词：${keywords.take(6).joinToString("、")}${if (keywords.size > 6) " 等" else ""}",
                                        fontSize = 12.sp, color = QmD.sub(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            TextButton(onClick = { showSettings = true }) { Text("设置") }
                        }
                    }
                }

                if (loading) {
                    item(key = "loading") {
                        QmCard(contentPadding = PaddingValues(14.dp)) {
                            Column {
                                LinearProgressIndicator(Modifier.fillMaxWidth(), color = QmD.accent())
                                Spacer(Modifier.height(8.dp))
                                Text("正在抓取教务处官网 10 个栏目最新通知…", fontSize = 12.sp, color = QmD.sub())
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
                        placeholder = { Text("搜索通知标题（如：四六级、选课、放假）") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "清空") }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                    )
                }

                item(key = "chips") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = onlyUnread,
                                onClick = { onlyUnread = !onlyUnread },
                                label = { Text(if (unreadCount > 0) "未读 $unreadCount" else "未读") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = QmD.accent(),
                                    selectedLabelColor = QmD.card(),
                                ),
                            )
                        }
                        items(categories) { cat ->
                            FilterChip(
                                selected = !onlyUnread && selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = QmD.accent(),
                                    selectedLabelColor = QmD.card(),
                                ),
                            )
                        }
                    }
                }

                if (filtered.isEmpty() && !loading) {
                    item(key = "empty") {
                        EmptyState(
                            icon = Icons.Rounded.Campaign,
                            title = if (notices.isEmpty()) "暂无教务处通知缓存" else "没有匹配的通知",
                            description = if (notices.isEmpty()) "点击右上角刷新，从教务处官网 10 个栏目拉取最新公告" else "换个栏目或关键词试试",
                            actionLabel = "立即同步",
                            onAction = { refresh(true) },
                        )
                    }
                }

                items(filtered, key = { it.id }) { n ->
                    QmCard(onClick = {
                        store.markRead(n.id, true)
                        notices = store.cached()
                        selected = n.copy(read = true)
                    }, contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!n.read) {
                                    Box(Modifier.width(8.dp).height(8.dp).background(QmD.accent(), RoundedCornerShape(4.dp)))
                                }
                                Pill(n.category, QmD.accentBg(), QmD.accent(), fontSize = 10)
                                Spacer(Modifier.weight(1f))
                                Text(n.publishedAt.take(10), fontSize = 12.sp, color = QmD.faint())
                            }
                            Text(
                                n.title,
                                fontSize = 15.sp,
                                fontWeight = if (n.read) FontWeight.Normal else FontWeight.SemiBold,
                                color = if (n.read) QmD.sub() else QmD.ink(),
                                lineHeight = 21.sp,
                            )
                        }
                    }
                }
            }
        }

        if (showSettings) {
            var newKw by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("教务处关键词订阅", fontWeight = FontWeight.Bold) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("后台定时检查", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("约每 3 小时联网检查一次教务处新通知", fontSize = 11.sp, color = QmD.sub())
                            }
                            Switch(
                                checked = subscribeEnabled && "jwc" in settings.alertKinds,
                                onCheckedChange = { on ->
                                    subscribeEnabled = on
                                    store.subscribeEnabled = on
                                    if ("jwc" !in settings.alertKinds || !on) {
                                        onToggleJwcAlert(on)
                                    }
                                    if (on) scheduleJwcSubscription(ctx)
                                },
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("推送全部新通知", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("开启后不过滤关键词，新公告全部提醒", fontSize = 11.sp, color = QmD.sub())
                            }
                            Switch(checked = notifyAll, onCheckedChange = {
                                notifyAll = it
                                store.notifyAll = it
                            })
                        }
                        HorizontalDivider()
                        Text("订阅关键词（点击移除）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                        if (keywords.isEmpty()) Text("尚未设置关键词", fontSize = 12.sp, color = QmD.sub())
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            keywords.chunked(4).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEach { kw ->
                                        Surface(
                                            onClick = {
                                                keywords = keywords.filterNot { it == kw }
                                                store.saveKeywords(keywords)
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = QmD.accentBg(),
                                        ) {
                                            Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(kw, fontSize = 12.sp, color = QmD.accent())
                                                Spacer(Modifier.width(2.dp))
                                                Icon(Icons.Rounded.Close, contentDescription = "移除", tint = QmD.accent(), modifier = Modifier.width(12.dp).height(12.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newKw,
                                onValueChange = { newKw = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                label = { Text("添加关键词") },
                            )
                            Button(onClick = {
                                val t = newKw.trim()
                                if (t.isNotEmpty() && t !in keywords && keywords.size < 30) {
                                    keywords = keywords + t
                                    store.saveKeywords(keywords)
                                    newKw = ""
                                }
                            }) { Text("添加") }
                        }
                        Text("推荐词库（点击添加）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                        val pool = (JwcSubscriptionEngine.RECOMMENDED_POOL + JwcSubscriptionEngine.DEFAULT_KEYWORDS).distinct().filter { it !in keywords }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            pool.chunked(4).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEach { kw ->
                                        OutlinedButton(
                                            onClick = {
                                                if (keywords.size < 30) {
                                                    keywords = keywords + kw
                                                    store.saveKeywords(keywords)
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        ) { Text("+ $kw", fontSize = 11.sp) }
                                    }
                                }
                            }
                        }
                        TextButton(onClick = {
                            keywords = JwcSubscriptionEngine.DEFAULT_KEYWORDS
                            store.saveKeywords(keywords)
                        }) { Text("恢复默认关键词") }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (subscribeEnabled) scheduleJwcSubscription(ctx)
                        showSettings = false
                    }) { Text("完成") }
                },
            )
        }
    }
}
