package com.ertyu.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 图片旋转 / 翻转，先写临时文件再替换 */
object ImageTransformEngine {

    enum class Op { ROTATE_90, ROTATE_270, FLIP_H, FLIP_V }

    suspend fun apply(file: File, op: Op): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = BitmapFactory.decodeFile(file.absolutePath)
                ?: throw IllegalStateException("无法解码图片")
            val matrix = when (op) {
                Op.ROTATE_90 -> Matrix().apply { postRotate(90f) }
                Op.ROTATE_270 -> Matrix().apply { postRotate(270f) }
                Op.FLIP_H -> Matrix().apply { postScale(-1f, 1f) }
                Op.FLIP_V -> Matrix().apply { postScale(1f, -1f) }
            }
            val result = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
            val tmp = File(file.parentFile, ".${file.name}.transtmp")
            val fmt = if (file.extension.equals("png", true)) Bitmap.CompressFormat.PNG
            else if (file.extension.equals("webp", true)) Bitmap.CompressFormat.WEBP_LOSSY
            else Bitmap.CompressFormat.JPEG
            tmp.outputStream().use { result.compress(fmt, 90, it) }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            if (result !== bmp) result.recycle()
            bmp.recycle()
            Unit
        }
    }
}
