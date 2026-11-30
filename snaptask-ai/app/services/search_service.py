"""
Semantic Vector Search Service for SnapTask.
Computes dense continuous latent semantic embeddings (LSA via TruncatedSVD)
and cosine similarity for natural language queries.
"""

import numpy as np
from typing import List, Dict, Any, Tuple
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.decomposition import TruncatedSVD
from sklearn.preprocessing import Normalizer
from sklearn.pipeline import Pipeline

class SearchService:
    _embedding_pipeline = None

    @classmethod
    def get_embedding_pipeline(cls):
        if cls._embedding_pipeline is None:
            from app.ml.dataset import TRAIN_DATASET, TEST_DATASET
            corpus = [item[0] for item in TRAIN_DATASET] + [item[0] for item in TEST_DATASET]
            
            # Latent Semantic Analysis (LSA) dense embedding pipeline
            # n_components=64 produces a dense continuous semantic vector space
            n_components = min(64, len(corpus) - 1)
            pipeline = Pipeline([
                ('tfidf', TfidfVectorizer(ngram_range=(1, 2), sublinear_tf=True, lowercase=True)),
                ('svd', TruncatedSVD(n_components=n_components, random_state=42)),
                ('norm', Normalizer(norm='l2'))
            ])
            pipeline.fit(corpus)
            cls._embedding_pipeline = pipeline
        return cls._embedding_pipeline

    @classmethod
    def compute_embedding(cls, text: str) -> List[float]:
        """Convert OCR text + title into a dense unit-norm continuous embedding vector."""
        if not text.strip():
            return [0.0] * 64
        pipeline = cls.get_embedding_pipeline()
        vec = pipeline.transform([text])[0]
        norm = np.linalg.norm(vec)
        if norm > 0:
            vec = vec / norm
        return vec.tolist()

    @classmethod
    def rank_screenshots(
        cls,
        query: str,
        candidates: List[Dict[str, Any]],
        threshold: float = 0.05
    ) -> List[Dict[str, Any]]:
        """
        Rank candidate screenshots by cosine similarity to natural language query
        using dense continuous semantic embeddings.
        """
        if not query.strip() or not candidates:
            return []

        query_vec = np.array(cls.compute_embedding(query))
        query_norm = np.linalg.norm(query_vec)
        if query_norm == 0:
            return []

        ranked: List[Tuple[float, Dict[str, Any]]] = []

        for item in candidates:
            item_vec_data = item.get("vector")
            if not item_vec_data:
                item_text = f"{item.get('title', '')} {item.get('ocr_text', '')} {item.get('category', '')}"
                item_vec = np.array(cls.compute_embedding(item_text))
            else:
                item_vec = np.array(item_vec_data)

            item_norm = np.linalg.norm(item_vec)
            if item_norm > 0:
                score = float(np.dot(query_vec, item_vec) / (query_norm * item_norm))
            else:
                score = 0.0

            if score >= threshold:
                ranked.append((score, {**item, "similarity_score": round(score, 4)}))

        ranked.sort(key=lambda x: x[0], reverse=True)
        return [item[1] for item in ranked]
