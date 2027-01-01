package com.qingmiao.jxau.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.DateUtils
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.ScheduleTransfer
import com.qingmiao.jxau.data.TimetableImageExporter
import com.qingmiao.jxau.ui.components.QrCodeImage
import com.qingmiao.jxau.ui.components.QrShareHelper
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TimetableShareScreen(
    state: PersistedState,
    initialWeek: Int,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    onOpenImport: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val maxWeek = state.settings.totalWeeks.coerceIn(20, 25)
    var week by rememberSaveable { mutableIntStateOf(initialWeek.coerceIn(1, maxWeek)) }
    var busy by remember { mutableStateOf(false) }

    val previewState = produceState<Bitmap?>(initialValue = null, state.courses, week, state.settings.semesterStartDate) {
        value = withContext(Dispatchers.Default) {
            runCatching { TimetableImageExporter.render(state, week) }.getOrNull()
        }
    }
    val bmp by previewState

    val weekCourses = remember(state.courses, week, state.settings.semesterStartDate) {
        state.courses.filter { it.activeIn(week) }
    }

    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = "课表长图分享",
            subtitle = "1260px 高清原图 · 含日期、教师、教室与周次",
            onBack = onBack,
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..maxWeek).forEach { w ->
                    FilterChip(
                        selected = week == w,
                        onClick = { week = w },
                        label = { Text("第${w}周", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = QmD.accent(),
                            selectedLabelColor = QmD.card(),
                        ),
                    )
                }
            }

            QmCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("第 $week 周 · 共 ${weekCourses.distinctBy { it.name }.size} 门课", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = QmD.ink())
                            val mon = DateUtils.dateFor(state.settings, week, 0)
                            val sun = DateUtils.dateFor(state.settings, week, 6)
                            Text("${mon ?: ""} ~ ${sun ?: ""}", fontSize = 12.sp, color = QmD.sub())
                        }
                        Pill("${weekCourses.size} 节次", QmD.accentBg(), QmD.accent())
                    }

                    Box(
                        modifier = Modifier.fillMaxWidth().aspectRatio(0.66f).clip(RoundedCornerShape(14.dp)).background(QmD.paper()),
                        contentAlignment = Alignment.Center,
                    ) {
                        val b = bmp
                        if (b != null) {
                            Image(
                                bitmap = b.asImageBitmap(),
                                contentDescription = "第 $week 周课表预览",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit,
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = QmD.accent())
                                Spacer(Modifier.height(8.dp))
                                Text("正在绘制高清课表…", fontSize = 12.sp, color = QmD.sub())
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            enabled = !busy && bmp != null,
                            onClick = {
                                busy = true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO) { TimetableImageExporter.share(ctx, state, week) } }
                                        .onFailure { onNotify("分享失败：${it.message ?: "未知错误"}") }
                                    busy = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("分享长图") }
                        OutlinedButton(
                            enabled = !busy && bmp != null,
                            onClick = {
                                busy = true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO) { TimetableImageExporter.saveToGallery(ctx, state, week) } }
                                        .onSuccess { onNotify("课表长图已保存到相册（Pictures/江农helper）") }
                                        .onFailure { onNotify("保存失败：${it.message}") }
                                    busy = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("保存到相册") }
                    }
                    Text("提示：导出为本地 Canvas 绘制，不经过任何第三方服务器；教务同步后自动包含最新调课结果。", fontSize = 11.sp, color = QmD.faint(), lineHeight = 17.sp)
                }
            }
            QmCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("扫码分享课表（无需加好友）", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = QmD.ink())
                    val qrContent = remember(state.courses, state.profile.name, state.profile.nickname) {
                        val owner = state.profile.nickname.ifBlank { state.profile.name.ifBlank { "课表" } }
                        ScheduleTransfer.encodeWebQr(owner, state.courses)
                            ?: ScheduleTransfer.encodeCompact(owner, state.courses).take(2200)
                    }
                    QrCodeImage(content = qrContent, sizeDp = 196.dp)
                    Text("微信/系统相机扫码打开落地页拉起江农helper；也可在「好友课表」用相机或相册识码。", fontSize = 11.sp, color = QmD.sub(), lineHeight = 16.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val b = QrShareHelper.encodeQrMatrix(qrContent, 640)
                                if (b != null) QrShareHelper.shareQrImage(ctx, b, "我的江农课表二维码")
                                else onNotify("二维码生成失败，请使用复制口令")
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("分享二维码图") }
                        OutlinedButton(
                            onClick = onOpenImport,
                            modifier = Modifier.weight(1f),
                        ) { Text("扫码 / 口令导入") }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
