@file:Suppress("DEPRECATION")
package com.ertyu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ertyu.model.SmaliEditHolder

@Composable
fun SmaliEditDialog(vm: MainViewModel) {
    val state by SmaliEditHolder.state.collectAsState()
    if (!state.visible) return

    AlertDialog(
        onDismissRequest = { if (!state.busy) vm.closeSmaliEditor() },
        title = { Text("编辑 smali：${state.className.substringAfterLast('/')}", maxLines = 1) },
        text = {
            Column {
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                state.message.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error)
                }
                val smaliFieldState = rememberSyncedTextField(state.current) { vm.updateSmaliText(it) }
                androidx.compose.foundation.text.BasicTextField(
                    state = smaliFieldState,
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .verticalScroll(rememberScrollState()),
                    enabled = !state.busy
                )
            }
        },
        confirmButton = {
            if (!state.busy) {
                TextButton(onClick = { vm.saveSmaliToApk() }) { Text("汇编并保存") }
            }
        },
        dismissButton = {
            if (!state.busy) TextButton(onClick = { vm.closeSmaliEditor() }) { Text("取消") }
        }
    )
}
