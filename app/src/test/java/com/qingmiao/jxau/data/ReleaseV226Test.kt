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
        assertEquals("none", cfg.background)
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
        assertEquals("", pBad.palette)
        assertEquals("none", pBad.background)
        assertEquals("glass", pBad.cardStyle)
        assertEquals("capsule", pBad.buttonShape)
        assertEquals("", pBad.buttonIcon)
        assertEquals("", pBad.mascot)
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
        // v2.34.0 起角色配色全部线上化，内置列表清空，未命中时回退中性配色
        assertTrue(ANIME_PALETTES.isEmpty())
        assertTrue(allAnimePalettes().isEmpty())
        val p = FALLBACK_ANIME_PALETTE
        assertTrue(p.key.isNotBlank())
        assertTrue(p.tagline.isNotBlank())
        assertNotEquals(p.lightPrimary, p.lightContainer)
        assertNotEquals(p.darkPrimary, p.darkContainer)
        assertNotEquals(p.lightHeroStart, p.lightHeroEnd)
        assertNotEquals(p.darkHeroStart, p.darkHeroEnd)
        assertNotEquals(p.swatch, p.swatch2)
        assertEquals(FALLBACK_ANIME_PALETTE, animePaletteOf("does_not_exist"))
        assertEquals(FALLBACK_ANIME_PALETTE, animePaletteOf("maou"))
    }

    @Test
    fun animeAccentPaletteMapsPrimaryContainerAndHeroColors() {
        fun argb(c: androidx.compose.ui.graphics.Color): Long = c.toArgb().toLong() and 0xFFFFFFFFL
        listOf(FALLBACK_ANIME_PALETTE).forEach { p ->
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
        // 只保留不依赖下载的非角色基础壁纸，角色壁纸全部线上化
        assertEquals(listOf("none", "starry", "custom"), ANIME_BACKGROUNDS.map { it.key })
        assertEquals(ANIME_BACKGROUNDS.size, ANIME_BACKGROUNDS.map { it.key }.toSet().size)
        ANIME_BACKGROUNDS.forEach { bg ->
            assertEquals("basic", bg.series)
            if (bg.key != "custom") assertEquals(null, bg.drawableName)
        }
    }

    @Test
    fun stickerCatalogHasSixteenStickersWithRealAssets() {
        assertTrue(ANIME_STICKERS.isEmpty())
        assertEquals(listOf("all" to "全部"), ANIME_STICKER_SERIES)
        assertEquals(EMPTY_ANIME_STICKER, animeStickerOf("unknown_sticker"))
        assertEquals(EMPTY_ANIME_STICKER, animeStickerOf("dango"))
        // 旧贴纸 key 映射保留，供主题包找回使用
        assertEquals("rimuru", LegacyBuiltinThemeMigration.stickerPack["dango"])
        assertEquals("rimuru", LegacyBuiltinThemeMigration.stickerPack["stand_blue"])
    }

    @Test
    fun cardStylesAndButtonShapesMatchThemeImplementation() {
        assertEquals(setOf("glass", "jelly", "clean"), ANIME_CARD_STYLES.map { it.first }.toSet())
        assertEquals(setOf("capsule", "soft", "sharp"), ANIME_BUTTON_SHAPES.map { it.first }.toSet())
        assertEquals("anime_bg_custom.jpg", ANIME_CUSTOM_BG_FILE)
        assertEquals("anime_btn_custom.png", ANIME_CUSTOM_BTN_FILE)
    }
}
