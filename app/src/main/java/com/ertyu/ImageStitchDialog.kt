package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.model.ImageStitchHolder

@Composable
fun ImageStitchDialog(vm: MainViewModel) {
    val state by ImageStitchHolder.state.collectAsState()
    if (!state.visible) return
    var gap by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = { if (!state.busy) vm.closeImageStitch() },
        title = { Text("图片拼接长图（${state.paths.size} 张）") },
        text = {
            Column {
                if (state.busy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    OutlinedTextField(value = gap, onValueChange = { gap = it.filter { c -> c.isDigit() } },
                        label = { Text("图片间距（像素）") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Text("按选中顺序从上到下拼接，宽度取最大，居中对齐，输出 JPEG 到左面板目录。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            if (!state.busy) {
                TextButton(onClick = { vm.runImageStitch(gap.toIntOrNull() ?: 0) }) { Text("拼接") }
            }
        },
        dismissButton = {
            if (!state.busy) TextButton(onClick = { vm.closeImageStitch() }) { Text("取消") }
        }
    )
}
