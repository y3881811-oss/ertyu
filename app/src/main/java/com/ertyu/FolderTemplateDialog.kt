package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.engine.FolderTemplateStore
import com.ertyu.model.FolderTemplateHolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderTemplateDialog(vm: MainViewModel) {
    val state by FolderTemplateHolder.state.collectAsState()
    if (!state.visible) return
    val templates by FolderTemplateStore.templates.collectAsState()
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { vm.closeFolderTemplate() },
        title = { Text("按模板新建文件夹") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it },
                    label = { Text("主文件夹名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Text("选择模板", style = MaterialTheme.typography.labelMedium)
                templates.forEachIndexed { i, tpl ->
                    SelectableItem(
                        selected = state.selectedTemplate == i,
                        onClick = { vm.selectFolderTemplate(i) },
                        label = tpl.name,
                        detail = tpl.children.joinToString("、"),
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.createFromTemplate(name) }, enabled = name.isNotBlank()) { Text("创建") }
        },
        dismissButton = { TextButton(onClick = { vm.closeFolderTemplate() }) { Text("取消") } }
    )
}

@Composable
private fun SelectableItem(
    selected: Boolean, onClick: () -> Unit, label: String, detail: String, modifier: Modifier
) {
    Row(
        modifier.fillMaxWidth().padding(8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
