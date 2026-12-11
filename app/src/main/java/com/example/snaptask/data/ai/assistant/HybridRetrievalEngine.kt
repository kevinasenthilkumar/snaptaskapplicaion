package com.example.snaptask.data.ai.assistant

import com.example.snaptask.data.local.ai.EmbeddingBinaryCodec
import com.example.snaptask.data.local.ai.IndexedPhotoEntity
import com.example.snaptask.data.local.ai.PhotoIndexingStatus
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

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
    private val minRelevanceThreshold: Float = MIN_RELEVANCE_THRESHOLD,
) {

    private data class OcrScoreDetail(
        val score: Float,
        val reasons: List<String>,
        val matchedCoreCount: Int,
        val totalNonLocCore: Int,
        val matchedLocation: Boolean,
    )

    suspend fun search(
        rawQuery: String,
        candidates: List<IndexedPhotoEntity>,
        maxResults: Int? = null,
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

            // Map cosine similarities into calibrated [0, 1] band without saturating unrelated
            // dual-encoder neighbours (~0.30..0.45) to 100%.
            val normVisual = scaleCosine(rawImgCos, minFloor = 0.20f, maxCeil = 0.56f)
            val normTextVec = scaleCosine(rawTxtCos, minFloor = 0.30f, maxCeil = 0.78f)

            val ocrDetail = computeOcrAndKeywordScore(parsed, item)
            val ocrScore = ocrDetail.score
            val ocrReasons = ocrDetail.reasons
            val (catScore, catReason) = computeCategoryScore(parsed, item)
            val (metaScore, metaReasons) = computeMetadataScore(parsed, item)

            val finalScore = computeWeightedScore(
                parsed = parsed,
                hasVectors = modelUsed && (imgVec != null || txtVec != null),
                visualSim = normVisual,
                textSim = normTextVec,
                ocrDetail = ocrDetail,
                catScore = catScore,
                metaScore = metaScore,
                item = item,
            ).coerceIn(0f, 1f)

            val finalPercent = (finalScore * 100f).roundToInt()
            val minPercent = (minRelevanceThreshold * 100f).roundToInt()

            if (finalScore > minRelevanceThreshold && finalPercent > minPercent) {
                val reasons = mutableListOf<String>()
                reasons.addAll(ocrReasons)
                if (normVisual >= 0.65f) {
                    reasons.add("Strong visual similarity")
                } else if (normVisual >= 0.40f) {
                    reasons.add("Visual semantic match")
                }
                if (normTextVec >= 0.65f && ocrReasons.isEmpty()) {
                    reasons.add("Strong text meaning match")
                } else if (normTextVec >= 0.40f && ocrReasons.isEmpty()) {
                    reasons.add("Text semantic match")
                }
                if (catReason != null) reasons.add(catReason)
                reasons.addAll(metaReasons)
                if (reasons.isEmpty()) {
                    reasons.add("Matched category: ${item.predictedCategory}")
                }

                val label = when {
                    finalScore >= 0.80f -> "Strong match"
                    else -> "Relevant match"
                }

                scored.add(
                    RetrievalMatchResult(
                        entity = item,
                        finalScore = finalScore,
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

        val sorted = scored.sortedWith(
            compareByDescending<RetrievalMatchResult> { it.finalScore }
                .thenByDescending { it.ocrLexicalScore }
                .thenByDescending { it.entity.capturedAtMs }
        )
        val ranked = if (maxResults != null && maxResults > 0) sorted.take(maxResults) else sorted

        val topScore = ranked.firstOrNull()?.finalScore ?: 0f
        val secondScore = ranked.getOrNull(1)?.finalScore ?: 0f
        val isAmbiguous = ranked.size >= 2 && (topScore - secondScore) < 0.06f && topScore < 0.78f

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

        val emptyMessage = if (ranked.isEmpty()) EMPTY_RESULTS_MESSAGE else null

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
    ): OcrScoreDetail {
        val hay = buildString {
            append(item.ocrText).append(' ')
            append(item.displayName).append(' ')
            append(item.extractedTitle.orEmpty()).append(' ')
            append(item.extractedLocation.orEmpty())
        }.lowercase(Locale.ROOT)

        val nonLocCore = parsed.coreKeywords.filter { it !in parsed.locations }
        if (hay.isBlank()) {
            return OcrScoreDetail(
                score = 0f,
                reasons = emptyList(),
                matchedCoreCount = 0,
                totalNonLocCore = nonLocCore.size,
                matchedLocation = false,
            )
        }

        val reasons = mutableListOf<String>()
        var score = 0f
        var matchedLocation = false

        // Location / destination exact or alias hit (e.g., Bangalore / Bengaluru / SBC)
        if (parsed.locations.isNotEmpty()) {
            val matchedLocations = parsed.locations.filter { loc ->
                val aliases = listOf(loc) + parsed.expandedOcrTerms.filter { it.length >= 3 }
                aliases.any { term -> containsWordOrPhrase(hay, term) }
            }
            if (matchedLocations.isNotEmpty()) {
                matchedLocation = true
                score += 0.36f
                reasons.add("Matched location: ${matchedLocations.joinToString(", ") { it.replaceFirstChar { c -> c.titlecase(Locale.ROOT) } }}")
            } else if (parsed.needsDocumentText) {
                score -= 0.12f
            }
        }

        // Core query keywords
        var matchedCoreCount = 0
        if (nonLocCore.isNotEmpty()) {
            val matchedCore = nonLocCore.filter { kw -> containsWordOrPhrase(hay, kw) }
            matchedCoreCount = matchedCore.size
            val ratio = matchedCoreCount.toFloat() / nonLocCore.size.toFloat()
            if (matchedCore.isNotEmpty()) {
                val coreWeight = if (parsed.locations.isEmpty()) 0.72f else 0.42f
                score += (ratio * coreWeight)
                if (parsed.locations.isEmpty() && nonLocCore.size >= 2 && matchedCoreCount == nonLocCore.size) {
                    score += 0.14f
                }
                if (nonLocCore.size >= 2) {
                    val hasAdjacentPhrase = (0 until nonLocCore.size - 1).any { idx ->
                        containsWordOrPhrase(hay, "${nonLocCore[idx]} ${nonLocCore[idx + 1]}")
                    }
                    if (hasAdjacentPhrase) {
                        score += 0.14f
                    }
                }
                reasons.add("OCR keywords: ${matchedCore.take(4).joinToString(", ")}")
            }
        }

        // Synonym / document-domain expansion hits (e.g., IRCTC/PNR for "railway reservation")
        if (parsed.expandedOcrTerms.isNotEmpty()) {
            val synonymHits = parsed.expandedOcrTerms
                .filter { it !in parsed.locations && it !in nonLocCore && containsWordOrPhrase(hay, it) }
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
            if (item.ocrText.length > 80 && matchedCoreCount == 0 && reasons.isEmpty()) {
                score -= 0.12f
            }
        }

        return OcrScoreDetail(
            score = score.coerceIn(0f, 1f),
            reasons = reasons,
            matchedCoreCount = matchedCoreCount,
            totalNonLocCore = nonLocCore.size,
            matchedLocation = matchedLocation,
        )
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
        ocrDetail: OcrScoreDetail,
        catScore: Float,
        metaScore: Float,
        item: IndexedPhotoEntity,
    ): Float {
        val ocrScore = ocrDetail.score
        val totalCore = ocrDetail.totalNonLocCore
        val matchedCore = ocrDetail.matchedCoreCount

        if (!hasVectors) {
            var offlineScore = ocrScore * 0.78f + catScore * 0.12f + metaScore * 0.10f
            if (parsed.locations.isNotEmpty() && !ocrDetail.matchedLocation) {
                offlineScore -= 0.25f
            }
            if (totalCore >= 2 && matchedCore == 0) {
                offlineScore = 0f
            }
            return offlineScore.coerceIn(0f, 1f)
        }

        return when (parsed.intent) {
            SearchIntent.DOCUMENT_SEARCH -> {
                var base = visualSim * 0.20f +
                    textSim * 0.26f +
                    ocrScore * 0.36f +
                    catScore * 0.12f +
                    metaScore * 0.06f
                if (ocrScore >= 0.65f && (matchedCore >= 1 || ocrDetail.matchedLocation)) {
                    base += 0.08f
                }
                if (parsed.locations.isNotEmpty()) {
                    base += if (ocrDetail.matchedLocation) 0.06f else -0.22f
                }
                if (totalCore >= 1 && matchedCore == 0 && metaScore < 0.45f) {
                    base -= 0.18f
                }
                base.coerceIn(0f, 1f)
            }
            SearchIntent.PEOPLE_PHOTO_SEARCH, SearchIntent.VISUAL_SEARCH -> {
                val isDocLike = item.predictedCategory in setOf("Bills & Payments", "Receipts & Orders", "Study & Notes", "Tickets") ||
                    (item.ocrText.length > 80 && matchedCore == 0)
                val docPenalty = if (isDocLike) 0.25f else 0f
                val base = if (ocrScore > 0.15f) {
                    visualSim * 0.62f +
                        textSim * 0.14f +
                        ocrScore * 0.16f +
                        catScore * 0.04f +
                        metaScore * 0.04f
                } else {
                    visualSim * 0.84f +
                        textSim * 0.08f +
                        ocrScore * 0.03f +
                        catScore * 0.03f +
                        metaScore * 0.02f
                }
                (base - docPenalty).coerceIn(0f, 1f)
            }
            SearchIntent.HYBRID_SEARCH -> {
                val expectsText = totalCore >= 2 || TEXT_QUERY_CUE_WORDS.any {
                    containsWordOrPhrase(parsed.normalizedQuery, it)
                }
                if (expectsText) {
                    var base = visualSim * 0.25f +
                        textSim * 0.25f +
                        ocrScore * 0.38f +
                        catScore * 0.06f +
                        metaScore * 0.06f
                    if (ocrScore >= 0.65f && matchedCore >= minOf(2, totalCore) && (visualSim >= 0.20f || textSim >= 0.25f)) {
                        base += 0.10f
                    }
                    if (totalCore >= 2 && matchedCore == 0) {
                        // Do not surface unrelated images just because nearest-neighbour embeddings are close
                        val hasScreenshotWord = containsWordOrPhrase(parsed.normalizedQuery, "screenshot") ||
                            containsWordOrPhrase(parsed.normalizedQuery, "screenshots")
                        base -= if (item.ocrText.trim().length > 20 || hasScreenshotWord) 0.18f else 0.08f
                    } else if (totalCore >= 3 && matchedCore == 1) {
                        base -= 0.12f
                    }
                    base.coerceIn(0f, 1f)
                } else {
                    (visualSim * 0.72f + textSim * 0.14f + ocrScore * 0.10f + catScore * 0.04f)
                        .coerceIn(0f, 1f)
                }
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
        /**
         * Central minimum relevance threshold (strictly > 60%).
         * Tune this single value after testing with real images.
         */
        const val MIN_RELEVANCE_THRESHOLD = 0.60f
        const val EMPTY_RESULTS_MESSAGE = "No relevant photos found. Try different keywords."

        private val TEXT_QUERY_CUE_WORDS = setOf(
            "screenshot", "screenshots", "screen", "profile", "setup", "settings",
            "login", "signup", "register", "dashboard", "page", "app", "form",
            "document", "certificate", "id", "card", "pdf",
        )
    }
}
