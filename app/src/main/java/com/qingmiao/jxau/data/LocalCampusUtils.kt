package com.qingmiao.jxau.data

object ParcelParser {
    private val carrierNames = listOf("拼多多", "淘宝", "天猫", "京东", "顺丰", "中通", "圆通", "申通", "韵达", "极兔", "德邦", "邮政", "EMS", "菜鸟驿站", "菜鸟", "兔喜生活", "丰巢", "递易")
    private val stationRegex = Regex("""(?:到|至|在|位于|请到)\s*([\u4e00-\u9fa5A-Za-z0-9·\-]{2,22}(?:驿站|快递驿站|快递柜|服务中心|服务点))""")
    private val knownStationRegex = Regex("""([\u4e00-\u9fa5A-Za-z0-9·\-]{0,12}(?:菜鸟驿站|兔喜生活|丰巢快递柜|快递驿站|快递服务中心))""")
    private val codeRegex = Regex("""(?:取件码|取货码|提取码|凭取件码|凭码)[：:\s]*([A-Za-z0-9][A-Za-z0-9\-]{2,15})""", RegexOption.IGNORE_CASE)
    private val dashedCodeRegex = Regex("""(?:^|[\s，,。;；])(\d{1,3}-\d{2,6})(?=$|[\s，,。;；])""")
    private val shelfRegex = Regex("""(\d{1,2})\s*号?\s*(?:货?架|层)""")
    private val trackingRegex = Regex("""(?<![A-Za-z0-9])((?:YT|SF|ZT|STO|YD|JT|JD|ZTO|YTO|EMS)?\d{12,15}|SF\d{10,14}|JD\d{10,15})(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)

    fun findTrackingNo(text: String): String = trackingRegex.find(text)?.groupValues?.getOrNull(1).orEmpty()

    fun parse(rawText: String, now: Long = System.currentTimeMillis()): List<ParcelItem> {
        val raw = rawText.trim()
        if (raw.length < 4 || raw.length > 2000) return emptyList()
        val carrier = carrierNames.firstOrNull { raw.contains(it, ignoreCase = true) }?.let { if (it == "菜鸟驿站") "菜鸟" else it }.orEmpty()
        val station = stationRegex.find(raw)?.groupValues?.getOrNull(1)?.take(28)
            ?: knownStationRegex.find(raw)?.groupValues?.getOrNull(1)?.take(28).orEmpty()
        val codes = (codeRegex.findAll(raw).map { it.groupValues[1] }.toList() + dashedCodeRegex.findAll(raw).map { it.groupValues[1] }.toList()).distinct()
        if (codes.isEmpty()) return emptyList()
        val shelf = shelfRegex.find(raw)?.value?.replace(" ", "").orEmpty()
        val tracking = findTrackingNo(raw)
        return codes.take(6).map { ParcelItem(station = station.trim(), pickupCode = it, shelf = shelf, carrier = carrier, rawText = raw.take(1000), createdAt = now, trackingNo = tracking) }
    }

    /** 支持一次粘贴多条短信（按空行或「【」分条）批量提取，自动去重同一取件码。 */
    fun parseBatch(text: String, now: Long = System.currentTimeMillis()): List<ParcelItem> {
        val normalized = text.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return emptyList()
        val chunks = normalized.split(Regex("\n\\s*\n|(?=【)"))
            .map { it.trim() }
            .filter { it.length >= 4 }
            .ifEmpty { listOf(normalized) }
        val out = linkedMapOf<String, ParcelItem>()
        chunks.forEachIndexed { idx, chunk ->
            parse(chunk, now + idx).forEach { item ->
                out.putIfAbsent("${item.station}|${item.pickupCode}", item)
            }
        }
        if (out.isEmpty()) {
            // 若多行合并了不同驿站，回退整体解析
            parse(normalized, now).forEach { out.putIfAbsent("${it.station}|${it.pickupCode}", it) }
        }
        return out.values.toList()
    }
}

data class ParcelStationPreset(val name: String, val hint: String)

/** 江农常见快递点预设；点击后调用地图搜索导航。 */
val JXAU_PARCEL_PRESETS = listOf(
    ParcelStationPreset("南区菜鸟驿站", "江西农业大学南区宿舍区/商业街菜鸟驿站"),
    ParcelStationPreset("北区菜鸟驿站", "江西农业大学北区宿舍区菜鸟驿站"),
    ParcelStationPreset("兔喜生活（南北区）", "江西农业大学 兔喜生活"),
    ParcelStationPreset("丰巢快递柜", "江西农业大学 丰巢快递柜"),
    ParcelStationPreset("京东派/顺丰服务点", "江西农业大学 京东 顺丰 快递"),
    ParcelStationPreset("邮政 EMS 服务点", "江西农业大学 邮政 EMS"),
)

object ExpressQueryHelper {
    private val map = mapOf(
        "顺丰" to "shunfeng", "中通" to "zhongtong", "圆通" to "yuantong", "申通" to "shentong",
        "韵达" to "yunda", "极兔" to "jtexpress", "邮政" to "youzhengguonei", "EMS" to "ems", "德邦" to "debangwuliu",
    )

    fun guessCarrier(trackingNo: String): String {
        val u = trackingNo.uppercase()
        return when {
            u.startsWith("SF") -> "顺丰"
            u.startsWith("YT") -> "圆通"
            u.startsWith("ZTO") || u.startsWith("ZT") -> "中通"
            u.startsWith("YD") -> "韵达"
            u.startsWith("JT") -> "极兔"
            u.startsWith("STO") || u.startsWith("ST") -> "申通"
            u.startsWith("JD") -> "京东"
            u.startsWith("EMS") -> "EMS"
            else -> ""
        }
    }

    /** 快递100 网页查询链接（免 key、跳转官方/聚合查询页，不在本机伪造物流轨迹）。 */
    fun kuaidi100Url(carrier: String, trackingNo: String): String {
        val com = map[carrier].orEmpty()
        val no = java.net.URLEncoder.encode(trackingNo.trim(), "UTF-8")
        return "https://www.kuaidi100.com/chaxun?nu=$no" + if (com.isNotBlank()) "&com=$com" else ""
    }

    fun mapSearchUrl(station: String): String =
        "https://uri.amap.com/search?keyword=${java.net.URLEncoder.encode("江西农业大学 $station", "UTF-8")}&city=南昌&src=jiangnong-helper"
}

data class ElectricityTrend(
    val latest: ElectricityReading? = null,
    val previous: ElectricityReading? = null,
    val days: Long = 0,
    val averageDaily: Double? = null,
    val estimatedDaysLeft: Double? = null,
    val lowBalance: Boolean = false,
)

fun computeElectricityTrend(readings: List<ElectricityReading>, threshold: Double = 10.0): ElectricityTrend {
    val sorted = readings.sortedByDescending { it.recordedAt }
    val latest = sorted.firstOrNull() ?: return ElectricityTrend()
    val previous = sorted.drop(1).firstOrNull { it.recordedAt < latest.recordedAt }
    if (previous == null) return ElectricityTrend(latest, null, lowBalance = latest.balance <= threshold)
    val days = ((latest.recordedAt - previous.recordedAt) / 86_400_000L).coerceAtLeast(1)
    val spent = previous.balance - latest.balance
    val avg = if (spent > 0) spent / days else null
    return ElectricityTrend(latest, previous, days, avg, if (avg != null && avg > 0) latest.balance / avg else null, latest.balance <= threshold)
}

/**
 * 只取最新一条读数所属的电表来源（source）序列计算趋势，避免照明/空调/完美校园独立电表互相算出假消耗。
 */
fun computeIsolatedElectricityTrend(readings: List<ElectricityReading>, threshold: Double = 10.0): ElectricityTrend {
    val latest = readings.maxByOrNull { it.recordedAt } ?: return ElectricityTrend()
    return computeElectricityTrend(readings.filter { it.source == latest.source }, threshold)
}

data class CountdownTemplate(val key: String, val title: String, val note: String)
val COUNTDOWN_TEMPLATES = listOf(
    CountdownTemplate("cet4", "大学英语四级", "全国大学英语四、六级考试 · 每年 6 月 / 12 月，具体以官方通知为准"),
    CountdownTemplate("cet6", "大学英语六级", "全国大学英语四、六级考试 · 每年 6 月 / 12 月，具体以官方通知为准"),
    CountdownTemplate("kaoyan", "考研初试", "全国硕士研究生招生考试初试"),
    CountdownTemplate("teacher", "教师资格证考试", "中小学教师资格考试"),
    CountdownTemplate("ncre", "计算机等级考试", "全国计算机等级考试"),
    CountdownTemplate("final", "期末考试", "本学期期末考试"),
    CountdownTemplate("custom", "自定义倒计时", "自己填写目标名称与日期"),
)

fun countdownDays(targetDate: String, today: java.time.LocalDate = java.time.LocalDate.now()): Long? {
    val target = runCatching { java.time.LocalDate.parse(targetDate) }.getOrNull() ?: return null
    return java.time.temporal.ChronoUnit.DAYS.between(today, target)
}

fun countdownLabel(days: Long): String = when {
    days > 1 -> "还剩 $days 天"
    days == 1L -> "就是明天"
    days == 0L -> "就是今天"
    else -> "已过去 ${-days} 天"
}
