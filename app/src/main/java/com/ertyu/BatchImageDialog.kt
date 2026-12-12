@file:Suppress("DEPRECATION")
package com.ertyu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.model.ImageBatchHolder

@Composable
fun BatchImageDialog(vm: MainViewModel) {
    val state by ImageBatchHolder.state.collectAsState()
    if (!state.visible) return

    var maxEdge by remember { mutableStateOf(0) }
    var format by remember { mutableStateOf("KEEP") }
    var quality by remember { mutableStateOf(85f) }

    AlertDialog(
        onDismissRequest = { if (!state.busy) vm.closeBatchImage() },
        title = { Text("批量图片处理（${state.total} 张）") },
        text = {
            Column {
                if (state.busy) {
                    LinearProgressIndicator(
                        progress = { if (state.total > 0) state.done.toFloat() / state.total else 0f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${state.done}/${state.total}  ${state.current}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                } else {
                    Text("最长边", style = MaterialTheme.typography.labelMedium)
                    Row {
                        listOf(0 to "不缩放", 1024 to "1024", 2048 to "2048", 4096 to "4096").forEach { (v, label) ->
                            FilterChip(
                                selected = maxEdge == v,
                                onClick = { maxEdge = v },
                                label = { Text(label) },
                                modifier = Modifier.padding(end = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("输出格式", style = MaterialTheme.typography.labelMedium)
                    Row {
                        listOf("KEEP" to "保持", "JPEG" to "JPEG", "WEBP" to "WebP", "PNG" to "PNG").forEach { (v, label) ->
                            FilterChip(
                                selected = format == v,
                                onClick = { format = v },
                                label = { Text(label) },
                                modifier = Modifier.padding(end = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("质量 ${quality.toInt()}", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        state = androidx.compose.material3.rememberSliderState(
                            initialValue = quality, valueRange = 40f..100f
                        ),
                        onValueChange = { quality = it }
                    )
                    Text(
                        "输出到左面板当前目录，同名会自动加序号；PNG 不受质量影响。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (!state.busy) {
                TextButton(onClick = { vm.runBatchImage(maxEdge, format, quality.toInt()) }) {
                    Text("开始处理")
                }
            }
        },
        dismissButton = {
            if (!state.busy) {
                TextButton(onClick = { vm.closeBatchImage() }) { Text("取消") }
            }
        }
    )
}
