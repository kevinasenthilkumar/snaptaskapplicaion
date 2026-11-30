"""
Category-Specific Structured Information Extraction Service for SnapTask.
Extracts validated structured JSON without hallucinating non-existent entities.
"""

import re
from typing import Dict, Any, List, Optional
from app.utils.text_utils import extract_monetary_amount, extract_prominent_title

class InformationExtractionService:
    @staticmethod
    def extract(ocr_text: str, category: str, detected_date: Optional[str] = None, detected_time: Optional[str] = None) -> Dict[str, Any]:
        """Extract structured entity metadata specific to the predicted category."""
        text = ocr_text.strip()
        lines = [l.strip() for l in text.split('\n') if l.strip()]

        amount, currency = extract_monetary_amount(text)
        title = extract_prominent_title(text)

        metadata: Dict[str, Any] = {
            "title": title,
            "category": category,
            "detected_date": detected_date,
            "detected_time": detected_time,
            "amount": amount,
            "currency": currency or "INR",
            "entities": {}
        }

        cat_upper = category.lower()

        if "ticket" in cat_upper:
            metadata["entities"] = InformationExtractionService._extract_tickets(text, lines)
        elif "travel" in cat_upper:
            metadata["entities"] = InformationExtractionService._extract_travel(text, lines)
        elif "bill" in cat_upper or "payment" in cat_upper:
            metadata["entities"] = InformationExtractionService._extract_bills(text, lines, amount, currency)
        elif "receipt" in cat_upper or "order" in cat_upper:
            metadata["entities"] = InformationExtractionService._extract_receipts(text, lines, amount, currency)
        elif "shopping" in cat_upper:
            metadata["entities"] = InformationExtractionService._extract_shopping(text, lines, amount, currency)
        elif "food" in cat_upper or "recipe" in cat_upper:
            metadata["entities"] = InformationExtractionService._extract_recipes(text, lines)
        elif "study" in cat_upper or "note" in cat_upper:
            metadata["entities"] = InformationExtractionService._extract_study(text, lines)
        elif "map" in cat_upper or "place" in cat_upper:
            metadata["entities"] = InformationExtractionService._extract_maps(text, lines)
        elif "chat" in cat_upper or "social" in cat_upper:
            metadata["entities"] = InformationExtractionService._extract_chats(text, lines)
        else:
            metadata["entities"] = {"general_topic": title}

        # Override title with extracted specific title if available
        if metadata["entities"].get("event_name"):
            metadata["title"] = metadata["entities"]["event_name"]
        elif metadata["entities"].get("product_name"):
            metadata["title"] = metadata["entities"]["product_name"]
        elif metadata["entities"].get("recipe_name"):
            metadata["title"] = metadata["entities"]["recipe_name"]
        elif metadata["entities"].get("payee"):
            metadata["title"] = f"Payment to {metadata['entities']['payee']}"
        elif metadata["entities"].get("merchant"):
            metadata["title"] = f"Order from {metadata['entities']['merchant']}"

        return metadata

    @staticmethod
    def _extract_tickets(text: str, lines: List[str]) -> Dict[str, Any]:
        entities = {}
        # Booking ID
        m = re.search(r'\b(?:Booking ID|Booking Ref|Ticket ID|Ticket #|PNR)[:\s]*([A-Z0-9\-]+)\b', text, re.IGNORECASE)
        if m:
            entities["booking_reference"] = m.group(1).strip()

        # Seat / Row / Audi
        m_seat = re.search(r'\b(?:Seat|Row|Audi|Screen|Block)[:\s]*([A-Z0-9\s,\-]+)\b', text, re.IGNORECASE)
        if m_seat:
            entities["seating"] = m_seat.group(0).strip()

        # Venue / Cinema
        m_venue = re.search(r'\b(INOX|PVR|Cinepolis|Multiplex|Stadium|Auditorium|Garden|Hall)\b[^\n,]*', text, re.IGNORECASE)
        if m_venue:
            entities["venue"] = m_venue.group(0).strip()

        return entities

    @staticmethod
    def _extract_travel(text: str, lines: List[str]) -> Dict[str, Any]:
        entities = {}
        # PNR
        m_pnr = re.search(r'\b(?:PNR|Booking ID|Reference)[:\s]*([A-Z0-9]{6,12})\b', text, re.IGNORECASE)
        if m_pnr:
            entities["pnr"] = m_pnr.group(1).strip()

        # Flight or Train Number
        m_flight = re.search(r'\b(6E\s*\d{3,4}|AI\s*\d{3,4}|QP\s*\d{3,4}|UK\s*\d{3,4}|Train\s*\d{5})\b', text, re.IGNORECASE)
        if m_flight:
            entities["transit_number"] = m_flight.group(1).strip()

        # Route (e.g. DEL to BOM or Delhi to Mumbai)
        m_route = re.search(r'\b([A-Z]{3}|[A-Z][a-zA-Z]+)\s+(?:to|➔|-)\s+([A-Z]{3}|[A-Z][a-zA-Z]+)\b', text)
        if m_route:
            entities["origin"] = m_route.group(1).strip()
            entities["destination"] = m_route.group(2).strip()

        # Gate / Seat / Berth
        m_seat = re.search(r'\b(?:Seat|Berth|Coach)[:\s]*([A-Z0-9]+)\b', text, re.IGNORECASE)
        if m_seat:
            entities["seat"] = m_seat.group(1).strip()

        return entities

    @staticmethod
    def _extract_bills(text: str, lines: List[str], amount: Optional[float], currency: Optional[str]) -> Dict[str, Any]:
        entities = {}
        if amount:
            entities["amount"] = amount
            entities["currency"] = currency or "INR"

        # Payee
        m_payee = re.search(r'\b(?:Paid to|To|Beneficiary|Payee)[:\s]*([A-Z][A-Za-z0-9\s&]+?)(?:\s+UPI|\s+Ref|\s+on|\n|$)', text, re.IGNORECASE)
        if m_payee:
            entities["payee"] = m_payee.group(1).strip()

        # Transaction Ref / UPI ID
        m_ref = re.search(r'\b(?:UPI Transaction ID|UPI Ref No|Txn ID|Transaction ID|Ref No)[:\s]*([A-Z0-9]{8,24})\b', text, re.IGNORECASE)
        if m_ref:
            entities["transaction_reference"] = m_ref.group(1).strip()

        # Due date
        m_due = re.search(r'\b(?:Due Date|Pay by)[:\s]*([^\n]+)', text, re.IGNORECASE)
        if m_due:
            entities["due_date"] = m_due.group(1).strip()

        return entities

    @staticmethod
    def _extract_receipts(text: str, lines: List[str], amount: Optional[float], currency: Optional[str]) -> Dict[str, Any]:
        entities = {}
        if amount:
            entities["total_amount"] = amount
            entities["currency"] = currency or "INR"

        # Order ID
        m_order = re.search(r'\b(?:Order ID|Order #|Invoice #|Invoice No)[:\s]*([A-Z0-9\-_#]{6,25})\b', text, re.IGNORECASE)
        if m_order:
            entities["order_id"] = m_order.group(1).strip()

        # Merchant
        m_merch = re.search(r'\b(Amazon|Flipkart|Swiggy|Zomato|Blinkit|Zepto|Myntra|Apple Store|Uber|Ola)\b', text, re.IGNORECASE)
        if m_merch:
            entities["merchant"] = m_merch.group(1).strip()

        return entities

    @staticmethod
    def _extract_shopping(text: str, lines: List[str], amount: Optional[float], currency: Optional[str]) -> Dict[str, Any]:
        entities = {}
        if amount:
            entities["price"] = amount
            entities["currency"] = currency or "INR"

        # Product name candidate
        candidates = [l for l in lines if len(l) > 10 and not any(kw in l.lower() for kw in ['cart', 'free delivery', 'buy now', 'off', 'stock'])]
        if candidates:
            entities["product_name"] = candidates[0][:60]

        # Stock status
        if re.search(r'\bIn stock\b', text, re.IGNORECASE):
            entities["availability"] = "In Stock"
        elif re.search(r'\bOut of stock\b', text, re.IGNORECASE):
            entities["availability"] = "Out of Stock"

        return entities

    @staticmethod
    def _extract_recipes(text: str, lines: List[str]) -> Dict[str, Any]:
        entities = {}
        # Recipe name
        m_name = re.search(r'\b([A-Z][a-zA-Z\s]+(?:Recipe|Pasta|Biryani|Cookies|Curry|Smoothie|Toast))\b', text)
        if m_name:
            entities["recipe_name"] = m_name.group(1).strip()

        # Ingredients found
        ingredients = []
        for line in lines:
            if re.search(r'\b(?:tbsp|tsp|cup|cups|g|kg|cloves|slices|pinch|ml)\b', line, re.IGNORECASE):
                ingredients.append(line)
        if ingredients:
            entities["ingredients"] = ingredients[:8]

        return entities

    @staticmethod
    def _extract_study(text: str, lines: List[str]) -> Dict[str, Any]:
        entities = {}
        # Chapter / Subject / Course
        m_sub = re.search(r'\b(?:Chapter|Unit|Lecture|Module|Assignment)\s*([0-9A-Za-z\s:\-]+?)(?:\.|\n|$)', text, re.IGNORECASE)
        if m_sub:
            entities["course_reference"] = m_sub.group(0).strip()

        # Formula or Key Concept
        concepts = [l for l in lines if any(w in l.lower() for w in ['algorithm', 'formula', 'theorem', 'definition', 'equation'])]
        if concepts:
            entities["key_concepts"] = concepts[:3]

        return entities

    @staticmethod
    def _extract_maps(text: str, lines: List[str]) -> Dict[str, Any]:
        entities = {}
        m_dist = re.search(r'\b(\d+(?:\.\d+)?\s*(?:km|miles|m))\b', text, re.IGNORECASE)
        if m_dist:
            entities["distance"] = m_dist.group(1).strip()

        m_time = re.search(r'\b(\d+\s*(?:hr|hours|min|mins|minutes))\b', text, re.IGNORECASE)
        if m_time:
            entities["duration"] = m_time.group(1).strip()

        return entities

    @staticmethod
    def _extract_chats(text: str, lines: List[str]) -> Dict[str, Any]:
        entities = {}
        m_sender = re.search(r'\b(?:Chat with|Message from|From)\s+([A-Za-z0-9_]+)', text, re.IGNORECASE)
        if m_sender:
            entities["sender"] = m_sender.group(1).strip()

        return entities
