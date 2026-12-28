package com.qingmiao.jxau

import com.qingmiao.jxau.data.AppSettings
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.DEFAULT_NAV_ORDER
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.TimetableShare
import com.qingmiao.jxau.data.buildBackupZip
import com.qingmiao.jxau.data.commonFreeSlots
import com.qingmiao.jxau.data.isUpdateNewer
import com.qingmiao.jxau.data.parseUpdateManifest
import com.qingmiao.jxau.data.readBackupZip
import com.qingmiao.jxau.data.ParcelParser
import com.qingmiao.jxau.data.ElectricityReading
import com.qingmiao.jxau.data.computeElectricityTrend
import com.qingmiao.jxau.data.countdownDays
import com.qingmiao.jxau.data.countdownLabel
import com.qingmiao.jxau.data.COUNTDOWN_TEMPLATES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionsTest {
    private fun course(name: String, day: Int, start: Int, end: Int, weeks: List<Int>) =
        Course(name = name, day = day, start = start, end = end, weeks = weeks)

    @Test fun shareCodeRoundTrip() {
        val mine = listOf(course("高等数学B（上）", 1, 1, 2, (1..16).toList()), course("单周实验", 3, 5, 6, (1..15 step 2).toList()))
        val code = TimetableShare.encode("小满", mine)
        assertTrue(code.startsWith("HM1-"))
        val out = TimetableShare.decode(code)
        assertEquals("小满", out.name)
        assertEquals(2, out.courses.size)
        assertEquals("高等数学B（上）", out.courses[0].name)
        assertEquals((1..15 step 2).toList(), out.courses[1].weeks)
    }

    @Test fun brokenShareCodeRejected() {
        val failed = runCatching { TimetableShare.decode("HM1-not-valid") }.isFailure
        assertTrue(failed)
        assertTrue(runCatching { TimetableShare.decode("hello") }.isFailure)
    }

    @Test fun commonFreeIgnoresOtherWeekAndNeedsTwoPeriods() {
        val mine = listOf(course("A", 1, 1, 2, (1..16).toList()), course("单周课", 3, 1, 2, (1..15 step 2).toList()))
        val friend = listOf(course("B", 1, 4, 5, (1..16).toList()))
        val odd = commonFreeSlots(mine, friend, 9)
        assertEquals(listOf(3), odd.filter { it.day == 3 }.map { it.start })
        val even = commonFreeSlots(mine, friend, 10)
        assertEquals(listOf(1), even.filter { it.day == 3 }.map { it.start })
        val monday = odd.first { it.day == 1 }
        assertEquals(6, monday.start)
        assertEquals(12, monday.end)
        assertEquals("14:55", monday.startTime)
    }

    @Test fun manifestCustomAndGithubParsing() {
        val hash = "a".repeat(64)
        val custom = parseUpdateManifest("""{"versionCode":3,"versionName":"1.2.0","url":"https://example.com/a.apk","size":123,"sha256":"$hash","notes":["好友课表","自动备份"]}""")
        assertEquals(3, custom.versionCode)
        assertEquals(2, custom.notes.size)
        assertTrue(isUpdateNewer(custom, 2, "1.1.0"))
        assertFalse(isUpdateNewer(custom, 3, "1.2.0"))
        val github = parseUpdateManifest("""{"tag_name":"v1.3.0","assets":[{"name":"app.apk","size":99,"browser_download_url":"https://github.com/x/y/releases/download/v1.3.0/app.apk","digest":"sha256:${"b".repeat(64)}"}],"body":"- 新功能"}""")
        assertEquals("1.3.0", github.versionName)
        assertTrue(isUpdateNewer(github, 3, "1.2.0"))
        assertTrue(runCatching { parseUpdateManifest("""{"versionCode":4,"versionName":"x","url":"http://x","sha256":"bad"}""") }.isFailure)
        assertTrue(runCatching { parseUpdateManifest("not json") }.isFailure)
    }

    @Test fun backupZipRoundTripAndTamperDetection() {
        val state = PersistedState(isDemo = true).copy(courses = listOf(course("A", 1, 1, 2, listOf(1))))
        val bytes = buildBackupZip(state.toJson().toString(), "1.2.0", 123L)
        val restored = PersistedState.fromJson(readBackupZip(bytes))
        assertNotNull(restored)
        assertEquals(8, restored!!.toJson().getInt("schema"))
        assertTrue(restored.isIntegrityValid())
        assertEquals("A", restored.courses.single().name)
        assertTrue(runCatching { readBackupZip("not a zip".toByteArray()) }.isFailure)
    }

    @Test fun settingsV2MigratesAndInvalidNavFallsBack() {
        val old = AppSettings.fromJson(null)
        assertEquals("green", old.accentName)
        assertEquals(DEFAULT_NAV_ORDER, old.navOrder)
        val parsed = AppSettings.fromJson(org.json.JSONObject("""{"darkMode":"dark","navOrder":["home","home"],"accentName":"blue"}"""))
        assertEquals("dark", parsed.darkMode)
        assertEquals("blue", parsed.accentName)
        assertEquals(DEFAULT_NAV_ORDER, parsed.navOrder)
        val reordered = AppSettings.fromJson(org.json.JSONObject("""{"navOrder":["life","home","timetable","grades","mine"]}"""))
        assertEquals("life", reordered.navOrder.first())
    }

    @Test fun parcelSmsParsesStationCodeAndCarrier() {
        val list = ParcelParser.parse("【菜鸟驿站】您的拼多多包裹已到南区菜鸟驿站，凭取件码 3-2-1024 到2号货架领取，请尽快取件。", 100L)
        assertEquals(1, list.size)
        assertEquals("3-2-1024", list[0].pickupCode)
        assertTrue(list[0].station.contains("菜鸟驿站"))
        assertEquals("拼多多", list[0].carrier)
        assertTrue(ParcelParser.parse("今天天气不错，没有取件信息").isEmpty())
        assertTrue(ParcelParser.parse("取件码：").isEmpty())
    }

    @Test fun parcelParserSupportsAlphanumericAndMultipleCodes() {
        val list = ParcelParser.parse("【兔喜生活】凭取件码 A12B34 到北区兔喜生活驿站取件；备用取货码：8821", 5L)
        assertEquals(listOf("A12B34", "8821"), list.map { it.pickupCode })
        assertTrue(list[0].station.contains("兔喜生活"))
        assertEquals(list[0].createdAt, 5L)
    }

    @Test fun electricityTrendComputesDailyUseAndLowBalance() {
        val day = 86_400_000L
        val old = listOf(ElectricityReading("a", 30.0, 1_000_000L), ElectricityReading("b", 12.0, 1_000_000L + 6 * day))
        val t = computeElectricityTrend(old, 10.0)
        assertEquals(12.0, t.latest!!.balance, 0.001)
        assertEquals(6L, t.days)
        assertEquals(3.0, t.averageDaily!!, 0.001)
        assertEquals(4.0, t.estimatedDaysLeft!!, 0.001)
        assertFalse(t.lowBalance)
        val low = computeElectricityTrend(listOf(ElectricityReading("c", 8.5, 5_000_000L)), 10.0)
        assertTrue(low.lowBalance)
        assertEquals(null, low.averageDaily)
        assertTrue(computeElectricityTrend(old, 15.0).lowBalance)
    }

    @Test fun electricityTrendWithoutConsumptionDoesNotInventEstimate() {
        val day = 86_400_000L
        val t = computeElectricityTrend(listOf(ElectricityReading("a", 20.0, 1), ElectricityReading("b", 20.0, 1 + 2 * day)))
        assertEquals(null, t.averageDaily)
        assertEquals(null, t.estimatedDaysLeft)
        assertFalse(t.lowBalance)
    }

    @Test fun countdownHandlesTodayTomorrowPastAndInvalidDate() {
        val today = java.time.LocalDate.of(2026, 12, 21)
        assertEquals(0L, countdownDays("2026-12-21", today))
        assertEquals("就是今天", countdownLabel(0))
        assertEquals("就是明天", countdownLabel(1))
        assertEquals("还剩 30 天", countdownLabel(30))
        assertEquals("已过去 2 天", countdownLabel(-2))
        assertEquals(192L, countdownDays("2027-07-01", today))
        assertEquals(null, countdownDays("2027-02-30", today))
        assertEquals(null, countdownDays("not-a-date", today))
        assertEquals(true, COUNTDOWN_TEMPLATES.any { it.key == "cet4" && it.title.contains("四级") })
        assertEquals(true, COUNTDOWN_TEMPLATES.any { it.key == "cet6" && it.title.contains("六级") })
    }
}
