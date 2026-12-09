# SnapTask Android Data Models & Storage Reference

This document describes the actual data models implemented in the SnapTask Android application (`app/`).

---

## 1. Local SAF & SQLite Models

### 1.1 `SafImageItem` & `SafFolderPreview` (`data/local/SafFolderManager.kt`)
Represents images discovered strictly inside the user-selected SAF directory tree:

```kotlin
data class SafImageItem(
    val id: Long, // Deterministic positive 64-bit SHA-256 hash of SAF Document URI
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
```

### 1.2 `LocalScreenshotEntity` (`data/local/LocalScreenshotEntity.kt`)
Stored locally in `AppDatabase` (`SQLiteOpenHelper`, database `snaptask_local.db`, table `local_screenshots`):

```kotlin
data class LocalScreenshotEntity(
    val id: Long, // Deterministic ID derived from SAF Document URI
    val contentUri: String,
    val displayName: String,
    val capturedAt: Long,
    val size: Long,
    val ocrStatus: String, // PENDING, DONE, FAILED
    val ocrText: String? = null, // Intentionally left null after on-device classification
    val category: String = "Other",
    val eventDate: String? = null,
    val eventTime: String? = null,
    val confidence: Float = 0f,
    val backendId: Long? = null, // Always null during offline SAF processing
    val status: String = "active", // active, kept, trashed
    val extractedTitle: String? = null,
    val extractedDescription: String? = null,
    val extractedLocation: String? = null,
    val extractedAmount: Double? = null,
    val extractedCurrency: String? = "INR",
    val summary: String? = null,
    val isSensitive: Boolean = false,
    val sensitiveTypes: String? = null,
    val alternativesJson: String? = null,
    val duplicateGroupId: String? = null,
    val userCorrectedCategory: String? = null,
)
```

---

## 2. On-Device AI Classification Models (`data/ai/`)

```kotlin
data class AlternativeCategory(
    val category: String,
    val confidence: Float,
)

data class ClassificationResult(
    val category: String, // One of the 10 trained SnapTask classes
    val confidence: Float,
    val title: String? = null,
    val eventDate: String? = null,
    val alternatives: List<AlternativeCategory> = emptyList(),
)
```

The model asset `app/src/main/assets/snaptask_classifier_model.json` stores:
- `classes`: 10 trained categories (`Bills & Payments`, `Chats & Social`, `Food & Recipes`, `Maps & Places`, `Other`, `Receipts & Orders`, `Shopping`, `Study & Notes`, `Tickets`, `Travel`)
- `vocabulary`: 2,992 TF-IDF unigram/bigram indices
- `idf`: IDF weights per term
- `folds`: 3 cross-validation folds containing `LogisticRegression` weights (`coef`, `intercept`) and `_SigmoidCalibration` slopes/intercepts (`a`, `b`)

---

## 3. SQLite Gamification Tables (`data/local/AppDatabase.kt`)

`AppDatabase` manages the following local SQLite tables (with zero Room annotation processing):
- `local_screenshots`
- `local_game_sessions`
- `local_cleanup_decisions`
- `local_puzzle_results`
- `local_game_streak`
- `local_streak_days`
- `local_puzzle_history`

All tables are wiped via `clearAllTables()` when a user creates a new account, switches users on login, or logs out.

---

## 4. Network DTOs (`data/network/`)

- **Auth (`AuthModels.kt`)**: `LoginRequest`, `RegisterRequest`, `RefreshTokenRequest`, `ChangePasswordRequest`, `UpdateProfileRequest`, `AuthResponse`, `UserDto`.
- **Account / Reminders / Notifications / Settings (`Models.kt`)**: `ReminderDto`, `CreateReminderRequest`, `SnoozeReminderRequest`, `NotificationDto`, `UnreadCountDto`, `UserSettingsDto`, `AutomationSettingsDto`, `CleanupRuleDto`, `CreateCleanupRuleRequest`.
- **Local Dashboard Stats (`ScreenshotStatsDto`)**: Computed locally in `ScreenshotRepository.getStats()` from SQLite `local_screenshots` without network requests.
- **Game Sync (`GameNetworkModels.kt`)**: `GameStreakDto`, `GeneratePuzzleRequest`, `PuzzleDto`, `CompleteCleanupRequest`, `CompletePuzzleRequest` (screenshot cleanup decisions themselves are kept strictly local in `local_cleanup_decisions` and are never uploaded).
