package com.qingmiao.jxau.data

import org.json.JSONObject
import androidx.compose.ui.graphics.toArgb
import com.qingmiao.jxau.ui.theme.accentPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v2.26.0 二次元主题（萌王利姆路）回归：
 * 默认关闭向后兼容、配置 JSON 往返与容错边界、配色目录与主题映射、内置素材资源存在性。
 */
class ReleaseV226Test {

    private fun resFile(name: String, ext: String): File {
        val candidates = listOf(
            File("src/main/res/drawable-nodpi/$name.$ext"),
            File("app/src/main/res/drawable-nodpi/$name.$ext"),
        )
        return candidates.firstOrNull { it.isFile } ?: candidates.first()
    }

    @Test
    fun defaultThemeIsDisabledAndDoesNotChangeExistingLook() {
        val cfg = AnimeThemeConfig()
        assertFalse("默认必须关闭，避免升级后老用户外观突变", cfg.enabled)
        assertEquals("azure", cfg.palette)
        assertEquals("tatami", cfg.background)
        assertEquals("glass", cfg.cardStyle)
        assertEquals("capsule", cfg.buttonShape)
        assertEquals("dango", cfg.buttonIcon)
        assertEquals("stand_blue", cfg.mascot)
        assertTrue(cfg.navIconsEnabled)
        assertTrue(cfg.mascotEnabled)
        assertTrue(cfg.bubblesEnabled)
        assertTrue(cfg.homeBannerEnabled)
        assertEquals(0.42f, cfg.scrim, 0.0001f)
        assertEquals(0.90f, cfg.cardOpacity, 0.0001f)
        assertEquals(cfg, AppSettings().animeTheme)
    }

    @Test
    fun configJsonRoundTripPreservesEveryField() {
        val cfg = AnimeThemeConfig(
            enabled = true,
            palette = "sakura",
            background = "sunset",
            scrim = 0.62f,
            cardStyle = "jelly",
            cardOpacity = 0.72f,
            buttonShape = "soft",
            buttonIcon = "sword",
            navIconsEnabled = false,
            mascotEnabled = false,
            mascot = "maou",
            bubblesEnabled = false,
            homeBannerEnabled = false,
            customIconStamp = 12345L,
            customBgStamp = 67890L,
        )
        val parsed = AnimeThemeConfig.fromJson(cfg.toJson())
        assertEquals(cfg, parsed)
    }

    @Test
    fun fromJsonClampsSlidersAndFallsBackOnGarbage() {
        val low = JSONObject().put("scrim", 0.01).put("cardOpacity", 0.001)
        val pLow = AnimeThemeConfig.fromJson(low)
        assertEquals(0.01f, pLow.scrim, 0.0001f)
        assertEquals(0.05f, pLow.cardOpacity, 0.0001f)

        val high = JSONObject().put("scrim", 5.0).put("cardOpacity", 9.0)
        val pHigh = AnimeThemeConfig.fromJson(high)
        assertEquals(0.85f, pHigh.scrim, 0.0001f)
        assertEquals(1.0f, pHigh.cardOpacity, 0.0001f)

        val bad = JSONObject()
            .put("scrim", "abc")
            .put("cardOpacity", "xyz")
            .put("palette", "hacker_pink")
            .put("background", "unknown_bg")
            .put("cardStyle", "neon")
            .put("buttonShape", "triangle")
            .put("buttonIcon", "not_a_sticker")
            .put("mascot", "not_a_mascot")
        val pBad = AnimeThemeConfig.fromJson(bad)
        assertEquals(0.42f, pBad.scrim, 0.0001f)
        assertEquals(0.90f, pBad.cardOpacity, 0.0001f)
        assertEquals("azure", pBad.palette)
        assertEquals("tatami", pBad.background)
        assertEquals("glass", pBad.cardStyle)
        assertEquals("capsule", pBad.buttonShape)
        assertEquals("dango", pBad.buttonIcon)
        assertEquals("stand_blue", pBad.mascot)
        assertFalse(pBad.enabled)
    }

    @Test
    fun fromNullOrEmptyJsonUsesDefaults() {
        assertEquals(AnimeThemeConfig(), AnimeThemeConfig.fromJson(null))
        assertEquals(AnimeThemeConfig(), AnimeThemeConfig.fromJson(JSONObject()))
    }

    @Test
    fun customButtonIconIsAcceptedAndPreserved() {
        val cfg = AnimeThemeConfig(buttonIcon = "custom")
        val parsed = AnimeThemeConfig.fromJson(cfg.toJson())
        assertEquals("custom", parsed.buttonIcon)
        val validated = AnimeThemeConfig.fromJson(JSONObject().put("buttonIcon", "custom"))
        assertEquals("custom", validated.buttonIcon)
    }

