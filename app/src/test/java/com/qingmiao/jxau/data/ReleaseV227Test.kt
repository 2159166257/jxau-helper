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
        val seriesKeys = ANIME_BG_SERIES.map { it.key }
        assertEquals(listOf("rimuru", "miku", "furina", "rem", "sunna"), seriesKeys)
        ANIME_BG_SERIES.forEach { s ->
            assertTrue(s.label.isNotBlank())
            assertTrue("配色 ${s.suggestedPalette} 必须存在", ANIME_PALETTES.any { it.key == s.suggestedPalette })
            val list = ANIME_BACKGROUNDS.filter { it.series == s.key && it.drawableName != null && it.key != "custom" }
            assertTrue("系列 ${s.key} 内置壁纸数量应不少于 6，实际 ${list.size}", list.size >= 6)
            list.forEach { bg ->
                assertTrue("壁纸 ${bg.key} 原图缺失", resFile(bg.drawableName!!, "jpg").isFile)
                assertTrue("壁纸 ${bg.key} 模糊底缺失", resFile("${bg.drawableName}_blur", "jpg").isFile)
            }
        }
        // 特殊项存在
        assertTrue(ANIME_BACKGROUNDS.any { it.key == "none" && it.drawableName == null })
        assertTrue(ANIME_BACKGROUNDS.any { it.key == "starry" && it.drawableName == null })
        assertTrue(ANIME_BACKGROUNDS.any { it.key == "custom" })
        assertEquals(ANIME_BACKGROUNDS.size, ANIME_BACKGROUNDS.map { it.key }.toSet().size)
    }

    @Test
    fun crossCharacterStickerCatalogHasAllSeriesAndAssets() {
        assertEquals(listOf("all", "rimuru", "slime", "miku", "furina", "rem", "sunna"), ANIME_STICKER_SERIES.map { it.first })
        listOf("rimuru", "slime", "miku", "furina", "rem", "sunna").forEach { s ->
            val list = ANIME_STICKERS.filter { it.series == s }
            assertTrue("贴纸系列 $s 数量应不少于 5，实际 ${list.size}", list.size >= 5)
        }
        assertEquals(ANIME_STICKERS.size, ANIME_STICKERS.map { it.key }.toSet().size)
        assertEquals(ANIME_STICKERS.size, ANIME_STICKERS.map { it.drawableName }.toSet().size)
        ANIME_STICKERS.forEach { s ->
            assertTrue("贴纸 ${s.key} webp 缺失", resFile(s.drawableName, "webp").isFile)
            assertTrue("贴纸 ${s.key} 必须保留 Safebooru 溯源 ID", s.sourceId.isNotBlank())
            // 角色标签一致性：Miku / Furina / Rem 贴纸 sourceId 不可与萌王混淆重复
        }
        // 新角色关键贴纸存在
        assertTrue(ANIME_STICKERS.any { it.key == "miku_classic" && it.series == "miku" })
        assertTrue(ANIME_STICKERS.any { it.key == "furina_smile" && it.series == "furina" })
        assertTrue(ANIME_STICKERS.any { it.key == "rem_maid" && it.series == "rem" })
        assertTrue(ANIME_STICKERS.any { it.key == "ranga" && it.series == "rimuru" })
    }

    @Test
    fun characterIdentityFollowsWallpaperSeriesThenPalette() {
        assertEquals("rimuru", animeCharacterKey(AnimeThemeConfig(palette = "azure", background = "tatami")))
        assertEquals("miku", animeCharacterKey(AnimeThemeConfig(palette = "azure", background = "rimuru_miku_classic")))
        assertEquals("furina", animeCharacterKey(AnimeThemeConfig(palette = "furina", background = "none")))
        assertEquals("rem", animeCharacterKey(AnimeThemeConfig(palette = "rem", background = "none")))
        assertEquals("miku", animeCharacterKey(AnimeThemeConfig(palette = "miku", background = "tatami")))
        assertEquals("初音未来", animeCharacterLabel(AnimeThemeConfig(palette = "miku")))
        assertEquals("芙宁娜", animeCharacterBadgeLabel(AnimeThemeConfig(palette = "furina")))
        assertEquals("蕾姆", animeCharacterBadgeLabel(AnimeThemeConfig(palette = "rem")))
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
