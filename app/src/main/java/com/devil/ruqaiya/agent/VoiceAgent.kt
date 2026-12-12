package com.devil.ruqaiya.agent

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.devil.ruqaiya.voice.OfflineVoiceEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

data class VoicePreset(
    val id: Int,
    val name: String,
    val pitch: Float,
    val rate: Float,
    val localeTag: String
)

val TEN_VOICE_PRESETS = listOf(
    VoicePreset(1, "Real Meye", 1.3f, 0.92f, "bn-BD"),
    VoicePreset(2, "Meye2", 1.5f, 1.1f, "bn-BD"),
    VoicePreset(3, "Chele", 0.7f, 1.0f, "bn-BD"),
    VoicePreset(4, "Chele2", 0.5f, 0.95f, "bn-BD"),
    VoicePreset(5, "Robot", 0.3f, 0.86f, "en-IN"),
    VoicePreset(6, "Cartoon", 1.8f, 1.37f, "bn-BD"),
    VoicePreset(7, "Slow Sweet", 1.2f, 0.78f, "bn-BD"),
    VoicePreset(8, "Fast", 1.0f, 1.59f, "bn-BD"),
    VoicePreset(9, "Bangla Meye", 1.2f, 1.0f, "bn-BD"),
    VoicePreset(10, "English Meye", 1.3f, 1.0f, "en-IN")
)

class VoiceAgent(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var recognizer: SpeechRecognizer? = null
    private var continuousMode = false
    private var mutedForBeep = false
    private var offlineFailed = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText

    var currentVoiceId: Int = 1
    var currentSpeedMultiplier: Float = 1.0f
    var currentLanguage: String = "Auto"

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
            }
        }
    }

    fun cleanTextForTts(raw: String): String {
        val noEmoji = raw.replace(Regex("[\\p{So}\\p{Cn}\\u200D\\uFE0F]"), " ")
        val noMarkdown = noEmoji.replace(Regex("[*#_~`|<>\\[\\]]"), " ")
        return noMarkdown.replace(Regex("\\.{3,}"), ".").replace(Regex("\\s+"), " ").trim()
    }

    fun speak(rawText: String) {
        val clean = cleanTextForTts(rawText)
        if (clean.isBlank() || !ttsReady) return
        val preset = TEN_VOICE_PRESETS.find { it.id == currentVoiceId } ?: TEN_VOICE_PRESETS.first()
        val locale = when {
            currentLanguage == "English" || preset.localeTag == "en-IN" -> Locale("en", "IN")
            else -> Locale("bn", "BD")
        }
        mainHandler.post {
            runCatching {
                val res = tts?.setLanguage(locale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale("en", "IN"))
                }
                tts?.setPitch(preset.pitch)
                tts?.setSpeechRate((preset.rate * currentSpeedMultiplier).coerceIn(0.4f, 2.0f))
                tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "ruq_${System.currentTimeMillis()}")
            }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            runCatching { tts?.stop() }
            _isSpeaking.value = false
        }
    }

    fun playWakeDing() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 130)
            mainHandler.postDelayed({ runCatching { tone.release() } }, 220)
        }
    }

    fun startListening(
        continuous: Boolean = true,
        onFinalResult: (String) -> Unit,
        onErrorNotice: ((String) -> Unit)? = null,
        onPartial: ((String) -> Unit)? = null
    ) {
        continuousMode = continuous
        if (!offlineFailed && OfflineVoiceEngine.isReady(context)) {
            _isListening.value = true
            val ok = OfflineVoiceEngine.start(context,
                onPartial = { t -> _partialText.value = t; onPartial?.invoke(t) },
                onFinal = { t -> _partialText.value = ""; onFinalResult(t) },
                onError = { msg ->
                    offlineFailed = true
                    onErrorNotice?.invoke(msg + " Purano voice e gelam")
                    startListening(continuous, onFinalResult, onErrorNotice, onPartial)
                })
            if (ok) return
        }
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onErrorNotice?.invoke("SpeechRecognizer ready nai Boss!")
                return@post
            }
            destroyRecognizerOnly()
            muteRecognizerBeepTemporarily()

            val sr = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    restoreBeepMuteSoon()
                }

                override fun onBeginningOfSpeech() {
                    _isListening.value = true
                }

                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    restoreBeepMuteSoon()
                    _isListening.value = false
                    if (continuousMode) {
                        mainHandler.postDelayed({
                            if (continuousMode) {
                                startListening(true, onFinalResult, onErrorNotice, onPartial)
                            }
                        }, 600L)
                    }
                }

                override fun onResults(results: Bundle?) {
                    restoreBeepMuteSoon()
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    _partialText.value = ""
                    if (best.isNotBlank()) {
                        onFinalResult(best)
                    }
                    if (continuousMode) {
                        mainHandler.postDelayed({
                            if (continuousMode) {
                                startListening(true, onFinalResult, onErrorNotice, onPartial)
                            }
                        }, 600L)
                    } else {
                        _isListening.value = false
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (text.isNotBlank()) {
                        _partialText.value = text
                        onPartial?.invoke(text)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                val langCode = "en-IN"
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, langCode)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            runCatching { sr.startListening(intent) }
        }
    }

    fun stopListening() {
        continuousMode = false
        OfflineVoiceEngine.stop()
        mainHandler.post {
            _isListening.value = false
            _partialText.value = ""
            destroyRecognizerOnly()
            restoreBeepMuteSoon()
        }
    }

    private fun destroyRecognizerOnly() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    private fun muteRecognizerBeepTemporarily() {
        if (mutedForBeep) return
        runCatching {
            audioManager?.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_MUTE, 0)
            mutedForBeep = true
        }
    }

    private fun restoreBeepMuteSoon() {
        if (!mutedForBeep) return
        mainHandler.postDelayed({
            if (mutedForBeep) {
                runCatching {
                    audioManager?.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_UNMUTE, 0)
                }
                mutedForBeep = false
            }
        }, 350L)
    }

    fun release() {
        stopListening()
        mainHandler.post {
            runCatching {
                tts?.stop()
                tts?.shutdown()
            }
        }
    }
}
