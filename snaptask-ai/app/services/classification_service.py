"""
AI Machine Learning Classification Service for SnapTask.
Uses trained TF-IDF + CalibratedClassifierCV (Platt scaling) for mathematically sound posterior probabilities.
"""

import os
from typing import Dict, Any, List
import joblib

MODEL_PATH = os.path.join(os.path.dirname(os.path.dirname(__file__)), "ml", "model.joblib")

CANONICAL_CATEGORIES = [
    "Tickets",
    "Travel",
    "Bills & Payments",
    "Receipts & Orders",
    "Shopping",
    "Food & Recipes",
    "Study & Notes",
    "Chats & Social",
    "Maps & Places",
    "Other"
]

class ClassificationService:
    _model = None

    @classmethod
    def get_model(cls):
        if cls._model is None:
            if os.path.exists(MODEL_PATH):
                cls._model = joblib.load(MODEL_PATH)
            else:
                from app.ml.train import train_and_evaluate
                cls._model = train_and_evaluate()
        return cls._model

    @classmethod
    def classify(cls, ocr_text: str, has_detected_date: bool = False) -> Dict[str, Any]:
        """
        Classify OCR text into 10 canonical categories with mathematically calibrated confidence.
        Uses CalibratedClassifierCV posterior probabilities without artificial inflation.
        """
        cleaned = ocr_text.strip()
        if not cleaned or len(cleaned) < 5:
            return {
                "category": "Other",
                "confidence": 0.20,
                "alternatives": [],
                "status": "success",
                "matched_keywords": [],
                "reasons": ["Text too short or empty; assigned to Other."]
            }

        try:
            model = cls.get_model()
            probs = model.predict_proba([cleaned])[0]
            classes = model.classes_

            # Sort predictions by probability descending
            sorted_indices = probs.argsort()[::-1]
            top_category = classes[sorted_indices[0]]
            top_prob = float(probs[sorted_indices[0]])

            # Build alternatives list from calibrated posterior probabilities
            alternatives = []
            for idx in sorted_indices[1:4]:
                alt_cat = classes[idx]
                alt_prob = float(probs[idx])
                if alt_prob >= 0.05:
                    alternatives.append({
                        "category": alt_cat,
                        "confidence": round(alt_prob, 4)
                    })

            # Handle confidence thresholds and Other category fallback
            # In a 10-class problem, uniform random prior is 0.10.
            # A calibrated probability < 0.20 represents high classifier uncertainty.
            final_category = top_category
            reasons = [f"Classified using calibrated NLP model ({top_prob:.1%} confidence)"]

            if top_prob < 0.20:
                final_category = "Other"
                reasons.append(f"Calibrated probability below threshold ({top_prob:.1%} < 20%); placed in Other.")

            return {
                "category": final_category,
                "confidence": round(top_prob, 4),
                "alternatives": alternatives,
                "status": "success",
                "matched_keywords": [w for w in cleaned.lower().split() if len(w) > 4][:5],
                "reasons": reasons,
            }
        except Exception as e:
            return {
                "category": "Other",
                "confidence": 0.20,
                "alternatives": [],
                "status": "fallback",
                "matched_keywords": [],
                "reasons": [f"Inference error: {str(e)}"],
            }
