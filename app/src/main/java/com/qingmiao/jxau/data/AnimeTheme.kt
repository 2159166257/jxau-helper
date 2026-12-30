package com.qingmiao.jxau.data

import org.json.JSONObject

/**
 * 二次元主题（首发：萌王利姆路）可选配色。
 * 每套配色同时提供浅色 / 深色两组主色与 Hero 渐变，切换时全局联动。
 */
data class AnimePalette(
    val key: String,
    val label: String,
    val tagline: String,
    val lightPrimary: Long,
    val lightContainer: Long,
    val darkPrimary: Long,
    val darkContainer: Long,
    val lightHeroStart: Long,
    val lightHeroMid: Long,
    val lightHeroEnd: Long,
    val darkHeroStart: Long,
    val darkHeroMid: Long,
    val darkHeroEnd: Long,
    val swatch: Long,
    val swatch2: Long,
)

val ANIME_PALETTES = listOf(
    AnimePalette(
        key = "azure", label = "苍蓝萌王", tagline = "蓝发金瞳 · 清透天蓝",
        lightPrimary = 0xFF0284C7, lightContainer = 0xFFE0F2FE,
        darkPrimary = 0xFF7CC4FA, darkContainer = 0xFF0F2C44,
        lightHeroStart = 0xFFB9E5FF, lightHeroMid = 0xFFE8F7FF, lightHeroEnd = 0xFFFFF8EA,
        darkHeroStart = 0xFF19324D, darkHeroMid = 0xFF12263C, darkHeroEnd = 0xFF0D1E30,
        swatch = 0xFF38BDF8, swatch2 = 0xFFFBBF24,
    ),
    AnimePalette(
        key = "slime", label = "果冻史莱姆", tagline = "软弹水感 · 薄荷青",
        lightPrimary = 0xFF0D9488, lightContainer = 0xFFD5F5F0,
        darkPrimary = 0xFF5EEAD4, darkContainer = 0xFF113633,
        lightHeroStart = 0xFFBDF4EE, lightHeroMid = 0xFFE6FFFA, lightHeroEnd = 0xFFF3FFFC,
        darkHeroStart = 0xFF153B3A, darkHeroMid = 0xFF102D2D, darkHeroEnd = 0xFF0B2222,
        swatch = 0xFF2DD4BF, swatch2 = 0xFF67E8F9,
    ),
    AnimePalette(
        key = "sakura", label = "樱花巫女", tagline = "粉樱祈愿 · 温柔粉",
        lightPrimary = 0xFFD9467A, lightContainer = 0xFFFCE7EF,
        darkPrimary = 0xFFF9A8C4, darkContainer = 0xFF421C2C,
        lightHeroStart = 0xFFFFD1E0, lightHeroMid = 0xFFFFF0F5, lightHeroEnd = 0xFFFFF8FA,
        darkHeroStart = 0xFF3D2030, darkHeroMid = 0xFF2B1723, darkHeroEnd = 0xFF1E1019,
        swatch = 0xFFF472B6, swatch2 = 0xFF93C5FD,
    ),
    AnimePalette(
        key = "maou", label = "紫焰魔王", tagline = "星能觉醒 · 神秘紫",
        lightPrimary = 0xFF7C3AED, lightContainer = 0xFFEDE4FF,
        darkPrimary = 0xFFC4B5FD, darkContainer = 0xFF2A1B4A,
        lightHeroStart = 0xFFD9CCFF, lightHeroMid = 0xFFF2ECFF, lightHeroEnd = 0xFFFAF7FF,
        darkHeroStart = 0xFF2A1D48, darkHeroMid = 0xFF1D1436, darkHeroEnd = 0xFF130D26,
        swatch = 0xFFA78BFA, swatch2 = 0xFFF0ABFC,
    ),
    AnimePalette(
        key = "mint", label = "森林微风", tagline = "魔国森林 · 治愈绿",
        lightPrimary = 0xFF16A34A, lightContainer = 0xFFDCFCE7,
        darkPrimary = 0xFF86EFAC, darkContainer = 0xFF123322,
        lightHeroStart = 0xFFC6F6D5, lightHeroMid = 0xFFEEFFF4, lightHeroEnd = 0xFFF5FFF9,
        darkHeroStart = 0xFF163A29, darkHeroMid = 0xFF0F2B1E, darkHeroEnd = 0xFF0A1F15,
        swatch = 0xFF4ADE80, swatch2 = 0xFFFDE047,
    ),
)

fun animePaletteOf(key: String): AnimePalette = ANIME_PALETTES.firstOrNull { it.key == key } ?: ANIME_PALETTES.first()

