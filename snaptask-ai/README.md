# SnapTask Python AI Microservice

Trained ML classification, OCR extraction, entity parsing, deduplication, and semantic vector search engine for **SnapTask**.

---

## 1. Core Capabilities

1. **Image Preprocessing & Dual Hashing (`image_service.py`)**:
   * Validates image format and converts color profiles to standard RGB.
   * Resizes oversized screenshots (preserving aspect ratio) up to 2048px.
   * Generates SHA-256 binary checksum (`file_hash`) and 64-bit difference hash (`perceptual_hash`) for exact & visual near-duplicate detection (`Hamming distance <= 10`).

2. **OCR Engine (`ocr_service.py`)**:
   * Uses **Tesseract OCR** (`pytesseract`) with contrast stretch and noise reduction (`TESSERACT_CMD`, `OCR_LANGUAGES` in `.env`).
   * Includes a graceful fallback message if Tesseract binary is unavailable.

3. **Trained 10-Category ML Classifier (`classification_service.py` + `app/ml/model.joblib`)**:
   * Uses a scikit-learn `Pipeline` of `TfidfVectorizer(ngram_range=(1, 2), sublinear_tf=True)` + `CalibratedClassifierCV(LogisticRegression(class_weight='balanced'), method='sigmoid', cv=3)` trained via [`app/ml/train.py`](file:///c:/Users/SCAD%20LAB/AndroidStudioProjects/snaptask/snaptask-ai/app/ml/train.py) on [`app/ml/dataset.py`](file:///c:/Users/SCAD%20LAB/AndroidStudioProjects/snaptask/snaptask-ai/app/ml/dataset.py).
   * Predicts across **10 canonical categories**:
     * `Tickets`, `Travel`, `Bills & Payments`, `Receipts & Orders`, `Shopping`, `Food & Recipes`, `Study & Notes`, `Chats & Social`, `Maps & Places`, `Other`
   * Returns calibrated posterior `confidence`, top `alternatives`, `matched_keywords`, and `reasons` (falling back to `Other` when confidence `< 0.20`).

4. **Date, Entity, Summary & Privacy Extraction**:
   * `date_extraction_service.py`: Regex + `dateparser` extraction for absolute/relative dates and times.
   * `information_extraction_service.py`: Extracts titles, prices, currencies, venues, routes, PNRs, and order references.
   * `summary_service.py`: Produces verified bullet-point summaries from extracted entities without hallucination.
   * `privacy_service.py`: Detects sensitive PII markers (`is_sensitive`, `sensitive_types`).

5. **Semantic Vector Retrieval (`search_service.py`)**:
   * Fits a 64-dimensional LSA pipeline (`TfidfVectorizer` + `TruncatedSVD(n_components=64)` + L2 `Normalizer`).
   * PHP persists generated embeddings in MySQL `screenshot_embeddings`, enabling natural-language cosine-similarity queries via `POST /api/v1/ai/search/semantic`.

6. **Gamification & Legacy Cleanup Evaluation**:
   * `puzzle_generation_service.py` & `question_generation_service.py`: Generates non-repeating visual puzzles and trivia rounds for SnapTask Daily Challenge.
   * `cleanup_service.py`: Evaluates perceptual duplicate matches and retention rules *(note: date/non-dated branches still reference legacy `'dated'` / `'non_dated'` labels)*.

---

## 2. Quick Start & Setup Instructions

### Step 1: Virtual Environment
```bash
cd snaptask-ai
python -m venv venv
```
Activate the virtual environment:
* **Windows PowerShell**: `.\venv\Scripts\Activate.ps1`
* **Windows Command Prompt**: `.\venv\Scripts\activate.bat`
* **Linux / macOS**: `source venv/bin/activate`

### Step 2: Install Dependencies & Train/Verify Model
```bash
pip install -r requirements.txt
# Optional: re-train app/ml/model.joblib from app/ml/dataset.py
python -m app.ml.train
```

### Step 3: Configure Environment
Copy `.env.example` to `.env` (verify `API_KEY` matches `snaptask-backend/.env` `AI_SERVICE_KEY`).

### Step 4: Start the Microservice
```bash
python main.py
```
The service runs on `http://127.0.0.1:8001` (`http://127.0.0.1:8001/health`).

---

## 3. Running Tests
```bash
pytest -v
```
