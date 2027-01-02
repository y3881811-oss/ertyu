package com.ertyu

import com.ertyu.TextButton

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.ertyu.model.QuickPreviewHolder

@Composable
fun QuickPreviewDialog(vm: MainViewModel) {
    val state by QuickPreviewHolder.state.collectAsState()
    if (!state.visible) return

    AlertDialog(
        onDismissRequest = { vm.closeQuickPreview() },
        title = { Text(state.title, maxLines = 1) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val img = state.imagePath
                if (img != null) {
                    val bmp = android.graphics.BitmapFactory.decodeFile(img)
                    if (bmp != null) {
                        Image(bmp.asImageBitmap(), contentDescription = state.title,
                            modifier = Modifier.fillMaxWidth())
                    } else {
                        Text("无法预览图片")
                    }
                } else {
                    state.lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall,
                        softWrap = false, maxLines = 1, modifier = Modifier.fillMaxWidth()) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closeQuickPreview() }) { Text("关闭") } }
    )
}
