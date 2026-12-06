from fastapi import APIRouter, Depends
from pydantic import BaseModel
from typing import List
from app.core.security import verify_service_key
from app.clients.gemini import generate_json

router = APIRouter(prefix="/v1/insights", dependencies=[Depends(verify_service_key)])

class InsightsRequest(BaseModel):
    moodSeries: List[int]
    stressScores: List[int]
    journalSentiment: List[float]
    studyStats: dict
    focusStats: dict
    windowDays: int

class Recommendation(BaseModel):
    type: str
    text: str

class InsightsResponse(BaseModel):
    summary: str
    patterns: List[str]
    recommendations: List[Recommendation]

@router.post("", response_model=InsightsResponse)
async def generate_insights(request: InsightsRequest):
    variables = {
        "moodSeries": request.moodSeries,
        "stressScores": request.stressScores,
        "journalSentiment": request.journalSentiment,
        "studyStats": request.studyStats,
        "focusStats": request.focusStats,
        "windowDays": request.windowDays
    }
    return await generate_json("insights", variables, InsightsResponse)
