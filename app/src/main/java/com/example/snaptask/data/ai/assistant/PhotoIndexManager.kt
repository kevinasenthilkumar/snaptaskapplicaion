package com.example.snaptask.data.ai.assistant

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.snaptask.data.ai.LocalClassifier
import com.example.snaptask.data.ai.LocalOcrProcessor
import com.example.snaptask.data.local.SafFolderManager
import com.example.snaptask.data.local.ai.AssistantIndexDatabase
import com.example.snaptask.data.local.ai.EmbeddingBinaryCodec
import com.example.snaptask.data.local.ai.IndexedPhotoEntity
import com.example.snaptask.data.local.ai.PhotoIndexingStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class FolderIndexingProgress(
    val isIndexing: Boolean = false,
    val folderName: String = "",
    val totalCount: Int = 0,
    val processedCount: Int = 0,
    val pendingCount: Int = 0,
    val indexedCount: Int = 0,
    val failedCount: Int = 0,
    val accessLostCount: Int = 0,
    val currentFileName: String? = null,
    val statusMessage: String = "",
    val lastRunDurationMs: Long = 0L,
    val errorMessage: String? = null,
    val modelWasActiveDuringRun: Boolean = false,
) {
    val progressFraction: Float
        get() = if (totalCount > 0) (processedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Coordinates incremental on-device indexing of user-selected SAF folder images
 * (photos, receipts, tickets, timetables, notes, and screenshots) into the local Room DB.
 *
 * Unchanged files matching `contentFingerprint` skip expensive re-OCR & re-embedding
 * unless the user newly installed EmbeddingGemma 2 weights after an OCR-only pass.
 */
class PhotoIndexManager(
    private val context: Context,
    private val safFolderManager: SafFolderManager,
    private val ocrProcessor: LocalOcrProcessor,
    private val multimodalEmbedder: MultimodalEmbedder,
    private val indexDatabase: AssistantIndexDatabase,
) {
    private val dao = indexDatabase.indexedPhotoDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _progress = MutableStateFlow(FolderIndexingProgress())
    val progress: StateFlow<FolderIndexingProgress> = _progress.asStateFlow()

    @Volatile
    private var indexingJob: Job? = null

    val indexedPhotosFlow: Flow<List<IndexedPhotoEntity>> = dao.observeAll()

    suspend fun getAllIndexedEntities(): List<IndexedPhotoEntity> = withContext(Dispatchers.IO) {
        dao.getAllSnapshot()
    }

    suspend fun refreshStatusFromDb() = withContext(Dispatchers.IO) {
        val all = dao.getAllSnapshot()
        if (all.isNotEmpty() && !safFolderManager.hasValidPersistedPermission()) {
            all.forEach { entity ->
                dao.updateStatus(
                    imageId = entity.imageId,
                    status = PhotoIndexingStatus.ACCESS_LOST.name,
                    errorMessage = "Folder access was revoked.",
                )
            }
        }
        val refreshed = dao.getAllSnapshot()
        emitSummaryCounts(refreshed, folderName = safFolderManager.selectedFolderName.value ?: "")
    }

    fun startIndexingSelectedFolder(forceReindex: Boolean = false) {
        if (indexingJob?.isActive == true) return
        indexingJob = scope.launch {
            runIndexingInternal(forceReindex)
        }
    }

    fun cancelIndexing() {
        indexingJob?.cancel()
        indexingJob = null
    }

    suspend fun clearIndex() = withContext(Dispatchers.IO) {
        cancelIndexing()
        dao.clearAll()
        _progress.value = FolderIndexingProgress(statusMessage = "Local AI photo index cleared.")
    }

    private suspend fun runIndexingInternal(forceReindex: Boolean) {
        val startedAtMs = System.currentTimeMillis()
        LocalClassifier.ensureInitialized(context)

        val preview = safFolderManager.previewSelectedFolder()
        if (preview == null) {
            _progress.value = FolderIndexingProgress(
                isIndexing = false,
                statusMessage = "Select a folder first so SnapTask can index your photos on-device.",
                errorMessage = "No SAF folder selected.",
            )
            return
        }

        if (preview.permissionError != null) {
            val all = dao.getAllSnapshot()
            for (item in all) {
                dao.updateStatus(item.imageId, PhotoIndexingStatus.ACCESS_LOST.name, preview.permissionError)
            }
            _progress.value = FolderIndexingProgress(
                isIndexing = false,
                folderName = preview.folderName,
                accessLostCount = all.size,
                statusMessage = preview.permissionError,
                errorMessage = preview.permissionError,
            )
            return
        }

        val images = preview.images
        if (images.isEmpty()) {
            dao.clearAll()
            _progress.value = FolderIndexingProgress(
                isIndexing = false,
                folderName = preview.folderName,
                statusMessage = "No supported PNG/JPEG/WEBP images found in \"${preview.folderName}\".",
            )
            return
        }

        val existingById = dao.getAllSnapshot().associateBy { it.imageId }
        val activeIds = images.map { it.id }.toSet()
        val removedIds = existingById.keys.filter { it !in activeIds }
        if (removedIds.isNotEmpty()) {
            dao.deleteByIds(removedIds)
        }

        val modelReady = multimodalEmbedder.isAvailable

        // Pre-seed PENDING rows for brand new items so live status counts stay accurate
        val toSeed = mutableListOf<IndexedPhotoEntity>()
        for (img in images) {
            val existing = existingById[img.id]
            val fp = computeFingerprint(img.sizeBytes, img.lastModified)
            val alreadyIndexedWithCurrentModel = !forceReindex &&
                existing != null &&
                existing.contentFingerprint == fp &&
                existing.indexingStatus == PhotoIndexingStatus.INDEXED.name &&
                (!modelReady || existing.imageEmbedding != null)
            if (existing == null) {
                toSeed.add(
                    IndexedPhotoEntity(
                        imageId = img.id,
                        contentUri = img.contentUri,
                        displayName = img.displayName,
                        mimeType = img.mimeType,
                        width = 0,
                        height = 0,
                        capturedAtMs = img.lastModified,
                        sizeBytes = img.sizeBytes,
                        contentFingerprint = fp,
                        ocrText = "",
                        predictedCategory = "Other",
                        categoryConfidence = 0f,
                        indexingStatus = PhotoIndexingStatus.PENDING.name,
                    )
                )
            } else if (!alreadyIndexedWithCurrentModel && existing.contentFingerprint != fp) {
                toSeed.add(existing.copy(contentFingerprint = fp, indexingStatus = PhotoIndexingStatus.PENDING.name))
            }
        }
        if (toSeed.isNotEmpty()) {
            dao.upsertAll(toSeed)
        }

        var indexedCount = 0
        var failedCount = 0
        var accessLostCount = 0

        try {
            for ((index, img) in images.withIndex()) {
                if (!scope.isActive) throw CancellationException("Indexing cancelled")

                val fp = computeFingerprint(img.sizeBytes, img.lastModified)
                val existing = dao.getById(img.id)
                val unchangedIndexed = !forceReindex &&
                    existing != null &&
                    existing.contentFingerprint == fp &&
                    existing.indexingStatus == PhotoIndexingStatus.INDEXED.name &&
                    (!modelReady || existing.imageEmbedding != null)

                if (unchangedIndexed) {
                    indexedCount++
                    _progress.value = FolderIndexingProgress(
                        isIndexing = true,
                        folderName = preview.folderName,
                        totalCount = images.size,
                        processedCount = index + 1,
                        pendingCount = (images.size - index - 1).coerceAtLeast(0),
                        indexedCount = indexedCount,
                        failedCount = failedCount,
                        accessLostCount = accessLostCount,
                        currentFileName = img.displayName,
                        statusMessage = "Verified unchanged ${img.displayName} (${index + 1}/${images.size})...",
                        modelWasActiveDuringRun = modelReady,
                    )
                    continue
                }

                _progress.value = FolderIndexingProgress(
                    isIndexing = true,
                    folderName = preview.folderName,
                    totalCount = images.size,
                    processedCount = index,
                    pendingCount = (images.size - index).coerceAtLeast(0),
                    indexedCount = indexedCount,
                    failedCount = failedCount,
                    accessLostCount = accessLostCount,
                    currentFileName = img.displayName,
                    statusMessage = if (modelReady) {
                        "Running OCR + EmbeddingGemma 2 on ${img.displayName} (${index + 1}/${images.size})..."
                    } else {
                        "Running on-device OCR on ${img.displayName} (${index + 1}/${images.size})..."
                    },
                    modelWasActiveDuringRun = modelReady,
                )

                val uri = Uri.parse(img.contentUri)
                val doc = runCatching { DocumentFile.fromSingleUri(context, uri) }.getOrNull()
                if (doc == null || !doc.exists() || !doc.canRead()) {
                    dao.updateStatus(img.id, PhotoIndexingStatus.ACCESS_LOST.name, "File cannot be read.")
                    accessLostCount++
                    continue
                }

                dao.updateStatus(img.id, PhotoIndexingStatus.PROCESSING.name, null)

                // Reuse OCR & category if file fingerprint matches and only vision embedding was missing
                val reuseOcr = existing != null &&
                    existing.contentFingerprint == fp &&
                    existing.ocrText.isNotEmpty()

                val ocrText: String
                val ocrSuccess: Boolean
                val dims = multimodalEmbedder.readImageDimensions(uri)

                if (reuseOcr) {
                    ocrText = existing!!.ocrText
                    ocrSuccess = true
                } else {
                    val ocrRes = ocrProcessor.processImageUri(uri)
                    ocrSuccess = ocrRes.success
                    ocrText = ocrRes.fullText.trim()
                }

                if (!ocrSuccess && !modelReady) {
                    dao.upsert(
                        IndexedPhotoEntity(
                            imageId = img.id,
                            contentUri = img.contentUri,
                            displayName = img.displayName,
                            mimeType = img.mimeType,
                            width = dims.width,
                            height = dims.height,
                            capturedAtMs = img.lastModified,
                            sizeBytes = img.sizeBytes,
                            contentFingerprint = fp,
                            ocrText = "",
                            predictedCategory = "Other",
                            categoryConfidence = 0f,
                            indexingStatus = PhotoIndexingStatus.FAILED.name,
                            errorMessage = "Could not decode image for OCR.",
                            lastIndexedAtMs = System.currentTimeMillis(),
                        )
                    )
                    failedCount++
                    continue
                }

                val classification = LocalClassifier.classify(
                    text = ocrText,
                    fallbackFileName = img.displayName,
                    context = context,
                )
                val extractedAmount = extractPrimaryAmount(ocrText)
                val extractedLocation = extractLocationFromOcr(ocrText)

                // Generate EmbeddingGemma 2 multimodal vectors when the model is installed
                val imageVecResult = if (modelReady) multimodalEmbedder.embedImageUri(uri) else Pair(null, dims)
                val imageVec = imageVecResult.first
                val finalDims = if (imageVecResult.second.width > 0) imageVecResult.second else dims

                val metadataSummary = buildString {
                    append(img.displayName.substringBeforeLast('.').replace('_', ' ').replace('-', ' '))
                    append(". Category: ").append(classification.category)
                    classification.title?.let { append(". ").append(it) }
                    extractedLocation?.let { append(". Location: ").append(it) }
                    if (ocrText.isNotBlank()) {
                        append(". ").append(ocrText)
                    }
                }
                val textVec = if (modelReady) {
                    multimodalEmbedder.embedDocumentText(classification.title ?: img.displayName, metadataSummary)
                } else {
                    null
                }

                val dim = imageVec?.size ?: textVec?.size ?: 0
                val status = if (!ocrSuccess && imageVec == null) {
                    failedCount++
                    PhotoIndexingStatus.FAILED
                } else {
                    indexedCount++
                    PhotoIndexingStatus.INDEXED
                }

                dao.upsert(
                    IndexedPhotoEntity(
                        imageId = img.id,
                        contentUri = img.contentUri,
                        displayName = img.displayName,
                        mimeType = img.mimeType,
                        width = finalDims.width,
                        height = finalDims.height,
                        capturedAtMs = img.lastModified,
                        sizeBytes = img.sizeBytes,
                        contentFingerprint = fp,
                        ocrText = ocrText,
                        predictedCategory = classification.category,
                        categoryConfidence = classification.confidence,
                        extractedTitle = classification.title,
                        extractedDate = classification.eventDate,
                        extractedLocation = extractedLocation,
                        extractedAmount = extractedAmount,
                        textEmbedding = EmbeddingBinaryCodec.encodeFloatArray(textVec),
                        imageEmbedding = EmbeddingBinaryCodec.encodeFloatArray(imageVec),
                        embeddingDim = dim,
                        indexingStatus = status.name,
                        errorMessage = if (status == PhotoIndexingStatus.FAILED) "Indexing failed for file." else null,
                        lastIndexedAtMs = System.currentTimeMillis(),
                    )
                )
            }

            val elapsed = System.currentTimeMillis() - startedAtMs
            _progress.value = FolderIndexingProgress(
                isIndexing = false,
                folderName = preview.folderName,
                totalCount = images.size,
                processedCount = images.size,
                pendingCount = 0,
                indexedCount = indexedCount,
                failedCount = failedCount,
                accessLostCount = accessLostCount,
                currentFileName = null,
                statusMessage = buildCompletionMessage(preview.folderName, indexedCount, failedCount, modelReady),
                lastRunDurationMs = elapsed,
                modelWasActiveDuringRun = modelReady,
            )
        } catch (_: CancellationException) {
            val snapshot = dao.getAllSnapshot()
            emitSummaryCounts(snapshot, preview.folderName, cancelled = true)
        } catch (e: Exception) {
            _progress.value = _progress.value.copy(
                isIndexing = false,
                errorMessage = "Indexing interrupted: ${e.localizedMessage ?: "unknown error"}",
                statusMessage = "Indexing paused cleanly.",
            )
        }
    }

    private fun emitSummaryCounts(
        rows: List<IndexedPhotoEntity>,
        folderName: String,
        cancelled: Boolean = false,
    ) {
        val pending = rows.count { it.indexingStatus == PhotoIndexingStatus.PENDING.name }
        val indexed = rows.count { it.indexingStatus == PhotoIndexingStatus.INDEXED.name }
        val failed = rows.count { it.indexingStatus == PhotoIndexingStatus.FAILED.name }
        val accessLost = rows.count { it.indexingStatus == PhotoIndexingStatus.ACCESS_LOST.name }
        val withVectors = rows.count { it.imageEmbedding != null }
        val msg = when {
            cancelled -> "Indexing cancelled ($indexed indexed so far)."
            rows.isEmpty() -> "No folder photos indexed yet."
            withVectors > 0 -> "$indexed photos indexed ($withVectors with visual embeddings)."
            else -> "$indexed photos indexed with OCR (download AI model for visual photo search)."
        }
        _progress.value = FolderIndexingProgress(
            isIndexing = false,
            folderName = folderName,
            totalCount = rows.size,
            processedCount = indexed + failed + accessLost,
            pendingCount = pending,
            indexedCount = indexed,
            failedCount = failed,
            accessLostCount = accessLost,
            statusMessage = msg,
            modelWasActiveDuringRun = withVectors > 0,
        )
    }

    private fun buildCompletionMessage(
        folderName: String,
        indexed: Int,
        failed: Int,
        modelReady: Boolean,
    ): String {
        val suffix = if (modelReady) "with OCR + EmbeddingGemma 2 visual vectors" else "with OCR index (AI model not installed yet)"
        val failNote = if (failed > 0) " ($failed failed)" else ""
        return "Indexed $indexed photos in \"$folderName\" $suffix$failNote."
    }

    companion object {
        fun computeFingerprint(sizeBytes: Long, lastModifiedMs: Long): String = "${sizeBytes}_${lastModifiedMs}"

        private val AMOUNT_REGEX = Regex("""(?:₹|rs\.?|inr|\$)\s*([0-9]+(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
        private val TRAILING_RUPEES_REGEX = Regex("""([0-9]+(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?)\s*(?:rupees|rs\.?|inr)""", RegexOption.IGNORE_CASE)
        private val ROUTE_CITY_REGEX = Regex("""\b(?:to|destination|arrival|city)\s*[:\-]?\s*([A-Za-z][A-Za-z ]{2,22})\b""", RegexOption.IGNORE_CASE)

        fun extractPrimaryAmount(text: String): Double? {
            if (text.isBlank()) return null
            val match = AMOUNT_REGEX.find(text) ?: TRAILING_RUPEES_REGEX.find(text) ?: return null
            return match.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
        }

        fun extractLocationFromOcr(text: String): String? {
            if (text.isBlank()) return null
            val lower = text.lowercase(Locale.ROOT)
            for (city in KNOWN_CITIES) {
                if (Regex("""\b${Regex.escape(city)}\b""").containsMatchIn(lower)) {
                    return city.replaceFirstChar { it.titlecase(Locale.ROOT) }
                }
            }
            val match = ROUTE_CITY_REGEX.find(text)
            return match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length >= 3 }
        }

        private val KNOWN_CITIES = listOf(
            "bangalore", "bengaluru", "chennai", "mumbai", "delhi", "new delhi",
            "hyderabad", "kolkata", "pune", "kochi", "coimbatore", "madurai",
            "mysuru", "mysore", "jaipur", "ahmedabad", "goa", "trivandrum",
        )
    }
}
