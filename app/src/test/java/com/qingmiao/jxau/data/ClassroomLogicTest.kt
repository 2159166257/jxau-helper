package com.qingmiao.jxau.data

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 空教室：周次严格校验、单双周、楼栋归并/收藏与「整段周次无课才算空」的占用判定。 */
class ClassroomLogicTest {

    @Test
    fun weekExpression_acceptsSingleRangeListAndOddEven() {
        val blank = ClassroomLogic.parseWeekExpression("   ") as ClassroomLogic.WeekParse.Ok
        assertNull(blank.weeks)

        assertEquals(setOf(6), (ClassroomLogic.parseWeekExpression("第6周") as ClassroomLogic.WeekParse.Ok).weeks)
        assertEquals(setOf(6, 7, 8, 9, 10), (ClassroomLogic.parseWeekExpression("6~10") as ClassroomLogic.WeekParse.Ok).weeks)
        assertEquals(setOf(1, 3, 5, 6, 7, 8), (ClassroomLogic.parseWeekExpression("1，3，5-8") as ClassroomLogic.WeekParse.Ok).weeks)
        assertEquals(setOf(1, 3, 5, 7), (ClassroomLogic.parseWeekExpression("1-8单周") as ClassroomLogic.WeekParse.Ok).weeks)
        assertEquals(setOf(2, 4, 6, 8), (ClassroomLogic.parseWeekExpression("1-8双周") as ClassroomLogic.WeekParse.Ok).weeks)
        assertEquals(setOf(2, 4, 6, 8), (ClassroomLogic.parseWeekExpression("2-8双周") as ClassroomLogic.WeekParse.Ok).weeks)
    }

    @Test
    fun weekExpression_rejectsMalformedAndOutOfRangeInsteadOfSilentlyIgnoring() {
        for (bad in listOf("abc", "6-", "-6", "10-6", "0", "31", "1..5", "1,,3", "1,abc", "1-20单双")) {
            val r = ClassroomLogic.parseWeekExpression(bad, maxWeek = 20)
            assertTrue("expected error for $bad but got $r", r is ClassroomLogic.WeekParse.Error)
        }
    }

    @Test
    fun weekCheckMessage_and_spanRange_areExplicit() {
        assertEquals(18 to 20, ClassroomLogic.weekSpanRange(18, 3, 20))
        assertEquals(16 to 20, ClassroomLogic.weekSpanRange(16, 8, 20))
        assertEquals(3 to 6, ClassroomLogic.weekSpanRange(3, 4, 20))
        assertTrue(ClassroomLogic.weekCheckMessage(6, 6, 20, "校历校准当前周").contains("第 6 周"))
        val rangeMsg = ClassroomLogic.weekCheckMessage(6, 10, 20, "手动指定周次")
        assertTrue(rangeMsg.contains("第 6–10 周均空闲"))
        assertTrue(rangeMsg.contains("整段无课"))
    }

    @Test
    fun buildingOf_prefersLongestTreePrefixAndFallsBackToPrefixBeforeDigits() {
        val tree = listOf("教一", "教一楼A区", "北区", "实验楼")
        assertEquals("教一楼A区", ClassroomLogic.buildingOf("教一楼A区203", tree))
        assertEquals("教一楼", ClassroomLogic.buildingOf("教一楼101", tree))
        assertEquals("A", ClassroomLogic.buildingOf("A101", tree))
        assertEquals("北区1栋", ClassroomLogic.buildingOf("北区1栋302", tree))
        assertEquals("实验楼", ClassroomLogic.buildingOf("实验楼B404", listOf("实验楼")))
        assertTrue(ClassroomLogic.matchesBuilding("教一楼101", tree, "教一"))
        assertFalse(ClassroomLogic.matchesBuilding("A101", tree, "教一"))
    }

    @Test
    fun selectTreeNodes_keepsMatchingBuildingAndFallsBackToAllWhenUnknown() {
        val tree = listOf("教一楼", "教二楼", "实验楼")
        assertEquals(listOf("教一楼"), ClassroomLogic.selectTreeNodes(tree, setOf("教一楼")))
        assertEquals(tree, ClassroomLogic.selectTreeNodes(tree, setOf("不存在的楼")))
        assertEquals(tree, ClassroomLogic.selectTreeNodes(tree, emptySet()))
    }

