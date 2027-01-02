package com.qingmiao.jxau.data

import androidx.compose.ui.graphics.toArgb
import com.qingmiao.jxau.ui.theme.accentPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v2.34.0 纯逻辑回归：首页一目功能栏、配色 DIY / 壁纸取色、配方快照、经典迁移与大师字段持久化。 */
class ReleaseV234Test {

    @Test
    fun homeQuickCatalogSanitizesDeduplicatesAndRespectsLimits() {
        val list = HomeQuickActionCatalog.ALL.map { it.routeKey }
        assertEquals(list.size, list.toSet().size)
        assertTrue(HomeQuickActionCatalog.DEFAULT_KEYS.size in 2..HomeQuickActionCatalog.MAX_PINNED)
        HomeQuickActionCatalog.DEFAULT_KEYS.forEach { assertNotNull(HomeQuickActionCatalog.find(it)) }

        val dirty = listOf("classrooms", " bogus_route ", "exams", "classrooms", "grades")
        assertEquals(listOf("classrooms", "exams", "grades"), HomeQuickActionCatalog.sanitizeKeys(dirty))
        assertEquals(listOf("grades", "classrooms"), HomeQuickActionCatalog.move(listOf("classrooms", "exams", "grades"), 2, 0).take(2))
        assertEquals(emptyList<String>(), HomeQuickActionCatalog.toggle(listOf("classrooms"), "classrooms"))
        assertEquals(listOf("classrooms", "exams"), HomeQuickActionCatalog.toggle(listOf("classrooms"), "exams"))
        assertEquals(4, HomeQuickActionCatalog.setColumns(1))
        assertEquals(5, HomeQuickActionCatalog.setColumns(9))
        val csv = HomeQuickActionCatalog.toCsv(listOf("classrooms", "exams"))
        assertEquals(listOf("classrooms", "exams"), HomeQuickActionCatalog.fromCsv(csv))
    }

    @Test
    fun colorStudioProducesValidLightDarkPalettesFromSeedsAndWallpaper() {
        val p = AnimeColorStudio.makePalette("diy_demo", "海盐柠檬", "demo", 0xFF0EA5E9L, 0xFFF59E0BL)
        assertEquals("diy_demo", p.key)
        val light = accentPalette("anime_fallback_test", dark = false)
        assertEquals(FALLBACK_ANIME_PALETTE.lightPrimary and 0xFFFFFFFFL, light.primary.toArgb().toLong() and 0xFFFFFFFFL)
        assertEquals(0xFF2563EBL, FALLBACK_ANIME_PALETTE.lightPrimary and 0xFFFFFFFFL)
        assertNotEquals(p.lightPrimary, p.lightContainer)
        assertNotEquals(p.darkPrimary, p.darkContainer)

        val px = IntArray(3000)
        for (i in px.indices) px[i] = if (i % 3 == 0) 0xFFFFFFFF.toInt() else if (i % 3 == 1) 0xFFEF4444.toInt() else 0xFF2563EB.toInt()
        val dom = AnimeColorStudio.extractDominantColors(px, 4)
        assertTrue("彩色像素应被提取、白色像素被排除", dom.size >= 2)
        val trio = AnimeColorStudio.palettesFromWallpaperPixels(px, "测试壁纸")
        assertEquals(3, trio.size)
        assertEquals(3, trio.map { it.key }.toSet().size)
        trio.forEach { assertTrue(it.key.startsWith("diy_")) }
    }

    @Test
    fun customPaletteRegistrySyncAndShareCodeRoundTripWork() {
        val diy = AnimeColorStudio.makePalette("diy_roundtrip", "晚霞", "test", 0xFFEC4899L, 0xFF8B5CF6L)
        try {
            AnimeCustomPaletteRegistry.sync(listOf(diy, diy.copy(key = "not_diy")))
            assertEquals(1, AnimeCustomPaletteRegistry.palettes.size)
            assertEquals(diy, animePaletteOf("diy_roundtrip"))

            val cfg = AnimeThemeConfig(
                enabled = true,
                palette = diy.key,
                customPalettes = listOf(diy),
                cardCornerDp = 20f,
                cardBorderAlpha = 0.4f,
                scrimTint = "custom",
                scrimTintColor = 0xFF112233L,
                particleStyle = "sakura",
                particleIntensity = 1.4f,
                mascotScale = 1.25f,
                mascotPosition = "bottom_start",
                mascotOffsetX = 15f,
                mascotMirror = true,
                mascotBubbleMode = "auto",
                customQuips = "早安|加油",
                dockShowLabels = false,
            )
            val fromJson = AnimeThemeConfig.fromJson(cfg.toJson())
            assertEquals(cfg, fromJson)
            assertEquals(20f, fromJson.cardCornerDp, 0.001f)
            assertEquals("sakura", fromJson.particleStyle)
            assertFalse(fromJson.dockShowLabels)

            val code = cfg.exportShareCode()
            assertTrue(code.isNotBlank())
            val imported = AnimeThemeConfig.fromShareCode(code)
            assertEquals(cfg.palette, imported?.palette)
            assertEquals(cfg.cardCornerDp, imported?.cardCornerDp)
            assertEquals(cfg.customQuips, imported?.customQuips)

            val rec = AnimeRecipeSnapshot("周末配方", cfg, 12345L)
            val decoded = AnimeRecipeSnapshot.decodeList(AnimeRecipeSnapshot.encodeList(listOf(rec)))
            assertEquals(1, decoded.size)
            assertEquals("周末配方", decoded.first().name)
            assertEquals(cfg.palette, decoded.first().config.palette)
            assertEquals(12345L, decoded.first().createdAt)
        } finally {
            AnimeCustomPaletteRegistry.sync(emptyList())
        }
    }

    @Test
    fun legacyMigrationListsMissingPackIdsForUserToDownload() {
        val cfg = AnimeThemeConfig(palette = "sunna", background = "sunna_cat_tea", mascot = "furina_smile", buttonIcon = "dango")
        val ids = LegacyBuiltinThemeMigration.legacyPackIdsReferencedBy(cfg)
        assertTrue("sunna" in ids)
        assertTrue("furina" in ids)
        assertTrue("rimuru" in ids)
        assertNotEquals(1, ids.size)
    }
}
