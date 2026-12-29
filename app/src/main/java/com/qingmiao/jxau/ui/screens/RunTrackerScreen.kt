package com.qingmiao.jxau.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.qingmiao.jxau.data.RunLiveState
import com.qingmiao.jxau.data.RunPoint
import com.qingmiao.jxau.data.RunSession
import com.qingmiao.jxau.data.RunSplit
import com.qingmiao.jxau.data.RunStats
import com.qingmiao.jxau.data.RunTrackerRuntime
import com.qingmiao.jxau.data.RunTrackerService
import com.qingmiao.jxau.data.RunTrackerStore
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.theme.QmMono
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.components.SectionHeader
import com.qingmiao.jxau.ui.theme.QmD
import kotlinx.coroutines.delay
import java.util.Locale

private fun Context.hasRunLocationPermission(): Boolean {
    val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

@Composable
fun RunTrackerScreen(onBack: () -> Unit, onNotify: (String) -> Unit) {
    val ctx = LocalContext.current
    val store = remember { RunTrackerStore(ctx.applicationContext) }
    var live by remember { mutableStateOf(RunTrackerRuntime.current ?: store.loadActive()) }
    var history by remember { mutableStateOf(store.sessions()) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }

    fun refreshFromStore() {
        val now = System.currentTimeMillis()
        // 每秒拉一次时间让未静止的计时数字平滑跳动
        live = RunTrackerRuntime.current?.let { it.copy(startMs = it.startMs, accumulatedMovingMs = it.movingMs(now), runningSinceMs = if (it.runningSinceMs != null) now else null) }
            ?: live?.takeIf { it.paused }
        history = store.sessions()
    }

    LaunchedEffect(Unit) {
        while (true) {
            live = RunTrackerRuntime.current
            delay(1000L)
            val cur = RunTrackerRuntime.current
            if (cur != null && cur.runningSinceMs != null && !cur.paused) {
                val now = System.currentTimeMillis()
                live = cur.copy(accumulatedMovingMs = cur.movingMs(now), runningSinceMs = now)
            }
        }
    }
    LaunchedEffect(live == null) {
        if (live == null) live = store.loadActive()
    }

    fun startService(action: String) {
        runCatching {
            val intent = Intent(ctx, RunTrackerService::class.java).setAction(action)
            if (action == RunTrackerService.ACTION_START || action == RunTrackerService.ACTION_RESUME) {
                ContextCompat.startForegroundService(ctx, intent)
            } else {
                ctx.startService(intent)
            }
        }.onFailure { onNotify("无法启动跑步服务：${it.message ?: "未知错误"}") }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) {
            store.clearActive()
            RunTrackerRuntime.current = null
            startService(RunTrackerService.ACTION_START)
            onNotify("定位权限已授予，正在开启 GPS 跑步记录")
        } else {
            onNotify("未授予定位权限：本地 GPS 跑步需要定位权限，不会上传位置到服务器")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(QmD.paper()),
        contentPadding = PaddingValues(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PageHero(
                title = "本地 GPS 乐跑轨迹",
                subtitle = "本机定位 · 轨迹/配速/分段 · 自动折算乐跑自查里程",
                onBack = onBack,
            )
        }

        item {
            QmCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = QmD.card(),
            ) {
                val cur = live
                if (cur == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.DirectionsRun, contentDescription = null, tint = QmD.accent())
                            Text("准备好出发了吗？", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = QmD.ink())
                        }
                        Text(
                            "记录距离、用时、实时/平均配速、每公里分段、热量估算与轨迹图。结束后自动按每日上限折算计入「乐跑里程进度」。\n\n注意：学校官方乐跑平台请以学校指定 App 实际打卡为准，本功能用于日常训练与里程自查，不伪造平台数据。",
                            fontSize = 12.sp, color = QmD.sub(), lineHeight = 19.sp,
                        )
                        if (!ctx.hasRunLocationPermission()) {
                            OutlinedButton(onClick = {
                                permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                            }) { Text("先授予定位权限（推荐「精确位置」）") }
                        }
                        Button(
                            onClick = {
                                if (!ctx.hasRunLocationPermission()) {
                                    permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                } else {
                                    store.clearActive()
                                    startService(RunTrackerService.ACTION_START)
                                    onNotify("已开始跑步记录，请到室外开阔处等待 GPS 定位")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = QmD.accent()),
                        ) { Text("开始 GPS 跑步", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Pill(if (cur.paused) "已暂停" else "记录中", QmD.accentBg(), if (cur.paused) QmD.warn() else QmD.accent(), fontSize = 12)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = QmD.sub(), modifier = Modifier.width(14.dp))
                                Text(cur.gpsStatusText, fontSize = 10.5.sp, color = QmD.sub())
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Text(String.format(Locale.CHINA, "%.2f", cur.distanceKm), fontSize = 56.sp, fontWeight = FontWeight.ExtraBold, color = QmD.accent(), fontFamily = QmMono)
                            Text("当前里程 (km)", fontSize = 12.sp, color = QmD.sub())
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            RunStatBlock("运动用时", RunStats.formatDuration(cur.movingMs()))
                            RunStatBlock("当前配速", RunStats.formatPace(cur.currentPaceSecPerKm()))
                            RunStatBlock("热量估算", "${cur.caloriesKcal()} kcal")
                        }
                        if (cur.points.size >= 2) {
                            Text("实时轨迹（本机绘制）", fontSize = 11.sp, color = QmD.sub())
                            RunTrackPreview(cur.points, modifier = Modifier.fillMaxWidth().aspectRatio(1.65f))
                        }
                        if (cur.splits().isNotEmpty()) {
                            Text("每公里分段", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                            cur.splits().takeLast(6).forEach { SplitRow(it) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { startService(if (cur.paused) RunTrackerService.ACTION_RESUME else RunTrackerService.ACTION_PAUSE) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(if (cur.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.width(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (cur.paused) "继续" else "暂停")
                            }
                            Button(
                                onClick = {
                                    if (cur.distanceMeters >= 100.0) confirmFinish = true
                                    else { confirmFinish = false; startService(RunTrackerService.ACTION_STOP); live = null; history = store.sessions(); onNotify("跑步距离较短（<100m），仍已保存轨迹") }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = QmD.accent()),
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.width(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("结束并保存")
                            }
                        }
                        TextButton(
                            onClick = { confirmDiscard = true },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) { Text("放弃本次（不保存）", color = QmD.warn(), fontSize = 12.sp) }
                    }
                }
            }
        }

        item {
            QmCard(modifier = Modifier.padding(horizontal = 16.dp), color = QmD.card()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeader("本地跑步小贴士")
                    Text("· 尽量在室外开阔环境开始，首次搜星约需 5~30 秒。\n· 系统已过滤精度 >65m 的漂移点和瞬移点；高楼间跑步误差会变大。\n· 通知栏可直接「暂停 / 继续 / 结束并保存」，锁屏也会持续记录。\n· 乐跑进度默认按单次上限折算计入本地「乐跑里程进度」，可在「体测评分与乐跑记账」查看。", fontSize = 11.5.sp, color = QmD.sub(), lineHeight = 18.sp)
                }
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeader("历史跑步记录（${history.size}）")
                if (history.any { !it.syncedToRunProgress && it.distanceKm >= 0.1 }) {
                    TextButton(onClick = {
                        val n = store.syncUnsyncedToProgress()
                        history = store.sessions()
                        onNotify(if (n > 0) "已将 $n 条未计入记录折算到乐跑进度" else "没有需要同步的记录")
                    }) { Text("同步到乐跑进度", fontSize = 11.sp, color = QmD.accent()) }
                }
            }
        }
        if (history.isEmpty()) {
            item {
                Text("还没有本地 GPS 跑步记录，去跑第一圈吧！", color = QmD.sub(), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))
            }
        } else {
            items(history, key = { it.id }) { s ->
                QmCard(modifier = Modifier.padding(horizontal = 16.dp), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(s.dateText, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                                Text(
                                    String.format(Locale.CHINA, "%.2f km · 用时 %s · 平均配速 %s · %d kcal", s.distanceKm, RunStats.formatDuration(s.movingMs), s.avgPaceText, s.caloriesKcal),
                                    fontSize = 11.5.sp, color = QmD.sub(),
                                )
                            }
                            Pill(if (s.syncedToRunProgress) "已计乐跑" else "未计入", QmD.accentBg(), if (s.syncedToRunProgress) QmD.ok() else QmD.warn(), fontSize = 10)
                        }
                        if (s.points.size >= 2) {
                            RunTrackPreview(s.points, modifier = Modifier.fillMaxWidth().aspectRatio(2f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TextButton(onClick = { expandedId = if (expandedId == s.id) null else s.id }) {
                                Text(if (expandedId == s.id) "收起分段" else "查看每公里配速", fontSize = 12.sp)
                            }
                            TextButton(onClick = {
                                store.deleteSession(s.id)
                                history = store.sessions()
                                onNotify("已删除这条跑步记录（不影响已折算的乐跑进度）")
                            }) { Text("删除", fontSize = 12.sp, color = QmD.warn()) }
                        }
                        if (expandedId == s.id) {
                            if (s.splits.isEmpty()) Text("轨迹点较少，暂无完整分段", fontSize = 11.sp, color = QmD.sub())
                            else s.splits.forEach { SplitRow(it) }
                        }
                    }
                }
            }
        }
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("结束并保存本次跑步？") },
            text = { Text("将保存本次轨迹、配速分段与热量估算，并把里程按规则计入本地乐跑进度。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    startService(RunTrackerService.ACTION_STOP)
                    live = null
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ history = store.sessions() }, 800L)
                    onNotify("已保存跑步记录并计入乐跑进度")
                }) { Text("结束保存") }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("继续跑") } },
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("放弃本次跑步？") },
            text = { Text("本次轨迹将直接丢弃，不会保存到历史记录。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    startService(RunTrackerService.ACTION_DISCARD)
                    live = null
                    RunTrackerRuntime.current = null
                    onNotify("已放弃本次跑步")
                }) { Text("确认放弃", color = QmD.warn()) }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun RunStatBlock(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = QmD.ink(), fontFamily = QmMono)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp, color = QmD.sub())
    }
}

