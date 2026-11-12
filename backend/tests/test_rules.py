"""
Unit tests for PlaceVerify Deterministic Rule Engine.
Contains >= 15 targeted test cases covering typosquatting, fee demands,
free-mail recruiters, urgency, unrealistic compensation, expired deadlines,
Simhash duplicate detection, corroboration, and moderator overrides.
"""

from datetime import datetime, timedelta, timezone
try:
    import pytest
except ImportError:
    class MockPytest:
        @staticmethod
        def fixture(func):
            return func
        @staticmethod
        def mark():
            pass
    pytest = MockPytest()

from apps.analyzer.rule_engine import (
    RuleEngine,
    extract_domain,
    levenshtein_distance,
)
from apps.analyzer.schemas import ExtractionSchema, EligibilitySchema
from apps.analyzer.simhash import Simhash


@pytest.fixture
def rule_engine():
    return RuleEngine()


def _make_extraction(**kwargs) -> ExtractionSchema:
    defaults = {
        "company": None,
        "role": "Software Engineer",
        "employment_type": "full_time",
        "ctc_or_stipend": "8 LPA",
        "location": "Bangalore",
        "eligibility": EligibilitySchema(min_cgpa=6.5, batches=[2025], branches=["CSE"]),
        "deadline": None,
        "apply_link": None,
        "contact_emails": [],
        "contact_phones": [],
        "registration_fee_mentioned": False,
        "summary": "Sample drive notice",
        "confidence": 0.9,
    }
    defaults.update(kwargs)
    return ExtractionSchema(**defaults)


# --- Levenshtein Distance & Domain Helper Tests ---

def test_01_levenshtein_distance_exact_and_variations():
    assert levenshtein_distance("google", "google") == 0
    assert levenshtein_distance("tcs", "tcs") == 0
    # 1 substitution
    assert levenshtein_distance("tcs", "tce") == 1
    # 1 insertion
    assert levenshtein_distance("infosys", "infossys") == 1
    # Empty string edge cases
    assert levenshtein_distance("", "tcs") == 3
    assert levenshtein_distance("wipro", "") == 5


def test_02_extract_domain_helper():
    assert extract_domain("https://careers.google.com/jobs") == "careers.google.com"
    assert extract_domain("http://www.tcs.com/index.html") == "tcs.com"
    assert extract_domain("bit.ly/3xyz45") == "bit.ly"
    assert extract_domain("https://tcs-national-jobs.in:8080/register") == "tcs-national-jobs.in"
    assert extract_domain(None) is None


# --- Rule 1: Registration / Security Deposit Fee (Strong Negative) ---

def test_03_fee_explicitly_flagged_in_extraction(rule_engine):
    ext = _make_extraction(registration_fee_mentioned=True)
    signals, score, has_strong_neg = rule_engine.evaluate(
        raw_text="Join our training program.", extracted=ext
    )
    assert has_strong_neg is True
    assert score <= 35
    assert any(s.code == "FEE_DEMANDED" for s in signals)


def test_04_fee_detected_in_raw_text_regex(rule_engine):
    ext = _make_extraction(registration_fee_mentioned=False)
    text = "Congratulations! Selected candidates must pay a refundable registration fee of Rs 499 for ID dispatch."
    signals, score, has_strong_neg = rule_engine.evaluate(raw_text=text, extracted=ext)
    assert has_strong_neg is True
    assert any(s.code == "FEE_DEMANDED" for s in signals)


def test_05_laptop_security_deposit_detected(rule_engine):
    ext = _make_extraction(registration_fee_mentioned=False)
    text = "Work from home. Candidate must deposit laptop security deposit Rs 3000 before delivery."
    signals, score, has_strong_neg = rule_engine.evaluate(raw_text=text, extracted=ext)
    assert has_strong_neg is True
    assert any(s.code == "FEE_DEMANDED" for s in signals)


def test_06_pre_employment_training_fee_detected(rule_engine):
    ext = _make_extraction(registration_fee_mentioned=False)
    text = "Direct hiring. Pre-placement mandatory training fee of Rs 2500 applies."
    signals, score, has_strong_neg = rule_engine.evaluate(raw_text=text, extracted=ext)
    assert has_strong_neg is True
    assert any(s.code == "FEE_DEMANDED" for s in signals)


# --- Rule 2: Free-mail Recruiter claiming known company ---

def test_07_freemail_recruiter_for_tcs(rule_engine):
    ext = _make_extraction(
        company="Tata Consultancy Services",
        contact_emails=["tcs.campus.hiring2025@gmail.com"],
    )
    signals, score, _ = rule_engine.evaluate(
        raw_text="TCS hiring freshers.", extracted=ext
    )
    assert any(s.code == "FREEMAIL_RECRUITER" for s in signals)
    assert score <= 50  # 75 - 25 = 50


def test_08_freemail_recruiter_for_infosys_on_yahoo(rule_engine):
    ext = _make_extraction(
        company="Infosys",
        contact_emails=["hr.infosys.desk@yahoo.com"],
    )
    signals, score, _ = rule_engine.evaluate(
        raw_text="Infosys Special Programmer drive.", extracted=ext
    )
    assert any(s.code == "FREEMAIL_RECRUITER" for s in signals)


def test_09_freemail_for_unknown_company_is_mild_negative(rule_engine):
    ext = _make_extraction(
        company="Unknown Small Startup",
        contact_emails=["startup.jobs@gmail.com"],
    )
    signals, score, has_strong_neg = rule_engine.evaluate(
        raw_text="Startup hiring.", extracted=ext
    )
    assert has_strong_neg is False
    assert any(s.code == "FREEMAIL_CONTACT" for s in signals)


