package com.ertyu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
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
import com.ertyu.model.DeobfHolder

@Composable
fun DeobfDialog(vm: MainViewModel) {
    val state by DeobfHolder.state.collectAsState()
    if (!state.visible) return
    var mapping by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!state.busy) vm.closeDeobf() },
        title = { Text("反 R8 混淆") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("① 导入 R8 mapping.txt（有它才能 100% 还原原名）", style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(
                    value = mapping, onValueChange = { mapping = it },
                    label = { Text("粘贴或输入 mapping 内容") },
                    modifier = Modifier.fillMaxWidth().height(140.dp),
                    enabled = !state.busy
                )
                TextButton(onClick = { vm.loadMapping(mapping) }, enabled = mapping.isNotBlank() && !state.busy) {
                    Text("解析 mapping（${state.mappingLines} 条）")
                }
                TextButton(onClick = { vm.applyMappingToApk() }, enabled = state.mappings.isNotEmpty() && !state.busy) {
                    Text("应用映射到当前 DEX")
                }
                Spacer(Modifier.height(8.dp))
                Text("② 无 mapping 时的辅助分析", style = MaterialTheme.typography.labelMedium)
                TextButton(onClick = { vm.generateDeobfSuggestions() }, enabled = !state.busy) {
                    Text("生成重命名建议 / 扫描空壳类")
                }
                TextButton(onClick = { vm.removeJunkClasses() }, enabled = state.junkClasses.isNotEmpty() && !state.busy) {
                    Text("删除 ${state.junkClasses.size} 个空壳类")
                }
                if (state.suggestions.isNotEmpty()) {
                    Text("建议：${state.suggestions.take(5).joinToString { "${it.first.substringAfterLast('/')}→${it.second}" }}",
                        style = MaterialTheme.typography.labelSmall)
                }
                state.message.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("⚠️ 修改后需重新签名；无 mapping 时无法还原原始名字（R8 不可逆）。",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton(onClick = { vm.closeDeobf() }) { Text("关闭") } }
    )
}
