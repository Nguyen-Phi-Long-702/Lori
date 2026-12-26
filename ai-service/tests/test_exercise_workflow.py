import json
import sqlite3
from contextlib import closing
from dataclasses import replace

import pytest

from context.context_builder import EXERCISE_COUNT, EXERCISE_TASK, build_exercise_prompt
from context.dictionary_lookup import DB_PATH, vocabulary_words
from guardrails import sanitized_log
from orchestrator.exercise_workflow import _question_key, _valid_exercises, exercise_workflow
from providers.base import ProviderError
from providers.mock import MockProvider

PAYLOAD = {"category": "grammar", "topic": "Present Perfect", "level": "B1", "avoidQuestions": []}
MC = {
    "type": "multiple_choice",
    "question": "She ___ lived here since 2020.",
    "options": ["has", "have", "is", "was"],
    "answerIndex": 0,
    "explanation": "Use has with she.",
}
FB = {
    "type": "fill_blank",
    "question": "I ______ (never / be) to Japan.",
    "answers": ["have never been", "have never been "],
    "explanation": "Present Perfect with never.",
}


class SpyProvider(MockProvider):
    def __init__(self, reply):
        super().__init__(reply)
        self.prompts = []

    def generate(self, prompt):
        self.prompts.append(prompt)
        return super().generate(prompt)


class TwoBatches(SpyProvider):
    def __init__(self, first, second, *, truncated=False):
        super().__init__(first)
        self.second = json.dumps({"exercises": second})
        self.truncated = truncated

    def generate(self, prompt):
        if self.prompts:
            self._reply = self.second
        reply = super().generate(prompt)
        return replace(reply, truncated=self.truncated and len(self.prompts) == 1)


def filter_exercises(exercises, payload=PAYLOAD):
    reply = exercises if isinstance(exercises, str) else json.dumps({"exercises": exercises})
    return _valid_exercises(reply, {_question_key(q) for q in payload["avoidQuestions"]}).exercises


def test_valid_exercises_are_returned_with_fixed_keys():
    result = filter_exercises([MC, FB])
    assert result[0] == MC
    assert result[1] == {
        "type": "fill_blank",
        "question": "I ___ (never / be) to Japan.",
        "answers": ["have never been"],
        "explanation": "Present Perfect with never.",
    }


def test_json_wrapped_in_markdown_fence_is_accepted():
    assert len(filter_exercises("```json\n" + json.dumps({"exercises": [MC]}) + "\n```")) == 1


@pytest.mark.parametrize("question", [
    "She is my father's brother. She is a female.",
    "He is my mother's son. He is a male.",
    "My mother's sister is my ___. She is a female.",
    "My parents have a daughter. I am their ___.",
    "My mother's sister is my ___ (aunt).",
    "An ___ is a ___ of mine.",
])
def test_vocabulary_rejects_statements_redundant_clues_and_revealed_answers(question):
    word = "daughter" if "daughter" in question else "aunt"
    item = {**MC, "question": question, "options": [word, "cousin", "niece", "mother"], "explanation": word}
    batch = _valid_exercises(json.dumps({"exercises": [item]}), set(), used_answers=set())
    assert not batch.exercises


def test_vocabulary_rejects_unrelated_explanation_and_paraphrases_with_the_same_key():
    first = {**FB, "question": "A bird uses its ___ to fly.", "answers": ["wings"], "explanation": "Wings là đôi cánh."}
    second = {**first, "question": "Birds flap their ___ to fly.", "answers": ["WINGS"]}
    stale = {**MC, "question": "What do birds use to fly?", "options": ["wings", "legs", "tails", "beaks"],
             "explanation": "Wings là đôi cánh."}
    unrelated = {**first, "question": "A cat has four ___.", "answers": ["legs"]}
    used = set()
    batch = _valid_exercises(json.dumps({"exercises": [first, second, unrelated]}), set(), used_answers=used)
    assert batch.exercises == [first]
    assert batch.rejected == {"repeated_answer": 1, "answer_mismatch": 1}
    assert not _valid_exercises(json.dumps({"exercises": [stale]}), set(), used_answers=used).exercises
    assert filter_exercises([stale]) == [stale]


