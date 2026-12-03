import http.client
import json
import logging
import os
import urllib.error
import urllib.request

from providers.base import ProviderError
from providers.self_hosted import (
    ACCOUNT_ID_ENV,
    API_TOKEN_ENV,
    API_URL,
    MAX_ERROR_DETAIL,
    TIMEOUT_SECONDS,
)

logger = logging.getLogger(__name__)

MODEL_ID = "@cf/meta/m2m100-1.2b"
# Giá trị Cloudflare nhận cho từng ngôn ngữ (đã gọi thử ở bước kiểm tra định dạng)
LANGUAGES = {"en": "en", "vi": "vi"}


def translate(text: str, source: str, target: str) -> str:
    """Dịch một đoạn văn bản EN <-> VI bằng m2m100 trên Cloudflare Workers AI. Không log nội dung người dùng."""
    account_id = os.environ.get(ACCOUNT_ID_ENV)
    token = os.environ.get(API_TOKEN_ENV)
    if not account_id or not token:
        raise ProviderError(f"Thieu bien moi truong {ACCOUNT_ID_ENV} hoac {API_TOKEN_ENV}")
    body = json.dumps(
        {"text": text, "source_lang": LANGUAGES[source], "target_lang": LANGUAGES[target]}
    ).encode("utf-8")
    request = urllib.request.Request(
        API_URL.format(account_id=account_id, model=MODEL_ID),
        data=body,
        method="POST",
        headers={
            "Authorization": f"Bearer {token}",
            "Content-Type": "application/json",
            "User-Agent": "lori-ai-service/1.0",
        },
    )
    try:
        with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
            payload = json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", "replace")[:MAX_ERROR_DETAIL]
        logger.error("Cloudflare dich thuat tra HTTP %s", error.code)
        raise ProviderError(f"Cloudflare HTTP {error.code}: {detail}") from error
    except (OSError, http.client.HTTPException, ValueError) as error:
        logger.error("Goi Cloudflare dich thuat that bai: %s", type(error).__name__)
        raise ProviderError(f"Khong goi duoc Cloudflare: {type(error).__name__}") from error
    result = payload.get("result")
    translated = result.get("translated_text") if isinstance(result, dict) else None
    if not payload.get("success") or not isinstance(translated, str) or not translated.strip():
        raise ProviderError("Cloudflare khong tra ban dich")
    return translated.strip()
