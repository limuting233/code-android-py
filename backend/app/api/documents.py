from math import ceil
from typing import Annotated

from fastapi import APIRouter, Depends
from fastapi.responses import Response
from sqlalchemy import text
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.errors import bad_request, not_found
from app.core.responses import success
from app.core.security import get_current_user
from app.models import DocumentEntity, KnowledgeBase, OriginFileResource, SystemUser
from app.schemas import DocumentVO, PageResult
from app.services.file_store import file_store

router = APIRouter(prefix="/document", tags=["document"])


def _doc_vo(db: Session, item: DocumentEntity) -> DocumentVO:
    resource = db.get(OriginFileResource, item.resource_id)
    base = db.get(KnowledgeBase, item.base_id)
    return DocumentVO(
        id=item.id,
        fileName=item.file_name,
        path=resource.path if resource else item.path,
        isEmbedding=item.is_embedding,
        baseId=item.base_id,
        knowledgeBaseName=base.name if base else "",
        fileType=resource.content_type if resource else "",
        uploadTime=item.create_time,
    )


@router.get("/list")
def list_document(
    db: Annotated[Session, Depends(get_db)],
    user: Annotated[SystemUser, Depends(get_current_user)],
    knowledgeBaseId: str,
    pageNo: int = 1,
    pageSize: int = 10,
    fileName: str | None = None,
):
    if not db.query(KnowledgeBase).filter(KnowledgeBase.id == knowledgeBaseId, KnowledgeBase.creator == str(user.id)).first():
        raise not_found("知识库不存在")
    query = db.query(DocumentEntity).filter(DocumentEntity.base_id == knowledgeBaseId)
    if fileName:
        query = query.filter(DocumentEntity.file_name.like(f"%{fileName}%"))
    total = query.count()
    rows = (
        query.order_by(DocumentEntity.create_time.desc())
        .offset((pageNo - 1) * pageSize)
        .limit(pageSize)
        .all()
    )
    return success(
        PageResult(
            records=[_doc_vo(db, row).model_dump() for row in rows],
            total=total,
            size=pageSize,
            current=pageNo,
            pages=ceil(total / pageSize) if pageSize else 0,
        ).model_dump()
    )


@router.post("/delete")
def delete_document(body: DocumentVO, db: Annotated[Session, Depends(get_db)], _: Annotated[SystemUser, Depends(get_current_user)]):
    if not body.id:
        raise bad_request("文件 id 不能为空")
    item = db.get(DocumentEntity, body.id)
    if item:
        db.execute(text("DELETE FROM rag_chunks WHERE document_id = :document_id"), {"document_id": body.id})
        db.delete(item)
        db.commit()
    return success(True)


@router.get("/download/{file_id}")
def download_document(file_id: int, db: Annotated[Session, Depends(get_db)]):
    item = db.get(DocumentEntity, file_id)
    if not item:
        raise not_found("文件不存在")
    resource = db.get(OriginFileResource, item.resource_id)
    if not resource:
        raise not_found("文件不存在")
    data = file_store.read(resource.bucket_name, resource.object_name)
    return Response(data, media_type=resource.content_type, headers={"Content-Disposition": f'attachment; filename="{resource.file_name}"'})


@router.get("/download-resource/{resource_id}")
def download_resource(resource_id: str, db: Annotated[Session, Depends(get_db)]):
    resource = db.get(OriginFileResource, resource_id)
    if not resource:
        raise not_found("文件不存在")
    data = file_store.read(resource.bucket_name, resource.object_name)
    return Response(data, media_type=resource.content_type, headers={"Content-Disposition": f'inline; filename="{resource.file_name}"'})
