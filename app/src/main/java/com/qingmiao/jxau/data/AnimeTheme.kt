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
    AnimePalette(
        key = "miku", label = "苍绿初音", tagline = "初音未来 · 应援葱绿",
        lightPrimary = 0xFF0D9488, lightContainer = 0xFFCCFBF1,
        darkPrimary = 0xFF5EEAD4, darkContainer = 0xFF133B3A,
        lightHeroStart = 0xFFC4F5EE, lightHeroMid = 0xFFEAFFFB, lightHeroEnd = 0xFFFFF6FA,
        darkHeroStart = 0xFF12383B, darkHeroMid = 0xFF0F2B30, darkHeroEnd = 0xFF0A1E26,
        swatch = 0xFF14B8A6, swatch2 = 0xFFF472B6,
    ),
    AnimePalette(
        key = "furina", label = "水神芙宁娜", tagline = "枫丹水色 · 蓝白礼赞",
        lightPrimary = 0xFF2563EB, lightContainer = 0xFFDBEAFE,
        darkPrimary = 0xFF93C5FD, darkContainer = 0xFF172C52,
        lightHeroStart = 0xFFC7DCFF, lightHeroMid = 0xFFEAF2FF, lightHeroEnd = 0xFFF8F5FF,
        darkHeroStart = 0xFF17294F, darkHeroMid = 0xFF111E3C, darkHeroEnd = 0xFF0B142B,
        swatch = 0xFF3B82F6, swatch2 = 0xFFC4B5FD,
    ),
    AnimePalette(
        key = "rem", label = "蕾姆晴空", tagline = "清爽晴空 · 温柔浅蓝",
        lightPrimary = 0xFF0284C7, lightContainer = 0xFFE0F2FE,
        darkPrimary = 0xFF7DD3FC, darkContainer = 0xFF0F2B46,
        lightHeroStart = 0xFFD6EEFF, lightHeroMid = 0xFFF0F8FF, lightHeroEnd = 0xFFFFF7FB,
        darkHeroStart = 0xFF152B47, darkHeroMid = 0xFF102033, darkHeroEnd = 0xFF0B1828,
        swatch = 0xFF38BDF8, swatch2 = 0xFFFDA4AF,
    ),
    AnimePalette(
        key = "sunna", label = "千夏薄荷", tagline = "妄想天使 · 薄荷歌声",
        lightPrimary = 0xFF14966F, lightContainer = 0xFFD8F8E8,
        darkPrimary = 0xFF6EE7B7, darkContainer = 0xFF123C31,
        lightHeroStart = 0xFFC8F5DF, lightHeroMid = 0xFFEFFCF5, lightHeroEnd = 0xFFFFF4F8,
        darkHeroStart = 0xFF133E33, darkHeroMid = 0xFF0E2D26, darkHeroEnd = 0xFF0B201C,
        swatch = 0xFF34D399, swatch2 = 0xFFF472B6,
    ),
    AnimePalette(
        key = "sunna_pink", label = "千夏粉樱", tagline = "猫耳茶会 · 粉樱音符",
        lightPrimary = 0xFFE04485, lightContainer = 0xFFFCE2EC,
        darkPrimary = 0xFFFFA6C9, darkContainer = 0xFF462035,
        lightHeroStart = 0xFFFFD6E7, lightHeroMid = 0xFFFFF0F6, lightHeroEnd = 0xFFF0FFF7,
        darkHeroStart = 0xFF402033, darkHeroMid = 0xFF2E1725, darkHeroEnd = 0xFF1A1F1D,
        swatch = 0xFFF472B6, swatch2 = 0xFF6EE7B7,
    ),
)


fun animePaletteOf(key: String): AnimePalette =
    ANIME_PALETTES.firstOrNull { it.key == key } ?: ThemePackRegistry.palette(key) ?: ANIME_PALETTES.first()

/** 内置背景插画（放于 res/drawable-nodpi/rimuru_bg_*.jpg），另有两种程序动态背景。 */
data class AnimeBackground(
    val key: String,
    val label: String,
    val drawableName: String?,
    val hint: String = "",
    /** 横图默认居中会裁掉两侧角色，可指定对齐方向；none/custom 未使用。 */
    val alignEnd: Boolean = false,
    val alignTop: Boolean = false,
    /** 图集系列：rimuru / miku / furina / rem / slime，用于壁纸库分组筛选 */
    val series: String = "rimuru",
    /** Safebooru 作品 ID（本地内置不联网，仅作署名溯源；非图站项留空） */
    val sourceId: String = "",
    /** 非空表示该壁纸来自在线/导入主题包（drawableName 为 null，文件在主题包目录中） */
    val packId: String = "",
) {
    val sourceUrl: String get() = if (sourceId.isBlank()) "" else "https://safebooru.org/index.php?page=post&s=view&id=$sourceId"
}

/** 壁纸系列筛选页签 */
data class AnimeBgSeries(val key: String, val label: String, val suggestedPalette: String)

val ANIME_BG_SERIES = listOf(
    AnimeBgSeries("rimuru", "萌王利姆路", "azure"),
    AnimeBgSeries("miku", "初音未来", "miku"),
    AnimeBgSeries("furina", "芙宁娜", "furina"),
    AnimeBgSeries("rem", "蕾姆", "rem"),
    AnimeBgSeries("sunna", "千夏", "sunna"),
)

/** 壁纸比例适配方式（与 AnimeThemeConfig.wallpaperFit 对应） */
val ANIME_WALLPAPER_FITS = listOf(
    "blur_fill" to "模糊底 · 完整显示",
    "paper_fit" to "纯色底 · 完整显示",
    "crop" to "铺满屏幕 · 自由构图",
)

