package com.example.snaptask.data.cleaner

import android.app.RecoverableSecurityException
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.example.snaptask.data.repository.ScreenshotRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaCleaner(
    private val context: Context,
    private val repository: ScreenshotRepository,
) {
    fun requestTrash(
        uris: List<Uri>,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
    ): Boolean {
        if (uris.isEmpty()) return false

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val pendingIntent = MediaStore.createTrashRequest(
                    context.contentResolver,
                    uris,
                    true
                )
                val request = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                launcher.launch(request)
                true
            } catch (e: Exception) {
                false
            }
        } else {
            var allDeleted = true
            for (uri in uris) {
                try {
                    context.contentResolver.delete(uri, null, null)
                } catch (_: Exception) {
                    allDeleted = false
                }
            }
            allDeleted
        }
    }

    fun requestRestore(
        uris: List<Uri>,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
    ): Boolean {
        if (uris.isEmpty()) return false

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val pendingIntent = MediaStore.createTrashRequest(
                    context.contentResolver,
                    uris,
                    false
                )
                val request = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                launcher.launch(request)
                true
            } catch (e: Exception) {
                false
            }
        } else {
            false
        }
    }

    fun requestPermanentDelete(
        uris: List<Uri>,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
    ): Boolean {
        if (uris.isEmpty()) return false

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val pendingIntent = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    uris
                )
                val request = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                launcher.launch(request)
                true
            } catch (e: Exception) {
                false
            }
        } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
            // Android 10 (API 29) throws RecoverableSecurityException on media owned by other apps
            var launched = false
            for (uri in uris) {
                try {
                    val count = context.contentResolver.delete(uri, null, null)
                    if (count > 0) launched = true
                } catch (secEx: SecurityException) {
                    if (secEx is RecoverableSecurityException) {
                        val intentSender = secEx.userAction.actionIntent.intentSender
                        val request = IntentSenderRequest.Builder(intentSender).build()
                        launcher.launch(request)
                        launched = true
                        break
                    }
                } catch (_: Exception) {}
            }
            launched
        } else {
            var allDeleted = true
            for (uri in uris) {
                try {
                    context.contentResolver.delete(uri, null, null)
                } catch (_: Exception) {
                    allDeleted = false
                }
            }
            allDeleted
        }
    }

    suspend fun onTrashConfirmed(ids: List<Long>) = withContext(Dispatchers.IO) {
        repository.database.markAsTrashed(ids)
        for (id in ids) {
            try {
                repository.deleteScreenshot(id)
            } catch (_: Exception) {}
        }
    }

    suspend fun onPermanentDeleteConfirmed(
        uris: List<Uri> = emptyList(),
        ids: List<Long>
    ) = withContext(Dispatchers.IO) {
        val targetUris = if (uris.isNotEmpty()) {
            uris
        } else {
            repository.database.getUrisByIds(ids).mapNotNull {
                try { Uri.parse(it) } catch (_: Exception) { null }
            }
        }

        // 1. Physically delete from MediaStore / ContentResolver (Android Gallery deletion)
        for (uri in targetUris) {
            try {
                context.contentResolver.delete(uri, null, null)
            } catch (e: Exception) {
                // Fallback direct file deletion if path can be extracted
                try {
                    val projection = arrayOf(MediaStore.Images.Media.DATA)
                    context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val pathIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATA)
                            if (pathIdx >= 0) {
                                val path = cursor.getString(pathIdx)
                                if (!path.isNullOrBlank()) {
                                    val f = File(path)
                                    if (f.exists()) f.delete()
                                    MediaScannerConnection.scanFile(
                                        context,
                                        arrayOf(path),
                                        null,
                                        null
                                    )
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        // 2. Remove permanently from local Room SQLite database and sync with backend
        repository.deletePermanently(ids)
    }

    suspend fun onPermanentDeleteConfirmed(ids: List<Long>) = withContext(Dispatchers.IO) {
        onPermanentDeleteConfirmed(emptyList(), ids)
    }

    suspend fun onRestoreConfirmed(ids: List<Long>) = withContext(Dispatchers.IO) {
        repository.restoreScreenshots(ids)
    }
}
