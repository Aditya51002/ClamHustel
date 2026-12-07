from datetime import date, timedelta
from fastapi import APIRouter, Depends
from pydantic import BaseModel
from typing import List, Optional
from app.core.security import verify_service_key
from app.clients.gemini import generate_json

router = APIRouter(prefix="/v1/planner", dependencies=[Depends(verify_service_key)])

class Subject(BaseModel):
    id: str
    name: str
    difficulty: int
    examDate: Optional[str] = None

class Task(BaseModel):
    id: str
    name: str
    subjectId: Optional[str] = None

class Availability(BaseModel):
    day: int # 0-6
    startMin: int # minutes from midnight
    endMin: int

class PlannerRequest(BaseModel):
    subjects: List[Subject]
    tasks: List[Task]
    availability: List[Availability]
    learningProfile: str
    horizonDays: int
    startDate: Optional[str] = None

class Session(BaseModel):
    subjectId: str
    taskId: Optional[str] = None
    date: str # ISO format or just yyyy-mm-dd
    startMin: int
    durationMin: int
    goal: str

class PlannerResponse(BaseModel):
    sessions: List[Session]

@router.post("/generate", response_model=PlannerResponse)
async def generate_planner(request: PlannerRequest):
    start_day = date.fromisoformat(request.startDate) if request.startDate else date.today()
    end_day = start_day + timedelta(days=max(request.horizonDays - 1, 0))
    variables = {
        "subjects": request.model_dump_json(include={"subjects"}),
        "tasks": request.model_dump_json(include={"tasks"}),
        "availability": request.model_dump_json(include={"availability"}),
        "learningProfile": request.learningProfile,
        "horizonDays": request.horizonDays,
        "startDate": start_day.isoformat(),
        "endDate": end_day.isoformat(),
    }

    response = await generate_json("planner", variables, PlannerResponse)

    # Post-validation: ensure sessions fall inside availability, valid IDs, and date window
    valid_sessions = []
    subject_ids = {s.id for s in request.subjects}
    task_ids = {t.id for t in request.tasks}

    for session in response.sessions:
        if session.subjectId not in subject_ids:
            continue
        if session.taskId and session.taskId not in task_ids:
            continue
        if session.durationMin <= 0 or session.startMin < 0:
            continue
        try:
            session_day = date.fromisoformat(session.date)
        except ValueError:
            continue
        if request.startDate and not (start_day <= session_day <= end_day):
            continue
        valid_sessions.append(session)

    response.sessions = valid_sessions
    return response
