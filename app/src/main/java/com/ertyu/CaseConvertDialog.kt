package com.ertyu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.ertyu.model.CaseConvertHolder

@Composable
fun CaseConvertDialog(vm: MainViewModel) {
    val items by CaseConvertHolder.request.collectAsState()
    val targets = items ?: return
    var mode by remember { mutableStateOf("lower") }

    AlertDialog(
        onDismissRequest = { CaseConvertHolder.request.value = null },
        title = { Text("文件名大小写转换（${targets.size} 项）") },
        text = {
            Column {
                androidx.compose.foundation.layout.Row {
                    listOf("lower" to "全小写", "upper" to "全大写", "capital" to "首字母大写").forEach { (v, label) ->
                        FilterChip(
                            selected = mode == v,
                            onClick = { mode = v },
                            label = { Text(label) },
                            modifier = androidx.compose.ui.Modifier.padding(end = 6.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("只改主文件名，扩展名保持小写不变。重名会跳过。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                CaseConvertHolder.request.value = null
                vm.applyCaseConvert(targets, mode)
            }) { Text("应用") }
        },
        dismissButton = {
            TextButton(onClick = { CaseConvertHolder.request.value = null }) { Text("取消") }
        }
    )
}
