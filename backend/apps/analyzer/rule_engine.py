"""
Deterministic rule engine for placement message credibility analysis.
Evaluates explicit fraud signals, domain consistency, typosquatting, fee demands, and corroboration.
"""

import json
import logging
import os
import re
from datetime import datetime, timezone
from pathlib import Path
from typing import Dict, List, Optional, Tuple
from urllib.parse import urlparse

from .schemas import ExtractionSchema, RuleSignal
from .simhash import Simhash

logger = logging.getLogger(__name__)

# URL Shorteners often used in placement scams
URL_SHORTENERS = {
    "bit.ly",
    "tinyurl.com",
    "t.co",
    "cutt.ly",
    "is.gd",
    "rb.gy",
    "tiny.cc",
    "shorturl.at",
    "forms.gle",
    "wa.me",
    "chat.whatsapp.com",
    "t.me",
}

# Free email provider domains
FREE_MAIL_DOMAINS = {
    "gmail.com",
    "yahoo.com",
    "yahoo.in",
    "yahoo.co.in",
    "outlook.com",
    "hotmail.com",
    "rediffmail.com",
    "protonmail.com",
    "aol.com",
    "zoho.com",  # personal free accounts
}

# Urgency / Pressure phrases
URGENCY_PATTERNS = [
    r"\blast\s+\d+\s+hours?\b",
    r"\blimited\s+seats?\b",
    r"\bhurry\s+up\b",
    r"\bapply\s+immediately\b",
    r"\boffer\s+expires\s+today\b",
    r"\burgent\s+hiring\b",
    r"\bimmediate\s+joining\b",
    r"\bonly\s+\d+\s+slots?\s+left\b",
    r"\bfirst\s+come\s+first\s+serve\b",
    r"\bspot\s+offer\b",
    r"\bguaranteed\s+selection\b",
    r"\bdon'?t\s+miss\b",
]

# Fee / Payment patterns
FEE_PATTERNS = [
    r"\bregistration\s+fee\b",
    r"\bsecurity\s+deposit\b",
    r"\btraining\s+fee\b",
    r"\bprocessing\s+charge\b",
    r"\brefundable\s+amount\b",
    r"\blaptop\s+deposit\b",
    r"\bexam\s+fee\b",
    r"\binterview\s+fee\b",
    r"\bpay\s+(?:rs\.?|inr|\$)?\s*\d+",
    r"\bnominal\s+charge\b",
]


def levenshtein_distance(s1: str, s2: str) -> int:
    """Compute Levenshtein edit distance between two strings."""
    if len(s1) < len(s2):
        return levenshtein_distance(s2, s1)
    if len(s2) == 0:
        return len(s1)

    previous_row = range(len(s2) + 1)
    for i, c1 in enumerate(s1):
        current_row = [i + 1]
        for j, c2 in enumerate(s2):
            insertions = previous_row[j + 1] + 1
            deletions = current_row[j] + 1
            substitutions = previous_row[j] + (c1 != c2)
            current_row.append(min(insertions, deletions, substitutions))
        previous_row = current_row
    return previous_row[-1]


def extract_domain(url: Optional[str]) -> Optional[str]:
    """Extract registered domain name from URL."""
    if not url:
        return None
    url_clean = url.strip()
    if not url_clean.startswith(("http://", "https://")):
        url_clean = "https://" + url_clean
    try:
        parsed = urlparse(url_clean)
        netloc = parsed.netloc.lower()
        # Strip port if present
        domain = netloc.split(":")[0]
        # Strip common 'www.' prefix
        if domain.startswith("www."):
            domain = domain[4:]
        return domain
    except Exception:
        return None


