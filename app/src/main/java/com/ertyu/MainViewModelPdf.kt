package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.PdfRendererEngine
import com.ertyu.model.FileItem
import com.ertyu.model.PdfHolder
import com.ertyu.model.PdfState
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openPdf(item: FileItem) {
    val f = File(item.path)
    PdfHolder.state.value = PdfState(visible = true, path = f.absolutePath, name = item.name, loading = true)
    viewModelScope.launch {
        val count = PdfRendererEngine.pageCount(f)
        PdfHolder.state.update { it.copy(pageCount = count, loading = false) }
        if (count == 0) showToast("无法打开这个 PDF")
    }
}

fun MainViewModel.closePdf() {
    PdfHolder.state.value = PdfState()
}

fun MainViewModel.setPdfPage(index: Int) {
    val st = PdfHolder.state.value
    if (index !in 0 until st.pageCount) return
    PdfHolder.state.update { it.copy(pageIndex = index) }
}
