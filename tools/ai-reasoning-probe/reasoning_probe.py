"""Do anh huong cua tham so suy luan len do tre va dinh dang tra loi cua model chinh (ke hoach Tuan 19, Ngay 1-2).

Moi bien the x moi prompt chay REPEATS lan, gui dung body cua SelfHostedLlmProvider va them tham so cua bien the.
Cach chay: xem INFRA.md muc 48. Dau ra: bang tren man hinh va results/reasoning-probe-<ngay>-<gio UTC>.md.
"""
import http.client
import json
import os
import statistics
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

from config.model_config import PRIMARY_MODEL, SYSTEM_PROMPT, TEMPERATURE
from context.context_builder import build_image_examples_prompt, build_prompt, build_vocabulary_prompt
from context.dictionary_lookup import lookup_word
from orchestrator.reply_parsing import is_text, parse_json_object
from providers.base import ProviderError
from providers.self_hosted import ACCOUNT_ID_ENV, API_TOKEN_ENV, API_URL, _extract_text

RESULTS_DIR = Path(__file__).resolve().parent / "results"
REPEATS = 2
# Lon hon TIMEOUT_SECONDS (25) cua provider de thay do tre that thay vi bi ngat
TIMEOUT_SECONDS = 90
EXCERPT_CHARS = 400
# V0 la cau hinh dang chay; cac bien the con lai them tham so suy luan vao body
VARIANTS = {
    "V0 hien tai": {},
    "V1 enable_thinking=false": {"chat_template_kwargs": {"enable_thinking": False}},
    "V2 reasoning_effort=low": {"reasoning_effort": "low"},
}
IMAGE_OBJECTS = [
    {"word": "cat", "meaning": "Con mèo."},
    {"word": "bed", "meaning": "Cái giường: cái đồ gỗ cho ngủ."},
]
PROMPTS = {
    "chat": build_prompt("What is the difference between 'much' and 'many'?"),
    "vocabulary": build_vocabulary_prompt("scarce", {"scarce": lookup_word("scarce")}),
    "image": build_image_examples_prompt(IMAGE_OBJECTS),
}


def call(extra: dict, prompt: str, account_id: str, token: str) -> dict:
    body = json.dumps(
        {
            **extra,
            "messages": [
                {"role": "system", "content": SYSTEM_PROMPT},
                {"role": "user", "content": prompt},
            ],
            "max_tokens": PRIMARY_MODEL.max_output_tokens,
            "temperature": TEMPERATURE,
        }
    ).encode("utf-8")
    request = urllib.request.Request(
        API_URL.format(account_id=account_id, model=PRIMARY_MODEL.model_id),
        data=body,
        method="POST",
        headers={
            "Authorization": f"Bearer {token}",
            "Content-Type": "application/json",
            "User-Agent": "lori-reasoning-probe/1.0",
        },
    )
    started = time.perf_counter()
    try:
        with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
            payload = json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        return {"seconds": time.perf_counter() - started, "error": f"HTTP {error.code}: {error.read().decode('utf-8', 'replace')[:200]}"}
    except (OSError, http.client.HTTPException, ValueError) as error:
        return {"seconds": time.perf_counter() - started, "error": type(error).__name__}
    seconds = time.perf_counter() - started
    result = payload.get("result")
    if not payload.get("success") or not isinstance(result, dict):
        return {"seconds": seconds, "error": f"Cloudflare bao loi: {payload.get('errors')}"}
    choice = (result.get("choices") or [{}])[0]
    return {
        "seconds": seconds,
        "tokens": (result.get("usage") or {}).get("completion_tokens"),
        "finish": choice.get("finish_reason"),
        "fields": ",".join(sorted(choice.get("message") or {})),
        "text": _extract_text(result),
    }


