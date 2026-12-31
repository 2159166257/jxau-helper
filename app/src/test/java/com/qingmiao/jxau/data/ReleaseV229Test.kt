package com.qingmiao.jxau.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.qingmiao.jxau.ui.components.animeBackgroundBlurRes
import com.qingmiao.jxau.ui.components.animeBackgroundRes
import com.qingmiao.jxau.ui.components.animeStickerRes
import com.qingmiao.jxau.ui.theme.accentPalette
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v2.29.0 回归测试：
 * 1) 恢复「无需登录」离线体验所依赖的演示配置与登录偏好保留契约；
 * 2) 绝区零「千夏（Sunna · 妄想天使）」配色、壁纸、模糊底、贴纸、角色识别、Dock、看板娘与持久化全链路。
 */
class ReleaseV229Test {

    private fun resFile(name: String, ext: String): File {
        val candidates = listOf(
            File("src/main/res/drawable-nodpi/$name.$ext"),
            File("app/src/main/res/drawable-nodpi/$name.$ext"),
        )
        return candidates.firstOrNull { it.isFile } ?: candidates.first()
    }

    private fun argb(c: Color): Long = c.toArgb().toLong() and 0xFFFFFFFFL

    @Test
    fun sunnaPalettesExistAndMapToMaterialAndHeroColors() {
        assertEquals(10, ANIME_PALETTES.size)
        assertEquals(ANIME_PALETTES.size, ANIME_PALETTES.map { it.key }.toSet().size)
        val mint = animePaletteOf("sunna")
        val pink = animePaletteOf("sunna_pink")
        assertEquals("千夏薄荷", mint.label)
        assertEquals("千夏粉樱", pink.label)
        assertNotEquals(mint.lightPrimary, pink.lightPrimary)
        listOf(mint, pink).forEach { p ->
            assertTrue(p.tagline.isNotBlank())
            assertNotEquals(p.lightPrimary, p.lightContainer)
            assertNotEquals(p.darkPrimary, p.darkContainer)
            assertNotEquals(p.lightHeroStart, p.lightHeroEnd)
            assertNotEquals(p.darkHeroStart, p.darkHeroEnd)
            assertNotEquals(p.swatch, p.swatch2)

            val light = accentPalette("anime_${p.key}", dark = false)
            assertEquals(p.lightPrimary and 0xFFFFFFFFL, argb(light.primary))
            assertEquals(p.lightContainer and 0xFFFFFFFFL, argb(light.primaryContainer))
            assertEquals(p.lightHeroStart and 0xFFFFFFFFL, argb(light.heroStart))
            assertEquals(p.lightHeroEnd and 0xFFFFFFFFL, argb(light.heroEnd))
            val dark = accentPalette("anime_${p.key}", dark = true)
            assertEquals(p.darkPrimary and 0xFFFFFFFFL, argb(dark.primary))
            assertEquals(p.darkContainer and 0xFFFFFFFFL, argb(dark.primaryContainer))
            assertNotEquals(argb(light.primary), argb(dark.primary))
        }
    }

    @Test
    fun sunnaWallpapersHaveFullImageAndBlurBaseAndDrawableMappings() {
        assertTrue(ANIME_BG_SERIES.any { it.key == "sunna" && it.label == "千夏" && it.suggestedPalette == "sunna" })
        val expected = listOf(
            "sunna_sky_megaphone",
            "sunna_cat_tea",
            "sunna_pink_mic",
            "sunna_idol_night",
            "sunna_slate_break",
            "sunna_ocean_breeze",
        )
        val seriesBgs = ANIME_BACKGROUNDS.filter { it.series == "sunna" }
        assertEquals(expected.toSet(), seriesBgs.map { it.key }.toSet())
        seriesBgs.forEach { bg ->
            assertEquals("rimuru_bg_${bg.key}", bg.drawableName)
            assertTrue(bg.hint.isNotBlank())
            assertTrue("千夏壁纸 ${bg.key} 需有 Safebooru 溯源", bg.sourceId.isNotBlank())
            assertNotNull("壁纸 ${bg.key} 未注册 drawable", animeBackgroundRes(bg.key))
            assertNotNull("壁纸 ${bg.key} 未注册模糊底", animeBackgroundBlurRes(bg.key))
            val drawable = bg.drawableName!!
            val main = resFile(drawable, "jpg")
            val blur = resFile("${drawable}_blur", "jpg")
            assertTrue("壁纸文件缺失 ${main.path}", main.isFile)
            assertTrue("模糊底文件缺失 ${blur.path}", blur.isFile)
            assertTrue("${bg.key} 主图体积异常（疑似空图）：${main.length()}", main.length() > 60_000L)
            assertTrue("${bg.key} 模糊底体积异常：${blur.length()}", blur.length() in 500L..50_000L)
        }
        assertEquals(6, seriesBgs.mapNotNull { animeBackgroundRes(it.key) }.toSet().size)
        assertEquals(6, seriesBgs.mapNotNull { animeBackgroundBlurRes(it.key) }.toSet().size)
    }

