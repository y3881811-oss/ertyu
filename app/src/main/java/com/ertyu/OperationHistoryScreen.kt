package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.engine.OperationHistory
import com.ertyu.model.OperationHistoryHolder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OperationHistoryScreen(vm: MainViewModel) {
    val records by OperationHistory.records.collectAsState()
    var showClearConfirm by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("操作历史与撤销") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeOperationHistory() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (records.isNotEmpty()) {
                        TextButton(onClick = { showClearConfirm = true }) { Text("清空") }
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "本次运行内最近的文件操作。可撤销：复制（删除副本）、移动（移回原处）、重命名（改回原名）、删除（从回收站恢复）。彻底删除和网络位置删除无法撤销。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
            if (records.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("还没有文件操作记录", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(records, key = { it.id }) { rec ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(rec.title, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${rec.type.label} · ${fmt.format(Date(rec.time))} · ${rec.items.size} 项" +
                                        if (!rec.undoable) " · 不可撤销" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (rec.undoable) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.error
                                )
                            }
                            if (rec.undoable) {
                                TextButton(onClick = { vm.undoFileOp(rec) }) { Text("撤销") }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清空操作历史") },
            text = { Text("只会清空操作记录，不会影响任何文件。清空后无法再撤销之前的操作。") },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    vm.clearOperationHistory()
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            }
        )
    }
}
