import re
from itertools import zip_longest
from random import sample

from context.context_builder import EXERCISE_COUNT, EXERCISE_GENDER_PAIRS, build_vocabulary_selection_prompt
from context.dictionary_lookup import vocabulary_words
from context.reviewed_vocabulary import VocabularyItem
from guardrails.sanitized_log import log_exercise_selection
from orchestrator.reply_parsing import parse_json_object
from providers.base import AiProvider, ProviderError

HISTORY_SIZE = 30
CHOICE_COUNT = 3
_LETTER_HINT = re.compile(r" \(\d+ letters(?:, \d+ hyphens)?\)")
_REDUNDANT_CLUE = re.compile(r"\s+(?:he is a male|she is a female)[.!?]*$")
_GENDERED_WORDS = {word for pair in EXERCISE_GENDER_PAIRS for word in pair}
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


def _topic_words(topic: str) -> dict[str, str]:
    words = {}
    seen = set()
    for term, meaning in vocabulary_words(topic):
        word = " ".join(term.split(" / ")[0].split())
        key = word.lower()
        if key in seen or key in _GENDERED_WORDS or len(word) > 32 or not re.fullmatch(r"[a-z]+(?:[ -][a-z]+)*", key):
            continue
        meaning = meaning.strip()
        if not meaning or re.search(rf"\b{re.escape(key)}\b", meaning.lower()):
            continue
        seen.add(key)
        words[word] = meaning
    return words


def _meanings(meaning: str) -> set[str]:
    return {part.strip() for part in re.split(r"[,;/]", meaning.lower()) if part.strip()}


def _word_question(word: str, meaning: str, alternatives: list[str] | None) -> dict:
    explanation = f"“{word}” có nghĩa là “{meaning}”."
    if alternatives is None:
        hint = re.sub(r"([a-z])[a-z]", r"\1·", word, flags=re.IGNORECASE)
        return {
            "type": "fill_blank", "question": f"Điền từ hoặc cụm từ tiếng Anh có nghĩa là “{meaning}”. ___ ({hint})",
            "answers": [word], "explanation": explanation,
        }
    options = sample([word, *alternatives], 4)
    return {
        "type": "multiple_choice", "question": f"Từ nào có nghĩa là “{meaning}”?",
        "options": options, "answerIndex": options.index(word), "explanation": explanation,
    }


def supplement_vocabulary(payload: dict, exercises: list[dict], *, final: bool) -> list[dict]:
    words = _topic_words(payload["topic"])
    history = payload.get("avoidAnswers", [])[:HISTORY_SIZE]
    recent = {}
    for index, answer in enumerate(history):
        recent.setdefault(" ".join(answer.lower().split()), index)
    selected = set()
    for item in exercises:
        answers = item["answers"] if "answers" in item else [item["options"][item["answerIndex"]]]
        selected.update(" ".join(answer.lower().split()) for answer in answers)
    meanings = {word: _meanings(meaning) for word, meaning in words.items()}
    used = set()
    for word in words:
        if word.lower() in selected:
            used.update(meanings[word])
    earlier = {question.lower() for question in payload.get("avoidQuestions", [])}
    choices = sum(item["type"] == "multiple_choice" for item in exercises)
    candidates = sample(list(words), len(words))
    # Chi on lai tu cu khi chu de nho da can tu moi sau luot thu cuoi. Khong lap bo vua hoc.
    candidates.sort(key=lambda word: recent.get(word.lower(), len(history)), reverse=True)
    extra = []
    for word in candidates:
        key = word.lower()
        if key in selected or (key in recent and (not final or recent[key] < EXERCISE_COUNT)):
            continue
        meaning = words[word]
        if meanings[word] & used:
            continue
        alternatives = None
        if choices < CHOICE_COUNT:
            other = [other for other in words if meanings[word].isdisjoint(meanings[other])]
            if len(other) < 3:
                continue
            alternatives = sample(other, 3)
        item = _word_question(word, meaning, alternatives)
        if item["question"].lower() in earlier and key not in recent:
            continue
        used.update(meanings[word])
        extra.append(item)
        if alternatives:
            choices += 1
        if len(extra) + len(exercises) == EXERCISE_COUNT:
            log_exercise_selection(len(words), len(exercises), len(extra), None)
            return extra
    return []
