package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.DueTone
import com.qingmiao.jxau.data.EXPENSE_CATEGORIES
import com.qingmiao.jxau.data.INCOME_CATEGORIES
import com.qingmiao.jxau.data.LedgerEntry
import com.qingmiao.jxau.data.LedgerType
import com.qingmiao.jxau.data.LifeSettings
import com.qingmiao.jxau.data.LifeSummary
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.TODO_CATEGORIES
import com.qingmiao.jxau.data.TodoItem
import com.qingmiao.jxau.data.TodoSummary
import com.qingmiao.jxau.data.computeLifeSummary
import com.qingmiao.jxau.data.computeTodoSummary
import com.qingmiao.jxau.data.formatLedgerDate
import com.qingmiao.jxau.data.formatMoney
import com.qingmiao.jxau.data.todoDueInfo
import com.qingmiao.jxau.data.todoPresetDate
import com.qingmiao.jxau.ui.components.EmptyState
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.LocalQmDark
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground
import com.qingmiao.jxau.ui.theme.QmMono
import com.qingmiao.jxau.ui.theme.courseColor
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Locale

private enum class LifeTab(val label: String) {
    LEDGER("生活费账本"),
    TODO("待办清单"),
    TOOLS("生活工具"),
}

private enum class TodoFilter(val label: String) {
    ALL("全部"),
    PENDING("待完成"),
    DONE("已完成"),
}

private data class LifeService(val name: String, val description: String, val url: String, val icon: ImageVector, val tint: Color)

