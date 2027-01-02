package com.ertyu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.model.DlnaCastHolder

@Composable
fun DlnaCastDialog(vm: MainViewModel) {
    val state by DlnaCastHolder.state.collectAsState()
    if (!state.visible) return

    AlertDialog(
        onDismissRequest = { vm.closeDlnaCast() },
        title = { Text("投屏到电视（DLNA）") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (state.castingTo.isNotBlank()) {
                    Text("正在投屏到：${state.castingTo}", color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                }
                if (state.discovering) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("正在搜索局域网里的 DLNA 设备…")
                    }
                } else {
                    if (state.devices.isEmpty()) {
                        Text(
                            state.message.ifBlank { "没有发现 DLNA 设备" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.devices.forEach { d ->
                            Text(
                                d.name,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable { vm.castVideoTo(d) }
                                    .padding(vertical = 10.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (state.message.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(state.message, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (state.castingTo.isNotBlank()) {
                TextButton(onClick = { vm.stopDlnaCast() }) { Text("停止投屏") }
            } else {
                TextButton(onClick = { vm.openDlnaCast() }) { Text("重新搜索") }
            }
        },
        dismissButton = {
            TextButton(onClick = { vm.closeDlnaCast() }) { Text("关闭") }
        }
    )
}
