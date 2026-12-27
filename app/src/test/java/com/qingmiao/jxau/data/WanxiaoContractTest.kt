package com.qingmiao.jxau.data

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.URLDecoder

class WanxiaoContractTest {

    private fun <T> withServer(block: (MockWebServer) -> T): T {
        val server = MockWebServer()
        server.start()
        try {
            return block(server)
        } finally {
            server.shutdown()
        }
    }

    private fun envelope(body: JSONObject): String = JSONObject()
        .put("code_", 0).put("result_", "true").put("message_", "获取成功！").put("body", body.toString()).toString()

    private fun api(server: MockWebServer): WanxiaoPowerApi = WanxiaoPowerApi(
        endpoint = server.url("/smartWaterAndElectricityService/SWAEEncryptServlet").toString(),
        now = { 1700000000001L },
        randomStr = { "ABCDEFGHIJ" },
    )

    private fun form(raw: String): Map<String, String> =
        raw.split("&").associate { p ->
            val i = p.indexOf('=')
            URLDecoder.decode(p.substring(0, i), "UTF-8") to URLDecoder.decode(p.substring(i + 1), "UTF-8")
        }

    // ---- 密钥派生与 AES ----

    @Test
    fun deriveKey_matchesH5Rule_forOddAndEvenDigitSums() {
        // 1700000000001 逐位累加最终 n=1（奇数，取时间戳前 6 位）
        assertEquals("170000ABCDEFGHIJ", WanxiaoPowerApi.deriveKey("1700000000001", "ABCDEFGHIJ"))
        // 1766800000003 最终 n=3（奇数，取前 6 位）
        assertEquals("176680XYZ1234567", WanxiaoPowerApi.deriveKey("1766800000003", "XYZ1234567"))
        // 1766800000005 最终 n=5（奇数，取前 6 位）
        assertEquals("1766800123456789", WanxiaoPowerApi.deriveKey("1766800000005", "0123456789"))
        // 1700000000000 最终 n=0（偶数，取时间戳后 6 位）
        assertEquals("000000ABCDEFGHIJ", WanxiaoPowerApi.deriveKey("1700000000000", "ABCDEFGHIJ"))
        assertEquals(16, WanxiaoPowerApi.deriveKey("1766800000005", "0123456789").length)
    }

    @Test
    fun deriveKey_returns16AsciiCharsForDefaultRandom() {
        val key = WanxiaoPowerApi.deriveKey("1766800000003", WanxiaoPowerApi.defaultRandomStr())
        assertEquals(16, key.length)
        assertTrue(key.all { it.code < 128 })
        assertEquals(10, WanxiaoPowerApi.defaultRandomStr().length)
    }

    @Test
    fun encrypt_decrypt_roundTripWithDerivedKey() {
        val key = WanxiaoPowerApi.deriveKey("1766800000003", "XYZ1234567")
        val plain = "{\"param\":\"{\\\"cmd\\\":\\\"getbindroom\\\"}\",\"customercode\":\"284\",\"method\":\"getbindroom\",\"command\":\"JBSWaterElecService\"}"
        val enc = WanxiaoPowerApi.encrypt(plain, key)
        assertTrue(enc.isNotBlank())
        assertEquals(plain, WanxiaoPowerApi.decrypt(enc, key))
    }

    @Test
    fun encrypt_matchesJavaAesEcbReferenceVector() {
        val plain = "{\"param\":\"{\\\"cmd\\\":\\\"getbindroom\\\"}\",\"customercode\":\"284\",\"method\":\"getbindroom\",\"command\":\"JBSWaterElecService\"}"
        val expected = "YO2IXm3zODnFogSfI6BS2OGPcQF37TJbl56/wI8m9o8vHSSXq6+EsXc0K59a3oSTp/o+8dzlNLPK9iovytcTsjUSzTP77TnrC+N2mj1zXpAhO7SpRO587COoVl8ixbyoX9C2CajiwGUGovcI3Vpz8QvZz5mmQeC/R6jVqJCIQ7M="
        assertEquals(expected, WanxiaoPowerApi.encrypt(plain, "170000ABCDEFGHIJ"))
    }

    // ---- 请求报文结构 ----

