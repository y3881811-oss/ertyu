package com.ertyu

import com.ertyu.model.RecentFilesHolder

fun MainViewModel.openRecentFiles() {
    RecentFilesHolder.visible.value = true
}

fun MainViewModel.closeRecentFiles() {
    RecentFilesHolder.visible.value = false
}
