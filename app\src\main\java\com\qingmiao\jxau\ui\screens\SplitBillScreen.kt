package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.SplitBill
import com.qingmiao.jxau.data.SplitBillStore
import com.qingmiao.jxau.data.SplitParticipant
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.QrShareHelper
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD

@Composable
fun SplitBillScreen(
    initialShare: String = "",
    onBack: () -> Unit,
    notify: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val store = remember { SplitBillStore(ctx) }
    var bills by remember { mutableStateOf(store.list()) }

    var mode by rememberSaveable { mutableStateOf(0) } // 0=均摊 1=按份数 2=指定金额
    var title by rememberSaveable { mutableStateOf("") }
    var totalText by rememberSaveable { mutableStateOf("") }
    var membersRaw by rememberSaveable { mutableStateOf("") }
    var participants by remember { mutableStateOf(listOf<SplitParticipant>()) }
    var weightsText by remember { mutableStateOf(mapOf<String, String>()) }
    var amountsText by remember { mutableStateOf(mapOf<String, String>()) }
    var payer by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }

    var importDialogOpen by remember { mutableStateOf(false) }
    var importText by rememberSaveable(initialShare) { mutableStateOf(initialShare) }
    var importError by remember { mutableStateOf<String?>(null) }
    var previewImport by remember { mutableStateOf<SplitBill?>(null) }

    fun parseNames(raw: String): List<String> =
        raw.split(Regex("[\\s,，、;；]+")).map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(30)

    fun addMembersFromInput() {
        val names = parseNames(membersRaw)
        if (names.isEmpty()) return
        val merged = (participants + names.map { SplitParticipant(it) }).distinctBy { it.name }.take(30)
        participants = merged
        if (payer.isBlank() || merged.none { it.name == payer }) payer = merged.first().name
        membersRaw = ""
    }

    val previewBill: SplitBill? = remember(title, totalText, payer, participants, mode, weightsText, amountsText, note) {
        val total = totalText.trim().toDoubleOrNull() ?: return@remember null
        val custom: Map<String, Double>? = when (mode) {
            1 -> participants.associate { it.name to (weightsText[it.name]?.toDoubleOrNull() ?: 1.0) }
            2 -> participants.associate { it.name to (amountsText[it.name]?.toDoubleOrNull() ?: 0.0) }
            else -> null
        }
        val effectiveParticipants = if (mode == 1) {
            participants.map { it.copy(weight = (weightsText[it.name]?.toDoubleOrNull() ?: 1.0).coerceIn(0.1, 999.0)) }
        } else participants
        val b = SplitBill(
            id = "preview",
            title = title.ifBlank { "宿舍账单" },
            totalAmount = total,
            payer = payer,
            participants = effectiveParticipants,
            customShares = if (mode == 2) custom else null,
            note = note,
        )
        if (b.validate() == null) b else null
    }

    fun persistBill(b: SplitBill) {
        bills = store.save(b)
        notify("账单已保存")
    }

    LaunchedEffect(initialShare) {
        // 处理深链直达分享：jxau://split?d=... 或 HMSPLIT:...
        val raw = initialShare.trim()
        if (raw.isNotEmpty()) {
            val decoded = SplitBill.decodeShare(raw)
            if (decoded != null) {
                previewImport = decoded
            }
        }
    }

    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = "宿舍 AA 分摊",
            subtitle = "均摊 · 按份数 · 指定金额 · 最小笔数清账",
            onBack = onBack,
            trailing = {
                TextButton(onClick = { importDialogOpen = true }) {
                    Text("导入", fontSize = 13.sp)
                }
            },
        )

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 新建账单
            QmCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("记一笔公共开销", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = QmD.ink())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it.take(40); formError = null },
                            label = { Text("账单名称（如 宿舍电费）") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f),
                        )
                        OutlinedTextField(
                            value = totalText,
                            onValueChange = { totalText = it.take(10).filter { ch -> ch.isDigit() || ch == '.' }; formError = null },
                            label = { Text("总金额 ¥") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = membersRaw,
                            onValueChange = { membersRaw = it.take(200) },
                            label = { Text("参与人（空格/逗号分隔，如 张三 李四）") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(onClick = { addMembersFromInput() }) { Text("添加") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("宿舍均摊示例", "清空重填").forEachIndexed { idx, label ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    if (idx == 0) {
                                        participants = listOf("张三", "李四", "王五").map { SplitParticipant(it) }
                                        weightsText = participants.associate { it.name to "1" }
                                        payer = "张三"
                                        if (title.isBlank()) title = "宿舍公共采购"
                                    } else {
                                        participants = emptyList()
                                        weightsText = emptyMap()
                                        amountsText = emptyMap()
                                        payer = ""
                                    }
                                },
                                label = { Text(label, fontSize = 11.sp) },
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("均摊", "按份数", "指定金额").forEachIndexed { idx, label ->
                            FilterChip(
                                selected = mode == idx,
                                onClick = { mode = idx },
                                label = { Text(label, fontSize = 12.sp) },
                            )
                        }
                    }

                    if (participants.isNotEmpty()) {
                        Text("点选谁付的钱（付款人），可编辑每人的份数/金额", fontSize = 12.sp, color = QmD.sub())
                        participants.forEach { p ->
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = payer == p.name,
                                    onClick = { payer = p.name },
                                    label = { Text(if (payer == p.name) "${p.name}（付）" else p.name, fontSize = 12.sp) },
                                    modifier = Modifier.width(112.dp),
                                )
                                if (mode == 1) {
                                    OutlinedTextField(
                                        value = weightsText[p.name] ?: "1",
                                        onValueChange = { weightsText = weightsText + (p.name to it.take(6).filter { ch -> ch.isDigit() || ch == '.' }) },
                                        label = { Text("份数") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                } else if (mode == 2) {
                                    OutlinedTextField(
                                        value = amountsText[p.name] ?: "",
                                        onValueChange = { amountsText = amountsText + (p.name to it.take(10).filter { ch -> ch.isDigit() || ch == '.' }) },
                                        label = { Text("应付 ¥") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                TextButton(onClick = {
                                    participants = participants.filterNot { it.name == p.name }
                                    if (payer == p.name) payer = participants.firstOrNull()?.name.orEmpty()
                                }) { Text("移除", fontSize = 12.sp) }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(80) },
                        label = { Text("备注（可选，如 3 月空调费）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    previewBill?.let { pb ->
                        Column(
                            Modifier.fillMaxWidth().background(QmD.accentBg(), RoundedCornerShape(10.dp)).padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text("分摊预览：共 ${pb.participants.size} 人", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QmD.accent())
                            Text(pb.perPerson().joinToString("  ") { "${it.first} ¥${String.format("%.2f", it.second)}" }, fontSize = 12.sp, color = QmD.ink())
                            val plan = pb.settlePlan()
                            Text(
                                if (plan.isEmpty()) "所有人都已付清，无需转账" else "最小清账方案（共 ${plan.size} 笔）：\n" + plan.joinToString("；\n") { "${it.from} 转给 ${it.to} ¥${String.format("%.2f", it.amount)}" },
                                fontSize = 12.sp,
                                color = QmD.ink(),
                                lineHeight = 18.sp,
                            )
                        }
                    }

                    formError?.let { Text(it, fontSize = 12.sp, color = QmD.danger()) }

                    Button(
                        onClick = {
                            addMembersFromInput()
                            val total = totalText.toDoubleOrNull() ?: 0.0
                            val custom: Map<String, Double>? = when (mode) {
                                1 -> participants.associate { it.name to (weightsText[it.name]?.toDoubleOrNull() ?: 1.0) }
                                2 -> participants.associate { it.name to (amountsText[it.name]?.toDoubleOrNull() ?: 0.0) }
                                else -> null
                            }
                            val effParts = if (mode == 1) {
                                participants.map { it.copy(weight = (weightsText[it.name]?.toDoubleOrNull() ?: 1.0).coerceIn(0.1, 999.0)) }
                            } else participants
                            val bill = SplitBill(
                                id = "b_${System.currentTimeMillis()}",
                                title = title.trim().ifBlank { "宿舍账单" },
                                totalAmount = total,
                                payer = payer,
                                participants = effParts,
                                customShares = if (mode == 2) custom else null,
                                note = note.trim(),
                            )
                            val err = bill.validate()
                            if (err != null) {
                                formError = err
                            } else {
                                persistBill(bill)
                                title = ""
                                totalText = ""
                                note = ""
                                formError = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("保存账单") }
                }
            }

            SectionHeader(title = "账单记录", subtitle = "${bills.count { !it.settled }} 笔未结清 · 共 ${bills.size} 笔")

            if (bills.isEmpty()) {
                QmCard {
                    Text("还没有账单。记下宿舍电费、桶装水、聚餐采购后，可一键生成清账方案或分享给室友核对。", fontSize = 13.sp, color = QmD.sub(), lineHeight = 20.sp)
                }
            }

            bills.forEach { b ->
                QmCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(b.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = QmD.ink(), modifier = Modifier.weight(1f))
                            Pill(if (b.settled) "已结清" else "¥%.2f".format(b.totalAmount), QmD.accentBg(), QmD.accent())
                        }
                        Text("付款人：${b.payer} · ${b.participants.size} 人参与" + (if (b.note.isNotBlank()) " · ${b.note}" else ""), fontSize = 12.sp, color = QmD.sub())
                        Text("各人分摊：" + b.perPerson().joinToString("，") { "${it.first} ¥${String.format("%.2f", it.second)}" }, fontSize = 12.sp, color = QmD.ink())
                        val plan = b.settlePlan()
                        if (plan.isEmpty()) {
                            Text("✓ 当前已平衡，无需互相转账", fontSize = 12.sp, color = QmD.ok())
                        } else {
                            Column(Modifier.fillMaxWidth().background(QmD.accentBg(), RoundedCornerShape(8.dp)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                plan.forEach { t ->
                                    Text("→ ${t.from} 付给 ${t.to}  ¥${String.format("%.2f", t.amount)}", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = QmD.ink())
                                }
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = {
                                QrShareHelper.copyText(ctx, "AA结算单", b.shareText())
                                notify("已复制结算单文本")
                            }) { Text("复制账单", fontSize = 12.sp) }
                            OutlinedButton(onClick = {
                                QrShareHelper.copyText(ctx, "AA口令", b.encodeShareLink())
                                QrShareHelper.shareText(ctx, "宿舍账单分享 · ${b.title}", b.shareText() + "\n\n点击链接或复制到江农helper导入：\n" + b.encodeShareLink())
                            }) { Text("发给室友", fontSize = 12.sp) }
                            OutlinedButton(onClick = {
                                bills = store.save(b.copy(settled = !b.settled))
                                notify(if (!b.settled) "已标记结清" else "已重新打开")
                            }) { Text(if (b.settled) "重开" else "结清", fontSize = 12.sp) }
                            TextButton(onClick = {
                                bills = store.delete(b.id)
                            }) { Text("删除", fontSize = 12.sp, color = QmD.danger()) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (importDialogOpen) {
        AlertDialog(
            onDismissRequest = { importDialogOpen = false; importError = null },
            title = { Text("导入室友发来的账单") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it; importError = null },
                        label = { Text("粘贴 jxau://split 链接或 HMSPLIT 口令") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    importError?.let { Text(it, color = QmD.danger(), fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val decoded = SplitBill.decodeShare(importText)
                    if (decoded == null) {
                        importError = "未识别到有效账单口令或链接"
                    } else {
                        importDialogOpen = false
                        importText = ""
                        importError = null
                        previewImport = decoded
                    }
                }) { Text("解析预览") }
            },
            dismissButton = { TextButton(onClick = { importDialogOpen = false }) { Text("取消") } },
        )
    }

    previewImport?.let { imp ->
        AlertDialog(
            onDismissRequest = { previewImport = null },
            title = { Text("导入账单预览") },
            text = {
                Text(
                    "${imp.title}\n总额 ¥${String.format("%.2f", imp.totalAmount)} · ${imp.payer} 付款\n\n清账方案：\n" +
                        (imp.settlePlan().takeIf { it.isNotEmpty() }?.joinToString("\n") { "${it.from} → ${it.to} ¥${String.format("%.2f", it.amount)}" } ?: "无需互相转账"),
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val toSave = if (bills.any { it.id == imp.id }) imp.copy(id = "b_${System.currentTimeMillis()}") else imp
                    persistBill(toSave)
                    previewImport = null
                }) { Text("保存到我的账单") }
            },
            dismissButton = { TextButton(onClick = { previewImport = null }) { Text("忽略") } },
        )
    }
}
