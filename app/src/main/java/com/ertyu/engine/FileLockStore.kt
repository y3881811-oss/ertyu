package com.ertyu.engine

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * 文件/文件夹锁（独立新文件）：给指定路径设置独立密码，打开前校验。
 * 只存每个路径的 salt + PBKDF2 校验值，不存明文密码。
 * key 用路径本身的 SHA-256，避免路径里的特殊字符影响 SharedPreferences key。
 */
object FileLockStore {
    private const val PREF = "eyu_file_lock"
    private const val ITER = 100_000

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun pathKey(path: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(path.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun keyOf(pin: String, salt: ByteArray): ByteArray =
        javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(javax.crypto.spec.PBEKeySpec(pin.toCharArray(), salt, ITER, 256)).encoded

    private fun sha(b: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    fun isLocked(context: Context, path: String): Boolean =
        prefs(context).getString(pathKey(path), null)?.isNotBlank() == true

    /** 设置/更换密码，至少 4 位 */
    fun setLock(context: Context, path: String, pin: String): Boolean {
        if (pin.length < 4) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val value = android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP) +
            ":" + sha(keyOf(pin, salt))
        prefs(context).edit().putString(pathKey(path), value).apply()
        return true
    }

    fun verify(context: Context, path: String, pin: String): Boolean {
        val stored = prefs(context).getString(pathKey(path), null) ?: return false
        val parts = stored.split(":", limit = 2)
        if (parts.size != 2) return false
        return try {
            val salt = android.util.Base64.decode(parts[0], android.util.Base64.NO_WRAP)
            sha(keyOf(pin, salt)) == parts[1]
        } catch (_: Exception) {
            false
        }
    }

    fun removeLock(context: Context, path: String) {
        prefs(context).edit().remove(pathKey(path)).apply()
    }
}
