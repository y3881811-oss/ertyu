package com.ertyu.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 给图片加文字水印，输出到指定目录（不覆盖原图） */
object WatermarkEngine {

    enum class Position(val label: String) {
        TOP_LEFT("左上"), TOP_RIGHT("右上"), BOTTOM_LEFT("左下"),
        BOTTOM_RIGHT("右下"), CENTER("居中")
    }

    data class Options(
        val text: String,
        val position: Position = Position.BOTTOM_RIGHT,
        val textSizeSp: Float = 24f,
        val alpha: Int = 128,
        val color: Int = Color.WHITE
    )

    suspend fun apply(file: File, outDir: File, options: Options): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (options.text.isBlank()) throw IllegalArgumentException("水印文字不能为空")
            val src = BitmapFactory.decodeFile(file.absolutePath)
                ?: throw IllegalStateException("无法解码图片：${file.name}")
            val bmp = src.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = options.color
                alpha = options.alpha.coerceIn(0, 255)
                textSize = options.textSizeSp * bmp.density
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.LEFT
                setShadowLayer(2f, 1f, 1f, Color.BLACK)
            }
            val w = bmp.width
            val h = bmp.height
            val tw = paint.measureText(options.text)
            val fm = paint.fontMetrics
            val th = fm.descent - fm.ascent
            val pad = 12f * bmp.density
            val x = when (options.position) {
                Position.TOP_LEFT, Position.BOTTOM_LEFT -> pad
                Position.TOP_RIGHT, Position.BOTTOM_RIGHT -> w - tw - pad
                Position.CENTER -> (w - tw) / 2f
            }
            val y = when (options.position) {
                Position.TOP_LEFT, Position.TOP_RIGHT -> -fm.ascent + pad
                Position.BOTTOM_LEFT, Position.BOTTOM_RIGHT -> h - fm.descent - pad
                Position.CENTER -> h / 2f + (fm.descent - fm.ascent) / 2f - fm.descent
            }
            canvas.drawText(options.text, x.coerceAtLeast(0f), y, paint)

            outDir.mkdirs()
            val out = File(outDir, "watermark_${file.nameWithoutExtension}.${file.extension.ifBlank { "jpg" }}")
            val fmt = if (file.extension.equals("png", true)) Bitmap.CompressFormat.PNG
            else if (file.extension.equals("webp", true)) Bitmap.CompressFormat.WEBP_LOSSY
            else Bitmap.CompressFormat.JPEG
            out.outputStream().use { bmp.compress(fmt, 90, it) }
            bmp.recycle()
            src.recycle()
            out
        }
    }
}
