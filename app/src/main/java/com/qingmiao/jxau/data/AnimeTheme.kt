package com.qingmiao.jxau.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

/**
 * 二次元主题配色。
 * v2.34.0 起不再内置角色主题配色，全部配色来自在线下载的主题包或用户 DIY 配色。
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
) {
    fun toJson(): JSONObject = JSONObject()
        .put("key", key)
        .put("label", label)
        .put("tagline", tagline)
        .put("lightPrimary", lightPrimary and 0xFFFFFFFFL)
        .put("lightContainer", lightContainer and 0xFFFFFFFFL)
        .put("darkPrimary", darkPrimary and 0xFFFFFFFFL)
        .put("darkContainer", darkContainer and 0xFFFFFFFFL)
        .put("lightHeroStart", lightHeroStart and 0xFFFFFFFFL)
        .put("lightHeroMid", lightHeroMid and 0xFFFFFFFFL)
        .put("lightHeroEnd", lightHeroEnd and 0xFFFFFFFFL)
        .put("darkHeroStart", darkHeroStart and 0xFFFFFFFFL)
        .put("darkHeroMid", darkHeroMid and 0xFFFFFFFFL)
        .put("darkHeroEnd", darkHeroEnd and 0xFFFFFFFFL)
        .put("swatch", swatch and 0xFFFFFFFFL)
        .put("swatch2", swatch2 and 0xFFFFFFFFL)

    companion object {
        fun fromJson(o: JSONObject?): AnimePalette? {
            if (o == null) return null
            val key = o.optString("key", "").trim().takeIf { it.isNotEmpty() } ?: return null
            fun c(k: String, def: Long) = runCatching { o.optLong(k, def) and 0xFFFFFFFFL }.getOrDefault(def)
            val lp = c("lightPrimary", 0xFF2563EB)
            val sc = c("swatch", lp)
            return AnimePalette(
                key = key,
                label = o.optString("label", "自定义配色").ifBlank { "自定义配色" }.take(24),
                tagline = o.optString("tagline", "我的 DIY 配色").take(40),
                lightPrimary = lp,
                lightContainer = c("lightContainer", 0xFFDBEAFE),
                darkPrimary = c("darkPrimary", 0xFF93C5FD),
                darkContainer = c("darkContainer", 0xFF172C52),
                lightHeroStart = c("lightHeroStart", 0xFFDCEBFF),
                lightHeroMid = c("lightHeroMid", 0xFFF0F6FF),
                lightHeroEnd = c("lightHeroEnd", 0xFFF8FAFF),
                darkHeroStart = c("darkHeroStart", 0xFF162641),
                darkHeroMid = c("darkHeroMid", 0xFF101B30),
                darkHeroEnd = c("darkHeroEnd", 0xFF0B1322),
                swatch = sc,
                swatch2 = c("swatch2", 0xFF60A5FA),
            )
        }
    }
}

/** 内置角色配色已迁至线上主题商店；保留空列表常量仅为源码兼容。 */
val ANIME_PALETTES: List<AnimePalette> = emptyList()

/** 未选择/未命中配色时的中性回退配色（不在工坊列表展示，绝不指向内置角色图）。 */
val FALLBACK_ANIME_PALETTE = AnimePalette(
    key = "__fallback_palette__",
    label = "清透默认蓝",
    tagline = "未指定配色时的中性色",
    lightPrimary = 0xFF2563EB,
    lightContainer = 0xFFDBEAFE,
    darkPrimary = 0xFF93C5FD,
    darkContainer = 0xFF172C52,
    lightHeroStart = 0xFFDCEBFF,
    lightHeroMid = 0xFFF0F6FF,
    lightHeroEnd = 0xFFF8FAFF,
    darkHeroStart = 0xFF162641,
    darkHeroMid = 0xFF101B30,
    darkHeroEnd = 0xFF0B1322,
    swatch = 0xFF3B82F6,
    swatch2 = 0xFF60A5FA,
)

/** 用户 DIY 自定义配色运行时注册表（由 AppSettings.animeTheme.customPalettes 同步）。 */
object AnimeCustomPaletteRegistry {
    @Volatile
    private var customList: List<AnimePalette> = emptyList()

    val palettes: List<AnimePalette> get() = customList

    fun sync(list: List<AnimePalette>) {
        customList = list.filter { it.key.startsWith("diy_") }.take(30)
    }

    fun palette(key: String): AnimePalette? = customList.firstOrNull { it.key == key }
}

/**
 * 旧版内置角色主题 key → 线上主题包 ID 的映射。
 * 线上经典迁移包的局部 key 与旧内置 key 完全一致（tp_<packId>_<oldKey>），
 * 因此包安装后旧配置无需修改即可自动 100% 命中原配色/壁纸/贴纸！
 */
