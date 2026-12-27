package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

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
            val bytes = indexFile.readBytes()
            val plain = KeystoreCrypto.decrypt(INDEX_ALIAS, bytes)
            val text = (plain?.let { String(it, Charsets.UTF_8) } ?: String(bytes, Charsets.UTF_8)).trim()
            val arr = JSONArray(text)
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out += BackupSnapshot.fromJson(it) }
        }
        return out.filter { File(dir, it.fileName).exists() }.toMutableList()
    }

    private fun writeIndex(items: List<BackupSnapshot>) {
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        val packed = KeystoreCrypto.encrypt(INDEX_ALIAS, arr.toString().toByteArray(Charsets.UTF_8))
        if (packed != null) indexFile.writeBytes(packed) else indexFile.writeText(arr.toString(), Charsets.UTF_8)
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
        val packed = KeystoreCrypto.encrypt(INDEX_ALIAS, json.toByteArray(Charsets.UTF_8))
        if (packed != null) file.writeBytes(packed) else file.writeText(json, Charsets.UTF_8)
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
        val bytes = File(dir, snapshot.fileName).readBytes()
        val plain = KeystoreCrypto.decrypt(INDEX_ALIAS, bytes)
        val text = plain?.let { String(it, Charsets.UTF_8) } ?: String(bytes, Charsets.UTF_8)
        PersistedState.fromJson(text.trim())
    }.getOrNull()

    /** 最近一次备份的时间戳；无备份时返回 0。 */
    fun lastCreatedAt(): Long = list().maxOfOrNull { it.createdAt } ?: 0L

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

    /** 隐私清理：保留全部手动/保护快照；自动快照删除超过 [maxAgeDays] 天的部分。 */
    @Synchronized
    fun pruneKeepLatest(keepLatest: Int = 20, maxAgeDays: Long = 90): Int {
        val now = System.currentTimeMillis()
        val items = readIndex().sortedByDescending { it.createdAt }
        val auto = items.filter { it.isAuto }
        val keepAutoIds = auto.take(keepLatest.coerceAtLeast(1)).map { it.id }.toSet()
        val maxAgeMs = maxAgeDays.coerceAtLeast(1) * 24L * 3600 * 1000
        val toRemove = auto.filter { snap ->
            snap.id !in keepAutoIds || (now - snap.createdAt) > maxAgeMs
        }
        toRemove.forEach { delete(it) }
        return toRemove.size
    }

    /** 一键加密迁移：将旧版明文备份文件原地重写为 Keystore AES-GCM 密文，返回是否全部成功。 */
    @Synchronized
    fun migratePlaintextFiles(): Boolean {
        val items = readIndex()
        var ok = true
        for (snap in items) {
            val file = File(dir, snap.fileName)
            val bytes = runCatching { file.readBytes() }.getOrNull()
            if (bytes == null) { ok = false; continue }
            if (bytes.isEmpty() || bytes[0] != '{'.code.toByte()) continue
            val packed = KeystoreCrypto.encrypt(INDEX_ALIAS, bytes)
            if (packed == null) {
                ok = false
            } else {
                ok = runCatching { file.writeBytes(packed) }.isSuccess && ok
            }
        }
        writeIndex(items)
        return ok
    }

    companion object {
        private const val INDEX_ALIAS = "qingmiao_jxau_backup_key"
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

/**
 * 口令加密备份：PBKDF2WithHmacSHA256（120,000 轮）+ AES-256-GCM，
 * 头部为固定魔数 "JXAUENC1" + 16 字节随机盐 + 12 字节随机 IV + 密文。
 */
object EncryptedBackup {
    const val MAGIC = "JXAUENC1"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12

    /** 识别口令加密备份（Base64 解码后头部为固定魔数）。 */
    fun isEncrypted(encoded: String): Boolean {
        val packed = runCatching { java.util.Base64.getDecoder().decode(encoded.trim()) }.getOrNull() ?: return false
        return packed.size > MAGIC.length + SALT_BYTES + IV_BYTES + 16 &&
            String(packed.copyOfRange(0, MAGIC.length), Charsets.US_ASCII) == MAGIC
    }

    fun encrypt(plain: String, password: String): String {
        require(password.length >= 6) { "口令至少 6 位" }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherText = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val packed = ByteArray(MAGIC.length + salt.size + iv.size + cipherText.size)
        System.arraycopy(MAGIC.toByteArray(Charsets.US_ASCII), 0, packed, 0, MAGIC.length)
        System.arraycopy(salt, 0, packed, MAGIC.length, salt.size)
        System.arraycopy(iv, 0, packed, MAGIC.length + salt.size, iv.size)
        System.arraycopy(cipherText, 0, packed, MAGIC.length + salt.size + iv.size, cipherText.size)
        return java.util.Base64.getEncoder().encodeToString(packed)
    }

    /** 返回 null 表示口令错误或数据损坏；抛异常表示格式不符合加密备份。 */
    fun decrypt(encoded: String, password: String): String? {
        val packed = runCatching { java.util.Base64.getDecoder().decode(encoded) }.getOrNull()
            ?: error("加密备份文件已损坏")
        if (packed.size <= MAGIC.length + SALT_BYTES + IV_BYTES + 16) error("加密备份文件已损坏")
        val magic = String(packed.copyOfRange(0, MAGIC.length), Charsets.US_ASCII)
        if (magic != MAGIC) error("这不是口令加密备份文件")
        val salt = packed.copyOfRange(MAGIC.length, MAGIC.length + SALT_BYTES)
        val iv = packed.copyOfRange(MAGIC.length + SALT_BYTES, MAGIC.length + SALT_BYTES + IV_BYTES)
        val cipherText = packed.copyOfRange(MAGIC.length + SALT_BYTES + IV_BYTES, packed.size)
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }
}
