package com.zhiliaoai.data

import android.content.Context
import android.net.Uri

class Repository(private val api: ApiClient) {
    suspend fun login(username: String, password: String) =
        api.post<AuthVO>("/auth/login", UserLoginVO(username, password))

    suspend fun conversations() = api.get<List<ChatConversationVO>>("/conversation/list")
    suspend fun createConversation(title: String) = api.post<ChatConversationVO>("/conversation/create", mapOf("title" to title))
    suspend fun conversationDetail(id: String) = api.get<ChatConversationVO>("/conversation/detail?id=${id.urlEncode()}")

    suspend fun simpleKnowledge() = api.get<List<SimpleBaseVO>>("/knowledge/simple")
    suspend fun knowledgeList() = api.get<List<KnowledgeBaseVO>>("/knowledge/list")
    suspend fun createKnowledge(name: String, description: String) =
        api.post<String>("/knowledge/create", KnowledgeBaseVO(name = name, description = description))

    suspend fun documents(baseId: String) =
        api.get<PageDocumentVO>("/document/list?knowledgeBaseId=${baseId.urlEncode()}&pageNo=1&pageSize=50")

    suspend fun uploadChatFile(context: Context, uri: Uri) = api.upload(context, "/resource/chat", uri)
    suspend fun uploadKnowledgeFile(context: Context, baseId: String, uri: Uri) =
        api.upload(context, "/resource/knowledge/${baseId.urlEncode()}", uri)

    suspend fun streamChat(body: ChatRequestVO, onDelta: (String) -> Unit) = api.streamChat(body, onDelta)
}
