package com.example.snaptask.data.ai.assistant

import com.example.snaptask.data.local.ai.EmbeddingBinaryCodec
import com.example.snaptask.data.local.ai.IndexedPhotoEntity
import com.example.snaptask.data.local.ai.PhotoIndexingStatus
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

data class RetrievalMatchResult(
    val entity: IndexedPhotoEntity,
    val finalScore: Float,
    val visualSimilarity: Float,
    val textSimilarity: Float,
    val ocrLexicalScore: Float,
    val categoryScore: Float,
    val metadataScore: Float,
    val confidenceLabel: String,
    val matchReasons: List<String>,
    val isUriAccessible: Boolean = true,
)

data class HybridRetrievalResponse(
    val parsedQuery: ParsedQuery,
    val results: List<RetrievalMatchResult>,
    val isAmbiguous: Boolean,
    val clarificationPrompt: String?,
    val emptyStateMessage: String?,
    val modelUsed: Boolean,
    val searchLatencyMs: Long,
    val peopleCountLimitationNote: String?,
)

/**
 * Calibrated hybrid search and ranking engine combining:
 * A) EmbeddingGemma 2 visual similarity (query text <-> raw image vector)
 * B) EmbeddingGemma 2 semantic text similarity (query text <-> OCR+metadata vector)
 * C) On-device OCR lexical, alias, destination, amount & filename matching
 * D) Existing SnapTask 10-category classifier supporting signal
 * E) Metadata date & dimension/type signals
 *
 * Calibrated score thresholds distinguish clear hits from ambiguous or non-matching queries
 * without falsely claiming guaranteed exact people counting or identity recognition.
 */