@pytest.mark.parametrize(
    "bad",
    [
        "not a dict",
        {**MC, "type": "essay"},
        {**MC, "question": " "},
        {**MC, "explanation": None},
        {**MC, "options": ["has", "have", "is"]},
        {**MC, "options": ["has", "Has ", "is", "was"]},
        {**MC, "options": ["has", "have", "is", 4]},
        {**MC, "answerIndex": 4},
        {**MC, "answerIndex": -1},
        {**MC, "answerIndex": True},
        {**MC, "answerIndex": "0"},
        {**FB, "question": "I have never been to Japan."},
        {**FB, "question": "I ___ never ___ to Japan."},
        {**FB, "answers": []},
        {**FB, "answers": "have never been"},
        {**FB, "answers": [" ", 3]},
        {**FB, "question": "My mother's mother is my ___ (grandmother).", "answers": ["Grandmother"]},
        {**FB, "question": "I ___ (answer: have never been) to Japan."},
        {**MC, "answerIndex": 1},
    ],
)
def test_malformed_exercise_is_dropped_and_the_others_are_kept(bad):
    assert filter_exercises([bad, MC]) == [MC]


def test_gender_in_the_explanation_cannot_resolve_an_ambiguous_question():
    ambiguous = {
        **MC,
        "question": "My sister has a small baby. The baby is my ___.",
        "options": ["nephew", "cousin", "niece", "aunt"],
        "answerIndex": 2,
        "explanation": "My sister's daughter is my niece.",
    }
    valid = {**ambiguous, "question": "My sister has a baby girl. The baby is my ___."}
    wrong_key = {**ambiguous, "question": "My sister has a baby boy. The baby is my ___."}
    assert filter_exercises([ambiguous, wrong_key, valid]) == [valid]
    assert not filter_exercises([ambiguous])


@pytest.mark.parametrize("first, second, question", [
    ("Nephew", " NIECE ", "My brother’s child is my ___."),
    ("uncle", "aunt", "My father's sibling is my ___."),
    ("brother", "sister", "My parents have another kid. That kid is my ___."),
    ("husband", "wife", "My spouse is my ___."),
    ("son", "daughter", "This child is my ___."),
    ("grandfather", "grandmother", "My mother's parent is my ___."),
    ("boy", "girl", "My cousin is a ___."),
    ("man", "woman", "The relative in the picture is a ___."),
])
def test_neutral_question_is_dropped_only_when_the_answer_has_a_matching_alternative(first, second, question):
    item = {**MC, "question": question, "options": [first, second, "friend", "neighbor"],
            "explanation": f"The answer is {first}."}
    other = {**item, "options": [first, "teacher", "friend", "neighbor"]}
    assert filter_exercises([item, other]) == [other]


@pytest.mark.parametrize("answer, alternative, question", [
    ("nephew", "niece", "My sister's son is my ___."),
    ("niece", "nephew", "My brother has a DAUGHTER. She is my ___."),
    ("niece", "nephew", "My sister has a baby. She's my ___."),
    ("niece", "nephew", "My sister has a child. I call her my ___."),
    ("niece", "nephew", "My brother has a baby. I met her. The baby is my ___."),
    ("wife", "husband", "My mother is my father's ___."),
    ("husband", "wife", "My father is my mother's ___."),
    ("wife", "husband", "My mum is my dad’s ___."),
    ("husband", "wife", "My dad is my mom's ___."),
    ("uncle", "aunt", "My mother's brother is my ___."),
    ("grandmother", "grandfather", "My father's mother is my ___."),
    ("sister", "brother", "My female sibling is my ___."),
    ("boy", "girl", "A young male child is a ___."),
])
def test_gender_clue_for_the_target_person_is_accepted(answer, alternative, question):
    item = {**MC, "question": question, "options": [answer, alternative, "friend", "neighbor"],
            "explanation": f"The answer is {answer}."}
    assert filter_exercises([item]) == [item]