object LegacyBuiltinThemeMigration {
    val LEGACY_PACK_IDS = listOf("rimuru", "miku", "furina", "rem", "sunna")

    val palettePack: Map<String, String> = mapOf(
        "azure" to "rimuru", "slime" to "rimuru", "sakura" to "rimuru", "maou" to "rimuru", "mint" to "rimuru",
        "miku" to "miku", "furina" to "furina", "rem" to "rem",
        "sunna" to "sunna", "sunna_pink" to "sunna",
    )

    private val rimuruBgs = setOf(
        "tatami", "icecream", "sunset", "sea",
        "rimuru_sky_horizon", "rimuru_duo_gold", "rimuru_cape_sky", "rimuru_uniform_salute", "rimuru_cozy_nook",
        "rimuru_smile_close", "rimuru_seaside_sailor", "rimuru_pink_circle", "rimuru_aqua_wave", "rimuru_summer_hat",
        "rimuru_desert_cape", "rimuru_sakura_dango", "rimuru_beach_sun", "rimuru_bubble_blue", "rimuru_classroom_back",
    )
    private val mikuBgs = setOf(
        "rimuru_miku_deepsea", "rimuru_miku_lolita", "rimuru_miku_neko", "rimuru_miku_splash",
        "rimuru_miku_sakura", "rimuru_miku_classic",
    )
    private val furinaBgs = setOf(
        "rimuru_fur_bubble", "rimuru_fur_xmas", "rimuru_fur_abyss",
        "rimuru_fur_watercolor", "rimuru_fur_picnic", "rimuru_fur_snowcoat",
    )
    private val remBgs = setOf(
        "rimuru_rem_coffee", "rimuru_rem_bride", "rimuru_rem_pillow",
        "rimuru_rem_butterfly", "rimuru_rem_snow", "rimuru_rem_gift", "rimuru_rem_maid",
    )
    private val sunnaBgs = setOf(
        "sunna_sky_megaphone", "sunna_cat_tea", "sunna_pink_mic",
        "sunna_idol_night", "sunna_slate_break", "sunna_ocean_breeze",
    )

    val bgPack: Map<String, String> = buildMap {
        rimuruBgs.forEach { put(it, "rimuru") }
        mikuBgs.forEach { put(it, "miku") }
        furinaBgs.forEach { put(it, "furina") }
        remBgs.forEach { put(it, "rem") }
        sunnaBgs.forEach { put(it, "sunna") }
    }

    private val slimeStickers = setOf("dango", "bubble", "slime_cuddle", "slime_fan", "slime_winter")
    private val rimuruStickers = setOf(
        "head_hug", "head_mask", "surprise", "chibi_mask", "chibi_witch", "miko", "duo", "sit_slime",
        "stand_blue", "stand_black", "water", "sword", "maou", "maou_dark",
        "rimu_crouch", "rimu_magic", "rimu_coat", "rimu_maid", "rimu_flower", "rimu_pillow", "rimu_fox",
        "rimu_scarf", "rimu_hoodie", "rimu_uniform", "rimu_bowhat", "rimu_bighug", "rimu_curry", "ranga",
    )
    val stickerPack: Map<String, String> = buildMap {
        (slimeStickers + rimuruStickers).forEach { put(it, "rimuru") }
        listOf(
            "miku_star", "miku_sleep", "miku_classic", "miku_winter", "miku_fairy", "miku_spring",
            "miku_witch", "miku_kimono", "miku_angel", "miku_cat", "miku_wave",
        ).forEach { put(it, "miku") }
        listOf(
            "furina_smile", "furina_pot", "furina_big_hat", "furina_cake", "furina_bubble", "furina_magic",
            "furina_pillow", "furina_parasol", "furina_hug_hat", "furina_staff", "furina_drops",
        ).forEach { put(it, "furina") }
        listOf(
            "rem_maid", "rem_hello", "rem_turn", "rem_magic", "rem_cape", "rem_flower", "rem_ribbon",
            "rem_sisters", "rem_pillow",
        ).forEach { put(it, "rem") }
        listOf(
            "sunna_megaphone", "sunna_cat", "sunna_casual", "sunna_chibi", "sunna_chibi_cat", "sunna_cry",
        ).forEach { put(it, "sunna") }
    }

    fun isLegacyPaletteKey(key: String): Boolean = palettePack.containsKey(key)
    fun isLegacyBgKey(key: String): Boolean = bgPack.containsKey(key)
    fun isLegacyStickerKey(key: String): Boolean = stickerPack.containsKey(key)

    fun packIdForLegacyKey(key: String): String? =
        palettePack[key] ?: bgPack[key] ?: stickerPack[key]

