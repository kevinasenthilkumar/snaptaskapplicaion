package com.example.snaptask.data.local

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.Locale

data class SafImageItem(
    val id: Long,
    val contentUri: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val relativeFolder: String,
)

data class SafFolderPreview(
    val treeUri: String,
    val folderName: String,
    val images: List<SafImageItem>,
    val skippedUnsupportedCount: Int,
    val subfoldersScanned: Int,
    val permissionError: String? = null,
)

/**
 * Manages explicit Android Storage Access Framework (SAF) folder access.
 * No broad READ_MEDIA_IMAGES / READ_EXTERNAL_STORAGE / MediaStore gallery scanning is used.
 */
class SafFolderManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _selectedFolderUri = MutableStateFlow(loadPersistedUri())
    val selectedFolderUri: StateFlow<String?> = _selectedFolderUri.asStateFlow()

    private val _selectedFolderName = MutableStateFlow(loadPersistedFolderName())
    val selectedFolderName: StateFlow<String?> = _selectedFolderName.asStateFlow()

    private fun loadPersistedUri(): String? {
        val raw = prefs.getString(KEY_TREE_URI, null) ?: return null
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        return if (hasValidPersistedPermission(uri)) raw else {
            clearStoredPrefs()
            null
        }
    }

    private fun loadPersistedFolderName(): String? {
        val uri = prefs.getString(KEY_TREE_URI, null) ?: return null
        return prefs.getString(KEY_FOLDER_NAME, null)
            ?: resolveFolderDisplayName(Uri.parse(uri))
    }

    fun hasValidPersistedPermission(uri: Uri? = getActiveTreeUri()): Boolean {
        if (uri == null) return false
        val target = uri.toString()
        val persisted = context.contentResolver.persistedUriPermissions.any { perm ->
            perm.uri.toString() == target && perm.isReadPermission
        }
        if (!persisted) return false
        return runCatching {
            val doc = DocumentFile.fromTreeUri(context, uri)
            doc != null && doc.exists() && doc.canRead()
        }.getOrDefault(false)
    }

    fun getActiveTreeUri(): Uri? {
        val raw = _selectedFolderUri.value ?: prefs.getString(KEY_TREE_URI, null) ?: return null
        return runCatching { Uri.parse(raw) }.getOrNull()
    }

    /**
     * Retains only the URI permissions for the folder explicitly picked by the user.
     * Falls back to read-only persistable permission if the provider does not grant write access.
     */
    fun savePickedFolder(treeUri: Uri): Result<String> {
        val resolver = context.contentResolver
        return try {
            try {
                resolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                resolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }

            val doc = DocumentFile.fromTreeUri(context, treeUri)
            if (doc == null || !doc.exists() || !doc.canRead()) {
                return Result.failure(SecurityException("Selected folder cannot be read or no longer exists."))
            }

            val folderName = doc.name?.takeIf { it.isNotBlank() } ?: "Selected Folder"
            prefs.edit()
                .putString(KEY_TREE_URI, treeUri.toString())
                .putString(KEY_FOLDER_NAME, folderName)
                .apply()

            _selectedFolderUri.value = treeUri.toString()
            _selectedFolderName.value = folderName
            Result.success(folderName)
        } catch (e: SecurityException) {
            Result.failure(SecurityException("Permission was denied for the selected folder.", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Releases all persisted SAF URI permissions held by SnapTask and clears local folder selection state.
     */
    fun disconnectFolder() {
        val resolver = context.contentResolver
        val currentUri = getActiveTreeUri()
        if (currentUri != null) {
            try {
                resolver.releasePersistableUriPermission(
                    currentUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (_: Exception) {
                try {
                    resolver.releasePersistableUriPermission(
                        currentUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                } catch (_: Exception) {}
            }
        }
        // Defensive release of any stale persisted URI permissions held by this app
        for (perm in resolver.persistedUriPermissions) {
            try {
                val flags = (if (perm.isReadPermission) Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or
                    (if (perm.isWritePermission) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
                if (flags != 0) {
                    resolver.releasePersistableUriPermission(perm.uri, flags)
                }
            } catch (_: Exception) {}
        }
        clearStoredPrefs()
    }

    private fun clearStoredPrefs() {
        prefs.edit().remove(KEY_TREE_URI).remove(KEY_FOLDER_NAME).apply()
        _selectedFolderUri.value = null
        _selectedFolderName.value = null
    }

    /**
     * Inspects ONLY the user-selected SAF folder and its subfolders without running OCR or AI yet.
     * Used both for pre-classification review/preview and as input to the local classifier pipeline.
     */
    suspend fun previewSelectedFolder(): SafFolderPreview? = withContext(Dispatchers.IO) {
        val treeUri = getActiveTreeUri() ?: return@withContext null
        if (!hasValidPersistedPermission(treeUri)) {
            return@withContext SafFolderPreview(
                treeUri = treeUri.toString(),
                folderName = _selectedFolderName.value ?: "Selected Folder",
                images = emptyList(),
                skippedUnsupportedCount = 0,
                subfoldersScanned = 0,
                permissionError = "Folder access was revoked or the folder is unavailable. Please select a folder again.",
            )
        }

        val root = try {
            DocumentFile.fromTreeUri(context, treeUri)
        } catch (e: Exception) {
            return@withContext SafFolderPreview(
                treeUri = treeUri.toString(),
                folderName = _selectedFolderName.value ?: "Selected Folder",
                images = emptyList(),
                skippedUnsupportedCount = 0,
                subfoldersScanned = 0,
                permissionError = "Unable to open selected folder: ${e.message ?: "unknown error"}",
            )
        }

        if (root == null || !root.exists() || !root.canRead()) {
            return@withContext SafFolderPreview(
                treeUri = treeUri.toString(),
                folderName = _selectedFolderName.value ?: "Selected Folder",
                images = emptyList(),
                skippedUnsupportedCount = 0,
                subfoldersScanned = 0,
                permissionError = "Selected folder could not be read.",
            )
        }

        val folderName = root.name?.takeIf { it.isNotBlank() } ?: (_selectedFolderName.value ?: "Selected Folder")
        val collectedImages = mutableListOf<SafImageItem>()
        var skippedUnsupported = 0
        var subfolders = 0
        val visitedDirs = HashSet<String>()

        fun traverse(dir: DocumentFile, relativePath: String, depth: Int) {
            if (depth > MAX_FOLDER_DEPTH) return
            val dirKey = dir.uri.toString()
            if (!visitedDirs.add(dirKey)) return

            val children = try {
                dir.listFiles()
            } catch (_: SecurityException) {
                return
            } catch (_: Exception) {
                return
            }

            for (child in children) {
                val childName = child.name ?: continue
                if (childName.startsWith(".")) continue

                if (child.isDirectory) {
                    subfolders++
                    val subPath = if (relativePath.isEmpty()) childName else "$relativePath/$childName"
                    traverse(child, subPath, depth + 1)
                } else if (child.isFile) {
                    val mime = resolveMimeType(context.contentResolver, child.uri, child.type, childName)
                    val size = child.length()
                    if (isSupportedImage(mime, childName) && size > 0L) {
                        val uriStr = child.uri.toString()
                        collectedImages.add(
                            SafImageItem(
                                id = stableDocumentId(uriStr),
                                contentUri = uriStr,
                                displayName = childName,
                                mimeType = mime ?: "image/*",
                                sizeBytes = size,
                                lastModified = child.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis(),
                                relativeFolder = if (relativePath.isEmpty()) folderName else "$folderName/$relativePath",
                            )
                        )
                    } else {
                        skippedUnsupported++
                    }
                }
            }
        }

        traverse(root, "", 0)
        val sorted = collectedImages.sortedByDescending { it.lastModified }

        SafFolderPreview(
            treeUri = treeUri.toString(),
            folderName = folderName,
            images = sorted,
            skippedUnsupportedCount = skippedUnsupported,
            subfoldersScanned = subfolders,
            permissionError = null,
        )
    }

    private fun resolveFolderDisplayName(uri: Uri): String? {
        return runCatching {
            DocumentFile.fromTreeUri(context, uri)?.name
        }.getOrNull()
    }

    companion object {
        private const val PREFS_NAME = "snaptask_saf_prefs"
        private const val KEY_TREE_URI = "saf_tree_uri"
        private const val KEY_FOLDER_NAME = "saf_folder_name"
        private const val MAX_FOLDER_DEPTH = 10

        private val SUPPORTED_MIME_TYPES = setOf(
            "image/png",
            "image/jpeg",
            "image/jpg",
            "image/webp",
        )

        private val SUPPORTED_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")

        fun isSupportedImage(mimeType: String?, fileName: String): Boolean {
            val normalizedMime = mimeType?.lowercase(Locale.ROOT)
            if (normalizedMime != null && normalizedMime in SUPPORTED_MIME_TYPES) {
                return true
            }
            val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            return ext in SUPPORTED_EXTENSIONS
        }

        fun resolveMimeType(
            resolver: ContentResolver,
            uri: Uri,
            docType: String?,
            fileName: String,
        ): String? {
            if (!docType.isNullOrBlank() && docType != "application/octet-stream") {
                return docType
            }
            val queried = runCatching { resolver.getType(uri) }.getOrNull()
            if (!queried.isNullOrBlank()) return queried
            return when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
                "png" -> "image/png"
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                else -> null
            }
        }

        /**
         * Deterministic positive 64-bit ID derived from the SAF Document URI so SQLite rows
         * stay stable across rescans without relying on MediaStore._ID.
         */
        fun stableDocumentId(uriString: String): Long {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(uriString.toByteArray(Charsets.UTF_8))
            var value = 0L
            for (i in 0 until 8) {
                value = (value shl 8) or (digest[i].toLong() and 0xFFL)
            }
            return value and Long.MAX_VALUE
        }
    }
}
