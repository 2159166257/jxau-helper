package com.qingmiao.jxau.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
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
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ThemePackPureV231Test {
    @Test
    fun idsKeysAndSafeUrlValidation() {
        assertTrue(ThemePackIds.isValidId("murasame"))
        assertTrue(ThemePackIds.isValidId("asumi-2_x"))
        assertFalse(ThemePackIds.isValidId("MuraSame"))
        assertFalse(ThemePackIds.isValidId("../etc"))
        assertFalse(ThemePackIds.isValidId("a"))
        assertEquals("tp_murasame", ThemePackIds.seriesOf("murasame"))
        assertEquals("tp_murasame_bg1", ThemePackIds.fullKey("murasame", "bg1"))

        assertTrue(isSafeHttpUrl("https://example.com/a.zip"))
        assertTrue(isSafeHttpUrl("http://127.0.0.1:8080/a.zip", allowLoopbackHttp = true))
        assertTrue(isSafeHttpUrl("http://localhost:8080/a.zip", allowLoopbackHttp = true))
        assertFalse(isSafeHttpUrl("http://127.0.0.1:8080/a.zip", allowLoopbackHttp = false))
        assertFalse(isSafeHttpUrl("http://example.com/a.zip", allowLoopbackHttp = true))
        assertFalse(isSafeHttpUrl("ftp://example.com/a.zip"))
        assertFalse(isSafeHttpUrl("https://user:pass@example.com/a.zip"))
        assertFalse(isSafeHttpUrl("file:///sdcard/a.zip"))
    }

    private fun sampleManifest(id: String = "murasame", version: Int = 1) = ThemePackManifest(
        id = id,
        name = "千恋·丛雨主题包",
        badgeLabel = "千恋万花 · 丛雨",
        bannerTitle = "丛雨的春日庭院",
        work = "千恋万花",
        version = version,
        minAppVersionCode = 1,
        defaultPaletteLocal = "primary",
        defaultBackgroundLocal = "bg1",
        defaultMascotLocal = "m1",
        defaultButtonIconLocal = "m1",
        dockLocals = listOf("m1", "m2", "m3", "m4"),
        quips = listOf("吾乃丛雨！", "今天也要保护主人哦"),
        palettes = listOf(
            AnimePalette(
                key = "primary", label = "巫女紫", tagline = "紫绿巫女色",
                lightPrimary = 0xFF6A4C93L, lightContainer = 0xFFF3EEF9L,
                darkPrimary = 0xFFCBB6F0L, darkContainer = 0xFF2C2440L,
                lightHeroStart = 0xFF6A4C93L, lightHeroMid = 0xFF8B6BB1L, lightHeroEnd = 0xFF4BA88AL,
                darkHeroStart = 0xFF1E1830L, darkHeroMid = 0xFF2C2440L, darkHeroEnd = 0xFF17352DL,
                swatch = 0xFF6A4C93L, swatch2 = 0xFF4BA88AL,
            ),
            AnimePalette(
                key = "miko", label = "朱红", tagline = "神社朱红",
                lightPrimary = 0xFFC2394BL, lightContainer = 0xFFFCEBECL,
                darkPrimary = 0xFFFF9AA5L, darkContainer = 0xFF3B1A22L,
                lightHeroStart = 0xFFC2394BL, lightHeroMid = 0xFFE16A7AL, lightHeroEnd = 0xFF8C2A3AL,
                darkHeroStart = 0xFF2B1016L, darkHeroMid = 0xFF3B1A22L, darkHeroEnd = 0xFF211019L,
                swatch = 0xFFC2394BL, swatch2 = 0xFFE16A7AL,
            ),
        ),
        backgrounds = listOf(
            ThemePackBgSpec("bg1", "春日庭院", "bg/bg1.webp", "bg/blur_bg1.jpg", "柔和虚化"),
            ThemePackBgSpec("bg2", "夜樱", "bg/bg2.png", "", "深色推荐", alignEnd = true),
        ),
        stickers = listOf(
            ThemePackStickerSpec("m1", "丛雨立绘", "st/m1.webp", circleOk = false),
            ThemePackStickerSpec("m2", "剪刀手", "st/m2.png", circleOk = false),
            ThemePackStickerSpec("m3", "惊讶", "st/m3.webp", circleOk = true, group = "头像"),
            ThemePackStickerSpec("m4", "微笑", "st/m4.png", circleOk = false),
        ),
    )

    @Test
    fun manifestRoundTripAndApplyToPrefixesAllKeys() {
        val m = sampleManifest()
        val restored = ThemePackManifest.parse(m.toJson().toString())
        assertEquals(m.id, restored.id)
        assertEquals(m.palettes.size, restored.palettes.size)
        assertEquals(m.backgrounds.map { it.file }, restored.backgrounds.map { it.file })
        assertEquals(m.stickers.map { it.local }, restored.stickers.map { it.local })
        assertEquals("tp_murasame", m.seriesKey)

        val base = AnimeThemeConfig(enabled = false)
        val applied = m.applyTo(base)
        assertTrue(applied.enabled)
        assertEquals("tp_murasame_primary", applied.palette)
        assertEquals("tp_murasame_bg1", applied.background)
        assertEquals("tp_murasame_m1", applied.mascot)
        assertEquals("tp_murasame_m1", applied.buttonIcon)
        assertTrue(applied.navIconsEnabled)
        assertTrue(animeConfigUsesPack(applied, "murasame"))

        val next = animeConfigFallbackIfUninstalled(applied, "murasame")
        assertEquals("azure", next.palette)
        assertEquals("tatami", next.background)
        assertEquals("stand_blue", next.mascot)
        assertEquals("dango", next.buttonIcon)
    }

    @Test
    fun manifestRejectsInvalidIdsSchemasAndStickerFormats() {
        val base = sampleManifest().toJson()
        val badId = JSONObject(base.toString()).put("id", "Bad ID!")
        assertTrue(runCatching { ThemePackManifest.fromJson(badId) }.isFailure)
        val badSchema = JSONObject(base.toString()).put("schema", 99)
        assertTrue(runCatching { ThemePackManifest.fromJson(badSchema) }.isFailure)

        // 贴纸只允许 webp/png，jpg 必须拒绝
        val jpgSticker = JSONObject(base.toString())
        jpgSticker.getJSONArray("stickers").getJSONObject(0).put("file", "st/m1.jpg")
        assertTrue(runCatching { ThemePackManifest.fromJson(jpgSticker) }.isFailure)

        // 路径穿越拒绝
        val slipBg = JSONObject(base.toString())
        slipBg.getJSONArray("backgrounds").getJSONObject(0).put("file", "bg/../../evil.webp")
        assertTrue(runCatching { ThemePackManifest.fromJson(slipBg) }.isFailure)
    }

    @Test
    fun zipWhitelistRejectsSlipAndNestedDirsAndNonWhitelistExtensions() {
        fun zipOf(entries: Map<String, ByteArray>): File {
            val tmp = File(System.getProperty("java.io.tmpdir"), "tp-zip-${System.nanoTime()}.zip")
            ZipOutputStream(tmp.outputStream()).use { z ->
                entries.forEach { (k, v) ->
                    z.putNextEntry(ZipEntry(k))
                    z.write(v)
                    z.closeEntry()
                }
            }
            tmp.deleteOnExit()
            return tmp
        }
        val mJson = sampleManifest().toJson().toString().toByteArray(Charsets.UTF_8)
        val okZip = zipOf(
            linkedMapOf(
                "pack.json" to mJson,
                "preview.jpg" to byteArrayOf(1, 2, 3),
                "README.txt" to "hi".toByteArray(),
                "bg/bg1.webp" to byteArrayOf(4, 5),
                "bg/blur_bg1.jpg" to byteArrayOf(6, 7),
                "bg/bg2.png" to byteArrayOf(13, 14),
                "st/m1.webp" to byteArrayOf(8, 9),
                "st/m2.png" to byteArrayOf(10),
                "st/m3.webp" to byteArrayOf(11),
                "st/m4.png" to byteArrayOf(12),
            ),
        )
        assertEquals("murasame", ThemePackZip.readManifestFromZip(okZip).id)
        val dest = File(okZip.parentFile, "out-${System.nanoTime()}")
        val extM = ThemePackZip.extractTo(okZip, dest)
        assertTrue(File(dest, "bg/bg1.webp").isFile)
        assertEquals("murasame", extM.id)
        dest.deleteRecursively()

        val slip = zipOf(mapOf("../evil.txt" to byteArrayOf(1), "pack.json" to mJson))
        assertTrue(runCatching { ThemePackZip.readManifestFromZip(slip) }.isFailure)

        val nestedBg = zipOf(mapOf("pack.json" to mJson, "bg/sub/a.webp" to byteArrayOf(1)))
        assertTrue(runCatching { ThemePackZip.readManifestFromZip(nestedBg) }.isFailure)

        val evilScript = zipOf(mapOf("pack.json" to mJson, "payload.js" to byteArrayOf(1)))
        assertTrue(runCatching { ThemePackZip.readManifestFromZip(evilScript) }.isFailure)
    }

    @Test
    fun registryExtendsBuiltinsAndFallsBackSafelyWhenPackMissing() {
        val m = sampleManifest(id = "kano")
        val dir = File(System.getProperty("java.io.tmpdir"), "tp-reg-${System.nanoTime()}").apply { mkdirs() }
        val inst = InstalledThemePack(manifest = m, dirPath = dir.absolutePath, installedAt = 1L, source = "local")
        ThemePackRegistry.replaceAll(listOf(inst))
        try {
            val pals = allAnimePalettes()
            assertTrue(pals.any { it.key == "tp_kano_primary" })
            assertTrue(pals.any { it.key == "azure" })
            assertEquals(2, ThemePackRegistry.allPalettes().size)
            assertEquals(12, pals.size)
            assertTrue(ThemePackRegistry.allBackgrounds().any { it.key == "tp_kano_bg1" })
            assertTrue(ThemePackRegistry.allBgSeries().any { it.key == "tp_kano" })
            assertTrue(ThemePackRegistry.allStickerSeries().any { it.first == "tp_kano" })
            assertNotNull(ThemePackRegistry.packOfKey("tp_kano_bg1"))
            assertEquals("tp_kano", ThemePackRegistry.packOfKey("tp_kano_primary")?.id?.let { ThemePackIds.seriesOf(it) })
            assertEquals(m.quips, ThemePackRegistry.quipsOf("tp_kano_m1"))

            val dock = animeDockStickerKeys(m.applyTo(AnimeThemeConfig()))
            assertEquals(5, dock.size)
            assertTrue(dock.take(4).all { it.startsWith("tp_kano_") })
        } finally {
            ThemePackRegistry.clear()
            dir.deleteRecursively()
        }
        // 清空注册表后访问包内 key 也不抛异常，自动回退内置
        assertNotNull(animePaletteOf("tp_missing_pal"))
        assertNotNull(animeBackgroundOf("tp_missing_bg"))
        assertNotNull(animeStickerOf("tp_missing_st"))
        assertTrue(ThemePackRegistry.allPalettes().isEmpty())
    }

    @Test
    fun catalogDedupAndNonHttpsFiltering() {
        val obj = JSONObject(
            """{
              "version": 1,
              "updatedAt": "2027-01-01T00:00:00Z",
              "packs": [
                {"id":"murasame","name":"A","version":1,"size":100,"sha256":"${"a".repeat(64)}","url":"https://example.com/a.zip"},
                {"id":"murasame","name":"Dup","version":2,"size":100,"sha256":"${"b".repeat(64)}","url":"https://example.com/b.zip"},
                {"id":"badurl","name":"Bad","version":1,"size":100,"sha256":"${"c".repeat(64)}","url":"http://evil.com/b.zip"},
                {"id":"localtest","name":"Local","version":1,"size":100,"sha256":"${"d".repeat(64)}","url":"http://127.0.0.1:8080/c.zip"}
              ]
            }""",
        )
        val strict = ThemePackCatalog.fromJson(obj, allowLoopbackHttp = false)
        assertEquals(1, strict.packs.size)
        assertEquals("Dup", strict.packs.first().name)
        assertEquals(2, strict.packs.first().version)
        val loop = ThemePackCatalog.fromJson(obj, allowLoopbackHttp = true)
        assertEquals(2, loop.packs.size)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class ThemePackStoreV231Test {
    private val packId = "tpunittest"

    @After
    fun tearDown() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = ThemePackStore.get(ctx)
        runCatching { store.uninstall(packId) }
        ctx.getSharedPreferences("qingmiao_theme_packs", Context.MODE_PRIVATE).edit().clear().commit()
        store.client = OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(5, TimeUnit.SECONDS).build()
        ThemePackRegistry.clear()
    }

    private fun makeTestZip(tag: String): Pair<ByteArray, String> {
        val bgBytes = "fake-webp-bytes-$tag".toByteArray()
        val blurBytes = "fake-blur-bytes-$tag".toByteArray()
        val stBytes = "fake-sticker-$tag".toByteArray()
        val st2 = "fake-sticker2-$tag".toByteArray()
        val st3 = "fake-sticker3-$tag".toByteArray()
        val st4 = "fake-sticker4-$tag".toByteArray()
        val pal = AnimePalette(
            key = "p1", label = "测试主色", tagline = "",
            lightPrimary = 0xFF123456L, lightContainer = 0xFFEEF3FFL,
            darkPrimary = 0xFF88AADDL, darkContainer = 0xFF182234L,
            lightHeroStart = 0xFF123456L, lightHeroMid = 0xFF234567L, lightHeroEnd = 0xFF345678L,
            darkHeroStart = 0xFF101820L, darkHeroMid = 0xFF182234L, darkHeroEnd = 0xFF203040L,
            swatch = 0xFF123456L, swatch2 = 0xFF345678L,
        )
        val manifest = ThemePackManifest(
            id = packId, name = "单测主题包", version = 1, minAppVersionCode = 1,
            defaultPaletteLocal = "p1", defaultBackgroundLocal = "b1", defaultMascotLocal = "s1",
            dockLocals = listOf("s1", "s2", "s3", "s4"),
            quips = listOf("测试台词"),
            palettes = listOf(pal),
            backgrounds = listOf(ThemePackBgSpec("b1", "测试壁纸", "bg/b1.webp", "bg/blur_b1.jpg")),
            stickers = listOf(
                ThemePackStickerSpec("s1", "立绘1", "st/s1.webp"),
                ThemePackStickerSpec("s2", "立绘2", "st/s2.webp"),
                ThemePackStickerSpec("s3", "立绘3", "st/s3.webp"),
                ThemePackStickerSpec("s4", "立绘4", "st/s4.webp"),
            ),
        )
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            val entries = linkedMapOf(
                "pack.json" to manifest.toJson().toString().toByteArray(Charsets.UTF_8),
                "preview.jpg" to "preview".toByteArray(),
                "README.txt" to "readme".toByteArray(),
                "bg/b1.webp" to bgBytes,
                "bg/blur_b1.jpg" to blurBytes,
                "st/s1.webp" to stBytes,
                "st/s2.webp" to st2,
                "st/s3.webp" to st3,
                "st/s4.webp" to st4,
            )
            entries.forEach { (k, v) ->
                z.putNextEntry(ZipEntry(k))
                z.write(v)
                z.closeEntry()
            }
        }
        return bos.toByteArray() to sha256Hex(bos.toByteArray())
    }

    @Test
    fun onlineCatalogDownloadInstallVerifyUninstallLifecycle() {
        val (zipBytes, sha) = makeTestZip("v1")
        val server = MockWebServer()
        server.start()
        var ifNoneMatchSeen = false
        try {
            val baseUrl = server.url("/").toString()
            val catalogJson = JSONObject()
                .put("version", 1)
                .put("updatedAt", "2027-01-01")
                .put(
                    "packs",
                    org.json.JSONArray().put(
                        JSONObject()
                            .put("id", packId).put("name", "单测主题包").put("work", "测试作品")
                            .put("version", 1).put("size", zipBytes.size).put("sha256", sha)
                            .put("url", "${baseUrl}packs/$packId.zip")
                            .put("tags", org.json.JSONArray(listOf("Galgame"))),
                    ),
                )
                .toString()

            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    return when (request.path) {
                        "/index.json" -> {
                            if (request.getHeader("If-None-Match") != null) {
                                ifNoneMatchSeen = true
                                MockResponse().setResponseCode(304).setHeader("ETag", "\"etag-tp\"")
                            } else {
                                MockResponse().setResponseCode(200).setHeader("ETag", "\"etag-tp\"").setBody(catalogJson)
                            }
                        }
                        "/packs/$packId.zip" -> MockResponse().setResponseCode(200).setBody(Buffer().write(zipBytes))
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }

            val ctx = ApplicationProvider.getApplicationContext<Context>()
            ctx.getSharedPreferences("qingmiao_theme_packs", Context.MODE_PRIVATE).edit().clear().commit()
            val store = ThemePackStore.get(ctx)
            store.allowLoopbackHttp = true
            store.client = OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(5, TimeUnit.SECONDS).build()

            store.setCustomCatalogUrl(baseUrl + "index.json")
            val cat = runBlocking { store.fetchCatalog(force = true) }
            assertTrue("catalog fetch failed: ${cat.exceptionOrNull()?.message}", cat.isSuccess)
            assertFalse(store.lastCatalogFromCache)
            assertEquals(1, cat.getOrThrow().packs.size)
            assertEquals(packId, cat.getOrThrow().packs.first().id)

            val entry = cat.getOrThrow().packs.first()
            val prog = mutableListOf<Int>()
            val dl = runBlocking { store.downloadAndInstall(entry) { _, _, pct -> prog.add(pct) } }
            assertTrue("download failed: ${dl.exceptionOrNull()?.message}", dl.isSuccess)
            val pack = dl.getOrThrow()
            assertEquals("online", pack.source)
            assertEquals(1, pack.version)
            assertTrue(File(pack.dir, "bg/b1.webp").isFile)
            assertTrue(ThemePackRegistry.all().any { it.id == packId })
            assertEquals("b1".let { pack.manifest.full(it) }, pack.defaultBgKey())

            // 缓存与条件请求（ETag / 304）
            runBlocking { store.fetchCatalog(force = false).getOrThrow() }
            assertTrue(ifNoneMatchSeen)
            assertTrue(store.lastCatalogFromCache)

            // 篡改包：sha256 不匹配必须拒绝且不落盘
            val badEntry = entry.copy(id = packId, url = "${baseUrl}packs/$packId.zip", sha256 = "f".repeat(64))
            val bad = runBlocking { store.downloadAndInstall(badEntry) { _, _, _ -> } }
            assertTrue(bad.isFailure)

            // applyTo -> 运行时解析壁纸/贴纸文件 & 兜底还原
            val applied = pack.manifest.applyTo(AnimeThemeConfig())
            ThemePackRegistry.replaceAll(store.installedPacks())
            assertNotNull(ThemePackRegistry.backgroundFile(applied.background))
            assertNotNull(ThemePackRegistry.backgroundBlurFile(applied.background))
            assertNotNull(ThemePackRegistry.stickerFile(applied.mascot))
            assertEquals(pack.dirPath, ThemePackRegistry.backgroundFile(applied.background)?.parentFile?.parentFile?.absolutePath)
            assertEquals("测试台词", pack.quips().first())

            // 本地导入 zip 测试
            val localZip = File(ctx.cacheDir, "import_local.zip")
            localZip.writeBytes(zipBytes)
            val imp = store.installFromZipFile(localZip, expectedId = packId, sourceTag = "local")
            assertTrue(imp.isSuccess)
            assertEquals("local", imp.getOrThrow().source)
            localZip.delete()

            // 卸载清理目录并自动回退配置
            val un = store.uninstall(packId)
            assertTrue(un.isSuccess)
            assertFalse(File(ctx.filesDir, "theme_packs/installed/$packId").exists())
            assertTrue(store.installedPacks().none { it.id == packId })
            val afterFallback = animeConfigFallbackIfUninstalled(applied, packId)
            assertEquals("tatami", afterFallback.background)
            assertEquals("azure", afterFallback.palette)
            assertEquals("stand_blue", afterFallback.mascot)
            assertEquals("dango", afterFallback.buttonIcon)
        } finally {
            server.shutdown()
        }
    }
}
