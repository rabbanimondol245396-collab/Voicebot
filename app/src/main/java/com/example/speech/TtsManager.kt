package com.example.speech

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class TtsManager(
    context: Context,
    private val onSpeechDone: (() -> Unit)? = null
) : TextToSpeech.OnInitListener {

    private var textToSpeech: TextToSpeech? = null
    private var isInitialized = false
    private val prefs: SharedPreferences = context.getSharedPreferences("rabbani_tts_prefs", Context.MODE_PRIVATE)

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isLanguageSupported = MutableStateFlow(true)
    val isLanguageSupported: StateFlow<Boolean> = _isLanguageSupported.asStateFlow()

    private val _selectedPersona = MutableStateFlow(VoicePresets.presets.first())
    val selectedPersona: StateFlow<VoicePersona> = _selectedPersona.asStateFlow()

    private val _availableSystemVoices = MutableStateFlow<List<String>>(emptyList())
    val availableSystemVoices: StateFlow<List<String>> = _availableSystemVoices.asStateFlow()

    private val _selectedSystemVoiceName = MutableStateFlow<String?>(null)
    val selectedSystemVoiceName: StateFlow<String?> = _selectedSystemVoiceName.asStateFlow()

    private val _speechRateFlow = MutableStateFlow(VoicePresets.presets.first().speed)
    val speechRateFlow: StateFlow<Float> = _speechRateFlow.asStateFlow()

    private val _pitchFlow = MutableStateFlow(VoicePresets.presets.first().pitch)
    val pitchFlow: StateFlow<Float> = _pitchFlow.asStateFlow()

    var speechRate: Float
        get() = _speechRateFlow.value
        set(value) {
            val clamped = value.coerceIn(0.60f, 1.50f)
            _speechRateFlow.value = clamped
            prefs.edit().putFloat("speech_rate", clamped).apply()
            textToSpeech?.setSpeechRate(clamped)
        }

    var pitch: Float
        get() = _pitchFlow.value
        set(value) {
            val clamped = value.coerceIn(0.60f, 1.50f)
            _pitchFlow.value = clamped
            prefs.edit().putFloat("pitch", clamped).apply()
            textToSpeech?.setPitch(clamped)
        }

    init {
        val savedPersonaId = prefs.getString("persona_id", VoicePresets.presets.first().id)
        val matched = VoicePresets.presets.find { it.id == savedPersonaId } ?: VoicePresets.presets.first()
        _selectedPersona.value = matched

        // Restore saved rate/pitch or fallback to matched persona defaults
        _speechRateFlow.value = prefs.getFloat("speech_rate", matched.speed).coerceIn(0.60f, 1.50f)
        _pitchFlow.value = prefs.getFloat("pitch", matched.pitch).coerceIn(0.60f, 1.50f)

        textToSpeech = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val bengaliBdLocale = Locale.forLanguageTag("bn-BD")
            val result = textToSpeech?.setLanguage(bengaliBdLocale)

            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                val genericBengali = Locale.forLanguageTag("bn")
                val fallbackResult = textToSpeech?.setLanguage(genericBengali)
                if (fallbackResult == TextToSpeech.LANG_MISSING_DATA || fallbackResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    _isLanguageSupported.value = false
                    textToSpeech?.setLanguage(Locale.getDefault())
                } else {
                    _isLanguageSupported.value = true
                }
            } else {
                _isLanguageSupported.value = true
            }

            // Find system Bengali voices if available (preferring higher quality / local voices first)
            try {
                val allVoices = textToSpeech?.voices
                if (allVoices != null) {
                    val bnVoices = allVoices
                        .filter { it.locale.language == "bn" || it.name.contains("bn", ignoreCase = true) }
                        .sortedByDescending { it.quality }
                    _availableSystemVoices.value = bnVoices.map { it.name }

                    val savedVoiceName = prefs.getString("system_voice_name", null)
                    if (savedVoiceName != null) {
                        val v = bnVoices.find { it.name == savedVoiceName }
                        if (v != null) {
                            textToSpeech?.voice = v
                            _selectedSystemVoiceName.value = v.name
                        }
                    }
                }
            } catch (_: Exception) {}

            // Apply current rate & pitch without overwriting custom user adjustments on startup
            textToSpeech?.setPitch(_pitchFlow.value)
            textToSpeech?.setSpeechRate(_speechRateFlow.value)

            textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    onSpeechDone?.invoke()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _isSpeaking.value = false
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    _isSpeaking.value = false
                }
            })

            isInitialized = true
        }
    }

    fun setPersona(persona: VoicePersona) {
        _selectedPersona.value = persona
        prefs.edit().putString("persona_id", persona.id).apply()
        applyPersonaSettings(persona)
    }

    fun setSystemVoice(voiceName: String?) {
        _selectedSystemVoiceName.value = voiceName
        prefs.edit().putString("system_voice_name", voiceName).apply()
        try {
            if (voiceName != null) {
                val v = textToSpeech?.voices?.find { it.name == voiceName }
                if (v != null) {
                    textToSpeech?.voice = v
                }
            } else {
                // Reset to default Bengali voice matching locale
                val defaultVoice = textToSpeech?.defaultVoice
                if (defaultVoice != null) {
                    textToSpeech?.voice = defaultVoice
                }
            }
        } catch (_: Exception) {}
    }

    private fun applyPersonaSettings(persona: VoicePersona) {
        val currentPitch = persona.pitch.coerceIn(0.60f, 1.50f)
        val currentSpeed = persona.speed.coerceIn(0.60f, 1.50f)
        _pitchFlow.value = currentPitch
        _speechRateFlow.value = currentSpeed
        textToSpeech?.setPitch(currentPitch)
        textToSpeech?.setSpeechRate(currentSpeed)
        prefs.edit().putFloat("pitch", currentPitch).putFloat("speech_rate", currentSpeed).apply()
    }

    fun applySyncedSettings(personaId: String, rate: Float, newPitch: Float) {
        val matched = VoicePresets.presets.find { it.id == personaId }
        if (matched != null && _selectedPersona.value.id != matched.id) {
            _selectedPersona.value = matched
            prefs.edit().putString("persona_id", matched.id).apply()
        }
        val clampedRate = rate.coerceIn(0.60f, 1.50f)
        val clampedPitch = newPitch.coerceIn(0.60f, 1.50f)
        _speechRateFlow.value = clampedRate
        _pitchFlow.value = clampedPitch
        textToSpeech?.setSpeechRate(clampedRate)
        textToSpeech?.setPitch(clampedPitch)
        prefs.edit().putFloat("speech_rate", clampedRate).putFloat("pitch", clampedPitch).apply()
    }

    fun speak(text: String) {
        if (!isInitialized || textToSpeech == null) return

        stop()

        val cleanText = sanitizeBengaliSpeechText(text)
        if (cleanText.isBlank()) return

        val utteranceId = "rabbani_tts_${System.currentTimeMillis()}"
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
        }

        textToSpeech?.setSpeechRate(_speechRateFlow.value)
        textToSpeech?.setPitch(_pitchFlow.value)
        textToSpeech?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun previewPersona(persona: VoicePersona) {
        setPersona(persona)
        speak(persona.sampleText)
    }

    fun stop() {
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {}
        _isSpeaking.value = false
    }

    fun shutdown() {
        stop()
        try {
            textToSpeech?.shutdown()
        } catch (_: Exception) {}
        textToSpeech = null
        isInitialized = false
    }

    companion object {
        private val MARKDOWN_REGEX = Regex("[*#_~`]+")
        private val TK_REGEX = Regex("\\b[Tt][Kk]\\b")
        private val ML_REGEX = Regex("(?i)(?:(?<=\\d)|\\b)ml\\b")
        private val GM_REGEX = Regex("(?i)(?:(?<=\\d)|\\b)g[m]?\\b")
        private val KG_REGEX = Regex("(?i)(?:(?<=\\d)|\\b)kg\\b")
        private val LITER_REGEX = Regex("(?:(?<=\\d)|\\b)L\\b")
        private val EC_REGEX = Regex("\\bEC\\b")
        private val SC_REGEX = Regex("\\bSC\\b")
        private val WP_REGEX = Regex("\\bWP\\b")
        private val WG_REGEX = Regex("\\bWG\\b")
        private val WDG_REGEX = Regex("\\bWDG\\b")
        private val FF_REGEX = Regex("\\bFF\\b")
        private val SL_REGEX = Regex("\\bSL\\b")
        private val SP_REGEX = Regex("\\bSP\\b")
        private val WHITESPACE_REGEX = Regex("\\s+")

        /**
         * Enhanced Bengali natural speech processor for crystal-clear, authentic agricultural intonation.
         * Uses word boundaries so English chemical names (e.g. Lambda, Deltamethrin) are never corrupted.
         */
        fun sanitizeBengaliSpeechText(raw: String): String {
            return raw
                .replace(MARKDOWN_REGEX, "")
                .replace("•", "। ")
                .replace(" - ", "। ")
                .replace("৳", " টাকা ")
                .replace(TK_REGEX, " টাকা ")
                .replace(ML_REGEX, " মিলি, ")
                .replace(KG_REGEX, " কেজি, ")
                .replace(GM_REGEX, " গ্রাম, ")
                .replace(LITER_REGEX, " লিটার, ")
                .replace(EC_REGEX, " ইসি, ")
                .replace(SC_REGEX, " এসসি, ")
                .replace(WDG_REGEX, " ডব্লিউডিজি, ")
                .replace(WP_REGEX, " ডব্লিউপি, ")
                .replace(WG_REGEX, " ডব্লিউজি, ")
                .replace(FF_REGEX, " এফএফ, ")
                .replace(SL_REGEX, " এসএল, ")
                .replace(SP_REGEX, " এসপি, ")
                .replace(":", ", ")
                .replace(";", ", ")
                .replace("\n\n", "। ")
                .replace("\n", "। ")
                .replace(WHITESPACE_REGEX, " ")
                .trim()
        }
    }
}