class RuleEngine:
    def __init__(self, known_companies_path: Optional[str] = None):
        self.known_companies = self._load_known_companies(known_companies_path)

    def _load_known_companies(self, path: Optional[str] = None) -> List[Dict]:
        if not path:
            base_dir = Path(__file__).resolve().parent.parent / "data"
            path = base_dir / "known_companies.json"
        try:
            with open(path, "r", encoding="utf-8") as f:
                return json.load(f)
        except Exception as e:
            logger.warning(f"Could not load known companies file at {path}: {e}")
            return []

    def find_company_record(self, company_name: Optional[str]) -> Optional[Dict]:
        if not company_name:
            return None
        c_clean = company_name.strip().lower()
        for comp in self.known_companies:
            if comp["name"].lower() == c_clean:
                return comp
            for alias in comp.get("aliases", []):
                if alias.lower() == c_clean:
                    return comp
        # Substring fuzzy match
        for comp in self.known_companies:
            if c_clean in comp["name"].lower() or any(c_clean in a.lower() for a in comp.get("aliases", [])):
                return comp
        return None

    def evaluate(
        self,
        raw_text: str,
        extracted: ExtractionSchema,
        known_scam_simhashes: Optional[List[str]] = None,
        corroboration_count: int = 0,
        is_mod_verified: bool = False,
    ) -> Tuple[List[RuleSignal], int, bool]:
        """
        Execute deterministic rule evaluation.
        Returns: (signals_list, base_rule_score, has_strong_negative)
        """
        signals: List[RuleSignal] = []
        score = 75  # Neutral-positive baseline for realistic messages
        has_strong_negative = False
        text_lower = (raw_text or "").lower()

        # 1. Ask for fee / security deposit (STRONG NEGATIVE: -50)
        fee_detected = extracted.registration_fee_mentioned
        fee_matched_phrase = ""
        if not fee_detected:
            for pat in FEE_PATTERNS:
                m = re.search(pat, text_lower)
                if m:
                    fee_detected = True
                    fee_matched_phrase = m.group(0)
                    break

        if fee_detected:
            has_strong_negative = True
            desc = "Drive mentions payment, registration fee, or security deposit. Legitimate campus drives never ask students for money."
            if fee_matched_phrase:
                desc += f" (Matched: '{fee_matched_phrase}')"
            signals.append(
                RuleSignal(
                    code="FEE_DEMANDED",
                    name="Registration or Deposit Fee Demanded",
                    score_impact=-50,
                    description=desc,
                    triggered=True,
                    is_strong_negative=True,
                )
            )
            score -= 50

        # 2. Recruiter email on free-mail domain claiming known company (NEGATIVE: -25)
        company_rec = self.find_company_record(extracted.company)
        free_mail_triggered = False
        for email in extracted.contact_emails:
            domain = email.split("@")[-1].lower() if "@" in email else ""
            if domain in FREE_MAIL_DOMAINS:
                if company_rec:
                    free_mail_triggered = True
                    signals.append(
                        RuleSignal(
                            code="FREEMAIL_RECRUITER",
                            name="Recruiter Using Free Email Domain",
                            score_impact=-25,
                            description=(
                                f"Recruiter contact '{email}' uses a free public email provider ({domain}) "
                                f"while claiming to represent corporate entity '{company_rec['name']}'."
                            ),
                            triggered=True,
                            is_strong_negative=False,
                        )
                    )
                    score -= 25
                    break
                else:
                    # Mild negative even if company is not recognized
                    signals.append(
                        RuleSignal(
                            code="FREEMAIL_CONTACT",
                            name="Free Email Contact Address",
                            score_impact=-15,
                            description=f"Drive recruiter uses public email address ({email}) instead of an institutional domain.",
                            triggered=True,
                            is_strong_negative=False,
                        )
                    )
                    score -= 15
                    free_mail_triggered = True
                    break

        # 3. Apply link domain verification / Typosquatting (STRONG NEGATIVE / NEGATIVE)
        apply_domain = extract_domain(extracted.apply_link)
        if apply_domain:
            if apply_domain in URL_SHORTENERS:
                signals.append(
                    RuleSignal(
                        code="URL_SHORTENER_USED",
                        name="Hidden URL Shortener Link",
                        score_impact=-20,
                        description=(
                            f"Application link uses redirecting shortener ({apply_domain}) which obscures the actual destination."
                        ),
                        triggered=True,
                        is_strong_negative=False,
                    )
                )
                score -= 20
            elif company_rec:
                official_domains = [d.lower() for d in company_rec.get("official_domains", [])]
                domain_matches = any(
                    apply_domain == od or apply_domain.endswith("." + od) for od in official_domains
                )

                if domain_matches:
                    signals.append(
                        RuleSignal(
                            code="OFFICIAL_DOMAIN_MATCH",
                            name="Official Company Domain Verified",
                            score_impact=+20,
                            description=f"Application URL domain '{apply_domain}' strictly matches official company domain.",
                            triggered=True,
                            is_strong_negative=False,
                        )
                    )
                    score += 20
                else:
                    # Check for lookalike / typosquatting
                    is_typosquat = False
                    for od in official_domains:
                        # Extract core name without tld (e.g. tcs from tcs.com)
                        od_base = od.split(".")[0]
                        apply_base = apply_domain.split(".")[0]
                        dist = levenshtein_distance(apply_base, od_base)
                        if (dist in (1, 2) and len(od_base) >= 4) or (
                            od_base in apply_base and apply_domain != od
                        ):
                            is_typosquat = True
                            break

                    has_strong_negative = True
                    if is_typosquat:
                        signals.append(
                            RuleSignal(
                                code="TYPOSQUATTING_DOMAIN",
                                name="Look-alike / Typosquatted Domain Detected",
                                score_impact=-45,
                                description=(
                                    f"Application link '{apply_domain}' appears to be a spoofed look-alike "
                                    f"of official domain(s): {', '.join(official_domains)}."
                                ),
                                triggered=True,
                                is_strong_negative=True,
                            )
                        )
                        score -= 45
                    else:
                        signals.append(
                            RuleSignal(
                                code="DOMAIN_MISMATCH",
                                name="Application Link Does Not Match Company",
                                score_impact=-35,
                                description=(
                                    f"Apply link '{apply_domain}' belongs to an unrelated third party rather "
                                    f"than {company_rec['name']} ({', '.join(official_domains)})."
                                ),
                                triggered=True,
                                is_strong_negative=True,
                            )
                        )
                        score -= 35

        # 4. Urgency and pressure tactics (MILD NEGATIVE: -15)
        matched_urgency = []
        for pat in URGENCY_PATTERNS:
            m = re.search(pat, text_lower)
            if m:
                matched_urgency.append(m.group(0))

        if matched_urgency:
            signals.append(
                RuleSignal(
                    code="URGENCY_LANGUAGE",
                    name="Artificial Urgency & Pressure Tactics",
                    score_impact=-15,
                    description=f"Post uses psychological pressure phrasing: {', '.join(matched_urgency[:2])}.",
                    triggered=True,
                    is_strong_negative=False,
                )
            )
            score -= 15

        # 5. Unrealistic compensation (NEGATIVE: -20)
        pay_str = (extracted.ctc_or_stipend or "").lower()
        unrealistic_pay = False
        # Detect e.g. "50 lpa" for freshers with no requirements, or "50000 per day"
        if re.search(r"\b(?:[6-9]\d|1\d\d)\s*lpa\b", pay_str) and extracted.employment_type in ("intern", "unknown"):
            unrealistic_pay = True
        elif re.search(r"\b(?:[2-9]\d{5}|\d{7})\s*(?:per\s*month|/month|pm)\b", pay_str) and extracted.employment_type == "intern":
            unrealistic_pay = True
        elif re.search(r"\b\d+\s*(?:per\s*day|/day)\b", pay_str):
            unrealistic_pay = True

        if unrealistic_pay:
            signals.append(
                RuleSignal(
                    code="UNREALISTIC_COMPENSATION",
                    name="Unrealistically Inflated Compensation",
                    score_impact=-20,
                    description=f"Advertised compensation '{extracted.ctc_or_stipend}' is disproportionate for this role category.",
                    triggered=True,
                    is_strong_negative=False,
                )
            )
            score -= 20

        # 6. Deadline passed (FLAG AS EXPIRED)
        if extracted.deadline:
            try:
                deadline_dt = datetime.fromisoformat(extracted.deadline.replace("Z", "+00:00"))
                now = datetime.now(timezone.utc)
                if deadline_dt.tzinfo is None:
                    deadline_dt = deadline_dt.replace(tzinfo=timezone.utc)
                if deadline_dt < now:
                    signals.append(
                        RuleSignal(
                            code="DEADLINE_EXPIRED",
                            name="Application Deadline Expired",
                            score_impact=-10,
                            description=f"The application deadline ({extracted.deadline}) has already passed.",
                            triggered=True,
                            is_strong_negative=False,
                        )
                    )
                    score -= 10
            except Exception:
                pass

        # 7. Duplicate or near-duplicate of known scam campaign (STRONG NEGATIVE: -50)
        if known_scam_simhashes and raw_text:
            current_hash = Simhash(raw_text)
            for scam_hex in known_scam_simhashes:
                scam_simhash = Simhash.from_hex(scam_hex)
                if current_hash.distance(scam_simhash) <= 10:  # <= 10 bit differences (>= 84.4% similarity)
                    has_strong_negative = True
                    signals.append(
                        RuleSignal(
                            code="SIMHASH_SCAM_DUPLICATE",
                            name="Matches Known Scam Campaign Template",
                            score_impact=-50,
                            description="Message text body is nearly identical to an existing confirmed fraudulent campaign.",
                            triggered=True,
                            is_strong_negative=True,
                        )
                    )
                    score -= 50
                    break

        # 8. Corroboration by other students (POSITIVE: +5 per count, max +20)
        if corroboration_count > 0:
            boost = min(corroboration_count * 5, 20)
            signals.append(
                RuleSignal(
                    code="COMMUNITY_CORROBORATION",
                    name="Student Community Corroboration",
                    score_impact=boost,
                    description=f"Corroborated by {corroboration_count} peer student confirmations.",
                    triggered=True,
                    is_strong_negative=False,
                )
            )
            score += boost

        # 9. Moderator override
        if is_mod_verified:
            signals.append(
                RuleSignal(
                    code="MODERATOR_VERIFIED",
                    name="Placement Cell Verified",
                    score_impact=100,
                    description="Officially verified and approved by the college placement cell moderation team.",
                    triggered=True,
                    is_strong_negative=False,
                )
            )
            score = 100
            has_strong_negative = False

        # Clamp raw rule score to [0, 100]
        score = max(0, min(100, score))

        # If a strong negative rule fired, hard-cap rule score at 35
        if has_strong_negative and not is_mod_verified:
            score = min(score, 35)

        return signals, score, has_strong_negative