class HybridRetrievalEngine(
    private val textEmbedder: QueryTextEmbedder,
    private val uriAccessibilityChecker: (String) -> Boolean = { true },
) {

    suspend fun search(
        rawQuery: String,
        candidates: List<IndexedPhotoEntity>,
        maxResults: Int = 12,
    ): HybridRetrievalResponse {
        val startedNs = System.nanoTime()
        val parsed = QueryUnderstandingEngine.parse(rawQuery)

        if (parsed.rawQuery.isBlank()) {
            return HybridRetrievalResponse(
                parsedQuery = parsed,
                results = emptyList(),
                isAmbiguous = false,
                clarificationPrompt = null,
                emptyStateMessage = "Type what you are looking for, e.g. \"Find my train ticket to Bangalore\".",
                modelUsed = false,
                searchLatencyMs = 0L,
                peopleCountLimitationNote = null,
            )
        }

        val activeCandidates = candidates.filter {
            it.indexingStatus == PhotoIndexingStatus.INDEXED.name || it.ocrText.isNotBlank()
        }

        if (activeCandidates.isEmpty()) {
            val elapsed = (System.nanoTime() - startedNs) / 1_000_000L
            return HybridRetrievalResponse(
                parsedQuery = parsed,
                results = emptyList(),
                isAmbiguous = false,
                clarificationPrompt = null,
                emptyStateMessage = "No indexed photos available yet. Select and index a folder first.",
                modelUsed = false,
                searchLatencyMs = elapsed,
                peopleCountLimitationNote = null,
            )
        }

        val queryEmbedding = if (textEmbedder.isAvailable) {
            textEmbedder.embedQuery(parsed.semanticQueryText)
        } else {
            null
        }
        val modelUsed = queryEmbedding != null

        val scored = mutableListOf<RetrievalMatchResult>()
        val seenUris = HashSet<String>()

        for (item in activeCandidates) {
            if (!seenUris.add(item.contentUri)) continue
            if (!uriAccessibilityChecker(item.contentUri)) continue

            val imgVec = EmbeddingBinaryCodec.decodeFloatArray(item.imageEmbedding)
            val txtVec = EmbeddingBinaryCodec.decodeFloatArray(item.textEmbedding)

            val rawImgCos = if (queryEmbedding != null && imgVec != null) {
                EmbeddingBinaryCodec.cosineSimilarity(queryEmbedding, imgVec)
            } else 0f
            val rawTxtCos = if (queryEmbedding != null && txtVec != null) {
                EmbeddingBinaryCodec.cosineSimilarity(queryEmbedding, txtVec)
            } else 0f

            // Map cosine similarities into calibrated [0, 1] confidence band
            // Dual-encoder cross-modal cosine scores typically occupy ~0.12..0.44 for strong matches.
            val normVisual = scaleCosine(rawImgCos, minFloor = 0.12f, maxCeil = 0.44f)
            val normTextVec = scaleCosine(rawTxtCos, minFloor = 0.28f, maxCeil = 0.72f)

            val (ocrScore, ocrReasons) = computeOcrAndKeywordScore(parsed, item)
            val (catScore, catReason) = computeCategoryScore(parsed, item)
            val (metaScore, metaReasons) = computeMetadataScore(parsed, item)

            val finalScore = computeWeightedScore(
                parsed = parsed,
                hasVectors = modelUsed && (imgVec != null || txtVec != null),
                visualSim = normVisual,
                textSim = normTextVec,
                ocrScore = ocrScore,
                catScore = catScore,
                metaScore = metaScore,
                item = item,
            )

            // Reject weak unrelated items using intent-appropriate calibrated thresholds
            val threshold = when {
                !modelUsed -> MIN_SCORE_OCR_ONLY
                parsed.needsDocumentText && ocrScore == 0f && catScore == 0f && normVisual < 0.48f -> 0.34f
                parsed.intent == SearchIntent.PEOPLE_PHOTO_SEARCH || parsed.intent == SearchIntent.VISUAL_SEARCH -> MIN_SCORE_VISUAL
                else -> MIN_SCORE_HYBRID
            }

            if (finalScore >= threshold) {
                val reasons = mutableListOf<String>()
                reasons.addAll(ocrReasons)
                if (normVisual >= 0.35f) {
                    reasons.add("Visual semantic match (${(normVisual * 100).toInt()}%)")
                }
                if (normTextVec >= 0.40f && ocrReasons.isEmpty()) {
                    reasons.add("Text semantic match (${(normTextVec * 100).toInt()}%)")
                }
                if (catReason != null) reasons.add(catReason)
                reasons.addAll(metaReasons)
                if (reasons.isEmpty()) {
                    reasons.add("Matched category: ${item.predictedCategory}")
                }

                val label = when {
                    finalScore >= 0.72f -> "Strong match"
                    finalScore >= 0.48f -> "Likely match"
                    else -> "Possible match"
                }

                scored.add(
                    RetrievalMatchResult(
                        entity = item,
                        finalScore = finalScore.coerceIn(0f, 1f),
                        visualSimilarity = normVisual,
                        textSimilarity = normTextVec,
                        ocrLexicalScore = ocrScore,
                        categoryScore = catScore,
                        metadataScore = metaScore,
                        confidenceLabel = label,
                        matchReasons = reasons.distinct(),
                        isUriAccessible = true,
                    )
                )
            }
        }

        val ranked = scored.sortedWith(
            compareByDescending<RetrievalMatchResult> { it.finalScore }
                .thenByDescending { it.ocrLexicalScore }
                .thenByDescending { it.entity.capturedAtMs }
        ).take(maxResults)

        val topScore = ranked.firstOrNull()?.finalScore ?: 0f
        val secondScore = ranked.getOrNull(1)?.finalScore ?: 0f
        val isAmbiguous = ranked.size >= 2 && (topScore < 0.56f || (topScore - secondScore) < 0.06f && topScore < 0.72f)

        val clarification = when {
            ranked.isEmpty() -> null
            isAmbiguous -> buildClarificationPrompt(parsed, ranked)
            else -> null
        }

        val limitationNote = when {
            parsed.requestedGroupSize != null ->
                "Showing approximate group/social matches via visual similarity. EmbeddingGemma 2 cannot guarantee an exact count of ${parsed.requestedGroupSize} people or recognize individuals' identities."
            parsed.intent == SearchIntent.PEOPLE_PHOTO_SEARCH ->
                "Matched visually using on-device embeddings; faces and personal identities are never identified or stored."
            else -> null
        }

        val emptyMessage = if (ranked.isEmpty()) {
            if (!modelUsed && (parsed.intent == SearchIntent.VISUAL_SEARCH || parsed.intent == SearchIntent.PEOPLE_PHOTO_SEARCH)) {
                "No matching photo found using OCR alone. Download the EmbeddingGemma 2 visual model above to search photos without text (dogs, friends, birthday, etc.)."
            } else {
                "No matching photo found for \"${parsed.rawQuery}\" in your indexed folder. Try broader terms or index additional folders."
            }
        } else {
            null
        }

        val elapsed = (System.nanoTime() - startedNs) / 1_000_000L
        return HybridRetrievalResponse(
            parsedQuery = parsed,
            results = ranked,
            isAmbiguous = isAmbiguous,
            clarificationPrompt = clarification,
            emptyStateMessage = emptyMessage,
            modelUsed = modelUsed,
            searchLatencyMs = elapsed,
            peopleCountLimitationNote = limitationNote,
        )
    }

    private fun computeOcrAndKeywordScore(
        parsed: ParsedQuery,
        item: IndexedPhotoEntity,
    ): Pair<Float, List<String>> {
        val hay = buildString {
            append(item.ocrText).append(' ')
            append(item.displayName).append(' ')
            append(item.extractedTitle.orEmpty()).append(' ')
            append(item.extractedLocation.orEmpty())
        }.lowercase(Locale.ROOT)

        if (hay.isBlank()) return 0f to emptyList()

        val reasons = mutableListOf<String>()
        var score = 0f

        // Location / destination exact or alias hit (e.g., Bangalore / Bengaluru / SBC)
        if (parsed.locations.isNotEmpty()) {
            val matchedLocations = parsed.locations.filter { loc ->
                val aliases = listOf(loc) + parsed.expandedOcrTerms.filter { it.length >= 3 }
                aliases.any { term -> containsWordOrPhrase(hay, term) }
            }
            if (matchedLocations.isNotEmpty()) {
                score += 0.36f
                reasons.add("Matched location: ${matchedLocations.joinToString(", ") { it.replaceFirstChar { c -> c.titlecase(Locale.ROOT) } }}")
            } else if (parsed.needsDocumentText) {
                // Document query specified destination not found in this document
                score -= 0.08f
            }
        }

        // Core query keywords
        if (parsed.coreKeywords.isNotEmpty()) {
            val matchedCore = parsed.coreKeywords.filter { kw ->
                kw !in parsed.locations && containsWordOrPhrase(hay, kw)
            }
            val ratio = matchedCore.size.toFloat() / parsed.coreKeywords.size.toFloat()
            if (matchedCore.isNotEmpty()) {
                score += (ratio * 0.42f)
                reasons.add("OCR keywords: ${matchedCore.take(4).joinToString(", ")}")
            }
        }

        // Synonym / document-domain expansion hits (e.g., IRCTC/PNR for "railway reservation")
        if (parsed.expandedOcrTerms.isNotEmpty()) {
            val synonymHits = parsed.expandedOcrTerms
                .filter { it !in parsed.locations && containsWordOrPhrase(hay, it) }
                .distinct()
            if (synonymHits.isNotEmpty()) {
                val boost = (synonymHits.size.coerceAtMost(4) * 0.07f)
                score += boost
                if (reasons.none { it.startsWith("OCR") }) {
                    reasons.add("Matched terms: ${synonymHits.take(3).joinToString(", ")}")
                }
            }
        }

        // Suppress document-heavy bills/tickets when user specifically asks for a personal/pet photo with 0 OCR cue overlap
        if (parsed.intent == SearchIntent.PEOPLE_PHOTO_SEARCH || parsed.intent == SearchIntent.VISUAL_SEARCH) {
            if (item.ocrText.length > 180 && reasons.isEmpty()) {
                score -= 0.12f
            }
        }

        return score.coerceIn(0f, 1f) to reasons
    }

    private fun computeCategoryScore(
        parsed: ParsedQuery,
        item: IndexedPhotoEntity,
    ): Pair<Float, String?> {
        if (parsed.targetCategories.isEmpty()) {
            // For personal/pet visual queries, favor non-document categories when available
            if ((parsed.intent == SearchIntent.PEOPLE_PHOTO_SEARCH || parsed.intent == SearchIntent.VISUAL_SEARCH) &&
                item.predictedCategory in setOf("Other", "Chats & Social", "Travel")
            ) {
                return 0.30f to null
            }
            return 0f to null
        }

        val catLower = item.predictedCategory.lowercase(Locale.ROOT)
        val matched = parsed.targetCategories.any { it.equals(item.predictedCategory, ignoreCase = true) }
        return if (matched) {
            val weighted = (0.65f + 0.35f * item.categoryConfidence.coerceIn(0f, 1f))
            weighted to "Category: ${item.predictedCategory}"
        } else if (parsed.documentType == DocumentTypeHint.TRAIN_TICKET && (catLower == "tickets" || catLower == "travel")) {
            0.85f to "Category: ${item.predictedCategory}"
        } else {
            0f to null
        }
    }

    private fun computeMetadataScore(
        parsed: ParsedQuery,
        item: IndexedPhotoEntity,
    ): Pair<Float, List<String>> {
        var score = 0f
        val reasons = mutableListOf<String>()

        // Amount filter/boost
        val targetAmt = parsed.targetAmount
        if (targetAmt != null) {
            val itemAmt = item.extractedAmount
            val amountStr = targetAmt.toInt().toString()
            if (itemAmt != null && abs(itemAmt - targetAmt) <= maxOf(1.0, targetAmt * 0.02)) {
                score += 0.65f
                reasons.add("Amount matched: ₹$amountStr")
            } else if (item.ocrText.contains(amountStr)) {
                score += 0.50f
                reasons.add("Matched amount text: $amountStr")
            } else if (itemAmt != null) {
                score -= 0.20f
            }
        }

        // Date range filter/boost (graceful when date is missing)
        val dc = parsed.dateConstraint
        if (dc != null) {
            val capturedMatches = dc.startMs != null && dc.endMs != null &&
                item.capturedAtMs in dc.startMs..dc.endMs
            val ocrYearMatches = dc.year != null && (
                item.extractedDate?.contains(dc.year.toString()) == true ||
                    item.ocrText.contains(dc.year.toString())
                )
            val fileYearMatches = dc.year != null &&
                Instant.ofEpochMilli(item.capturedAtMs).atZone(ZoneId.systemDefault()).year == dc.year

            if (capturedMatches || ocrYearMatches || fileYearMatches) {
                score += 0.45f
                dc.description?.let { reasons.add("Date matched: $it") }
            }
        }

        return score.coerceIn(0f, 1f) to reasons
    }

    private fun computeWeightedScore(
        parsed: ParsedQuery,
        hasVectors: Boolean,
        visualSim: Float,
        textSim: Float,
        ocrScore: Float,
        catScore: Float,
        metaScore: Float,
        item: IndexedPhotoEntity,
    ): Float {
        if (!hasVectors) {
            // Clean calibrated weights when EmbeddingGemma 2 has not yet been installed
            return (ocrScore * 0.62f + catScore * 0.23f + metaScore * 0.15f).coerceIn(0f, 1f)
        }

        return when (parsed.intent) {
            SearchIntent.DOCUMENT_SEARCH -> {
                val base = visualSim * 0.22f +
                    textSim * 0.28f +
                    ocrScore * 0.34f +
                    catScore * 0.10f +
                    metaScore * 0.06f
                // If query asks for a specific destination/amount and OCR directly confirms it, reward strongly
                if (parsed.locations.isNotEmpty() && ocrScore >= 0.50f) {
                    (base + 0.12f).coerceIn(0f, 1f)
                } else {
                    base.coerceIn(0f, 1f)
                }
            }
            SearchIntent.PEOPLE_PHOTO_SEARCH, SearchIntent.VISUAL_SEARCH -> {
                // Prioritize direct visual embedding over OCR for personal photos, pets, and birthdays
                val docPenalty = if (item.predictedCategory in setOf("Bills & Payments", "Receipts & Orders", "Study & Notes") && ocrScore == 0f) {
                    0.08f
                } else 0f
                val base = visualSim * 0.66f +
                    textSim * 0.12f +
                    ocrScore * 0.12f +
                    catScore * 0.05f +
                    metaScore * 0.05f -
                    docPenalty
                base.coerceIn(0f, 1f)
            }
            SearchIntent.HYBRID_SEARCH -> {
                (visualSim * 0.36f + textSim * 0.24f + ocrScore * 0.26f + catScore * 0.08f + metaScore * 0.06f)
                    .coerceIn(0f, 1f)
            }
        }
    }

    private fun buildClarificationPrompt(
        parsed: ParsedQuery,
        topMatches: List<RetrievalMatchResult>,
    ): String {
        val cats = topMatches.take(4).map { it.entity.predictedCategory }.distinct()
        return if (cats.size > 1) {
            "Multiple close matches across ${cats.joinToString(", ")}. Try adding a destination, amount, or date to narrow \"${parsed.rawQuery}\"."
        } else {
            "Found ${topMatches.size} similar matches for \"${parsed.rawQuery}\". Tap any image below to inspect or refine your query."
        }
    }

    private fun scaleCosine(cos: Float, minFloor: Float, maxCeil: Float): Float {
        if (cos <= minFloor) return 0f
        if (cos >= maxCeil) return 1f
        return ((cos - minFloor) / (maxCeil - minFloor)).coerceIn(0f, 1f)
    }

    private fun containsWordOrPhrase(haystack: String, needle: String): Boolean {
        if (needle.isBlank()) return false
        val escaped = Regex.escape(needle.lowercase(Locale.ROOT))
        return if (needle.contains(' ')) {
            haystack.contains(needle.lowercase(Locale.ROOT))
        } else {
            Regex("""\b$escaped\b""").containsMatchIn(haystack)
        }
    }

    companion object {
        private const val MIN_SCORE_OCR_ONLY = 0.22f
        private const val MIN_SCORE_VISUAL = 0.24f
        private const val MIN_SCORE_HYBRID = 0.22f
    }
}
