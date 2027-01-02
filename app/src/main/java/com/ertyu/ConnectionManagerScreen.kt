package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.model.SavedConnection
import com.ertyu.model.SavedConnectionHolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionManagerScreen(vm: MainViewModel) {
    val items by SavedConnectionHolder.items.collectAsState()
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("连接管理") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeConnectionManager() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showAdd = true }) {
                        Icon(Icons.Default.Add, contentDescription = "新增连接")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text("已保存的连接（不保存密码，连接时需重新输入）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("还没有保存的连接，点右上角 + 添加", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(items, key = { it.name }) { c ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { vm.openSavedConnection(c) }
                                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${c.type.label} · ${c.name}", style = MaterialTheme.typography.bodyMedium)
                                Text(c.endpoint + if (c.keyPath.isNotBlank()) " · 密钥" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { vm.removeSavedConnection(c.name) }) {
                                Icon(Icons.Default.Close, contentDescription = "删除连接")
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddConnectionDialog(onDismiss = { showAdd = false }, onSave = { vm.addSavedConnection(it); showAdd = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddConnectionDialog(onDismiss: () -> Unit, onSave: (SavedConnection) -> Unit) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(SavedConnection.Type.SFTP) }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var keyPath by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增连接") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SavedConnection.Type.entries.forEach { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = {
                            type = t
                            if (port.isBlank()) port = when (t) {
                                SavedConnection.Type.SFTP -> "22"
                                SavedConnection.Type.FTP -> "21"
                                SavedConnection.Type.WEBDAV -> "80"
                            }
                        },
                        label = { Text(t.label) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("主机") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("端口") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("用户名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (type == SavedConnection.Type.SFTP) {
                    OutlinedTextField(value = keyPath, onValueChange = { keyPath = it }, label = { Text("私钥路径（可选）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val p = port.toIntOrNull() ?: 22
                    onSave(SavedConnection(name.trim().ifBlank { host }, type, host.trim(), p, user.trim(), keyPath.trim()))
                },
                enabled = host.isNotBlank()
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
