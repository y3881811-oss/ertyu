package com.ertyu.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.WriterException
import java.util.EnumMap

/**
 * 二维码引擎（独立新文件）。
 * - generate：文本/链接 -> BitMatrix -> Bitmap（黑白，带静区）
 * - decode：Bitmap -> 解析出的文本（用于从相册选二维码图片识别）
 */
object QrCodeEngine {

    data class Result(val bitmap: Bitmap?, val error: String?)

    fun generate(text: String, size: Int = 512): Result {
        if (text.isBlank()) return Result(null, "内容不能为空")
        return try {
            val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
                put(EncodeHintType.CHARACTER_SET, "UTF-8")
                put(EncodeHintType.MARGIN, 2)
            }
            val matrix = MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
            val w = matrix.width
            val h = matrix.height
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val black = Color.rgb(0x00, 0x00, 0x00)
            val white = Color.rgb(0xFF, 0xFF, 0xFF)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    bmp.setPixel(x, y, if (matrix[x, y]) black else white)
                }
            }
            Result(bmp, null)
        } catch (e: WriterException) {
            Result(null, "内容过长，无法生成二维码")
        } catch (e: Exception) {
            Result(null, "生成失败：${e.message ?: "未知错误"}")
        }
    }

    fun decode(bitmap: Bitmap): String? = try {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = com.google.zxing.RGBLuminanceSource(w, h, pixels)
        val binarizer = com.google.zxing.common.HybridBinarizer(source)
        val bitmap = com.google.zxing.common.BinaryBitmap(binarizer)
        com.google.zxing.MultiFormatReader().decode(bitmap).text
    } catch (_: Exception) {
        null
    }
}
