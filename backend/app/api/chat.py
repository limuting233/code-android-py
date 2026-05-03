import json
from typing import Annotated

from fastapi import APIRouter, Depends
from fastapi.responses import StreamingResponse
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.errors import bad_request, not_found
from app.core.security import get_current_user
from app.models import ChatConversation, ChatMessage, KnowledgeBase, OriginFileResource, SystemUser
from app.schemas import ChatRequestVO
from app.services.document_parser import parse_text, supported_document
from app.services.file_store import file_store
from app.services.llm import llm_service

router = APIRouter(prefix="/ai", tags=["ai"])

CHAT_TYPES = {"simple", "simpleRAG", "multimodal", "multimodalRAG"}


def _next_message_no(db: Session, conversation_id: str) -> int:
    count = db.query(ChatMessage).filter(ChatMessage.conversation_id == conversation_id).count()
    return count + 1


def _attachment_context(db: Session, resource_ids: list[str]) -> str:
    if not resource_ids:
        return ""
    blocks: list[str] = []
    rows = db.query(OriginFileResource).filter(OriginFileResource.id.in_(resource_ids)).all()
    for row in rows:
        if row.is_image or not supported_document(row.file_name):
            continue
        data = file_store.read(row.bucket_name, row.object_name)
        text = parse_text(data, row.file_name, row.content_type).strip()
        if text:
            blocks.append(f"附件：{row.file_name}\n{text[:8000]}")
    if not blocks:
        return ""
    return "以下是用户上传的附件内容，请在回答时优先参考：\n\n" + "\n\n".join(blocks)


def _history(db: Session, conversation_id: str) -> list[dict[str, str]]:
    rows = (
        db.query(ChatMessage)
        .filter(ChatMessage.conversation_id == conversation_id)
        .order_by(ChatMessage.create_time.asc())
        .limit(12)
        .all()
    )
    return [{"role": row.role.lower(), "content": row.content} for row in rows if row.role.lower() in {"user", "assistant", "system"}]


@router.post("/chat/unify")
async def unify_chat(
    body: ChatRequestVO,
    db: Annotated[Session, Depends(get_db)],
    user: Annotated[SystemUser, Depends(get_current_user)],
):
    if not body.content.strip():
        raise bad_request("消息内容不能为空")
    if body.chatType not in CHAT_TYPES:
        raise bad_request("未知的对话类型")
    conversation = (
        db.query(ChatConversation)
        .filter(ChatConversation.id == body.conversationId, ChatConversation.user_id == user.id)
        .first()
    )
    if not conversation:
        raise not_found("对话不存在")
    if "RAG" in body.chatType and not body.knowledgeIds:
        raise bad_request("知识库对话需要至少选择一个知识库")
    if body.knowledgeIds:
        owned_count = (
            db.query(KnowledgeBase)
            .filter(KnowledgeBase.id.in_(body.knowledgeIds), KnowledgeBase.creator == str(user.id))
            .count()
        )
        if owned_count != len(set(body.knowledgeIds)):
            raise bad_request("知识库不存在或无权访问")
    if body.resourceIds:
        existing_count = db.query(OriginFileResource).filter(OriginFileResource.id.in_(body.resourceIds)).count()
        if existing_count != len(set(body.resourceIds)):
            raise bad_request("附件不存在或已被删除")

    user_content = body.content
    attachment_context = _attachment_context(db, body.resourceIds)
    if attachment_context:
        user_content = f"{user_content}\n\n{attachment_context}"

    rag_context = ""
    if "rag" in body.chatType.lower():
        chunks = llm_service.search(db, body.content, body.knowledgeIds)
        if chunks:
            rag_context = "知识库检索结果：\n" + "\n\n".join(chunks)

    messages = _history(db, body.conversationId)
    if rag_context:
        messages.append({"role": "system", "content": "请基于知识库检索结果回答，无法确定时说明依据不足。\n\n" + rag_context})
    messages.append({"role": "user", "content": user_content})

    async def event_stream():
        full_text = ""
        async for piece in llm_service.stream_answer(messages):
            full_text += piece
            payload = json.dumps({"output": {"text": piece}}, ensure_ascii=False)
            yield f"data: {payload}\n\n"
        user_no = _next_message_no(db, body.conversationId)
        db.add(
            ChatMessage(
                conversation_id=body.conversationId,
                message_no=user_no,
                has_media=bool(body.resourceIds),
                content=body.content,
                role="USER",
                resource_ids=json.dumps(body.resourceIds, ensure_ascii=False),
            )
        )
        db.add(
            ChatMessage(
                conversation_id=body.conversationId,
                message_no=user_no + 1,
                has_media=False,
                content=full_text,
                role="ASSISTANT",
                resource_ids="[]",
            )
        )
        db.commit()
        yield "data: [DONE]\n\n"

    return StreamingResponse(event_stream(), media_type="text/event-stream")
