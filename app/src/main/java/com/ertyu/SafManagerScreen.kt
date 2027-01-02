package com.ertyu

import com.ertyu.TopAppBar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ertyu.engine.SafRootStore
import com.ertyu.model.SafManagerHolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafManagerScreen(vm: MainViewModel) {
    val context = LocalContext.current
    var roots by remember { mutableStateOf(SafRootStore.all(context)) }
    // 每次进入或重启后刷新（权限可能被系统撤销）
    LaunchedEffect(Unit) { roots = SafRootStore.all(context) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SAF 授权目录") },
                navigationIcon = {
                    IconButton(onClick = { SafManagerHolder.visible.value = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { vm.requestSafDirectory(true) }) {
                        Icon(Icons.Default.Add, contentDescription = "添加目录")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "授权其他支持 SAF 的目录（如 Termux Home、其他 App 的私有目录），授权后可在此直接访问，无需每次重选。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
            if (roots.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("还没有授权目录，点右上角 + 添加", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(roots, key = { it.uri.toString() }) { root ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable {
                                    SafManagerHolder.visible.value = false
                                    vm.openDirectory(true, root.uri)
                                }
                                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(root.name, style = MaterialTheme.typography.bodyMedium)
                                Text(root.uri.toString(), style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            IconButton(onClick = {
                                SafRootStore.remove(context, root.uri)
                                roots = SafRootStore.all(context)
                                vm.showToast("已移除授权：${root.name}")
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "移除授权")
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
