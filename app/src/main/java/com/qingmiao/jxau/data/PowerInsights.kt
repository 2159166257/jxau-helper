package com.qingmiao.jxau.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/** 趋势图上的一天用电（kWh）。 */
data class PowerPoint(val day: String, val kwh: Double)

/**
 * 电量洞察（v2.14.0）：基于本机 [ElectricitySnapshot] 快照与读数估算日均用电、预计可用天数与本月花费。
 * 纯函数，便于单元测试；所有计算只依赖已保存数据，不访问网络。
 */
data class PowerInsight(
    val roomKey: String = "",
    val roomName: String = "",
    val source: String = "",
    val latestBalance: Double? = null,
    val unit: String = "kWh",
    val dailyAverage: Double? = null,
    val daysLeft: Double? = null,
    val weekKwh: Double? = null,
    val monthKwh: Double? = null,
    val monthCost: Double? = null,
    val forecastMonthKwh: Double? = null,
    val forecastMonthCost: Double? = null,
    val updatedAt: Long = 0L,
    val lowBalance: Boolean = false,
    val series: List<PowerPoint> = emptyList(),
    /** 近 30 天每日用电（按日期升序），供电费页 7/30 天趋势切换。 */
    val series30: List<PowerPoint> = emptyList(),
    val hasSnapshot: Boolean = false,
    /** 最近一天用电是否异常突增（≥ 前 7 日均值 2 倍且 ≥ 3 度）。 */
    val usageSurge: Boolean = false,
    val surgeDay: String? = null,
    val surgeKwh: Double? = null,
    val surgeMultiple: Double? = null,
    /** 同一房间相邻快照余额明显上升时识别到的最近一次充值。 */
    val lastRechargeKwh: Double? = null,
    val lastRechargeAt: Long? = null,
)

/** 低于日均用量 3 天视为电量偏低（动态阈值）。 */
const val POWER_LOW_DAYS = 3.0

/** 用电突增判定：最新一天 ≥ 前 7 日均值的倍数阈值，且绝对用量不低于该值。 */
const val POWER_SURGE_RATIO = 2.0
const val POWER_SURGE_MIN_KWH = 3.0

/** 相邻快照余额上升超过该值（度）视为一次充值。 */
const val POWER_RECHARGE_MIN_KWH = 1.0

/** 从最新一天的用电与前 7 日均值判断是否突增。 */
fun detectUsageSurge(daily: List<WanxiaoUsage>): Triple<String, Double, Double>? {
    val sorted = daily.filter { it.day.isNotBlank() && it.kwh.isFinite() && it.kwh >= 0.0 }.sortedBy { it.day }
    val latest = sorted.lastOrNull() ?: return null
    val prior = sorted.dropLast(1).takeLast(7)
    if (prior.size < 3) return null
    val avg = prior.map { it.kwh }.average()
    if (avg <= 0.0 || latest.kwh < POWER_SURGE_MIN_KWH) return null
    val ratio = latest.kwh / avg
    return if (ratio >= POWER_SURGE_RATIO) Triple(latest.day, latest.kwh, ratio) else null
}

/** 找出同一房间按时间排序的快照里最近一次余额上升（充值）。 */
fun findLastRecharge(room: List<ElectricitySnapshot>): Pair<Double, Long>? {
    val sorted = room.sortedBy { it.capturedAt }
    var last: Pair<Double, Long>? = null
    for (i in 1 until sorted.size) {
        val delta = sorted[i].remainingKwh - sorted[i - 1].remainingKwh
        if (delta >= POWER_RECHARGE_MIN_KWH) last = delta to sorted[i].capturedAt
    }
    return last
}

/**
 * 合并同一房间多次快照的每日用量，按日期去重（较新的快照覆盖旧值）并按日期升序。
 * 完美校园单次只返回近几天明细，靠本机快照逐日累积才能得到 30 天趋势。
 */
fun mergeDailyUsage(room: List<ElectricitySnapshot>): List<PowerPoint> {
    val byDay = sortedMapOf<String, Double>()
    room.sortedBy { it.capturedAt }.forEach { snap ->
        snap.dailyUse
            .filter { it.day.isNotBlank() && it.kwh.isFinite() && it.kwh >= 0.0 }
            .forEach { byDay[it.day] = it.kwh }
    }
    return byDay.map { PowerPoint(it.key, it.value) }
}

