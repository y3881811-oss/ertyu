package com.ertyu

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.MhtmlExtractor
import com.ertyu.engine.OpenWithHelper
import com.ertyu.engine.TextFileDetector
import com.ertyu.model.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 网页文件（HTML / MHTML）交给浏览器打开，不再当文本整读导致 OOM */
fun MainViewModel.openWebPage(item: FileItem) {
    val ctx = getApplication<Application>()
    val file = File(item.path)
    if (item.uri.scheme != "file" || !file.isFile) {
        showToast("网页文件需要先在本地打开")
        return
    }
    val kind = TextFileDetector.webKind(file) ?: "html"
    if (kind == "mhtml") {
        showToast("正在提取网页…")
        viewModelScope.launch {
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
                openHtmlFile(ctx, extracted)
            } else {
                showToast("无法提取网页内容，尝试用其他应用打开")
                tryDirectView(ctx, file, "multipart/related")
            }
        }
        return
    }
    openHtmlFile(ctx, file)
}

private fun openHtmlFile(ctx: Application, file: File) {
    try {
        val uri = OpenWithHelper.uriFor(ctx, file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/html")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val handlers = try {
            ctx.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                .filterNot { it.activityInfo.packageName == ctx.packageName }
        } catch (_: Exception) {
            emptyList()
        }
        if (handlers.isEmpty()) {
            tryDirectView(ctx, file, "text/html")
        } else {
            ctx.startActivity(intent)
        }
    } catch (_: Exception) {
        tryDirectView(ctx, file, "text/html")
    }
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
