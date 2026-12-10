from datetime import date, timedelta
import json
from typing import Any, Dict, List, Literal, Optional, Tuple
from fastapi import APIRouter, Depends
from pydantic import BaseModel, Field, field_validator, model_validator
from app.core.security import verify_service_key
from app.clients.gemini import generate_json

router = APIRouter(prefix="/v1/planner", dependencies=[Depends(verify_service_key)])


def normalize_weekday(day: int) -> int:
    """Normalizes weekday so 0=Sunday, 1=Monday..6=Saturday (accepting 7 as Sunday)."""
    return 0 if day == 7 else day % 7


def date_to_weekday(d: date) -> int:
    """Converts Python date (Mon=0..Sun=6) to JS/ClamHustel weekday (Sun=0, Mon=1..Sat=6)."""
    return (d.weekday() + 1) % 7


def parse_iso_date(raw: Optional[str]) -> Optional[date]:
    if not raw:
        return None
    try:
        return date.fromisoformat(raw[:10])
    except ValueError:
        return None


class Subject(BaseModel):
    id: str = Field(min_length=1)
    name: str = Field(min_length=1)
    difficulty: int = Field(default=3, ge=1, le=5)
    examDate: Optional[str] = None
    priority: Optional[int] = Field(default=None, ge=1, le=5)


class Task(BaseModel):
    id: str = Field(min_length=1)
    name: str = Field(min_length=1)
    subjectId: Optional[str] = None
    priority: Optional[str] = None
    estimatedMin: Optional[int] = Field(default=None, gt=0)
    dueAt: Optional[str] = None


class Availability(BaseModel):
    day: int = Field(ge=0, le=7)  # 0=Sun, 1=Mon..6=Sat, 7=Sun
    startMin: int = Field(ge=0, lt=1440)
    endMin: int = Field(gt=0, le=1440)

    @model_validator(mode="after")
    def validate_window(self) -> "Availability":
        if self.endMin <= self.startMin:
            raise ValueError("Availability endMin must be after startMin")
        return self


class ExistingSlot(BaseModel):
    date: str
    startMin: int = Field(ge=0, lt=1440)
    durationMin: int = Field(gt=0, le=1440)


class PlannerRequest(BaseModel):
    subjects: List[Subject] = Field(min_length=1)
    tasks: List[Task] = Field(default_factory=list)
    availability: List[Availability] = Field(default_factory=list)
    learningProfile: str = ""
    horizonDays: int = Field(default=7, ge=1, le=60)
    startDate: Optional[str] = None
    targetExamDate: Optional[str] = None
    maxDailyMinutes: Optional[int] = Field(default=None, ge=15, le=960)
    preferredStudyPeriod: Optional[Literal["morning", "afternoon", "evening", "night", "flexible"]] = None
    breakMinutes: Optional[int] = Field(default=None, ge=0, le=60)
    preferredSessionMinutes: Optional[int] = Field(default=None, ge=15, le=240)
    requirements: Optional[str] = None
    plannerContext: Optional[Dict[str, Any]] = None
    existingScheduledSlots: List[ExistingSlot] = Field(default_factory=list)

    @field_validator("startDate", "targetExamDate")
    @classmethod
    def validate_optional_iso_date(cls, value: Optional[str]) -> Optional[str]:
        if value is None or value == "":
            return None
        parsed = parse_iso_date(value)
        if parsed is None:
            raise ValueError(f"Invalid ISO date: {value}")
        return parsed.isoformat()


class Session(BaseModel):
    subjectId: str
    taskId: Optional[str] = None
    title: Optional[str] = None
    date: str  # YYYY-MM-DD
    startMin: int
    durationMin: int
    goal: str
    priority: Optional[str] = "med"
    sessionType: Optional[str] = "FOCUS"


class PlannerResponse(BaseModel):
    title: Optional[str] = None
    summary: Optional[str] = None
    warnings: List[str] = Field(default_factory=list)
    sessions: List[Session]


def _append_warning(warnings: List[str], seen: set, msg: str) -> None:
    if msg not in seen:
        seen.add(msg)
        warnings.append(msg)


def _overlaps(start_a: int, dur_a: int, start_b: int, dur_b: int) -> bool:
    end_a = start_a + dur_a
    end_b = start_b + dur_b
    return start_a < end_b and end_a > start_b


def _violates_break(
    start_a: int, dur_a: int, start_b: int, dur_b: int, break_minutes: int
) -> bool:
    if break_minutes <= 0:
        return False
    end_a = start_a + dur_a
    end_b = start_b + dur_b
    if end_a <= start_b:
        return (start_b - end_a) < break_minutes
    if end_b <= start_a:
        return (start_a - end_b) < break_minutes
    return False


