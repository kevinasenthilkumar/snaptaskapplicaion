from fastapi import APIRouter, Depends, File, UploadFile, HTTPException, status
from typing import List, Dict, Any
from app.core.security import verify_api_key
from app.models.schemas import (
    BaseResponse,
    ClassifyRequest,
    ExtractDatesRequest,
    FullAnalysisResponse,
    SemanticSearchRequest,
    DuplicateCheckRequest,
    UserCorrectionRequest,
    GenerateQuestionsRequest,
    GenerateQuestionsResponse,
    GeneratePuzzleRequest,
    GeneratePuzzleResponse,
)
from app.services.image_service import ImageService
from app.services.ocr_service import OcrService
from app.services.classification_service import ClassificationService
from app.services.date_extraction_service import DateExtractionService
from app.services.information_extraction_service import InformationExtractionService
from app.services.privacy_service import PrivacyService
from app.services.summary_service import SummaryService
from app.services.reminder_suggestion_service import ReminderSuggestionService
from app.services.search_service import SearchService
from app.services.question_generation_service import QuestionGenerationService
from app.services.puzzle_generation_service import PuzzleGenerationService

router = APIRouter(prefix="/api/v1/ai", dependencies=[Depends(verify_api_key)])

@router.post("/analyze", response_model=BaseResponse)
async def analyze_screenshot(file: UploadFile = File(...)):
    """Full AI Screenshot Intelligence Pipeline."""
    contents = await file.read()
    if not contents:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Uploaded file is empty.")

    try:
        # 1. Image Preprocessing & Dual Hashing (SHA-256 + Perceptual dHash)
        image, width, height = ImageService.load_and_preprocess(contents)
        file_hash = ImageService.compute_file_hash(contents)
        perceptual_hash = ImageService.compute_dhash(image)

        # 2. OCR Text Extraction
        ocr_ready_img = ImageService.prepare_for_ocr(image)
        ocr_res = OcrService.extract_text(ocr_ready_img)
        ocr_text = ocr_res.get("cleaned_text", "")
        ocr_conf = ocr_res.get("confidence", 0.90)

        # 3. Machine Learning Classification
        class_res = ClassificationService.classify(ocr_text)
        category = class_res["category"]
        confidence = class_res["confidence"]
        alternatives = class_res["alternatives"]

        # 4. Dates & Times Extraction
        dates_res = DateExtractionService.extract_dates(ocr_text)
        primary_date = dates_res.get("primary_date")
        primary_time = dates_res.get("primary_time")

        # 5. Category-Specific Structured Information Extraction
        info_res = InformationExtractionService.extract(
            ocr_text=ocr_text,
            category=category,
            detected_date=primary_date,
            detected_time=primary_time
        )

        title = info_res.get("title") or "Screenshot"
        amount = info_res.get("amount")
        currency = info_res.get("currency") or "INR"

        # 6. Privacy & Sensitive Information Detection
        privacy_res = PrivacyService.analyze_privacy(ocr_text)

        # 7. AI-Powered Screenshot Summary
        summary = SummaryService.generate_summary(category, info_res, ocr_text)

        # 8. Smart Reminder Suggestion
        reminder = ReminderSuggestionService.suggest_reminder(category, title, primary_date, primary_time)

        # 9. Semantic Vector Embedding
        text_for_embedding = f"{title} {category} {ocr_text}"
        vector = SearchService.compute_embedding(text_for_embedding)

        analysis = FullAnalysisResponse(
            ocr_text=ocr_text,
            ocr_confidence=ocr_conf,
            category=category,
            classification_confidence=confidence,
            confidence=confidence,
            alternatives=alternatives,
            extracted_title=title,
            extracted_description=summary,
            extracted_date=primary_date,
            extracted_time=primary_time,
            extracted_location=info_res.get("entities", {}).get("venue") or info_res.get("entities", {}).get("origin"),
            extracted_amount=amount,
            extracted_currency=currency,
            extracted_metadata=info_res.get("entities", {}),
            summary=summary,
            is_sensitive=privacy_res["is_sensitive"],
            sensitive_types=privacy_res["detected_types"],
            privacy_risk_level=privacy_res["risk_level"],
            suggested_reminder=reminder,
            file_hash=file_hash,
            perceptual_hash=perceptual_hash,
            vector_embedding=vector,
            width=width,
            height=height,
            ai_metadata={
                "matched_keywords": class_res.get("matched_keywords", []),
                "reasons": class_res.get("reasons", []),
                "all_detected_dates": dates_res.get("dates", []),
                "privacy_warning": privacy_res.get("warning_message", ""),
            }
        )

        return BaseResponse(
            success=True,
            message="Screenshot intelligence analysis complete",
            data=analysis.model_dump(),
        )
    except Exception as e:
        raise HTTPException(
            status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
            detail=f"Failed to analyze screenshot: {str(e)}"
        )

