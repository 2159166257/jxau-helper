package com.qingmiao.jxau.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** 复用的 Android Keystore AES-GCM 工具，供本机快照与备份加密使用。 */
object KeystoreCrypto {
    fun encrypt(alias: String, plain: ByteArray): ByteArray? = runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(alias))
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plain)
        ByteArray(1 + iv.size + encrypted.size).also { packed ->
            packed[0] = iv.size.toByte()
            System.arraycopy(iv, 0, packed, 1, iv.size)
            System.arraycopy(encrypted, 0, packed, 1 + iv.size, encrypted.size)
        }
    }.getOrNull()

    fun decrypt(alias: String, packed: ByteArray): ByteArray? = runCatching {
        if (packed.size < 29) return@runCatching null
        val ivSize = packed[0].toInt() and 0xFF
        if (ivSize !in 8..24 || 1 + ivSize >= packed.size) return@runCatching null
        val iv = packed.copyOfRange(1, 1 + ivSize)
        val encrypted = packed.copyOfRange(1 + ivSize, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(alias), GCMParameterSpec(128, iv))
        cipher.doFinal(encrypted)
    }.getOrNull()

    private fun key(alias: String): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }
}

class LocalStore(private val context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("qingmiao_campus_jxau", Context.MODE_PRIVATE)

    fun load(): PersistedState? {
        val raw = prefs.getString(KEY_SNAPSHOT, null)
        if (raw != null) {
            if (raw.startsWith("{")) {
                val legacy = PersistedState.fromJson(raw)
                if (legacy != null) save(legacy)
                return legacy
            }
            val bytes = runCatching { Base64.decode(raw, Base64.NO_WRAP) }.getOrNull() ?: return null
            val plain = KeystoreCrypto.decrypt(ALIAS, bytes) ?: return null
            return PersistedState.fromJson(String(plain, Charsets.UTF_8))
        }
        val file = File(context.filesDir, SNAPSHOT_FILE)
        if (file.exists()) {
            val plain = KeystoreCrypto.decrypt(ALIAS, file.readBytes())
            return plain?.let { PersistedState.fromJson(String(it, Charsets.UTF_8)) }
        }
        return null
    }

    fun save(state: PersistedState) {
        val plain = state.toJson().toString().toByteArray(Charsets.UTF_8)
        val packed = KeystoreCrypto.encrypt(ALIAS, plain)
        if (packed != null) {
            val encoded = Base64.encodeToString(packed, Base64.NO_WRAP)
            prefs.edit().putString(KEY_SNAPSHOT, encoded).apply()
            lastSaveUsedPlaintextFallback = false
            runCatching { File(context.filesDir, SNAPSHOT_FILE).delete() }
        } else {
            prefs.edit().putString(KEY_SNAPSHOT, state.toJson().toString()).apply()
            lastSaveUsedPlaintextFallback = true
            runCatching { File(context.filesDir, SNAPSHOT_FILE).delete() }
        }
        BackgroundScheduler.refreshWidget(context)
    }

    fun clear() {
        prefs.edit().clear().apply()
        runCatching { File(context.filesDir, SNAPSHOT_FILE).delete() }
    }

    companion object {
        private const val KEY_SNAPSHOT = "snapshot_v1"
        private const val ALIAS = "qingmiao_jxau_snapshot_key"
        private const val SNAPSHOT_FILE = "snapshot_v1.enc"
        /** 最近一次保存是否因 Keystore 不可用而明文回退；供隐私自检显式提示。 */
        var lastSaveUsedPlaintextFallback: Boolean = false
            internal set
    }
}

/**
 * 使用 Android Keystore 的 AES-GCM 密钥保护本机保存的教务会话与账号信息。
 */
class SecureStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("qingmiao_campus_secure", Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    /** 返回是否成功写入加密存储；调用方必须把失败告知用户，不能再静默吞掉。 */
    fun putSecret(plain: String): Boolean =
        runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val packed = ByteArray(1 + iv.size + encrypted.size)
            packed[0] = iv.size.toByte()
            System.arraycopy(iv, 0, packed, 1, iv.size)
            System.arraycopy(encrypted, 0, packed, 1 + iv.size, encrypted.size)
            prefs.edit().putString(KEY_SECRET, Base64.encodeToString(packed, Base64.NO_WRAP)).commit()
        }.getOrDefault(false)

    fun getSecret(): String? = runCatching {
        val encoded = prefs.getString(KEY_SECRET, null) ?: return null
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        val ivSize = packed[0].toInt()
        val iv = packed.copyOfRange(1, 1 + ivSize)
        val encrypted = packed.copyOfRange(1 + ivSize, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }.getOrNull()

    fun clear() {
        prefs.edit().remove(KEY_SECRET).apply()
    }

    companion object {
        private const val ALIAS = "qingmiao_jxau_session_key"
        private const val KEY_SECRET = "credential_v1"
    }
}

data class Credential(
    val username: String,
    val cookie: String,
    val cookieName: String,
    val password: String = "",
    val uuid: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("username", username)
        .put("cookie", cookie)
        .put("cookieName", cookieName)
        .put("password", password)
        .put("uuid", uuid)

    companion object {
        fun fromJson(text: String): Credential? = runCatching {
            val o = JSONObject(text)
            val username = o.optString("username")
            val cookie = o.optString("cookie")
            val cookieName = o.optString("cookieName")
            if (username.isBlank() || cookie.isBlank() || cookieName.isBlank()) null
            else Credential(username, cookie, cookieName, o.optString("password"), o.optString("uuid"))
        }.getOrNull()
    }
}
