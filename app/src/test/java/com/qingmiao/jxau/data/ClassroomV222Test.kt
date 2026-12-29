package com.qingmiao.jxau.data

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

/**
 * v2.22.0 空教室协议深度契约测试：
 * 覆盖懒加载树展开、parentid 层级、叶子全名 skdd、真实学期 DqXq 优先于 GetKsXq、
 * 真实 Jieci/Sjd/SjdText/SkZhou/XingQi 编码、楼栋归属映射与课表缓存复用。
 */
class ClassroomV222Test {

    private fun <T> withServer(block: suspend (MockWebServer) -> T): T = runBlocking {
        val s = MockWebServer()
        s.start()
        try {
            block(s)
        } finally {
            s.shutdown()
        }
    }

    private fun MockResponse.json(body: String) =
        setResponseCode(200)
            .setHeader("Content-Type", "application/json; charset=utf-8")
            .setBody(body)

    private fun decodeForm(body: String): Map<String, String> =
        body.split('&').filter { it.isNotBlank() }.mapNotNull { part ->
            val i = part.indexOf('=')
            if (i <= 0) null else URLDecoder.decode(part.substring(0, i), "UTF-8") to URLDecoder.decode(part.substring(i + 1), "UTF-8")
        }.toMap()

    @Test
    fun systemXueqiOverridesWrongNextSemesterFallbackAndLazyTreeMapsRoomsToRealBuildings() = runBlocking {
        withServer { server ->
            val getKsXqHits = java.util.concurrent.atomic.AtomicInteger(0)
            val kbForms = java.util.Collections.synchronizedList(mutableListOf<Map<String, String>>())
            val treeParents = java.util.Collections.synchronizedList(mutableListOf<String>())

            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    val form = decodeForm(request.body.readUtf8())
                    return when {
                        path.endsWith("/SystemService/GetSystemXueqi") -> MockResponse().json(
                            """{"Message":"ok","Result":true,"Data":[{"DqXq":"20261","DqXqqc":"2026-2027学年第一学期","SkZhou":18,"DqpkXq":"20262","XxName":"江西农业大学"}]}"""
                        )
                        path.endsWith("/Common/BaseData/GetKsXq") || path.contains("GetKsXq/") -> {
                            getKsXqHits.incrementAndGet()
                            MockResponse().json("""{"Result":true,"Data":[{"code":"20262","text":"2026-2027-2"},{"code":"20261","text":"2026-2027-1"}]}""")
                        }
                        path.contains("GetClassroomTree") -> {
                            val pid = form["parentid"] ?: ""
                            treeParents.add(pid)
                            when (pid) {
                                "treeroot" -> MockResponse().json(
                                    """[
                                        {"id":"20","nodeType":null,"name":null,"hasleaves":false,"children":null,"iconCls":null,"leaf":false,"text":"博学楼"},
                                        {"id":"2","nodeType":null,"name":null,"hasleaves":false,"children":null,"iconCls":null,"leaf":false,"text":"二教"},
                                        {"id":"33","nodeType":null,"name":null,"hasleaves":false,"children":null,"iconCls":null,"leaf":false,"text":"东区主教学楼"},
                                        {"id":"11","nodeType":null,"name":null,"hasleaves":false,"children":null,"iconCls":null,"leaf":false,"text":"动科院北楼"}
                                    ]""".trimIndent()
                                )
                                "20" -> MockResponse().json("""[{"id":"685","nodeType":"async","name":null,"hasleaves":false,"children":null,"iconCls":null,"leaf":true,"text":"博学楼基础实验室1(401)-右"}]""")
                                "2" -> MockResponse().json("""[{"id":"85","nodeType":"async","children":null,"leaf":true,"text":"2-101（南楼）"},{"id":"86","nodeType":"async","children":null,"leaf":true,"text":"2-102（南楼）"}]""")
                                "33" -> MockResponse().json("""[{"id":"901","nodeType":"async","children":null,"leaf":true,"text":"E-102"}]""")
                                "11" -> MockResponse().json("""[{"id":"310","nodeType":"async","children":null,"leaf":true,"text":"动物药学实验室-1"}]""")
                                else -> MockResponse().setResponseCode(404)
                            }
                        }
                        path.contains("GetkebiaoInfoBySkdd") -> {
                            kbForms.add(form)
                            assertEquals("POST", request.method)
                            val skdd = form["skdd"]
                            val rows = when (skdd) {
                                "2-101（南楼）" -> """[
                                    {"ID":1,"Skdd":"2-101（南楼）","XingQi":"1.星期一","Sjd":"01","Jieci":"上午 1-2节","SjdText":"星期一 上午 1-2节","SkZhou":"1-16","KcMc":"高等数学"},
                                    {"ID":2,"Skdd":"2-101（南楼）","XingQi":"2.星期二","Sjd":"43","Jieci":"下午 7-8节","SjdText":"星期二 下午 7-8节","SkZhou":"4,6-7,9-13","KcMc":"大学英语"},
                                    {"ID":3,"Skdd":"2-101（南楼）","XingQi":"6.星期六","Sjd":"09","Jieci":"白天 1-8节","SjdText":"星期六 白天 1-8节","SkZhou":"3-5","KcMc":"实践"},
                                    {"ID":4,"Skdd":"2-999（其他）","XingQi":"1.星期一","Sjd":"01","Jieci":"上午 1-2节","SkZhou":"1-16","KcMc":"模糊串入的他室课程"}
                                ]"""
                                "E-102" -> """[{"ID":9,"Skdd":"E-102","XingQi":"3.星期三","Sjd":"05","Jieci":"晚上 9-10节","SjdText":"星期三 晚上 9-10节","SkZhou":"9-14,16-17"}]"""
                                else -> "[]"
                            }
                            MockResponse().json("""{"Result":true,"Message":"ok","totalCount":0,"Data":$rows}""")
                        }
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }

            val api = ClassroomApi(server.url("/").toString().trimEnd('/'))
            // 故意传错误的下学期 xq=20262，resolveTermKey 必须用 GetSystemXueqi 纠正为 20261
            val res = api.fetchRoomSlots("uuid-test-1", "ticket=cookie", xq = "20262")

            assertEquals("20261", res.term)
            assertTrue("不能依赖错误的 GetKsXq 首项 20262", getKsXqHits.get() == 0)
            assertTrue(treeParents.containsAll(listOf("treeroot", "20", "2", "33", "11")))
            assertEquals(listOf("博学楼", "二教", "东区主教学楼", "动科院北楼"), res.buildings)

            // 叶子教室全名是 skdd（不是数字 id），xq 是 20261
            assertEquals(5, kbForms.size)
            assertTrue(kbForms.all { it["xq"] == "20261" })
            assertTrue(kbForms.mapNotNull { it["skdd"] }.containsAll(listOf("2-101（南楼）", "2-102（南楼）", "E-102", "博学楼基础实验室1(401)-右", "动物药学实验室-1")))

            assertEquals("二教", res.roomBuildings["2-101（南楼）"])
            assertEquals("东区主教学楼", res.roomBuildings["E-102"])
            assertEquals("博学楼", res.roomBuildings["博学楼基础实验室1(401)-右"])

            // 模糊串入的 Skdd != 请求教室 的行被过滤，只保留 3 条真实课表
            val s101 = res.roomSlots.getValue("2-101（南楼）")
            assertEquals(3, s101.size)
            assertTrue(s101.contains(ClassroomSlot(1, 1, 2, (1..16).toSet())))
            assertTrue(s101.contains(ClassroomSlot(2, 7, 8, setOf(4, 6, 7, 9, 10, 11, 12, 13))))
            assertTrue(s101.contains(ClassroomSlot(6, 1, 8, setOf(3, 4, 5))))

            val e102 = res.roomSlots.getValue("E-102").single()
            assertEquals(ClassroomSlot(3, 9, 10, setOf(9,10,11,12,13,14,16,17)), e102)

            // 无课教室必须在 roomSlots 中存在且为空
            assertTrue(res.roomSlots.containsKey("2-102（南楼）"))
            assertTrue(res.roomSlots.getValue("2-102（南楼）").isEmpty())

            // 按二教筛选（第 1 周周一 1-2 节）
            val ev2 = ClassroomLogic.evaluate(
                res.roomSlots, res.treeNodes, day = 1, start = 1, end = 2, targetWeeks = setOf(1),
                selectedBuildings = setOf("二教"), roomBuildings = res.roomBuildings, allBuildings = res.buildings,
            )
            assertEquals("只检查二教的 2 间教室，不把 E-102 误归二教", 2, ev2.checked)
            assertEquals(listOf("2-102（南楼）"), ev2.rooms.filterNot { it.occupied }.map { it.name })
            assertTrue("楼栋选项包含全部楼栋", ev2.buildings.containsAll(listOf("博学楼", "二教", "东区主教学楼")))

            // 周三 9-10 节第 10 周 E-102 被占用（星期/周次换算正确）
            val evWed = ClassroomLogic.evaluate(
                res.roomSlots, res.treeNodes, day = 3, start = 9, end = 10, targetWeeks = setOf(10),
                selectedBuildings = setOf("东区主教学楼"), roomBuildings = res.roomBuildings,
            )
            assertEquals(1, evWed.checked)
            assertTrue(evWed.rooms.all { it.occupied })
        }
    }

