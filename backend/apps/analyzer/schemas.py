"""
Pydantic schemas for AI extraction, rule evaluation, and credibility verdicts.
"""

from typing import Literal, Optional, List
from pydantic import BaseModel, Field, field_validator


class EligibilitySchema(BaseModel):
    min_cgpa: Optional[float] = Field(
        default=None,
        description="Minimum CGPA required (0.0 to 10.0), or null if not specified.",
    )
    batches: Optional[List[int]] = Field(
        default=None,
        description="List of eligible graduating batch years (e.g. [2024, 2025]). Null if unmentioned.",
    )
    branches: Optional[List[str]] = Field(
        default=None,
        description="Eligible academic departments/branches (e.g. ['CSE', 'ECE', 'IT']). Null if unmentioned.",
    )


class ExtractionSchema(BaseModel):
    company: Optional[str] = Field(
        default=None,
        description="Official recruiting company name, or null if unknown.",
    )
    role: Optional[str] = Field(
        default=None,
        description="Specific job/internship title (e.g. 'Software Engineer Intern'). Null if unknown.",
    )
    employment_type: Literal["intern", "full_time", "both", "unknown"] = Field(
        default="unknown",
        description="Type of opening: 'intern', 'full_time', 'both', or 'unknown'.",
    )
    ctc_or_stipend: Optional[str] = Field(
        default=None,
        description="Exact pay/stipend mentioned (e.g. '12 LPA' or '45,000/month'). Null if unstated.",
    )
    location: Optional[str] = Field(
        default=None,
        description="Job location or Remote/Hybrid. Null if unstated.",
    )
    eligibility: Optional[EligibilitySchema] = Field(
        default=None,
        description="Eligibility criteria including CGPA, batches, branches.",
    )
    deadline: Optional[str] = Field(
        default=None,
        description="Application deadline in ISO format (YYYY-MM-DD or YYYY-MM-DDTHH:MM:SS), or null if unmentioned.",
    )
    apply_link: Optional[str] = Field(
        default=None,
        description="Direct application or registration URL, or null if not provided.",
    )
    contact_emails: List[str] = Field(
        default_factory=list,
        description="Official recruiter or contact email addresses found in the notice.",
    )
    contact_phones: List[str] = Field(
        default_factory=list,
        description="Official recruiter contact phone numbers found in the notice.",
    )
    registration_fee_mentioned: bool = Field(
        default=False,
        description="True if any fee, security deposit, test charge, or training fee is requested.",
    )
    summary: Optional[str] = Field(
        default=None,
        description="Brief summary of drive in maximum 40 words.",
    )
    confidence: float = Field(
        default=0.0,
        ge=0.0,
        le=1.0,
        description="Model confidence score between 0.0 and 1.0.",
    )

    @field_validator("summary")
    @classmethod
    def limit_summary_words(cls, v: Optional[str]) -> Optional[str]:
        if not v:
            return v
        words = v.split()
        if len(words) > 40:
            return " ".join(words[:40]) + "..."
        return v


class RuleSignal(BaseModel):
    code: str
    name: str
    score_impact: int
    description: str
    triggered: bool
    is_strong_negative: bool = False


class LLMJudgeResult(BaseModel):
    verdict: Literal["likely_genuine", "unverified", "suspicious", "likely_scam"] = Field(
        description="Subjective credibility verdict based on extraction context.",
    )
    reasons: List[str] = Field(
        default_factory=list,
        description="Up to 4 concise, plain-English reasons for the verdict.",
    )
    advice: str = Field(
        description="Single-line actionable advice for the student.",
    )

    @field_validator("reasons", mode="before")
    @classmethod
    def clamp_reasons(cls, v):
        if isinstance(v, list):
            return v[:4]
        return v


class AnalysisResult(BaseModel):
    extracted: ExtractionSchema
    rule_signals: List[RuleSignal]
    rule_score: int
    llm_adjustment: int
    final_score: int
    verdict: Literal["likely_genuine", "unverified", "suspicious", "likely_scam", "officially_verified"]
    status: Literal["pending", "verified", "scam", "expired"]
    reasons: List[str]
    advice: str
    is_ai_fallback: bool = False
    simhash: str