    @Test
    fun boundRooms_sendsEncryptedFormWithDerivedKeyAndParsesTopLevelRoom() = withServer { server ->
        server.enqueue(MockResponse().setResponseCode(200).setBody(envelope(JSONObject()
            .put("existflag", 1)
            .put("roomfullname", "南区 3 栋 401")
            .put("roomverify", "VERIFY-401")
            .put("detaillist", org.json.JSONArray().put(JSONObject().put("businesstype", "0").put("odd", "12.5").put("use", "3.2"))))))
        val rooms = api(server).boundRooms("20240101")
        assertEquals(1, rooms.size)
        assertEquals("南区 3 栋 401", rooms[0].name)
        assertEquals("VERIFY-401", rooms[0].verify)
        assertEquals(12.5, rooms[0].odd, 0.001)
        assertEquals(3.2, rooms[0].used, 0.001)

        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/smartWaterAndElectricityService/SWAEEncryptServlet", req.path)
        assertTrue(req.getHeader("Content-Type")!!.startsWith("application/x-www-form-urlencoded"))
        val f = form(req.body.readUtf8())
        assertEquals(setOf("jmData", "randomStr", "timestamp", "method"), f.keys)
        assertEquals("ABCDEFGHIJ", f["randomStr"])
        assertEquals("1700000000001", f["timestamp"])
        assertEquals("getbindroom", f["method"])
        val key = WanxiaoPowerApi.deriveKey(f["timestamp"]!!, f["randomStr"]!!)
        val plain = JSONObject(WanxiaoPowerApi.decrypt(f["jmData"]!!, key))
        assertEquals("284", plain.getString("customercode"))
        assertEquals("getbindroom", plain.getString("method"))
        assertEquals("JBSWaterElecService", plain.getString("command"))
        val param = JSONObject(plain.getString("param"))
        assertEquals("getbindroom", param.getString("cmd"))
        assertEquals("20240101", param.getString("account"))
    }

    @Test
    fun boundRooms_parsesRoomListAndDecryptsEncryptedResponse() = withServer { server ->
        val inner = JSONObject()
            .put("existflag", 2)
            .put("roomlist", org.json.JSONArray()
                .put(JSONObject().put("roomfullname", "东区 1 栋 101").put("roomverify", "V-101").put("detaillist", org.json.JSONArray().put(JSONObject().put("businesstype", "1").put("odd", "1.0")).put(JSONObject().put("businesstype", "0").put("odd", "22.25").put("use", "1.5"))))
                .put(JSONObject().put("roomfullname", "东区 1 栋 102").put("roomverify", "V-102").put("detaillist", org.json.JSONArray().put(JSONObject().put("businesstype", "0").put("odd", "5.0")))))
        val respTs = "1700000000002"
        val respRnd = "RESP123456"
        val cipher = WanxiaoPowerApi.encrypt(envelope(inner), WanxiaoPowerApi.deriveKey(respTs, respRnd))
        server.enqueue(MockResponse().setResponseCode(200).setBody(JSONObject().put("jmData", cipher).put("timestamp", respTs).put("randomStr", respRnd).toString()))
        val rooms = api(server).boundRooms("20240101")
        assertEquals(listOf("V-101", "V-102"), rooms.map { it.verify })
        // 优先选电表业务（businesstype=0），而不是 detaillist[0] 的水表
        assertEquals(22.25, rooms[0].odd, 0.001)
        assertEquals("0", rooms[0].businessType)
        assertEquals(5.0, rooms[1].odd, 0.001)
    }

    // ---- 表计解析 ----

