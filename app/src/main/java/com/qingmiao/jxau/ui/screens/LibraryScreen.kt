package com.qingmiao.jxau.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.LibraryApi
import com.qingmiao.jxau.data.LibraryBook
import com.qingmiao.jxau.data.LibraryBookDetail
import com.qingmiao.jxau.data.LibraryBookQuery
import com.qingmiao.jxau.data.LibraryBorrowStore
import com.qingmiao.jxau.data.NotificationCenter
import com.qingmiao.jxau.data.LibraryFavoritesStore
import com.qingmiao.jxau.data.LibraryHolding
import com.qingmiao.jxau.data.LibraryLogic
import com.qingmiao.jxau.data.TodoItem
import com.qingmiao.jxau.ui.components.EmptyState
import com.qingmiao.jxau.ui.components.InfoRow
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 江西农业大学图书馆馆藏检索 + 找书助手（公开目录只读，无需登录）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onDismiss: () -> Unit,
    onAddTodo: (TodoItem) -> Unit,
    initialTab: Int = 0,
    settings: com.qingmiao.jxau.data.AppSettings = com.qingmiao.jxau.data.AppSettings(),
) {
    val s = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val api = remember { LibraryApi() }
    val favStore = remember { LibraryFavoritesStore(ctx) }

    var query by remember { mutableStateOf("") }
    var field by remember { mutableStateOf(LibraryBookQuery.FIELD_KEYWORD) }
    var tab by remember { mutableStateOf(initialTab) } // 0 检索 1 找书清单 2 个人借阅与到期提醒
    var searching by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var numFound by remember { mutableStateOf(0) }
    var page by remember { mutableStateOf(1) }
    var books by remember { mutableStateOf<List<LibraryBook>>(emptyList()) }
    var searchedQuery by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var searchedOnce by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf(favStore.load()) }

    var detail by remember { mutableStateOf<LibraryBookDetail?>(null) }
    var detailBook by remember { mutableStateOf<LibraryBook?>(null) }
    var detailLoading by remember { mutableStateOf(false) }
    var detailError by remember { mutableStateOf<String?>(null) }

    fun openDetail(book: LibraryBook) {
        detailBook = book
        detail = null
        detailError = null
        detailLoading = true
        scope.launch {
            runCatching { api.detail(book) }
                .onSuccess { detail = it }
                .onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    detailError = e.message?.take(120) ?: "馆藏位置加载失败"
                }
            detailLoading = false
        }
    }

    fun runSearch(targetPage: Int = 1, append: Boolean = false) {
        val q = query.trim()
        if (q.isEmpty()) {
            error = "请输入书名、作者、ISBN 或索书号"
            return
        }
        if (append) {
            if (loadingMore || searching) return
            loadingMore = true
        } else {
            searching = true
            page = 1
            numFound = 0
            books = emptyList()
            searchedOnce = true
            searchedQuery = q
        }
        error = null
        scope.launch {
            runCatching { api.search(q, field, targetPage, 20) }
                .onSuccess { r ->
                    numFound = r.numFound
                    page = targetPage
                    books = if (append) (books + r.books).distinctBy { it.recordId } else r.books
                }
                .onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    error = e.message?.take(120) ?: "检索失败，请稍后重试"
                }
            searching = false
            loadingMore = false
        }
    }

    fun toast(text: String) = Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()

    val activeDetailBook = detail?.book ?: detailBook

    Column(Modifier.fillMaxSize().background(s.background)) {
        PageHero(
            title = if (activeDetailBook != null) "书目详情与找书" else "图书馆检索",
            subtitle = if (activeDetailBook != null) "馆藏位置 · 索书号 · 一键生成找书待办" else "江农馆藏目录 · 实时在架与楼层位置",
            onBack = {
                if (activeDetailBook != null) {
                    detail = null
                    detailBook = null
                    detailError = null
                } else onDismiss()
            },
        )

        if (activeDetailBook != null) {
            val book = activeDetailBook
            val isFav = favorites.any { it.recordId == book.recordId }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    QmCard(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    book.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                IconButton(onClick = {
                                    val (next, added) = favStore.toggle(detail?.book ?: book)
                                    favorites = next
                                    toast(if (added) "已加入找书清单" else "已从找书清单移除")
                                }) {
                                    Icon(
                                        if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = if (isFav) "移出找书清单" else "加入找书清单",
                                        tint = if (isFav) s.primary else s.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Pill(book.docType, s.secondaryContainer, s.onSecondaryContainer)
                                val avail = detail?.onShelfCount ?: book.onShelfCount
                                val total = detail?.totalCount ?: book.totalCount
                                if (total > 0) {
                                    val ok = avail > 0
                                    Pill(
                                        if (ok) "在架 $avail/$total 册" else "已借出 $total 册",
                                        if (ok) s.primaryContainer else s.surfaceVariant,
                                        if (ok) s.onPrimaryContainer else s.onSurfaceVariant,
                                    )
                                } else {
                                    Pill("无纸本馆藏", s.surfaceVariant, s.onSurfaceVariant)
                                }
                            }
                            HorizontalDivider(color = s.outline.copy(alpha = 0.3f))
                            InfoRow("作者", book.author)
                            InfoRow("出版社", listOf(book.publisher, book.publishYear).filter { it.isNotBlank() }.joinToString(" · "))
                            InfoRow("索书号", book.callNos.joinToString("、").ifBlank { book.callNo })
                            InfoRow("ISBN", book.isbn)
                            InfoRow("出版信息", detail?.publisherInfo.orEmpty())
                            InfoRow("物理形态", detail?.physicalDesc.orEmpty())
                            if (detail != null) {
                                detail!!.subjects.takeIf { it.isNotEmpty() }?.let {
                                    InfoRow("主题词", it.take(6).joinToString("；"))
                                }
                            }
                            if (book.summary.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text("内容简介", style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant)
                                Text(book.summary.take(600), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant, lineHeight = 19.sp)
                            }
                            if (book.callNo.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.nativeClipboard.setPrimaryClip(android.content.ClipData.newPlainText("索书号", book.callNo))
                                        toast("索书号已复制：${book.callNo}")
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("复制索书号 ${book.callNo}")
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        "馆藏位置",
                        subtitle = "按当前所在书架位置汇总；标记「在架」才可当场借走",
                    )
                }

                when {
                    detailLoading -> item {
                        QmCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                                Text("正在查询各分馆实时在架状态…", style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
                            }
                        }
                    }
                    detailError != null -> item {
                        QmCard(Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(detailError ?: "加载失败", color = s.error, style = MaterialTheme.typography.bodyMedium)
                                OutlinedButton(onClick = { detailBook?.let(::openDetail) }, shape = RoundedCornerShape(12.dp)) {
                                    Text("重试馆藏查询")
                                }
                            }
                        }
                    }
                    detail == null -> Unit
                    detail!!.holdings.isEmpty() -> item {
                        QmCard(Modifier.fillMaxWidth()) {
                            Text(
                                "该书目记录暂无纸本馆藏复本（可能为电子书目、预编目或已被剔旧）。可在下方查看官方详情页确认。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = s.onSurfaceVariant,
                                lineHeight = 21.sp,
                            )
                        }
                    }
                    else -> {
                        val d = detail!!
                        if (d.locationSummaries.isNotEmpty()) {
                            item {
                                QmCard(Modifier.fillMaxWidth(), color = s.primaryContainer.copy(alpha = 0.35f)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("去哪个馆找书？", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        d.locationSummaries.forEach { sum ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.LocationOn, null, Modifier.size(18.dp), tint = if (sum.available > 0) s.primary else s.onSurfaceVariant)
                                                Spacer(Modifier.width(6.dp))
                                                Text(sum.location, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                                Text(sum.note, style = MaterialTheme.typography.labelMedium, color = if (sum.available > 0) s.primary else s.onSurfaceVariant)
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            "找书三步：① 记住索书号 ${d.book.callNo.ifBlank { d.book.callNos.firstOrNull().orEmpty() }}（索书号贴在书脊下方标签）→ ② 到上面的馆室按书架标签找到分类号 → ③ 按斜杠后的数字递增顺序核对书脊。若架位显示「在架」但找不到，可能刚归架未上架或被读者暂放架旁。",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = s.onSurfaceVariant,
                                            lineHeight = 19.sp,
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            val firstHolding = d.holdings.firstOrNull { it.isAvailable } ?: d.holdings.firstOrNull()
                            Button(
                                onClick = {
                                    val targetHolding = firstHolding
                                    val where = targetHolding?.effectiveLocation.orEmpty()
                                    val due = targetHolding?.takeIf { !it.isAvailable }?.dueDate.orEmpty()
                                    val todo = TodoItem(
                                        title = LibraryLogic.buildFindTodoTitle(d.book, targetHolding).let {
                                            if (where.isNotBlank()) "$it（$where）" else it
                                        },
                                        category = LibraryLogic.buildFindTodoCategory(),
                                        dueDate = if (due.isNotBlank()) due else "",
                                    )
                                    onAddTodo(todo)
                                    toast("已加入待办，记得去 ${where.ifBlank { "图书馆" }} 找书")
                                },
                                enabled = d.holdings.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("生成找书待办（带索书号与馆室）", fontWeight = FontWeight.Medium)
                            }
                        }
                        items(d.holdings, key = { it.itemId.ifBlank { "${it.callNo}-${it.effectiveLocation}-${it.dueDate}-${d.holdings.indexOf(it)}" } }) { h ->
                            HoldingCard(h)
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = {
                            runCatching { uriHandler.openUri("${LibraryApi.DEFAULT_BASE_URL}/#/searchList/bookDetails/${book.recordId}") }
                                .onFailure { toast("无法打开浏览器") }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.OpenInBrowser, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("在官方图书馆页面打开此书")
                    }
                }
                item {
                    Text(
                        "数据来自江西农业大学图书馆官方 OPAC（mfindjxau.libsp.cn）。借阅规则、续借与预约请以图书馆官方规定为准。",
                        style = MaterialTheme.typography.labelSmall,
                        color = s.onSurfaceVariant,
                        lineHeight = 17.sp,
                    )
                }
            }
            return@Column
        }

        Column(Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = tab, containerColor = s.background) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("馆藏检索") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("找书清单 (${favorites.size})") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("我的借阅") })
            }

            when (tab) {
                0 -> Column(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it.take(60) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("书名、作者、ISBN 或索书号（如 O13）") },
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            trailingIcon = {
                                if (searching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { runSearch(1, false) }),
                        )
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LibraryBookQuery.FIELDS.forEach { (key, label) ->
                                FilterChip(
                                    selected = field == key,
                                    onClick = {
                                        if (field != key) {
                                            field = key
                                            if (query.isNotBlank()) runSearch(1, false)
                                        }
                                    },
                                    label = { Text(label) },
                                )
                            }
                            Button(
                                onClick = { runSearch(1, false) },
                                enabled = !searching,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                            ) { Text("搜索") }
                        }
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("试试：", style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
                            listOf("活着", "平凡的世界", "三体", "高等数学", "C程序设计").forEach { kw ->
                                AssistChip(
                                    onClick = { query = kw; runSearch(1, false) },
                                    label = { Text(kw) },
                                )
                            }
                        }
                    }

                    error?.let { msg ->
                        QmCard(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
                            color = s.errorContainer.copy(alpha = 0.45f),
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Text(msg, color = s.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    when {
                        !searchedOnce -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            EmptyState(
                                icon = Icons.Rounded.Search,
                                title = "查书、查在架、查书架位置",
                                description = "支持题名 / 作者 / 索书号检索。无需登录即可查询图书馆藏与在架册数。",
                            )
                        }
                        !searching && books.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            EmptyState(
                                icon = Icons.Rounded.Search,
                                title = "没有找到「$searchedQuery」",
                                description = "可尝试缩短关键词、去掉副标题或改用索书号检索。",
                            )
                        }
                        else -> LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text("共 $numFound 条书目 · 已显示 ${books.size} 条", style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { runSearch(1, false) }, enabled = !searching) {
                                        Icon(Icons.Rounded.Refresh, null, Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("刷新")
                                    }
                                }
                            }
                            items(books, key = { it.recordId }) { book ->
                                BookCard(book, isFavorite = favorites.any { it.recordId == book.recordId }, onClick = { openDetail(book) })
                            }
                            if (books.size < numFound) {
                                item {
                                    OutlinedButton(
                                        onClick = { runSearch(page + 1, append = true) },
                                        enabled = !loadingMore,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        if (loadingMore) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                        else Text("加载更多（剩余 ${numFound - books.size} 条）")
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(20.dp)) }
                        }
                    }
                }

                1 -> {
                    if (favorites.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            EmptyState(
                                icon = Icons.Rounded.BookmarkBorder,
                                title = "找书清单还是空的",
                                description = "在检索结果或书目详情中点右上角书签，把想借的书收进来，去图书馆按清单找书。",
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("收藏仅保存在本机（${favorites.size}/100）", style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { favStore.clear(); favorites = emptyList() }) { Text("清空") }
                                }
                            }
                            items(favorites, key = { it.recordId }) { book ->
                                BookCard(book, isFavorite = true, onClick = { openDetail(book) })
                            }
                        }
                    }
                }

                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        LibraryBorrowTabSection(
                            settings = settings,
                            onAddTodo = onAddTodo,
                            onNotify = { toast(it) },
                        )
                    }
                    item {
                        LibrarySeatTimerCard(onNotify = { toast(it) })
                    }
                    item {
                        QmCard(Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("查「我的借阅 / 到期时间」", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "馆藏目录（书在哪、有几本在架）无需登录即可查，所以做成了原生秒开页面。\n\n而「我的当前借阅、应还日期、续借、预约到书通知」属于读者个人账户数据，图书馆要求通过江西农业大学统一身份认证登录后查看。为保护账号安全，本 App 不收集、不代存图书馆密码，直接跳转学校官方统一认证页面查询。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = s.onSurfaceVariant,
                                    lineHeight = 22.sp,
                                )
                                Button(
                                    onClick = {
                                        runCatching { uriHandler.openUri(LibraryApi.UNIFIED_LOGIN_URL) }
                                            .onFailure { toast("无法打开统一认证页面") }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                ) { Text("跳转学校统一身份认证（官方页面）") }
                                OutlinedButton(
                                    onClick = {
                                        runCatching { uriHandler.openUri(LibraryApi.OFFICIAL_HOME_URL) }
                                            .onFailure { toast("无法打开官方图书馆页面") }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                ) { Text("打开图书馆官方移动端首页") }
                                Text(
                                    "提示：也可以在「融合门户」或官方公众号「江西农业大学图书馆」→「我的图书馆」查看借阅与续借。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = s.onSurfaceVariant,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryBorrowTabSection(
    settings: com.qingmiao.jxau.data.AppSettings,
    onAddTodo: (TodoItem) -> Unit,
    onNotify: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val store = remember { LibraryBorrowStore(ctx) }
    var tick by remember { mutableStateOf(0) }
    val records = remember(tick) { store.all() }
    val remindDays = remember(tick) { store.remindDaysBefore }
    LibraryBorrowPanel(
        records = records,
        remindDaysBefore = remindDays,
        onRemindDaysChange = { d -> store.remindDaysBefore = d; tick++ },
        onAddManual = { title, due ->
            store.upsert(com.qingmiao.jxau.data.LibraryBorrowRecord(id = "b_${System.currentTimeMillis()}", title = title, dueDate = due))
            tick++
        },
        onImportText = { text ->
            val res = store.importParsed(com.qingmiao.jxau.data.LibraryBorrowParser.parse(text))
            tick++
            res
        },
        onMarkReturned = { id, returned -> store.markReturned(id, returned); tick++ },
        onDelete = { id -> store.delete(id); tick++ },
        onAddTodo = onAddTodo,
        onNotify = { msg ->
            runCatching {
                val alerts = store.dueAlerts()
                if (alerts.isNotEmpty()) NotificationCenter(ctx).postAlerts(alerts, System.currentTimeMillis(), settings)
            }
            onNotify(msg)
        },
    )
}

@Composable
private fun BookCard(book: LibraryBook, isFavorite: Boolean, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    QmCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    book.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp,
                )
                if (isFavorite) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Rounded.Bookmark, "已收藏", tint = s.primary, modifier = Modifier.size(16.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (book.totalCount > 0) {
                    val ok = book.onShelfCount > 0
                    Pill(
                        if (ok) "在架 ${book.onShelfCount}/${book.totalCount} 册" else "借出中 (${book.totalCount}册)",
                        if (ok) s.primaryContainer else s.surfaceVariant,
                        if (ok) s.onPrimaryContainer else s.onSurfaceVariant,
                    )
                } else {
                    Pill("暂无纸本", s.surfaceVariant, s.onSurfaceVariant)
                }
                if (book.callNo.isNotBlank()) {
                    Text("索书号 ${book.callNo}", style = MaterialTheme.typography.labelSmall, color = s.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (book.author.isNotBlank()) {
                Text(book.author, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val meta = listOf(book.publisher, book.publishYear).filter { it.isNotBlank() }.joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(meta, style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HoldingCard(h: LibraryHolding) {
    val s = MaterialTheme.colorScheme
    QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(h.effectiveLocation, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Pill(
                    if (h.isAvailable) "在架可借" else (if (h.dueDate.isNotBlank()) "${h.dueDate} 应还" else "已借出"),
                    if (h.isAvailable) s.primaryContainer else s.surfaceVariant,
                    if (h.isAvailable) s.onPrimaryContainer else s.onSurfaceVariant,
                )
            }
            Text("索书号：${h.callNo.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall, color = s.onSurface, fontWeight = FontWeight.Medium)
            val locNote = when {
                h.currentLocationName.isNotBlank() && h.currentLocationName != h.locationName -> "原始馆室：${h.locationName}（当前暂调至 ${h.currentLocationName}）"
                else -> h.locationName
            }
            if (locNote.isNotBlank()) {
                Text(locNote, style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
            }
            if (h.itemPolicyName.isNotBlank()) {
                Text("借阅类型：${h.itemPolicyName}", style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
            }
        }
    }
}
