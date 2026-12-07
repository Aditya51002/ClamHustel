import pytest
from fastapi.testclient import TestClient
from unittest.mock import patch
from app.main import app
from app.core.config import settings
from app.routers.planner import PlannerResponse, Session

client = TestClient(app)
headers = {"X-Service-Key": settings.SERVICE_KEY}

@patch("app.routers.planner.generate_json")
def test_planner_post_validation(mock_generate):
    mock_generate.return_value = PlannerResponse(
        sessions=[
            Session(subjectId="s1", taskId="t1", date="2024-01-01", startMin=600, durationMin=60, goal="Study"),
            Session(subjectId="s_invalid", date="2024-01-01", startMin=600, durationMin=60, goal="Study"),
            Session(subjectId="s1", taskId="t_invalid", date="2024-01-01", startMin=600, durationMin=60, goal="Study"),
            Session(subjectId="s1", date="2024-01-01", startMin=600, durationMin=-10, goal="Study")
        ]
    )
    
    payload = {
        "subjects": [{"id": "s1", "name": "Math", "difficulty": 3}],
        "tasks": [{"id": "t1", "name": "HW1", "subjectId": "s1"}],
        "availability": [{"day": 0, "startMin": 600, "endMin": 1200}],
        "learningProfile": "Visual",
        "horizonDays": 7
    }
    
    res = client.post("/v1/planner/generate", json=payload, headers=headers)
    assert res.status_code == 200
    data = res.json()
    assert len(data["sessions"]) == 1
    assert data["sessions"][0]["taskId"] == "t1"

@patch("app.routers.planner.generate_json")
def test_planner_accepts_task_without_subject_id(mock_generate):
    mock_generate.return_value = PlannerResponse(
        sessions=[
            Session(subjectId="s1", taskId="t1", date="2024-01-01", startMin=600, durationMin=60, goal="Study")
        ]
    )
    payload = {
        "subjects": [{"id": "s1", "name": "Math", "difficulty": 3}],
        "tasks": [{"id": "t1", "name": "Unassigned task"}],
        "availability": [{"day": 0, "startMin": 600, "endMin": 1200}],
        "learningProfile": "Visual",
        "horizonDays": 7
    }

    res = client.post("/v1/planner/generate", json=payload, headers=headers)

    assert res.status_code == 200
    assert res.json()["sessions"][0]["taskId"] == "t1"


@patch("app.routers.planner.generate_json")
def test_planner_rejects_dates_outside_requested_start_date_window(mock_generate):
    mock_generate.return_value = PlannerResponse(
        sessions=[
            Session(subjectId="s1", date="2023-10-01", startMin=600, durationMin=60, goal="Stale"),
            Session(subjectId="s1", date="2026-12-08", startMin=600, durationMin=60, goal="Valid"),
            Session(subjectId="s1", date="2026-12-20", startMin=600, durationMin=60, goal="Too far"),
        ]
    )
    payload = {
        "subjects": [{"id": "s1", "name": "Math", "difficulty": 3}],
        "tasks": [],
        "availability": [{"day": 1, "startMin": 540, "endMin": 1020}],
        "learningProfile": "morning",
        "horizonDays": 7,
        "startDate": "2026-12-07",
    }

    res = client.post("/v1/planner/generate", json=payload, headers=headers)

    assert res.status_code == 200
    sessions = res.json()["sessions"]
    assert len(sessions) == 1
    assert sessions[0]["date"] == "2026-12-08"
