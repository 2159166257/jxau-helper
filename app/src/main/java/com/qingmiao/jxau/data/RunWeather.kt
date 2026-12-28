package com.qingmiao.jxau.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class RunWeatherAdvice(
    val score: Int, // 0..100 跑步适宜指数
    val level: String, // 非常适宜 / 适宜 / 一般 / 不适宜
    val summary: String,
    val tips: List<String>,
    val tempC: Double,
    val feelsLikeC: Double,
    val humidity: Int,
    val windKmh: Double,
    val precipProb: Int,
    val weatherCode: Int,
    val bestWindowText: String,
    val locationName: String,
    val fetchedAt: Long,
)

object RunWeatherScorer {
    fun levelOf(score: Int): String = when {
        score >= 85 -> "非常适宜"
        score >= 70 -> "适宜"
        score >= 45 -> "一般"
        else -> "不适宜"
    }

    fun weatherText(code: Int): String = when (code) {
        0 -> "晴"
        1 -> "大部晴朗"
        2 -> "局部多云"
        3 -> "阴"
        45, 48 -> "雾"
        51, 53, 55 -> "毛毛雨"
        56, 57 -> "冻毛毛雨"
        61 -> "小雨"
        63 -> "中雨"
        65 -> "大雨"
        66, 67 -> "冻雨"
        71, 73, 75, 77 -> "雪"
        80 -> "小阵雨"
        81 -> "阵雨"
        82 -> "强阵雨"
        85, 86 -> "阵雪"
        95 -> "雷暴"
        96, 99 -> "强雷暴冰雹"
        else -> "天气"
    }

    /** 纯函数评分：考虑体感温度、降水概率、天气现象、湿度、风速。 */
    fun score(tempC: Double, feelsLikeC: Double, humidity: Int, windKmh: Double, precipProb: Int, weatherCode: Int): Triple<Int, String, List<String>> {
        var s = 100.0
        val tips = mutableListOf<String>()
        // 体感温度（比干球温度更贴近跑步体验）
        when {
            feelsLikeC > 35.0 -> { s -= 40; tips += "体感超 35°C 极易中暑，请避开白天户外跑" }
            feelsLikeC > 30.0 -> { s -= 20; tips += "体感偏热，降低配速、补水并选阴凉路线" }
            feelsLikeC < -5.0 -> { s -= 35; tips += "体感严寒，注意防冻并充分热身" }
            feelsLikeC < 5.0 -> { s -= 20; tips += "体感寒冷，充分动态热身、戴手套防风" }
            feelsLikeC in 12.0..20.0 -> { tips += "体感温度舒适，最适合有氧慢跑或节奏跑" }
            else -> {}
        }
        when {
            weatherCode >= 95 -> { s -= 55; tips += "有雷暴风险，严禁户外跑步！" }
            weatherCode in 71..77 || weatherCode in 85..86 -> { s -= 40; tips += "降雪路滑，注意摔倒风险" }
            weatherCode in setOf(61, 63, 65, 66, 67, 80, 81, 82) -> { s -= 30; tips += "正在下雨或阵雨明显，建议改室内训练" }
            weatherCode in setOf(51, 53, 55, 56, 57) -> { s -= 15; tips += "有轻微毛毛雨，路面可能湿滑" }
            weatherCode in setOf(45, 48) -> { s -= 15; tips += "有雾能见度较低，注意道路车辆" }
            else -> {}
        }
        when {
            precipProb >= 80 -> { s -= 25; tips += "降水概率高达 $precipProb%，出门务必带雨具或改室内" }
            precipProb >= 50 -> { s -= 12; tips += "降水概率 $precipProb%，留意临近降雨" }
            else -> {}
        }
        when {
            humidity > 85 -> { s -= 12; tips += "湿度偏大（$humidity%），闷热易出汗注意电解质" }
            humidity < 30 -> { s -= 6; tips += "空气干燥，注意补水" }
            else -> {}
        }
        when {
            windKmh >= 30 -> { s -= 20; tips += "风速较大（${windKmh.toInt()} km/h），顶风跑阻力明显" }
            windKmh >= 20 -> { s -= 8; tips += "有风（${windKmh.toInt()} km/h），注意侧风与配速波动" }
            else -> {}
        }
        val finalScore = s.toInt().coerceIn(0, 100)
        val summary = "${weatherText(weatherCode)} · ${tempC.toInt()}°C（体感 ${feelsLikeC.toInt()}°C）· 湿度 ${humidity}%"
        return Triple(finalScore, levelOf(finalScore), tips.take(4))
    }
}

