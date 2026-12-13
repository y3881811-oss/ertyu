package com.ertyu

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.QrCodeEngine
import com.ertyu.model.QrCodeHolder
import com.ertyu.model.QrCodeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 二维码工具的 ViewModel 扩展（独立新文件，不改旧代码） */

fun MainViewModel.openQrCode() {
    QrCodeHolder.state.value = QrCodeState(visible = true)
}

fun MainViewModel.closeQrCode() {
    QrCodeHolder.state.value = QrCodeState()
}

fun MainViewModel.updateQrInput(text: String) {
    QrCodeHolder.state.update { it.copy(inputText = text, message = null) }
}

fun MainViewModel.generateQrCode() {
    val text = QrCodeHolder.state.value.inputText
    viewModelScope.launch {
        QrCodeHolder.state.update { it.copy(busy = true, mode = 0, message = null) }
        val r = withContext(Dispatchers.Default) { QrCodeEngine.generate(text) }
        QrCodeHolder.state.update {
            it.copy(busy = false, bitmap = r.bitmap, message = r.error)
        }
    }
}

fun MainViewModel.setQrScanResult(text: String) {
    QrCodeHolder.state.update {
        it.copy(visible = true, mode = 1, scanResult = text, message = null, busy = false)
    }
}

fun MainViewModel.setQrMessage(msg: String) {
    QrCodeHolder.state.update { it.copy(message = msg, busy = false) }
}

/** 从相册选中的图片 URI 解析二维码 */
fun MainViewModel.decodeQrFromUri(context: Context, uri: Uri) {
    viewModelScope.launch {
        QrCodeHolder.state.update { it.copy(busy = true, message = null) }
        val text = withContext(Dispatchers.IO) {
            try {
                val bmp = android.graphics.ImageDecoder.decodeBitmap(
                    android.graphics.ImageDecoder.Source.createSource(context.contentResolver, uri)
                )
                QrCodeEngine.decode(bmp)
            } catch (_: Exception) {
                null
            }
        }
        if (text.isNullOrBlank()) {
            QrCodeHolder.state.update { it.copy(busy = false, message = "图片里没有识别到二维码") }
        } else {
            setQrScanResult(text)
        }
    }
}

/** 保存当前二维码为 PNG 到 Download/DSH-Go */
fun MainViewModel.saveQrToGallery(context: Context) {
    val bmp = QrCodeHolder.state.value.bitmap ?: return
    viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            try {
                val dir = java.io.File(
                    android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_DOWNLOADS
                    ), "DSH-Go"
                )
                dir.mkdirs()
                val f = java.io.File(dir, "qr_${System.currentTimeMillis()}.png")
                java.io.FileOutputStream(f).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                android.media.MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), null, null)
                f.absolutePath
            } catch (_: Exception) {
                null
            }
        }
        QrCodeHolder.state.update {
            it.copy(message = if (ok != null) "已保存到 Download/DSH-Go" else "保存失败")
        }
    }
}

fun MainViewModel.copyQrText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText("二维码内容", text))
    showToast("已复制")
}

fun MainViewModel.openQrLink(context: Context, text: String) {
    val url = if (text.startsWith("http://") || text.startsWith("https://")) text else "https://$text"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        showToast("没有可打开链接的应用")
    }
}
