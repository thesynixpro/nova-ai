package com.novaai.network

import com.novaai.core.util.AppError
import com.novaai.network.model.ApiError
import com.novaai.network.model.ChatMessage
import com.novaai.network.model.ChatRequest
import com.novaai.network.model.ChatResponse
import com.novaai.network.model.DeltaToolCall
import com.novaai.network.model.OpenAIEndpoint
import com.novaai.network.model.ToolCall
import com.novaai.network.model.ToolCallFunction
import com.novaai.network.model.ToolSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Minimal, tolerant OpenAI-compatible chat completions client.
 *
 * - Uses JSON with `ignoreUnknownKeys` so stricter or looser providers work.
 * - Never logs the request body or headers (no logging interceptor).
 * - Maps HTTP errors to typed [AppError]s.
 */
class OpenAIClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // per-call timeout drives the pace
        .writeTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build(),
) {
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        encodeDefaults = true
    }

    /** Non-streaming completion. Used for Test Connection and simple chat. */
    suspend fun chat(endpoint: OpenAIEndpoint, messages: List<ChatMessage>, tools: List<ToolSpec>? = null): ChatResponse {
        val body = ChatRequest(
            model = endpoint.model,
            messages = messages,
            temperature = endpoint.temperature,
            maxTokens = endpoint.maxTokens,
            stream = false,
            tools = tools,
        )
        return executeJson(endpoint, body) { response, responseBody ->
            val text = responseBody.string()
            val parsed = try {
                json.decodeFromString<ChatResponse>(text)
            } catch (e: Exception) {
                throw AppError.Parse(cause = e)
            }
            parsed.error?.let { throw mapApiError(it, response.code) }
            parsed
        }
    }

    /**
     * Streaming completion. [onDelta] receives every content fragment and
     * [onToolDelta] receives the partial tool-call accumulator as it grows.
     */
    suspend fun streamChat(
        endpoint: OpenAIEndpoint,
        messages: List<ChatMessage>,
        tools: List<ToolSpec>? = null,
        onDelta: (String) -> Unit = {},
        onToolDelta: (ToolCallAccumulator) -> Unit = {},
    ): StreamOutcome {
        val body = ChatRequest(
            model = endpoint.model,
            messages = messages,
            temperature = endpoint.temperature,
            maxTokens = endpoint.maxTokens,
            stream = true,
            tools = tools,
        )
        val accumulator = ToolCallAccumulator()
        val content = StringBuilder()

        executeStream(endpoint, body) { data ->
            val chunk = try {
                json.decodeFromString<ChatResponse>(data)
            } catch (e: Exception) {
                return@executeStream // skip malformed / partial keep-alive chunk
            }
            chunk.error?.let { throw mapApiError(it, 200) }
            for (choice in chunk.choices) {
                val delta = choice.delta ?: continue
                delta.content?.let {
                    content.append(it)
                    onDelta(it)
                }
                delta.toolCalls?.forEach { t ->
                    accumulator.merge(t)
                    onToolDelta(accumulator)
                }
            }
        }
        return StreamOutcome(
            content = content.toString(),
            toolCalls = accumulator.finish(),
            finishReason = null,
        )
    }

    private suspend fun executeJson(
        endpoint: OpenAIEndpoint,
        body: ChatRequest,
        block: (okhttp3.Response, okhttp3.ResponseBody) -> ChatResponse,
    ): ChatResponse {
        val call = newCall(endpoint, body)
        return call.executeWithCancellation { response ->
            val responseBody = response.body ?: throw AppError.Parse()
            if (!response.isSuccessful) {
                val errText = try { responseBody.string() } catch (e: IOException) { "" }
                throw mapHttpError(response.code, errText)
            }
            block(response, responseBody)
        }
    }

    private suspend fun executeStream(endpoint: OpenAIEndpoint, body: ChatRequest, onData: (String) -> Unit) {
        val call = newCall(endpoint, body)
        call.executeWithCancellation { response ->
            val responseBody = response.body ?: throw AppError.Parse()
            if (!response.isSuccessful) {
                val errText = try { responseBody.string() } catch (e: IOException) { "" }
                throw mapHttpError(response.code, errText)
            }
            try {
                SseParser.read(responseBody, onData)
            } catch (e: IOException) {
                if (!currentCoroutineContext().isActive) throw CancellationException("cancelled", e)
                throw SseParser.mapIoError(e)
            }
        }
    }

    private fun newCall(endpoint: OpenAIEndpoint, body: ChatRequest): okhttp3.Call {
        val jsonBody = json.encodeToString(ChatRequest.serializer(), body)
        val builder = Request.Builder()
            .url(endpoint.chatCompletionsUrl)
            .header("Authorization", "Bearer ${endpoint.apiKey}")
            .header("Content-Type", "application/json")
            .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
        endpoint.extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        val call = client.newCall(builder.build())
        call.timeout().timeout(endpoint.timeoutSeconds, TimeUnit.SECONDS)
        return call
    }

    private fun mapHttpError(code: Int, body: String): AppError {
        val apiError = try {
            json.decodeFromString<ApiError>(body)
        } catch (e: Exception) {
            ApiError(message = null)
        }
        return mapApiError(apiError, code)
    }

    private fun mapApiError(error: ApiError, code: Int): AppError {
        val detail = error.message?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""
        return when (code) {
            400 -> AppError.BadRequest(message = "Bad request (400)$detail")
            401 -> AppError.Auth(message = "Authentication failed (401)$detail")
            403 -> AppError.Forbidden(message = "Forbidden (403)$detail")
            404 -> AppError.NotFound(message = "Not found (404)$detail")
            429 -> AppError.RateLimited(message = "Rate limited (429)$detail")
            in 500..599 -> AppError.Server(message = "Server error ($code)$detail")
            else -> AppError.Network(message = "Request failed (HTTP $code)$detail")
        }
    }
}

/** Accumulates tool-call deltas (indexed fragments) into complete calls. */
class ToolCallAccumulator {
    private val partials = LinkedHashMap<Int, MutableToolCall>()

    fun merge(delta: DeltaToolCall) {
        val entry = partials.getOrPut(delta.index) { MutableToolCall() }
        delta.id?.let { entry.id = it }
        delta.function?.name?.let { entry.name = it }
        delta.function?.arguments?.let { entry.arguments.append(it) }
    }

    /** Returns complete tool calls or null when the model produced none. */
    fun finish(): List<ToolCall>? {
        if (partials.isEmpty()) return null
        return partials.values.map { tc ->
            ToolCall(
                id = tc.id.ifBlank { "call_${tc.name}" },
                function = ToolCallFunction(name = tc.name, arguments = tc.arguments.toString()),
            )
        }
    }

    private class MutableToolCall {
        var id: String = ""
        var name: String = ""
        val arguments: StringBuilder = StringBuilder()
    }
}

data class StreamOutcome(
    val content: String,
    val toolCalls: List<ToolCall>?,
    val finishReason: String?,
)
