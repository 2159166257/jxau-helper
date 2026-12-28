package com.qingmiao.jxau.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.SchoolCalendar
import com.qingmiao.jxau.ui.components.EmptyState
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun SchoolCalendarScreen(
    semesterStartDate: String,
    onApplySemesterStart: (String) -> Unit,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var includePassed by remember { mutableStateOf(false) }
    var kindFilter by rememberSaveable { mutableStateOf("all") }
    var imageTick by remember { mutableIntStateOf(0) }
    var refreshingImage by remember { mutableStateOf(false) }
    var pageUrl by remember { mutableStateOf("") }

    val bmpState = produceState<Pair<Bitmap?, Bitmap?>>(Pair(null, null), imageTick) {
        value = withContext(Dispatchers.IO) {
            Pair(SchoolCalendar.loadInnerBitmap(ctx), SchoolCalendar.loadCoverBitmap(ctx))
        }
    }
    val innerBmp = bmpState.value.first
    val coverBmp = bmpState.value.second

    Box(Modifier.fillMaxSize().background(QmD.paper())) {
        Column(Modifier.fillMaxSize()) {
            PageHero(
                title = "校历与假期倒计时",
                subtitle = "江西农业大学 2026-2027 学年校历 · 教务处官方发布",
                onBack = onBack,
                trailing = {
                    HeroIconButton(Icons.Rounded.OpenInBrowser, "教务处校历原网页", onClick = {
                        val url = SchoolCalendar.SOURCE_PAGE_URL
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
                            .onFailure { onNotify("无法打开浏览器") }
                    })
                },
            )

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("假期倒计时" to 0, "官方校历原图" to 1, "学期起始设置" to 2).forEach { (label, idx) ->
                    FilterChip(
                        selected = tab == idx,
                        onClick = { tab = idx },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = QmD.accent(),
                            selectedLabelColor = QmD.card(),
                        ),
                    )
                }
            }

            when (tab) {
                0 -> {
                    val all = remember(includePassed) { SchoolCalendar.countdowns(includePassed = includePassed) }
                    val filtered = all.filter { kindFilter == "all" || it.event.kind == kindFilter }
                    val weekInfo = remember { SchoolCalendar.todayWeekInfo() }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "today_summary") {
                            QmCard(color = QmD.accentBg()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("今天是 ${LocalDate.now()}", fontSize = 13.sp, color = QmD.accent(), fontWeight = FontWeight.SemiBold)
                                    if (weekInfo != null) {
                                        Text("${weekInfo.first} · 本学期第 ${weekInfo.second} 周", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                                    } else {
                                        Text("当前处于寒暑假 / 学期周间隙", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                                    }
                                    val upcoming = all.firstOrNull { it.status == "upcoming" }
                                    if (upcoming != null) {
                                        Text("下一个节点：${upcoming.event.title}（${upcoming.headline}）", fontSize = 13.sp, color = QmD.sub())
                                    }
                                }
                            }
                        }
                        item(key = "filters") {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val chips = listOf("all" to "全部", "holiday" to "放假", "exam" to "考试周", "term" to "开学报到", "milestone" to "节点")
                                chips.forEach { (k, label) ->
                                    FilterChip(
                                        selected = kindFilter == k,
                                        onClick = { kindFilter = k },
                                        label = { Text(label) },
                                    )
                                }
                                FilterChip(
                                    selected = includePassed,
                                    onClick = { includePassed = !includePassed },
                                    label = { Text("含已结束") },
                                )
                            }
                        }
                        if (filtered.isEmpty()) {
                            item(key = "empty") {
                                EmptyState(Icons.Rounded.DateRange, "暂无此类校历节点", "试试切换上方筛选条件")
                            }
                        }
                        items(filtered, key = { it.event.id }) { cd ->
                            QmCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(cd.event.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = QmD.ink(), modifier = Modifier.weight(1f))
                                        Spacer(Modifier.width(8.dp))
                                        val tagColor = when (cd.event.kind) {
                                            "holiday" -> QmD.ok()
                                            "exam" -> QmD.warn()
                                            else -> QmD.accent()
                                        }
                                        Pill(cd.headline, QmD.accentBg(), tagColor, fontSize = 11)
                                    }
                                    Text(
                                        if (cd.event.endDate.isNotBlank() && cd.event.endDate != cd.event.startDate) "${cd.event.startDate} 至 ${cd.event.endDate}" else cd.event.startDate,
                                        fontSize = 13.sp, color = QmD.sub(),
                                    )
                                    if (cd.event.note.isNotBlank()) {
                                        Text(cd.event.note, fontSize = 12.sp, color = QmD.sub(), lineHeight = 18.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        QmCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("校历内页原图（高清）", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = QmD.ink())
                                    Pill(if (SchoolCalendar.hasFreshInner(ctx)) "已同步最新" else "内置官方版", QmD.accentBg(), QmD.accent())
                                }
                                Text("双指缩放查看日期细节，拖动平移；支持联网拉取教务处最新发布原图。", fontSize = 12.sp, color = QmD.sub())
                                if (innerBmp != null) {
                                    ZoomableBitmap(bmp = innerBmp)
                                } else {
                                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = QmD.accent())
                                }
                                if (refreshingImage) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        LinearProgressIndicator(Modifier.weight(1f), color = QmD.accent())
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    Button(enabled = !refreshingImage, onClick = {
                                        refreshingImage = true
                                        scope.launch {
                                            val ok = runCatching { withContext(Dispatchers.IO) { SchoolCalendar.refreshInnerImage(ctx) } }
                                            refreshingImage = false
                                            ok.onSuccess {
                                                imageTick++
                                                onNotify("已从教务处官网更新校历原图")
                                            }.onFailure {
                                                onNotify("校历原图刷新失败，已保留内置官方版")
                                            }
                                        }
                                    }) { Text("刷新官网原图") }
                                    OutlinedButton(onClick = {
                                        innerBmp?.let { b ->
                                            scope.launch {
                                                runCatching { withContext(Dispatchers.IO) { SchoolCalendar.saveBitmapToGallery(ctx, b, "JXAU校历_2026-2027.jpg") } }
                                                    .onSuccess { onNotify("已保存到相册") }
                                                    .onFailure { onNotify("保存失败：${it.message}") }
                                            }
                                        }
                                    }) { Text("存相册") }
                                    OutlinedButton(onClick = {
                                        innerBmp?.let { b ->
                                            scope.launch {
                                                runCatching {
                                                    val file = withContext(Dispatchers.IO) {
                                                        val dir = java.io.File(ctx.cacheDir, "exports").apply { mkdirs() }
                                                        val f = java.io.File(dir, "jxau_calendar_2026_2027.jpg")
                                                        f.outputStream().use { out -> b.compress(Bitmap.CompressFormat.JPEG, 96, out) }
                                                        f
                                                    }
                                                    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                                                    val share = Intent(Intent.ACTION_SEND).apply {
                                                        type = "image/jpeg"
                                                        putExtra(Intent.EXTRA_STREAM, uri)
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    ctx.startActivity(Intent.createChooser(share, "分享校历原图"))
                                                }.onFailure { onNotify("分享失败") }
                                            }
                                        }
                                    }) { Text("分享") }
                                    if (SchoolCalendar.hasFreshInner(ctx)) {
                                        OutlinedButton(onClick = {
                                            SchoolCalendar.clearLatestInner(ctx)
                                            imageTick++
                                            onNotify("已恢复内置官方校历原图")
                                        }) { Text("用回内置版") }
                                    }
                                }
                            }
                        }
                        if (coverBmp != null) {
                            QmCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("校历封面（官方原图）", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = QmD.ink())
                                    ZoomableBitmap(bmp = coverBmp)
                                }
                            }
                        }
                    }
                }

                2 -> {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        QmCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionHeader("当前 App 课表开学日")
                                Text(
                                    semesterStartDate.ifBlank { "尚未设置（使用默认推算）" },
                                    fontSize = 22.sp, fontWeight = FontWeight.Bold, color = QmD.accent(),
                                )
                                Text(
                                    "App 按“第 1 周周一”日期自动推算今天在第几周。校历规定秋季学期 2026-08-31 正式上课、春季学期 2027-02-22 正式上课，一键同步可保证课表周次与学校官方一致。",
                                    fontSize = 13.sp, color = QmD.sub(), lineHeight = 20.sp,
                                )
                                OutlinedButton(
                                    onClick = { onApplySemesterStart(SchoolCalendar.TERM1_START_MONDAY) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("设为 2026-2027 秋学期 · 第1周周一（2026-08-31）") }
                                Button(
                                    onClick = { onApplySemesterStart(SchoolCalendar.TERM2_START_MONDAY) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("设为 2026-2027 春学期 · 第1周周一（2027-02-22）") }
                            }
                        }
                        QmCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = QmD.accent())
                                Text("关于校历原图", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = QmD.ink())
                                Text(
                                    "本页数据整理自教务处 2026-05-20 发布的《江西农业大学2026-2027学年校历》。如教务处后续发布调休、补课或考试周调整通知，请以“教务处通知”页和官网原图为准。",
                                    fontSize = 12.sp, color = QmD.sub(), lineHeight = 19.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableBitmap(bmp: Bitmap) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFEFE9DC))
                .pointerInput(bmp) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 6f)
                        scale = nextScale
                        offset = if (nextScale <= 1.02f) Offset.Zero else (offset + pan).let {
                            Offset(it.x.coerceIn(-900f, 900f), it.y.coerceIn(-900f, 900f))
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "江西农业大学校历原图",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
                contentScale = ContentScale.Fit,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("双指缩放 · 单指平移（${String.format("%.1f", scale)}x）", fontSize = 11.sp, color = QmD.faint())
            OutlinedButton(onClick = { scale = 1f; offset = Offset.Zero }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)) {
                Text("重置缩放", fontSize = 11.sp)
            }
        }
    }
}
