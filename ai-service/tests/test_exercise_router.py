import json
import time

import pytest
from fastapi.testclient import TestClient

from guardrails.s2s_auth import SECRET_ENV_NAME, SIGNATURE_HEADER, TIMESTAMP_HEADER, compute_signature
from main import app
from orchestrator.ai_orchestrator import AiOrchestrator, TaskType
from orchestrator.exercise_workflow import exercise_workflow
from providers.base import ProviderError
from providers.mock import MockProvider

SECRET = "lori-test-shared-secret-0123456789abcdef"
PATH = "/ai/generate-exercise"
EXERCISE = {
    "type": "multiple_choice",
    "question": "She ___ lived here since 2020.",
    "options": ["has", "have", "is", "was"],
    "answerIndex": 0,
    "explanation": "Use has with she.",
}
REQUEST = {
    "category": "grammar",
    "topic": "Present Perfect",
    "level": "B1",
    "avoidQuestions": ["Old question ___"],
    "learningContext": {"weakGrammar": []},
}

client = TestClient(app)


@pytest.fixture(autouse=True)
def configured_secret(monkeypatch):
    monkeypatch.setenv(SECRET_ENV_NAME, SECRET)


def use_provider(monkeypatch, provider):
    monkeypatch.setattr(
        app.state, "orchestrator", AiOrchestrator(provider, {TaskType.GENERATE_EXERCISE: exercise_workflow})
    )


def post(payload):
    body = json.dumps(payload).encode("utf-8")
    ts = str(int(time.time()))
    headers = {
        "Content-Type": "application/json",
        TIMESTAMP_HEADER: ts,
        SIGNATURE_HEADER: compute_signature(SECRET, ts, "POST", PATH, body),
    }
    return client.post(PATH, content=body, headers=headers)


EXERCISES = [{**EXERCISE, "question": f"Q{i}. {EXERCISE['question']}"} for i in range(5)]


def test_generate_exercise_returns_the_exercise_set(monkeypatch):
    use_provider(monkeypatch, MockProvider(reply=json.dumps({"exercises": EXERCISES})))
    response = post(REQUEST)
    assert response.status_code == 200
    assert response.json() == {"type": "exercise_set", "exercises": EXERCISES}


def test_request_without_context_and_earlier_questions_is_accepted(monkeypatch):
    items = [
        {"type": "fill_blank", "question": question, "answers": [word], "explanation": explanation}
        for question, word, explanation in [
            ("A plane takes off from an ___.", "airport", "Máy bay cất cánh từ sân bay (airport)."),
            ("I pack my clothes in a ___.", "suitcase", "Va li đựng quần áo là suitcase."),
        ]
    ]
    use_provider(monkeypatch, MockProvider(reply=json.dumps({"exercises": items})))
    response = post({"category": "vocabulary", "topic": "Du lịch", "level": "A1"})
    assert response.status_code == 200
    result = response.json()["exercises"]
    assert len(result) == 5
    assert all(item in result for item in items)
    assert sum(item["type"] == "multiple_choice" for item in result) == 3


@pytest.mark.parametrize("history_size", [0, 5, 10, 20, 30])
def test_family_review_selects_five_unused_concepts_and_ignores_generated_content(monkeypatch, history_size):
    earlier = ["aunt", "mother", "brother", "sister", "uncle"]
    history = (earlier + [f"other word {i}" for i in range(25)])[:history_size]
    reply = {
        "words": ["aunt", "aunt", "nephew", "niece", "baby", "birthday", "twin"],
        "exercises": [{"question": "She is my father's brother. She is a female.", "answers": ["aunt"]}],
    }
    use_provider(monkeypatch, MockProvider(json.dumps(reply)))
    response = post({
        "category": "vocabulary", "topic": "Gia đình", "level": "A1",
        "avoidQuestions": [f"Prior exercise {i}" for i in range(history_size)],
        "avoidAnswers": history,
    })
    assert response.status_code == 200
    body = response.json()
    assert body["type"] == "exercise_set"
    items = body["exercises"]
    assert len(items) == 5
    assert sum(item["type"] == "multiple_choice" for item in items) == 3
    words = {item["answers"][0] if "answers" in item else item["options"][item["answerIndex"]] for item in items}
    assert len(words) == 5 and words.isdisjoint(history)
    assert ("aunt" in words) == (history_size == 0)
    assert all(item["question"].count("___") == 1 for item in items)
    assert "She is a female." not in response.text


def test_incomplete_set_never_reaches_the_backend(monkeypatch):
    use_provider(monkeypatch, MockProvider(json.dumps({"exercises": EXERCISES[:4]})))
    response = post(REQUEST)
    assert response.status_code == 502
    assert response.json() == {"detail": "AI provider error"}


def test_request_without_signature_is_rejected(monkeypatch):
    use_provider(monkeypatch, MockProvider())
    assert client.post(PATH, json=REQUEST).status_code == 401


@pytest.mark.parametrize(
    "change", [{"category": "listening"}, {"level": "D9"}, {"topic": None}, {"avoidQuestions": "none"}]
)
def test_invalid_field_is_rejected(monkeypatch, change):
    use_provider(monkeypatch, MockProvider())
    assert post({**REQUEST, **change}).status_code == 422


def test_provider_error_returns_502_without_details(monkeypatch):
    class Failing(MockProvider):
        def generate(self, prompt):
            raise ProviderError("Cloudflare HTTP 500: secret detail")

    use_provider(monkeypatch, Failing())
    response = post(REQUEST)
    assert response.status_code == 502
    assert "secret" not in response.text
