package com.ertyu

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
            Column(Modifier.heightIn(max = 360.dp)) {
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
