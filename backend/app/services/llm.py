import hashlib
import json
import math
from collections.abc import AsyncGenerator

from langchain_openai import ChatOpenAI, OpenAIEmbeddings
from sqlalchemy import text
from sqlalchemy.orm import Session

from app.core.config import get_settings


def _fake_embedding(content: str, dimensions: int) -> list[float]:
    seed = hashlib.sha256(content.encode("utf-8")).digest()
    values: list[float] = []
    while len(values) < dimensions:
        seed = hashlib.sha256(seed).digest()
        values.extend((byte - 128) / 128 for byte in seed)
    vector = values[:dimensions]
    norm = math.sqrt(sum(v * v for v in vector)) or 1
    return [v / norm for v in vector]


class LlmService:
    def __init__(self) -> None:
        self.settings = get_settings()

    def embed(self, texts: list[str]) -> list[list[float]]:
        if not self.settings.openai_api_key:
            return [_fake_embedding(text, self.settings.embedding_dimensions) for text in texts]
        embeddings = OpenAIEmbeddings(
            model=self.settings.embedding_model,
            api_key=self.settings.openai_api_key,
            base_url=self.settings.openai_base_url,
        )
        return embeddings.embed_documents(texts)

    def add_chunks(self, db: Session, knowledge_base_id: str, document_id: int, chunks: list[str]) -> None:
        vectors = self.embed(chunks)
        for chunk, vector in zip(chunks, vectors, strict=True):
            db.execute(
                text(
                    """
                    INSERT INTO rag_chunks (knowledge_base_id, document_id, content, embedding)
                    VALUES (:knowledge_base_id, :document_id, :content, CAST(:embedding AS vector))
                    """
                ),
                {
                    "knowledge_base_id": knowledge_base_id,
                    "document_id": document_id,
                    "content": chunk,
                    "embedding": json.dumps(vector),
                },
            )

    def search(self, db: Session, query: str, knowledge_ids: list[str]) -> list[str]:
        if not knowledge_ids:
            return []
        vector = self.embed([query])[0]
        rows = db.execute(
            text(
                """
                SELECT content
                FROM rag_chunks
                WHERE knowledge_base_id = ANY(:knowledge_ids)
                ORDER BY embedding <=> CAST(:embedding AS vector)
                LIMIT :top_k
                """
            ),
            {
                "knowledge_ids": knowledge_ids,
                "embedding": json.dumps(vector),
                "top_k": self.settings.rag_top_k,
            },
        ).fetchall()
        return [row[0] for row in rows]

    async def stream_answer(self, messages: list[dict[str, str]]) -> AsyncGenerator[str, None]:
        if not self.settings.openai_api_key:
            last = messages[-1]["content"] if messages else ""
            yield f"后端已收到问题：{last}\n\n当前未配置 OPENAI_API_KEY，因此返回占位回答。"
            return
        llm = ChatOpenAI(
            model=self.settings.chat_model,
            api_key=self.settings.openai_api_key,
            base_url=self.settings.openai_base_url,
            streaming=True,
        )
        async for chunk in llm.astream(messages):
            if chunk.content:
                yield str(chunk.content)


llm_service = LlmService()
