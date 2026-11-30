"""
Smart Reminder Suggestion Service for SnapTask.
Identifies deadlines, dates, or departures and formats an opt-in reminder.
"""

from typing import Dict, Any, Optional

class ReminderSuggestionService:
    @staticmethod
    def suggest_reminder(category: str, title: str, detected_date: Optional[str], detected_time: Optional[str]) -> Optional[Dict[str, Any]]:
        """Suggest an actionable reminder if an event date or deadline exists."""
        if not detected_date:
            return None

        # Build context-aware reminder title
        if category in ("Bills & Payments", "Receipts & Orders"):
            rem_title = f"Pay Bill: {title[:40]}"
            body = f"Payment due date detected on {detected_date}"
        elif category in ("Tickets", "Travel"):
            rem_title = f"Event/Travel: {title[:40]}"
            body = f"Scheduled for {detected_date}" + (f" at {detected_time}" if detected_time else "")
        elif category == "Study & Notes":
            rem_title = f"Deadline: {title[:40]}"
            body = f"Assignment/Exam due on {detected_date}"
        else:
            rem_title = f"Reminder: {title[:40]}"
            body = f"Referenced date on {detected_date}"

        target_time = detected_time or "09:00:00"

        return {
            "suggested": True,
            "title": rem_title,
            "body": body,
            "target_date": detected_date,
            "target_time": target_time,
            "trigger_timestamp": f"{detected_date} {target_time}",
            "requires_confirmation": True
        }
