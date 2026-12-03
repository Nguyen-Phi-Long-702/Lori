import json
from io import BytesIO

import pytest

from providers import translator
from providers.base import ProviderError


class FakeResponse(BytesIO):
    def __enter__(self):
        return self

    def __exit__(self, *args):
        self.close()


@pytest.fixture(autouse=True)
def cloudflare_env(monkeypatch):
    monkeypatch.setenv(translator.ACCOUNT_ID_ENV, "acc")
    monkeypatch.setenv(translator.API_TOKEN_ENV, "token")


def fake_urlopen(monkeypatch, payload):
    sent = {}

    def urlopen(request, timeout):
        sent["url"] = request.full_url
        sent["body"] = json.loads(request.data.decode("utf-8"))
        sent["authorization"] = request.get_header("Authorization")
        return FakeResponse(json.dumps(payload).encode("utf-8"))

    monkeypatch.setattr(translator.urllib.request, "urlopen", urlopen)
    return sent


def test_translate_sends_text_and_languages_and_returns_translated_text(monkeypatch):
    sent = fake_urlopen(monkeypatch, {"success": True, "result": {"translated_text": " Tôi thích táo. "}})

    assert translator.translate("I like apples.", "en", "vi") == "Tôi thích táo."
    assert sent["url"].endswith("/accounts/acc/ai/run/@cf/meta/m2m100-1.2b")
    assert sent["body"] == {
        "text": "I like apples.",
        "source_lang": translator.LANGUAGES["en"],
        "target_lang": translator.LANGUAGES["vi"],
    }
    assert sent["authorization"] == "Bearer token"


def test_translate_without_cloudflare_credentials_raises_provider_error(monkeypatch):
    monkeypatch.delenv(translator.API_TOKEN_ENV)

    with pytest.raises(ProviderError):
        translator.translate("Hello", "en", "vi")


@pytest.mark.parametrize(
    "payload",
    [
        {"success": False, "result": None, "errors": [{"message": "x"}]},
        {"success": True, "result": {}},
        {"success": True, "result": {"translated_text": "  "}},
    ],
)
def test_translate_without_usable_translation_raises_provider_error(monkeypatch, payload):
    fake_urlopen(monkeypatch, payload)

    with pytest.raises(ProviderError):
        translator.translate("Hello", "en", "vi")
