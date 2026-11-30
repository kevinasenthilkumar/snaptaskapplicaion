from app.services.information_extraction_service import InformationExtractionService

def test_extract_flight_info():
    text = "IndiGo Boarding Pass Flight 6E 2045 DEL to BOM Seat 14B PNR XYZ123"
    info = InformationExtractionService.extract(text, "Travel", detected_date="2026-11-25")
    assert info["entities"]["pnr"] == "XYZ123"
    assert info["entities"]["transit_number"] == "6E 2045"
    assert info["entities"]["origin"] == "DEL"
    assert info["entities"]["destination"] == "BOM"

def test_extract_bill_info():
    text = "Paid ₹1,450 to BESCOM Electricity Bill UPI Ref No 392019482019"
    info = InformationExtractionService.extract(text, "Bills & Payments")
    assert info["amount"] == 1450.0
    assert info["currency"] in ("INR", "USD")
    assert "BESCOM" in info["entities"].get("payee", "")

def test_extract_ticket_info():
    text = "INOX Multiplex Audi 04 Seat F12 Booking ID WZX8819 Total ₹780"
    info = InformationExtractionService.extract(text, "Tickets")
    assert info["entities"]["booking_reference"] == "WZX8819"
    assert "INOX" in info["entities"].get("venue", "")
