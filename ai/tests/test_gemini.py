import asyncio
import logging
from types import SimpleNamespace
from unittest.mock import AsyncMock, patch

import pytest
from fastapi import HTTPException
from pydantic import BaseModel

from app.clients import gemini


class SampleResponse(BaseModel):
    value: str


def test_generate_json_logs_and_returns_503_after_retry(caplog):
    models = SimpleNamespace(
        generate_content=AsyncMock(side_effect=[RuntimeError("first failure"), RuntimeError("retry failure")])
    )
    mock_client = SimpleNamespace(aio=SimpleNamespace(models=models))

    with patch.object(gemini, "client", mock_client), caplog.at_level(logging.ERROR, logger=gemini.__name__):
        with pytest.raises(HTTPException) as exc_info:
            asyncio.run(gemini.generate_json("planner", {}, SampleResponse))

    assert exc_info.value.status_code == 503
    assert models.generate_content.await_count == 2
    assert "Gemini call failed for planner: retry failure" in caplog.text
