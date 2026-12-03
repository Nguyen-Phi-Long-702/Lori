import json
import time

import pytest
from fastapi.testclient import TestClient

from guardrails.s2s_auth import SECRET_ENV_NAME, SIGNATURE_HEADER, TIMESTAMP_HEADER, compute_signature
from main import app
from providers.base import ProviderError

SECRET = "lori-test-shared-secret-0123456789abcdef"
PATH = "/ai/translate"

client = TestClient(app)


@pytest.fixture(autouse=True)
def configured_secret(monkeypatch):
    monkeypatch.setenv(SECRET_ENV_NAME, SECRET)


def post_translate(payload):
    body = json.dumps(payload).encode("utf-8")
    ts = str(int(time.time()))
    headers = {
        "Content-Type": "application/json",
        TIMESTAMP_HEADER: ts,
        SIGNATURE_HEADER: compute_signature(SECRET, ts, "POST", PATH, body),
    }
    return client.post(PATH, content=body, headers=headers)


def test_translate_returns_translated_text(monkeypatch):
    calls = []
    monkeypatch.setattr(
        "routers.translate.translate", lambda text, source, target: calls.append((text, source, target)) or "Xin chào"
    )

    response = post_translate({"text": "  Hello  ", "sourceLang": "en", "targetLang": "vi"})

    assert response.status_code == 200
    assert response.json() == {"translatedText": "Xin chào"}
    assert calls == [("Hello", "en", "vi")]


def test_translate_same_languages_is_400(monkeypatch):
    response = post_translate({"text": "Hello", "sourceLang": "en", "targetLang": "en"})

    assert response.status_code == 400


def test_translate_provider_error_is_502(monkeypatch):
    def fail(text, source, target):
        raise ProviderError("x")

    monkeypatch.setattr("routers.translate.translate", fail)

    response = post_translate({"text": "Hello", "sourceLang": "en", "targetLang": "vi"})

    assert response.status_code == 502


def test_translate_without_signature_is_rejected():
    response = client.post(PATH, json={"text": "Hello", "sourceLang": "en", "targetLang": "vi"})

    assert response.status_code == 401
