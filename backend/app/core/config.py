from functools import lru_cache
from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8")

    app_name: str = "zhiliao-ai"
    api_prefix: str = "/api"
    jwt_secret: str = "123123123"
    jwt_expire_seconds: int = 604800
    admin_username: str = "root"
    admin_password: str = "123123"

    database_url: str = "postgresql+psycopg2://postgres:postgres@localhost:5432/know-hub"
    upload_dir: Path = Path("./uploads")
    storage_backend: str = "local"

    minio_endpoint: str = "localhost:9032"
    minio_access_key: str = "admin"
    minio_secret_key: str = "admin123"
    minio_secure: bool = False

    openai_api_key: str = ""
    openai_base_url: str = "https://api.openai.com/v1"
    chat_model: str = "gpt-4o-mini"
    multimodal_model: str = "gpt-4o-mini"
    embedding_model: str = "text-embedding-3-small"
    embedding_dimensions: int = 1536
    rag_top_k: int = 4


@lru_cache
def get_settings() -> Settings:
    return Settings()
