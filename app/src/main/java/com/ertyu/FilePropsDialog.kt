package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.model.FilePropsHolder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FilePropsDialog(vm: MainViewModel) {
    val state by FilePropsHolder.state.collectAsState()
    if (!state.visible) return
    val p = state.props

    AlertDialog(
        onDismissRequest = { vm.closeFileProperties() },
        title = { Text("文件属性") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (state.loading || p == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    RowLine("名称", p.name)
                    RowLine("路径", p.path)
                    RowLine("类型", if (p.isDirectory) "文件夹" else (p.mimeType ?: "文件"))
                    RowLine("大小", ItemSizeEngine.format(p.size))
                    if (p.isDirectory) RowLine("子项", "${p.childCount} 个")
                    RowLine("修改时间", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(p.lastModified)))
                    RowLine("可读/可写/可执行", "${p.canRead} / ${p.canWrite} / ${p.canExecute}")
                    if (p.sha256 != null) {
                        RowLine("SHA-256", p.sha256.orEmpty())
                    } else if (!p.isDirectory) {
                        TextButton(onClick = { vm.computePropsHash() }) { Text("计算 SHA-256") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closeFileProperties() }) { Text("关闭") } }
    )
}

@Composable
private fun RowLine(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace)
    }
}
