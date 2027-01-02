package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.engine.DownloadEngine
import com.ertyu.model.DownloadHolder

@Composable
fun UrlDownloadDialog(vm: MainViewModel) {
    val state by DownloadHolder.state.collectAsState()
    if (!state.visible) return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var url by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }

    LaunchedEffect(state.url) {
        if (state.url.isNotBlank() && url.isBlank()) {
            url = state.url
            name = state.fileName
        }
    }

    // 剪贴板快速粘贴
    val clipboard = remember { ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager }

    AlertDialog(
        onDismissRequest = { if (!state.downloading) vm.closeUrlDownload() },
        title = { Text("链接下载") },
        text = {
            Column(Modifier.heightIn(max = 440.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        if (name.isBlank()) name = DownloadEngine.guessName(it)
                        vm.updateDownloadUrl(it)
                    },
                    label = { Text("下载链接（http/https）") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.downloading
                )
                TextButton(onClick = {
                    try {
                        val item = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
                        if (!item.isNullOrBlank()) {
                            url = item
                            name = DownloadEngine.guessName(item)
                            vm.updateDownloadUrl(item)
                        }
                    } catch (_: Exception) {
                        vm.showToast("读取剪贴板失败")
                    }
                }, enabled = !state.downloading) { Text("粘贴剪贴板链接") }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; vm.updateDownloadName(it) },
                    label = { Text("保存文件名") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.downloading
                )
                Text("保存到左面板当前目录", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                val threadLabel = if (state.downloading && state.detectedThreads == 0) {
                    "正在探测服务器支持的线程数…"
                } else if (state.detectedThreads > 0) {
                    "服务器实测支持 ${state.detectedThreads} 线程${if (state.detectedThreads < state.threads) "（低于所选 ${state.threads}，按实测值下载）" else ""}"
                } else {
                    "下载线程数：${if (state.threads == 1) "单线程" else "${state.threads} 线程"}（开始后实测服务器支持上限）"
                }
                Text(threadLabel, style = MaterialTheme.typography.bodyMedium)
                Text("服务器支持 Range 时才生效；线程越多占用越高", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(1, 16, 32, 64, 128, 256, 512).forEach { t ->
                        FilterChip(
                            selected = state.threads == t,
                            onClick = { vm.updateDownloadThreads(t) },
                            label = { Text(if (t == 1) "1" else "$t", style = MaterialTheme.typography.labelSmall) },
                            enabled = !state.downloading,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (state.downloading) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { if (state.total > 0) state.done.toFloat() / state.total else 0f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("${state.percent}%", style = MaterialTheme.typography.labelSmall)
                }
                if (state.message.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(state.message, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            if (!state.downloading) {
                TextButton(onClick = { vm.startUrlDownload() }, enabled = url.startsWith("http", true)) {
                    Text("开始下载")
                }
            }
        },
        dismissButton = {
            if (!state.downloading) TextButton(onClick = { vm.closeUrlDownload() }) { Text("取消") }
        }
    )
}
