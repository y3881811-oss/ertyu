package com.ertyu

/**
 * 新增的下载加速节点（独立文件，避免改动已有的 downloadProxies 定义）。
 * 用法：downloadProxies + extraDownloadProxies
 *
 * 已验证：前缀式拼接（域名 + 完整 GitHub 下载链接）可正常返回 APK，
 * Content-Type 为 application/vnd.android.package-archive。
 */
val extraDownloadProxies = listOf(
    "https://cors.isteed.cc/" to "高速节点 11 (cors.isteed.cc)",
    "https://pull.bhop.si/" to "高速节点 12 (bhop.si)",
    "https://gh.idayer.com/" to "高速节点 13 (idayer.com)"
)
