package com.ertyu

import android.content.Context
import android.util.Log
import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import com.ertyu.engine.QrYuvDecoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * 实时二维码扫码预览（独立新文件）。
 * 用 CameraX 预览 + ImageAnalysis 逐帧调用 [QrYuvDecoder] 解析，
 * 识别成功后回调一次并暂停，避免重复触发。调用方须先取得 CAMERA 权限。
 */
@Composable
fun QrCameraPreview(
    modifier: Modifier = Modifier,
    onDecoded: (String) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraExecutor: ExecutorService = remember { Executors.newSingleThreadExecutor() }
    val decoded = remember { AtomicBoolean(false) }
    val lastTry = remember { AtomicLong(0L) }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
            try { cameraExecutor.awaitTermination(500, TimeUnit.MILLISECONDS) } catch (_: Exception) {}
        }
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx: Context ->
            val view = PreviewView(ctx)
            view.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            view.scaleType = PreviewView.ScaleType.FILL_CENTER
            view.implementationMode = PreviewView.ImplementationMode.COMPATIBLE

            val future = ProcessCameraProvider.getInstance(ctx)
            future.addListener({
                try {
                    val provider = future.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(view.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(cameraExecutor) { image ->
                        val now = System.currentTimeMillis()
                        if (!decoded.get() && now - lastTry.get() >= 250L) {
                            lastTry.set(now)
                            val text = QrYuvDecoder.decode(image)
                            image.close()
                            if (!text.isNullOrBlank() && decoded.compareAndSet(false, true)) {
                                view.post { onDecoded(text) }
                            }
                        } else {
                            image.close()
                        }
                    }
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (e: Exception) {
                    Log.e("QrCamera", "启动相机失败", e)
                    view.post { onError("无法启动相机：${e.message ?: "未知错误"}") }
                }
            }, { command -> command.run() })
            view
        }
    )
}
