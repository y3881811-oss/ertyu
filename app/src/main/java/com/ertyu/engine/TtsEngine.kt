package com.ertyu.engine

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** 系统 TTS 朗读封装 */
object TtsEngine {

    private var tts: TextToSpeech? = null
    private var listener: TextToSpeech.OnInitListener? = null
    var onDone: (() -> Unit)? = null

    fun init(context: Context, onReady: (Boolean) -> Unit) {
        if (tts != null) {
            onReady(true)
            return
        }
        val l = TextToSpeech.OnInitListener { status ->
            if (status == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale.CHINA)
                tts?.setSpeechRate(1f)
                onReady(r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED)
            } else {
                onReady(false)
            }
        }
        listener = l
        tts = TextToSpeech(context.applicationContext, l)
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { TtsEngine.onDone?.invoke() }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { TtsEngine.onDone?.invoke() }
        })
    }

    fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "eyu_tts")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
    }
}
