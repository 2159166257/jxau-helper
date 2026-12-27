package com.qingmiao.jxau.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * 上游协议漂移预警（v2.16.0）：
 * 按「接口维度」记录响应结构哈希、连续失败次数与最近错误，用来区分临时网络抖动与上游字段/结构变更。
 * 纯 JVM 数据结构，便于单元测试与诊断页展示。
 */
data class DriftRecord(
    val endpoint: String,
    val label: String,
    val structureHash: String = "",
    val consecutiveFailures: Int = 0,
    val lastError: String = "",
    val lastSuccessAt: Long = 0L,
    val lastCheckedAt: Long = 0L,
) {
    val suspectedDrift: Boolean
        get() = consecutiveFailures >= 2 || lastError.contains(UpstreamDetector.WARNING_TAG)

    fun toJson(): JSONObject = JSONObject()
        .put("endpoint", endpoint)
        .put("label", label)
        .put("structureHash", structureHash)
        .put("consecutiveFailures", consecutiveFailures)
        .put("lastError", lastError)
        .put("lastSuccessAt", lastSuccessAt)
        .put("lastCheckedAt", lastCheckedAt)

    companion object {
        fun fromJson(o: JSONObject): DriftRecord = DriftRecord(
            endpoint = o.optString("endpoint"),
            label = o.optString("label"),
            structureHash = o.optString("structureHash"),
            consecutiveFailures = o.optInt("consecutiveFailures"),
            lastError = o.optString("lastError"),
            lastSuccessAt = o.optLong("lastSuccessAt"),
            lastCheckedAt = o.optLong("lastCheckedAt"),
        )
    }
}

object UpstreamDrift {
    const val KEY = "upstream_drift_v1"
    val ENDPOINTS = linkedMapOf(
        "jw" to "教务接口",
        "power" to "完美校园水电",
        "energy" to "宿舍智能水电",
        "ujing" to "U净",
        "library" to "图书馆检索",
        "xxt" to "学习通",
        "classroom" to "空教室",
    )

    /** 对 JSON 结构取稳定指纹：只含键名与容器类型，不含任何业务值。 */
    fun structureHash(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val hash = runCatching {
            val parsed = org.json.JSONTokener(raw).nextValue()
            val sb = StringBuilder()
            appendStructure(parsed, sb, 0)
            sb.toString().hashCode().toUInt().toString(16).padStart(8, '0')
        }.getOrNull()
        return hash ?: "RAW:${raw.length}:${raw.hashCode().toUInt().toString(16)}"
    }

    private fun appendStructure(value: Any?, sb: StringBuilder, depth: Int) {
        if (depth > 6) { sb.append("..."); return }
        when (value) {
            is JSONObject -> {
                sb.append('{')
                val keys = (0 until value.length()).map { i -> value.names()?.optString(i).orEmpty() }.sorted()
                keys.forEach { k -> sb.append(k).append(':'); appendStructure(value.opt(k), sb, depth + 1); sb.append(',') }
                sb.append('}')
            }
            is JSONArray -> {
                sb.append('[')
                if (value.length() > 0) appendStructure(value.opt(0), sb, depth + 1)
                sb.append("]${value.length()}")
            }
            else -> sb.append("V")
        }
    }

    fun recordSuccess(
        current: Map<String, DriftRecord>,
        endpoint: String,
        structure: String?,
        now: Long = System.currentTimeMillis(),
    ): Map<String, DriftRecord> {
        val label = ENDPOINTS[endpoint] ?: endpoint
        val hash = structureHash(structure)
        return current + (endpoint to (current[endpoint] ?: DriftRecord(endpoint, label)).copy(
            structureHash = hash.ifBlank { current[endpoint]?.structureHash.orEmpty() },
            consecutiveFailures = 0,
            lastError = "",
            lastSuccessAt = now,
            lastCheckedAt = now,
        ))
    }

    fun recordFailure(
        current: Map<String, DriftRecord>,
        endpoint: String,
        error: String,
        structure: String? = null,
        now: Long = System.currentTimeMillis(),
    ): Map<String, DriftRecord> {
        val label = ENDPOINTS[endpoint] ?: endpoint
        val old = current[endpoint] ?: DriftRecord(endpoint, label)
        val hash = structureHash(structure)
        val errorChanged = hash.isNotBlank() && hash != old.structureHash && old.structureHash.isNotBlank()
        val hint = if (errorChanged) "${UpstreamDetector.WARNING_TAG}响应结构变化；$error" else error
        return current + (endpoint to old.copy(
            structureHash = hash.ifBlank { old.structureHash },
            consecutiveFailures = old.consecutiveFailures + 1,
            lastError = LogSanitizer.mask(hint, 300),
            lastCheckedAt = now,
        ))
    }

    fun cleared(current: Map<String, DriftRecord>, endpoint: String, now: Long = System.currentTimeMillis()): Map<String, DriftRecord> {
        val label = ENDPOINTS[endpoint] ?: endpoint
        val old = current[endpoint] ?: DriftRecord(endpoint, label)
        return current + (endpoint to old.copy(consecutiveFailures = 0, lastError = "", lastCheckedAt = now))
    }

    fun driftRecords(current: Map<String, DriftRecord>): List<DriftRecord> =
        current.values.filter { it.suspectedDrift }.sortedBy { it.endpoint }

    fun load(context: android.content.Context): Map<String, DriftRecord> {
        val raw = runCatching {
            context.getSharedPreferences("qingmiao_campus_jxau", android.content.Context.MODE_PRIVATE)
                .getString(KEY, null)
        }.getOrNull() ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                runCatching { DriftRecord.fromJson(arr.getJSONObject(i)) }.getOrNull()
            }.associateBy { it.endpoint }
        }.getOrDefault(emptyMap())
    }

    fun save(context: android.content.Context, records: Map<String, DriftRecord>) {
        val arr = JSONArray()
        records.values.sortedBy { it.endpoint }.forEach { arr.put(it.toJson()) }
        runCatching {
            context.getSharedPreferences("qingmiao_campus_jxau", android.content.Context.MODE_PRIVATE)
                .edit().putString(KEY, arr.toString()).apply()
        }
    }
}
