from fastapi import FastAPI, HTTPException, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from app.api import auth, chat, conversations, documents, knowledge, resources
from app.core.config import get_settings
from app.core.database import Base, SessionLocal, engine, init_vector_schema
from app.core.responses import fail
from app.core.security import hash_password
from app.models import SystemUser

settings = get_settings()
app = FastAPI(title=settings.app_name)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.exception_handler(Exception)
async def global_exception_handler(_: Request, exc: Exception):
    return JSONResponse(status_code=500, content=fail(str(exc)))


@app.exception_handler(HTTPException)
async def http_exception_handler(_: Request, exc: HTTPException):
    return JSONResponse(status_code=exc.status_code, content=fail(str(exc.detail), exc.status_code))


@app.on_event("startup")
def on_startup() -> None:
    Base.metadata.create_all(bind=engine)
    init_vector_schema()
    db = SessionLocal()
    try:
        user = db.query(SystemUser).filter(SystemUser.username == settings.admin_username).first()
        if not user:
            db.add(SystemUser(username=settings.admin_username, password=hash_password(settings.admin_password)))
            db.commit()
    finally:
        db.close()


app.include_router(auth.router, prefix=settings.api_prefix)
app.include_router(conversations.router, prefix=settings.api_prefix)
app.include_router(knowledge.router, prefix=settings.api_prefix)
app.include_router(resources.router, prefix=settings.api_prefix)
app.include_router(documents.router, prefix=settings.api_prefix)
app.include_router(chat.router, prefix=settings.api_prefix)
