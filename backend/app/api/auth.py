from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.responses import success
from app.core.security import create_token, get_current_user, verify_password
from app.models import SystemUser
from app.schemas import AuthVO, UserLoginVO

router = APIRouter(prefix="/auth", tags=["auth"])


@router.post("/login")
def login(body: UserLoginVO, db: Annotated[Session, Depends(get_db)]):
    user = db.query(SystemUser).filter(SystemUser.username == body.username, SystemUser.deleted == False).first()
    if not user or not verify_password(body.password, user.password):
        raise HTTPException(status_code=400, detail="账号或密码错误")
    return success(AuthVO(username=user.username, token=create_token(user.username), roles=["root"]).model_dump())


@router.get("/userInfo")
def user_info(user: Annotated[SystemUser, Depends(get_current_user)]):
    return success(AuthVO(username=user.username, roles=["root"]).model_dump())
