package com.qingmiao.jxau.data

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.qingmiao.jxau.BuildConfig
import com.qingmiao.jxau.ui.components.PackPreviewLoader
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class ThemePackV232Test {

    @After
    fun tearDown() {
        PackPreviewLoader.overrideClientForTest(null)
        PackPreviewLoader.clearMemoryForTest()
    }

    private fun sampleEntry(
        version: Int = 1,
        preview: String = "https://cdn.jsdelivr.net/gh/2159166257/jxau-helper@main/theme-packs/previews/nene.jpg",
        previewHd: String = "https://github.com/2159166257/jxau-helper/releases/download/theme-packs-v1/nene_preview.jpg",
        quips: List<String> = listOf("今天也来图书馆自习吧。", "宁宁要好好学习！"),
    ) = ThemePackEntry(
        id = "nene",
        name = "绫地宁宁",
        work = "魔女的夜宴",
        version = version,
        url = "https://github.com/2159166257/jxau-helper/releases/download/theme-packs-v1/nene.zip",
        sha256 = "a".repeat(64),
        size = 5_000_000L,
        preview = preview,
        previewHd = previewHd,
        quips = quips,
    )

    private fun installedPack(id: String, version: Int) = InstalledThemePack(
        manifest = ThemePackManifest(id = id, name = id, version = version),
        dirPath = "/tmp/$id",
    )

    @Test
    fun versionBumpIs2320Code42() {
        assertEquals("2.32.0", BuildConfig.VERSION_NAME)
        assertEquals(42, BuildConfig.VERSION_CODE)
    }

    @Test
    fun entryPreviewFieldsRoundTripAndUnsafeUrlsAreDropped() {
        val e = sampleEntry()
        val back = ThemePackEntry.fromJson(JSONObject(e.toJson().toString()))
        assertNotNull(back)
        assertEquals(e.preview, back!!.preview)
        assertEquals(e.previewHd, back.previewHd)
        assertEquals(listOf("今天也来图书馆自习吧。", "宁宁要好好学习！"), back.quips)

        val bad = ThemePackEntry.fromJson(
            JSONObject()
                .put("id", "nene").put("name", "宁宁")
                .put("url", "https://example.com/nene.zip")
                .put("preview", "http://evil.example.com/a.jpg")
                .put("previewHd", "javascript:alert(1)"),
        )
        assertNotNull(bad)
        assertEquals("", bad!!.preview)
        assertEquals("", bad.previewHd)

        val loopback = ThemePackEntry.fromJson(
            JSONObject()
                .put("id", "nene").put("name", "宁宁")
                .put("url", "https://example.com/nene.zip")
                .put("preview", "http://127.0.0.1:8080/p.jpg"),
            allowLoopbackHttp = true,
        )
        assertEquals("http://127.0.0.1:8080/p.jpg", loopback!!.preview)
    }

    @Test
    fun hasThemePackUpdateOnlyWhenStrictlyNewer() {
        val e2 = sampleEntry(version = 2)
        assertFalse(hasThemePackUpdate(e2, null))
        assertFalse(hasThemePackUpdate(e2, installedPack("nene", 2)))
        assertFalse(hasThemePackUpdate(e2, installedPack("nene", 3)))
        assertTrue(hasThemePackUpdate(e2, installedPack("nene", 1)))
    }

    @Test
    fun uninstallFallbackOnlyResetsFieldsReferencingUninstalledPack() {
        val builtInPal = ANIME_PALETTES.first { it.key != "azure" }.key
        val builtInBg = ANIME_BACKGROUNDS.first { it.key !in listOf("tatami", "starry", "custom") }.key
        val builtInMascot = ANIME_STICKERS.first { it.key !in listOf("stand_blue") }.key

        // 仅壁纸来自被卸载包 murasame：只重置 background，配色/看板娘/按键图案原样保留
        val cfgOnlyBg = AnimeThemeConfig(
            enabled = true,
            palette = builtInPal,
            background = "tp_murasame_bg1",
            mascot = builtInMascot,
            buttonIcon = "dango",
            cardOpacity = 0.42f,
        )
        val afterBg = animeConfigFallbackOnUninstall(cfgOnlyBg, "murasame")
        assertEquals("tatami", afterBg.background)
        assertEquals(builtInPal, afterBg.palette)
        assertEquals(builtInMascot, afterBg.mascot)
        assertEquals("dango", afterBg.buttonIcon)
        assertEquals(0.42f, afterBg.cardOpacity, 0.0001f)
        assertTrue(afterBg.enabled)

        // 配色+按键图案来自被卸载包，壁纸为内置 starry：starry 保留
        val cfgMix = AnimeThemeConfig(
            enabled = false,
            palette = "tp_nene_pal2",
            background = "starry",
            mascot = builtInMascot,
            buttonIcon = "tp_nene_btn",
        )
        val afterMix = animeConfigFallbackOnUninstall(cfgMix, "nene")
        assertEquals("azure", afterMix.palette)
        assertEquals("starry", afterMix.background)
        assertEquals(builtInMascot, afterMix.mascot)
        assertEquals("dango", afterMix.buttonIcon)
        assertFalse(afterMix.enabled) // 不擅自改变用户主题开关

        // 卸载别的包时不影响当前主题
        val cfgOther = AnimeThemeConfig(palette = "tp_nene_pal1", background = "tp_nene_bg1")
        assertEquals(cfgOther, animeConfigFallbackOnUninstall(cfgOther, "murasame"))
        assertEquals(cfgOther, animeConfigFallbackOnUninstall(cfgOther, ""))

        // 回退用到的内置 key 确实存在
        assertTrue(ANIME_PALETTES.any { it.key == "azure" })
        assertTrue(ANIME_BACKGROUNDS.any { it.key == "tatami" })
        assertTrue(ANIME_STICKERS.any { it.key == "stand_blue" })
        assertTrue(ANIME_STICKERS.any { it.key == "dango" })
    }

    @Test
    fun packPreviewUrlPolicyAndCacheName() {
        assertTrue(PackPreviewLoader.isAllowedImageUrl("https://cdn.jsdelivr.net/gh/x/a.jpg"))
        assertFalse(PackPreviewLoader.isAllowedImageUrl("http://example.com/a.jpg"))
        assertFalse(PackPreviewLoader.isAllowedImageUrl("https://user@evil.example.com/a.jpg"))
        assertFalse(PackPreviewLoader.isAllowedImageUrl("file:///sdcard/a.jpg"))
        assertFalse(PackPreviewLoader.isAllowedImageUrl("content://media/external/images/1"))
        assertTrue(PackPreviewLoader.isAllowedImageUrl("http://127.0.0.1:12345/a.jpg"))
        assertTrue(PackPreviewLoader.isAllowedImageUrl("http://localhost/a.jpg"))

        val a = PackPreviewLoader.diskCacheName("https://example.com/a.jpg")
        val a2 = PackPreviewLoader.diskCacheName("https://example.com/a.jpg")
        val b = PackPreviewLoader.diskCacheName("https://example.com/b.jpg")
        assertEquals(a, a2)
        assertTrue(a.endsWith(".img"))
        assertEquals(44, a.length)
        assertFalse(a == b)
        assertEquals(6L * 1024L * 1024L, PackPreviewLoader.MAX_IMAGE_BYTES)
    }

    @Test
    fun previewLoaderDownloadsCachesFallsBackAndRejectsOversize() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val previewDir = java.io.File(ctx.cacheDir, PackPreviewLoader.CACHE_DIR_NAME)
        previewDir.deleteRecursively()

        val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val bos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
        val pngBytes = bos.toByteArray()

        val server = MockWebServer()
        server.start()
        try {
            server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
                override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse {
                    return when (request.requestUrl?.encodedPath) {
                        "/ok.jpg" -> MockResponse().setResponseCode(200).setBody(Buffer().write(pngBytes))
                        "/big.jpg" -> MockResponse().setResponseCode(200).setBody(Buffer().write(ByteArray(7 * 1024 * 1024)))
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            PackPreviewLoader.overrideClientForTest(
                OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(5, TimeUnit.SECONDS).build(),
            )
            PackPreviewLoader.clearMemoryForTest()

            // 1. 网络下载成功 + 内存缓存命中不再发请求
            val first = runBlocking { PackPreviewLoader.load(ctx, server.url("/ok.jpg").toString()) }
            assertNotNull(first)
            assertEquals(96, first!!.width)
            assertEquals(1, server.requestCount)
            val second = runBlocking { PackPreviewLoader.load(ctx, server.url("/ok.jpg").toString()) }
            assertNotNull(second)
            assertEquals(1, server.requestCount)

            // 2. 清内存后走磁盘缓存
            PackPreviewLoader.clearMemoryForTest()
            val fromDisk = runBlocking { PackPreviewLoader.load(ctx, server.url("/ok.jpg").toString()) }
            assertNotNull(fromDisk)
            assertEquals(1, server.requestCount)

            // 3. 主图 404 自动回退备用地址
            val fallback = runBlocking {
                PackPreviewLoader.load(ctx, server.url("/missing.jpg").toString(), server.url("/ok.jpg").toString())
            }
            assertNotNull(fallback)

            // 4. 超大文件被拒绝，且不残留 .tmp 临时文件
            val big = runBlocking { PackPreviewLoader.load(ctx, server.url("/big.jpg").toString()) }
            assertNull(big)
            val leftovers = previewDir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
            assertEquals("不应残留临时文件", emptyList<java.io.File>(), leftovers)
        } finally {
            server.shutdown()
            previewDir.deleteRecursively()
        }
    }
}
