package com.ertyu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ertyu.model.FileLockHolder

/**
 * 文件/文件夹锁对话框（独立新文件）。
 */
@Composable
fun FileLockDialog(vm: MainViewModel) {
    val state by FileLockHolder.state.collectAsState()
    if (!state.visible) return

    var pin by remember { mutableStateOf("") }
    val title = when (state.mode) {
        "set" -> "锁定 ${state.paths.size} 项"
        "remove" -> "解除锁定 ${state.paths.size} 项"
        else -> "该文件或文件夹已锁定"
    }
    val label = when (state.mode) {
        "set" -> "设置密码（至少 4 位）"
        "remove" -> "输入密码以解除"
        else -> "输入密码"
    }

    AlertDialog(
        onDismissRequest = { vm.closeFileLockDialog() },
        title = { Text(title) },
        text = {
            Column {
                if (state.mode == "verify") {
                    Text("输入正确密码后才能打开", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedSecureTextField(
                    state = com.ertyu.rememberSecureField(initial = pin, onValueChange = { pin = it }),
                    label = { Text(label) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    isError = state.error != null,
                    supportingText = { state.error?.let { Text(it) } }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.submitFileLock(pin) }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = { vm.closeFileLockDialog() }) { Text("取消") }
        }
    )
}
