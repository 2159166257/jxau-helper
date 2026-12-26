package com.qingmiao.jxau.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class LocalStore(private val context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("qingmiao_campus_jxau", Context.MODE_PRIVATE)

    fun load(): PersistedState? = prefs.getString(KEY_SNAPSHOT, null)?.let { PersistedState.fromJson(it) }

    fun save(state: PersistedState) {
        prefs.edit().putString(KEY_SNAPSHOT, state.toJson().toString()).apply()
        BackgroundScheduler.refreshWidget(context)
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_SNAPSHOT = "snapshot_v1"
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
) {
    fun toJson(): JSONObject = JSONObject()
        .put("username", username)
        .put("cookie", cookie)
        .put("cookieName", cookieName)
        .put("password", password)

    companion object {
        fun fromJson(text: String): Credential? = runCatching {
            val o = JSONObject(text)
            val username = o.optString("username")
            val cookie = o.optString("cookie")
            val cookieName = o.optString("cookieName")
            if (username.isBlank() || cookie.isBlank() || cookieName.isBlank()) null
            else Credential(username, cookie, cookieName, o.optString("password"))
        }.getOrNull()
    }
}
