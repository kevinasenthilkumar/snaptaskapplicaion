package com.example.snaptask.viewmodel

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.snaptask.data.ai.assistant.EmbedderPerformanceMetrics
import com.example.snaptask.data.ai.assistant.FolderIndexingProgress
import com.example.snaptask.data.ai.assistant.HybridRetrievalEngine
import com.example.snaptask.data.ai.assistant.HybridRetrievalResponse
import com.example.snaptask.data.ai.assistant.ModelDownloadManager
import com.example.snaptask.data.ai.assistant.ModelDownloadState
import com.example.snaptask.data.ai.assistant.MultimodalEmbedder
import com.example.snaptask.data.ai.assistant.PhotoIndexManager
import com.example.snaptask.data.local.SafFolderManager
import com.example.snaptask.data.local.ai.IndexedPhotoEntity
import com.example.snaptask.data.local.ai.PhotoIndexingStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AiAssistantUiState(
    val query: String = "",
    val modelState: ModelDownloadState = ModelDownloadState.NotInstalled,
    val indexingProgress: FolderIndexingProgress = FolderIndexingProgress(),
    val selectedFolderName: String? = null,
    val hasFolderPermission: Boolean = false,
    val totalStoredRows: Int = 0,
    val indexedCount: Int = 0,
    val vectorIndexedCount: Int = 0,
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val retrievalResponse: HybridRetrievalResponse? = null,
    val errorMessage: String? = null,
    val performanceMetrics: EmbedderPerformanceMetrics = EmbedderPerformanceMetrics(),
    val licenseNotices: String = "",
)