val ANIME_BACKGROUNDS = listOf(
    AnimeBackground("none", "主题纯色", null, hint = "柔和渐变 + 漂浮史莱姆气泡", alignTop = false, series = "rimuru", sourceId = ""),
    AnimeBackground("tatami", "榻榻米双史莱姆", "rimuru_bg_tatami", hint = "治愈和风 · 两只史莱姆团子", alignTop = false, series = "rimuru", sourceId = ""),
    AnimeBackground("icecream", "晴空冰淇淋", "rimuru_bg_icecream", hint = "蓝天白云 · 双马尾萌王", alignTop = true, series = "rimuru", sourceId = ""),
    AnimeBackground("sunset", "黄昏巫女", "rimuru_bg_sunset", hint = "夕阳晚霞 · 巫女回眸", alignTop = true, series = "rimuru", sourceId = ""),
    AnimeBackground("sea", "海风物语", "rimuru_bg_sea", hint = "清爽海蓝 · 海风微拂", alignTop = false, series = "rimuru", sourceId = ""),
    AnimeBackground("starry", "魔国星空", null, hint = "动态闪烁星辰 + 魔力光晕", alignTop = false, series = "rimuru", sourceId = ""),
    AnimeBackground("custom", "相册自定义", "custom", hint = "从相册挑一张自己的壁纸", alignTop = false, series = "rimuru", sourceId = ""),
    AnimeBackground("rimuru_sky_horizon", "云端绿野", "rimuru_bg_rimuru_sky_horizon", hint = "浮空城与草原 · 治愈远景", alignTop = false, series = "rimuru", sourceId = "4051013"),
    AnimeBackground("rimuru_duo_gold", "挚友并肩", "rimuru_bg_rimuru_duo_gold", hint = "明黄底色 · 利姆路与迪亚波罗", alignTop = false, series = "rimuru", sourceId = "5319833"),
    AnimeBackground("rimuru_cape_sky", "披风与团子", "rimuru_bg_rimuru_cape_sky", hint = "蓝天白云 · 披风萌王与史莱姆", alignTop = true, series = "rimuru", sourceId = "6540776"),
    AnimeBackground("rimuru_uniform_salute", "制服比耶", "rimuru_bg_rimuru_uniform_salute", hint = "高马尾制服 · 元气登场", alignTop = false, series = "rimuru", sourceId = "4225918"),
    AnimeBackground("rimuru_cozy_nook", "午后小憩", "rimuru_bg_rimuru_cozy_nook", hint = "暖光墙角 · 慵懒睡衣萌王", alignTop = false, series = "rimuru", sourceId = "4747883"),
    AnimeBackground("rimuru_smile_close", "眯眼笑颜", "rimuru_bg_rimuru_smile_close", hint = "红围巾特写 · 超治愈笑颜", alignTop = false, series = "rimuru", sourceId = "5052212"),
    AnimeBackground("rimuru_seaside_sailor", "海风水手服", "rimuru_bg_rimuru_seaside_sailor", hint = "蔚蓝海岸 · 清爽水手服", alignTop = false, series = "rimuru", sourceId = "4734969"),
    AnimeBackground("rimuru_pink_circle", "甜粉圆舞曲", "rimuru_bg_rimuru_pink_circle", hint = "柔和粉调 · 盘腿萌王", alignTop = false, series = "rimuru", sourceId = "5323320"),
    AnimeBackground("rimuru_aqua_wave", "碧波水手服", "rimuru_bg_rimuru_aqua_wave", hint = "水色渐变 · 清透蓝调", alignTop = true, series = "rimuru", sourceId = "4300122"),
    AnimeBackground("rimuru_summer_hat", "夏日遮阳帽", "rimuru_bg_rimuru_summer_hat", hint = "元气笑容 · 明媚夏天", alignTop = false, series = "rimuru", sourceId = "6904280"),
    AnimeBackground("rimuru_desert_cape", "荒漠旅人", "rimuru_bg_rimuru_desert_cape", hint = "异域斗篷 · 冒险启程", alignTop = false, series = "rimuru", sourceId = "7178044"),
    AnimeBackground("rimuru_sakura_dango", "樱花三色团子", "rimuru_bg_rimuru_sakura_dango", hint = "落樱缤纷 · 抱着团子的萌王", alignTop = false, series = "rimuru", sourceId = "6543879"),
    AnimeBackground("rimuru_beach_sun", "海滩草帽", "rimuru_bg_rimuru_beach_sun", hint = "夏日海风 · 惊喜特写", alignTop = false, series = "rimuru", sourceId = "4696499"),
    AnimeBackground("rimuru_bubble_blue", "晴空泡泡", "rimuru_bg_rimuru_bubble_blue", hint = "清透蓝调 · 跃动水手服", alignTop = true, series = "rimuru", sourceId = "4696498"),
    AnimeBackground("rimuru_classroom_back", "教室回眸", "rimuru_bg_rimuru_classroom_back", hint = "午后窗光 · 回眸一笑", alignTop = false, series = "rimuru", sourceId = "7084956"),
    AnimeBackground("rimuru_miku_deepsea", "深海星蝶", "rimuru_bg_rimuru_miku_deepsea", hint = "幽蓝深海 · 星光与蝶翼", alignTop = false, series = "miku", sourceId = "7235141"),
    AnimeBackground("rimuru_miku_lolita", "茶会洛丽塔", "rimuru_bg_rimuru_miku_lolita", hint = "纯白底色 · 蕾丝小洋装", alignTop = false, series = "miku", sourceId = "7214140"),
    AnimeBackground("rimuru_miku_neko", "猫耳葱葱", "rimuru_bg_rimuru_miku_neko", hint = "元气猫耳 · 经典应援色", alignTop = false, series = "miku", sourceId = "7267363"),
    AnimeBackground("rimuru_miku_splash", "水花旋律", "rimuru_bg_rimuru_miku_splash", hint = "澄澈水花 · 绿宝石眼眸", alignTop = false, series = "miku", sourceId = "7314087"),
    AnimeBackground("rimuru_miku_sakura", "樱色回眸", "rimuru_bg_rimuru_miku_sakura", hint = "粉樱光斑 · 温柔特写", alignTop = false, series = "miku", sourceId = "7266753"),
    AnimeBackground("rimuru_miku_classic", "经典初音", "rimuru_bg_rimuru_miku_classic", hint = "葱绿长发 · 清爽半身像", alignTop = false, series = "miku", sourceId = "5139998"),
    AnimeBackground("rimuru_fur_bubble", "枫丹气泡", "rimuru_bg_rimuru_fur_bubble", hint = "蓝白礼服 · 轻盈跃起", alignTop = false, series = "furina", sourceId = "7475009"),
    AnimeBackground("rimuru_fur_xmas", "圣诞绒帽", "rimuru_bg_rimuru_fur_xmas", hint = "毛衣围巾 · 闭眼甜笑", alignTop = false, series = "furina", sourceId = "7459951"),
    AnimeBackground("rimuru_fur_abyss", "深海凝望", "rimuru_bg_rimuru_fur_abyss", hint = "静谧海蓝 · 光影祈祷", alignTop = false, series = "furina", sourceId = "7459850"),
    AnimeBackground("rimuru_fur_watercolor", "水彩轻舞", "rimuru_bg_rimuru_fur_watercolor", hint = "浅蓝水彩 · 清透裙摆", alignTop = true, series = "furina", sourceId = "7443113"),
    AnimeBackground("rimuru_fur_picnic", "草坪野餐", "rimuru_bg_rimuru_fur_picnic", hint = "阳光草坪 · 野餐大笑", alignTop = false, series = "furina", sourceId = "7472966"),
    AnimeBackground("rimuru_fur_snowcoat", "初雪绒衣", "rimuru_bg_rimuru_fur_snowcoat", hint = "毛绒大衣 · 冬日温柔", alignTop = false, series = "furina", sourceId = "7456307"),
    AnimeBackground("rimuru_rem_coffee", "冬日暖饮", "rimuru_bg_rimuru_rem_coffee", hint = "针织围巾 · 热咖啡香", alignTop = false, series = "rem", sourceId = "7299262"),
    AnimeBackground("rimuru_rem_bride", "白纱花嫁", "rimuru_bg_rimuru_rem_bride", hint = "纯白婚纱 · 粉玫瑰花束", alignTop = false, series = "rem", sourceId = "7244909"),
    AnimeBackground("rimuru_rem_pillow", "托腮甜梦", "rimuru_bg_rimuru_rem_pillow", hint = "粉色毛毯 · 软萌托腮", alignTop = false, series = "rem", sourceId = "7216885"),
    AnimeBackground("rimuru_rem_butterfly", "蝶落肩头", "rimuru_bg_rimuru_rem_butterfly", hint = "轻盈白裙 · 蝴蝶停驻", alignTop = false, series = "rem", sourceId = "7167479"),
    AnimeBackground("rimuru_rem_snow", "雪夜和伞", "rimuru_bg_rimuru_rem_snow", hint = "落雪长街 · 和服回眸", alignTop = false, series = "rem", sourceId = "7118814"),
    AnimeBackground("rimuru_rem_gift", "晴日礼盒", "rimuru_bg_rimuru_rem_gift", hint = "暖阳绿地 · 心意礼盒", alignTop = false, series = "rem", sourceId = "6803790"),
    AnimeBackground("rimuru_rem_maid", "经典女仆", "rimuru_bg_rimuru_rem_maid", hint = "纯白底色 · 利落女仆装", alignTop = false, series = "rem", sourceId = "6648044"),
    AnimeBackground("sunna_sky_megaphone", "晴空应援", "rimuru_bg_sunna_sky_megaphone", hint = "蔚蓝晴空 · 高举扩音器", alignTop = false, series = "sunna", sourceId = "7242436"),
    AnimeBackground("sunna_cat_tea", "猫耳茶会", "rimuru_bg_sunna_cat_tea", hint = "黑裙猫耳 · 官方交替服", alignTop = false, series = "sunna", sourceId = "6441533"),
    AnimeBackground("sunna_pink_mic", "粉樱开麦", "rimuru_bg_sunna_pink_mic", hint = "粉樱舞台 · 官方主视觉", alignTop = false, series = "sunna", sourceId = "6600621"),
    AnimeBackground("sunna_idol_night", "星夜开唱", "rimuru_bg_sunna_idol_night", hint = "紫夜舞台 · 持麦演唱", alignTop = false, series = "sunna", sourceId = "6472102"),
    AnimeBackground("sunna_slate_break", "蓝调小憩", "rimuru_bg_sunna_slate_break", hint = "雾蓝街头 · 饮料罐小憩", alignTop = false, series = "sunna", sourceId = "6441534"),
    AnimeBackground("sunna_ocean_breeze", "海风水手", "rimuru_bg_sunna_ocean_breeze", hint = "海边微风 · 水手服眨眼", alignTop = false, series = "sunna", sourceId = "6827804"),
)

