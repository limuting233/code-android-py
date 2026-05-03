import json
from typing import Annotated

from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.errors import not_found
from app.core.responses import success
from app.core.security import get_current_user
from app.models import ChatConversation, ChatMessage, OriginFileResource, SystemUser
from app.schemas import ChatConversationVO, ChatMessageVO, ResourceVO

router = APIRouter(prefix="/conversation", tags=["conversation"])


def _resource_vos(db: Session, resource_ids: list[str]) -> list[ResourceVO]:
    if not resource_ids:
        return []
    rows = db.query(OriginFileResource).filter(OriginFileResource.id.in_(resource_ids)).all()
    return [
        ResourceVO(resourceId=row.id, fileName=row.file_name, fileType=row.content_type, path=row.path)
        for row in rows
    ]


def _conversation_vo(db: Session, item: ChatConversation) -> ChatConversationVO:
    messages = (
        db.query(ChatMessage)
        .filter(ChatMessage.conversation_id == item.id)
        .order_by(ChatMessage.create_time.asc())
        .all()
    )
    message_vos = []
    for message in messages:
        resource_ids = json.loads(message.resource_ids or "[]")
        message_vos.append(
            ChatMessageVO(
                id=message.id,
                conversationId=message.conversation_id,
                messageNo=message.message_no,
                content=message.content,
                role=message.role,
                resourceIds=resource_ids,
                resources=_resource_vos(db, resource_ids),
            )
        )
    return ChatConversationVO(id=item.id, title=item.title, createTime=item.create_time, messages=message_vos)


@router.post("/create")
def create_conversation(body: ChatConversationVO, db: Annotated[Session, Depends(get_db)], user: Annotated[SystemUser, Depends(get_current_user)]):
    title = (body.title or "新对话")[:16]
    item = ChatConversation(title=title, user_id=user.id)
    db.add(item)
    db.commit()
    db.refresh(item)
    return success(_conversation_vo(db, item).model_dump())


@router.get("/detail")
def detail_conversation(id: str, db: Annotated[Session, Depends(get_db)], user: Annotated[SystemUser, Depends(get_current_user)]):
    item = db.query(ChatConversation).filter(ChatConversation.id == id, ChatConversation.user_id == user.id).first()
    if not item:
        raise not_found("对话不存在")
    return success(_conversation_vo(db, item).model_dump())


@router.get("/list")
def list_conversation(db: Annotated[Session, Depends(get_db)], user: Annotated[SystemUser, Depends(get_current_user)]):
    rows = (
        db.query(ChatConversation)
        .filter(ChatConversation.user_id == user.id)
        .order_by(ChatConversation.create_time.desc())
        .limit(30)
        .all()
    )
    return success([_conversation_vo(db, row).model_dump() for row in rows])


@router.post("/remove")
def remove_conversation(body: ChatConversationVO, db: Annotated[Session, Depends(get_db)], user: Annotated[SystemUser, Depends(get_current_user)]):
    if body.id:
        item = db.query(ChatConversation).filter(ChatConversation.id == body.id, ChatConversation.user_id == user.id).first()
        if item:
            db.query(ChatMessage).filter(ChatMessage.conversation_id == item.id).delete()
            db.delete(item)
            db.commit()
    return success(True)