class AiAssistantViewModel(
    private val context: Context,
    private val safFolderManager: SafFolderManager,
    private val modelDownloadManager: ModelDownloadManager,
    private val multimodalEmbedder: MultimodalEmbedder,
    private val photoIndexManager: PhotoIndexManager,
) : ViewModel() {

    private val retrievalEngine = HybridRetrievalEngine(
        textEmbedder = multimodalEmbedder,
        uriAccessibilityChecker = { uriStr ->
            runCatching {
                val uri = Uri.parse(uriStr)
                val doc = DocumentFile.fromSingleUri(context, uri)
                doc != null && doc.exists() && doc.canRead()
            }.getOrDefault(false)
        },
    )

    private val _uiState = MutableStateFlow(
        AiAssistantUiState(
            modelState = modelDownloadManager.state.value,
            licenseNotices = modelDownloadManager.loadLicenseNotices(),
        )
    )
    val uiState: StateFlow<AiAssistantUiState> = _uiState.asStateFlow()

    init {
        observeStateStreams()
        refresh()
    }

    private fun observeStateStreams() {
        viewModelScope.launch {
            modelDownloadManager.state.collect { dlState ->
                _uiState.value = _uiState.value.copy(
                    modelState = dlState,
                    performanceMetrics = multimodalEmbedder.metrics,
                )
            }
        }
        viewModelScope.launch {
            photoIndexManager.progress.collect { idxProg ->
                _uiState.value = _uiState.value.copy(
                    indexingProgress = idxProg,
                    performanceMetrics = multimodalEmbedder.metrics,
                )
            }
        }
        viewModelScope.launch {
            photoIndexManager.indexedPhotosFlow.collect { rows ->
                updateCountsFromRows(rows)
            }
        }
        viewModelScope.launch {
            safFolderManager.selectedFolderName.collect { folderName ->
                _uiState.value = _uiState.value.copy(
                    selectedFolderName = folderName,
                    hasFolderPermission = safFolderManager.hasValidPersistedPermission(),
                )
            }
        }
    }

    private fun updateCountsFromRows(rows: List<IndexedPhotoEntity>) {
        val indexed = rows.count { it.indexingStatus == PhotoIndexingStatus.INDEXED.name }
        val vectors = rows.count { it.imageEmbedding != null }
        _uiState.value = _uiState.value.copy(
            totalStoredRows = rows.size,
            indexedCount = indexed,
            vectorIndexedCount = vectors,
            hasFolderPermission = safFolderManager.hasValidPersistedPermission(),
            selectedFolderName = safFolderManager.selectedFolderName.value,
        )
    }

    fun refresh() {
        viewModelScope.launch {
            modelDownloadManager.refreshState()
            photoIndexManager.refreshStatusFromDb()
            val rows = photoIndexManager.getAllIndexedEntities()
            updateCountsFromRows(rows)
            _uiState.value = _uiState.value.copy(
                performanceMetrics = multimodalEmbedder.metrics,
            )
            if (rows.isEmpty() && safFolderManager.hasValidPersistedPermission() && !photoIndexManager.progress.value.isIndexing) {
                photoIndexManager.startIndexingSelectedFolder(forceReindex = false)
            }
        }
    }

    fun onQueryChanged(value: String) {
        _uiState.value = _uiState.value.copy(query = value, errorMessage = null)
    }

    fun selectQuickPrompt(prompt: String) {
        _uiState.value = _uiState.value.copy(query = prompt, errorMessage = null)
        search(prompt)
    }

    fun clearSearch() {
        _uiState.value = _uiState.value.copy(
            query = "",
            hasSearched = false,
            retrievalResponse = null,
            errorMessage = null,
        )
    }

    fun downloadModel() {
        viewModelScope.launch {
            val res = modelDownloadManager.downloadOrVerifyModel()
            if (res.isSuccess && safFolderManager.hasValidPersistedPermission()) {
                // Automatically generate visual embeddings for already-imported folder photos
                photoIndexManager.startIndexingSelectedFolder(forceReindex = false)
            }
        }
    }

    fun cancelModelDownload() {
        modelDownloadManager.cancelDownload()
    }

    fun deleteInstalledModel() {
        multimodalEmbedder.close()
        modelDownloadManager.deleteInstalledModel()
        _uiState.value = _uiState.value.copy(performanceMetrics = multimodalEmbedder.metrics)
    }

    fun startIndexing(forceReindex: Boolean = false) {
        photoIndexManager.startIndexingSelectedFolder(forceReindex = forceReindex)
    }

    fun cancelIndexing() {
        photoIndexManager.cancelIndexing()
    }

    fun clearIndex() {
        viewModelScope.launch {
            photoIndexManager.clearIndex()
            _uiState.value = _uiState.value.copy(
                hasSearched = false,
                retrievalResponse = null,
            )
        }
    }

    fun search(overrideQuery: String? = null) {
        val targetQuery = (overrideQuery ?: _uiState.value.query).trim()
        if (targetQuery.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Enter a natural-language question like \"Find my train ticket to Bangalore\".",
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSearching = true,
                hasSearched = true,
                errorMessage = null,
            )

            try {
                val hasPerm = withContext(Dispatchers.IO) { safFolderManager.hasValidPersistedPermission() }
                if (!hasPerm) {
                    _uiState.value = _uiState.value.copy(
                        isSearching = false,
                        hasFolderPermission = false,
                        errorMessage = "No accessible folder connected. Select a folder first to search your photos.",
                    )
                    return@launch
                }

                val candidates = photoIndexManager.getAllIndexedEntities()
                if (candidates.isEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        isSearching = false,
                        retrievalResponse = null,
                        errorMessage = "Your selected folder has not been indexed yet. Tap \"Index Folder\" to scan photos on-device.",
                    )
                    return@launch
                }

                val response = withContext(Dispatchers.IO) {
                    retrievalEngine.search(targetQuery, candidates)
                }

                val initErr = if (!response.modelUsed && multimodalEmbedder.lastInitError != null && modelDownloadManager.isModelReadySync()) {
                    multimodalEmbedder.lastInitError
                } else null

                _uiState.value = _uiState.value.copy(
                    isSearching = false,
                    retrievalResponse = response,
                    errorMessage = initErr,
                    performanceMetrics = multimodalEmbedder.metrics,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSearching = false,
                    errorMessage = "Search failed: ${e.localizedMessage ?: "unknown error"}",
                )
            }
        }
    }

    class Factory(
        private val context: Context,
        private val safFolderManager: SafFolderManager,
        private val modelDownloadManager: ModelDownloadManager,
        private val multimodalEmbedder: MultimodalEmbedder,
        private val photoIndexManager: PhotoIndexManager,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AiAssistantViewModel(
                context = context.applicationContext,
                safFolderManager = safFolderManager,
                modelDownloadManager = modelDownloadManager,
                multimodalEmbedder = multimodalEmbedder,
                photoIndexManager = photoIndexManager,
            ) as T
        }
    }
}
