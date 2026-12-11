package com.ertyu

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.ertyu.model.TestStateHolder

@Composable
fun TestResultDialog(vm: MainViewModel) {
    val state by TestStateHolder.state.collectAsState()
    if (!state.visible) return
    AlertDialog(
        onDismissRequest = { vm.closeTestDialog() },
        title = { Text("校验：${state.name}") },
        text = {
            Column {
                if (state.testing) {
                    LinearProgressIndicator()
                    Text("正在校验…", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        if (state.ok) "✓ ${state.message}" else "✗ ${state.message}",
                        color = if (state.ok) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closeTestDialog() }) { Text("关闭") } }
    )
}
