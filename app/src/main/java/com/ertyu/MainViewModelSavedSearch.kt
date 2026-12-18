package com.ertyu

import com.ertyu.engine.SavedSearchStore
import com.ertyu.model.SavedSearch
import kotlinx.coroutines.flow.MutableStateFlow

/** 智能文件夹（保存的搜索）界面状态 */
data class SavedSearchPromptState(
    val visible: Boolean = false,
    val editingName: String = ""
)

object SavedSearchPromptHolder {
    val state = MutableStateFlow(SavedSearchPromptState())
}

/** 请求保存当前搜索：弹输入框让用户命名 */
fun MainViewModel.requestSaveSearch() {
    val s = _searchState.value
    if (s.query.isBlank()) {
        showToast("请先输入搜索关键词")
        return
    }
    SavedSearchPromptHolder.state.value = SavedSearchPromptState(
        visible = true,
        editingName = s.query.take(24)
    )
}

fun MainViewModel.updateSavedSearchName(name: String) {
    SavedSearchPromptHolder.state.value = SavedSearchPromptHolder.state.value.copy(editingName = name)
}

fun MainViewModel.dismissSaveSearch() {
    SavedSearchPromptHolder.state.value = SavedSearchPromptState()
}

/** 确认保存 */
fun MainViewModel.confirmSaveSearch() {
    val st = SavedSearchPromptHolder.state.value
    val name = st.editingName.trim()
    if (name.isEmpty()) {
        showToast("请输入名称")
        return
    }
    val s = _searchState.value
    SavedSearchStore.add(
        getApplication(),
        SavedSearch(
            name = name,
            query = s.query,
            rootPath = s.rootPath,
            filter = s.filter,
            regex = s.regex
        )
    )
    SavedSearchPromptHolder.state.value = SavedSearchPromptState()
    showToast("已保存智能文件夹：$name")
}

/** 应用一条智能文件夹：打开搜索页并立即按保存的条件搜索 */
fun MainViewModel.applySavedSearch(item: SavedSearch) {
    val isLeft = _searchState.value.sourceIsLeft
    val root = if (item.rootPath.isNotBlank()) item.rootPath
               else flowOf(isLeft).value.currentUri?.path.orEmpty()
    if (root.isBlank()) {
        showToast("原搜索目录已不可用")
        return
    }
    _searchState.value = com.ertyu.model.SearchState(
        visible = true,
        sourceIsLeft = isLeft,
        rootPath = root,
        query = item.query,
        filter = item.filter,
        regex = item.regex
    )
    startSearch()
}

fun MainViewModel.deleteSavedSearch(name: String) {
    SavedSearchStore.remove(getApplication(), name)
    showToast("已删除：$name")
}
