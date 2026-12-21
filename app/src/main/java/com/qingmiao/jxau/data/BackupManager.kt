package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

data class BackupSnapshot(
    val id: String,
    val fileName: String,
    val createdAt: Long,
    val trigger: String,
    val appVersion: String,
    val size: Long,
    val courses: Int,
    val grades: Int,
    val ledger: Int,
    val todos: Int,
) {
    val isAuto: Boolean get() = trigger == "daily" || trigger == "sync"

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("fileName", fileName).put("createdAt", createdAt).put("trigger", trigger)
        .put("appVersion", appVersion).put("size", size).put("courses", courses).put("grades", grades)
        .put("ledger", ledger).put("todos", todos)

    companion object {
        fun fromJson(o: JSONObject) = BackupSnapshot(
            id = o.optString("id"), fileName = o.optString("fileName"), createdAt = o.optLong("createdAt"),
            trigger = o.optString("trigger", "manual"), appVersion = o.optString("appVersion"),
            size = o.optLong("size"), courses = o.optInt("courses"), grades = o.optInt("grades"),
            ledger = o.optInt("ledger"), todos = o.optInt("todos"),
        )
    }
}

class BackupStore(context: Context) {
    private val dir = File(context.filesDir, "backups").apply { mkdirs() }
    private val indexFile = File(dir, "index.json")

    fun list(): List<BackupSnapshot> = readIndex().sortedByDescending { it.createdAt }

    private fun readIndex(): MutableList<BackupSnapshot> {
        val out = mutableListOf<BackupSnapshot>()
        if (indexFile.exists()) runCatching {
            val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out += BackupSnapshot.fromJson(it) }
        }
        return out.filter { File(dir, it.fileName).exists() }.toMutableList()
    }

    private fun writeIndex(items: List<BackupSnapshot>) {
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        indexFile.writeText(arr.toString(), Charsets.UTF_8)
    }

    @Synchronized
    fun create(state: PersistedState, trigger: String, appVersion: String, allowDailyDuplicate: Boolean = false): BackupSnapshot? {
        val existing = readIndex()
        val today = LocalDate.now()
        if (!allowDailyDuplicate && (trigger == "daily" || trigger == "sync")) {
            val zone = ZoneId.systemDefault()
            val already = existing.any {
                it.trigger == trigger && java.time.Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() == today
            }
            if (already) return null
        }
        val json = state.toJson().toString(2)
        val id = UUID.randomUUID().toString()
        val fileName = "snapshot-${System.currentTimeMillis()}-${id.take(8)}.json"
        val file = File(dir, fileName)
        file.writeText(json, Charsets.UTF_8)
        val snap = BackupSnapshot(
            id = id, fileName = fileName, createdAt = System.currentTimeMillis(), trigger = trigger, appVersion = appVersion,
            size = file.length().toLong(), courses = state.courses.size, grades = state.grades.size,
            ledger = state.ledgerEntries.size, todos = state.todos.size,
        )
        val updated = (existing + snap).sortedByDescending { it.createdAt }.toMutableList()
        val auto = updated.filter { it.isAuto }
        val keepAutoIds = auto.take(3).map { it.id }.toSet()
        val removed = updated.filter { it.isAuto && it.id !in keepAutoIds }
        val kept = updated.filterNot { it.isAuto && it.id !in keepAutoIds }
        removed.forEach { runCatching { File(dir, it.fileName).delete() } }
        writeIndex(kept)
        return snap
    }

    fun read(snapshot: BackupSnapshot): PersistedState? = runCatching {
        PersistedState.fromJson(File(dir, snapshot.fileName).readText(Charsets.UTF_8))
    }.getOrNull()

    @Synchronized
    fun delete(snapshot: BackupSnapshot) {
        runCatching { File(dir, snapshot.fileName).delete() }
        writeIndex(readIndex().filterNot { it.id == snapshot.id })
    }

    @Synchronized
    fun clear() {
        readIndex().forEach { runCatching { File(dir, it.fileName).delete() } }
        runCatching { indexFile.delete() }
    }
}

fun backupTriggerLabel(trigger: String): String = when (trigger) {
    "daily" -> "每日自动"
    "sync" -> "教务同步"
    "manual" -> "手动备份"
    "before-restore" -> "恢复前保护"
    "import" -> "导入前保护"
    else -> trigger
}
