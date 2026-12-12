package com.ertyu

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.ertyu.engine.ItemSizeEngine
import com.ertyu.model.BenchmarkHolder
import com.ertyu.model.LinkInfoHolder
import com.ertyu.model.ManifestDiffHolder

@Composable
fun UtilityDialogs(vm: MainViewModel) {
    BenchmarkDialog(vm)
    LinkInfoDialog(vm)
    ManifestDiffDialog(vm)
}

@Composable
private fun BenchmarkDialog(vm: MainViewModel) {
    val state by BenchmarkHolder.state.collectAsState()
    if (!state.visible) return
    AlertDialog(
        onDismissRequest = { if (!state.running) vm.closeBenchmark() },
        title = { Text("存储读写测速") },
        text = {
            Column {
                if (state.running) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("正在写入/读取 32MB 测试数据…")
                }
                state.result?.let { r ->
                    Text("顺序写入：${String.format("%.1f", r.writeMBps)} MB/s")
                    Text("顺序读取：${String.format("%.1f", r.readMBps)} MB/s")
                    Text("测试文件大小：${r.fileSizeMb} MB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closeBenchmark() }) { Text("关闭") } }
    )
}

@Composable
private fun LinkInfoDialog(vm: MainViewModel) {
    val state by LinkInfoHolder.state.collectAsState()
    if (!state.visible) return
    AlertDialog(
        onDismissRequest = { vm.closeLinkInfo() },
        title = { Text("链接 / inode 信息") },
        text = {
            Column {
                state.info?.let { i ->
                    Text("inode：${i.inode}")
                    Text("硬链接数：${i.links}")
                    Text("符号链接：${if (i.isSymbolic) "是 → ${i.target}" else "否"}")
                    Text("大小：${ItemSizeEngine.format(i.size)}")
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closeLinkInfo() }) { Text("关闭") } }
    )
}

@Composable
private fun ManifestDiffDialog(vm: MainViewModel) {
    val state by ManifestDiffHolder.state.collectAsState()
    if (!state.visible) return
    var a by remember { mutableStateOf(state.textA) }
    var b by remember { mutableStateOf(state.textB) }
    AlertDialog(
        onDismissRequest = { vm.closeManifestDiff() },
        title = { Text("校验清单对比") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = a, onValueChange = { a = it },
                    label = { Text("清单 A（粘贴）") }, modifier = Modifier.fillMaxWidth().height(100.dp))
                OutlinedTextField(value = b, onValueChange = { b = it },
                    label = { Text("清单 B（粘贴）") }, modifier = Modifier.fillMaxWidth().height(100.dp))
                TextButton(onClick = { vm.runManifestDiff(a, b) }) { Text("对比") }
                state.message.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                state.diff?.let { d ->
                    Spacer(Modifier.height(6.dp))
                    Text("仅A：${d.onlyInA.take(8).joinToString()}")
                    Text("仅B：${d.onlyInB.take(8).joinToString()}")
                    Text("内容不同：${d.different.take(8).joinToString()}")
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closeManifestDiff() }) { Text("关闭") } }
    )
}
