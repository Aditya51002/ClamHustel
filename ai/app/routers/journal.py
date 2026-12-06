from fastapi import APIRouter, Depends
from pydantic import BaseModel
from typing import List
from app.core.security import verify_service_key
from app.services.safety import check_crisis
from app.clients.gemini import generate_json

router = APIRouter(prefix="/v1/journal", dependencies=[Depends(verify_service_key)])

class JournalRequest(BaseModel):
    text: str

class JournalResponse(BaseModel):
    sentiment: float
    themes: List[str]
    crisis: bool

@router.post("/analyze", response_model=JournalResponse)
async def analyze_journal(request: JournalRequest):
    if check_crisis(request.text):
        return JournalResponse(sentiment=-1.0, themes=["Distress"], crisis=True)

    variables = {
        "text": request.text
    }
    return await generate_json("journal", variables, JournalResponse)
