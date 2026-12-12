package com.ertyu

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.model.DeepCompareHolder
import com.ertyu.model.ExtStatsHolder
import com.ertyu.model.ManifestVerifyHolder
import kotlinx.coroutines.flow.MutableStateFlow

object ExtrasToolsHolder {
    val tool = MutableStateFlow("")
}

@Composable
fun ExtrasToolsScreen(vm: MainViewModel) {
    val tool by ExtrasToolsHolder.tool.collectAsState()
    when (tool) {
        "manifest" -> ManifestVerifyPanel(vm)
        "deep" -> DeepComparePanel(vm)
        "stats" -> ExtStatsPanel(vm)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

@Composable
private fun ManifestVerifyPanel(vm: MainViewModel) {
    val state by ManifestVerifyHolder.state.collectAsState()
    BackHandler { ExtrasToolsHolder.tool.value = ""; vm.closeManifestVerify() }
    ToolScaffold("校验清单", { ExtrasToolsHolder.tool.value = ""; vm.closeManifestVerify() }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(12.dp)) {
            OutlinedTextField(
                value = state.text,
                onValueChange = { vm.parseManifest(it) },
                label = { Text("粘贴清单（每行：SHA256␠␠相对路径）") },
                modifier = Modifier.fillMaxWidth().weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
            )
            if (state.message.isNotBlank()) {
                Text(state.message, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = { vm.runManifestVerify() },
                enabled = state.entries.isNotEmpty() && !state.busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (state.busy) "校验中…" else "校验左面板目录（${state.entries.size} 条）") }
            LazyColumn(Modifier.weight(1f)) {
                items(state.results) { (entry, problem) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(entry.path, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(problem, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeepComparePanel(vm: MainViewModel) {
    val state by DeepCompareHolder.state.collectAsState()
    BackHandler { ExtrasToolsHolder.tool.value = ""; vm.closeDeepCompare() }
    ToolScaffold("目录深度对比", { ExtrasToolsHolder.tool.value = ""; vm.closeDeepCompare() }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (state.progress.isNotBlank()) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(state.progress, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            }
            if (state.diffs.isEmpty() && state.progress.isBlank()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("对比左右面板目录，按 SHA-256 找内容不同的文件",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(state.diffs, key = { it.path }) { d ->
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(d.path, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(d.kind, style = MaterialTheme.typography.labelSmall,
                                color = if (d.kind == "内容不同") MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtStatsPanel(vm: MainViewModel) {
    val state by ExtStatsHolder.state.collectAsState()
    BackHandler { ExtrasToolsHolder.tool.value = ""; vm.closeExtStats() }
    ToolScaffold("扩展名统计：${state.title}", { ExtrasToolsHolder.tool.value = ""; vm.closeExtStats() }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Text(
                "共 ${state.totalCount} 个文件 · ${ItemSizeEngine.format(state.totalSize)}",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
            LazyColumn(Modifier.fillMaxSize()) {
                items(state.stats, key = { it.ext }) { s ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)) {
                        Text(s.ext, Modifier.weight(1f))
                        Text("${s.count} 个", Modifier.width(70.dp))
                        Text(ItemSizeEngine.format(s.size), Modifier.width(90.dp))
                    }
                }
            }
        }
    }
}
