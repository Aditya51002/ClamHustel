from pydantic_settings import BaseSettings, SettingsConfigDict

class Settings(BaseSettings):
    GEMINI_API_KEY: str = "default_gemini_key"
    GEMINI_MODEL: str = "gemini-1.5-flash"
    SERVICE_KEY: str = "default_service_key_min_10_chars"
    MAX_OUTPUT_TOKENS: int = 1024
    REQUEST_TIMEOUT_S: int = 30

    model_config = SettingsConfigDict(env_file=".env")

settings = Settings()