@pytest.mark.parametrize("answer, alternative, question", [
    ("niece", "nephew", "My sister has a child. Her baby is my ___."),
    ("wife", "husband", "My mother is my ___."),
    ("husband", "wife", "My father is my ___."),
    ("husband", "wife", "My mother is my father's ___."),
    ("wife", "husband", "My father is my mother's ___."),
    ("wife", "husband", "My mother is my dad's best friend. My spouse is my ___."),
])
def test_gender_of_another_person_does_not_resolve_the_answer(answer, alternative, question):
    item = {**MC, "question": question, "options": [answer, alternative, "friend", "neighbor"],
            "explanation": f"The answer is {answer}."}
    assert filter_exercises([item, MC]) == [MC]


def test_all_malformed_is_a_provider_error():
    with pytest.raises(ProviderError):
        exercise_workflow(MockProvider(json.dumps({"exercises": [{**MC, "answerIndex": 9}]})), PAYLOAD)


@pytest.mark.parametrize("reply", ["not json", "[1]", json.dumps({}), json.dumps({"exercises": "none"})])
def test_unusable_reply_is_a_provider_error(reply):
    with pytest.raises(ProviderError):
        exercise_workflow(MockProvider(reply), PAYLOAD)


def test_answers_are_capped_at_three_and_deduplicated():
    result = filter_exercises([{**FB, "answers": ["a", "a", "b", "c", "d"]}])
    assert result[0]["answers"] == ["a", "b", "c"]


def test_duplicate_question_inside_the_reply_is_dropped():
    assert len(filter_exercises([MC, {**MC, "question": "SHE ___  lived here since 2020."}])) == 1


def test_question_already_done_is_dropped():
    payload = {**PAYLOAD, "avoidQuestions": ["she ___ lived here since 2020."]}
    assert filter_exercises([MC, FB], payload)[0]["type"] == "fill_blank"


def test_same_question_with_other_apostrophes_punctuation_or_blank_width_is_not_new():
    past = {**PAYLOAD, "avoidQuestions": ["My mother's father is my ___."]}
    repeated = {**FB, "question": "My mother’s father is my ___", "answers": ["grandfather"]}
    first = {**MC, "question": "She ______ lived here since 2020!"}
    assert filter_exercises([repeated, first, MC], past) == [first]


@pytest.mark.parametrize("answer, vague, clear", [
    ("niece", "My sister has a baby. The baby is my ___.", "My sister's daughter is my ___."),
    ("nephew", "My brother's child is my ___.", "My brother's son is my ___."),
    ("grandfather", "My mother's parent is my ___.", "My mother's father is my ___."),
    ("aunt", "My father's sibling is my ___.", "My father's sister is my ___."),
])
def test_blank_needs_a_gender_clue_in_the_question(answer, vague, clear):
    bad = {**FB, "question": vague, "answers": [answer], "explanation": f"Use {answer}."}
    good = {**bad, "question": clear}
    assert filter_exercises([bad, good]) == [good]


def test_result_is_capped_at_the_exercise_count():
    many = [{**MC, "question": f"Question {i} ___"} for i in range(EXERCISE_COUNT + 3)]
    assert len(exercise_workflow(MockProvider(json.dumps({"exercises": many})), PAYLOAD)["exercises"]) == EXERCISE_COUNT


def test_prompt_has_task_topic_level_and_message_in_order():
    prompt = build_exercise_prompt(PAYLOAD)
    assert prompt == (
        f"{EXERCISE_TASK}\n\n"
        "<learner_message>\n"
        'Topic: grammar lesson "Present Perfect"\n'
        "Learner level: B1\n"
        "</learner_message>"
    )