/** 同一天同一房间只保留一条快照（以最新一次查询为准），并按房间最多保留 60 条。 */
fun appendElectricitySnapshot(
    existing: List<ElectricitySnapshot>,
    snapshot: ElectricitySnapshot,
    zone: ZoneId = ZoneId.systemDefault(),
): List<ElectricitySnapshot> {
    val day = java.time.Instant.ofEpochMilli(snapshot.capturedAt).atZone(zone).toLocalDate()
    fun sameDay(s: ElectricitySnapshot): Boolean =
        java.time.Instant.ofEpochMilli(s.capturedAt).atZone(zone).toLocalDate() == day
    val replaced = existing.filterNot { it.source == snapshot.source && it.roomKey == snapshot.roomKey && sameDay(it) }
    val merged = (replaced + snapshot).sortedBy { it.capturedAt }
    val roomKey = snapshot.roomKey
    val sameRoom = merged.filter { it.source == snapshot.source && it.roomKey == roomKey }
    val overflow = sameRoom.size - 60
    if (overflow <= 0) return merged
    val dropIds = sameRoom.take(overflow).map { it.id }.toSet()
    return merged.filterNot { it.id in dropIds }
}

/**
 * 计算电量洞察：
 *  - 优先使用最新快照的近日用电明细（完美校园 weekuselist）估算日均；
 *  - 其次用同一房间相邻快照的剩余电量差 / 天数估算；
 *  - 再次回退到本地读数 [ElectricityReading]；
 *  - 本月用量优先用快照里上游返回的月用量，否则用明细中本月天数累加，再按已过天数预测月底。
 */
