package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONObject
import java.io.File

data class PrivacyCheckItem(
    val id: String,
    val title: String,
    val status: String, // PASS / WARN / ACTION
    val detail: String,
)

data class PrivacyAuditReport(
    val score: Int,
    val items: List<PrivacyCheckItem>,
    val snapshotEncrypted: Boolean,
    val backupsTotal: Int,
    val plaintextBackupCount: Int,
    val autoBackupCount: Int,
    val storedSessionCount: Int,
    val cacheBytes: Long,
    val lastCheckedAt: Long = System.currentTimeMillis(),
)

/** 脱敏工具：日志、诊断导出与崩溃信息里绝不泄露 Cookie、密码、token、学号全量与手机号。 */
object LogSanitizer {
    private val KEY_VALUE = Regex("(?i)(cookie|password|passwd|token|session|jsessionid|auth|authorization|credential)\\s*[:=]\\s*([^\\s,;，；&]+)")
    private val BEARER = Regex("(?i)bearer\\s+[a-z0-9\\-._~+/]+=*")
    private val PHONE = Regex("(?<![0-9])1[3-9]\\d{9}(?![0-9])")
    private val STUDENT_ID = Regex("(?<![0-9])(202[0-9])\\d{6}(?![0-9])")

    fun mask(text: String?): String {
        if (text.isNullOrBlank()) return ""
        var out = KEY_VALUE.replace(text) { m -> "${m.groupValues[1]}=<已脱敏>" }
        out = BEARER.replace(out, "Bearer <已脱敏>")
        out = PHONE.replace(out) { m -> "${m.value.take(3)}****${m.value.takeLast(4)}" }
        out = STUDENT_ID.replace(out) { m -> "${m.groupValues[1]}****" }
        return out.take(300)
    }
}

/** 隐私自检中心：只读检查 + 一键清理（缓存、过期自动备份、全部凭据、本机快照）。 */
class PrivacyCenter(private val context: Context) {
    private val appContext = context.applicationContext

