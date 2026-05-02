# Backend

FastAPI 后端负责用户认证、会话管理、知识库管理、文档解析、向量化入库、RAG 检索和 AI 流式回答。

主要接口：

- `POST /api/auth/login`
- `GET /api/auth/userInfo`
- `POST /api/conversation/create`
- `GET /api/conversation/list`
- `GET /api/conversation/detail`
- `POST /api/ai/chat/unify`
- `GET /api/knowledge/list`
- `POST /api/knowledge/create`
- `POST /api/resource/chat`
- `POST /api/resource/knowledge/{knowledge_id}`
- `GET /api/document/list`

## 启动

```bash
cd backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
uvicorn app.main:app --reload --host 0.0.0.0 --port 8788
```

需要 PostgreSQL 安装 `vector` 扩展。可直接使用根目录的 `docker/docker-compose.yml`。
