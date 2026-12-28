package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.LibraryApi
import com.qingmiao.jxau.data.LibraryBorrowParser
import com.qingmiao.jxau.data.LibraryBorrowRecord
import com.qingmiao.jxau.data.LibraryBorrowStore
import com.qingmiao.jxau.data.LibrarySeatTimer
import com.qingmiao.jxau.data.NotificationCenter
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.TodoItem
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** 图书借阅到期提醒与座位暂离计时独立页。 */
@Composable
fun LibraryBorrowScreen(
    state: PersistedState,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    onAddTodo: (TodoItem) -> Unit,
) {
    val ctx = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val store = remember(ctx) { LibraryBorrowStore(ctx) }
    var tick by remember { mutableIntStateOf(0) }

    val records = remember(tick, store) { store.all() }
    val remindDaysBefore = remember(tick, store) { store.remindDaysBefore }

    fun pushDueAlerts() {
        runCatching {
            val alerts = store.dueAlerts()
            if (alerts.isNotEmpty()) {
                NotificationCenter(ctx).postAlerts(alerts, System.currentTimeMillis(), state.settings)
            }
        }
    }

    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero("图书借阅与座位计时", "到期提醒 · 粘贴导入 · 座位暂离计时", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                QmCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "官方借阅查询入口",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = QmD.ink(),
                            )
                        }
                        Text(
                            "图书馆个人账户数据需学校统一身份认证，本 App 不保存图书馆密码。请在官方页面登录后查询与续借。",
                            style = MaterialTheme.typography.bodySmall,
                            color = QmD.sub(),
                            lineHeight = 19.sp,
                        )
                        Button(
                            onClick = {
                                runCatching { uriHandler.openUri(LibraryApi.UNIFIED_LOGIN_URL) }
                                    .onFailure { onNotify("无法打开浏览器，请稍后再试") }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("打开官方统一认证查借阅/续借")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching { uriHandler.openUri(LibraryApi.OFFICIAL_HOME_URL) }
                                    .onFailure { onNotify("无法打开浏览器，请稍后再试") }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("打开图书馆 OPAC")
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = QmD.accentBg()) {
                            Text(
                                "在官方页面登录后长按复制借阅列表文字，回到下方点『粘贴导入』即可自动识别书名与应还日期",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = QmD.ink(),
                                lineHeight = 19.sp,
                            )
                        }
                    }
                }
            }

            item {
                LibraryBorrowPanel(
                    records = records,
                    remindDaysBefore = remindDaysBefore,
                    onRemindDaysChange = { days ->
                        store.remindDaysBefore = days
                        tick++
                    },
                    onAddManual = { title, dueDateIso ->
                        val cleanTitle = title.trim()
                        val cleanDue = DateUtils.parseDate(dueDateIso)?.toString() ?: dueDateIso.trim()
                        val id = "lb_${"${cleanTitle}::${cleanDue}".hashCode().toUInt().toString(16)}"
                        store.upsert(LibraryBorrowRecord(id = id, title = cleanTitle, dueDate = cleanDue))
                        tick++
                        pushDueAlerts()
                    },
                    onImportText = { text ->
                        val parsed = LibraryBorrowParser.parse(text)
                        val result = store.importParsed(parsed)
                        tick++
                        if (result.first + result.second > 0) pushDueAlerts()
                        result
                    },
                    onMarkReturned = { id, returned ->
                        store.markReturned(id, returned)
                        tick++
                    },
                    onDelete = { id ->
                        store.delete(id)
                        tick++
                    },
                    onAddTodo = onAddTodo,
                    onNotify = onNotify,
                )
            }

            item {
                LibrarySeatTimerCard(onNotify = onNotify)
            }

            item {
                QmCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = QmD.sub(), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "小贴士",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = QmD.ink(),
                            )
                        }
                        Text(
                            "图书馆借阅规则、续借次数与逾期费用以图书馆官方规定为准。本页借阅清单仅保存在本机用于到期提醒，实际在借与续借状态请以图书馆官方查询为准。",
                            style = MaterialTheme.typography.bodySmall,
                            color = QmD.sub(),
                            lineHeight = 19.sp,
                        )
                    }
                }
            }
        }
    }
}

