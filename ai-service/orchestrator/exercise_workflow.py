import re
from collections import Counter
from dataclasses import dataclass, field

from context.context_builder import EXERCISE_COUNT, EXERCISE_GENDER_PAIRS, build_exercise_prompt
from context.reviewed_vocabulary import REVIEWED_VOCABULARY
from guardrails.sanitized_log import log_exercise_batch
from orchestrator.reply_parsing import is_text, parse_json_object
from orchestrator.vocabulary_review import reviewed_exercises
from providers.base import AiProvider, ProviderError

OPTION_COUNT = 4
MAX_ANSWERS = 3
_BLANK = re.compile(r"_{3,}")
_BRACKET = re.compile(r"\(([^)]*)\)")
_SPOUSE_CLUES = {
    "husband": re.compile(r"my (?:father|dad) is my (?:mother|mom|mum)'s _{3,}[.?!]?"),
    "wife": re.compile(r"my (?:mother|mom|mum) is my (?:father|dad)'s _{3,}[.?!]?"),
}


@dataclass
class _Batch:
    received: int = 0
    exercises: list[dict] = field(default_factory=list)
    rejected: Counter[str] = field(default_factory=Counter)
    error: str | None = None


# Khong qua sanitize_input: payload la du lieu co cau truc do Backend dung, khong co van ban tu do cua hoc vien
def exercise_workflow(provider: AiProvider, payload: dict) -> dict:
    if payload["category"] == "vocabulary":
        bank = REVIEWED_VOCABULARY.get(_key(payload["topic"]))
        if bank:
            return reviewed_exercises(provider, payload, bank)

    earlier = list(payload.get("avoidQuestions") or [])
    seen = {_question_key(question) for question in earlier}
    exercises = []
    missing = EXERCISE_COUNT
    retry_reasons = None
    for attempt in (1, 2):
        prompt = build_exercise_prompt(
            {**payload, "avoidQuestions": earlier}, missing=missing, retry_reasons=retry_reasons
        )
        try:
            reply = provider.generate(prompt)
        except ProviderError:
            log_exercise_batch(attempt, 0, 0, missing, {}, "provider")
            raise
        batch = _Batch(error="truncated") if reply.truncated else _valid_exercises(reply.text, seen)
        exercises.extend(batch.exercises)
        missing = max(0, EXERCISE_COUNT - len(exercises))
        log_exercise_batch(attempt, batch.received, len(batch.exercises), missing, batch.rejected, batch.error)
        if not missing:
            return {"type": "exercise_set", "exercises": exercises[:EXERCISE_COUNT]}
        retry_reasons = [batch.error] if batch.error else list(batch.rejected)
        earlier.extend(item["question"] for item in batch.exercises)
    raise ProviderError("Provider khong tra du so bai tap hop le")


def _valid_exercises(text: str, seen: set[str]) -> _Batch:
    try:
        items = parse_json_object(text).get("exercises")
    except ProviderError:
        return _Batch(error="invalid_json")
    if not isinstance(items, list):
        return _Batch(error="missing_exercises")
    if not items:
        return _Batch(error="empty_exercises")

    batch = _Batch(received=len(items))
    for item in items:
        exercise = _to_exercise(item)
        if isinstance(exercise, str):
            batch.rejected[exercise] += 1
            continue
        key = _question_key(exercise["question"])
        if key in seen:
            batch.rejected["duplicate"] += 1
            continue
        seen.add(key)
        batch.exercises.append(exercise)
    return batch


def _key(text: str) -> str:
    return " ".join(text.lower().split())


def _question_key(text: str) -> str:
    return _BLANK.sub("___", _key(text).replace("’", "'")).rstrip(".!? ")


def _mentions(text: str, phrase: str) -> bool:
    return re.search(rf"\b{re.escape(_key(phrase))}\b", _key(text)) is not None


def _to_exercise(item) -> dict | str:
    if not (isinstance(item, dict) and is_text(item.get("question")) and is_text(item.get("explanation"))):
        return "invalid_item"
    exercise = {
        "type": item.get("type"),
        "question": item["question"].strip(),
        "explanation": item["explanation"].strip(),
    }
    if exercise["type"] == "multiple_choice":
        return _multiple_choice(exercise, item)
    if exercise["type"] == "fill_blank":
        return _fill_blank(exercise, item)
    return "invalid_item"


def _ambiguous_gender(question: str, answer: str, options: set[str] | None = None) -> bool:
    for male, female in EXERCISE_GENDER_PAIRS:
        if answer not in (male, female):
            continue
        if options is not None and (male not in options or female not in options):
            continue
        text = _key(question).replace("’", "'")
        if answer in _SPOUSE_CLUES and _SPOUSE_CLUES[answer].fullmatch(text):
            return False
        # "My sister's baby" va "My sister has a baby" khong cho biet gioi tinh cua em be.
        words = set(re.findall(r"\b[a-z]+(?:'s)?\b(?!\s+(?:has|had)\b)", text))
        if answer == male:
            clues = {"boy", "son", "male", "man", "he", "he's", "him"}
        else:
            clues = {"girl", "daughter", "female", "woman", "she", "she's", "her"}
            # "I call her my ___" dung her lam tan ngu, con "her baby" khong cho biet gioi tinh em be.
            if "her" in words and not re.search(r"\bher(?:[.,!?]|$| (?:as )?my\b)", text):
                clues.remove("her")
        if male == "uncle":
            clues.add("brother" if answer == male else "sister")
        elif male == "grandfather":
            clues.update(("father", "dad") if answer == male else ("mother", "mom", "mum"))
        return words.isdisjoint(clues)
    return False


def _multiple_choice(exercise: dict, item: dict) -> dict | str:
    options = item.get("options")
    index = item.get("answerIndex")
    if not (isinstance(options, list) and len(options) == OPTION_COUNT and all(is_text(option) for option in options)):
        return "invalid_options"
    options = [option.strip() for option in options]
    keys = {_key(option) for option in options}
    if len(keys) != OPTION_COUNT:
        return "invalid_options"
    if not (isinstance(index, int) and not isinstance(index, bool) and 0 <= index < OPTION_COUNT):
        return "invalid_index"
    if _ambiguous_gender(exercise["question"], _key(options[index]), keys):
        return "ambiguous_gender"
    # Loi giai khong nhac den dap an dung la khoa va loi giai lech nhau: bo bai, cac bai con lai van dung duoc
    if not _mentions(exercise["explanation"], options[index]):
        return "answer_mismatch"
    return {**exercise, "options": options, "answerIndex": index}


def _fill_blank(exercise: dict, item: dict) -> dict | str:
    answers = item.get("answers")
    if len(_BLANK.findall(exercise["question"])) != 1 or not isinstance(answers, list):
        return "invalid_blank"
    cleaned = list(dict.fromkeys(answer.strip() for answer in answers if is_text(answer)))[:MAX_ANSWERS]
    if not cleaned:
        return "invalid_blank"
    # Chu trong ngoac co chua dap an la lo dap an (LORI-15): bo bai, cac bai con lai van dung duoc
    if any(_mentions(hint, answer) for hint in _BRACKET.findall(exercise["question"]) for answer in cleaned):
        return "answer_leak"
    if any(_ambiguous_gender(exercise["question"], _key(answer)) for answer in cleaned):
        return "ambiguous_gender"
    return {**exercise, "question": _BLANK.sub("___", exercise["question"]), "answers": cleaned}
