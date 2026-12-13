package com.ertyu.engine

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 用系统 PdfRenderer 逐页渲染 PDF，无新增依赖 */
object PdfRendererEngine {

    suspend fun pageCount(file: File): Int = withContext(Dispatchers.IO) {
        try {
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            PdfRenderer(fd).use { it.pageCount }
        } catch (_: Exception) {
            0
        }
    }

    suspend fun render(file: File, pageIndex: Int, targetWidth: Int): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            PdfRenderer(fd).use { renderer ->
                if (pageIndex !in 0 until renderer.pageCount) return@withContext null
                renderer.openPage(pageIndex).use { page ->
                    val ratio = if (page.width > 0) page.height.toFloat() / page.width else 1.4f
                    val w = targetWidth.coerceIn(320, 2048)
                    val h = (w * ratio).toInt().coerceIn(320, 4096)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }
        } catch (e: Exception) {
            AppLogger.e("Pdf", "渲染失败 第${pageIndex + 1}页", e)
            null
        }
    }
}
