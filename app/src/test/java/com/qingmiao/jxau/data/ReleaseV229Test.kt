package com.qingmiao.jxau.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.qingmiao.jxau.ui.theme.accentPalette
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 原 v2.29.0 千夏内置素材测试，v2.34.0 起改为验证：
 * 1) 不再内置角色主题，千夏等旧 key 通过 LegacyBuiltinThemeMigration 无损映射到线上主题包；
 * 2) 「无需登录」离线体验所依赖的演示配置与偏好保留契约保持不变。
 */
class ReleaseV229Test {

    private fun argb(c: Color): Long = c.toArgb().toLong() and 0xFFFFFFFFL

    @Test
    fun sunnaLegacyKeysMapToOnlineSunnaPackAndPalettesAreDiyReady() {
        assertEquals(emptyList<AnimePalette>(), ANIME_PALETTES)
        val mint = AnimeColorStudio.makePalette("diy_sunna_mint", "千夏薄荷", "线上/自制配色", 0xFF14B8A6L, 0xFFF472B6L)
        assertNotEquals(mint.lightPrimary, mint.lightContainer)
        assertNotEquals(mint.darkPrimary, mint.darkContainer)
        assertNotEquals(mint.lightHeroStart, mint.lightHeroEnd)
        assertNotEquals(mint.darkHeroStart, mint.darkHeroEnd)
        assertNotEquals(mint.swatch, mint.swatch2)
        try {
            AnimeCustomPaletteRegistry.sync(listOf(mint))
            assertEquals(mint, animePaletteOf(mint.key))
            val light = accentPalette("anime_${mint.key}", dark = false)
            assertEquals(mint.lightPrimary and 0xFFFFFFFFL, argb(light.primary))
            val dark = accentPalette("anime_${mint.key}", dark = true)
            assertEquals(mint.darkPrimary and 0xFFFFFFFFL, argb(dark.primary))
        } finally {
            AnimeCustomPaletteRegistry.sync(emptyList())
        }

        assertEquals("sunna", LegacyBuiltinThemeMigration.palettePack["sunna"])
        assertEquals("sunna", LegacyBuiltinThemeMigration.palettePack["sunna_pink"])
    }

    @Test
    fun sunnaWallpapersAreMappedOnlineInsteadOfBundledDrawables() {
        assertTrue(ANIME_BG_SERIES.isEmpty())
        val expected = listOf(
            "sunna_sky_megaphone", "sunna_cat_tea", "sunna_pink_mic",
            "sunna_idol_night", "sunna_slate_break", "sunna_ocean_breeze",
        )
        expected.forEach { key -> assertEquals("sunna", LegacyBuiltinThemeMigration.bgPack[key]) }
        assertTrue(ANIME_BACKGROUNDS.none { it.key.startsWith("sunna") })
        // 包未安装时回退到不依赖下载的基础壁纸 none
        assertEquals("none", animeBackgroundOf("sunna_cat_tea").key)
    }

    @Test
    fun sunnaStickersAreMappedOnlineAndUnresolvedKeysHaveSafePlaceholder() {
        val expected = listOf("sunna_megaphone", "sunna_cat", "sunna_casual", "sunna_chibi", "sunna_chibi_cat", "sunna_cry")
        expected.forEach { key -> assertEquals("sunna", LegacyBuiltinThemeMigration.stickerPack[key]) }
        assertEquals(EMPTY_ANIME_STICKER, animeStickerOf("sunna_cat"))
        assertTrue(EMPTY_ANIME_STICKER.drawableName.isEmpty())
        assertEquals(EMPTY_ANIME_STICKER, animeStickerOf(""))
    }

    @Test
    fun sunnaCharacterIdentityFallsBackToNeutralBadgeUntilOnlinePackInstalled() {
        val cfg = AnimeThemeConfig(enabled = true, palette = "sunna", background = "sunna_sky_megaphone")
        assertEquals("basic", animeCharacterKey(cfg))
        assertEquals("个性主题", animeCharacterBadgeLabel(cfg))
        assertEquals(5, animeDockStickerKeys(cfg).size)
        assertEquals("", animeDefaultMascotForSeries("sunna"))
        assertTrue(animeMascotQuips("sunna").size >= 5)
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
        assertEquals("basic", animeCharacterKey(restored))

        val mixed = AnimeThemeConfig.fromJson(
            JSONObject().put("palette", "sunna").put("background", "not_a_bg").put("mascot", "sunna_chibi")
        )
        assertEquals("sunna", mixed.palette)
        assertEquals("none", mixed.background)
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
