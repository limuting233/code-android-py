from datetime import datetime
from typing import Any

from pydantic import BaseModel, Field


class UserLoginVO(BaseModel):
    username: str
    password: str


class AuthVO(BaseModel):
    username: str
    token: str | None = None
    roles: list[str] = Field(default_factory=list)


class KnowledgeBaseVO(BaseModel):
    id: str | None = None
    name: str
    description: str | None = None
    author: int | None = None
    authorName: str | None = None
    createTime: datetime | None = None


class SimpleBaseVO(BaseModel):
    id: str
    name: str


class ResourceVO(BaseModel):
    resourceId: str
    fileName: str
    fileType: str
    path: str


class ChatMessageVO(BaseModel):
    id: str | None = None
    conversationId: str | None = None
    messageNo: int | None = None
    content: str = ""
    role: str = ""
    resourceIds: list[str] = Field(default_factory=list)
    resources: list[ResourceVO] = Field(default_factory=list)


class ChatConversationVO(BaseModel):
    id: str | None = None
    title: str | None = None
    createTime: datetime | None = None
    messages: list[ChatMessageVO] = Field(default_factory=list)


class ChatRequestVO(BaseModel):
    conversationId: str
    content: str
    resourceIds: list[str] = Field(default_factory=list)
    knowledgeIds: list[str] = Field(default_factory=list)
    chatType: str


class DocumentVO(BaseModel):
    pageNo: int = 1
    pageSize: int = 10
    knowledgeBaseId: str | None = None
    id: int | None = None
    fileName: str | None = None
    path: str | None = None
    isEmbedding: bool | None = None
    baseId: str | None = None
    knowledgeBaseName: str | None = None
    fileType: str | None = None
    uploadTime: datetime | None = None


class PageResult(BaseModel):
    records: list[Any]
    total: int
    size: int
    current: int
    pages: int