    /** 若某主题包已安装，把旧内置 key 解析为包内全 key；否则原样返回。 */
    fun resolveInstalledFullKey(key: String, kind: String): String {
        val pid = packIdForLegacyKey(key) ?: return key
        val belongs = when (kind) {
            "palette" -> palettePack[key] == pid
            "bg" -> bgPack[key] == pid
            else -> stickerPack[key] == pid
        }
        if (!belongs) return key
        return if (ThemePackRegistry.pack(pid) != null) ThemePackIds.fullKey(pid, key) else key
    }

    /** 从 tp_ key 中提取包 ID（支持含下划线的包 ID，已知 ID 优先最长匹配）。 */
    fun extractPackIdFromKey(key: String, knownIds: Set<String> = emptySet()): String? {
        if (!key.startsWith("tp_")) return null
        ThemePackRegistry.packOfKey(key)?.let { return it.manifest.id }
        val candidates = (knownIds + LEGACY_PACK_IDS + ThemePackRegistry.all().map { it.manifest.id })
            .filter { it.isNotBlank() && key.startsWith("tp_${it}_") }
            .sortedByDescending { it.length }
        if (candidates.isNotEmpty()) return candidates.first()
        // 兜底：无法得知 local 边界时不猜测含下划线的部分，返回空让上层用 knownIds
        return null
    }

    /** 当前配置引用了哪些「线上经典包 / 未安装包」可用于一键找回。 */
    fun legacyPackIdsReferencedBy(config: AnimeThemeConfig): List<String> {
        val out = LinkedHashSet<String>()
        val palPid = when {
            palettePack.containsKey(config.palette) -> palettePack[config.palette]
            ThemePackIds.isPackKeySyntax(config.palette) -> extractPackIdFromKey(config.palette)
            else -> null
        }
        val bgPid = when {
            bgPack.containsKey(config.background) -> bgPack[config.background]
            ThemePackIds.isPackKeySyntax(config.background) -> extractPackIdFromKey(config.background)
            else -> null
        }
        val stPid = when {
            stickerPack.containsKey(config.mascot) -> stickerPack[config.mascot]
            ThemePackIds.isPackKeySyntax(config.mascot) -> extractPackIdFromKey(config.mascot)
            else -> null
        }
        val btnPid = when {
            stickerPack.containsKey(config.buttonIcon) -> stickerPack[config.buttonIcon]
            ThemePackIds.isPackKeySyntax(config.buttonIcon) -> extractPackIdFromKey(config.buttonIcon)
            else -> null
        }
        listOf(palPid, bgPid, stPid, btnPid).filterNotNull().forEach { pid ->
            if (ThemePackRegistry.pack(pid) == null) out.add(pid)
        }
        return out.toList()
    }

    /** 经典包 id 对应的中文名（供找回横幅展示）。 */
    fun legacyPackLabel(id: String): String = when (id) {
        "rimuru" -> "萌王利姆路（含史莱姆）"
        "miku" -> "初音未来"
        "furina" -> "芙宁娜"
        "rem" -> "蕾姆"
        "sunna" -> "千夏"
        else -> id
    }
}

/**
 * 内置背景只保留三种「非角色基础壁纸」（纯色渐变 / 程序星空 / 相册自定义），无需下载即可使用。
 * 所有角色插画壁纸均来自在线主题包。
 */
data class AnimeBackground(
    val key: String,
    val label: String,
    val drawableName: String?,
    val hint: String = "",
    /** 横图默认居中会裁掉两侧角色，可指定对齐方向；none/custom 未使用。 */
    val alignEnd: Boolean = false,
    val alignTop: Boolean = false,
    /** 图集系列：基础壁纸为 basic，主题包壁纸为 tp_<packId> */
    val series: String = "basic",
    /** Safebooru 作品 ID（非图站项留空） */
    val sourceId: String = "",
    /** 非空表示该壁纸来自在线/导入主题包（drawableName 为 null，文件在主题包目录中） */
    val packId: String = "",
) {
    val sourceUrl: String get() = if (sourceId.isBlank()) "" else "https://safebooru.org/index.php?page=post&s=view&id=$sourceId"
}

data class AnimeBgSeries(val key: String, val label: String, val suggestedPalette: String)

val ANIME_BG_SERIES: List<AnimeBgSeries> = emptyList()

val ANIME_WALLPAPER_FITS = listOf(
    "blur_fill" to "模糊底 · 完整显示",
    "paper_fit" to "纯色底 · 完整显示",
    "crop" to "铺满屏幕 · 自由构图",
)

/** 非角色基础壁纸（永远可用，不依赖主题包下载）。 */
val ANIME_BASIC_BACKGROUNDS = listOf(
    AnimeBackground("none", "主题纯色", null, hint = "柔和渐变 + 氛围粒子（无需下载）", alignTop = false, series = "basic", sourceId = ""),
    AnimeBackground("starry", "动态星空", null, hint = "动态闪烁星辰 + 星云光晕（无需下载）", alignTop = false, series = "basic", sourceId = ""),
    AnimeBackground("custom", "相册自定义", "custom", hint = "从相册挑一张自己的壁纸", alignTop = false, series = "basic", sourceId = ""),
)

