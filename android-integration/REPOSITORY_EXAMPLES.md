# SnapTask Android Implementation Patterns (Current Codebase Reference)

SnapTask uses **manual dependency injection (`AppContainer`)**, **SAF (`SafFolderManager`)**, **on-device ML Kit OCR + pure-Kotlin ML inference (`OnDeviceModelClassifier`)**, **native SQLite (`AppDatabase`)**, and **Jetpack Compose ViewModels**. Hilt and WorkManager are not used.

---

## 1. App Dependency Container (`di/AppContainer.kt`)

```kotlin
class AppContainer(context: Context) {
    init {
        LocalClassifier.ensureInitialized(context)
    }

    val database = AppDatabase.getDatabase(context)
    val preferencesManager = PreferencesManager(context)
    val safFolderManager = SafFolderManager(context)
    val ocrProcessor = LocalOcrProcessor(context)

    private val authInterceptor = AuthInterceptor(preferencesManager)
    private val apiService = RetrofitClient.create(authInterceptor)

    val authRepository = AuthRepository(apiService, preferencesManager, database, safFolderManager)
    val screenshotRepository = ScreenshotRepository(context, safFolderManager, database)
    val mediaCleaner = MediaCleaner(context, screenshotRepository)
    val gameRepository = GameRepository(apiService, database, mediaCleaner)
    // ...
}
```

---

## 2. SAF Folder Selection & Pre-Scan Preview (`SafFolderManager.kt`)

1. UI launches `ActivityResultContracts.OpenDocumentTree()`.
2. `ScreenshotViewModel.onFolderPicked(treeUri)` calls `SafFolderManager.savePickedFolder(uri)` which persists URI permissions via `takePersistableUriPermission`.
3. `SafFolderManager.previewSelectedFolder()` traverses the selected `DocumentFile` tree (and subfolders) with MIME/extension validation (`png`, `jpg`, `jpeg`, `webp`) and exposes `SafPreviewUiState` so the user previews the folder name and found images before running classification.
4. Clicking **Disconnect Folder** invokes `SafFolderManager.disconnectFolder()` (`releasePersistableUriPermission`) and clears local database entries.

---

## 3. On-Device Classification (`ScreenshotViewModel.startScanning`)

```kotlin
val ocrRes = ocrProcessor.processImageUri(Uri.parse(item.contentUri))
if (ocrRes.success) {
    val classification = LocalClassifier.classify(
        text = ocrRes.fullText,
        fallbackFileName = item.displayName,
        context = context,
    )
    val updatedEntity = item.copy(
        ocrStatus = "DONE",
        ocrText = null, // Do not retain raw OCR text
        category = classification.category,
        confidence = classification.confidence,
        eventDate = classification.eventDate,
        extractedTitle = classification.title,
        backendId = null,
        alternativesJson = gson.toJson(classification.alternatives),
    )
    repository.database.insertOrUpdate(updatedEntity)
}
```

---

## 4. Offline Dashboard Stats & Local Search (`ScreenshotRepository.kt`)

`ScreenshotRepository` queries only `AppDatabase` (never `ApiService` or `MediaStore`):
- `refreshFromDb()` validates active SAF document readability and automatically prunes stale/unreadable entries.
- `searchScreenshots(query)` queries `database.searchLocal(trimmed)`.
- `correctScreenshotCategory(id, newCategory)` updates SQLite locally (`database.updateCategory`).
- `getStats()` computes totals, dated/non-dated counts, pending cleanup count, and total size in bytes directly from `database.getAllActive()` and `database.getTrashed()`.
