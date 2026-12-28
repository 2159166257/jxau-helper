package com.qingmiao.jxau.data

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate

/** v2.21.0 空调电费（智慧能源）与照明电费（云缴费免登录）协议契约测试。 */
class ReleaseV221Test {

    private fun lightingApi(server: MockWebServer) = CloudLightingApi(
        baseUrl = server.url("/paygateway/smallpaygateway/trade").toString(),
        minIntervalMs = 0L,
        sleeper = {},
        clock = { 1_800_000_000_000L },
        timestampText = { "26-12-29 00:30:00" },
    )

    @Test
    fun lightingAreaBuildingLevelRoomAndStateProtocolShapes() {
        val server = MockWebServer()
        server.start()
        try {
            // areas 响应故意乱序与缺 name，验证过滤与排序
            server.enqueue(MockResponse().setBody("""{"returncode":"SUCCESS","businessData":[{"id":"4","name":"南区学生照明"},{"id":"3","name":"东区学生照明"},{"id":"5","name":"北区宿舍照明"},{"id":"9"}]}"""))
            // buildings 乱序 rx510/rx51/rx52 -> 自然排序 rx51, rx52, rx510
            server.enqueue(MockResponse().setBody("""{"returncode":"SUCCESS","businessData":[{"id":"rx510","name":"北区10"},{"id":"rx51","name":"北区01"},{"id":"rx52","name":"北区02"}]}"""))
            // levels 中文楼层乱序
            server.enqueue(MockResponse().setBody("""{"returncode":"SUCCESS","businessData":[{"id":"10","name":"十层"},{"id":"2","name":"二层"},{"id":"6","name":"六层"},{"id":"1","name":"一层"}]}"""))
            // rooms
            server.enqueue(MockResponse().setBody("""{"returncode":"SUCCESS","businessData":[{"id":"5-rx51--2-201","name":"北1-201"},{"id":"5-rx51--2-202","name":"北1-202"}]}"""))
            // state
            server.enqueue(MockResponse().setBody("""{"returncode":"SUCCESS","businessData":{"quantity":"121.13","quantityunit":"度","description":"剩余电量"}}"""))

            val api = lightingApi(server)
            val areas = api.areas()
            assertEquals(listOf("东区学生照明", "北区宿舍照明", "南区学生照明"), areas.map { it.name })
            assertEquals("5", areas[1].id)

            val builds = api.buildings("284", "6990", areas[1].id)
            assertEquals(listOf("rx51", "rx52", "rx510"), builds.map { it.id })

            val levels = api.levels("284", "6990", "5", "rx51")
            assertEquals(listOf("一层", "二层", "六层", "十层"), levels.map { it.name })

            val rooms = api.rooms("284", "6990", "5", "rx51", levels[1].id)
            assertEquals(2, rooms.size)
            assertEquals("5-rx51--2-201", rooms[0].id)

            val st = api.query(rooms[0].id)
            assertEquals(121.13, st.remainingKwh, 1e-9)
            assertEquals("度", st.unit)

            // 校验上游协议字段名拼写（上游就是 samllProgramGetRoom 双 l 以及 optype/areaid/buildid/levelid/bizcontent 字符串）
            val bodies = (0 until 5).map { server.takeRequest().body.readUtf8() }.map { JSONObject(it) }
            assertEquals(listOf(1, 2, 3, 4), bodies.take(4).map { JSONObject(it.getString("bizcontent")).getInt("optype") })
            assertTrue(bodies.all { it.getString("method") == "samllProgramGetRoom" || it.getString("method") == "samllProgramGetRoomState" })
            assertEquals("samllProgramGetRoomState", bodies[4].getString("method"))
            assertEquals(2, bodies[4].getInt("sourceId"))
            assertTrue(bodies[0].getString("timestamp").matches(Regex("""\d{2}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}""")))
            val l4biz = JSONObject(bodies[3].getString("bizcontent"))
            assertEquals("284", l4biz.getString("schoolno"))
            assertEquals("6990", l4biz.getString("payproid"))
            assertEquals("5", l4biz.getString("areaid"))
            assertEquals("rx51", l4biz.getString("buildid"))
            assertEquals("2", l4biz.getString("levelid"))
            assertEquals("2", l4biz.getString("businesstype"))
            val sBiz = JSONObject(bodies[4].getString("bizcontent"))
            assertEquals("5-rx51--2-201", sBiz.getString("roomverify"))
            assertEquals("284", sBiz.getString("schoolcode"))
            assertEquals("6990", sBiz.getString("payproid"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun lightingBusyResponseRetriesOnceThenSurfacesFriendlyError() {
        val server = MockWebServer()
        server.start()
        try {
            val slept = mutableListOf<Long>()
            val api = CloudLightingApi(
                baseUrl = server.url("/trade").toString(),
                minIntervalMs = 0L,
                sleeper = { slept.add(it) },
                clock = { 1_800_000_000_000L },
                timestampText = { "26-12-29 00:30:00" },
            )
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"returncode":"FAIL","returnmsg":"系统繁忙，请稍后重试"}"""))
            server.enqueue(MockResponse().setBody("""{"returncode":"SUCCESS","businessData":{"quantity":88.5,"quantityunit":"度"}}"""))
            val res = api.query("rv")
            assertEquals(88.5, res.remainingKwh, 1e-9)
            assertEquals(2, server.requestCount)
            assertTrue(slept.contains(6000L))

            server.enqueue(MockResponse().setResponseCode(403).setBody("Forbidden"))
            server.enqueue(MockResponse().setResponseCode(403).setBody("Forbidden"))
            try {
                api.query("rv")
                fail("expected exception")
            } catch (e: IllegalStateException) {
                assertTrue(e.message.orEmpty().contains("防刷") || e.message.orEmpty().contains("403"))
            }
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun lightingParserAndLinkExtractionCoverRealShapes() {
        val link = CloudLightingParser.parseLinkOrParams("https://cloudpaygateway.17wanxiao.com/pay/index.html?payProId=6990&schoolcode=284&roomverify=5-rx51--2-201&businesstype=2")
        assertNotNull(link)
        assertEquals("284", link!!.schoolCode)
        assertEquals("6990", link.payProId)
        assertEquals("5-rx51--2-201", link.roomVerify)
        assertNull(CloudLightingParser.parseLinkOrParams("没有参数的普通文本"))

        val b = LightingBinding(roomVerify = "5-rx51--2-201", areaName = "北区宿舍照明", buildName = "北区01", levelName = "二层", roomName = "北1-201")
        assertTrue(b.isBound)
        val b2 = LightingBinding.fromJson(b.toJson())
        assertEquals(b, b2)
        assertTrue(b.fullLabel.contains("北1-201"))

        val sorted = CloudLightingParser.naturalSortNodes(listOf(LightingNode("rx51", "北10"), LightingNode("rx52", "北2"), LightingNode("rx53", "北1")))
        assertEquals(listOf("北1", "北2", "北10"), sorted.map { it.name })
        assertFalse(LightingBinding().isBound)
    }

    @Test
    fun energyInputParserSeparatesStudentIdPhoneAndLinkParams() {
        assertEquals("13812345678", EnergyInputParser.parsePhone("我的手机：13812345678，请帮我查"))
        assertNull(EnergyInputParser.parsePhone("6020263072"))
        assertTrue(EnergyInputParser.isStudentId("6020263072"))
        assertFalse(EnergyInputParser.isStudentId("13812345678"))

        val ru = EnergyInputParser.parseRoomAndUser("http://jxnd.czrxdzonline.cn/wechat/wx/index.html?roomId=2048&userId=9527")
        assertEquals("2048" to 9527, ru)
        assertNull(EnergyInputParser.parseRoomAndUser("roomId=2048"))
        assertTrue(EnergyInputParser.friendlyError(IllegalStateException("Cleartext HTTP traffic to jxnd.czrxdzonline.cn not permitted")).contains("明文"))
    }

    @Test
    fun energyApiBindSummaryAndDirectIdsOverHttpContract() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setBody("""{"id":9527,"userName":"张同学","phone":"13812345678"}"""))
            server.enqueue(MockResponse().setBody("""[{"roomId":"2048","fullName":"北苑3栋-2048","roomName":"北苑3栋"},{"roomId":2049,"roomName":"北苑3栋"}]"""))
            // summary: left, month
            val leftBody = """{"roomName":"北苑3栋-2048","userBalance":25.5,"remainEletricCapacity":86.2,"payEnable":1}"""
            val monthBody = """{"costObj":[{"costTime":"2026-12","consumeTotal":42.6,"costTotal":24.9}]}"""
            val sixBody = """{"costObj":[{"costTime":"2026-11","consumeTotal":100.5},{"costTime":"2026-12","consumeTotal":42.6}]}"""
            server.enqueue(MockResponse().setBody(leftBody))
            server.enqueue(MockResponse().setBody(monthBody))
            server.enqueue(MockResponse().setBody(sixBody)) // sixMonth() 单独调用
            server.enqueue(MockResponse().setBody(leftBody))
            server.enqueue(MockResponse().setBody(monthBody))

            val api = JxauEnergyApi(server.url("/wechat/wx").toString())
            val (user, rooms) = api.bind("13812345678")
            assertEquals(9527, user.userId)
            assertEquals(2, rooms.size)
            assertEquals("2048", rooms[0].roomId)
            assertEquals("2049", rooms[1].roomId)
            assertEquals("/wechat/wx" + JxauEnergyApi.userLookupPath("13812345678"), server.takeRequest().path)
            assertEquals("/wechat/wx/findUserRoomList?userId=9527", server.takeRequest().path)

            val s = api.summary(rooms[0], user.userId, 1)
            assertEquals(86.2, s.capacityKwh, 1e-9)
            assertEquals(25.5, s.balanceYuan, 1e-9)
            assertEquals(42.6, s.monthKwh, 1e-9)
            assertEquals(1, s.costType)
            assertEquals(0, s.sixMonth.size)
            val summaryPaths = listOfNotNull(server.takeRequest().path, server.takeRequest().path)
            assertTrue(summaryPaths.any { it.contains("getMonthValue") && it.contains("costType=1") })
            assertEquals(2, api.sixMonth("2048", 9527, 1).size)
            assertTrue(server.takeRequest().path!!.contains("getSixMonthValue"))

            val direct = api.summaryByIds("2048", 9527, "北苑3栋", 0)
            assertEquals(86.2, direct.capacityKwh, 1e-9)
            val directPaths = listOfNotNull(server.takeRequest().path, server.takeRequest().path)
            assertTrue(directPaths.any { it.contains("roomId=2048") && it.contains("userId=9527") })

            // 学号输入直接 require 拒绝，不发网络请求
            try {
                api.bind("6020263072")
                fail("student id must be rejected")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message.orEmpty().contains("手机号"))
            }
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun lightingAndEnergySnapshotsFeedPowerInsightAndLifeSettingsRoundTrip() {
        val now = System.currentTimeMillis()
        val b = LightingBinding(roomVerify = "5-rx51--2-201", roomName = "北1-201", areaName = "北区宿舍照明", buildName = "北区01")
        val ls = LifeSettings(
            lightingRoomVerify = b.roomVerify,
            lightingRoomName = b.roomName,
            lightingPathLabel = b.fullLabel,
            lightingSchoolCode = b.schoolCode,
            lightingPayProId = b.payProId,
            lightingBusinessType = b.businessType,
            energyRoomId = "2048",
            energyUserId = 9527,
            energyCostType = 1,
        )
        val ls2 = LifeSettings.fromJson(ls.toJson())
        assertEquals(ls.lightingRoomVerify, ls2.lightingRoomVerify)
        assertEquals(ls.lightingPayProId, ls2.lightingPayProId)
        assertEquals(9527, ls2.energyUserId)
        assertEquals(1, ls2.energyCostType)

        // 空 lifeSettings 默认值符合江农 284 照明项目
        assertEquals("6990", LifeSettings().lightingPayProId)
        assertEquals("284", LifeSettings().lightingSchoolCode)

        val state = PersistedState(
            lifeSettings = ls,
            electricitySnapshots = listOf(
                ElectricitySnapshot(source = "lighting", roomKey = b.roomVerify, roomName = b.roomName, remainingKwh = 119.5, capturedAt = now - 86_400_000L),
                ElectricitySnapshot(source = "lighting", roomKey = b.roomVerify, roomName = b.roomName, remainingKwh = 110.5, capturedAt = now),
            ),
        )
        val insight = computePowerInsight(state, now)
        assertEquals(110.5, insight.latestBalance ?: 0.0, 1e-6)
    }
}
