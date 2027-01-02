package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.model.MoveToHolder

@Composable
fun MoveToDialog(vm: MainViewModel) {
    val state by MoveToHolder.state.collectAsState()
    if (!state.visible) return
    var target by remember { mutableStateOf(state.targetPath) }

    AlertDialog(
        onDismissRequest = { if (!state.busy) vm.closeMoveTo() },
        title = { Text("移动 ${state.paths.size} 项到指定目录") },
        text = {
            Column {
                OutlinedTextField(value = target, onValueChange = { target = it },
                    label = { Text("目标目录绝对路径") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row {
                    TextButton(onClick = { vm.leftPanel.value.currentUri?.path?.let { target = it } }) {
                        Text("左面板目录")
                    }
                    TextButton(onClick = { vm.rightPanel.value.currentUri?.path?.let { target = it } }) {
                        Text("右面板目录")
                    }
                }
                Text("同名文件会由引擎按默认策略处理；目标不存在或移动失败会跳过。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            if (!state.busy) {
                TextButton(onClick = { vm.runMoveTo(target) }, enabled = target.isNotBlank()) { Text("移动") }
            }
        },
        dismissButton = {
            if (!state.busy) TextButton(onClick = { vm.closeMoveTo() }) { Text("取消") }
        }
    )
}
