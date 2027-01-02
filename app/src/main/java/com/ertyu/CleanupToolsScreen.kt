package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.OutlinedButton

import com.ertyu.TextButton

import com.ertyu.Button

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.engine.RenameHistoryStore
import com.ertyu.model.CleanupToolsHolder
import com.ertyu.model.EmptyCleanHolder
import com.ertyu.model.RenameHistoryHolder
import com.ertyu.model.TopFoldersHolder
@Composable
fun CleanupToolsScreen(vm: MainViewModel) {
    when (CleanupToolsHolder.tool.collectAsState().value) {
        "empty" -> EmptyCleanPanel(vm)
        "rename" -> RenameHistoryPanel(vm)
        "top" -> TopFoldersPanel(vm)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolScaffold(title: String, onBack: () -> Unit, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        content = content
    )
}

private fun close(vm: MainViewModel, kind: String) {
    CleanupToolsHolder.tool.value = ""
    when (kind) {
        "empty" -> vm.closeEmptyClean()
        "rename" -> vm.closeRenameHistory()
        "top" -> vm.closeTopFolders()
    }
}

@Composable
private fun EmptyCleanPanel(vm: MainViewModel) {
    val state by EmptyCleanHolder.state.collectAsState()
    BackHandler { close(vm, "empty") }
    ToolScaffold("空文件/空目录清理", { close(vm, "empty") }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (state.scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(
                "扫描到 ${state.targets.size} 项，已选 ${state.selected.size} 项",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(state.targets) { _, t ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = t.path in state.selected,
                            onCheckedChange = { vm.toggleEmptyTarget(t.path) }
                        )
                        Column(Modifier.weight(1f)) {
                            Text(t.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (t.isDirectory) "空文件夹" else "0 字节文件",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.deleteEmptyTargets() }, enabled = state.selected.isNotEmpty()) {
                    Text("删除选中（${state.selected.size}）")
                }
                OutlinedButton(onClick = { close(vm, "empty") }) { Text("关闭") }
            }
        }
    }
}

@Composable
private fun RenameHistoryPanel(vm: MainViewModel) {
    val batches by RenameHistoryStore.batches.collectAsState()
    val state by RenameHistoryHolder.state.collectAsState()
    BackHandler { close(vm, "rename") }
    ToolScaffold("重命名历史", { close(vm, "rename") }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Text("共 ${batches.size} 批，点「撤销」把这一批改回原名",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(batches) { index, batch ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text("第 ${index + 1} 批 · ${batch.size} 项", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            batch.firstOrNull()?.let { "${it.from.substringAfterLast('/')} → ${it.to.substringAfterLast('/')}" } ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        TextButton(
                            onClick = { vm.undoRenameBatch(index) },
                            enabled = !state.busy
                        ) { Text("撤销这一批") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun TopFoldersPanel(vm: MainViewModel) {
    val state by TopFoldersHolder.state.collectAsState()
    BackHandler { close(vm, "top") }
    ToolScaffold("最大文件夹 Top 20：${state.title}", { close(vm, "top") }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(state.items) { index, (name, size) ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text("${index + 1}.", Modifier.width(36.dp))
                        Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(ItemSizeEngine.format(size))
                    }
                }
            }
        }
    }
}
