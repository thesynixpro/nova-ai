package com.novaai.network.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Everything needed to talk to one OpenAI-compatible endpoint. The providers
 * module builds this from a stored provider (decrypting the API key).
 */
data class OpenAIEndpoint(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val extraHeaders: Map<String, String> = emptyMap(),
    val temperature: Double = 0.7,
    val maxTokens: Int? = null,
    val timeoutSeconds: Long = 120,
    val stream: Boolean = true,
) {
    /** Normalizes the base URL and returns the chat completions endpoint. */
    val chatCompletionsUrl: String
        get() {
            var url = baseUrl.trim().trimEnd('/')
            if (url.endsWith("/chat/completions")) return url
            if (url.endsWith("/chat/completions/")) return url.trimEnd('/')
            return "$url/chat/completions"
        }
}

@Serializable
data class ChatMessage(
    val role: String,
    val content: String? = null,
    @SerialName("tool_call_id") val toolCallId: String? = null,
    @SerialName("tool_calls") val toolCalls: List<ToolCall>? = null,
    val name: String? = null,
) {
    companion object {
        fun system(text: String) = ChatMessage(role = "system", content = text)
        fun user(text: String) = ChatMessage(role = "user", content = text)
        fun assistant(text: String? = null, toolCalls: List<ToolCall>? = null) =
            ChatMessage(role = "assistant", content = text, toolCalls = toolCalls)
        fun toolResult(toolCallId: String, content: String) =
            ChatMessage(role = "tool", content = content, toolCallId = toolCallId)
    }
}

@Serializable
data class ToolCall(
    val id: String,
    val type: String = "function",
    val function: ToolCallFunction,
)

@Serializable
data class ToolCallFunction(
    val name: String,
    val arguments: String,
)

@Serializable
data class ToolSpec(
    val type: String = "function",
    val function: FunctionSpec,
)

@Serializable
data class FunctionSpec(
    val name: String,
    val description: String,
    val parameters: JsonObject,
)

@Serializable
data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val temperature: Double = 0.7,
    @SerialName("max_tokens") val maxTokens: Int? = null,
    val stream: Boolean = false,
    val tools: List<ToolSpec>? = null,
    @SerialName("tool_choice") val toolChoice: JsonElement? = null,
)

@Serializable
data class ChatResponse(
    val id: String? = null,
    val choices: List<Choice> = emptyList(),
    val error: ApiError? = null,
    val usage: Usage? = null,
)

@Serializable
data class Choice(
    val index: Int = 0,
    val message: ResponseMessage? = null,
    val delta: Delta? = null,
    @SerialName("finish_reason") val finishReason: String? = null,
)

@Serializable
data class ResponseMessage(
    val role: String? = null,
    val content: String? = null,
    @SerialName("tool_calls") val toolCalls: List<ToolCall>? = null,
)

@Serializable
data class Delta(
    val role: String? = null,
    val content: String? = null,
    @SerialName("tool_calls") val toolCalls: List<DeltaToolCall>? = null,
)

@Serializable
data class DeltaToolCall(
    val index: Int = 0,
    val id: String? = null,
    val function: DeltaFunction? = null,
)

@Serializable
data class DeltaFunction(
    val name: String? = null,
    val arguments: String? = null,
)

@Serializable
data class ApiError(
    val message: String? = null,
    val type: String? = null,
    val code: String? = null,
)

@Serializable
data class Usage(
    @SerialName("prompt_tokens") val promptTokens: Int? = null,
    @SerialName("completion_tokens") val completionTokens: Int? = null,
    @SerialName("total_tokens") val totalTokens: Int? = null,
)
