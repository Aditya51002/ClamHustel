from fastapi import APIRouter, Depends
from pydantic import BaseModel
from typing import List
from app.core.security import verify_service_key
from app.clients.gemini import generate_json

router = APIRouter(prefix="/v1/quiz", dependencies=[Depends(verify_service_key)])

class QuizRequest(BaseModel):
    subjectName: str
    topic: str
    difficulty: int
    count: int

class Question(BaseModel):
    text: str
    options: List[str]
    correctIndex: int
    explanation: str

class QuizResponse(BaseModel):
    questions: List[Question]

@router.post("/generate", response_model=QuizResponse)
async def generate_quiz(request: QuizRequest):
    variables = {
        "subjectName": request.subjectName,
        "topic": request.topic,
        "difficulty": request.difficulty,
        "count": request.count
    }
    # Hard questions with explanations overflow the default limit and arrive as cut-off JSON.
    response = await generate_json("quiz", variables, QuizResponse, max_output_tokens=8192)

    # Validation: ensure 4 options and correctIndex valid
    valid_questions = []
    for q in response.questions:
        if len(q.options) == 4 and 0 <= q.correctIndex <= 3:
            valid_questions.append(q)

    response.questions = valid_questions
    return response