/** 内置 Q 版萌王 / 史莱姆透明贴纸（放于 res/drawable-nodpi/rimuru_*.webp）。 */
data class AnimeSticker(
    val key: String,
    val label: String,
    val drawableName: String,
    val circleOk: Boolean = false,
    val group: String = "Q版",
    val sourceId: String = "",
    val series: String = "rimuru",
    /** 非空表示该贴纸来自主题包 */
    val packId: String = "",
) {
    val sourceUrl: String get() = if (sourceId.isBlank()) "" else "https://safebooru.org/index.php?page=post&s=view&id=$sourceId"
}

val ANIME_STICKERS = listOf(
    AnimeSticker("dango", "史莱姆团子", "rimuru_dango", circleOk = true, group = "史莱姆", sourceId = "6961027", series = "slime"),
    AnimeSticker("bubble", "转圈水球", "rimuru_bubble", circleOk = true, group = "史莱姆", sourceId = "6961028", series = "slime"),
    AnimeSticker("head_hug", "抱史莱姆头像", "rimuru_head_hug", circleOk = true, group = "Q版头像", sourceId = "6835221", series = "rimuru"),
    AnimeSticker("head_mask", "持面具头像", "rimuru_head_mask", circleOk = true, group = "Q版头像", sourceId = "6543884", series = "rimuru"),
    AnimeSticker("surprise", "星星眼惊讶", "rimuru_surprise", circleOk = true, group = "Q版头像", sourceId = "4734799", series = "rimuru"),
    AnimeSticker("chibi_mask", "抱史莱姆 Q 版", "rimuru_chibi_mask", circleOk = false, group = "Q版", sourceId = "6545306", series = "rimuru"),
    AnimeSticker("chibi_witch", "魔法帽 Q 版", "rimuru_chibi_witch", circleOk = false, group = "Q版", sourceId = "5139462", series = "rimuru"),
    AnimeSticker("miko", "巫女祈福 Q 版", "rimuru_miko", circleOk = false, group = "Q版", sourceId = "6545616", series = "rimuru"),
    AnimeSticker("duo", "休闲双子 Q 版", "rimuru_duo", circleOk = false, group = "Q版", sourceId = "7137131", series = "rimuru"),
    AnimeSticker("sit_slime", "头顶史莱姆立牌", "rimuru_sit_slime", circleOk = false, group = "立绘", sourceId = "5645680", series = "rimuru"),
    AnimeSticker("stand_blue", "苍蓝大衣立绘", "rimuru_stand_blue", circleOk = false, group = "立绘", sourceId = "6961644", series = "rimuru"),
    AnimeSticker("stand_black", "漆黑大衣立绘", "rimuru_stand_black", circleOk = false, group = "立绘", sourceId = "6963621", series = "rimuru"),
    AnimeSticker("water", "苍蓝水舞立绘", "rimuru_water", circleOk = false, group = "立绘", sourceId = "6961026", series = "rimuru"),
    AnimeSticker("sword", "剑气萌王立绘", "rimuru_sword", circleOk = false, group = "立绘", sourceId = "6961025", series = "rimuru"),
    AnimeSticker("maou", "紫焰魔王立绘", "rimuru_maou", circleOk = false, group = "魔王形态", sourceId = "6961043", series = "rimuru"),
    AnimeSticker("maou_dark", "暗紫魔王立绘", "rimuru_maou_dark", circleOk = false, group = "魔王形态", sourceId = "6963712", series = "rimuru"),
    AnimeSticker("rimu_crouch", "团子蹲蹲", "rimuru_rimu_crouch", circleOk = false, group = "萌王新装", sourceId = "7172920", series = "rimuru"),
    AnimeSticker("rimu_magic", "暗魔弹", "rimuru_rimu_magic", circleOk = false, group = "萌王新装", sourceId = "6945521", series = "rimuru"),
    AnimeSticker("rimu_coat", "黑执事萌王", "rimuru_rimu_coat", circleOk = false, group = "萌王新装", sourceId = "6400729", series = "rimuru"),
    AnimeSticker("rimu_maid", "女仆萌王", "rimuru_rimu_maid", circleOk = false, group = "萌王新装", sourceId = "5464617", series = "rimuru"),
    AnimeSticker("rimu_flower", "花冠祝福", "rimuru_rimu_flower", circleOk = false, group = "萌王新装", sourceId = "6204963", series = "rimuru"),
    AnimeSticker("rimu_pillow", "枕边史莱姆", "rimuru_rimu_pillow", circleOk = false, group = "萌王新装", sourceId = "6727964", series = "rimuru"),
    AnimeSticker("rimu_fox", "狐耳祈愿", "rimuru_rimu_fox", circleOk = false, group = "萌王新装", sourceId = "6753295", series = "rimuru"),
    AnimeSticker("rimu_scarf", "围巾懵懵", "rimuru_rimu_scarf", circleOk = false, group = "萌王新装", sourceId = "6839568", series = "rimuru"),
    AnimeSticker("rimu_hoodie", "卫衣宅宅", "rimuru_rimu_hoodie", circleOk = false, group = "萌王新装", sourceId = "7173030", series = "rimuru"),
    AnimeSticker("rimu_uniform", "制服抱球", "rimuru_rimu_uniform", circleOk = false, group = "萌王新装", sourceId = "7173035", series = "rimuru"),
    AnimeSticker("rimu_bowhat", "蝴蝶礼帽", "rimuru_rimu_bowhat", circleOk = false, group = "萌王新装", sourceId = "7460744", series = "rimuru"),
    AnimeSticker("rimu_bighug", "抱抱大团子", "rimuru_rimu_bighug", circleOk = false, group = "萌王新装", sourceId = "5281742", series = "rimuru"),
    AnimeSticker("rimu_curry", "女仆甜点", "rimuru_rimu_curry", circleOk = false, group = "萌王新装", sourceId = "6983673", series = "rimuru"),
    AnimeSticker("ranga", "岚牙", "rimuru_ranga", circleOk = false, group = "萌宠伙伴", sourceId = "7105241", series = "rimuru"),
    AnimeSticker("miku_star", "星愿初音", "rimuru_miku_star", circleOk = false, group = "初音 Q 版", sourceId = "6875179", series = "miku"),
    AnimeSticker("miku_sleep", "甜梦初音", "rimuru_miku_sleep", circleOk = false, group = "初音 Q 版", sourceId = "6801800", series = "miku"),
    AnimeSticker("miku_classic", "公式服 Q 版", "rimuru_miku_classic", circleOk = false, group = "初音 Q 版", sourceId = "6775967", series = "miku"),
    AnimeSticker("miku_winter", "暖冬绒帽", "rimuru_miku_winter", circleOk = false, group = "初音 Q 版", sourceId = "6775378", series = "miku"),
    AnimeSticker("miku_fairy", "森林妖精", "rimuru_miku_fairy", circleOk = false, group = "初音 Q 版", sourceId = "6774048", series = "miku"),
    AnimeSticker("miku_spring", "春日歌姬", "rimuru_miku_spring", circleOk = false, group = "初音 Q 版", sourceId = "6774040", series = "miku"),
    AnimeSticker("miku_witch", "魔女初音", "rimuru_miku_witch", circleOk = false, group = "初音 Q 版", sourceId = "6773844", series = "miku"),
    AnimeSticker("miku_kimono", "绯樱和服", "rimuru_miku_kimono", circleOk = false, group = "初音 Q 版", sourceId = "6770851", series = "miku"),
    AnimeSticker("miku_angel", "天使降临", "rimuru_miku_angel", circleOk = false, group = "初音 Q 版", sourceId = "6770570", series = "miku"),
    AnimeSticker("miku_cat", "抱猫初音", "rimuru_miku_cat", circleOk = false, group = "初音 Q 版", sourceId = "6770101", series = "miku"),
    AnimeSticker("miku_wave", "元气招手", "rimuru_miku_wave", circleOk = false, group = "初音 Q 版", sourceId = "6770106", series = "miku"),
    AnimeSticker("furina_smile", "芙芙礼帽笑", "rimuru_furina_smile", circleOk = false, group = "芙宁娜 Q 版", sourceId = "4590293", series = "furina"),
    AnimeSticker("furina_pot", "干饭芙芙", "rimuru_furina_pot", circleOk = false, group = "芙宁娜 Q 版", sourceId = "4756241", series = "furina"),
    AnimeSticker("furina_big_hat", "超大礼帽", "rimuru_furina_big_hat", circleOk = false, group = "芙宁娜 Q 版", sourceId = "4844961", series = "furina"),
    AnimeSticker("furina_cake", "蓝莓蛋糕", "rimuru_furina_cake", circleOk = false, group = "芙宁娜 Q 版", sourceId = "4844973", series = "furina"),
    AnimeSticker("furina_bubble", "浮水泡泡", "rimuru_furina_bubble", circleOk = false, group = "芙宁娜 Q 版", sourceId = "5083813", series = "furina"),
    AnimeSticker("furina_magic", "水之权能", "rimuru_furina_magic", circleOk = false, group = "芙宁娜 Q 版", sourceId = "5299317", series = "furina"),
    AnimeSticker("furina_pillow", "趴枕小憩", "rimuru_furina_pillow", circleOk = false, group = "芙宁娜 Q 版", sourceId = "6433229", series = "furina"),
    AnimeSticker("furina_parasol", "假日阳伞", "rimuru_furina_parasol", circleOk = false, group = "芙宁娜 Q 版", sourceId = "6854594", series = "furina"),
    AnimeSticker("furina_hug_hat", "抱帽小憩", "rimuru_furina_hug_hat", circleOk = false, group = "芙宁娜 Q 版", sourceId = "6921702", series = "furina"),
    AnimeSticker("furina_staff", "水神权杖", "rimuru_furina_staff", circleOk = false, group = "芙宁娜 Q 版", sourceId = "7121638", series = "furina"),
    AnimeSticker("furina_drops", "蓝水滴环绕", "rimuru_furina_drops", circleOk = false, group = "芙宁娜 Q 版", sourceId = "7121642", series = "furina"),
    AnimeSticker("rem_maid", "蕾姆女仆", "rimuru_rem_maid", circleOk = false, group = "蕾姆 Q 版", sourceId = "4231717", series = "rem"),
    AnimeSticker("rem_hello", "女仆致意", "rimuru_rem_hello", circleOk = false, group = "蕾姆 Q 版", sourceId = "4231721", series = "rem"),
    AnimeSticker("rem_turn", "回眸浅笑", "rimuru_rem_turn", circleOk = false, group = "蕾姆 Q 版", sourceId = "5751867", series = "rem"),
    AnimeSticker("rem_magic", "水蓝魔法", "rimuru_rem_magic", circleOk = false, group = "蕾姆 Q 版", sourceId = "6216823", series = "rem"),
    AnimeSticker("rem_cape", "披风小憩", "rimuru_rem_cape", circleOk = false, group = "蕾姆 Q 版", sourceId = "6851941", series = "rem"),
    AnimeSticker("rem_flower", "花环彩带", "rimuru_rem_flower", circleOk = false, group = "蕾姆 Q 版", sourceId = "5187871", series = "rem"),
    AnimeSticker("rem_ribbon", "彩带女仆", "rimuru_rem_ribbon", circleOk = false, group = "蕾姆 Q 版", sourceId = "5189955", series = "rem"),
    AnimeSticker("rem_sisters", "双子绽放", "rimuru_rem_sisters", circleOk = false, group = "蕾姆 Q 版", sourceId = "5192635", series = "rem"),
    AnimeSticker("rem_pillow", "趴趴眨眼", "rimuru_rem_pillow", circleOk = false, group = "蕾姆 Q 版", sourceId = "5817425", series = "rem"),
    AnimeSticker("slime_cuddle", "搂着史莱姆", "rimuru_slime_cuddle", circleOk = false, group = "萌王与史莱姆", sourceId = "6547596", series = "slime"),
    AnimeSticker("slime_fan", "和风扇与团子", "rimuru_slime_fan", circleOk = false, group = "萌王与史莱姆", sourceId = "6381882", series = "slime"),
    AnimeSticker("slime_winter", "冬装抱团子", "rimuru_slime_winter", circleOk = false, group = "萌王与史莱姆", sourceId = "4758465", series = "slime"),
    AnimeSticker("sunna_megaphone", "扩音应援", "rimuru_sunna_megaphone", circleOk = false, group = "千夏立绘", sourceId = "6446444", series = "sunna"),
    AnimeSticker("sunna_cat", "猫耳茶会", "rimuru_sunna_cat", circleOk = false, group = "千夏立绘", sourceId = "6446443", series = "sunna"),
    AnimeSticker("sunna_casual", "粉翼轻装", "rimuru_sunna_casual", circleOk = false, group = "千夏立绘", sourceId = "7144315", series = "sunna"),
    AnimeSticker("sunna_chibi", "甜心 Q 版", "rimuru_sunna_chibi", circleOk = false, group = "千夏 Q 版", sourceId = "6572127", series = "sunna"),
    AnimeSticker("sunna_chibi_cat", "猫耳小千夏", "rimuru_sunna_chibi_cat", circleOk = false, group = "千夏 Q 版", sourceId = "6891681", series = "sunna"),
    AnimeSticker("sunna_cry", "哭哭千夏", "rimuru_sunna_cry", circleOk = false, group = "千夏 Q 版", sourceId = "6887556", series = "sunna"),
)

