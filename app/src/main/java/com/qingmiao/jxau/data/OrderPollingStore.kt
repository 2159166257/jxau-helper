package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * 真实订单状态轮询快照：记录 U净订单与快递单号的最近状态及状态变化时间，
 * 使通知只围绕「状态跃迁」发出，避免同一订单每轮后台同步重复推送。
 */
data class OrderWatchRecord(
    val key: String,
    val kind: String,
    val state: String,
    val changedAt: Long,
    val title: String,
    val body: String,
    val route: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("key", key).put("kind", kind).put("state", state)
        .put("changedAt", changedAt).put("title", title).put("body", body).put("route", route)

    companion object {
        fun fromJson(o: JSONObject) = OrderWatchRecord(
            key = o.optString("key"), kind = o.optString("kind"), state = o.optString("state"),
            changedAt = o.optLong("changedAt"), title = o.optString("title"),
            body = o.optString("body"), route = o.optString("route"),
        )
    }
}

class OrderWatchStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("jxau_order_watch", Context.MODE_PRIVATE)

    fun snapshot(): List<OrderWatchRecord> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_RECORDS, "[]").orEmpty())
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let { o -> OrderWatchRecord.fromJson(o) } }
    }.getOrDefault(emptyList())

    @Synchronized
    fun update(records: List<OrderWatchRecord>, now: Long = System.currentTimeMillis()) {
        val trimmed = records.sortedByDescending { it.changedAt }.take(MAX_RECORDS)
        val arr = JSONArray()
        trimmed.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_RECORDS, arr.toString()).putLong(KEY_LAST_POLL, now).apply()
    }

    fun lastPollAt(): Long = prefs.getLong(KEY_LAST_POLL, 0L)

    fun clear() = prefs.edit().clear().apply()

    companion object {
        private const val KEY_RECORDS = "records_v1"
        private const val KEY_LAST_POLL = "last_poll_at"
        private const val MAX_RECORDS = 120
    }
}

/** 纯 JVM 订单状态跃迁判定与通知去重，便于单元测试。 */
object OrderPollingEvaluator {
    const val POLL_INTERVAL_MS = 15L * 60 * 1000
    const val TERMINAL_TTL_MS = 24L * 60 * 60 * 1000

    fun shouldPoll(now: Long, lastPollAt: Long): Boolean =
        lastPollAt <= 0L || now - lastPollAt >= POLL_INTERVAL_MS || now - lastPollAt < -60_000L

    /**
     * 对每个订单计算规范状态；只有状态真正变化时才生成一条「跃迁」提醒。
     * 同一终态订单在 [TERMINAL_TTL_MS] 内也不会再次推送。
     */
    fun evaluate(
        orders: List<OrderWatchRecord>,
        previous: List<OrderWatchRecord>,
        now: Long = System.currentTimeMillis(),
    ): List<OrderWatchRecord> {
        val old = previous.associateBy { it.key }
        val out = mutableListOf<OrderWatchRecord>()
        for (order in orders) {
            val prior = old[order.key]
            if (prior == null) {
                // 首次发现：不推送重复提醒，只建立基线，除非它本身是刚发生的状态事件。
                out += order
                continue
            }
            if (prior.state == order.state) {
                out += prior
                continue
            }
            if (prior.state == "done" && now - prior.changedAt < TERMINAL_TTL_MS) {
                out += prior
                continue
            }
            out += order
        }
        // 保留近期未消失的旧记录，避免缓存清理后重复推送。
        val activeKeys = orders.map { it.key }.toSet()
        old.values.filter { it.key !in activeKeys && it.state != "done" && now - it.changedAt < TERMINAL_TTL_MS }
            .forEach { out += it }
        return out
    }

    fun ujingState(order: UJingOrder): String = when {
        !order.isActive -> "done"
        order.paused -> "paused"
        order.remainSeconds in 1..600 -> "finishing"
        else -> "running"
    }

    /** 快递物流状态跃迁：仅依据真实查询到的物流文本生成事件，不伪造轨迹。 */
    fun parcelAlert(trackingNo: String, statusText: String, title: String, route: String = "parcels"): OrderWatchRecord? {
        val no = trackingNo.trim()
        if (no.isBlank() || statusText.isBlank()) return null
        val normalized = statusText.trim().lowercase()
        val state = when {
            normalized.contains("签收") || normalized.contains("已取") || normalized.contains("完成") -> "done"
            normalized.contains("派送") || normalized.contains("运输") || normalized.contains("到达") -> "transit"
            normalized.contains("揽收") || normalized.contains("已发货") -> "picked_up"
            else -> "unknown"
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(no.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }.take(16)
        return OrderWatchRecord("parcel:$digest", "parcel", state, System.currentTimeMillis(), title, statusText.trim(), route)
    }

    fun ujingAlert(order: UJingOrder, state: String): OrderWatchRecord? {
        val key = "ujing:${order.orderKey.ifBlank { order.id.toString() }}"
        val title = when (state) {
            "finishing" -> "U净订单即将结束"
            "paused" -> "U净订单已暂停"
            "done" -> "U净订单已完成"
            else -> return null
        }
        val body = listOfNotNull(
            order.storeName.takeIf { it.isNotBlank() },
            "${order.deviceName.ifBlank { "洗衣设备" }} ${order.deviceNo}".takeIf { it.isNotBlank() },
            when (state) {
                "finishing" -> "约 ${(order.remainSeconds + 59) / 60} 分钟后结束，记得及时下机/取衣"
                "paused" -> "请查看设备状态，必要时重新确认订单"
                else -> "请及时取衣并确认设备状态"
            },
        ).joinToString(" · ")
        return OrderWatchRecord(key, "ujing", state, System.currentTimeMillis(), title, body, "ujing")
    }
}
