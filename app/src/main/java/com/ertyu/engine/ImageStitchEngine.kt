package com.ertyu.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 多张图片纵向拼接成长图 */
object ImageStitchEngine {

    suspend fun stitch(
        files: List<File>,
        outFile: File,
        gap: Int = 0,
        backgroundColor: Int = Color.WHITE
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (files.size < 2) throw IllegalArgumentException("至少需要 2 张图片")
            val bitmaps = files.map { f ->
                BitmapFactory.decodeFile(f.absolutePath)
                    ?: throw IllegalStateException("无法解码：${f.name}")
            }
            val width = bitmaps.maxOf { it.width }
            val height = bitmaps.sumOf { it.height } + gap * (bitmaps.size - 1)
            val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(result)
            canvas.drawColor(backgroundColor)
            var y = 0
            bitmaps.forEach { bmp ->
                val x = (width - bmp.width) / 2
                canvas.drawBitmap(bmp, x.toFloat(), y.toFloat(), null)
                y += bmp.height + gap
            }
            outFile.parentFile?.mkdirs()
            outFile.outputStream().use { result.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            bitmaps.forEach { it.recycle() }
            result.recycle()
            outFile
        }
    }
}
