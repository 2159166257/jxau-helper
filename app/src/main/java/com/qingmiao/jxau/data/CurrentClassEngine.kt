package com.qingmiao.jxau.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 当前上课 / 课间空教室状态引擎（纯 Kotlin，JVM 可测，零 Android 依赖）。
 * 用于状态栏常驻小胶囊、精确周期 tick 与 NowClassScreen。
 */
object CurrentClassEngine {
    private val SHANGHAI: ZoneId = ZoneId.of("Asia/Shanghai")

    enum class Kind { IN_CLASS, BREAK, BEFORE_FIRST, AFTER_SCHOOL }

    data class PeriodState(
        val kind: Kind,
        val periodNumber: Int, // 当前所在节次（1..12），课间为刚结束的那节
        val week: Int,
        val effectiveDay: Int, // 1..7，放假（0 时映射回自然星期并标记 isRestDay）
        val isRestDay: Boolean,
        val naturalDay: Int,
        val dateText: String, // ISO 日期
        val currentCourses: List<Course>,
        val nextCourses: List<Course>,
        val nextPeriodNumber: Int, // 下一节（或即将开始的第一节）节次号；无则 0
        val currentEndMinutes: Int?, // 当前课/当前节结束分钟（0 点起算）
        val nextStartMinutes: Int?, // 下一节开始分钟
        val targetStartPeriod: Int, // 用于查空教室的起始节（与下一节相同）
        val targetEndPeriod: Int,
        val minutesToNext: Int?, // 距离下一节开始还有多少分钟
        val minutesLeftInClass: Int?, // 当前课距离下课还有多少分钟
        val nowMinutes: Int,
    ) {
        val date: LocalDate get() = LocalDate.parse(dateText)
        val hasUpcomingPeriod: Boolean get() = nextPeriodNumber in 1..12 && nextStartMinutes != null
    }

    fun compute(
        settings: AppSettings,
        courses: List<Course>,
        nowMs: Long,
        holidayRules: Map<String, Int> = emptyMap(),
        weekOverrides: Map<String, Int> = emptyMap(),
        skipOfficialBreaks: Boolean = false,
    ): PeriodState {
        val zdt = Instant.ofEpochMilli(nowMs).atZone(SHANGHAI)
        val today = zdt.toLocalDate()
        val nowMin = zdt.hour * 60 + zdt.minute
        val naturalDay = today.dayOfWeek.value
        val effDayRaw = HolidayAdjust.effectiveDayOfWeek(today, holidayRules, skipOfficialBreaks)
        val isRest = effDayRaw == HolidayAdjust.OFF
        val effDay = if (isRest) naturalDay else effDayRaw
        val week = HolidayAdjust.effectiveWeek(settings, 1, today, weekOverrides)

        val periodStarts = (1..12).map { p ->
            val text = settings.periodTimes.getOrNull(p - 1)?.start.orEmpty()
            (DateUtils.parseMinutes(text) ?: (DEFAULT_PERIOD_TIMES.getOrNull(p - 1)?.start?.let(DateUtils::parseMinutes) ?: (480 + (p - 1) * 50)))
        }
        val periodEnds = (1..12).map { p ->
            val text = settings.periodTimes.getOrNull(p - 1)?.end.orEmpty()
            (DateUtils.parseMinutes(text) ?: (DEFAULT_PERIOD_TIMES.getOrNull(p - 1)?.end?.let(DateUtils::parseMinutes) ?: (525 + (p - 1) * 50)))
        }

        fun coursesAt(day: Int, period: Int): List<Course> =
            if (period !in 1..12 || week !in 1..30) emptyList()
            else courses.filter { it.day == day && it.start <= period && it.end >= period && it.start in 1..12 && it.end in it.start..12 && it.activeIn(week) }.sortedBy { it.start }

        if (isRest) {
            return PeriodState(
                kind = Kind.AFTER_SCHOOL, periodNumber = 0, week = week, effectiveDay = naturalDay, isRestDay = true, naturalDay = naturalDay,
                dateText = today.toString(), currentCourses = emptyList(), nextCourses = emptyList(), nextPeriodNumber = 0,
                currentEndMinutes = null, nextStartMinutes = null, targetStartPeriod = 1, targetEndPeriod = 1,
                minutesToNext = null, minutesLeftInClass = null, nowMinutes = nowMin,
            )
        }

        val currentIdx = (0 until 12).firstOrNull { i -> nowMin in periodStarts[i]..periodEnds[i] }
        if (currentIdx != null) {
            val p = currentIdx + 1
            val curCourses = coursesAt(effDay, p)
            val lastEndMin = curCourses.mapNotNull { c -> periodEnds.getOrNull(c.end - 1) }.maxOrNull() ?: periodEnds[currentIdx]
            // 找当前这一连堂课结束后的下一节（或当天后面第一节有课/时段）
            val afterCoursesEnd = curCourses.mapNotNull { c -> periodEnds.getOrNull(c.end - 1) }.maxOrNull() ?: periodEnds[currentIdx]
            val immediateNextIdx = (0 until 12).firstOrNull { j -> j > currentIdx && periodStarts[j] > nowMin }
            val nextP = if (immediateNextIdx != null) immediateNextIdx + 1 else 0
            val nextCourses = if (nextP > 0) coursesAt(effDay, nextP) else emptyList()
            val nextStart = if (immediateNextIdx != null) periodStarts[immediateNextIdx] else null
            // 空教室推荐目标：优先瞄准“这连堂课下课后”的下一时段（避免把连着上的第 2 节当成自习推荐）
            val studyIdx = (0 until 12).firstOrNull { j -> j >= currentIdx && periodStarts[j] > afterCoursesEnd }
            val studyP = if (studyIdx != null) studyIdx + 1 else (if (nextP > 0) nextP else p)
            return PeriodState(
                kind = Kind.IN_CLASS, periodNumber = p, week = week, effectiveDay = effDay, isRestDay = false, naturalDay = naturalDay,
                dateText = today.toString(), currentCourses = curCourses, nextCourses = nextCourses, nextPeriodNumber = nextP,
                currentEndMinutes = lastEndMin, nextStartMinutes = nextStart,
                targetStartPeriod = studyP, targetEndPeriod = studyP,
                minutesToNext = nextStart?.let { (it - nowMin).coerceAtLeast(0) },
                minutesLeftInClass = (afterCoursesEnd - nowMin).coerceAtLeast(0), nowMinutes = nowMin,
            )
        }

        // 不在任何一节区间内：判断是课前还是课间
        val lastFinishedIdx = (0 until 12).lastOrNull { i -> periodEnds[i] < nowMin }
        val nextIdx = (0 until 12).firstOrNull { j -> periodStarts[j] > nowMin }
        if (nextIdx == null) {
            return PeriodState(
                kind = Kind.AFTER_SCHOOL, periodNumber = lastFinishedIdx?.plus(1) ?: 12, week = week, effectiveDay = effDay, isRestDay = false, naturalDay = naturalDay,
                dateText = today.toString(), currentCourses = emptyList(), nextCourses = emptyList(), nextPeriodNumber = 0,
                currentEndMinutes = lastFinishedIdx?.let { periodEnds[it] }, nextStartMinutes = null, targetStartPeriod = 1, targetEndPeriod = 1,
                minutesToNext = null, minutesLeftInClass = null, nowMinutes = nowMin,
            )
        }
        val nextP = nextIdx + 1
        val nextCourses = coursesAt(effDay, nextP)
        val kind = if (lastFinishedIdx == null) Kind.BEFORE_FIRST else Kind.BREAK
        return PeriodState(
            kind = kind, periodNumber = lastFinishedIdx?.plus(1) ?: 0, week = week, effectiveDay = effDay, isRestDay = false, naturalDay = naturalDay,
            dateText = today.toString(), currentCourses = emptyList(), nextCourses = nextCourses, nextPeriodNumber = nextP,
            currentEndMinutes = lastFinishedIdx?.let { periodEnds[it] }, nextStartMinutes = periodStarts[nextIdx],
            targetStartPeriod = nextP, targetEndPeriod = nextP,
            minutesToNext = (periodStarts[nextIdx] - nowMin).coerceAtLeast(0), minutesLeftInClass = null, nowMinutes = nowMin,
        )
    }

