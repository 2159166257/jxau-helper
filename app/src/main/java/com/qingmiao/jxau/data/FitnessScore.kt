package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * 《国家学生体质健康标准（2014 年修订）》大学组评分器（纯 Kotlin，可单测）。
 * 权重：BMI 15% + 肺活量 15% + 50米 20% + 坐位体前屈 10% + 立定跳远 10% + 力量(引体/仰卧) 10% + 耐力(1000/800米) 20%。
 */
object FitnessStandard {
    val SCORE_STEPS = listOf(100, 95, 90, 85, 80, 78, 76, 74, 72, 70, 68, 66, 64, 62, 60, 50, 40, 30, 20, 10)

    data class ItemSpec(
        val key: String,
        val label: String,
        val unit: String,
        val weight: Double,
        val higherBetter: Boolean,
        val placeholder: String,
    )

    fun items(male: Boolean): List<ItemSpec> = listOf(
        ItemSpec("bmi", "BMI", "kg/m²", 0.15, true, "自动按身高体重算，也可手填"),
        ItemSpec("lung", "肺活量", "ml", 0.15, true, if (male) "例：3800" else "例：2700"),
        ItemSpec("run50", "50 米跑", "秒", 0.20, false, "例：7.5"),
        ItemSpec("sitReach", "坐位体前屈", "厘米", 0.10, true, "例：12.5"),
        ItemSpec("jump", "立定跳远", "厘米", 0.10, true, if (male) "例：235" else "例：175"),
        ItemSpec("strength", if (male) "引体向上" else "仰卧起坐", if (male) "次" else "次/分钟", 0.10, true, if (male) "例：12" else "例：36"),
        ItemSpec("endurance", if (male) "1000 米跑" else "800 米跑", "分:秒", 0.20, false, if (male) "例：3:45 或 225 秒" else "例：3:40 或 220 秒"),
    )

    private val BMI_M12 = doubleArrayOf(24.0) // 占位避免误用，具体逻辑见 scoreBmi
    private val LUNG_M12 = doubleArrayOf(5040.0, 4920.0, 4800.0, 4550.0, 4300.0, 4180.0, 4060.0, 3940.0, 3820.0, 3700.0, 3580.0, 3460.0, 3340.0, 3220.0, 3100.0, 2940.0, 2780.0, 2620.0, 2460.0, 2300.0)
    private val LUNG_M34 = doubleArrayOf(5140.0, 5020.0, 4900.0, 4650.0, 4400.0, 4280.0, 4160.0, 4040.0, 3920.0, 3800.0, 3680.0, 3560.0, 3440.0, 3320.0, 3200.0, 3030.0, 2860.0, 2690.0, 2520.0, 2350.0)
    private val RUN50_M12 = doubleArrayOf(6.7, 6.8, 6.9, 7.0, 7.1, 7.3, 7.5, 7.7, 7.9, 8.1, 8.3, 8.5, 8.7, 8.9, 9.1, 9.3, 9.5, 9.7, 9.9, 10.1)
    private val RUN50_M34 = doubleArrayOf(6.6, 6.7, 6.8, 6.9, 7.0, 7.2, 7.4, 7.6, 7.8, 8.0, 8.2, 8.4, 8.6, 8.8, 9.0, 9.2, 9.4, 9.6, 9.8, 10.0)
    private val SIT_M12 = doubleArrayOf(24.9, 23.1, 21.3, 19.5, 17.7, 16.3, 14.9, 13.5, 12.1, 10.7, 9.3, 7.9, 6.5, 5.1, 3.7, 2.7, 1.7, 0.7, -0.3, -1.3)
    private val SIT_M34 = doubleArrayOf(25.1, 23.3, 21.5, 19.9, 18.2, 16.8, 15.4, 14.0, 12.6, 11.2, 9.8, 8.4, 7.0, 5.6, 4.2, 3.2, 2.2, 1.2, 0.2, -0.8)
    private val JUMP_M12 = doubleArrayOf(273.0, 268.0, 263.0, 256.0, 248.0, 244.0, 240.0, 236.0, 232.0, 228.0, 224.0, 220.0, 216.0, 212.0, 208.0, 203.0, 198.0, 193.0, 188.0, 183.0)
    private val JUMP_M34 = doubleArrayOf(275.0, 270.0, 265.0, 258.0, 250.0, 246.0, 242.0, 238.0, 234.0, 230.0, 226.0, 222.0, 218.0, 214.0, 210.0, 205.0, 200.0, 195.0, 190.0, 185.0)
    private val PULL_M12 = doubleArrayOf(19.0, 18.0, 17.0, 16.0, 15.0, 14.0, 14.0, 13.0, 13.0, 12.0, 12.0, 11.0, 11.0, 10.0, 10.0, 9.0, 8.0, 7.0, 6.0, 5.0)
    private val PULL_M34 = doubleArrayOf(20.0, 19.0, 18.0, 17.0, 16.0, 15.0, 15.0, 14.0, 14.0, 13.0, 13.0, 12.0, 12.0, 11.0, 11.0, 10.0, 9.0, 8.0, 7.0, 6.0)
    private val RUN1000_M12 = doubleArrayOf(197.0, 202.0, 207.0, 214.0, 222.0, 227.0, 232.0, 237.0, 242.0, 247.0, 252.0, 257.0, 262.0, 267.0, 272.0, 292.0, 312.0, 332.0, 352.0, 372.0)
    private val RUN1000_M34 = doubleArrayOf(195.0, 200.0, 205.0, 212.0, 220.0, 225.0, 230.0, 235.0, 240.0, 245.0, 250.0, 255.0, 260.0, 265.0, 270.0, 290.0, 310.0, 330.0, 350.0, 370.0)