fun computePowerInsight(
    state: PersistedState,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): PowerInsight {
    val threshold = state.lifeSettings.lowBalanceThreshold
    val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val snapshots = state.electricitySnapshots
    val latest = snapshots.maxByOrNull { it.capturedAt }

    if (latest != null) {
        val room = snapshots.filter { it.roomKey == latest.roomKey && it.source == latest.source }.sortedBy { it.capturedAt }
        val daily = latest.dailyUse
            .filter { it.day.isNotBlank() && it.kwh.isFinite() && it.kwh >= 0.0 }
            .sortedBy { it.day }
        val recent = daily.takeLast(7)
        val recent30 = mergeDailyUsage(room).takeLast(30)
        val mergedDaily = mergeDailyUsage(room).map { WanxiaoUsage(it.day, "", it.kwh) }
        var dailyAvg: Double? = recent.takeIf { it.isNotEmpty() }?.map { it.kwh }?.average()?.takeIf { it > 0.0 }

        if (dailyAvg == null && room.size >= 2) {
            val first = room.first()
            val days = ChronoUnit.DAYS.between(
                java.time.Instant.ofEpochMilli(first.capturedAt).atZone(zone).toLocalDate(),
                java.time.Instant.ofEpochMilli(latest.capturedAt).atZone(zone).toLocalDate(),
            ).coerceAtLeast(1L)
            val spent = first.remainingKwh - latest.remainingKwh
            if (spent > 0.0) dailyAvg = spent / days
        }

        val balance = latest.remainingKwh
        val daysLeft = dailyAvg?.takeIf { it > 0.0 }?.let { balance / it }
        val weekKwh = daily.takeLast(7).takeIf { it.isNotEmpty() }?.sumOf { it.kwh }
        val monthPrefix = String.format(Locale.US, "%04d-%02d", today.year, today.monthValue)
        val monthFromDaily = daily.filter { it.day.startsWith(monthPrefix) }.takeIf { it.isNotEmpty() }?.sumOf { it.kwh }
        val monthKwh = latest.monthKwh.takeIf { it > 0.0 } ?: monthFromDaily
        val monthCost = latest.monthCost.takeIf { it > 0.0 }
        val dayOfMonth = today.dayOfMonth.coerceAtLeast(1)
        val daysInMonth = today.lengthOfMonth().toDouble()
        val forecastMonthKwh = when {
            monthKwh != null -> monthKwh / dayOfMonth * daysInMonth
            dailyAvg != null -> dailyAvg * daysInMonth
            else -> null
        }
        // 没有金额或单价时只预测用量，不编造金额。
        val forecastMonthCost = when {
            monthCost != null -> monthCost / dayOfMonth * daysInMonth
            dailyAvg != null && latest.monthKwh > 0.0 && latest.monthCost > 0.0 ->
                latest.monthCost / latest.monthKwh * dailyAvg * daysInMonth
            else -> null
        }
        val low = when {
            balance <= 0.0 -> true
            dailyAvg != null && dailyAvg > 0.0 -> balance < dailyAvg * POWER_LOW_DAYS
            else -> threshold > 0.0 && balance <= threshold
        }
        val surge = detectUsageSurge(mergedDaily)
        val recharge = findLastRecharge(room)
        return PowerInsight(
            roomKey = latest.roomKey,
            roomName = latest.roomName,
            source = latest.source,
            latestBalance = balance,
            unit = "kWh",
            dailyAverage = dailyAvg,
            daysLeft = daysLeft,
            weekKwh = weekKwh,
            monthKwh = monthKwh,
            monthCost = monthCost,
            forecastMonthKwh = forecastMonthKwh,
            forecastMonthCost = forecastMonthCost,
            updatedAt = latest.capturedAt,
            lowBalance = low,
            series = recent.map { PowerPoint(it.day, it.kwh) },
            series30 = recent30.map { PowerPoint(it.day, it.kwh) },
            hasSnapshot = true,
            usageSurge = surge != null,
            surgeDay = surge?.first,
            surgeKwh = surge?.second,
            surgeMultiple = surge?.third,
            lastRechargeKwh = recharge?.first,
            lastRechargeAt = recharge?.second,
        )
    }

    // 回退：没有快照时用本地读数（完美校园 kWh 优先，其次手动余额）。
    val readings = state.electricityReadings
    val kwhReadings = readings.filter { it.unit == "kWh" }.sortedBy { it.recordedAt }
    val latestReading = kwhReadings.lastOrNull() ?: readings.maxByOrNull { it.recordedAt } ?: return PowerInsight()
    val useKwh = latestReading.unit == "kWh"
    val prior = readings.filter { it.unit == latestReading.unit && it.source == latestReading.source && it.recordedAt < latestReading.recordedAt }
        .maxByOrNull { it.recordedAt }
    var dailyAvg: Double? = null
    if (prior != null) {
        val days = ((latestReading.recordedAt - prior.recordedAt) / 86_400_000L).coerceAtLeast(1)
        val spent = prior.balance - latestReading.balance
        if (spent > 0.0) dailyAvg = spent / days
    }
    val daysLeft = dailyAvg?.takeIf { it > 0.0 }?.let { latestReading.balance / it }
    val low = when {
        dailyAvg != null && dailyAvg > 0.0 -> latestReading.balance < dailyAvg * POWER_LOW_DAYS
        threshold > 0.0 -> latestReading.balance <= threshold
        else -> false
    }
    return PowerInsight(
        roomKey = latestReading.id,
        roomName = latestReading.note,
        source = latestReading.source,
        latestBalance = latestReading.balance,
        unit = if (useKwh) "kWh" else "CNY",
        dailyAverage = dailyAvg,
        daysLeft = daysLeft,
        updatedAt = latestReading.recordedAt,
        lowBalance = low,
    )
}

/** 把洞察拼成一句可读的低电量提醒文案（供通知中心与首页复用）。 */
fun PowerInsight.alertBody(): String {
    val unit = if (unit == "kWh") "度" else "元"
    val balance = latestBalance ?: return ""
    val name = roomName.ifBlank { "当前房间" }
    val left = daysLeft
    val daysPart = if (left != null) "，预计还能用 ${String.format(Locale.US, "%.1f", left)} 天" else ""
    val avgPart = dailyAverage?.let { "，日均 ${String.format(Locale.US, "%.2f", it)} $unit" }.orEmpty()
    return "$name 剩余 ${String.format(Locale.US, "%.2f", balance)} $unit$daysPart$avgPart，请及时通过完美校园官方渠道充值"
}
