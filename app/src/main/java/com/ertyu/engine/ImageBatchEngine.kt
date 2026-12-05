package com.ertyu.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object ImageBatchEngine {

    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "bmp")

    data class Options(
        val maxEdge: Int = 0,            // 0 = 不缩放
        val format: String = "KEEP",     // KEEP / JPEG / WEBP / PNG
        val quality: Int = 85
    )

    fun isImage(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in IMAGE_EXTS

    suspend fun process(
        files: List<File>,
        options: Options,
        outDir: File,
        onProgress: (done: Int, total: Int, current: String) -> Unit = { _, _, _ -> }
    ): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        var ok = 0
        var fail = 0
        outDir.mkdirs()
        files.forEachIndexed { index, file ->
            onProgress(index, files.size, file.name)
            try {
                val bmp = decodeScaled(file, options.maxEdge) ?: throw IllegalStateException("无法解析图片")
                val ext = when (options.format) {
                    "KEEP" -> file.extension.lowercase().ifBlank { "jpg" }
                    "JPEG" -> "jpg"
                    "WEBP" -> "webp"
                    "PNG" -> "png"
                    else -> "jpg"
                }
                val base = file.nameWithoutExtension
                var target = File(outDir, "$base.$ext")
                var i = 1
                while (target.exists() && target.absolutePath != file.absolutePath) {
                    target = File(outDir, "${base}_${i++}.$ext")
                }
                val fmt = when (ext) {
                    "png" -> Bitmap.CompressFormat.PNG
                    "webp" -> Bitmap.CompressFormat.WEBP_LOSSY
                    else -> Bitmap.CompressFormat.JPEG
                }
                FileOutputStream(target).use { out ->
                    bmp.compress(fmt, options.quality.coerceIn(30, 100), out)
                }
                if (bmp !== null) bmp.recycle()
                ok++
            } catch (e: Exception) {
                AppLogger.e("ImageBatch", "处理失败 ${file.name}", e)
                fail++
            }
        }
        onProgress(files.size, files.size, "")
        Result.success(ok to fail)
    }

    private fun decodeScaled(file: File, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        if (maxEdge > 0) {
            while (bounds.outWidth / sample > maxEdge * 2 || bounds.outHeight / sample > maxEdge * 2) {
                sample *= 2
            }
        } else if (bounds.outWidth > 4096 || bounds.outHeight > 4096) {
            while (bounds.outWidth / sample > 4096 || bounds.outHeight / sample > 4096) sample *= 2
        }

        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        if (maxEdge <= 0) return decoded

        val longest = maxOf(decoded.width, decoded.height)
        if (longest <= maxEdge) return decoded
        val ratio = maxEdge.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * ratio).toInt().coerceAtLeast(1),
            (decoded.height * ratio).toInt().coerceAtLeast(1),
            true
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }
}