    private val LUNG_F12 = doubleArrayOf(3400.0, 3350.0, 3300.0, 3150.0, 3000.0, 2900.0, 2800.0, 2700.0, 2600.0, 2500.0, 2400.0, 2300.0, 2200.0, 2100.0, 2000.0, 1960.0, 1920.0, 1880.0, 1840.0, 1800.0)
    private val LUNG_F34 = doubleArrayOf(3450.0, 3400.0, 3350.0, 3200.0, 3050.0, 2950.0, 2850.0, 2750.0, 2650.0, 2550.0, 2450.0, 2350.0, 2250.0, 2150.0, 2050.0, 2010.0, 1970.0, 1930.0, 1890.0, 1850.0)
    private val RUN50_F12 = doubleArrayOf(7.5, 7.6, 7.7, 8.0, 8.3, 8.5, 8.7, 8.9, 9.1, 9.3, 9.5, 9.7, 9.9, 10.1, 10.3, 10.5, 10.7, 10.9, 11.1, 11.3)
    private val RUN50_F34 = doubleArrayOf(7.4, 7.5, 7.6, 7.9, 8.2, 8.4, 8.6, 8.8, 9.0, 9.2, 9.4, 9.6, 9.8, 10.0, 10.2, 10.4, 10.6, 10.8, 11.0, 11.2)
    private val SIT_F12 = doubleArrayOf(25.8, 24.0, 22.2, 20.6, 19.0, 17.7, 16.4, 15.1, 13.8, 12.5, 11.2, 9.9, 8.6, 7.3, 6.0, 5.2, 4.4, 3.6, 2.8, 2.0)
    private val SIT_F34 = doubleArrayOf(26.3, 24.4, 22.4, 21.0, 19.5, 18.2, 16.9, 15.6, 14.3, 13.0, 11.7, 10.4, 9.1, 7.8, 6.5, 5.7, 4.9, 4.1, 3.3, 2.5)
    private val JUMP_F12 = doubleArrayOf(207.0, 201.0, 195.0, 188.0, 181.0, 178.0, 175.0, 172.0, 169.0, 166.0, 163.0, 160.0, 157.0, 154.0, 151.0, 146.0, 141.0, 136.0, 131.0, 126.0)
    private val JUMP_F34 = doubleArrayOf(208.0, 202.0, 196.0, 189.0, 182.0, 179.0, 176.0, 173.0, 170.0, 167.0, 164.0, 161.0, 158.0, 155.0, 152.0, 147.0, 142.0, 137.0, 132.0, 127.0)
    private val SITUP_F12 = doubleArrayOf(56.0, 54.0, 52.0, 49.0, 46.0, 44.0, 42.0, 40.0, 38.0, 36.0, 34.0, 32.0, 30.0, 28.0, 26.0, 24.0, 22.0, 20.0, 18.0, 16.0)
    private val SITUP_F34 = doubleArrayOf(57.0, 55.0, 53.0, 50.0, 47.0, 45.0, 43.0, 41.0, 39.0, 37.0, 35.0, 33.0, 31.0, 29.0, 27.0, 25.0, 23.0, 21.0, 19.0, 17.0)
    private val RUN800_F12 = doubleArrayOf(198.0, 204.0, 210.0, 217.0, 224.0, 229.0, 234.0, 239.0, 244.0, 249.0, 254.0, 259.0, 264.0, 269.0, 274.0, 284.0, 294.0, 304.0, 314.0, 324.0)
    private val RUN800_F34 = doubleArrayOf(196.0, 202.0, 208.0, 215.0, 222.0, 227.0, 232.0, 237.0, 242.0, 247.0, 252.0, 257.0, 262.0, 267.0, 272.0, 282.0, 292.0, 302.0, 312.0, 322.0)

