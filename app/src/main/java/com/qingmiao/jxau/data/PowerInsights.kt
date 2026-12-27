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
    val hasSnapshot: Boolean = false,
)

/** 低于日均用量 3 天视为电量偏低（动态阈值）。 */
const val POWER_LOW_DAYS = 3.0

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
            hasSnapshot = true,
        )
    }

    // 回退：没有快照时用本地读数（完美校园 kWh 优先，其次手动余额）。
    val readings = state.electricityReadings
    val kwhReadings = readings.filter { it.unit == "kWh" }.sortedBy { it.recordedAt }
    val latestReading = kwhReadings.lastOrNull() ?: readings.maxByOrNull { it.recordedAt } ?: return PowerInsight()
    val useKwh = latestReading.unit == "kWh"
    val prior = readings.filter { it.unit == latestReading.unit && it.recordedAt < latestReading.recordedAt }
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
