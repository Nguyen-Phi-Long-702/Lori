import re

from context.context_builder import EXERCISE_COUNT, EXERCISE_GENDER_PAIRS, build_exercise_prompt
from orchestrator.reply_parsing import is_text, parse_json_object
from providers.base import AiProvider, ProviderError

OPTION_COUNT = 4
MAX_ANSWERS = 3
_BLANK = re.compile(r"_{3,}")
_BRACKET = re.compile(r"\(([^)]*)\)")
_SPOUSE_CLUES = {
    "husband": re.compile(r"my (?:father|dad) is my (?:mother|mom|mum)'s _{3,}[.?!]?"),
    "wife": re.compile(r"my (?:mother|mom|mum) is my (?:father|dad)'s _{3,}[.?!]?"),
}


# Khong qua sanitize_input: payload la du lieu co cau truc do Backend dung, khong co van ban tu do cua hoc vien
def exercise_workflow(provider: AiProvider, payload: dict) -> dict:
    earlier = list(payload.get("avoidQuestions") or [])
    seen = {_key(question) for question in earlier}
    exercises = []
    for _ in range(2):
        reply = provider.generate(build_exercise_prompt({**payload, "avoidQuestions": earlier}))
        batch = _valid_exercises(reply.text, seen)
        exercises.extend(batch)
        if len(exercises) >= EXERCISE_COUNT:
            return {"type": "exercise_set", "exercises": exercises[:EXERCISE_COUNT]}
        earlier.extend(item["question"] for item in batch)
    raise ProviderError("Provider khong tra du so bai tap hop le")


def _valid_exercises(text: str, seen: set[str]) -> list[dict]:
    items = parse_json_object(text).get("exercises")
    if not isinstance(items, list):
        raise ProviderError("JSON cua provider thieu danh sach exercises")

    exercises = []
    for item in items:
        exercise = _to_exercise(item)
        if exercise is None or _key(exercise["question"]) in seen:
            continue
        seen.add(_key(exercise["question"]))
        exercises.append(exercise)
    return exercises


def _key(text: str) -> str:
    return " ".join(text.lower().split())


def _mentions(text: str, phrase: str) -> bool:
    return re.search(rf"\b{re.escape(_key(phrase))}\b", _key(text)) is not None


def _to_exercise(item) -> dict | None:
    if not (isinstance(item, dict) and is_text(item.get("question")) and is_text(item.get("explanation"))):
        return None
    exercise = {
        "type": item.get("type"),
        "question": item["question"].strip(),
        "explanation": item["explanation"].strip(),
    }
    if exercise["type"] == "multiple_choice":
        return _multiple_choice(exercise, item)
    if exercise["type"] == "fill_blank":
        return _fill_blank(exercise, item)
    return None


def _ambiguous_gender(question: str, answer: str, options: set[str]) -> bool:
    for male, female in EXERCISE_GENDER_PAIRS:
        if answer not in (male, female) or male not in options or female not in options:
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


def _multiple_choice(exercise: dict, item: dict) -> dict | None:
    options = item.get("options")
    index = item.get("answerIndex")
    if not (isinstance(options, list) and len(options) == OPTION_COUNT and all(is_text(option) for option in options)):
        return None
    options = [option.strip() for option in options]
    keys = {_key(option) for option in options}
    if len(keys) != OPTION_COUNT:
        return None
    if not (isinstance(index, int) and not isinstance(index, bool) and 0 <= index < OPTION_COUNT):
        return None
    if _ambiguous_gender(exercise["question"], _key(options[index]), keys):
        return None
    # Loi giai khong nhac den dap an dung la khoa va loi giai lech nhau: bo bai, cac bai con lai van dung duoc
    if not _mentions(exercise["explanation"], options[index]):
        return None
    return {**exercise, "options": options, "answerIndex": index}


def _fill_blank(exercise: dict, item: dict) -> dict | None:
    answers = item.get("answers")
    if len(_BLANK.findall(exercise["question"])) != 1 or not isinstance(answers, list):
        return None
    cleaned = list(dict.fromkeys(answer.strip() for answer in answers if is_text(answer)))[:MAX_ANSWERS]
    if not cleaned:
        return None
    # Chu trong ngoac co chua dap an la lo dap an (LORI-15): bo bai, cac bai con lai van dung duoc
    if any(_mentions(hint, answer) for hint in _BRACKET.findall(exercise["question"]) for answer in cleaned):
        return None
    return {**exercise, "question": _BLANK.sub("___", exercise["question"]), "answers": cleaned}