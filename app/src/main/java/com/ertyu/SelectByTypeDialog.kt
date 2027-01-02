package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.model.SelectByTypeHolder

@Composable
fun SelectByTypeDialog(vm: MainViewModel) {
    val state by SelectByTypeHolder.state.collectAsState()
    if (!state.visible) return

    AlertDialog(
        onDismissRequest = { vm.closeSelectByType() },
        title = { Text("按类型选择") },
        text = {
            if (state.types.isEmpty()) {
                Text("当前目录没有文件", style = MaterialTheme.typography.bodySmall)
            } else {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(state.types, key = { it.ext }) { t ->
                        TextButton(
                            onClick = { vm.confirmSelectByType(t.ext) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(".${t.ext}", modifier = Modifier.weight(1f))
                            Text("${t.count} 个", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closeSelectByType() }) { Text("取消") } }
    )
}
