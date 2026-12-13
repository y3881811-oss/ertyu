package com.ertyu.engine

/**
 * Office / OFD 文档预览支持（独立新文件）。
 * 这些类型不在内嵌编辑器/图片/PDF 支持范围内，统一交给系统里已安装的
 * WPS / Office / OFD 阅读器打开（复用 OpenWithHelper 的「用其他应用打开」通道）。
 */
object OfficeDocExts {
    /** 需要交给外部阅读器的文档后缀 */
    val EXTS = setOf(
        "doc", "docx", "xls", "xlsx", "ppt", "pptx", "ofd",
        "odt", "ods", "odp", "rtf"
    )

    fun isOfficeDoc(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in EXTS
}
