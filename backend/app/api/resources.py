from pathlib import Path
from typing import Annotated

from fastapi import APIRouter, Depends, File, UploadFile
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.errors import bad_request, not_found
from app.core.responses import success
from app.core.security import get_current_user
from app.models import DocumentEntity, KnowledgeBase, OriginFileResource, SystemUser
from app.services.document_parser import parse_text, split_text, supported_document
from app.services.file_store import file_store
from app.services.llm import llm_service

router = APIRouter(prefix="/resource", tags=["resource"])

CHAT_BUCKET = "origin-file"
KNOWLEDGE_BUCKET = "knowledge-file"
IMAGE_SUFFIXES = {".jpg", ".jpeg", ".png", ".gif", ".webp"}


def _is_image(filename: str, content_type: str) -> bool:
    return content_type.startswith("image/") or Path(filename).suffix.lower() in IMAGE_SUFFIXES


def _resource_from_upload(stored, is_image: bool) -> OriginFileResource:
    return OriginFileResource(
        id=stored.file_id,
        file_name=stored.file_name,
        path=stored.path,
        is_image=is_image,
        bucket_name=stored.bucket_name,
        object_name=stored.object_name,
        content_type=stored.content_type,
        size=stored.size,
        md5=stored.md5,
    )


@router.post("/chat")
async def upload_chat_file(
    db: Annotated[Session, Depends(get_db)],
    user: Annotated[SystemUser, Depends(get_current_user)],
    file: UploadFile = File(...),
):
    if not file.filename:
        raise bad_request("上传文件不能为空")
    stored = await file_store.save(file, CHAT_BUCKET, user.id)
    is_image = _is_image(stored.file_name, stored.content_type)
    if not is_image and not supported_document(stored.file_name):
        raise bad_request("暂不支持该附件格式")
    db.merge(_resource_from_upload(stored, is_image))
    db.commit()
    return success(stored.file_id)


@router.post("/knowledge/{knowledge_id}")
async def upload_knowledge_file(
    knowledge_id: str,
    db: Annotated[Session, Depends(get_db)],
    user: Annotated[SystemUser, Depends(get_current_user)],
    file: UploadFile = File(...),
):
    if not file.filename:
        raise bad_request("上传文件不能为空")
    if not db.query(KnowledgeBase).filter(KnowledgeBase.id == knowledge_id, KnowledgeBase.creator == str(user.id)).first():
        raise not_found("知识库不存在")
    stored = await file_store.save(file, KNOWLEDGE_BUCKET, user.id)
    if _is_image(stored.file_name, stored.content_type) or not supported_document(stored.file_name):
        raise bad_request("知识库附件请上传可解析文档")

    resource = _resource_from_upload(stored, False)
    db.merge(resource)
    doc = DocumentEntity(file_name=stored.file_name, path=stored.path, base_id=knowledge_id, resource_id=stored.file_id)
    db.add(doc)
    db.flush()

    data = file_store.read(stored.bucket_name, stored.object_name)
    text = parse_text(data, stored.file_name, stored.content_type)
    chunks = split_text(text)
    if not chunks:
        raise bad_request("未能从附件中解析到可用于对话的文本内容")
    llm_service.add_chunks(db, knowledge_id, doc.id, chunks)
    doc.is_embedding = True
    db.commit()
    return success(doc.id)
