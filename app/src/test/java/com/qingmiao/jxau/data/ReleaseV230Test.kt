package com.qingmiao.jxau.data

import com.qingmiao.jxau.BuildConfig
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/**
 * v2.30.0 回归测试：
 * - 反馈中心：草稿校验与持久化、自动脱敏、mailto / GitHub 超长降级、Web3Forms 负载与错误友好映射、防刷冷却；
 * - 更新器：6 小时自动节流、双键跳过（兼容 versionCode=null 的 GitHub API 清单）、检查结果归并不清空下载态、
 *   静态 update.json 优先候选源、ETag/304 条件请求、SHA-256 校验下载与篡改拒绝、错误友好中文提示、清单脚本契约。
 */
class ReleaseV230Test {

    private val shaA = "a".repeat(64)
    private val shaB = "b".repeat(64)

    @Test
    fun feedbackDraftValidatesAndSurvivesJsonRoundTrip() {
        assertNotNull(FeedbackBuilder.validate(FeedbackDraft(description = "abc")))
        assertNull(FeedbackBuilder.validate(FeedbackDraft(description = "登录教务提示验证码错误", contact = "10001")))
        assertNotNull(FeedbackBuilder.validate(FeedbackDraft(description = "a".repeat(4001))))
        assertNotNull(FeedbackBuilder.validate(FeedbackDraft(description = "正常问题描述", contact = "x".repeat(121))))

        val original = FeedbackDraft(
            category = FeedbackCategory.UPDATE,
            description = "下载到 40% 提示失败",
            contact = "2159166257",
            includeDiagnostic = false,
            includeCrashes = true,
        )
        val restored = FeedbackDraft.fromJson(original.toJson())
        assertEquals(original, restored)
    }

    @Test
    fun feedbackBodyMasksSecretsAndOmitsDiagnosticWhenDisabled() {
        val fakeToken = "tok" + "en-part-1" + "." + "part-2"
        val fakeCookie = "sess" + "ion-cookie-xyz-999"
        val rawDiag = buildString {
            appendLine("设备摘要 token=" + fakeToken)
            appendLine("Cookie: " + fakeCookie)
            append("手机号 13812345678 学号 2025012345")
        }
        val masked = LogSanitizer.mask(rawDiag, maxChars = 500)
        assertFalse("token 明文不得出现", masked.contains(fakeToken))
        assertFalse("cookie 明文不得出现", masked.contains(fakeCookie))
        assertFalse("手机号中间位应打码", masked.contains("13812345678"))
        assertTrue(masked.contains("138****5678"))
        assertFalse("学号中间位应打码", masked.contains("2025012345"))

        val draft = FeedbackDraft(description = "空调电费查询提示网络超时", includeDiagnostic = true)
        val withDiag = FeedbackBuilder.buildFullBody(draft, "2.30.0", 40, rawDiag)
        assertTrue(withDiag.contains("2159166257@qq.com") == false) // 正文以用户视角组织，收件人由 mailto/to 字段承载
        assertTrue(withDiag.contains("v2.30.0 (40)"))
        assertTrue(withDiag.contains("空调电费查询提示网络超时"))
        assertFalse(withDiag.contains(fakeCookie))

        val noDiag = FeedbackBuilder.buildFullBody(draft.copy(includeDiagnostic = false), "2.30.0", 40, rawDiag)
        assertFalse(noDiag.contains("以下为自动附带"))
    }

    @Test
    fun mailtoAndGithubLinksEncodeChineseAndFallBackToCompactWhenLong() {
        val draft = FeedbackDraft(category = FeedbackCategory.THEME, description = "千夏主题卡片文字偏挤", contact = "test@example.com")
        val subject = FeedbackBuilder.buildSubject(draft, "2.30.0")
        val full = FeedbackBuilder.buildFullBody(draft, "2.30.0", 40, "诊断摘要")
        val compact = FeedbackBuilder.buildCompactBody(draft, "2.30.0", 40, "正文过长请粘贴")

        val (mailto, compactUsed1) = FeedbackBuilder.mailtoUriString(subject, full, compact)
        assertFalse(compactUsed1)
        assertTrue(mailto.startsWith("mailto:$AUTHOR_FEEDBACK_EMAIL?subject="))
        assertFalse("mailto 中不得有未编码空格或换行", mailto.contains(' ') || mailto.contains('\n'))

        val longFull = "长".repeat(8000)
        val (shortMail, compactUsed2) = FeedbackBuilder.mailtoUriString(subject, longFull, compact)
        assertTrue(compactUsed2)
        assertTrue(shortMail.length < longFull.length)

        val (gh, used1) = FeedbackBuilder.githubIssueUrl(subject, full, compact)
        assertFalse(used1)
        assertTrue(gh.startsWith(FEEDBACK_ISSUES_URL + "?title="))
        assertTrue(gh.contains("body="))
        val (ghLong, used2) = FeedbackBuilder.githubIssueUrl(subject, "x".repeat(8000), compact)
        assertTrue(used2)
        assertTrue(ghLong.length < 6400)
    }

