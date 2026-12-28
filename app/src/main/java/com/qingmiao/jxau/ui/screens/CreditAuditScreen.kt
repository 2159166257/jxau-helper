package com.qingmiao.jxau.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.CreditAuditEngine
import com.qingmiao.jxau.data.CreditAuditStore
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import java.util.Locale
import kotlin.math.round
import kotlin.math.roundToInt

private fun formatCredit(v: Double): String =
    if (kotlin.math.abs(v - v.roundToInt()) < 1e-6) v.roundToInt().toString()
    else String.format(Locale.CHINA, "%.1f", v)

private fun roundHalf(v: Double): Double = round(v * 2.0) / 2.0

private fun weekdayText(day: Int): String =
    "周" + "一二三四五六日".getOrElse((day - 1).coerceIn(0, 6)) { '一' }

private fun splitKeywords(raw: String): List<String> =
    raw.split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

@Composable
fun CreditAuditScreen(
    state: PersistedState,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val store = remember { CreditAuditStore(ctx) }

    var templateKey by remember { mutableStateOf(store.selectedTemplateKey) }
    var customBuckets by remember(templateKey, store.selectedTemplateKey) { mutableStateOf(store.buckets()) }
    var secondCredits by remember {
        mutableStateOf(
            if (store.manualSecondCredits > 0) store.manualSecondCredits.toString().trimEnd('0').trimEnd('.') else "",
        )
    }
    var tick by remember { mutableIntStateOf(0) }
    var editingKey by remember { mutableStateOf<String?>(null) }
    var editTargetText by remember { mutableStateOf("") }
    var editKeywordsText by remember { mutableStateOf("") }
    var editCategoriesText by remember { mutableStateOf("") }
    var assigningCourseName by remember { mutableStateOf<String?>(null) }

    val result = remember(state.grades, state.courses, customBuckets, secondCredits, state.settings.targetCredits, tick) {
        CreditAuditEngine.audit(
            state.grades,
            state.courses,
            customBuckets,
            secondCredits.toDoubleOrNull() ?: 0.0,
            state.settings.targetCredits,
        )
    }

    val templates = remember { CreditAuditEngine.templates() }
    val currentTemplate = templates.firstOrNull { it.key == templateKey } ?: templates.firstOrNull()
    val overallRatio = when {
        result.totalTarget > 0.0 -> (result.totalEarned / result.totalTarget).coerceIn(0.0, 1.0).toFloat()
        result.totalEarned > 0.0 -> 1f
        else -> 0f
    }

    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = "毕业学分审计",
            subtitle = "按自定义模板归类学分 · 明确标注非官方审核",
            onBack = onBack,
            trailing = {
                HeroIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "重置当前模板",
                    onClick = {
                        store.resetCurrentTemplate()
                        customBuckets = store.buckets()
                        editingKey = null
                        tick++
                        onNotify("已恢复该参考模板的默认目标与关键词")
                    },
                )
            },
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 3. 顶部强提醒卡
            item(key = "top_warning") {
                QmCard(color = QmD.warn().copy(alpha = 0.10f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "参考估算，不是教务毕业审核结论",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = QmD.warn(),
                        )
                        Text(
                            "学分归类按课程性质/关键词在本机估算。真实培养方案、课程认定与毕业审核请以教务系统及学院教学秘书审核为准。",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = QmD.ink(),
                        )
                    }
                }
            }

            // 4. 总览进度卡
            item(key = "overview_progress") {
                QmCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column {
                                Text("已获总学分（本机估算）", fontSize = 12.sp, color = QmD.sub())
                                Spacer(Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        formatCredit(result.totalEarned),
                                        fontSize = 36.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = QmD.accent(),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "/ ${formatCredit(result.totalTarget)} 学分",
                                        fontSize = 14.sp,
                                        color = QmD.sub(),
                                        modifier = Modifier.padding(bottom = 6.dp),
                                    )
                                }
                            }
                            Pill(
                                text = "完成 ${(overallRatio * 100).roundToInt()}%",
                                containerColor = QmD.accentBg(),
                                contentColor = QmD.accent(),
                                fontSize = 12,
                            )
                        }

                        LinearProgressIndicator(
                            progress = { overallRatio },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = QmD.accent(),
                        )

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("在修中 +${formatCredit(result.totalInProgress)}", fontSize = 12.sp, color = QmD.sub())
                            Text("加在修预计 ${formatCredit(result.totalInProgress)}", fontSize = 12.sp, color = QmD.sub())
                            Text(
                                "预计总学分 ${formatCredit(result.totalEarned + result.totalInProgress)}",
                                fontSize = 12.sp,
                                color = QmD.ink(),
                                fontWeight = FontWeight.Medium,
                            )
                        }

                        if (state.settings.targetCredits > 0.0) {
                            HorizontalDivider(color = QmD.border(), thickness = 1.dp)
                            val targetCredits = state.settings.targetCredits
                            Text(
                                "成绩分析页设置的总目标学分是 ${formatCredit(targetCredits)}",
                                fontSize = 12.sp,
                                color = QmD.sub(),
                            )
                            OutlinedButton(
                                onClick = {
                                    val curSum = customBuckets.sumOf { it.target }
                                    val count = customBuckets.size.coerceAtLeast(1)
                                    val newBuckets = customBuckets.map { b ->
                                        val raw = if (curSum > 0.0) b.target * targetCredits / curSum
                                        else targetCredits / count
                                        b.copy(target = roundHalf(raw).coerceIn(0.0, 300.0))
                                    }
                                    customBuckets = newBuckets
                                    store.saveBuckets(newBuckets)
                                    tick++
                                    onNotify("已将各桶目标按比例调整为总目标 ${formatCredit(targetCredits)}（四舍五入至 0.5）")
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    "将各桶目标按比例调整为总目标 ${formatCredit(targetCredits)}",
                                    fontSize = 12.sp,
                                )
                            }
                        }

                        if (result.duplicateRecordsIgnored > 0) {
                            Text(
                                "已自动合并重修/重复记录 ${result.duplicateRecordsIgnored} 条，同一课程不重复计学分",
                                fontSize = 11.sp,
                                color = QmD.sub(),
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }
            }

            // 5. 二课学分补充卡
            item(key = "second_classroom") {
                QmCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = "第二课堂学分补充",
                            subtitle = "手动填入后会计入「第二课堂」桶的已获学分",
                        )
                        OutlinedTextField(
                            value = secondCredits,
                            onValueChange = { raw ->
                                secondCredits = raw.filter { it.isDigit() || it == '.' }
                                store.manualSecondCredits = secondCredits.toDoubleOrNull() ?: 0.0
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("第二课堂已获学分（可去『赣青二课』页查看后填入）", fontSize = 12.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                    }
                }
            }

            // 6. 模板选择
            item(key = "template_selector") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "选择参考模板",
                        subtitle = "模板目标仅为示例起点，切换后可继续修改并自动保存在本机",
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        templates.forEach { t ->
                            val shortName = t.name.substringBefore("（").substringBefore("(").trim()
                            FilterChip(
                                selected = templateKey == t.key,
                                onClick = {
                                    if (templateKey != t.key) {
                                        store.selectedTemplateKey = t.key
                                        templateKey = t.key
                                        customBuckets = store.buckets()
                                        editingKey = null
                                    }
                                },
                                label = { Text(shortName, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = QmD.accent(),
                                    selectedLabelColor = QmD.card(),
                                ),
                            )
                        }
                    }
                    if (currentTemplate != null) {
                        Text(
                            "当前：${currentTemplate.name} · 请按本专业实际培养方案调整各桶目标与关键词",
                            fontSize = 11.sp,
                            color = QmD.sub(),
                        )
                    }
                }
            }

            item(key = "buckets_header") {
                SectionHeader(
                    title = "各桶学分明细",
                    subtitle = "先按成绩类别关键词匹配，未命中再按课程名关键词匹配",
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // 7. 各桶明细卡
            items(items = result.buckets, key = { "bucket_" + it.bucket.key }) { b ->
                var showCourses by remember(b.bucket.key) { mutableStateOf(false) }
                val isEditing = editingKey == b.bucket.key
                QmCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                b.bucket.label,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = QmD.ink(),
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    if (isEditing) {
                                        editingKey = null
                                    } else {
                                        editingKey = b.bucket.key
                                        editTargetText = formatCredit(b.bucket.target)
                                        editKeywordsText = b.bucket.keywords.joinToString(", ")
                                        editCategoriesText = b.bucket.categories.joinToString(", ")
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    if (isEditing) "收起" else "编辑目标/关键词",
                                    fontSize = 12.sp,
                                    color = QmD.accent(),
                                )
                            }
                        }

                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "已获 ${formatCredit(b.earned)} / 目标 ${formatCredit(b.bucket.target)}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = QmD.ink(),
                                modifier = Modifier.weight(1f),
                            )
                            if (b.gap > 0.0) {
                                Pill(
                                    text = "缺 ${formatCredit(b.gap)}",
                                    containerColor = QmD.warn().copy(alpha = 0.14f),
                                    contentColor = QmD.warn(),
                                )
                            } else {
                                Pill(
                                    text = "已达标",
                                    containerColor = QmD.accentBg(),
                                    contentColor = QmD.accent(),
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { b.progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = QmD.accent(),
                        )

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            if (b.inProgress > 0.0) {
                                Text(
                                    "在修中 +${formatCredit(b.inProgress)}",
                                    fontSize = 12.sp,
                                    color = QmD.accent(),
                                    fontWeight = FontWeight.Medium,
                                )
                            } else {
                                Text("完成 ${(b.progress * 100).roundToInt()}%", fontSize = 12.sp, color = QmD.sub())
                            }
                            Text("预计合计 ${formatCredit(b.projected)}", fontSize = 11.sp, color = QmD.sub())
                        }

                        if (isEditing) {
                            HorizontalDivider(color = QmD.border())
                            OutlinedTextField(
                                value = editTargetText,
                                onValueChange = { raw -> editTargetText = raw.filter { it.isDigit() || it == '.' } },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("目标学分") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            )
                            OutlinedTextField(
                                value = editKeywordsText,
                                onValueChange = { editKeywordsText = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("课程名关键词（逗号分隔）", fontSize = 12.sp) },
                                supportingText = { Text("命中课程名称，可填多个关键词", fontSize = 10.sp) },
                            )
                            OutlinedTextField(
                                value = editCategoriesText,
                                onValueChange = { editCategoriesText = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("成绩类别关键词（逗号分隔）", fontSize = 12.sp) },
                                supportingText = { Text("优先匹配成绩单里的「课程性质/类别」字段", fontSize = 10.sp) },
                            )
                            Button(
                                onClick = {
                                    val parsedTarget = (editTargetText.toDoubleOrNull() ?: b.bucket.target)
                                        .coerceIn(0.0, 300.0)
                                    val kws = splitKeywords(editKeywordsText)
                                    val cats = splitKeywords(editCategoriesText)
                                    val updated = b.bucket.copy(
                                        target = parsedTarget,
                                        keywords = kws,
                                        categories = cats,
                                    )
                                    val newList = customBuckets.map {
                                        if (it.key == b.bucket.key) updated else it
                                    }
                                    customBuckets = newList
                                    store.saveBuckets(newList)
                                    editTargetText = formatCredit(parsedTarget)
                                    editKeywordsText = kws.joinToString(", ")
                                    editCategoriesText = cats.joinToString(", ")
                                    tick++
                                    onNotify("已保存「${b.bucket.label}」设置")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = QmD.accent()),
                            ) {
                                Text("保存本桶设置", fontSize = 13.sp)
                            }
                        }

                        val hitCount = b.earnedCourses.size + b.inProgressCourses.size
                        TextButton(
                            onClick = { showCourses = !showCourses },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                        ) {
                            Text(
                                if (showCourses) "收起命中课程 ($hitCount)" else "查看命中课程 ($hitCount)",
                                fontSize = 12.sp,
                                color = QmD.sub(),
                            )
                        }

                        if (showCourses) {
                            if (b.earnedCourses.isEmpty() && b.inProgressCourses.isEmpty()) {
                                Text("暂无已获或在修课程命中该桶", fontSize = 12.sp, color = QmD.sub())
                            }
                            for (g in b.earnedCourses) {
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            g.courseName,
                                            fontSize = 13.sp,
                                            color = QmD.ink(),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (g.category.isNotBlank()) {
                                            Text(g.category, fontSize = 10.sp, color = QmD.sub())
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "${formatCredit(g.credits)} 学分 · ${g.scoreText} 分",
                                        fontSize = 12.sp,
                                        color = QmD.sub(),
                                    )
                                }
                            }
                            for (c in b.inProgressCourses) {
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        c.name,
                                        fontSize = 13.sp,
                                        color = QmD.ink(),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "${formatCredit(c.credits ?: 0.0)} 学分 · ${weekdayText(c.day)} 第 ${c.start} 节（在修）",
                                        fontSize = 12.sp,
                                        color = QmD.accent(),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 8. 未归类课程卡
            if (result.uncategorizedEarned.isNotEmpty() || result.uncategorizedInProgress.isNotEmpty()) {
                item(key = "uncategorized_card") {
                    QmCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("未归类课程", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                            Text(
                                "以下课程没有匹配到当前任何桶的关键词，可把课程名加入某个桶的关键词（不会影响其它桶已匹配的类别关键词）。",
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = QmD.sub(),
                            )
                            HorizontalDivider(color = QmD.border())
                            for (g in result.uncategorizedEarned) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        g.courseName,
                                        fontSize = 13.sp,
                                        color = QmD.ink(),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("${formatCredit(g.credits)} 学分", fontSize = 11.sp, color = QmD.sub())
                                    TextButton(
                                        onClick = { assigningCourseName = g.courseName },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text("归入…", fontSize = 12.sp, color = QmD.accent())
                                    }
                                }
                            }
                            for (c in result.uncategorizedInProgress) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        c.name,
                                        fontSize = 13.sp,
                                        color = QmD.ink(),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "${formatCredit(c.credits ?: 0.0)} 学分 · 在修",
                                        fontSize = 11.sp,
                                        color = QmD.sub(),
                                    )
                                    TextButton(
                                        onClick = { assigningCourseName = c.name },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text("归入…", fontSize = 12.sp, color = QmD.accent())
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 9. 未标学分的在修课提醒
            if (result.unestimatedInProgress.isNotEmpty()) {
                item(key = "unestimated_in_progress") {
                    QmCard(color = QmD.warn().copy(alpha = 0.08f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "未标学分的在修课提醒",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = QmD.ink(),
                            )
                            Text(
                                "以下课表课程没有学分字段（例如手动添加的课程），未计入在修学分；可在课表编辑里补充学分",
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = QmD.warn(),
                            )
                            for (c in result.unestimatedInProgress) {
                                Text(
                                    "· ${c.name}（${weekdayText(c.day)} 第 ${c.start} 节）",
                                    fontSize = 13.sp,
                                    color = QmD.ink(),
                                )
                            }
                        }
                    }
                }
            }

            // 10. 需重修提醒
            if (result.failedOnly.isNotEmpty()) {
                item(key = "failed_only_card") {
                    QmCard(color = QmD.warn().copy(alpha = 0.12f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "需重修 / 补考课程提醒",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = QmD.warn(),
                            )
                            Text(
                                "这些课程当前没有及格成绩记录，不计入已获学分，请留意补考/重修安排",
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = QmD.ink(),
                            )
                            HorizontalDivider(color = QmD.warn().copy(alpha = 0.2f))
                            for (g in result.failedOnly) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        g.courseName,
                                        fontSize = 13.sp,
                                        color = QmD.ink(),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "${g.scoreText.ifBlank { "未通过" }} 分 · ${formatCredit(g.credits)} 学分",
                                        fontSize = 12.sp,
                                        color = QmD.warn(),
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 11. 如何核对官方毕业学分
            item(key = "official_guide") {
                QmCard(color = QmD.accentBg()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "如何核对官方毕业学分",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = QmD.accent(),
                        )
                        Text(
                            "1. 登录学校教务系统，进入「培养方案 / 执行计划」或「毕业资格审核（学业完成度）」页面。\n" +
                                "2. 对照官方执行计划查看各课程模块的应修学分、已修学分及缺项课程。\n" +
                                "3. 课程替代、学分认定与免修等以学院教学秘书及教务处审核为准，本页仅作个人日常查漏参考。",
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = QmD.ink(),
                        )
                    }
                }
            }
        }
    }

    val targetCourse = assigningCourseName
    if (targetCourse != null) {
        AlertDialog(
            onDismissRequest = { assigningCourseName = null },
            title = { Text("归入到指定桶", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("选择「$targetCourse」要归入的桶：", fontSize = 12.sp, color = QmD.sub())
                    for (bkt in customBuckets.filter { it.key != "second" }) {
                        OutlinedButton(
                            onClick = {
                                val updated = bkt.copy(keywords = (bkt.keywords + targetCourse).distinct())
                                val newList = customBuckets.map {
                                    if (it.key == bkt.key) updated else it
                                }
                                customBuckets = newList
                                store.saveBuckets(newList)
                                assigningCourseName = null
                                tick++
                                onNotify("已把「$targetCourse」加入「${bkt.label}」关键词")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(bkt.label, fontSize = 13.sp)
                        }
                    }
                    Text(
                        "若加入后仍未生效，说明该课成绩类别优先匹配了别的桶，可在上方「编辑目标/关键词」里补充。",
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = QmD.sub(),
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { assigningCourseName = null }) {
                    Text("取消", color = QmD.sub())
                }
            },
        )
    }
}
