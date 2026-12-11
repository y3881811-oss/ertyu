package com.ertyu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ertyu.model.TimeEditHolder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TimeEditDialog(vm: MainViewModel) {
    val item by TimeEditHolder.target.collectAsState()
    val modified by TimeEditHolder.modified.collectAsState()
    val targetItem = item ?: return
    var text by remember(targetItem.path) { mutableStateOf("") }

    LaunchedEffect(modified) {
        if (modified > 0) {
            text = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(modified))
        }
    }

    AlertDialog(
        onDismissRequest = { vm.closeTimeStampEditor() },
        title = { Text("修改时间戳") },
        text = {
            Column {
                Text(targetItem.name, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("修改时间（yyyy-MM-dd HH:mm:ss）") },
                    singleLine = true
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "格式不对时不会修改。只改修改时间，访问时间保持。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                try {
                    val ms = fmt.parse(text)?.time
                    if (ms != null) vm.applyTimeStamp(ms) else vm.showToast("时间格式不对")
                } catch (_: Exception) {
                    vm.showToast("时间格式不对")
                }
            }) { Text("应用") }
        },
        dismissButton = {
            TextButton(onClick = { vm.closeTimeStampEditor() }) { Text("取消") }
        }
    )
}