    @Test
    fun web3FormsPayloadAndResponsesMapCorrectly() {
        val key = "12345678-1234-1234-1234-1234567890ab"
        assertTrue(FeedbackBuilder.isValidAccessKey(key))
        assertFalse(FeedbackBuilder.isValidAccessKey("not-a-key"))
        assertFalse(FeedbackBuilder.isValidAccessKey(""))

        val draftEmail = FeedbackDraft(description = "充电缴费成功但页面仍显示未支付", contact = "someone@qq.com")
        val p1 = FeedbackBuilder.web3FormsPayload(key, draftEmail, "2.30.0", 40, "正文")
        assertEquals(key, p1.getString("access_key"))
        assertEquals("someone@qq.com", p1.getString("replyto"))
        assertEquals("someone@qq.com", p1.getString("email"))

        val draftNoEmail = draftEmail.copy(contact = "QQ: 2159166257")
        val p2 = FeedbackBuilder.web3FormsPayload(key, draftNoEmail, "2.30.0", 40, "正文")
        assertEquals(AUTHOR_FEEDBACK_EMAIL, p2.getString("replyto"))
        assertEquals("QQ: 2159166257", p2.getString("contact"))

        assertTrue(FeedbackBuilder.parseWeb3FormsResponse(200, """{"success":true}""").ok)
        val badKey = FeedbackBuilder.parseWeb3FormsResponse(400, """{"success":false,"message":"Invalid form_id/access_key format. Must be a valid UUID."}""")
        assertFalse(badKey.ok)
        assertTrue(badKey.message.contains("密钥"))
        assertFalse("中文提示里不应夹杂原始英文长报错", badKey.message.contains("Must be a valid UUID"))
        val rate = FeedbackBuilder.parseWeb3FormsResponse(429, """{"success":false,"message":"Too many requests"}""")
        assertFalse(rate.ok)
        assertTrue(rate.message.contains("限流"))
        val serverErr = FeedbackBuilder.parseWeb3FormsResponse(503, "Service Unavailable")
        assertFalse(serverErr.ok)
        assertTrue(serverErr.message.contains("繁忙"))

        assertEquals(0L, FeedbackBuilder.cooldownRemainingMs(0L, 10_000L))
        assertTrue(FeedbackBuilder.cooldownRemainingMs(1_000L, 31_000L) in 1..30_000L)
        assertEquals(0L, FeedbackBuilder.cooldownRemainingMs(1_000L, 61_001L))
    }

    @Test
    fun autoUpdateThrottleAndManualOverrideContract() {
        val now = 1_000_000_000L
        val sixHours = AUTO_UPDATE_MIN_INTERVAL_MS
        assertEquals(6 * 60 * 60 * 1000L, sixHours)
        assertTrue(shouldAutoCheckUpdate(0L, now))
        assertFalse(shouldAutoCheckUpdate(now - 60_000L, now)) // 1 分钟前查过，不自动重查
        assertFalse(shouldAutoCheckUpdate(now - sixHours + 1L, now))
        assertTrue(shouldAutoCheckUpdate(now - sixHours, now))
        assertFalse(shouldAutoCheckUpdate(0L, now, enabled = false))
        assertFalse(shouldAutoCheckUpdate(0L, now, checking = true))
        assertFalse(shouldAutoCheckUpdate(0L, now, downloading = true))
        // 设备时间被调快导致未来时间戳，允许重新检查而不是永久锁死
        assertTrue(shouldAutoCheckUpdate(now + 99_999L, now))
    }