    private fun tableFor(key: String, male: Boolean, senior: Boolean): DoubleArray = when (key) {
        "lung" -> if (male) (if (senior) LUNG_M34 else LUNG_M12) else (if (senior) LUNG_F34 else LUNG_F12)
        "run50" -> if (male) (if (senior) RUN50_M34 else RUN50_M12) else (if (senior) RUN50_F34 else RUN50_F12)
        "sitReach" -> if (male) (if (senior) SIT_M34 else SIT_M12) else (if (senior) SIT_F34 else SIT_F12)
        "jump" -> if (male) (if (senior) JUMP_M34 else JUMP_M12) else (if (senior) JUMP_F34 else JUMP_F12)
        "strength" -> if (male) (if (senior) PULL_M34 else PULL_M12) else (if (senior) SITUP_F34 else SITUP_F12)
        "endurance" -> if (male) (if (senior) RUN1000_M34 else RUN1000_M12) else (if (senior) RUN800_F34 else RUN800_F12)
        else -> DoubleArray(20)
    }

    fun scoreBmi(bmi: Double, male: Boolean): Int? {
        if (bmi !in 8.0..60.0) return null
        val lowPerfectMax = if (male) 23.9 else 23.9
        val lowPerfectMin = if (male) 17.9 else 17.2
        val low80 = if (male) 17.8 else 17.1
        return when {
            bmi in lowPerfectMin..lowPerfectMax -> 100
            bmi <= low80 || (bmi in 24.0..27.9) -> 80
            bmi >= 28.0 -> 60
            else -> 80
        }
    }

    /** 加分：引体每多 1 次 +1；仰卧对应阶梯 +1~10；耐力按秒差阶梯 +1~10。 */
    fun bonusScore(key: String, value: Double, male: Boolean, senior: Boolean): Int {
        val t = tableFor(key, male, senior)
        val perfect = t.first()
        return when (key) {
            "strength" -> {
                if (!male) {
                    val diff = value - perfect
                    when {
                        diff >= 13 -> 10; diff >= 12 -> 9; diff >= 11 -> 8; diff >= 10 -> 7
                        diff >= 9 -> 6; diff >= 8 -> 5; diff >= 7 -> 4; diff >= 6 -> 3
                        diff >= 4 -> 2; diff >= 2 -> 1; else -> 0
                    }
                } else {
                    (value - perfect).toInt().coerceIn(0, 10)
                }
            }
            "endurance" -> {
                val faster = perfect - value // 秒数越小越好
                val thresholds = if (male) listOf(4, 8, 12, 16, 20, 23, 26, 29, 32, 35)
                else listOf(5, 10, 15, 20, 25, 30, 35, 40, 45, 50)
                thresholds.indexOfLast { faster >= it }.let { if (it >= 0) it + 1 else 0 }
            }
            else -> 0
        }
    }

