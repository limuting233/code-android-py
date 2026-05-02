from typing import Annotated

from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.responses import success
from app.core.security import get_current_user
from app.models import KnowledgeBase, SystemUser
from app.schemas import KnowledgeBaseVO, SimpleBaseVO

router = APIRouter(prefix="/knowledge", tags=["knowledge"])


@router.post("/create")
def create_knowledge(body: KnowledgeBaseVO, db: Annotated[Session, Depends(get_db)], user: Annotated[SystemUser, Depends(get_current_user)]):
    item = KnowledgeBase(name=body.name, description=body.description, creator=str(user.id))
    db.add(item)
    db.commit()
    db.refresh(item)
    return success(item.id)


@router.post("/remove")
def remove_knowledge(body: KnowledgeBaseVO, db: Annotated[Session, Depends(get_db)], _: Annotated[SystemUser, Depends(get_current_user)]):
    item = db.get(KnowledgeBase, body.id)
    if item:
        db.delete(item)
        db.commit()
    return success(1)


@router.get("/list")
def list_knowledge(db: Annotated[Session, Depends(get_db)], _: Annotated[SystemUser, Depends(get_current_user)]):
    rows = db.query(KnowledgeBase).order_by(KnowledgeBase.create_time.desc()).all()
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
def simple_knowledge(db: Annotated[Session, Depends(get_db)], _: Annotated[SystemUser, Depends(get_current_user)]):
    rows = db.query(KnowledgeBase).order_by(KnowledgeBase.create_time.desc()).all()
    return success([SimpleBaseVO(id=row.id, name=row.name).model_dump() for row in rows])
