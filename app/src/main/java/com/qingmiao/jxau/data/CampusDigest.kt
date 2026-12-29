package com.qingmiao.jxau.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.roundToInt

private val DIGEST_ZONE: ZoneId = ZoneId.of("Asia/Shanghai")
private const val DIGEST_EXAM_WINDOW_DAYS = 14L

/**
 * v2.25.0 每日校园摘要：先复用 AlertEvaluator 的完整提醒，再补充考试日历、两路电表低余额与每周乐跑里程碑。
 * 纯 Kotlin，无 Android 依赖；开关、免打扰与 20 小时通知去重分别由本函数和 NotificationCenter 保证。
 */
fun buildDigestAlerts(
    state: PersistedState,
    examItems: List<ExamPlanItem>,
    runCompletedKm: Double,
    runTargetKm: Double,
    now: Long = System.currentTimeMillis(),
): List<CampusAlert> {
    val settings = state.settings
    val zoned = Instant.ofEpochMilli(now).atZone(DIGEST_ZONE)
    val today = zoned.toLocalDate()
    val quiet = isDigestQuiet(settings, zoned.hour)
    fun allows(kind: String): Boolean = kind in settings.alertKinds && (!quiet || kind == "session")

    val base = AlertEvaluator.evaluate(state, emptyList(), now)
    val additions = mutableListOf<CampusAlert>()

    if (allows("exam_calendar")) {
        val upcoming = examItems.mapNotNull { item ->
            val days = item.daysLeft(today) ?: return@mapNotNull null
            if (days !in 0L..DIGEST_EXAM_WINDOW_DAYS) null else item to days
        }
        val preferred = upcoming.filterNot { (item, _) -> isReferenceExam(item) }
        val picked = if (preferred.isNotEmpty()) {
            preferred
        } else {
            upcoming.filter { (item, _) -> isReferenceExam(item) }
                .sortedWith(compareBy<Pair<ExamPlanItem, Long>> { it.first.date }.thenBy { it.first.title })
                .take(1)
        }
        picked.forEach { (item, days) ->
            val whenText = when (days) {
                0L -> "今天"
                1L -> "明天"
                else -> "${days} 天后"
            }
            val reference = isReferenceExam(item)
            val bodyParts = listOf(item.date, item.timeText, item.location)
                .filter { it.isNotBlank() }
                .toMutableList()
            if (reference) bodyParts += "参考窗口，以官方通知为准"
            additions += CampusAlert(
                id = "digest_exam:${item.id}:${item.date}",
                kind = "exam_calendar",
                title = "考试提醒：${item.title}（$whenText）",
                body = bodyParts.joinToString(" · "),
                route = "exam_calendar",
                priority = if (days <= 1L) 3 else 1,
            )
        }
    }

    // AlertEvaluator 只按全量最新快照检查低余额；这里补齐另一路电表，但跳过已由旧逻辑覆盖的来源/房间。
    if (allows("electricity")) {
        val threshold = state.lifeSettings.lowBalanceThreshold
        if (threshold.isFinite() && threshold > 0.0) {
            listOf("lighting" to "照明", "cloud_aircon" to "空调").forEach { (source, label) ->
                val latest = state.electricitySnapshots
                    .filter { it.source == source && it.remainingKwh.isFinite() && it.remainingKwh >= 0.0 }
                    .maxByOrNull { it.capturedAt }
                    ?: return@forEach
                if (latest.remainingKwh > threshold) return@forEach
                val coveredByBase = base.any {
                    it.kind == "electricity" && it.id.startsWith("power:$source:${latest.roomKey}:")
                }
                if (coveredByBase) return@forEach
                additions += CampusAlert(
                    id = "digest_power:$source:${latest.roomKey}:$today",
                    kind = "electricity",
                    title = "${label}电量偏低",
                    body = "${latest.roomName.ifBlank { label }} 剩余 ${digestOneDecimal(latest.remainingKwh)} 度，" +
                        "低于提醒阈值 ${digestOneDecimal(threshold)} 度，请及时充值",
                    route = "electricity",
                    priority = 2,
                )
            }
        }
    }

    // 每周一输出一次累计进度里程碑；同一 ISO 周使用同一 id，避免每日 Worker 重复轰炸。
    if (allows("run") && zoned.dayOfWeek == DayOfWeek.MONDAY &&
        runCompletedKm.isFinite() && runCompletedKm > 0.0 &&
        runTargetKm.isFinite() && runTargetKm > 0.0
    ) {
        val percent = (runCompletedKm / runTargetKm * 100.0).roundToInt().coerceIn(0, 100)
        val milestone = when {
            percent >= 100 -> 100
            percent >= 75 -> 75
            percent >= 50 -> 50
            percent >= 25 -> 25
            else -> 0
        }
        val weekFields = WeekFields.ISO
        val weekKey = "${zoned.get(weekFields.weekBasedYear())}-W" +
            zoned.get(weekFields.weekOfWeekBasedYear()).toString().padStart(2, '0')
        val remaining = (runTargetKm - runCompletedKm).coerceAtLeast(0.0)
        val title = when {
            percent >= 100 -> "乐跑自查目标已达标"
            milestone > 0 -> "乐跑自查已达 ${milestone}% 里程碑"
            else -> "本周乐跑自查进度 $percent%"
        }
        val body = runProgressSummary(runCompletedKm, runTargetKm) +
            if (remaining > 0.0) " · 距离目标还差 ${digestOneDecimal(remaining)}km（本地记录，仅供自查）" else "（本地记录，仅供自查）"
        additions += CampusAlert(
            id = "digest_run:$weekKey:$milestone",
            kind = "run",
            title = title,
            body = body,
            route = "fitness",
            priority = 1,
        )
    }

    return (base + additions)
        .distinctBy { it.id }
        .sortedWith(compareByDescending<CampusAlert> { it.priority }.thenBy { it.id })
}

private fun isReferenceExam(item: ExamPlanItem): Boolean =
    !item.official && (item.id.startsWith("ref_") || item.title.contains("参考") || item.note.contains("参考窗口"))

private fun isDigestQuiet(settings: AppSettings, hour: Int): Boolean {
    val start = settings.quietStartHour
    val end = settings.quietEndHour
    if (start !in 0..23 || end !in 0..23 || start == end) return false
    return if (start < end) hour in start until end else hour >= start || hour < end
}

private fun digestOneDecimal(value: Double): String = String.format(Locale.US, "%.1f", value)
