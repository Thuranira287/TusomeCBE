package co.tusome.cbe.backend.logic.llm

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

class LlmException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

data class ChatMessage(val role: String, val content: String)

interface LlmClient {
    suspend fun complete(messages: List<ChatMessage>): String
    suspend fun isFlagged(text: String): Boolean = false
}

class OpenAiChatClient(
    private val apiKey: String,
    private val model: String = "gpt-4o",
    private val baseUrl: String = "https://api.openai.com/v1",
    private val timeoutMillis: Long = 20_000,
    private val maxTokens: Int = 500
) : LlmClient {

    private val http = HttpClient(CIO) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(HttpTimeout) {
            connectTimeoutMillis = 5_000
            requestTimeoutMillis = timeoutMillis
            socketTimeoutMillis = timeoutMillis
        }
        expectSuccess = false
    }

    private suspend fun postJson(path: String, body: JsonObject): JsonObject {
        try {
            val response = http.post("$baseUrl$path") {
                header(HttpHeaders.Authorization, "Bearer $apiKey")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            if (!response.status.isSuccess()) throw LlmException("OpenAI returned HTTP ${response.status.value} for $path")
            return response.body()
        } catch (e: LlmException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw LlmException("OpenAI request failed: ${e::class.simpleName}", e)
        }
    }

    override suspend fun complete(messages: List<ChatMessage>): String {
        val body = buildJsonObject {
            put("model", model)
            put("temperature", 0.2)
            put("max_tokens", maxTokens)
            putJsonObject("response_format") { put("type", "json_object") }
            putJsonArray("messages") {
                messages.forEach { m -> addJsonObject { put("role", m.role); put("content", m.content) } }
            }
        }
        val parsed = postJson("/chat/completions", body)
        val choice = parsed["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: throw LlmException("OpenAI response had no choices")
        if (choice["finish_reason"]?.jsonPrimitive?.contentOrNull == "length") {
            throw LlmException("OpenAI response was truncated")
        }
        return choice["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
            ?: throw LlmException("OpenAI response had no content")
    }

    override suspend fun isFlagged(text: String): Boolean {
        val body = buildJsonObject {
            put("model", "omni-moderation-latest")
            put("input", text)
        }
        val parsed = postJson("/moderations", body)
        return parsed["results"]?.jsonArray?.firstOrNull()?.jsonObject?.get("flagged")?.jsonPrimitive?.booleanOrNull
            ?: throw LlmException("OpenAI moderation response had no result")
    }
}
