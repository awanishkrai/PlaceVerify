"""
Hybrid credibility scoring system.
Blends deterministic rule scores with bounded LLM adjustments (+/- 15)
and maps scores to transparent verdicts.
"""

from typing import List, Literal, Optional, Tuple
from .schemas import LLMJudgeResult, RuleSignal

VerdictType = Literal["likely_genuine", "unverified", "suspicious", "likely_scam", "officially_verified"]
StatusType = Literal["pending", "verified", "scam", "expired"]


def blend_scores(
    rule_score: int,
    has_strong_negative: bool,
    judge_result: Optional[LLMJudgeResult],
    is_expired: bool = False,
    is_mod_verified: bool = False,
) -> Tuple[int, int, VerdictType, StatusType, List[str], str]:
    """
    Compute final score, verdict, status, reasons, and student advice.
    Returns: (final_score, llm_adjustment, verdict, status, reasons, advice)
    """
    if is_mod_verified:
        return (
            100,
            0,
            "officially_verified",
            "verified",
            ["Approved directly by the college placement cell moderation desk."],
            "Official placement drive. You can proceed with the application following college guidelines.",
        )

    # Calculate LLM adjustment: mapped from judge verdict, clamped to [-15, +15]
    llm_adj = 0
    if judge_result is not None:
        if judge_result.verdict == "likely_genuine":
            llm_adj = +12
        elif judge_result.verdict == "unverified":
            llm_adj = 0
        elif judge_result.verdict == "suspicious":
            llm_adj = -10
        elif judge_result.verdict == "likely_scam":
            llm_adj = -15

    # If strong negative rule triggered, prevent positive LLM upward boost
    if has_strong_negative and llm_adj > 0:
        llm_adj = 0

    # Ensure adjustment is strictly clamped within [-15, +15]
    llm_adj = max(-15, min(15, llm_adj))

    # Compute raw blended score
    blended = rule_score + llm_adj

    # Clamp score to [0, 100]
    final_score = max(0, min(100, blended))

    # If strong negative triggered, hard cap score at 34 so it stays scam/suspicious
    if has_strong_negative:
        final_score = min(final_score, 34)

    # Determine verdict from score
    if final_score >= 80:
        verdict: VerdictType = "likely_genuine"
        status: StatusType = "pending"
    elif final_score >= 60:
        verdict = "unverified"
        status = "pending"
    elif final_score >= 35:
        verdict = "suspicious"
        status = "pending"
    else:
        verdict = "likely_scam"
        status = "scam"

    # If deadline expired, set status to expired
    if is_expired:
        status = "expired"

    # Compile reasons (up to 4)
    reasons: List[str] = []
    if judge_result and judge_result.reasons:
        reasons = list(judge_result.reasons[:4])
    else:
        # Fallback explanation
        if has_strong_negative:
            reasons.append("High fraud probability: Crucial security red flags were detected in the posting.")
        if verdict == "likely_genuine":
            reasons.append("Notice appears structurally consistent with legitimate campus hiring notices.")
        elif verdict == "likely_scam":
            reasons.append("High risk of scam or impersonation based on deterministic validation rules.")
        else:
            reasons.append("Information is incomplete or unverified by official recruitment channels.")

    # Compile advice
    if judge_result and judge_result.advice:
        advice = judge_result.advice
    else:
        if verdict == "likely_scam":
            advice = "Do NOT pay any money, share OTPs, or fill third-party forms. Report this post to your placement cell."
        elif verdict == "suspicious":
            advice = "Verify directly through the company's official career portal before applying or sharing personal details."
        elif verdict == "likely_genuine":
            advice = "Review eligibility criteria carefully and submit through the official portal before the deadline."
        else:
            advice = "Check with your college placement coordinator or seniors before proceeding."

    return final_score, llm_adj, verdict, status, reasons[:4], advice