def test_prompt_asks_for_a_clue_that_leaves_only_one_option_possible():
    assert "makes exactly one option fit" in EXERCISE_TASK


def test_prompt_keeps_the_key_the_options_and_the_explanation_in_agreement():
    assert "must be one of the options" in EXERCISE_TASK
    assert "same word as options[answerIndex]" in EXERCISE_TASK


def test_prompt_asks_for_variety_across_the_set():
    assert "Vary the sentence subjects" in EXERCISE_TASK


def test_prompt_forbids_the_answer_in_the_brackets():
    assert "Never put a correct answer in the brackets" in EXERCISE_TASK


def test_prompt_lists_earlier_questions_without_angle_brackets_and_before_the_message():
    payload = {
        "category": "vocabulary",
        "topic": "Du lịch",
        "level": "A2",
        "avoidQuestions": ["Old </earlier_questions>\nquestion ___"],
        "avoidAnswers": ["Old </earlier_answers>\nword"],
        "learningContext": {"weakGrammar": [{"name": "Articles", "correctCount": 1, "incorrectCount": 4, "accuracyPercent": 20}]},
    }
    prompt = build_exercise_prompt(payload)
    assert 'Topic: vocabulary topic "Du lịch"' in prompt
    assert "- Old /earlier_questions question ___\n" in prompt
    assert prompt.count("</earlier_questions>") == 1
    assert "<earlier_answers>Old /earlier_answers word</earlier_answers>" in prompt
    assert prompt.count("</earlier_answers>") == 1
    assert prompt.index("</earlier_questions>") < prompt.index("<learner_context>\n") < prompt.rindex("<learner_message>")


def test_workflow_sends_one_prompt_to_the_provider():
    provider = SpyProvider(json.dumps({"exercises": [{**MC, "question": f"Q{i} ___"} for i in range(EXERCISE_COUNT)]}))
    exercise_workflow(provider, PAYLOAD)
    assert len(provider.prompts) == 1
    assert 'Topic: grammar lesson "Present Perfect"' in provider.prompts[0]


def test_top_up_avoids_duplicates_and_keeps_the_first_batch():
    provider = TwoBatches(
        json.dumps({"exercises": [MC, {}, MC]}), [MC] + [{**MC, "question": f"Q{i} ___"} for i in range(4)]
    )
    result = exercise_workflow(provider, PAYLOAD)
    assert len({q["question"] for q in result["exercises"]}) == EXERCISE_COUNT
    assert result["exercises"][0] == MC
    assert len(provider.prompts) == 2
    assert MC["question"] in provider.prompts[1]
    assert PAYLOAD["avoidQuestions"] == []


FIVE = [{**MC, "question": f"{name} ___ lived here since 2020."} for name in ("Mai", "An", "Tom", "Jo", "Kim")]


@pytest.mark.parametrize("kept", range(EXERCISE_COUNT))
def test_top_up_knows_shortfall_even_when_all_candidates_are_duplicates(kept):
    payload = {**PAYLOAD, "avoidQuestions": [MC["question"]]}
    first = FIVE[:kept] + [MC] * (EXERCISE_COUNT - kept)
    provider = TwoBatches(json.dumps({"exercises": first}), FIVE[kept:])
    assert exercise_workflow(provider, payload)["exercises"] == FIVE
    initial, retry = provider.prompts
    assert initial != retry
    assert f"Still needed: {EXERCISE_COUNT - kept}" in retry
    assert f"Write exactly {min(EXERCISE_COUNT, EXERCISE_COUNT - kept + 2)} practice exercises" in retry
    assert "Repeated questions" in retry
    assert MC["question"] in retry
    assert all(item["question"] in retry for item in FIVE[:kept])
    assert payload["avoidQuestions"] == [MC["question"]]


