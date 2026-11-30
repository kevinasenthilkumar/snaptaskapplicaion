from app.services.privacy_service import PrivacyService

def test_detect_sensitive_phone_and_otp():
    text = "Your SnapTask OTP is 849201. Valid for 5 mins. Please do not share with anyone. Sent to 9876543210."
    res = PrivacyService.analyze_privacy(text)
    assert res["is_sensitive"] is True
    assert "otp_code" in res["detected_types"]
    assert "phone_number" in res["detected_types"]
    assert res["risk_level"] == "high"
    assert "[REDACTED_OTP]" in res["redacted_text"]

def test_detect_upi_id():
    text = "Payment received from user.john@okhdfcbank for coffee."
    res = PrivacyService.analyze_privacy(text)
    assert res["is_sensitive"] is True
    assert "upi_id" in res["detected_types"]

def test_non_sensitive_recipe():
    text = "Creamy tomato soup with basil leaves and olive oil."
    res = PrivacyService.analyze_privacy(text)
    assert res["is_sensitive"] is False
    assert res["risk_level"] == "none"
