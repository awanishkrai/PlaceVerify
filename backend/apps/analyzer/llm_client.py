"""
Provider-agnostic LLM wrapper class for structured JSON completion.
Supports Anthropic Claude (default) and Google Gemini via LLM_PROVIDER.
Enforces Pydantic schema validation with single retry and graceful failure.
"""

import json
import logging
import re
from typing import Type, TypeVar
from django.conf import settings
from pydantic import BaseModel, ValidationError

logger = logging.getLogger(__name__)

T = TypeVar("T", bound=BaseModel)


class LLMClientError(Exception):
    """Base exception for LLM operations."""
    pass


class LLMClient:
    """
    Provider-agnostic interface for AI completions requiring strict JSON schema output.
    """

    def __init__(self, provider: str = None):
        if not provider:
            try:
                from django.conf import settings
                provider = getattr(settings, "LLM_PROVIDER", "anthropic") if settings.configured else "anthropic"
            except Exception:
                provider = "anthropic"
        self.provider = (provider or "anthropic").lower()

    def complete_json(self, system: str, user: str, schema: Type[T]) -> T:
        """
        Request structured completion adhering strictly to the provided Pydantic model.
        Retries once upon JSON or validation failure.
        """
        prompt_with_instructions = self._build_prompt(user, schema)

        try:
            raw_response = self._invoke_provider(system=system, user=prompt_with_instructions, schema=schema)
            parsed_data = self._clean_and_parse_json(raw_response)
            return schema.model_validate(parsed_data)
        except (json.JSONDecodeError, ValidationError) as first_err:
            logger.warning(f"First attempt failed schema validation ({first_err}). Retrying once...")
            # Retry once with error feedback
            retry_user_prompt = (
                f"{prompt_with_instructions}\n\n"
                f"ATTENTION: Your previous response was invalid. Error: {str(first_err)}.\n"
                f"Please correct the error and return ONLY valid, parsable JSON."
            )
            try:
                raw_retry = self._invoke_provider(system=system, user=retry_user_prompt, schema=schema)
                parsed_retry = self._clean_and_parse_json(raw_retry)
                return schema.model_validate(parsed_retry)
            except Exception as retry_err:
                logger.error(f"LLM retry failed to produce valid schema: {retry_err}")
                raise LLMClientError(f"LLM failed schema validation after retry: {retry_err}") from retry_err
        except Exception as e:
            logger.error(f"LLM provider '{self.provider}' call failed: {e}")
            raise LLMClientError(f"LLM provider error: {e}") from e

    def _build_prompt(self, user: str, schema: Type[T]) -> str:
        schema_json = json.dumps(schema.model_json_schema(), indent=2)
        return (
            f"{user}\n\n"
            f"IMPORTANT: You must respond ONLY with a valid, parsable JSON object conforming strictly "
            f"to this JSON Schema. Do NOT include any explanations, markdown headers, or preamble outside the JSON.\n"
            f"Schema:\n{schema_json}"
        )

    def _invoke_provider(self, system: str, user: str, schema: Type[T]) -> str:
        if self.provider == "gemini":
            return self._invoke_gemini(system, user, schema)
        else:
            return self._invoke_anthropic(system, user, schema)

    def _invoke_anthropic(self, system: str, user: str, schema: Type[T]) -> str:
        api_key = ""
        model = "claude-3-5-sonnet-20241022"
        try:
            from django.conf import settings
            if settings.configured:
                api_key = getattr(settings, "ANTHROPIC_API_KEY", "")
                model = getattr(settings, "ANTHROPIC_MODEL", model)
        except Exception:
            pass
        if not api_key:
            import os
            api_key = os.getenv("ANTHROPIC_API_KEY", "")

        if not api_key:
            raise LLMClientError("ANTHROPIC_API_KEY is not configured in settings.")

        try:
            import anthropic
        except ImportError:
            raise LLMClientError("The 'anthropic' package is required for the Anthropic provider.")

        client = anthropic.Anthropic(api_key=api_key, timeout=20.0)

        message = client.messages.create(
            model=model,
            max_tokens=1500,
            temperature=0.1,
            system=system,
            messages=[{"role": "user", "content": user}],
        )
        return message.content[0].text

    def _invoke_gemini(self, system: str, user: str, schema: Type[T]) -> str:
        api_key = ""
        model_name = "gemini-3.5-flash-lite"
        try:
            from django.conf import settings
            if settings.configured:
                api_key = getattr(settings, "GEMINI_API_KEY", "")
                model_name = getattr(settings, "GEMINI_MODEL", model_name)
        except Exception:
            pass
        if not api_key:
            import os
            api_key = os.getenv("GEMINI_API_KEY", "")

        if not api_key:
            raise LLMClientError("GEMINI_API_KEY is not configured in settings.")

        try:
            import google.generativeai as genai
        except ImportError:
            raise LLMClientError("The 'google-generativeai' package is required for the Gemini provider.")

        genai.configure(api_key=api_key, transport="rest")

        model = genai.GenerativeModel(
            model_name=model_name,
            system_instruction=system,
            generation_config={"response_mime_type": "application/json", "temperature": 0.1},
        )
        response = model.generate_content(user, request_options={"timeout": 20})
        return response.text

    def _clean_and_parse_json(self, raw_text: str) -> dict:
        """Strip markdown fences (```json ... ```) or whitespace and parse JSON."""
        text = raw_text.strip()
        # Handle markdown code blocks
        match = re.search(r"```(?:json)?\s*([\s\S]*?)\s*```", text, re.IGNORECASE)
        if match:
            text = match.group(1).strip()
        return json.loads(text)