def validate_and_filter_sessions(
    request: PlannerRequest,
    raw_sessions: List[Session],
    start_day: date,
    end_day: date,
) -> Tuple[List[Session], List[str]]:
    """
    Applies strict post-validation against all planning constraints and collects clear warnings
    whenever a session is rejected or cannot be scheduled safely.
    """
    subject_map = {s.id: s for s in request.subjects}
    task_map = {t.id: t for t in request.tasks}
    target_exam = parse_iso_date(request.targetExamDate)

    availability_by_day: Dict[int, List[Availability]] = {}
    for slot in request.availability:
        availability_by_day.setdefault(normalize_weekday(slot.day), []).append(slot)

    existing_by_date: Dict[str, List[Tuple[int, int]]] = {}
    daily_minutes: Dict[str, int] = {}
    for existing in request.existingScheduledSlots:
        existing_by_date.setdefault(existing.date, []).append((existing.startMin, existing.durationMin))
        daily_minutes[existing.date] = daily_minutes.get(existing.date, 0) + existing.durationMin

    accepted: List[Session] = []
    warnings: List[str] = []
    seen_warnings: set = set()
    accepted_by_date: Dict[str, List[Tuple[int, int]]] = {}
    seen_signatures: set = set()
    min_break = request.breakMinutes if request.breakMinutes is not None else 0

    sorted_raw = sorted(raw_sessions, key=lambda s: (s.date or "", s.startMin))
    for session in sorted_raw:
        subject = subject_map.get(session.subjectId)
        if subject is None:
            _append_warning(warnings, seen_warnings, f"Skipped session referencing unknown subject '{session.subjectId}'.")
            continue

        if session.taskId:
            task = task_map.get(session.taskId)
            if task is None:
                _append_warning(warnings, seen_warnings, f"Skipped session referencing unknown task '{session.taskId}'.")
                continue
            if task.subjectId and task.subjectId != session.subjectId:
                _append_warning(warnings, seen_warnings, f"Skipped session where task '{session.taskId}' belongs to a different subject.")
                continue

        session_day = parse_iso_date(session.date)
        if session_day is None or len(session.date) < 10:
            _append_warning(warnings, seen_warnings, f"Skipped session with invalid date '{session.date}'.")
            continue

        if session.durationMin <= 0 or session.durationMin > 480:
            _append_warning(warnings, seen_warnings, f"Skipped session on {session_day.isoformat()} with invalid duration ({session.durationMin} min).")
            continue

        if session.startMin < 0 or session.startMin >= 1440 or (session.startMin + session.durationMin) > 1440:
            _append_warning(warnings, seen_warnings, f"Skipped session on {session_day.isoformat()} with invalid time bounds.")
            continue

        if not (start_day <= session_day <= end_day):
            _append_warning(
                warnings,
                seen_warnings,
                f"Skipped session on {session_day.isoformat()} outside horizon ({start_day.isoformat()} to {end_day.isoformat()}).",
            )
            continue

        subject_exam = parse_iso_date(subject.examDate)
        effective_cutoff = min(filter(None, [subject_exam, target_exam]), default=None)
        if effective_cutoff and session_day > effective_cutoff:
            _append_warning(
                warnings,
                seen_warnings,
                f"Skipped session for {subject.name} scheduled on {session_day.isoformat()} after exam date {effective_cutoff.isoformat()}.",
            )
            continue

        if availability_by_day:
            weekday = date_to_weekday(session_day)
            day_windows = availability_by_day.get(weekday, [])
            if not day_windows:
                _append_warning(warnings, seen_warnings, f"Skipped session on {session_day.isoformat()} because that weekday is marked unavailable.")
                continue
            fits_window = any(
                w.startMin <= session.startMin and (session.startMin + session.durationMin) <= w.endMin
                for w in day_windows
            )
            if not fits_window:
                _append_warning(warnings, seen_warnings, f"Skipped session on {session_day.isoformat()} outside configured availability window.")
                continue

        iso_date = session_day.isoformat()
        sig = (session.subjectId, session.taskId or "", iso_date, session.startMin, session.durationMin)
        if sig in seen_signatures:
            _append_warning(warnings, seen_warnings, f"Skipped duplicate session on {iso_date}.")
            continue

        if any(_overlaps(session.startMin, session.durationMin, s, d) for s, d in existing_by_date.get(iso_date, [])):
            _append_warning(warnings, seen_warnings, f"Skipped session on {iso_date} overlapping existing scheduled session.")
            continue

        if any(_overlaps(session.startMin, session.durationMin, s, d) for s, d in accepted_by_date.get(iso_date, [])):
            _append_warning(warnings, seen_warnings, f"Skipped overlapping session generated on {iso_date}.")
            continue

        if min_break > 0:
            breaks_existing = any(
                _violates_break(session.startMin, session.durationMin, s, d, min_break)
                for s, d in existing_by_date.get(iso_date, [])
            )
            breaks_accepted = any(
                _violates_break(session.startMin, session.durationMin, s, d, min_break)
                for s, d in accepted_by_date.get(iso_date, [])
            )
            if breaks_existing or breaks_accepted:
                _append_warning(
                    warnings,
                    seen_warnings,
                    f"Skipped session on {iso_date} leaving less than {min_break} min break between consecutive sessions.",
                )
                continue

        if request.maxDailyMinutes is not None:
            current_day_total = daily_minutes.get(iso_date, 0)
            if current_day_total + session.durationMin > request.maxDailyMinutes:
                _append_warning(
                    warnings,
                    seen_warnings,
                    f"Skipped session on {iso_date} exceeding daily limit of {request.maxDailyMinutes} min.",
                )
                continue

        normalized_priority = (session.priority or "med").lower()
        if normalized_priority not in {"low", "med", "high"}:
            normalized_priority = "med"

        cleaned = session.model_copy(
            update={
                "date": iso_date,
                "title": (session.title or "").strip() or f"{subject.name}: {session.goal.strip()[:48]}",
                "goal": session.goal.strip() or f"Study {subject.name}",
                "priority": normalized_priority,
                "sessionType": (session.sessionType or "FOCUS").upper(),
            }
        )
        accepted.append(cleaned)
        seen_signatures.add(sig)
        accepted_by_date.setdefault(iso_date, []).append((cleaned.startMin, cleaned.durationMin))
        daily_minutes[iso_date] = daily_minutes.get(iso_date, 0) + cleaned.durationMin

    if raw_sessions and not accepted:
        _append_warning(
            warnings,
            seen_warnings,
            "All generated sessions conflicted with availability, horizon, exam dates, or daily limits. Adjust availability or regenerate.",
        )

    return accepted, warnings


