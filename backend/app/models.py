from datetime import datetime
from uuid import uuid4

from sqlalchemy import BigInteger, Boolean, DateTime, ForeignKey, Integer, String, Text
from sqlalchemy.orm import Mapped, mapped_column

from app.core.database import Base


class TimestampMixin:
    create_time: Mapped[datetime] = mapped_column(DateTime, default=datetime.utcnow)
    update_time: Mapped[datetime] = mapped_column(DateTime, default=datetime.utcnow, onupdate=datetime.utcnow)
    deleted: Mapped[bool] = mapped_column(Boolean, default=False)
    creator: Mapped[str | None] = mapped_column(String(255), nullable=True)
    updater: Mapped[str | None] = mapped_column(String(255), nullable=True)


class SystemUser(TimestampMixin, Base):
    __tablename__ = "system_user"

    id: Mapped[int] = mapped_column(BigInteger, primary_key=True, autoincrement=True)
    username: Mapped[str] = mapped_column(String(255), unique=True, nullable=False)
    password: Mapped[str] = mapped_column(String(255), nullable=False)


class KnowledgeBase(TimestampMixin, Base):
    __tablename__ = "knowledge_base"

    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=lambda: uuid4().hex[:32])
    name: Mapped[str] = mapped_column(String(100), nullable=False)
    description: Mapped[str | None] = mapped_column(Text, nullable=True)


class OriginFileResource(TimestampMixin, Base):
    __tablename__ = "origin_file_source"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    file_name: Mapped[str] = mapped_column(Text, nullable=False)
    path: Mapped[str] = mapped_column(Text, nullable=False)
    is_image: Mapped[bool] = mapped_column(Boolean, nullable=False)
    bucket_name: Mapped[str] = mapped_column(Text, nullable=False)
    object_name: Mapped[str] = mapped_column(Text, nullable=False)
    content_type: Mapped[str] = mapped_column(Text, nullable=False)
    size: Mapped[int] = mapped_column(BigInteger, nullable=False)
    md5: Mapped[str] = mapped_column(Text, nullable=False)
    images: Mapped[str] = mapped_column(Text, default="[]")


class DocumentEntity(TimestampMixin, Base):
    __tablename__ = "document_entity"

    id: Mapped[int] = mapped_column(BigInteger, primary_key=True, autoincrement=True)
    file_name: Mapped[str] = mapped_column(String(512), nullable=False)
    path: Mapped[str] = mapped_column(Text, nullable=False)
    base_id: Mapped[str] = mapped_column(String(32), ForeignKey("knowledge_base.id"), nullable=False)
    is_embedding: Mapped[bool] = mapped_column(Boolean, default=False)
    resource_id: Mapped[str] = mapped_column(String(64), nullable=False)


class ChatConversation(TimestampMixin, Base):
    __tablename__ = "chat_conversation"

    id: Mapped[str] = mapped_column(String(64), primary_key=True, default=lambda: uuid4().hex)
    title: Mapped[str] = mapped_column(Text, nullable=False)
    user_id: Mapped[int] = mapped_column(BigInteger, nullable=False)


class ChatMessage(TimestampMixin, Base):
    __tablename__ = "chat_message"

    id: Mapped[str] = mapped_column(String(64), primary_key=True, default=lambda: uuid4().hex)
    conversation_id: Mapped[str] = mapped_column(String(64), nullable=False)
    message_no: Mapped[int] = mapped_column(Integer, nullable=False)
    has_media: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    content: Mapped[str] = mapped_column(Text, nullable=False)
    role: Mapped[str] = mapped_column(Text, nullable=False)
    resource_ids: Mapped[str] = mapped_column(Text, nullable=False, default="[]")
