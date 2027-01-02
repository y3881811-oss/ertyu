package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.ertyu.model.ExifHolder

@Composable
fun ExifDialog(vm: MainViewModel) {
    val state by ExifHolder.state.collectAsState()
    if (!state.visible) return
    val info = state.info

    var description by remember(state.path) { mutableStateOf("") }
    var artist by remember(state.path) { mutableStateOf("") }
    var dateTime by remember(state.path) { mutableStateOf("") }
    LaunchedEffect(info) {
        if (info != null) {
            description = info.description
            artist = info.artist
            dateTime = info.dateTime
        }
    }

    AlertDialog(
        onDismissRequest = { if (!state.busy) vm.closeExif() },
        title = { Text("图片信息 / EXIF") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(state.name, style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace, maxLines = 1)
                Spacer(Modifier.height(8.dp))
                if (state.busy && info == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else if (info != null) {
                    Info("尺寸", "${info.width} × ${info.height}")
                    Info("相机", listOf(info.make, info.model).filter { it.isNotBlank() }.joinToString(" "))
                    Info("方向", info.orientation.toString())
                    if (info.gpsLat.isNotBlank() && info.gpsLon.isNotBlank()) {
                        Info("GPS", "${info.gpsLat}, ${info.gpsLon}")
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("可编辑", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary)
                    OutlinedTextField(value = description, onValueChange = { description = it },
                        label = { Text("描述") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = artist, onValueChange = { artist = it },
                        label = { Text("作者") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = dateTime, onValueChange = { dateTime = it },
                        label = { Text("拍摄时间（YYYY:MM:DD HH:MM:SS）") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("写入会修改原文件的 EXIF 元数据。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            if (!state.busy && info != null) {
                TextButton(onClick = { vm.saveExif(description, artist, dateTime) }) { Text("保存") }
            }
        },
        dismissButton = {
            if (!state.busy) TextButton(onClick = { vm.closeExif() }) { Text("关闭") }
        }
    )
}

@Composable
private fun Info(label: String, value: String) {
    if (value.isNotBlank()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(56.dp))
            Text(value, style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace, maxLines = 2)
        }
    }
}