private val lifeServices = listOf(
    LifeService("图书馆", "借阅 · 自习 · 电子资源", "https://lib.jxau.edu.cn/", Icons.AutoMirrored.Rounded.MenuBook, Color(0xFF1E9E6A)),
    LifeService("学校官网", "江农新闻与通知", "https://www.jxau.edu.cn/", Icons.Rounded.Public, Color(0xFF4C8FD9)),
    LifeService("融合门户", "智慧江农办事大厅", "https://portal.jxau.edu.cn/", Icons.Rounded.Apps, Color(0xFF8A72D6)),
    LifeService("教务系统", "课表 · 成绩 · 考试", "https://jwgl.jxau.edu.cn/", Icons.Rounded.School, Color(0xFFD99A2B)),
    LifeService("教务处", "教学通知与校历", "https://jwc.jxau.edu.cn/", Icons.Rounded.Campaign, Color(0xFFE58B5A)),
    LifeService("WebVPN", "校外访问校内资源", "https://webvpnnew.jxau.edu.cn/", Icons.Rounded.Lock, Color(0xFF3AAEA4)),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeScreen(
    state: PersistedState,
    onSaveLedger: (LedgerEntry) -> Unit,
    onDeleteLedger: (String) -> Unit,
    onSetBudget: (Double) -> Unit,
    onSaveTodo: (TodoItem) -> Unit,
    onToggleTodo: (String) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onOpenExams: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenUJing: () -> Unit,
    onOpenParcels: () -> Unit,
    onOpenElectricity: () -> Unit,
    onOpenCountdown: () -> Unit,
    onOpenXxt: () -> Unit,
    onOpenClassroom: () -> Unit,
    onOpenHuishui: () -> Unit,
    onOpenSmartXg: () -> Unit,
    onOpenGqek: () -> Unit,
    onOpenFusion: () -> Unit,
    onOpenLibrary: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val now = remember { ZonedDateTime.now() }
    val summary = remember(state.ledgerEntries, state.lifeSettings, now) {
        computeLifeSummary(state.ledgerEntries, state.lifeSettings, now)
    }
    val todoSummary = remember(state.todos, now) { computeTodoSummary(state.todos, now.toLocalDate()) }
    var tabName by rememberSaveable { mutableStateOf(LifeTab.TOOLS.name) }
    val tab = runCatching { LifeTab.valueOf(tabName) }.getOrDefault(LifeTab.TOOLS).let { if (it == LifeTab.LEDGER) LifeTab.TOOLS else it }
    var editingEntry by remember { mutableStateOf<LedgerEntry?>(null) }
    var showEntryEditor by rememberSaveable { mutableStateOf(false) }
    var editingTodo by remember { mutableStateOf<TodoItem?>(null) }
    var showTodoEditor by rememberSaveable { mutableStateOf(false) }
    var showBudgetEditor by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero(
            title = "生活",
            subtitle = "${summary.monthLabel} · 把校园日常过得有滋有味",
            trailing = {
                when (tab) {
                    LifeTab.LEDGER -> HeroIconButton(Icons.Rounded.Add, "记一笔", onClick = {
                        editingEntry = null
                        showEntryEditor = true
                    })
                    LifeTab.TODO -> HeroIconButton(Icons.Rounded.Add, "新增待办", onClick = {
                        editingTodo = null
                        showTodoEditor = true
                    })
                    LifeTab.TOOLS -> {}
                }
            },
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        LifeTab.entries.filter { it != LifeTab.LEDGER }.forEach { item ->
                val selected = item == tab
                Surface(
                    onClick = { tabName = item.name },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.38f)),
                    modifier = Modifier.weight(1f).height(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(item.label, fontSize = 12.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                    }
                }
            }
        }
        when (tab) {
            LifeTab.LEDGER -> LedgerTab(
                summary = summary,
                entries = state.ledgerEntries,
                onAdd = {
                    editingEntry = null
                    showEntryEditor = true
                },
                onEdit = {
                    editingEntry = it
                    showEntryEditor = true
                },
                onEditBudget = { showBudgetEditor = true },
                modifier = Modifier.weight(1f),
            )
            LifeTab.TODO -> TodoTab(
                todos = state.todos,
                summary = todoSummary,
                today = now.toLocalDate(),
                onAdd = {
                    editingTodo = null
                    showTodoEditor = true
                },
                onEdit = {
                    editingTodo = it
                    showTodoEditor = true
                },
                onToggle = onToggleTodo,
                onDelete = onDeleteTodo,
                modifier = Modifier.weight(1f),
            )
            LifeTab.TOOLS -> ToolsTab(
                settings = state.lifeSettings,
                entryCount = state.ledgerEntries.size,
                todoCount = state.todos.size,
                onEditBudget = { showBudgetEditor = true },
                onOpenExams = onOpenExams,
                onOpenFriends = onOpenFriends,
                onOpenUJing = onOpenUJing,
                onOpenParcels = onOpenParcels,
                onOpenElectricity = onOpenElectricity,
                onOpenCountdown = onOpenCountdown,
        onOpenXxt = onOpenXxt,
        onOpenClassroom = onOpenClassroom,
        onOpenHuishui = onOpenHuishui,
        onOpenSmartXg = onOpenSmartXg,
        onOpenGqek = onOpenGqek,
        onOpenFusion = onOpenFusion,
        onOpenLibrary = onOpenLibrary,
                onOpenUrl = { service ->
                    runCatching { uriHandler.openUri(service.url) }
                        .onFailure { onNotify("未找到可用浏览器，打不开${service.name}") }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (showEntryEditor) {
        LedgerEditorSheet(
            initial = editingEntry,
            onDismiss = {
                showEntryEditor = false
                editingEntry = null
            },
            onSave = { entry ->
                onSaveLedger(entry)
                showEntryEditor = false
                editingEntry = null
            },
            onDelete = { id ->
                onDeleteLedger(id)
                showEntryEditor = false
                editingEntry = null
            },
        )
    }

    if (showBudgetEditor) {
        BudgetDialog(
            currentBudget = state.lifeSettings.monthlyBudget,
            onDismiss = { showBudgetEditor = false },
            onSave = { amount ->
                onSetBudget(amount)
                showBudgetEditor = false
            },
        )
    }

    if (showTodoEditor) {
        TodoEditorDialog(
            initial = editingTodo,
            today = now.toLocalDate(),
            onDismiss = {
                showTodoEditor = false
                editingTodo = null
            },
            onSave = { todo ->
                onSaveTodo(todo)
                showTodoEditor = false
                editingTodo = null
            },
        )
    }
}

@Composable
private fun LedgerTab(
    summary: LifeSummary,
    entries: List<LedgerEntry>,
    onAdd: () -> Unit,
    onEdit: (LedgerEntry) -> Unit,
    onEditBudget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sorted = remember(entries) { entries.sortedByDescending { it.timestamp } }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "budget_summary") {
            BudgetSummaryCard(summary = summary, onEditBudget = onEditBudget)
        }
        item(key = "ledger_actions") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onAdd,
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("记一笔", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onEditBudget,
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("调整预算")
                }
            }
        }
        if (summary.categoryTotals.isNotEmpty()) {
            item(key = "category_header") {
                SectionHeader("本月支出构成", subtitle = "按类别从高到低 · 共 ${summary.categoryTotals.size} 类")
            }
            item(key = "category_stats") {
                CategoryStatsCard(summary)
            }
        }
        if (entries.isNotEmpty()) {
            item(key = "transactions_header") {
                SectionHeader("最近账单", subtitle = "共 ${entries.size} 笔记录 · 点击任意一笔可编辑")
            }
            items(sorted, key = { "ledger_${it.id}" }) { entry ->
                LedgerRow(entry = entry, onClick = { onEdit(entry) })
            }
        } else {
            item(key = "empty_ledger") {
                QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 4.dp)) {
                    EmptyState(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = "这个月还没有账单",
                        description = "点一下「记一笔」，把第一笔生活费或餐饮支出记下来。\n所有记录只保存在这台设备上。",
                        actionLabel = "记下第一笔",
                        onAction = onAdd,
                    )
                }
            }
        }
        item(key = "ledger_footer") {
            Text(
                "账本只保存在本机，随 JSON 备份一起导出；不连接任何银行卡、支付账户或云端账本。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun BudgetSummaryCard(summary: LifeSummary, onEditBudget: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(QmD.card())
            .border(1.dp, QmD.border(), RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 17.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("BUDGET · 生活费概览", color = QmD.sub(), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
            Spacer(Modifier.weight(1f))
            Surface(
                onClick = onEditBudget,
                shape = RoundedCornerShape(50),
                color = QmD.accentBg(),
                contentColor = QmD.accent(),
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("月预算 ${formatMoney(summary.budget)}", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(if (summary.overBudget) "已超出预算" else "本月可用余额", color = QmD.sub(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(
            formatMoney(summary.remaining),
            color = if (summary.overBudget) QmD.danger() else QmD.ink(),
            fontSize = 38.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = QmMono,
            letterSpacing = (-0.6).sp,
        )
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(QmD.borderSoft()),
        ) {
            if (summary.budgetProgress > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth(summary.budgetProgress.coerceAtMost(1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(if (summary.overBudget) QmD.danger() else QmD.accent()),
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("已支出 ${formatMoney(summary.monthExpense)}", color = QmD.sub(), fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text(
                if (summary.budget > 0.0) "预算使用 ${(summary.budgetProgress * 100).toInt()}%" else "尚未设置月预算",
                color = QmD.sub(),
                fontSize = 11.sp,
            )
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = QmD.borderSoft())
        Spacer(Modifier.height(11.dp))
        Row(Modifier.fillMaxWidth()) {
            BudgetStat(Modifier.weight(1f), "本月收入", formatMoney(summary.monthIncome))
            BudgetStat(Modifier.weight(1f), "日均可用", formatMoney(summary.dailyAvailable))
            BudgetStat(Modifier.weight(1f), "本月剩余", "${summary.remainingDays} 天")
        }
    }
}

@Composable
private fun BudgetStat(modifier: Modifier, label: String, value: String) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = QmD.ink(), fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(label, color = QmD.sub(), fontSize = 10.5.sp)
    }
}

@Composable
private fun CategoryStatsCard(summary: LifeSummary) {
    QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 15.dp, vertical = 13.dp)) {
        Column {
            summary.categoryTotals.take(6).forEachIndexed { index, item ->
                val fraction = if (summary.monthExpense > 0.0) (item.amount / summary.monthExpense).toFloat() else 0f
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                    Text(item.category, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(38.dp))
                    Box(
                        Modifier.weight(1f).height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(fraction.coerceAtLeast(0.03f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(courseColor(index + 1).accent),
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(
                        formatMoney(item.amount),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(72.dp),
                    )
                }
            }
        }
    }
}

private fun categoryEmoji(category: String): String = when (category) {
    "餐饮" -> "🍚"
    "交通" -> "🚌"
    "购物" -> "🛍"
    "学习" -> "📚"
    "娱乐" -> "🎬"
    "通讯" -> "📱"
    "医疗" -> "💊"
    "生活费" -> "💰"
    "奖学金" -> "🏅"
    "兼职" -> "💼"
    else -> "✨"
}

private fun categoryAccent(category: String): Color = when (category) {
    "餐饮" -> Color(0xFFE58B5A)
    "交通" -> Color(0xFF4C8FD9)
    "购物" -> Color(0xFFE06A8B)
    "学习" -> Color(0xFF2E9B68)
    "娱乐" -> Color(0xFF8A72D6)
    "通讯" -> Color(0xFF3AAEA4)
    "医疗" -> Color(0xFFD99A2B)
    "生活费" -> Color(0xFF1E9E6A)
    "奖学金" -> Color(0xFFD99A2B)
    "兼职" -> Color(0xFF4C8FD9)
    else -> Color(0xFF8A94A6)
}

@Composable
private fun LedgerRow(entry: LedgerEntry, onClick: () -> Unit) {
    val accent = categoryAccent(entry.category)
    val dark = LocalQmDark.current
    val amountColor = when (entry.type) {
        LedgerType.EXPENSE -> if (dark) Color(0xFFFFB59E) else Color(0xFFC8553D)
        LedgerType.INCOME -> if (dark) Color(0xFF7FD6A9) else Color(0xFF16855B)
    }
    QmCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(19.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = accent.copy(alpha = 0.16f), modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(categoryEmoji(entry.category), fontSize = 20.sp)
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.note.ifBlank { entry.category },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "${entry.category} · ${formatLedgerDate(entry.timestamp)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                (if (entry.type == LedgerType.EXPENSE) "-" else "+") + formatMoney(entry.amount),
                color = amountColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TodoTab(
    todos: List<TodoItem>,
    summary: TodoSummary,
    today: LocalDate,
    onAdd: () -> Unit,
    onEdit: (TodoItem) -> Unit,
    onToggle: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var filterName by rememberSaveable { mutableStateOf(TodoFilter.ALL.name) }
    val filter = TodoFilter.valueOf(filterName)
    val sorted = remember(todos, filter) {
        todos
            .filter {
                when (filter) {
                    TodoFilter.ALL -> true
                    TodoFilter.PENDING -> !it.done
                    TodoFilter.DONE -> it.done
                }
            }
            .sortedWith(
                compareBy<TodoItem> { it.done }
                    .thenBy { if (it.dueDate.isBlank()) "9999-12-31" else it.dueDate }
                    .thenByDescending { it.createdAt },
            )
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        item(key = "todo_summary") {
            TodoProgressCard(summary)
        }
        item(key = "todo_add") {
            Button(
                onClick = onAdd,
                shape = RoundedCornerShape(15.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("新增待办", fontWeight = FontWeight.Bold)
            }
        }
        item(key = "todo_filters") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TodoFilter.entries.forEach { item ->
                    val selected = item == filter
                    Surface(
                        onClick = { filterName = item.name },
                        shape = RoundedCornerShape(50),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier.weight(1f).height(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(item.label, fontSize = 12.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
        }
        if (sorted.isEmpty()) {
            item(key = "todo_empty") {
                QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 4.dp)) {
                    EmptyState(
                        icon = Icons.Rounded.CheckCircle,
                        title = when (filter) {
                            TodoFilter.ALL -> "还没有待办"
                            TodoFilter.PENDING -> "待办全部完成"
                            TodoFilter.DONE -> "还没有已完成的事项"
                        },
                        description = when (filter) {
                            TodoFilter.ALL -> "把作业、社团任务和生活小事记下来，\n一件一件完成会轻松很多。"
                            TodoFilter.PENDING -> "给自己一点掌声，去安排一点喜欢的事吧。"
                            TodoFilter.DONE -> "完成一项待办后会自动出现在这里。"
                        },
                        actionLabel = if (filter == TodoFilter.DONE) null else "新增待办",
                        onAction = if (filter == TodoFilter.DONE) null else onAdd,
                    )
                }
            }
        } else {
            items(sorted, key = { "todo_${it.id}" }) { todo ->
                TodoRow(
                    todo = todo,
                    today = today,
                    onToggle = { onToggle(todo.id) },
                    onEdit = { onEdit(todo) },
                    onDelete = { onDelete(todo.id) },
                )
            }
        }
        item(key = "todo_footer") {
            Text(
                "截止日期是本地清单的提醒标记；当前版本不发送系统通知，也不会把待办上传到任何服务器。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun TodoProgressCard(summary: TodoSummary) {
    val progress = if (summary.total > 0) summary.done.toFloat() / summary.total else 0f
    QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("待办进度", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Pill(
                    "${summary.pending} 项待完成",
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${summary.pending}", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(5.dp))
                Text("项待完成", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 5.dp))
                Spacer(Modifier.weight(1f))
                Text(
                    "已完成 ${summary.done} / ${summary.total}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                if (progress > 0f) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                }
            }
            if (summary.overdue > 0) {
                Spacer(Modifier.height(9.dp))
                Text(
                    "有 ${summary.overdue} 项已逾期，先处理最紧要的那一件吧。",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            } else if (summary.pending == 0) {
                Spacer(Modifier.height(9.dp))
                Text("清单已经全部完成，今天也很棒。", color = QmD.ok(), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun TodoRow(todo: TodoItem, today: LocalDate, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val due = remember(todo.dueDate, today) { todoDueInfo(todo.dueDate, today) }
    val dueColor = when (due.tone) {
        DueTone.OVERDUE -> MaterialTheme.colorScheme.error
        DueTone.SOON -> MaterialTheme.colorScheme.secondary
        DueTone.NORMAL -> MaterialTheme.colorScheme.onSurfaceVariant
        DueTone.NONE -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    }
    QmCard(
        modifier = Modifier.fillMaxWidth().alpha(if (todo.done) 0.7f else 1f),
        shape = RoundedCornerShape(19.dp),
        contentPadding = PaddingValues(start = 2.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = todo.done, onCheckedChange = { onToggle() })
            Column(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(onClick = onEdit).padding(vertical = 5.dp),
            ) {
                Text(
                    todo.title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (todo.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (todo.done) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp,
                )
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Pill(
                        todo.category,
                        if (todo.category == "学习") MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
                        if (todo.category == "学习") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        if (todo.done) "已完成" else due.label,
                        color = if (todo.done) MaterialTheme.colorScheme.onSurfaceVariant else dueColor,
                        fontSize = 11.sp,
                        fontWeight = if (todo.done) FontWeight.Normal else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "删除待办",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun ToolsTab(
    settings: LifeSettings,
    entryCount: Int,
    todoCount: Int,
    onEditBudget: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenUJing: () -> Unit,
    onOpenParcels: () -> Unit,
    onOpenElectricity: () -> Unit,
    onOpenCountdown: () -> Unit,
    onOpenXxt: () -> Unit,
    onOpenClassroom: () -> Unit,
    onOpenHuishui: () -> Unit,
    onOpenSmartXg: () -> Unit,
    onOpenGqek: () -> Unit,
    onOpenFusion: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenUrl: (LifeService) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "tools_manage_header") {
            SectionHeader("常用工具", subtitle = "考试、学习与校园服务，一屏直达")
        }
        item(key = "tools_exams") {
            QmCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                onClick = onOpenExams,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f), modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.Assignment, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                        }
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("考试安排与倒计时", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text("查看下一场考试、考场与监考安排", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_friends") {
            QmCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                onClick = onOpenFriends,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f), modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Group, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(21.dp))
                        }
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("好友课表与共同空闲", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text("分享码 / 文件导入 · 点击管理好友与共同空闲时间", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_ujing") {
            QmCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                onClick = onOpenUJing,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                        }
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("U净洗衣与烘干", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text("江农南区 · 短信登录 · 设备空闲、价格与真实订单", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_parcels") {
            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onOpenParcels) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(40.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.LocalShipping, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(21.dp)) } }
                    Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text("取件助手 · 快递短信解析", style = MaterialTheme.typography.titleSmall); Text("粘贴短信识别取件码 · 待取件只保存在本机", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_electricity") {
            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onOpenElectricity) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.size(40.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Bolt, null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(21.dp)) } }
                    Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text("宿舍电费 · 记录与低余额提醒", style = MaterialTheme.typography.titleSmall); Text("手动读数 · 日均用电趋势 · 预计可用天数", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_countdown") {
            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onOpenCountdown) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(40.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.EventAvailable, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp)) } }
                    Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text("考试倒计时 · 四六级 / 考研", style = MaterialTheme.typography.titleSmall); Text("模板、自定义日期、剩余天数与冲刺提醒", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_xxt") {
            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onOpenXxt) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(40.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AutoStories, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp)) } }
                    Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text("学习通作业 · 课程聚合", style = MaterialTheme.typography.titleSmall); Text("短信登录只读 · 截止时间、待完成/已完成/待批阅", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_classroom") {
            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onOpenClassroom) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(40.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.MeetingRoom, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(21.dp)) } }
                    Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text("空教室 · 一键查询", style = MaterialTheme.typography.titleSmall); Text("选择星期与节次 · 自动分析当前周空闲教室", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_huishui") {
            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onOpenHuishui) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(40.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.LocalDrink, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp)) } }
                    Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text("惠生活798 · 饮水设备", style = MaterialTheme.typography.titleSmall); Text("只读界面镜像 · 查看商家、空闲设备与钱包页面", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_smartxg") {
            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onOpenSmartXg) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(40.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AutoStories, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(21.dp)) } }
                    Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text("智慧学工 · 只读看板", style = MaterialTheme.typography.titleSmall); Text("请假记录 · 学工消息 · 常用服务", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_gqek") {
            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onOpenGqek) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(40.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AutoStories, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp)) } }
                    Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text("赣青二课 · 学分与明细", style = MaterialTheme.typography.titleSmall); Text("原生验证码登录 · 第二课堂学分/学时只读查询", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_library") {
            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onOpenLibrary) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(40.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.LocalLibrary, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(21.dp)) } }
                    Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text("图书馆 · 馆藏检索与找书", style = MaterialTheme.typography.titleSmall); Text("免登录查馆藏与在架册数 · 楼层书架位置 · 找书清单与待办", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_fusion") {
            QmCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onOpenFusion) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(40.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AutoStories, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(21.dp)) } }
                    Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text("融合门户 · 校园办事", style = MaterialTheme.typography.titleSmall); Text("官方统一认证内置页 · 待办、通知与办事服务", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "tools_services_header") {
            SectionHeader("校园生活入口", subtitle = "常用官方服务，一屏直达", modifier = Modifier.padding(top = 2.dp))
        }
        item(key = "tools_services") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                lifeServices.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { service ->
                            LifeServiceTile(service = service, modifier = Modifier.weight(1f), onClick = { onOpenUrl(service) })
                        }
                    }
                }
            }
        }
        item(key = "tools_local_card") {
            QmCard(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                contentPadding = PaddingValues(14.dp),
            ) {
                Column {
                    Text("只属于你的校园生活", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "现有 $entryCount 笔账单、$todoCount 条待办。账本与待办只保存在本机，导出 JSON 备份时一并带走；卸载应用或清除数据前记得先备份。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                        lineHeight = 18.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun LifeServiceTile(service: LifeService, modifier: Modifier = Modifier, onClick: () -> Unit) {
    QmCard(modifier = modifier, shape = RoundedCornerShape(19.dp), contentPadding = PaddingValues(13.dp), onClick = onClick) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(13.dp), color = service.tint.copy(alpha = 0.14f), modifier = Modifier.size(38.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(service.icon, contentDescription = null, tint = service.tint, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.height(9.dp))
            Text(service.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(service.description, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun editableAmount(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LedgerEditorSheet(
    initial: LedgerEntry?,
    onDismiss: () -> Unit,
    onSave: (LedgerEntry) -> Unit,
    onDelete: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember { mutableStateOf(initial?.type ?: LedgerType.EXPENSE) }
    var amountText by remember { mutableStateOf(initial?.amount?.let { editableAmount(it) }.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "餐饮") }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val categories = if (type == LedgerType.EXPENSE) EXPENSE_CATEGORIES else INCOME_CATEGORIES

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (initial == null) "记一笔" else "编辑账单", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (initial != null) {
                    TextButton(onClick = { onDelete(initial.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("删除", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(LedgerType.EXPENSE to "支出", LedgerType.INCOME to "收入").forEach { (item, label) ->
                    val selected = type == item
                    Surface(
                        onClick = {
                            type = item
                            category = if (item == LedgerType.EXPENSE) "餐饮" else "生活费"
                            error = null
                        },
                        shape = RoundedCornerShape(13.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).height(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    val clean = raw.filter { it.isDigit() || it == '.' }.take(10)
                    if (clean.count { it == '.' } <= 1 && clean.substringAfter('.', "").length <= 2) {
                        amountText = clean
                        error = null
                    }
                },
                label = { Text("金额") },
                prefix = { Text("¥ ", fontWeight = FontWeight.Bold) },
                placeholder = { Text("0.00") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(13.dp))
            Text("分类", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(7.dp))
            categories.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    row.forEach { item ->
                        val selected = category == item
                        Surface(
                            onClick = { category = item },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).height(37.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("${categoryEmoji(item)} $item", fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                            }
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(7.dp))
            }
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(60) },
                label = { Text("备注（选填）") },
                placeholder = { Text("例如：午餐、食堂自选") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    when {
                        amount == null || amount <= 0.0 -> error = "请输入大于 0 的金额，最多保留两位小数"
                        amount > 9_999_999.0 -> error = "金额过大，请检查是否输入正确"
                        category !in categories -> error = "请选择一个分类"
                        else -> {
                            val entry = initial?.copy(type = type, category = category, amount = amount, note = note.trim())
                                ?: LedgerEntry(type = type, category = category, amount = amount, note = note.trim())
                            onSave(entry)
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(if (initial == null) "保存这笔记录" else "保存修改", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BudgetDialog(currentBudget: Double, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by remember { mutableStateOf(editableAmount(currentBudget)) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("设置每月生活费预算") },
        text = {
            Column {
                Text("预算只用于本地账本统计，不会连接银行卡或产生任何扣款。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() || it == '.' }.take(10)
                        if (clean.count { it == '.' } <= 1 && clean.substringAfter('.', "").length <= 2) {
                            text = clean
                            error = null
                        }
                    },
                    label = { Text("月预算（元）") },
                    prefix = { Text("¥ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = text.toDoubleOrNull()
                when {
                    amount == null -> error = "请输入有效金额"
                    amount < 0.0 || amount > 9_999_999.0 -> error = "预算需在 0–9,999,999 之间"
                    else -> onSave(amount)
                }
            }) { Text("保存预算", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun TodoEditorDialog(initial: TodoItem?, today: LocalDate, onDismiss: () -> Unit, onSave: (TodoItem) -> Unit) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "学习") }
    var dueDate by remember { mutableStateOf(initial?.dueDate.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val presets = listOf(
        "无截止" to "",
        "今天" to todoPresetDate(0, today),
        "明天" to todoPresetDate(1, today),
        "3 天后" to todoPresetDate(3, today),
        "7 天后" to todoPresetDate(7, today),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新增待办" else "编辑待办") },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(50); error = null },
                    label = { Text("待办内容 *") },
                    placeholder = { Text("例如：交高数作业") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text("分类", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TODO_CATEGORIES.forEach { item ->
                        val selected = category == item
                        Surface(
                            onClick = { category = item },
                            shape = RoundedCornerShape(11.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).height(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(item, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("截止时间", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { (label, value) ->
                                val selected = dueDate == value
                                Surface(
                                    onClick = { dueDate = value },
                                    shape = RoundedCornerShape(11.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier.weight(1f).height(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(label, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    "当前截止：${todoDueInfo(dueDate, today).label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmed = title.trim()
                if (trimmed.isBlank()) {
                    error = "请输入待办内容"
                } else if (category !in TODO_CATEGORIES) {
                    error = "请选择一个分类"
                } else {
                    val todo = initial?.copy(title = trimmed, category = category, dueDate = dueDate)
                        ?: TodoItem(title = trimmed, category = category, dueDate = dueDate, createdAt = System.currentTimeMillis())
                    onSave(todo)
                }
            }) { Text(if (initial == null) "添加" else "保存", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
