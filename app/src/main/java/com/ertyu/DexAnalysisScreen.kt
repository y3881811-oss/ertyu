package com.ertyu

import com.ertyu.TopAppBar

import com.ertyu.TextButton

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ertyu.model.DexAnalysisHolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DexAnalysisScreen(vm: MainViewModel) {
    val state by DexAnalysisHolder.state.collectAsState()
    var query by remember { mutableStateOf(state.query) }
    BackHandler { vm.closeDexTool() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            when (state.tool) {
                                "stats" -> "DEX 统计"
                                "class" -> "类详情"
                                "strings" -> "字符串常量搜索"
                                "xref" -> "方法交叉引用"
                                "hierarchy" -> "继承关系"
                                else -> "DEX 分析"
                            }
                        )
                        if (state.dexFiles.size > 1) {
                            Row(Modifier.horizontalScroll(rememberScrollState())) {
                                state.dexFiles.forEach { dex ->
                                    FilterChip(
                                        selected = dex == state.dexName,
                                        onClick = { vm.setDexToolDex(dex) },
                                        label = { Text(dex, maxLines = 1) },
                                        modifier = Modifier.padding(end = 4.dp)
                                    )
                                }
                            }
                        } else if (state.dexFiles.size == 1) {
                            Text(state.dexFiles[0], style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { vm.closeDexTool() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            }

            when (state.tool) {
                "stats" -> StatsPanel(state)
                "class" -> ClassPanel(state, vm)
                "strings" -> {
                    SearchBar(query, { query = it }, "搜索字符串常量…") { vm.runDexStringSearch(it) }
                    StringHits(state, vm)
                }
                "xref" -> {
                    SearchBar(query, { query = it }, "搜索方法名…") { vm.runDexXref(it) }
                    XrefHits(state, vm)
                }
                "hierarchy" -> HierarchyPanel(state, vm)
            }
        }
    }
}

@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, placeholder: String, onSearch: (String) -> Unit) {
    OutlinedTextField(
        value = query, onValueChange = onQuery,
        placeholder = { Text(placeholder) }, singleLine = true,
        trailingIcon = { TextButton(onClick = { onSearch(query) }) { Text("搜索") } },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun StatsPanel(state: com.ertyu.model.DexAnalysisState) {
    val s = state.stats
    if (s == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("正在统计…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.padding(16.dp)) {
                Text("DEX：${s.dexName}", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                listOf(
                    "类数量" to s.classes.toString(),
                    "方法数量" to s.methods.toString(),
                    "字段数量" to s.fields.toString(),
                    "字符串常量" to s.strings.toString(),
                    "APK 大小" to com.ertyu.engine.ItemSizeEngine.format(s.fileSize)
                ).forEach { (k, v) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(k, Modifier.weight(1f))
                        Text(v, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassPanel(state: com.ertyu.model.DexAnalysisState, vm: MainViewModel) {
    val d = state.detail
    if (d == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("从类列表点进来看方法/字段", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.padding(12.dp)) {
                Text(d.type, style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace)
                Text("父类：${d.superClass ?: "无"}", style = MaterialTheme.typography.labelSmall)
                Text("接口：${d.interfaces.joinToString()}", style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = { vm.runDexHierarchy(d.type) }) { Text("查看继承关系") }
                TextButton(onClick = { vm.openSmaliClass(d.type) }) { Text("反编译 smali") }
                TextButton(onClick = { vm.openSmaliFromAnalysis(d.type) }) { Text("编辑 smali（分析页）") }
                Spacer(Modifier.height(6.dp))
                Text("字段（${d.fields.size}）", style = MaterialTheme.typography.titleSmall)
            }
        }
        items(d.fields) { Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall) }
        item { Spacer(Modifier.height(10.dp)); Text("方法（${d.methods.size}）", style = MaterialTheme.typography.titleSmall) }
        items(d.methods) { Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall) }
    }
}

@Composable
private fun StringHits(state: com.ertyu.model.DexAnalysisState, vm: MainViewModel) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(state.stringHits) { h ->
            Column(Modifier.fillMaxWidth().clickable { h.owners.firstOrNull()?.let { vm.showDexClassDetail(it) } }
                .padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(h.value, maxLines = 2, overflow = TextOverflow.Ellipsis, fontFamily = FontFamily.Monospace)
                Text("引用：${h.owners.joinToString()}", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun XrefHits(state: com.ertyu.model.DexAnalysisState, vm: MainViewModel) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(state.xrefHits) { h ->
            Column(Modifier.fillMaxWidth().clickable { vm.showDexClassDetail(h.className) }
                .padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(h.className, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(h.methodSignature, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun HierarchyPanel(state: com.ertyu.model.DexAnalysisState, vm: MainViewModel) {
    val h = state.hierarchy
    if (h == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("从类详情点「查看继承关系」", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item { Section("父类 / 接口", h.first, vm) }
        item { Section("子类", h.second, vm) }
        item { Section("兄弟类", h.third, vm) }
    }
}

@Composable
private fun Section(title: String, items: List<String>, vm: MainViewModel) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        items.forEach {
            Text(it, Modifier.clickable { vm.showDexClassDetail(it) },
                fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (items.isEmpty()) Text("（无）", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