class RunWeatherApi(
    private val client: OkHttpClient = OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build(),
) {
    suspend fun fetch(
        lat: Double = DEFAULT_LAT,
        lon: Double = DEFAULT_LON,
        locationName: String = DEFAULT_LOCATION_NAME,
    ): RunWeatherAdvice = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", lat.toString())
            .addQueryParameter("longitude", lon.toString())
            .addQueryParameter("current", "temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m")
            .addQueryParameter("hourly", "temperature_2m,precipitation_probability,wind_speed_10m")
            .addQueryParameter("timezone", "Asia/Shanghai")
            .addQueryParameter("forecast_days", "2")
            .build()
        val req = Request.Builder().url(url).header("User-Agent", "JiangnongHelper-Android").get().build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("天气服务返回 HTTP ${r.code}")
            val raw = r.body?.string().orEmpty()
            parseForecast(raw, locationName)
        }
    }

    fun parseForecast(raw: String, locationName: String): RunWeatherAdvice {
        val root = JSONObject(raw)
        val cur = root.getJSONObject("current")
        val temp = cur.getDouble("temperature_2m")
        val feels = cur.getDouble("apparent_temperature")
        val hum = cur.getInt("relative_humidity_2m")
        val wind = cur.getDouble("wind_speed_10m")
        val code = cur.getInt("weather_code")
        val hourly = root.optJSONObject("hourly")
        val precipArr = hourly?.optJSONArray("precipitation_probability")
        val hourTimes = hourly?.optJSONArray("time")
        var currentPrecip = 20
        val nowIso = cur.optString("time")
        if (hourTimes != null && precipArr != null) {
            for (i in 0 until hourTimes.length()) {
                val t = hourTimes.optString(i)
                if (t.startsWith(nowIso.take(13))) {
                    currentPrecip = if (precipArr.isNull(i)) 20 else precipArr.optInt(i, 20)
                    break
                }
            }
        }
        val (score, level, tips) = RunWeatherScorer.score(temp, feels, hum, wind, currentPrecip, code)
        val bestWindow = bestWindowText(hourly)
        return RunWeatherAdvice(
            score = score,
            level = level,
            summary = RunWeatherScorer.weatherText(code).let { "$it · ${"%.1f".format(temp)}°C（体感 ${"%.1f".format(feels)}°C）" },
            tips = tips.ifEmpty { listOf("天气条件良好，注意跑前热身与补水") },
            tempC = temp,
            feelsLikeC = feels,
            humidity = hum,
            windKmh = wind,
            precipProb = currentPrecip,
            weatherCode = code,
            bestWindowText = bestWindow,
            locationName = locationName,
            fetchedAt = System.currentTimeMillis(),
        )
    }

    /** 从未来 24 小时中找 06:00–21:00 里最干爽温和的连续 2 小时窗口。 */
    internal fun bestWindowText(hourly: JSONObject?): String {
        if (hourly == null) return "建议时段暂缺"
        val times = hourly.optJSONArray("time") ?: return "建议时段暂缺"
        val temps = hourly.optJSONArray("temperature_2m") ?: return "建议时段暂缺"
        val probs = hourly.optJSONArray("precipitation_probability") ?: return "建议时段暂缺"
        val n = minOf(times.length(), temps.length(), probs.length())
        if (n < 4) return "建议时段暂缺"
        data class Slot(val hourIdx: Int, val label: String, val cost: Double)
        val slots = (0 until n).mapNotNull { i ->
            val label = times.optString(i)
            val hour = label.substringAfter('T', "").take(2).toIntOrNull() ?: return@mapNotNull null
            if (hour !in 6..20) return@mapNotNull null
            val t = temps.optDouble(i, 25.0)
            val p = probs.optDouble(i, 20.0)
            val tempPenalty = kotlin.math.abs(t - 16.0) * 2.0
            Slot(i, label.substringAfter('T'), tempPenalty + p * 1.4)
        }
        if (slots.isEmpty()) return "建议时段暂缺"
        val best = slots.minByOrNull { it.cost } ?: return "建议时段暂缺"
        val nextLabel = times.optString(best.hourIdx + 1).substringAfter('T', "")
        return "较佳时段 ${best.label.take(5)}–${nextLabel.take(5)}"
    }

    companion object {
        const val DEFAULT_LAT = 28.7596
        const val DEFAULT_LON = 115.8277
        const val DEFAULT_LOCATION_NAME = "江西农业大学（南昌）"
        private const val PREFS = "jxau_run_weather_cache"

        fun loadCached(context: Context): RunWeatherAdvice? {
            val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("raw", null) ?: return null
            return runCatching { parseCached(raw) }.getOrNull()
        }

        private fun parseCached(raw: String): RunWeatherAdvice {
            val o = JSONObject(raw)
            val tips = mutableListOf<String>()
            o.optJSONArray("tips")?.let { a -> for (i in 0 until a.length()) tips += a.optString(i) }
            return RunWeatherAdvice(
                score = o.optInt("score"), level = o.optString("level"), summary = o.optString("summary"), tips = tips,
                tempC = o.optDouble("tempC"), feelsLikeC = o.optDouble("feelsLikeC"), humidity = o.optInt("humidity"),
                windKmh = o.optDouble("windKmh"), precipProb = o.optInt("precipProb"), weatherCode = o.optInt("weatherCode"),
                bestWindowText = o.optString("bestWindowText"), locationName = o.optString("locationName"), fetchedAt = o.optLong("fetchedAt"),
            )
        }

        fun saveCached(context: Context, advice: RunWeatherAdvice) {
            val o = JSONObject()
                .put("score", advice.score).put("level", advice.level).put("summary", advice.summary)
                .put("tips", org.json.JSONArray(advice.tips))
                .put("tempC", advice.tempC).put("feelsLikeC", advice.feelsLikeC).put("humidity", advice.humidity)
                .put("windKmh", advice.windKmh).put("precipProb", advice.precipProb).put("weatherCode", advice.weatherCode)
                .put("bestWindowText", advice.bestWindowText).put("locationName", advice.locationName).put("fetchedAt", advice.fetchedAt)
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("raw", o.toString()).apply()
        }
    }
}
