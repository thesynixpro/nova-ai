package com.novaai.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "providers")
data class ProviderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val baseUrl: String,
    /** AES-GCM encrypted with the Android Keystore key. */
    val apiKeyEncrypted: String,
    val model: String,
    val temperature: Double = 0.7,
    val maxTokens: Int? = null,
    val timeoutSeconds: Long = 120,
    val streamEnabled: Boolean = true,
    /** When true the agent tool loop is active for this provider. */
    val agentModeEnabled: Boolean = true,
    /** JSON object of extra HTTP headers. */
    val customHeadersJson: String = "{}",
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
