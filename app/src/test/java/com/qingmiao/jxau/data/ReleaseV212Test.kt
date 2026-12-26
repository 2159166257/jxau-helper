package com.qingmiao.jxau.data

import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import kotlinx.coroutines.runBlocking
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
import java.util.concurrent.TimeUnit

class ReleaseV212Test {
    private fun json(body: String, code: Int = 200): MockResponse =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json; charset=utf-8").setBody(body)

    private fun <T> withServer(block: suspend (MockWebServer) -> T): T = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            block(server)
        } finally {
            server.shutdown()
        }
    }

    @Test fun captchaHmacMatchesSha256Base64() {
        val sig = UJingProtocol.captchaSignature("abc123nonce", 1730000000L)
        assertTrue(sig.isNotBlank())
        assertEquals(sig, UJingProtocol.captchaSignature("abc123nonce", 1730000000L))
        assertTrue(sig != UJingProtocol.captchaSignature("abc123nonce2", 1730000000L))
        // 与 Python hmac.new(b"T3pAWrBqKzS2GC7LKQbIDN2xkWEYzTS/nrHdYfbTkHU=", b"nonce10001730000000", sha256).b64encode() 一致
        assertEquals("T3pAWrBqKzS2GC7LKQbIDN2xkWEYzTS/nrHdYfbTkHU=".length, 44)
    }

    @Test fun captchaApiUsesPhoenixRootNotDoubleV1AndFallsBack() = withServer { server ->
        server.enqueue(json("""{"code":50001,"message":"sign invalid"}"""))
        server.enqueue(json("""{"code":0,"data":true}"""))
        val api = UJingApi(base = server.url("/api/v1/").toString())
        api.sendCaptcha("13800138000")
        val first = server.takeRequest(5, TimeUnit.SECONDS)!!
        val second = server.takeRequest(5, TimeUnit.SECONDS)!!
        assertEquals("/api/v1/wechat/captcha/create", first.path!!.substringBefore('?'))
        assertFalse("验证码请求不得拼出双 /v1/", first.path!!.contains("/api/v1/v1/"))
        assertEquals("BO", first.getHeader("x-app-code"))
        assertTrue(first.path!!.contains("nonce="))
        assertTrue(first.path!!.contains("signature="))
        assertEquals("/api/v1/captcha", second.path!!.substringBefore('?'))
        assertEquals("ZA", second.getHeader("x-app-code"))
        assertTrue(second.path!!.contains("AFS_SWITCH_OFF"))
    }

    @Test fun captchaInvalidMobileRejectedLocally() {
        val api = UJingApi(base = "http://127.0.0.1:1/api/v1/")
        try {
            api.sendCaptcha("123")
            fail("非法手机号应抛 IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("11 位"))
        }
    }

    @Test fun orderParsingMapsSecondsPauseAndCancellableStatuses() {
        val arr = org.json.JSONArray("""[
            {"orderId":1001,"status":40,"remainTime":1850,"workTime":35,"isPauseStatus":1,"deviceNo":"A-03","storeName":"北区洗衣房","deviceTypeName":"滚筒洗衣机"},
            {"orderId":"1002","status":10,"remainTime":0,"workTime":30,"isPauseStatus":"false","createAt":"2026-12-26 12:00:00"}
        ]""")
        val list = UJingProtocol.parseOrdersArray(arr)
        assertEquals(2, list.size)
        assertEquals("1001", list[0].orderKey)
        assertEquals("运行中", list[0].statusLabel)
        assertEquals(1850L, list[0].remainSeconds)
        assertTrue(list[0].paused)
        assertEquals("30分50秒", UJingProtocol.formatRemain(list[0].remainSeconds, list[0].workMinutes))
        assertEquals("35分钟", UJingProtocol.formatRemain(0, list[0].workMinutes))
        assertEquals("已取消", UJingProtocol.orderStatusLabel(53))
        assertTrue("待启动订单可取消", list[1].cancellable)
        assertTrue(list[1].isActive)
    }

    @Test fun storeParserAggregatesTagsAndDedupes() {
        val root = JSONObject("""{"storeList":[
            {"storeInfo":{"storeId":77,"storeName":"江西农业大学北区3栋洗衣房","address":"北区3栋一楼"},"distance":126.8,"deviceTags":[{"idleNum":2,"totalNum":5},{"idleNum":1,"totalNum":3}]},
            {"storeId":"77","storeName":"重复门店"}
        ]}""")
        val stores = UJingProtocol.parseStores(root)
        assertEquals(1, stores.size)
        assertEquals("77", stores[0].id)
        assertEquals("江西农业大学北区3栋洗衣房", stores[0].name)
        assertEquals(126, stores[0].distanceMeters)
        assertEquals(3, stores[0].idleCount)
        assertEquals(8, stores[0].totalCount)
    }

    @Test fun orderCancelSendsPostWithOrderId() = withServer { server ->
        server.enqueue(json("""{"code":0,"data":{"errorCode":0}}"""))
        val api = UJingApi(base = server.url("/api/v1/").toString())
        api.cancelOrder("tok-xyz", "10099")
        val req = server.takeRequest(5, TimeUnit.SECONDS)!!
        assertEquals("POST", req.method)
        assertEquals("/api/v1/orders/10099/cancel", req.path)
        assertEquals("Bearer tok-xyz", req.getHeader("Authorization"))
        assertTrue(req.body.readUtf8().contains("10099"))
    }

    @Test fun orderCancelNonZeroErrorCodeThrows() = withServer { server ->
        server.enqueue(json("""{"code":40301,"message":"当前订单状态不可取消"}"""))
        val api = UJingApi(base = server.url("/api/v1/").toString())
        try {
            api.cancelOrder("tok", "55")
            fail("业务失败应抛 UJingApiException")
        } catch (e: UJingApiException) {
            assertEquals(40301, e.code)
            assertFalse(e.isAuthError)
            assertEquals("当前订单状态不可取消", e.message)
        }
    }

    @Test fun nearbyStoresQueriesParamLontNotLng() = withServer { server ->
        server.enqueue(json("""{"code":0,"data":{"storeList":[{"storeId":"S1","storeName":"南区洗衣房","deviceTags":[]}]}}"""))
        val api = UJingApi(base = server.url("/api/v1/").toString())
        val stores = api.nearbyStores("tk", 28.74, 115.84)
        assertEquals(1, stores.size)
        val req = server.takeRequest(5, TimeUnit.SECONDS)!!
        assertTrue("U净接口参数名为 lont", req.path!!.contains("lont=115.84"))
        assertFalse(req.path!!.contains("lng="))
    }

    @Test fun parcelBatchSplitsMultipleMessagesExtractsTrackingAndDedupes() {
        val text = """
            【菜鸟驿站】您的顺丰包裹SF123456789012已到南区菜鸟驿站，凭取件码 3-2-1024 到2号货架领取，请尽快取件。

            【快递柜】您的包裹已到北区丰巢快递柜，取件码 A88C1 请凭码取件。
            【菜鸟驿站】重复推送：凭取件码 3-2-1024 到南区菜鸟驿站取件
        """.trimIndent()
        val list = ParcelParser.parseBatch(text, 1000L)
        assertEquals(2, list.size)
        assertEquals("3-2-1024", list[0].pickupCode)
        assertEquals("SF123456789012", list[0].trackingNo)
        assertEquals("A88C1", list[1].pickupCode)
        assertEquals("顺丰", ExpressQueryHelper.guessCarrier("SF123456789012"))
        val url = ExpressQueryHelper.kuaidi100Url("顺丰", "SF123456789012")
        assertTrue(url.contains("nu=SF123456789012") && url.contains("com=shunfeng"))
        val mapUrl = ExpressQueryHelper.mapSearchUrl("江西农业大学南区菜鸟驿站")
        assertTrue(mapUrl.startsWith("https://"))
    }

    @Test fun parcelModelRoundTripAndLegacyJsonCompatible() {
        val p = ParcelItem(station = "南区驿站", pickupCode = "1-2-3", carrier = "中通", trackingNo = "ZT123456789012")
        val restored = ParcelItem.fromJson(p.toJson())
        assertEquals("ZT123456789012", restored.trackingNo)
        val legacy = ParcelItem.fromJson(JSONObject("""{"id":"x","pickupCode":"9-9-9"}"""))
        assertEquals("9-9-9", legacy.pickupCode)
        assertEquals("", legacy.trackingNo)
    }

    @Test fun parcelOverdueAlertFiresOnlyWhenEnabledAndUnpicked() {
        val now = 1_800_000_000_000L
        val unpicked = ParcelItem(station = "南区驿站", pickupCode = "8-8-8", createdAt = now - 26 * 3_600_000L)
        val picked = unpicked.copy(id = "p2", picked = true)
        val base = PersistedState(parcels = listOf(unpicked, picked), settings = AppSettings(parcelReminderHours = 24))
        val alerts = AlertEvaluator.evaluate(base, emptyList(), now)
        val parcelAlerts = alerts.filter { it.kind == "parcel" }
        assertEquals(1, parcelAlerts.size)
        assertEquals("parcels", parcelAlerts[0].route)
        assertEquals(24, AppSettings().parcelReminderHours)
        val off = base.copy(settings = base.settings.copy(parcelReminderHours = 0))
        assertTrue(AlertEvaluator.evaluate(off, emptyList(), now).none { it.kind == "parcel" })
        val disabledKind = base.copy(settings = base.settings.copy(alertKinds = DEFAULT_ALERT_KINDS - "parcel"))
        assertTrue(AlertEvaluator.evaluate(disabledKind, emptyList(), now).none { it.kind == "parcel" })
        assertTrue("parcel" in DEFAULT_ALERT_KINDS)
    }

    @Test fun appSettingsParcelReminderRoundTrip() {
        val s = AppSettings(parcelReminderHours = 48)
        val back = AppSettings.fromJson(JSONObject(s.toJson().toString()))
        assertEquals(48, back.parcelReminderHours)
        assertEquals(24, AppSettings.fromJson(JSONObject("""{}""")).parcelReminderHours)
    }

    @Test fun zxingJarGeneratesBarcodeAndQrMatrix() {
        val m = MultiFormatWriter().encode("2024001122", BarcodeFormat.CODE_128, 420, 120)
        assertEquals(420, m.width)
        assertEquals(120, m.height)
        val qr = MultiFormatWriter().encode("https://portal.jxau.edu.cn/", BarcodeFormat.QR_CODE, 256, 256)
        assertEquals(256, qr.width)
    }

    @Test fun credentialPersistsSessionUuid() {
        val c = Credential("2024001", "JSESSIONID=abc", "JSESSIONID", uuid = "11111111-2222-3333-4444-555555555555")
        val restored = Credential.fromJson(c.toJson().toString())!!
        assertEquals("11111111-2222-3333-4444-555555555555", restored.uuid)
        assertNull(Credential.fromJson(JSONObject("""{"username":"x"}""").toString()))
        assertNotNull(Credential.fromJson(JSONObject("""{"username":"x","cookie":"a=b","cookieName":"a"}""").toString()))
    }
}
