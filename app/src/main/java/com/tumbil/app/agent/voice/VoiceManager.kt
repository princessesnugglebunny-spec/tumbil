package com.tumbil.app.agent.voice

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech

/**
 * Speech in and out.
 *
 * One recognition pass at a time. The recogniser is created and driven on the
 * main thread, every call is guarded (a missing engine or permission reports an
 * error instead of crashing), and it is destroyed after its callbacks return
 * rather than inside them. Text-to-speech is created lazily and shut down with
 * the owner.
 */
class VoiceManager(private val context: Context) {

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null

    /** Starts one speech-recognition pass, calling exactly one callback. */
    @SuppressLint("MissingPermission")
    fun listen(onResult: (String) -> Unit, onError: (String) -> Unit) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            main.post { listen(onResult, onError) }
            return
        }
        if (!runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
            onError("No speech recogniser on this device")
            return
        }
        runCatching {
            recognizer?.destroy()
            recognizer = null
            val created = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = created
            created.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    release(created)
                    if (text.isBlank()) onError("Nothing heard") else onResult(text)
                }

                override fun onError(error: Int) {
                    release(created)
                    onError("Voice error $error")
                }

                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            created.startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-AU")
                },
            )
        }.onFailure { error ->
            release(recognizer)
            onError("Voice is not available: " + error.message)
        }
    }

    /** Speaks [text], creating the TTS engine on first use. */
    fun speak(text: String) {
        if (text.isBlank()) return
        runCatching {
            val engine = tts
            if (engine == null) {
                tts = TextToSpeech(context) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        runCatching { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tumbil") }
                    }
                }
            } else {
                engine.stop()
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tumbil")
            }
        }
    }

    /** Releases the recogniser and the TTS engine. */
    fun shutdown() {
        runCatching { recognizer?.destroy() }
        recognizer = null
        runCatching { tts?.shutdown() }
        tts = null
    }

    /** Destroys a finished recogniser after its callbacks return. */
    private fun release(finished: SpeechRecognizer?) {
        if (recognizer === finished) recognizer = null
        main.post { finished?.let { runCatching { it.destroy() } } }
    }
}
