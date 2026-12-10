from pydantic_settings import BaseSettings, SettingsConfigDict

class Settings(BaseSettings):
    GEMINI_API_KEY: str
    GEMINI_MODEL: str
    SERVICE_KEY: str
    MAX_OUTPUT_TOKENS: int = 1024
    REQUEST_TIMEOUT_S: int = 30

    model_config = SettingsConfigDict(env_file=".env")

settings = Settings()
