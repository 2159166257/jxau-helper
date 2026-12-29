package com.qingmiao.jxau.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.FitnessStandard
import com.qingmiao.jxau.data.RunProgress
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import java.util.Locale

@Composable
fun FitnessScreen(
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    onOpenRun: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("fitness_ui_state", android.content.Context.MODE_PRIVATE) }

    var tab by rememberSaveable { mutableStateOf(0) }
    var male by remember { mutableStateOf(prefs.getBoolean("male", true)) }
    var senior by remember { mutableStateOf(prefs.getBoolean("senior", false)) }
    var heightCm by remember { mutableStateOf(prefs.getString("height", "") ?: "") }
    var weightKg by remember { mutableStateOf(prefs.getString("weight", "") ?: "") }
    var values by remember {
        mutableStateOf(
            mapOf(
                "lung" to (prefs.getString("k_lung", "") ?: ""),
                "run50" to (prefs.getString("k_run50", "") ?: ""),
                "sitReach" to (prefs.getString("k_sitReach", "") ?: ""),
                "jump" to (prefs.getString("k_jump", "") ?: ""),
                "strength" to (prefs.getString("k_strength", "") ?: ""),
                "endurance" to (prefs.getString("k_endurance", "") ?: ""),
            ),
        )
    }

    val bmi = FitnessStandard.computeBmi(heightCm, weightKg)
    val summary = remember(values, male, senior, heightCm, weightKg) {
        FitnessStandard.evaluate(values, male, senior, heightCm, weightKg)
    }

    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = "体测评分与乐跑记账",
            subtitle = "《国家学生体质健康标准》评分表估算 · 乐跑里程本地统计",
            onBack = onBack,
        )
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("体测分数自测" to 0, "乐跑里程进度" to 1).forEach { (label, idx) ->
                FilterChip(
                    selected = tab == idx,
                    onClick = { tab = idx },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = QmD.accent(), selectedLabelColor = QmD.card()),
                )
            }
        }

        if (tab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "hero_summary") {
                    QmCard(color = QmD.accentBg()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                                Column {
                                    Text("估算总分（满分 100 + 附加分 20）", fontSize = 12.sp, color = QmD.sub())
                                    Text(String.format(Locale.CHINA, "%.1f", summary.estimatedTotal), fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = QmD.accent())
                                }
                                Pill(summary.grade, QmD.card(), when (summary.grade) {
                                    "优秀", "良好" -> QmD.ok()
                                    "及格" -> QmD.accent()
                                    else -> QmD.warn()
                                }, fontSize = 14)
                            }
                            LinearProgressIndicator(
                                progress = { (summary.estimatedTotal / 100.0).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = QmD.accent(),
                            )
                            Text(summary.progressLabel, fontSize = 12.sp, color = QmD.sub())
                            Text("BMI 指数：" + (bmi?.let { String.format(Locale.CHINA, "%.2f", it) } ?: "填身高体重后自动计算") + "（填入下方身高体重后自动计入 BMI 项）", fontSize = 11.sp, color = QmD.faint())
                        }
                    }
                }

                item(key = "profile_chips") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = male, onClick = { male = true; prefs.edit().putBoolean("male", true).apply() }, label = { Text("男生标准") })
                            FilterChip(selected = !male, onClick = { male = false; prefs.edit().putBoolean("male", false).apply() }, label = { Text("女生标准") })
                            Spacer(Modifier.width(12.dp))
                            FilterChip(selected = !senior, onClick = { senior = false; prefs.edit().putBoolean("senior", false).apply() }, label = { Text("大一 / 大二") })
                            FilterChip(selected = senior, onClick = { senior = true; prefs.edit().putBoolean("senior", true).apply() }, label = { Text("大三 / 大四") })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = heightCm,
                                onValueChange = { heightCm = it.filter { ch -> ch.isDigit() || ch == '.' }; prefs.edit().putString("height", heightCm).apply() },
                                modifier = Modifier.weight(1f),
                                label = { Text("身高 (cm)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            )
                            OutlinedTextField(
                                value = weightKg,
                                onValueChange = { weightKg = it.filter { ch -> ch.isDigit() || ch == '.' }; prefs.edit().putString("weight", weightKg).apply() },
                                modifier = Modifier.weight(1f),
                                label = { Text("体重 (kg)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            )
                        }
                    }
                }

                item(key = "items_header") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("分项成绩录入", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = QmD.ink())
                        TextButton(onClick = {
                            values = values.mapValues { "" }
                            prefs.edit().clear().apply()
                            heightCm = ""
                            weightKg = ""
                            onNotify("已清空体测自测输入")
                        }) { Text("清空重填", fontSize = 12.sp) }
                    }
                }

                val specs = FitnessStandard.items(male)
                items(specs, key = { it.key }) { spec ->
                    if (spec.key == "bmi") {
                        QmCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("BMI 身体质量指数", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = QmD.ink())
                                    Pill("权重 ${(spec.weight * 100).toInt()}%", QmD.accentBg(), QmD.accent(), fontSize = 10)
                                }
                                val ir = summary.items.firstOrNull { it.key == "bmi" }
                                Text(
                                    if (bmi != null) "当前 BMI = ${String.format(Locale.CHINA, "%.2f", bmi)} · ${ir?.score ?: 0} 分（权重折算 ${String.format(Locale.CHINA, "%.2f", ir?.weighted ?: 0.0)} 分）" else "在上方输入身高和体重后自动评分",
                                    fontSize = 12.sp, color = QmD.sub(),
                                )
                            }
                        }
                    } else {
                        val ir = summary.items.firstOrNull { it.key == spec.key }
                        QmCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(spec.label, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = QmD.ink())
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Pill("权重 ${(spec.weight * 100).toInt()}%", QmD.accentBg(), QmD.accent(), fontSize = 10)
                                        val sc = ir?.score
                                        if (sc != null) Pill("$sc 分", QmD.card(), if (sc >= 60) QmD.ok() else QmD.warn(), fontSize = 11)
                                    }
                                }
                                OutlinedTextField(
                                    value = values[spec.key] ?: "",
                                    onValueChange = { newVal ->
                                        val clean = if (spec.key == "endurance") {
                                            newVal.filter { it.isDigit() || it == '.' || it == ':' || it == '：' }
                                        } else {
                                            newVal.filter { it.isDigit() || it == '.' }
                                        }
                                        values = values.toMutableMap().apply { put(spec.key, clean) }
                                        prefs.edit().putString("k_${spec.key}", clean).apply()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text("${spec.placeholder}（单位：${spec.unit}）", fontSize = 12.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                )
                                if (ir != null && ir.rawText.isNotBlank()) {
                                    Text(
                                        "权重得分 ${String.format(Locale.CHINA, "%.2f", ir.weighted)} 分" + if (ir.bonus > 0) " · 含加分 ${ir.bonus}" else "",
                                        fontSize = 11.sp, color = QmD.faint(),
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "fitness_note") {
                    QmCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = QmD.accent())
                            Text(
                                "说明：本页按教育部《国家学生体质健康标准》大学组评分表本地计算，结果仅供日常锻炼参考，不能替代学校官方体测成绩。身高体重、各项输入仅保存在本机。",
                                fontSize = 12.sp, color = QmD.sub(), lineHeight = 18.sp,
                            )
                        }
                    }
                }
            }
        } else {
            RunTrackerTab(onNotify, onOpenRun)
        }
    }
}

