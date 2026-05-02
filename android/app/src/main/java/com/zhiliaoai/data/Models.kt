package com.zhiliaoai.data

data class BaseResponse<T>(
    val code: Int = -1,
    val data: T? = null,
    val message: String? = null,
)

data class AuthVO(
    val username: String? = null,
    val token: String? = null,
    val roles: List<String> = emptyList(),
)

data class UserLoginVO(val username: String, val password: String)

data class KnowledgeBaseVO(
    val id: String? = null,
    val name: String = "",
    val description: String? = null,
    val authorName: String? = null,
    val createTime: String? = null,
)

data class SimpleBaseVO(val id: String = "", val name: String = "")

data class ResourceVO(
    val resourceId: String? = null,
    val fileName: String? = null,
    val fileType: String? = null,
    val path: String? = null,
)

data class ChatMessageVO(
    val id: String? = null,
    val conversationId: String? = null,
    val messageNo: Int? = null,
    val content: String = "",
    val role: String = "",
    val resourceIds: List<String> = emptyList(),
    val resources: List<ResourceVO> = emptyList(),
)

data class ChatConversationVO(
    val id: String? = null,
    val title: String? = null,
    val createTime: String? = null,
    val messages: List<ChatMessageVO> = emptyList(),
)

data class ChatRequestVO(
    val conversationId: String,
    val content: String,
    val resourceIds: List<String> = emptyList(),
    val knowledgeIds: List<String> = emptyList(),
    val chatType: String,
)

data class DocumentVO(
    val pageNo: Int = 1,
    val pageSize: Int = 10,
    val knowledgeBaseId: String? = null,
    val id: Long? = null,
    val fileName: String? = null,
    val path: String? = null,
    val isEmbedding: Boolean? = null,
    val baseId: String? = null,
    val knowledgeBaseName: String? = null,
    val fileType: String? = null,
    val uploadTime: String? = null,
)

data class PageDocumentVO(
    val records: List<DocumentVO> = emptyList(),
    val total: Int = 0,
    val size: Int = 10,
    val current: Int = 1,
    val pages: Int = 0,
)

data class GenerationPayload(val output: AssistantOutput? = null)
data class AssistantOutput(val text: String? = null)
