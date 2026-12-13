package com.ertyu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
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
import com.ertyu.model.MultiTargetCopyHolder

/**
 * 批量复制到多个目标目录对话框（独立新文件）。
 * 每行一个目标目录；快捷按钮把常用目录追加到末尾。
 */
@Composable
fun MultiTargetCopyDialog(vm: MainViewModel) {
    val state by MultiTargetCopyHolder.state.collectAsState()
    if (!state.visible) return

    var targets by remember {
        mutableStateOf("")
    }
    val left by vm.leftPanel.collectAsState()

    fun append(path: String) {
        targets = if (targets.isBlank()) path else targets.trimEnd('\n') + "\n" + path
    }

    AlertDialog(
        onDismissRequest = { vm.closeMultiTargetCopy() },
        title = { Text("批量复制到多个目标（${state.sources.size} 个源）") },
        text = {
            Column {
                Text(
                    "每个文件会复制到下面每个目录；每行一个目录，同名文件会跳过不覆盖。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = targets,
                    onValueChange = { targets = it },
                    label = { Text("目标目录（每行一个）") },
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    isError = state.error != null,
                    supportingText = { state.error?.let { Text(it) } }
                )
                Spacer(Modifier.height(6.dp))
                Text("追加快捷目录", style = MaterialTheme.typography.labelMedium)
                Row {
                    TextButton(onClick = { append("/storage/emulated/0") }) { Text("内部存储") }
                    TextButton(onClick = { append("/storage/emulated/0/Download") }) { Text("Download") }
                    TextButton(onClick = {
                        left.currentUri?.path?.let(::append) ?: vm.showToast("当前目录不可用")
                    }) { Text("当前目录") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.confirmMultiTargetCopy(targets) }) { Text("开始复制") }
        },
        dismissButton = {
            TextButton(onClick = { vm.closeMultiTargetCopy() }) { Text("取消") }
        }
    )
}
