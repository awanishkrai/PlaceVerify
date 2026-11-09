"""
PII scrubber for student-submitted placement forwarded chats and messages.
Strips private student metadata, chat headers, and unverified phone numbers.
"""

import re
from typing import List


def scrub_pii(raw_text: str, allowed_recruiter_contacts: List[str] = None) -> str:
    """
    Sanitize forwarded chat text to remove candidate names and non-recruiter personal info.
    Preserves legitimate recruitment details.
    """
    if not raw_text:
        return ""

    allowed_contacts = set(allowed_recruiter_contacts or [])
    cleaned = raw_text

    # 1. Strip WhatsApp forwarded timestamp and sender headers
    # e.g., "[12/04/24, 10:30:15 AM] +91 98765 43210: " or "[24/05/23, 14:22] John Doe: "
    cleaned = re.sub(
        r"\[\d{1,2}/\d{1,2}/\d{2,4},\s*\d{1,2}:\d{2}(?::\d{2})?(?:\s*[APap][Mm])?\]\s*[^:\n]+:\s*",
        "",
        cleaned,
    )

    # 2. Strip Telegram forwarded header
    # e.g., "Forwarded from John Doe:" or "[Forwarded from +91...]"
    cleaned = re.sub(r"(?i)forwarded\s+(?:message\s+)?from\s+[^:\n]+:\s*", "", cleaned)

    # 3. Mask standalone 10-12 digit personal phone numbers NOT in recruiter contact list
    def replace_phone(match):
        matched_num = match.group(0).strip()
        digits_only = re.sub(r"\D", "", matched_num)
        # Check against allowed recruiter contacts
        for contact in allowed_contacts:
            if digits_only in re.sub(r"\D", "", contact):
                return matched_num
        return "[REDACTED_PHONE]"

    # Indian and international phone pattern in chats (+91 ..., 10 digits starting with 6-9)
    phone_pattern = r"(?:\+?91[\-\s]?)?[6-9]\d{4}[\-\s]?\d{5}"
    cleaned = re.sub(phone_pattern, replace_phone, cleaned)

    # 4. Strip common college registration / roll numbers (e.g., 20BCSE012, 21BCE1004)
    cleaned = re.sub(r"\b\d{2}[A-Z]{2,5}\d{3,5}\b", "[REDACTED_STUDENT_ID]", cleaned)

    return cleaned.strip()