/** 内置背景插画（放于 res/drawable-nodpi/rimuru_bg_*.jpg），另有两种程序动态背景。 */
data class AnimeBackground(
    val key: String,
    val label: String,
    val drawableName: String?,
    val hint: String = "",
    /** 横图默认居中会裁掉两侧角色，可指定对齐方向；none/custom 未使用。 */
    val alignEnd: Boolean = false,
    val alignTop: Boolean = false,
)

val ANIME_BACKGROUNDS = listOf(
    AnimeBackground("none", "主题纯色", null, hint = "柔和渐变 + 漂浮史莱姆气泡"),
    AnimeBackground("tatami", "榻榻米双史莱姆", "rimuru_bg_tatami", hint = "治愈和风 · 两只史莱姆团子"),
    AnimeBackground("icecream", "晴空冰淇淋", "rimuru_bg_icecream", hint = "蓝天白云 · 双马尾萌王", alignEnd = true),
    AnimeBackground("sunset", "黄昏巫女", "rimuru_bg_sunset", hint = "夕阳晚霞 · 巫女回眸", alignEnd = true),
    AnimeBackground("sea", "海风物语", "rimuru_bg_sea", hint = "清爽海蓝 · 海风微拂", alignTop = true),
    AnimeBackground("starry", "魔国星空", null, hint = "动态闪烁星辰 + 魔力光晕"),
    AnimeBackground("custom", "相册自定义", "custom", hint = "从相册挑一张自己的壁纸"),
)

/** 内置 Q 版萌王 / 史莱姆透明贴纸（放于 res/drawable-nodpi/rimuru_*.webp）。 */
data class AnimeSticker(
    val key: String,
    val label: String,
    val drawableName: String,
    val circleOk: Boolean = false,
    val group: String = "Q版",
    val sourceId: String = "",
) {
    val sourceUrl: String get() = if (sourceId.isBlank()) "" else "https://safebooru.org/index.php?page=post&s=view&id=$sourceId"
}

val ANIME_STICKERS = listOf(
    AnimeSticker("dango", "史莱姆团子", "rimuru_dango", circleOk = true, group = "史莱姆", sourceId = "6961027"),
    AnimeSticker("bubble", "转圈水球", "rimuru_bubble", circleOk = true, group = "史莱姆", sourceId = "6961028"),
    AnimeSticker("head_hug", "抱史莱姆头像", "rimuru_head_hug", circleOk = true, group = "Q版头像", sourceId = "6835221"),
    AnimeSticker("head_mask", "持面具头像", "rimuru_head_mask", circleOk = true, group = "Q版头像", sourceId = "6543884"),
    AnimeSticker("surprise", "星星眼惊讶", "rimuru_surprise", circleOk = true, group = "Q版头像", sourceId = "4734799"),
    AnimeSticker("chibi_mask", "抱史莱姆 Q 版", "rimuru_chibi_mask", group = "Q版", sourceId = "6545306"),
    AnimeSticker("chibi_witch", "魔法帽 Q 版", "rimuru_chibi_witch", group = "Q版", sourceId = "5139462"),
    AnimeSticker("miko", "巫女祈福 Q 版", "rimuru_miko", group = "Q版", sourceId = "6545616"),
    AnimeSticker("duo", "休闲双子 Q 版", "rimuru_duo", group = "Q版", sourceId = "7137131"),
    AnimeSticker("sit_slime", "头顶史莱姆立牌", "rimuru_sit_slime", group = "立绘", sourceId = "5645680"),
    AnimeSticker("stand_blue", "苍蓝大衣立绘", "rimuru_stand_blue", group = "立绘", sourceId = "6961644"),
    AnimeSticker("stand_black", "漆黑大衣立绘", "rimuru_stand_black", group = "立绘", sourceId = "6963621"),
    AnimeSticker("water", "苍蓝水舞立绘", "rimuru_water", group = "立绘", sourceId = "6961026"),
    AnimeSticker("sword", "剑气萌王立绘", "rimuru_sword", group = "立绘", sourceId = "6961025"),
    AnimeSticker("maou", "紫焰魔王立绘", "rimuru_maou", group = "魔王形态", sourceId = "6961043"),
    AnimeSticker("maou_dark", "暗紫魔王立绘", "rimuru_maou_dark", group = "魔王形态", sourceId = "6963712"),
)

fun animeStickerOf(key: String): AnimeSticker = ANIME_STICKERS.firstOrNull { it.key == key } ?: ANIME_STICKERS.first()

val ANIME_CARD_STYLES = listOf(
    "glass" to "通透玻璃",
    "jelly" to "果冻描边",
    "clean" to "经典白卡",
)

val ANIME_BUTTON_SHAPES = listOf(
    "capsule" to "果冻胶囊",
    "soft" to "圆角方块",
    "sharp" to "小圆角",
)

const val ANIME_CUSTOM_BG_FILE = "anime_bg_custom.jpg"
const val ANIME_CUSTOM_BTN_FILE = "anime_btn_custom.png"

