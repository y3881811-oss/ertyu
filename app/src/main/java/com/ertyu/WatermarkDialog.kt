@file:Suppress("DEPRECATION")
package com.ertyu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.engine.WatermarkEngine
import com.ertyu.model.WatermarkHolder

@Composable
fun WatermarkDialog(vm: MainViewModel) {
    val state by WatermarkHolder.state.collectAsState()
    if (!state.visible) return

    var text by remember { mutableStateOf("") }
    var position by remember { mutableStateOf(WatermarkEngine.Position.BOTTOM_RIGHT) }
    var size by remember { mutableStateOf(24f) }
    var alpha by remember { mutableStateOf(128f) }

    AlertDialog(
        onDismissRequest = { if (!state.busy) vm.closeWatermark() },
        title = { Text("图片水印（${state.total} 张）") },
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
                    OutlinedTextField(value = text, onValueChange = { text = it },
                        label = { Text("水印文字") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text("位置", style = MaterialTheme.typography.labelMedium)
                    Row {
                        WatermarkEngine.Position.entries.forEach { p ->
                            FilterChip(
                                selected = position == p,
                                onClick = { position = p },
                                label = { Text(p.label) },
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("字号 ${size.toInt()}", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        state = androidx.compose.material3.rememberSliderState(
                            initialValue = size, valueRange = 12f..72f
                        ),
                        onValueChange = { size = it }
                    )
                    Text("透明度 ${alpha.toInt()}", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        state = androidx.compose.material3.rememberSliderState(
                            initialValue = alpha, valueRange = 20f..255f
                        ),
                        onValueChange = { alpha = it }
                    )
                    Text("输出到左面板当前目录，不覆盖原图。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            if (!state.busy) {
                TextButton(onClick = { vm.runWatermark(text, position, size, alpha.toInt()) },
                    enabled = text.isNotBlank()) { Text("开始") }
            }
        },
        dismissButton = {
            if (!state.busy) TextButton(onClick = { vm.closeWatermark() }) { Text("取消") }
        }
    )
}