val ANIME_BACKGROUNDS: List<AnimeBackground> = ANIME_BASIC_BACKGROUNDS

data class AnimeSticker(
    val key: String,
    val label: String,
    val drawableName: String,
    val circleOk: Boolean = false,
    val group: String = "Q版",
    val sourceId: String = "",
    val series: String = "basic",
    /** 非空表示该贴纸来自主题包 */
    val packId: String = "",
) {
    val sourceUrl: String get() = if (sourceId.isBlank()) "" else "https://safebooru.org/index.php?page=post&s=view&id=$sourceId"
}

/** 内置角色贴纸已迁至线上主题包；保留空列表常量仅为源码兼容。 */
val ANIME_STICKERS: List<AnimeSticker> = emptyList()

val ANIME_STICKER_SERIES: List<Pair<String, String>> = listOf("all" to "全部")

/** 未指定贴纸时的安全空对象（不渲染任何内置角色图片）。 */
val EMPTY_ANIME_STICKER = AnimeSticker(
    key = "__empty_sticker__",
    label = "未指定贴纸",
    drawableName = "",
    circleOk = true,
    group = "默认",
    series = "basic",
)

/** 把任意贴纸引用（tp_ 全 key / 旧内置 key / custom / 空）解析成当前可加载的实际 key。 */
fun resolveStickerKey(key: String): String {
    if (key.isBlank() || key == "custom") return key
    ThemePackRegistry.sticker(key)?.let { return it.key }
    if (ThemePackIds.isPackKeySyntax(key)) {
        // 包已安装但前缀匹配需精确：直接查 stickerFile
        if (ThemePackRegistry.stickerFile(key) != null) return key
        return key
    }
    return LegacyBuiltinThemeMigration.resolveInstalledFullKey(key, "sticker")
}

fun animeStickerOf(key: String): AnimeSticker {
    if (key.isBlank()) return EMPTY_ANIME_STICKER
    ThemePackRegistry.sticker(key)?.let { return it }
    if (ThemePackIds.isPackKeySyntax(key) && ThemePackRegistry.stickerFile(key) != null) {
        return AnimeSticker(key = key, label = "主题包贴纸", drawableName = "", packId = ThemePackIds.extractPackIdFallback(key).orEmpty())
    }
    if (LegacyBuiltinThemeMigration.isLegacyStickerKey(key)) {
        val pid = LegacyBuiltinThemeMigration.stickerPack[key]
        if (pid != null) {
            val full = ThemePackIds.fullKey(pid, key)
            ThemePackRegistry.sticker(full)?.let { return it }
        }
    }
    return EMPTY_ANIME_STICKER
}

private fun ThemePackIds.extractPackIdFallback(key: String): String? =
    LegacyBuiltinThemeMigration.extractPackIdFromKey(key)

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

val ANIME_PARTICLE_STYLES = listOf(
    "off" to "无装饰",
    "bubbles" to "柔光气泡",
    "sakura" to "樱花飘落",
    "stars" to "星光点点",
    "snow" to "冬日飘雪",
    "hearts" to "心动甜心",
)

val ANIME_SCRIM_TINTS = listOf(
    "auto" to "跟随明暗",
    "primary" to "主题主色",
    "warm" to "暖阳暖色",
    "cool" to "冰川冷色",
    "custom" to "自选颜色",
)

val ANIME_MASCOT_POSITIONS = listOf(
    "bottom_end" to "右下角",
    "bottom_start" to "左下角",
    "center_end" to "右侧中部",
    "center_start" to "左侧中部",
)

