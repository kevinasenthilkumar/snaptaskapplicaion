"""
Unit tests for QuestionGenerationService in SnapTask AI microservice.
"""

import pytest
from app.services.question_generation_service import QuestionGenerationService

def test_generate_general_knowledge_questions():
    questions = QuestionGenerationService.generate_questions(
        puzzle_type="general_knowledge",
        difficulty="easy",
        count=5
    )
    assert len(questions) == 5
    for q in questions:
        assert len(q["options"]) == 4
        assert q["correct_answer"] in q["options"]
        assert len(q["explanation"]) > 0
        assert q["id"]

def test_generate_picture_puzzles():
    questions = QuestionGenerationService.generate_questions(
        puzzle_type="picture_puzzles",
        difficulty="medium",
        count=5
    )
    assert len(questions) == 5
    for q in questions:
        assert len(q["options"]) == 4
        assert q["correct_answer"] in q["options"]

def test_generate_all_six_categories():
    categories = [
        "picture_puzzles",
        "general_knowledge",
        "logical_reasoning",
        "riddles",
        "pattern_recognition",
        "ai_generated"
    ]
    for cat in categories:
        questions = QuestionGenerationService.generate_questions(
            puzzle_type=cat,
            difficulty="medium",
            count=3
        )
        assert len(questions) == 3
        for q in questions:
            assert q["type"] == cat or len(q["options"]) == 4
            assert q["correct_answer"] in q["options"]

def test_avoid_repeated_questions():
    first_batch = QuestionGenerationService.generate_questions(
        puzzle_type="logical_reasoning",
        count=3
    )
    excluded = [q["id"] for q in first_batch]
    second_batch = QuestionGenerationService.generate_questions(
        puzzle_type="logical_reasoning",
        count=2,
        excluded_ids=excluded
    )
    second_ids = [q["id"] for q in second_batch]
    for eid in excluded:
        assert eid not in second_ids
