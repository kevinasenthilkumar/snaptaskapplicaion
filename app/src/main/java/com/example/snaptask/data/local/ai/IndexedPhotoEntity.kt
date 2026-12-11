package com.example.snaptask.data.local.ai

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PhotoIndexingStatus {
    PENDING,
    PROCESSING,
    INDEXED,
    FAILED,
    ACCESS_LOST;

    companion object {
        fun fromString(raw: String?): PhotoIndexingStatus {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
        }
    }
}

/**
 * Local Room entity representing a single user-imported SAF photo/document, its extracted
 * on-device OCR text, classifier category, metadata, and binary EmbeddingGemma 2 vectors.
 * Stored strictly in app-private storage; never synced or uploaded off-device.
 */
@Entity(
    tableName = "indexed_photos",
    indices = [
        Index(value = ["indexingStatus"]),
        Index(value = ["predictedCategory"]),
        Index(value = ["capturedAtMs"]),
    ],
)
data class IndexedPhotoEntity(
    @PrimaryKey val imageId: Long,
    val contentUri: String,
    val displayName: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val capturedAtMs: Long,
    val sizeBytes: Long,
    val contentFingerprint: String,
    val ocrText: String,
    val predictedCategory: String,
    val categoryConfidence: Float,
    val extractedTitle: String? = null,
    val extractedDate: String? = null,
    val extractedLocation: String? = null,
    val extractedAmount: Double? = null,
    @ColumnInfo(typeAffinity = ColumnInfo.BLOB) val textEmbedding: ByteArray? = null,
    @ColumnInfo(typeAffinity = ColumnInfo.BLOB) val imageEmbedding: ByteArray? = null,
    val embeddingDim: Int = 0,
    val indexingStatus: String = PhotoIndexingStatus.PENDING.name,
    val errorMessage: String? = null,
    val lastIndexedAtMs: Long = 0L,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is IndexedPhotoEntity) return false
        return imageId == other.imageId &&
            contentUri == other.contentUri &&
            displayName == other.displayName &&
            mimeType == other.mimeType &&
            width == other.width &&
            height == other.height &&
            capturedAtMs == other.capturedAtMs &&
            sizeBytes == other.sizeBytes &&
            contentFingerprint == other.contentFingerprint &&
            ocrText == other.ocrText &&
            predictedCategory == other.predictedCategory &&
            categoryConfidence == other.categoryConfidence &&
            extractedTitle == other.extractedTitle &&
            extractedDate == other.extractedDate &&
            extractedLocation == other.extractedLocation &&
            extractedAmount == other.extractedAmount &&
            textEmbedding.contentEquals(other.textEmbedding) &&
            imageEmbedding.contentEquals(other.imageEmbedding) &&
            embeddingDim == other.embeddingDim &&
            indexingStatus == other.indexingStatus &&
            errorMessage == other.errorMessage &&
            lastIndexedAtMs == other.lastIndexedAtMs
    }

    override fun hashCode(): Int {
        var result = imageId.hashCode()
        result = 31 * result + contentUri.hashCode()
        result = 31 * result + displayName.hashCode()
        result = 31 * result + contentFingerprint.hashCode()
        result = 31 * result + indexingStatus.hashCode()
        result = 31 * result + (textEmbedding?.contentHashCode() ?: 0)
        result = 31 * result + (imageEmbedding?.contentHashCode() ?: 0)
        return result
    }
}
