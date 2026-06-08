package com.voicetranslate

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

class SpeechHelper(
    private val context: Context,
    private val languageCode: String,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    private var shouldRestart = false

    fun start() {
        shouldRestart = true
        startListening()
    }

    fun stop() {
        shouldRestart = false
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
    }

    private fun startListening() {
        if (!shouldRestart) return
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(listener)
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, toSpeechLocale(languageCode))
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
        }
        recognizer?.startListening(intent)
    }

    // Map ML Kit 2-letter codes to proper speech locale tags where needed
    private fun toSpeechLocale(code: String): String = when (code) {
        "zh" -> "zh-CN"
        "pt" -> "pt-BR"
        else -> code
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull() ?: return
            if (text.isNotBlank()) onPartial(text)
        }

        override fun onResults(results: Bundle?) {
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull() ?: ""
            if (text.isNotBlank()) onFinal(text)
            startListening() // auto-restart for continuous mode
        }

        override fun onError(error: Int) {
            Log.d("SpeechHelper", "Recognition error: $error")
            startListening() // restart on any error
        }
    }
}