    @Test
    fun evaluate_requiresFreeInEveryTargetWeekAndDoesNotTruncateBeforeBuildingFilter() {
        val tree = listOf("教一楼", "教二楼")
        // 构造 250 个教一楼 + 3 个教二楼，验证 maxRooms 不再在楼栋筛选前截断
        val map = LinkedHashMap<String, MutableList<ClassroomSlot>>()
        for (i in 1..250) map["教一楼${100 + i}"] = mutableListOf()
        map["教二楼201"] = mutableListOf(ClassroomSlot(day = 1, start = 1, end = 2, weeks = setOf(6)))
        map["教二楼202"] = mutableListOf(ClassroomSlot(day = 1, start = 1, end = 2, weeks = setOf(8))) // 第 8 周有课，第 6 周没课
        map["教二楼203"] = mutableListOf()

        // maxRooms=2 时先按楼栋筛选出 3 间教二楼（不被前面 250 间教一楼挤掉），并标记展示截断
        val r1 = ClassroomLogic.evaluate(map, tree, day = 1, start = 1, end = 2, targetWeeks = setOf(6, 7, 8), selectedBuildings = setOf("教二楼"), maxRooms = 2)
        assertEquals(3, r1.checked)
        assertEquals(3, r1.totalMatched)
        assertTrue(r1.truncated)
        assertEquals(listOf("教二楼201", "教二楼202", "教二楼203"), r1.rooms.map { it.name })
        assertEquals(listOf("教二楼203"), r1.rooms.filterNot { it.occupied }.map { it.name })
        assertTrue(r1.rooms.first { it.name == "教二楼202" }.occupied)

        // 只看第 7 周：201（第 6 周有课）与 202（第 8 周有课）在第 7 周都是空的
        val r7 = ClassroomLogic.evaluate(map, tree, day = 1, start = 1, end = 2, targetWeeks = setOf(7), selectedBuildings = setOf("教二楼"))
        assertEquals(listOf("教二楼201", "教二楼202", "教二楼203"), r7.rooms.filterNot { it.occupied }.map { it.name })

        // 未指定楼栋 + maxRooms=500 时 253 间全部计算且不标记截断
        val all = ClassroomLogic.evaluate(map, tree, day = 1, start = 1, end = 2, targetWeeks = setOf(6))
        assertEquals(253, all.checked)
        assertFalse(all.truncated)
    }

    @Test
    fun orderAndSort_putFavoritesFirst() {
        val sorted = ClassroomLogic.sortBuildings(listOf("教十楼", "教二楼", "教一楼", "实验楼"), listOf("实验楼", "教一楼"))
        assertEquals(listOf("实验楼", "教一楼", "教二楼", "教十楼"), sorted)

        val ordered = ClassroomLogic.orderEmptyRooms(
            listOf("教二楼101", "教一楼102", "教一楼101", "实验楼201"),
            favoriteRooms = listOf("教一楼101"),
            favoriteBuildings = listOf("教一楼"),
        )
        assertEquals(listOf("教一楼101", "教一楼102", "教二楼101", "实验楼201"), ordered)

        val twoFav = ClassroomLogic.orderEmptyRooms(
            listOf("教二楼101", "实验楼201", "教一楼102", "教一楼101"),
            favoriteRooms = listOf("教一楼101"),
            favoriteBuildings = listOf("实验楼", "教一楼"),
        )
        assertEquals(listOf("教一楼101", "实验楼201", "教一楼102", "教二楼101"), twoFav)
    }

    @Test
    fun favorites_surviveJsonRoundTripAndLegacySnapshotsDefaultToEmpty() {
        val s = PersistedState(favoriteBuildings = listOf("教一楼", "实验楼"), favoriteRooms = listOf("教一楼101"))
        val restored = PersistedState.fromJson(s.toJson().toString())!!
        assertEquals(listOf("教一楼", "实验楼"), restored.favoriteBuildings)
        assertEquals(listOf("教一楼101"), restored.favoriteRooms)
        assertEquals(6, s.toJson().getInt("schema"))

        val legacy = PersistedState.fromJson("""{"schema":5,"courses":[],"grades":[]}""")!!
        assertTrue(legacy.favoriteBuildings.isEmpty())
        assertTrue(legacy.favoriteRooms.isEmpty())
    }

    @Test
    fun parseRoomSchedules_mapsOccupancyFieldsAndKeepsEmptySlotsEntries() {
        val arr = JSONArray()
            .put(org.json.JSONObject().put("Skdd", "教一楼101").put("XingQi", "星期一").put("SjdText", "1-2节").put("SkZhou", "1-16周"))
            .put(org.json.JSONObject().put("Skdd", "教一楼102").put("XingQi", "二").put("Jieci", "3-4"))
        val parsed = ClassroomApi.parseRoomSchedules(arr)
        assertEquals(2, parsed.size)
        assertEquals("教一楼101", parsed[0].first)
        assertEquals(1, parsed[0].second.first().day)
        assertEquals(1, parsed[0].second.first().start)
        assertEquals(2, parsed[0].second.first().end)
        assertTrue(6 in parsed[0].second.first().weeks)
        assertEquals("教一楼102", parsed[1].first)
        assertEquals(3, parsed[1].second.first().start)
    }
}
