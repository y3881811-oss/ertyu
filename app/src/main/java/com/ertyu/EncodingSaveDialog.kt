package com.ertyu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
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
import com.ertyu.model.EncodingSaveHolder

@Composable
fun EncodingSaveDialog(vm: MainViewModel) {
    val state by EncodingSaveHolder.state.collectAsState()
    if (!state.visible) return

    var name by remember(state.sourceName) {
        mutableStateOf(state.sourceName.substringBeforeLast('.', state.sourceName) + "_converted.txt")
    }
    var encoding by remember { mutableStateOf("UTF-8") }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { vm.closeEncodingSave() },
        title = { Text("编码转换另存") },
        text = {
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("保存文件名（相对左面板目录）") }, singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.layout.Box {
                    OutlinedTextField(
                        value = encoding, onValueChange = {}, readOnly = true,
                        label = { Text("目标编码") },
                        trailingIcon = {
                            androidx.compose.material3.IconButton(onClick = { expanded = true }) {
                                androidx.compose.material3.Icon(
                                    androidx.compose.material.icons.Icons.Default.ArrowDropDown,
                                    contentDescription = "选择编码"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        ENCODINGS.forEach { e ->
                            DropdownMenuItem(
                                text = { Text(e) },
                                onClick = { encoding = e; expanded = false }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "读取时会自动识别原编码，另存时按所选编码写入新文件，不改原文件。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = { vm.saveAsEncoding(name, encoding) }) { Text("另存") } },
        dismissButton = { TextButton(onClick = { vm.closeEncodingSave() }) { Text("取消") } }
    )
}
