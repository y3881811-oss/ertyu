package com.ertyu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ertyu.model.FileItem
import kotlinx.coroutines.flow.MutableStateFlow

object OpenWithHolder {
    val target = MutableStateFlow<FileItem?>(null)
}

@Composable
fun OpenWithDialog(vm: MainViewModel) {
    val item by OpenWithHolder.target.collectAsState()
    val targets by vm.openWithTargets.collectAsState()
    val targetItem = item ?: return
    if (targets.isEmpty()) return

    AlertDialog(
        onDismissRequest = { OpenWithHolder.target.value = null },
        title = { Text("用其他应用打开", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            LazyColumn {
                items(targets, key = { it.packageName + it.activity }) { t ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                OpenWithHolder.target.value = null
                                vm.launchOpenWith(targetItem, t)
                            }
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary)
                        Text(t.label, Modifier.padding(start = 12.dp),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { OpenWithHolder.target.value = null }) { Text("取消") }
        }
    )
}
