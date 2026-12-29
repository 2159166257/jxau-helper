package com.qingmiao.jxau.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v2.23.0 空调电费云缴费 6946 免登录点选、双电表隔离与后台双刷契约测试。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class ReleaseV223Test {

    private fun api(server: MockWebServer) = CloudLightingApi(
        baseUrl = server.url("/paygateway/smallpaygateway/trade").toString(),
        minIntervalMs = 0L,
        sleeper = {},
        clock = { 1_800_000_000_000L },
        timestampText = { "26-12-29 00:30:00" },
    )

    @Test
    fun airconProject6946SharesProtocolAndParsesRealTreeAndState() {
        val server = MockWebServer()
        server.start()
        try {
            // 2026-12-29 实测 payProId=6946 optype=1 响应：北区/东区/南区宿舍空调
            server.enqueue(
                MockResponse().setBody(
                    """{"businessData":[{"id":"8","name":"北区宿舍空调"},{"id":"6","name":"东区宿舍空调"},{"id":"7","name":"南区宿舍空调"}],"returncode":"SUCCESS","returnmsg":"获取成功","subCode":null,"subMsg":null}""",
                ),
            )
            server.enqueue(MockResponse().setBody("""{"returncode":"SUCCESS","businessData":[{"id":"rx81","name":"北区8栋"},{"id":"rx82","name":"北区9栋"}]}"""))
            server.enqueue(MockResponse().setBody("""{"returncode":"SUCCESS","businessData":[{"id":"2","name":"二层"},{"id":"1","name":"一层"}]}"""))
            server.enqueue(MockResponse().setBody("""{"returncode":"SUCCESS","businessData":[{"id":"8-rx81--2-201K","name":"201K"},{"id":"8-rx81--2-202K","name":"202K"}]}"""))
            server.enqueue(MockResponse().setBody("""{"returncode":"SUCCESS","businessData":{"quantity":"12.75","quantityunit":"kWh","description":"剩余电量"}}"""))

            val aircon = LightingBinding.defaultAircon()
            assertEquals("6946", aircon.payProId)
            assertEquals("284", aircon.schoolCode)
            assertEquals("2", aircon.businessType)
            assertFalse(aircon.isBound)
            // 照明默认仍是 6990，不能因新增空调被改写
            val lighting = LightingBinding()
            assertEquals("6990", lighting.payProId)
            assertEquals("6990", LightingBinding.DEFAULT_LIGHTING_PROJECT)
            assertEquals("6946", LightingBinding.DEFAULT_AIRCON_PROJECT)

            val client = api(server)
            val areas = client.areas(aircon.schoolCode, aircon.payProId, aircon.businessType)
            assertEquals(listOf("6", "8", "7"), areas.map { it.id })
            assertEquals(listOf("东区宿舍空调", "北区宿舍空调", "南区宿舍空调"), areas.map { it.name })

            val builds = client.buildings("284", "6946", "8")
            assertEquals(listOf("rx81", "rx82"), builds.map { it.id })
            val levels = client.levels("284", "6946", "8", "rx81")
            assertEquals(listOf("一层", "二层"), levels.map { it.name })
            val rooms = client.rooms("284", "6946", "8", "rx81", "2")
            assertEquals("8-rx81--2-201K", rooms[0].id)
            val state = client.query(rooms[0].id, "284", "6946", "2")
            assertEquals(12.75, state.remainingKwh, 1e-9)
            assertEquals("kWh", state.unit)

            val bodies = (0 until 5).map { JSONObject(server.takeRequest().body.readUtf8()) }
            assertEquals(
                listOf("samllProgramGetRoom", "samllProgramGetRoom", "samllProgramGetRoom", "samllProgramGetRoom", "samllProgramGetRoomState"),
                bodies.map { it.getString("method") },
            )
            assertEquals(listOf(1, 2, 3, 4), bodies.take(4).map { JSONObject(it.getString("bizcontent")).getInt("optype") })
            bodies.forEach { body ->
                val biz = JSONObject(body.getString("bizcontent"))
                assertEquals("284", biz.optString("schoolno").ifBlank { biz.optString("schoolcode") })
                assertEquals("6946", biz.getString("payproid"))
                assertEquals("2", biz.getString("businesstype"))
            }
            val stateBiz = JSONObject(bodies[4].getString("bizcontent"))
            assertEquals("8-rx81--2-201K", stateBiz.getString("roomverify"))
            assertEquals("284", stateBiz.getString("schoolcode"))
            assertEquals("6946", stateBiz.getString("payproid"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun linkExtractionDistinguishesAircon6946FromLighting6990() {
        val airconLink = CloudLightingParser.parseLinkOrParams(
            "https://cloudpaygateway.17wanxiao.com/pay/index.html?payProId=6946&schoolcode=284&roomverify=8-rx81--2-201K&businesstype=2",
        )
        assertNotNull(airconLink)
        assertEquals("6946", airconLink!!.payProId)
        assertEquals("284", airconLink.schoolCode)
        assertEquals("8-rx81--2-201K", airconLink.roomVerify)
        assertEquals("2", airconLink.businessType)

        val lightingLink = CloudLightingParser.parseLinkOrParams(
            "https://cloudpaygateway.17wanxiao.com/pay/index.html?payProId=6990&schoolcode=284&roomverify=5-rx51--2-201&businesstype=2",
        )
        assertNotNull(lightingLink)
        assertEquals("6990", lightingLink!!.payProId)

        // item={"id":6946} 这种中文 H5 参数形态也能识别出空调项目
        val itemLink = CloudLightingParser.parseLinkOrParams(
            """https://cloudpaygateway.17wanxiao.com/pay/index.html?schoolcode=284&item={"id":6946,"payproname":"学生空调用电缴费"}""",
        )
        assertNotNull(itemLink)
        assertEquals("6946", itemLink!!.payProId)

        assertNull(CloudLightingParser.parseLinkOrParams("没有参数的普通文本"))
        assertFalse(LightingBinding.defaultAircon().copy(roomVerify = "8-rx81--2-201K").isBound.not())
    }

    @Test
    fun lifeSettingsRoundTripPreservesAirconFieldsAndBackwardCompatDefaults() {
        val defaults = LifeSettings()
        assertEquals("", defaults.cloudAirconRoomVerify)
        assertEquals("", defaults.cloudAirconRoomName)
        assertEquals("", defaults.cloudAirconPathLabel)
        assertEquals("284", defaults.cloudAirconSchoolCode)
        assertEquals("6946", defaults.cloudAirconPayProId)
        assertEquals("2", defaults.cloudAirconBusinessType)

        // 旧版备份/缓存 JSON 没有 cloudAircon* 字段时，自动补齐江农 284 空调 6946 默认值
        val legacy = LifeSettings.fromJson(JSONObject().put("monthlyBudget", 1500.0).put("lowBalanceThreshold", 10.0))
        assertEquals("6946", legacy.cloudAirconPayProId)
        assertEquals("284", legacy.cloudAirconSchoolCode)
        assertEquals("2", legacy.cloudAirconBusinessType)
        assertEquals("", legacy.cloudAirconRoomVerify)

        val custom = LifeSettings(
            monthlyBudget = 1200.0,
            lowBalanceThreshold = 15.0,
            cloudAirconRoomVerify = "8-rx81--2-201K",
            cloudAirconRoomName = "201K",
            cloudAirconPathLabel = "北区宿舍空调 · 北区8栋 · 二层 · 201K",
            cloudAirconSchoolCode = "284",
            cloudAirconPayProId = "6946",
            cloudAirconBusinessType = "2",
            lightingRoomVerify = "5-rx51--2-201",
        )
        val restored = LifeSettings.fromJson(custom.toJson())
        assertEquals(custom, restored)
        assertEquals("8-rx81--2-201K", restored.cloudAirconRoomVerify)
        assertEquals("5-rx51--2-201", restored.lightingRoomVerify)
        assertEquals("6990", restored.lightingPayProId)
        // 空白字段回落默认值
        val blank = LifeSettings.fromJson(
            JSONObject().put("cloudAirconSchoolCode", " ").put("cloudAirconPayProId", "").put("cloudAirconBusinessType", ""),
        )
        assertEquals("284", blank.cloudAirconSchoolCode)
        assertEquals("6946", blank.cloudAirconPayProId)
        assertEquals("2", blank.cloudAirconBusinessType)
    }

    @Test
    fun lightingAndAirconTrendAndPowerInsightStayIsolatedAcrossSources() {
        val day = 86_400_000L
        val t = 1_800_000_000_000L
        // 三天前照明 100 度，两天前空调 5 度，现在照明 80 度。
        // 若跨来源混算，会把空调 5 度当「上一次读数」算出 -75 的假消耗；隔离后照明三天用了 20 度。
        val readings = listOf(
            ElectricityReading(id = "l1", balance = 100.0, recordedAt = t - 3 * day, unit = "kWh", source = "lighting"),
            ElectricityReading(id = "a1", balance = 5.0, recordedAt = t - 2 * day, unit = "kWh", source = "cloud_aircon"),
            ElectricityReading(id = "l2", balance = 80.0, recordedAt = t, unit = "kWh", source = "lighting"),
        )
        val trend = computeIsolatedElectricityTrend(readings, threshold = 10.0)
        assertEquals(80.0, trend.latest?.balance ?: 0.0, 1e-9)
        assertEquals(t, trend.latest?.recordedAt)
        assertEquals(t - 3 * day, trend.previous?.recordedAt)
        assertEquals(20.0 / 3.0, trend.averageDaily ?: 0.0, 1e-6)
        assertEquals(12.0, trend.estimatedDaysLeft ?: 0.0, 1e-6)
        assertFalse(trend.lowBalance)

        // 最新一条是空调时，只看空调自己的历史；空调只有一条读数 → 没有日均、不借照明读数算消耗
        val airconNewest = readings + ElectricityReading(id = "a2", balance = 60.0, recordedAt = t + day, unit = "kWh", source = "cloud_aircon")
        val airconTrend = computeIsolatedElectricityTrend(airconNewest, threshold = 10.0)
        assertEquals(60.0, airconTrend.latest?.balance ?: 0.0, 1e-9)
        assertEquals("cloud_aircon", airconTrend.latest?.source)
        // 空调从 5 度涨到 60 度（充值），不应算出消耗或负日均
        assertNull(airconTrend.averageDaily)
        assertNull(airconTrend.estimatedDaysLeft)

        // 照明内部两个读数 100→80 保持原样计算
        val lightingOnly = readings.filter { it.source == "lighting" }
        val plain = computeElectricityTrend(lightingOnly, threshold = 10.0)
        assertEquals(trend.averageDaily ?: 0.0, plain.averageDaily ?: 0.0, 1e-9)

        // 没有快照时 computePowerInsight 走本地读数回退：prior 必须同 source
        val state = PersistedState(
            lifeSettings = LifeSettings(lowBalanceThreshold = 10.0),
            electricityReadings = readings,
            electricitySnapshots = emptyList(),
        )
        val insight = computePowerInsight(state, now = t)
        assertEquals(80.0, insight.latestBalance ?: 0.0, 1e-9)
        assertEquals("lighting", insight.source)
        assertEquals("kWh", insight.unit)
        assertEquals(20.0 / 3.0, insight.dailyAverage ?: 0.0, 1e-6)
        assertEquals(12.0, insight.daysLeft ?: 0.0, 1e-6)
        assertFalse(insight.lowBalance)

        // 空调与照明的快照也按 source 独立成序列（同房间号 key 也不串）
        val snapState = PersistedState(
            lifeSettings = LifeSettings(lowBalanceThreshold = 10.0),
            electricitySnapshots = listOf(
                ElectricitySnapshot(source = "lighting", roomKey = "201", roomName = "201 照明", remainingKwh = 100.0, capturedAt = t - 2 * day),
                ElectricitySnapshot(source = "lighting", roomKey = "201", roomName = "201 照明", remainingKwh = 80.0, capturedAt = t),
                ElectricitySnapshot(source = "cloud_aircon", roomKey = "201", roomName = "201 空调", remainingKwh = 5.0, capturedAt = t - day),
            ),
        )
        val snapInsight = computePowerInsight(snapState, now = t)
        assertEquals("lighting", snapInsight.source)
        assertEquals(80.0, snapInsight.latestBalance ?: 0.0, 1e-9)
        assertEquals(10.0, snapInsight.dailyAverage ?: 0.0, 1e-6)
    }

    @Test
    fun cloudLightingStoreNamespacesIsolateAirconFromLighting() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val lighting = CloudLightingStore(ctx, "lighting")
        val aircon = CloudLightingStore(ctx, "aircon")

        // 初始都是未绑定，默认项目各自 6990 / 6946
        assertEquals("6990", lighting.binding().payProId)
        assertEquals("6946", aircon.binding().payProId)
        assertFalse(lighting.binding().isBound)
        assertFalse(aircon.binding().isBound)
        assertTrue(lighting.lastKwh().isNaN())
        assertTrue(aircon.lastKwh().isNaN())

        // 绑定空调 6946 并缓存节点/电量，不应污染照明命名空间
        val binding = LightingBinding.defaultAircon().copy(
            roomVerify = "8-rx81--2-201K",
            areaId = "8",
            buildId = "rx81",
            levelId = "2",
            areaName = "北区宿舍空调",
            buildName = "北区8栋",
            levelName = "二层",
            roomName = "201K",
        )
        aircon.saveBinding(binding)
        aircon.saveLastKwh(12.75, ts = 1_800_000_000_000L)
        aircon.saveNodes("areas", listOf(LightingNode("8", "北区宿舍空调")), ts = 1_800_000_000_000L)

        assertEquals(binding, aircon.binding())
        assertEquals("6946", aircon.binding().payProId)
        assertEquals(12.75, aircon.lastKwh(), 1e-9)
        assertEquals(listOf("8" to "北区宿舍空调"), aircon.cachedNodes("areas").map { it.id to it.name })

        // 照明表保持原有 6990 绑定，不受空调影响
        val lightingBinding = LightingBinding().copy(roomVerify = "5-rx51--2-201", roomName = "201")
        lighting.saveBinding(lightingBinding)
        lighting.saveLastKwh(88.8, ts = 1_800_000_000_000L)
        assertEquals("6990", CloudLightingStore(ctx, "lighting").binding().payProId)
        assertEquals("5-rx51--2-201", CloudLightingStore(ctx, "lighting").binding().roomVerify)
        assertEquals(88.8, CloudLightingStore(ctx, "lighting").lastKwh(), 1e-9)
        // 空调表仍保持自己的绑定与最后一次读数
        assertEquals("8-rx81--2-201K", CloudLightingStore(ctx, "aircon").binding().roomVerify)
        assertEquals(12.75, CloudLightingStore(ctx, "aircon").lastKwh(), 1e-9)
        assertTrue(CloudLightingStore(ctx, "aircon").cachedNodes("areas").isNotEmpty())
        assertTrue(lighting.cachedNodes("areas").isEmpty())

        // 两个命名空间对应独立的 SharedPreferences 文件
        val airconFile = ctx.getSharedPreferences("jxau_cloud_aircon", Context.MODE_PRIVATE)
        val lightingFile = ctx.getSharedPreferences("jxau_cloud_lighting", Context.MODE_PRIVATE)
        assertEquals("6946", JSONObject(airconFile.getString("binding_json", "{}")).optString("payProId"))
        assertEquals("6990", JSONObject(lightingFile.getString("binding_json", "{}")).optString("payProId"))
    }
}
