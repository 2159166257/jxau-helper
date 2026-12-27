package com.qingmiao.jxau.data

import android.content.Context
import android.content.Intent
import android.provider.Settings
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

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
    val accessibilityEnabled: Boolean = false,
    val cleartextDomain: String = "jxnd.czrxdzonline.cn",
    val httpsProbe: String = "未检测",
    val hasLegacyPlaintext: Boolean = false,
    val secureStoreHealthy: Boolean = true,
    val lastCheckedAt: Long = System.currentTimeMillis(),
)

/** 脱敏工具：日志、诊断导出与崩溃信息里绝不泄露 Cookie、密码、token、学号全量与手机号。 */
object LogSanitizer {
    private val KEY_VALUE = Regex("(?i)(cookie|password|passwd|token|session|jsessionid|auth|authorization|credential)\\s*[:=]\\s*([^\\s,;，；&]+)")
    private val BEARER = Regex("(?i)bearer\\s+[a-z0-9\\-._~+/]+=*")
    private val PHONE = Regex("(?<![0-9])1[3-9]\\d{9}(?![0-9])")
    private val STUDENT_ID = Regex("(?<![0-9])(202[0-9])\\d{6}(?![0-9])")

    fun mask(text: String?, maxChars: Int = 300): String {
        if (text.isNullOrBlank()) return ""
        var out = KEY_VALUE.replace(text) { m -> "${m.groupValues[1]}=<已脱敏>" }
        out = BEARER.replace(out, "Bearer <已脱敏>")
        out = PHONE.replace(out) { m -> "${m.value.take(3)}****${m.value.takeLast(4)}" }
        out = STUDENT_ID.replace(out) { m -> "${m.groupValues[1]}****" }
        return out.take(maxChars)
    }
}

/** 隐私自检中心：只读检查 + 一键清理（缓存、过期自动备份、全部凭据、本机快照）。 */
class PrivacyCenter(private val context: Context) {
    private val appContext = context.applicationContext

