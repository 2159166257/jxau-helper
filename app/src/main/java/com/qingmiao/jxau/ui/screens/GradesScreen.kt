package com.qingmiao.jxau.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.GradeRecord
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.computeGradeStats
import com.qingmiao.jxau.data.computeSemesterStats
import com.qingmiao.jxau.ui.components.EmptyState
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmBrand
import com.qingmiao.jxau.ui.theme.gradeTone
import com.qingmiao.jxau.ui.theme.heroBrush
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun GradesScreen(
    state: PersistedState,
    syncing: Boolean,
    onSync: () -> Unit,
    onLogin: () -> Unit,
) {
    val stats = remember(state.grades) { computeGradeStats(state.grades) }
    val semesterStats = remember(state.grades) { computeSemesterStats(state.grades) }
    val semesters = remember(state.grades) { state.grades.map { it.semester }.distinct().sortedDescending() }
    var selectedSemester by rememberSaveable { mutableStateOf("ALL") }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    val effectiveFilter = if (selectedSemester == "ALL" || selectedSemester in semesters) selectedSemester else "ALL"
    val filtered = remember(state.grades, effectiveFilter) {
        if (effectiveFilter == "ALL") state.grades else state.grades.filter { it.semester == effectiveFilter }
    }
    val sorted = remember(filtered) {
        filtered.sortedWith(compareByDescending<GradeRecord> { it.semester }.thenByDescending { it.numericScore ?: -1.0 }.thenBy { it.courseName })
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    ) {
        PageHero(
            title = "成绩单",
            subtitle = if (state.isDemo) "演示数据 · 当前学期成绩概览"
            else "最近同步 ${DateUtils.formatTimestamp(state.lastSyncAt)} · 共 ${state.grades.size} 条记录",
            trailing = {
                HeroIconButton(Icons.Rounded.Refresh, "同步成绩", onSync, enabled = !syncing)
            },
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "summary") {
                GradeSummaryCard(state = state, stats = stats, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp))
            }
            if (state.grades.isNotEmpty()) {
                item(key = "gpa_trend") {
                    QmCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Column {
                            Text("学期趋势", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "GPA 按百分制课程成绩与学分加权估算，同时给出 4.0 与 5.0 两种口径；等级制与通过制课程不参与。结果仅供参考。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 17.sp,
                            )
                            semesterStats.forEach { s ->
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(DateUtils.semesterLabel(s.semester), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(
                                            "${s.courses} 门 · 加权均分 ${s.weightedAverage?.let { String.format(Locale.US, "%.2f", it) } ?: "--"} · 学分 ${formatNumber(s.earnedCredits)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            "GPA ${s.gpa4?.let { String.format(Locale.US, "%.2f", it) } ?: "--"} / 4.0",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            "GPA ${s.gpa5?.let { String.format(Locale.US, "%.2f", it) } ?: "--"} / 5.0",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { ((s.gpa4 ?: 0.0) / 4.0).toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (semesters.isNotEmpty()) {
                item(key = "filters") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item(key = "all") {
                            FilterPill("全部学期", effectiveFilter == "ALL") { selectedSemester = "ALL" }
                        }
                        items(semesters, key = { "sem_$it" }) { semester ->
                            FilterPill(
                                text = DateUtils.semesterLabel(semester),
                                selected = effectiveFilter == semester,
                                onClick = { selectedSemester = semester },
                            )
                        }
                    }
                }
            }

            if (sorted.isEmpty()) {
                item(key = "empty") {
                    QmCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Rounded.BarChart,
                            title = "还没有成绩记录",
                            description = if (state.grades.isEmpty()) "登录教务并完成同步后，成绩会保存在本机供离线查看。\n若教务系统要求先完成评教，请先在网页版教务完成评教。"
                            else "当前筛选条件下没有成绩。",
                            actionLabel = if (state.grades.isEmpty()) (if (state.isDemo) "登录教务" else "重新同步") else null,
                            onAction = if (state.grades.isEmpty()) (if (state.isDemo) onLogin else onSync) else null,
                        )
                    }
                }
            } else {
                item(key = "list_header") {
                    Box(Modifier.padding(horizontal = 20.dp).padding(top = 2.dp)) {
                        SectionHeader(
                            title = "课程明细",
                            subtitle = "共 ${sorted.size} 门 · 点击课程查看成绩构成",
                        )
                    }
                }
                items(sorted, key = { "grade_${it.id}" }) { grade ->
                    GradeCard(
                        grade = grade,
                        expanded = expandedId == grade.id,
                        onClick = { expandedId = if (expandedId == grade.id) null else grade.id },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }

            item(key = "grade_note") {
                Text(
                    if (stats.usesCredits) "加权平均分按百分制课程成绩与学分估算，等级制与通过制课程不参与均分计算；结果仅供参考，以教务系统正式成绩为准。"
                    else "平均分按百分制课程成绩估算，等级制与通过制课程不参与计算；结果仅供参考，以教务系统正式成绩为准。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun GradeSummaryCard(state: PersistedState, stats: com.qingmiao.jxau.data.GradeStats, modifier: Modifier = Modifier) {
    val avg = stats.headlineAverage
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(heroBrush())
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("学业概览", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            if (state.isDemo) {
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.15f)) {
                    Text("示例成绩", color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                }
            } else if (state.grades.isNotEmpty()) {
                Text("共 ${stats.totalCourses} 门课程", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                avg?.let { String.format(Locale.US, "%.2f", it) } ?: "--",
                color = Color.White,
                fontSize = 42.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1).sp,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.padding(bottom = 6.dp)) {
                Text(stats.averageLabel, color = QmBrand.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        avg == null -> "等待成绩数据"
                        stats.usesCredits -> "按学分加权 · 百分制课程"
                        else -> "算术平均 · 百分制课程"
                    },
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 10.sp,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            SummaryStat(Modifier.weight(1f), "已获学分", formatNumber(stats.earnedCredits))
            SummaryStat(Modifier.weight(1f), "课程总数", "${stats.totalCourses}")
            SummaryStat(Modifier.weight(1f), "不及格", "${stats.failedCourses}", highlight = stats.failedCourses > 0)
            SummaryStat(Modifier.weight(1f), "百分制课程", "${stats.numericCourses}")
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            SummaryStat(Modifier.weight(1f), "GPA · 4.0 制", stats.gpa4?.let { String.format(Locale.US, "%.2f", it) } ?: "--")
            SummaryStat(Modifier.weight(1f), "GPA · 5.0 制", stats.gpa5?.let { String.format(Locale.US, "%.2f", it) } ?: "--")
        }
        if (state.grades.isNotEmpty() && !stats.usesCredits) {
            Spacer(Modifier.height(10.dp))
            Text(
                "当前成绩数据未包含学分字段，因此均分与已获学分仅按已有字段估算。",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 10.sp,
                lineHeight = 15.sp,
            )
        }
    }
}

@Composable
private fun SummaryStat(modifier: Modifier, label: String, value: String, highlight: Boolean = false) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = if (highlight) QmBrand.Gold else Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp)
    }
}

private fun formatNumber(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)

@Composable
private fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
    ) {
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun GradeCard(grade: GradeRecord, expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (contentColor, containerColor) = gradeTone(grade.scoreText, grade.passed)
    QmCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp), onClick = onClick) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = containerColor,
                    contentColor = contentColor,
                    modifier = Modifier.height(54.dp).width(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            grade.scoreText.ifBlank { "--" },
                            fontSize = if (grade.scoreText.length > 3) 17.sp else 22.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        grade.courseName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 20.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (grade.category.isNotBlank()) {
                            Pill(
                                grade.category,
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                                MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        if (grade.credits > 0.0) {
                            Pill(
                                "${formatNumber(grade.credits)} 学分",
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (grade.semester.isNotBlank()) {
                            Text(
                                DateUtils.semesterLabel(grade.semester).replace("学年 ", " · "),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth()) {
                        ScoreCell("平时成绩", grade.usualScore, Modifier.weight(1f))
                        ScoreCell("考试成绩", grade.examScore, Modifier.weight(1f))
                        ScoreCell("补考成绩", grade.makeupScore, Modifier.weight(1f))
                        ScoreCell("重修成绩", grade.retakeScore, Modifier.weight(1f))
                    }
                    if (grade.hours.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "学时：${grade.hours}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!grade.passed) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "这门课程暂未通过，请留意补考或重修安排。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.ifBlank { "--" }, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