    fun scoreItem(key: String, value: Double, male: Boolean, senior: Boolean): Int? {
        if (key == "bmi") return scoreBmi(value, male)
        if (value.isNaN() || value.isInfinite()) return null
        val higherBetter = key != "run50" && key != "endurance"
        if (higherBetter && value < 0) return null
        if (!higherBetter && value <= 0) return null
        val t = tableFor(key, male, senior)
        for (i in t.indices) {
            if (if (higherBetter) value >= t[i] else value <= t[i]) return SCORE_STEPS[i]
        }
        return 0
    }

    /** 解析 "3:45" / "3分45秒" / "225秒" / "225" → 秒数；其余原样转 Double。 */
    fun parsePerformance(raw: String, isDuration: Boolean): Double? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        if (isDuration) {
            val ms = Regex("""^(\d{1,2})\s*[:：分]\s*(\d{1,2})\s*秒?$""").find(s)
            if (ms != null) {
                val m = ms.groupValues[1].toIntOrNull() ?: return null
                val sec = ms.groupValues[2].toIntOrNull() ?: return null
                return (m * 60 + sec).toDouble()
            }
            val cn = Regex("""^(\d{1,3}(?:\.\d+)?)\s*[sS秒]$""").find(s)
            if (cn != null) return cn.groupValues[1].toDoubleOrNull()
        }
        return s.toDoubleOrNull()
    }

    fun computeBmi(heightCmText: String, weightKgText: String): Double? {
        val h = heightCmText.trim().toDoubleOrNull() ?: return null
        val w = weightKgText.trim().toDoubleOrNull() ?: return null
        if (h !in 100.0..230.0 || w !in 20.0..200.0) return null
        val m = h / 100.0
        return ((w / (m * m)) * 10.0).roundToInt() / 10.0
    }

    fun gradeLabel(total: Double): String = when {
        total >= 90.0 -> "优秀"
        total >= 80.0 -> "良好"
        total >= 60.0 -> "及格"
        else -> "不及格"
    }

    data class ItemResult(
        val key: String,
        val label: String,
        val rawText: String,
        val score: Int?,
        val bonus: Int,
        val weighted: Double,
        val weight: Double,
    )

    data class Summary(
        val items: List<ItemResult>,
        val filledCount: Int,
        val estimatedTotal: Double,
        val missingCount: Int,
        val grade: String,
    ) {
        val progressLabel: String get() = if (filledCount == items.size) "已完成自测评估" else "已填 $filledCount/${items.size} 项（预估分，非官方体测成绩）"
    }

    fun evaluate(
        inputs: Map<String, String>,
        male: Boolean,
        senior: Boolean,
        heightCm: String,
        weightKg: String,
    ): Summary {
        val bmiAuto = computeBmi(heightCm, weightKg)
        val results = items(male).map { spec ->
            val text = if (spec.key == "bmi" && inputs["bmi"].isNullOrBlank() && bmiAuto != null) {
                bmiAuto.toString()
            } else inputs[spec.key].orEmpty().trim()
            val value = if (spec.key == "bmi" && text.isEmpty()) null else parsePerformance(text, spec.key == "endurance")
            val score = value?.let { scoreItem(spec.key, it, male, senior) }
            val bonus = if (value != null && score != null && score >= 100) bonusScore(spec.key, value, male, senior) else 0
            val effective = if (score != null) (score + bonus).coerceAtMost(110) else null
            ItemResult(
                key = spec.key,
                label = spec.label,
                rawText = text,
                score = score,
                bonus = bonus,
                weighted = if (effective != null) effective * spec.weight else 0.0,
                weight = spec.weight,
            )
        }
        val filled = results.count { it.score != null }
        val total = (results.sumOf { it.weighted } * 10.0).roundToInt() / 10.0
        return Summary(results, filled, total, items(male).size - filled, gradeLabel(total))
    }
}

