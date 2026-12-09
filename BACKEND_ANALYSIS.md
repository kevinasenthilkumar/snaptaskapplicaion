# SnapTask — System Architecture, Backend & AI Analysis

## 1. Executive Summary

**SnapTask** is a cross-platform AI screenshot organizer consisting of:
- **Android Client (`app/`)**: Native Kotlin & Jetpack Compose MVVM application using Android **Storage Access Framework (SAF)** (`SafFolderManager` with `OpenDocumentTree` + `DocumentFile`), native SQLite (`AppDatabase` via `SQLiteOpenHelper`), bundled Google ML Kit OCR (`LocalOcrProcessor`), pure-Kotlin exact on-device ML classification (`OnDeviceModelClassifier` running exported weights in `assets/snaptask_classifier_model.json`), Coil, and Retrofit restricted strictly to account/auth/reminders/game-streak APIs (zero photo uploads or `MediaStore` access).
- **React Web Client (`web-app/`)**: React 19 + TypeScript + Vite SPA sharing the exact same PHP REST API and MySQL database (`snaptask_db`) as Android.
- **PHP 8.2+ REST Backend (`snaptask-backend/`)**: Centralized API (`Routes -> Middleware -> Controller -> Service -> Repository -> PDO`), JWT authentication with `jti` revocation, authenticated media streaming (`/api/v1/screenshots/{id}/file`), and internal cURL proxy to the AI microservice.
- **Python FastAPI AI Microservice (`snaptask-ai/`)**: Tesseract OCR, trained **scikit-learn 10-category ML classifier (`app/ml/model.joblib`)**, regex/`dateparser` entity extraction, template-grounded summarization, PII detection, perceptual `dHash` deduplication, and **64-D LSA (`TruncatedSVD`) semantic vector search**.

### Architectural Shift: From Binary Dated/Non-Dated to Multi-Category Classification
- **Previous Design (Outdated / Legacy):** Categorized screenshots into two broad buckets (`dated` vs `non_dated`) backed by separate tables (`dated_items`, `non_dated_items`).
- **Current Classification System (Active):** Uses **10 canonical ML categories** tailored to real user screenshot types (encompassing **Tickets, Travel, Bills, Shopping, Food, Study** plus related classes):
  1. `Tickets`
  2. `Travel`
  3. `Bills & Payments`
  4. `Receipts & Orders`
  5. `Shopping`
  6. `Food & Recipes`
  7. `Study & Notes`
  8. `Chats & Social`
  9. `Maps & Places`
  10. `Other`

---

## 2. Current Design System & UX Workflow

- **Color Tokens (`snaptaskdesign.kt` / `web-app/src/index.css`):** Deep Midnight Navy (`#0B0D14`), Elevated Cards (`#151924` / `#1B202E`), Subtle Rim Borders (`#232A3B`), GoldenYellow Accent (`#FAB818`), Amber (`#FF941A`), Crisp White (`#FFFFFF`), Muted Slate (`#9AA3B5`).
- **Permission-Gated Scanning (Android SAF & Web):**
  - After signup (`CreateAccount` → `ProfileSetup` → 3-step `How It Works`) or login, neither Android nor Web automatically scans device photos.
  - On Android, tapping **"Select Folder"** / **"Scan My Photos"** opens the SAF folder screen (`GalleryPermissionScreen`) which launches `ActivityResultContracts.OpenDocumentTree()`. Only the user-selected folder and its subfolders are inspected and previewed before on-device AI runs; Android holds zero `READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE` permissions and does not use the Android Photo Picker.
  - On Web, clicking **"Scan My Screenshots"** opens the explicit browser `<input type="file">` picker.
- **Safe Dismiss & Disconnect Workflow:**
  - Clicking **"Dismiss"** removes scanned entries from SnapTask category folders and local SQLite (`local_screenshots`), and clicking **"Disconnect Folder"** releases Android persisted SAF URI permissions (`releasePersistableUriPermission`) while leaving original files untouched.

---

## 3. Active Classification & Data-Flow Workflow

```text
Android Device (100% On-Device / Offline)        Web Browser (:5173)
  │ 1. User taps "Select Folder"/"Scan My Photos"  │ 1. Selects PNG/JPEG/WebP files
  │ 2. SAF OpenDocumentTree -> Folder Preview      │
  │ 3. Bundled ML Kit OCR (LocalOcrProcessor)      │
  │ 4. Pure-Kotlin TF-IDF + 3-Fold Calibrated LR   │
  │    (OnDeviceModelClassifier + assets JSON)     │
  │ 5. Saves minimal metadata locally in SQLite    │
  │    (`local_screenshots`, `ocrText = null`)     │
  │    (Zero photos, URIs, or OCR sent to server)  │
                                                   ▼
                                   SnapTask PHP Backend (:8000) + Python AI (:8001)
                                   (Serves Web uploads & Android Auth/Profile/Game)
```

### Local vs Remote Execution Summary
- **Android Client:** **100% On-Device & Offline** — Uses `SafFolderManager` (`OpenDocumentTree` + `DocumentFile`), bundled **Google ML Kit Text Recognition** (`LocalOcrProcessor.kt`), and exact exported parameters of `model.joblib` via `OnDeviceModelClassifier.kt` (`assets/snaptask_classifier_model.json`). Neither photo bytes, URIs, nor OCR text reach PHP or Python.
- **Web Client:** **Remote** — Uploads files selected in the browser to `POST /api/v1/screenshots/upload`, where PHP invokes FastAPI (`model.joblib`).
- **Reclassification Feedback:** On Android, updating a photo's category updates local SQLite (`local_screenshots`) directly on-device. On Web, `POST /api/v1/screenshots/{id}/correction` updates `screenshots.category` in MySQL.

---

## 4. Legacy vs Active Components Audit

1. **Active Multi-Category Tables & Endpoints:**
   - MySQL `screenshots` (`category VARCHAR(64)`), `screenshot_embeddings`, `user_corrections`, `trash_items`, `reminders`, `notifications`, `game_sessions`, `user_streaks`, `user_settings`.
   - API endpoints: `/api/v1/screenshots/*` (`/upload`, `/`, `/{id}`, `/{id}/file`, `/{id}/analyze`, `/{id}/correction`, `/search`, `/search/semantic`, `/duplicates`, `/stats`).
2. **Legacy Dated / Non-Dated Artifacts Retained for Compatibility:**
   - Tables `dated_items`, `non_dated_items`, `dated_item_tags`, `item_tags` and endpoints `/api/v1/dated-items/*`, `/api/v1/non-dated-items/*` still exist in `schema.sql` and `routes/api.php`.
   - Legacy repository queries in `DashboardRepository::getSummary()` (`category = "dated"` / `"non_dated"`) and `CleanupRepository::getEligibleScreenshots()` (`category = 'dated'` / `'non_dated'`), plus `ScreenshotValidator::validateUpdate()` (`in:dated,non_dated,unclassified`) and `snaptask-ai/app/services/cleanup_service.py` (`category == "dated"` / `"non_dated"`), still expect old binary category labels even though `ScreenshotService::analyze()` writes the 10 ML category names.
   - An older duplicate `snaptaskBackend/` directory exists in the workspace alongside active `snaptask-backend/` and `snaptask-ai/` and does not contain `app/ml/model.joblib`.
