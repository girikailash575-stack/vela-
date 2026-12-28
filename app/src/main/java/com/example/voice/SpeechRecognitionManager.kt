package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale

private const val TAG = "SpeechRecManager"

interface SpeechCallbacks {
    fun onReady()
    fun onRmsChanged(rmsDb: Float)
    fun onPartialTranscript(text: String)
    fun onFinalTranscript(text: String)
    fun onError(code: Int, message: String, recoverable: Boolean)
}

/**
 * Main-thread safe wrapper around Android's native SpeechRecognizer supporting
 * live partial transcripts, RMS audio level metering, and offline preference.
 */
class SpeechRecognitionManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var callbacks: SpeechCallbacks? = null
    private var isListening = false

    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(
        preferOffline: Boolean,
        callbacks: SpeechCallbacks
    ) {
        mainHandler.post {
            if (!isAvailable) {
                callbacks.onError(
                    code = SpeechRecognizer.ERROR_CLIENT,
                    message = "Speech recognition service is unavailable on this device.",
                    recoverable = false
                )
                return@post
            }

            this.callbacks = callbacks
            stopInternal()

            val instance = runCatching {
                SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            }.getOrElse { e ->
                Log.e(TAG, "Unable to create SpeechRecognizer", e)
                callbacks.onError(
                    code = SpeechRecognizer.ERROR_CLIENT,
                    message = "Could not start microphone recognition.",
                    recoverable = false
                )
                return@post
            }

            instance.setRecognitionListener(listener)
            recognizer = instance

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            }

            runCatching {
                isListening = true
                instance.startListening(intent)
            }.onFailure { e ->
                isListening = false
                Log.e(TAG, "startListening failed", e)
                callbacks.onError(
                    code = SpeechRecognizer.ERROR_CLIENT,
                    message = "Failed to begin listening.",
                    recoverable = false
                )
            }
        }
    }

    fun stop() {
        mainHandler.post { stopInternal() }
    }

    fun destroy() {
        mainHandler.post {
            callbacks = null
            stopInternal()
        }
    }

    private fun stopInternal() {
        isListening = false
        val current = recognizer
        recognizer = null
        if (current != null) {
            runCatching {
                current.cancel()
                current.destroy()
            }
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            callbacks?.onReady()
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            callbacks?.onRmsChanged(rmsdB)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            isListening = false
        }

        override fun onError(error: Int) {
            isListening = false
            val (msg, recoverable) = mapError(error)
            callbacks?.onError(error, msg, recoverable)
        }

        override fun onResults(results: Bundle?) {
            isListening = false
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull()?.trim().orEmpty()
            if (best.isNotEmpty()) {
                callbacks?.onFinalTranscript(best)
            } else {
                callbacks?.onError(
                    code = SpeechRecognizer.ERROR_NO_MATCH,
                    message = "Didn't catch that. Tap the orb to try again.",
                    recoverable = true
                )
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull()?.trim().orEmpty()
            if (partial.isNotEmpty()) {
                callbacks?.onPartialTranscript(partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun mapError(code: Int): Pair<String, Boolean> = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone availability." to false
        SpeechRecognizer.ERROR_CLIENT -> "Speech client reset. Ready to retry." to true
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required." to false
        SpeechRecognizer.ERROR_NETWORK -> "Network unavailable. Switch to Offline Speech mode." to true
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timed out. Try again or use Offline Speech." to true
        SpeechRecognizer.ERROR_NO_MATCH -> "No speech matched. Try speaking clearly." to true
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy. Retrying momentarily." to true
        SpeechRecognizer.ERROR_SERVER -> "Speech server error. Try Offline Speech." to true
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected." to true
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> "Selected language is not supported offline." to false
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Offline speech pack unavailable for this language." to false
        else -> "Listening interrupted (code $code)." to true
    }
}
