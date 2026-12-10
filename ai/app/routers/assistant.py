from fastapi import APIRouter, Depends
from pydantic import BaseModel
from typing import List, Optional
from enum import Enum
from app.core.security import verify_service_key
from app.services.safety import check_crisis
from app.clients.gemini import generate_json

router = APIRouter(prefix="/v1/assistant", dependencies=[Depends(verify_service_key)])

class ActionEnum(str, Enum):
    START_FOCUS = "START_FOCUS"
    OPEN_BREATHING = "OPEN_BREATHING"
    LOG_MOOD = "LOG_MOOD"
    PLAN_STUDY = "PLAN_STUDY"

class ChatHistory(BaseModel):
    role: str
    content: str

class ChatRequest(BaseModel):
    message: str
    history: List[ChatHistory] = []
    profile: Optional[str] = ""

class ChatResponse(BaseModel):
    reply: Optional[str]
    crisis: bool
    suggestedActions: List[ActionEnum] = []

@router.post("/chat", response_model=ChatResponse)
async def chat(request: ChatRequest):
    if check_crisis(request.message):
        return ChatResponse(reply=None, crisis=True, suggestedActions=[ActionEnum.OPEN_BREATHING])

    variables = {
        "message": request.message,
        "profile": request.profile
    }

    # We use generate_json instead of generate_text because we want structured output
    response = await generate_json("assistant_json", variables, ChatResponse)
    return response