val ANIME_STICKER_SERIES = listOf(
    "all" to "全部",
    "rimuru" to "萌王利姆路",
    "slime" to "史莱姆",
    "miku" to "初音未来",
    "furina" to "芙宁娜",
    "rem" to "蕾姆",
    "sunna" to "千夏",
)

fun animeStickerOf(key: String): AnimeSticker =
    ANIME_STICKERS.firstOrNull { it.key == key } ?: ThemePackRegistry.sticker(key) ?: ANIME_STICKERS.first()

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
/** 相册自定义壁纸的预模糊底图（纯 Kotlin 三次盒式模糊生成，低分辨率无锯齿） */
const val ANIME_CUSTOM_BG_BLUR_FILE = "anime_bg_custom_blur.jpg"
const val ANIME_CUSTOM_BTN_FILE = "anime_btn_custom.png"

/** 三档一键通透预设（供壁纸专属按钮速控面板与主题工坊共用，保证数值一致） */
val ANIME_UI_PRESETS = listOf(
    Triple("solid", "清晰易读", 0.92f to 0.42f),
    Triple("glass", "清透玻璃", 0.42f to 0.22f),
    Triple("pure", "纯享壁纸", 0.08f to 0.10f),
)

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
    /** 壁纸比例适配：blur_fill（模糊底完整显示，默认）/ paper_fit（纯色底完整显示）/ crop（铺满裁切可调构图） */
    val wallpaperFit: String = "blur_fill",
    /** 裁切或放大时的画面焦点 X（0.0 左 ~ 1.0 右） */
    val wallpaperFocusX: Float = 0.5f,
    /** 裁切或放大时的画面焦点 Y（0.0 上 ~ 1.0 下，竖屏插画默认 0.32 偏向人物头部） */
    val wallpaperFocusY: Float = 0.38f,
    /** 壁纸额外放大倍率 1.0 ~ 1.8（用于 crop 微调构图或在完整显示模式下放大细节） */
    val wallpaperZoom: Float = 1.0f,
    /** 信息 UI 是否全部参与壁纸透明度联动（默认开启；关闭后仅 QmCard 联动） */
    val globalUiOpacity: Boolean = true,
    /** 底部 Dock 是否跟随卡片透明度变透明（纯享壁纸展示时可更通透） */
    val dockFollowOpacity: Boolean = true,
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
        .put("wallpaperFit", wallpaperFit)
        .put("wallpaperFocusX", wallpaperFocusX.toDouble())
        .put("wallpaperFocusY", wallpaperFocusY.toDouble())
        .put("wallpaperZoom", wallpaperZoom.toDouble())
        .put("globalUiOpacity", globalUiOpacity)
        .put("dockFollowOpacity", dockFollowOpacity)

    companion object {
        private val VALID_BUTTON_ICONS = ANIME_STICKERS.map { it.key }.toSet() + "custom"

        internal fun isValidPaletteKey(p: String): Boolean =
            ANIME_PALETTES.any { it.key == p } || ThemePackIds.isPackKeySyntax(p)

        internal fun isValidBgKey(b: String): Boolean =
            ANIME_BACKGROUNDS.any { it.key == b } || ThemePackIds.isPackKeySyntax(b)

        internal fun isValidStickerKey(k: String): Boolean =
            k in VALID_BUTTON_ICONS || ANIME_STICKERS.any { it.key == k } || ThemePackIds.isPackKeySyntax(k)

        fun fromJson(o: JSONObject?): AnimeThemeConfig {
            if (o == null) return AnimeThemeConfig()
            val palette = o.optString("palette", "azure").takeIf { isValidPaletteKey(it) } ?: "azure"
            val background = o.optString("background", "tatami").takeIf { isValidBgKey(it) } ?: "tatami"
            val scrim = runCatching { o.optDouble("scrim", 0.42).toFloat() }.getOrDefault(0.42f).coerceIn(0.0f, 0.85f)
                .takeIf { it.isFinite() } ?: 0.42f
            val cardStyle = o.optString("cardStyle", "glass").takeIf { s -> ANIME_CARD_STYLES.any { it.first == s } } ?: "glass"
            val cardOpacity = runCatching { o.optDouble("cardOpacity", 0.90).toFloat() }.getOrDefault(0.90f).coerceIn(0.05f, 1.0f)
                .takeIf { it.isFinite() } ?: 0.90f
            val wallpaperFit = o.optString("wallpaperFit", "blur_fill").takeIf { s -> ANIME_WALLPAPER_FITS.any { it.first == s } } ?: "blur_fill"
            val focusX = runCatching { o.optDouble("wallpaperFocusX", 0.5).toFloat() }.getOrDefault(0.5f).coerceIn(0.0f, 1.0f)
                .takeIf { it.isFinite() } ?: 0.5f
            val focusY = runCatching { o.optDouble("wallpaperFocusY", 0.38).toFloat() }.getOrDefault(0.38f).coerceIn(0.0f, 1.0f)
                .takeIf { it.isFinite() } ?: 0.38f
            val zoom = runCatching { o.optDouble("wallpaperZoom", 1.0).toFloat() }.getOrDefault(1.0f).coerceIn(1.0f, 1.8f)
                .takeIf { it.isFinite() } ?: 1.0f
            val buttonShape = o.optString("buttonShape", "capsule").takeIf { s -> ANIME_BUTTON_SHAPES.any { it.first == s } } ?: "capsule"
            val buttonIcon = o.optString("buttonIcon", "dango").takeIf { isValidStickerKey(it) } ?: "dango"
            val mascot = o.optString("mascot", "stand_blue").takeIf { isValidStickerKey(it) } ?: "stand_blue"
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
                wallpaperFit = wallpaperFit,
                wallpaperFocusX = focusX,
                wallpaperFocusY = focusY,
                wallpaperZoom = zoom,
                globalUiOpacity = o.optBoolean("globalUiOpacity", true),
                dockFollowOpacity = o.optBoolean("dockFollowOpacity", true),
            )
        }
    }
}


