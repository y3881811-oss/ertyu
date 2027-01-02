package com.ertyu

import com.ertyu.TopAppBar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ertyu.engine.RecentFilesStore
import com.ertyu.model.RecentFilesHolder
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentFilesScreen(vm: MainViewModel) {
    val visible by RecentFilesHolder.visible.collectAsState()
    val items by RecentFilesStore.items.collectAsState()
    if (!visible) return

    BackHandler { vm.closeRecentFiles() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("最近打开的文件") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeRecentFiles() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { RecentFilesStore.clear() }) {
                        Icon(Icons.Default.Delete, contentDescription = "清空")
                    }
                }
            )
        }
    ) { padding ->
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("还没有打开文件的历史记录", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                items(items, key = { it.path }) { item ->
                    Row(
                        Modifier.fillMaxWidth()
                            .combinedClickable(onClick = {
                                val f = File(item.path)
                                if (f.exists()) {
                                    vm.openFile(com.ertyu.model.FileItem(
                                        name = item.name, uriString = item.uriString,
                                        uri = android.net.Uri.fromFile(f), isDirectory = false, path = item.path
                                    ))
                                    vm.closeRecentFiles()
                                } else vm.showToast("文件已不存在")
                            })
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.path, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(item.lastAccess)),
                            style = MaterialTheme.typography.labelSmall)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
