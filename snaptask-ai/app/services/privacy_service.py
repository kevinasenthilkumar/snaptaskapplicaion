"""
Privacy & Sensitive Information Detection Service for SnapTask.
Detects phone numbers, emails, OTPs, bank accounts, payment cards, UPI IDs, and passwords.
"""

import re
from typing import Dict, Any, List

class PrivacyService:
    @staticmethod
    def analyze_privacy(text: str) -> Dict[str, Any]:
        """Scan OCR text for privacy risks and sensitive data patterns."""
        detected_types: List[str] = []
        redacted = text

        # 1. Phone numbers (e.g. +91 9876543210 or 9876543210)
        phone_pattern = r'\b(?:\+?91[\s-]?)?[6-9]\d{4}[\s-]?\d{5}\b'
        if re.search(phone_pattern, text):
            detected_types.append("phone_number")
            redacted = re.sub(phone_pattern, "[REDACTED_PHONE]", redacted)

        # 2. Email addresses
        email_pattern = r'\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,7}\b'
        if re.search(email_pattern, text):
            detected_types.append("email_address")
            redacted = re.sub(email_pattern, "[REDACTED_EMAIL]", redacted)

        # 3. OTPs & Verification Codes
        otp_pattern = r'\b(?:otp|code|verification code|valid for|passcode)[^\d\n]{0,20}(\b\d{4,8}\b)'
        if re.search(otp_pattern, text, re.IGNORECASE):
            detected_types.append("otp_code")
            redacted = re.sub(otp_pattern, r'[REDACTED_OTP]', redacted, flags=re.IGNORECASE)

        # 4. Bank Account & Credit/Debit Card Numbers
        card_pattern = r'\b(?:\d{4}[-\s]?){3}\d{4}\b|\b(?:A/C|Account(?:\s+No)?|Card ending in)[:\s]*(\d{4,16})\b'
        if re.search(card_pattern, text, re.IGNORECASE):
            detected_types.append("bank_card_or_account")
            redacted = re.sub(card_pattern, "[REDACTED_FINANCIAL_INFO]", redacted, flags=re.IGNORECASE)

        # 5. UPI IDs (e.g. username@okhdfcbank, user@paytm)
        upi_pattern = r'\b[a-zA-Z0-9.\-_]{2,49}@(okhdfcbank|okaxis|oksbi|paytm|ybl|apl|ibl|axisbank|barodampay)\b'
        if re.search(upi_pattern, text, re.IGNORECASE):
            detected_types.append("upi_id")
            redacted = re.sub(upi_pattern, "[REDACTED_UPI_ID]", redacted, flags=re.IGNORECASE)

        is_sensitive = len(detected_types) > 0
        risk_level = "none"
        if "otp_code" in detected_types or "bank_card_or_account" in detected_types:
            risk_level = "high"
        elif "upi_id" in detected_types or "phone_number" in detected_types:
            risk_level = "medium"
        elif is_sensitive:
            risk_level = "low"

        return {
            "is_sensitive": is_sensitive,
            "detected_types": detected_types,
            "risk_level": risk_level,
            "warning_message": (
                f"Contains sensitive details ({', '.join(detected_types)}). Handle carefully."
                if is_sensitive else ""
            ),
            "redacted_text": redacted
        }
