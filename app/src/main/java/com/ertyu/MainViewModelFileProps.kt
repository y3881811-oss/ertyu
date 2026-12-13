package com.ertyu

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.ertyu.engine.FilePropertiesEngine
import com.ertyu.model.FileItem
import com.ertyu.model.FilePropsHolder
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openFileProperties(item: FileItem) {
    FilePropsHolder.state.value = com.ertyu.model.FilePropsState(visible = true, loading = true)
    viewModelScope.launch {
        val r = FilePropertiesEngine.collect(getApplication<Application>(), File(item.path), withHash = false)
        r.onSuccess { props ->
            FilePropsHolder.state.update { it.copy(props = props, loading = false) }
        }.onFailure {
            FilePropsHolder.state.update { it.copy(loading = false) }
            showToast("读取属性失败：${it.message}")
        }
    }
}

fun MainViewModel.computePropsHash() {
    val st = FilePropsHolder.state.value
    val props = st.props ?: return
    if (props.isDirectory || st.withHash) return
    FilePropsHolder.state.update { it.copy(withHash = true) }
    viewModelScope.launch {
        val r = FilePropertiesEngine.collect(getApplication<Application>(), File(props.path), withHash = true)
        r.onSuccess { newProps ->
            FilePropsHolder.state.update { it.copy(props = newProps, withHash = true) }
        }
    }
}

fun MainViewModel.closeFileProperties() {
    FilePropsHolder.state.value = com.ertyu.model.FilePropsState()
}
