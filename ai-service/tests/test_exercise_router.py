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
    use_provider(monkeypatch, MockProvider(reply=json.dumps({"exercises": EXERCISES})))
    assert post({"category": "vocabulary", "topic": "Du lịch", "level": "A1"}).status_code == 200


@pytest.mark.parametrize("history_size", [0, 5, 10, 20, 30])
def test_family_review_keeps_five_new_questions_after_filtering(monkeypatch, history_size):
    def blank(question, answer, explanation):
        return {"type": "fill_blank", "question": question, "answers": [answer], "explanation": explanation}

    old = blank("My mother's father is my ___.", "grandfather", "Ông ngoại là grandfather.")
    history = ([old["question"]] + [f"Earlier question {i}" for i in range(1, history_size)])[:history_size]
    fresh = [
        blank("My aunt's son is my ___.", "cousin", "Con trai của cô là anh hoặc em họ (cousin)."),
        {**EXERCISE, "question": "My sister's daughter is my ___.",
         "options": ["niece", "nephew", "uncle", "son"], "explanation": "Con gái của chị là cháu gái (niece)."},
        blank("My mother and father are my ___.", "parents", "Bố và mẹ gọi chung là parents."),
        {**EXERCISE, "question": "My father's brother is my ___.",
         "options": ["uncle", "aunt", "daughter", "mother"], "explanation": "Anh hoặc em trai của bố là uncle."},
        blank("My son's son is my ___.", "grandson", "Con trai của con trai mình là cháu nội (grandson)."),
    ]
    ambiguous = blank("My sister has a child. The child is my ___.", "niece", "Cháu gái là niece.")

    class FamilyProvider(MockProvider):
        def generate(self, prompt):
            assert 'vocabulary topic "Gia đình"' in prompt and "Learner level: A1" in prompt
            assert all(question in prompt for question in history)
            if "Still needed: 2" in prompt:
                assert all(item["question"] in prompt for item in fresh[:3])
                items = [fresh[1], ambiguous, *fresh[3:]]
            else:
                items = [*fresh[:3], ambiguous, old if history else fresh[0]]
            return MockProvider(json.dumps({"exercises": items})).generate(prompt)

    use_provider(monkeypatch, FamilyProvider())
    response = post({"category": "vocabulary", "topic": "Gia đình", "level": "A1", "avoidQuestions": history})
    assert response.status_code == 200
    assert response.json() == {"type": "exercise_set", "exercises": fresh}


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
