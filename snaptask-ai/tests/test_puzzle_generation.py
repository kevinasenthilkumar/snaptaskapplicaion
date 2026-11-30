import pytest
from app.services.puzzle_generation_service import PuzzleGenerationService

def test_generate_all_supported_types():
    for p_type in PuzzleGenerationService.SUPPORTED_TYPES:
        res = PuzzleGenerationService.generate_puzzle(preferred_type=p_type)
        assert res["type"] == p_type
        assert res["puzzle_id"]
        assert res["title"]
        assert res["instructions"]
        assert len(res["options"]) >= 4
        assert res["correct_answer"]
        assert res["explanation"]
        assert "puzzle_data" in res

def test_jigsaw_puzzle_structure():
    res = PuzzleGenerationService.generate_puzzle(preferred_type="jigsaw")
    assert res["type"] == "jigsaw"
    p_data = res["puzzle_data"]
    assert "pieces" in p_data
    assert len(p_data["pieces"]) == 4
    assert "initial_order" in p_data
    assert p_data["initial_order"] != [0, 1, 2, 3] # Must not be already solved
    assert sorted(p_data["initial_order"]) == [0, 1, 2, 3]

def test_odd_one_out_structure():
    res = PuzzleGenerationService.generate_puzzle(preferred_type="odd_one_out")
    assert res["type"] == "odd_one_out"
    assert len(res["options"]) == 4
    correct = [opt for opt in res["options"] if opt["id"] == res["correct_answer"]]
    assert len(correct) == 1

def test_non_repetition_recent_ids_excluded():
    first_puzzle = PuzzleGenerationService.generate_puzzle()
    first_id = first_puzzle["puzzle_id"]

    # Request second puzzle with first excluded
    second_puzzle = PuzzleGenerationService.generate_puzzle(excluded_puzzle_ids=[first_id])
    assert second_puzzle["puzzle_id"] != first_id

def test_non_repetition_recent_types_excluded():
    # Exclude all types except jigsaw
    all_except_jigsaw = [t for t in PuzzleGenerationService.SUPPORTED_TYPES if t != "jigsaw"]
    res = PuzzleGenerationService.generate_puzzle(excluded_types=all_except_jigsaw)
    assert res["type"] == "jigsaw"

def test_ten_consecutive_sessions_unique_ids():
    seen_ids = set()
    seen_types = []
    excluded_ids = []
    excluded_types = []

    for i in range(10):
        # Exclude up to last 20 IDs and last 2 types
        puzzle = PuzzleGenerationService.generate_puzzle(
            excluded_puzzle_ids=excluded_ids[-20:],
            excluded_types=excluded_types[-2:]
        )
        p_id = puzzle["puzzle_id"]
        p_type = puzzle["type"]

        assert p_id not in seen_ids, f"Session {i+1} duplicated puzzle ID {p_id}"
        seen_ids.add(p_id)
        seen_types.append(p_type)
        excluded_ids.append(p_id)
        excluded_types.append(p_type)

        # Consecutive types shouldn't be identical because last type was excluded
        if i > 0:
            assert p_type != seen_types[i - 1], f"Session {i+1} repeated consecutive type {p_type}"

    assert len(seen_ids) == 10
    assert len(set(seen_types)) >= 4, "Across 10 sessions, at least 4 distinct types should appear"
