package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import com.example.cloud.CloudKnowledgeEntry
import com.example.cloud.CloudProduct
import com.example.cloud.CloudPronunciationCorrection
import com.example.cloud.CloudUnansweredQuery
import com.example.cloud.CloudVoiceSettings
import com.example.cloud.FirestoreSyncRepository
import com.example.cloud.SyncStatus
import com.example.model.KnowledgeEntry
import com.example.model.Product
import com.example.model.ProductNameValidator
import com.example.model.ProductSize
import com.example.model.PronunciationCorrection
import com.example.model.UnansweredQuery
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class ShopRepository(
    context: Context,
    db: FirebaseFirestore,
    private val currentUserId: String
) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.getDatabase(appContext)
    private val productDao = database.productDao()
    private val knowledgeDao = database.knowledgeDao()
    private val pronunciationDao = database.pronunciationDao()
    private val unansweredQueryDao = database.unansweredQueryDao()
    private val cloudSync = FirestoreSyncRepository(db)

    val productsFlow: Flow<List<Product>> = productDao.getAllProductsFlow()
    val knowledgeFlow: Flow<List<KnowledgeEntry>> = knowledgeDao.getAllKnowledgeFlow()
    val pronunciationFlow: Flow<List<PronunciationCorrection>> = pronunciationDao.getAllCorrectionsFlow()
    val unansweredQueriesFlow: Flow<List<UnansweredQuery>> = unansweredQueryDao.getAllQueriesFlow()

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private var syncSupervisorJob: Job? = null
    @Volatile
    private var initialCloudBootstrapDone = false

    private val isCloudSyncEnabled: Boolean
        get() = currentUserId.isNotBlank()

    private fun generateSyncId(prefix: String): String {
        val cleanUuid = UUID.randomUUID().toString().replace("-", "")
        return "${prefix}_$cleanUuid"
    }

    private fun ensureValidSyncId(existing: String, prefix: String): String {
        val trimmed = existing.trim()
        return if (trimmed.isNotBlank() && VALID_ID_REGEX.matches(trimmed)) trimmed else generateSyncId(prefix)
    }

    suspend fun initializeIfNeeded() = withContext(Dispatchers.IO) {
        ensureLocalSyncIds()
        val existingProducts = productDao.getAllProducts()
        if (existingProducts.isEmpty()) {
            productDao.insertProducts(PreloadedData.initialProducts)
        }
        val existingKnowledge = knowledgeDao.getAllKnowledge()
        if (existingKnowledge.isEmpty()) {
            knowledgeDao.insertKnowledgeList(PreloadedData.initialKnowledge)
        }
        val existingPronunciations = pronunciationDao.getAllCorrections()
        if (existingPronunciations.isEmpty()) {
            pronunciationDao.insertCorrections(PreloadedData.initialPronunciations)
        }
    }

    private suspend fun ensureLocalSyncIds() {
        val products = productDao.getAllProducts()
        val presetProdByName = PreloadedData.initialProducts.associateBy { it.name.trim() }
        for (p in products) {
            if (p.syncId.isBlank() || !VALID_ID_REGEX.matches(p.syncId)) {
                val sid = presetProdByName[p.name.trim()]?.syncId ?: generateSyncId("prod")
                productDao.updateProduct(p.copy(syncId = sid))
            }
        }

        val knowledge = knowledgeDao.getAllKnowledge()
        val presetKnowByTopic = PreloadedData.initialKnowledge.associateBy { it.topic.trim() }
        for (k in knowledge) {
            if (k.syncId.isBlank() || !VALID_ID_REGEX.matches(k.syncId)) {
                val sid = presetKnowByTopic[k.topic.trim()]?.syncId ?: generateSyncId("know")
                knowledgeDao.updateKnowledge(k.copy(syncId = sid))
            }
        }

        val pronunciations = pronunciationDao.getAllCorrections()
        val presetPronByWord = PreloadedData.initialPronunciations.associateBy { it.misheardWord.trim() }
        for (pr in pronunciations) {
            if (pr.syncId.isBlank() || !VALID_ID_REGEX.matches(pr.syncId)) {
                val sid = presetPronByWord[pr.misheardWord.trim()]?.syncId ?: generateSyncId("pron")
                pronunciationDao.updateCorrection(pr.copy(syncId = sid))
            }
        }

        val unanswered = unansweredQueryDao.getAllQueries()
        for (uq in unanswered) {
            if (uq.syncId.isBlank() || !VALID_ID_REGEX.matches(uq.syncId)) {
                unansweredQueryDao.updateQuery(uq.copy(syncId = generateSyncId("uq")))
            }
        }
    }

    fun startRealtimeSync(
        scope: CoroutineScope,
        onRemoteVoiceSettings: (CloudVoiceSettings) -> Unit
    ) {
        if (currentUserId.isBlank()) return
        syncSupervisorJob?.cancel()

        val parentJob = Job()
        syncSupervisorJob = parentJob

        scope.launch(Dispatchers.IO + parentJob) {
            _syncStatus.value = SyncStatus.Syncing
            ensureLocalSyncIds()

            // Initial smart bootstrap / merge before attaching deletion-capable reconciliation
            val bootstrapResult = cloudSync.fetchAllOnce(currentUserId)
            if (bootstrapResult.isSuccess) {
                val bundle = bootstrapResult.getOrThrow()
                val cloudEmpty = bundle.products.isEmpty() &&
                    bundle.knowledge.isEmpty() &&
                    bundle.pronunciations.isEmpty() &&
                    bundle.unansweredQueries.isEmpty()

                if (cloudEmpty) {
                    initializeIfNeeded()
                    pushAllLocalToCloud()
                } else {
                    // Merge any non-preset local records that do not yet exist in cloud
                    val cloudProdIds = bundle.products.map { it.id }.toSet()
                    val cloudKnowIds = bundle.knowledge.map { it.id }.toSet()
                    val cloudPronIds = bundle.pronunciations.map { it.id }.toSet()
                    val cloudUqIds = bundle.unansweredQueries.map { it.id }.toSet()

                    for (localProd in productDao.getAllProducts()) {
                        if (!localProd.syncId.startsWith("preset_") && !cloudProdIds.contains(localProd.syncId)) {
                            cloudSync.upsertProduct(currentUserId, localProd)
                        }
                    }
                    for (localKnow in knowledgeDao.getAllKnowledge()) {
                        if (!localKnow.syncId.startsWith("preset_") && !cloudKnowIds.contains(localKnow.syncId)) {
                            cloudSync.upsertKnowledge(currentUserId, localKnow)
                        }
                    }
                    for (localPron in pronunciationDao.getAllCorrections()) {
                        if (!localPron.syncId.startsWith("preset_") && !cloudPronIds.contains(localPron.syncId)) {
                            cloudSync.upsertPronunciation(currentUserId, localPron)
                        }
                    }
                    for (localUq in unansweredQueryDao.getAllQueries()) {
                        if (!cloudUqIds.contains(localUq.syncId)) {
                            cloudSync.upsertUnansweredQuery(currentUserId, localUq)
                        }
                    }

                    reconcileProductsFromCloud(bundle.products)
                    reconcileKnowledgeFromCloud(bundle.knowledge)
                    reconcilePronunciationsFromCloud(bundle.pronunciations)
                    reconcileUnansweredFromCloud(bundle.unansweredQueries)
                    bundle.voiceSettings?.let { onRemoteVoiceSettings(it) }
                }
                initialCloudBootstrapDone = true
                _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
            } else {
                initializeIfNeeded()
                val err = bootstrapResult.exceptionOrNull()
                _syncStatus.value = SyncStatus.Error(err?.localizedMessage ?: "অফলাইন মোড — সংযোগ পেলে সিঙ্ক হবে")
            }

            // Attach 5 real-time Firestore snapshot listeners
            launch {
                cloudSync.observeProducts(currentUserId)
                    .catch { error -> handleStreamError(error) }
                    .collect { list ->
                        if (initialCloudBootstrapDone || list.isNotEmpty()) {
                            initialCloudBootstrapDone = true
                            reconcileProductsFromCloud(list)
                            _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
                        }
                    }
            }

            launch {
                cloudSync.observeKnowledge(currentUserId)
                    .catch { error -> handleStreamError(error) }
                    .collect { list ->
                        if (initialCloudBootstrapDone || list.isNotEmpty()) {
                            reconcileKnowledgeFromCloud(list)
                            _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
                        }
                    }
            }

            launch {
                cloudSync.observePronunciations(currentUserId)
                    .catch { error -> handleStreamError(error) }
                    .collect { list ->
                        if (initialCloudBootstrapDone || list.isNotEmpty()) {
                            reconcilePronunciationsFromCloud(list)
                            _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
                        }
                    }
            }

            launch {
                cloudSync.observeUnansweredQueries(currentUserId)
                    .catch { error -> handleStreamError(error) }
                    .collect { list ->
                        if (initialCloudBootstrapDone || list.isNotEmpty()) {
                            reconcileUnansweredFromCloud(list)
                            _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
                        }
                    }
            }

            launch {
                cloudSync.observeVoiceSettings(currentUserId)
                    .catch { error -> handleStreamError(error) }
                    .collect { settings ->
                        if (settings != null) {
                            onRemoteVoiceSettings(settings)
                            _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
                        }
                    }
            }
        }
    }

    private fun handleStreamError(error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Realtime sync stream error", root)
        _syncStatus.value = SyncStatus.Error(root.localizedMessage ?: "সিঙ্ক সংযোগ বিঘ্নিত হয়েছে")
    }

    suspend fun stopSync() {
        withContext(NonCancellable) {
            syncSupervisorJob?.cancelAndJoin()
            syncSupervisorJob = null
        }
    }

    suspend fun syncNow(): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isCloudSyncEnabled) {
            return@withContext Result.failure(IllegalStateException("অফলাইন মোড চালু আছে — সিঙ্ক করতে Google লগইন করুন।"))
        }
        _syncStatus.value = SyncStatus.Syncing
        ensureLocalSyncIds()
        val result = cloudSync.fetchAllOnce(currentUserId)
        if (result.isSuccess) {
            val bundle = result.getOrThrow()
            if (bundle.products.isEmpty() && bundle.knowledge.isEmpty() && bundle.pronunciations.isEmpty() && bundle.unansweredQueries.isEmpty()) {
                initializeIfNeeded()
                pushAllLocalToCloud()
            } else {
                if (!initialCloudBootstrapDone) {
                    val cloudProdIds = bundle.products.map { it.id }.toSet()
                    val cloudKnowIds = bundle.knowledge.map { it.id }.toSet()
                    val cloudPronIds = bundle.pronunciations.map { it.id }.toSet()
                    val cloudUqIds = bundle.unansweredQueries.map { it.id }.toSet()

                    for (localProd in productDao.getAllProducts()) {
                        if (!localProd.syncId.startsWith("preset_") && !cloudProdIds.contains(localProd.syncId)) {
                            cloudSync.upsertProduct(currentUserId, localProd)
                        }
                    }
                    for (localKnow in knowledgeDao.getAllKnowledge()) {
                        if (!localKnow.syncId.startsWith("preset_") && !cloudKnowIds.contains(localKnow.syncId)) {
                            cloudSync.upsertKnowledge(currentUserId, localKnow)
                        }
                    }
                    for (localPron in pronunciationDao.getAllCorrections()) {
                        if (!localPron.syncId.startsWith("preset_") && !cloudPronIds.contains(localPron.syncId)) {
                            cloudSync.upsertPronunciation(currentUserId, localPron)
                        }
                    }
                    for (localUq in unansweredQueryDao.getAllQueries()) {
                        if (!cloudUqIds.contains(localUq.syncId)) {
                            cloudSync.upsertUnansweredQuery(currentUserId, localUq)
                        }
                    }
                }
                reconcileProductsFromCloud(bundle.products)
                reconcileKnowledgeFromCloud(bundle.knowledge)
                reconcilePronunciationsFromCloud(bundle.pronunciations)
                reconcileUnansweredFromCloud(bundle.unansweredQueries)
            }
            initialCloudBootstrapDone = true
            _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
            Result.success(Unit)
        } else {
            val err = result.exceptionOrNull() ?: Exception("সিঙ্ক ব্যর্থ হয়েছে")
            _syncStatus.value = SyncStatus.Error(err.localizedMessage ?: "সিঙ্ক ব্যর্থ হয়েছে")
            Result.failure(err)
        }
    }

    private suspend fun pushAllLocalToCloud() {
        for (p in productDao.getAllProducts()) {
            cloudSync.upsertProduct(currentUserId, p)
        }
        for (k in knowledgeDao.getAllKnowledge()) {
            cloudSync.upsertKnowledge(currentUserId, k)
        }
        for (pr in pronunciationDao.getAllCorrections()) {
            cloudSync.upsertPronunciation(currentUserId, pr)
        }
        for (uq in unansweredQueryDao.getAllQueries()) {
            cloudSync.upsertUnansweredQuery(currentUserId, uq)
        }
    }

    private suspend fun reconcileProductsFromCloud(cloudList: List<CloudProduct>) {
        database.withTransaction {
            val existingBySyncId = productDao.getAllProducts().associateBy { it.syncId }
            val incomingSyncIds = cloudList.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }.toSet()

            for (cloud in cloudList) {
                if (cloud.id.isBlank()) continue
                val existing = existingBySyncId[cloud.id]
                val mapped = FirestoreSyncRepository.toLocalProduct(
                    cloud = cloud,
                    existingLocalId = existing?.id ?: 0L,
                    existingLocalImage = existing?.imageBase64OrUri ?: ""
                )
                if (existing == null) {
                    productDao.insertProduct(mapped)
                } else if (existing != mapped) {
                    productDao.updateProduct(mapped)
                }
            }

            if (initialCloudBootstrapDone) {
                for ((syncId, local) in existingBySyncId) {
                    if (syncId.isNotBlank() && !incomingSyncIds.contains(syncId)) {
                        productDao.deleteProduct(local)
                    }
                }
            }
        }
    }

    private suspend fun reconcileKnowledgeFromCloud(cloudList: List<CloudKnowledgeEntry>) {
        database.withTransaction {
            val existingBySyncId = knowledgeDao.getAllKnowledge().associateBy { it.syncId }
            val incomingSyncIds = cloudList.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }.toSet()

            for (cloud in cloudList) {
                if (cloud.id.isBlank()) continue
                val existing = existingBySyncId[cloud.id]
                val mapped = FirestoreSyncRepository.toLocalKnowledge(
                    cloud = cloud,
                    existingLocalId = existing?.id ?: 0L
                )
                if (existing == null) {
                    knowledgeDao.insertKnowledge(mapped)
                } else if (existing != mapped) {
                    knowledgeDao.updateKnowledge(mapped)
                }
            }

            if (initialCloudBootstrapDone) {
                for ((syncId, local) in existingBySyncId) {
                    if (syncId.isNotBlank() && !incomingSyncIds.contains(syncId)) {
                        knowledgeDao.deleteKnowledge(local)
                    }
                }
            }
        }
    }

    private suspend fun reconcilePronunciationsFromCloud(cloudList: List<CloudPronunciationCorrection>) {
        database.withTransaction {
            val productsByName = productDao.getAllProducts().associateBy { it.name.trim() }
            val existingBySyncId = pronunciationDao.getAllCorrections().associateBy { it.syncId }
            val incomingSyncIds = cloudList.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }.toSet()

            for (cloud in cloudList) {
                if (cloud.id.isBlank()) continue
                val existing = existingBySyncId[cloud.id]
                val resolvedProdId = existing?.productId ?: productsByName[cloud.correctProductName.trim()]?.id
                val mapped = FirestoreSyncRepository.toLocalPronunciation(
                    cloud = cloud,
                    existingLocalId = existing?.id ?: 0L,
                    resolvedProductId = resolvedProdId
                )
                if (existing == null) {
                    pronunciationDao.insertCorrection(mapped)
                } else if (existing != mapped) {
                    pronunciationDao.updateCorrection(mapped)
                }
            }

            if (initialCloudBootstrapDone) {
                for ((syncId, local) in existingBySyncId) {
                    if (syncId.isNotBlank() && !incomingSyncIds.contains(syncId)) {
                        pronunciationDao.deleteCorrection(local)
                    }
                }
            }
        }
    }

    private suspend fun reconcileUnansweredFromCloud(cloudList: List<CloudUnansweredQuery>) {
        database.withTransaction {
            val existingBySyncId = unansweredQueryDao.getAllQueries().associateBy { it.syncId }
            val incomingSyncIds = cloudList.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }.toSet()

            for (cloud in cloudList) {
                if (cloud.id.isBlank()) continue
                val existing = existingBySyncId[cloud.id]
                val mapped = FirestoreSyncRepository.toLocalUnansweredQuery(
                    cloud = cloud,
                    existingLocalId = existing?.id ?: 0L
                )
                if (existing == null) {
                    unansweredQueryDao.insertQuery(mapped)
                } else if (existing != mapped) {
                    unansweredQueryDao.updateQuery(mapped)
                }
            }

            if (initialCloudBootstrapDone) {
                for ((syncId, local) in existingBySyncId) {
                    if (syncId.isNotBlank() && !incomingSyncIds.contains(syncId)) {
                        unansweredQueryDao.deleteQuery(local)
                    }
                }
            }
        }
    }

    suspend fun syncVoiceSettings(
        personaId: String,
        speechRate: Float,
        pitch: Float,
        ttsEnabled: Boolean,
        continuousVoiceMode: Boolean
    ) = withContext(Dispatchers.IO) {
        if (currentUserId.isBlank()) return@withContext
        _syncStatus.value = SyncStatus.Syncing
        val res = cloudSync.upsertVoiceSettings(
            uid = currentUserId,
            personaId = personaId,
            speechRate = speechRate,
            pitch = pitch,
            ttsEnabled = ttsEnabled,
            continuousVoiceMode = continuousVoiceMode
        )
        updateSyncStatusFromResult(res)
    }

    private fun updateSyncStatusFromResult(result: Result<Unit>) {
        if (result.isSuccess) {
            _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
        } else {
            val err = result.exceptionOrNull()
            _syncStatus.value = SyncStatus.Error(err?.localizedMessage ?: "ক্লাউড সিঙ্ক ব্যর্থ হয়েছে")
        }
    }

    suspend fun getAllProducts(): List<Product> = withContext(Dispatchers.IO) {
        productDao.getAllProducts()
    }

    suspend fun getProductById(id: Long): Product? = withContext(Dispatchers.IO) {
        productDao.getProductById(id)
    }

    suspend fun getProductByBarcode(barcode: String): Product? = withContext(Dispatchers.IO) {
        productDao.getProductByBarcode(barcode.trim())
    }

    suspend fun saveProduct(product: Product): Result<Long> = withContext(Dispatchers.IO) {
        val cleanName = ProductNameValidator.sanitizeDisplayName(product.name)
        if (cleanName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("পণ্যের নাম খালি রাখা যাবে না।"))
        }
        val existingProducts = productDao.getAllProducts()
        if (ProductNameValidator.isDuplicateProductName(cleanName, existingProducts, excludingProductId = product.id)) {
            return@withContext Result.failure(
                IllegalStateException("এই নামের পণ্য ইতিমধ্যেই তালিকায় রয়েছে — একই নামে নতুন পণ্য যোগ করা যাবে না।")
            )
        }

        val syncId = ensureValidSyncId(product.syncId, "prod")
        val target = product.copy(name = cleanName, syncId = syncId)
        val localId = if (target.id == 0L) {
            productDao.insertProduct(target)
        } else {
            productDao.updateProduct(target)
            target.id
        }
        if (isCloudSyncEnabled) {
            _syncStatus.value = SyncStatus.Syncing
            updateSyncStatusFromResult(cloudSync.upsertProduct(currentUserId, target.copy(id = localId)))
        }
        Result.success(localId)
    }

    suspend fun updateProductsBatch(updatedProducts: List<Product>): Int = withContext(Dispatchers.IO) {
        if (updatedProducts.isEmpty()) return@withContext 0
        val targets = updatedProducts.map { prod ->
            prod.copy(syncId = ensureValidSyncId(prod.syncId, "prod"))
        }
        database.withTransaction {
            for (target in targets) {
                productDao.updateProduct(target)
            }
        }
        if (isCloudSyncEnabled) {
            _syncStatus.value = SyncStatus.Syncing
            var lastResult: Result<Unit> = Result.success(Unit)
            for (target in targets) {
                lastResult = cloudSync.upsertProduct(currentUserId, target)
            }
            updateSyncStatusFromResult(lastResult)
        }
        targets.size
    }

    suspend fun saveProductWithPronunciations(
        product: Product,
        pronunciationKeywords: List<String>
    ): Result<Long> = withContext(Dispatchers.IO) {
        val cleanName = ProductNameValidator.sanitizeDisplayName(product.name)
        if (cleanName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("পণ্যের নাম খালি রাখা যাবে না।"))
        }
        val existingProducts = productDao.getAllProducts()
        if (ProductNameValidator.isDuplicateProductName(cleanName, existingProducts, excludingProductId = product.id)) {
            return@withContext Result.failure(
                IllegalStateException("এই নামের পণ্য ইতিমধ্যেই তালিকায় রয়েছে — একই নামে নতুন পণ্য যোগ করা যাবে না।")
            )
        }

        val syncId = ensureValidSyncId(product.syncId, "prod")
        val targetProduct = product.copy(name = cleanName, syncId = syncId)
        val targetId = if (targetProduct.id == 0L) {
            productDao.insertProduct(targetProduct)
        } else {
            productDao.updateProduct(targetProduct)
            targetProduct.id
        }

        val oldCorrections = pronunciationDao.getCorrectionsForProduct(targetId, targetProduct.name)
        pronunciationDao.deleteCorrectionsForProduct(targetId, targetProduct.name)

        val cleanKeywords = pronunciationKeywords
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val newCorrections = cleanKeywords.map { kw ->
            val oldMatch = oldCorrections.find { it.misheardWord.equals(kw, ignoreCase = true) }
            PronunciationCorrection(
                misheardWord = kw,
                correctProductName = targetProduct.name,
                productId = targetId,
                notes = "পণ্য সংরক্ষণ হতে যুক্ত",
                isAutoGenerated = false,
                syncId = ensureValidSyncId(oldMatch?.syncId ?: "", "pron")
            )
        }
        if (newCorrections.isNotEmpty()) {
            pronunciationDao.insertCorrections(newCorrections)
        }

        if (isCloudSyncEnabled) {
            _syncStatus.value = SyncStatus.Syncing
            val prodRes = cloudSync.upsertProduct(currentUserId, targetProduct.copy(id = targetId))
            val newSyncIds = newCorrections.map { it.syncId }.toSet()
            for (old in oldCorrections) {
                if (old.syncId.isNotBlank() && !newSyncIds.contains(old.syncId)) {
                    cloudSync.deletePronunciation(currentUserId, old.syncId)
                }
            }
            for (corr in newCorrections) {
                cloudSync.upsertPronunciation(currentUserId, corr)
            }
            updateSyncStatusFromResult(prodRes)
        }

        Result.success(targetId)
    }

    suspend fun deleteProduct(product: Product) = withContext(Dispatchers.IO) {
        val linked = pronunciationDao.getCorrectionsForProduct(product.id, product.name)
        productDao.deleteProduct(product)
        pronunciationDao.deleteCorrectionsForProduct(product.id, product.name)

        if (isCloudSyncEnabled) {
            _syncStatus.value = SyncStatus.Syncing
            var lastResult: Result<Unit> = Result.success(Unit)
            if (product.syncId.isNotBlank()) {
                lastResult = cloudSync.deleteProduct(currentUserId, product.syncId)
            }
            for (corr in linked) {
                if (corr.syncId.isNotBlank()) {
                    cloudSync.deletePronunciation(currentUserId, corr.syncId)
                }
            }
            updateSyncStatusFromResult(lastResult)
        }
    }

    suspend fun deleteProductById(id: Long) = withContext(Dispatchers.IO) {
        val prod = productDao.getProductById(id)
        if (prod != null) {
            deleteProduct(prod)
        } else {
            productDao.deleteProductById(id)
        }
    }

    suspend fun getAllKnowledge(): List<KnowledgeEntry> = withContext(Dispatchers.IO) {
        knowledgeDao.getAllKnowledge()
    }

    suspend fun saveKnowledge(entry: KnowledgeEntry): Long = withContext(Dispatchers.IO) {
        val syncId = ensureValidSyncId(entry.syncId, "know")
        val target = entry.copy(syncId = syncId)
        val localId = if (target.id == 0L) {
            knowledgeDao.insertKnowledge(target)
        } else {
            knowledgeDao.updateKnowledge(target)
            target.id
        }
        if (isCloudSyncEnabled) {
            _syncStatus.value = SyncStatus.Syncing
            updateSyncStatusFromResult(cloudSync.upsertKnowledge(currentUserId, target.copy(id = localId)))
        }
        localId
    }

    suspend fun deleteKnowledge(entry: KnowledgeEntry) = withContext(Dispatchers.IO) {
        knowledgeDao.deleteKnowledge(entry)
        if (isCloudSyncEnabled && entry.syncId.isNotBlank()) {
            _syncStatus.value = SyncStatus.Syncing
            updateSyncStatusFromResult(cloudSync.deleteKnowledge(currentUserId, entry.syncId))
        }
    }

    suspend fun deleteKnowledgeById(id: Long) = withContext(Dispatchers.IO) {
        val entry = knowledgeDao.getKnowledgeById(id)
        if (entry != null) {
            deleteKnowledge(entry)
        } else {
            knowledgeDao.deleteKnowledgeById(id)
        }
    }

    suspend fun getAllPronunciations(): List<PronunciationCorrection> = withContext(Dispatchers.IO) {
        pronunciationDao.getAllCorrections()
    }

    suspend fun savePronunciation(correction: PronunciationCorrection): Long = withContext(Dispatchers.IO) {
        val syncId = ensureValidSyncId(correction.syncId, "pron")
        val target = correction.copy(syncId = syncId)
        val localId = if (target.id == 0L) {
            pronunciationDao.insertCorrection(target)
        } else {
            pronunciationDao.updateCorrection(target)
            target.id
        }
        if (isCloudSyncEnabled) {
            _syncStatus.value = SyncStatus.Syncing
            updateSyncStatusFromResult(cloudSync.upsertPronunciation(currentUserId, target.copy(id = localId)))
        }
        localId
    }

    suspend fun deletePronunciation(correction: PronunciationCorrection) = withContext(Dispatchers.IO) {
        pronunciationDao.deleteCorrection(correction)
        if (isCloudSyncEnabled && correction.syncId.isNotBlank()) {
            _syncStatus.value = SyncStatus.Syncing
            updateSyncStatusFromResult(cloudSync.deletePronunciation(currentUserId, correction.syncId))
        }
    }

    suspend fun deletePronunciationById(id: Long) = withContext(Dispatchers.IO) {
        val item = pronunciationDao.getCorrectionById(id)
        if (item != null) {
            deletePronunciation(item)
        } else {
            pronunciationDao.deleteCorrectionById(id)
        }
    }

    suspend fun logUnansweredQuery(queryText: String) = withContext(Dispatchers.IO) {
        val clean = queryText.trim()
        if (clean.length < 2) return@withContext
        val existing = unansweredQueryDao.findByText(clean)
        val target = if (existing != null) {
            val updated = existing.copy(
                askCount = existing.askCount + 1,
                lastAskedAt = System.currentTimeMillis(),
                syncId = ensureValidSyncId(existing.syncId, "uq")
            )
            unansweredQueryDao.updateQuery(updated)
            updated
        } else {
            val created = UnansweredQuery(
                queryText = clean,
                askCount = 1,
                lastAskedAt = System.currentTimeMillis(),
                syncId = generateSyncId("uq")
            )
            val newId = unansweredQueryDao.insertQuery(created)
            created.copy(id = newId)
        }
        if (isCloudSyncEnabled) {
            cloudSync.upsertUnansweredQuery(currentUserId, target)
        }
    }

    suspend fun deleteUnansweredQuery(query: UnansweredQuery) = withContext(Dispatchers.IO) {
        unansweredQueryDao.deleteQuery(query)
        if (isCloudSyncEnabled && query.syncId.isNotBlank()) {
            _syncStatus.value = SyncStatus.Syncing
            updateSyncStatusFromResult(cloudSync.deleteUnansweredQuery(currentUserId, query.syncId))
        }
    }

    suspend fun clearAllUnansweredQueries() = withContext(Dispatchers.IO) {
        val all = unansweredQueryDao.getAllQueries()
        unansweredQueryDao.clearAll()
        if (isCloudSyncEnabled) {
            _syncStatus.value = SyncStatus.Syncing
            var lastResult: Result<Unit> = Result.success(Unit)
            for (q in all) {
                if (q.syncId.isNotBlank()) {
                    lastResult = cloudSync.deleteUnansweredQuery(currentUserId, q.syncId)
                }
            }
            updateSyncStatusFromResult(lastResult)
        }
    }

    fun derivePronunciationVariants(productName: String): List<String> {
        val trimmed = productName.trim()
        if (trimmed.isBlank()) return emptyList()

        val candidates = mutableSetOf<String>()
        val baseName = trimmed.split(" ").firstOrNull()?.trim() ?: trimmed
        val fullNameWithoutNumber = trimmed
            .replace(Regex("[০-৯0-9]+\\s*(এসসি|ইসি|ডব্লিউপি|ডব্লিউজি|এফএফ|এমএল)"), "")
            .trim()

        if (baseName.length >= 3 && !baseName.equals(trimmed, ignoreCase = true)) {
            candidates.add(baseName)
        }
        if (fullNameWithoutNumber.isNotBlank() && !fullNameWithoutNumber.equals(trimmed, ignoreCase = true)) {
            candidates.add(fullNameWithoutNumber)
        }

        val pool = (setOf(baseName, fullNameWithoutNumber) + candidates).filter { it.isNotBlank() && it.length >= 2 }
        for (item in pool) {
            if (item.contains("ভ")) candidates.add(item.replace("ভ", "ব"))
            if (item.contains("ব") && !item.contains("ভ")) candidates.add(item.replace("ব", "ভ"))

            if (item.contains("ট")) {
                candidates.add(item.replace("ট", "ত"))
                candidates.add(item.replace("ট", "ত্র"))
            }

            if (item.contains("ড")) candidates.add(item.replace("ড", "দ"))
            if (item.contains("র")) candidates.add(item.replace("র", "ড়"))
            if (item.contains("ফ")) candidates.add(item.replace("ফ", "প"))

            if (item.startsWith("করা")) {
                candidates.add(item.replaceFirst("করা", "কোরা"))
                candidates.add(item.replaceFirst("করা", "কারা"))
                candidates.add(item.replaceFirst("করা", "ক্যারা"))
            } else if (item.startsWith("ক") && !item.startsWith("কো") && !item.startsWith("কা")) {
                candidates.add(item.replaceFirst("ক", "কো"))
                candidates.add(item.replaceFirst("ক", "কা"))
            }

            if (item.contains("টো")) candidates.add(item.replace("টো", "টু"))
            if (item.contains("টু")) candidates.add(item.replace("টু", "টো"))
            if (item.contains("রে")) candidates.add(item.replace("রে", "রি"))
            if (item.contains("রি")) candidates.add(item.replace("রি", "রে"))
            if (item.contains("টে")) candidates.add(item.replace("টে", "তি"))
            if (item.contains("স্টার")) {
                candidates.add(item.replace("স্টার", "স্টর"))
                candidates.add(item.replace("স্টার", "স্টের"))
            }
            if (item.contains("মেক")) {
                candidates.add(item.replace("মেক", "মেট"))
                candidates.add(item.replace("মেক", "ম্যাক"))
            }
            if (item.contains("ভ্যাক্স")) {
                candidates.add(item.replace("ভ্যাক্স", "বক্স"))
                candidates.add(item.replace("ভ্যাক্স", "বেক্স"))
                candidates.add(item.replace("ভ্যাক্স", "ভেক্স"))
            }
            if (item.contains("প্রো")) {
                candidates.add(item.replace("প্রো", "প্র"))
                candidates.add(item.replace("প্রো", "পরো"))
            }
            if (item.startsWith("স্কো") || item.startsWith("স্ক")) {
                candidates.add("ই$item")
                candidates.add("ইস${item.removePrefix("স্")}")
            }
        }

        return candidates
            .map { it.trim() }
            .filter { it.length >= 3 && !it.equals(trimmed, ignoreCase = true) }
            .distinct()
    }

    suspend fun autoGeneratePronunciationsWithAi(): Int = withContext(Dispatchers.IO) {
        val products = productDao.getAllProducts()
        val existing = pronunciationDao.getAllCorrections()
        val existingWords = existing.map { it.misheardWord.trim().lowercase() }.toSet()

        val generatedList = mutableListOf<PronunciationCorrection>()

        for (prod in products) {
            val variants = derivePronunciationVariants(prod.name)
            for (cleanCand in variants) {
                if (!existingWords.contains(cleanCand.lowercase()) &&
                    generatedList.none { it.misheardWord.equals(cleanCand, ignoreCase = true) }
                ) {
                    generatedList.add(
                        PronunciationCorrection(
                            misheardWord = cleanCand,
                            correctProductName = prod.name,
                            productId = prod.id,
                            notes = "AI জেনারেটেড ধ্বনিগত বিকল্প",
                            isAutoGenerated = true,
                            syncId = generateSyncId("pron")
                        )
                    )
                }
            }
        }

        if (generatedList.isNotEmpty()) {
            pronunciationDao.insertCorrections(generatedList)
            if (isCloudSyncEnabled) {
                _syncStatus.value = SyncStatus.Syncing
                var lastResult: Result<Unit> = Result.success(Unit)
                for (corr in generatedList) {
                    lastResult = cloudSync.upsertPronunciation(currentUserId, corr)
                }
                updateSyncStatusFromResult(lastResult)
            }
        }
        generatedList.size
    }

    suspend fun generateBackupJson(): String = withContext(Dispatchers.IO) {
        val products = productDao.getAllProducts()
        val knowledge = knowledgeDao.getAllKnowledge()
        val pronunciations = pronunciationDao.getAllCorrections()
        val dateFormat = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.getDefault())

        val root = JSONObject()
        root.put("version", 2)
        root.put("shopName", "রাব্বানী ট্রেডার্স")
        root.put("exportDate", dateFormat.format(Date()))

        val prodArray = JSONArray()
        for (p in products) {
            val pObj = JSONObject()
            pObj.put("id", p.id)
            pObj.put("syncId", p.syncId)
            pObj.put("name", p.name)
            pObj.put("genericName", p.genericName)
            pObj.put("category", p.category)
            pObj.put("usageInstructions", p.usageInstructions)
            pObj.put("targetPests", p.targetPests)
            pObj.put("description", p.description)
            pObj.put("barcode", p.barcode)
            pObj.put("imageBase64OrUri", p.imageBase64OrUri)
            pObj.put("createdAt", p.createdAt)

            val sizeArray = JSONArray()
            for (s in p.sizes) {
                val sObj = JSONObject()
                sObj.put("sizeLabel", s.sizeLabel)
                sObj.put("price", s.price)
                sObj.put("stockCount", s.stockCount)
                sizeArray.put(sObj)
            }
            pObj.put("sizes", sizeArray)
            prodArray.put(pObj)
        }
        root.put("products", prodArray)

        val knowArray = JSONArray()
        for (k in knowledge) {
            val kObj = JSONObject()
            kObj.put("id", k.id)
            kObj.put("syncId", k.syncId)
            kObj.put("topic", k.topic)
            kObj.put("question", k.question)
            kObj.put("answer", k.answer)
            kObj.put("crop", k.crop)
            kObj.put("pestOrDisease", k.pestOrDisease)
            kObj.put("keywords", JSONArray(k.keywords))
            kObj.put("updatedAt", k.updatedAt)
            knowArray.put(kObj)
        }
        root.put("knowledgeBase", knowArray)

        val pronArray = JSONArray()
        for (pr in pronunciations) {
            val prObj = JSONObject()
            prObj.put("id", pr.id)
            prObj.put("syncId", pr.syncId)
            prObj.put("misheardWord", pr.misheardWord)
            prObj.put("correctProductName", pr.correctProductName)
            if (pr.productId != null) prObj.put("productId", pr.productId)
            prObj.put("notes", pr.notes)
            prObj.put("isAutoGenerated", pr.isAutoGenerated)
            prObj.put("createdAt", pr.createdAt)
            pronArray.put(prObj)
        }
        root.put("pronunciationDictionary", pronArray)

        val unansweredList = unansweredQueryDao.getAllQueries()
        val unansweredArray = JSONArray()
        for (uq in unansweredList) {
            val uqObj = JSONObject()
            uqObj.put("id", uq.id)
            uqObj.put("syncId", uq.syncId)
            uqObj.put("queryText", uq.queryText)
            uqObj.put("askCount", uq.askCount)
            uqObj.put("lastAskedAt", uq.lastAskedAt)
            unansweredArray.put(uqObj)
        }
        root.put("unansweredQueries", unansweredArray)

        root.toString(2)
    }

    suspend fun exportToInternalBackupFile(): File = withContext(Dispatchers.IO) {
        val json = generateBackupJson()
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val backupDir = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "backups")
        if (!backupDir.exists()) backupDir.mkdirs()

        val file = File(backupDir, "rabbani_traders_$timestamp.backup")
        file.writeText(json)
        file
    }

    suspend fun exportToUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val json = generateBackupJson()
            val out = appContext.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(Exception("ফাইলে লেখা সম্ভব হয়নি।"))
            out.use { outputStream ->
                OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(json)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreFromUri(uri: Uri): Result<Triple<Int, Int, Int>> = withContext(Dispatchers.IO) {
        try {
            val content = appContext.contentResolver.openInputStream(uri)?.use { inputStream ->
                BufferedReader(InputStreamReader(inputStream)).use { reader ->
                    reader.readText()
                }
            } ?: return@withContext Result.failure(Exception("ফাইল পড়া সম্ভব হয়নি।"))

            val root = JSONObject(content)
            val prodArray = root.optJSONArray("products") ?: JSONArray()
            val parsedProducts = mutableListOf<Product>()

            for (i in 0 until prodArray.length()) {
                val pObj = prodArray.getJSONObject(i)
                val sizesList = mutableListOf<ProductSize>()
                val sizeArr = pObj.optJSONArray("sizes")
                if (sizeArr != null) {
                    for (j in 0 until sizeArr.length()) {
                        val sObj = sizeArr.getJSONObject(j)
                        sizesList.add(
                            ProductSize(
                                sizeLabel = sObj.optString("sizeLabel", ""),
                                price = sObj.optDouble("price", 0.0),
                                stockCount = sObj.optInt("stockCount", 0)
                            )
                        )
                    }
                }
                val prodName = pObj.optString("name", "").trim()
                if (prodName.isNotBlank()) {
                    parsedProducts.add(
                        Product(
                            id = pObj.optLong("id", 0L),
                            name = prodName,
                            genericName = pObj.optString("genericName", ""),
                            category = pObj.optString("category", "কীটনাশক"),
                            sizes = sizesList,
                            usageInstructions = pObj.optString("usageInstructions", ""),
                            targetPests = pObj.optString("targetPests", ""),
                            description = pObj.optString("description", ""),
                            barcode = pObj.optString("barcode", ""),
                            imageBase64OrUri = pObj.optString("imageBase64OrUri", ""),
                            createdAt = pObj.optLong("createdAt", System.currentTimeMillis()),
                            syncId = ensureValidSyncId(pObj.optString("syncId", ""), "prod")
                        )
                    )
                }
            }

            val knowArray = root.optJSONArray("knowledgeBase") ?: JSONArray()
            val parsedKnowledge = mutableListOf<KnowledgeEntry>()
            for (i in 0 until knowArray.length()) {
                val kObj = knowArray.getJSONObject(i)
                val keywordsList = mutableListOf<String>()
                val kwArr = kObj.optJSONArray("keywords")
                if (kwArr != null) {
                    for (k in 0 until kwArr.length()) {
                        val kw = kwArr.optString(k, "").trim()
                        if (kw.isNotBlank()) keywordsList.add(kw)
                    }
                }
                val topic = kObj.optString("topic", "").trim()
                val answer = kObj.optString("answer", "").trim()
                if (topic.isNotBlank() && answer.isNotBlank()) {
                    parsedKnowledge.add(
                        KnowledgeEntry(
                            id = kObj.optLong("id", 0L),
                            topic = topic,
                            question = kObj.optString("question", ""),
                            answer = answer,
                            crop = kObj.optString("crop", ""),
                            pestOrDisease = kObj.optString("pestOrDisease", ""),
                            keywords = keywordsList,
                            updatedAt = kObj.optLong("updatedAt", System.currentTimeMillis()),
                            syncId = ensureValidSyncId(kObj.optString("syncId", ""), "know")
                        )
                    )
                }
            }

            val pronArray = root.optJSONArray("pronunciationDictionary") ?: JSONArray()
            val parsedPronunciations = mutableListOf<PronunciationCorrection>()
            for (i in 0 until pronArray.length()) {
                val prObj = pronArray.getJSONObject(i)
                val misheard = prObj.optString("misheardWord", "").trim()
                val correct = prObj.optString("correctProductName", "").trim()
                if (misheard.isNotBlank() && correct.isNotBlank()) {
                    parsedPronunciations.add(
                        PronunciationCorrection(
                            id = prObj.optLong("id", 0L),
                            misheardWord = misheard,
                            correctProductName = correct,
                            productId = if (!prObj.isNull("productId")) prObj.optLong("productId") else null,
                            notes = prObj.optString("notes", ""),
                            isAutoGenerated = prObj.optBoolean("isAutoGenerated", false),
                            createdAt = prObj.optLong("createdAt", System.currentTimeMillis()),
                            syncId = ensureValidSyncId(prObj.optString("syncId", ""), "pron")
                        )
                    )
                }
            }

            val unansweredArray = root.optJSONArray("unansweredQueries") ?: JSONArray()
            val parsedUnanswered = mutableListOf<UnansweredQuery>()
            for (i in 0 until unansweredArray.length()) {
                val uqObj = unansweredArray.getJSONObject(i)
                val qText = uqObj.optString("queryText", "").trim()
                if (qText.isNotBlank()) {
                    parsedUnanswered.add(
                        UnansweredQuery(
                            id = uqObj.optLong("id", 0L),
                            queryText = qText,
                            askCount = uqObj.optInt("askCount", 1).coerceAtLeast(1),
                            lastAskedAt = uqObj.optLong("lastAskedAt", System.currentTimeMillis()),
                            syncId = ensureValidSyncId(uqObj.optString("syncId", ""), "uq")
                        )
                    )
                }
            }

            val importedProducts = database.withTransaction {
                val existingProducts = productDao.getAllProducts()
                val seenInBatch = mutableSetOf<String>()
                val filteredProducts = mutableListOf<Product>()

                for (p in parsedProducts) {
                    val cleanName = ProductNameValidator.sanitizeDisplayName(p.name)
                    val normName = ProductNameValidator.normalizeProductName(cleanName)
                    if (normName.isEmpty() || !seenInBatch.add(normName)) continue

                    val matchingSyncExisting = existingProducts.find { it.syncId == p.syncId }
                    val collidingProduct = existingProducts.find {
                        ProductNameValidator.normalizeProductName(it.name) == normName
                    }
                    val hasDuplicateNameConflict = collidingProduct != null &&
                        (matchingSyncExisting == null || collidingProduct.id != matchingSyncExisting.id)

                    if (!hasDuplicateNameConflict) {
                        filteredProducts.add(p.copy(name = cleanName))
                    }
                }

                if (filteredProducts.isNotEmpty()) productDao.insertProducts(filteredProducts)
                if (parsedKnowledge.isNotEmpty()) knowledgeDao.insertKnowledgeList(parsedKnowledge)
                if (parsedPronunciations.isNotEmpty()) pronunciationDao.insertCorrections(parsedPronunciations)
                if (parsedUnanswered.isNotEmpty()) unansweredQueryDao.insertQueries(parsedUnanswered)
                filteredProducts
            }

            if (isCloudSyncEnabled) {
                _syncStatus.value = SyncStatus.Syncing
                for (p in importedProducts) cloudSync.upsertProduct(currentUserId, p)
                for (k in parsedKnowledge) cloudSync.upsertKnowledge(currentUserId, k)
                for (pr in parsedPronunciations) cloudSync.upsertPronunciation(currentUserId, pr)
                for (uq in parsedUnanswered) cloudSync.upsertUnansweredQuery(currentUserId, uq)
                _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
            }

            Result.success(Triple(importedProducts.size, parsedKnowledge.size, parsedPronunciations.size))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "ShopRepository"
        val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    }
}
