package com.example.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class SpeechState {
    object Idle : SpeechState()
    object Ready : SpeechState()
    object Listening : SpeechState()
    data class Processing(val text: String) : SpeechState()
    data class Error(val message: String) : SpeechState()
}

class SpeechManager(
    private val context: Context,
    private val onFinalResult: (String) -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var isManuallyStopped: Boolean = false

    private val _speechState = MutableStateFlow<SpeechState>(SpeechState.Idle)
    val speechState: StateFlow<SpeechState> = _speechState.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    var isContinuousMode: Boolean = true

    init {
        initRecognizer()
    }

    fun hasRecordPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun initRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _speechState.value = SpeechState.Error("এই ডিভাইসে ভয়েস রিকগনিশন সেবা পাওয়া যায়নি।")
            return
        }

        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isManuallyStopped = false
                        _speechState.value = SpeechState.Ready
                    }

                    override fun onBeginningOfSpeech() {
                        _speechState.value = SpeechState.Listening
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        _rmsLevel.value = rmsdB
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _speechState.value = SpeechState.Processing(_partialText.value)
                    }

                    override fun onError(error: Int) {
                        _rmsLevel.value = 0f
                        if (isManuallyStopped && (error == SpeechRecognizer.ERROR_CLIENT || error == SpeechRecognizer.ERROR_NO_MATCH)) {
                            _speechState.value = SpeechState.Idle
                            return
                        }

                        val errorMsg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "কথা স্পষ্ট শোনা যায়নি, আবার বলুন।"
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কোনো শব্দ পাওয়া যায়নি, আবার মাইকে চাপ দিয়ে বলুন।"
                            SpeechRecognizer.ERROR_AUDIO -> "মাইক্রোফোনে শব্দ গ্রহণ করা যাচ্ছে না।"
                            SpeechRecognizer.ERROR_CLIENT -> "ভয়েস ক্লায়েন্ট সাময়িক ব্যস্ত।"
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "ভয়েস ব্যবহারের জন্য মাইক্রোফোন অনুমতি দিন।"
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ভয়েস সেবা ব্যস্ত, একটু পর আবার চেষ্টা করুন।"
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ইন্টারনেট সংযোগ চেক করুন অথবা অফলাইন বাংলা প্যাক ব্যবহার করুন।"
                            else -> "ভয়েস সেবা সাময়িক বিঘ্নিত হয়েছে।"
                        }
                        _speechState.value = SpeechState.Error(errorMsg)
                    }

                    override fun onResults(results: Bundle?) {
                        _rmsLevel.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull()?.trim() ?: ""
                        _partialText.value = text
                        _speechState.value = SpeechState.Idle
                        if (text.isNotBlank()) {
                            onFinalResult(text)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull() ?: ""
                        if (text.isNotBlank()) {
                            _partialText.value = text
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        } catch (e: Exception) {
            _speechState.value = SpeechState.Error("ভয়েস সার্ভিস চালুকরণে সমস্যা: ${e.localizedMessage}")
        }
    }

    fun startListening() {
        if (!hasRecordPermission()) {
            _speechState.value = SpeechState.Error("ভয়েস ব্যবহারের জন্য মাইক্রোফোন অনুমতি দিন।")
            return
        }
        if (speechRecognizer == null) {
            initRecognizer()
        }
        if (speechRecognizer == null) return

        isManuallyStopped = false
        _partialText.value = ""
        _speechState.value = SpeechState.Ready

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
            putExtra("android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES", arrayOf("bn", "bn-BD", "en-US"))
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }

        try {
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            _speechState.value = SpeechState.Error("মাইক্রোফোন চালু করা যায়নি: ${e.localizedMessage}")
        }
    }

    fun stopListening() {
        isManuallyStopped = true
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {}
        _speechState.value = SpeechState.Idle
        _rmsLevel.value = 0f
    }

    fun clearError() {
        if (_speechState.value is SpeechState.Error) {
            _speechState.value = SpeechState.Idle
        }
    }

    fun destroy() {
        isManuallyStopped = true
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {}
        speechRecognizer = null
    }
}