    @Test
    fun meter_readsAllMetersWithElectricPrimaryAndWeekUsage() = withServer { server ->
        val week = org.json.JSONArray()
            .put(JSONObject().put("date", "2026-12-25").put("weekday", "周五").put("use", "1.2"))
            .put(JSONObject().put("date", "2026-12-26").put("weekday", "周六").put("use", 2.4))
        val mods = org.json.JSONArray()
            .put(JSONObject().put("accode", "51201").put("devicename", "冷水表").put("odd", "9.9").put("todayuse", "0.1").put("weekuselist", org.json.JSONArray()))
            .put(JSONObject().put("accode", "51101").put("devicename", "联机电 DDS1351").put("mac", "AA:BB").put("odd", "18.75").put("todayuse", "2.05").put("weekuselist", week))
            .put(JSONObject().put("accode", "51102").put("devicename", "电-2 路").put("mac", "CC:DD").put("odd", "6.5").put("todayuse", "0.5").put("weekuselist", org.json.JSONArray()))
        server.enqueue(MockResponse().setResponseCode(200).setBody(envelope(JSONObject()
            .put("roomfullname", "南区 3 栋 401").put("roomverify", "VERIFY-401").put("modlist", mods))))
        val m = api(server).meter("20240101", WanxiaoRoom("南区 3 栋 401", "VERIFY-401", 0.0, 0.0, "0"))
        assertEquals("联机电 DDS1351", m.deviceName)
        assertEquals(18.75, m.remainingKwh, 0.001)
        assertEquals(2.05, m.todayUse, 0.001)
        assertEquals(listOf("联机电 DDS1351", "电-2 路", "冷水表"), m.meters.map { it.name })
        assertEquals(2, m.weekUse.size)
        assertEquals("2026-12-25", m.weekUse[0].day)
        assertEquals(1.2, m.weekUse[0].kwh, 0.001)
        assertEquals(2.4, m.weekUse[1].kwh, 0.001)
        val req = server.takeRequest()
        val f = form(req.body.readUtf8())
        val param = JSONObject(JSONObject(WanxiaoPowerApi.decrypt(f["jmData"]!!, WanxiaoPowerApi.deriveKey(f["timestamp"]!!, f["randomStr"]!!))).getString("param"))
        assertEquals("h5_getstuindexpage", param.getString("cmd"))
        assertEquals("VERIFY-401", param.getString("roomverify"))
        assertEquals("h5_getstuindexpage", f["method"])
    }

    // ---- 错误降级 ----

    @Test
    fun error_9004CircuitBreaker_isReadable() = withServer { server ->
        server.enqueue(MockResponse().setResponseCode(200).setBody(envelope(JSONObject().put("result_", false).put("code_", 9004).put("message", "调用接口失败").put("exception_", "circuit breaker open"))))
        try {
            api(server).boundRooms("20240101")
            fail("应当抛出异常")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("繁忙"))
        }
    }

    @Test
    fun error_8099And8003AndAccountMissing_areReadable() = withServer { server ->
        server.enqueue(MockResponse().setResponseCode(200).setBody(envelope(JSONObject().put("result_", false).put("code_", 8099).put("message", "调用接口失败").put("exception_", "调用接口失败,body格式错误"))))
        server.enqueue(MockResponse().setResponseCode(200).setBody(envelope(JSONObject().put("result_", false).put("code_", 8003).put("message", "命令验证失败!"))))
        server.enqueue(MockResponse().setResponseCode(200).setBody(envelope(JSONObject().put("result", "-20003").put("message", "参数异常：account不存在").put("ver", 3))))
        val a = api(server)
        assertEquals("完美校园服务返回异常（8099），请稍后重试", runCatching { a.boundRooms("20240101") }.exceptionOrNull()!!.message)
        assertEquals("完美校园接口校验失败（8003），请稍后重试", runCatching { a.boundRooms("20240101") }.exceptionOrNull()!!.message)
        assertTrue(runCatching { a.boundRooms("20240101") }.exceptionOrNull()!!.message!!.contains("未找到该学号"))
    }

    @Test
    fun error_blankBodyOrBadCipher_neverThrowsRawCryptoException() = withServer { server ->
        server.enqueue(MockResponse().setResponseCode(200).setBody(JSONObject().put("jmData", "not-base64!!").put("timestamp", "1").put("randomStr", "x").toString()))
        val e = runCatching { api(server).boundRooms("20240101") }.exceptionOrNull()
        assertTrue(e is IllegalStateException)
        assertTrue(e!!.message!!.contains("解密失败") || e.message!!.contains("格式异常"))
    }

    @Test
    fun boundRooms_notBound_returnsEmptyList() = withServer { server ->
        server.enqueue(MockResponse().setResponseCode(200).setBody(envelope(JSONObject().put("existflag", 0).put("roomlist", org.json.JSONArray()))))
        assertTrue(api(server).boundRooms("20240101").isEmpty())
    }

    @Test
    fun meter_missingModlist_throwsReadableError() = withServer { server ->
        server.enqueue(MockResponse().setResponseCode(200).setBody(envelope(JSONObject().put("roomfullname", "A"))))
        val e = runCatching { api(server).meter("20240101", WanxiaoRoom("A", "V", 0.0, 0.0, "0")) }.exceptionOrNull()
        assertTrue(e!!.message!!.contains("未返回电表"))
    }
}