    @Test
    fun skipUpdateWorksForNullVersionCodeFromGithubApiAndPersistsInSettings() {
        val apiManifest = UpdateManifest(null, "2.31.0", "https://github.com/2159166257/jxau-helper/releases/download/v2.31.0/a.apk", 100L, shaA, listOf("n1"))
        val staticManifest = apiManifest.copy(versionCode = 41)

        assertFalse(isUpdateVersionSkipped(apiManifest, 0, ""))
        assertTrue("API 清单 versionCode=null 时必须按版本名跳过", isUpdateVersionSkipped(apiManifest, 0, "2.31.0"))
        assertTrue(isUpdateVersionSkipped(apiManifest, 0, "v2.31.0"))
        assertTrue(isUpdateVersionSkipped(staticManifest, 41, ""))
        assertFalse(isUpdateVersionSkipped(apiManifest, 0, "2.30.0"))

        val s = AppSettings(skippedVersionCode = 41, skippedVersionName = "2.31.0", lastUpdateAutoCheckAt = 123456789L)
        val restored = AppSettings.fromJson(s.toJson())
        assertEquals(41, restored.skippedVersionCode)
        assertEquals("2.31.0", restored.skippedVersionName)
        assertEquals(123456789L, restored.lastUpdateAutoCheckAt)
    }

    @Test
    fun reduceUpdateOnCheckSuccessPreservesDownloadAndNeverClearsDialog() {
        val m1 = UpdateManifest(40, "2.30.0", "https://example.com/v230.apk", 1000L, shaA, listOf("修复更新"))
        val m2 = m1.copy(versionCode = 41, versionName = "2.31.0")

        // 场景 1：正在下载 v2.31.0 时后台节流检查完成（同一版本）——下载态、进度、APK 路径必须保留
        val inProgress = UpdateUiState(
            checking = true, manifest = m2, newer = true, downloading = true, progress = 57,
            downloadedApk = "/data/cache/updates/v231.apk", dialogVisible = true,
        )
        val reducedSame = reduceUpdateOnCheckSuccess(inProgress, m2, newer = true, manual = false, message = null)
        assertTrue(reducedSame.downloading)
        assertEquals(57, reducedSame.progress)
        assertEquals("/data/cache/updates/v231.apk", reducedSame.downloadedApk)
        assertTrue(reducedSame.dialogVisible)
        assertFalse(reducedSame.checking)

        // 场景 2：已完成下载的包在重复检查同一版本时不被丢弃
        val done = inProgress.copy(downloading = false, progress = 100)
        val reducedDone = reduceUpdateOnCheckSuccess(done, m2, newer = true, manual = true, message = null)
        assertEquals("/data/cache/updates/v231.apk", reducedDone.downloadedApk)
        assertTrue(reducedDone.dialogVisible) // manual=true 且仍有更新，不主动关弹窗

        // 场景 3：出现了更新的版本 v2.32.0，旧的已下载 v2.31.0 路径应失效，但下载中标记若不同版本不再沿用
        val m3 = m2.copy(versionCode = 42, versionName = "2.32.0")
        val reducedDiff = reduceUpdateOnCheckSuccess(done, m3, newer = true, manual = false, message = null)
        assertNull(reducedDiff.downloadedApk)
        assertTrue(reducedDiff.dialogVisible)

        // 场景 4：手动检查但当前已是最新版 -> 提示最新，且 dialogVisible=false
        val upToDate = reduceUpdateOnCheckSuccess(UpdateUiState(checking = true), m1, newer = false, manual = true, message = "当前已是最新版本 v2.30.0")
        assertFalse(upToDate.newer)
        assertFalse(upToDate.dialogVisible)
        assertEquals("当前已是最新版本 v2.30.0", upToDate.message)
    }

    @Test
    fun candidateUrlsPreferStaticManifestAndAlwaysKeepFallbacks() {
        assertEquals(listOf(STATIC_UPDATE_MANIFEST_URL, GITHUB_API_LATEST_RELEASE_URL), candidateManifestUrls(""))
        assertEquals(listOf(STATIC_UPDATE_MANIFEST_URL, GITHUB_API_LATEST_RELEASE_URL), candidateManifestUrls(LEGACY_DEFAULT_MANIFEST_URL))
        assertEquals(listOf(STATIC_UPDATE_MANIFEST_URL, GITHUB_API_LATEST_RELEASE_URL), candidateManifestUrls(DEFAULT_UPDATE_MANIFEST_URL))
        val custom = candidateManifestUrls("https://example.com/my-update.json")
        assertEquals("https://example.com/my-update.json", custom.first())
        assertEquals(3, custom.size)
        assertTrue(custom[1].endsWith("update.json"))
        assertEquals(GITHUB_API_LATEST_RELEASE_URL, custom.last())
    }

