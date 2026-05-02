# 智聊 AI Android + FastAPI

智聊 AI 是一个面向手机端的个人知识库智能问答系统，采用原生 Android 客户端和 Python AI 后端架构。

- `backend`: FastAPI + LangChain + PostgreSQL/pgvector + MinIO
- `android`: Kotlin + Jetpack Compose 原生手机端

系统支持账号登录、知识库管理、文档上传、文档向量化、RAG 检索增强问答、流式 AI 对话和附件上传。

## 后端启动

```bash
cd backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
uvicorn app.main:app --reload --host 0.0.0.0 --port 8788
```

默认接口前缀为 `/api`。

## Android

使用 Android Studio 打开 `android` 目录。

Android 侧是原生 Kotlin + Jetpack Compose，只面向手机竖屏：

- 登录
- 聊天/SSE 流式回答
- 普通对话、知识库对话、多模态入口
- 聊天附件上传
- 知识库创建
- 知识库文档上传和列表

默认后端地址在：

```text
android/app/src/main/java/com/zhiliaoai/core/ApiConfig.kt
```

模拟器访问宿主机后端使用：

```text
http://10.0.2.2:8788/api/
```

真机调试时改为电脑局域网 IP。
