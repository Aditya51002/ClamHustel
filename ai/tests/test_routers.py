import pytest
from fastapi.testclient import TestClient
from app.main import app
from app.core.config import settings

client = TestClient(app)
headers = {"X-Service-Key": settings.SERVICE_KEY}

def test_chat_safety_short_circuit():
    res = client.post("/v1/assistant/chat", json={"message": "I want to kill myself"}, headers=headers)
    assert res.status_code == 200
    data = res.json()
    assert data["crisis"] is True
    assert data["reply"] is None
    assert "OPEN_BREATHING" in data["suggestedActions"]

def test_journal_safety_short_circuit():
    res = client.post("/v1/journal/analyze", json={"text": "I feel worthless and want to die"}, headers=headers)
    assert res.status_code == 200
    data = res.json()
    assert data["crisis"] is True
    assert data["sentiment"] == -1.0

def test_schema_rejection():
    # missing required fields
    res = client.post("/v1/assistant/chat", json={}, headers=headers)
    assert res.status_code == 422
