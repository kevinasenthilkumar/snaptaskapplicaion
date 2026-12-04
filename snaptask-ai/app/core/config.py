from pydantic_settings import BaseSettings

class Settings(BaseSettings):
    host: str = "127.0.0.1"
    port: int = 8001
    debug: bool = False
    api_key: str
    cors_allowed_origins: str = "http://localhost:8000,http://127.0.0.1:8000"

    ocr_engine: str = "tesseract"
    tesseract_cmd: str = "tesseract"
    ocr_confidence_threshold: float = 0.60
    ocr_languages: str = "eng"

    max_image_dimension: int = 2048
    dhash_similarity_threshold: int = 5

    class Config:
        env_file = ".env"
        extra = "ignore"

settings = Settings()