/** 借阅清单与导入面板（纯 UI 受控组件，可嵌入其他页面的普通滚动容器）。 */
@Composable
fun LibraryBorrowPanel(
    records: List<LibraryBorrowRecord>,
    remindDaysBefore: Int,
    onRemindDaysChange: (Int) -> Unit,
    onAddManual: (String, String) -> Unit,
    onImportText: (String) -> Pair<Int, Int>,
    onMarkReturned: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onAddTodo: (TodoItem) -> Unit,
    onNotify: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var pasteText by remember { mutableStateOf("") }
    var manualTitle by remember { mutableStateOf("") }
    var manualDue by remember { mutableStateOf("") }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. 借阅到期本地提醒
        QmCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Notifications, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "借阅到期本地提醒",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = QmD.ink(),
                    )
                }
                Text("提前提醒天数", style = MaterialTheme.typography.bodySmall, color = QmD.sub())
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1, 3, 5, 7).forEach { days ->
                        FilterChip(
                            selected = remindDaysBefore == days,
                            onClick = { onRemindDaysChange(days) },
                            label = { Text("$days 天", fontSize = 12.sp) },
                        )
                    }
                }
                Text(
                    "到期的书籍会在后台同步时通过系统通知提醒你（提醒类型：图书馆借阅到期，可在『我的→提醒设置』开关）",
                    style = MaterialTheme.typography.bodySmall,
                    color = QmD.sub(),
                    lineHeight = 18.sp,
                )
            }
        }

        // 2. 粘贴导入借阅列表
        QmCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "粘贴导入借阅列表",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = QmD.ink(),
                    )
                }
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    placeholder = {
                        Text(
                            "《高等数学（第七版）》 2027-01-15\n或：大学物理  2026-12-20  2027-02-10",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = QmD.ink()),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val clip = clipboard.getText()?.text
                            if (clip.isNullOrBlank()) {
                                onNotify("剪贴板为空，请先在官方页面复制借阅文字")
                            } else {
                                pasteText = clip
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("从剪贴板读取", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            val (added, updated) = onImportText(pasteText)
                            if (added + updated == 0) {
                                onNotify("没有识别到含应还日期的记录，请检查文本")
                            } else {
                                onNotify("新增 $added 条，更新 $updated 条")
                                pasteText = ""
                            }
                        },
                        enabled = pasteText.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("识别并导入", maxLines = 1)
                    }
                }
            }
        }

        // 3. 手动添加一本
        QmCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "手动添加一本",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = QmD.ink(),
                    )
                }
                OutlinedTextField(
                    value = manualTitle,
                    onValueChange = { manualTitle = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("书名") },
                    placeholder = { Text("如：高等数学（第七版）") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = QmD.ink()),
                )
                OutlinedTextField(
                    value = manualDue,
                    onValueChange = { manualDue = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("应还日期") },
                    placeholder = { Text("yyyy-MM-dd，如 2027-01-15") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = QmD.ink()),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { manualDue = LocalDate.now().plusDays(30).toString() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) { Text("+30天", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = { manualDue = LocalDate.now().plusDays(60).toString() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) { Text("+60天", fontSize = 12.sp) }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            val title = manualTitle.trim()
                            val due = manualDue.trim()
                            val parsedDue = if (due.isNotEmpty()) DateUtils.parseDate(due) else null
                            when {
                                title.isEmpty() -> onNotify("请输入书名")
                                parsedDue == null -> onNotify("请输入正确的应还日期，如 2027-01-15")
                                else -> {
                                    onAddManual(title, parsedDue.toString())
                                    manualTitle = ""
                                    manualDue = ""
                                    onNotify("已添加《$title》")
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("添加")
                    }
                }
            }
        }

        // 4. 我的借阅清单
        val activeCount = records.count { !it.returned }
        SectionHeader(
            title = "我的借阅清单（$activeCount 本在借）",
            subtitle = if (records.size > 80) "共 ${records.size} 条记录，仅显示前 80 条" else "未归还按剩余天数升序排列，已归还沉底",
        )

        val sorted = records
            .sortedWith(
                compareBy<LibraryBorrowRecord> { it.returned }
                    .thenBy { it.daysLeft() ?: Long.MAX_VALUE }
                    .thenBy { it.dueDate },
            )
            .take(80)

        if (sorted.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = QmD.card(),
                border = BorderStroke(1.dp, QmD.border()),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(28.dp))
                    Text(
                        "暂无借阅记录，可从上方粘贴导入或手动添加一本",
                        style = MaterialTheme.typography.bodySmall,
                        color = QmD.sub(),
                    )
                }
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sorted.forEach { r ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = QmD.paper(),
                        border = BorderStroke(1.dp, QmD.border()),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        r.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (r.returned) QmD.sub() else QmD.ink(),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "应还日期：${r.dueDate}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = QmD.sub(),
                                    )
                                    if (r.barcode.isNotBlank()) {
                                        Text(
                                            "条码号：${r.barcode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = QmD.sub(),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                val urgent = !r.returned && (r.isOverdue() || r.daysLeft() == 0L)
                                when {
                                    r.returned -> Pill(r.urgencyLabel(), QmD.border(), QmD.sub())
                                    urgent -> Pill(r.urgencyLabel(), QmD.warnBg(), QmD.warn())
                                    else -> Pill(r.urgencyLabel(), QmD.accentBg(), QmD.accent())
                                }
                            }
                            HorizontalDivider(color = QmD.border())
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (!r.returned) {
                                    TextButton(
                                        onClick = {
                                            val todo = TodoItem(
                                                title = "归还图书：${r.title}",
                                                category = "学习",
                                                dueDate = r.dueDate,
                                            )
                                            onAddTodo(todo)
                                            onNotify("已加入待办提醒")
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("记待办", fontSize = 12.sp)
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    TextButton(
                                        onClick = { onMarkReturned(r.id, true) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text("已还", fontSize = 12.sp)
                                    }
                                } else {
                                    TextButton(
                                        onClick = { onMarkReturned(r.id, false) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text("恢复", fontSize = 12.sp, color = QmD.accent())
                                    }
                                    IconButton(onClick = { onDelete(r.id) }) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "删除借阅记录",
                                            tint = QmD.sub(),
                                            modifier = Modifier.size(18.dp),
                                        )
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

/** 座位暂离 / 专注计时卡片，使用 AlarmManager 定时，到点由 LibrarySeatReceiver 发通知。 */
@Composable
fun LibrarySeatTimerCard(
    onNotify: (String) -> Unit,
) {
    val ctx = LocalContext.current
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var dueMs by remember { mutableStateOf(LibrarySeatTimer.dueMs(ctx)) }
    var chosenMinutes by remember { mutableIntStateOf(20) }

    LaunchedEffect(Unit) {
        while (isActive) {
            nowMs = System.currentTimeMillis()
            dueMs = LibrarySeatTimer.dueMs(ctx)
            delay(1000)
        }
    }

    val running = dueMs > nowMs
    val remainSec = ((dueMs - nowMs).coerceAtLeast(0L)) / 1000L
    val mm = remainSec / 60L
    val ss = remainSec % 60L
    val timeText = String.format(Locale.US, "%02d:%02d", mm, ss)

    QmCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Alarm, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "图书馆座位计时",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = QmD.ink(),
                    modifier = Modifier.weight(1f),
                )
                Pill(
                    text = if (running) "计时中" else "空闲",
                    containerColor = if (running) QmD.accentBg() else QmD.border(),
                    contentColor = if (running) QmD.accent() else QmD.sub(),
                )
            }

            if (running) {
                Text(
                    timeText,
                    fontFamily = QmMono,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    color = QmD.accent(),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Text(
                    "保持后台运行，到点会发通知提醒你回座位",
                    style = MaterialTheme.typography.bodySmall,
                    color = QmD.sub(),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                OutlinedButton(
                    onClick = {
                        LibrarySeatTimer.cancel(ctx)
                        dueMs = 0L
                        nowMs = System.currentTimeMillis()
                        onNotify("已结束座位计时")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("结束计时")
                }
            } else {
                Text(
                    "设置座位暂离 / 专注计时",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = QmD.ink(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(15, 20, 30, 45, 60).forEach { minutes ->
                        FilterChip(
                            selected = chosenMinutes == minutes,
                            onClick = { chosenMinutes = minutes },
                            label = { Text("$minutes 分钟", fontSize = 12.sp) },
                        )
                    }
                }
                Text(
                    "适合图书馆闭馆清场前提醒、座位暂离（注意学校图书馆座位管理系统单次离座规则，请以现场规定为准）",
                    style = MaterialTheme.typography.bodySmall,
                    color = QmD.sub(),
                    lineHeight = 18.sp,
                )
                Button(
                    onClick = {
                        dueMs = LibrarySeatTimer.setTimer(ctx, chosenMinutes, "图书馆学习")
                        nowMs = System.currentTimeMillis()
                        onNotify("已开始 $chosenMinutes 分钟计时")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("开始计时")
                }
            }
        }
    }
}