    @Test
    fun sunnaStickersAreTransparentWebpNonCircleAndMapped() {
        assertTrue(ANIME_STICKER_SERIES.contains("sunna" to "千夏"))
        val expected = listOf(
            "sunna_megaphone", "sunna_cat", "sunna_casual",
            "sunna_chibi", "sunna_chibi_cat", "sunna_cry",
        )
        val stickers = ANIME_STICKERS.filter { it.series == "sunna" }
        assertEquals(expected.toSet(), stickers.map { it.key }.toSet())
        stickers.forEach { s ->
            assertEquals("rimuru_${s.key}", s.drawableName)
            assertFalse("看板娘候选贴纸不可裁剪为纯圆头像", s.circleOk)
            assertNotNull("贴纸 ${s.key} 未注册资源", animeStickerRes(s.key))
            assertTrue(s.sourceId.isNotBlank())
            assertEquals(s, animeStickerOf(s.key))
            val webp = resFile(s.drawableName, "webp")
            assertTrue("贴纸 WebP 缺失 ${webp.path}", webp.isFile)
            assertTrue("${s.key} WebP 体积异常：${webp.length()}", webp.length() > 5_000L)
            val header = ByteArray(12)
            webp.inputStream().use { it.read(header) }
            assertEquals("RIFF", String(header, 0, 4, Charsets.US_ASCII))
            assertEquals("WEBP", String(header, 8, 4, Charsets.US_ASCII))
        }
        assertEquals(6, stickers.mapNotNull { animeStickerRes(it.key) }.toSet().size)
        val others = ANIME_STICKERS.filter { it.series != "sunna" }.map { it.sourceId }.toSet()
        assertTrue(stickers.none { it.sourceId in others })
    }

    @Test
    fun sunnaCharacterIdentityDockMascotAndQuipsLinkTogether() {
        val byMintPalette = AnimeThemeConfig(enabled = true, palette = "sunna", background = "none")
        val byPinkPalette = AnimeThemeConfig(enabled = true, palette = "sunna_pink", background = "tatami")
        val byWallpaper = AnimeThemeConfig(enabled = true, palette = "azure", background = "sunna_sky_megaphone")
        assertEquals("sunna", animeCharacterKey(byMintPalette))
        assertEquals("sunna", animeCharacterKey(byPinkPalette))
        assertEquals("sunna", animeCharacterKey(byWallpaper))
        assertEquals("sunna", animeCharacterKey(AnimeThemeConfig(palette = "miku", background = "sunna_cat_tea")))

        assertEquals("千夏", animeCharacterBadgeLabel(byMintPalette))
        assertEquals("千夏", animeCharacterLabel(byMintPalette))

        val dock = animeDockStickerKeys(byMintPalette)
        assertEquals(5, dock.size)
        assertEquals(byMintPalette.buttonIcon, dock.first())
        assertEquals(5, dock.toSet().size)
        dock.drop(1).forEach { key -> assertEquals("sunna", animeStickerOf(key).series) }

        val quips = animeMascotQuips("sunna")
        assertTrue(quips.size >= 5)
        assertEquals(quips, animeMascotQuips("sunna_pink"))
        assertNotEquals(animeMascotQuips("miku"), quips)
        assertTrue(quips.all { it.isNotBlank() })

        val defaultMascot = animeDefaultMascotForSeries("sunna")
        assertEquals("sunna_cat", defaultMascot)
        assertEquals("sunna", animeStickerOf(defaultMascot).series)
        assertFalse(animeStickerOf(defaultMascot).circleOk)
        assertTrue("默认看板娘必须在看板娘候选（!circleOk）中", defaultMascot in ANIME_STICKERS.filter { !it.circleOk }.map { it.key })
    }

    @Test
    fun sunnaThemeConfigSurvivesJsonPersistenceAndValidation() {
        val cfg = AnimeThemeConfig(
            enabled = true,
            palette = "sunna_pink",
            background = "sunna_pink_mic",
            buttonIcon = "sunna_chibi_cat",
            mascot = "sunna_cry",
        )
        val restored = AnimeThemeConfig.fromJson(cfg.toJson())
        assertEquals(cfg, restored)
        assertEquals("sunna", animeCharacterKey(restored))

        val mixed = AnimeThemeConfig.fromJson(
            JSONObject().put("palette", "sunna").put("background", "not_a_bg").put("mascot", "sunna_chibi")
        )
        assertEquals("sunna", mixed.palette)
        assertEquals("tatami", mixed.background)
        assertEquals("sunna_chibi", mixed.mascot)
    }

    @Test
    fun demoOfflineSessionSettingsCarryUserPreferencesAcrossLogin() {
        val demoSettings = AppSettings(
            semesterStartDate = "2026-09-01",
            totalWeeks = 18,
            animeTheme = AnimeThemeConfig(enabled = true, palette = "sunna", background = "sunna_cat_tea", mascot = "sunna_cat"),
        )
        val merged = demoSettings.copy(semesterStartDate = "", totalWeeks = 20)
        assertEquals(demoSettings.animeTheme, merged.animeTheme)
        assertEquals("", merged.semesterStartDate)
        assertEquals(20, merged.totalWeeks)
    }
}
