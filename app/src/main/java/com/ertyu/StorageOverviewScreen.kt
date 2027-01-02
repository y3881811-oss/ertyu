package com.ertyu

import com.ertyu.TopAppBar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.model.StorageOverviewHolder
import com.ertyu.model.VolumeUsage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageOverviewScreen(vm: MainViewModel) {
    val state by StorageOverviewHolder.state.collectAsState()
    if (!state.visible) return

    BackHandler { vm.closeStorageOverview() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("存储用量总览") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeStorageOverview() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            if (state.busy) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            item {
                Text("存储卷", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
            }
            items(state.volumes, key = { it.path }) { v ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(v.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("${ItemSizeEngine.format(v.used)} / ${ItemSizeEngine.format(v.total)}",
                            style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    }
                    LinearProgressIndicator(
                        progress = { (v.used.toFloat() / v.total.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("空闲 ${ItemSizeEngine.format(v.free)} · ${v.path}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Spacer(Modifier.height(16.dp))
                Text("内部存储按类型占用", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
            }
            items(state.byType, key = { it.first }) { (ext, size) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(ext, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(ItemSizeEngine.format(size), style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}
