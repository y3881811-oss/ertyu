package com.ertyu

import com.ertyu.engine.ItemSizeEngine
import com.ertyu.engine.RecycleBinManager
import com.ertyu.engine.RecycleSizePrefs
import com.ertyu.engine.RecycleSizePurge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** 回收站容量上限清理的视图逻辑（独立新文件）。 */
fun MainViewModel.recycleMaxBytes(): Long = RecycleSizePrefs.getMaxBytes(getApplication())

fun MainViewModel.setRecycleMaxBytes(bytes: Long) {
    RecycleSizePrefs.setMaxBytes(getApplication(), bytes)
}

suspend fun MainViewModel.applyRecycleSizeLimit(): Int = withContext(Dispatchers.IO) {
    val ctx = getApplication()
    val removed = RecycleSizePurge.purge(ctx, RecycleSizePrefs.getMaxBytes(ctx))
    val items = RecycleBinManager.getItems(ctx)
    RecycleBinStateHolder.state.update {
        it.copy(
            items = items,
            totalBytes = items.sumOf { i -> i.size.coerceAtLeast(0L) },
            selected = emptySet()
        )
    }
    ItemSizeEngine.invalidate()
    removed
}
