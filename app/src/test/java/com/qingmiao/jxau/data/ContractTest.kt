package com.qingmiao.jxau.data

import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * MockWebServer 接口契约测试：不访问真实上游，验证请求路径、参数编码、Header 与错误映射，
 * 防止上游字段或返回码变动时静默出错。
 */
class ContractTest {

    private fun <T> withServer(block: suspend (MockWebServer) -> T): T {
        val server = MockWebServer()
        server.start()
        try {
            return runBlocking { block(server) }
        } finally {
            server.shutdown()
        }
    }

    private fun json(body: String, code: Int = 200): MockResponse =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json; charset=utf-8").setBody(body)

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun RecordedRequest.queryParam(name: String): String? =
        "http://localhost${this.path}".toHttpUrl().queryParameter(name)

    private fun RecordedRequest.bodyUtf8(): String = body.readUtf8()

    // ---------------- 智慧能源（电费）契约 ----------------

    @Test
    fun energyBind_sendsExpectedGetQueryAndParsesUserAndRooms() = withServer { server ->
        server.enqueue(json("""{"id":4321,"userName":"张三"}"""))
        server.enqueue(json("""[{"roomId":"r-01","fullName":"北区1栋 101","roomName":"101"},{"roomId":"r-02","roomName":"102"}]"""))

        val api = JxauEnergyApi(server.url("/wechat/wx").toString().trimEnd('/'))
        val (user, rooms) = api.bind("13800138000")

        assertEquals(4321, user.userId)
        assertEquals("张三", user.name)
        assertEquals("13800138000", user.phone)
        assertEquals(2, rooms.size)
        assertEquals("r-01", rooms[0].roomId)
        assertEquals("北区1栋 101", rooms[0].fullName)
        assertEquals("102", rooms[1].fullName)

        val r1 = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("GET", r1.method)
        assertEquals("/wechat/wx/getWechatUserByPass", r1.path?.substringBefore('?'))
        assertEquals("13800138000", r1.queryParam("phone"))
        assertEquals("x", r1.queryParam("password"))
        assertTrue(r1.getHeader("User-Agent").orEmpty().contains("Mozilla"))

        val r2 = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("GET", r2.method)
        assertEquals("/wechat/wx/findUserRoomList", r2.path?.substringBefore('?'))
        assertEquals("4321", r2.queryParam("userId"))
    }

    @Test
    fun energyBind_rejectsInvalidPhoneBeforeNetwork_andMapsHttpErrorsWithoutLeakingPhone() = withServer { server ->
        val api = JxauEnergyApi(server.url("/wechat/wx").toString())
        val badPhone = runCatching { api.bind("123") }.exceptionOrNull()
        assertNotNull(badPhone)
        assertEquals(0, server.requestCount)

        server.enqueue(MockResponse().setResponseCode(302).addHeader("Location", "https://evil.example.com/"))
        val redirectErr = runCatching { api.bind("13800138000") }.exceptionOrNull()
        assertEquals("电费接口地址已变化", redirectErr?.message)
        assertEquals(1, server.requestCount)

        server.enqueue(MockResponse().setResponseCode(500).setBody("boom"))
        val httpErr = runCatching { api.bind("13800138000") }.exceptionOrNull()
        assertEquals("智慧能源平台返回 HTTP 500", httpErr?.message)
        assertFalse(httpErr!!.message.orEmpty().contains("13800138000"))
    }

    @Test
    fun energyBind_mapsUnregisteredMissingIdAndEmptyRooms() = withServer { server ->
        val api = JxauEnergyApi(server.url("/wechat/wx").toString())
        server.enqueue(json("  "))
        assertTrue(runCatching { api.bind("13800138000") }.exceptionOrNull()!!.message!!.contains("未在江农智慧能源平台登记"))

        server.enqueue(json("""{"id":0}"""))
        assertEquals("平台未返回用户 ID", runCatching { api.bind("13800138000") }.exceptionOrNull()!!.message)

        server.enqueue(json("""{"id":9}"""))
        server.enqueue(json("[]"))
        assertTrue(runCatching { api.bind("13800138000") }.exceptionOrNull()!!.message!!.contains("尚未绑定房间"))
    }

