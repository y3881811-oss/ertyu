package com.ertyu.engine

import android.content.Context
import android.net.Uri
import com.ertyu.model.Bookmark
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 书签导入/导出（独立新文件）：导出为 JSON 文件，导入时按 uriString 去重合并。 */
object BookmarkTransfer {
    fun export(context: Context, bookmarks: List<Bookmark>): Result<File> = runCatching {
        val dir = File(android.os.Environment.getExternalStorageDirectory(), "Download/DSH-Go")
        dir.mkdirs()
        val out = File(dir, "EYU_Bookmarks_${System.currentTimeMillis()}.json")
        val arr = JSONArray()
        bookmarks.forEach { b ->
            val o = JSONObject()
            o.put("path", b.path); o.put("name", b.name); o.put("uri", b.uriString)
            arr.put(o)
        }
        out.writeText(arr.toString(), Charsets.UTF_8)
        out
    }

    fun import(context: Context, uri: Uri): Result<Int> = runCatching {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw IllegalStateException("无法读取文件")
        val arr = JSONArray(text)
        val parsed = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val path = o.optString("path")
            val name = o.optString("name")
            val u = o.optString("uri")
            if (path.isEmpty() || u.isEmpty()) null else Bookmark(path, name, u)
        }
        val existing = BookmarkStore.loadBookmarks(context)
        val known = existing.map { it.uriString }.toHashSet()
        val merged = existing + parsed.filter { it.uriString !in known }
        BookmarkStore.saveBookmarks(context, merged)
        merged.size - existing.size
    }
}
