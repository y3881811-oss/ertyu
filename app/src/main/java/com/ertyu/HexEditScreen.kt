package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.ertyu.model.HexEditHolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HexEditScreen(vm: MainViewModel) {
    val state by HexEditHolder.state.collectAsState()
    var editIndex by remember { mutableStateOf<Int?>(null) }
    var editText by remember { mutableStateOf("") }

    BackHandler { vm.closeHexEditor() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(state.name + if (state.dirty) " *" else "", maxLines = 1)
                },
                navigationIcon = {
                    IconButton(onClick = { vm.closeHexEditor() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { vm.saveHexEditor() }, enabled = state.dirty) {
                        Icon(Icons.Default.Save, contentDescription = "保存")
                    }
                }
            )
        }
    ) { padding ->
        androidx.compose.foundation.layout.Box(
            androidx.compose.ui.Modifier.fillMaxSize().padding(padding)
        ) {
            if (state.loading) {
                CircularProgressIndicator(
                    androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.Center)
                )
            } else {
                LazyColumn {
                    itemsIndexed(state.lines) { index, line ->
                        Text(
                            line,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = androidx.compose.ui.Modifier
                                .fillParentMaxWidth()
                                .clickable {
                                    editIndex = index
                                    editText = line.trim()
                                }
                                .padding(horizontal = 8.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }

    editIndex?.let { idx ->
        AlertDialog(
            onDismissRequest = { editIndex = null },
            title = { Text("编辑第 $idx 行（16 字节）") },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    label = { Text("偏移 + 十六进制字节") },
                    singleLine = false,
                    maxLines = 3
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.editHexByte(idx, editText)
                    editIndex = null
                }) { Text("应用") }
            },
            dismissButton = {
                TextButton(onClick = { editIndex = null }) { Text("取消") }
            }
        )
    }
}
