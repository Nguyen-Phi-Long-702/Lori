import json
from dataclasses import replace

import pytest

from context.context_builder import EXERCISE_COUNT
from context.reviewed_vocabulary import FAMILY
from guardrails import sanitized_log
from orchestrator.exercise_workflow import _valid_exercises, exercise_workflow
from orchestrator.vocabulary_review import CHOICE_COUNT, HISTORY_SIZE, _render
from providers.base import ProviderError
from providers.mock import MockProvider

PAYLOAD = {"category": "vocabulary", "topic": "Gia đình", "level": "A1"}


def key(item):
    if item["type"] == "fill_blank":
        return item["answers"][0]
    return item["options"][item["answerIndex"]]


def assert_review(items):
    assert len(items) == len(set(map(key, items))) == EXERCISE_COUNT
    choices = [item for item in items if item["type"] == "multiple_choice"]
    assert len(choices) == CHOICE_COUNT
    assert len({item["answerIndex"] for item in choices}) == CHOICE_COUNT
    batch = _valid_exercises(json.dumps({"exercises": items}), set(), used_answers=set())
    assert batch.exercises == items
    for item in items:
        fact = FAMILY[key(item)]
        assert item["explanation"] == fact.explanation
        if "options" in item:
            assert item["question"] == fact.question
            assert set(item["options"]) == {key(item), *fact.alternatives}
        else:
            assert not fact.choice_only
            assert item == _render(key(item), fact, None)


def test_bank_has_room_for_thirty_distinct_answers_and_both_formats():
    assert len(FAMILY) >= HISTORY_SIZE + EXERCISE_COUNT
    assert sum(not item.choice_only for item in FAMILY.values()) >= HISTORY_SIZE + EXERCISE_COUNT - CHOICE_COUNT
    assert len({item.question for item in FAMILY.values()}) == len(FAMILY)


@pytest.mark.parametrize("word", FAMILY)
def test_each_reviewed_item_has_one_key_and_a_matching_explanation(word):
    item = FAMILY[word]
    assert item.question.count("___") == 1
    assert word not in item.question.lower().replace(".", "").split()
    assert word in item.explanation.lower()
    assert len(set(item.alternatives) | {word}) == 4
    for index in [0, 1, 2, 3] + ([] if item.choice_only else [None]):
        question = _render(word, item, index)
        assert key(question) == word
        batch = _valid_exercises(json.dumps({"exercises": [question]}), set(), used_answers=set())
        assert batch.exercises == [question]


def test_repeated_requests_do_not_recycle_any_of_the_last_thirty_concepts():
    history = []
    for _ in range(20):
        payload = {**PAYLOAD, "avoidQuestions": [item["question"] for item in history]}
        result = exercise_workflow(MockProvider('{"words":["aunt","aunt","uncle"]}'), payload)
        items = result["exercises"]
        assert_review(items)
        assert set(map(key, history)).isdisjoint(map(key, items))
        history = (items + history)[:HISTORY_SIZE]


def test_history_can_exhaust_thirty_fill_candidates_without_losing_the_mix():
    answers = [word for word in FAMILY if not FAMILY[word].choice_only][:HISTORY_SIZE]
    items = exercise_workflow(MockProvider(), {**PAYLOAD, "avoidAnswers": answers})["exercises"]
    assert_review(items)
    assert set(answers).isdisjoint(map(key, items))


def test_five_distinct_relations_keep_their_own_clues_in_both_formats():
    relations = {
        "uncle": ("My mother has a brother.", "cậu"),
        "aunt": ("My father's sister", "cô"),
        "nephew": ("My sister's son", "cháu trai"),
        "niece": ("My brother has a daughter.", "cháu gái"),
        "cousin": ("My aunt has a son.", "anh chị em họ"),
    }
    for start in range(5):
        words = list(relations)
        provider = MockProvider(json.dumps({"words": words[start:] + words[:start]}))
        items = exercise_workflow(provider, PAYLOAD)["exercises"]
        assert_review(items)
        assert set(map(key, items)) == set(relations)
        for item in items:
            clue, meaning = relations[key(item)]
            assert clue in item["question"]
            assert meaning in item["explanation"]


def test_aliases_and_legacy_paraphrases_cannot_restore_an_old_answer():
    history = ["mum", "dad", "grandpa", "grandma", "son", "aunt", "aunt", "sister", "sister", "uncle"]
    blocked = {"mother", "father", "grandfather", "grandmother", "son", "aunt", "sister", "uncle"}
    provider = MockProvider(json.dumps({"words": sorted(blocked)}))
    items = exercise_workflow(provider, {**PAYLOAD, "avoidAnswers": history})["exercises"]
    assert_review(items)
    assert blocked.isdisjoint(map(key, items))


def test_legacy_answers_block_the_whole_concept_and_only_available_words_reach_the_model():
    payload = {
        **PAYLOAD,
        "avoidQuestions": ["My mother's sister is my ___. She is a female.", "I am my mother's ___."],
        "avoidAnswers": [" AUNT ", "son"],
    }

    class Choose(MockProvider):
        def generate(self, prompt):
            available = prompt.split("<available_words>")[-1].split("</available_words>")[0].split(", ")
            assert "aunt" not in available and "son" not in available
            assert "She is a female." not in prompt
            assert "Learner level: A1" in prompt
            return super().generate(prompt)

    provider = Choose(json.dumps({"words": ["son", "aunt", "uncle", "uncle", [], "niece", "twin", "baby", "wife"]}))
    items = exercise_workflow(provider, payload)["exercises"]
    assert_review(items)
    assert set(map(key, items)) == {"uncle", "niece", "twin", "baby", "wife"}


@pytest.mark.parametrize("error", ["provider", "truncated", "invalid_json", "missing_words"])
def test_unusable_selection_is_reported_without_losing_the_set_or_logging_content(error, caplog, monkeypatch):
    monkeypatch.setattr(sanitized_log.logger, "propagate", True)

    class Unavailable(MockProvider):
        calls = 0

        def generate(self, prompt):
            self.calls += 1
            if error == "provider":
                raise ProviderError("private error")
            return replace(super().generate(prompt), truncated=error == "truncated")

    provider = Unavailable("{}" if error == "missing_words" else "private error")
    assert_review(exercise_workflow(provider, PAYLOAD)["exercises"])
    assert provider.calls == 1
    assert f"chosen=0 filled=5 error={error}" in caplog.text
    assert "private error" not in caplog.text
