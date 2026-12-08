import logging
from google import genai
from google.genai import types
from pydantic import BaseModel
from pathlib import Path
from fastapi import HTTPException
from app.core.config import settings

logger = logging.getLogger(__name__)
client = genai.Client(
    api_key=settings.GEMINI_API_KEY,
    http_options=types.HttpOptions(timeout=settings.REQUEST_TIMEOUT_S * 1000),
)
PROMPTS_DIR = Path(__file__).parent.parent / "prompts"

def _read_prompt(prompt_name: str, variables: dict) -> str:
    path = PROMPTS_DIR / f"{prompt_name}.txt"
    with open(path, "r", encoding="utf-8") as f:
        content = f.read()
    # Simple substitution
    for k, v in variables.items():
        content = content.replace(f"{{{k}}}", str(v))
    return content

async def generate_json(prompt_name: str, variables: dict, response_model: type[BaseModel], max_output_tokens: int | None = None) -> BaseModel:
    prompt_text = _read_prompt(prompt_name, variables)

    config = types.GenerateContentConfig(
        response_mime_type="application/json",
        response_schema=response_model,
        max_output_tokens=max_output_tokens or settings.MAX_OUTPUT_TOKENS,
        temperature=0.2,
    )

    try:
        response = await client.aio.models.generate_content(
            model=settings.GEMINI_MODEL,
            contents=prompt_text,
            config=config,
        )
        return response_model.model_validate_json(response.text)
    except Exception as e:
        try:
            # Retry once
            response = await client.aio.models.generate_content(
                model=settings.GEMINI_MODEL,
                contents=prompt_text + "\n\nPlease ensure the output is strictly valid JSON matching the schema.",
                config=config,
            )
            return response_model.model_validate_json(response.text)
        except Exception as retry_err:
            logger.error("Gemini call failed for %s: %s", prompt_name, retry_err)
            raise HTTPException(status_code=503, detail="AI Unavailable") from retry_err

async def generate_text(prompt_name: str, variables: dict, history: list) -> str:
    prompt_text = _read_prompt(prompt_name, variables)

    contents = []
    for h in history:
        role = "user" if h["role"] == "user" else "model"
        contents.append(
            types.Content(role=role, parts=[types.Part.from_text(text=h["content"])])
        )

    contents.append(types.Content(role="user", parts=[types.Part.from_text(text=prompt_text)]))

    config = types.GenerateContentConfig(
        max_output_tokens=settings.MAX_OUTPUT_TOKENS,
        temperature=0.7,
    )

    try:
        response = await client.aio.models.generate_content(
            model=settings.GEMINI_MODEL,
            contents=contents,
            config=config
        )
        return response.text
    except Exception:
        try:
            response = await client.aio.models.generate_content(
                model=settings.GEMINI_MODEL,
                contents=contents,
                config=config,
            )
            return response.text
        except Exception as retry_err:
            logger.error("Gemini call failed for %s: %s", prompt_name, retry_err)
            raise HTTPException(status_code=503, detail="AI Unavailable") from retry_err