@Composable
private fun SplitRow(split: RunSplit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(split.label, fontSize = 12.sp, color = QmD.ink(), fontWeight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(split.paceText + "/km", fontSize = 12.sp, color = QmD.accent(), fontFamily = QmMono, fontWeight = FontWeight.Bold)
            Text(RunStats.formatDuration(split.durationSec * 1000L), fontSize = 11.5.sp, color = QmD.sub(), fontFamily = QmMono)
        }
    }
}

@Composable
private fun RunTrackPreview(points: List<RunPoint>, modifier: Modifier = Modifier) {
    if (points.size < 2) return
    val bg = QmD.card()
    val lineColor = QmD.accent()
    val startColor = Color(0xFF16A34A)
    val endColor = Color(0xFFDC2626)
    Surface(shape = RoundedCornerShape(12.dp), color = bg, modifier = modifier) {
        Canvas(Modifier.fillMaxSize().padding(12.dp)) {
            val minLat = points.minOf { it.lat }
            val maxLat = points.maxOf { it.lat }
            val minLon = points.minOf { it.lon }
            val maxLon = points.maxOf { it.lon }
            val spanLat = (maxLat - minLat).coerceAtLeast(0.0004)
            val spanLon = (maxLon - minLon).coerceAtLeast(0.0004)
            // 维持经纬比例接近 1:1（纬度 1 度≈111km，经度随纬度缩放）
            val cosLat = kotlin.math.cos(Math.toRadians((minLat + maxLat) / 2.0)).coerceIn(0.2, 1.0)
            val effectiveSpanLon = spanLon * cosLat
            val scale = minOf(size.width / effectiveSpanLon, size.height / spanLat)
            val drawW = effectiveSpanLon * scale
            val drawH = spanLat * scale
            val offX = (size.width - drawW) / 2f
            val offY = (size.height - drawH) / 2f
            val step = (points.size / 900).coerceAtLeast(1)
            fun map(p: RunPoint): Offset {
                val x = offX + ((p.lon - minLon) * cosLat * scale).toFloat()
                val y = size.height - offY - ((p.lat - minLat) * scale).toFloat()
                return Offset(x.toFloat(), y.toFloat())
            }
            var prev: Offset? = null
            for (i in points.indices step step) {
                val cur = map(points[i])
                val p0 = prev
                if (p0 != null) drawLine(lineColor, p0, cur, strokeWidth = 5f, cap = StrokeCap.Round)
                prev = cur
            }
            val last = map(points.last())
            if (prev != last) drawLine(lineColor, prev!!, last, strokeWidth = 5f, cap = StrokeCap.Round)
            drawCircle(startColor, radius = 8f, center = map(points.first()))
            drawCircle(endColor, radius = 8f, center = last)
        }
    }
}
