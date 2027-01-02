package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.model.CompressSplitHolder

@Composable
fun CompressSplitDialog(vm: MainViewModel) {
    val state by CompressSplitHolder.state.collectAsState()
    if (!state.visible) return
    var size by remember { mutableStateOf("100") }
    var deleteArchive by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!state.busy) vm.closeCompressSplit() },
        title = { Text("打包并分卷") },
        text = {
            Column {
                if (state.busy) {
                    Text(state.progressText, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text("将 ${state.paths.size} 项先压缩成 zip，再按大小拆分。",
                        style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = size,
                        onValueChange = { size = it.filter { c -> c.isDigit() } },
                        label = { Text("每卷大小（MB）") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = deleteArchive, onCheckedChange = { deleteArchive = it })
                        Text("分卷完成后删除原始 zip", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            if (!state.busy) {
                TextButton(onClick = {
                    val mb = size.toIntOrNull() ?: 100
                    if (mb <= 0) return@TextButton
                    vm.runCompressSplit(mb, deleteArchive)
                }) { Text("开始") }
            }
        },
        dismissButton = {
            if (!state.busy) TextButton(onClick = { vm.closeCompressSplit() }) { Text("取消") }
        }
    )
}
