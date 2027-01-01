package com.novaai.chat

import com.novaai.database.dao.ConversationDao
import com.novaai.database.dao.MessageDao
import com.novaai.database.entity.ConversationEntity
import com.novaai.database.entity.MessageEntity
import com.novaai.network.model.ChatMessage
import kotlinx.coroutines.flow.Flow

/**
 * Conversation + message persistence. Keeps chat history local to the device.
 */
class ChatRepository(
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao,
) {

    fun observeConversations(): Flow<List<ConversationEntity>> = conversationDao.observeAll()

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> = messageDao.observeForConversation(conversationId)

    fun observeConversation(conversationId: Long): Flow<ConversationEntity?> = conversationDao.observeById(conversationId)

    suspend fun getConversation(id: Long): ConversationEntity? = conversationDao.getById(id)

    suspend fun createConversation(
        title: String,
        providerId: Long?,
        model: String?,
        workspaceUri: String?,
    ): Long = conversationDao.insert(
        ConversationEntity(
            title = title,
            providerId = providerId,
            model = model,
            workspaceUri = workspaceUri,
        ),
    )

    suspend fun updateWorkspace(conversationId: Long, uri: String?) {
        val current = conversationDao.getById(conversationId) ?: return
        conversationDao.update(current.copy(workspaceUri = uri, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateProvider(conversationId: Long, providerId: Long?, model: String?) {
        val current = conversationDao.getById(conversationId) ?: return
        conversationDao.update(current.copy(providerId = providerId, model = model, updatedAt = System.currentTimeMillis()))
    }

    suspend fun rename(conversationId: Long, title: String) {
        val current = conversationDao.getById(conversationId) ?: return
        conversationDao.update(current.copy(title = title.take(80), updatedAt = System.currentTimeMillis()))
    }

    suspend fun delete(conversationId: Long) {
        conversationDao.getById(conversationId)?.let { conversationDao.delete(it) }
    }

    suspend fun clear(conversationId: Long) = messageDao.deleteForConversation(conversationId)

    suspend fun addUserMessage(conversationId: Long, content: String, attachments: List<String>): MessageEntity {
        val entity = MessageEntity(
            conversationId = conversationId,
            role = "user",
            content = content,
            attachmentsJson = attachments.joinToString(prefix = "[", postfix = "]") { "\"$it\"" },
        )
        messageDao.insert(entity)
        touch(conversationId)
        return entity
    }

    suspend fun addAssistantMessage(conversationId: Long, content: String): MessageEntity {
        val entity = MessageEntity(
            conversationId = conversationId,
            role = "assistant",
            content = content,
        )
        messageDao.insert(entity)
        touch(conversationId)
        return entity
    }

    suspend fun deleteMessage(id: Long) = messageDao.deleteById(id)

    /** Messages in API order, mapped to OpenAI ChatMessages (attachments are skipped). */
    suspend fun historyForApi(conversationId: Long): List<ChatMessage> =
        messageDao.getForConversation(conversationId).mapNotNull { m ->
            when (m.role) {
                "user" -> ChatMessage.user(m.content)
                "assistant" -> ChatMessage.assistant(text = m.content)
                "system" -> ChatMessage.system(m.content)
                else -> null
            }
        }

    private suspend fun touch(conversationId: Long) {
        val current = conversationDao.getById(conversationId) ?: return
        conversationDao.update(current.copy(updatedAt = System.currentTimeMillis()))
    }
}