/** 当前是否处于「高透壁纸展示」状态（透明度低于 0.35 视为纯享展示态，需配合轻柔光保证文字可读）。 */
fun AnimeThemeConfig.isPureShowcase(): Boolean = enabled && cardOpacity < 0.35f

/** QmCard / 其它卡片表面使用的实际不透明度（未开启主题时恒为 1）。 */
fun AnimeThemeConfig.effectiveCardAlpha(backdropActive: Boolean): Float {
    if (!enabled || !backdropActive) return 1f
    return cardOpacity.coerceIn(0.05f, 1.0f)
}


/** 当前二次元主题对应的角色系列 key（miku / furina / rem / sunna / slime / rimuru），优先看壁纸系列，其次看配色。 */
fun animeCharacterKey(config: AnimeThemeConfig): String {
    ThemePackRegistry.packOfKey(config.background)?.let { return it.manifest.seriesKey }
    ThemePackRegistry.packOfKey(config.palette)?.let { return it.manifest.seriesKey }
    val bgSeries = ANIME_BACKGROUNDS.firstOrNull { it.key == config.background }?.series
    if (bgSeries == "miku" || bgSeries == "furina" || bgSeries == "rem" || bgSeries == "sunna") return bgSeries
    if (config.palette in setOf("miku", "furina", "rem")) return config.palette
    if (config.palette == "sunna" || config.palette == "sunna_pink") return "sunna"
    if (config.palette == "slime") return "slime"
    return "rimuru"
}

