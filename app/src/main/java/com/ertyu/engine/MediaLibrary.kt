package com.ertyu.engine

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 全局媒体库（MediaStore 时间线，独立新文件）。
 * 统一读取系统媒体库中的图片 / 视频 / 音频，不依赖目录浏览。
 */
object MediaLibrary {

    enum class Kind(val label: String) {
        IMAGES("图片"),
        VIDEOS("视频"),
        AUDIO("音频")
    }

    data class MediaItem(
        val id: Long,
        val uri: Uri,
        val name: String,
        val path: String,
        val size: Long,
        val dateModified: Long,
        val mime: String = "",
        val durationMs: Long = 0L,
        val artist: String = "",
        val album: String = ""
    )

    @Suppress("DEPRECATION")
    suspend fun load(context: Context, kind: Kind): List<MediaItem> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val collection = when (kind) {
            Kind.IMAGES -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            Kind.VIDEOS -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            Kind.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = when (kind) {
            Kind.IMAGES -> arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.DATA
            )
            Kind.VIDEOS -> arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.DATA,
                MediaStore.Video.Media.DURATION
            )
            Kind.AUDIO -> arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.DATA,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM
            )
        }
        val out = ArrayList<MediaItem>()
        try {
            resolver.query(
                collection, projection, null, null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val dateIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val dataIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
                val durationIdx = if (kind == Kind.IMAGES) -1 else c.getColumnIndex(MediaStore.Video.Media.DURATION)
                val artistIdx = if (kind == Kind.AUDIO) c.getColumnIndex(MediaStore.Audio.Media.ARTIST) else -1
                val albumIdx = if (kind == Kind.AUDIO) c.getColumnIndex(MediaStore.Audio.Media.ALBUM) else -1

                while (c.moveToNext()) {
                    val id = c.getLong(idIdx)
                    out.add(
                        MediaItem(
                            id = id,
                            uri = ContentUris.withAppendedId(collection, id),
                            name = c.getString(nameIdx) ?: "未知",
                            path = c.getString(dataIdx) ?: "",
                            size = c.getLong(sizeIdx),
                            dateModified = c.getLong(dateIdx) * 1000L,
                            mime = c.getString(mimeIdx) ?: "",
                            durationMs = if (durationIdx >= 0) c.getLong(durationIdx) else 0L,
                            artist = if (artistIdx >= 0) (c.getString(artistIdx) ?: "") else "",
                            album = if (albumIdx >= 0) (c.getString(albumIdx) ?: "") else ""
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        out
    }

    /** 按天分组（新 → 旧） */
    fun groupByDay(items: List<MediaItem>): List<Pair<String, List<MediaItem>>> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return items
            .groupBy { fmt.format(Date(it.dateModified)) }
            .toList()
            .sortedByDescending { it.first }
    }
}
