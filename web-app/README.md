# SnapTask Web Application (`web-app`)

React + TypeScript + Vite web interface for **SnapTask** — an AI-assisted screenshot manager shared seamlessly with the SnapTask Android application via the centralized PHP 8.2 REST API and MySQL database (`snaptask_db`).

---

## 1. Project Overview

SnapTask turns unorganized screenshots into structured category folders, actionable reminders, and safe cleanup workflows:
- **10-Category ML Organization:** Automatically classifies screenshots into **10 categories** (`Tickets`, `Travel`, `Bills & Payments`, `Receipts & Orders`, `Shopping`, `Food & Recipes`, `Study & Notes`, `Chats & Social`, `Maps & Places`, `Other`) using the trained `model.joblib` classifier (aligned identically with Android's `ALL_CATEGORIES` folders).
- **Permission-Gated Scanning:** Never scans device files automatically after login or signup. Clicking **Scan My Screenshots** opens a browser file picker; cancelling explains why access is needed with a **Try Again** option.
- **Safe Dismiss Flow:** Clicking **Dismiss** removes scanned items from SnapTask folders, categories, and temporary server copies while leaving original device files untouched.
- **Legacy Extension Modules Retained:** Saved Notes & Tags (`non_dated_items`) and Cleanup Review (`cleanup_recommendations`) remain integrated cleanly without breaking backward-compatible endpoints.
- **Safety-First Cleanup:** Protected **Keep** items are excluded from cleanup; trashed items move into a 30-day **Recently Deleted** recovery vault.
- **Gamified Habit Loop:** **Daily Cleanup Challenge** (5-card Keep vs Trash sprint + Mind Spark puzzle) with a 60-day **Streak Calendar**.
- **AI & Semantic Search Hub:** Direct integration with SnapTask's FastAPI ML classifier, date extractor, OCR pipeline, and 64-D LSA cosine-similarity vector retrieval.

---

## 2. Technology Stack

| Layer | Technologies |
|---|---|
| **Frontend (`web-app`)** | React 19, TypeScript 7, Vite 8, Tailwind CSS 4, React Router DOM 7, Axios, Lucide React, Oxlint |
| **Android App (`app`)** | Kotlin, Jetpack Compose, Material 3, Room, Retrofit 2, OkHttp, Coil |
| **Backend API (`snaptask-backend`)** | PHP 8.2+ Custom REST API, PDO (MySQL), `firebase/php-jwt`, Sliding-window rate limiting |
| **AI Microservice (`snaptask-ai`)** | Python 3.11, FastAPI, Uvicorn, scikit-learn (`TF-IDF` + `CalibratedClassifierCV` + `TruncatedSVD`), Tesseract OCR, Pillow |
| **Database** | MySQL 8.0+ / MariaDB (`snaptask_db`) |

---

## 3. System Architecture

```text
┌───────────────────────────┐       ┌───────────────────────────────┐
│   Android App (Compose)   │       │  React Web App (Vite / SPA)   │
│   Retrofit + OkHttp       │       │  Axios + /api Dev Proxy       │
└─────────────┬─────────────┘       └──────────────┬────────────────┘
              │ HTTP/REST JSON + Bearer JWT        │
              └─────────────────┬──────────────────┘
                                ▼
             ┌──────────────────────────────────────┐
             │   SnapTask PHP Backend (:8000)       │
             │   Routes -> Middleware -> Services    │
             └────────┬────────────────────┬────────┘
                      │ PDO / SQL          │ Internal HTTP + X-API-Key
                      ▼                    ▼
             ┌─────────────────┐  ┌─────────────────────────────────┐
             │  MySQL (:3306)  │  │  Python FastAPI AI (:8001)      │
             │  snaptask_db    │  │  OCR + ML Classifier + LSA Vec  │
             └─────────────────┘  └─────────────────────────────────┘
```

---

## 4. Folder Structure

```text
web-app/
├── public/
├── src/
│   ├── components/
│   │   ├── navigation/          # Navbar, Sidebar, MobileBottomNav
│   │   ├── ui/                  # Badge, Button, Card, DataTable, Modal, SearchInput, Skeleton, Switch
│   │   ├── BrandMark.tsx
│   │   ├── PocketDollMascot.tsx # Playful animated SVG mascot with tap jump & reduced-motion support
│   │   └── ProtectedScreenshotThumb.tsx # Bearer-authenticated Blob image loader with ObjectURL cleanup
│   ├── hooks/
│   │   ├── useAuth.ts
│   │   ├── useDebouncedValue.ts # 300ms input debounce hook
│   │   └── useToast.ts
│   ├── layouts/
│   │   ├── AppShellLayout.tsx   # Responsive desktop sidebar + mobile drawer & bottom tabs
│   │   └── AuthLayout.tsx       # Split showcase + auth card layout
│   ├── pages/
│   │   ├── auth/                # WelcomePage, LoginPage, RegisterPage, ProfileSetupPage, OnboardingPage, MyProfilePage
│   │   ├── AiAssistantPage.tsx
│   │   ├── AutomationSettingsPage.tsx
│   │   ├── CleanupReviewPage.tsx
│   │   ├── CleanupRulesPage.tsx
│   │   ├── DailyGamePage.tsx
│   │   ├── DatedLibraryPage.tsx
│   │   ├── DesignSystemPage.tsx
│   │   ├── DuplicatesPage.tsx
│   │   ├── HomeDashboardPage.tsx
│   │   ├── NonDatedDetailPage.tsx
│   │   ├── NonDatedLibraryPage.tsx
│   │   ├── NotFoundPage.tsx
│   │   ├── NotificationsPage.tsx
│   │   ├── PermissionsPrivacyPage.tsx
│   │   ├── RemindersPage.tsx
│   │   ├── ScanPage.tsx
│   │   ├── ScreenshotDetailPage.tsx
│   │   ├── SettingsPage.tsx
│   │   ├── StreakCalendarPage.tsx
│   │   └── TrashPage.tsx
│   ├── routes/
│   │   ├── AppRoutes.tsx        # React.lazy() route-based code splitting + guards
│   │   └── RouteGuards.tsx      # ProtectedRoute & PublicOnlyRoute
│   ├── services/                # Modular Axios API services matching PHP controllers
│   ├── store/                   # AuthProvider & ToastProvider
│   ├── types/api.ts             # Strictly typed request & response DTOs
│   └── utilities/               # env.ts, media.ts, libraryDismiss.ts, validation.ts, navigation.ts
├── .env.example
├── package.json
├── tsconfig.app.json
└── vite.config.ts               # Dev proxy (/api -> http://localhost:8000)
```

---

## 5. Android & Web Feature Comparison

Verified against `users` schema (`snaptask-backend/database/schema.sql`) and `SnapTaskApp.kt`: SnapTask has **one authenticated end-user role** (`users.status`: `active | inactive | suspended`) plus guest onboarding routes.

| Feature Module | Android App | Web App (`web-app`) | Shared PHP Endpoints |
|---|---|---|---|
| Welcome / Login / Register / Logout | `WelcomeScreen`, `AuthScreens` | `WelcomePage`, `LoginPage`, `RegisterPage` | `/auth/*` |
| Profile Edit & Password Change | `ProfileScreen` | `ProfileSetupPage`, `MyProfilePage` | `/auth/me`, `/auth/profile`, `/auth/change-password` |
| Permission-Gated Scan & Dismiss | `GalleryPermissionScreen`, `AccessRecoveryScreen`, `ScreenshotScanningScreen` | `ScanPage` (explicit file picker + cancel recovery + Dismiss) | `/screenshots/upload`, `/screenshots`, `/trash/*` |
| Home Dashboard | `HomeDashboardScreen` | `HomeDashboardPage` (10-category folder previews, KPIs, streak banner, search) | `/dashboard`, `/screenshots`, `/screenshots/stats`, `/game/streak` |
| Category Screenshot Library | `DatedScreenshotsScreen` (2-col folder UI) | `DatedLibraryPage` (10 ML category folders, reclassify & Dismiss) | `/screenshots`, `/screenshots/{id}/correction` |
| Saved Notes & Tags *(Legacy)* | `NonDatedScreenshotsScreen` | `NonDatedLibraryPage` | `/non-dated-items`, `/non-dated-items/{id}/tags` |
| Screenshot & Note Details | `DatedDetailScreen`, `NonDatedDetailScreen` | `ScreenshotDetailPage`, `NonDatedDetailPage` | `/screenshots/{id}`, `/screenshots/{id}/correction`, `/non-dated-items/{id}` |
| Duplicate Inspector | `ScreenshotViewModel` groups | `DuplicatesPage` | `/screenshots/duplicates` |
| Reminders & Notifications | `RemindersScreen`, `NotificationsScreen` | `RemindersPage`, `NotificationsPage` | `/reminders/*`, `/notifications/*` |
| Cleanup Review & 30-Day Trash | `CleanupReviewScreen`, `RecentlyDeletedScreen` | `CleanupReviewPage`, `TrashPage` | `/cleanup/*`, `/trash/*` |
| Daily Challenge & Streak Calendar | `GameScreens` | `DailyGamePage`, `StreakCalendarPage` | `/game/*` |
| Settings, Automation, Rules & Privacy | `SettingsScreens` | `SettingsPage`, `AutomationSettingsPage`, `CleanupRulesPage`, `PermissionsPrivacyPage` | `/settings/*` |
| AI & Semantic Search Hub | Built into upload/search flows | `AiAssistantPage` | `/ai/*`, `/screenshots/search/semantic` |
| Playful Pocket Doll Animation | `AnimatedPocketDoll` (Compose) | `PocketDollMascot` (CSS keyframes + tap spring jump) | — |

---

## 6. API & Security Integration

- **Centralized Client:** `src/services/apiClient.ts` attaches `Authorization: Bearer <accessToken>` on requests, normalizes errors in `src/services/apiError.ts`, and transparently refreshes expired tokens using `POST /api/v1/auth/refresh` (with token rotation).
- **Token Storage Hygiene:** Access tokens live strictly in memory (`apiClient.ts` module state), and refresh tokens live in `sessionStorage` (`snaptask_refresh_token`) — never `localStorage`.
- **Authenticated Media Streaming:** Images never load from public `/storage/` URLs (blocked with HTTP 403). `ProtectedScreenshotThumb.tsx` fetches binaries via `GET /api/v1/screenshots/{id}/file` with the Bearer token, converts to a browser Object URL, and revokes the Object URL on unmount.
- **Vite Development Proxy:** When `VITE_USE_DEV_PROXY=true`, `/api/*` proxies to `VITE_BACKEND_URL` (`http://localhost:8000`) to preserve same-origin dev requests cleanly.

---

## 7. Database Integration Overview

Both Android and Web read and write the exact same `snaptask_db` MySQL tables through PHP PDO:
- `users`, `user_sessions` (hashed refresh tokens & `token_id` `jti` revocation), `password_resets`
- `screenshots`, `media_files`, `screenshot_embeddings`, `user_corrections`
- `dated_items`, `non_dated_items`, `tags`, `item_tags`
- `reminders`, `notifications`, `cleanup_jobs`, `cleanup_recommendations`, `cleanup_history`, `trash_items`
- `user_settings`, `automation_settings`, `cleanup_rules`, `game_sessions`, `user_streaks`

---

## 8. AI, ML & Semantic Retrieval (RAG-Style) Integration

Verified directly against `snaptask-ai/app/` and `snaptask-backend/app/Services/ScreenshotService.php`:
- **Implemented AI Pipeline:**
  - **OCR:** Tesseract OCR (`ocr_service.py`) with image preprocessing.
  - **Classification:** `TF-IDF (1,2-gram)` + `CalibratedClassifierCV(LogisticRegression)` (`app/ml/model.joblib`) classifying screenshots into 10 categories with calibrated confidence & alternative predictions (`/api/v1/ai/classify-screenshot`).
  - **Entity & Temporal Extraction:** Regex + `dateparser` extracting event dates, times, amounts, currencies, venues, and sensitive PII flags (`/api/v1/ai/extract-dates`, `/api/v1/ai/analyze-screenshot`).
  - **Semantic Vector Retrieval:** `SearchService` fits a `TF-IDF + TruncatedSVD (64 dimensions) + L2 Normalizer` LSA embedding pipeline. Embeddings are stored in `screenshot_embeddings` and queried with cosine similarity via `GET /api/v1/screenshots/search/semantic`.
  - **User Feedback Loop:** Category corrections in `AiAssistantPage` call `POST /api/v1/screenshots/{id}/correction` and persist into `user_corrections`.
- **What Does Not Exist:** Neither `snaptask-ai` nor `snaptask-backend` contains a generative Small Language Model (SLM/LLM) chatbot or multi-turn conversation history endpoint. No synthetic AI chat endpoints or fake responses were invented.

---

## 9. Installation & Execution

### Prerequisites
- Node.js 20+ & npm
- Running `snaptask-backend` PHP server on port `8000`
- Running MySQL (`snaptask_db`) and optionally `snaptask-ai` FastAPI service on port `8001`

### Run Locally
```bash
# 1. Start PHP Backend (from workspace root)
cd snaptask-backend
php -S 127.0.0.1:8000 -t public

# 2. Start Python AI Microservice (optional but needed for /ai/* endpoints)
cd ../snaptask-ai
.\venv\Scripts\python.exe main.py

# 3. Install & Start Web App
cd ../web-app
npm install
npm run dev
```

Open `http://localhost:5173`.

---

## 10. Environment Variables (`web-app/.env`)

```env
VITE_APP_NAME=SnapTask
VITE_BACKEND_URL=http://localhost:8000
VITE_API_BASE_URL=http://localhost:8000/api/v1
VITE_USE_DEV_PROXY=true
```

---

## 11. Production Deployment

1. Build optimized static chunks:
   ```bash
   cd web-app
   npm ci
   npm run build
   ```
2. Deploy `web-app/dist/` behind HTTPS (Nginx / Apache / CDN) with SPA fallback rewriting all non-asset routes to `/index.html`.
3. Set `VITE_USE_DEV_PROXY=false` and `VITE_API_BASE_URL=https://api.yourdomain.com/api/v1` at build time.
4. On `snaptask-backend/.env`, configure `APP_ENV=production`, `APP_DEBUG=false`, strong `JWT_SECRET` & `AI_SERVICE_KEY`, HTTPS URLs, and explicit `CORS_ALLOWED_ORIGINS`.

---

## 12. Verification Summary

- `npm run build` (`tsc -b && vite build`): Passed with 0 TypeScript/Vite errors; route-based `React.lazy()` splits every page chunk (`index-*.js` at `394.09 kB` gzip `126.57 kB`).
- `npm run lint` (`oxlint`): Passed with `0 warnings and 0 errors` across 89 files.
- End-to-end live API integration checks ran through Vite dev proxy (`http://localhost:5173/api/v1`) and direct backend (`http://127.0.0.1:8000/api/v1`) verifying auth, uploads, protected file streaming, dated/non-dated CRUD, reminders, cleanup/trash, game/puzzle generation, settings/rules, cross-platform record read/update parity, and AI health/classification/date/semantic endpoints.

---

## 13. Known Limitations

1. **Browser File Access:** Web browsers cannot silently scan local device folders (`READ_MEDIA_IMAGES` / Android `MediaStore`) in the background; `ScanPage` explicitly requires clicking **Scan My Screenshots** and selecting files.
2. **Dated / Non-Dated Item Creation Constraint:** MySQL schema foreign keys require each `dated_items` and `non_dated_items` record to link to an uploaded `screenshot_id`; web creation modals enforce selecting an existing scanned screenshot or scanning first.
3. **Interactive Emulator UI Run:** Android emulator device tests (`adb`) were not attached in this environment; cross-platform data parity was verified through shared PHP/MySQL REST contracts and Kotlin `compileDebugKotlin` / `assembleDebug` APK builds.