# --- Rule 3: Official Domain vs Typosquatting / URL Shorteners ---

def test_10_official_domain_match_gives_positive_boost(rule_engine):
    ext = _make_extraction(
        company="Google",
        apply_link="https://careers.google.com/jobs/results/1234",
    )
    signals, score, _ = rule_engine.evaluate(
        raw_text="Google India SWE hiring.", extracted=ext
    )
    assert any(s.code == "OFFICIAL_DOMAIN_MATCH" for s in signals)
    assert score >= 90


def test_11_typosquatted_domain_for_known_company(rule_engine):
    ext = _make_extraction(
        company="Tata Consultancy Services",
        apply_link="https://tcs-national-jobs.in/register",
    )
    signals, score, has_strong_neg = rule_engine.evaluate(
        raw_text="TCS recruitment link.", extracted=ext
    )
    assert has_strong_neg is True
    assert score <= 35
    assert any(s.code in ("TYPOSQUATTING_DOMAIN", "DOMAIN_MISMATCH") for s in signals)


def test_12_url_shortener_detected(rule_engine):
    ext = _make_extraction(
        company="Amazon",
        apply_link="https://bit.ly/amazon-campus-job",
    )
    signals, score, _ = rule_engine.evaluate(
        raw_text="Amazon hiring freshers.", extracted=ext
    )
    assert any(s.code == "URL_SHORTENER_USED" for s in signals)


def test_13_another_url_shortener_tinyurl(rule_engine):
    ext = _make_extraction(
        company=None,
        apply_link="https://tinyurl.com/fresher-drive",
    )
    signals, score, _ = rule_engine.evaluate(
        raw_text="Apply quickly via short link.", extracted=ext
    )
    assert any(s.code == "URL_SHORTENER_USED" for s in signals)


# --- Rule 4: Urgency / Pressure Phrasing ---

def test_14_urgency_pressure_language_detected(rule_engine):
    ext = _make_extraction()
    text = "Urgent hiring! Last 2 hours to apply! Hurry up, limited seats only!"
    signals, score, _ = rule_engine.evaluate(raw_text=text, extracted=ext)
    assert any(s.code == "URGENCY_LANGUAGE" for s in signals)


# --- Rule 5: Unrealistic Compensation ---

def test_15_unrealistic_compensation_for_internship(rule_engine):
    ext = _make_extraction(
        employment_type="intern",
        ctc_or_stipend="60 LPA",
    )
    signals, score, _ = rule_engine.evaluate(
        raw_text="60 LPA stipend for fresher interns.", extracted=ext
    )
    assert any(s.code == "UNREALISTIC_COMPENSATION" for s in signals)


def test_16_unrealistic_daily_pay_claim(rule_engine):
    ext = _make_extraction(
        employment_type="full_time",
        ctc_or_stipend="50,000 per day",
    )
    signals, score, _ = rule_engine.evaluate(
        raw_text="Earn 50,000 per day working from home.", extracted=ext
    )
    assert any(s.code == "UNREALISTIC_COMPENSATION" for s in signals)


# --- Rule 6: Deadline Passed ---

def test_17_expired_deadline_triggers_signal(rule_engine):
    yesterday = (datetime.now(timezone.utc) - timedelta(days=2)).isoformat()
    ext = _make_extraction(deadline=yesterday)
    signals, score, _ = rule_engine.evaluate(
        raw_text="Application closed drive.", extracted=ext
    )
    assert any(s.code == "DEADLINE_EXPIRED" for s in signals)


# --- Rule 7: Near-Duplicate of Known Scam Post (Simhash) ---

def test_18_duplicate_scam_campaign_detected_via_simhash(rule_engine):
    original_scam = (
        "URGENT AMAZON WORK FROM HOME RECRUITMENT! Earn Rs 45,000 per month from home! "
        "Pay refundable laptop security deposit Rs 499 for dispatch."
    )
    scam_hash = Simhash(original_scam).to_hex()

    # Slightly tweaked variant (near-duplicate)
    scam_variant = (
        "URGENT AMAZON WORK FROM HOME RECRUITMENT! Earn Rs 45,000 per month from home! "
        "Pay refundable laptop security deposit Rs 499 for express dispatch today."
    )
    ext = _make_extraction(registration_fee_mentioned=True)
    signals, score, has_strong_neg = rule_engine.evaluate(
        raw_text=scam_variant,
        extracted=ext,
        known_scam_simhashes=[scam_hash],
    )
    assert any(s.code == "SIMHASH_SCAM_DUPLICATE" for s in signals)
    assert has_strong_neg is True
    assert score <= 35


# --- Rule 8: Student Community Corroboration ---

def test_19_community_corroboration_increases_score(rule_engine):
    ext = _make_extraction()
    signals, score_no_corrob, _ = rule_engine.evaluate(
        raw_text="Standard off campus drive notice.", extracted=ext, corroboration_count=0
    )
    signals, score_with_corrob, _ = rule_engine.evaluate(
        raw_text="Standard off campus drive notice.", extracted=ext, corroboration_count=4
    )
    assert score_with_corrob > score_no_corrob
    assert any(s.code == "COMMUNITY_CORROBORATION" for s in signals)


# --- Rule 9: Placement Cell Moderator Override ---

def test_20_moderator_override_yields_perfect_score(rule_engine):
    # Even with an unusual link or fee pattern, placement cell override sets 100
    ext = _make_extraction(registration_fee_mentioned=False)
    signals, score, has_strong_neg = rule_engine.evaluate(
        raw_text="College placement cell drive.", extracted=ext, is_mod_verified=True
    )
    assert score == 100
    assert has_strong_neg is False
    assert any(s.code == "MODERATOR_VERIFIED" for s in signals)
