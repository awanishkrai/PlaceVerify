"""
Unit tests for hybrid score blending, LLM bounded adjustments,
strong-negative clamping, and verdict mapping.
"""

from apps.analyzer.scorer import blend_scores
from apps.analyzer.schemas import LLMJudgeResult


def test_positive_llm_adjustment_without_strong_negative():
    judge = LLMJudgeResult(
        verdict="likely_genuine",
        reasons=["Clean format", "Official domain"],
        advice="Apply now.",
    )
    final_score, llm_adj, verdict, status, reasons, advice = blend_scores(
        rule_score=75,
        has_strong_negative=False,
        judge_result=judge,
    )
    assert llm_adj == 12
    assert final_score == 87
    assert verdict == "likely_genuine"
    assert status == "pending"


def test_negative_llm_adjustment_for_scam_judge():
    judge = LLMJudgeResult(
        verdict="likely_scam",
        reasons=["Demands fee", "Suspicious domain"],
        advice="Do not pay.",
    )
    final_score, llm_adj, verdict, status, reasons, advice = blend_scores(
        rule_score=40,
        has_strong_negative=False,
        judge_result=judge,
    )
    assert llm_adj == -15
    assert final_score == 25
    assert verdict == "likely_scam"
    assert status == "scam"


def test_strong_negative_blocks_positive_llm_boost():
    # LLM mistakenly thinks it's genuine, but strong negative rule fired (e.g. fee scam)
    judge = LLMJudgeResult(
        verdict="likely_genuine",
        reasons=["Seems fine"],
        advice="Apply.",
    )
    final_score, llm_adj, verdict, status, reasons, advice = blend_scores(
        rule_score=35,
        has_strong_negative=True,
        judge_result=judge,
    )
    # Positive boost must be suppressed
    assert llm_adj <= 0
    # Final score must be capped <= 34
    assert final_score <= 34
    assert verdict == "likely_scam"


def test_score_clamped_strictly_between_0_and_100():
    # Lower bound test
    judge_scam = LLMJudgeResult(verdict="likely_scam", reasons=["Terrible"], advice="Avoid")
    low_score, _, _, _, _, _ = blend_scores(
        rule_score=5,
        has_strong_negative=True,
        judge_result=judge_scam,
    )
    assert low_score >= 0

    # Upper bound test
    judge_good = LLMJudgeResult(verdict="likely_genuine", reasons=["Great"], advice="Apply")
    high_score, _, _, _, _, _ = blend_scores(
        rule_score=95,
        has_strong_negative=False,
        judge_result=judge_good,
    )
    assert high_score <= 100


def test_verdict_threshold_mapping():
    # 80-100 -> likely_genuine
    score, _, v_genuine, _, _, _ = blend_scores(rule_score=85, has_strong_negative=False, judge_result=None)
    assert v_genuine == "likely_genuine"

    # 60-79 -> unverified
    score, _, v_unverified, _, _, _ = blend_scores(rule_score=68, has_strong_negative=False, judge_result=None)
    assert v_unverified == "unverified"

    # 35-59 -> suspicious
    score, _, v_suspicious, _, _, _ = blend_scores(rule_score=45, has_strong_negative=False, judge_result=None)
    assert v_suspicious == "suspicious"

    # 0-34 -> likely_scam
    score, _, v_scam, _, _, _ = blend_scores(rule_score=20, has_strong_negative=False, judge_result=None)
    assert v_scam == "likely_scam"


def test_moderator_verification_override():
    final_score, llm_adj, verdict, status, reasons, advice = blend_scores(
        rule_score=10,
        has_strong_negative=True,
        judge_result=None,
        is_mod_verified=True,
    )
    assert final_score == 100
    assert verdict == "officially_verified"
    assert status == "verified"


def test_expired_deadline_status():
    _, _, _, status, _, _ = blend_scores(
        rule_score=85,
        has_strong_negative=False,
        judge_result=None,
        is_expired=True,
    )
    assert status == "expired"

