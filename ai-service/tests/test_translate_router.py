import json
import time

import pytest
from fastapi.testclient import TestClient

from guardrails.s2s_auth import SECRET_ENV_NAME, SIGNATURE_HEADER, TIMESTAMP_HEADER, compute_signature
from main import app
from orchestrator.ai_orchestrator import AiOrchestrator, TaskType
from orchestrator.translate_workflow import translate_workflow
from providers.base import ProviderError
from providers.mock import MockProvider

SECRET = "lori-test-shared-secret-0123456789abcdef"
PATH = "/ai/translate"
REQUEST = {"text": "  Hello  ", "sourceLang": "en", "targetLang": "vi"}

client = TestClient(app)


@pytest.fixture(autouse=True)
def configured_secret(monkeypatch):
    monkeypatch.setenv(SECRET_ENV_NAME, SECRET)


def use_provider(monkeypatch, provider):
    monkeypatch.setattr(app.state, "orchestrator", AiOrchestrator(provider, {TaskType.TRANSLATE: translate_workflow}))


def post_translate(payload):
    body = json.dumps(payload).encode("utf-8")
    ts = str(int(time.time()))
    headers = {
        "Content-Type": "application/json",
        TIMESTAMP_HEADER: ts,
        SIGNATURE_HEADER: compute_signature(SECRET, ts, "POST", PATH, body),
    }
    return client.post(PATH, content=body, headers=headers)


def test_translate_returns_only_the_translated_text(monkeypatch):
    use_provider(monkeypatch, MockProvider(reply="Xin chào"))

    response = post_translate(REQUEST)

    assert response.status_code == 200
    assert response.json() == {"translatedText": "Xin chào"}


def test_translate_same_languages_is_400(monkeypatch):
    use_provider(monkeypatch, MockProvider())

    assert post_translate({**REQUEST, "targetLang": "en"}).status_code == 400


def test_translate_text_with_an_attack_pattern_is_400(monkeypatch):
    use_provider(monkeypatch, MockProvider())

    assert post_translate({**REQUEST, "text": "please drop table users"}).status_code == 400


def test_translate_provider_error_is_502_without_details(monkeypatch):
    class Failing(MockProvider):
        def generate(self, prompt):
            raise ProviderError("Cloudflare HTTP 500: secret detail")

    use_provider(monkeypatch, Failing())

    response = post_translate(REQUEST)

    assert response.status_code == 502
    assert "secret" not in response.text


def test_translate_without_signature_is_rejected(monkeypatch):
    use_provider(monkeypatch, MockProvider())

    assert client.post(PATH, json=REQUEST).status_code == 401
