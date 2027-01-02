package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun FileToolbar(
    isLeft: Boolean,
    isCompact: Boolean,
    vm: MainViewModel,
    isGridMode: Boolean,
    onToggleGrid: () -> Unit,
    path: String,
    canGoUp: Boolean,
    showHidden: Boolean,
    showSwitch: Boolean,
    onSwitchPanel: () -> Unit,
    onOpenDrawer: () -> Unit,
    onToggleFilter: () -> Unit = {},
    filterActive: Boolean = false
) {
    var showExportMenu by androidx.compose.runtime.remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 👇 去掉了 if (isCompact) 判断，侧边栏按钮始终显示
        IconButton(onClick = onOpenDrawer) {
            Icon(Icons.Default.Menu, contentDescription = "菜单")
        }

        IconButton(onClick = { vm.goUp(isLeft) }, enabled = canGoUp) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "上级目录")
        }

        Text(
            text = path,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
        )

        IconButton(onClick = onToggleGrid) {
            Icon(
                imageVector = if (isGridMode) Icons.AutoMirrored.Filled.List else Icons.Default.GridView,
                contentDescription = if (isGridMode) "列表视图" else "网格视图"
            )
        }

        IconButton(onClick = { vm.toggleHidden(isLeft) }) {
            Icon(
                imageVector = if (showHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = "显示隐藏文件"
            )
        }

        if (showSwitch) {
            IconButton(onClick = onSwitchPanel) {
                Icon(Icons.Default.SwapHoriz, contentDescription = "切换面板")
            }
        }

        TextButton(onClick = onToggleFilter, contentPadding = PaddingValues(horizontal = 6.dp)) {
            Text(tr(if (filterActive) "筛选中" else "过滤"), style = MaterialTheme.typography.labelSmall,
                color = if (filterActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        }

        Box {
            TextButton(onClick = { showExportMenu = true }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text(tr("导出"), style = MaterialTheme.typography.labelSmall)
            }
            DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                DropdownMenuItem(
                    text = { Text(tr("导出当前列表为 CSV")) },
                    onClick = { showExportMenu = false; vm.exportCurrentList(isLeft, com.ertyu.engine.ListExporter.Format.CSV) }
                )
                DropdownMenuItem(
                    text = { Text(tr("导出当前列表为 HTML")) },
                    onClick = { showExportMenu = false; vm.exportCurrentList(isLeft, com.ertyu.engine.ListExporter.Format.HTML) }
                )
            }
        }
    }
}
