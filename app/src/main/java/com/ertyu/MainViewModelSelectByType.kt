package com.ertyu

import com.ertyu.model.SelectByTypeHolder
import com.ertyu.model.TypeCount
import kotlinx.coroutines.flow.update

fun MainViewModel.openSelectByType(isLeft: Boolean) {
    val items = flowOf(isLeft).value.items.filter { !it.isDirectory }
    val counts = items.groupingBy { it.name.substringAfterLast('.', "").lowercase() }
        .eachCount()
        .filter { it.key.isNotBlank() }
        .map { (ext, count) -> TypeCount(ext, count) }
        .sortedByDescending { it.count }
    SelectByTypeHolder.state.value = com.ertyu.model.SelectByTypeState(
        visible = true, isLeft = isLeft, types = counts
    )
}

fun MainViewModel.closeSelectByType() {
    SelectByTypeHolder.state.value = com.ertyu.model.SelectByTypeState()
}

fun MainViewModel.confirmSelectByType(type: String) {
    val st = SelectByTypeHolder.state.value
    selectByType(st.isLeft, type)
    showToast("已选中 ${st.types.firstOrNull { it.ext == type }?.count ?: 0} 个 .$type 文件")
    closeSelectByType()
}
