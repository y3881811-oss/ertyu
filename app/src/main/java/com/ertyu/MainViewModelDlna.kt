package com.ertyu

import androidx.lifecycle.viewModelScope
import com.ertyu.engine.DlnaCaster
import com.ertyu.engine.LocalMediaServer
import com.ertyu.model.DlnaCastHolder
import com.ertyu.model.DlnaCastState
import com.ertyu.model.VideoPlayerStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private object DlnaSession {
    var server: LocalMediaServer? = null
    var renderer: DlnaCaster.Renderer? = null
}

/** 打开投屏设备搜索弹窗 */
fun MainViewModel.openDlnaCast() {
    DlnaCastHolder.state.value = DlnaCastState(visible = true, discovering = true)
    viewModelScope.launch {
        val list = try {
            withContext(Dispatchers.IO) { DlnaCaster.discover() }
        } catch (_: Exception) {
            emptyList()
        }
        DlnaCastHolder.state.update {
            it.copy(
                discovering = false,
                devices = list,
                message = if (list.isEmpty()) "没有发现 DLNA 设备（请确认电视和手机在同一 Wi-Fi）" else ""
            )
        }
    }
}

fun MainViewModel.closeDlnaCast() {
    DlnaCastHolder.state.update { it.copy(visible = false) }
}

/** 把当前正在播放的视频投到指定设备 */
fun MainViewModel.castVideoTo(renderer: DlnaCaster.Renderer) {
    val video = VideoPlayerStateHolder.state.value
    val file = File(video.videoPath)
    if (!file.isFile) {
        showToast("当前没有可投屏的视频")
        return
    }
    DlnaCastHolder.state.update { it.copy(message = "正在连接 ${renderer.name} …") }
    viewModelScope.launch {
        val server = LocalMediaServer(file.parentFile ?: return@launch)
        if (!server.start()) {
            DlnaCastHolder.state.update { it.copy(message = "本地投屏服务启动失败") }
            return@launch
        }
        val url = server.urlFor(file)
        val mime = LocalMediaServer.mimeOf(file.name)
        val title = video.videoName.ifBlank { file.name }
        val r = try {
            withContext(Dispatchers.IO) { DlnaCaster.play(renderer, url, title, mime) }
        } catch (e: Exception) {
            Result.failure(e)
        }
        if (r.isSuccess) {
            DlnaSession.server?.stop()
            DlnaSession.server = server
            DlnaSession.renderer = renderer
            DlnaCastHolder.state.update {
                it.copy(castingTo = renderer.name, visible = false, message = "")
            }
            showToast("已投屏到 ${renderer.name}")
        } else {
            server.stop()
            val msg = r.exceptionOrNull()?.message ?: "未知错误"
            DlnaCastHolder.state.update { it.copy(message = "投屏失败：$msg") }
        }
    }
}

/** 停止 DLNA 投屏并关闭本地服务 */
fun MainViewModel.stopDlnaCast() {
    val renderer = DlnaSession.renderer
    val server = DlnaSession.server
    DlnaSession.renderer = null
    DlnaSession.server = null
    viewModelScope.launch {
        if (renderer != null) {
            withContext(Dispatchers.IO) {
                try { DlnaCaster.stop(renderer) } catch (_: Exception) {}
            }
        }
        server?.stop()
        DlnaCastHolder.state.update { it.copy(castingTo = "") }
        showToast("已停止投屏")
    }
}