def test_short_first_batch_with_no_rejections_still_gets_a_new_prompt():
    provider = TwoBatches(json.dumps({"exercises": FIVE[:4]}), [FIVE[3], FIVE[4], MC])
    assert exercise_workflow(provider, PAYLOAD)["exercises"] == FIVE
    assert "Still needed: 1" in provider.prompts[1]
    assert "Write exactly 5" not in provider.prompts[1]


def test_retry_uses_rejection_reasons_but_never_copies_rejected_text():
    first = [
        {**MC, "answerIndex": 1, "question": "private question"},
        {**FB, "question": "I ___ (have never been) to Japan."},
        {**MC, "question": "My sibling has a baby. The baby is my ___.",
         "options": ["niece", "nephew", "girl", "boy"], "explanation": "niece"},
    ]
    provider = TwoBatches(json.dumps({"exercises": first}), FIVE)
    assert exercise_workflow(provider, PAYLOAD)["exercises"] == FIVE
    initial, retry = provider.prompts
    assert "private question" not in retry
    assert "incorrect key" in retry and "revealed" in retry and "unclear gender" in retry
    assert "incorrect key" not in initial


@pytest.mark.parametrize("text, truncated, reason", [
    ("broken", False, "invalid_json"),
    ('{"exercises": {}}', False, "missing_exercises"),
    ('{"exercises": []}', False, "empty_exercises"),
    ('{"exercises": [', True, "truncated"),
])
def test_retry_repairs_bad_model_output_once(text, truncated, reason, batch_logs):
    provider = TwoBatches(text, FIVE, truncated=truncated)
    assert exercise_workflow(provider, PAYLOAD)["exercises"] == FIVE
    initial, retry = provider.prompts
    assert initial != retry and "complete JSON" in retry
    assert f"error={reason}" in batch_logs.messages[0]
    assert "accepted=5 missing=0" in batch_logs.messages[1]


def test_incomplete_set_is_rejected_after_one_top_up():
    provider = SpyProvider(json.dumps({"exercises": [MC, FB]}))
    with pytest.raises(ProviderError):
        exercise_workflow(provider, PAYLOAD)
    assert len(provider.prompts) == 2


@pytest.fixture
def batch_logs(monkeypatch, caplog):
    monkeypatch.setattr(sanitized_log.logger, "propagate", True)
    return caplog


def test_batch_log_counts_rejections_without_question_text(batch_logs):
    items = [
        MC, MC, {}, {**MC, "answerIndex": 9}, {**MC, "answerIndex": 1},
        {**MC, "options": ["one"]},
        {**MC, "question": "My sibling has a baby. The baby is my ___.",
         "options": ["niece", "nephew", "girl", "boy"], "explanation": "niece"},
        {**FB, "answers": []}, {**FB, "question": "I ___ (have never been) to Japan."},
    ]
    with pytest.raises(ProviderError):
        exercise_workflow(MockProvider(json.dumps({"exercises": items})), PAYLOAD)
    first, second = batch_logs.messages
    assert "exercise_batch attempt=1 received=9 accepted=1 missing=4" in first
    for reason in ("duplicate", "invalid_item", "invalid_index", "answer_mismatch", "invalid_options",
                   "ambiguous_gender", "invalid_blank", "answer_leak"):
        assert f"{reason}=1" in first
    assert "attempt=2 received=9 accepted=0 missing=4" in second
    assert "duplicate=2" in second
    assert "Japan" not in batch_logs.text
    assert "niece" not in batch_logs.text


@pytest.mark.parametrize("text, reason", [("private text", "invalid_json"), ("{}", "missing_exercises")])
def test_bad_reply_has_specific_log_without_raw_content(text, reason, batch_logs):
    with pytest.raises(ProviderError):
        exercise_workflow(MockProvider(text), PAYLOAD)
    assert f"error={reason}" in batch_logs.messages[0]
    assert "private text" not in batch_logs.text


