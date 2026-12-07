package com.example.snaptask.data.local

data class LocalScreenshotEntity(
    val id: Long, // Deterministic ID derived from SAF Document URI
    val contentUri: String,
    val displayName: String,
    val capturedAt: Long,
    val size: Long,
    val ocrStatus: String, // PENDING, DONE, FAILED
    val ocrText: String? = null,
    val category: String = "Other",
    val eventDate: String? = null,
    val eventTime: String? = null,
    val confidence: Float = 0f,
    val backendId: Long? = null,
    val status: String = "active", // active, kept, trashed
    val extractedTitle: String? = null,
    val extractedDescription: String? = null,
    val extractedLocation: String? = null,
    val extractedAmount: Double? = null,
    val extractedCurrency: String? = "INR",
    val summary: String? = null,
    val isSensitive: Boolean = false,
    val sensitiveTypes: String? = null,
    val alternativesJson: String? = null,
    val duplicateGroupId: String? = null,
    val userCorrectedCategory: String? = null,
)
