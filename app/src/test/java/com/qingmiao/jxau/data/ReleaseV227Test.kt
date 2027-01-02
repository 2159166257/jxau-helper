package com.qingmiao.jxau.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v2.27.0 跨角色二次元主题与全局壁纸展示回归：
 * 萌王利姆路 / 初音未来 / 芙宁娜 / 蕾姆 壁纸库与 64 张跨角色贴纸、构图数学、全局透明度与纯享配置持久化。
 */
class ReleaseV227Test {

    private fun resFile(name: String, ext: String): File {
        val candidates = listOf(
            File("src/main/res/drawable-nodpi/$name.$ext"),
            File("app/src/main/res/drawable-nodpi/$name.$ext"),
        )
        return candidates.firstOrNull { it.isFile } ?: candidates.first()
    }

    @Test
    fun wallpaperLibraryCoversAllCharacterSeriesWithLocalJpgAndBlur() {
        // v2.34.0：内置角色壁纸库迁移到线上经典主题包，只保留 3 项基础壁纸
        assertTrue(ANIME_BG_SERIES.isEmpty())
        assertEquals(listOf("none", "starry", "custom"), ANIME_BACKGROUNDS.map { it.key })
        assertEquals(listOf("rimuru", "miku", "furina", "rem", "sunna"), LegacyBuiltinThemeMigration.LEGACY_PACK_IDS)
        LegacyBuiltinThemeMigration.bgPack.forEach { (bgKey, pid) ->
            assertTrue("$bgKey 映射合法包 $pid", pid in LegacyBuiltinThemeMigration.LEGACY_PACK_IDS)
        }
        assertEquals("rimuru", LegacyBuiltinThemeMigration.bgPack["tatami"])
        assertEquals("miku", LegacyBuiltinThemeMigration.bgPack["rimuru_miku_classic"])
    }

    @Test
    fun crossCharacterStickerCatalogHasAllSeriesAndAssets() {
        assertTrue(ANIME_STICKERS.isEmpty())
        assertEquals(listOf("all"), ANIME_STICKER_SERIES.map { it.first })
        assertEquals("miku", LegacyBuiltinThemeMigration.stickerPack["miku_classic"])
        assertEquals("furina", LegacyBuiltinThemeMigration.stickerPack["furina_smile"])
        assertEquals("rem", LegacyBuiltinThemeMigration.stickerPack["rem_maid"])
        assertEquals("rimuru", LegacyBuiltinThemeMigration.stickerPack["ranga"])
    }

    @Test
    fun characterIdentityFollowsWallpaperSeriesThenPalette() {
        // 未安装任何主题包时统一归属 basic，不冒充已内置的角色
        assertEquals("basic", animeCharacterKey(AnimeThemeConfig(palette = "azure", background = "tatami")))
        assertEquals("basic", animeCharacterKey(AnimeThemeConfig(palette = "miku", background = "rimuru_miku_classic")))
        assertEquals("个性主题", animeCharacterLabel(AnimeThemeConfig(palette = "miku")))
        assertEquals("个性主题", animeCharacterBadgeLabel(AnimeThemeConfig(palette = "furina")))
        assertEquals(5, animeDockStickerKeys(AnimeThemeConfig(buttonIcon = "miku_star")).size)
        assertTrue(animeMascotQuips("miku").size >= 5)
        assertTrue(animeMascotQuips("furina").size >= 5)
        assertTrue(animeMascotQuips("rem").size >= 5)
    }

    @Test
    fun globalOpacityAndDockOpacityPersistAndClampCorrectly() {
        val cfg = AnimeThemeConfig(
            enabled = true,
            background = "rimuru_miku_classic",
            cardOpacity = 0.06f,
            scrim = 0.0f,
            wallpaperFit = AnimeWallpaperMath.CROP,
            wallpaperFocusX = 0.72f,
            wallpaperFocusY = 0.20f,
            wallpaperZoom = 1.45f,
            globalUiOpacity = true,
            dockFollowOpacity = false,
            buttonIcon = "miku_star",
            mascot = "furina_smile",
        )
        val parsed = AnimeThemeConfig.fromJson(cfg.toJson())
        assertEquals(cfg, parsed)
        assertEquals(0.06f, parsed.effectiveCardAlpha(true), 0.0001f)
        assertEquals(1.0f, parsed.effectiveCardAlpha(false), 0.0001f)
        assertTrue(parsed.isPureShowcase())

        // 超界卡片透明度与柔光被夹到合法区间，不触发 Compose Slider 崩溃
        val clamped = AnimeThemeConfig.fromJson(JSONObject().put("cardOpacity", 0.001).put("scrim", -3.0))
        assertEquals(0.05f, clamped.cardOpacity, 0.0001f)
        assertEquals(0f, clamped.scrim, 0.0001f)
    }

    @Test
    fun wallpaperFitModesAndPureShowcaseDefaultsAreConsistent() {
        assertEquals(setOf("blur_fill", "paper_fit", "crop"), ANIME_WALLPAPER_FITS.map { it.first }.toSet())
        assertEquals(AnimeWallpaperMath.CROP, "crop")
        val presetList = ANIME_UI_PRESETS
        assertTrue("壁纸速调面板至少提供一键预设", presetList.isNotEmpty())
        assertFalse(AnimeThemeConfig().enabled)
    }
}
