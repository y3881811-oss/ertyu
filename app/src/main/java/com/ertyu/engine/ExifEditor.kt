package com.ertyu.engine

import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ExifInfo(
    val make: String = "",
    val model: String = "",
    val dateTime: String = "",
    val description: String = "",
    val artist: String = "",
    val gpsLat: String = "",
    val gpsLon: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val orientation: Int = 0
)

/** 图片 EXIF 读取与编辑（用已有的 exifinterface 依赖） */
object ExifEditor {

    suspend fun read(file: File): Result<ExifInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val e = ExifInterface(file.absolutePath)
            fun g(tag: String) = e.getAttribute(tag)?.trim().orEmpty()
            val lat = e.getLatLong()
            ExifInfo(
                make = g(ExifInterface.TAG_MAKE),
                model = g(ExifInterface.TAG_MODEL),
                dateTime = g(ExifInterface.TAG_DATETIME),
                description = g(ExifInterface.TAG_IMAGE_DESCRIPTION),
                artist = g(ExifInterface.TAG_ARTIST),
                gpsLat = lat?.get(0)?.let { String.format("%.6f", it) }.orEmpty(),
                gpsLon = lat?.get(1)?.let { String.format("%.6f", it) }.orEmpty(),
                width = e.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0),
                height = e.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0),
                orientation = e.getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)
            )
        }
    }

    suspend fun write(file: File, description: String, artist: String, dateTime: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val e = ExifInterface(file.absolutePath)
                e.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, description)
                e.setAttribute(ExifInterface.TAG_ARTIST, artist)
                if (dateTime.isNotBlank()) e.setAttribute(ExifInterface.TAG_DATETIME, dateTime)
                e.saveAttributes()
            }
        }
}
