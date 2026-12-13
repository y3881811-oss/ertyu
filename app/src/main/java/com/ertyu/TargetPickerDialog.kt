package com.ertyu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.ertyu.model.TargetPickerHolder
import java.io.File

@Composable
fun TargetPickerDialog(vm: MainViewModel) {
    val state by TargetPickerHolder.state.collectAsState()
    if (!state.visible) return

    var path by remember(state.initialPath) { mutableStateOf(state.initialPath) }
    val current by vm.leftPanel.collectAsState()

    AlertDialog(
        onDismissRequest = { vm.closeTargetPicker() },
        title = { Text(state.title) },
        text = {
            Column {
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = { Text("目标文件夹绝对路径") },
                    singleLine = true,
                    isError = state.error != null,
                    supportingText = { state.error?.let { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text("快捷选择", style = MaterialTheme.typography.labelMedium)
                Row {
                    TextButton(onClick = { path = "/storage/emulated/0" }) { Text("内部存储") }
                    TextButton(onClick = { path = "/storage/emulated/0/Download" }) { Text("Download") }
                    TextButton(onClick = {
                        current.currentUri?.path?.let { path = it }
                    }) { Text("当前目录") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.confirmTargetPicker(path) }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = { vm.closeTargetPicker() }) { Text("取消") }
        }
    )
}