fun animeCharacterBadgeLabel(config: AnimeThemeConfig): String {
    val key = animeCharacterKey(config)
    ThemePackRegistry.packBySeries(key)?.let { return it.manifest.badgeLabel.ifBlank { it.manifest.name } }
    return when (key) {
        "miku" -> "初音未来"
        "furina" -> "芙宁娜"
        "rem" -> "蕾姆"
        "sunna" -> "千夏"
        "slime" -> "史莱姆"
        else -> "萌王利姆路"
    }
}

/**
 * 底部 Dock 五个槽位的贴纸 key（依次：首页、课表、服务、我的、右侧主题工坊）。
 * 首页使用用户自选按键图案，其余槽位随当前角色系列自动切换，避免切到初音/芙宁娜/蕾姆仍显示萌王头像。
 */
fun animeDockStickerKeys(config: AnimeThemeConfig): List<String> {
    val pack = ThemePackRegistry.packBySeries(animeCharacterKey(config))
    if (pack != null) {
        val pool = (pack.dockKeys() + pack.runtimeStickers.map { it.key } + pack.defaultMascotKey()).distinct()
        val rest = pool.filter { it != config.buttonIcon }.take(4).toMutableList()
        val fallbacks = listOf("dango", "bubble", "head_hug", "head_mask", "chibi_mask")
        var fi = 0
        while (rest.size < 4 && fi < fallbacks.size) {
            val f = fallbacks[fi++]
            if (f != config.buttonIcon && f !in rest) rest.add(f)
        }
        return listOf(config.buttonIcon) + rest.take(4)
    }
    return when (animeCharacterKey(config)) {
    "miku" -> listOf(config.buttonIcon, "miku_wave", "miku_star", "miku_cat", "miku_classic")
    "furina" -> listOf(config.buttonIcon, "furina_smile", "furina_bubble", "furina_cake", "furina_staff")
    "rem" -> listOf(config.buttonIcon, "rem_maid", "rem_flower", "rem_turn", "rem_magic")
    "sunna" -> listOf(config.buttonIcon, "sunna_cat", "sunna_chibi", "sunna_cry", "sunna_megaphone")
    else -> listOf(
        config.buttonIcon,
        if (config.buttonIcon == "head_hug") "head_mask" else "head_hug",
        "bubble",
        if (config.buttonIcon == "head_mask") "head_hug" else "head_mask",
        if (config.buttonIcon == "chibi_mask") "chibi_witch" else "chibi_mask",
    )
}
}

