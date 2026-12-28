package com.qingmiao.jxau.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.CampusAlert
import com.qingmiao.jxau.data.ClassAlarmScheduler
import com.qingmiao.jxau.data.NotificationCenter
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.ScheduleChangeStore
import com.qingmiao.jxau.ui.components.EmptyState
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScheduleChangesScreen(
    state: PersistedState,
    syncing: Boolean,
    onSync: () -> Unit,
    onSetClassAlert: (Boolean) -> Unit,
    onSetLeadMinutes: (Int) -> Unit,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val scheduler = remember { ClassAlarmScheduler(ctx) }
    val changeStore = remember { ScheduleChangeStore(ctx) }

    var alarmEnabled by remember { mutableStateOf(scheduler.isEnabled()) }
    var scheduledCount by remember { mutableIntStateOf(0) }
    var records by remember { mutableStateOf(scheduleStoreSafe { changeStore.records() }) }
    var confirmClear by remember { mutableStateOf(false) }
    var exactPerm by remember { mutableStateOf(scheduler.canScheduleExact()) }

    fun reloadRecords() {
        records = runCatching { changeStore.records() }.getOrDefault(emptyList())
    }

    LaunchedEffect(state.courses, state.settings.classBeforeMinutes, alarmEnabled, state.settings.alertKinds) {
        alarmEnabled = scheduler.isEnabled()
        if (alarmEnabled) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { scheduler.syncFromState(state) }
            }
            delay(250)
        }
        scheduledCount = runCatching { scheduler.lastScheduledCount() }.getOrDefault(0)
        exactPerm = runCatching { scheduler.canScheduleExact() }.getOrDefault(true)
    }

    LaunchedEffect(syncing) {
        if (!syncing) {
            delay(400)
            reloadRecords()
        }
    }

    Box(Modifier.fillMaxSize().background(QmD.paper())) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "hero") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    PageHero(
                        title = "调课记录与课前闹钟",
                        subtitle = "课表同步对比 · 变动自动推送 · 精确到分钟提醒",
                        onBack = onBack,
                        trailing = {
                            HeroIconButton(Icons.Rounded.Refresh, "立即同步教务课表", onClick = onSync, enabled = !syncing)
                        },
                    )
                }
            }

            item(key = "alarm_card") {
                QmCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("课前精确闹钟", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = QmD.ink())
                                Text("按教务课表逐节排定 AlarmManager 闹钟，未来 7 天自动滚动", fontSize = 12.sp, color = QmD.sub())
                            }
                            Switch(
                                checked = alarmEnabled,
                                onCheckedChange = { on ->
                                    alarmEnabled = on
                                    scheduler.setEnabled(on)
                                    onSetClassAlert(on)
                                    if (on) {
                                        scheduler.syncFromState(state)
                                    }
                                    onNotify(if (on) "课前闹钟已开启" else "课前闹钟已关闭")
                                },
                            )
                        }

                        Text("提前提醒时间", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(5, 10, 15, 20, 30).forEach { m ->
                                FilterChip(
                                    selected = state.settings.classBeforeMinutes == m,
                                    onClick = {
                                        onSetLeadMinutes(m)
                                        onNotify("已设为提前 $m 分钟提醒")
                                    },
                                    label = { Text("$m 分钟", fontSize = 12.sp) },
                                )
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("已排定未来闹钟", fontSize = 12.sp, color = QmD.sub())
                                Text("$scheduledCount 个", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = QmD.accent())
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("精确闹钟权限", fontSize = 12.sp, color = QmD.sub())
                                Text(if (exactPerm) "已允许" else "未允许（用普通闹钟）", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (exactPerm) QmD.ok() else QmD.warn())
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                runCatching {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")))
                                    }
                                }
                            }, modifier = Modifier.weight(1f)) { Text("精确闹钟权限") }
                            OutlinedButton(onClick = {
                                runCatching {
                                    ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
                                }
                            }, modifier = Modifier.weight(1f)) { Text("通知权限设置") }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                scheduler.setEnabled(true)
                                alarmEnabled = true
                                if ("class" !in state.settings.alertKinds) onSetClassAlert(true)
                                scheduler.syncFromState(state)
                                scheduledCount = scheduler.lastScheduledCount()
                                onNotify("已重排 $scheduledCount 个课前闹钟")
                            }, modifier = Modifier.weight(1f)) { Text("立即重排") }
                            Button(onClick = {
                                val posted = NotificationCenter(ctx).postAlerts(
                                    listOf(
                                        CampusAlert(
                                            id = "class_test_${System.currentTimeMillis()}",
                                            kind = "class",
                                            title = "课前闹钟测试",
                                            body = "例如：高等数学 · 08:00 开始（提前 ${state.settings.classBeforeMinutes.coerceAtLeast(1)} 分钟提醒样式）",
                                            route = "timetable",
                                            priority = 4,
                                        ),
                                    ),
                                    settings = state.settings.copy(alertKinds = state.settings.alertKinds + "class"),
                                    force = true,
                                )
                                onNotify(if (posted > 0) "已发送一条测试提醒到系统通知栏" else "通知权限未授予，请先去开启通知权限")
                            }, modifier = Modifier.weight(1f)) { Text("发一条测试通知") }
                        }
                    }
                }
            }

            item(key = "sync_hint") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    QmCard(color = QmD.accentBg()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("调课对比怎么工作？", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = QmD.ink())
                            Text(
                                "每次同步教务课表后，会自动和上一次教务课表对比：换教室、调时间、换老师、调周次、停课、新增课程都会在这里留下历史记录，并按课表通知发出提醒（手动加的课不误报）。",
                                fontSize = 12.sp, color = QmD.sub(), lineHeight = 19.sp,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(enabled = !syncing, onClick = onSync) { Text(if (syncing) "同步中…" else "立即同步并对比") }
                                if (records.isNotEmpty()) {
                                    TextButton(onClick = {
                                        changeStore.clear()
                                        reloadRecords()
                                        onNotify("已清空调课历史")
                                    }) { Text("清空历史") }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "records_header") {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    SectionHeader("课表变动历史", subtitle = "共 ${records.size} 次同步记录到变动")
                }
            }

            if (records.isEmpty()) {
                item(key = "empty_changes") {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        EmptyState(
                            icon = Icons.Rounded.Notifications,
                            title = "暂无课表变动记录",
                            description = "同步教务课表后，若相比上一次有调课、换教室或停课，会自动生成记录",
                            actionLabel = if (syncing) null else "立即同步",
                            onAction = if (syncing) null else onSync,
                        )
                    }
                }
            }

            items(records, key = { it.id }) { rec ->
                QmCard(modifier = Modifier.padding(horizontal = 16.dp), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Alarm, contentDescription = null, tint = QmD.accent(), modifier = Modifier.width(16.dp))
                                Text(SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(rec.at)), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                            }
                            Pill("${rec.changes.size} 处变动", QmD.accentBg(), QmD.accent(), fontSize = 10)
                        }
                        if (rec.sourceLabel.isNotBlank()) Text(rec.sourceLabel, fontSize = 11.sp, color = QmD.faint())
                        rec.changes.forEach { ch ->
                            val color = when (ch.type) {
                                "removed" -> QmD.warn()
                                "added" -> QmD.ok()
                                else -> QmD.accent()
                            }
                            Column(Modifier.fillMaxWidth().background(color.copy(alpha = 0.06f), RoundedCornerShape(8.dp)).padding(8.dp)) {
                                Text(ch.summary(), fontSize = 13.sp, color = QmD.ink(), lineHeight = 19.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun <T> scheduleStoreSafe(block: () -> T): T = runCatching { block() }.getOrElse { emptyList<Any>() as T }
