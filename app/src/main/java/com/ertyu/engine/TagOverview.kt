package com.ertyu.engine

import java.io.File

data class NoteView(val path: String, val name: String, val text: String)
data class ColorView(val path: String, val name: String, val colorName: String, val color: androidx.compose.ui.graphics.Color)
data class TrashSummary(
    val count: Int, val totalBytes: Long, val expiringSoon: Int,
    val oldestDays: Int, val dirBytes: Long
)

/** 聚合视图：备注/颜色标签/回收站统计 */
object TagOverview {

    fun notes(): List<NoteView> = NoteStore.notes.value.values
        .sortedByDescending { it.timeMs }
        .map { NoteView(it.path, File(it.path).name, it.text) }

    fun colors(): List<ColorView> = ColorLabelStore.labels.value.mapNotNull { (path, name) ->
        ColorLabelStore.COLORS.firstOrNull { it.first == name }?.let { (n, c) ->
            ColorView(path, File(path).name, n, c)
        }
    }.sortedBy { it.name }

    fun trash(): TrashSummary {
        val items = RecycleBinManager.getItems(
            com.ertyu.engine.AppLogger.appContext()
                ?: return TrashSummary(0, 0L, 0, 0, 0L)
        )
        val now = System.currentTimeMillis()
        val day = 24L * 3600 * 1000
        val expiring = items.count { (now - it.deleteTime) >= 6 * day } // 默认 7 天清理
        val oldest = items.maxOfOrNull { ((now - it.deleteTime) / day).toInt() } ?: 0
        val dirBytes = RecycleBinManager.trashDir.walkTopDown()
            .filter { it.isFile }.sumOf { it.length() }
        return TrashSummary(items.size, items.sumOf { it.size }, expiring, oldest, dirBytes)
    }
}
