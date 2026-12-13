package com.ertyu.model

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow

data class QrCodeState(
    val visible: Boolean = false,
    val inputText: String = "",
    val mode: Int = 0,               // 0 = 生成，1 = 扫描结果
    val bitmap: Bitmap? = null,
    val scanResult: String = "",
    val message: String? = null,
    val busy: Boolean = false
)

/** 二维码工具状态（独立新文件） */
object QrCodeHolder {
    val state = MutableStateFlow(QrCodeState())
}
