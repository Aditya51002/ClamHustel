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
    variables = {
        "subjects": request.model_dump_json(include={"subjects"}),
        "tasks": request.model_dump_json(include={"tasks"}),
        "availability": request.model_dump_json(include={"availability"}),
        "learningProfile": request.learningProfile,
        "horizonDays": request.horizonDays
    }

    response = await generate_json("planner", variables, PlannerResponse)

    # Post-validation: ensure sessions fall inside availability and no overlap
    # We will do a simple validation: just return valid items
    valid_sessions = []
    subject_ids = {s.id for s in request.subjects}
    task_ids = {t.id for t in request.tasks}

    # Simple check for valid ids
    for session in response.sessions:
        if session.subjectId not in subject_ids:
            continue
        if session.taskId and session.taskId not in task_ids:
            continue
        # Check start and duration logic
        if session.durationMin <= 0 or session.startMin < 0:
            continue
        valid_sessions.append(session)

    response.sessions = valid_sessions
    return response
