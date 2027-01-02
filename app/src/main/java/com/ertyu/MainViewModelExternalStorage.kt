package com.ertyu

/** 打开 / 关闭外接存储（USB OTG / SD 卡）页面 */
fun MainViewModel.openExternalStorage() {
    com.ertyu.model.ExternalStorageHolder.visible.value = true
}

fun MainViewModel.closeExternalStorage() {
    com.ertyu.model.ExternalStorageHolder.visible.value = false
}