@Composable
private fun RunTrackerTab(onNotify: (String) -> Unit, onOpenRun: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    var progress by remember { mutableStateOf(RunProgress.load(ctx)) }
    var inputKm by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "run_progress") {
            QmCard(color = QmD.accentBg()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DirectionsRun, contentDescription = null, tint = QmD.accent())
                        Spacer(Modifier.width(8.dp))
                        Text("乐跑目标：${progress.targetKm} km", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = QmD.ink())
                    }
                    Text(
                        "已计有效 ${String.format(Locale.CHINA, "%.2f", progress.completedKm)} km · 还差 ${String.format(Locale.CHINA, "%.2f", progress.remainingKm)} km",
                        fontSize = 14.sp, color = QmD.sub(),
                    )
                    LinearProgressIndicator(progress = { progress.ratio }, modifier = Modifier.fillMaxWidth().height(10.dp), color = QmD.accent())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("完成度 ${(progress.ratio * 100).toInt()}%", fontSize = 12.sp, color = QmD.accent(), fontWeight = FontWeight.Bold)
                        Text("已记 ${progress.effectiveSessions} 次", fontSize = 12.sp, color = QmD.sub())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30.0, 40.0, 45.0, 60.0).forEach { target ->
                            FilterChip(
                                selected = progress.targetKm == target,
                                onClick = {
                                    progress = progress.copy(targetKm = target)
                                    RunProgress.save(ctx, progress)
                                },
                                label = { Text("${target.toInt()}km", fontSize = 11.sp) },
                            )
                        }
                    }
                }
            }
        }

        item(key = "add_run") {
            QmCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("记一次跑步")
                    Text("按常见的乐跑规则折算参考：每日最多计入 ${progress.maxKmPerDay} km（仅供参考，具体以学校体育部最新规定为准）。", fontSize = 12.sp, color = QmD.sub(), lineHeight = 18.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = inputKm,
                            onValueChange = { inputKm = it.filter { c -> c.isDigit() || c == '.' } },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("例如 3.2（km）") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        Button(onClick = {
                            val km = inputKm.toDoubleOrNull()
                            if (km == null || km <= 0.0 || km > 30.0) {
                                onNotify("请输入 0~30 之间的有效公里数")
                            } else {
                                val next = progress.addRecord(km)
                                RunProgress.save(ctx, next)
                                progress = next
                                inputKm = ""
                                val counted = next.notes.firstOrNull()?.countedKm ?: km
                                onNotify("已记录：本次实跑 $km km，折算计入 $counted km")
                            }
                        }) { Text("记一笔") }
                    }
                }
            }
        }

        if (onOpenRun != null) {
            item(key = "gps_run_entry") {
                QmCard(onClick = onOpenRun, color = QmD.accentBg()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DirectionsRun, contentDescription = null, tint = QmD.accent())
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("本地 GPS 乐跑轨迹", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = QmD.ink())
                            Text("实时配速 · 每公里分段 · 轨迹预览 · 记录本机保存（非学校官方成绩）", fontSize = 11.sp, color = QmD.sub(), lineHeight = 16.sp)
                        }
                        Text("进入 ›", fontSize = 12.sp, color = QmD.accent(), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item(key = "recent_header") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("最近记录（本地记账）", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = QmD.ink())
                if (progress.notes.isNotEmpty()) {
                    TextButton(onClick = {
                        progress = RunProgress(targetKm = progress.targetKm)
                        RunProgress.save(ctx, progress)
                        onNotify("乐跑本地记账已清零")
                    }) { Text("清零", fontSize = 12.sp, color = QmD.warn()) }
                }
            }
        }

        items(progress.notes, key = { "${it.date}_${it.hashCode()}" }) { r ->
            QmCard(contentPadding = PaddingValues(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(r.date, fontSize = 14.sp, color = QmD.ink(), fontWeight = FontWeight.Medium)
                    Text("实跑 ${String.format(Locale.CHINA, "%.2f", r.rawKm)} km → 计入 ${String.format(Locale.CHINA, "%.2f", r.countedKm)} km", fontSize = 13.sp, color = QmD.sub())
                }
            }
        }
    }
}