    @Test
    fun appSettingsRoundTripKeepsAnimeThemeAndLegacyJsonStaysDisabled() {
        val enabledTheme = AnimeThemeConfig(enabled = true, palette = "maou", background = "starry", mascot = "chibi_witch")
        val settings = AppSettings(darkMode = "dark", accentName = "blue", animeTheme = enabledTheme)
        val restored = AppSettings.fromJson(JSONObject(settings.toJson().toString()))
        assertEquals(enabledTheme, restored.animeTheme)
        assertEquals("blue", restored.accentName)

        val legacy = JSONObject("""{"darkMode":"light","accentName":"green"}""")
        val fromLegacy = AppSettings.fromJson(legacy)
        assertFalse(fromLegacy.animeTheme.enabled)
        assertEquals(AnimeThemeConfig(), fromLegacy.animeTheme)
        assertTrue("缺失 animeTheme 的旧备份必须可正常导入", fromLegacy.toJson().has("animeTheme"))
    }

    @Test
    fun paletteCatalogHasFiveDistinctValidPalettes() {
        assertTrue(ANIME_PALETTES.size >= 7)
        assertEquals(ANIME_PALETTES.size, ANIME_PALETTES.map { it.key }.toSet().size)
        assertEquals(ANIME_PALETTES.size, ANIME_PALETTES.map { it.label }.toSet().size)
        ANIME_PALETTES.forEach { p ->
            assertTrue(p.key.isNotBlank())
            assertTrue(p.tagline.isNotBlank())
            // 浅色主色与浅色容器必须不同，深浅色主色必须不同，Hero 渐变首尾不同
            assertNotEquals(p.lightPrimary, p.lightContainer)
            assertNotEquals(p.darkPrimary, p.darkContainer)
            assertNotEquals(p.lightHeroStart, p.lightHeroEnd)
            assertNotEquals(p.darkHeroStart, p.darkHeroEnd)
            assertNotEquals(p.swatch, p.swatch2)
        }
        assertEquals("azure", animePaletteOf("does_not_exist").key)
        assertEquals("maou", animePaletteOf("maou").key)
    }

    @Test
    fun animeAccentPaletteMapsPrimaryContainerAndHeroColors() {
        fun argb(c: androidx.compose.ui.graphics.Color): Long = c.toArgb().toLong() and 0xFFFFFFFFL
        ANIME_PALETTES.forEach { p ->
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
        // 常规强调色不受二次元主题影响
        assertEquals(0xFF1D4ED8L, argb(accentPalette("blue", false).primary))
    }

    @Test
    fun backgroundCatalogKeysAndFilesAreAllPresent() {
        assertTrue(ANIME_BACKGROUNDS.size >= 41)
        assertEquals(ANIME_BACKGROUNDS.size, ANIME_BACKGROUNDS.map { it.key }.toSet().size)
        val expectedBgs = listOf(
            "rimuru_bg_tatami", "rimuru_bg_icecream", "rimuru_bg_sunset", "rimuru_bg_sea",
        )
        ANIME_BACKGROUNDS.forEach { bg ->
            if (bg.drawableName != null && bg.key != "custom") {
                assertTrue("背景 ${bg.key} 缺少 drawable ${bg.drawableName}.jpg", resFile(bg.drawableName, "jpg").isFile)
            }
        }
        expectedBgs.forEach { assertTrue("内置背景图 $it.jpg 缺失", resFile(it, "jpg").isFile) }
    }

    @Test
    fun stickerCatalogHasSixteenStickersWithRealAssets() {
        assertTrue(ANIME_STICKERS.size >= 64)
        assertEquals(ANIME_STICKERS.size, ANIME_STICKERS.map { it.key }.toSet().size)
        assertEquals(ANIME_STICKERS.size, ANIME_STICKERS.map { it.drawableName }.toSet().size)
        ANIME_STICKERS.forEach { s ->
            assertTrue("贴纸 ${s.key} 缺少 drawable ${s.drawableName}.webp", resFile(s.drawableName, "webp").isFile)
            assertTrue("贴纸 ${s.key} 缺少来源 ID", s.sourceId.isNotBlank())
            assertTrue("贴纸 ${s.key} 来源 URL 错误", s.sourceUrl.startsWith("https://safebooru.org/index.php?page=post&s=view&id="))
            assertEquals(s, animeStickerOf(s.key))
        }
        assertEquals("dango", animeStickerOf("unknown_sticker").key)
        assertTrue(ANIME_STICKERS.any { it.key == "stand_blue" && !it.circleOk })
        assertTrue(ANIME_STICKERS.any { it.key == "dango" && it.circleOk })
    }

    @Test
    fun cardStylesAndButtonShapesMatchThemeImplementation() {
        assertEquals(setOf("glass", "jelly", "clean"), ANIME_CARD_STYLES.map { it.first }.toSet())
        assertEquals(setOf("capsule", "soft", "sharp"), ANIME_BUTTON_SHAPES.map { it.first }.toSet())
        assertEquals("anime_bg_custom.jpg", ANIME_CUSTOM_BG_FILE)
        assertEquals("anime_btn_custom.png", ANIME_CUSTOM_BTN_FILE)
    }
}
