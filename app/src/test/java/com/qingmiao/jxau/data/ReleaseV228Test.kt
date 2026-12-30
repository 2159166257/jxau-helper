package com.qingmiao.jxau.data

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * v2.28.0 首次登录容错与自动更新回归：
 * 1) 首次登录 query 失败或参数绑定异常时自动改用 form 重试；302 重定向不重复 POST；明确密码错误不重试；
 * 2) 网络异常提示明确指引校园网 / WebVPN；
 * 3) 更新包下载手动跟随 3xx 且逐跳强制 HTTPS；GitHub Release digest 解析仍可用；
 * 4) 全局更新弹窗状态默认关闭。
 */
class ReleaseV228Test {

    private fun json(body: String) = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json; charset=utf-8")
        .setBody(body)

    private fun html(body: String) = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "text/html; charset=utf-8")
        .setBody(body)

    @Test
    fun login_queryBindingFailureRetriesWithFormAndSucceeds() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            val posts = java.util.Collections.synchronizedList(mutableListOf<String>())
            val uuid = "12345678-1234-1234-1234-123456789012"
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    return when {
                        request.method == "GET" && path.endsWith("/User/Login") -> {
                            val r = MockResponse().setResponseCode(200).setBody("<html>login</html>")
                            r.addHeader("Set-Cookie", "ASP.NET_SessionId=pre1; path=/")
                            r
                        }
                        request.method == "POST" && path.endsWith("/User/UserLoginForCline") -> {
                            posts.add(request.requestUrl.toString() + "|" + request.body.readUtf8())
                            if (posts.size == 1) {
                                // 典型绑定异常：Message 为字符串 "null"
                                json("""{"success":false,"Message":"null"}""")
                            } else {
                                val r = MockResponse().setResponseCode(302)
                                    .setHeader("Location", "/Main/Index/$uuid")
                                r.addHeader("Set-Cookie", "ASP.NET_SessionId=s2; path=/")
                                r
                            }
                        }
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            val api = JxauApi(baseOverride = server.url("/").toString().trimEnd('/'))
            val result = api.login("20231234", "pass123")
            assertEquals(uuid, result.uuid)
            assertTrue(result.cookie.contains("ASP.NET_SessionId=s2"))
            assertEquals(2, posts.size)
            assertTrue(posts[0].contains("username=20231234"))
            assertTrue("第二次应使用 form 表单提交: ${posts[1]}", posts[1].contains("username=20231234") && posts[1].contains("password=pass123"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun login_direct302RedirectIsNotRetriedTwice() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            val uuid = "87654321-4321-4321-4321-210987654321"
            val posts = AtomicInteger(0)
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    return when {
                        request.method == "GET" && path.endsWith("/User/Login") -> html("<html>login</html>")
                        request.method == "POST" && path.endsWith("/User/UserLoginForCline") -> {
                            posts.incrementAndGet()
                            val r = MockResponse().setResponseCode(302).setHeader("Location", "/Main/Index/$uuid")
                            r.addHeader("Set-Cookie", "ASP.NET_SessionId=ok; path=/")
                            r
                        }
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            val api = JxauApi(baseOverride = server.url("/").toString().trimEnd('/'))
            val result = api.login("20231234", "pass123")
            assertEquals(uuid, result.uuid)
            assertTrue(result.cookie.contains("ASP.NET_SessionId=ok"))
            assertEquals("302 已成功跳转不应再次提交表单", 1, posts.get())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun login_explicitWrongPasswordDoesNotRetry() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            val posts = AtomicInteger(0)
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    return when {
                        request.method == "GET" && path.endsWith("/User/Login") -> html("<html>login</html>")
                        request.method == "POST" && path.endsWith("/User/UserLoginForCline") -> {
                            posts.incrementAndGet()
                            json("""{"success":false,"Message":"用户名或密码错误"}""")
                        }
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            val api = JxauApi(baseOverride = server.url("/").toString().trimEnd('/'))
            val err = runCatching { api.login("20231234", "wrong") }.exceptionOrNull()
            assertTrue(err is JxauApiException)
            assertEquals("用户名或密码错误", err?.message)
            assertEquals("明确凭据错误不应重试", 1, posts.get())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun login_htmlResponseExplainsWebVpnOrCampusNetwork() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    return when {
                        path.endsWith("/User/Login") || path.endsWith("/User/UserLoginForCline") ->
                            html("<html><body>请通过 WebVPN 登录</body></html>")
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            val api = JxauApi(baseOverride = server.url("/").toString().trimEnd('/'))
            val err = runCatching { api.login("20231234", "pass123") }.exceptionOrNull()
            assertTrue(err is JxauApiException)
            val msg = err?.message.orEmpty()
            assertTrue("提示应包含 WebVPN 或校园网说明，实际: $msg", msg.contains("WebVPN") || msg.contains("校园网"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun userMessage_timeoutAndConnectMentionCampusOrWebVpn() {
        val timeout = SocketTimeoutException("timeout").toUserMessage()
        assertTrue(timeout.contains("校园网"))
        assertTrue(timeout.contains("WebVPN"))
        val connect = ConnectException("refused").toUserMessage()
        assertTrue(connect.contains("校园网"))
        assertTrue(connect.contains("WebVPN"))
    }

    @Test
    fun updateDownloader_followsRelative302ChainAndVerifiesDigest() {
        val server = MockWebServer()
        server.start()
        val tmp = File(System.getProperty("java.io.tmpdir"), "jxau-v228-dl-${System.nanoTime()}").apply { mkdirs() }
        try {
            val payload = "jxau-helper-fake-apk-payload-2.28.0".toByteArray()
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    return when {
                        path.endsWith("/first.apk") -> MockResponse().setResponseCode(302).setHeader("Location", "/second.apk")
                        path.endsWith("/second.apk") -> MockResponse().setResponseCode(302).setHeader("Location", "/final.apk")
                        path.endsWith("/final.apk") -> MockResponse().setResponseCode(200).setBody(Buffer().write(payload))
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            val m = UpdateManifest(
                versionCode = 38,
                versionName = "2.28.0",
                url = server.url("/first.apk").toString(),
                size = payload.size.toLong(),
                sha256 = sha256Hex(payload),
                notes = emptyList(),
            )
            val client = OkHttpClient.Builder()
                .followRedirects(false)
                .followSslRedirects(false)
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build()
            val file = UpdateDownloader.downloadToFile(client, m, tmp, allowLoopbackHttp = true) {}
            assertTrue(file.exists())
            assertArrayEquals(payload, file.readBytes())
        } finally {
            tmp.deleteRecursively()
            server.shutdown()
        }
    }

    @Test
    fun updateDownloader_rejectsTooManyRedirects() {
        val server = MockWebServer()
        server.start()
        val tmp = File(System.getProperty("java.io.tmpdir"), "jxau-v228-rd-${System.nanoTime()}").apply { mkdirs() }
        try {
            val payload = "abcd".toByteArray()
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    return when {
                        path.endsWith("/loop0") -> MockResponse().setResponseCode(302).setHeader("Location", "/loop1")
                        path.endsWith("/loop1") -> MockResponse().setResponseCode(302).setHeader("Location", "/loop2")
                        path.endsWith("/loop2") -> MockResponse().setResponseCode(302).setHeader("Location", "/loop3")
                        path.endsWith("/loop3") -> MockResponse().setResponseCode(302).setHeader("Location", "/loop0")
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            val m = UpdateManifest(
                versionCode = 38,
                versionName = "2.28.0",
                url = server.url("/loop0").toString(),
                size = payload.size.toLong(),
                sha256 = sha256Hex(payload),
                notes = emptyList(),
            )
            val err = runCatching {
                UpdateDownloader.downloadToFile(OkHttpClient(), m, tmp, allowLoopbackHttp = true) {}
            }.exceptionOrNull()
            assertEquals("安装包下载重定向次数过多", err?.message)
        } finally {
            tmp.deleteRecursively()
            server.shutdown()
        }
    }

    @Test
    fun updateUiState_dialogVisibleFalseByDefault() {
        assertFalse(UpdateUiState().dialogVisible)
        assertTrue(UpdateUiState().copy(manifest = UpdateManifest(null, "2.28.0", "https://x/a.apk", 1, "0".repeat(64), emptyList()), newer = true, dialogVisible = true).dialogVisible)
    }

    private fun assertArrayEquals(expected: ByteArray, actual: ByteArray) {
        assertTrue("array mismatch: expected ${expected.size} got ${actual.size}", expected.contentEquals(actual))
    }
}
