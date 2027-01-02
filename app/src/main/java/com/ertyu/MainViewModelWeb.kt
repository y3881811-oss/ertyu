package com.ertyu

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.MhtmlExtractor
import com.ertyu.engine.OpenWithHelper
import com.ertyu.engine.TextFileDetector
import com.ertyu.model.FileItem
import com.ertyu.model.WebPageHolder
import com.ertyu.model.WebPageState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 网页文件：用系统 WebView 在应用内浏览；编辑走文本编辑器
 * （≤2MB 用带高亮的 Compose 编辑器，2MB~24MB 用 sora 大文本编辑器）。
 */
fun MainViewModel.openWebPage(item: FileItem) {
    val file = File(item.path)
    if (item.uri.scheme != "file" || !file.isFile) {
        showToast("网页文件需要先在本地打开")
        return
    }
    val kind = TextFileDetector.webKind(file) ?: "html"
    if (kind == "mhtml") {
        // MHTML 不能直接喂给 WebView：先流式提取根 HTML 到缓存，再在 WebView 里看
        WebPageHolder.state.value = WebPageState(
            visible = true, title = item.name, sourcePath = item.path, loading = true
        )
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val extracted = withContext(Dispatchers.IO) {
                try {
                    val dir = File(ctx.cacheDir, "web_preview").apply { mkdirs() }
                    val out = File(dir, "page_${System.currentTimeMillis()}.html")
                    if (MhtmlExtractor.extractHtml(file, out) != null && out.length() > 0) out else null
                } catch (_: Throwable) {
                    null
                }
            }
            if (extracted != null) {
                WebPageHolder.state.update {
                    it.copy(
                        htmlPath = extracted.absolutePath,
                        isTemp = true,
                        loading = false,
                        canEdit = false,
                        reloadKey = it.reloadKey + 1
                    )
                }
            } else {
                WebPageHolder.state.value = WebPageState()
                showToast("无法提取网页内容，尝试用其他应用打开")
                tryDirectView(ctx, file, "multipart/related")
            }
        }
    } else {
        WebPageHolder.state.value = WebPageState(
            visible = true,
            title = item.name,
            sourcePath = item.path,
            htmlPath = item.path,
            canEdit = true
        )
    }
}

fun MainViewModel.closeWebPage() {
    val st = WebPageHolder.state.value
    if (st.isTemp && st.htmlPath.isNotBlank()) {
        try { File(st.htmlPath).delete() } catch (_: Exception) {}
    }
    WebPageHolder.state.value = WebPageState()
}

fun MainViewModel.reloadWebPage() {
    WebPageHolder.state.update { it.copy(reloadKey = it.reloadKey + 1) }
}

/** 编辑网页源码：交给文本编辑器（小文件 Compose 编辑器，大文件 sora 编辑器） */
fun MainViewModel.editWebPage() {
    val st = WebPageHolder.state.value
    if (!st.canEdit || st.sourcePath.isBlank()) {
        showToast("这个网页是临时提取的，不能直接编辑源码")
        return
    }
    val file = File(st.sourcePath)
    if (!file.isFile) {
        showToast("文件不存在")
        return
    }
    val uri = Uri.fromFile(file)
    openInEditor(
        FileItem(
            name = file.name,
            uriString = uri.toString(),
            uri = uri,
            isDirectory = false,
            path = file.absolutePath,
            size = file.length(),
            lastModified = file.lastModified()
        )
    )
}

/** 用系统浏览器或其他应用打开当前网页 */
fun MainViewModel.openWebPageExternally() {
    val path = WebPageHolder.state.value.htmlPath
    if (path.isBlank()) return
    tryDirectView(getApplication<Application>(), File(path), "text/html")
}

private fun tryDirectView(ctx: Application, file: File, mime: String) {
    try {
        val uri = OpenWithHelper.uriFor(ctx, file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    } catch (_: Exception) {
        try {
            val uri = OpenWithHelper.uriFor(ctx, file)
            val chooser = Intent.createChooser(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, "用其他应用打开网页")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(chooser)
        } catch (_: Exception) {
        }
    }
}
