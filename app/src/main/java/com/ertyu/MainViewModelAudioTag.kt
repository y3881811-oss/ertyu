package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.AppLogger
import com.ertyu.engine.AudioTagEngine
import com.ertyu.engine.AudioTags
import com.ertyu.model.AudioTagHolder
import com.ertyu.model.AudioTagState
import com.ertyu.model.FileItem
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

fun MainViewModel.openAudioTag(item: FileItem) {
    val f = File(item.path)
    if (!AudioTagEngine.isSupported(f)) {
        showToast("这个格式暂不支持编辑标签")
        return
    }
    AudioTagHolder.state.value = AudioTagState(
        visible = true, path = f.absolutePath, name = f.name, loading = true
    )
    viewModelScope.launch {
        val tags = AudioTagEngine.read(f)
        AudioTagHolder.state.update {
            it.copy(
                loading = false,
                title = tags.title,
                artist = tags.artist,
                album = tags.album,
                year = tags.year
            )
        }
    }
}

fun MainViewModel.closeAudioTag() {
    AudioTagHolder.state.value = AudioTagState()
}

fun MainViewModel.saveAudioTag(title: String, artist: String, album: String, year: String) {
    val st = AudioTagHolder.state.value
    if (st.path.isBlank()) return
    viewModelScope.launch {
        AudioTagHolder.state.update { it.copy(loading = true) }
        val r = AudioTagEngine.write(File(st.path), AudioTags(title, artist, album, year))
        AudioTagHolder.state.update { it.copy(loading = false) }
        r.onSuccess {
            AppLogger.i("AudioTag", "已写入标签 ${st.name}")
            showToast("标签已保存")
            AudioTagHolder.state.value = AudioTagState()
            refresh(true)
        }.onFailure {
            AppLogger.e("AudioTag", "写入失败 ${st.name}", it)
            showToast("保存失败：${it.message}")
        }
    }
}
