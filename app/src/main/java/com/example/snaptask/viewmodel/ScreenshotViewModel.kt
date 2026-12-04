package com.example.snaptask.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.snaptask.data.ai.LocalClassifier
import com.example.snaptask.data.ai.LocalOcrProcessor
import com.example.snaptask.data.local.LocalScreenshotEntity
import com.example.snaptask.data.network.DuplicateGroupsResponseDto
import com.example.snaptask.data.repository.ScreenshotRepository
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
    val totalCount: Int = 0,
    val scannedCount: Int = 0,
    val uploadedCount: Int = 0,
    val failedCount: Int = 0,
    val remainingCount: Int = 0,
    val progress: Float = 0f,
    val statusText: String = "",
    val recentScreenshots: List<LocalScreenshotEntity> = emptyList(),
    val errorMessage: String? = null,
)

class ScreenshotViewModel(
    private val repository: ScreenshotRepository,
    private val ocrProcessor: LocalOcrProcessor,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScanUiState())
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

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
        viewModelScope.launch {
            repository.refreshFromDb()
        }
        // Do not auto-access or auto-scan gallery photos after login/signup;
        // scanning and MediaStore observation begin only after explicit user action & permission.
    }

    override fun onCleared() {
        super.onCleared()
        repository.unregisterContentObserver()
    }

    fun startScanning() {
        if (_uiState.value.isScanning) return
        viewModelScope.launch {
            _uiState.value = ScanUiState(isScanning = true, statusText = "Scanning gallery for screenshots...")
            try {
                val foundList = repository.queryAndSyncScreenshots()
                val total = foundList.size

                if (total == 0) {
                    _uiState.value = ScanUiState(
                        isScanning = false,
                        isComplete = true,
                        totalCount = 0,
                        scannedCount = 0,
                        uploadedCount = 0,
                        failedCount = 0,
                        remainingCount = 0,
                        progress = 1f,
                        statusText = "No screenshots found.",
                    )
                    return@launch
                }

                var uploaded = 0
                var failed = 0

                for ((index, item) in foundList.withIndex()) {
                    val remaining = total - (index + 1)
                    _uiState.value = _uiState.value.copy(
                        isScanning = true,
                        totalCount = total,
                        scannedCount = index + 1,
                        uploadedCount = uploaded,
                        failedCount = failed,
                        remainingCount = remaining,
                        progress = (index + 1).toFloat() / total.toFloat(),
                        statusText = "Processing & analyzing ${index + 1} of $total...",
                        recentScreenshots = foundList.take(index + 1),
                    )

                    var currentEntity = item
                    if (item.ocrStatus != "DONE") {
                        val ocrRes = ocrProcessor.processImageUri(Uri.parse(item.contentUri))
                        val classification = LocalClassifier.classify(ocrRes.fullText, item.displayName)

                        currentEntity = item.copy(
                            ocrStatus = if (ocrRes.success) "DONE" else "FAILED",
                            ocrText = ocrRes.fullText,
                            category = classification.category,
                            confidence = classification.confidence,
                            displayName = classification.title ?: item.displayName,
                        )
                        repository.database.insertOrUpdate(currentEntity)
                    }

                    // Unified upload & backend AI analysis
                    val analyzed = repository.uploadAndAnalyze(currentEntity)
                    if (analyzed.backendId != null) {
                        uploaded++
                    } else {
                        failed++
                    }

                    _uiState.value = _uiState.value.copy(
                        uploadedCount = uploaded,
                        failedCount = failed,
                        remainingCount = remaining,
                    )
                }

                repository.refreshFromDb()
                _uiState.value = _uiState.value.copy(
                    isScanning = false,
                    isComplete = true,
                    totalCount = total,
                    scannedCount = total,
                    uploadedCount = uploaded,
                    failedCount = failed,
                    remainingCount = 0,
                    progress = 1f,
                    statusText = "Completed: $uploaded analyzed and synced",
                )
            } catch (e: Exception) {
                _uiState.value = ScanUiState(
                    isScanning = false,
                    isComplete = true,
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
        private val repository: ScreenshotRepository,
        private val ocrProcessor: LocalOcrProcessor,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ScreenshotViewModel(repository, ocrProcessor) as T
        }
    }
}
