@file:Suppress("DEPRECATION")
package com.ertyu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ertyu.model.BatchExtractPwdHolder

@Composable
fun BatchExtractPwdDialog(vm: MainViewModel) {
    val state by BatchExtractPwdHolder.state.collectAsState()
    if (!state.visible) return
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!state.busy) vm.closeBatchExtractPwd() },
        title = { Text("批量解压（${state.total} 个）") },
        text = {
            Column {
                if (state.busy) {
                    LinearProgressIndicator(
                        progress = { if (state.total > 0) state.done.toFloat() / state.total else 0f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("${state.done}/${state.total}", style = MaterialTheme.typography.labelSmall)
                } else {
                    Text("所有压缩包使用同一个密码，分别解压到当前目录下的同名文件夹。",
                        style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = password, onValueChange = { password = it },
                        label = { Text("解压密码") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            if (!state.busy) {
                TextButton(onClick = { vm.runBatchExtractPwd(password) }, enabled = password.isNotBlank()) {
                    Text("开始解压")
                }
            }
        },
        dismissButton = {
            if (!state.busy) TextButton(onClick = { vm.closeBatchExtractPwd() }) { Text("取消") }
        }
    )
}
