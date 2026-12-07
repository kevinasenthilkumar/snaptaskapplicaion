package com.example.snaptask.data.ai

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import java.io.InputStream
import java.io.InputStreamReader
import java.util.Locale
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

data class AlternativeCategory(
    val category: String,
    val confidence: Float,
)

data class OnDeviceClassificationResult(
    val category: String,
    val confidence: Float,
    val alternatives: List<AlternativeCategory>,
    val title: String? = null,
    val eventDate: String? = null,
)

/**
 * Pure-Kotlin inference engine matching the trained scikit-learn Pipeline
 * (`TfidfVectorizer(ngram_range=(1,2), sublinear_tf=True, lowercase=True)` +
 * `CalibratedClassifierCV(LogisticRegression, method='sigmoid', cv=3)`)
 * exported from `snaptask-ai/app/ml/model.joblib` into `assets/snaptask_classifier_model.json`.
 *
 * Runs 100% locally and offline without invoking any remote Python/PHP service.
 */
class OnDeviceModelClassifier(model: ExportedModelData) {

    private val classes: Array<String> = model.classes.toTypedArray()
    private val vocabulary: Map<String, Int> = model.vocabulary
    private val idf: DoubleArray = model.idf.toDoubleArray()
    private val sublinearTf: Boolean = model.sublinearTf
    private val lowercase: Boolean = model.lowercase
    private val minNgram: Int = model.ngramRange.getOrElse(0) { 1 }
    private val maxNgram: Int = model.ngramRange.getOrElse(1) { 2 }
    private val confidenceThreshold: Double = model.confidenceThreshold

    private data class CompiledFold(
        val coef: Array<DoubleArray>,
        val intercept: DoubleArray,
        val calA: DoubleArray,
        val calB: DoubleArray,
    )

    private val folds: List<CompiledFold> = model.folds.map { fold ->
        CompiledFold(
            coef = fold.coef.map { it.toDoubleArray() }.toTypedArray(),
            intercept = fold.intercept.toDoubleArray(),
            calA = fold.calibrators.map { it.a }.toDoubleArray(),
            calB = fold.calibrators.map { it.b }.toDoubleArray(),
        )
    }

    fun classify(text: String, fallbackFileName: String? = null): OnDeviceClassificationResult {
        val trimmed = text.trim()
        val extractedTitle = extractTitle(text) ?: fallbackFileName
        val extractedDate = extractIsoDate(text)

        if (trimmed.length < MIN_TEXT_LENGTH) {
            return OnDeviceClassificationResult(
                category = OTHER_CATEGORY,
                confidence = confidenceThreshold.toFloat(),
                alternatives = emptyList(),
                title = extractedTitle,
                eventDate = extractedDate,
            )
        }

        val tfidf = vectorize(trimmed)
        if (tfidf.isEmpty()) {
            return OnDeviceClassificationResult(
                category = OTHER_CATEGORY,
                confidence = confidenceThreshold.toFloat(),
                alternatives = emptyList(),
                title = extractedTitle,
                eventDate = extractedDate,
            )
        }

        val nClasses = classes.size
        val avgProbs = DoubleArray(nClasses)

        for (fold in folds) {
            val foldProbs = DoubleArray(nClasses)
            var probSum = 0.0

            for (c in 0 until nClasses) {
                var logit = fold.intercept[c]
                val weights = fold.coef[c]
                for ((termIdx, value) in tfidf) {
                    logit += weights[termIdx] * value
                }
                // scikit-learn _SigmoidCalibration: 1 / (1 + exp(a * f + b))
                val z = fold.calA[c] * logit + fold.calB[c]
                val calibrated = 1.0 / (1.0 + exp(z.coerceIn(-500.0, 500.0)))
                foldProbs[c] = calibrated
                probSum += calibrated
            }

            if (probSum > 0.0) {
                for (c in 0 until nClasses) {
                    avgProbs[c] += foldProbs[c] / probSum
                }
            }
        }

        val foldCount = folds.size.coerceAtLeast(1).toDouble()
        for (c in 0 until nClasses) {
            avgProbs[c] /= foldCount
        }

        var bestIdx = 0
        for (c in 1 until nClasses) {
            if (avgProbs[c] > avgProbs[bestIdx]) {
                bestIdx = c
            }
        }

        val topProb = avgProbs[bestIdx]
        val finalCategory = if (topProb < confidenceThreshold) OTHER_CATEGORY else classes[bestIdx]

        val alternatives = (0 until nClasses)
            .filter { it != bestIdx && avgProbs[it] >= ALTERNATIVE_MIN_PROB }
            .sortedByDescending { avgProbs[it] }
            .take(3)
            .map { idx ->
                AlternativeCategory(
                    category = classes[idx],
                    confidence = avgProbs[idx].toFloat(),
                )
            }

        return OnDeviceClassificationResult(
            category = finalCategory,
            confidence = topProb.toFloat(),
            alternatives = alternatives,
            title = extractedTitle,
            eventDate = extractedDate,
        )
    }

