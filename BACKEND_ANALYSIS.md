# SnapTask — System Architecture, Backend & AI Analysis

## 1. Executive Summary

**SnapTask** is a cross-platform AI screenshot organizer consisting of:
- **Android Client (`app/`)**: Native Kotlin & Jetpack Compose application using Room (`local_screenshots`), Google ML Kit OCR, on-device keyword classification (`LocalClassifier`), Retrofit REST networking, and Coil.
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
- **Permission-Gated Scanning (Android & Web):**
  - After signup or login, neither Android nor Web automatically scans device photos.
  - Only when the user clicks **"Scan My Screenshots"** does Android request runtime media permissions (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`) or Web open the explicit `<input type="file">` picker.
  - Denied/cancelled permissions trigger an explanation screen/banner with a **"Try Again"** control.
- **Safe Dismiss Workflow:**
  - Clicking **"Dismiss"** removes scanned copies from SnapTask category folders, local Room DB, image caches, and temporary backend storage while keeping all original device gallery photos untouched.

---

## 3. Active Classification & Data-Flow Workflow

```text
Android Device                                   Web Browser
  │ 1. User taps "Scan My Screenshots"             │ 1. User clicks "Scan My Screenshots"
  │ 2. MediaStore query -> ML Kit OCR              │ 2. Selects PNG/JPEG/WebP files
  │ 3. LocalClassifier (10 categories fallback)    │
  └──────────────────────┬─────────────────────────┴──────────────────────┐
                         │ Multipart POST /api/v1/screenshots/upload       │
                         │ (+ Authorization: Bearer JWT)                   │
                         ▼
         SnapTask PHP REST Backend (:8000 / ScreenshotService::upload)
           ├─ Saves image privately under storage/uploads/ (HTTP /storage/ blocked)
           ├─ Computes SHA-256 + perceptual hash, creates screenshots row
           └─ Calls Python AI Service (POST /api/v1/ai/analyze + X-API-Key)
                         │
                         ▼
         SnapTask Python FastAPI AI (:8001 / app/api/routes_ai.py)
           ├─ ImageService: RGB conversion, max 2048px resize, SHA-256 & dHash
           ├─ OcrService: Tesseract OCR (+ heuristic fallback)
           ├─ ClassificationService: TF-IDF (1,2-gram) + CalibratedClassifierCV
           │  (loads app/ml/model.joblib -> top of 10 categories + alternatives)
           ├─ DateExtractionService + InformationExtractionService: dates, amounts, venues
           ├─ PrivacyService: sensitive PII flagging
           ├─ SummaryService: verified bullet summary (non-generative)
           └─ SearchService: 64-D TF-IDF + TruncatedSVD LSA vector embedding
                         │
                         ▼
         PHP persists in MySQL (`snaptask_db`):
           ├─ `screenshots.category` = classified label (e.g., "Tickets", "Travel")
           ├─ `screenshots.ocr_text`, `extracted_*`, `confidence`, `alternatives_json`
           ├─ `screenshot_embeddings.vector_json` (64-D vector)
           └─ `notifications` + JSON response -> updates Android Room & Web UI folders
```

### Local vs Remote Execution Summary
- **Android Client:** **Hybrid (Local + Remote)** — Performs initial fast on-device OCR (**Google ML Kit Text Recognition** via `LocalOcrProcessor.kt`) and keyword classification (`LocalClassifier.kt`), then immediately uploads to PHP (`uploadAndAnalyze()`), overwriting the local Room entry with the authoritative Python ML result from `model.joblib`.
- **Web Client:** **100% Remote** — Uploads images to `POST /api/v1/screenshots/upload`, where PHP invokes FastAPI (`model.joblib`).
- **Reclassification Feedback:** Updating a screenshot's folder via `POST /api/v1/screenshots/{id}/correction` updates `screenshots.category`, sets `user_corrected_category`, and inserts a training row in `user_corrections`.

---

## 4. Legacy vs Active Components Audit

1. **Active Multi-Category Tables & Endpoints:**
   - MySQL `screenshots` (`category VARCHAR(64)`), `screenshot_embeddings`, `user_corrections`, `trash_items`, `reminders`, `notifications`, `game_sessions`, `user_streaks`, `user_settings`.
   - API endpoints: `/api/v1/screenshots/*` (`/upload`, `/`, `/{id}`, `/{id}/file`, `/{id}/analyze`, `/{id}/correction`, `/search`, `/search/semantic`, `/duplicates`, `/stats`).
2. **Legacy Dated / Non-Dated Artifacts Retained for Compatibility:**
   - Tables `dated_items`, `non_dated_items`, `dated_item_tags`, `item_tags` and endpoints `/api/v1/dated-items/*`, `/api/v1/non-dated-items/*` still exist in `schema.sql` and `routes/api.php`.
   - Legacy repository queries in `DashboardRepository::getSummary()` (`category = "dated"` / `"non_dated"`) and `CleanupRepository::getEligibleScreenshots()` (`category = 'dated'` / `'non_dated'`), plus `ScreenshotValidator::validateUpdate()` (`in:dated,non_dated,unclassified`) and `snaptask-ai/app/services/cleanup_service.py` (`category == "dated"` / `"non_dated"`), still expect old binary category labels even though `ScreenshotService::analyze()` writes the 10 ML category names.
   - An older duplicate `snaptaskBackend/` directory exists in the workspace alongside active `snaptask-backend/` and `snaptask-ai/` and does not contain `app/ml/model.joblib`.
