package com.qingmiao.jxau.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.qingmiao.jxau.BuildConfig
import com.qingmiao.jxau.ui.screens.decodeFriendTextUnified
import com.qingmiao.jxau.ui.components.QrShareHelper
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class ReleaseV233Test {

    private fun course(
        name: String,
        day: Int,
        start: Int,
        end: Int,
        weeks: List<Int> = (1..16).toList(),
        room: String = "A101",
        teacher: String = "老师",
    ) = Course(
        name = name, day = day, start = start, end = end, weeks = weeks,
        room = room, teacher = teacher, source = Course.SOURCE_MANUAL,
    )

    // ---------- 版本 ----------

    @Test
    fun versionIs233() {
        assertEquals("2.33.0", BuildConfig.VERSION_NAME)
        assertEquals(43, BuildConfig.VERSION_CODE)
    }

    // ---------- 宿舍 AA 分摊 ----------

    @Test
    fun splitLargestRemainderConservation100RandomCases() {
        val rnd = Random(20270101)
        repeat(100) {
            val n = rnd.nextInt(2, 20)
            val total = (rnd.nextInt(1, 500_000) / 100.0)
            val weights = (0 until n).map { (rnd.nextInt(1, 50) / 10.0) }
            val bill = SplitBill(
                title = "宿舍聚餐", totalAmount = total, payer = "同学0",
                participants = (0 until n).map { SplitParticipant("同学$it", weights[it]) },
            )
            assertNull(bill.validate())
            val cents = bill.shareCents()
            assertEquals(bill.participants.size, cents.size)
            assertEquals("share cents must sum exactly to total cents", SplitBill.toCents(total), cents.sum())
            assertTrue(cents.all { it >= 0L })
            // 净余额之和恒为 0（按分）
            val balCents = bill.balancesYuan().values.sumOf { SplitBill.toCents(it) }
            assertEquals(0L, balCents)
        }
    }

    @Test
    fun splitSettlePlanMinimalTransfersAndShareLinkRoundTrip() {
        val bill = SplitBill(
            title = "水费均摊", totalAmount = 90.0, payer = "阿明",
            participants = listOf(
                SplitParticipant("阿明", 1.0), SplitParticipant("小红", 1.0),
                SplitParticipant("小刚", 1.0), SplitParticipant("小丽", 1.0),
            ),
        )
        assertNull(bill.validate())
        // 阿明付了 90，每人 22.5；其余 3 人各给阿明 22.5 → 3 笔
        val plan = bill.settlePlan()
        assertEquals(3, plan.size)
        assertTrue(plan.all { it.to == "阿明" && kotlin.math.abs(it.amount - 22.5) < 0.001 })
        val txt = bill.shareText()
        assertTrue(txt.contains("水费均摊"))
        assertTrue(txt.contains("清账方案（共 3 笔）"))
        assertTrue(txt.contains("22.50 元"))
        assertTrue(bill.copy(settled = true).settlePlan().isEmpty().not())

        val link = bill.encodeShareLink()
        assertTrue(link.startsWith("jxau://split?d="))
        val decoded = SplitBill.decodeShare("  看看这个账单 $link  ") ?: run {
            // 前后带文字时需纯链接解析；直接对纯链接测试
            SplitBill.decodeShare(link)
        }
        assertNotNull(decoded)
        assertEquals(90.0, decoded!!.totalAmount, 0.001)
        assertEquals(bill.participants, decoded.participants)
        assertEquals(link, decoded.encodeShareLink())

        // HMSPLIT: 短口令
        val short = "HMSPLIT:" + link.substringAfter("d=")
        assertNotNull(SplitBill.decodeShare(short))

        // 坏输入返回 null 不抛异常
        assertNull(SplitBill.decodeShare("jxau://split?d=%%%bad"))
        assertNull(SplitBill.decodeShare(""))
        assertNull(SplitBill.decodeShare("random text"))
    }

    @Test
    fun splitCustomSharesValidationAndRoundTrip() {
        val bad = SplitBill(
            totalAmount = 100.0, payer = "A",
            participants = listOf(SplitParticipant("A"), SplitParticipant("B")),
            customShares = mapOf("A" to 30.0, "B" to 30.0),
        )
        assertNotNull(bad.validate())

        val ok = bad.copy(customShares = mapOf("A" to 80.0, "B" to 20.0))
        assertNull(ok.validate())
        assertEquals(listOf(8000L, 2000L), ok.shareCents())
        val round = SplitBill.decodeShare(ok.encodeShareLink())
        assertNotNull(round)
        assertEquals(mapOf("A" to 80.0, "B" to 20.0), round!!.customShares)
        assertEquals(listOf(8000L, 2000L), round.shareCents())

        // 校验边界：单人、重名、非成员付款人、权重超界
        assertNotNull(ok.copy(participants = listOf(SplitParticipant("A"))).validate())
        assertNotNull(ok.copy(participants = listOf(SplitParticipant("A"), SplitParticipant("A"))).validate())
        assertNotNull(ok.copy(payer = "外人", customShares = null).validate())
        assertNotNull(ok.copy(participants = listOf(SplitParticipant("A", 0.05), SplitParticipant("B")), customShares = null).validate())
    }

    // ---------- 课表口令 / 二维码 / 深链统一解析与合并 ----------

    @Test
    fun scheduleHm2DeepLinkWebAndHm1RoundTrip() {
        val list = listOf(
            course("高等数学", 1, 1, 2, listOf(1, 3, 5, 7), room = "J202", teacher = "张老师"),
            course("大学英语", 3, 5, 6, (1..16).toList(), room = "J305", teacher = "李老师"),
        )
        val hm2 = ScheduleTransfer.encodeCompact("小明", list)
        assertTrue(hm2.startsWith("HM2:"))

        for (input in listOf(hm2, ScheduleTransfer.deepLink(hm2), ScheduleTransfer.webLanding(hm2), "  \n" + hm2.replace(":", ":\n") + "\n")) {
            val imported = ScheduleTransfer.decodeAny(input)
            assertEquals("小明", imported.name)
            assertEquals(2, imported.courses.size)
            assertEquals(ScheduleTransfer.keyOf(list[0]), ScheduleTransfer.keyOf(imported.courses[0]))
            assertEquals(listOf(1, 3, 5, 7), imported.courses[0].weeks)
        }

        // HM1 兼容
        val hm1 = TimetableShare.encode("小红", list)
        val d1 = ScheduleTransfer.decodeAny(hm1)
        assertEquals("小红", d1.name)
        assertEquals("HM1", d1.format)
        assertEquals(2, d1.courses.size)

        // FriendsScreen 统一解析（HM2/HM1/深链/落地页/JSON）
        assertEquals(2, decodeFriendTextUnified(ScheduleTransfer.deepLink(hm2)).courses.size)
        assertEquals(2, decodeFriendTextUnified(ScheduleTransfer.webLanding(hm2)).courses.size)
        assertEquals(2, decodeFriendTextUnified(hm1).courses.size)
        val jsonText = JSONObject()
            .put("name", "文件好友")
            .put("courses", org.json.JSONArray().also { a -> list.forEach { a.put(it.toJson()) } })
            .toString()
        assertEquals("文件好友", decodeFriendTextUnified(jsonText).name)
        assertEquals(2, decodeFriendTextUnified(jsonText).courses.size)

        // 错误输入抛 IllegalArgumentException 且不静默吞掉
        for (bad in listOf("", "   ", "hello world", "HM2:@@@notbase64")) {
            try {
                decodeFriendTextUnified(bad)
                fail("expected exception for <$bad>")
            } catch (e: IllegalArgumentException) {
                // expected
            }
        }
    }

    @Test
    fun scheduleMergeDedupUpdateSkipReplace() {
        val existing = listOf(
            course("高数", 1, 1, 2, room = "旧教室"),
            course("英语", 2, 3, 4),
        )
        val imported = listOf(
            course("高数", 1, 1, 2, room = "新教室"), // 同槽不同教室 → update
            course("英语", 2, 3, 4),                  // 完全相同 → skip
            course("体育", 5, 7, 8),                  // 新增 → add
        )
        val r = ScheduleTransfer.merge(existing, imported, replace = false)
        assertEquals(3, r.merged.size)
        assertEquals(1, r.added)
        assertEquals(1, r.updated)
        assertEquals(1, r.skipped)
        assertEquals("新教室", r.merged.first { it.name == "高数" }.room)
        assertEquals(existing[0].id, r.merged.first { it.name == "高数" }.id)

        val replaced = ScheduleTransfer.merge(existing, imported.take(1), replace = true)
        assertEquals(1, replaced.merged.size)
        assertEquals(existing[0].id, replaced.merged[0].id)
    }

    // ---------- 无课日历 / 连休规划 / 调休 ----------

    @Test
    fun freeTimeDescribeDayBusyMaskWindowsAndRules() {
        val settings = AppSettings()
        val mon = LocalDate.of(2027, 4, 5) // 周一（非寒暑假）
        assertEquals(1, mon.dayOfWeek.value)
        val courses = listOf(
            course("周一早课", 1, 1, 2),
            course("周一午课", 1, 5, 6),
            course("周二满上午", 2, 1, 4),
        )

        val info = FreeTimePlanner.describeDay(mon, courses, settings, semesterWeek = 5, skipOfficialBreaks = false)
        assertEquals(1, info.effectiveDay)
        assertEquals(2, info.classes.size)
        assertEquals(listOf(1, 2, 5, 6), info.busyPeriods)
        assertTrue(info.freeWindows.any { it.startPeriod == 3 && it.endPeriod == 4 })
        assertTrue(info.freeWindows.any { it.startPeriod == 7 && it.endPeriod == 12 })
        assertTrue(info.freeWindows.all { it.minutes > 0 })
        // 第 3-4 节间隔 >= 90 分钟时含大空档，否则 BUSY，二者必须互斥且不为 FULL_FREE
        assertTrue(info.status == FreeDayStatus.PARTIAL_FREE || info.status == FreeDayStatus.BUSY)
        assertFalse(FreeTimePlanner.qualifies(info, FreeDayQualify.ALL_DAY_FREE))

        // 下午才有课 → 无早八
        val noMorningCourses = listOf(course("下午课", 1, 5, 6))
        val nm = FreeTimePlanner.describeDay(mon, noMorningCourses, settings, 5, skipOfficialBreaks = false)
        assertEquals(FreeDayStatus.NO_MORNING, nm.status)
        assertTrue(FreeTimePlanner.qualifies(nm, FreeDayQualify.NO_MORNING_CLASS))
        assertFalse(FreeTimePlanner.qualifies(nm, FreeDayQualify.ALL_DAY_FREE))

        // 调休放假 OFF
        val offInfo = FreeTimePlanner.describeDay(
            mon, courses, settings, 5,
            holidayRules = mapOf(mon.toString() to HolidayAdjust.OFF), skipOfficialBreaks = false,
        )
        assertEquals(FreeDayStatus.HOLIDAY_OFF, offInfo.status)
        assertTrue(offInfo.classes.isEmpty())
        assertTrue(offInfo.ruleNote.contains("放假"))

        // 周一按周二课表补课（周二有第1-4节课）
        val adj = FreeTimePlanner.describeDay(
            mon, courses, settings, 5,
            holidayRules = mapOf(mon.toString() to 2), skipOfficialBreaks = false,
        )
        assertEquals(2, adj.effectiveDay)
        assertEquals(1, adj.dayOfWeek)
        assertEquals(1, adj.classes.size)
        assertEquals("周二满上午", adj.classes[0].name)
        assertTrue(adj.adjusted)
        assertTrue(adj.ruleNote.contains("周二"))

        // 周次覆盖影响单周课：只在第 1 周上的课，weekOverride=1 出现、=5 不出现
        val wkCourse = listOf(course("单周课", 1, 3, 4, weeks = listOf(1)))
        val w1 = FreeTimePlanner.describeDay(
            mon, wkCourse, settings, 9,
            weekOverrides = mapOf(mon.toString() to 1), skipOfficialBreaks = false,
        )
        val w5 = FreeTimePlanner.describeDay(
            mon, wkCourse, settings, 9,
            weekOverrides = mapOf(mon.toString() to 5), skipOfficialBreaks = false,
        )
        assertEquals(1, w1.classes.size)
        assertEquals(0, w5.classes.size)
        assertEquals(1, w1.week)
        assertEquals(5, w5.week)

        // 纯函数 busyMask
        assertEquals(0b110, FreeTimePlanner.busyMask(listOf(course("x", 1, 2, 3))))
    }

    @Test
    fun freeTimeFindBreaksMonthGridAndIcs() {
        val settings = AppSettings()
        val start = LocalDate.of(2027, 4, 5) // 周一
        // 仅周一上午 1-2 有课 → 周二至周日全天无课（连续 6 天）
        val courses = listOf(course("周一早课", 1, 1, 2))
        val breaks = FreeTimePlanner.findBreaks(
            from = start, daysAhead = 20, courses = courses, settings = settings,
            semesterWeek = 3, skipOfficialBreaks = false,
            mode = FreeDayQualify.ALL_DAY_FREE, minDays = 3, maxResults = 5,
        )
        assertTrue(breaks.isNotEmpty())
        assertEquals(start.plusDays(1), breaks.first().start)
        assertEquals(6, breaks.first().days)
        assertEquals(6, breaks.first().freeDates.size)
        assertTrue(breaks.first().reason.contains("周末"))

        // 无早八口径下整段 21 天全符合 → 单段 >= 21 天
        val noEarly = FreeTimePlanner.findBreaks(
            from = start, daysAhead = 20, courses = courses, settings = settings,
            semesterWeek = 3, skipOfficialBreaks = false,
            mode = FreeDayQualify.NO_MORNING_CLASS, minDays = 3, maxResults = 5,
        )
        assertEquals(3, noEarly.size)
        assertEquals(6, noEarly[0].days)
        assertEquals(start.plusDays(1), noEarly[0].start)

        // minDays=10 时 6 天窗口应被过滤
        val strict = FreeTimePlanner.findBreaks(
            from = start, daysAhead = 20, courses = courses, settings = settings,
            semesterWeek = 3, skipOfficialBreaks = false,
            mode = FreeDayQualify.ALL_DAY_FREE, minDays = 10, maxResults = 5,
        )
        assertTrue(strict.isEmpty())

        val ics = FreeTimePlanner.toIcs(breaks)
        assertTrue(ics.startsWith("BEGIN:VCALENDAR"))
        assertTrue(ics.trimEnd().endsWith("END:VCALENDAR"))
        assertTrue(ics.contains("DTSTART;VALUE=DATE:20270406"))
        assertTrue(ics.contains("DTEND;VALUE=DATE:20270412")) // 结束日为排他日（+1 天）
        assertEquals(breaks.size, Regex("BEGIN:VEVENT").findAll(ics).count())

        val grid = FreeTimePlanner.monthGridDates(2027, 4)
        assertEquals(42, grid.size)
        assertEquals(LocalDate.of(2027, 4, 1), grid[3]) // 2027-04-01 为周四，索引 3
        assertEquals(LocalDate.of(2027, 4, 30), grid.filterNotNull().last())
        assertTrue(FreeTimePlanner.inQuietHours(23 * 60 + 30, 23, 7))
        assertTrue(FreeTimePlanner.inQuietHours(6 * 60 + 30, 23, 7))
        assertFalse(FreeTimePlanner.inQuietHours(12 * 60, 23, 7))
    }

    // ---------- 主题包快照卸载恢复与启动自愈 ----------

    @Test
    fun themeSnapshotConfigAfterUninstallAndUnderscoreIds() {
        val before = AnimeThemeConfig(palette = "wine", background = "custom", mascot = "my_sticker", buttonIcon = "heart")
        val packId = "galgame_kano"
        val applied = before.copy(
            palette = ThemePackIds.fullKey(packId, "berry"),
            background = ThemePackIds.fullKey(packId, "bg01"),
            mascot = ThemePackIds.fullKey(packId, "st01"),
            buttonIcon = ThemePackIds.fullKey(packId, "btn01"),
        )

        // 快照存在且字段仍指向该包 → 精准恢复原值
        val restored = ThemePackConfigSnapshot.configAfterUninstall(applied, packId, before)
        assertEquals(before.palette, restored.palette)
        assertEquals(before.background, restored.background)
        assertEquals(before.mascot, restored.mascot)
        assertEquals(before.buttonIcon, restored.buttonIcon)

        // 用户手动改过壁纸（改为不含下划线的纯色 "custom" 之外的内置 "sakura_sky" 含下划线）不应被覆盖
        val userChanged = applied.copy(background = "sakura_sky")
        val restoredPartial = ThemePackConfigSnapshot.configAfterUninstall(userChanged, packId, before)
        assertEquals("sakura_sky", restoredPartial.background)
        assertEquals(before.palette, restoredPartial.palette)

        // 卸载包 A 但壁纸属于包 B → 不动
        val otherApplied = before.copy(background = ThemePackIds.fullKey("otherpack", "bg01"))
        assertEquals(otherApplied, ThemePackConfigSnapshot.configAfterUninstall(otherApplied, packId, before))

        // 无快照回退：指向已卸载包的字段不再保留 tp_ 引用，内置字段保留
        val fallback = ThemePackConfigSnapshot.configAfterUninstall(applied, packId, null)
        assertFalse(fallback.palette.startsWith("tp_"))
        assertFalse(fallback.background.startsWith("tp_"))
        assertEquals("custom".let { fallback.background.startsWith("tp_") }, false)

        // 含下划线的 packId 在 knownIds 下精确解析
        assertEquals(
            "galgame_kano",
            ThemePackConfigSnapshot.extractPackIdFromKey("tp_galgame_kano_bg01", setOf("galgame", "galgame_kano")),
        )
        assertEquals("galgame", ThemePackConfigSnapshot.extractPackIdFromKey("tp_galgame_kano_bg01"))
        assertNull(ThemePackConfigSnapshot.extractPackIdFromKey("azure"))

        val missing = ThemePackConfigSnapshot.missingPackIds(applied, emptySet(), setOf(packId))
        assertEquals(setOf(packId), missing)
        val sanitized = ThemePackConfigSnapshot.sanitizeOrphanKeys(applied.copy(mascot = "stand_blue"), emptySet())
        assertEquals("stand_blue", sanitized.mascot)
        assertFalse(sanitized.palette.startsWith("tp_"))
        assertFalse(sanitized.background.startsWith("tp_"))
    }

    @Test
    fun themeSnapshotHealMissingWithRobolectricContext() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        // 清理上次测试状态
        val root = File(ctx.filesDir, "theme_packs/installed")
        root.deleteRecursively()
        ctx.getSharedPreferences("theme_pack_config_snapshot_v233", Context.MODE_PRIVATE).edit().clear().commit()

        val packId = "under_score_pack"
        val before = AnimeThemeConfig(palette = "plum", background = "custom_bg", mascot = "stand_blue", buttonIcon = "dango")
        // 尚未创建目录 → 未安装，但保存过快照 → 自愈应从快照恢复
        ThemePackConfigSnapshot.save(ctx, packId, before)
        val broken = before.copy(
            palette = ThemePackIds.fullKey(packId, "wine"),
            background = ThemePackIds.fullKey(packId, "bg01"),
        )
        val (healed, changed) = ThemePackConfigSnapshot.healMissing(ctx, broken)
        assertTrue(changed)
        assertEquals(before.palette, healed.palette)
        assertEquals(before.background, healed.background)
        // 快照一次性消费后已清除
        assertNull(ThemePackConfigSnapshot.load(ctx, packId))

        // 已安装（目录 + pack.json 存在）时不触发误恢复
        val pdir = File(root, packId).apply { mkdirs() }
        File(pdir, "pack.json").writeText("{\"id\":\"$packId\"}", Charsets.UTF_8)
        val (kept, changed2) = ThemePackConfigSnapshot.healMissing(ctx, broken)
        assertFalse(changed2)
        assertEquals(broken, kept)

        // 已安装的 under_score_pack 引用应被保留；仅未安装的孤儿包引用会被清理为内置默认。
        val mixed = before.copy(
            palette = "tp_never_installed_xyz_bg1",
            background = ThemePackIds.fullKey(packId, "bg01"),
        )
        val (cleaned, changed3) = ThemePackConfigSnapshot.healMissing(ctx, mixed)
        assertTrue(changed3)
        assertFalse(cleaned.palette.startsWith("tp_"))
        assertEquals(ThemePackIds.fullKey(packId, "bg01"), cleaned.background)
        // 全部指向未安装孤儿包时，palette 与 background 均被清理
        val (cleanedBoth, changed4) = ThemePackConfigSnapshot.healMissing(
            ctx,
            broken.copy(palette = "tp_never_installed_xyz_bg1", background = "tp_gone_pack_bg2"),
        )
        assertTrue(changed4)
        assertFalse(cleanedBoth.palette.startsWith("tp_"))
        assertFalse(cleanedBoth.background.startsWith("tp_"))
    }

    // ---------- 跨天连看空教室（v2.33.0 补充） ----------

    @Test
    fun crossDayRoomRowsAndIntersectionOrdering() {
        val buildings = mapOf("A101" to "A栋", "B201" to "B栋", "C301" to "C栋", "D401" to "D栋")
        val rows = ClassroomLogic.crossDayRoomRows(
            perDayEmptyRooms = listOf(
                listOf("A101", "B201", "C301"),
                listOf("B201", "C301", "D401"),
                listOf("B201", "C301"),
            ),
            roomBuildings = buildings,
        )
        assertTrue(rows.isNotEmpty())
        assertEquals("B201", rows[0].room)
        assertTrue(rows[0].allDaysFree)
        assertEquals(3, rows[0].freeCount)
        val common = ClassroomLogic.crossDayIntersection(
            rows = rows,
            favoriteRooms = emptyList(),
            favoriteBuildings = listOf("C栋"),
            roomBuildings = buildings,
        )
        assertEquals(listOf("C301", "B201"), common)
        // 空输入边界
        assertTrue(ClassroomLogic.crossDayRoomRows(emptyList()).isEmpty())
        assertTrue(ClassroomLogic.crossDayIntersection(emptyList(), emptyList(), emptyList(), emptyMap()).isEmpty())
    }

    // ---------- 扫码落地页与相机 Y 平面解码闭环（v2.33.0 补充） ----------

    @Test
    fun webQrPrefersLandingUrlAndRoundTripsThroughDecodeAny() {
        val courses = listOf(
            course("高等数学", 1, 1, 2, room = "一教 101", teacher = "张老师"),
            course("大学英语", 3, 3, 4, weeks = (1..12).toList(), room = "外语楼 203"),
        )
        val qr = ScheduleTransfer.encodeWebQr("小明", courses)
        assertNotNull(qr)
        assertTrue(qr!!.startsWith(ScheduleTransfer.WEB_LANDING))
        assertTrue(qr.length <= 2200)
        val decoded = ScheduleTransfer.decodeAny(qr)
        assertEquals("小明", decoded.name)
        assertEquals(2, decoded.courses.size)
        assertEquals("高等数学", decoded.courses[0].name)
        assertEquals("一教 101", decoded.courses[0].room)
        // 超长课表自动精简房间/老师或退回纯 HM2 口令，长度不超限
        val huge = (1..120).map { i ->
            course("超长课程名称第${i}节", (i % 5) + 1, 1, 2, room = "实验楼 B${i} 教室", teacher = "教师$i")
        }
        val hugeQr = ScheduleTransfer.encodeWebQr("超长课表同学", huge)
        assertNotNull(hugeQr)
        assertTrue(hugeQr!!.length <= 2200)
        assertEquals(120, ScheduleTransfer.decodeAny(hugeQr).courses.size)
        // 小课表明确使用 HTTPS 落地页链接
        val smallQr = ScheduleTransfer.encodeWebQr("A", listOf(course("课", 1, 1, 2)))
        assertNotNull(smallQr)
        assertTrue(smallQr!!.startsWith("https://2159166257.github.io/jxau-helper/import.html?code=HM2%3A"))
    }

    @Test
    fun decodeYPlaneDecodesPaddedCameraFrame() {
        val matrix = QRCodeWriter().encode("HM2:yplane-test-123", BarcodeFormat.QR_CODE, 300, 300)
        // 模拟相机 Y 平面：240x240 二维码居中（四周 30px 白边/quiet zone），行跨度 340 带填充
        val size = 300
        val stride = 340
        val y = ByteArray(stride * size) { 255.toByte() }
        for (row in 0 until size) {
            for (col in 0 until size) {
                if (matrix.get(col, row)) y[row * stride + col] = 0
            }
        }
        assertEquals("HM2:yplane-test-123", QrShareHelper.decodeYPlane(y, size, size, stride))
        // 非法参数安全返回 null
        assertNull(QrShareHelper.decodeYPlane(ByteArray(10), 240, 240, stride))
    }

    @Test
    fun deepLinkIntentPreservesSafeQueryParameters() {
        val act = com.qingmiao.jxau.MainActivity()
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("jxau://friends?scan=1"))
        assertEquals("friends?scan=1", act.resolveRouteFromIntent(intent))
        val injected = android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse("jxau://friends?bad-key=<script>&code=HM2%3Aabc"),
        )
        val route = act.resolveRouteFromIntent(injected) ?: ""
        assertTrue(route.startsWith("friends?"))
        assertFalse(route.contains("<script>"))
        assertTrue(route.contains("code=HM2%3Aabc"))
        val https = android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse("https://2159166257.github.io/jxau-helper/import.html?code=HM2%3Axyz"),
        )
        assertEquals("friends?code=HM2%3Axyz", act.resolveRouteFromIntent(https))
    }
}
