import re

from context.context_builder import build_translate_prompt
from guardrails.ai_input_sanitizer import sanitize_input
from providers.base import AiProvider, ProviderError

# sanitize_input xoa moi "<" va ">" nen "Tom scored < 80%" thanh "Tom scored 80%" (doi nghia): doi dau so sanh dung rieng thanh chu truoc khi sanitize
_COMPARISON = re.compile(r"(?<!\S)(<=|>=|<|>)(?=\s|\d|$)")
_COMPARISON_WORDS = {
    "en": {"<": "less than", "<=": "less than or equal to", ">": "greater than", ">=": "greater than or equal to"},
    "vi": {"<": "nhỏ hơn", "<=": "nhỏ hơn hoặc bằng", ">": "lớn hơn", ">=": "lớn hơn hoặc bằng"},
}


def translate_workflow(provider: AiProvider, payload: dict) -> dict:
    # Thu tu bat buoc: sanitize_input truoc, build_translate_prompt sau (xem docstring build_prompt)
    words = _COMPARISON_WORDS[payload["sourceLang"]]
    text = sanitize_input(_COMPARISON.sub(lambda m: f" {words[m.group(1)]} ", payload["text"]))
    # Khong co chu cai (chi dau cau, so, ky hieu) thi khong co gi de dich: tra nguyen van, khong goi LLM
    if not any(ch.isalpha() for ch in text):
        return {"type": "translation", "translatedText": text}
    reply = provider.generate(build_translate_prompt(text, payload["sourceLang"], payload["targetLang"]))
    # Ban dich bi cat ngang con te hon khong co ban dich
    if not reply.text.strip() or reply.truncated:
        raise ProviderError("Provider khong tra ban dich day du")
    return {"type": "translation", "translatedText": reply.text.strip()}
