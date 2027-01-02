package com.ertyu

import com.ertyu.TextButton

import com.ertyu.Button

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.engine.ColorLabelStore
import com.ertyu.model.ColorPickerHolder

@Composable
fun ColorLabelDialog(vm: MainViewModel) {
    val items by ColorPickerHolder.items.collectAsState()
    if (items.isEmpty()) return

    AlertDialog(
        onDismissRequest = { ColorPickerHolder.items.value = emptyList() },
        title = { Text("颜色标签（${items.size} 项）") },
        text = {
            Column {
                ColorLabelStore.COLORS.forEach { (name, color) ->
                    Button(
                        onClick = {
                            val list = items
                            ColorPickerHolder.items.value = emptyList()
                            vm.setColorLabel(list, name)
                        },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = color)
                    ) { Text(name) }
                }
                TextButton(
                    onClick = {
                        val list = items
                        ColorPickerHolder.items.value = emptyList()
                        vm.setColorLabel(list, null)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("清除标签") }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = { ColorPickerHolder.items.value = emptyList() }) { Text("关闭") }
        }
    )
}
