package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 本地崩溃与异常环形缓冲（v2.16.0）：
 * - 捕获未处理异常与同步/后台关键异常，按时间保留最近 [MAX_ENTRIES] 条；
 * - 落盘前经 [LogSanitizer.mask] 脱敏，绝不写入 Cookie、密码、token、学号与手机号；
 * - 用户可在「同步诊断」一键分享脱敏诊断包，便于定位上游协议变更。
 */
object CrashLogBuffer {
    const val MAX_ENTRIES = 60
    private const val FILE_NAME = "crash-ring-v1.json"
    private val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Shanghai")
    }
    private val lock = Any()
    private val entries = ArrayDeque<CrashEntry>()
    private var initializedContext: Context? = null

    data class CrashEntry(
        val at: Long,
        val level: String,
        val source: String,
        val message: String,
        val stack: String = "",
    ) {
        fun toJson(): JSONObject = JSONObject()
            .put("at", at)
            .put("level", level)
            .put("source", source)
            .put("message", message)
            .put("stack", stack)

        companion object {
            fun fromJson(o: JSONObject): CrashEntry = CrashEntry(
                at = o.optLong("at", 0L),
                level = o.optString("level", "WARN"),
                source = o.optString("source", "app"),
                message = o.optString("message", ""),
                stack = o.optString("stack", ""),
            )
        }
    }

    @JvmStatic
    fun install(context: Context) {
        val app = context.applicationContext
        load(app)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            record("FATAL", "uncaught:${thread.name}", error)
            previous?.uncaughtException(thread, error)
        }
    }

    fun init(context: Context) = load(context.applicationContext)

    fun record(level: String, source: String, throwable: Throwable, maxStackLines: Int = 12) {
        val stack = throwable.stackTrace?.take(maxStackLines)?.joinToString("\n") {
            "at ${it.className}.${it.methodName}(${it.fileName ?: "?"}:${it.lineNumber})"
        }.orEmpty()
        append(CrashEntry(System.currentTimeMillis(), level, source, throwable.toUserMessage(), stack))
    }

    fun record(level: String, source: String, message: String) {
        append(CrashEntry(System.currentTimeMillis(), level, source, message))
    }

    @Synchronized
    fun snapshot(): List<CrashEntry> = synchronized(lock) { entries.toList() }

    @Synchronized
    fun clear(context: Context) {
        synchronized(lock) { entries.clear() }
        initializedContext = context.applicationContext
        runCatching { file(context).delete() }
    }

    /** 纯函数：把崩溃条目与同步状态渲染成脱敏诊断文本，可直接分享。 */
    fun renderDiagnosticReport(
        versionName: String,
        sources: List<SyncSourceStatus>,
        crashes: List<CrashEntry>,
        now: Long = System.currentTimeMillis(),
    ): String = buildString {
        appendLine("江农helper v$versionName 脱敏诊断报告")
        appendLine("生成时间：${formatTime(now)}（Asia/Shanghai）")
        appendLine("说明：本报告仅含本机状态与脱敏后的错误摘要，不含 Cookie、密码、token、学号或手机号。")
        appendLine()
        appendLine("【数据源状态】")
        if (sources.isEmpty()) appendLine("暂无同步记录")
        sources.forEach { s ->
            val label = s.label.ifBlank { SyncStatusStore.DEFAULT_LABELS[s.key] ?: s.key }
            val success = if (s.lastSuccessAt > 0L) formatTime(s.lastSuccessAt) else "尚未成功"
            val err = if (s.lastError.isBlank()) "无" else LogSanitizer.mask(s.lastError)
            appendLine("- $label：最近成功 $success；尝试 ${s.attempts} 次 / 失败 ${s.failures} 次；上游异常=${s.upstreamChanged}；最近错误=$err")
        }
        appendLine()
        appendLine("【最近异常（最多 ${crashes.size} 条）】")
        if (crashes.isEmpty()) appendLine("暂无异常记录")
        crashes.forEach { e ->
            appendLine("- [${e.level}] ${formatTime(e.at)} ${LogSanitizer.mask(e.source)}：${LogSanitizer.mask(e.message)}")
            if (e.stack.isNotBlank()) appendLine("  ${LogSanitizer.mask(e.stack).replace("\n", "\n  ").take(600)}")
        }
    }

    fun formatTime(epoch: Long): String = formatter.format(Date(epoch))

    private fun append(entry: CrashEntry) {
        val safe = entry.copy(
            source = LogSanitizer.mask(entry.source).take(100),
            message = LogSanitizer.mask(entry.message).take(400),
            stack = LogSanitizer.mask(entry.stack).take(1600),
        )
        synchronized(lock) {
            entries.addLast(safe)
            while (entries.size > MAX_ENTRIES) entries.removeFirst()
            initializedContext?.let { runCatching { persist(it) } }
        }
    }

    private fun load(context: Context) {
        synchronized(lock) {
            if (initializedContext != null) return
            initializedContext = context
            val f = file(context)
            val raw = runCatching { if (f.exists()) f.readText(Charsets.UTF_8) else null }.getOrNull() ?: return
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    entries.addLast(CrashEntry.fromJson(arr.getJSONObject(i)))
                }
                while (entries.size > MAX_ENTRIES) entries.removeFirst()
            }
        }
    }

    private fun persist(context: Context?) {
        if (context == null) return
        val copy = synchronized(lock) { entries.toList() }
        val arr = JSONArray()
        copy.forEach { arr.put(it.toJson()) }
        runCatching { file(context).writeText(arr.toString(), Charsets.UTF_8) }
    }

    private fun file(context: Context): File = File(context.filesDir, FILE_NAME)
}
