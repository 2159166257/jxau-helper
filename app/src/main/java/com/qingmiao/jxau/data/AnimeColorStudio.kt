package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * v2.34.0 配色工坊纯逻辑：HSL 调色、三角色彩印象配色生成、壁纸主色提取。
 * 不依赖 Android Bitmap，接收 ARGB IntArray，可直接在 JVM 单元测试中验证。
 */
object AnimeColorStudio {

    private fun argb(r: Int, g: Int, b: Int): Long =
        0xFF000000L or ((r.coerceIn(0, 255) shl 16).toLong()) or ((g.coerceIn(0, 255) shl 8).toLong()) or b.coerceIn(0, 255).toLong()

    fun rgbOf(color: Long): Triple<Int, Int, Int> {
        val c = color and 0xFFFFFFL
        return Triple((c shr 16).toInt(), ((c shr 8) and 0xFF).toInt(), (c and 0xFF).toInt())
    }

    /** ARGB Long → FloatArray(hue 0..360, saturation 0..1, lightness 0..1)。 */
    fun rgbToHsl(color: Long): FloatArray {
        val (r0, g0, b0) = rgbOf(color)
        val r = r0 / 255f
        val g = g0 / 255f
        val b = b0 / 255f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val l = (maxC + minC) / 2f
        val d = maxC - minC
        if (d < 1e-6f) return floatArrayOf(0f, 0f, l)
        val s = d / (1f - abs(2f * l - 1f)).coerceAtLeast(1e-6f)
        val h = when (maxC) {
            r -> ((g - b) / d) % 6f
            g -> ((b - r) / d) + 2f
            else -> ((r - g) / d) + 4f
        } * 60f
        return floatArrayOf((h + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    /** HSL → 不透明 ARGB Long。 */
    fun hslToArgb(h: Float, s: Float, l: Float): Long {
        val hh = ((h % 360f) + 360f) % 360f
        val ss = s.coerceIn(0f, 1f)
        val ll = l.coerceIn(0f, 1f)
        val c = (1f - abs(2f * ll - 1f)) * ss
        val x = c * (1f - abs((hh / 60f) % 2f - 1f))
        val m = ll - c / 2f
        val (r1, g1, b1) = when {
            hh < 60f -> Triple(c, x, 0f)
            hh < 120f -> Triple(x, c, 0f)
            hh < 180f -> Triple(0f, c, x)
            hh < 240f -> Triple(0f, x, c)
            hh < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return argb(((r1 + m) * 255f).roundToInt(), ((g1 + m) * 255f).roundToInt(), ((b1 + m) * 255f).roundToInt())
    }

    /**
     * 以两个种子色（主色 + 辅色）生成完整协调的浅色/深色配色板。
     * 浅色模式主色压低亮度保证白字对比度；深色模式主色提亮保证深底可读。
     */
    fun makePalette(
        key: String,
        label: String,
        tagline: String,
        seedPrimary: Long,
        seedAccent: Long,
        darkNeonBoost: Boolean = false,
    ): AnimePalette {
        val (h1, s1Raw, _) = rgbToHsl(seedPrimary)
        val (h2, s2Raw, _) = rgbToHsl(seedAccent)
        val s1 = s1Raw.coerceIn(0.32f, 0.88f)
        val s2 = s2Raw.coerceIn(0.30f, 0.90f)
        val lightPrimary = hslToArgb(h1, s1.coerceIn(0.45f, 0.85f), 0.41f)
        val darkPrimary = hslToArgb(h1, (s1 * 0.92f).coerceIn(0.35f, 0.85f), if (darkNeonBoost) 0.74f else 0.70f)
        val lightContainer = hslToArgb(h1, s1.coerceIn(0.30f, 0.75f), 0.91f)
        val darkContainer = hslToArgb(h1, s1.coerceIn(0.28f, 0.70f), if (darkNeonBoost) 0.20f else 0.17f)
        val lhs = hslToArgb(h1, s1.coerceIn(0.3f, 0.7f), 0.88f)
        val lhm = hslToArgb((h1 + (h2 - h1) * 0.25f + 360f) % 360f, s2.coerceIn(0.22f, 0.55f), 0.94f)
        val lhe = hslToArgb(h2, s2.coerceIn(0.22f, 0.65f), 0.93f)
        val dhs = hslToArgb(h1, s1.coerceIn(0.25f, 0.65f), if (darkNeonBoost) 0.21f else 0.16f)
        val dhm = hslToArgb(h1, s1.coerceIn(0.25f, 0.65f), 0.12f)
        val dhe = hslToArgb(h2, s2.coerceIn(0.25f, 0.65f), 0.10f)
        return AnimePalette(
            key = key,
            label = label.take(24),
            tagline = tagline.take(40),
            lightPrimary = lightPrimary,
            lightContainer = lightContainer,
            darkPrimary = darkPrimary,
            darkContainer = darkContainer,
            lightHeroStart = lhs,
            lightHeroMid = lhm,
            lightHeroEnd = lhe,
            darkHeroStart = dhs,
            darkHeroMid = dhm,
            darkHeroEnd = dhe,
            swatch = hslToArgb(h1, s1, 0.56f),
            swatch2 = hslToArgb(h2, s2, 0.64f),
        )
    }

    private data class Bucket(val weight: Int, val avgColor: Long)

    /**
     * 从像素数组（ARGB）提取前 N 个主导色（排除近白、近黑、近灰，兼顾饱和度与面积）。
     * 纯直方图分桶（4bit/通道）+ 色相距离合并，速度快无随机性。
     */
    fun extractDominantColors(pixels: IntArray, maxCount: Int = 5): List<Long> {
        if (pixels.isEmpty()) return emptyList()
        val hist = HashMap<Int, IntArray>(1024)
        val step = if (pixels.size > 65536) (pixels.size / 32768).coerceAtLeast(1) else 1
        var i = 0
        while (i < pixels.size) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val mx = max(r, max(g, b))
            val mn = min(r, min(g, b))
            val sat = if (mx == 0) 0f else (mx - mn) / mx.toFloat()
            // 跳过纯白底、极黑边框与纯灰文字
            if (mx > 240 && sat < 0.08f) { i += step; continue }
            if (mx < 22) { i += step; continue }
            if (sat < 0.12f) { i += step; continue }
            val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
            val entry = hist[key]
            if (entry == null) hist[key] = intArrayOf(1, r, g, b) else {
                entry[0] += 1
                entry[1] += r
                entry[2] += g
                entry[3] += b
            }
            i += step
        }
        if (hist.isEmpty()) {
            // 全图几乎无色（黑白线稿）时退回统计所有非纯白像素均值
            val avg = pixels.filter { (it shr 16 and 0xFF) < 245 }.take(4096)
            if (avg.isEmpty()) return listOf(0xFF4F46E5L)
            val mr = avg.map { it shr 16 and 0xFF }.average().roundToInt()
            val mg = avg.map { it shr 8 and 0xFF }.average().roundToInt()
            val mb = avg.map { it and 0xFF }.average().roundToInt()
            return listOf(argb(mr, mg, mb))
        }
        val sorted = hist.values.sortedByDescending { it[0] }.map {
            val n = it[0].coerceAtLeast(1)
            Bucket(it[0], argb(it[1] / n, it[2] / n, it[3] / n))
        }
        val chosen = ArrayList<Long>()
        for (b in sorted) {
            val bh = rgbToHsl(b.avgColor)[0]
            val tooClose = chosen.any { c ->
                val ch = rgbToHsl(c)[0]
                val diff = abs(bh - ch).let { if (it > 180f) 360f - it else it }
                diff < 20f
            }
            if (!tooClose) chosen.add(b.avgColor)
            if (chosen.size >= maxCount) break
        }
        if (chosen.isEmpty()) chosen.add(sorted.first().avgColor)
        while (chosen.size < 2) {
            val h = (rgbToHsl(chosen[0])[0] + 120f) % 360f
            chosen.add(hslToArgb(h, 0.65f, 0.55f))
        }
        return chosen
    }

    /** 从当前壁纸像素生成 3 套一键候选配色：清透原色 / 浓郁画报 / 暗夜霓虹。 */
    fun palettesFromWallpaperPixels(pixels: IntArray, baseName: String = "壁纸取色"): List<AnimePalette> {
        val dom = extractDominantColors(pixels, maxCount = 4)
        val c1 = dom.getOrElse(0) { 0xFF4F46E5L }
        val c2 = dom.getOrElse(1) { hslToArgb((rgbToHsl(c1)[0] + 40f) % 360f, 0.6f, 0.6f) }
        val stamp = (System.currentTimeMillis() % 1000000).toString()
        return listOf(
            makePalette("diy_${stamp}_a", "${baseName}·清透", "壁纸原色 · 清新百搭", c1, c2),
            makePalette("diy_${stamp}_b", "${baseName}·浓郁", "高饱和撞色 · 画报质感", hslToArgb(rgbToHsl(c2)[0], 0.85f, 0.48f), c1),
            makePalette("diy_${stamp}_c", "${baseName}·暗夜", "霓虹深色模式特调", c1, hslToArgb((rgbToHsl(c1)[0] + 180f) % 360f, 0.8f, 0.62f), darkNeonBoost = true),
        )
    }
}

/** 用户收藏的一套完整主题配方快照。 */
data class AnimeRecipeSnapshot(
    val name: String,
    val config: AnimeThemeConfig,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("name", name.take(24))
        .put("createdAt", createdAt)
        .put("config", config.toJson())

    companion object Codec {
        fun encodeList(list: List<AnimeRecipeSnapshot>): String {
            val arr = JSONArray()
            list.take(MAX_RECIPES).forEach { arr.put(it.toJson()) }
            return JSONObject().put("schema", 1).put("recipes", arr).toString()
        }

        fun decodeList(raw: String?): List<AnimeRecipeSnapshot> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONObject(raw).optJSONArray("recipes") ?: return emptyList()
                val out = mutableListOf<AnimeRecipeSnapshot>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { o -> AnimeRecipeSnapshot.fromJson(o)?.let { out.add(it) } }
                }
                out.take(MAX_RECIPES)
            }.getOrDefault(emptyList())
        }

        const val MAX_RECIPES = 20

        fun fromJson(o: JSONObject): AnimeRecipeSnapshot? {
            val cfg = AnimeThemeConfig.fromJson(o.optJSONObject("config") ?: return null)
            val name = o.optString("name", "我的配方").ifBlank { "我的配方" }.take(24)
            return AnimeRecipeSnapshot(name, cfg, o.optLong("createdAt", System.currentTimeMillis()))
        }
    }
}

/** 主题配方收藏存储（SharedPreferences JSON，最多 20 套）。 */
class AnimeRecipeStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("anime_recipe_store_v234", Context.MODE_PRIVATE)

    fun list(): List<AnimeRecipeSnapshot> = AnimeRecipeSnapshot.decodeList(prefs.getString("recipes_json", null))

    fun save(name: String, config: AnimeThemeConfig): List<AnimeRecipeSnapshot> {
        val cur = list().filterNot { it.name == name.trim() }
        val next = (listOf(AnimeRecipeSnapshot(name.trim().ifBlank { "我的配方" }.take(24), config)) + cur).take(AnimeRecipeSnapshot.MAX_RECIPES)
        prefs.edit().putString("recipes_json", AnimeRecipeSnapshot.encodeList(next)).apply()
        return next
    }

    fun delete(name: String): List<AnimeRecipeSnapshot> {
        val next = list().filterNot { it.name == name }
        prefs.edit().putString("recipes_json", AnimeRecipeSnapshot.encodeList(next)).apply()
        return next
    }
}
