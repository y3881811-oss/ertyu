package com.ertyu

import com.ertyu.TopAppBar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.ertyu.engine.PdfRendererEngine
import com.ertyu.model.PdfHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(vm: MainViewModel) {
    val state by PdfHolder.state.collectAsState()
    var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var width by remember { mutableStateOf(0) }

    BackHandler { vm.closePdf() }

    LaunchedEffect(state.path, state.pageIndex, width) {
        if (state.path.isBlank() || width <= 0) return@LaunchedEffect
        val bmp = withContext(Dispatchers.IO) {
            PdfRendererEngine.render(java.io.File(state.path), state.pageIndex, width)
        }
        bitmap = bmp
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.name, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = { vm.closePdf() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                IconButton(onClick = { vm.setPdfPage(state.pageIndex - 1) },
                    enabled = state.pageIndex > 0) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一页")
                }
                Text("${state.pageIndex + 1} / ${state.pageCount}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp))
                IconButton(onClick = { vm.setPdfPage(state.pageIndex + 1) },
                    enabled = state.pageIndex < state.pageCount - 1) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一页")
                }
            }
        }
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding)
                .onSizeChanged { width = it.width },
            contentAlignment = Alignment.Center
        ) {
            when {
                state.loading || (bitmap == null && state.pageCount > 0) -> CircularProgressIndicator()
                bitmap != null -> bitmap?.let { bmp -> Image(
                    bmp.asImageBitmap(),
                    contentDescription = "PDF 第 ${state.pageIndex + 1} 页",
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.FillWidth
                ) }
                else -> Text("无法预览这个 PDF", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