val ANIME_MASCOT_BUBBLE_MODES = listOf(
    "click" to "点我说话",
    "auto" to "定时搭话",
    "off" to "安静陪伴",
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
 * 二次元主题配置，随 AppSettings 一同 JSON 备份。
 * 默认关闭：未开启时不改变任何现有视觉，老用户升级完全无感。
 * v2.34.0 起：角色壁纸/配色/贴纸全部来自在线主题包（或 DIY），内置列表清空。
 */
data class AnimeThemeConfig(
    val enabled: Boolean = false,
    /** 配色 key：已安装包内 key（tp_...）、DIY 配色 key（diy_...）或旧内置 key（自动映射已安装包） */
    val palette: String = "azure",
    /** 背景 key：基础壁纸 none/starry/custom、包内壁纸 tp_... 或旧内置 key */
    val background: String = "none",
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
    /** 底部 Dock 导航图标使用主题贴纸 */
    val navIconsEnabled: Boolean = true,
    /** 屏幕悬浮看板娘挂件 */
    val mascotEnabled: Boolean = true,
    /** 看板娘贴纸 key */
    val mascot: String = "stand_blue",
    /** 背景漂浮气泡装饰（兼容旧版开关；新粒子样式由 particleStyle 控制） */
    val bubblesEnabled: Boolean = true,
    /** 首页主题横幅 */
    val homeBannerEnabled: Boolean = true,
    /** 自选按钮图案文件更新戳 */
    val customIconStamp: Long = 0L,
    /** 自选背景文件更新戳 */
    val customBgStamp: Long = 0L,
    /** 壁纸比例适配：blur_fill / paper_fit / crop */
    val wallpaperFit: String = "blur_fill",
    /** 裁切或放大时的画面焦点 X（0.0 左 ~ 1.0 右） */
    val wallpaperFocusX: Float = 0.5f,
    /** 裁切或放大时的画面焦点 Y（0.0 上 ~ 1.0 下） */
    val wallpaperFocusY: Float = 0.38f,
    /** 壁纸额外放大倍率 1.0 ~ 1.8 */
    val wallpaperZoom: Float = 1.0f,
    /** 信息 UI 是否全部参与壁纸透明度联动 */
    val globalUiOpacity: Boolean = true,
    /** 底部 Dock 是否跟随卡片透明度变透明 */
    val dockFollowOpacity: Boolean = true,
    // ---- v2.34.0 大师自定义扩展 ----
    /** 用户 DIY 配色列表（随配置保存与备份） */
    val customPalettes: List<AnimePalette> = emptyList(),
    /** 卡片圆角 dp，-1 表示按 cardStyle 自动（8~36 自定义） */
    val cardCornerDp: Float = -1f,
    /** 卡片描边强度，-1 表示按风格自动（0~1 自定义，0 为无边框） */
    val cardBorderAlpha: Float = -1f,
    /** 壁纸遮罩色调：auto / primary / warm / cool / custom */
    val scrimTint: String = "auto",
    /** 自定义遮罩色 ARGB（scrimTint == custom 时生效） */
    val scrimTintColor: Long = 0xFFFFFFFF,
    /** 漂浮粒子样式：off / bubbles / sakura / stars / snow / hearts */
    val particleStyle: String = "bubbles",
    /** 粒子密度与尺寸倍率 0.3~2.0 */
    val particleIntensity: Float = 1.0f,
    /** 粒子运动速度倍率 0.4~2.2 */
    val particleSpeed: Float = 1.0f,
    /** 看板娘大小倍率 0.55~1.9 */
    val mascotScale: Float = 1.0f,
    /** 看板娘停靠位置：bottom_end / bottom_start / center_end / center_start */
    val mascotPosition: String = "bottom_end",
    /** 看板娘水平偏移 dp（-120~120，正向右） */
    val mascotOffsetX: Float = 0f,
    /** 看板娘垂直偏移 dp（-280~160，正向下） */
    val mascotOffsetY: Float = 0f,
    /** 看板娘水平镜像翻转（让角色面向屏幕内） */
    val mascotMirror: Boolean = false,
    /** 看板娘倾斜角度（-25~25 度） */
    val mascotRotation: Float = 0f,
    /** 看板娘不透明度 0.25~1.0 */
    val mascotOpacity: Float = 1.0f,
    /** 看板娘上下呼吸漂浮动画 */
    val mascotFloatEnabled: Boolean = true,
    /** 看板娘气泡模式：click / auto / off */
    val mascotBubbleMode: String = "click",
    /** 自定义专属台词（换行或 | 分隔；非空时优先于主题包台词随机展示） */
    val customQuips: String = "",
    /** 看板娘下方角色小名牌是否显示 */
    val mascotShowBadge: Boolean = true,
    /** 按键贴纸图案缩放 0.75~1.35 */
    val buttonIconScale: Float = 1.0f,
    /** 底部 Dock 是否显示文字标签（关闭即纯图标沉浸模式） */
    val dockShowLabels: Boolean = true,
) {
    fun customQuipsList(): List<String> =
        customQuips.split('\n', '|').map { it.trim().take(80) }.filter { it.isNotBlank() }.take(60)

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
        .put("customPalettes", JSONArray().also { arr -> customPalettes.take(30).forEach { arr.put(it.toJson()) } })
        .put("cardCornerDp", cardCornerDp.toDouble())
        .put("cardBorderAlpha", cardBorderAlpha.toDouble())
        .put("scrimTint", scrimTint)
        .put("scrimTintColor", scrimTintColor and 0xFFFFFFFFL)
        .put("particleStyle", particleStyle)
        .put("particleIntensity", particleIntensity.toDouble())
        .put("particleSpeed", particleSpeed.toDouble())
        .put("mascotScale", mascotScale.toDouble())
        .put("mascotPosition", mascotPosition)
        .put("mascotOffsetX", mascotOffsetX.toDouble())
        .put("mascotOffsetY", mascotOffsetY.toDouble())
        .put("mascotMirror", mascotMirror)
        .put("mascotRotation", mascotRotation.toDouble())
        .put("mascotOpacity", mascotOpacity.toDouble())
        .put("mascotFloatEnabled", mascotFloatEnabled)
        .put("mascotBubbleMode", mascotBubbleMode)
        .put("customQuips", customQuips.take(3000))
        .put("mascotShowBadge", mascotShowBadge)
        .put("buttonIconScale", buttonIconScale.toDouble())
        .put("dockShowLabels", dockShowLabels)

    /** 导出分享配方码（JXAU1:Base64URL(JSON)）。 */
    fun exportShareCode(): String {
        val raw = toJson().toString().toByteArray(Charsets.UTF_8)
        return "JXAU1:" + Base64.getUrlEncoder().withoutPadding().encodeToString(raw)
    }

    companion object {
        internal fun isValidPaletteKey(p: String): Boolean =
            p.isEmpty() || p.startsWith("diy_") || p in AnimeCustomPaletteRegistry.palettes.map { it.key } ||
                LegacyBuiltinThemeMigration.isLegacyPaletteKey(p) ||
                ANIME_PALETTES.any { it.key == p } || ThemePackIds.isPackKeySyntax(p)

        internal fun isValidBgKey(b: String): Boolean =
            b == "none" || b == "starry" || b == "custom" || b == "" ||
                LegacyBuiltinThemeMigration.isLegacyBgKey(b) ||
                ANIME_BACKGROUNDS.any { it.key == b } || ThemePackIds.isPackKeySyntax(b)

        internal fun isValidStickerKey(k: String): Boolean =
            k.isEmpty() || k == "custom" || LegacyBuiltinThemeMigration.isLegacyStickerKey(k) || ThemePackIds.isPackKeySyntax(k)

        fun fromShareCode(raw: String): AnimeThemeConfig? {
            val text = raw.trim()
            if (text.isEmpty()) return null
            return runCatching {
                val jsonText = when {
                    text.startsWith("{") -> text
                    text.startsWith("JXAU1:") -> {
                        val b64 = text.removePrefix("JXAU1:").trim()
                        String(Base64.getUrlDecoder().decode(b64), Charsets.UTF_8)
                    }
                    else -> String(Base64.getUrlDecoder().decode(text), Charsets.UTF_8)
                }
                val cfg = fromJson(JSONObject(jsonText))
                cfg.copy(enabled = true)
            }.getOrNull()
        }

        fun fromJson(o: JSONObject?): AnimeThemeConfig {
            if (o == null) return AnimeThemeConfig()
            val palette = o.optString("palette", "azure").let { if (isValidPaletteKey(it)) it else "" }
            val background = o.optString("background", "none").let { if (isValidBgKey(it)) it else "none" }
            fun fl(key: String, def: Double, min: Float, max: Float): Float =
                runCatching { o.optDouble(key, def).toFloat() }.getOrDefault(def.toFloat())
                    .let { if (it.isFinite()) it.coerceIn(min, max) else def.toFloat() }
            val scrim = fl("scrim", 0.42, 0.0f, 0.85f)
            val cardStyle = o.optString("cardStyle", "glass").takeIf { s -> ANIME_CARD_STYLES.any { it.first == s } } ?: "glass"
            val cardOpacity = fl("cardOpacity", 0.90, 0.05f, 1.0f)
            val wallpaperFit = o.optString("wallpaperFit", "blur_fill").takeIf { s -> ANIME_WALLPAPER_FITS.any { it.first == s } } ?: "blur_fill"
            val focusX = fl("wallpaperFocusX", 0.5, 0.0f, 1.0f)
            val focusY = fl("wallpaperFocusY", 0.38, 0.0f, 1.0f)
            val zoom = fl("wallpaperZoom", 1.0, 1.0f, 1.8f)
            val buttonShape = o.optString("buttonShape", "capsule").takeIf { s -> ANIME_BUTTON_SHAPES.any { it.first == s } } ?: "capsule"
            val buttonIcon = o.optString("buttonIcon", "dango").let { if (isValidStickerKey(it)) it else "" }
            val mascot = o.optString("mascot", "stand_blue").let { if (isValidStickerKey(it)) it else "" }
            val customPals = mutableListOf<AnimePalette>()
            o.optJSONArray("customPalettes")?.let { arr ->
                for (i in 0 until minOf(arr.length(), 30)) {
                    AnimePalette.fromJson(arr.optJSONObject(i))?.let { p ->
                        customPals += p.copy(key = if (p.key.startsWith("diy_")) p.key else "diy_${p.key.take(24)}")
                    }
                }
            }
            val rawBubble = if (o.has("particleStyle")) o.optString("particleStyle", "bubbles") else {
                if (o.optBoolean("bubblesEnabled", true)) "bubbles" else "off"
            }
            val particleStyle = rawBubble.takeIf { s -> ANIME_PARTICLE_STYLES.any { it.first == s } } ?: "bubbles"
            val cardCorner = fl("cardCornerDp", -1.0, -1f, 36f).let { if (it in 0f..7.9f) -1f else it }
            val cardBorder = fl("cardBorderAlpha", -1.0, -1f, 1.0f)
            val scrimTint = o.optString("scrimTint", "auto").takeIf { s -> ANIME_SCRIM_TINTS.any { it.first == s } } ?: "auto"
            val mPos = o.optString("mascotPosition", "bottom_end").takeIf { s -> ANIME_MASCOT_POSITIONS.any { it.first == s } } ?: "bottom_end"
            val mBub = o.optString("mascotBubbleMode", "click").takeIf { s -> ANIME_MASCOT_BUBBLE_MODES.any { it.first == s } } ?: "click"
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
                bubblesEnabled = particleStyle != "off" && (particleStyle != "bubbles" || o.optBoolean("bubblesEnabled", true)),
                homeBannerEnabled = o.optBoolean("homeBannerEnabled", true),
                customIconStamp = o.optLong("customIconStamp", 0L),
                customBgStamp = o.optLong("customBgStamp", 0L),
                wallpaperFit = wallpaperFit,
                wallpaperFocusX = focusX,
                wallpaperFocusY = focusY,
                wallpaperZoom = zoom,
                globalUiOpacity = o.optBoolean("globalUiOpacity", true),
                dockFollowOpacity = o.optBoolean("dockFollowOpacity", true),
                customPalettes = customPals,
                cardCornerDp = cardCorner,
                cardBorderAlpha = cardBorder,
                scrimTint = scrimTint,
                scrimTintColor = runCatching { o.optLong("scrimTintColor", 0xFFFFFFFFL) and 0xFFFFFFFFL }.getOrDefault(0xFFFFFFFFL),
                particleStyle = particleStyle,
                particleIntensity = fl("particleIntensity", 1.0, 0.3f, 2.0f),
                particleSpeed = fl("particleSpeed", 1.0, 0.4f, 2.2f),
                mascotScale = fl("mascotScale", 1.0, 0.55f, 1.9f),
                mascotPosition = mPos,
                mascotOffsetX = fl("mascotOffsetX", 0.0, -120f, 120f),
                mascotOffsetY = fl("mascotOffsetY", 0.0, -280f, 160f),
                mascotMirror = o.optBoolean("mascotMirror", false),
                mascotRotation = fl("mascotRotation", 0.0, -25f, 25f),
                mascotOpacity = fl("mascotOpacity", 1.0, 0.25f, 1.0f),
                mascotFloatEnabled = o.optBoolean("mascotFloatEnabled", true),
                mascotBubbleMode = mBub,
                customQuips = o.optString("customQuips", "").take(3000),
                mascotShowBadge = o.optBoolean("mascotShowBadge", true),
                buttonIconScale = fl("buttonIconScale", 1.0, 0.75f, 1.35f),
                dockShowLabels = o.optBoolean("dockShowLabels", true),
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

/** 当前二次元主题对应的角色/包系列 key（tp_<packId> 或 basic），优先看壁纸，其次看配色。 */
fun animeCharacterKey(config: AnimeThemeConfig): String {
    val resolvedBg = animeBackgroundOf(config.background)
    if (resolvedBg.packId.isNotBlank()) return resolvedBg.series
    val palPack = ThemePackRegistry.packOfKey(config.palette)
        ?: LegacyBuiltinThemeMigration.palettePack[config.palette]?.let { ThemePackRegistry.pack(it) }
    palPack?.let { return it.manifest.seriesKey }
    if (config.mascot.startsWith("tp_")) ThemePackRegistry.packOfKey(config.mascot)?.let { return it.manifest.seriesKey }
    return "basic"
}

fun animeCharacterBadgeLabel(config: AnimeThemeConfig): String {
    val series = animeCharacterKey(config)
    ThemePackRegistry.packBySeries(series)?.let { return it.manifest.badgeLabel.ifBlank { it.manifest.name } }
    if (AnimeCustomPaletteRegistry.palette(config.palette) != null) return "我的 DIY"
    return "个性主题"
}

/**
 * 底部 Dock 五个槽位的贴纸 key（依次：首页、课表、服务、我的、右侧主题工坊）。
 * 全部来自已安装主题包；无可用贴纸时返回空字符串由 UI 画默认矢量图标，绝不引用内置图。
 */
fun animeDockStickerKeys(config: AnimeThemeConfig): List<String> {
    val pack = ThemePackRegistry.packBySeries(animeCharacterKey(config))
        ?: ThemePackRegistry.packOfKey(config.mascot)
    if (pack != null) {
        val pool = (pack.dockKeys() + pack.runtimeStickers.map { it.key } + pack.defaultMascotKey()).distinct()
        val first = config.buttonIcon.takeIf { it.isNotBlank() } ?: pack.defaultButtonKey()
        val rest = pool.filter { it != first }.take(4).toMutableList()
        var idx = 0
        while (rest.size < 4) {
            val candidate = pool.getOrNull(idx++) ?: first
            if (candidate.isNotBlank() && candidate !in rest) rest.add(candidate)
            else if (idx > pool.size + 8) break
        }
        return listOf(first) + rest.take(4)
    }
    val others = ThemePackRegistry.allStickers().filter { it.circleOk }.map { it.key } +
        ThemePackRegistry.allStickers().map { it.key }
    val first = config.buttonIcon.takeIf { it.isNotBlank() }
        ?: others.firstOrNull().orEmpty()
    val rest = (listOf(first) + others).distinct().filter { it != first || it == first }.take(4)
    val result = (listOf(first) + others.filter { it != first }).distinct().take(5)
    return (result + List(5) { "" }).take(5).also { rest.hashCode() }
}

fun animeCharacterLabel(config: AnimeThemeConfig): String = animeCharacterBadgeLabel(config)

/** 各主题包系列默认看板娘贴纸 key。 */
fun animeDefaultMascotForSeries(series: String): String {
    ThemePackRegistry.packBySeries(series)?.let { return it.defaultMascotKey() }
    return ThemePackRegistry.allStickers().firstOrNull { !it.circleOk }?.key
        ?: ThemePackRegistry.allStickers().firstOrNull()?.key
        ?: ""
}

private val GENERIC_MASCOT_QUIPS = listOf(
    "今天也要元气满满地上课哦！",
    "江农的课表，我来帮你盯着～",
    "记得按时吃饭，多喝水呀！",
    "学习之余也要抬头看看晚霞～",
    "新主题已经就位，喜欢吗？",
)

/** 按角色或包系列定制的看板娘台词（纯函数）。 */
fun animeMascotQuips(paletteOrSeriesKey: String): List<String> {
    if (paletteOrSeriesKey.isBlank()) return GENERIC_MASCOT_QUIPS
    ThemePackRegistry.quipsOf(paletteOrSeriesKey)?.takeIf { it.isNotEmpty() }?.let { return it }
    LegacyBuiltinThemeMigration.extractPackIdFromKey(paletteOrSeriesKey)?.let { pid ->
        ThemePackRegistry.pack(pid)?.quips()?.takeIf { it.isNotEmpty() }?.let { return it }
    }
    return GENERIC_MASCOT_QUIPS
}

/** 合并已安装主题包与 DIY 配色的动态列表。 */
fun allAnimePalettes(): List<AnimePalette> = ThemePackRegistry.allPalettes() + AnimeCustomPaletteRegistry.palettes
fun allAnimeBackgrounds(): List<AnimeBackground> = ANIME_BASIC_BACKGROUNDS + ThemePackRegistry.allBackgrounds()
fun allAnimeStickers(): List<AnimeSticker> = ThemePackRegistry.allStickers()
fun allAnimeBgSeries(): List<AnimeBgSeries> = ThemePackRegistry.allBgSeries()
fun allAnimeStickerSeries(): List<Pair<String, String>> = listOf("all" to "全部") + ThemePackRegistry.allStickerSeries()

fun animePaletteOf(key: String): AnimePalette {
    if (key.isBlank()) return FALLBACK_ANIME_PALETTE
    AnimeCustomPaletteRegistry.palette(key)?.let { return it }
    ThemePackRegistry.palette(key)?.let { return it }
    LegacyBuiltinThemeMigration.palettePack[key]?.let { pid ->
        ThemePackRegistry.palette(ThemePackIds.fullKey(pid, key))?.let { return it }
    }
    return FALLBACK_ANIME_PALETTE
}

fun animeBackgroundOf(key: String): AnimeBackground {
    ANIME_BASIC_BACKGROUNDS.firstOrNull { it.key == key }?.let { return it }
    if (key.isBlank()) return ANIME_BASIC_BACKGROUNDS.first()
    ThemePackRegistry.background(key)?.let { return it }
    LegacyBuiltinThemeMigration.bgPack[key]?.let { pid ->
        ThemePackRegistry.background(ThemePackIds.fullKey(pid, key))?.let { return it }
    }
    return ANIME_BASIC_BACKGROUNDS.first()
}

/** 若某角色/包系列存在对应建议配色，返回建议配色 key；无则 null。 */
fun suggestedPaletteForBgSeries(series: String): String? {
    ThemePackRegistry.packBySeries(series)?.let { return it.defaultPaletteKey() }
    return ANIME_BG_SERIES.firstOrNull { it.key == series }?.suggestedPalette
}
