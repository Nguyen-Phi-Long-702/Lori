from typing import Literal

from pydantic import BaseModel, Field


class TranslateRequest(BaseModel):
    # Backend đã kiểm tra tối đa 500 ký tự, hai ngôn ngữ khác nhau; AI Service kiểm tra lại ở biên của chính nó
    text: str = Field(min_length=1, max_length=500)
    source_lang: Literal["en", "vi"] = Field(alias="sourceLang")
    target_lang: Literal["en", "vi"] = Field(alias="targetLang")
