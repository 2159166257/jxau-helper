package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.GlobalSearch
import com.qingmiao.jxau.data.HolidayAdjustStore
import com.qingmiao.jxau.data.JwcNoticeStore
import com.qingmiao.jxau.data.LibraryBorrowStore
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.SportsNoticeStore
import com.qingmiao.jxau.data.SearchHit
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.theme.QmD
import java.time.LocalDate

@Composable
fun GlobalSearchScreen(
    state: PersistedState,
    onBack: () -> Unit,
    onNavigateRoute: (String) -> Unit,
    onQuickAddTodo: (title: String, dueDate: String) -> Unit,
) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("global_search_ui", android.content.Context.MODE_PRIVATE) }
    var query by rememberSaveable { mutableStateOf("") }
    var history by remember { mutableStateOf(prefs.getString("history", "")!!.split("\n").filter { it.isNotBlank() }.take(8)) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    fun rememberQuery(q: String) {
        val t = q.trim()
        if (t.length < 2) return
        val next = (listOf(t) + history.filter { it != t }).take(8)
        history = next
        prefs.edit().putString("history", next.joinToString("\n")).apply()
    }

    val jwcNotices = remember { runCatching { JwcNoticeStore(ctx).cached().take(120) }.getOrDefault(emptyList()) }
    val sportsNotices = remember { runCatching { SportsNoticeStore(ctx).cached().take(80) }.getOrDefault(emptyList()) }
    val libraryBorrows = remember { runCatching { LibraryBorrowStore(ctx).all() }.getOrDefault(emptyList()) }
    val holidayStore = remember { HolidayAdjustStore(ctx) }
    val holidayRules = remember { if (holidayStore.enabled) holidayStore.rules() else emptyMap() }
    val weekOverrides = remember { holidayStore.weekOverrides() }
    val skipOfficialBreaks = remember { holidayStore.enabled && holidayStore.skipOfficialBreaks }
    val hits: List<SearchHit> = remember(query, state, jwcNotices, sportsNotices, libraryBorrows, holidayRules, weekOverrides, skipOfficialBreaks) {
        runCatching {
            GlobalSearch.search(
                query, state, jwcNotices, 45, holidayRules, weekOverrides, skipOfficialBreaks, libraryBorrows, sportsNotices,
            )
        }.getOrDefault(emptyList())
    }

    val trimmed = query.trim()
    val todoTrigger = trimmed.startsWith("记 ") || trimmed.startsWith("记:") || trimmed.startsWith("todo ", ignoreCase = true) || trimmed.startsWith("待办 ")
    val todoDraft: Pair<String, String>? = remember(trimmed, todoTrigger) {
        if (!todoTrigger) null else {
            var body = Regex("^(记[:\\s]+|todo\\s+|待办\\s+)", RegexOption.IGNORE_CASE).replaceFirst(trimmed, "").trim()
            var due = ""
            val today = LocalDate.now()
            when {
                body.startsWith("明天") -> { due = today.plusDays(1).toString(); body = body.removePrefix("明天").trim() }
                body.startsWith("后天") -> { due = today.plusDays(2).toString(); body = body.removePrefix("后天").trim() }
                body.startsWith("今天") -> { due = today.toString(); body = body.removePrefix("今天").trim() }
                else -> {
                    val m = Regex("^(20\\d{2}-\\d{2}-\\d{2}|\\d{2}-\\d{2})\\s*").find(body)
                    if (m != null) {
                        val raw = m.groupValues[1]
                        due = if (raw.length == 5) "${today.year}-$raw" else raw
                        body = body.removeRange(m.range).trim()
                    }
                }
            }
            if (body.isEmpty()) null else Pair(body, due)
        }
    }

    Box(Modifier.fillMaxSize().background(QmD.paper())) {
        Column(Modifier.fillMaxSize()) {
            Surface(color = QmD.card(), tonalElevation = 2.dp) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = QmD.ink())
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f).focusRequester(focusRequester),
                        singleLine = true,
                        placeholder = { Text("搜课表、老师、教室、功能，输入“记 明天 实验报告”", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = QmD.accent()) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "清空") }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        shape = RoundedCornerShape(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (trimmed.isEmpty()) {
                    item(key = "cmd_hints") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("自然语言快捷指令（直接问，马上出结果）", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = QmD.ink())
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlobalSearch.COMMANDS_HINTS.forEach { hint ->
                                    FilterChip(selected = false, onClick = { query = hint }, label = { Text(hint, fontSize = 12.sp) })
                                }
                            }
                            Text("提示：以「记 」开头可一句话记待办，如「记 后天 交概率论作业」", fontSize = 12.sp, color = QmD.sub())
                        }
                    }
                    if (history.isNotEmpty()) {
                        item(key = "history_header") {
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("最近搜索", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = QmD.ink())
                                Text(
                                    "清空",
                                    fontSize = 12.sp,
                                    color = QmD.accent(),
                                    modifier = Modifier.padding(4.dp).clickable {
                                        history = emptyList()
                                        prefs.edit().remove("history").apply()
                                    },
                                )
                            }
                        }
                        item(key = "history_chips") {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                history.forEach { h ->
                                    FilterChip(selected = false, onClick = { query = h }, label = { Text(h, fontSize = 12.sp) })
                                }
                            }
                        }
                    }
                    item(key = "local_index_hint") {
                        Card(colors = CardDefaults.cardColors(containerColor = QmD.accentBg())) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("全局秒搜已索引", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = QmD.ink())
                                Text(
                                    "课程 ${state.courses.size} 门 · 成绩 ${state.grades.size} 门 · 待办 ${state.todos.count { !it.done }} 项进行中 · 考试 ${state.exams.size} 场 · 教务通知 ${jwcNotices.size} 条",
                                    fontSize = 12.sp, color = QmD.sub(),
                                )
                            }
                        }
                    }
                }

                if (todoDraft != null) {
                    item(key = "quick_todo_add") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = QmD.accent()),
                            onClick = {
                                onQuickAddTodo(todoDraft.first, todoDraft.second)
                                rememberQuery(trimmed)
                                query = ""
                            },
                        ) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = QmD.card())
                                Column {
                                    Text("记为待办：${todoDraft.first}", color = QmD.card(), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(if (todoDraft.second.isBlank()) "无截止日期（点我立即添加）" else "截止日期 ${todoDraft.second}（点我立即添加）", color = QmD.card(), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                val grouped = hits.groupBy { it.group }
                grouped.forEach { (group, items) ->
                    item(key = "header_$group") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                            Text(group, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = QmD.sub())
                            Pill("${items.size}", QmD.accentBg(), QmD.accent(), fontSize = 10)
                        }
                    }
                    items(items, key = { it.id }) { hit ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = QmD.card()),
                            onClick = {
                                rememberQuery(query)
                                onNavigateRoute(hit.route)
                            },
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(hit.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = QmD.ink())
                                if (hit.subtitle.isNotBlank()) {
                                    Text(
                                        hit.subtitle,
                                        fontSize = 12.sp,
                                        color = QmD.sub(),
                                        lineHeight = 18.sp,
                                        maxLines = if (hit.group == "快捷指令") 12 else 3,
                                    )
                                }
                            }
                        }
                    }
                }

                if (trimmed.isNotEmpty() && hits.isEmpty() && todoDraft == null) {
                    item(key = "no_results") {
                        Text("没有找到与「$trimmed」相关的内容，试试课程简称、教师姓氏或功能别名", fontSize = 13.sp, color = QmD.sub(), modifier = Modifier.padding(12.dp))
                    }
                }
            }
        }
    }
}