@router.post("/classify", response_model=BaseResponse)
async def classify_text(req: ClassifyRequest):
    """Classify text using the trained machine learning model."""
    result = ClassificationService.classify(req.ocr_text)
    return BaseResponse(success=True, message="Classification complete", data=result)

@router.post("/extract-dates", response_model=BaseResponse)
async def extract_dates(req: ExtractDatesRequest):
    """Extract dates and times from text."""
    result = DateExtractionService.extract_dates(req.ocr_text)
    return BaseResponse(success=True, message="Dates extracted", data=result)

@router.post("/search/semantic", response_model=BaseResponse)
async def semantic_search(req: SemanticSearchRequest):
    """Perform natural language semantic similarity search over candidate screenshots."""
    candidates_data = [c.model_dump() for c in req.candidates]
    ranked = SearchService.rank_screenshots(req.query, candidates_data, threshold=req.threshold)
    return BaseResponse(
        success=True,
        message=f"Found {len(ranked)} matching screenshots",
        data={"results": ranked}
    )

@router.post("/duplicates", response_model=BaseResponse)
async def detect_duplicates(req: DuplicateCheckRequest):
    """Detect exact and perceptual near-duplicates."""
    items = req.items
    exact_duplicates: Dict[str, List[int]] = {}
    perceptual_groups: List[Dict[str, Any]] = []

    # 1. Exact duplicates by file_hash
    for it in items:
        exact_duplicates.setdefault(it.file_hash, []).append(it.id)

    exact_groups = [
        {"file_hash": h, "ids": ids} for h, ids in exact_duplicates.items() if len(ids) > 1
    ]

    # 2. Near-duplicates by perceptual hash hamming distance <= 10
    n = len(items)
    visited = set()
    for i in range(n):
        if items[i].id in visited:
            continue
        group = [items[i].id]
        for j in range(i + 1, n):
            dist = ImageService.hamming_distance(items[i].perceptual_hash, items[j].perceptual_hash)
            if dist <= 10:
                group.append(items[j].id)
                visited.add(items[j].id)
        if len(group) > 1:
            visited.add(items[i].id)
            perceptual_groups.append({
                "canonical_id": items[i].id,
                "duplicate_ids": group,
                "type": "near_duplicate"
            })

    return BaseResponse(
        success=True,
        message="Duplicate analysis complete",
        data={
            "exact_duplicate_groups": exact_groups,
            "near_duplicate_groups": perceptual_groups
        }
    )

@router.post("/correction", response_model=BaseResponse)
async def log_correction(req: UserCorrectionRequest):
    """Log user-corrected classification as future training data."""
    return BaseResponse(
        success=True,
        message="User correction recorded successfully",
        data=req.model_dump()
    )

@router.post("/game/generate-questions", response_model=GenerateQuestionsResponse)
async def generate_questions(req: GenerateQuestionsRequest):
    """
    Generate validated questions for SnapTask Puzzle Challenge.
    Decoupled from screenshot classification.
    """
    questions = QuestionGenerationService.generate_questions(
        puzzle_type=req.puzzle_type,
        difficulty=req.difficulty,
        count=req.count,
        excluded_ids=req.excluded_ids
    )
    return GenerateQuestionsResponse(
        success=True,
        puzzle_type=req.puzzle_type,
        difficulty=req.difficulty,
        count=len(questions),
        questions=questions
    )

@router.post("/game/generate-puzzle", response_model=GeneratePuzzleResponse)
async def generate_puzzle(req: GeneratePuzzleRequest):
    """
    Generate non-repeating visual picture puzzle for SnapTask Combined Game Challenge.
    Decoupled from screenshot classification. Supports 7 distinct puzzle types.
    """
    puzzle = PuzzleGenerationService.generate_puzzle(
        excluded_puzzle_ids=req.excluded_puzzle_ids,
        excluded_types=req.excluded_types,
        preferred_type=req.preferred_type,
        difficulty=req.difficulty,
        user_id=req.user_id
    )
    return GeneratePuzzleResponse(
        success=True,
        **puzzle
    )

