import logging
from fastapi import FastAPI, Depends
from app.core.security import verify_service_key
from app.routers import assistant, planner, quiz, insights, journal

logging.basicConfig(level=logging.INFO)

app = FastAPI(title="ClamHustle AI Service")

@app.get("/health")
async def health_check():
    return {"status": "ok"}

app.include_router(assistant.router)
app.include_router(planner.router)
app.include_router(quiz.router)
app.include_router(insights.router)
app.include_router(journal.router)
