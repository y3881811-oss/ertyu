package com.ertyu.engine

import android.content.Context
import com.ertyu.model.RecycleBinItem

/**
 * 回收站按容量上限清理（独立新文件）。
 * 保留最近删除的条目，按总大小从旧到新删除，直到总大小不超过 [maxBytes]。
 * 返回实际清理的条目数。
 */
object RecycleSizePurge {
    fun currentBytes(context: Context): Long =
        RecycleBinManager.getItems(context).sumOf { it.size.coerceAtLeast(0L) }

    fun purge(context: Context, maxBytes: Long): Int {
        if (maxBytes <= 0L) return 0
        var total = currentBytes(context)
        if (total <= maxBytes) return 0

        // 按删除时间升序（最旧的先删）
        val items: List<RecycleBinItem> = RecycleBinManager.getItems(context).sortedBy { it.deleteTime }
        var removed = 0
        for (item in items) {
            if (total <= maxBytes) break
            RecycleBinManager.deletePermanently(context, item)
            total -= item.size.coerceAtLeast(0L)
            removed++
        }
        return removed
    }
}
