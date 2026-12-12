@file:Suppress("DEPRECATION")
package com.ertyu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DexViewerScreen(vm: MainViewModel) {
    val state by ApkToolsState.dexViewerState.collectAsState()
    var dexListMenu by remember { mutableStateOf(false) }

    // 如果选了类，显示 smali 内容
    if (state.selectedClass != null) {
        SmaliClassScreen(vm)
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(state.dexName, maxLines = 1)
                        Text(
                            "${state.filteredClasses.size} 个类",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { dexListMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "DEX 分析工具")
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = dexListMenu,
                            onDismissRequest = { dexListMenu = false }
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("DEX 统计") },
                                onClick = { dexListMenu = false; vm.openDexTool("stats") }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("字符串常量搜索") },
                                onClick = { dexListMenu = false; vm.openDexTool("strings") }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("方法交叉引用") },
                                onClick = { dexListMenu = false; vm.openDexTool("xref") }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("反 R8 混淆") },
                                onClick = { dexListMenu = false; vm.openDeobf() }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("导出类列表") },
                                onClick = { dexListMenu = false; vm.exportDexClassList() }
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { vm.closeDexViewer() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OutlinedTextField(
                value = state.filter,
                onValueChange = { vm.updateDexFilter(it) },
                placeholder = { Text("按类名过滤") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (state.filter.isNotEmpty()) {
                        IconButton(onClick = { vm.updateDexFilter("") }) {
                            Icon(Icons.Default.Close, null)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
            HorizontalDivider()

            when {
                state.isLoading -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
                state.error != null -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "错误: ${state.error}",
                        color = MaterialTheme.colorScheme.error
                    )
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(state.filteredClasses) { cls ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.showDexClassDetail(cls) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                cls,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmaliClassScreen(vm: MainViewModel) {
    val state by ApkToolsState.dexViewerState.collectAsState()
    var dexMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        state.selectedClass ?: "",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { vm.closeSmaliClass() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { vm.openDexSearch() }) {
                        Icon(Icons.Default.Search, contentDescription = "在 smali 中搜索")
                    }
                    Box {
                        IconButton(onClick = { dexMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "smali 工具")
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = dexMenu,
                            onDismissRequest = { dexMenu = false }
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("编辑 smali 并写回 APK") },
                                onClick = {
                                    dexMenu = false
                                    val s = ApkToolsState.dexViewerState.value
                                    vm.openSmaliEditor(s.selectedClass.orEmpty(), s.smaliContent)
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("复制 smali 到剪贴板") },
                                onClick = { dexMenu = false; vm.copySmaliToClipboard() }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("导出这个 .smali 文件") },
                                onClick = { dexMenu = false; vm.exportSmaliClass() }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("导出全部 smali") },
                                onClick = { dexMenu = false; vm.exportAllSmali() }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                state.isLoadingSmali -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "反编译中，首次可能较慢…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                state.smaliContent.isNotEmpty() -> {
                    val scroll = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scroll)
                            .padding(12.dp)
                    ) {
                        DexSearchBar(vm)
                        val smaliFieldState = androidx.compose.foundation.text.input.rememberTextFieldState(state.smaliContent)
                        androidx.compose.runtime.LaunchedEffect(state.smaliContent) {
                            if (smaliFieldState.text.toString() != state.smaliContent) {
                                smaliFieldState.edit { replace(0, length, state.smaliContent) }
                            }
                        }
                        androidx.compose.foundation.text.BasicTextField(
                            state = smaliFieldState,
                            readOnly = true,
                            textStyle = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(
                                MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                state.error != null -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "错误: ${state.error}",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun DexSearchBar(vm: MainViewModel) {
    val search by com.ertyu.model.DexSearchHolder.state.collectAsState()
    if (!search.visible) return
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = search.query,
            onValueChange = { vm.updateDexSearchQuery(it) },
            placeholder = { Text("在 smali 中搜索") },
            singleLine = true,
            modifier = Modifier.weight(1f),
            trailingIcon = {
                if (search.matches.isNotEmpty()) {
                    IconButton(onClick = { vm.nextDexSearchMatch() }) {
                        Text("${search.current + 1}/${search.matches.size}")
                    }
                } else {
                    IconButton(onClick = { vm.closeDexSearch() }) {
                        Icon(Icons.Default.Close, contentDescription = "关闭搜索")
                    }
                }
            }
        )
    }
}
