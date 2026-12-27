package com.qingmiao.jxau.data

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 月度账单条目（v2.16.0）：以本机快照与读数估算，无上游月度接口时使用。 */
data class PowerMonthBill(
    val month: String,
    val daysCovered: Int,
    val kwh: Double,
    val cost: Double? = null,
    val avgDaily: Double = 0.0,
    val forecastKwh: Double = 0.0,
    val rechargeKwh: Double = 0.0,
) {
    val dayRange: String get() = "$month-01 ~ $month-%02d".format(daysCovered.coerceIn(1, 31))
}

/** 一次充值/余额跃升事件。 */
data class PowerRechargeEvent(
    val day: String,
    val at: Long,
    val deltaKwh: Double,
    val balanceAfter: Double,
    val source: String = "snapshot",
)

/** 趋势图某一天的明细，点击柱状图可查看。 */
data class PowerDayDetail(
    val day: String,
    val kwh: Double,
    val weekday: String = "",
    val rechargeKwh: Double = 0.0,
    val note: String = "",
)

/**
 * 水电数据价值化（v2.16.0）：
 * - 按月汇总已累积快照/读数的用电量、估算花费、月底预测与月内充值；
 * - 从相邻快照余额上升中抽取多次充值时间线（不再只识别最近一次）；
 * - 为趋势图每天附加明细说明，点击柱子即可看到当日用电与充值。
 * 纯 JVM 函数，不访问网络、不编造上游未给出的金额。
 */
object PowerReconcile {
    private val dayFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    fun snapshotsForRoom(state: PersistedState, insight: PowerInsight): List<ElectricitySnapshot> =
        state.electricitySnapshots
            .filter { it.roomKey == insight.roomKey && it.source == insight.source }
            .sortedBy { it.capturedAt }

    /** 按月份聚合近 [months] 个月的用电账单；当月用已过天数推算月底用量。 */
    fun monthlyBills(
        state: PersistedState,
        insight: PowerInsight,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.of("Asia/Shanghai"),
        months: Int = 6,
    ): List<PowerMonthBill> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val startMonth = YearMonth.from(today).minusMonths(months - 1L)
        val room = snapshotsForRoom(state, insight)
        val daily = mergeDailyUsage(room)
        val recharges = rechargeEvents(state, insight, zone)

        return (0 until months).map { offset ->
            val ym = startMonth.plusMonths(offset.toLong())
            val prefix = ym.toString()
            val monthDays = daily.filter { it.day.startsWith(prefix) }
            val coveredDays = if (ym == YearMonth.from(today)) today.dayOfMonth else ym.lengthOfMonth()
            val fromSnapshots = monthDays.sumOf { it.kwh }
            val monthSnap = room.filter { dayOf(it.capturedAt, zone).startsWith(prefix) }.maxByOrNull { it.capturedAt }
            val kwh = when {
                monthDays.isNotEmpty() -> fromSnapshots
                else -> monthSnap?.monthKwh?.takeIf { it > 0.0 } ?: 0.0
            }
            val unitPrice = room.mapNotNull { s ->
                if (s.monthKwh > 0.0 && s.monthCost > 0.0) s.monthCost / s.monthKwh else null
            }.lastOrNull()
            val cost = monthSnap?.monthCost?.takeIf { it > 0.0 && monthDays.isEmpty() }
                ?: unitPrice?.let { kwh * it }
            val avg = if (coveredDays > 0) kwh / coveredDays else 0.0
            val forecast = avg * ym.lengthOfMonth()
            val recharge = recharges.filter { it.day.startsWith(prefix) }.sumOf { it.deltaKwh }
            PowerMonthBill(prefix, coveredDays, kwh, cost, avg, forecast, recharge)
        }.reversed()
    }

    /** 全部余额上升事件，按时间升序；每次跃升都视为一次充值（含手动/自动）。 */
    fun rechargeEvents(
        state: PersistedState,
        insight: PowerInsight,
        zone: ZoneId = ZoneId.of("Asia/Shanghai"),
    ): List<PowerRechargeEvent> {
        val room = snapshotsForRoom(state, insight)
        val fromSnapshots = room.zipWithNext().mapNotNull { (prev, next) ->
            val delta = next.remainingKwh - prev.remainingKwh
            if (delta < POWER_RECHARGE_MIN_KWH) null
            else PowerRechargeEvent(dayOf(next.capturedAt, zone), next.capturedAt, delta, next.remainingKwh, insight.source)
        }
        val kwhReadings = state.electricityReadings
            .filter { it.unit == "kWh" && (insight.roomName.isBlank() || it.note.isBlank() || it.note == insight.roomName) }
            .sortedBy { it.recordedAt }
        val fromReadings = kwhReadings.zipWithNext().mapNotNull { (prev, next) ->
            val delta = next.balance - prev.balance
            if (delta < POWER_RECHARGE_MIN_KWH) null
            else PowerRechargeEvent(dayOf(next.recordedAt, zone), next.recordedAt, delta, next.balance, "reading")
        }
        return (fromSnapshots + fromReadings).sortedBy { it.at }
    }

    /** 给趋势图每一天附上可点击查看详情的结构化条目。 */
    fun dayDetails(
        state: PersistedState,
        insight: PowerInsight,
        zone: ZoneId = ZoneId.of("Asia/Shanghai"),
    ): List<PowerDayDetail> {
        val recharges = rechargeEvents(state, insight, zone).groupBy { it.day }
        return insight.series30.map { p ->
            val day = runCatching { LocalDate.parse(p.day, dayFmt) }.getOrNull()
            val recharge = recharges[p.day]?.sumOf { it.deltaKwh } ?: 0.0
            val note = buildString {
                if (recharge > 0.0) append("当日充值约 %.2f 度；".format(Locale.US, recharge))
                if (insight.surgeDay == p.day) append("用电突增（约为前 7 日均值的 %.1f 倍）；".format(Locale.US, insight.surgeMultiple ?: 0.0))
            }.trimEnd('；')
            PowerDayDetail(p.day, p.kwh, day?.dayOfWeek?.getDisplayName(java.time.format.TextStyle.SHORT, Locale.CHINESE).orEmpty(), recharge, note)
        }
    }

    private fun dayOf(epoch: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(epoch).atZone(zone).toLocalDate().format(dayFmt)
}
