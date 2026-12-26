import re
from itertools import zip_longest
from random import sample

from context.context_builder import EXERCISE_COUNT, build_vocabulary_selection_prompt
from context.reviewed_vocabulary import VocabularyItem
from guardrails.sanitized_log import log_exercise_selection
from orchestrator.reply_parsing import parse_json_object
from providers.base import AiProvider, ProviderError

HISTORY_SIZE = 30
CHOICE_COUNT = 3
_LETTER_HINT = re.compile(r" \(\d+ letters(?:, \d+ hyphens)?\)")
_REDUNDANT_CLUE = re.compile(r"\s+(?:he is a male|she is a female)[.!?]*$")
_ALIASES = {
    "mum": "mother", "mom": "mother", "dad": "father", "grandma": "grandmother",
    "grandpa": "grandfather", "parent": "parents", "grandparents": "grandparent",
    "twins": "twin", "child": "children",
}


def _question_key(question: str) -> str:
    text = " ".join(question.lower().replace("’", "'").split())
    text = _REDUNDANT_CLUE.sub("", text)
    return re.sub(r"_{3,}", "___", _LETTER_HINT.sub("", text)).rstrip(".?! ")


def _available_words(bank: dict[str, VocabularyItem], payload: dict) -> list[str]:
    by_question = {_question_key(item.question): word for word, item in bank.items()}
    questions = (payload.get("avoidQuestions") or [])[:HISTORY_SIZE]
    answers = (payload.get("avoidAnswers") or [])[:HISTORY_SIZE]
    used = set()
    for question, answer in zip_longest(questions, answers, fillvalue=""):
        key = " ".join(answer.lower().split())
        used.add(by_question.get(_question_key(question), _ALIASES.get(key, key)))
    return [word for word in bank if word not in used]


def _preferences(provider: AiProvider, payload: dict, available: list[str]) -> tuple[list[str], str | None]:
    try:
        reply = provider.generate(build_vocabulary_selection_prompt(payload, available))
    except ProviderError:
        return [], "provider"
    if reply.truncated:
        return [], "truncated"
    try:
        words = parse_json_object(reply.text).get("words")
    except ProviderError:
        return [], "invalid_json"
    if not isinstance(words, list):
        return [], "missing_words"
    valid = (word.strip().lower() for word in words if isinstance(word, str))
    return list(dict.fromkeys(word for word in valid if word in available)), None


def _render(word: str, item: VocabularyItem, index: int | None) -> dict:
    if index is None:
        hint = f"{sum(c.isalpha() for c in word)} letters"
        if "-" in word:
            hint += f", {word.count('-')} hyphens"
        question = item.question.replace("___", f"___ ({hint})")
        return {"type": "fill_blank", "question": question, "answers": [word], "explanation": item.explanation}
    options = sample(item.alternatives, len(item.alternatives))
    options.insert(index, word)
    return {
        "type": "multiple_choice", "question": item.question, "options": options,
        "answerIndex": index, "explanation": item.explanation,
    }


def reviewed_exercises(provider: AiProvider, payload: dict, bank: dict[str, VocabularyItem]) -> dict:
    available = _available_words(bank, payload)
    preferred, error = _preferences(provider, payload, available)
    choices = []
    blanks = []
    for word in dict.fromkeys(preferred + available):
        if not bank[word].choice_only and len(blanks) < EXERCISE_COUNT - CHOICE_COUNT:
            blanks.append(word)
        elif len(choices) < CHOICE_COUNT:
            choices.append(word)
        if len(choices) + len(blanks) == EXERCISE_COUNT:
            break
    if len(choices) + len(blanks) != EXERCISE_COUNT:
        raise ProviderError("Khong du bai tap da kiem tra")
    chosen = len(set(preferred).intersection(choices + blanks))
    log_exercise_selection(len(available), chosen, EXERCISE_COUNT - chosen, error)
    positions = sample(range(4), CHOICE_COUNT)
    items = [_render(word, bank[word], index) for word, index in zip(choices, positions)]
    items.extend(_render(word, bank[word], None) for word in blanks)
    return {"type": "exercise_set", "exercises": sample(items, EXERCISE_COUNT)}
