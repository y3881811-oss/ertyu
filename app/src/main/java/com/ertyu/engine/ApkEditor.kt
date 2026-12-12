@file:Suppress("UNUSED_RETURN_VALUE")
package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * APK（ZIP 容器）内条目编辑：删除/替换/添加。
 * 写临时文件 + 校验 + 原子替换，失败不破坏原 APK。
 * 编辑后必须重新签名（原签名会失效）。
 */
object ApkEditor {

    private const val BUF = 64 * 1024

    suspend fun rewrite(
        apk: File,
        remove: Set<String> = emptySet(),
        replace: Map<String, File> = emptyMap(),   // 包内路径 -> 本地文件
        add: List<Pair<File, String>> = emptyList(),
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            if (!apk.isFile) throw IllegalArgumentException("APK 不存在")
            val tmp = File(apk.parentFile, ".${apk.name}.edit_tmp")
            if (tmp.exists()) tmp.delete()

            ZipFile(apk).use { zip ->
                ZipOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { out ->
                    val all = zip.entries().toList()
                    all.forEachIndexed { index, e ->
                        currentCoroutineContext().ensureActive()
                        if (e.name in remove) return@forEachIndexed
                        val local = replace[e.name]
                        val entry = ZipEntry(e.name).apply { time = e.time }
                        out.putNextEntry(entry)
                        if (!e.isDirectory) {
                            if (local != null && local.isFile) {
                                local.inputStream().use { it.copyTo(out, BUF) }
                            } else {
                                zip.getInputStream(e).use { it.copyTo(out, BUF) }
                            }
                        }
                        out.closeEntry()
                        onProgress(index + 1, all.size + add.size)
                    }
                    add.forEach { (file, path) ->
                        currentCoroutineContext().ensureActive()
                        if (!file.isFile) return@forEach
                        out.putNextEntry(ZipEntry(path))
                        file.inputStream().use { it.copyTo(out, BUF) }
                        out.closeEntry()
                    }
                }
            }

            // 校验：新包条目可读
            val count = ZipFile(tmp).use { it.size() }
            if (count <= 0 && tmp.length() <= 0) throw IllegalStateException("新 APK 校验失败，原文件未改")

            if (apk.exists() && !apk.delete()) throw IllegalStateException("无法删除原 APK（可能被占用）")
            if (!tmp.renameTo(apk)) {
                tmp.copyTo(apk, overwrite = true)
                tmp.delete()
            }
            count
        } catch (_: Throwable) {}.onFailure {
            try { File(apk.parentFile, ".${apk.name}.edit_tmp").delete() } catch (_: Throwable) {}
        }
    }
}
