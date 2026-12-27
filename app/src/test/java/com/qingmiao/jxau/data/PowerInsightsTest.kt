package com.qingmiao.jxau.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** v2.14.0 电量历史快照、趋势与月账单预测、动态低电量提醒回归测试。 */
class PowerInsightsTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun millis(date: String, hour: Int = 12): Long =
        LocalDate.parse(date).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun state(
        snapshots: List<ElectricitySnapshot> = emptyList(),
        readings: List<ElectricityReading> = emptyList(),
        threshold: Double = 10.0,
        alertKinds: List<String> = DEFAULT_ALERT_KINDS,
        quietStart: Int = -1,
        quietEnd: Int = -1,
    ) = PersistedState(
        electricityReadings = readings,
        electricitySnapshots = snapshots,
        lifeSettings = LifeSettings(lowBalanceThreshold = threshold),
        settings = AppSettings(alertKinds = alertKinds, quietStartHour = quietStart, quietEndHour = quietEnd),
    )

    private fun snapshot(
        date: String,
        remaining: Double,
        todayUse: Double = 0.0,
        monthKwh: Double = 0.0,
        monthCost: Double = 0.0,
        daily: List<WanxiaoUsage> = emptyList(),
        roomKey: String = "V-401",
        source: String = "wanxiao",
    ) = ElectricitySnapshot(
        source = source,
        roomKey = roomKey,
        roomName = "南区 3 栋 401",
        remainingKwh = remaining,
        todayUse = todayUse,
        monthKwh = monthKwh,
        monthCost = monthCost,
        capturedAt = millis(date),
        dailyUse = daily,
    )

    private fun usage(vararg pairs: Pair<String, Double>) = pairs.map { WanxiaoUsage(it.first, "", it.second) }

    // ---------- 模型与持久化 ----------

    @Test
    fun snapshot_roundTripsThroughStateJson_andLegacyWithoutFieldIsEmpty() {
        val original = snapshot(
            date = "2026-12-27", remaining = 18.5, todayUse = 2.4, monthKwh = 33.2, monthCost = 19.8,
            daily = usage("2026-12-25" to 1.2, "2026-12-26" to 2.4),
        )
        val restored = PersistedState.fromJson(state(snapshots = listOf(original)).toJson().toString())!!
        assertEquals(7, restored.toJson().getInt("schema"))
        assertEquals(1, restored.electricitySnapshots.size)
        val s = restored.electricitySnapshots[0]
        assertEquals("V-401", s.roomKey)
        assertEquals("南区 3 栋 401", s.roomName)
        assertEquals(18.5, s.remainingKwh, 0.001)
        assertEquals(33.2, s.monthKwh, 0.001)
        assertEquals(19.8, s.monthCost, 0.001)
        assertEquals(listOf("2026-12-25", "2026-12-26"), s.dailyUse.map { it.day })
        assertEquals(2.4, s.dailyUse[1].kwh, 0.001)

        val legacy = PersistedState.fromJson("""{"schema":6,"electricityReadings":[],"courses":[]}""")!!
        assertTrue(legacy.electricitySnapshots.isEmpty())
        assertTrue(legacy.toJson().has("electricitySnapshots"))
    }

    @Test
    fun snapshot_fromMeterDropsInvalidDailyRows_andFromEnergyMapsSummary() {
        val meter = WanxiaoMeter(
            roomName = "A 栋 101", roomVerify = "V-1", remainingKwh = 12.0, todayUse = 1.5,
            deviceName = "主电表", deviceMac = "AA", weekUse = listOf(
                WanxiaoUsage("2026-12-26", "周六", 1.0),
                WanxiaoUsage("", "周日", 2.0),
                WanxiaoUsage("2026-12-27", "周日", Double.NaN),
                WanxiaoUsage("2026-12-25", "周五", -1.0),
            ),
        )
        val fromMeter = ElectricitySnapshot.fromMeter(meter, 123L)
        assertEquals("wanxiao", fromMeter.source)
        assertEquals("V-1", fromMeter.roomKey)
        assertEquals(listOf("2026-12-26"), fromMeter.dailyUse.map { it.day })
        assertEquals(123L, fromMeter.capturedAt)

        val summary = EnergySummary(
            roomName = "A 栋 101", balanceYuan = 30.0, capacityKwh = 12.5,
            monthKwh = 8.0, monthCost = 5.2, monthLabel = "2026年12月", costType = 0, payEnabled = true,
        )
        val fromEnergy = ElectricitySnapshot.fromEnergy(summary, "room-1", 456L)
        assertEquals("energy", fromEnergy.source)
        assertEquals("room-1", fromEnergy.roomKey)
        assertEquals(12.5, fromEnergy.remainingKwh, 0.001)
        assertEquals(8.0, fromEnergy.monthKwh, 0.001)
        assertEquals(5.2, fromEnergy.monthCost, 0.001)
    }

    @Test
    fun appendSnapshot_replacesSameDayPerRoomAndKeepsOtherRooms() {
        val first = snapshot("2026-12-26", 30.0)
        val second = snapshot("2026-12-27", 25.0)
        val updatedSameDay = snapshot("2026-12-27", 22.0)
        val otherRoom = snapshot("2026-12-27", 9.0, roomKey = "V-402")
        val otherSource = snapshot("2026-12-27", 7.0, source = "energy")
        val list = appendElectricitySnapshot(appendElectricitySnapshot(listOf(first, second), updatedSameDay, zone), otherRoom, zone)
        assertEquals(3, list.size)
        assertEquals(22.0, list.last { it.roomKey == "V-401" && it.source == "wanxiao" }.remainingKwh, 0.001)
        assertTrue(list.any { it.roomKey == "V-402" })
        val withEnergy = appendElectricitySnapshot(list, otherSource, zone)
        assertEquals(4, withEnergy.size)
    }

    @Test
    fun appendSnapshot_retainsAtMostSixtyPerRoom() {
        var list = emptyList<ElectricitySnapshot>()
        val start = LocalDate.of(2026, 1, 1)
        repeat(65) { i ->
            val s = ElectricitySnapshot(
                source = "wanxiao", roomKey = "V-1", roomName = "R", remainingKwh = 50.0 - i,
                capturedAt = start.plusDays(i.toLong()).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
            )
            list = appendElectricitySnapshot(list, s, zone)
        }
        assertEquals(60, list.count { it.roomKey == "V-1" })
        // 保留最近 60 条（i = 5..64），最早一条余额为 50 - 5 = 45
        assertEquals(45.0, list.first().remainingKwh, 0.001)
    }

    // ---------- 洞察与预测 ----------

    @Test
    fun insight_usesDailySeriesForAverageDaysLeftWeekAndMonthForecast() {
        val daily = usage(
            "2026-12-21" to 2.0, "2026-12-22" to 2.0, "2026-12-23" to 2.0,
            "2026-12-24" to 2.0, "2026-12-25" to 2.0, "2026-12-26" to 2.0, "2026-12-27" to 3.0,
        )
        val s = snapshot("2026-12-27", remaining = 30.0, todayUse = 3.0, monthKwh = 43.0, monthCost = 25.8, daily = daily)
        val now = millis("2026-12-27")
        val insight = computePowerInsight(state(snapshots = listOf(s)), now, zone)
        assertEquals(15.0 / 7.0, insight.dailyAverage!!, 0.001)
        assertEquals(30.0 / (15.0 / 7.0), insight.daysLeft!!, 0.001)
        assertEquals(15.0, insight.weekKwh!!, 0.001)
        assertEquals(43.0, insight.monthKwh!!, 0.001)
        assertEquals(25.8, insight.monthCost!!, 0.001)
        // 本月已用 43 度 / 已过 27 天 * 31 天
        assertEquals(43.0 / 27.0 * 31.0, insight.forecastMonthKwh!!, 0.001)
        assertEquals(25.8 / 27.0 * 31.0, insight.forecastMonthCost!!, 0.001)
        assertEquals(7, insight.series.size)
        assertEquals("2026-12-27", insight.series.last().day)
        assertFalse(insight.lowBalance)
        assertTrue(insight.hasSnapshot)
        assertEquals(s.capturedAt, insight.updatedAt)
    }

    @Test
    fun insight_withoutMonthFieldsFallsBackToDailySumAndNeverInventsCost() {
        val daily = usage("2026-12-26" to 2.0, "2026-12-27" to 2.0)
        val s = snapshot("2026-12-27", remaining = 20.0, daily = daily)
        val insight = computePowerInsight(state(snapshots = listOf(s)), millis("2026-12-27"), zone)
        assertEquals(2.0, insight.dailyAverage!!, 0.001)
        assertEquals(4.0, insight.monthKwh!!, 0.001)
        assertEquals(4.0 / 27.0 * 31.0, insight.forecastMonthKwh!!, 0.001)
        assertNull(insight.forecastMonthCost)
        assertNull(insight.monthCost)
        assertTrue(insight.weekKwh!! > 0.0)
    }

    @Test
    fun insight_withoutDailySeriesFallsBackToSnapshotDelta() {
        val older = snapshot("2026-12-22", remaining = 40.0)
        val newer = snapshot("2026-12-27", remaining = 30.0)
        val insight = computePowerInsight(state(snapshots = listOf(older, newer)), millis("2026-12-27"), zone)
        assertEquals(2.0, insight.dailyAverage!!, 0.001)
        assertEquals(15.0, insight.daysLeft!!, 0.001)
        assertNull(insight.weekKwh)
        assertTrue(insight.series.isEmpty())
    }

    @Test
    fun insight_withSingleSnapshotAndNoConsumptionDoesNotInventEstimate() {
        val insight = computePowerInsight(state(snapshots = listOf(snapshot("2026-12-27", 20.0))), millis("2026-12-27"), zone)
        assertNull(insight.dailyAverage)
        assertNull(insight.daysLeft)
        assertNull(insight.forecastMonthKwh)
        assertFalse(insight.lowBalance)
        assertEquals(20.0, insight.latestBalance!!, 0.001)
    }

    @Test
    fun insight_fallsBackToLocalReadingsWhenNoSnapshotExists() {
        val readings = listOf(
            ElectricityReading(id = "a", balance = 30.0, recordedAt = millis("2026-12-20"), unit = "kWh", source = "wanxiao", note = "A"),
            ElectricityReading(id = "b", balance = 18.0, recordedAt = millis("2026-12-26"), unit = "kWh", source = "wanxiao", note = "A"),
        )
        val insight = computePowerInsight(state(readings = readings), millis("2026-12-27"), zone)
        assertEquals(18.0, insight.latestBalance!!, 0.001)
        assertEquals(2.0, insight.dailyAverage!!, 0.001)
        assertEquals(9.0, insight.daysLeft!!, 0.001)
        assertEquals("kWh", insight.unit)
        assertFalse(insight.hasSnapshot)
    }

    @Test
    fun insight_lowBalanceUsesThreeDayDynamicThresholdAndFallsBackToFixedThreshold() {
        // 日均 4 度 → 动态阈值 12 度；余额 13 度虽低于固定阈值 20，但高于 12 → 不提醒
        val daily = usage("2026-12-26" to 4.0, "2026-12-27" to 4.0)
        val enough = snapshot("2026-12-27", remaining = 13.0, daily = daily)
        val insightEnough = computePowerInsight(state(snapshots = listOf(enough), threshold = 20.0), millis("2026-12-27"), zone)
        assertFalse(insightEnough.lowBalance)

        // 余额 5 度 < 12 度 → 提醒，预计可用 1.25 天
        val low = snapshot("2026-12-27", remaining = 5.0, daily = daily)
        val insightLow = computePowerInsight(state(snapshots = listOf(low), threshold = 20.0), millis("2026-12-27"), zone)
        assertTrue(insightLow.lowBalance)
        assertEquals(1.25, insightLow.daysLeft!!, 0.001)
        assertTrue(insightLow.alertBody().contains("预计还能用 1.3 天"))
        assertTrue(insightLow.alertBody().contains("日均 4.00 度"))

        // 没有日均数据时回退到固定阈值
        val fallback = computePowerInsight(state(snapshots = listOf(snapshot("2026-12-27", 8.0)), threshold = 10.0), millis("2026-12-27"), zone)
        assertTrue(fallback.lowBalance)
        val noThreshold = computePowerInsight(state(snapshots = listOf(snapshot("2026-12-27", 8.0)), threshold = 0.0), millis("2026-12-27"), zone)
        assertFalse(noThreshold.lowBalance)
    }

    // ---------- 提醒中心与首页 ----------

    @Test
    fun alerts_surfaceDynamicLowPowerOncePerDayWithRoute() {
        val daily = usage("2026-12-26" to 4.0, "2026-12-27" to 4.0)
        val s = snapshot("2026-12-27", remaining = 5.0, daily = daily)
        val now = millis("2026-12-27", 10)
        val alerts = AlertEvaluator.evaluate(state(snapshots = listOf(s)), emptyList(), now).filter { it.kind == "electricity" }
        assertEquals(1, alerts.size)
        assertEquals("electricity", alerts[0].route)
        assertTrue(alerts[0].body.contains("剩余 5.00 度"))
        assertTrue(alerts[0].title.contains("耗尽"))
        // 同一天重复评估保持同一 id（供 20 小时去重），次日 id 变化
        val sameDay = AlertEvaluator.evaluate(state(snapshots = listOf(s)), emptyList(), now + 3_600_000L).first { it.kind == "electricity" }
        assertEquals(alerts[0].id, sameDay.id)
        val nextDay = AlertEvaluator.evaluate(state(snapshots = listOf(s)), emptyList(), now + 86_400_000L).first { it.kind == "electricity" }
        assertTrue(alerts[0].id != nextDay.id)
    }

    @Test
    fun alerts_respectKindSwitchAndQuietHoursForPower() {
        val daily = usage("2026-12-26" to 4.0, "2026-12-27" to 4.0)
        val s = snapshot("2026-12-27", remaining = 5.0, daily = daily)
        val now = millis("2026-12-27", 23)
        assertTrue(AlertEvaluator.evaluate(state(snapshots = listOf(s), alertKinds = listOf("todo")), emptyList(), now).none { it.kind == "electricity" })
        val quiet = state(snapshots = listOf(s), quietStart = 22, quietEnd = 7)
        val local = now.let { java.time.Instant.ofEpochMilli(it).atZone(zone) }
        assertTrue(AlertEvaluator.evaluate(quiet, emptyList(), local.toLocalDate(), local.toLocalTime(), now).none { it.kind == "electricity" })
        val daytime = millis("2026-12-27", 10).let { java.time.Instant.ofEpochMilli(it).atZone(zone) }
        assertTrue(AlertEvaluator.evaluate(quiet, emptyList(), daytime.toLocalDate(), daytime.toLocalTime(), millis("2026-12-27", 10)).any { it.kind == "electricity" })
    }

    @Test
    fun todayAgenda_showsDynamicPowerLineWithDaysLeft() {
        val daily = usage("2026-12-26" to 4.0, "2026-12-27" to 4.0)
        val s = snapshot("2026-12-27", remaining = 5.0, daily = daily)
        val today = LocalDate.of(2026, 12, 27)
        val agenda = buildTodayAgenda(state(snapshots = listOf(s)), emptyList(), today, LocalDateTime.of(today, LocalTime.NOON))
        val line = agenda.lines.single { it.kind == "电费" }
        assertTrue(line.urgent)
        assertEquals("electricity", line.route)
        assertTrue(line.detail.contains("5.00"))
        assertTrue(line.detail.contains("1.3 天"))
        assertFalse(line.detail.contains("¥"))
        // 余额充足时不出现电费行
        val ok = buildTodayAgenda(state(snapshots = listOf(snapshot("2026-12-27", remaining = 50.0, daily = daily))), emptyList(), today, LocalDateTime.of(today, LocalTime.NOON))
        assertTrue(ok.lines.none { it.kind == "电费" })
    }

    @Test
    fun threeWayMerge_keepsBothSidesPowerSnapshotsDistinctById() {
        val local = snapshot("2026-12-26", 30.0)
        val incoming = snapshot("2026-12-27", 25.0)
        val merged = ThreeWayMerge.mergeIntoState(null, state(snapshots = listOf(local)), state(snapshots = listOf(incoming))).first
        assertEquals(setOf(local.id, incoming.id), merged.electricitySnapshots.map { it.id }.toSet())
        val duplicate = ThreeWayMerge.mergeIntoState(null, state(snapshots = listOf(local)), state(snapshots = listOf(local, incoming))).first
        assertEquals(2, duplicate.electricitySnapshots.size)
    }

    @Test
    fun alertBody_omitsDaysWhenUnknownAndUsesRoomNameFallback() {
        val insight = PowerInsight(latestBalance = 3.0, unit = "CNY", roomName = "", lowBalance = true)
        val body = insight.alertBody()
        assertTrue(body.contains("当前房间 剩余 3.00 元"))
        assertFalse(body.contains("预计"))
        assertNotNull(insight.series)
    }

    // ---------- 失败退避 ----------

    @Test
    fun powerRetryDelay_growsExponentiallyFromThirdFailureAndCapsAt24h() {
        assertEquals(0L, powerRetryDelayMillis(0))
        assertEquals(0L, powerRetryDelayMillis(2))
        assertEquals(6L * 3600_000L, powerRetryDelayMillis(3))
        assertEquals(12L * 3600_000L, powerRetryDelayMillis(4))
        assertEquals(24L * 3600_000L, powerRetryDelayMillis(5))
        assertEquals(24L * 3600_000L, powerRetryDelayMillis(9))
    }

    @Test
    fun shouldSkipPowerQuery_onlyInsideBackoffWindowAfterEnoughFailures() {
        val t = 1_000_000_000L
        assertFalse(shouldSkipPowerQuery(t, 2, t + 1_000L))
        assertFalse(shouldSkipPowerQuery(0L, 5, t + 1_000L))
        // 3 次失败 → 6 小时窗口
        assertTrue(shouldSkipPowerQuery(t, 3, t + 3600_000L))
        assertFalse(shouldSkipPowerQuery(t, 3, t + 6L * 3600_000L))
        // 4 次失败 → 12 小时窗口
        assertTrue(shouldSkipPowerQuery(t, 4, t + 11L * 3600_000L))
        assertFalse(shouldSkipPowerQuery(t, 4, t + 12L * 3600_000L))
        // 时钟回拨不进入退避，避免长期跳过
        assertFalse(shouldSkipPowerQuery(t, 5, t - 60_000L))
    }
}
