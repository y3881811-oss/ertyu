package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.model.NoteHolder

@Composable
fun NoteDialog(vm: MainViewModel) {
    val state by NoteHolder.state.collectAsState()
    if (!state.visible) return
    var text by remember(state.path) { mutableStateOf(state.text) }

    AlertDialog(
        onDismissRequest = { vm.closeNote() },
        title = { Text("文件备注") },
        text = {
            Column {
                Text(state.name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = text, onValueChange = { text = it },
                    label = { Text("备注内容（留空即删除）") },
                    maxLines = 5, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { vm.saveNote(text) }) { Text("保存") } },
        dismissButton = { TextButton(onClick = { vm.closeNote() }) { Text("取消") } }
    )
}