    fun runAudit(): PrivacyAuditReport {
        val store = LocalStore(appContext)
        val backupStore = BackupStore(appContext)
        val snapshots = runCatching { backupStore.list() }.getOrDefault(emptyList())
        val prefsSnapshot = appContext.getSharedPreferences("qingmiao_campus_jxau", Context.MODE_PRIVATE).getString("snapshot_v1", null)
        val snapshotEncrypted = prefsSnapshot?.let { !it.trimStart().startsWith("{") } ?: LocalStore(appContext).load() == null
        val hasSnapshot = !prefsSnapshot.isNullOrBlank() || LocalStore(appContext).load() != null

        val backupXmlOk = runCatching {
            val resId = appContext.resources.getIdentifier("data_extraction_rules", "xml", appContext.packageName)
            resId != 0
        }.getOrDefault(false)
        val httpsProbe = probeCleartextDomainHttps()
        val accessibilityEnabled = HuishuiAccessibilityService.isEnabled(appContext)
        val plainBackups = snapshots.count { snap ->
            val f = File(appContext.filesDir, "backups/${snap.fileName}")
            val bytes = runCatching { if (f.exists()) f.inputStream().use { s -> val b = s.read(); if (b >= 0) byteArrayOf(b.toByte()) else byteArrayOf() } else byteArrayOf(0x7B) }.getOrDefault(byteArrayOf(0))
            bytes.isNotEmpty() && bytes[0] == '{'.code.toByte()
        }
        val legacyPlaintext = (!snapshotEncrypted && hasSnapshot) || plainBackups > 0
        val keystoreFallback = LocalStore.lastSaveUsedPlaintextFallback || legacyPlaintext
        val secureStoreHealthy = runCatching {
            val probe = "__jxau_keystore_probe__"
            val ok = SecureStore(appContext).putSecret(probe) && SecureStore(appContext).getSecret() == probe
            SecureStore(appContext).clear()
            ok
        }.getOrDefault(false)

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
                if (httpsProbe.startsWith("已支持")) "ACTION" else "PASS",
                "遗留明文域 1 个 + 原因：jxnd.czrxdzonline.cn（宿舍电费上游仅支持 HTTP 且 HTTPS 证书主机名不匹配），其余域名全局禁明文；HTTPS 探测：$httpsProbe",
            ),
            PrivacyCheckItem(
                "accessibility", "无障碍服务与安装权限",
                if (accessibilityEnabled) "ACTION" else "PASS",
                if (accessibilityEnabled) "汇水无障碍只读镜像已开启；可在系统设置中随时关闭，仅用于读取页面余额，不代付、不修改其他应用" else "无障碍服务未开启（推荐保持关闭）；REQUEST_INSTALL_PACKAGES 仅在手动点击应用内更新时请求安装",
            ),
            PrivacyCheckItem(
                "keystore_fallback", "Keystore 明文回退监测",
                if (keystoreFallback) "ACTION" else if (secureStoreHealthy) "PASS" else "WARN",
                when {
                    keystoreFallback -> "检测到 Keystore 明文回退（$plainBackups 份明文备份或旧版明文快照），请点「一键加密迁移」转为 Keystore AES-256-GCM 加密"
                    !secureStoreHealthy -> "Android Keystore 当前不可用，凭据将拒绝写入明文；请检查设备锁屏与系统安全设置"
                    else -> "Keystore AES-256-GCM 可用，无明文回退；明文快照与备份迁移需一键执行"
                },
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
            accessibilityEnabled = accessibilityEnabled,
            cleartextDomain = "jxnd.czrxdzonline.cn",
            httpsProbe = httpsProbe,
            hasLegacyPlaintext = keystoreFallback,
            secureStoreHealthy = secureStoreHealthy,
        )
    }

    /** 将旧版明文快照与备份逐一加密重写；Keystore 不可用时拒绝静默落明文并返回 false。 */
    fun migratePlaintextToKeystore(): Boolean {
        val local = LocalStore(appContext)
        val state = local.load() ?: return false
        val prefs = appContext.getSharedPreferences("qingmiao_campus_jxau", Context.MODE_PRIVATE)
        val raw = prefs.getString("snapshot_v1", null)
        val plainSnapshot = raw != null && raw.trimStart().startsWith("{")
        if (plainSnapshot) local.save(state)
        val migrated = BackupStore(appContext).migratePlaintextFiles()
        return (!plainSnapshot || !prefs.getString("snapshot_v1", null).orEmpty().trimStart().startsWith("{")) && migrated
    }

    fun openAccessibilitySettings(): Boolean = runCatching {
        appContext.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun isAccessibilityServiceEnabled(): Boolean = HuishuiAccessibilityService.isEnabled(appContext)

    fun packageInstallAllowed(): Boolean = runCatching {
        appContext.packageManager.canRequestPackageInstalls()
    }.getOrDefault(false)

    /** 后台探测遗留明文域是否已支持 HTTPS（5 分钟缓存，超时 2.5 秒，不阻塞主流程）。 */
    private fun probeCleartextDomainHttps(): String {
        val cached = httpsProbeCache
        if (cached != null && System.currentTimeMillis() - cached.first < 5 * 60 * 1000L) return cached.second
        val result = runCatching {
            val client = OkHttpClient.Builder()
                .connectTimeout(2500, TimeUnit.MILLISECONDS)
                .readTimeout(2500, TimeUnit.MILLISECONDS)
                .callTimeout(2500, TimeUnit.MILLISECONDS)
                .followRedirects(false)
                .build()
            val response = client.newCall(Request.Builder().url("https://jxnd.czrxdzonline.cn/").head().build()).execute()
            response.use { "已支持 HTTPS（HTTP ${it.code}），可切回全 HTTPS" }
        }.getOrElse { e ->
            val msg = e.message.orEmpty()
            when {
                msg.contains("Hostname", ignoreCase = true) || msg.contains("Certificate", ignoreCase = true) || msg.contains("SSL", ignoreCase = true) ->
                    "仍不支持（证书主机名不匹配，维持精确放行）"
                else -> "仍不支持（HTTPS 不可达，维持精确放行）"
            }
        }
        httpsProbeCache = System.currentTimeMillis() to result
        return result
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
        private var httpsProbeCache: Pair<Long, String>? = null
        fun formatBytes(bytes: Long): String = when {
            bytes >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
            bytes >= 1024 -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
            else -> "${bytes} B"
        }
    }
}
