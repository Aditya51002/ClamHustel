from datetime import date, timedelta
from unittest.mock import patch
from fastapi.testclient import TestClient
from app.main import app
from app.core.config import settings
from app.routers.planner import PlannerResponse, Session

client = TestClient(app)
headers = {"X-Service-Key": settings.SERVICE_KEY}


def _next_weekday(weekday_js: int, after: date = date(2026, 12, 7)) -> date:
    """Returns date on or after `after` matching 0=Sun, 1=Mon..6=Sat."""
    for offset in range(7):
        candidate = after + timedelta(days=offset)
        if (candidate.weekday() + 1) % 7 == weekday_js:
            return candidate
    return after


@patch("app.routers.planner.generate_json")
def test_planner_post_validation_rejects_bad_ids_and_duration(mock_generate):
    mon = _next_weekday(1)
    mock_generate.return_value = PlannerResponse(
        sessions=[
            Session(subjectId="s1", taskId="t1", date=mon.isoformat(), startMin=600, durationMin=60, goal="Study"),
            Session(subjectId="s_invalid", date=mon.isoformat(), startMin=600, durationMin=60, goal="Study"),
            Session(subjectId="s1", taskId="t_invalid", date=mon.isoformat(), startMin=660, durationMin=60, goal="Study"),
            Session(subjectId="s1", date=mon.isoformat(), startMin=720, durationMin=-10, goal="Study"),
        ]
    )

    payload = {
        "subjects": [{"id": "s1", "name": "Math", "difficulty": 3}],
        "tasks": [{"id": "t1", "name": "HW1", "subjectId": "s1"}],
        "availability": [{"day": 1, "startMin": 540, "endMin": 1200}],
        "learningProfile": "morning",
        "horizonDays": 7,
        "startDate": mon.isoformat(),
    }

    res = client.post("/v1/planner/generate", json=payload, headers=headers)
    assert res.status_code == 200
    data = res.json()
    assert len(data["sessions"]) == 1
    assert data["sessions"][0]["taskId"] == "t1"
    assert len(data["warnings"]) >= 3


@patch("app.routers.planner.generate_json")
def test_planner_accepts_task_without_subject_id(mock_generate):
    mon = _next_weekday(1)
    mock_generate.return_value = PlannerResponse(
        sessions=[
            Session(subjectId="s1", taskId="t1", date=mon.isoformat(), startMin=600, durationMin=60, goal="Study")
        ]
    )
    payload = {
        "subjects": [{"id": "s1", "name": "Math", "difficulty": 3}],
        "tasks": [{"id": "t1", "name": "Unassigned task"}],
        "availability": [{"day": 1, "startMin": 540, "endMin": 1200}],
        "learningProfile": "Visual",
        "horizonDays": 7,
        "startDate": mon.isoformat(),
    }

    res = client.post("/v1/planner/generate", json=payload, headers=headers)

    assert res.status_code == 200
    assert res.json()["sessions"][0]["taskId"] == "t1"


@patch("app.routers.planner.generate_json")
def test_planner_rejects_dates_outside_horizon_and_unavailable_days(mock_generate):
    # 2026-12-07 is Monday (day=1), 2026-12-08 is Tuesday (day=2), 2026-12-09 is Wednesday (day=3)
    mock_generate.return_value = PlannerResponse(
        sessions=[
            Session(subjectId="s1", date="2023-10-01", startMin=600, durationMin=60, goal="Stale"),
            Session(subjectId="s1", date="2026-12-08", startMin=600, durationMin=60, goal="Valid Tue"),
            Session(subjectId="s1", date="2026-12-09", startMin=600, durationMin=60, goal="Unavailable Wed"),
            Session(subjectId="s1", date="2026-12-20", startMin=600, durationMin=60, goal="Too far"),
        ]
    )
    payload = {
        "subjects": [{"id": "s1", "name": "Math", "difficulty": 3}],
        "tasks": [],
        "availability": [{"day": 2, "startMin": 540, "endMin": 1020}],  # Tuesday only
        "learningProfile": "morning",
        "horizonDays": 7,
        "startDate": "2026-12-07",
    }

    res = client.post("/v1/planner/generate", json=payload, headers=headers)

    assert res.status_code == 200
    data = res.json()
    assert len(data["sessions"]) == 1
    assert data["sessions"][0]["date"] == "2026-12-08"
    assert any("unavailable" in w.lower() for w in data["warnings"])


@patch("app.routers.planner.generate_json")
def test_planner_enforces_availability_bounds_and_invalid_time(mock_generate):
    mock_generate.return_value = PlannerResponse(
        sessions=[
            Session(subjectId="s1", date="2026-12-07", startMin=480, durationMin=60, goal="Too early"),
            Session(subjectId="s1", date="2026-12-07", startMin=1100, durationMin=60, goal="Too late"),
            Session(subjectId="s1", date="2026-12-07", startMin=1400, durationMin=60, goal="Past midnight"),
            Session(subjectId="s1", date="bad-date", startMin=1020, durationMin=60, goal="Invalid ISO"),
            Session(subjectId="s1", date="2026-12-07", startMin=1020, durationMin=60, goal="Fits 5-7pm"),
        ]
    )
    payload = {
        "subjects": [{"id": "s1", "name": "Math", "difficulty": 4}],
        "tasks": [],
        "availability": [{"day": 1, "startMin": 1020, "endMin": 1140}],  # Mon 17:00-19:00
        "horizonDays": 3,
        "startDate": "2026-12-07",
    }

    res = client.post("/v1/planner/generate", json=payload, headers=headers)
    assert res.status_code == 200
    data = res.json()
    assert len(data["sessions"]) == 1
    assert data["sessions"][0]["startMin"] == 1020


