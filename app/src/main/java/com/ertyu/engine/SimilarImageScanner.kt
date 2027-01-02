package com.ertyu.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File

/**
 * 相似图片扫描（独立新文件）。
 * 用 dHash（差分哈希）为每张图片生成 64 位指纹，汉明距离 ≤ threshold 视为相似，按相似组输出。
 */
object SimilarImageScanner {

    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif")
    const val DEFAULT_THRESHOLD = 8

    data class Group(val hash: String, val files: List<File>)

    fun scan(
        root: File,
        threshold: Int = DEFAULT_THRESHOLD,
        onProgress: (scanned: Int, total: Int) -> Unit = { _, _ -> }
    ): Flow<Group> = flow {
        val files = ArrayList<File>()
        root.walkTopDown().forEach { f ->
            currentCoroutineContext().ensureActive()
            if (f.isFile && f.length() > 0 && f.extension.lowercase() in IMAGE_EXTS) files.add(f)
        }

        val groups = ArrayList<MutableList<Pair<File, Long>>>()
        var scanned = 0
        for (f in files) {
            currentCoroutineContext().ensureActive()
            scanned++
            val h = dHash(f) ?: continue
            onProgress(scanned, files.size)
            var target: MutableList<Pair<File, Long>>? = null
            for (g in groups) {
                if (g.any { java.lang.Long.bitCount(it.second xor h) <= threshold }) {
                    target = g
                    break
                }
            }
            if (target != null) target.add(f to h) else groups.add(mutableListOf(f to h))
        }
        for (g in groups) {
            if (g.size >= 2) {
                val h = g.first().second
                emit(Group(java.lang.Long.toHexString(h), g.map { it.first }))
            }
        }
    }.flowOn(Dispatchers.IO)

    /** 9x8 灰度 → 每行相邻像素比较，得到 64 位差分哈希 */
    private fun dHash(file: File): Long? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / sample > 128 || bounds.outHeight / sample > 128) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
            val small = Bitmap.createScaledBitmap(bmp, 9, 8, true)
            if (small !== bmp) bmp.recycle()
            val pixels = IntArray(9 * 8)
            small.getPixels(pixels, 0, 9, 0, 0, 9, 8)
            small.recycle()

            var hash = 0L
            var bit = 0
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val left = gray(pixels[y * 9 + x])
                    val right = gray(pixels[y * 9 + x + 1])
                    if (left > right) hash = hash or (1L shl bit)
                    bit++
                }
            }
            hash
        } catch (_: Throwable) {
            null
        }
    }

    private fun gray(p: Int): Int =
        (((p shr 16) and 0xFF) * 299 + ((p shr 8) and 0xFF) * 587 + (p and 0xFF) * 114) / 1000
}
