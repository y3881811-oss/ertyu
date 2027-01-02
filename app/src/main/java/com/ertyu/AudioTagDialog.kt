package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.ertyu.model.AudioTagHolder

@Composable
fun AudioTagDialog(vm: MainViewModel) {
    val state by AudioTagHolder.state.collectAsState()
    if (!state.visible) return

    var title by remember(state.path) { mutableStateOf(state.title) }
    var artist by remember(state.path) { mutableStateOf(state.artist) }
    var album by remember(state.path) { mutableStateOf(state.album) }
    var year by remember(state.path) { mutableStateOf(state.year) }

    // 读取完成后同步一次（初次打开时字段是空的）
    LaunchedEffect(state.loading, state.path) {
        if (!state.loading) {
            title = state.title
            artist = state.artist
            album = state.album
            year = state.year
        }
    }

    AlertDialog(
        onDismissRequest = { if (!state.loading) vm.closeAudioTag() },
        title = { Text("音频标签") },
        text = {
            Column {
                Text(state.name, style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace, maxLines = 1)
                Spacer(Modifier.height(8.dp))
                if (state.loading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    OutlinedTextField(value = title, onValueChange = { title = it },
                        label = { Text("标题") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = artist, onValueChange = { artist = it },
                        label = { Text("艺术家") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = album, onValueChange = { album = it },
                        label = { Text("专辑") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = year, onValueChange = { year = it },
                        label = { Text("年份") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text("写入 ID3v2.3，原标签会被替换；文件先写临时副本再替换。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            if (!state.loading) {
                TextButton(onClick = { vm.saveAudioTag(title, artist, album, year) }) { Text("保存") }
            }
        },
        dismissButton = {
            if (!state.loading) TextButton(onClick = { vm.closeAudioTag() }) { Text("取消") }
        }
    )
}