@patch("app.routers.planner.generate_json")
def test_planner_enforces_exam_date_daily_limit_overlap_and_duplicates(mock_generate):
    mock_generate.return_value = PlannerResponse(
        sessions=[
            Session(subjectId="s1", date="2026-12-07", startMin=540, durationMin=60, goal="First"),
            Session(subjectId="s1", date="2026-12-07", startMin=540, durationMin=60, goal="Duplicate"),
            Session(subjectId="s1", date="2026-12-07", startMin=570, durationMin=45, goal="Overlaps first"),
            Session(subjectId="s1", date="2026-12-07", startMin=660, durationMin=90, goal="Exceeds daily limit"),
            Session(subjectId="s1", date="2026-12-08", startMin=540, durationMin=60, goal="Overlaps existing"),
            Session(subjectId="s1", date="2026-12-09", startMin=540, durationMin=60, goal="After exam cutoff"),
        ]
    )
    payload = {
        "subjects": [{"id": "s1", "name": "Physics", "difficulty": 5, "examDate": "2026-12-08"}],
        "tasks": [],
        "availability": [
            {"day": 1, "startMin": 540, "endMin": 900},
            {"day": 2, "startMin": 540, "endMin": 900},
            {"day": 3, "startMin": 540, "endMin": 900},
        ],
        "horizonDays": 5,
        "startDate": "2026-12-07",
        "maxDailyMinutes": 120,
        "existingScheduledSlots": [
            {"date": "2026-12-08", "startMin": 540, "durationMin": 60}
        ],
    }

    res = client.post("/v1/planner/generate", json=payload, headers=headers)
    assert res.status_code == 200
    data = res.json()
    assert len(data["sessions"]) == 1
    assert data["sessions"][0]["goal"] == "First"
    warning_text = " ".join(data["warnings"]).lower()
    assert "duplicate" in warning_text
    assert "overlap" in warning_text
    assert "daily limit" in warning_text
    assert "exam date" in warning_text


@patch("app.routers.planner.generate_json")
def test_planner_counts_existing_minutes_toward_daily_limit(mock_generate):
    # Existing 60 min + proposed 90 min = 150 > maxDailyMinutes 120 -> must reject
    mock_generate.return_value = PlannerResponse(
        sessions=[
            Session(subjectId="s1", date="2026-12-07", startMin=720, durationMin=90, goal="Exceeds combined daily limit"),
            Session(subjectId="s1", date="2026-12-07", startMin=840, durationMin=60, goal="Fits within remaining 60m"),
        ]
    )
    payload = {
        "subjects": [{"id": "s1", "name": "Math", "difficulty": 3}],
        "tasks": [],
        "availability": [{"day": 1, "startMin": 540, "endMin": 1080}],
        "horizonDays": 3,
        "startDate": "2026-12-07",
        "maxDailyMinutes": 120,
        "existingScheduledSlots": [
            {"date": "2026-12-07", "startMin": 540, "durationMin": 60}
        ],
    }

    res = client.post("/v1/planner/generate", json=payload, headers=headers)
    assert res.status_code == 200
    data = res.json()
    assert len(data["sessions"]) == 1
    assert data["sessions"][0]["durationMin"] == 60
    assert any("daily limit" in w.lower() for w in data["warnings"])


@patch("app.routers.planner.generate_json")
def test_planner_enforces_break_minutes_between_consecutive_sessions(mock_generate):
    # Sorted by startMin: 540..600 accepted; 605..665 violates 15-min break; 620..680 satisfies 20-min gap
    mock_generate.return_value = PlannerResponse(
        sessions=[
            Session(subjectId="s1", date="2026-12-07", startMin=620, durationMin=60, goal="Enough break"),
            Session(subjectId="s1", date="2026-12-07", startMin=605, durationMin=60, goal="Too close"),
            Session(subjectId="s1", date="2026-12-07", startMin=540, durationMin=60, goal="First block"),
        ]
    )
    payload = {
        "subjects": [{"id": "s1", "name": "Biology", "difficulty": 3}],
        "tasks": [],
        "availability": [{"day": 1, "startMin": 540, "endMin": 900}],
        "horizonDays": 2,
        "startDate": "2026-12-07",
        "breakMinutes": 15,
    }

    res = client.post("/v1/planner/generate", json=payload, headers=headers)
    assert res.status_code == 200
    data = res.json()
    goals = [s["goal"] for s in data["sessions"]]
    assert "First block" in goals
    assert "Enough break" in goals
    assert "Too close" not in goals
    assert any("break" in w.lower() for w in data["warnings"])
