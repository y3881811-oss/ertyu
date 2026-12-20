package com.ertyu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.model.BatchNewFileHolder

@Composable
fun BatchNewFileDialog(vm: MainViewModel) {
    val state by BatchNewFileHolder.state.collectAsState()
    if (!state.visible) return

    var text by remember { mutableStateOf("") }
    val names = remember(text) { text.split('\n').map { it.trim() }.filter { it.isNotEmpty() } }

    AlertDialog(
        onDismissRequest = { if (!state.creating) vm.closeBatchNewFile() },
        title = { Text("批量新建文件") },
        text = {
            Column {
                Text("每行一个文件名，已存在的会跳过。", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    placeholder = { Text("note1.txt\nnote2.md\nconfig.json") },
                    minLines = 5, maxLines = 10, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text("共 ${names.toSet().size} 个（去重后）", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.creating) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.createBatchFiles(names) }, enabled = names.isNotEmpty() && !state.creating) {
                Text("创建 ${names.toSet().size} 个")
            }
        },
        dismissButton = {
            TextButton(onClick = { vm.closeBatchNewFile() }, enabled = !state.creating) { Text("取消") }
        }
    )
}