/** 角色主题名称（供主题工坊标题、首页横幅与控制台统一调用）。 */
fun animeCharacterLabel(config: AnimeThemeConfig): String = animeCharacterBadgeLabel(config)

/** 各角色系列推荐的默认看板娘贴纸 key（切换角色配色/壁纸时自动跟随，避免千夏主题挂着史莱姆）。 */
fun animeDefaultMascotForSeries(series: String): String {
    ThemePackRegistry.packBySeries(series)?.let { return it.defaultMascotKey() }
    return when (series) {
        "miku" -> "miku_star"
        "furina" -> "furina_smile"
        "rem" -> "rem_maid"
        "sunna" -> "sunna_cat"
        "slime" -> "dango"
        else -> "head_hug"
    }
}

/** 按角色系列定制的看板娘台词（纯函数，便于测试与多角色主题联动）。 */
fun animeMascotQuips(paletteOrSeriesKey: String): List<String> {
    ThemePackRegistry.quipsOf(paletteOrSeriesKey)?.let { return it }
    return when (paletteOrSeriesKey) {
    "sunna", "sunna_pink" -> listOf(
        "唔……站在台前什么的还是太紧张了，不过为了你可以试试！",
        "新写的旋律想在课后弹给你听，不许提前跑掉哦。",
        "上课铃响了！扩音器借你喊一句：今天绝对不迟到～",
        "作曲卡壳的时候就去吃颗糖吧，薄荷味的分你一半。",
        "才、才不是特意戴猫耳给你看呢，这是演出服啦！",
    )
    "miku" -> listOf(
        "39！今天也要一起元气满满地唱歌哦～",
        "葱葱人集合！课表满满的也要记得吃饭～",
        "把你心里的旋律，唱给我听吧♪",
        "MIKU 魔法：今天不挂科，考试全会！",
        "蓝色双马尾已就位，出发去教室啦！",
    )
    "furina" -> listOf(
        "哼哼～见证枫丹大明星的精彩瞬间吧！",
        "今日份的甜点，不如来一块小蛋糕？",
        "众水、众方、众民与众律法的女王在此！",
        "别紧张，有我在，茶话会随时开场～",
        "看课表也要保持优雅哦，我的观众！",
    )
    "rem" -> listOf(
        "雷姆会一直陪在你身边的。",
        "如果累了，就稍微休息一下吧，雷姆在。",
        "今天也要平安回家哦，雷姆会等你的。",
        "蕾姆泡好了红茶，记得趁热喝～",
        "从零开始也没关系，雷姆相信你能做到。",
    )
    else -> listOf(
        "唔姆~ 今天也要加油哦！",
        "江农的课表，就交给我来守护！",
        "魔国联邦助手指令：记得多喝水～",
        "天气这么好，一起去吃冰淇淋吧！",
        "史莱姆模式启动，电量已充满～",
    )
    }
}