    @Test
    fun energySummary_readsBalanceAndMonthAndToleratesMonthEndpointFailure() = withServer { server ->
        server.enqueue(json("""{"roomName":"北1-101","userBalance":35.6,"remainEletricCapacity":42.5,"payEnable":1}"""))
        server.enqueue(json("""{"costObj":[{"consumeTotal":12.3,"costTotal":6.15,"costTime":"2026-12"}]}"""))

        val api = JxauEnergyApi(server.url("/wechat/wx").toString())
        val room = EnergyRoom("r 1", "北区1栋101", "101")
        val s = api.summary(room, 4321, costType = 2)
        assertEquals("北1-101", s.roomName)
        assertEquals(35.6, s.balanceYuan, 0.0001)
        assertEquals(42.5, s.capacityKwh, 0.0001)
        assertEquals(12.3, s.monthKwh, 0.0001)
        assertEquals(6.15, s.monthCost, 0.0001)
        assertEquals("2026-12", s.monthLabel)
        assertEquals(2, s.costType)
        assertTrue(s.payEnabled)

        server.takeRequest(2, TimeUnit.SECONDS)
        val monthReq = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/wechat/wx/wechatData/getMonthValue", monthReq.path?.substringBefore('?'))
        assertEquals("r 1", monthReq.queryParam("roomId"))
        assertEquals("4321", monthReq.queryParam("userId"))
        assertEquals("2", monthReq.queryParam("costType"))

        server.enqueue(json("""{"userBalance":3.2,"payEnable":0}"""))
        server.enqueue(MockResponse().setResponseCode(502).setBody("bad gateway"))
        val degraded = api.summary(room, 4321)
        assertEquals(3.2, degraded.balanceYuan, 0.0001)
        assertEquals(0.0, degraded.monthKwh, 0.0001)
        assertFalse(degraded.payEnabled)

        server.enqueue(json("""{"roomName":"北1-101"}"""))
        val missing = runCatching { api.summary(room, 4321) }.exceptionOrNull()
        assertEquals("平台未返回余额，请核对房间或重新绑定", missing?.message)

        val before = server.requestCount
        assertTrue(runCatching { api.summary(room, 4321, costType = 9) }.isFailure)
        assertEquals(before, server.requestCount)
    }

    // ---------------- 更新清单与下载契约 ----------------

