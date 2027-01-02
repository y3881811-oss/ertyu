package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ertyu.engine.RemoteEndpoint
import com.ertyu.engine.RemoteEndpointStore
import com.ertyu.engine.RemoteProtocol
import com.ertyu.model.RemoteManagerHolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteManagerScreen(vm: MainViewModel) {
    val endpoints by RemoteEndpointStore.endpoints.collectAsState()
    var editing by remember { mutableStateOf<RemoteEndpoint?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var connectTarget by remember { mutableStateOf<RemoteEndpoint?>(null) }
    var deleteTarget by remember { mutableStateOf<RemoteEndpoint?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("网络位置（主面板）") },
                navigationIcon = {
                    IconButton(onClick = { RemoteManagerHolder.visible.value = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { editing = null; showEditor = true }) {
                        Icon(Icons.Default.Add, contentDescription = "添加网络位置")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "把 SMB / SFTP / FTP / WebDAV 作为虚拟目录接入主文件面板，可像本地文件夹一样浏览、复制、重命名。密码只在本次运行中保存。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
            if (endpoints.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("还没有网络位置，点右上角 + 添加", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(endpoints, key = { it.id }) { ep ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { connectTarget = ep }
                                .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Cloud, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ep.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${ep.protocol.label} · ${ep.address}" +
                                        if (ep.share.isNotBlank()) " · ${ep.share}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            IconButton(onClick = { editing = ep; showEditor = true }) {
                                Icon(Icons.Default.Edit, contentDescription = "编辑")
                            }
                            IconButton(onClick = { deleteTarget = ep }) {
                                Icon(Icons.Default.Close, contentDescription = "删除")
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    // ================== 添加 / 编辑 ==================
    if (showEditor) {
        RemoteEndpointEditor(
            initial = editing,
            onDismiss = { showEditor = false },
            onSave = { name, protocol, host, port, user, password, share, keyPath, keyPass ->
                val ep = RemoteEndpoint(
                    id = editing?.id ?: newRemoteEndpointId(),
                    name = name,
                    protocol = protocol,
                    host = host,
                    port = port,
                    user = user,
                    share = share,
                    keyPath = keyPath
                )
                vm.saveRemoteEndpoint(ep, password, keyPass)
                showEditor = false
            }
        )
    }

    // ================== 连接（输入密码） ==================
    connectTarget?.let { ep ->
        var password by remember(ep.id) { mutableStateOf(RemoteEndpointStore.passwordOf(ep.id)) }
        val usingKey = ep.protocol == RemoteProtocol.SFTP && ep.keyPath.isNotBlank()
        AlertDialog(
            onDismissRequest = { connectTarget = null },
            title = { Text("连接 ${ep.name}") },
            text = {
                Column {
                    Text("${ep.protocol.label} · ${ep.address}" +
                        if (ep.share.isNotBlank()) " · ${ep.share}" else "",
                        style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                    if (ep.protocol == RemoteProtocol.WEBDAV) {
                        Text("WebDAV 地址：${ep.host}", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(if (usingKey) "私钥口令（可留空）" else "密码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        vm.connectRemoteEndpoint(
                            ep,
                            if (usingKey) "" else password,
                            if (usingKey) password else "",
                            isLeft = true
                        )
                        connectTarget = null
                    }) { Text("打开到左侧") }
                    TextButton(onClick = {
                        vm.connectRemoteEndpoint(
                            ep,
                            if (usingKey) "" else password,
                            if (usingKey) password else "",
                            isLeft = false
                        )
                        connectTarget = null
                    }) { Text("打开到右侧") }
                }
            },
            dismissButton = {
                TextButton(onClick = { connectTarget = null }) { Text("取消") }
            }
        )
    }

    // ================== 删除确认 ==================
    deleteTarget?.let { ep ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除网络位置") },
            text = { Text("确定删除「${ep.name}」吗？只会删除保存的连接配置，不会影响远端文件。") },
            confirmButton = {
                TextButton(onClick = {
                    vm.removeRemoteEndpoint(ep.id)
                    deleteTarget = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            }
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun RemoteEndpointEditor(
    initial: RemoteEndpoint?,
    onDismiss: () -> Unit,
    onSave: (name: String, protocol: RemoteProtocol, host: String, port: Int, user: String,
             password: String, share: String, keyPath: String, keyPass: String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var protocol by remember { mutableStateOf(initial?.protocol ?: RemoteProtocol.SFTP) }
    var host by remember { mutableStateOf(initial?.host ?: "") }
    var port by remember { mutableStateOf(initial?.port?.takeIf { it > 0 }?.toString() ?: "") }
    var user by remember { mutableStateOf(initial?.user ?: "") }
    var password by remember { mutableStateOf("") }
    var share by remember { mutableStateOf(initial?.share ?: "") }
    var keyPath by remember { mutableStateOf(initial?.keyPath ?: "") }
    var keyPass by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "添加网络位置" else "编辑网络位置") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it },
                    label = { Text("显示名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    RemoteProtocol.values().forEach { p ->
                        FilterChip(
                            selected = protocol == p,
                            onClick = { protocol = p },
                            label = { Text(p.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text(if (protocol == RemoteProtocol.WEBDAV) "WebDAV 地址（含 http://）" else "主机地址") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (protocol != RemoteProtocol.WEBDAV) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = port, onValueChange = { port = it.filter(Char::isDigit) },
                        label = { Text("端口（可留空，默认 22/21/445）") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = user, onValueChange = { user = it },
                    label = { Text("用户名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text("密码（不保存，仅本次使用）") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (protocol == RemoteProtocol.SMB) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = share, onValueChange = { share = it },
                        label = { Text("共享名（如 D$、public）") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                }
                if (protocol == RemoteProtocol.SFTP) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = keyPath, onValueChange = { keyPath = it },
                        label = { Text("私钥文件路径（可选）") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    if (keyPath.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = keyPass, onValueChange = { keyPass = it },
                            label = { Text("私钥口令（可留空）") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && host.isNotBlank(),
                onClick = {
                    onSave(
                        name.trim(), protocol, host.trim(), port.toIntOrNull() ?: 0,
                        user.trim(), password, share.trim(), keyPath.trim(), keyPass
                    )
                }
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
