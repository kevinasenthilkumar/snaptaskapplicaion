from app.services.classification_service import ClassificationService

def test_classify_concert_ticket():
    text = "THE GARDEN • LIVE JAZZ AT THE GARDEN FRI 16 OCT 2026 • 19:30 ADMIT ONE SECTION B ROW 4 SEAT 12 BOOKMYSHOW"
    result = ClassificationService.classify(text)
    assert result["category"] == "Tickets"
    assert result["confidence"] >= 0.50
    assert result["status"] == "success"

def test_classify_recipe():
    text = "Creamy Garlic Parmesan Pasta: 200g fettuccine, 3 cloves garlic, 1 cup heavy cream, simmer for 10 minutes"
    result = ClassificationService.classify(text)
    assert result["category"] == "Food & Recipes"
    assert result["confidence"] >= 0.50

def test_classify_shopping():
    text = "Arc table lamp Matte black steel $129.00 In stock Add to cart SKU FF-LAMP-BLK Amazon"
    result = ClassificationService.classify(text)
    assert result["category"] == "Shopping"
    assert result["confidence"] >= 0.50

def test_classify_flight_travel():
    text = "IndiGo Boarding Pass Flight 6E 2045 Delhi to Mumbai PNR XYZ123 Departs 06:50 AM Gate 4B"
    result = ClassificationService.classify(text)
    assert result["category"] == "Travel"
    assert result["confidence"] >= 0.50

def test_classify_upi_payment():
    text = "Google Pay UPI Payment Successful Paid ₹1,450 to BESCOM Electricity Bill UPI Ref 432891029302"
    result = ClassificationService.classify(text)
    assert result["category"] == "Bills & Payments"
    assert result["confidence"] >= 0.50

def test_classify_empty_defaults_to_other():
    result = ClassificationService.classify("")
    assert result["category"] == "Other"