/** 合并内置与已安装主题包后的动态列表（包增删时读 ThemePackRegistry.revision 触发重组）。 */
fun allAnimePalettes(): List<AnimePalette> = ANIME_PALETTES + ThemePackRegistry.allPalettes()
fun allAnimeBackgrounds(): List<AnimeBackground> = ANIME_BACKGROUNDS + ThemePackRegistry.allBackgrounds()
fun allAnimeStickers(): List<AnimeSticker> = ANIME_STICKERS + ThemePackRegistry.allStickers()
fun allAnimeBgSeries(): List<AnimeBgSeries> = ANIME_BG_SERIES + ThemePackRegistry.allBgSeries()
fun allAnimeStickerSeries(): List<Pair<String, String>> = ANIME_STICKER_SERIES + ThemePackRegistry.allStickerSeries()

fun animeBackgroundOf(key: String): AnimeBackground =
    ANIME_BACKGROUNDS.firstOrNull { it.key == key } ?: ThemePackRegistry.background(key) ?: ANIME_BACKGROUNDS.first()

/** 若某角色系列（含主题包系列 "tp_<id>"）存在对应建议配色，返回建议配色 key；无则 null。 */
fun suggestedPaletteForBgSeries(series: String): String? {
    ThemePackRegistry.packBySeries(series)?.let { return it.defaultPaletteKey() }
    return ANIME_BG_SERIES.firstOrNull { it.key == series }?.suggestedPalette
}
