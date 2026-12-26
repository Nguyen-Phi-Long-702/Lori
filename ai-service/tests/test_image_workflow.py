import json

import pytest

from config.image_vocabulary import OBJECT_VOCABULARY, OBJECT_WORDS
from orchestrator import image_workflow as workflow_module
from orchestrator.image_workflow import MAX_OBJECTS, image_workflow
from providers import yolo_detector
from providers.base import ProviderError
from providers.mock import MockProvider
from providers.yolo_detector import Detection

CAT = Detection("cat", 0.95, 0.1, 0.2, 0.3, 0.4)
BOTTLE = Detection("bottle", 0.80, 0.5, 0.5, 0.1, 0.2)
CAT_EXAMPLE = {"word": "cat", "example": "The cat sleeps.", "exampleVi": "Con mèo đang ngủ."}
ENTRIES = {
    "cat": {"ipa": "/kæt/", "definitions": [{"pos": "N", "meaning": "Con mèo.", "example": None}]},
    "bottle": {"ipa": "/ˈbɑːtl/", "definitions": [{"pos": "N", "meaning": "Chai, lọ.", "example": None}]},
}


class SpyProvider(MockProvider):
    def __init__(self, reply="{}"):
        super().__init__(reply)
        self.prompts = []

    def generate(self, prompt):
        self.prompts.append(prompt)
        return super().generate(prompt)


class FailingProvider(MockProvider):
    def generate(self, prompt):
        raise ProviderError("Cloudflare HTTP 429")


@pytest.fixture
def detect(monkeypatch):
    monkeypatch.setattr(workflow_module, "lookup_word", lambda word: ENTRIES.get(word))

    def set_detections(*detections):
        monkeypatch.setattr(workflow_module, "detect_objects", lambda data: list(detections))

    return set_detections


def run(provider=None, image=b"image"):
    return image_workflow(provider or MockProvider(reply=json.dumps({"examples": [CAT_EXAMPLE]})), {"image": image})


def test_object_has_ipa_meaning_and_example(detect):
    detect(CAT)
    assert run() == {
        "type": "image_identification",
        "objects": [
            {
                "word": "cat",
                "ipa": "/kæt/",
                "meaning": "con mèo",
                "confidence": 0.95,
                "box": {"x": 0.1, "y": 0.2, "width": 0.3, "height": 0.4},
                "example": "The cat sleeps.",
                "exampleVi": "Con mèo đang ngủ.",
            }
        ],
    }


def test_corrected_label_has_its_own_ipa_and_meaning(detect):
    detect(Detection("hair drier", 0.7, 0, 0, 1, 1))
    [item] = run(MockProvider(reply="{}"))["objects"]
    assert (item["word"], item["ipa"], item["meaning"]) == ("hair dryer", "/ˈheə draɪə/", "máy sấy tóc")


@pytest.mark.parametrize("entry", [None, {}, {"definitions": []}, {"definitions": [None, {}]}])
def test_missing_definition_falls_back_to_the_label(detect, monkeypatch, entry):
    monkeypatch.setattr(workflow_module, "lookup_word", lambda word: entry)
    detect(Detection("unknown", 0.9, 0, 0, 1, 1))
    [item] = run()["objects"]
    assert (item["meaning"], item["ipa"]) == ("unknown", None)


def test_truncated_dictionary_ipa_is_replaced(detect, monkeypatch):
    monkeypatch.setattr(
        workflow_module, "lookup_word", lambda word: {"ipa": "/.ˌweɪv/", "definitions": [{"meaning": "x"}]}
    )
    detect(Detection("microwave", 0.9, 0, 0, 1, 1))
    [item] = run(MockProvider(reply="{}"))["objects"]
    assert (item["word"], item["ipa"], item["meaning"]) == ("microwave", "/ˈmaɪkrəweɪv/", "lò vi sóng")


@pytest.mark.parametrize("word, meaning", [("bed", "cái giường"), ("refrigerator", "tủ lạnh")])
def test_household_object_uses_its_short_meaning_instead_of_the_dictionary_sentence(detect, monkeypatch, word, meaning):
    monkeypatch.setattr(
        workflow_module, "lookup_word", lambda w: {"ipa": "/x/", "definitions": [{"meaning": "Cái giường: cái đồ gỗ cho ngủ."}]}
    )
    detect(Detection(word, 0.9, 0, 0, 1, 1))
    [item] = run(MockProvider(reply="{}"))["objects"]
    assert (item["ipa"], item["meaning"]) == (OBJECT_VOCABULARY[word][1], meaning)


def test_same_word_keeps_only_the_most_confident_detection_and_order_is_kept(detect):
    detect(CAT, BOTTLE, Detection("cat", 0.5, 0, 0, 1, 1))
    objects = run()["objects"]
    assert [(item["word"], item["confidence"]) for item in objects] == [("cat", 0.95), ("bottle", 0.8)]


def test_at_most_max_objects_are_returned(detect, monkeypatch):
    detect(*[Detection(f"thing{i}", 0.9 - i / 100, 0, 0, 1, 1) for i in range(MAX_OBJECTS + 2)])
    monkeypatch.setattr(workflow_module, "lookup_word", lambda word: {"ipa": None, "definitions": [{"meaning": "x"}]})
    assert len(run(MockProvider(reply="{}"))["objects"]) == MAX_OBJECTS


def test_no_detection_returns_empty_list_without_calling_the_model(detect):
    detect()
    provider = SpyProvider()
    assert run(provider) == {"type": "image_identification", "objects": []}
    assert provider.prompts == []


def test_prompt_lists_the_words_with_their_meanings(detect):
    detect(CAT, BOTTLE)
    provider = SpyProvider(reply=json.dumps({"examples": [CAT_EXAMPLE]}))
    run(provider)
    assert "- cat: con mèo\n- bottle: chai" in provider.prompts[0]


@pytest.mark.parametrize("reply", ["sorry, no JSON", "{}", '{"examples": "x"}', '{"examples": [{"word": "cat"}]}'])
def test_unusable_model_reply_still_returns_the_objects_without_examples(detect, reply):
    detect(CAT)
    [item] = run(MockProvider(reply=reply))["objects"]
    assert (item["word"], item["example"], item["exampleVi"]) == ("cat", None, None)


def test_provider_failure_still_returns_the_objects_without_examples(detect):
    detect(CAT)
    [item] = run(FailingProvider())["objects"]
    assert (item["word"], item["example"], item["exampleVi"]) == ("cat", None, None)


def test_example_of_a_word_the_model_skipped_is_null(detect):
    detect(CAT, BOTTLE)
    objects = run()["objects"]
    assert objects[0]["example"] == "The cat sleeps."
    assert objects[1]["example"] is None


def test_every_yolo_class_has_short_meaning_and_complete_ipa():
    words = {OBJECT_WORDS.get(label, label) for label in yolo_detector.class_names()}
    assert words == OBJECT_VOCABULARY.keys()
    for meaning, ipa in OBJECT_VOCABULARY.values():
        assert meaning and not meaning.endswith(".")
        assert ipa.startswith("/") and ipa.endswith("/") and not ipa.startswith("/.")


@pytest.mark.parametrize("ipa", [".weɪv", "/.weɪv/"])
def test_fallback_ignores_partial_ipa(ipa):
    assert workflow_module._usable_ipa(ipa) is None


def test_example_lookup_is_case_insensitive(detect):
    detect(Detection("Cat", 0.95, 0, 0, 1, 1))
    assert run()["objects"][0]["example"] == CAT_EXAMPLE["example"]
