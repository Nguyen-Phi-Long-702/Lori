from fastapi import APIRouter, HTTPException

from models.translate import TranslateRequest
from providers.base import ProviderError
from providers.translator import translate

router = APIRouter()


@router.post("/ai/translate")
def translate_text(body: TranslateRequest):
    if body.source_lang == body.target_lang:
        raise HTTPException(status_code=400, detail="Invalid input")
    try:
        return {"translatedText": translate(body.text.strip(), body.source_lang, body.target_lang)}
    except ProviderError:
        raise HTTPException(status_code=502, detail="AI provider error") from None
