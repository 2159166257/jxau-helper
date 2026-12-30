package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.ExamRecord
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.ui.components.EmptyState
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground
import com.qingmiao.jxau.ui.theme.QmMono
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Composable
fun ExamsScreen(
    state: PersistedState,
    syncing: Boolean,
    onSync: () -> Unit,
    onLogin: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val now = LocalDateTime.now()
    val today = LocalDate.now()
    val sorted = remember(state.exams) { DateUtils.sortExams(state.exams) }
    val upcoming = sorted.filter { exam ->
        val end = DateUtils.examEndDateTime(exam)
        end == null || !end.isBefore(now)
    }
    val past = sorted.filter { exam ->
        val end = DateUtils.examEndDateTime(exam)
        end != null && end.isBefore(now)
    }.sortedByDescending { DateUtils.examStartDateTime(it) }
    val scheduled = upcoming.filter { DateUtils.examStartDateTime(it) != null }
    val unscheduled = upcoming.filter { DateUtils.examStartDateTime(it) == null }
    val nextExam = scheduled.firstOrNull()

    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero(
            title = "考试安排",
            subtitle = if (state.isDemo) "演示数据 · 下一场考试倒计时"
            else "${state.semester.termName.ifBlank { "当前学期" }} · 最近同步 ${DateUtils.formatTimestamp(state.lastSyncAt)}",
            onBack = onBack,
            trailing = {
                HeroIconButton(Icons.Rounded.Refresh, "同步考试安排", onSync, enabled = !syncing)
            },
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(top = 16.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (sorted.isEmpty()) {
                item(key = "exams_empty") {
                    QmCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
                        EmptyState(
                            icon = Icons.AutoMirrored.Rounded.Assignment,
                            title = "还没有考试安排",
                            description = "教务系统暂未返回考试数据。期末安排公布后重新同步即可，\n也可以先查看教务处官网的最新通知。",
                            actionLabel = if (state.isDemo) "登录教务" else "重新同步",
                            onAction = if (state.isDemo) onLogin else onSync,
                        )
                    }
                }
            } else {
                if (nextExam != null) {
                    item(key = "next_exam") {
                        val dt = DateUtils.examStartDateTime(nextExam)!!
                        val days = ChronoUnit.DAYS.between(today, dt.toLocalDate()).coerceAtLeast(0)
                        NextExamBanner(
                            exam = nextExam,
                            daysLeft = days,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
                if (scheduled.isNotEmpty()) {
                    item(key = "upcoming_header") {
                        Box(Modifier.padding(horizontal = 20.dp)) {
                            SectionHeader("即将到来", subtitle = "共 ${scheduled.size} 场 · 按开考时间排序")
                        }
                    }
                    items(scheduled, key = { "up_${it.id}" }) { exam ->
                        ExamCard(exam, upcoming = true, modifier = Modifier.padding(horizontal = 20.dp))
                    }
                }
                if (unscheduled.isNotEmpty()) {
                    item(key = "unscheduled_header") {
                        Box(Modifier.padding(horizontal = 20.dp).padding(top = 6.dp)) {
                            SectionHeader("时间待定", subtitle = "共 ${unscheduled.size} 场 · 教务尚未排定具体场次，请留意教务处通知")
                        }
                    }
                    items(unscheduled, key = { "tbd_${it.id}" }) { exam ->
                        ExamCard(exam, upcoming = true, modifier = Modifier.padding(horizontal = 20.dp))
                    }
                }
                if (past.isNotEmpty()) {
                    item(key = "past_header") {
                        Box(Modifier.padding(horizontal = 20.dp).padding(top = 6.dp)) {
                            SectionHeader("已结束", subtitle = "共 ${past.size} 场")
                        }
                    }
                    items(past, key = { "past_${it.id}" }) { exam ->
                        ExamCard(exam, upcoming = false, modifier = Modifier.padding(horizontal = 20.dp))
                    }
                }
                item(key = "exam_note") {
                    Text(
                        "考试时间、地点以学校教务系统和监考老师正式通知为准，请提前 20 分钟到达考场并携带有效证件。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NextExamBanner(exam: ExamRecord, daysLeft: Long, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(QmD.card())
            .border(1.dp, QmD.border(), RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("NEXT EXAM · 下一场考试", color = QmD.sub(), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
            Spacer(Modifier.height(5.dp))
            Text(
                exam.name,
                color = QmD.ink(),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 25.sp,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                examTimeLabel(exam) + if (exam.room.isNotBlank()) " · ${exam.room}" else "",
                color = QmD.sub(),
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 17.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Surface(shape = RoundedCornerShape(14.dp), color = QmD.accentBg(), contentColor = QmD.accent()) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (daysLeft == 0L) "今天" else "$daysLeft",
                    color = if (daysLeft == 0L) QmD.danger() else QmD.accent(),
                    fontSize = if (daysLeft == 0L) 20.sp else 30.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = QmMono,
                    maxLines = 1,
                )
                Text(if (daysLeft == 0L) "开考" else "天后", color = QmD.sub(), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun ExamCard(exam: ExamRecord, upcoming: Boolean, modifier: Modifier = Modifier) {
    val dt = DateUtils.examDateTime(exam)
    QmCard(
        modifier = modifier.fillMaxWidth().alpha(if (upcoming) 1f else 0.64f),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (upcoming) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (upcoming) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(64.dp).height(68.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    if (dt != null) {
                        Text("${dt.monthValue}月", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Text("${dt.dayOfMonth}", fontSize = 23.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp)
                        Text(DateUtils.weekdayShort(dt.dayOfWeek.value), fontSize = 10.sp)
                    } else {
                        Icon(Icons.Rounded.Event, contentDescription = null, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.height(3.dp))
                        Text("待定", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        exam.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 20.sp,
                        modifier = Modifier.weight(1f),
                    )
                    if (!upcoming) {
                        Spacer(Modifier.width(6.dp))
                        Pill("已结束", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(8.dp))
                IconLine(Icons.Rounded.Schedule, examTimeLabel(exam))
                Spacer(Modifier.height(5.dp))
                IconLine(Icons.Rounded.LocationOn, "考场：" + exam.room.ifBlank { "待定" })
                if (exam.invigilator.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    IconLine(Icons.Rounded.Person, "监考：" + exam.invigilator)
                }
                if (exam.type.isNotBlank() || exam.category.isNotBlank()) {
                    Spacer(Modifier.height(9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (exam.type.isNotBlank()) {
                            Pill(
                                exam.type,
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                                MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        if (exam.category.isNotBlank()) {
                            Pill(
                                exam.category,
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                                MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun examTimeLabel(exam: ExamRecord): String {
    val s = exam.time.ifBlank { return "考试时间待定" }
    return if (s.contains("（")) s.substringBefore("（").trim() else s
}

@Composable
private fun IconLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 16.sp,
        )
    }
}
