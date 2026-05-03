package com.zhiliaoai.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.zhiliaoai.core.ApiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ApiClient(@PublishedApi internal val session: SessionStore) {
    @PublishedApi
    internal val gson = Gson()
    @PublishedApi
    internal val jsonType = "application/json; charset=utf-8".toMediaType()
    @PublishedApi
    internal val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .build()

    suspend inline fun <reified T> get(path: String): BaseResponse<T> = request("GET", path, null)
    suspend inline fun <reified T> post(path: String, body: Any): BaseResponse<T> =
        request("POST", path, gson.toJson(body))

    suspend inline fun <reified T> request(method: String, path: String, body: String?): BaseResponse<T> {
        return withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(ApiConfig.baseUrl + path)
            session.token?.let { builder.addHeader("Authorization", "Bearer $it") }
            if (method == "POST") {
                builder.post((body ?: "{}").toRequestBody(jsonType))
            } else {
                builder.get()
            }
            client.newCall(builder.build()).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val error = runCatching {
                        val errorType = object : TypeToken<BaseResponse<Any>>() {}.type
                        gson.fromJson<BaseResponse<Any>>(text, errorType)
                    }.getOrNull()
                    return@withContext BaseResponse<T>(code = response.code, message = error?.message ?: "请求失败：${response.code}")
                }
                val type = object : TypeToken<BaseResponse<T>>() {}.type
                gson.fromJson<BaseResponse<T>>(text, type)
            }
        }
    }

    suspend fun upload(context: Context, path: String, uri: Uri): BaseResponse<String> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val filename = resolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else "upload.bin"
        } ?: "upload.bin"
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
        val fileBody = bytes.toRequestBody("application/octet-stream".toMediaType())
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", filename, fileBody)
            .build()
        val builder = Request.Builder().url(ApiConfig.baseUrl + path).post(body)
        session.token?.let { builder.addHeader("Authorization", "Bearer $it") }
        client.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val error = runCatching {
                    val type = object : TypeToken<BaseResponse<Any>>() {}.type
                    gson.fromJson<BaseResponse<Any>>(text, type)
                }.getOrNull()
                return@withContext BaseResponse(code = response.code, message = error?.message ?: "上传失败：${response.code}")
            }
            val type = object : TypeToken<BaseResponse<String>>() {}.type
            gson.fromJson<BaseResponse<String>>(text, type)
        }
    }

    suspend fun streamChat(body: ChatRequestVO, onDelta: (String) -> Unit) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(ApiConfig.baseUrl + "/ai/chat/unify")
            .post(gson.toJson(body).toRequestBody(jsonType))
            .addHeader("Accept", "text/event-stream")
            .also { builder -> session.token?.let { builder.addHeader("Authorization", "Bearer $it") } }
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val text = response.body?.string().orEmpty()
                val error = runCatching { gson.fromJson(text, BaseResponse::class.java) }.getOrNull()
                throw IllegalStateException(error?.message ?: "对话请求失败：${response.code}")
            }
            val source = response.body?.source() ?: return@use
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data == "[DONE]" || data.isBlank()) continue
                val payload = runCatching { gson.fromJson(data, GenerationPayload::class.java) }.getOrNull()
                payload?.output?.text?.let(onDelta)
            }
        }
    }
}

fun String.urlEncode(): String = URLEncoder.encode(this, "UTF-8")