    /**
     * Exact match to scikit-learn `TfidfVectorizer(ngram_range=(1,2), sublinear_tf=True, norm='l2')`
     * with token pattern `(?u)\b\w\w+\b`.
     */
    private fun vectorize(rawText: String): Map<Int, Double> {
        val prepared = if (lowercase) rawText.lowercase(Locale.ROOT) else rawText
        val tokens = TOKEN_REGEX.findAll(prepared).map { it.value }.toList()
        if (tokens.isEmpty()) return emptyMap()

        val counts = HashMap<Int, Int>()

        if (minNgram <= 1 && maxNgram >= 1) {
            for (token in tokens) {
                val idx = vocabulary[token]
                if (idx != null) {
                    counts[idx] = (counts[idx] ?: 0) + 1
                }
            }
        }

        if (minNgram <= 2 && maxNgram >= 2 && tokens.size >= 2) {
            for (i in 0 until tokens.size - 1) {
                val bigram = "${tokens[i]} ${tokens[i + 1]}"
                val idx = vocabulary[bigram]
                if (idx != null) {
                    counts[idx] = (counts[idx] ?: 0) + 1
                }
            }
        }

        if (counts.isEmpty()) return emptyMap()

        val weights = HashMap<Int, Double>(counts.size * 2)
        var normSq = 0.0
        for ((idx, count) in counts) {
            val tf = if (sublinearTf) 1.0 + ln(count.toDouble()) else count.toDouble()
            val w = tf * idf[idx]
            weights[idx] = w
            normSq += w * w
        }

        if (normSq <= 0.0) return emptyMap()
        val invNorm = 1.0 / sqrt(normSq)
        for ((idx, w) in weights) {
            weights[idx] = w * invNorm
        }
        return weights
    }

    private fun extractTitle(text: String): String? {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() && it.length > 3 }
        return lines.firstOrNull { line ->
            !line.contains("LTE", ignoreCase = true) &&
                !line.contains("100%", ignoreCase = true) &&
                !line.contains("VoLTE", ignoreCase = true) &&
                line.length in 5..64
        }
    }

    private fun extractIsoDate(text: String): String? {
        val isoMatch = ISO_DATE_REGEX.find(text)
        if (isoMatch != null) return isoMatch.value
        val dmyMatch = DMY_DATE_REGEX.find(text)
        if (dmyMatch != null) {
            val (day, monthStr, year) = dmyMatch.destructured
            val monthNum = MONTH_MAP[monthStr.lowercase(Locale.ROOT)] ?: return null
            val fullYear = if (year.length == 2) "20$year" else year
            return "$fullYear-$monthNum-${day.padStart(2, '0')}"
        }
        return null
    }

    data class ExportedModelData(
        val version: Int = 1,
        val classes: List<String>,
        val vocabulary: Map<String, Int>,
        val idf: List<Double>,
        @SerializedName("ngram_range") val ngramRange: List<Int> = listOf(1, 2),
        @SerializedName("sublinear_tf") val sublinearTf: Boolean = true,
        val lowercase: Boolean = true,
        @SerializedName("confidence_threshold") val confidenceThreshold: Double = 0.20,
        val folds: List<FoldData>,
    )

    data class FoldData(
        val coef: List<List<Double>>,
        val intercept: List<Double>,
        val calibrators: List<CalibratorData>,
    )

    data class CalibratorData(
        val a: Double,
        val b: Double,
    )

    companion object {
        const val ASSET_FILE_NAME = "snaptask_classifier_model.json"
        private const val OTHER_CATEGORY = "Other"
        private const val MIN_TEXT_LENGTH = 5
        private const val ALTERNATIVE_MIN_PROB = 0.05

        // Equivalent to Python's `(?u)\b\w\w+\b`
        private val TOKEN_REGEX = Regex("[\\p{L}\\p{N}_]{2,}")
        private val ISO_DATE_REGEX = Regex("\\b(20\\d{2})-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])\\b")
        private val DMY_DATE_REGEX = Regex(
            "\\b(0?[1-9]|[12]\\d|3[01])[-\\s](Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*[-\\s,]+((?:20)?\\d{2})\\b",
            RegexOption.IGNORE_CASE,
        )
        private val MONTH_MAP = mapOf(
            "jan" to "01", "feb" to "02", "mar" to "03", "apr" to "04",
            "may" to "05", "jun" to "06", "jul" to "07", "aug" to "08",
            "sep" to "09", "oct" to "10", "nov" to "11", "dec" to "12",
        )

        fun fromInputStream(input: InputStream): OnDeviceModelClassifier {
            val data = InputStreamReader(input, Charsets.UTF_8).use { reader ->
                Gson().fromJson(reader, ExportedModelData::class.java)
            }
            return OnDeviceModelClassifier(data)
        }

        fun fromAssets(context: Context): OnDeviceModelClassifier {
            return context.assets.open(ASSET_FILE_NAME).use { stream ->
                fromInputStream(stream)
            }
        }
    }
}
