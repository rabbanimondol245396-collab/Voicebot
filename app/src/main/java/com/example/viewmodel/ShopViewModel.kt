package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.BotReply
import com.example.ai.ChatbotEngine
import com.example.ai.OcrMatchResult
import com.example.ai.OcrProductMatcher
import com.example.cloud.SyncStatus
import com.example.data.PreloadedData
import com.example.data.ShopRepository
import com.example.model.ChatMessage
import com.example.model.KnowledgeEntry
import com.example.model.MessageSender
import com.example.model.Product
import com.example.model.PronunciationCorrection
import com.example.model.UnansweredQuery
import com.example.speech.SpeechManager
import com.example.speech.SpeechState
import com.example.speech.TtsManager
import com.example.speech.VoicePersona
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class ShopViewModel(
    applicationContext: Context,
    private val repository: ShopRepository,
    val currentUserId: String
) : ViewModel() {

    private val chatbotEngine = ChatbotEngine()
    private val ocrProductMatcher = OcrProductMatcher(chatbotEngine)

    val products: StateFlow<List<Product>> = repository.productsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PreloadedData.initialProducts)

    val knowledgeBase: StateFlow<List<KnowledgeEntry>> = repository.knowledgeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PreloadedData.initialKnowledge)

    val pronunciations: StateFlow<List<PronunciationCorrection>> = repository.pronunciationFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PreloadedData.initialPronunciations)

    val unansweredQueries: StateFlow<List<UnansweredQuery>> = repository.unansweredQueriesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val syncStatus: StateFlow<SyncStatus> = repository.syncStatus
    val isCloudSyncEnabled: Boolean
        get() = currentUserId.isNotBlank()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isTtsEnabled = MutableStateFlow(true)
    val isTtsEnabled: StateFlow<Boolean> = _isTtsEnabled.asStateFlow()

    private val _toastEvent = MutableSharedFlow<String>()
    val toastEvent: SharedFlow<String> = _toastEvent.asSharedFlow()

    private val _isContinuousVoiceMode = MutableStateFlow(true)
    val isContinuousVoiceMode: StateFlow<Boolean> = _isContinuousVoiceMode.asStateFlow()

    private var voiceSyncJob: Job? = null

    // Tracks whether user explicitly started an active voice chat session
    // Prevents TTS previews or backup announcements from unexpectedly turning on the microphone
    @Volatile
    private var isVoiceSessionActive: Boolean = false

    private val speechManager = SpeechManager(applicationContext) { finalResult ->
        onUserSaid(finalResult, fromVoice = true)
    }

    private val ttsManager = TtsManager(applicationContext) {
        if (_isContinuousVoiceMode.value && isVoiceSessionActive && speechManager.hasRecordPermission()) {
            viewModelScope.launch {
                delay(500)
                if (isVoiceSessionActive) {
                    speechManager.startListening()
                }
            }
        }
    }

    val speechState: StateFlow<SpeechState> = speechManager.speechState
    val partialSpeechText: StateFlow<String> = speechManager.partialText
    val rmsLevel: StateFlow<Float> = speechManager.rmsLevel
    val isTtsSpeaking: StateFlow<Boolean> = ttsManager.isSpeaking
    val speechRate: StateFlow<Float> = ttsManager.speechRateFlow
    val pitch: StateFlow<Float> = ttsManager.pitchFlow
    val selectedVoicePersona: StateFlow<VoicePersona> = ttsManager.selectedPersona
    val availableSystemVoices: StateFlow<List<String>> = ttsManager.availableSystemVoices
    val selectedSystemVoiceName: StateFlow<String?> = ttsManager.selectedSystemVoiceName

    init {
        viewModelScope.launch {
            repository.initializeIfNeeded()

            val welcomeText = "আসসালামু আলাইকুম ভাই! 'রাব্বানী ট্রেডার্স'-এ আপনাকে স্বাগতম। আপনি কোন ফসলের কীটনাশকের নাম, সাইজ বা দাম জানতে চান বলুন অথবা মাইকে ক্লিক করে কথা বলুন।"
            val initialMsg = ChatMessage(
                sender = MessageSender.BOT,
                text = welcomeText
            )
            _chatMessages.value = listOf(initialMsg)

            if (isCloudSyncEnabled) {
                repository.startRealtimeSync(viewModelScope) { remoteVoice ->
                    ttsManager.applySyncedSettings(
                        personaId = remoteVoice.personaId,
                        rate = remoteVoice.speechRate.toFloat(),
                        newPitch = remoteVoice.pitch.toFloat()
                    )
                    _isTtsEnabled.value = remoteVoice.ttsEnabled
                    if (!remoteVoice.ttsEnabled) {
                        ttsManager.stop()
                    }
                    _isContinuousVoiceMode.value = remoteVoice.continuousVoiceMode
                    speechManager.isContinuousMode = remoteVoice.continuousVoiceMode
                }
            }
        }
    }

    private fun scheduleVoiceSettingsSync(debounceMs: Long = 250L) {
        if (!isCloudSyncEnabled) return
        voiceSyncJob?.cancel()
        voiceSyncJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            repository.syncVoiceSettings(
                personaId = ttsManager.selectedPersona.value.id,
                speechRate = ttsManager.speechRate,
                pitch = ttsManager.pitch,
                ttsEnabled = _isTtsEnabled.value,
                continuousVoiceMode = _isContinuousVoiceMode.value
            )
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            if (!isCloudSyncEnabled) {
                _toastEvent.emit("অফলাইন মোড চালু আছে — সিঙ্ক করতে ব্যাকআপ ট্যাব থেকে Google লগইন করুন।")
                return@launch
            }
            val res = repository.syncNow()
            if (res.isSuccess) {
                _toastEvent.emit("ক্লাউড ডাটা সফলভাবে সিঙ্ক হয়েছে!")
            } else {
                _toastEvent.emit(
                    "সিঙ্ক সমস্যা: ${res.exceptionOrNull()?.localizedMessage ?: "ইন্টারনেট সংযোগ পরীক্ষা করুন"}"
                )
            }
        }
    }

    suspend fun stopSyncBeforeSignOut() {
        isVoiceSessionActive = false
        voiceSyncJob?.cancel()
        speechManager.stopListening()
        ttsManager.stop()
        repository.stopSync()
    }

    fun setContinuousVoiceMode(enabled: Boolean) {
        _isContinuousVoiceMode.value = enabled
        speechManager.isContinuousMode = enabled
        scheduleVoiceSettingsSync()
    }

    fun toggleTts() {
        val next = !_isTtsEnabled.value
        _isTtsEnabled.value = next
        if (!next) {
            ttsManager.stop()
        }
        scheduleVoiceSettingsSync()
    }

    fun setSpeechRate(rate: Float) {
        ttsManager.speechRate = rate
        scheduleVoiceSettingsSync(debounceMs = 450L)
    }

    fun setPitch(newPitch: Float) {
        ttsManager.pitch = newPitch
        scheduleVoiceSettingsSync(debounceMs = 450L)
    }

    fun setVoicePersona(persona: VoicePersona) {
        ttsManager.setPersona(persona)
        scheduleVoiceSettingsSync()
    }

    fun previewVoicePersona(persona: VoicePersona) {
        isVoiceSessionActive = false
        speechManager.stopListening()
        if (isTtsSpeaking.value && selectedVoicePersona.value.id == persona.id) {
            ttsManager.stop()
        } else {
            ttsManager.previewPersona(persona)
            scheduleVoiceSettingsSync()
        }
    }

    fun testCustomVoiceSample(sampleText: String) {
        isVoiceSessionActive = false
        speechManager.stopListening()
        ttsManager.speak(sampleText)
    }

    fun setSystemVoice(voiceName: String?) {
        ttsManager.setSystemVoice(voiceName)
    }

    fun startListening() {
        isVoiceSessionActive = true
        ttsManager.stop()
        speechManager.startListening()
    }

    fun stopListening() {
        isVoiceSessionActive = false
        speechManager.stopListening()
    }

    fun endVoiceSession() {
        isVoiceSessionActive = false
        speechManager.stopListening()
    }

    fun clearSpeechError() {
        speechManager.clearError()
    }

    fun toggleVoiceListening() {
        if (speechState.value is SpeechState.Listening || speechState.value is SpeechState.Ready) {
            stopListening()
        } else {
            startListening()
        }
    }

    fun onUserSaid(text: String, fromVoice: Boolean = false) {
        val clean = text.trim()
        if (clean.isBlank()) return

        if (!fromVoice) {
            isVoiceSessionActive = false
        }

        val userMsg = ChatMessage(sender = MessageSender.USER, text = clean)
        _chatMessages.value = _chatMessages.value + userMsg

        val currentProducts = if (products.value.isNotEmpty()) products.value else PreloadedData.initialProducts
        val currentKnowledge = if (knowledgeBase.value.isNotEmpty()) knowledgeBase.value else PreloadedData.initialKnowledge
        val currentPronunciations = if (pronunciations.value.isNotEmpty()) pronunciations.value else PreloadedData.initialPronunciations

        val reply: BotReply = chatbotEngine.processQuery(
            userInput = clean,
            products = currentProducts,
            knowledgeBase = currentKnowledge,
            pronunciations = currentPronunciations
        )

        val botMsg = ChatMessage(
            sender = MessageSender.BOT,
            text = reply.replyText,
            matchedProduct = reply.matchedProduct,
            matchedSize = reply.matchedSize
        )
        _chatMessages.value = _chatMessages.value + botMsg

        if (reply.isUnanswered) {
            viewModelScope.launch {
                repository.logUnansweredQuery(clean)
            }
        }

        if (_isTtsEnabled.value) {
            ttsManager.speak(reply.replyText)
        }
    }

    fun speakMessage(message: ChatMessage) {
        if (_isTtsEnabled.value) {
            isVoiceSessionActive = false
            ttsManager.speak(message.text)
        }
    }

    fun stopSpeaking() {
        isVoiceSessionActive = false
        ttsManager.stop()
    }

    fun onBarcodeDetected(barcode: String) {
        viewModelScope.launch {
            isVoiceSessionActive = false
            val code = barcode.trim()
            val currentProducts = if (products.value.isNotEmpty()) products.value else PreloadedData.initialProducts
            val product = repository.getProductByBarcode(code) ?: currentProducts.find { it.barcode == code }
            if (product != null) {
                val sizeInfo = product.sizes.joinToString(", ") { "${it.sizeLabel} ${chatbotEngine.formatBengaliPrice(it.price)}" }
                val announcement = "ক্যামেরার মাধ্যমে ${product.name} সনাক্ত করা হয়েছে।\nউপলব্ধ সাইজ ও দর: $sizeInfo\n\nব্যবহার বিধি: ${product.usageInstructions}"
                val botMsg = ChatMessage(
                    sender = MessageSender.BOT,
                    text = announcement,
                    matchedProduct = product
                )
                _chatMessages.value = _chatMessages.value + botMsg
                if (_isTtsEnabled.value) {
                    ttsManager.speak("ক্যামেরায় সনাক্ত হয়েছে ${product.name}। ${product.name}-এর সাইজ ও দর: $sizeInfo")
                }
                _toastEvent.emit("${product.name} সনাক্ত হয়েছে!")
            } else {
                _toastEvent.emit("বারকোড $code - দোকানে কোনো পণ্য পাওয়া যায়নি।")
            }
        }
    }

    fun onProductDirectIdentify(product: Product) {
        isVoiceSessionActive = false
        val sizeInfo = product.sizes.joinToString(", ") { "${it.sizeLabel} ${chatbotEngine.formatBengaliPrice(it.price)}" }
        val text = "ক্যামেরায় পণ্য সনাক্ত: ${product.name} (${product.category})\nদরদাম: $sizeInfo\n\nব্যবহারের সঠিক নিয়ম:\n${product.usageInstructions}"
        val botMsg = ChatMessage(
            sender = MessageSender.BOT,
            text = text,
            matchedProduct = product
        )
        _chatMessages.value = _chatMessages.value + botMsg
        if (_isTtsEnabled.value) {
            ttsManager.speak("${product.name}। সাইজ ও দর: $sizeInfo")
        }
    }

    fun matchProductFromOcr(ocrText: String): OcrMatchResult? {
        val currentProducts = if (products.value.isNotEmpty()) products.value else PreloadedData.initialProducts
        val currentPronunciations = if (pronunciations.value.isNotEmpty()) pronunciations.value else PreloadedData.initialPronunciations
        return ocrProductMatcher.matchProduct(ocrText, currentProducts, currentPronunciations)
    }

    fun onProductOcrIdentify(match: OcrMatchResult) {
        isVoiceSessionActive = false
        val product = match.product
        val matchedSize = match.matchedSize
        val sizeInfo = product.sizes.joinToString(", ") { "${it.sizeLabel} ${chatbotEngine.formatBengaliPrice(it.price)}" }

        val chatText = buildString {
            append("বোতলের লেখা (OCR) পড়ে পণ্য সনাক্ত: ${product.name} (${product.category})\n")
            if (matchedSize != null) {
                append("${matchedSize.sizeLabel} সাইজের দাম: ${chatbotEngine.formatBengaliPrice(matchedSize.price)}\n")
                if (product.sizes.size > 1) {
                    append("অন্যান্য সাইজ ও দর: $sizeInfo\n")
                }
            } else if (sizeInfo.isNotBlank()) {
                append("দরদাম: $sizeInfo\n")
            }
            if (product.usageInstructions.isNotBlank()) {
                append("\nব্যবহার বিধি:\n${product.usageInstructions}")
            }
        }

        val botMsg = ChatMessage(
            sender = MessageSender.BOT,
            text = chatText,
            matchedProduct = product,
            matchedSize = matchedSize
        )
        _chatMessages.value = _chatMessages.value + botMsg

        if (_isTtsEnabled.value) {
            val speechText = if (matchedSize != null) {
                "বোতলের লেখা পড়ে সনাক্ত হয়েছে ${product.name}। ${matchedSize.sizeLabel} সাইজের দাম ${chatbotEngine.formatBengaliPrice(matchedSize.price)}। ব্যবহার বিধি: ${product.usageInstructions}"
            } else {
                "বোতলের লেখা পড়ে সনাক্ত হয়েছে ${product.name}। সাইজ ও দর: $sizeInfo। ব্যবহার বিধি: ${product.usageInstructions}"
            }
            ttsManager.speak(speechText)
        }
    }

    fun saveProductWithPronunciations(
        product: Product,
        pronunciationKeywords: List<String>,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.saveProductWithPronunciations(product, pronunciationKeywords)
            if (result.isSuccess) {
                _toastEvent.emit("পণ্য ও উচ্চারণ ডিকশনারি সংরক্ষিত হয়েছে!")
                onComplete()
            } else {
                _toastEvent.emit(
                    result.exceptionOrNull()?.message
                        ?: "এই নামের পণ্য ইতিমধ্যেই তালিকায় রয়েছে!"
                )
            }
        }
    }

    fun suggestPronunciations(productName: String): List<String> {
        return repository.derivePronunciationVariants(productName)
    }

    fun saveProduct(product: Product, onComplete: () -> Unit) {
        saveProductWithPronunciations(product, emptyList(), onComplete)
    }

    fun updateProductPricesBatch(
        updatedProducts: List<Product>,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            val updatedCount = repository.updateProductsBatch(updatedProducts)
            if (updatedCount > 0) {
                _toastEvent.emit("${updatedCount}টি পণ্যের দাম সফলভাবে আপডেট হয়েছে!")
            }
            onComplete()
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            repository.deleteProduct(product)
            _toastEvent.emit("${product.name} মুছে ফেলা হয়েছে।")
        }
    }

    fun saveKnowledge(entry: KnowledgeEntry, onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.saveKnowledge(entry)
            _toastEvent.emit("নলেজবেস সফলভাবে হালনাগাদ করা হয়েছে!")
            onComplete()
        }
    }

    fun deleteKnowledge(entry: KnowledgeEntry) {
        viewModelScope.launch {
            repository.deleteKnowledge(entry)
            _toastEvent.emit("নলেজ এন্ট্রি মুছে ফেলা হয়েছে।")
        }
    }

    fun savePronunciation(correction: PronunciationCorrection, onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.savePronunciation(correction)
            _toastEvent.emit("উচ্চারণ সংশোধন সফলভাবে সংরক্ষিত হয়েছে!")
            onComplete()
        }
    }

    fun deletePronunciation(correction: PronunciationCorrection) {
        viewModelScope.launch {
            repository.deletePronunciation(correction)
            _toastEvent.emit("'${correction.misheardWord}' উচ্চারণ রূপ মুছে ফেলা হয়েছে।")
        }
    }

    fun resolveUnansweredAsKnowledge(
        unanswered: UnansweredQuery,
        entry: KnowledgeEntry,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            repository.saveKnowledge(entry)
            repository.deleteUnansweredQuery(unanswered)
            _toastEvent.emit("নলেজবেসে যুক্ত হয়েছে ও শেখার তালিকা থেকে সরানো হয়েছে!")
            onComplete()
        }
    }

    fun resolveUnansweredAsPronunciation(
        unanswered: UnansweredQuery,
        correction: PronunciationCorrection,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            repository.savePronunciation(correction)
            repository.deleteUnansweredQuery(unanswered)
            _toastEvent.emit("উচ্চারণ ডিকশনারিতে যুক্ত হয়েছে ও শেখার তালিকা থেকে সরানো হয়েছে!")
            onComplete()
        }
    }

    fun deleteUnansweredQuery(query: UnansweredQuery) {
        viewModelScope.launch {
            repository.deleteUnansweredQuery(query)
            _toastEvent.emit("প্রশ্নটি শেখার তালিকা থেকে মুছে ফেলা হয়েছে।")
        }
    }

    fun clearAllUnansweredQueries() {
        viewModelScope.launch {
            repository.clearAllUnansweredQueries()
            _toastEvent.emit("সকল অজানা প্রশ্ন মুছে ফেলা হয়েছে।")
        }
    }

    fun autoGeneratePronunciationsWithAi() {
        viewModelScope.launch {
            val count = repository.autoGeneratePronunciationsWithAi()
            if (count > 0) {
                _toastEvent.emit("AI এর মাধ্যমে $count টি নতুন উচ্চারণ ও বানান রূপ তৈরি হয়েছে!")
            } else {
                _toastEvent.emit("সকল পণ্যের জন্য উচ্চারণ রূপ ইতিমধ্যেই ডিকশনারিতে যুক্ত রয়েছে।")
            }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            val result = repository.exportToUri(uri)
            if (result.isSuccess) {
                _toastEvent.emit("ব্যাকআপ সফলভাবে সংরক্ষণ করা হয়েছে (.backup)")
            } else {
                _toastEvent.emit("ব্যাকআপ তৈরিতে ত্রুটি: ${result.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun exportToInternalFile(onSuccess: (File) -> Unit) {
        viewModelScope.launch {
            try {
                val file = repository.exportToInternalBackupFile()
                _toastEvent.emit("ব্যাকআপ ফাইল তৈরি হয়েছে: ${file.name}")
                onSuccess(file)
            } catch (e: Exception) {
                _toastEvent.emit("ব্যাকআপ তৈরিতে সমস্যা: ${e.localizedMessage}")
            }
        }
    }

    fun restoreFromUri(uri: Uri) {
        viewModelScope.launch {
            isVoiceSessionActive = false
            val result = repository.restoreFromUri(uri)
            if (result.isSuccess) {
                val (prodCount, knowCount, pronCount) = result.getOrThrow()
                _toastEvent.emit("সফলভাবে $prodCount পণ্য, $knowCount নলেজ ও $pronCount উচ্চারণ রূপ পুনরুদ্ধার হয়েছে!")
                val restoreAnnounce = "আপনার ব্যাকআপ ফাইল থেকে সকল ডাটা সফলভাবে পুনরুদ্ধার করা হয়েছে। মোট $prodCount টি কীটনাশক পণ্য, $knowCount টি কৃষি পরামর্শ এবং $pronCount টি উচ্চারণ সংশোধন ডিকশনারি প্রস্তুত রয়েছে।"
                _chatMessages.value = _chatMessages.value + ChatMessage(
                    sender = MessageSender.SYSTEM,
                    text = restoreAnnounce
                )
                if (_isTtsEnabled.value) {
                    ttsManager.speak(restoreAnnounce)
                }
            } else {
                _toastEvent.emit("রিস্টোর ব্যর্থ: ${result.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        isVoiceSessionActive = false
        voiceSyncJob?.cancel()
        speechManager.destroy()
        ttsManager.shutdown()
    }
}
