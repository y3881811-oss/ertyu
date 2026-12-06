package com.ertyu.engine

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

/** 应用锁：PIN + PBKDF2 校验，只存 salt + 校验值 */
object AppLockEngine {
    private const val PREF = "eyu_app_lock"
    private const val KEY_SALT = "salt"
    private const val KEY_VERIFY = "verify"
    private const val ITER = 100_000

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        prefs(context).getString(KEY_VERIFY, null)?.isNotBlank() == true

    private fun keyOf(pin: String, salt: ByteArray): ByteArray {
        val spec = javax.crypto.spec.PBEKeySpec(pin.toCharArray(), salt, ITER, 256)
        return javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
    }

    private fun sha(b: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    fun setPin(context: Context, pin: String): Boolean {
        if (pin.length < 4) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs(context).edit()
            .putString(KEY_SALT, android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP))
            .putString(KEY_VERIFY, sha(keyOf(pin, salt)))
            .apply()
        return true
    }

    fun verify(context: Context, pin: String): Boolean {
        val saltB64 = prefs(context).getString(KEY_SALT, null) ?: return false
        val expect = prefs(context).getString(KEY_VERIFY, null) ?: return false
        return try {
            val salt = android.util.Base64.decode(saltB64, android.util.Base64.NO_WRAP)
            sha(keyOf(pin, salt)) == expect
        } catch (_: Exception) {
            false
        }
    }

    fun disable(context: Context) {
        prefs(context).edit().remove(KEY_SALT).remove(KEY_VERIFY).apply()
    }
}
