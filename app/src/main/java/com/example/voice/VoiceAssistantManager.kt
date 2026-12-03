package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.ai.AssistantLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class VoiceUiState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val partialTranscript: String = "",
    val rmsLevel: Float = 0f,
    val activeVoiceName: String = "System Default",
    val ttsReady: Boolean = false,
    val speechRecognizerAvailable: Boolean = true,
    val voiceError: String? = null
)

class VoiceAssistantManager(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private val _state = MutableStateFlow(
        VoiceUiState(
            speechRecognizerAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        )
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var speechRecognizer: SpeechRecognizer? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            engine.setPitch(1.08f)
            engine.setSpeechRate(1.0f)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _state.value = _state.value.copy(isSpeaking = true)
                }

                override fun onDone(utteranceId: String?) {
                    _state.value = _state.value.copy(isSpeaking = false)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _state.value = _state.value.copy(isSpeaking = false)
                }
            })
            val selected = selectFemaleVoice(Locale("hi", "IN"))
                ?: selectFemaleVoice(Locale("en", "IN"))
            _state.value = _state.value.copy(
                ttsReady = true,
                activeVoiceName = selected?.name ?: "Bilingual Female Profile"
            )
        } else {
            _state.value = _state.value.copy(
                ttsReady = false,
                voiceError = "Text-to-Speech initialization failed (code $status)."
            )
        }
    }

    private fun selectFemaleVoice(targetLocale: Locale): Voice? {
        val engine = tts ?: return null
        engine.language = targetLocale
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val matchingLocale = voices.filter {
            it.locale.language.equals(targetLocale.language, ignoreCase = true)
        }
        val femaleCandidate = matchingLocale.firstOrNull { voice ->
            val name = voice.name.lowercase()
            val features = voice.features.orEmpty().joinToString(" ").lowercase()
            "female" in name || "female" in features || "-f-" in name ||
                "hi-in-x-hia" in name || "hi-in-x-hie" in name ||
                "en-in-x-ena" in name || "en-in-x-enc" in name
        } ?: matchingLocale.firstOrNull()

        if (femaleCandidate != null) {
            engine.voice = femaleCandidate
        }
        return femaleCandidate
    }

    fun speak(text: String, languageCode: String) {
        val engine = tts ?: return
        if (!_state.value.ttsReady || text.isBlank()) return
        val locale = if (languageCode == "hi" || text.any { it in '\u0900'..'\u097F' }) {
            Locale("hi", "IN")
        } else {
            Locale("en", "IN")
        }
        val selected = selectFemaleVoice(locale)
        _state.value = _state.value.copy(
            activeVoiceName = selected?.name ?: "${locale.toLanguageTag()} Female"
        )
        val params = Bundle()
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        tts?.stop()
        _state.value = _state.value.copy(isSpeaking = false)
    }

    fun startListening(language: AssistantLanguage) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = _state.value.copy(
                speechRecognizerAvailable = false,
                voiceError = "On-device SpeechRecognizer service is unavailable on this device. Use text input below."
            )
            return
        }

        stopSpeaking()
        speechRecognizer?.destroy()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = _state.value.copy(
                    isListening = true,
                    partialTranscript = "",
                    voiceError = null
                )
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _state.value = _state.value.copy(rmsLevel = normalized)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
            }

            override fun onError(error: Int) {
                val message = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic and speak again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Speech network unavailable."
                    else -> "Voice input error ($error)."
                }
                _state.value = _state.value.copy(
                    isListening = false,
                    rmsLevel = 0f,
                    voiceError = message
                )
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull().orEmpty().trim()
                _state.value = _state.value.copy(
                    isListening = false,
                    partialTranscript = transcript,
                    rmsLevel = 0f
                )
                if (transcript.isNotEmpty()) {
                    onFinalTranscript(transcript)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _state.value = _state.value.copy(partialTranscript = partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
        _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
    }

    fun clearError() {
        _state.value = _state.value.copy(voiceError = null)
    }

    fun release() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
