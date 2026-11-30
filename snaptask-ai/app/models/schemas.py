from typing import Any, Dict, List, Optional
from pydantic import BaseModel, Field

class BaseResponse(BaseModel):
    success: bool = True
    message: str = "Success"
    data: Optional[Dict[str, Any]] = None
    errors: List[str] = []

class HealthResponse(BaseModel):
    status: str = "ok"
    online: bool = True
    ocr_engine: str = "tesseract"
    version: str = "2.0.0"

class AlternativePrediction(BaseModel):
    category: str
    confidence: float

class ClassifyRequest(BaseModel):
    ocr_text: str = Field(..., description="Raw or cleaned text from screenshot")

class ClassifyResponse(BaseModel):
    category: str
    confidence: float = Field(..., ge=0.0, le=1.0)
    alternatives: List[AlternativePrediction] = []
    status: str = "success"
    matched_keywords: List[str] = []
    reasons: List[str] = []

class ExtractDatesRequest(BaseModel):
    ocr_text: str

class DetectedDate(BaseModel):
    date: str
    time: Optional[str] = None
    raw_match: str
    confidence: float
    is_relative: bool = False

class ExtractDatesResponse(BaseModel):
    dates: List[DetectedDate] = []
    primary_date: Optional[str] = None
    primary_time: Optional[str] = None
    confidence: float = 0.0

class FullAnalysisResponse(BaseModel):
    ocr_text: str
    ocr_confidence: float
    category: str
    classification_confidence: float
    confidence: float
    alternatives: List[AlternativePrediction] = []
    extracted_title: str
    extracted_description: Optional[str] = None
    extracted_date: Optional[str] = None
    extracted_time: Optional[str] = None
    extracted_location: Optional[str] = None
    extracted_amount: Optional[float] = None
    extracted_currency: Optional[str] = "INR"
    extracted_metadata: Dict[str, Any] = {}
    summary: str
    is_sensitive: bool = False
    sensitive_types: List[str] = []
    privacy_risk_level: str = "none"
    suggested_reminder: Optional[Dict[str, Any]] = None
    file_hash: str
    perceptual_hash: str
    vector_embedding: List[float] = []
    width: Optional[int] = None
    height: Optional[int] = None
    ai_metadata: Dict[str, Any] = {}

class CandidateItem(BaseModel):
    id: int
    title: str = ""
    ocr_text: str = ""
    category: str = "Other"
    vector: Optional[List[float]] = None

class SemanticSearchRequest(BaseModel):
    query: str
    candidates: List[CandidateItem] = []
    threshold: float = 0.15

class DuplicateItemInput(BaseModel):
    id: int
    file_hash: str
    perceptual_hash: str

class DuplicateCheckRequest(BaseModel):
    items: List[DuplicateItemInput]

class UserCorrectionRequest(BaseModel):
    screenshot_id: int
    original_prediction: str
    original_confidence: float
    corrected_category: str
    ocr_text_snippet: Optional[str] = None

class GenerateQuestionsRequest(BaseModel):
    puzzle_type: str = "general_knowledge"
    difficulty: str = "medium"
    count: int = 5
    excluded_ids: List[str] = []

class PuzzleQuestionDto(BaseModel):
    id: str
    question: str
    options: List[str]
    correct_answer: str
    explanation: str
    difficulty: str
    type: str
    visual_hint: Optional[str] = None

class GenerateQuestionsResponse(BaseModel):
    success: bool = True
    puzzle_type: str
    difficulty: str
    count: int
    questions: List[PuzzleQuestionDto] = []

class PuzzleOptionItem(BaseModel):
    id: str
    label: str
    icon: Optional[str] = None
    symbol: Optional[str] = None
    color: Optional[str] = None

class GeneratePuzzleRequest(BaseModel):
    excluded_puzzle_ids: List[str] = []
    excluded_types: List[str] = []
    preferred_type: Optional[str] = None
    difficulty: str = "medium"
    user_id: Optional[int] = None

class GeneratePuzzleResponse(BaseModel):
    success: bool = True
    puzzle_id: str
    type: str
    title: str
    instructions: str
    images: List[str] = []
    options: List[PuzzleOptionItem] = []
    correct_answer: str
    difficulty: str = "medium"
    explanation: str
    puzzle_data: Dict[str, Any] = {}

