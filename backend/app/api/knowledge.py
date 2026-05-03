from typing import Annotated

from fastapi import APIRouter, Depends
from sqlalchemy import text
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.errors import bad_request, not_found
from app.core.responses import success
from app.core.security import get_current_user
from app.models import DocumentEntity, KnowledgeBase, OriginFileResource, SystemUser
from app.schemas import KnowledgeBaseVO, SimpleBaseVO

router = APIRouter(prefix="/knowledge", tags=["knowledge"])


@router.post("/create")
def create_knowledge(body: KnowledgeBaseVO, db: Annotated[Session, Depends(get_db)], user: Annotated[SystemUser, Depends(get_current_user)]):
    name = body.name.strip()
    if not name:
        raise bad_request("知识库名称不能为空")
    exists = db.query(KnowledgeBase).filter(KnowledgeBase.name == name, KnowledgeBase.creator == str(user.id)).first()
    if exists:
        raise bad_request("知识库名称已存在")
    item = KnowledgeBase(name=name, description=body.description, creator=str(user.id))
    db.add(item)
    db.commit()
    db.refresh(item)
    return success(item.id)


@router.post("/remove")
def remove_knowledge(body: KnowledgeBaseVO, db: Annotated[Session, Depends(get_db)], user: Annotated[SystemUser, Depends(get_current_user)]):
    if not body.id:
        raise bad_request("知识库 id 不能为空")
    item = db.query(KnowledgeBase).filter(KnowledgeBase.id == body.id, KnowledgeBase.creator == str(user.id)).first()
    if not item:
        raise not_found("知识库不存在")
    docs = db.query(DocumentEntity).filter(DocumentEntity.base_id == item.id).all()
    resource_ids = [doc.resource_id for doc in docs]
    db.execute(text("DELETE FROM rag_chunks WHERE knowledge_base_id = :knowledge_base_id"), {"knowledge_base_id": item.id})
    for doc in docs:
        db.delete(doc)
    if resource_ids:
        db.query(OriginFileResource).filter(OriginFileResource.id.in_(resource_ids)).delete(synchronize_session=False)
    db.delete(item)
    db.commit()
    return success(1)


@router.get("/list")
def list_knowledge(db: Annotated[Session, Depends(get_db)], user: Annotated[SystemUser, Depends(get_current_user)]):
    rows = (
        db.query(KnowledgeBase)
        .filter(KnowledgeBase.creator == str(user.id))
        .order_by(KnowledgeBase.create_time.desc())
        .all()
    )
    data = [
        KnowledgeBaseVO(
            id=row.id,
            name=row.name,
            description=row.description,
            author=int(row.creator) if row.creator else None,
            authorName="root",
            createTime=row.create_time,
        ).model_dump()
        for row in rows
    ]
    return success(data)


@router.get("/simple")
def simple_knowledge(db: Annotated[Session, Depends(get_db)], user: Annotated[SystemUser, Depends(get_current_user)]):
    rows = (
        db.query(KnowledgeBase)
        .filter(KnowledgeBase.creator == str(user.id))
        .order_by(KnowledgeBase.create_time.desc())
        .all()
    )
    return success([SimpleBaseVO(id=row.id, name=row.name).model_dump() for row in rows])