    @Test
    fun updateCheck_rejectsNonHttpsAndLoopbackUnlessExplicitlyAllowed() = withServer { server ->
        val client = OkHttpClient()
        val plain = runCatching {
            UpdateDownloader.fetchManifest(client, "http://example.com/release.json", allowLoopbackHttp = true)
        }.exceptionOrNull()
        assertEquals("更新地址必须使用 HTTPS", plain?.message)

        val loopback = runCatching {
            UpdateDownloader.fetchManifest(client, server.url("/latest").toString(), allowLoopbackHttp = false)
        }.exceptionOrNull()
        assertEquals("更新地址必须使用 HTTPS", loopback?.message)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun updateCheck_fetchesJsonWithExpectedHeadersOverLoopback() = withServer { server ->
        val apk = "fake-apk-bytes".toByteArray()
        val digest = sha256(apk)
        val releaseJson = JSONObject()
            .put("tag_name", "v2.7.0")
            .put("published_at", "2026-12-26T12:00:00Z")
            .put("body", "## 更新\n- 空教室周次校验")
            .put(
                "assets",
                JSONArray().put(
                    JSONObject()
                        .put("name", "jiangnong-helper-v2.7.0.apk")
                        .put("browser_download_url", "https://github.com/2159166257/jxau-helper/releases/download/v2.7.0/jiangnong-helper-v2.7.0.apk")
                        .put("size", apk.size)
                        .put("digest", "sha256:$digest")
                )
            )
            .toString()
        server.enqueue(json(releaseJson))
        val client = OkHttpClient()
        val m = UpdateDownloader.fetchManifest(
            client,
            server.url("/repos/2159166257/jxau-helper/releases/latest").toString(),
            "JiangnongHelper/2.7.0",
            allowLoopbackHttp = true,
        )
        assertEquals("2.7.0", m.versionName)
        assertEquals(digest, m.sha256)
        assertEquals(apk.size.toLong(), m.size)
        assertTrue(m.notes.contains("- 空教室周次校验"))
        assertTrue(isUpdateNewer(m, 16, "2.6.0"))
        assertFalse(isUpdateNewer(m, 17, "2.7.0"))

        val req = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("GET", req.method)
        assertEquals("JiangnongHelper/2.7.0", req.getHeader("User-Agent"))
        assertTrue(req.getHeader("Accept").orEmpty().contains("application/json"))

        server.enqueue(MockResponse().setResponseCode(404).setBody("Not Found"))
        val e404 = runCatching {
            UpdateDownloader.fetchManifest(client, server.url("/404").toString(), allowLoopbackHttp = true)
        }.exceptionOrNull()
        assertEquals("更新服务器返回 HTTP 404", e404?.message)

        server.enqueue(json("<html>rate limit</html>"))
        val badJson = runCatching {
            UpdateDownloader.fetchManifest(client, server.url("/html").toString(), allowLoopbackHttp = true)
        }.exceptionOrNull()
        assertEquals("更新清单不是有效的 JSON", badJson?.message)
    }

    @Test
    fun updateDownload_verifiesSha256CleansOldApksAndDeletesCorruptedFiles() = withServer { server ->
        val tmp: File = Files.createTempDirectory("jxau-update-test").toFile()
        try {
            val stale = File(tmp, "jiangnong-helper-2.6.0.apk").apply { writeText("old") }
            val keep = File(tmp, "notes.txt").apply { writeText("keep me") }
            val payload = ByteArray(200_000) { (it % 251).toByte() }
            val goodHash = sha256(payload)
            val m = UpdateManifest(
                versionCode = 17,
                versionName = "2.7.0",
                url = server.url("/jiangnong-helper-v2.7.0.apk").toString(),
                size = payload.size.toLong(),
                sha256 = goodHash,
                notes = listOf("ok"),
            )

            server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(payload)))
            val client = OkHttpClient()
            val progress = mutableListOf<Int>()
            val out = UpdateDownloader.downloadToFile(client, m, tmp, allowLoopbackHttp = true) { progress += it }
            assertTrue(out.exists())
            assertEquals("jiangnong-helper-2.7.0.apk", out.name)
            assertTrue(payload.contentEquals(out.readBytes()))
            assertFalse(stale.exists())
            assertTrue(keep.exists())
            assertEquals(100, progress.last())

            val bad = m.copy(sha256 = "0".repeat(64))
            server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(payload)))
            val err = runCatching {
                UpdateDownloader.downloadToFile(client, bad, tmp, allowLoopbackHttp = true) {}
            }.exceptionOrNull()
            assertEquals("安装包 SHA-256 校验失败，已删除下载文件", err?.message)
            assertFalse(out.exists())

            val nonHttps = m.copy(url = "http://example.com/a.apk")
            val urlErr = runCatching {
                UpdateDownloader.downloadToFile(client, nonHttps, tmp, allowLoopbackHttp = true) {}
            }.exceptionOrNull()
            assertEquals("更新下载地址必须使用 HTTPS", urlErr?.message)

            server.enqueue(MockResponse().setResponseCode(404).setBody("gone"))
            val e404 = runCatching {
                UpdateDownloader.downloadToFile(client, m, tmp, allowLoopbackHttp = true) {}
            }.exceptionOrNull()
            assertEquals("下载失败：HTTP 404", e404?.message)
            assertTrue(tmp.listFiles()!!.none { it.extension == "apk" })

            // 清单声明大小与实际不符时拒绝安装
            server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(payload)))
            val sizeErr = runCatching {
                UpdateDownloader.downloadToFile(client, m.copy(size = payload.size.toLong() + 1), tmp, allowLoopbackHttp = true) {}
            }.exceptionOrNull()
            assertEquals("安装包大小与更新清单不一致，已删除下载文件", sizeErr?.message)
            assertTrue(tmp.listFiles()!!.none { it.extension == "apk" })

            // 与生产客户端一致禁用自动跟随重定向；重定向到明文 HTTP 必须被拒绝，且不会写出 APK
            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "http://example.com/evil.apk"))
            val redirectErr = runCatching {
                UpdateDownloader.downloadToFile(
                    OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).build(),
                    m, tmp, allowLoopbackHttp = true,
                ) {}
            }.exceptionOrNull()
            assertEquals("更新下载地址必须使用 HTTPS", redirectErr?.message)
            assertTrue(tmp.listFiles()!!.none { it.extension == "apk" })
        } finally {
            tmp.deleteRecursively()
        }
    }

    // ---------------- 教室课表接口契约 ----------------

    @Test
    fun classroomFetch_usesUuidInPathAndIncludesEmptyLeafRoomsAndDetectsHtmlLoginPage() {
        val uuid = "12345678-1234-1234-1234-123456789012"
        val server = MockWebServer()
        server.start()
        try {
            val seenForm = java.util.Collections.synchronizedList(mutableListOf<String>())
            server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
                override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    val body = request.bodyUtf8()
                    seenForm.add("${request.method} $path?${if (body.isNotBlank()) body else request.requestUrl?.encodedQuery.orEmpty()}")
                    return when {
                        path.endsWith("SystemService/GetSystemXueqi") ->
                            json("""{"Result":true,"Data":[{"DqXq":"20261","DqXqqc":"2026-2027学年第一学期","SkZhou":18}]}""")
                        path.contains("GetClassroomTree") && body.contains("parentid=treeroot") ->
                            json("""[{"id":"2","nodeType":null,"name":null,"hasleaves":false,"children":null,"iconCls":null,"leaf":false,"text":"二教"},{"id":"10","nodeType":null,"name":null,"hasleaves":false,"children":null,"iconCls":null,"leaf":false,"text":"博学楼"}]""")
                        path.contains("GetClassroomTree") && body.contains("parentid=2") ->
                            json("""[{"id":"85","nodeType":"async","children":null,"leaf":true,"text":"2-101（南楼）"},{"id":"86","nodeType":"async","children":null,"leaf":true,"text":"2-102（南楼）"}]""")
                        path.contains("GetClassroomTree") && body.contains("parentid=10") ->
                            json("""[{"id":"685","nodeType":"async","children":null,"leaf":true,"text":"博学楼基础实验室1(401)-右"}]""")
                        path.contains("GetkebiaoInfoBySkdd") && body.contains("skdd=2-101") || (path.contains("GetkebiaoInfoBySkdd") && body.contains("%E5%8D%97%E6%A5%BC")) ->
                            if (java.net.URLDecoder.decode(body, "UTF-8").contains("skdd=2-101（南楼）")) {
                                json("""{"Result":true,"totalCount":0,"Data":[{"Skdd":"2-101（南楼）","XingQi":"1.星期一","Sjd":"02","SjdText":"星期一 上午 3-4节","Jieci":"上午 3-4节","SkZhou":"8-11"}]}""")
                            } else {
                                json("""{"Result":true,"totalCount":0,"Data":[]}""")
                            }
                        path.contains("GetkebiaoInfoBySkdd") ->
                            json("""{"Result":true,"totalCount":0,"Data":[]}""")
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            val api = ClassroomApi(server.url("/").toString().trimEnd('/'))
            val result = runCatching { kotlinx.coroutines.runBlocking { api.fetchRoomSlots(uuid, "ASP.NET_SessionId=abc123", "20261") } }.getOrThrow()

            assertEquals("20261", result.term)
            assertTrue(result.treeNodes.contains("2-101（南楼）"))
            assertTrue(result.treeNodes.contains("博学楼基础实验室1(401)-右"))
            assertEquals("二教", result.roomBuildings["2-101（南楼）"])
            assertEquals("博学楼", result.roomBuildings["博学楼基础实验室1(401)-右"])
            assertEquals(setOf("二教", "博学楼"), result.buildings.toSet())
            assertTrue(result.roomSlots.containsKey("2-102（南楼）"))
            assertTrue(result.roomSlots.getValue("2-102（南楼）").isEmpty())
            assertEquals(3, result.roomSlots.size)
            assertEquals(ClassroomSlot(1, 3, 4, setOf(8, 9, 10, 11)), result.roomSlots.getValue("2-101（南楼）").single())

            assertTrue("skdd 必须使用叶子 text 而非 id 或楼栋名: $seenForm", seenForm.none { it.contains("skdd=85") || it.contains("skdd=%E4%BA%8C%E6%95%99") })
            assertTrue(seenForm.filter { it.contains("GetkebiaoInfoBySkdd") }.all { it.contains("xq=20261") && it.contains("/$uuid?") })

            val emptyLeafEval = ClassroomLogic.evaluate(result.roomSlots, result.treeNodes, day = 2, start = 3, end = 4, targetWeeks = setOf(9), selectedBuildings = setOf("二教"), roomBuildings = result.roomBuildings)
            assertEquals(2, emptyLeafEval.checked)
            assertEquals(setOf("2-101（南楼）", "2-102（南楼）"), emptyLeafEval.rooms.filterNot { it.occupied }.map { it.name }.toSet())

            withServer { s2 ->
                val api2 = ClassroomApi(s2.url("/").toString().trimEnd('/'))
                s2.enqueue(json("""<html><body>UserLogin 登录</body></html>"""))
                val expired = runCatching { kotlinx.coroutines.runBlocking { api2.classroomTree(uuid, "ASP.NET_SessionId=abc123") } }.exceptionOrNull()
                assertTrue(expired is ClassroomSessionException)

                s2.enqueue(json("""<html><body>Forbidden no permission</body></html>"""))
                val forbidden = runCatching { kotlinx.coroutines.runBlocking { api2.classroomTree(uuid, "ASP.NET_SessionId=abc123") } }.exceptionOrNull()
                assertEquals("教务接口返回网页而非数据（缺少参数或无权限）", forbidden?.message)
            }
        } finally {
            server.shutdown()
        }
    }
}
