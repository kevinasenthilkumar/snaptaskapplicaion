package com.example.snaptask.data.cleaner

import android.content.Context
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.documentfile.provider.DocumentFile
import com.example.snaptask.data.repository.ScreenshotRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Local SAF-compatible media cleanup handler.
 * Operates strictly on the user-selected SAF folder URIs and app-private SQLite,
 * without touching MediaStore gallery queries or sending network deletion calls.
 */
class MediaCleaner(
    private val context: Context,
    private val repository: ScreenshotRepository,
) {
    /**
     * SAF documents live inside the user-selected folder and are trashed in SnapTask's
     * local database first (recoverable inside Recently Deleted before permanent deletion).
     */
    fun requestTrash(
        uris: List<Uri>,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
    ): Boolean = false

    fun requestRestore(
        uris: List<Uri>,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
    ): Boolean = false

    fun requestPermanentDelete(
        uris: List<Uri>,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
    ): Boolean = false

    suspend fun onTrashConfirmed(ids: List<Long>) = withContext(Dispatchers.IO) {
        repository.database.markAsTrashed(ids)
        repository.refreshFromDb()
    }

    suspend fun onPermanentDeleteConfirmed(
        uris: List<Uri> = emptyList(),
        ids: List<Long>,
    ) = withContext(Dispatchers.IO) {
        val targetUris = if (uris.isNotEmpty()) {
            uris
        } else {
            repository.database.getUrisByIds(ids).mapNotNull {
                try { Uri.parse(it) } catch (_: Exception) { null }
            }
        }

        // Delete explicitly confirmed documents via SAF DocumentFile (within user-authorized folder only)
        for (uri in targetUris) {
            try {
                val doc = DocumentFile.fromSingleUri(context, uri)
                if (doc != null && doc.exists()) {
                    doc.delete()
                }
            } catch (_: Exception) {}
        }

        repository.deletePermanently(ids)
    }

    suspend fun onPermanentDeleteConfirmed(ids: List<Long>) = withContext(Dispatchers.IO) {
        onPermanentDeleteConfirmed(emptyList(), ids)
    }

    suspend fun onRestoreConfirmed(ids: List<Long>) = withContext(Dispatchers.IO) {
        repository.restoreScreenshots(ids)
    }
}
