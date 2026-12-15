package com.tumbil.app.agent.voice

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech

/**
 * Speech in and out.
 *
 * One recognition pass at a time; the recogniser is destroyed after each pass.
 * Text-to-speech is created lazily and shut down with the owner.
 */
class VoiceManager(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null

    /** Starts one speech-recognition pass, calling exactly one callback. */
    @SuppressLint("MissingPermission")
    fun listen(onResult: (String) -> Unit, onError: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("No speech recogniser on this device")
            return
        }
        recognizer?.destroy()
        val created = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = created
        created.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                created.destroy()
                recognizer = null
                if (text.isBlank()) onError("Nothing heard") else onResult(text)
            }

            override fun onError(error: Int) {
                created.destroy()
                recognizer = null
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
    }

    /** Speaks [text], creating the TTS engine on first use. */
    fun speak(text: String) {
        val engine = tts
        if (engine == null) {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tumbil")
                }
            }
        } else {
            engine.stop()
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tumbil")
        }
    }

    /** Releases the recogniser and the TTS engine. */
    fun shutdown() {
        recognizer?.destroy()
        recognizer = null
        tts?.shutdown()
        tts = null
    }
}
