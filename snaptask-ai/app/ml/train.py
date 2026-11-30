"""
Train, calibrate, and evaluate NLP classification model for SnapTask.
Uses CalibratedClassifierCV (Platt scaling) for mathematically sound probability estimates.
Evaluates on independent held-out TEST_DATASET.
"""

import os
import joblib
import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.calibration import CalibratedClassifierCV
from sklearn.pipeline import Pipeline
from sklearn.metrics import classification_report, confusion_matrix
from app.ml.dataset import TRAIN_DATASET, TEST_DATASET

def train_and_evaluate():
    # 1. Dataset provenance & split check
    train_texts = [item[0] for item in TRAIN_DATASET]
    train_labels = [item[1] for item in TRAIN_DATASET]
    
    test_texts = [item[0] for item in TEST_DATASET]
    test_labels = [item[1] for item in TEST_DATASET]

    # Verify zero leakage
    train_set = set(t.strip().lower() for t in train_texts)
    test_set = set(t.strip().lower() for t in test_texts)
    overlap = train_set.intersection(test_set)
    assert len(overlap) == 0, f"DATA LEAKAGE DETECTED: {overlap}"
    print(f"[+] Leakage check passed: 0 overlapping samples between TRAIN ({len(train_texts)}) and TEST ({len(test_texts)}).")

    # 2. Build Pipeline with Probability Calibration
    # Base estimator: Logistic Regression with balanced class weights
    base_clf = LogisticRegression(
        C=3.0,
        max_iter=1000,
        class_weight='balanced',
        random_state=42
    )

    # 3-fold cross-validated sigmoid calibration (Platt Scaling)
    calibrated_clf = CalibratedClassifierCV(
        estimator=base_clf,
        method='sigmoid',
        cv=3
    )

    pipeline = Pipeline([
        ('tfidf', TfidfVectorizer(ngram_range=(1, 2), sublinear_tf=True, min_df=1, lowercase=True)),
        ('clf', calibrated_clf)
    ])

    # 3. Fit pipeline on TRAIN_DATASET
    print("[*] Training model with CalibratedClassifierCV...")
    pipeline.fit(train_texts, train_labels)

    # 4. Evaluate on held-out TEST_DATASET
    print("\n" + "=" * 65)
    print("=== MODEL EVALUATION ON HELD-OUT TEST DATASET (30 UNSEEN SAMPLES) ===")
    print("=" * 65)
    test_preds = pipeline.predict(test_texts)
    classes = sorted(list(set(train_labels)))

    report = classification_report(test_labels, test_preds, labels=classes, zero_division=0)
    print(report)

    cm = confusion_matrix(test_labels, test_preds, labels=classes)
    print("=== CONFUSION MATRIX ===")
    print(f"{'Class':<20} " + " ".join([f"{c[:4]:>4}" for c in classes]))
    for idx, row in enumerate(cm):
        row_str = " ".join([f"{val:>4}" for val in row])
        print(f"{classes[idx]:<20} {row_str}")

    # 5. Save model artifact
    output_dir = os.path.dirname(__file__)
    model_path = os.path.join(output_dir, "model.joblib")
    joblib.dump(pipeline, model_path)
    print(f"\n[+] Trained and calibrated model successfully saved to: {model_path}")

    return pipeline

if __name__ == "__main__":
    train_and_evaluate()
