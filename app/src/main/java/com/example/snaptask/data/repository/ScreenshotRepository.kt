package com.example.snaptask.data.repository

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.snaptask.data.local.AppDatabase
import com.example.snaptask.data.local.LocalScreenshotEntity
import com.example.snaptask.data.local.SafFolderManager
import com.example.snaptask.data.local.SafFolderPreview
import com.example.snaptask.data.local.SafImageItem
import com.example.snaptask.data.network.DuplicateGroupsResponseDto
import com.example.snaptask.data.network.Resource
import com.example.snaptask.data.network.ScreenshotStatsDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Strictly local, offline-capable screenshot repository backed by Storage Access Framework (SAF)
 * and SQLite [AppDatabase]. Holds zero reference to [ApiService] or MediaStore gallery queries
 * so no screenshot image, URI, OCR text, or extracted detail can ever leave the device.
 */
class ScreenshotRepository(
    private val context: Context,
    val safFolderManager: SafFolderManager,
    val database: AppDatabase,
) {
    private val _screenshotsFlow = MutableStateFlow<List<LocalScreenshotEntity>>(emptyList())
    val allScreenshots: Flow<List<LocalScreenshotEntity>> = _screenshotsFlow.asStateFlow()

    private val _trashedFlow = MutableStateFlow<List<LocalScreenshotEntity>>(emptyList())
    val trashedScreenshots: Flow<List<LocalScreenshotEntity>> = _trashedFlow.asStateFlow()

    suspend fun refreshFromDb() = withContext(Dispatchers.IO) {
        val rawActive = database.getAllActive()
        if (rawActive.isNotEmpty() && !safFolderManager.hasValidPersistedPermission()) {
            // No valid SAF folder permission held on this device/account: prune phantom/unreadable rows
            database.deletePermanently(rawActive.map { it.id })
            _screenshotsFlow.value = emptyList()
        } else {
            val invalidIds = mutableListOf<Long>()
            val validActive = mutableListOf<LocalScreenshotEntity>()
            for (item in rawActive) {
                val readable = runCatching {
                    val uri = Uri.parse(item.contentUri)
                    val doc = DocumentFile.fromSingleUri(context, uri)
                    doc != null && doc.exists() && doc.canRead()
                }.getOrDefault(false)
                if (readable) {
                    validActive.add(item)
                } else {
                    invalidIds.add(item.id)
                }
            }
            if (invalidIds.isNotEmpty()) {
                database.deletePermanently(invalidIds)
            }
            _screenshotsFlow.value = validActive
        }
        _trashedFlow.value = database.getTrashed()
    }

    suspend fun previewSafFolder(): SafFolderPreview? {
        return safFolderManager.previewSelectedFolder()
    }

    /**
     * Synchronizes discovered SAF images with app-private SQLite without contacting any network API.
     * Existing already-classified entries retain their classification state unless re-processed.
     */
    suspend fun syncSafImagesToDb(images: List<SafImageItem>): List<LocalScreenshotEntity> = withContext(Dispatchers.IO) {
        val existingMap = database.getAllActive().associateBy { it.id }
        val resultEntities = mutableListOf<LocalScreenshotEntity>()
        val validIds = HashSet<Long>(images.size)

        for (img in images) {
            validIds.add(img.id)
            val existing = existingMap[img.id]
            val entity = if (existing != null) {
                existing.copy(
                    contentUri = img.contentUri,
                    size = img.sizeBytes,
                    capturedAt = img.lastModified,
                )
            } else {
                LocalScreenshotEntity(
                    id = img.id,
                    contentUri = img.contentUri,
                    displayName = img.displayName,
                    capturedAt = img.lastModified,
                    size = img.sizeBytes,
                    ocrStatus = "PENDING",
                    category = "Other",
                    backendId = null,
                    status = "active",
                )
            }
            if (existing == null) {
                database.insertOrUpdate(entity)
            }
            resultEntities.add(entity)
        }

        database.pruneMissingActive(validIds)
        refreshFromDb()
        resultEntities
    }

    suspend fun searchScreenshots(query: String): List<LocalScreenshotEntity> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext _screenshotsFlow.value
        database.searchLocal(trimmed)
    }

    suspend fun correctScreenshotCategory(id: Long, newCategory: String): Boolean = withContext(Dispatchers.IO) {
        database.updateCategory(id, newCategory)
        refreshFromDb()
        true
    }

    suspend fun getDuplicateGroups(): DuplicateGroupsResponseDto? = null

    suspend fun restoreScreenshots(ids: List<Long>) = withContext(Dispatchers.IO) {
        database.restoreFromTrash(ids)
        refreshFromDb()
    }

    suspend fun deletePermanently(ids: List<Long>) = withContext(Dispatchers.IO) {
        database.deletePermanently(ids)
        refreshFromDb()
    }

    /**
     * Dismisses all scanned screenshots from SnapTask's local app database & cache
     * without modifying or deleting any original files in the user's SAF folder.
     */
    suspend fun dismissScannedLibrary(): Unit = withContext(Dispatchers.IO) {
        database.clearLocalScreenshots()
        clearAppImageCache()
        _screenshotsFlow.value = emptyList()
        _trashedFlow.value = emptyList()
    }

    /**
     * Revokes the persisted SAF folder URI permission and clears local scanned entries.
     */
    suspend fun disconnectFolderAndClear(): Unit = withContext(Dispatchers.IO) {
        safFolderManager.disconnectFolder()
        dismissScannedLibrary()
    }

    private fun clearAppImageCache() {
        try {
            val imageCacheDir = java.io.File(context.cacheDir, "image_cache")
            if (imageCacheDir.exists()) {
                imageCacheDir.deleteRecursively()
            }
            context.cacheDir.listFiles()?.forEach { child ->
                val name = child.name.lowercase()
                if (child.isFile && (name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".webp") || name.startsWith("snap_"))) {
                    child.delete()
                }
            }
        } catch (_: Exception) {}
    }

    suspend fun getStats(): Resource<ScreenshotStatsDto> = withContext(Dispatchers.IO) {
        val active = database.getAllActive()
        val trashed = database.getTrashed()
        val totalBytes = active.sumOf { it.size }
        val datedCount = active.count { it.eventDate != null }
        val unclassifiedCount = active.count { it.category.equals("Other", ignoreCase = true) }

        Resource.Success(
            ScreenshotStatsDto(
                total = active.size,
                dated = datedCount,
                nonDated = active.size - datedCount,
                unclassified = unclassifiedCount,
                pendingCleanup = trashed.size,
                totalSizeBytes = totalBytes,
            )
        )
    }
}
