from fastapi import APIRouter, HTTPException, Request

from guardrails.ai_input_sanitizer import InvalidInputError
from models.translate import TranslateRequest
from orchestrator.ai_orchestrator import TaskType
from providers.base import ProviderError

router = APIRouter()


@router.post("/ai/translate")
def translate_text(body: TranslateRequest, request: Request):
    if body.source_lang == body.target_lang:
        raise HTTPException(status_code=400, detail="Invalid input")
    payload = {"text": body.text, "sourceLang": body.source_lang, "targetLang": body.target_lang}
    try:
        result = request.app.state.orchestrator.handle(TaskType.TRANSLATE.value, payload)
    except InvalidInputError:
        raise HTTPException(status_code=400, detail="Invalid input") from None
    except ProviderError:
        raise HTTPException(status_code=502, detail="AI provider error") from None
    # Giu nguyen hop dong cu voi Backend: chi tra translatedText
    return {"translatedText": result["translatedText"]}
