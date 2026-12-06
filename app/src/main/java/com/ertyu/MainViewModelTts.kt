package com.ertyu

import android.app.Application
import com.ertyu.model.TtsHolder
import com.ertyu.engine.TtsEngine
import kotlinx.coroutines.flow.update

fun MainViewModel.openTts(text: String) {
    TtsHolder.state.value = com.ertyu.model.TtsState(visible = true, content = text)
    TtsEngine.init(getApplication<Application>()) { ok ->
        TtsHolder.state.update { it.copy(ready = ok) }
        if (!ok) showToast("系统 TTS 不可用或未安装中文语音包")
    }
    TtsEngine.onDone = {
        TtsHolder.state.update { it.copy(speaking = false) }
    }
}

fun MainViewModel.closeTts() {
    TtsEngine.stop()
    TtsHolder.state.value = com.ertyu.model.TtsState()
}

fun MainViewModel.startTts(fromBeginning: Boolean = true) {
    val st = TtsHolder.state.value
    if (!st.ready || st.content.isBlank()) return
    val start = if (fromBeginning) 0 else st.position
    val text = st.content.substring(start.coerceIn(0, st.content.length))
    TtsHolder.state.update { it.copy(speaking = true, position = start) }
    TtsEngine.speak(text)
}

fun MainViewModel.pauseTts() {
    TtsEngine.stop()
    TtsHolder.state.update { it.copy(speaking = false) }
}
