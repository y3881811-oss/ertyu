package com.ertyu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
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
import com.ertyu.model.BatchTimeHolder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BatchTimeDialog(vm: MainViewModel) {
    val state by BatchTimeHolder.state.collectAsState()
    if (!state.visible) return
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!state.busy) vm.closeBatchTime() },
        title = { Text("批量修改时间戳（${state.total} 项）") },
        text = {
            Column {
                if (state.busy) {
                    LinearProgressIndicator(
                        progress = { if (state.total > 0) state.done.toFloat() / state.total else 0f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("${state.done}/${state.total}")
                } else {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("修改时间（yyyy-MM-dd HH:mm:ss）") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("所有选中文件统一设为这个时间；格式错误不会修改。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            if (!state.busy) {
                TextButton(onClick = {
                    try {
                        val ms = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).parse(text)?.time
                        if (ms != null) vm.applyBatchTime(ms) else vm.showToast("时间格式不对")
                    } catch (_: Exception) { vm.showToast("时间格式不对") }
                }) { Text("应用") }
            }
        },
        dismissButton = {
            if (!state.busy) TextButton(onClick = { vm.closeBatchTime() }) { Text("取消") }
        }
    )
}
