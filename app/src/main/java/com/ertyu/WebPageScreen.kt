@file:Suppress("DEPRECATION")
package com.ertyu

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import com.ertyu.model.WebPageHolder
import java.io.File

/**
 * 内置网页浏览（系统 WebView）。
 * HTML 用 WebView 看；要改源码点右上角「编辑」走文本编辑器（小数 Compose 编辑器 / 大数 sora 编辑器）。
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebPageScreen(vm: MainViewModel) {
    val state by WebPageHolder.state.collectAsState()
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageTitle by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var loadedKey by remember { mutableStateOf(-1) }

    BackHandler {
        val wv = webView
        if (wv != null && wv.canGoBack()) wv.goBack() else vm.closeWebPage()
    }

    LaunchedEffect(state.reloadKey, state.htmlPath, webView) {
        val wv = webView ?: return@LaunchedEffect
        val path = state.htmlPath
        if (path.isBlank()) return@LaunchedEffect
        if (loadedKey == state.reloadKey) return@LaunchedEffect
        loadedKey = state.reloadKey
        loading = true
        try {
            wv.loadUrl(Uri.fromFile(File(path)).toString())
        } catch (_: Exception) {
            loading = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try { webView?.destroy() } catch (_: Exception) {}
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        pageTitle.ifBlank { state.title.ifBlank { "网页浏览" } },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { vm.closeWebPage() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (state.canEdit) {
                        IconButton(onClick = { vm.editWebPage() }) {
                            Icon(Icons.Default.Edit, contentDescription = "编辑网页源码")
                        }
                    }
                    IconButton(onClick = { vm.reloadWebPage() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新")
                    }
                    IconButton(onClick = { vm.openWebPageExternally() }) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = "用浏览器打开")
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (state.htmlPath.isBlank()) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = true
                            settings.allowFileAccessFromFileURLs = true
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    loading = true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    loading = false
                                    view?.title?.takeIf { it.isNotBlank() }?.let { pageTitle = it }
                                }
                            }
                            webView = this
                        }
                    }
                )
                if (loading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
                }
            }
        }
    }
}
