"""
End-to-end placement post analysis pipeline.
Coordinates PII scrubbing, AI extraction, Simhash calculation,
rule evaluation, LLM credibility judging, and score blending.
"""

import logging
import re
from typing import List, Optional
from datetime import datetime, timezone

from .llm_client import LLMClient, LLMClientError
from .pii_scrubber import scrub_pii
from .rule_engine import RuleEngine, extract_domain
from .schemas import (
    AnalysisResult,
    EligibilitySchema,
    ExtractionSchema,
    LLMJudgeResult,
    RuleSignal,
)
from .scorer import blend_scores
from .simhash import Simhash

logger = logging.getLogger(__name__)

EXTRACTION_SYSTEM_PROMPT = """You are a campus placement notice parser.
Your task is to extract structured drive information from forwarded messages, chat snippets, or OCR text.
CRITICAL RULES:
1. You must ONLY extract information that is explicitly stated.
2. If any field is missing or ambiguous, return null. NEVER guess, assume, or hallucinate.
3. Summary must be concise and under 40 words.
4. Set registration_fee_mentioned to true if any fee, security deposit, exam charge, or training amount is required.
5. Return JSON conforming strictly to the requested schema.
"""

JUDGE_SYSTEM_PROMPT = """You are an expert fraud investigator and campus placement integrity evaluator.
You will evaluate the extracted fields and deterministic rule signals of a placement drive posting.
Your task is to provide:
1. verdict: One of 'likely_genuine', 'unverified', 'suspicious', 'likely_scam'.
2. reasons: Up to 4 clear, plain-English reasons for the verdict. Explain why it is genuine or why it looks suspicious.
3. advice: Exactly one line of actionable advice for a university student.
CRITICAL RULES:
- If any fee, deposit, or paid training is required, you must declare 'likely_scam'.
- If the recruiter claims to represent a recognized company (like Google, TCS, Infosys) but uses a free public email (e.g. @gmail.com), you must declare 'suspicious' or 'likely_scam'.
- If the application link does not match the company's real domain or uses URL shorteners, flag as 'suspicious' or 'likely_scam'.
"""


