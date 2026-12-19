package com.ertyu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.engine.FileTemplateStore
import com.ertyu.model.FileTemplateHolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileTemplateDialog(vm: MainViewModel) {
    val state by FileTemplateHolder.state.collectAsState()
    if (!state.visible) return

    AlertDialog(
        onDismissRequest = { vm.closeFileTemplate() },
        title = { Text("按模板新建文件") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = state.fileName,
                    onValueChange = { vm.updateFileTemplateName(it) },
                    label = { Text("文件名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text("选择模板", style = MaterialTheme.typography.labelMedium)
                FileTemplateStore.templates.forEachIndexed { i, tpl ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = state.selected == i, onClick = { vm.selectFileTemplate(i) })
                        Column {
                            Text(tpl.name, style = MaterialTheme.typography.bodyMedium)
                            Text(tpl.fileName, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.createFileFromTemplate() }, enabled = state.fileName.isNotBlank()) {
                Text("创建")
            }
        },
        dismissButton = { TextButton(onClick = { vm.closeFileTemplate() }) { Text("取消") } }
    )
}
