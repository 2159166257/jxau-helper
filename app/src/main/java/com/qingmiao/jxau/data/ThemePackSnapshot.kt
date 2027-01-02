package com.qingmiao.jxau.data

import org.json.JSONObject

/**
 * 主题包配置快照（v2.33.0，纯 Kotlin 可单测）：
 * - 应用某个在线/本地主题包前，保存用户当时的完整 AnimeThemeConfig 快照；
 * - 卸载该主题包时优先恢复「应用前的原始快照」，让用户的纯色壁纸、自定义壁纸、原配色原封不动回来；
 * - 快照不可用（首次升级自旧版本/已损坏）时，回退到 animeConfigFallbackOnUninstall 的逐字段安全替换。
 * 若用户在应用主题包之后又手动改过 palette/background/mascot/buttonIcon，且改成的不是该包资源，
 * 则只恢复仍在引用被卸载包的字段，不覆盖用户的新手动选择。
 */
object ThemePackConfigSnapshot {
    private const val PREF = "theme_pack_config_snapshot_v233"
    private const val KEY_PREFIX = "snapshot_"

    fun save(context: android.content.Context, packId: String, before: AnimeThemeConfig) {
        if (packId.isBlank()) return
        runCatching {
            context.applicationContext.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
                .edit().putString(KEY_PREFIX + packId, before.toJson().toString()).apply()
        }
    }

    fun load(context: android.content.Context, packId: String): AnimeThemeConfig? {
        if (packId.isBlank()) return null
        return runCatching {
            val raw = context.applicationContext.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
                .getString(KEY_PREFIX + packId, null) ?: return null
            val o = JSONObject(raw)
            val base = AnimeThemeConfig.fromJson(o)
            // 快照是本地可信自写 JSON：palette/background/mascot/buttonIcon 原样保留，
            // 避免 fromJson 的白名单（仅内置 key 或 tp_ 前缀）把自定义壁纸/旧包遗留 key 回退成默认值。
            base.copy(
                palette = o.optString("palette").ifBlank { base.palette },
                background = o.optString("background").ifBlank { base.background },
                mascot = o.optString("mascot").ifBlank { base.mascot },
                buttonIcon = o.optString("buttonIcon").ifBlank { base.buttonIcon },
            )
        }.getOrNull()
    }

    fun clear(context: android.content.Context, packId: String) {
        if (packId.isBlank()) return
        runCatching {
            context.applicationContext.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
                .edit().remove(KEY_PREFIX + packId).apply()
        }
    }

    /** 纯函数：卸载时计算最终配置。仅恢复仍指向被卸载包的字段；若用户手动换过该字段则保留用户新值。 */
    fun configAfterUninstall(current: AnimeThemeConfig, packId: String, snapshot: AnimeThemeConfig?): AnimeThemeConfig {
        val prefix = "tp_${packId}_"
        if (packId.isBlank()) return current
        if (snapshot == null) return animeConfigFallbackOnUninstall(current, packId)
        val hitPalette = current.palette.startsWith(prefix)
        val hitBg = current.background.startsWith(prefix)
        val hitMascot = current.mascot.startsWith(prefix)
        val hitBtn = current.buttonIcon.startsWith(prefix)
        if (!hitPalette && !hitBg && !hitMascot && !hitBtn) return current
        fun restoreOrSafe(saved: String, selfHit: Boolean, safe: String): String =
            if (selfHit || saved.startsWith(prefix)) safe else saved
        return current.copy(
            palette = if (hitPalette) restoreOrSafe(snapshot.palette, false, "") else current.palette,
            background = if (hitBg) restoreOrSafe(snapshot.background, false, "none") else current.background,
            mascot = if (hitMascot) restoreOrSafe(snapshot.mascot, false, "") else current.mascot,
            buttonIcon = if (hitBtn) restoreOrSafe(snapshot.buttonIcon, false, "") else current.buttonIcon,
        )
    }