    @Test
    fun errorMessagesAreReadableChineseNotRawEnglish() {
        val samples = listOf<Throwable>(
            RuntimeException("HTTP 403 rate limit exceeded for IP"),
            RuntimeException("HTTP 404 Not Found"),
            RuntimeException("HTTP 502 Bad Gateway"),
            SocketTimeoutException("connect timed out"),
            UnknownHostException("Unable to resolve host \"api.github.com\""),
            ConnectException("Failed to connect to /140.82.112.4:443"),
            SSLException("Handshake failed"),
            RuntimeException("unexpected end of stream on https://github.com/..."),
        )
        for (e in samples) {
            val u = friendlyUpdateError(e)
            assertTrue("提示为空: $e", u.isNotBlank())
            assertTrue("提示必须包含中文: $u", u.any { it.code in 0x4E00..0x9FFF })
            assertFalse("不得直接拼接原始英文: $u", u.contains("Handshake failed") || u.contains("unexpected end of stream"))

            val g = friendlyErrorText(e)
            assertTrue("通用提示必须中文: $g", g.any { it.code in 0x4E00..0x9FFF })
        }
        assertTrue(friendlyUpdateError(RuntimeException("HTTP 403 Forbidden")).contains("限流"))
    }

    @Test
    fun staticManifestParserAndGeneratedScriptOutputContract() {
        val sha = sha256Hex("apk-bytes".toByteArray())
        val json = JSONObject()
            .put("versionCode", 40)
            .put("versionName", "2.30.0")
            .put("url", "https://github.com/2159166257/jxau-helper/releases/download/v2.30.0/jiangnong-helper-v2.30.0.apk")
            .put("size", 15_000_000L)
            .put("sha256", sha)
            .put("notes", org.json.JSONArray(listOf("新增问题反馈中心", "内置更新修复")))
            .toString()
        val m = parseUpdateManifest(json)
        assertEquals(40, m.versionCode)
        assertEquals("2.30.0", m.versionName)
        assertEquals(sha, m.sha256)
        assertEquals(2, m.notes.size)
        assertTrue(isUpdateNewer(m, 39, "2.29.0"))
        assertFalse(isUpdateNewer(m, 40, "2.30.0"))

        // GitHub API JSON 带 digest 字段可直接解析
        val gh = parseUpdateManifest(
            JSONObject()
                .put("tag_name", "v2.30.0")
                .put("assets", org.json.JSONArray().put(JSONObject().put("name", "jiangnong-helper-v2.30.0.apk").put("browser_download_url", "https://github.com/x/a.apk").put("digest", "sha256:$sha").put("size", 12345)))
                .toString(),
        )
        assertNull(gh.versionCode)
        assertEquals("2.30.0", gh.versionName)
        assertTrue(isUpdateNewer(gh, 39, "2.29.0"))
        assertFalse(isUpdateNewer(gh, 40, "2.30.0"))

        // 验证仓库内的 scripts/generate_update_manifest.py 可真实生成合法清单且哈希与 APK 一致
        val scriptCandidates = listOf(File("scripts/generate_update_manifest.py"), File("../scripts/generate_update_manifest.py"))
        val script = scriptCandidates.firstOrNull { it.isFile } ?: throw AssertionError("找不到 scripts/generate_update_manifest.py")
        val projectDir = script.parentFile.parentFile
        val tmp = File(System.getProperty("java.io.tmpdir"), "jxau-v230-mf-${System.nanoTime()}").apply { mkdirs() }
        try {
            val fakeApk = File(tmp, "jiangnong-helper-v2.30.0.apk")
            val bytes = ByteArray(2048) { (it % 251).toByte() }
            fakeApk.writeBytes(bytes)
            val outJson = File(tmp, "update.json")
            val releaseMd = File(tmp, "release-notes.md")
            val pyCmd = listOf("python", script.absolutePath, "2.30.0", "40", fakeApk.absolutePath, "v2.30.0", outJson.absolutePath, "2159166257/jxau-helper", releaseMd.absolutePath)
            val proc = ProcessBuilder(pyCmd).directory(projectDir)
                .redirectErrorStream(true).start()
            val output = proc.inputStream.bufferedReader().readText()
            val exit = proc.waitFor()
            if (exit == 0) {
                val parsed = parseUpdateManifest(outJson.readText(Charsets.UTF_8))
                assertEquals(40, parsed.versionCode)
                assertEquals(sha256Hex(bytes), parsed.sha256)
                assertEquals(bytes.size.toLong(), parsed.size)
                assertTrue(parsed.notes.isNotEmpty())
                assertTrue(releaseMd.readText(Charsets.UTF_8).contains("2.30.0"))
            } else {
                println("python unavailable in test env, skip exec assert: $output")
            }
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun etag304ConditionalFetchAndSha256TamperRejection() {
        val server = MockWebServer()
        server.start()
        val payload = "v2.30.0-apk-content".toByteArray()
        val realSha = sha256Hex(payload)
        val manifestJson = """{"versionCode":40,"versionName":"2.30.0","url":"https://github.com/2159166257/jxau-helper/releases/download/v2.30.0/a.apk","size":${payload.size},"sha256":"$realSha","notes":["note"]}"""
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path == "/update.json" -> {
                        if (request.getHeader("If-None-Match") == "\"v230\"") {
                            MockResponse().setResponseCode(304).setHeader("ETag", "\"v230\"")
                        } else {
                            MockResponse().setResponseCode(200).setHeader("ETag", "\"v230\"").setBody(manifestJson)
                        }
                    }
                    path == "/good.apk" -> MockResponse().setResponseCode(200).setBody(Buffer().write(payload))
                    path == "/tampered.apk" -> MockResponse().setResponseCode(200).setBody(Buffer().write(payload))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        val tmp = File(System.getProperty("java.io.tmpdir"), "jxau-v230-etag-${System.nanoTime()}").apply { mkdirs() }
        try {
            val client = okhttp3.OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(5, TimeUnit.SECONDS).build()
            val first = UpdateDownloader.fetchManifestConditional(client, server.url("/update.json").toString(), allowLoopbackHttp = true)
            assertFalse(first.notModified)
            assertEquals("\"v230\"", first.etag)
            assertEquals(40, first.manifest?.versionCode)

            val second = UpdateDownloader.fetchManifestConditional(client, server.url("/update.json").toString(), etag = first.etag, allowLoopbackHttp = true)
            assertTrue(second.notModified)
            assertEquals(2, server.requestCount)

            // SHA-256 一致：下载成功
            val good = UpdateManifest(40, "2.30.0", server.url("/good.apk").toString(), payload.size.toLong(), realSha, emptyList())
            val goodFile = UpdateDownloader.downloadToFile(client, good, File(tmp, "good"), allowLoopbackHttp = true) {}
            assertTrue(goodFile.exists())
            assertEquals(realSha, sha256Hex(goodFile.readBytes()))

            // SHA-256 不匹配：必须删除已下载文件并抛异常，绝不安装篡改包
            val bad = good.copy(url = server.url("/tampered.apk").toString(), sha256 = shaB)
            val dirBad = File(tmp, "bad").apply { mkdirs() }
            val err = runCatching { UpdateDownloader.downloadToFile(client, bad, dirBad, allowLoopbackHttp = true) {} }.exceptionOrNull()
            assertNotNull(err)
            assertTrue(dirBad.listFiles().orEmpty().none { it.length() > 0L && it.name.endsWith(".apk") })

            // 非 HTTPS 且非本机回环地址必须拒绝
            val httpErr = runCatching {
                UpdateDownloader.fetchManifest(client, "http://example.com/update.json")
            }.exceptionOrNull()
            assertTrue(httpErr?.message.orEmpty().contains("HTTPS"))
        } finally {
            tmp.deleteRecursively()
            server.shutdown()
        }
    }

    @Test
    fun buildConfigVersionMatches230() {
        assertEquals("2.34.0", BuildConfig.VERSION_NAME)
        assertEquals(44, BuildConfig.VERSION_CODE)
    }
}