def test_failed_provider_is_logged_separately_and_not_retried(batch_logs):
    class Failing(MockProvider):
        def generate(self, prompt):
            raise ProviderError("private error")

    with pytest.raises(ProviderError, match="private error"):
        exercise_workflow(Failing(), PAYLOAD)
    assert len(batch_logs.messages) == 1
    assert "error=provider" in batch_logs.messages[0]
    assert "private error" not in batch_logs.text


TRAVEL = {"category": "vocabulary", "topic": "Du lịch", "level": "A1"}


def _answer(item):
    return (item["answers"][0] if "answers" in item else item["options"][item["answerIndex"]]).lower()


def test_packaged_words_fill_failed_batches_without_repeating_the_last_set_in_any_other_topic():
    class Failing(MockProvider):
        def generate(self, prompt):
            raise ProviderError("unavailable")

    with closing(sqlite3.connect(f"{DB_PATH.as_uri()}?mode=ro&immutable=1", uri=True)) as db:
        topics = [row[0] for row in db.execute("SELECT name_vi FROM topics WHERE name_vi != 'Gia đình'")]
    assert topics
    for topic in topics:
        originals = {(" ".join(word.split(" / ")[0].lower().split()), meaning.strip())
                     for word, meaning in vocabulary_words(topic)}
        history = []
        for _ in range(3):
            payload = {**TRAVEL, "topic": topic, "avoidQuestions": [q["question"] for q in history],
                       "avoidAnswers": list(map(_answer, history))}
            result = exercise_workflow(Failing(), payload)["exercises"]
            assert len(result) == len({_answer(item) for item in result}) == 5, topic
            assert set(map(_answer, result)).isdisjoint(map(_answer, history[:5])), topic
            assert sum(item["type"] == "multiple_choice" for item in result) == 3
            assert filter_exercises(result) == result
            for item in result:
                meaning = item["question"].split("“")[1].split("”")[0]
                assert (_answer(item), meaning) in originals
                assert meaning in item["explanation"]
                assert _answer(item) in item["explanation"].lower()
            history = result + history


def test_vocabulary_preserves_the_mix_and_avoids_previous_words_across_formats():
    quizzes = [
        {**MC, "question": f"Question {i} ___", "options": [word, "hotel", "guide", "hostel"],
         "explanation": word}
        for i, word in enumerate(["airport", "ticket", "passport", "travel", "visa", "flight"])
    ]
    provider = SpyProvider(json.dumps({"exercises": quizzes}))
    history = [_answer(quizzes[0]).upper(), _answer(quizzes[1])]
    payload = {**TRAVEL, "avoidAnswers": history}
    items = exercise_workflow(provider, payload)["exercises"]
    assert len(provider.prompts) == 1
    assert items[:3] == quizzes[2:5]
    assert len(items) == 5 and all(item["type"] == "fill_blank" for item in items[3:])
    assert {_answer(item) for item in items}.isdisjoint(map(_answer, quizzes[:2]))


def test_short_topic_retries_before_reviewing_the_oldest_words_only():
    topic = "Trạng thái hư hỏng của đồ vật"
    history = [word.split(" / ")[0].lower() for word, _ in vocabulary_words(topic)]
    assert len(history) == 10
    fresh = {**FB, "question": "The vase fell and is now ___.", "answers": ["broken"], "explanation": "Broken là bị vỡ."}
    provider = TwoBatches("{}", [fresh])
    items = exercise_workflow(provider, {**TRAVEL, "topic": topic, "avoidAnswers": history})["exercises"]
    assert len(provider.prompts) == 2
    assert items[0] == fresh
    assert set(map(_answer, items[1:])) == set(history[-4:])


def test_unknown_topic_never_uses_unrelated_words_or_returns_an_incomplete_set():
    provider = SpyProvider("{}")
    with pytest.raises(ProviderError):
        exercise_workflow(provider, {**TRAVEL, "topic": "No such topic"})
    assert len(provider.prompts) == 2
