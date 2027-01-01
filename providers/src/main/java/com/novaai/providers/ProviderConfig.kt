package com.novaai.providers

import com.novaai.database.entity.ProviderEntity
import com.novaai.network.model.OpenAIEndpoint
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Provider domain model. The API key is never exposed - [apiKey] is only
 * available after decrypting from the keystore.
 */
@Serializable
data class ProviderConfig(
    val id: Long = 0,
    val name: String,
    val baseUrl: String,
    val model: String,
    val temperature: Double = 0.7,
    val maxTokens: Int? = null,
    val timeoutSeconds: Long = 120,
    val streamEnabled: Boolean = true,
    val agentModeEnabled: Boolean = true,
    val customHeaders: Map<String, String> = emptyMap(),
    val enabled: Boolean = true,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
) {
    /** Builds a network endpoint using the (decrypted) key. */
    fun toEndpoint(apiKey: String) = OpenAIEndpoint(
        baseUrl = baseUrl,
        apiKey = apiKey,
        model = model,
        extraHeaders = customHeaders,
        temperature = temperature,
        maxTokens = maxTokens,
        timeoutSeconds = timeoutSeconds,
        stream = streamEnabled,
    )

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromEntity(entity: ProviderEntity): ProviderConfig {
            val headers = try {
                json.decodeFromString<JsonObject>(entity.customHeadersJson)
                    .mapValues { it.value.toString().trim('"') }
            } catch (e: Exception) {
                emptyMap()
            }
            return ProviderConfig(
                id = entity.id,
                name = entity.name,
                baseUrl = entity.baseUrl,
                model = entity.model,
                temperature = entity.temperature,
                maxTokens = entity.maxTokens,
                timeoutSeconds = entity.timeoutSeconds,
                streamEnabled = entity.streamEnabled,
                agentModeEnabled = entity.agentModeEnabled,
                customHeaders = headers,
                enabled = entity.enabled,
                createdAt = entity.createdAt,
                updatedAt = entity.updatedAt,
            )
        }
    }
}
