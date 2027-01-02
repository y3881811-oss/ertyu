package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.model.LinkHolder

@Composable
fun LinkDialog(vm: MainViewModel) {
    val state by LinkHolder.state.collectAsState()
    if (!state.visible) return
    var name by remember(state.sourcePath) { mutableStateOf(state.name) }

    AlertDialog(
        onDismissRequest = { vm.closeLinkDialog() },
        title = { Text("创建链接") },
        text = {
            Column {
                Text(state.sourceName, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = name, onValueChange = { name = it },
                    label = { Text("链接名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Text("硬链接：同一文件的另一个名字，不占额外空间，不能跨存储。",
                    style = MaterialTheme.typography.labelSmall)
                Text("软链接：指向路径的快捷方式，目标删除后失效；创建可能需要高权限。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.createHardLink() }, enabled = name.isNotBlank()) { Text("创建硬链接") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { vm.createSymlink() }, enabled = name.isNotBlank()) { Text("软链接") }
                TextButton(onClick = { vm.closeLinkDialog() }) { Text("取消") }
            }
        }
    )
}