data class RunProgress(
    val targetKm: Double = 40.0,
    val completedKm: Double = 0.0,
    val effectiveSessions: Int = 0,
    val minKmPerSession: Double = 2.0,
    val maxKmPerDay: Double = 3.0,
    val minDailyPaceSecondsPerKm: Int = 150, // 4'10" 无效偏快参考线（仅作自查提示）
    val notes: List<RunRecord> = emptyList(),
) {
    val ratio: Float get() = if (targetKm <= 0) 1f else (completedKm / targetKm).toFloat().coerceIn(0f, 1f)
    val remainingKm: Double get() = (targetKm - completedKm).coerceAtLeast(0.0)

    fun addRecord(km: Double, date: String = java.time.LocalDate.now().toString()): RunProgress {
        if (km <= 0.0 || km > 30.0) return this
        val effectiveKm = km.coerceAtMost(maxKmPerDay).let { if (it < minKmPerSession) it else it }
        val rounded = (Math.round(km * 100) / 100.0)
        return copy(
            completedKm = Math.round((completedKm + effectiveKm) * 100.0) / 100.0,
            effectiveSessions = effectiveSessions + 1,
            notes = (listOf(RunRecord(rounded, date, effectiveKm)) + notes).take(30),
        )
    }

    data class RunRecord(val rawKm: Double, val date: String, val countedKm: Double)

    fun toJson(): JSONObject = JSONObject()
        .put("targetKm", targetKm).put("completedKm", completedKm)
        .put("effectiveSessions", effectiveSessions).put("minKmPerSession", minKmPerSession)
        .put("maxKmPerDay", maxKmPerDay)
        .put("notes", org.json.JSONArray().also { a ->
            notes.forEach { r -> a.put(JSONObject().put("km", r.rawKm).put("date", r.date).put("counted", r.countedKm)) }
        })

    companion object {
        fun fromJson(o: JSONObject?): RunProgress {
            if (o == null) return RunProgress()
            val list = mutableListOf<RunRecord>()
            o.optJSONArray("notes")?.let { a ->
                for (i in 0 until a.length()) {
                    val r = a.optJSONObject(i) ?: continue
                    list += RunRecord(r.optDouble("km"), r.optString("date"), r.optDouble("counted"))
                }
            }
            return RunProgress(
                targetKm = o.optDouble("targetKm", 40.0).coerceIn(5.0, 300.0),
                completedKm = o.optDouble("completedKm", 0.0).coerceAtLeast(0.0),
                effectiveSessions = o.optInt("effectiveSessions", 0).coerceAtLeast(0),
                minKmPerSession = o.optDouble("minKmPerSession", 2.0),
                maxKmPerDay = o.optDouble("maxKmPerDay", 3.0),
                notes = list,
            )
        }

        fun load(context: Context): RunProgress {
            val raw = context.applicationContext.getSharedPreferences("jxau_fitness", Context.MODE_PRIVATE).getString("run_progress", null)
            return if (raw.isNullOrBlank()) RunProgress() else runCatching { fromJson(JSONObject(raw)) }.getOrDefault(RunProgress())
        }

        fun save(context: Context, p: RunProgress) {
            context.applicationContext.getSharedPreferences("jxau_fitness", Context.MODE_PRIVATE)
                .edit().putString("run_progress", p.toJson().toString()).apply()
        }
    }
}