    /** 计算下一节的空教室列表（先按偏好排序，纯本地缓存计算，不访问网络）。 */
    fun nextFreeRooms(
        state: PeriodState,
        roomSlots: Map<String, List<ClassroomSlot>>,
        treeNodes: List<String>,
        favoriteBuildings: List<String> = emptyList(),
        favoriteRooms: List<String> = emptyList(),
        limit: Int = 12,
        roomBuildings: Map<String, String> = emptyMap(),
    ): List<String> {
        if (!state.hasUpcomingPeriod || roomSlots.isEmpty()) return emptyList()
        val targetWeeks = if (state.week in 1..30) setOf(state.week) else (1..12).toSet()
        return try {
            val ev = ClassroomLogic.evaluate(
                roomSlots = roomSlots,
                treeNodes = treeNodes,
                day = state.effectiveDay.coerceIn(1, 7),
                start = state.targetStartPeriod.coerceIn(1, 12),
                end = state.targetEndPeriod.coerceIn(1, 12),
                targetWeeks = targetWeeks,
                favoritesBuildings = favoriteBuildings,
                maxRooms = 2000,
                roomBuildings = roomBuildings,
            )
            val empty = ev.rooms.filter { !it.occupied }.map { it.name }
            ClassroomLogic.orderEmptyRooms(empty, favoriteRooms, favoriteBuildings).take(limit)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun fmtHm(min: Int): String = "%02d:%02d".format(min / 60, min % 60)

    /** 状态栏小胶囊短标题（折叠态显示，控制在 10 个汉字左右）。 */
    fun capsuleTitle(state: PeriodState, freeRooms: List<String>): String {
        if (state.isRestDay) return "今天放假"
        val firstFree = freeRooms.firstOrNull()?.let { shortRoom(it) }
        return when (state.kind) {
            Kind.IN_CLASS -> {
                val room = state.currentCourses.firstOrNull { it.room.isNotBlank() }?.room?.let(::shortRoom)
                when {
                    room != null -> "在 $room"
                    state.currentCourses.isNotEmpty() -> "${state.currentCourses.first().name.take(5)}"
                    else -> "第${state.periodNumber}节自习"
                }
            }
            Kind.BREAK -> if (firstFree != null) "课间→$firstFree" else "课间休息"
            Kind.BEFORE_FIRST -> {
                val room = state.nextCourses.firstOrNull { it.room.isNotBlank() }?.room?.let(::shortRoom) ?: firstFree
                if (room != null) "首节 $room" else "今日上课"
            }
            Kind.AFTER_SCHOOL -> "今日无课啦"
        }
    }

    fun summaryBody(state: PeriodState, freeRooms: List<String>, roomDataReady: Boolean = true): String {
        val weekday = "周" + "一二三四五六日".getOrElse((state.naturalDay - 1).coerceIn(0, 6)) { '一' }
        val roomPart = when {
            freeRooms.isNotEmpty() -> "推荐空教室：${freeRooms.take(3).joinToString("、")}"
            !roomDataReady -> "空教室缓存未就绪，点我看实时查询"
            else -> "点击查询本时段空教室"
        }
        return when (state.kind) {
            Kind.IN_CLASS -> {
                val cur = state.currentCourses.firstOrNull()
                val curText = if (cur != null) "正在上：${cur.name}${if (cur.room.isNotBlank()) " @ ${cur.room}" else ""}（剩 ${state.minutesLeftInClass ?: 0} 分钟）" else "第 ${state.periodNumber} 节（当前无排课）"
                val nextText = if (state.hasUpcomingPeriod) "｜下节 ${fmtHm(state.nextStartMinutes ?: 0)} ${state.nextCourses.firstOrNull()?.let { "${it.name} @ ${it.room}" } ?: "自习"}" else "｜今日后面没排课了"
                "$curText\n$nextText\n$roomPart"
            }
            Kind.BREAK -> {
                val nextText = state.nextCourses.firstOrNull()?.let { "下一节 ${fmtHm(state.nextStartMinutes ?: 0)} ${it.name}${if (it.room.isNotBlank()) " @ ${it.room}" else ""}" }
                    ?: if (state.hasUpcomingPeriod) "下一节 ${fmtHm(state.nextStartMinutes ?: 0)} 暂无固定课程" else ""
                "下课啦！距下一节还有 ${state.minutesToNext ?: 0} 分钟\n$nextText\n$roomPart"
            }
            Kind.BEFORE_FIRST -> {
                val nextText = state.nextCourses.firstOrNull()?.let { "第一节 ${fmtHm(state.nextStartMinutes ?: 0)} ${it.name}${if (it.room.isNotBlank()) " @ ${it.room}" else ""}" }
                    ?: "第一节 ${fmtHm(state.nextStartMinutes ?: 0)} 暂无固定课程"
                "$weekday 早上好 · 第 ${state.week} 周\n$nextText\n$roomPart"
            }
            Kind.AFTER_SCHOOL -> {
                if (state.isRestDay) "今天是放假/调休休息日 · 第 ${state.week} 周\n点击查询其它时段空教室自习"
                else "今天的课全部结束啦（第 ${state.week} 周）\n点击查询晚间或明天空教室自习"
            }
        }
    }

    private fun shortRoom(room: String): String {
        val trimmed = room.trim()
        return if (trimmed.length <= 7) trimmed else trimmed.takeLast(5)
    }

    /** 计算下一次周期 tick 的精确触发时间（每个上课/下课边界点触发；晚上最后一节课后则排到明早第一节前 5 分钟）。 */
    fun nextTickAtMs(settings: AppSettings, nowMs: Long): Long {
        val zdt = Instant.ofEpochMilli(nowMs).atZone(SHANGHAI)
        val baseDate = zdt.toLocalDate()
        val candidates = mutableListOf<LocalDateTime>()
        for (dayOffset in 0L..1L) {
            val d = baseDate.plusDays(dayOffset)
            for (p in 1..12) {
                val sText = settings.periodTimes.getOrNull(p - 1)?.start.orEmpty()
                val eText = settings.periodTimes.getOrNull(p - 1)?.end.orEmpty()
                val sMin = DateUtils.parseMinutes(sText) ?: continue
                val eMin = DateUtils.parseMinutes(eText) ?: continue
                candidates += LocalDateTime.of(d, LocalTime.of(sMin / 60, sMin % 60))
                candidates += LocalDateTime.of(d, LocalTime.of(eMin / 60, eMin % 60))
            }
        }
        val nowInstant = Instant.ofEpochMilli(nowMs)
        val next = candidates.map { it.atZone(SHANGHAI).toInstant() }.filter { it.toEpochMilli() > nowMs + 2_000L }.minOrNull()
        return (next ?: nowInstant.plusSeconds(15 * 60)).toEpochMilli()
    }

    fun localTimeLabel(minutes: Int?): String = minutes?.let(::fmtHm).orEmpty()

    fun shortDateLabel(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("MM-dd"))
}
