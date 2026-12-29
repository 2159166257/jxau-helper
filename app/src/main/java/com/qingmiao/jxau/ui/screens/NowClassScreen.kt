package com.qingmiao.jxau.ui.screens

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.qingmiao.jxau.data.CampusRepository
import com.qingmiao.jxau.data.ClassroomApi
import com.qingmiao.jxau.data.ClassroomCacheStore
import com.qingmiao.jxau.data.ClassroomLogic
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.CurrentClassEngine
import com.qingmiao.jxau.data.HolidayAdjustStore
import com.qingmiao.jxau.data.NowPlayingNotifier
import com.qingmiao.jxau.data.NowPlayingStore
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.SmartClassroom
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class LocalCapsuleSnapshot(
    val cache: ClassroomCacheStore.Snapshot?,
    val rules: Map<String, Int>,
    val weekOverrides: Map<String, Int>,
    val skipOfficialBreaks: Boolean,
    val notificationsEnabled: Boolean,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NowClassScreen(
    state: PersistedState,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    onOpenClassroom: (String) -> Unit,
    onOpenHolidayAdjust: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val nowStore = remember { NowPlayingStore(ctx) }
    val notifier = remember { NowPlayingNotifier(ctx) }
    val cacheStore = remember { ClassroomCacheStore(ctx) }
    val holidayStore = remember { HolidayAdjustStore(ctx) }

    var enabled by remember { mutableStateOf(NowPlayingStore(ctx).enabled) }
    var cacheTick by remember { mutableIntStateOf(0) }
    var cacheSnapshot by remember { mutableStateOf<ClassroomCacheStore.Snapshot?>(null) }
    var holidayRules by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var weekOverrides by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var skipOfficialBreaks by remember { mutableStateOf(holidayStore.skipOfficialBreaks) }
    var notificationsEnabled by remember { mutableStateOf(NotificationManagerCompat.from(ctx).areNotificationsEnabled()) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var fetchingCache by remember { mutableStateOf(false) }
    var manualRefreshing by remember { mutableStateOf(false) }
    var autoPrewarmAttempted by remember { mutableStateOf(false) }
    var selectedHeatBuilding by remember { mutableStateOf("") }

    // 本地缓存与胶囊同步：每 30 秒在 IO 线程刷新一次，绝不在主线程做磁盘/网络 IO
    LaunchedEffect(cacheTick, enabled) {
        while (isActive) {
            val bundle = withContext(Dispatchers.IO) {
                runCatching { notifier.refreshLocalOnly() }
                val hs = HolidayAdjustStore(ctx)
                LocalCapsuleSnapshot(
                    cache = ClassroomCacheStore(ctx).load(),
                    rules = if (hs.enabled) hs.rules() else emptyMap(),
                    weekOverrides = hs.weekOverrides(),
                    skipOfficialBreaks = hs.skipOfficialBreaks,
                    notificationsEnabled = NotificationManagerCompat.from(ctx).areNotificationsEnabled(),
                )
            }
            cacheSnapshot = bundle.cache
            holidayRules = bundle.rules
            weekOverrides = bundle.weekOverrides
            skipOfficialBreaks = bundle.skipOfficialBreaks
            notificationsEnabled = bundle.notificationsEnabled
            nowMs = System.currentTimeMillis()
            delay(30_000)
        }
    }

    // 页面走秒计时器：仅更新内存时间戳驱动纯内存 compute，不读盘不联网
    LaunchedEffect(Unit) {
        while (isActive) {
            nowMs = System.currentTimeMillis()
            delay(1_000)
        }
    }

    val ps = remember(state.settings, state.courses, nowMs, holidayRules, weekOverrides, skipOfficialBreaks) {
        CurrentClassEngine.compute(
            settings = state.settings,
            courses = state.courses,
            nowMs = nowMs,
            holidayRules = holidayRules,
            weekOverrides = weekOverrides,
            skipOfficialBreaks = skipOfficialBreaks,
        )
    }
    val freeRooms = remember(ps, cacheSnapshot, state.favoriteBuildings, state.favoriteRooms) {
        CurrentClassEngine.nextFreeRooms(
            ps,
            cacheSnapshot?.roomSlots.orEmpty(),
            cacheSnapshot?.treeNodes.orEmpty(),
            state.favoriteBuildings,
            state.favoriteRooms,
            limit = 20,
            roomBuildings = cacheSnapshot?.roomBuildings.orEmpty(),
        )
    }
    val continuousFreeRooms = remember(ps, cacheSnapshot, state.favoriteBuildings, state.favoriteRooms) {
        val snap = cacheSnapshot
        if (snap == null || snap.roomSlots.isEmpty()) emptyList()
        else SmartClassroom.recommendContinuous(
            state = ps,
            roomSlots = snap.roomSlots,
            roomBuildings = snap.roomBuildings,
            favoriteBuildings = state.favoriteBuildings,
            favoriteRooms = state.favoriteRooms,
            allCourses = state.courses,
            limit = 12,
        )
    }
    val heatmapRows = remember(ps, cacheSnapshot, state.favoriteBuildings) {
        val snap = cacheSnapshot
        if (snap == null || snap.roomSlots.isEmpty()) emptyList()
        else {
            val rows = SmartClassroom.heatmap(
                roomSlots = snap.roomSlots,
                roomBuildings = snap.roomBuildings,
                treeNodes = snap.treeNodes,
                day = ps.effectiveDay,
                week = ps.week,
            )
            ClassroomLogic.sortBuildings(rows.map { it.building }, state.favoriteBuildings)
                .mapNotNull { b -> rows.firstOrNull { it.building == b } }
        }
    }

    // 缓存预热：进入页面且本地缓存缺失/过期（>2h）时，后台静默拉取一次，不打扰用户
    LaunchedEffect(Unit) {
        if (autoPrewarmAttempted) return@LaunchedEffect
        autoPrewarmAttempted = true
        val snap = withContext(Dispatchers.IO) { runCatching { ClassroomCacheStore(ctx).load() }.getOrNull() }
        val stale = snap == null || snap.roomSlots.isEmpty() ||
            (System.currentTimeMillis() - snap.fetchedAt > ClassroomCacheStore.STALE_MS)
        if (stale) {
            val hasSession = withContext(Dispatchers.IO) {
                runCatching { CampusRepository(ctx).classroomSession() != null }.getOrDefault(false)
            }
            if (hasSession && !fetchingCache) {
                fetchingCache = true
                scope.launch(Dispatchers.IO) {
                    runCatching {
                        val session = CampusRepository(ctx).classroomSession() ?: return@runCatching
                        val res = ClassroomApi().fetchRoomSlots(
                            session.first,
                            session.second,
                            state.semester.currentXq,
                            cache = cacheStore,
                            timeBudgetMs = 120_000L,
                        )
                        cacheStore.load() ?: cacheStore.mergeAsync(res, res.term.ifBlank { state.semester.currentXq }, System.currentTimeMillis())
                    }
                    cacheTick++
                    withContext(Dispatchers.Main) { fetchingCache = false }
                }
            }
        }
    }

    val canExactAlarm = remember(cacheTick, enabled) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            am?.canScheduleExactAlarms() ?: true
        } else {
            true
        }
    }

    fun openAppNotificationSettings() {
        runCatching {
            ctx.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                },
            )
        }.onFailure {
            runCatching {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
            }
        }
    }

    fun openExactAlarmSettings() {
        runCatching {
            ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)))
        }
    }

    fun setCapsuleEnabled(on: Boolean) {
        enabled = on
        nowStore.enabled = on
        if (on) {
            scope.launch(Dispatchers.IO) {
                runCatching { notifier.refreshAsync(allowFetch = true) }
                runCatching { notifier.scheduleNext() }
                cacheTick++
            }
            val permOk = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
            notificationsEnabled = permOk
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permOk) {
                onNotify("已开启常驻胶囊，但系统通知权限未开启，点下方按钮去允许通知")
            } else {
                onNotify("已开启状态栏常驻上课教室胶囊，到下课点自动刷新")
            }
        } else {
            scope.launch(Dispatchers.IO) {
                runCatching { notifier.cancelAll() }
                cacheTick++
            }
            onNotify("已关闭状态栏常驻胶囊，并取消胶囊自身的周期闹钟与常驻通知")
        }
    }

    val weekdayLabel = "周" + "一二三四五六日".getOrElse((ps.naturalDay - 1).coerceIn(0, 6)) { '一' }
    val kindLabel = when (ps.kind) {
        CurrentClassEngine.Kind.IN_CLASS -> if (ps.currentCourses.isEmpty()) "第${ps.periodNumber}节时段" else "上课中"
        CurrentClassEngine.Kind.BREAK -> "课间休息"
        CurrentClassEngine.Kind.BEFORE_FIRST -> "课前时段"
        CurrentClassEngine.Kind.AFTER_SCHOOL -> if (ps.isRestDay) "今日放假" else "今日已放学"
    }

    fun periodStartOf(p: Int): String = state.settings.periodTimes.getOrNull(p - 1)?.start.orEmpty().ifBlank { "--:--" }
    fun periodEndOf(p: Int): String = state.settings.periodTimes.getOrNull(p - 1)?.end.orEmpty().ifBlank { "--:--" }

    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = "当前上课与空教室胶囊",
            subtitle = "状态栏实时显示教室 · 下课自动推下一间空教室",
            onBack = onBack,
            trailing = {
                HeroIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "刷新",
                    enabled = !manualRefreshing,
                    onClick = {
                        if (!manualRefreshing) {
                            manualRefreshing = true
                            scope.launch(Dispatchers.IO) {
                                runCatching { notifier.refreshAsync(true) }
                                nowMs = System.currentTimeMillis()
                                cacheTick++
                                withContext(Dispatchers.Main) {
                                    manualRefreshing = false
                                    onNotify("已刷新当前上课状态与常驻胶囊")
                                }
                            }
                        }
                    },
                )
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "switches") {
                QmCard(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("在状态栏常驻显示当前上课教室", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                                Spacer(Modifier.height(2.dp))
                                Text("开启后按上课/下课边界自动更新，不常驻联网", fontSize = 12.sp, color = QmD.sub())
                            }
                            Switch(
                                checked = enabled,
                                onCheckedChange = { setCapsuleEnabled(it) },
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = QmD.border())

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("课间到点自动推送下一节空教室", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = QmD.ink())
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "在 我的→提醒设置→课间与空教室 开关控制，响铃受免打扰时段约束",
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = QmD.sub(),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Pill(
                                text = if (state.settings.alertKinds.contains("period")) "当前已开启" else "当前已关闭",
                                containerColor = QmD.accentBg(),
                                contentColor = QmD.accent(),
                            )
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsEnabled) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = QmD.accentBg(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Notifications, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("通知权限未开启，胶囊不会显示", fontSize = 12.sp, color = QmD.ink(), modifier = Modifier.weight(1f))
                                    TextButton(onClick = { openAppNotificationSettings() }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                        Text("去开启", fontSize = 12.sp, color = QmD.accent())
                                    }
                                }
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canExactAlarm) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "未授予精确闹钟权限，周期刷新与课间推送可能延迟数分钟。",
                                fontSize = 12.sp,
                                color = QmD.warn(),
                                lineHeight = 17.sp,
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { openExactAlarmSettings() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("去开启精确闹钟", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            item(key = "statusCard") {
                QmCard(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.School, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("当前状态", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                            Spacer(Modifier.weight(1f))
                            Text("第 ${ps.week} 周 · $weekdayLabel", fontSize = 12.sp, color = QmD.sub())
                            Spacer(Modifier.width(8.dp))
                            Pill(text = kindLabel, containerColor = QmD.accentBg(), contentColor = QmD.accent())
                        }

                        Spacer(Modifier.height(12.dp))

                        // 模拟状态栏胶囊小药丸
                        Text("状态栏胶囊预览", fontSize = 11.sp, color = QmD.sub())
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(50),
                            color = QmD.paper(),
                            border = BorderStroke(1.dp, QmD.border()),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "%02d:%02d".format(ps.nowMinutes / 60, ps.nowMinutes % 60),
                                    fontFamily = QmMono,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = QmD.ink(),
                                )
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    Pill(
                                        text = CurrentClassEngine.capsuleTitle(ps, freeRooms),
                                        containerColor = QmD.accentBg(),
                                        contentColor = QmD.accent(),
                                        fontSize = 12,
                                    )
                                }
                                Box(Modifier.size(7.dp).background(QmD.accent(), CircleShape))
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Text(
                            CurrentClassEngine.summaryBody(ps, freeRooms, cacheSnapshot != null),
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = QmD.ink(),
                        )

                        val cdText = when {
                            ps.minutesLeftInClass != null -> "距当前课程下课还有 ${ps.minutesLeftInClass} 分钟"
                            ps.minutesToNext != null -> "距第 ${ps.nextPeriodNumber} 节开始还有 ${ps.minutesToNext} 分钟"
                            ps.isRestDay -> "今天按放假/调休安排休息"
                            else -> "今日课程时段已结束"
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(cdText, fontFamily = QmMono, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = QmD.accent())

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = QmD.border())

                        // 当前课程列表
                        Text("当前课程", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                        Spacer(Modifier.height(6.dp))
                        if (ps.currentCourses.isEmpty()) {
                            Text(
                                if (ps.kind == CurrentClassEngine.Kind.IN_CLASS) "第 ${ps.periodNumber} 节时段当前无排课" else "当前不在上课时段",
                                fontSize = 12.sp,
                                color = QmD.sub(),
                            )
                        } else {
                            ps.currentCourses.forEach { c ->
                                CourseLine(
                                    course = c,
                                    timeText = "${periodStartOf(c.start)} - ${periodEndOf(c.end)}",
                                    trailingText = ps.minutesLeftInClass?.let { "剩 ${it} 分钟" }.orEmpty(),
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // 下一节课程列表
                        Text("下一节课程", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                        Spacer(Modifier.height(6.dp))
                        if (ps.nextCourses.isEmpty()) {
                            Text(
                                if (ps.hasUpcomingPeriod) "第 ${ps.nextPeriodNumber} 节（${CurrentClassEngine.localTimeLabel(ps.nextStartMinutes)}）暂无固定排课，距开始 ${ps.minutesToNext ?: 0} 分钟，可去空教室自习"
                                else "今日后面没有下一节课了",
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = QmD.sub(),
                            )
                        } else {
                            ps.nextCourses.forEach { c ->
                                CourseLine(
                                    course = c,
                                    timeText = "${periodStartOf(c.start)} - ${periodEndOf(c.end)} · 第${c.start}-${c.end}节",
                                    trailingText = ps.minutesToNext?.let { "距开始 ${it} 分钟" } ?: "",
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = QmD.border())

                        Text(
                            "推荐空教室（第 ${ps.targetStartPeriod}-${ps.targetEndPeriod} 节）",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = QmD.ink(),
                        )
                        Spacer(Modifier.height(8.dp))
                        if (freeRooms.isEmpty()) {
                            Text(
                                when {
                                    cacheSnapshot == null -> "空教室缓存尚未就绪，点击下方「立即联网拉取教室课表缓存」后即可在此推荐"
                                    !ps.hasUpcomingPeriod -> "当前无下一节目标时段，点击下方按钮按第 1 节查询空教室自习"
                                    else -> "本地缓存中本时段暂无推荐空教室，可点击下方按钮实时查询"
                                },
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = QmD.sub(),
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                freeRooms.forEach { room ->
                                    Pill(
                                        text = room,
                                        containerColor = QmD.accentBg(),
                                        contentColor = QmD.accent(),
                                        fontSize = 12,
                                        modifier = Modifier.clickable {
                                            onOpenClassroom(
                                                "classroom?day=${ps.effectiveDay}&start=${ps.targetStartPeriod}&end=${ps.targetEndPeriod}&week=${ps.week}&building=&auto=1&room=${java.net.URLEncoder.encode(room, "UTF-8")}",
                                            )
                                        },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                onOpenClassroom("classroom?day=${ps.effectiveDay}&start=${ps.targetStartPeriod}&end=${ps.targetEndPeriod}&week=${ps.week}&auto=1")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("查看本时段全部空教室")
                        }
                    }
                }
            }

            item(key = "cacheStatus") {
                QmCard(Modifier.fillMaxWidth()) {
                    val cache = cacheSnapshot
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("空教室缓存状态", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                            Spacer(Modifier.weight(1f))
                            if (cache != null && cache.fetchedAt > 0L) {
                                val fresh = System.currentTimeMillis() - cache.fetchedAt <= ClassroomCacheStore.STALE_MS
                                Pill(
                                    text = if (fresh) "较新" else "建议更新",
                                    containerColor = QmD.accentBg(),
                                    contentColor = if (fresh) QmD.accent() else QmD.warn(),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        CacheInfoRow("缓存教室数量", if (cache != null) "${cache.roomCount} 间（节点 ${cache.treeNodes.size} 个）" else "0 间（暂无缓存）")
                        CacheInfoRow(
                            "抓取时间",
                            if (cache != null && cache.fetchedAt > 0L) {
                                SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(cache.fetchedAt))
                            } else {
                                "尚未抓取"
                            },
                        )
                        if (!cache?.term.isNullOrBlank()) {
                            CacheInfoRow("缓存学期", cache?.term.orEmpty())
                        }

                        if (cache == null || cache.roomSlots.isEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "缓存为空时无法本地计算空教室，拉取一次后离线也能查（建议每 2 小时更新一次）。",
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = QmD.warn(),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                if (fetchingCache) return@Button
                                fetchingCache = true
                                scope.launch(Dispatchers.IO) {
                                    val message: String = try {
                                        val session = CampusRepository(ctx).classroomSession()
                                        if (session == null) {
                                            "未获取到教务会话，请先在 App 内登录教务后再拉取教室缓存"
                                        } else {
                                            val cacheStore = ClassroomCacheStore(ctx)
                                            val res = ClassroomApi().fetchRoomSlots(session.first, session.second, state.semester.currentXq, cache = cacheStore, timeBudgetMs = 120_000L)
                                            val snap = cacheStore.load() ?: cacheStore.mergeAsync(res, res.term.ifBlank { state.semester.currentXq }, System.currentTimeMillis())
                                            "教室课表缓存拉取完成，共 ${snap.roomCount} 间教室"
                                        }
                                    } catch (e: Exception) {
                                        "拉取教室缓存失败：${e.message ?: "网络异常，请稍后重试"}"
                                    }
                                    cacheTick++
                                    withContext(Dispatchers.Main) {
                                        fetchingCache = false
                                        onNotify(message)
                                    }
                                }
                            },
                            enabled = !fetchingCache,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            if (fetchingCache) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = QmD.card(),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("正在拉取教室课表缓存…")
                            } else {
                                Text(if (cache == null || cache.roomSlots.isEmpty()) "立即联网拉取教室课表缓存" else "重新拉取最新教室课表缓存")
                            }
                        }
                    }
                }
            }

            item(key = "continuousFree") {
                QmCard(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.School, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("下课连续空教室推荐", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                            Spacer(Modifier.weight(1f))
                            if (continuousFreeRooms.isNotEmpty()) {
                                Pill(text = "自第 ${ps.targetStartPeriod} 节起", containerColor = QmD.accentBg(), contentColor = QmD.accent())
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "结合课表找出从第 ${ps.targetStartPeriod} 节起连续空闲的教室，优先常用教室与同楼栋，点击直达查询。",
                            fontSize = 12.sp,
                            color = QmD.sub(),
                            lineHeight = 17.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        if (continuousFreeRooms.isEmpty()) {
                            Text(
                                if (cacheSnapshot?.roomSlots.isNullOrEmpty())
                                    "拉取教室缓存后自动生成连续空教室推荐"
                                else "当前时段没有连续空闲的教室（可能马上要上课或教室全满）",
                                fontSize = 12.sp,
                                color = QmD.sub(),
                            )
                        } else {
                            continuousFreeRooms.forEach { rec ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = QmD.accentBg(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .clickable {
                                            onOpenClassroom(
                                                "classroom?day=${ps.effectiveDay}&start=${rec.fromPeriod}&end=${rec.toPeriod}&week=${ps.week}&auto=1&room=${java.net.URLEncoder.encode(rec.room, "UTF-8")}",
                                            )
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(rec.room, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = QmD.ink())
                                            Text(
                                                "${rec.building} · 第${rec.fromPeriod}-${rec.toPeriod}节连续空闲（共 ${rec.freePeriods} 节）" +
                                                    if (rec.sameBuildingAsCurrent) " · 同楼直达" else "",
                                                fontSize = 11.sp,
                                                color = QmD.sub(),
                                                lineHeight = 16.sp,
                                            )
                                        }
                                        if (rec.sameBuildingAsCurrent) {
                                            Pill(text = "同楼", containerColor = QmD.card(), contentColor = QmD.accent())
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = QmD.sub(), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "heatmap") {
                QmCard(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = QmD.accent(), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("楼栋空教室热力图", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = QmD.ink())
                            Spacer(Modifier.weight(1f))
                            Pill(text = "第 ${ps.week} 周 · $weekdayLabel", containerColor = QmD.accentBg(), contentColor = QmD.accent())
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "颜色越深表示该时段整栋楼的空教室越多；点选楼栋查看，点击时段直达空教室查询。",
                            fontSize = 12.sp,
                            color = QmD.sub(),
                            lineHeight = 17.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        if (heatmapRows.isEmpty()) {
                            Text(
                                if (cacheSnapshot?.roomSlots.isNullOrEmpty()) "拉取教室缓存后自动生成楼栋热力图" else "当前无可用楼栋数据",
                                fontSize = 12.sp,
                                color = QmD.sub(),
                            )
                        } else {
                            val activeBuilding = selectedHeatBuilding.takeIf { sel -> heatmapRows.any { it.building == sel } }
                                ?: heatmapRows.first().building
                            val activeRow = heatmapRows.first { it.building == activeBuilding }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                heatmapRows.forEach { row ->
                                    val selected = row.building == activeBuilding
                                    Pill(
                                        text = "${row.building} ${row.totalRooms}间",
                                        containerColor = if (selected) QmD.accent() else QmD.paper(),
                                        contentColor = if (selected) QmD.card() else QmD.ink(),
                                        fontSize = 11,
                                        modifier = Modifier.clickable { selectedHeatBuilding = row.building },
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                activeRow.cells.forEach { cell ->
                                    val ratio = cell.freeRatio.toFloat()
                                    val bg = lerp(QmD.paper(), QmD.accent(), 0.10f + 0.85f * ratio)
                                    val fg = if (ratio > 0.55f) QmD.card() else QmD.ink()
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                onOpenClassroom(
                                                    "classroom?day=${ps.effectiveDay}&start=${cell.startPeriod}&end=${cell.endPeriod}&week=${ps.week}&building=${java.net.URLEncoder.encode(activeRow.building, "UTF-8")}&auto=1",
                                                )
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(34.dp)
                                                .background(bg, RoundedCornerShape(8.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("${cell.freeRooms}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = fg)
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text("${cell.startPeriod}-${cell.endPeriod}", fontSize = 10.sp, color = QmD.sub())
                                    }
                                }
                            }
                            val best = SmartClassroom.bestBlocks(activeRow, fromPeriod = ps.targetStartPeriod)
                            if (best.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "今日剩余时段最空：" + best.joinToString("、") {
                                        "第 ${it.startPeriod}-${it.endPeriod} 节（${it.freeRooms}/${it.totalRooms} 间）"
                                    },
                                    fontSize = 11.sp,
                                    color = QmD.sub(),
                                    lineHeight = 16.sp,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "holidayEntry") {
                OutlinedButton(
                    onClick = { onOpenHolidayAdjust() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp), tint = QmD.ink())
                    Spacer(Modifier.width(8.dp))
                    Text("设置调休/假期安排", fontSize = 14.sp, color = QmD.ink(), modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp), tint = QmD.sub())
                }
            }

            item(key = "bottomSpace") {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun CourseLine(course: Course, timeText: String, trailingText: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = QmD.paper(),
        border = BorderStroke(1.dp, QmD.border()),
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(course.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = QmD.ink(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(
                    "${course.room.ifBlank { "教室待定" }} · ${course.start}-${course.end}节 · $timeText",
                    fontSize = 11.sp,
                    color = QmD.sub(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailingText.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(trailingText, fontFamily = QmMono, fontSize = 11.sp, color = QmD.accent(), fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun CacheInfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, color = QmD.sub(), modifier = Modifier.width(84.dp))
        Text(value, fontSize = 13.sp, color = QmD.ink(), fontWeight = FontWeight.Medium, fontFamily = QmMono)
    }
}
