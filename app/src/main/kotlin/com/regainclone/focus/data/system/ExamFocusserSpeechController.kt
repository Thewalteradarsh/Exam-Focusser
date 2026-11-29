package com.regainclone.focus.data.system

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

enum class VoiceListeningState { IDLE, LISTENING, PROCESSING }

class ExamFocusserSpeechController(private val context: Context) {

    private var ttsEngine: TextToSpeech? = null
    private var recognizer: SpeechRecognizer? = null

    private val _listeningState = MutableStateFlow(VoiceListeningState.IDLE)
    val listeningState: StateFlow<VoiceListeningState> = _listeningState.asStateFlow()

    private val _isTtsSpeaking = MutableStateFlow(false)
    val isTtsSpeaking: StateFlow<Boolean> = _isTtsSpeaking.asStateFlow()

    private val _speechError = MutableStateFlow<String?>(null)
    val speechError: StateFlow<String?> = _speechError.asStateFlow()

    private var ttsReady = false
    private var pendingOnReady: (() -> Unit)? = null
    private var onResultCallback: ((String) -> Unit)? = null
    private var cancelledByUser = false

    fun initTts(onReady: (() -> Unit)? = null) {
        if (ttsEngine != null) {
            if (ttsReady) {
                onReady?.invoke()
            } else if (onReady != null) {
                pendingOnReady = onReady
            }
            return
        }
        pendingOnReady = onReady
        ttsEngine = TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                ttsEngine?.language = Locale.US
                ttsEngine?.setSpeechRate(1.05f)
                ttsEngine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isTtsSpeaking.value = true
                    }
                    override fun onDone(utteranceId: String?) {
                        _isTtsSpeaking.value = false
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isTtsSpeaking.value = false
                    }
                })
            }
            pendingOnReady?.invoke()
            pendingOnReady = null
        }
    }

    fun clearError() {
        _speechError.value = null
    }

    fun speak(text: String) {
        if (!ttsReady || text.isBlank()) return
        val cleanedText = text
            .replace(Regex("\\*+"), "")
            .replace(Regex("[~`]"), "")
            .take(400)
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, UUID.randomUUID().toString())
        }
        ttsEngine?.speak(cleanedText, TextToSpeech.QUEUE_FLUSH, params, params.getString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID))
    }

    fun stopSpeaking() {
        ttsEngine?.stop()
        _isTtsSpeaking.value = false
    }

    fun startListening(onResult: (String) -> Unit) {
        if (_listeningState.value != VoiceListeningState.IDLE) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _speechError.value = "Voice recognition is unavailable on this device. Please type your reply below."
            return
        }

        _speechError.value = null
        cancelledByUser = false
        stopSpeaking()
        onResultCallback = onResult

        runCatching {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _listeningState.value = VoiceListeningState.LISTENING
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _listeningState.value = VoiceListeningState.PROCESSING
                }
                override fun onError(error: Int) {
                    _listeningState.value = VoiceListeningState.IDLE
                    if (cancelledByUser) {
                        cancelledByUser = false
                        return
                    }
                    _speechError.value = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Didn't catch that — tap the mic to try again or type below."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone permission is required for voice chat."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Speech service network unavailable. Type your message or retry."
                        SpeechRecognizer.ERROR_CLIENT -> null
                        else -> "Voice input couldn't start (code $error). You can type below."
                    }
                }
                override fun onResults(results: Bundle?) {
                    _listeningState.value = VoiceListeningState.IDLE
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val bestResult = matches?.firstOrNull()?.trim().orEmpty()
                    if (bestResult.isNotEmpty()) {
                        _speechError.value = null
                        onResultCallback?.invoke(bestResult)
                    } else {
                        _speechError.value = "Didn't catch that — tap the mic to try again or type below."
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            _listeningState.value = VoiceListeningState.LISTENING
            recognizer?.startListening(intent)
        }.onFailure {
            _listeningState.value = VoiceListeningState.IDLE
            _speechError.value = "Could not start microphone recognition. Please type below."
        }
    }

    fun cancelListening() {
        cancelledByUser = true
        runCatching { recognizer?.cancel() }
        _listeningState.value = VoiceListeningState.IDLE
    }

    fun shutdown() {
        cancelListening()
        runCatching { recognizer?.destroy() }
        recognizer = null
        pendingOnReady = null
        runCatching {
            ttsEngine?.stop()
            ttsEngine?.shutdown()
        }
        ttsEngine = null
        ttsReady = false
        _isTtsSpeaking.value = false
    }
}

