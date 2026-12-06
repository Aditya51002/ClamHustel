from fastapi import Header, HTTPException, status
from app.core.config import settings

async def verify_service_key(x_service_key: str = Header(...)):
    if x_service_key != settings.SERVICE_KEY:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail={"error": {"code": "FORBIDDEN", "message": "Invalid service key"}}
        )
