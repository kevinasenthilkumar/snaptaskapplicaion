# SnapTask Android API Contracts & Network Boundary

Base URL configured in `app/build.gradle.kts`: `BuildConfig.BASE_URL` (default emulator address `http://10.0.2.2:8000/api/v1/`).

All PHP REST API responses use the standard envelope:
```json
{
  "success": true,
  "message": "string",
  "data": {},
  "errors": [],
  "meta": {}
}
```

---

## 1. Offline Privacy Guarantee (No Screenshot / OCR Endpoints Called by Android)

The Android client **does not** upload images, URIs, OCR text, extracted details, category corrections, or cleanup photo URIs to any server.
All screenshot discovery, OCR (`LocalOcrProcessor`), ML classification (`OnDeviceModelClassifier`), search, category reassignment, stats aggregation, and Cleanup Challenge photo decisions run strictly on-device using SAF and local SQLite.

---

## 2. Active Backend Endpoints Used by Android

### 2.1 Authentication & Profile (`AuthRepository.kt`)
- `POST /auth/register` — Register user (`name`, `email`, `password`)
- `POST /auth/login` — Authenticate user (`email`, `password`, `device_name`)
- `POST /auth/refresh` — Refresh JWT access/refresh token pair
- `POST /auth/logout` — Revoke token session
- `GET /auth/me` — Fetch profile
- `PUT /auth/profile` — Update name / avatar URL
- `PUT /auth/change-password` — Update password

*(When switching accounts, registering a new account, or logging out, Android clears all local SQLite tables and disconnects any persisted SAF folder grant.)*

### 2.2 Reminders, Notifications & Settings
- `GET /reminders`, `POST /reminders`, `PUT /reminders/{id}`, `DELETE /reminders/{id}`, `POST /reminders/{id}/complete`, `POST /reminders/{id}/snooze`
- `GET /notifications`, `GET /notifications/unread-count`, `POST /notifications/{id}/read`, `POST /notifications/read-all`
- `GET /settings`, `PUT /settings`, `GET /settings/automation`, `PUT /settings/automation`, `GET /settings/cleanup-rules`, `POST /settings/cleanup-rules`

### 2.3 Gamification Streak & Visual Puzzles (`GameRepository.kt`)
- `GET /game/streak`
- `POST /game/session/start`
- `GET /game/puzzle/questions`
- `POST /game/puzzle/generate`
- `POST /game/puzzle/complete`
- `POST /game/cleanup/complete`
- `POST /game/combined/puzzle-stage-complete`

*(Note: Individual photo decisions in Cleanup Challenge via `recordKeepDecision` / `recordDeleteDecision` are stored only in local SQLite `local_cleanup_decisions` and are never posted to the server.)*

---

## 3. Backend / Web-Only Legacy & Upload Endpoints (Not Called by Android)

The PHP backend (`snaptask-backend/`) and Web client still retain endpoints such as `/screenshots/upload`, `/screenshots`, `/screenshots/search/semantic`, `/screenshots/duplicates`, `/screenshots/stats`, `/dated-items/*`, `/non-dated-items/*`, `/cleanup/*`, and `/trash/*` for web/legacy compatibility. These are disconnected from Android's SAF scanning and photo management flows.
