"""
Unit tests for Pydantic JSON schema validation.
Ensures unknown fields default to null, word limits are enforced,
and invalid outputs trigger schema validation errors.
"""

try:
    import pytest
except ImportError:
    from contextlib import contextmanager
    class MockPytest:
        @staticmethod
        @contextmanager
        def raises(expected_exception):
            try:
                yield
            except expected_exception:
                pass
            else:
                raise AssertionError(f"Expected exception {expected_exception} was not raised")
    pytest = MockPytest()

from pydantic import ValidationError
from apps.analyzer.schemas import (
    EligibilitySchema,
    ExtractionSchema,
    LLMJudgeResult,
    RuleSignal,
)


def test_extraction_schema_valid_defaults():
    ext = ExtractionSchema()
    assert ext.company is None
    assert ext.role is None
    assert ext.employment_type == "unknown"
    assert ext.ctc_or_stipend is None
    assert ext.location is None
    assert ext.eligibility is None
    assert ext.deadline is None
    assert ext.apply_link is None
    assert ext.contact_emails == []
    assert ext.contact_phones == []
    assert ext.registration_fee_mentioned is False
    assert ext.summary is None
    assert ext.confidence == 0.0


def test_extraction_schema_summary_clamped_to_40_words():
    long_summary = " ".join([f"word{i}" for i in range(70)])
    ext = ExtractionSchema(summary=long_summary)
    words = ext.summary.split()
    assert len(words) <= 41  # 40 words + "..."
    assert ext.summary.endswith("...")


def test_extraction_schema_confidence_bounds():
    with pytest.raises(ValidationError):
        ExtractionSchema(confidence=1.5)

    with pytest.raises(ValidationError):
        ExtractionSchema(confidence=-0.1)

    valid = ExtractionSchema(confidence=0.85)
    assert valid.confidence == 0.85


def test_extraction_schema_employment_type_literals():
    for valid_type in ["intern", "full_time", "both", "unknown"]:
        ext = ExtractionSchema(employment_type=valid_type)
        assert ext.employment_type == valid_type

    with pytest.raises(ValidationError):
        ExtractionSchema(employment_type="contractor_freelance")


def test_eligibility_schema_nested():
    elig = EligibilitySchema(min_cgpa=7.2, batches=[2024, 2025], branches=["CSE", "ECE"])
    ext = ExtractionSchema(company="Infosys", eligibility=elig)
    assert ext.eligibility.min_cgpa == 7.2
    assert ext.eligibility.batches == [2024, 2025]


def test_llm_judge_result_reasons_clamped_to_max_4():
    reasons = [f"Reason {i}" for i in range(10)]
    judge = LLMJudgeResult(
        verdict="likely_genuine",
        reasons=reasons,
        advice="Apply before deadline.",
    )
    assert len(judge.reasons) == 4
    assert judge.reasons == ["Reason 0", "Reason 1", "Reason 2", "Reason 3"]


def test_llm_judge_result_invalid_verdict():
    with pytest.raises(ValidationError):
        LLMJudgeResult(
            verdict="super_legit",  # not in allowed literals
            reasons=["Looks fine"],
            advice="Go ahead",
        )


def test_rule_signal_serialization():
    sig = RuleSignal(
        code="TEST_CODE",
        name="Test Rule Signal",
        score_impact=-15,
        description="A test signal description.",
        triggered=True,
        is_strong_negative=False,
    )
    data = sig.model_dump()
    assert data["code"] == "TEST_CODE"
    assert data["score_impact"] == -15
    assert data["triggered"] is True