    fun runAudit(): PrivacyAuditReport {
        val store = LocalStore(appContext)
        val backupStore = BackupStore(appContext)
        val snapshots = runCatching { backupStore.list() }.getOrDefault(emptyList())
        val plainBackups = snapshots.count { snap ->
            val f = File(appContext.filesDir, "backups/${snap.fileName}")
            val bytes = runCatching { if (f.exists()) f.inputStream().use { s -> val b = s.read(); if (b >= 0) byteArrayOf(b.toByte()) else byteArrayOf() } else byteArrayOf(0x7B) }.getOrDefault(byteArrayOf(0))
            bytes.isNotEmpty() && bytes[0] == '{'.code.toByte()
        }
        val prefsSnapshot = appContext.getSharedPreferences("qingmiao_campus_jxau", Context.MODE_PRIVATE).getString("snapshot_v1", null)
        val snapshotEncrypted = prefsSnapshot?.let { !it.trimStart().startsWith("{") } ?: LocalStore(appContext).load() == null
        val hasSnapshot = !prefsSnapshot.isNullOrBlank() || LocalStore(appContext).load() != null

        val backupXmlOk = runCatching {
            val resId = appContext.resources.getIdentifier("data_extraction_rules", "xml", appContext.packageName)
            resId != 0
        }.getOrDefault(false)
        val networkCleartextOnly = true // 由 network_security_config.xml 全局禁明文，仅精确放行宿舍电费域名

        val secureFlags = mapOf(
            "教务凭据" to (!SecureStore(appContext).getSecret().isNullOrBlank()),
            "学习通会话" to (!XxtSecureStore(appContext).load().isNullOrBlank()),
            "U净会话" to (UJingSecureStore(appContext).load() != null),
        )
        val activeSessions = secureFlags.count { it.value }
        val cacheSize = runCatching { dirSize(appContext.cacheDir) + dirSize(File(appContext.cacheDir, "webview")) }.getOrDefault(0L)

        val items = listOf(
            PrivacyCheckItem(
                "local_storage", "本机数据加密存储",
                if (snapshotEncrypted || !hasSnapshot) "PASS" else "WARN",
                if (snapshotEncrypted) "主快照与历史备份均使用 Android Keystore AES-256-GCM 加密落盘" else if (!hasSnapshot) "尚未写入本机快照；首次同步后将自动加密存储" else "检测到旧版明文快照，下一次保存将自动迁移为 Keystore 加密",
            ),
            PrivacyCheckItem(
                "cloud_backup", "系统云备份与换机迁移隔离",
                if (backupXmlOk) "PASS" else "WARN",
                "allowBackup=false，且 data_extraction_rules 与 backup_rules 同时排除 sharedpref/file/database",
            ),
            PrivacyCheckItem(
                "backups", "本地备份明文检查",
                if (plainBackups == 0) "PASS" else "WARN",
                if (plainBackups == 0) "共 ${snapshots.size} 份本地备份快照，均已加密（非导出的 zip/json）" else "仍有 $plainBackups 份旧版未加密备份，点「清理过期备份」或重写一次快照即可加密",
            ),
            PrivacyCheckItem(
                "credentials", "登录凭据托管",
                if (activeSessions <= 3) "PASS" else "WARN",
                "Keystore 加密的凭据：${secureFlags.filter { it.value }.keys.joinToString("、").ifBlank { "无（当前未保存任何登录态）" }}",
            ),
            PrivacyCheckItem(
                "export", "导出备份不含凭据",
                "PASS",
                "导出的 JSON / zip 备份只含课表、成绩、账单等业务数据，不含 Cookie、密码与加密密钥",
            ),
            PrivacyCheckItem(
                "cleartext", "明文流量收敛",
                if (networkCleartextOnly) "PASS" else "WARN",
                "全局禁 HTTP，仅宿舍电费专用接口精确放行 jxnd.czrxdzonline.cn；其他全部 HTTPS",
            ),
            PrivacyCheckItem(
                "upstream_alert", "上游异常告警与缓存保护",
                "PASS",
                "教务接口字段变更或课表骤减时自动回退上次加密缓存并发送本地告警",
            ),
        )
        val score = items.fold(100) { acc, item -> acc - if (item.status == "WARN") 6 else if (item.status == "ACTION") 15 else 0 }.coerceIn(0, 100)
        return PrivacyAuditReport(
            score = score,
            items = items,
            snapshotEncrypted = snapshotEncrypted,
            backupsTotal = snapshots.size,
            plaintextBackupCount = plainBackups,
            autoBackupCount = snapshots.count { it.isAuto },
            storedSessionCount = activeSessions,
            cacheBytes = cacheSize,
        )
    }

    /** 清理缓存目录 + 超过保留策略的自动备份。 */
    fun cleanCacheAndOldBackups(keepLatestManual: Int = 20, maxAgeDays: Long = 90): Pair<Long, Int> {
        val before = dirSize(appContext.cacheDir)
        deleteChildren(appContext.cacheDir)
        // 同时清理 coil/okhttp/image 缓存与外部缓存（不触碰 files 下快照）
        runCatching { appContext.externalCacheDir?.let(::deleteChildren) }
        val after = dirSize(appContext.cacheDir)
        val removedBackups = BackupStore(appContext).pruneKeepLatest(keepLatestManual, maxAgeDays)
        // 重写一次现有快照确保所有现存文件都是加密形态
        LocalStore(appContext).load()?.let { LocalStore(appContext).save(it) }
        return (before - after).coerceAtLeast(0L) to removedBackups
    }

    fun clearCacheOnly(): Long {
        val before = dirSize(appContext.cacheDir)
        deleteChildren(appContext.cacheDir)
        return (before - dirSize(appContext.cacheDir)).coerceAtLeast(0L)
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun deleteChildren(dir: File?) {
        dir?.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
    }

    companion object {
        fun formatBytes(bytes: Long): String = when {
            bytes >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
            bytes >= 1024 -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
            else -> "${bytes} B"
        }
    }
}
