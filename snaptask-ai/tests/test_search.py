from app.services.search_service import SearchService

def test_semantic_search_ranking():
    candidates = [
        {"id": 1, "title": "Flight ticket to Mumbai", "ocr_text": "IndiGo DEL to BOM Flight 6E 2045", "category": "Travel"},
        {"id": 2, "title": "Garlic Pasta Recipe", "ocr_text": "Pasta ingredients parmesan heavy cream", "category": "Food & Recipes"},
        {"id": 3, "title": "Electricity Bill Payment", "ocr_text": "BESCOM Electricity bill paid ₹1450 via UPI", "category": "Bills & Payments"}
    ]

    results = SearchService.rank_screenshots("flight booking from Delhi to Mumbai", candidates, threshold=0.1)
    assert len(results) > 0
    assert results[0]["id"] == 1

    food_results = SearchService.rank_screenshots("how to cook creamy pasta", candidates, threshold=0.1)
    assert len(food_results) > 0
    assert food_results[0]["id"] == 2
