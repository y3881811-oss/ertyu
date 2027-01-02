package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.ertyu.model.ArchiveTextEditHolder

/** 包内文本编辑界面（独立新文件） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveTextEditScreen(vm: MainViewModel) {
    val state by ArchiveTextEditHolder.state.collectAsState()
    BackHandler { vm.closeArchiveTextEdit() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("编辑包内文本") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeArchiveTextEdit() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = { vm.saveArchiveTextEdit() }, enabled = !state.busy) { Text("保存") }
                }
            )
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(16.dp)) {
            Text(
                "压缩包内：${state.entryPath}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.text,
                onValueChange = { vm.updateArchiveTextEdit(it) },
                modifier = Modifier.fillMaxSize().weight(1f),
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace),
                label = { Text("文本内容（UTF-8）") }
            )
            if (state.busy) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            state.error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
