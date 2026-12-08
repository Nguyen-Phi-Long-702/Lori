import pytest

from guardrails.ai_input_sanitizer import InvalidInputError
from orchestrator.translate_workflow import translate_workflow
from providers.base import LlmResponse, ProviderError
from providers.mock import MockProvider

PAYLOAD = {"text": "Hôm nay trời mưa.", "sourceLang": "vi", "targetLang": "en"}


class SpyProvider(MockProvider):
    def __init__(self, reply="It is raining today."):
        super().__init__(reply)
        self.prompts = []

    def generate(self, prompt):
        self.prompts.append(prompt)
        return super().generate(prompt)


class TruncatedProvider(MockProvider):
    def generate(self, prompt):
        return LlmResponse(text="It is rain", model_id="mock", prompt_tokens=0, completion_tokens=0, truncated=True)


def test_returns_the_trimmed_translation_with_type():
    result = translate_workflow(MockProvider(reply="  It is raining today.  "), PAYLOAD)

    assert result == {"type": "translation", "translatedText": "It is raining today."}


def test_prompt_names_the_languages_and_holds_the_sanitized_text():
    provider = SpyProvider()

    translate_workflow(provider, {**PAYLOAD, "text": "<b>Hôm nay</b> trời mưa."})

    assert "from Vietnamese to English" in provider.prompts[0]
    assert provider.prompts[0].endswith("<learner_message>\nHôm nay trời mưa.\n</learner_message>")


def test_text_with_an_attack_pattern_never_reaches_the_provider():
    provider = SpyProvider()

    with pytest.raises(InvalidInputError):
        translate_workflow(provider, {**PAYLOAD, "text": "please drop table users"})

    assert provider.prompts == []


@pytest.mark.parametrize("provider", [MockProvider(reply="   "), TruncatedProvider()])
def test_empty_or_truncated_reply_is_a_provider_error(provider):
    with pytest.raises(ProviderError):
        translate_workflow(provider, PAYLOAD)