    @Test
    fun jxauApiGetSystemInfoUsesDqXqNotNextTermFromGetKsXq() = runBlocking {
        withServer { server ->
            val paths = java.util.Collections.synchronizedList(mutableListOf<String>())
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val p = request.requestUrl?.encodedPath.orEmpty()
                    paths.add(p)
                    return when {
                        p.endsWith("/SystemService/GetSystemXueqi") -> MockResponse().json(
                            """{"Message":"读取当前系统的学校名称和学期各项状态值","Result":true,"Data":[{"XxName":"江西农业大学","DqXq":"20261","DqXqqc":"2026-2027学年第一学期","DqpkXq":"20262","DqpkXqqc":"2026-2027学年第二学期","SkZhou":18}],"totalCount":0,"success":false}"""
                        )
                        p.contains("GetKsXq") -> MockResponse().json("""{"Result":true,"Data":[{"code":"20262","text":"2026-2027学年第二学期"}]}""")
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            val api = JxauApi(baseOverride = server.url("/").toString().trimEnd('/'))
            val info = api.getSystemInfo("uuid-abc", "ticket=xyz")
            assertEquals("20261", info.currentXq)
            assertEquals("20262", info.planXq)
            assertEquals(18, info.currentWeek)
            assertEquals("2026-2027", info.academicYear)
            assertEquals("2026-2027学年第一学期", info.termName)
            assertEquals("江西农业大学", info.schoolName)
            assertEquals(listOf("/SystemService/GetSystemXueqi"), paths.toList())

            // 会话存活探测：JSON 正常返回 true
            assertTrue(api.isSessionAlive("uuid-abc", "ticket=xyz"))
        }
    }

    @Test
    fun parseSlotPeriodsHandlesAllRealJieciFormatsAndSjdEncoding() {
        val realSamples = listOf(
            "上午 1-2节" to (1 to 2),
            "上午 1-4节" to (1 to 4),
            "上午 3-4节" to (3 to 4),
            "下午 5-6节" to (5 to 6),
            "下午 5-7节" to (5 to 7),
            "下午 5-8节" to (5 to 8),
            "下午 7-8节" to (7 to 8),
            "晚上 9-10节" to (9 to 10),
            "晚上 9-11节" to (9 to 11),
            "白天 1-8节" to (1 to 8),
        )
        for ((text, expected) in realSamples) {
            assertEquals(text, expected, ClassroomApi.parseSlotPeriods(JSONObject().put("Jieci", text)))
        }
        // SjdText 含星期前缀不能干扰节次数字
        assertEquals(7 to 8, ClassroomApi.parseSlotPeriods(JSONObject().put("SjdText", "星期二 下午 7-8节")))
        assertEquals(5 to 6, ClassroomApi.parseSlotPeriods(JSONObject().put("SjdText", "星期五 下午 5-6节")))
        // Sjd 编码回退：十位是星期号，个位是时段组号，绝不能直接当节次
        assertEquals(1 to 2, ClassroomApi.parseSlotPeriods(JSONObject().put("Sjd", "41")))
        assertEquals(3 to 4, ClassroomApi.parseSlotPeriods(JSONObject().put("Sjd", "32")))
        assertEquals(5 to 8, ClassroomApi.parseSlotPeriods(JSONObject().put("Sjd", "00")))
        assertEquals(9 to 11, ClassroomApi.parseSlotPeriods(JSONObject().put("Sjd", "67")))

        // 真实 SkZhou 复杂写法解析
        val slots = ClassroomApi.parseSlots(
            JSONArray("""[{"XingQi":"4.星期四","Jieci":"上午 1-2节","SkZhou":"4,6-7,9-14,16-17","Skdd":"A101"}]""")
        )
        assertEquals(1, slots.size)
        assertEquals(4, slots[0].day)
        assertEquals(setOf(4, 6, 7, 9, 10, 11, 12, 13, 14, 16, 17), slots[0].weeks)
    }

    @Test
    fun roomBuildingsFixNonPrefixedRoomAttributionAndFavorites() {
        val bMap = mapOf("2-101（南楼）" to "二教", "1-101" to "一教", "E-102" to "东区主教学楼")
        assertEquals("二教", ClassroomLogic.buildingOf("2-101（南楼）", emptyList(), bMap))
        assertEquals("东区主教学楼", ClassroomLogic.buildingOf("E-102", emptyList(), bMap))
        assertTrue(ClassroomLogic.matchesBuilding("2-101（南楼）", emptyList(), "二教", bMap))
        assertFalse(ClassroomLogic.matchesBuilding("2-101（南楼）", emptyList(), "博学楼", bMap))
        assertTrue(ClassroomLogic.selectTreeNodes(listOf("2-101（南楼）", "1-101"), setOf("二教"), bMap) == listOf("2-101（南楼）"))

        val ordered = ClassroomLogic.orderEmptyRooms(
            listOf("1-101", "2-101（南楼）", "E-102"),
            favoriteRooms = emptyList(),
            favoriteBuildings = listOf("二教"),
            roomBuildings = bMap,
        )
        assertEquals("2-101（南楼）", ordered.first())

        // 树节点列表为楼栋父节点时，roomSlots 只包含叶子教室，楼栋本身不会被当教室检查
        val ev = ClassroomLogic.evaluate(
            roomSlots = mapOf("2-101（南楼）" to listOf(ClassroomSlot(1, 1, 2, setOf(1)))),
            treeNodes = listOf("二教", "博学楼"),
            day = 2, start = 1, end = 2, targetWeeks = setOf(1),
            roomBuildings = bMap,
        )
        assertEquals(1, ev.checked)
        assertEquals("二教", ev.rooms.single().building)
    }

    @Test
    fun snapshotRoundTripKeepsRoomBuildingsAndFetchedTimestamps() {
        val snap = ClassroomCacheStore.Snapshot(
            fetchedAt = 1000L, term = "20261",
            treeNodes = listOf("2-101（南楼）", "2-102（南楼）"),
            roomSlots = mapOf("2-101（南楼）" to listOf(ClassroomSlot(1, 3, 4, setOf(1, 2)))),
            roomBuildings = mapOf("2-101（南楼）" to "二教", "2-102（南楼）" to "二教"),
            roomFetchedAt = mapOf("2-101（南楼）" to 999L),
        )
        val back = ClassroomCacheStore.Snapshot.fromJsonString(snap.toJsonString())!!
        assertEquals(snap, back)
        assertEquals("二教", back.roomBuildings["2-101（南楼）"])
        assertEquals(999L, back.roomFetchedAt["2-101（南楼）"])
    }
}
