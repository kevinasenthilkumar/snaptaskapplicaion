package com.example.snaptask.data.ai

import android.content.Context

data class ClassificationResult(
    val category: String,
    val confidence: Float,
    val title: String? = null,
    val eventDate: String? = null,
    val alternatives: List<AlternativeCategory> = emptyList(),
)

/**
 * Thread-safe on-device AI classifier backed exclusively by the exported
 * scikit-learn model (`assets/snaptask_classifier_model.json`).
 * Zero network calls and zero hardcoded keyword classification rules.
 */
object LocalClassifier {

    @Volatile
    private var engine: OnDeviceModelClassifier? = null

    fun ensureInitialized(context: Context) {
        if (engine == null) {
            synchronized(this) {
                if (engine == null) {
                    engine = OnDeviceModelClassifier.fromAssets(context.applicationContext)
                }
            }
        }
    }

    internal fun initializeWithEngine(modelClassifier: OnDeviceModelClassifier) {
        engine = modelClassifier
    }

    fun classify(text: String, fallbackFileName: String? = null, context: Context? = null): ClassificationResult {
        if (engine == null && context != null) {
            ensureInitialized(context)
        }
        val activeEngine = engine
            ?: throw IllegalStateException(
                "OnDeviceModelClassifier is not initialized. Call LocalClassifier.ensureInitialized(context) first."
            )

        val res = activeEngine.classify(text = text, fallbackFileName = fallbackFileName)
        return ClassificationResult(
            category = res.category,
            confidence = res.confidence,
            title = res.title,
            eventDate = res.eventDate,
            alternatives = res.alternatives,
        )
    }
}
