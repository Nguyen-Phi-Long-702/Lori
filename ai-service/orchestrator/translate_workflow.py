from context.context_builder import build_translate_prompt
from guardrails.ai_input_sanitizer import sanitize_input
from providers.base import AiProvider, ProviderError


def translate_workflow(provider: AiProvider, payload: dict) -> dict:
    # Thu tu bat buoc: sanitize_input truoc, build_translate_prompt sau (xem docstring build_prompt)
    text = sanitize_input(payload["text"])
    reply = provider.generate(build_translate_prompt(text, payload["sourceLang"], payload["targetLang"]))
    # Ban dich bi cat ngang con te hon khong co ban dich
    if not reply.text.strip() or reply.truncated:
        raise ProviderError("Provider khong tra ban dich day du")
    return {"type": "translation", "translatedText": reply.text.strip()}
