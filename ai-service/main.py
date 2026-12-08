from fastapi import FastAPI

from guardrails.s2s_auth import s2s_auth_middleware
from orchestrator.ai_orchestrator import AiOrchestrator, TaskType
from orchestrator.analysis_workflow import exam_analysis_workflow, quiz_analysis_workflow, recommend_workflow
from orchestrator.chat_workflow import chat_workflow
from orchestrator.conversation_workflow import conversation_workflow
from orchestrator.exercise_workflow import exercise_workflow
from orchestrator.grammar_workflow import grammar_workflow
from orchestrator.image_workflow import image_workflow
from orchestrator.translate_workflow import translate_workflow
from orchestrator.vocabulary_workflow import vocabulary_workflow
from providers.factory import create_provider
from routers.analysis import router as analysis_router
from routers.chat import router as chat_router
from routers.conversation import router as conversation_router
from routers.exercise import router as exercise_router
from routers.grammar import router as grammar_router
from routers.health import router as health_router
from routers.image import router as image_router
from routers.translate import router as translate_router
from routers.vocabulary import router as vocabulary_router

app = FastAPI()
app.middleware("http")(s2s_auth_middleware)
app.state.orchestrator = AiOrchestrator(
    create_provider(),
    {
        TaskType.CHAT: chat_workflow,
        TaskType.GRAMMAR: grammar_workflow,
        TaskType.VOCABULARY: vocabulary_workflow,
        TaskType.ANALYZE_QUIZ: quiz_analysis_workflow,
        TaskType.ANALYZE_EXAM: exam_analysis_workflow,
        TaskType.GENERATE_EXERCISE: exercise_workflow,
        TaskType.RECOMMEND: recommend_workflow,
        TaskType.IDENTIFY_IMAGE: image_workflow,
        TaskType.CONVERSATION: conversation_workflow,
        TaskType.TRANSLATE: translate_workflow,
    },
)
app.include_router(health_router)
app.include_router(chat_router)
app.include_router(grammar_router)
app.include_router(vocabulary_router)
app.include_router(analysis_router)
app.include_router(exercise_router)
app.include_router(image_router)
app.include_router(conversation_router)
app.include_router(translate_router)


@app.get("/")
def hello():
    return {"message": "Hello from Lori AI Service"}


@app.post("/ai/ping")
def ping():
    return {"status": "ok"}