package com.ertyu.engine

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

/**
 * 自定义背景图片（独立新文件）：
 * 选中的图片会被复制到应用私有目录，设置里可调「遮罩强度」（越大越接近主题底色，文字更清楚）。
 */
object BackgroundPrefs {
    private const val PREFS = "eyu_background"
    private const val KEY_SCRIM = "scrim"
    private const val FILE_NAME = "custom_background.img"

    /** 背景图路径（空串=不使用） */
    val path = MutableStateFlow("")

    /** 遮罩强度 0..100：100 等于纯主题底色（看不到图），0 等于完全显示图 */
    val scrim = MutableStateFlow(60)

    fun init(context: Context) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val file = File(context.filesDir, FILE_NAME)
        path.value = if (file.isFile && file.length() > 0) file.absolutePath else ""
        scrim.value = sp.getInt(KEY_SCRIM, 60).coerceIn(0, 100)
    }

    /** 选图回调里调用：复制到 filesDir 并生效 */
    fun setImage(context: Context, uri: Uri): Boolean {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return false
            input.use { saveStream(context, it) }
        } catch (_: Exception) {
            false
        }
    }

    /** 直接写入图片字节（主题包导入用） */
    fun setImageBytes(context: Context, bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        return try {
            val tmp = File(context.filesDir, "$FILE_NAME.tmp")
            tmp.writeBytes(bytes)
            finishSave(context, tmp)
        } catch (_: Exception) {
            try { File(context.filesDir, "$FILE_NAME.tmp").delete() } catch (_: Exception) {}
            false
        }
    }

    private fun saveStream(context: Context, input: java.io.InputStream): Boolean {
        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
        return try {
            tmp.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
            finishSave(context, tmp)
        } catch (_: Exception) {
            try { tmp.delete() } catch (_: Exception) {}
            false
        }
    }

    private fun finishSave(context: Context, tmp: File): Boolean {
        val target = File(context.filesDir, FILE_NAME)
        if (tmp.length() <= 0L) {
            tmp.delete()
            return false
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        path.value = target.absolutePath
        return true
    }

    fun clear(context: Context) {
        try { File(context.filesDir, FILE_NAME).delete() } catch (_: Exception) {}
        path.value = ""
    }

    fun setScrim(context: Context, value: Int) {
        val v = value.coerceIn(0, 100)
        scrim.value = v
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_SCRIM, v).apply()
    }
}
