package com.ertyu.engine

import android.media.Image
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * 相机预览帧（YUV_420_888）二维码解析（独立新文件）。
 * 直接从 Y 平面构造 ZXing 亮度源，避免 Bitmap 转换开销。
 */
object QrYuvDecoder {
    fun decode(image: Image): String? {
        if (image.format != android.graphics.ImageFormat.YUV_420_888 || image.planes.isEmpty()) return null
        val yPlane = image.planes[0]
        val width = yPlane.rowStride
        val height = image.height
        val buffer = yPlane.buffer
        val data = ByteArray(width * height)
        buffer.rewind()
        for (row in 0 until height) {
            val offset = row * yPlane.rowStride
            buffer.position(offset)
            buffer.get(data, row * width, width)
        }
        return try {
            val source = PlanarYUVLuminanceSource(data, width, height, 0, 0, width, height, false)
            val binarizer = HybridBinarizer(source)
            MultiFormatReader().decode(BinaryBitmap(binarizer)).text
        } catch (_: Exception) {
            null
        }
    }
}