@router.post("/generate", response_model=PlannerResponse)
async def generate_planner(request: PlannerRequest):
    start_day = parse_iso_date(request.startDate) or date.today()
    end_day = start_day + timedelta(days=max(request.horizonDays - 1, 0))

    variables = {
        "subjects": request.model_dump_json(include={"subjects"}),
        "tasks": request.model_dump_json(include={"tasks"}),
        "availability": request.model_dump_json(include={"availability"}),
        "learningProfile": request.learningProfile or "Not specified",
        "horizonDays": request.horizonDays,
        "startDate": start_day.isoformat(),
        "endDate": end_day.isoformat(),
        "targetExamDate": request.targetExamDate or "Not specified",
        "maxDailyMinutes": request.maxDailyMinutes if request.maxDailyMinutes is not None else "Use availability window",
        "preferredStudyPeriod": request.preferredStudyPeriod or "flexible",
        "breakMinutes": request.breakMinutes if request.breakMinutes is not None else 10,
        "preferredSessionMinutes": request.preferredSessionMinutes if request.preferredSessionMinutes is not None else 50,
        "requirements": request.requirements or "Balanced study & revision",
        "plannerContext": json.dumps(request.plannerContext or {}, ensure_ascii=True),
        "existingScheduledSlots": request.model_dump_json(include={"existingScheduledSlots"}),
    }

    response = await generate_json("planner", variables, PlannerResponse)
    valid_sessions, warnings = validate_and_filter_sessions(request, response.sessions, start_day, end_day)

    combined_warnings = list(dict.fromkeys([*(response.warnings or []), *warnings]))
    subject_names = ", ".join(s.name for s in request.subjects[:3])
    default_title = f"Study Plan: {subject_names}" if subject_names else "Personalized Study Plan"
    default_summary = (
        f"{len(valid_sessions)} sessions scheduled between {start_day.isoformat()} and {end_day.isoformat()}."
        if valid_sessions
        else "No valid sessions satisfied your constraints."
    )

    return PlannerResponse(
        title=(response.title or "").strip() or default_title,
        summary=(response.summary or "").strip() or default_summary,
        warnings=combined_warnings,
        sessions=valid_sessions,
    )
