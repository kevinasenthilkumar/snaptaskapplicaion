package com.example.snaptask.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.snaptask.data.ai.LocalClassifier
import com.example.snaptask.data.ai.LocalOcrProcessor
import com.example.snaptask.data.local.LocalScreenshotEntity
import com.example.snaptask.data.local.SafFolderPreview
import com.example.snaptask.data.network.DuplicateGroupsResponseDto
import com.example.snaptask.data.repository.ScreenshotRepository
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ScanUiState(
    val isScanning: Boolean = false,
    val isComplete: Boolean = false,
    val folderName: String = "",
    val totalCount: Int = 0,
    val scannedCount: Int = 0,
    val classifiedCount: Int = 0,
    val skippedCount: Int = 0,
    val remainingCount: Int = 0,
    val progress: Float = 0f,
    val statusText: String = "",
    val recentScreenshots: List<LocalScreenshotEntity> = emptyList(),
    val errorMessage: String? = null,
) {
    // Backwards-compatible aliases kept for minimal UI diff if referenced
    val uploadedCount: Int get() = classifiedCount
    val failedCount: Int get() = skippedCount
}

data class SafPreviewUiState(
    val isLoading: Boolean = false,
    val preview: SafFolderPreview? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

class ScreenshotViewModel(
    private val context: Context,
    private val repository: ScreenshotRepository,
    private val ocrProcessor: LocalOcrProcessor,
) : ViewModel() {

    private val gson = Gson()

    private val _uiState = MutableStateFlow(ScanUiState())
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private val _previewState = MutableStateFlow(SafPreviewUiState())
    val previewState: StateFlow<SafPreviewUiState> = _previewState.asStateFlow()

    val selectedFolderUri: StateFlow<String?> = repository.safFolderManager.selectedFolderUri
    val selectedFolderName: StateFlow<String?> = repository.safFolderManager.selectedFolderName

    val allScreenshots: StateFlow<List<LocalScreenshotEntity>> = repository.allScreenshots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedScreenshots: StateFlow<List<LocalScreenshotEntity>> = repository.trashedScreenshots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalCount: StateFlow<Int> = allScreenshots.map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _searchResults = MutableStateFlow<List<LocalScreenshotEntity>>(emptyList())
    val searchResults: StateFlow<List<LocalScreenshotEntity>> = _searchResults.asStateFlow()

    private val _duplicateGroups = MutableStateFlow<DuplicateGroupsResponseDto?>(null)
    val duplicateGroups: StateFlow<DuplicateGroupsResponseDto?> = _duplicateGroups.asStateFlow()

    init {
        LocalClassifier.ensureInitialized(context)
        viewModelScope.launch {
            repository.refreshFromDb()
            if (repository.safFolderManager.hasValidPersistedPermission()) {
                loadFolderPreview()
            }
        }
    }

    fun hasValidFolderPermission(): Boolean = repository.safFolderManager.hasValidPersistedPermission()

    fun onFolderPicked(treeUri: Uri?) {
        if (treeUri == null) {
            _previewState.value = _previewState.value.copy(
                statusMessage = "Folder selection cancelled. Your existing files remain untouched.",
                errorMessage = null,
            )
            return
        }

        val result = repository.safFolderManager.savePickedFolder(treeUri)
        if (result.isSuccess) {
            _previewState.value = SafPreviewUiState(
                isLoading = true,
                statusMessage = "Inspecting selected folder...",
            )
            loadFolderPreview()
        } else {
            _previewState.value = SafPreviewUiState(
                isLoading = false,
                errorMessage = result.exceptionOrNull()?.message
                    ?: "Could not access the selected folder.",
            )
        }
    }

    fun loadFolderPreview() {
        viewModelScope.launch {
            _previewState.value = _previewState.value.copy(
                isLoading = true,
                errorMessage = null,
            )
            val preview = repository.previewSafFolder()
            if (preview == null) {
                _previewState.value = SafPreviewUiState(
                    isLoading = false,
                    preview = null,
                    statusMessage = "No folder selected yet.",
                )
            } else if (preview.permissionError != null) {
                _previewState.value = SafPreviewUiState(
                    isLoading = false,
                    preview = preview,
                    errorMessage = preview.permissionError,
                )
            } else {
                val emptyNote = if (preview.images.isEmpty()) {
                    "No supported PNG/JPEG/WEBP images found in \"${preview.folderName}\"."
                } else {
                    null
                }
                _previewState.value = SafPreviewUiState(
                    isLoading = false,
                    preview = preview,
                    statusMessage = emptyNote,
                    errorMessage = null,
                )
            }
        }
    }

    fun disconnectFolder(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.disconnectFolderAndClear()
            _previewState.value = SafPreviewUiState(
                statusMessage = "Folder access disconnected and local index cleared.",
            )
            _uiState.value = ScanUiState()
            _searchResults.value = emptyList()
            _duplicateGroups.value = null
            onComplete()
        }
    }

    fun startScanning() {
        if (_uiState.value.isScanning) return
        viewModelScope.launch {
            LocalClassifier.ensureInitialized(context)
            val preview = repository.previewSafFolder()

            if (preview == null) {
                _uiState.value = ScanUiState(
                    isScanning = false,
                    isComplete = true,
                    statusText = "No folder selected.",
                    errorMessage = "Select a photo folder first.",
                )
                return@launch
            }

            if (preview.permissionError != null) {
                _uiState.value = ScanUiState(
                    isScanning = false,
                    isComplete = true,
                    folderName = preview.folderName,
                    statusText = preview.permissionError,
                    errorMessage = preview.permissionError,
                )
                return@launch
            }

            _uiState.value = ScanUiState(
                isScanning = true,
                folderName = preview.folderName,
                statusText = "Reading images from \"${preview.folderName}\"...",
            )

            try {
                val foundList = repository.syncSafImagesToDb(preview.images)
                val total = foundList.size

                if (total == 0) {
                    _uiState.value = ScanUiState(
                        isScanning = false,
                        isComplete = true,
                        folderName = preview.folderName,
                        totalCount = 0,
                        scannedCount = 0,
                        classifiedCount = 0,
                        skippedCount = preview.skippedUnsupportedCount,
                        remainingCount = 0,
                        progress = 1f,
                        statusText = "No supported images found in \"${preview.folderName}\".",
                    )
                    return@launch
                }

                var classified = 0
                var skippedOrFailed = 0

                for ((index, item) in foundList.withIndex()) {
                    val remaining = total - (index + 1)
                    _uiState.value = _uiState.value.copy(
                        isScanning = true,
                        folderName = preview.folderName,
                        totalCount = total,
                        scannedCount = index + 1,
                        classifiedCount = classified,
                        skippedCount = skippedOrFailed,
                        remainingCount = remaining,
                        progress = (index + 1).toFloat() / total.toFloat(),
                        statusText = "Running on-device OCR & AI (${index + 1} of $total)...",
                        recentScreenshots = foundList.take(index + 1),
                    )

                    if (item.ocrStatus != "DONE") {
                        val ocrRes = ocrProcessor.processImageUri(Uri.parse(item.contentUri))
                        if (ocrRes.success) {
                            val classification = LocalClassifier.classify(
                                text = ocrRes.fullText,
                                fallbackFileName = item.displayName,
                                context = context,
                            )
                            val updatedEntity = item.copy(
                                ocrStatus = "DONE",
                                ocrText = null, // Do not retain raw OCR text containing sensitive info
                                category = classification.category,
                                confidence = classification.confidence,
                                eventDate = classification.eventDate,
                                extractedTitle = classification.title,
                                displayName = item.displayName,
                                backendId = null,
                                alternativesJson = gson.toJson(classification.alternatives),
                            )
                            repository.database.insertOrUpdate(updatedEntity)
                            classified++
                        } else {
                            val failedEntity = item.copy(
                                ocrStatus = "FAILED",
                                ocrText = null,
                                category = "Other",
                                confidence = 0.20f,
                                backendId = null,
                            )
                            repository.database.insertOrUpdate(failedEntity)
                            skippedOrFailed++
                        }
                    } else {
                        classified++
                    }

                    _uiState.value = _uiState.value.copy(
                        classifiedCount = classified,
                        skippedCount = skippedOrFailed,
                        remainingCount = remaining,
                    )
                }

                repository.refreshFromDb()
                _uiState.value = _uiState.value.copy(
                    isScanning = false,
                    isComplete = true,
                    folderName = preview.folderName,
                    totalCount = total,
                    scannedCount = total,
                    classifiedCount = classified,
                    skippedCount = skippedOrFailed,
                    remainingCount = 0,
                    progress = 1f,
                    statusText = "Completed offline: $classified classified on-device",
                )
            } catch (e: Exception) {
                _uiState.value = ScanUiState(
                    isScanning = false,
                    isComplete = true,
                    folderName = preview.folderName,
                    errorMessage = e.message,
                )
            }
        }
    }

    fun search(query: String) {
        viewModelScope.launch {
            if (query.isBlank()) {
                _searchResults.value = emptyList()
            } else {
                _searchResults.value = repository.searchScreenshots(query)
            }
        }
    }

    fun correctCategory(id: Long, newCategory: String) {
        viewModelScope.launch {
            repository.correctScreenshotCategory(id, newCategory)
        }
    }

    fun loadDuplicates() {
        viewModelScope.launch {
            _duplicateGroups.value = repository.getDuplicateGroups()
        }
    }

    fun refresh() {
        viewModelScope.launch {
            repository.refreshFromDb()
        }
    }

    fun dismissScannedLibrary(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.dismissScannedLibrary()
            _uiState.value = ScanUiState()
            _searchResults.value = emptyList()
            _duplicateGroups.value = null
            onComplete()
        }
    }

    class Factory(
        private val context: Context,
        private val repository: ScreenshotRepository,
        private val ocrProcessor: LocalOcrProcessor,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ScreenshotViewModel(context.applicationContext, repository, ocrProcessor) as T
        }
    }
}