    /**
     * 从 "tp_<packId>_<local>" 提取 packId。
     * 若提供 knownIds（已安装 + 有快照的 packId），优先按最长前缀精确匹配（兼容 packId 本身含下划线）；
     * 否则回退到首个下划线前的前缀。
     */
    fun extractPackIdFromKey(key: String, knownIds: Set<String> = emptySet()): String? {
        if (!key.startsWith("tp_")) return null
        val hit = knownIds.filter { it.isNotBlank() && ThemePackIds.isValidId(it) && key.startsWith("tp_${it}_") }
            .maxByOrNull { it.length }
        if (hit != null) return hit
        val rest = key.removePrefix("tp_")
        val idx = rest.indexOf('_')
        if (idx <= 0) return null
        val id = rest.substring(0, idx)
        return if (ThemePackIds.isValidId(id)) id else null
    }

    fun packIdsReferencedBy(config: AnimeThemeConfig, knownIds: Set<String> = emptySet()): Set<String> {
        val out = mutableSetOf<String>()
        for (k in listOf(config.palette, config.background, config.mascot, config.buttonIcon)) {
            extractPackIdFromKey(k, knownIds)?.let { out += it }
        }
        return out
    }

    fun missingPackIds(config: AnimeThemeConfig, installedIds: Set<String>, knownIds: Set<String> = emptySet()): Set<String> =
        packIdsReferencedBy(config, knownIds + installedIds) - installedIds

    /** 清理所有指向未安装主题包的 tp_ 字段，替换为内置纯色默认资源。 */
    fun sanitizeOrphanKeys(config: AnimeThemeConfig, installedIds: Set<String>): AnimeThemeConfig {
        fun ok(k: String): Boolean {
            if (!k.startsWith("tp_")) return true
            return installedIds.any { pid -> k.startsWith("tp_${pid}_") }
        }
        return config.copy(
            palette = if (ok(config.palette)) config.palette else "",
            background = if (ok(config.background)) config.background else "none",
            mascot = if (ok(config.mascot)) config.mascot else "",
            buttonIcon = if (ok(config.buttonIcon)) config.buttonIcon else "",
        )
    }

    /** 收集当前已安装目录与本地快照文件中出现过的全部 packId，作为精确前缀匹配依据。 */
    private fun knownPackIds(context: android.content.Context): Pair<Set<String>, Set<String>> {
        val root = java.io.File(context.applicationContext.filesDir, "theme_packs/installed")
        val installedIds: Set<String> = root.listFiles { f -> f.isDirectory && java.io.File(f, "pack.json").isFile }
            ?.mapTo(mutableSetOf()) { it.name } ?: mutableSetOf()
        val prefs = context.applicationContext.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
        val snapIds = prefs.all.keys.mapNotNull { k -> if (k.startsWith(KEY_PREFIX)) k.removePrefix(KEY_PREFIX) else null }.toSet()
        return installedIds to (installedIds + snapIds)
    }

    /**
     * 启动/进入前台自愈：当主题包被外部清理、存储被系统回收或卸载中断时，
     * 自动从快照恢复，并对快照里仍残留的孤儿 tp_ 引用做兜底清理。
     * 返回 Pair(修复后配置, 是否发生改动)。
     */
    fun healMissing(context: android.content.Context, current: AnimeThemeConfig): Pair<AnimeThemeConfig, Boolean> {
        if (!current.palette.startsWith("tp_") && !current.background.startsWith("tp_") &&
            !current.mascot.startsWith("tp_") && !current.buttonIcon.startsWith("tp_")) return current to false
        val (installedIds, knownIds) = knownPackIds(context)
        val missing = missingPackIds(current, installedIds, knownIds)
        if (missing.isEmpty()) {
            val cleaned = sanitizeOrphanKeys(current, installedIds)
            return cleaned to (cleaned != current)
        }

        var cfg = current
        for (pid in missing.sorted()) {
            val snap = load(context, pid)
            cfg = configAfterUninstall(cfg, pid, snap)
            clear(context, pid)
        }
        cfg = sanitizeOrphanKeys(cfg, installedIds)
        return cfg to (cfg != current)
    }
}
