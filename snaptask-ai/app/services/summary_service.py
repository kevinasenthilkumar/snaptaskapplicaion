"""
AI Summary Generation Service for SnapTask.
Synthesizes concise, human-readable bullet-point summaries based on verified extracted entities.
"""

from typing import Dict, Any, List

class SummaryService:
    @staticmethod
    def generate_summary(category: str, extracted: Dict[str, Any], ocr_text: str) -> str:
        """Create a short, concise summary without hallucinating unverified information."""
        entities = extracted.get("entities", {})
        bullets: List[str] = []

        title = extracted.get("title", "")
        if title:
            bullets.append(f"• {title}")

        if category == "Tickets":
            venue = entities.get("venue")
            seating = entities.get("seating")
            ref = entities.get("booking_reference")
            if venue:
                bullets.append(f"• Venue: {venue}")
            if seating:
                bullets.append(f"• {seating}")
            if ref:
                bullets.append(f"• Ref: {ref}")

        elif category == "Travel":
            orig = entities.get("origin")
            dest = entities.get("destination")
            transit = entities.get("transit_number")
            pnr = entities.get("pnr")
            if orig and dest:
                bullets.append(f"• Route: {orig} ➔ {dest}")
            if transit:
                bullets.append(f"• Transit: {transit}")
            if pnr:
                bullets.append(f"• PNR: {pnr}")

        elif category in ("Bills & Payments", "Receipts & Orders"):
            amount = extracted.get("amount")
            curr = extracted.get("currency", "INR")
            payee = entities.get("payee") or entities.get("merchant")
            due = entities.get("due_date")
            order_id = entities.get("order_id") or entities.get("transaction_reference")

            if amount:
                bullets.append(f"• Amount: {curr} {amount:,.2f}")
            if payee:
                bullets.append(f"• Party: {payee}")
            if due:
                bullets.append(f"• Due: {due}")
            if order_id:
                bullets.append(f"• ID: {order_id}")

        elif category == "Shopping":
            price = extracted.get("amount")
            curr = extracted.get("currency", "INR")
            avail = entities.get("availability")
            if price:
                bullets.append(f"• Price: {curr} {price:,.2f}")
            if avail:
                bullets.append(f"• Status: {avail}")

        elif category == "Food & Recipes":
            ingredients = entities.get("ingredients", [])
            if ingredients:
                bullets.append(f"• Key ingredients: {', '.join(ingredients[:3])}")

        elif category == "Study & Notes":
            course = entities.get("course_reference")
            if course:
                bullets.append(f"• Course/Unit: {course}")

        # Fallback to key lines if few bullets
        if len(bullets) < 2:
            lines = [l.strip() for l in ocr_text.split('\n') if len(l.strip()) > 8]
            for l in lines[1:3]:
                if l not in str(bullets):
                    bullets.append(f"• {l[:65]}")

        return "\n".join(bullets[:3])
