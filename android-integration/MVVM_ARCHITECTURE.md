# SnapTask Android Architecture & MVVM Guide

## 1. Architectural Philosophy

SnapTask's Android client implements **MVVM + Unidirectional Data Flow (UDF)** using **Jetpack Compose**, manual dependency injection (`AppContainer`), native SQLite (`SQLiteOpenHelper`), DataStore (`PreferencesManager`), Android **Storage Access Framework (SAF)**, and **100% on-device AI classification**.

```
┌─────────────────────────────────────────────────────────────────────────┐
│                                UI LAYER                                 │
│   Jetpack Compose Screens (HomeDashboard, GalleryPermission / SAF,      │
│   DatedScreenshots, Detail, Cleanup, CombinedGame, Settings, Auth)      │
│   Observes StateFlow<UiState> ──> Emits user actions to ViewModels      │
└────────────────────────────────────┬────────────────────────────────────┘
                                     │
                                     ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                            VIEWMODEL LAYER                              │
│   ScreenshotViewModel · HomeViewModel · AuthViewModel · GameViewModel   │
│   CombinedGameViewModel · CleanupGameViewModel · PuzzleGameViewModel    │
│   SettingsViewModel · RemindersViewModel · NotificationsViewModel       │
└────────────────────────────────────┬────────────────────────────────────┘
                                     │
                                     ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                    DATA & ON-DEVICE AI LAYER                            │
│   ├─ SafFolderManager (OpenDocumentTree + DocumentFile + ContentResolver)│
│   ├─ LocalOcrProcessor (Bundled ML Kit Text Recognition)                │
│   ├─ LocalClassifier / OnDeviceModelClassifier (snaptask_classifier_model)│
│   ├─ MediaCleaner (SAF soft-trash in SQLite & DocumentFile deletion)    │
│   ├─ AppDatabase (Native SQLiteOpenHelper: local_screenshots + game)    │
│   ├─ PreferencesManager (AndroidX DataStore auth & onboarding flags)    │
│   └─ Retrofit ApiService (Auth, Profile, Reminders, Notifications,      │
│      Settings, Game streaks — NO screenshot uploads or OCR traffic)     │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## 2. Core Architectural Principles

1. **Manual DI Container (`di/AppContainer.kt`)**:
   - Instantiated once in `SnapTaskApplication`.
   - Provides `AppDatabase`, `PreferencesManager`, `SafFolderManager`, `LocalOcrProcessor`, `ScreenshotRepository`, `MediaCleaner`, `AuthRepository`, `GameRepository`, `RemindersRepository`, `NotificationsRepository`, `SettingsRepository`, `DatedItemRepository`, and `NonDatedItemRepository`.
   - `ScreenshotRepository` and `MediaCleaner` intentionally hold **zero** reference to `ApiService`, `Retrofit`, or `OkHttpClient`.

2. **Scoped SAF Access Instead of Broad Gallery Permissions or Photo Picker**:
   - `AndroidManifest.xml` does **not** declare `READ_MEDIA_IMAGES`, `READ_MEDIA_VISUAL_USER_SELECTED`, or `READ_EXTERNAL_STORAGE`, and the app does not use Android Photo Picker (`PickVisualMedia`) or broad `MediaStore` scanning.
   - `SafFolderManager` uses `ActivityResultContracts.OpenDocumentTree()` (`ACTION_OPEN_DOCUMENT_TREE`), persists only the user-selected folder URI via `takePersistableUriPermission`, recursively traverses supported images (`png`, `jpg`, `jpeg`, `webp`) using `DocumentFile` and `ContentResolver`, and supports immediate revocation via `releasePersistableUriPermission`.

3. **On-Device OCR + Pure-Kotlin ML Classification**:
   - **OCR**: `LocalOcrProcessor` runs the bundled `com.google.mlkit:text-recognition:16.0.1` pipeline completely offline.
   - **ML Inference**: `OnDeviceModelClassifier` loads `assets/snaptask_classifier_model.json` (exported TF-IDF vocabulary, IDF weights, `LogisticRegression` weights, and 3-fold `_SigmoidCalibration` parameters from `snaptask-ai/app/ml/model.joblib`) and classifies every photo into the **10 canonical SnapTask categories** (`Tickets`, `Travel`, `Bills & Payments`, `Receipts & Orders`, `Shopping`, `Food & Recipes`, `Study & Notes`, `Chats & Social`, `Maps & Places`, `Other`).
   - **Privacy**: Image bytes, `contentUri` strings, and raw OCR text never leave the device. Even local SQLite (`AppDatabase`) stores `ocrText = null` after classification, retaining only minimum metadata needed for category organization and cleanup.

4. **Strict Per-User Isolation**:
   - `android:allowBackup="false"` prevents stale SQLite or folder preferences from migrating across installs.
   - `AuthRepository` clears `AppDatabase` tables and disconnects `SafFolderManager` on `register()`, on user-switch during `login()`, and on `logout()`, ensuring every new account starts with `0` photos, no active folder, and a `0`-day streak.

---

## 3. UI State Management (`ScreenshotViewModel`)

`ScreenshotViewModel` exposes reactive `StateFlow` streams for SAF folder selection, pre-scan preview, on-device classification progress, and local category browsing:

```kotlin
data class SafPreviewUiState(
    val isLoading: Boolean = false,
    val preview: SafFolderPreview? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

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
)
```

---

## 4. End-to-End SAF Folder Scanning & Organization Workflow

1. **Account Creation & "How It Works" Guide**:
   - Every account registration flows through `CreateAccount` → `ProfileSetup` → `Onboarding` (1/3) → `HowDated` (2/3) → `NonDated` (3/3) → `HomeDashboard`.
2. **Explicit Folder Selection (`GalleryPermissionScreen` + `SafFolderManager`)**:
   - Tapping **"Select Folder"** (Home) or **"Scan My Photos"** (Library) opens `GalleryPermissionScreen`, where the user launches `OpenDocumentTree()` to pick one folder.
   - `SafFolderManager.previewSelectedFolder()` inspects only that folder and its subfolders before OCR starts, displaying the folder name, valid image count, skipped non-image count, and thumbnails for user review.
3. **Offline On-Device Classification (`ScreenshotScanningScreen` + `ScreenshotViewModel.startScanning`)**:
   - After confirmation, `ScreenshotRepository.syncSafImagesToDb()` syncs discovered SAF items into SQLite (`local_screenshots`, using deterministic SHA-256 IDs from each document URI).
   - Each pending item runs through `LocalOcrProcessor.processImageUri()` and `LocalClassifier.classify()`, writing `category`, `confidence`, `extractedTitle`, optional `eventDate`, and `alternativesJson` locally.
4. **Organization, Cleanup Challenge & Folder Disconnect**:
   - Home and Library display grouped categories with search, reclassification (`correctScreenshotCategory`), local soft-trash (`RecentlyDeletedScreen`), SAF permanent deletion (`DocumentFile.fromSingleUri(...).delete()`), Cleanup Challenge gamification (`CombinedGameViewModel` / `CleanupGameViewModel`), and one-tap **Disconnect Folder** (which revokes persisted URI permissions and clears the local photo index).

---

## 5. Authentication & Network Boundary

- OkHttp `AuthInterceptor` attaches `Authorization: Bearer <token>` from `PreferencesManager` DataStore for backend-backed account endpoints (`/auth/*`, `/notifications/*`, `/reminders/*`, `/settings/*`, and optional game streak/puzzle endpoints).
- Screenshot scanning, classification, category browsing, search, and cleanup never call `ApiService`.
