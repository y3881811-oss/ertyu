package com.ertyu

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageViewerScreen(vm: MainViewModel) {
    val state by vm.imageViewer.collectAsState()

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    // 读取图片
    remember(state.uri) {
        state.uri?.path?.let { path ->
            Thread {
                val bmp = BitmapFactory.decodeFile(path)
                bitmap = bmp
            }.start()
        }
        true
    }

    ExifDialog(vm)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.fileName, maxLines = 1) },
                actions = {
                    var showTransformMenu by remember { mutableStateOf(false) }
                    IconButton(onClick = { showTransformMenu = true }) {
                        Icon(Icons.Default.Transform, contentDescription = "旋转/翻转")
                    }
                    androidx.compose.material3.DropdownMenu(
                        expanded = showTransformMenu,
                        onDismissRequest = { showTransformMenu = false }
                    ) {
                        state.uri?.path?.let { p ->
                            val item = com.ertyu.model.FileItem(
                                name = state.fileName, uriString = p,
                                uri = android.net.Uri.fromFile(java.io.File(p)),
                                isDirectory = false, path = p
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { androidx.compose.material3.Text("移入隐私空间") },
                                onClick = {
                                    showTransformMenu = false
                                    vm.moveImageToVault(p, state.fileName)
                                }
                            )
                            HorizontalDivider()
                            listOf(
                                "向右旋转 90°" to com.ertyu.engine.ImageTransformEngine.Op.ROTATE_90,
                                "向左旋转 90°" to com.ertyu.engine.ImageTransformEngine.Op.ROTATE_270,
                                "水平翻转" to com.ertyu.engine.ImageTransformEngine.Op.FLIP_H,
                                "垂直翻转" to com.ertyu.engine.ImageTransformEngine.Op.FLIP_V
                            ).forEach { (label, op) ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { androidx.compose.material3.Text(label) },
                                    onClick = {
                                        showTransformMenu = false
                                        vm.transformImage(item, op)
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = {
                        state.uri?.path?.let { p ->
                            vm.openExif(com.ertyu.model.FileItem(
                                name = state.fileName,
                                uriString = p,
                                uri = android.net.Uri.fromFile(java.io.File(p)),
                                isDirectory = false,
                                path = p
                            ))
                        }
                    }) { Icon(Icons.Default.Info, contentDescription = "图片信息") }
                },
                navigationIcon = {
                    IconButton(onClick = { vm.closeImageViewer() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (bmp == null) {
                Text("加载中…")
            } else {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = state.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(0.5f, 10f)
                                offsetX += pan.x
                                offsetY += pan.y
                            }
                        }
                )
            }
        }
    }
}