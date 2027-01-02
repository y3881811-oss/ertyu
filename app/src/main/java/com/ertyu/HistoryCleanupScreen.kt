package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.Button

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ertyu.engine.*
import kotlinx.coroutines.flow.MutableStateFlow

object HistoryCleanupHolder {
    val visible = MutableStateFlow(false)
}

@Composable
fun HistoryCleanupScreen(vm: MainViewModel) {
    val visible by HistoryCleanupHolder.visible.collectAsState()
    if (!visible) return
    val context = LocalContext.current

    BackHandler { HistoryCleanupHolder.visible.value = false }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("清理历史记录") },
                navigationIcon = {
                    IconButton(onClick = { HistoryCleanupHolder.visible.value = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Text("选择要清空的历史数据。此操作不可撤销。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                SearchHistoryStore.clear(context)
                BookmarkStore.clearRecents(context)
                ClipboardHistory.clear()
                RecentFilesStore.clear()
                vm.showToast("历史记录已清理")
            }, modifier = Modifier.fillMaxWidth()) {
                Text("一键清空全部历史")
            }
            Spacer(Modifier.height(8.dp))
            Text("包括：搜索历史、最近访问的目录、最近打开的文件、剪贴板历史。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
