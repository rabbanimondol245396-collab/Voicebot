package com.example.cloud

import android.content.Context
import com.example.R
import com.example.model.KnowledgeEntry
import com.example.model.Product
import com.example.model.ProductSize
import com.example.model.PronunciationCorrection
import com.example.model.UnansweredQuery
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data class Synced(val lastSyncedAtMs: Long) : SyncStatus
    data class Error(val message: String) : SyncStatus
}

data class CloudSnapshotBundle(
    val products: List<CloudProduct>,
    val knowledge: List<CloudKnowledgeEntry>,
    val pronunciations: List<CloudPronunciationCorrection>,
    val unansweredQueries: List<CloudUnansweredQuery>,
    val voiceSettings: CloudVoiceSettings?
)

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val knownProductIds = ConcurrentHashMap.newKeySet<String>()
    private val knownKnowledgeIds = ConcurrentHashMap.newKeySet<String>()
    private val knownPronunciationIds = ConcurrentHashMap.newKeySet<String>()
    private val knownUnansweredIds = ConcurrentHashMap.newKeySet<String>()
    @Volatile
    private var knownVoiceSettingsExists = false

    private fun requireUserId(expectedUid: String): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Google সাইন-ইন ছাড়া ক্লাউড সিঙ্ক অনুমোদিত নয়।")
        }
        check(uid == expectedUid) { "Signed-in account changed; refusing cross-user Firestore operation." }
        return uid
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private fun isValidDocId(id: String): Boolean {
        return id.isNotBlank() && id.length <= 128 && DOC_ID_REGEX.matches(id)
    }

    private fun sanitizeImageForCloud(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.startsWith("content://") || trimmed.startsWith("file://")) return ""
        return if (trimmed.length <= 245_000) trimmed else ""
    }

    fun observeProducts(uid: String): Flow<List<CloudProduct>> = flow {
        requireUserId(uid)
        val path = "users/$uid/products"
        emitAll(
            userRoot(uid).collection("products")
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.toObjects(
                        CloudProduct::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    knownProductIds.clear()
                    knownProductIds.addAll(list.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } })
                    list
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeKnowledge(uid: String): Flow<List<CloudKnowledgeEntry>> = flow {
        requireUserId(uid)
        val path = "users/$uid/knowledge"
        emitAll(
            userRoot(uid).collection("knowledge")
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.toObjects(
                        CloudKnowledgeEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    knownKnowledgeIds.clear()
                    knownKnowledgeIds.addAll(list.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } })
                    list
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observePronunciations(uid: String): Flow<List<CloudPronunciationCorrection>> = flow {
        requireUserId(uid)
        val path = "users/$uid/pronunciations"
        emitAll(
            userRoot(uid).collection("pronunciations")
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.toObjects(
                        CloudPronunciationCorrection::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    knownPronunciationIds.clear()
                    knownPronunciationIds.addAll(list.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } })
                    list
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeUnansweredQueries(uid: String): Flow<List<CloudUnansweredQuery>> = flow {
        requireUserId(uid)
        val path = "users/$uid/unansweredQueries"
        emitAll(
            userRoot(uid).collection("unansweredQueries")
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.toObjects(
                        CloudUnansweredQuery::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    knownUnansweredIds.clear()
                    knownUnansweredIds.addAll(list.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } })
                    list
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeVoiceSettings(uid: String): Flow<CloudVoiceSettings?> = flow {
        requireUserId(uid)
        val path = "users/$uid/settings/voice"
        emitAll(
            userRoot(uid).collection("settings").document("voice")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        knownVoiceSettingsExists = true
                        snapshot.toObject(
                            CloudVoiceSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        knownVoiceSettingsExists = false
                        null
                    }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    private fun handleFlowError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun fetchAllOnce(uid: String): Result<CloudSnapshotBundle> {
        val rootPath = "users/$uid"
        return try {
            requireUserId(uid)
            val prodSnap = userRoot(uid).collection("products").get().await()
            val knowSnap = userRoot(uid).collection("knowledge").get().await()
            val pronSnap = userRoot(uid).collection("pronunciations").get().await()
            val uqSnap = userRoot(uid).collection("unansweredQueries").get().await()
            val voiceSnap = userRoot(uid).collection("settings").document("voice").get().await()

            val prods = prodSnap.toObjects(CloudProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val knows = knowSnap.toObjects(CloudKnowledgeEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val prons = pronSnap.toObjects(CloudPronunciationCorrection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val uqs = uqSnap.toObjects(CloudUnansweredQuery::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val voice = if (voiceSnap.exists()) {
                knownVoiceSettingsExists = true
                voiceSnap.toObject(CloudVoiceSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                knownVoiceSettingsExists = false
                null
            }

            knownProductIds.clear()
            knownProductIds.addAll(prods.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } })
            knownKnowledgeIds.clear()
            knownKnowledgeIds.addAll(knows.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } })
            knownPronunciationIds.clear()
            knownPronunciationIds.addAll(prons.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } })
            knownUnansweredIds.clear()
            knownUnansweredIds.addAll(uqs.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } })

            Result.success(CloudSnapshotBundle(prods, knows, prons, uqs, voice))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, rootPath)
            Result.failure(e)
        }
    }

    suspend fun upsertProduct(uid: String, product: Product): Result<Unit> {
        val docId = product.syncId
        var docPath = "users/$uid/products/$docId"
        return try {
            requireUserId(uid)
            require(isValidDocId(docId)) { "Invalid product syncId: $docId" }
            val cleanName = product.name.trim().take(200)
            require(cleanName.isNotBlank()) { "Product name must not be blank" }

            val sizesMaps = product.sizes.take(30).map { s ->
                mapOf(
                    "sizeLabel" to s.sizeLabel.trim().take(100),
                    "price" to s.price,
                    "stockCount" to s.stockCount.toLong().coerceAtLeast(0L)
                )
            }
            val mutableFields = mapOf(
                "name" to cleanName,
                "genericName" to product.genericName.trim().take(300),
                "category" to product.category.trim().take(120),
                "sizes" to sizesMaps,
                "usageInstructions" to product.usageInstructions.trim().take(4000),
                "targetPests" to product.targetPests.trim().take(2000),
                "description" to product.description.trim().take(4000),
                "barcode" to product.barcode.trim().take(120),
                "imageData" to sanitizeImageForCloud(product.imageBase64OrUri),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val docRef = userRoot(uid).collection("products").document(docId)
            docPath = docRef.path

            if (knownProductIds.contains(docId)) {
                try {
                    docRef.update(mutableFields).await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        val createMap = mutableFields + mapOf(
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                        docRef.set(createMap).await()
                        knownProductIds.add(docId)
                    } else throw e
                }
            } else {
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(mutableFields).await()
                } else {
                    val createMap = mutableFields + mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(createMap).await()
                }
                knownProductIds.add(docId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(uid: String, syncId: String): Result<Unit> {
        var docPath = "users/$uid/products/$syncId"
        return try {
            requireUserId(uid)
            require(isValidDocId(syncId)) { "Invalid product syncId: $syncId" }
            val docRef = userRoot(uid).collection("products").document(syncId)
            docPath = docRef.path
            docRef.delete().await()
            knownProductIds.remove(syncId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertKnowledge(uid: String, entry: KnowledgeEntry): Result<Unit> {
        val docId = entry.syncId
        var docPath = "users/$uid/knowledge/$docId"
        return try {
            requireUserId(uid)
            require(isValidDocId(docId)) { "Invalid knowledge syncId: $docId" }
            val cleanTopic = entry.topic.trim().take(300)
            val cleanAnswer = entry.answer.trim().take(6000)
            require(cleanTopic.isNotBlank() && cleanAnswer.isNotBlank()) { "Knowledge topic and answer must not be blank" }

            val cleanKeywords = entry.keywords.map { it.trim().take(100) }.filter { it.isNotBlank() }.take(50)
            val mutableFields = mapOf(
                "topic" to cleanTopic,
                "question" to entry.question.trim().take(1000),
                "answer" to cleanAnswer,
                "crop" to entry.crop.trim().take(200),
                "pestOrDisease" to entry.pestOrDisease.trim().take(300),
                "keywords" to cleanKeywords,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val docRef = userRoot(uid).collection("knowledge").document(docId)
            docPath = docRef.path

            if (knownKnowledgeIds.contains(docId)) {
                try {
                    docRef.update(mutableFields).await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(mutableFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
                        knownKnowledgeIds.add(docId)
                    } else throw e
                }
            } else {
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(mutableFields).await()
                } else {
                    docRef.set(mutableFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
                }
                knownKnowledgeIds.add(docId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteKnowledge(uid: String, syncId: String): Result<Unit> {
        var docPath = "users/$uid/knowledge/$syncId"
        return try {
            requireUserId(uid)
            require(isValidDocId(syncId)) { "Invalid knowledge syncId: $syncId" }
            val docRef = userRoot(uid).collection("knowledge").document(syncId)
            docPath = docRef.path
            docRef.delete().await()
            knownKnowledgeIds.remove(syncId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertPronunciation(uid: String, correction: PronunciationCorrection): Result<Unit> {
        val docId = correction.syncId
        var docPath = "users/$uid/pronunciations/$docId"
        return try {
            requireUserId(uid)
            require(isValidDocId(docId)) { "Invalid pronunciation syncId: $docId" }
            val cleanMisheard = correction.misheardWord.trim().take(200)
            val cleanCorrect = correction.correctProductName.trim().take(200)
            require(cleanMisheard.isNotBlank() && cleanCorrect.isNotBlank()) { "Pronunciation words must not be blank" }

            val mutableFields = mapOf(
                "misheardWord" to cleanMisheard,
                "correctProductName" to cleanCorrect,
                "notes" to correction.notes.trim().take(500),
                "autoGenerated" to correction.isAutoGenerated,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val docRef = userRoot(uid).collection("pronunciations").document(docId)
            docPath = docRef.path

            if (knownPronunciationIds.contains(docId)) {
                try {
                    docRef.update(mutableFields).await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(mutableFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
                        knownPronunciationIds.add(docId)
                    } else throw e
                }
            } else {
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(mutableFields).await()
                } else {
                    docRef.set(mutableFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
                }
                knownPronunciationIds.add(docId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePronunciation(uid: String, syncId: String): Result<Unit> {
        var docPath = "users/$uid/pronunciations/$syncId"
        return try {
            requireUserId(uid)
            require(isValidDocId(syncId)) { "Invalid pronunciation syncId: $syncId" }
            val docRef = userRoot(uid).collection("pronunciations").document(syncId)
            docPath = docRef.path
            docRef.delete().await()
            knownPronunciationIds.remove(syncId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertUnansweredQuery(uid: String, query: UnansweredQuery): Result<Unit> {
        val docId = query.syncId
        var docPath = "users/$uid/unansweredQueries/$docId"
        return try {
            requireUserId(uid)
            require(isValidDocId(docId)) { "Invalid unanswered query syncId: $docId" }
            val cleanText = query.queryText.trim().take(1000)
            require(cleanText.isNotBlank()) { "Query text must not be blank" }

            val mutableFields = mapOf(
                "queryText" to cleanText,
                "askCount" to query.askCount.toLong().coerceIn(1L, 1_000_000L),
                "lastAskedAtMs" to query.lastAskedAt.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val docRef = userRoot(uid).collection("unansweredQueries").document(docId)
            docPath = docRef.path

            if (knownUnansweredIds.contains(docId)) {
                try {
                    docRef.update(mutableFields).await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(mutableFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
                        knownUnansweredIds.add(docId)
                    } else throw e
                }
            } else {
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(mutableFields).await()
                } else {
                    docRef.set(mutableFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
                }
                knownUnansweredIds.add(docId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteUnansweredQuery(uid: String, syncId: String): Result<Unit> {
        var docPath = "users/$uid/unansweredQueries/$syncId"
        return try {
            requireUserId(uid)
            require(isValidDocId(syncId)) { "Invalid unanswered query syncId: $syncId" }
            val docRef = userRoot(uid).collection("unansweredQueries").document(syncId)
            docPath = docRef.path
            docRef.delete().await()
            knownUnansweredIds.remove(syncId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertVoiceSettings(
        uid: String,
        personaId: String,
        speechRate: Float,
        pitch: Float,
        ttsEnabled: Boolean,
        continuousVoiceMode: Boolean
    ): Result<Unit> {
        var docPath = "users/$uid/settings/voice"
        return try {
            requireUserId(uid)
            val cleanPersona = personaId.trim().ifBlank { "female_gentle" }.take(100)
            val mutableFields = mapOf(
                "personaId" to cleanPersona,
                "speechRate" to speechRate.toDouble().coerceIn(0.5, 2.0),
                "pitch" to pitch.toDouble().coerceIn(0.5, 2.0),
                "ttsEnabled" to ttsEnabled,
                "continuousVoiceMode" to continuousVoiceMode,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val docRef = userRoot(uid).collection("settings").document("voice")
            docPath = docRef.path

            if (knownVoiceSettingsExists) {
                try {
                    docRef.update(mutableFields).await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(mutableFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
                        knownVoiceSettingsExists = true
                    } else throw e
                }
            } else {
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(mutableFields).await()
                } else {
                    docRef.set(mutableFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
                }
                knownVoiceSettingsExists = true
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        private val DOC_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

        fun toLocalProduct(cloud: CloudProduct, existingLocalId: Long = 0L, existingLocalImage: String = ""): Product {
            val resolvedImage = cloud.imageData.ifBlank { existingLocalImage }
            return Product(
                id = existingLocalId,
                name = cloud.name,
                genericName = cloud.genericName,
                category = cloud.category,
                sizes = cloud.sizes.map {
                    ProductSize(
                        sizeLabel = it.sizeLabel,
                        price = it.price,
                        stockCount = it.stockCount.toInt().coerceAtLeast(0)
                    )
                },
                usageInstructions = cloud.usageInstructions,
                targetPests = cloud.targetPests,
                description = cloud.description,
                barcode = cloud.barcode,
                imageBase64OrUri = resolvedImage,
                createdAt = cloud.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                syncId = cloud.id
            )
        }

        fun toLocalKnowledge(cloud: CloudKnowledgeEntry, existingLocalId: Long = 0L): KnowledgeEntry {
            return KnowledgeEntry(
                id = existingLocalId,
                topic = cloud.topic,
                question = cloud.question,
                answer = cloud.answer,
                crop = cloud.crop,
                pestOrDisease = cloud.pestOrDisease,
                keywords = cloud.keywords,
                updatedAt = (cloud.updatedAt ?: cloud.createdAt)?.toDate()?.time ?: System.currentTimeMillis(),
                syncId = cloud.id
            )
        }

        fun toLocalPronunciation(
            cloud: CloudPronunciationCorrection,
            existingLocalId: Long = 0L,
            resolvedProductId: Long? = null
        ): PronunciationCorrection {
            return PronunciationCorrection(
                id = existingLocalId,
                misheardWord = cloud.misheardWord,
                correctProductName = cloud.correctProductName,
                productId = resolvedProductId,
                notes = cloud.notes,
                isAutoGenerated = cloud.autoGenerated,
                createdAt = cloud.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                syncId = cloud.id
            )
        }

        fun toLocalUnansweredQuery(cloud: CloudUnansweredQuery, existingLocalId: Long = 0L): UnansweredQuery {
            return UnansweredQuery(
                id = existingLocalId,
                queryText = cloud.queryText,
                askCount = cloud.askCount.toInt().coerceAtLeast(1),
                lastAskedAt = if (cloud.lastAskedAtMs > 0L) cloud.lastAskedAtMs else (cloud.updatedAt ?: cloud.createdAt)?.toDate()?.time ?: System.currentTimeMillis(),
                syncId = cloud.id
            )
        }
    }
}