/**
 * v2.26.0 新增：二次元主题（萌王利姆路）配置，随 AppSettings 一同 JSON 备份。
 * 默认关闭：未开启时不改变任何现有视觉，老用户升级完全无感。
 */
data class AnimeThemeConfig(
    val enabled: Boolean = false,
    /** 配色 key ∈ ANIME_PALETTES */
    val palette: String = "azure",
    /** 背景 key ∈ ANIME_BACKGROUNDS */
    val background: String = "tatami",
    /** 背景上的柔光遮罩浓度，越高文字越清晰 */
    val scrim: Float = 0.42f,
    /** 卡片风格 key：glass / jelly / clean */
    val cardStyle: String = "glass",
    /** 卡片不透明度，配合插画背景调节通透感 */
    val cardOpacity: Float = 0.90f,
    /** 按钮圆角风格：capsule / soft / sharp */
    val buttonShape: String = "capsule",
    /** 按键图案 / 底部导航首选贴纸 key，或 "custom" 使用相册自选图案 */
    val buttonIcon: String = "dango",
    /** 底部 Dock 导航图标使用利姆路贴纸 */
    val navIconsEnabled: Boolean = true,
    /** 屏幕右下角萌王看板娘挂件 */
    val mascotEnabled: Boolean = true,
    /** 看板娘贴纸 key ∈ ANIME_STICKERS */
    val mascot: String = "stand_blue",
    /** 背景漂浮史莱姆气泡装饰 */
    val bubblesEnabled: Boolean = true,
    /** 首页「今天也要加油」萌王横幅 */
    val homeBannerEnabled: Boolean = true,
    /** 自选按钮图案文件更新戳（用于 Compose 重新解码本地文件） */
    val customIconStamp: Long = 0L,
    /** 自选背景文件更新戳 */
    val customBgStamp: Long = 0L,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("palette", palette)
        .put("background", background)
        .put("scrim", scrim.toDouble())
        .put("cardStyle", cardStyle)
        .put("cardOpacity", cardOpacity.toDouble())
        .put("buttonShape", buttonShape)
        .put("buttonIcon", buttonIcon)
        .put("navIconsEnabled", navIconsEnabled)
        .put("mascotEnabled", mascotEnabled)
        .put("mascot", mascot)
        .put("bubblesEnabled", bubblesEnabled)
        .put("homeBannerEnabled", homeBannerEnabled)
        .put("customIconStamp", customIconStamp)
        .put("customBgStamp", customBgStamp)

    companion object {
        private val VALID_BUTTON_ICONS = ANIME_STICKERS.map { it.key }.toSet() + "custom"

        fun fromJson(o: JSONObject?): AnimeThemeConfig {
            if (o == null) return AnimeThemeConfig()
            val palette = o.optString("palette", "azure").takeIf { p -> ANIME_PALETTES.any { it.key == p } } ?: "azure"
            val background = o.optString("background", "tatami").takeIf { b -> ANIME_BACKGROUNDS.any { it.key == b } } ?: "tatami"
            val scrim = runCatching { o.optDouble("scrim", 0.42).toFloat() }.getOrDefault(0.42f).coerceIn(0.15f, 0.80f)
                .takeIf { it.isFinite() } ?: 0.42f
            val cardStyle = o.optString("cardStyle", "glass").takeIf { s -> ANIME_CARD_STYLES.any { it.first == s } } ?: "glass"
            val cardOpacity = runCatching { o.optDouble("cardOpacity", 0.90).toFloat() }.getOrDefault(0.90f).coerceIn(0.55f, 1.0f)
                .takeIf { it.isFinite() } ?: 0.90f
            val buttonShape = o.optString("buttonShape", "capsule").takeIf { s -> ANIME_BUTTON_SHAPES.any { it.first == s } } ?: "capsule"
            val buttonIcon = o.optString("buttonIcon", "dango").takeIf { it in VALID_BUTTON_ICONS } ?: "dango"
            val mascot = o.optString("mascot", "stand_blue").takeIf { m -> ANIME_STICKERS.any { it.key == m } } ?: "stand_blue"
            return AnimeThemeConfig(
                enabled = o.optBoolean("enabled", false),
                palette = palette,
                background = background,
                scrim = scrim,
                cardStyle = cardStyle,
                cardOpacity = cardOpacity,
                buttonShape = buttonShape,
                buttonIcon = buttonIcon,
                navIconsEnabled = o.optBoolean("navIconsEnabled", true),
                mascotEnabled = o.optBoolean("mascotEnabled", true),
                mascot = mascot,
                bubblesEnabled = o.optBoolean("bubblesEnabled", true),
                homeBannerEnabled = o.optBoolean("homeBannerEnabled", true),
                customIconStamp = o.optLong("customIconStamp", 0L),
                customBgStamp = o.optLong("customBgStamp", 0L),
            )
        }
    }
}
