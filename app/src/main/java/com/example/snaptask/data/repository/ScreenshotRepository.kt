package com.example.snaptask.data.repository

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.example.snaptask.data.local.AppDatabase
import com.example.snaptask.data.local.LocalScreenshotEntity
import com.example.snaptask.data.network.*
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

class ScreenshotRepository(
    private val context: Context,
    private val apiService: ApiService,
    val database: AppDatabase,
) {
    private val _screenshotsFlow = MutableStateFlow<List<LocalScreenshotEntity>>(emptyList())
    val allScreenshots: Flow<List<LocalScreenshotEntity>> = _screenshotsFlow.asStateFlow()

    private val _trashedFlow = MutableStateFlow<List<LocalScreenshotEntity>>(emptyList())
    val trashedScreenshots: Flow<List<LocalScreenshotEntity>> = _trashedFlow.asStateFlow()

    private var contentObserver: ContentObserver? = null

    suspend fun refreshFromDb() = withContext(Dispatchers.IO) {
        _screenshotsFlow.value = database.getAllActive()
        _trashedFlow.value = database.getTrashed()
    }

    suspend fun queryAndSyncScreenshots(): List<LocalScreenshotEntity> = withContext(Dispatchers.IO) {
        val existingMap = database.getAllActive().associateBy { it.id }.toMutableMap()
        val newEntities = mutableListOf<LocalScreenshotEntity>()

        val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.SIZE,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Images.Media.RELATIVE_PATH else MediaStore.Images.Media.DATA,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
        )

        val pathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.RELATIVE_PATH
        } else {
            MediaStore.Images.Media.DATA
        }

        // Strict screenshot detection across device OEMs (Samsung, Xiaomi, Pixel, OnePlus, Vivo, Oppo)
        val selection = StringBuilder()
        selection.append("(")
        selection.append("$pathColumn LIKE ? OR ")
        selection.append("$pathColumn LIKE ? OR ")
        selection.append("${MediaStore.Images.Media.BUCKET_DISPLAY_NAME} LIKE ? OR ")
        selection.append("${MediaStore.Images.Media.BUCKET_DISPLAY_NAME} LIKE ? OR ")
        selection.append("${MediaStore.Images.Media.DISPLAY_NAME} LIKE ? OR ")
        selection.append("${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?")
        selection.append(") AND ")
        selection.append("${MediaStore.Images.Media.MIME_TYPE} IN (?, ?, ?)")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection.append(" AND ${MediaStore.Images.Media.IS_PENDING} = 0")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            selection.append(" AND ${MediaStore.Images.Media.IS_TRASHED} = 0")
        }

        val selectionArgs = arrayOf(
            "%Screenshots%",
            "%DCIM/Screenshots%",
            "%Screenshot%",
            "%Screenshots%",
            "%Screenshot%",
            "%ScreenCapture%",
            "image/png",
            "image/jpeg",
            "image/webp"
        )

        val sortOrder = "${MediaStore.Images.Media.DATE_TAKEN} DESC"

        try {
            context.contentResolver.query(collectionUri, projection, selection.toString(), selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "Screenshot"
                    val dateTaken = cursor.getLong(dateCol)
                    val size = cursor.getLong(sizeCol)

                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)

                    val existing = existingMap[id]
                    if (existing != null) {
                        newEntities.add(existing)
                    } else {
                        val entity = LocalScreenshotEntity(
                            id = id,
                            contentUri = uri.toString(),
                            displayName = name,
                            capturedAt = if (dateTaken > 0) dateTaken else System.currentTimeMillis(),
                            size = size,
                            ocrStatus = "PENDING",
                        )
                        newEntities.add(entity)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (newEntities.isNotEmpty()) {
            database.insertAll(newEntities)
        }
        refreshFromDb()
        newEntities
    }

    suspend fun uploadAndAnalyze(entity: LocalScreenshotEntity): LocalScreenshotEntity = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(entity.contentUri)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext entity
            if (bytes.isEmpty()) return@withContext entity

            val mimeType = context.contentResolver.getType(uri) ?: "image/png"
            val requestFile = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
            val filePart = MultipartBody.Part.createFormData("file", entity.displayName, requestFile)

            val response = apiService.uploadScreenshot(filePart)
            if (response.isSuccessful && response.body()?.success == true) {
                val dto = response.body()?.data?.screenshot
                if (dto != null) {
                    val updated = entity.copy(
                        backendId = dto.id,
                        category = dto.category,
                        confidence = (dto.confidence ?: dto.classificationConfidence)?.toFloat() ?: entity.confidence,
                        extractedTitle = dto.extractedTitle ?: entity.extractedTitle,
                        extractedDescription = dto.extractedDescription ?: entity.extractedDescription,
                        eventDate = dto.extractedDate ?: entity.eventDate,
                        eventTime = dto.extractedTime ?: entity.eventTime,
                        extractedLocation = dto.extractedLocation ?: entity.extractedLocation,
                        extractedAmount = dto.extractedAmount ?: entity.extractedAmount,
                        extractedCurrency = dto.extractedCurrency ?: entity.extractedCurrency,
                        summary = dto.summary ?: entity.summary,
                        isSensitive = dto.isSensitive ?: entity.isSensitive,
                        sensitiveTypes = dto.sensitiveTypes?.joinToString(", ") ?: entity.sensitiveTypes,
                        alternativesJson = if (!dto.alternatives.isNullOrEmpty()) Gson().toJson(dto.alternatives) else entity.alternativesJson,
                        duplicateGroupId = dto.duplicateGroupId ?: entity.duplicateGroupId,
                        ocrText = dto.ocrText ?: entity.ocrText,
                        ocrStatus = "DONE"
                    )
                    database.insertOrUpdate(updated)
                    refreshFromDb()
                    return@withContext updated
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        entity
    }

    suspend fun uploadScreenshotFile(entity: LocalScreenshotEntity): Long? = withContext(Dispatchers.IO) {
        val updated = uploadAndAnalyze(entity)
        updated.backendId
    }

    suspend fun searchScreenshots(query: String): List<LocalScreenshotEntity> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext _screenshotsFlow.value

        // 1. Local fast search
        val localMatches = database.searchLocal(trimmed)

        // 2. Try remote semantic search to augment ranking
        try {
            val response = apiService.searchSemantic(trimmed)
            if (response.isSuccessful && response.body()?.success == true) {
                val remoteScreenshots = response.body()?.data?.screenshots ?: emptyList()
                val remoteIds = remoteScreenshots.map { it.id }.toSet()
                val matchedFromRemote = _screenshotsFlow.value.filter { it.backendId in remoteIds }

                // Combine and deduplicate preserving ranking order
                val combined = (matchedFromRemote + localMatches).distinctBy { it.id }
                return@withContext combined
            }
        } catch (_: Exception) {}

        localMatches
    }

    suspend fun correctScreenshotCategory(id: Long, newCategory: String): Boolean = withContext(Dispatchers.IO) {
        database.updateCategory(id, newCategory)
        val entity = _screenshotsFlow.value.firstOrNull { it.id == id }
        if (entity?.backendId != null) {
            try {
                apiService.correctCategory(entity.backendId, CategoryCorrectionRequest(newCategory))
            } catch (_: Exception) {}
        }
        refreshFromDb()
        true
    }

    suspend fun getDuplicateGroups(): DuplicateGroupsResponseDto? = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getDuplicates()
            if (response.isSuccessful) {
                return@withContext response.body()?.data
            }
        } catch (_: Exception) {}
        null
    }

    fun registerContentObserver(onContentChanged: () -> Unit) {
        if (contentObserver != null) return
        val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                onContentChanged()
            }
        }
        context.contentResolver.registerContentObserver(uri, true, contentObserver!!)
    }

    fun unregisterContentObserver() {
        contentObserver?.let {
            context.contentResolver.unregisterContentObserver(it)
            contentObserver = null
        }
    }

    suspend fun restoreScreenshots(ids: List<Long>) = withContext(Dispatchers.IO) {
        database.restoreFromTrash(ids)
        refreshFromDb()
    }

    suspend fun deletePermanently(ids: List<Long>) = withContext(Dispatchers.IO) {
        database.deletePermanently(ids)
        refreshFromDb()
        for (id in ids) {
            try {
                deleteScreenshot(id)
            } catch (_: Exception) {}
        }
    }

    suspend fun deleteScreenshot(id: Long): Resource<Unit> = safeApiCall { apiService.deleteScreenshot(id) }

    /**
     * Dismisses all scanned screenshots from SnapTask's local folders, cache, and server copies
     * without deleting or modifying any original photos in the device gallery.
     */
    suspend fun dismissScannedLibrary(): Unit = withContext(Dispatchers.IO) {
        unregisterContentObserver()

        val activeBackendIds = database.getAllActive().mapNotNull { it.backendId }
        val trashedBackendIds = database.getTrashed().mapNotNull { it.backendId }
        val backendIdsToRemove = (activeBackendIds + trashedBackendIds).distinct()

        // Clear local SnapTask folders and classification cache immediately
        database.clearLocalScreenshots()
        clearAppImageCache()
        _screenshotsFlow.value = emptyList()
        _trashedFlow.value = emptyList()

        // Clean up temporary uploaded copies from SnapTask backend (never touches device gallery)
        for (backendId in backendIdsToRemove) {
            try {
                apiService.deleteScreenshot(backendId)
                apiService.purgeFromTrash(backendId)
            } catch (_: Exception) {}
        }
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

    suspend fun getStats(): Resource<ScreenshotStatsDto> = safeApiCall { apiService.getScreenshotStats() }
}
