package com.ertyu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ertyu.engine.DateGroupPrefs
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.model.FileItem
import com.ertyu.model.PanelState

/** 按日期分组渲染（今天/昨天/本周/本月/更早），组内保持原有排序 */
@Composable
fun DateGroupedFileList(
    state: PanelState,
    items: List<FileItem>,
    folderSizeOf: (FileItem) -> String?,
    onClick: (FileItem) -> Unit,
    onLongClick: (FileItem) -> Unit,
    onMoreClick: (FileItem) -> Unit
) {
    val groups = remember(items) {
        val order = listOf("今天", "昨天", "本周", "本月", "更早", "未知时间")
        val map = LinkedHashMap<String, MutableList<FileItem>>()
        order.forEach { map[it] = ArrayList() }
        items.forEach { item ->
            val key = DateGroupPrefs.titleOf(item.lastModified)
            map.getValue(key).add(item)
        }
        order.mapNotNull { k -> map[k]?.takeIf { it.isNotEmpty() }?.let { k to it.toList() } }
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        groups.forEach { (title, list) ->
            item(key = "h_$title") {
                Text(
                    "$title（${list.size}）",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
            items(list, key = { it.uriString }, contentType = { "file_list" }) { item ->
                FileRow(
                    item = item,
                    isSelected = { state.selectedUris.contains(item.uriString) },
                    isSelectionMode = state.isSelectionMode,
                    dragFromLeft = null,
                    folderSizeText = folderSizeOf(item),
                    onClick = { onClick(item) },
                    onLongClick = { onLongClick(item) },
                    onMoreClick = { onMoreClick(item) }
                )
            }
        }
    }
}
