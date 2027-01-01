package com.novaai.providers

import com.novaai.core.security.KeystoreCrypto
import com.novaai.core.util.AppError
import com.novaai.database.dao.ProviderDao
import com.novaai.database.entity.ProviderEntity
import com.novaai.network.OpenAIClient
import com.novaai.network.model.ChatMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Owns provider persistence. API keys are encrypted with the keystore before
 * they reach Room and decrypted only at call time - never logged.
 */
class ProviderRepository(
    private val dao: ProviderDao,
    private val crypto: KeystoreCrypto,
    private val client: OpenAIClient,
) {

    val providers: Flow<List<ProviderConfig>> = dao.observeAll().map { list -> list.map { ProviderConfig.fromEntity(it) } }

    suspend fun getById(id: Long): ProviderConfig? = dao.getById(id)?.let { ProviderConfig.fromEntity(it) }

    suspend fun getLastEnabled(): ProviderConfig? = dao.getLastEnabled()?.let { ProviderConfig.fromEntity(it) }

    /** Decrypts and returns the live API key for a provider, or null. */
    suspend fun decryptedKey(providerId: Long): String? =
        dao.getById(providerId)?.apiKeyEncrypted?.let { crypto.decrypt(it) }

    suspend fun upsert(
        name: String,
        baseUrl: String,
        apiKey: String,
        model: String,
        temperature: Double,
        maxTokens: Int?,
        timeoutSeconds: Long,
        streamEnabled: Boolean,
        agentModeEnabled: Boolean,
        customHeaders: Map<String, String>,
        enabled: Boolean,
        existing: ProviderConfig? = null,
    ): Long {
        val encrypted = apiKey.ifBlank {
            // keep the previously stored key when the field was left blank
            existing?.let { dao.getById(it.id)?.apiKeyEncrypted } ?: ""
        }
        val now = System.currentTimeMillis()
        val entity = ProviderEntity(
            id = existing?.id ?: 0,
            name = name.trim(),
            baseUrl = baseUrl.trim().trimEnd('/'),
            apiKeyEncrypted = if (apiKey.isNotBlank()) crypto.encrypt(apiKey) ?: "" else encrypted,
            model = model.trim(),
            temperature = temperature,
            maxTokens = maxTokens,
            timeoutSeconds = timeoutSeconds,
            streamEnabled = streamEnabled,
            agentModeEnabled = agentModeEnabled,
            customHeadersJson = buildHeadersJson(customHeaders),
            enabled = enabled,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        return if (entity.id == 0L) dao.insert(entity) else {
            dao.update(entity)
            entity.id
        }
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        dao.getById(id)?.let { dao.update(it.copy(enabled = enabled, updatedAt = System.currentTimeMillis())) }
    }

    suspend fun delete(id: Long) {
        dao.getById(id)?.let { dao.delete(it) }
    }

    /**
     * Sends a minimal completion to verify URL, key and model.
     * Returns a human-readable confirmation; throws typed [AppError] on failure.
     */
    suspend fun testConnection(config: ProviderConfig, apiKey: String): String {
        if (apiKey.isBlank()) throw AppError.Auth(message = "API key is empty.")
        val response = client.chat(
            endpoint = config.toEndpoint(apiKey),
            messages = listOf(
                ChatMessage.system("You are a connectivity test."),
                ChatMessage.user("Reply with exactly: OK"),
            ),
        )
        val text = response.choices.firstOrNull()?.message?.content
            ?: throw AppError.Parse(message = "Provider returned an empty response.")
        return text.trim().take(60)
    }

    private fun buildHeadersJson(headers: Map<String, String>): String =
        headers.entries.joinToString(prefix = "{", postfix = "}") { (k, v) ->
            "\"${k.replace("\"", "\\\"")}\":\"${v.replace("\"", "\\\"")}\""
        }
}
