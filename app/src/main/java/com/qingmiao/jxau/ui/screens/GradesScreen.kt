package com.qingmiao.jxau.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.GradeRecord
import com.qingmiao.jxau.data.GradeStats
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.SemesterStat
import com.qingmiao.jxau.data.computeGradeStats
import com.qingmiao.jxau.data.computeSemesterStats
import com.qingmiao.jxau.data.AlertEvaluator
import com.qingmiao.jxau.data.AcademicInsights
import com.qingmiao.jxau.ui.components.EmptyState
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono
import com.qingmiao.jxau.ui.theme.gradeTone
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 方案 D「清透仪器舱」学业仪表：
 * 加权均分 / GPA 4.0 大字卡 + 学期趋势折线 + 分数段分布 + 可展开成绩列表。
 */
@Composable
fun GradesScreen(
    state: PersistedState,
    syncing: Boolean,
    onSync: () -> Unit,
    onLogin: () -> Unit,
    onSetTargetCredits: (Double) -> Unit = {},
    onOpenCreditAudit: () -> Unit = {},
) {
    val stats = remember(state.grades) { computeGradeStats(state.grades) }
    val progress = remember(state.grades, state.settings.targetCredits) { AlertEvaluator.academicProgress(state) }
    val semesterStats = remember(state.grades) { computeSemesterStats(state.grades) }
    val semesters = remember(state.grades) { state.grades.map { it.semester }.distinct().sortedDescending() }
    var selectedSemester by rememberSaveable { mutableStateOf("ALL") }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var filterExpanded by remember { mutableStateOf(false) }
    var targetInput by rememberSaveable(state.settings.targetCredits) { mutableStateOf(if (state.settings.targetCredits > 0) state.settings.targetCredits.toString() else "") }
    var gpaScope by rememberSaveable { mutableStateOf(AcademicInsights.GpaScope.ALL) }
    val scopedGpa = remember(state.grades, gpaScope) { AcademicInsights.computeGpa(state.grades, gpaScope) }
    val effectiveFilter = if (selectedSemester == "ALL" || selectedSemester in semesters) selectedSemester else "ALL"
    val filtered = remember(state.grades, effectiveFilter) {
        if (effectiveFilter == "ALL") state.grades else state.grades.filter { it.semester == effectiveFilter }
    }
    val sorted = remember(filtered) {
        filtered.sortedWith(compareByDescending<GradeRecord> { it.semester }.thenByDescending { it.numericScore ?: -1.0 }.thenBy { it.courseName })
    }

    Column(modifier = Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = "成绩单 · Analytics",
            subtitle = if (state.isDemo) "演示数据 · 学业指标概览"
            else "最近同步 ${DateUtils.formatTimestamp(state.lastSyncAt)} · ${stats.totalCourses} 门课程",
            trailing = {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = QmD.accentBg(),
                    contentColor = QmD.accent(),
                    modifier = Modifier.height(30.dp),
                ) {
                    Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text("4.0 制", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
                    }
                }
                Spacer(Modifier.width(6.dp))
                HeroIconButton(Icons.Rounded.Refresh, "同步成绩", onSync, enabled = !syncing)
            },
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "analytics") {
                AnalyticsCard(
                    stats = stats,
                    semesterStats = semesterStats,
                    grades = state.grades,
                    isDemo = state.isDemo,
                    scoped = scopedGpa,
                    gpaScope = gpaScope,
                    onScopeChange = { gpaScope = it },
                )
            }
            item(key = "credit_audit_entry") {
                QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp), onClick = onOpenCreditAudit) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("毕业学分审计", fontWeight = FontWeight.SemiBold, color = QmD.ink())
                            Text("按专业模板核对各类学分桶与毕业缺口（自评估算）", style = MaterialTheme.typography.bodySmall, color = QmD.sub())
                        }
                        Text("查看 →", color = QmD.accent(), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (state.grades.isNotEmpty()) {
                item(key = "academic_flags") {
                    val failed = AcademicInsights.failedGrades(state.grades)
                    val retakes = AcademicInsights.retakeGrades(state.grades)
                    val grouped = AcademicInsights.gradeGroups(state.grades)
                    QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Column {
                            Text("挂科与重修追踪", fontWeight = FontWeight.SemiBold, color = QmD.ink())
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Pill("未通过 ${failed.size}", QmD.dangerBg(), QmD.danger(), fontSize = 10)
                                Pill("补考/重修 ${retakes.size}", QmD.accentBg(), QmD.accent(), fontSize = 10)
                                Pill("同名课程多次记录 ${grouped.size}", QmD.borderSoft(), QmD.sub(), fontSize = 10)
                            }
                            if (failed.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "待处理：" + failed.take(4).joinToString(" · ") { it.courseName },
                                    color = QmD.danger(), fontSize = 10.5.sp, lineHeight = 16.sp,
                                )
                            }
                            if (retakes.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "重修/补考：" + retakes.take(4).joinToString(" · ") { it.courseName },
                                    color = QmD.sub(), fontSize = 10.5.sp, lineHeight = 16.sp,
                                )
                            }
                            if (failed.isEmpty() && retakes.isEmpty() && grouped.isEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("当前成绩没有挂科、补考或重修记录。", color = QmD.sub(), fontSize = 10.5.sp)
                            }
                        }
                    }
                }
            }
            item(key = "academic_progress") {
                QmCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("学业进度", fontWeight = FontWeight.SemiBold, color = QmD.ink(), modifier = Modifier.weight(1f))
                            Text("已获 ${String.format(Locale.US, "%.1f", progress.earnedCredits)} 学分 · GPA ${String.format(Locale.US, "%.2f", progress.gpa)}", style = MaterialTheme.typography.bodySmall, color = QmD.sub())
                        }
                        Spacer(Modifier.height(9.dp))
                        if (progress.targetCredits > 0) {
                            LinearProgressIndicator(progress = { progress.progress / 100f }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)), color = QmD.accent(), trackColor = QmD.accentBg())
                            Spacer(Modifier.height(6.dp))
                            Text("目标 ${String.format(Locale.US, "%.1f", progress.targetCredits)} 学分 · 已完成 ${progress.progress}%", style = MaterialTheme.typography.labelSmall, color = QmD.sub())
                        } else {
                            Text("设置毕业目标学分后即可查看完成进度", style = MaterialTheme.typography.bodySmall, color = QmD.sub())
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = targetInput,
                                onValueChange = { targetInput = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                                label = { Text("目标学分") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { onSetTargetCredits(targetInput.toDoubleOrNull() ?: 0.0) }, shape = RoundedCornerShape(12.dp)) { Text("保存") }
                        }
                    }
                }
            }

            if (semesters.isNotEmpty()) {
                item(key = "filters") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip("全部课程 ${sorted.size}", effectiveFilter == "ALL") { selectedSemester = "ALL" }
                            if (semesters.isNotEmpty()) {
                                FilterChip("本学期", effectiveFilter == semesters.first()) { selectedSemester = semesters.first() }
                            }
                            if (filterExpanded) {
                                semesters.drop(1).forEach { sem ->
                                    FilterChip(DateUtils.semesterLabel(sem).replace("学年 ", " · "), effectiveFilter == sem) { selectedSemester = sem }
                                }
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            onClick = { filterExpanded = !filterExpanded },
                            shape = RoundedCornerShape(11.dp),
                            color = if (filterExpanded) QmD.accentBg() else QmD.card(),
                            contentColor = if (filterExpanded) QmD.accent() else QmD.sub(),
                            border = BorderStroke(1.dp, QmD.border()),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.FilterList, contentDescription = "全部学期", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if (sorted.isEmpty()) {
                item(key = "empty") {
                    QmCard {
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
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("课程明细", color = QmD.ink(), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text("${sorted.size} COURSES", color = QmD.faint(), fontSize = 10.sp, fontFamily = QmMono)
                        Spacer(Modifier.weight(1f))
                        Text("点击展开成绩构成", color = QmD.faint(), fontSize = 10.sp)
                    }
                }
                items(sorted, key = { "grade_${it.id}" }) { grade ->
                    GradeAnalogRow(
                        grade = grade,
                        expanded = expandedId == grade.id,
                        retake = AcademicInsights.isRetakeOrMakeup(grade),
                        onClick = { expandedId = if (expandedId == grade.id) null else grade.id },
                    )
                }
            }

            item(key = "grade_note") {
                Text(
                    if (stats.usesCredits) "加权平均分按百分制课程成绩与学分估算，等级制与通过制课程不参与均分计算；结果仅供参考，以教务系统正式成绩为准。"
                    else "平均分按百分制课程成绩估算，等级制与通过制课程不参与计算；结果仅供参考，以教务系统正式成绩为准。",
                    color = QmD.faint(),
                    fontSize = 10.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun AnalyticsCard(
    stats: GradeStats,
    semesterStats: List<SemesterStat>,
    grades: List<GradeRecord>,
    isDemo: Boolean,
    scoped: AcademicInsights.GpaResult,
    gpaScope: AcademicInsights.GpaScope,
    onScopeChange: (AcademicInsights.GpaScope) -> Unit,
) {
    val avg = scoped.weightedAverage
    val gpa = scoped.gpa4
    val sortedAsc = semesterStats.sortedBy { it.semester }
    QmCard(contentPadding = PaddingValues(18.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("WEIGHTED AVG", color = QmD.sub(), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
                Spacer(Modifier.weight(1f))
                if (isDemo) Pill("示例成绩", QmD.accentBg(), QmD.accent(), fontSize = 10)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AcademicInsights.GpaScope.entries.forEach { scope ->
                    FilterChip(scope.label, gpaScope == scope) { onScopeChange(scope) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(
                        avg?.let { String.format(Locale.US, "%.2f", it) } ?: "--",
                        color = QmD.ink(),
                        fontSize = 46.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = QmMono,
                        letterSpacing = (-1.5).sp,
                        lineHeight = 50.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        gpaScope.label + " · " + if (stats.usesCredits) "按学分加权" else "算术平均",
                        color = QmD.sub(),
                        fontSize = 10.5.sp,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("GPA / 4.0", color = QmD.sub(), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        gpa?.let { String.format(Locale.US, "%.2f", it) } ?: "--",
                        color = QmD.accent(),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = QmMono,
                        lineHeight = 30.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (scoped.gpa5 != null && scoped.gpa4 != null) {
                        Text(
                            "▲ +${String.format(Locale.US, "%.1f", (scoped.gpa5 - scoped.gpa4).coerceAtLeast(0.0))} pts · 5.0 ${String.format(Locale.US, "%.2f", scoped.gpa5)}",
                            color = QmD.ok(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = QmMono,
                        )
                    }
                }
            }

            if (sortedAsc.size >= 2) {
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(76.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val values = sortedAsc.map { it.weightedAverage ?: it.gpa4?.let { g -> g * 25.0 } ?: 0.0 }
                        val minV = (values.minOrNull() ?: 0.0) - 2.0
                        val maxV = (values.maxOrNull() ?: 100.0) + 2.0
                        val span = (maxV - minV).coerceAtLeast(1.0)
                        val stepX = if (values.size > 1) size.width / (values.size - 1) else 0f
                        val pts = values.mapIndexed { i, v ->
                            Offset(
                                x = i * stepX,
                                y = size.height - (((v - minV) / span).toFloat() * (size.height - 12f) + 6f),
                            )
                        }
                        val fill = Path().apply {
                            moveTo(0f, size.height)
                            pts.forEach { lineTo(it.x, it.y) }
                            lineTo(size.width, size.height)
                            close()
                        }
                        drawPath(
                            path = fill,
                            brush = Brush.verticalGradient(listOf(QmD.Accent.copy(alpha = 0.18f), QmD.Accent.copy(alpha = 0.0f))),
                        )
                        val line = Path().apply {
                            pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
                        }
                        drawPath(path = line, color = QmD.Accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                        pts.forEach { p ->
                            drawCircle(color = QmD.White, radius = 4.dp.toPx(), center = p)
                            drawCircle(color = QmD.Accent, radius = 2.5.dp.toPx(), center = p)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    sortedAsc.forEach { sem ->
                        Text(
                            DateUtils.semesterLabel(sem.semester).replace("学年 ", "").take(8),
                            color = QmD.faint(),
                            fontSize = 9.sp,
                            fontFamily = QmMono,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = QmD.borderSoft())
            Spacer(Modifier.height(10.dp))

            val numeric = grades.mapNotNull { it.numericScore }
            val bands = listOf(
                "90–100" to numeric.count { it >= 90.0 },
                "80–89" to numeric.count { it >= 80.0 && it < 90.0 },
                "70–79" to numeric.count { it >= 70.0 && it < 80.0 },
            )
            val maxBand = bands.maxOf { it.second }.coerceAtLeast(1)
            bands.forEach { (label, count) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = QmD.sub(), fontSize = 10.sp, fontFamily = QmMono, modifier = Modifier.width(48.dp))
                    Box(
                        Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)).background(QmD.borderSoft()),
                    ) {
                        Box(
                            Modifier.fillMaxWidth(fraction = (count.toFloat() / maxBand).coerceIn(0f, 1f))
                                .height(6.dp).clip(RoundedCornerShape(50)).background(QmD.Accent),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("$count", color = QmD.ink(), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono, modifier = Modifier.width(24.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = QmD.borderSoft())
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                MiniStat(Modifier.weight(1f), "已获学分", formatNumber(stats.earnedCredits))
                MiniStat(Modifier.weight(1f), "课程总数", "${stats.totalCourses}")
                MiniStat(Modifier.weight(1f), "不及格", "${stats.failedCourses}", danger = stats.failedCourses > 0)
                MiniStat(Modifier.weight(1f), "计入口径", "${scoped.courses} 门")
            }
        }
    }
}

@Composable
private fun MiniStat(modifier: Modifier, label: String, value: String, danger: Boolean = false) {
    Column(modifier = modifier) {
        Text(value, color = if (danger) QmD.danger() else QmD.ink(), fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = QmMono)
        Spacer(Modifier.height(1.dp))
        Text(label, color = QmD.sub(), fontSize = 10.sp)
    }
}

@Composable
private fun FilterChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) QmD.ink() else QmD.card(),
        contentColor = if (selected) QmD.card() else QmD.sub(),
        border = BorderStroke(1.dp, if (selected) QmD.ink() else QmD.border()),
    ) {
        Text(
            text,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun GradeAnalogRow(grade: GradeRecord, expanded: Boolean, retake: Boolean = false, onClick: () -> Unit) {
    val (tone, toneBg) = gradeTone(grade.scoreText, grade.passed)
    val numeric = grade.numericScore
    val point = numeric?.let { com.qingmiao.jxau.data.gradePoint4(it) }
    QmCard(contentPadding = PaddingValues(12.dp), onClick = onClick) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = toneBg,
                    contentColor = tone,
                    modifier = Modifier.width(58.dp).height(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            grade.scoreText.ifBlank { "--" },
                            fontSize = if (grade.scoreText.length > 3) 15.sp else 19.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = QmMono,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        grade.courseName,
                        color = QmD.ink(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    val meta = listOfNotNull(
                        if (grade.credits > 0.0) "CREDIT ${formatNumber(grade.credits)}" else null,
                        grade.category.ifBlank { null },
                        DateUtils.semesterLabel(grade.semester).replace("学年 ", " · ").ifBlank { null },
                    ).joinToString(" · ")
                    Text(
                        meta,
                        color = QmD.sub(),
                        fontSize = 9.5.sp,
                        fontFamily = QmMono,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!grade.passed || retake) {
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            if (!grade.passed) Pill("未通过", QmD.dangerBg(), QmD.danger(), fontSize = 9)
                            if (retake) Pill("补考/重修", QmD.accentBg(), QmD.accent(), fontSize = 9)
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        point?.let { String.format(Locale.US, "%.2f", it) } ?: "--",
                        color = QmD.sub(),
                        fontSize = 10.sp,
                        fontFamily = QmMono,
                    )
                    Spacer(Modifier.height(2.dp))
                    Icon(
                        if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "收起" else "展开",
                        tint = QmD.faint(),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = QmD.borderSoft())
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth()) {
                        ScoreCell("平时成绩", grade.usualScore, Modifier.weight(1f))
                        ScoreCell("考试成绩", grade.examScore, Modifier.weight(1f))
                        ScoreCell("补考成绩", grade.makeupScore, Modifier.weight(1f))
                        ScoreCell("重修成绩", grade.retakeScore, Modifier.weight(1f))
                    }
                    if (grade.hours.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("学时：${grade.hours}", color = QmD.sub(), fontSize = 10.5.sp)
                    }
                    if (!grade.passed) {
                        Spacer(Modifier.height(8.dp))
                        Text("这门课程暂未通过，请留意补考或重修安排。", color = QmD.danger(), fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.ifBlank { "--" }, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = QmD.ink(), fontFamily = QmMono)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.sp, color = QmD.sub())
    }
}

private fun formatNumber(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