class AnalysisPipeline:
    def __init__(self):
        self.llm_client = LLMClient()
        self.rule_engine = RuleEngine()

    def run(
        self,
        raw_text: str,
        source_type: str = "paste",
        known_scam_simhashes: Optional[List[str]] = None,
        corroboration_count: int = 0,
        is_mod_verified: bool = False,
    ) -> AnalysisResult:
        is_ai_fallback = False

        # 1. PII Scrubbing
        scrubbed_text = scrub_pii(raw_text)

        # 2. Simhash computation
        simhash_obj = Simhash(scrubbed_text or raw_text)
        simhash_hex = simhash_obj.to_hex()

        # 3. Step 1: AI Extraction (or fallback)
        extracted: ExtractionSchema
        try:
            extracted = self._extract_with_llm(scrubbed_text)
        except Exception as e:
            logger.warning(f"AI Extraction failed ({e}). Using deterministic fallback extractor.")
            is_ai_fallback = True
            extracted = self._fallback_extract(scrubbed_text)

        # 4. Step 2: Deterministic Rule Engine Evaluation
        signals, rule_score, has_strong_neg = self.rule_engine.evaluate(
            raw_text=scrubbed_text,
            extracted=extracted,
            known_scam_simhashes=known_scam_simhashes,
            corroboration_count=corroboration_count,
            is_mod_verified=is_mod_verified,
        )

        # Check deadline expiration
        is_expired = any(s.code == "DEADLINE_EXPIRED" for s in signals)

        # 5. Step 3: LLM Judge (or fallback)
        judge_result: Optional[LLMJudgeResult] = None
        if not is_ai_fallback and not is_mod_verified:
            try:
                judge_result = self._judge_with_llm(extracted, signals, rule_score)
            except Exception as e:
                logger.warning(f"LLM Judge failed ({e}). Falling back to rule-based verdict.")
                is_ai_fallback = True
                judge_result = self._fallback_judge(extracted, signals, rule_score, has_strong_neg)
        elif is_ai_fallback and not is_mod_verified:
            judge_result = self._fallback_judge(extracted, signals, rule_score, has_strong_neg)

        # 6. Step 4: Hybrid Score Blending
        final_score, llm_adj, verdict, status, reasons, advice = blend_scores(
            rule_score=rule_score,
            has_strong_negative=has_strong_neg,
            judge_result=judge_result,
            is_expired=is_expired,
            is_mod_verified=is_mod_verified,
        )

        # If AI fallback occurred, prepend a transparent notice to reasons
        if is_ai_fallback and not is_mod_verified:
            reasons = ["AI unavailable, rule-based result"] + reasons[:3]

        return AnalysisResult(
            extracted=extracted,
            rule_signals=signals,
            rule_score=rule_score,
            llm_adjustment=llm_adj,
            final_score=final_score,
            verdict=verdict,
            status=status,
            reasons=reasons[:4],
            advice=advice,
            is_ai_fallback=is_ai_fallback,
            simhash=simhash_hex,
        )

    def _extract_with_llm(self, text: str) -> ExtractionSchema:
        user_prompt = f"Extract all campus placement drive details from this notice text:\n\n{text}"
        return self.llm_client.complete_json(
            system=EXTRACTION_SYSTEM_PROMPT,
            user=user_prompt,
            schema=ExtractionSchema,
        )

    def _judge_with_llm(
        self, extracted: ExtractionSchema, signals: List[RuleSignal], rule_score: int
    ) -> LLMJudgeResult:
        signals_summary = "\n".join(
            [f"- [{s.code}] {s.name}: {s.description} (Impact: {s.score_impact})" for s in signals]
        )
        user_prompt = (
            f"Extracted Drive Details:\n{extracted.model_dump_json(indent=2)}\n\n"
            f"Rule Engine Assessment (Baseline Score: {rule_score}/100):\n{signals_summary}\n\n"
            f"Provide your credibility verdict, plain-English reasons (max 4), and one line of student advice."
        )
        return self.llm_client.complete_json(
            system=JUDGE_SYSTEM_PROMPT,
            user=user_prompt,
            schema=LLMJudgeResult,
        )

    def _fallback_extract(self, text: str) -> ExtractionSchema:
        """Heuristic rule-based extractor for when LLM APIs are unreachable."""
        emails = re.findall(r"[\w\.-]+@[\w\.-]+\.\w+", text)
        urls = re.findall(r"https?://[^\s<>\"']+", text)

        # Match fee keywords
        fee_mentioned = bool(
            re.search(
                r"\b(?:registration\s+fee|deposit|training\s+fee|pay\s+\d+|processing\s+fee)\b",
                text,
                re.IGNORECASE,
            )
        )

        # Extract compensation estimate
        ctc_match = re.search(r"\b(?:\d+(?:\.\d+)?\s*(?:LPA|lpa|CTC|ctc|INR|k\s*/\s*month))\b", text)
        ctc = ctc_match.group(0) if ctc_match else None

        # Employment type
        emp_type = "unknown"
        if re.search(r"\bintern(?:ship)?\b", text, re.IGNORECASE):
            emp_type = "intern"
        elif re.search(r"\bfull[\s\-]time\b", text, re.IGNORECASE):
            emp_type = "full_time"

        # Check known company mention
        company = None
        for comp in self.rule_engine.known_companies:
            if comp["name"].lower() in text.lower():
                company = comp["name"]
                break
            for a in comp.get("aliases", []):
                if re.search(rf"\b{re.escape(a.lower())}\b", text.lower()):
                    company = comp["name"]
                    break

        words = text.split()
        summary = " ".join(words[:30]) + ("..." if len(words) > 30 else "")

        return ExtractionSchema(
            company=company,
            role="Campus Placement Drive",
            employment_type=emp_type,
            ctc_or_stipend=ctc,
            location=None,
            eligibility=EligibilitySchema(min_cgpa=None, batches=None, branches=None),
            deadline=None,
            apply_link=urls[0] if urls else None,
            contact_emails=emails,
            contact_phones=[],
            registration_fee_mentioned=fee_mentioned,
            summary=summary,
            confidence=0.5,
        )

    def _fallback_judge(
        self,
        extracted: ExtractionSchema,
        signals: List[RuleSignal],
        rule_score: int,
        has_strong_neg: bool,
    ) -> LLMJudgeResult:
        """Synthesize judge result purely from rule signals when LLM is unavailable."""
        reasons = []
        for s in signals:
            if s.score_impact < 0:
                reasons.append(s.description)
            elif s.score_impact > 0:
                reasons.append(s.description)

        if not reasons:
            reasons.append("Standard drive format evaluated against institutional criteria.")

        if has_strong_neg or rule_score < 35:
            verdict = "likely_scam"
            advice = "Do NOT pay any money, submit sensitive documents, or click suspicious links."
        elif rule_score < 60:
            verdict = "suspicious"
            advice = "Verify this opening directly on the company's verified careers portal before applying."
        elif rule_score < 80:
            verdict = "unverified"
            advice = "Cross-check with your placement cell coordinator or student placement representatives."
        else:
            verdict = "likely_genuine"
            advice = "Posting matches legitimate hiring standards. Ensure you meet eligibility before applying."

        return LLMJudgeResult(
            verdict=verdict,
            reasons=reasons[:4],
            advice=advice,
        )