def verdict(kind: str, text: str) -> str | None:
    """None neu cau tra loi dung dinh dang ma workflow can, nguoc lai la ly do."""
    if not text:
        return "noi dung rong"
    if kind == "chat":
        return None
    try:
        data = parse_json_object(text)
    except ProviderError:
        return "khong co JSON hop le"
    if kind == "vocabulary":
        words = data.get("words")
        ok = isinstance(words, list) and words and isinstance(words[0], dict) and is_text(words[0].get("explanation"))
        return None if ok else "thieu words[0].explanation"
    examples = data.get("examples")
    if not isinstance(examples, list):
        return "thieu danh sach examples"
    by_word = {
        item["word"].strip().lower(): item
        for item in examples
        if isinstance(item, dict) and isinstance(item.get("word"), str)
    }
    missing = [
        item["word"]
        for item in IMAGE_OBJECTS
        if not all(is_text(by_word.get(item["word"], {}).get(key)) for key in ("example", "exampleVi"))
    ]
    return f"thieu example/exampleVi cho: {', '.join(missing)}" if missing else None


def summarize(rows: list[dict]) -> list[str]:
    lines = ["| Biến thể | Dòng đúng định dạng | Độ trễ trung vị (s) | Độ trễ lớn nhất (s) | Token ra trung vị |", "|---|---|---|---|---|"]
    for name in VARIANTS:
        mine = [row for row in rows if row["variant"] == name]
        answered = [row for row in mine if "error" not in row]
        seconds = [row["seconds"] for row in mine]
        tokens = [row["tokens"] for row in answered if row["tokens"] is not None]
        ok = sum(row["reason"] is None for row in mine)
        median_tokens = f"{statistics.median(tokens):.0f}" if tokens else "-"
        lines.append(f"| {name} | {ok}/{len(mine)} | {statistics.median(seconds):.1f} | {max(seconds):.1f} | {median_tokens} |")
    return lines


def main() -> None:
    account_id, token = os.environ.get(ACCOUNT_ID_ENV), os.environ.get(API_TOKEN_ENV)
    if not (account_id and token):
        sys.exit(f"Thieu bien moi truong {ACCOUNT_ID_ENV} hoac {API_TOKEN_ENV}")
    rows = []
    # Xen ke cac bien the trong tung vong de do tre khong lech theo gio
    for run in range(1, REPEATS + 1):
        for kind, prompt in PROMPTS.items():
            for name, extra in VARIANTS.items():
                outcome = call(extra, prompt, account_id, token)
                reason = outcome["error"] if "error" in outcome else verdict(kind, outcome["text"])
                row = {"kind": kind, "variant": name, "run": run, **outcome, "reason": reason}
                rows.append(row)
                detail = f"ra={row.get('tokens')} finish={row.get('finish')} fields={row.get('fields')}"
                print(f"{kind:10} {name:26} lan {run}: {row['seconds']:5.1f}s {detail} -> {'OK' if reason is None else reason}", flush=True)

    now = datetime.now(timezone.utc)
    lines = [f"# Reasoning probe {now.isoformat(timespec='seconds')}", "", f"Model `{PRIMARY_MODEL.model_id}`, {REPEATS} lần mỗi ô.", ""]
    lines += summarize(rows)
    lines += ["", "| Prompt | Biến thể | Lần | Giây | Token ra | finish_reason | Trường của message | Kết quả |", "|---|---|---|---|---|---|---|---|"]
    for row in rows:
        lines.append(
            f"| {row['kind']} | {row['variant']} | {row['run']} | {row['seconds']:.1f} | {row.get('tokens')} | {row.get('finish')} "
            f"| {row.get('fields')} | {'OK' if row['reason'] is None else row['reason']} |"
        )
    for row in rows:
        if row["reason"] is not None or row["kind"] == "image":
            excerpt = (row.get("text") or "")[:EXCERPT_CHARS]
            lines += ["", f"## {row['kind']} / {row['variant']} / lần {row['run']}", ""] + [f"    {line}" for line in excerpt.splitlines()]
    RESULTS_DIR.mkdir(exist_ok=True)
    path = RESULTS_DIR / f"reasoning-probe-{now:%Y%m%d-%H%M%S}.md"
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n" + "\n".join(summarize(rows)) + f"\n-> {path.name}")


if __name__ == "__main__":
    main()
