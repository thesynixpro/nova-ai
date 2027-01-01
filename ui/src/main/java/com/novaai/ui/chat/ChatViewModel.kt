package com.novaai.ui.chat

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novaai.agenttools.DestructiveOp
import com.novaai.agenttools.ExecutionPolicy
import com.novaai.agenttools.OpDecision
import com.novaai.chat.ChatRepository
import com.novaai.core.util.AppError
import com.novaai.database.entity.ConversationEntity
import com.novaai.database.entity.MessageEntity
import com.novaai.engine.AgentActivity
import com.novaai.engine.AgentEngine
import com.novaai.engine.AgentEvent
import com.novaai.providers.ProviderConfig
import com.novaai.providers.ProviderRepository
import com.novaai.settings.AppSettings
import com.novaai.workspace.WorkspaceManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives one chat conversation: persistence, streaming, the agent loop and
 * user confirmations for destructive operations.
 */
class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val providerRepository: ProviderRepository,
    private val settings: AppSettings,
    private val engine: AgentEngine,
    private val workspaceManager: WorkspaceManager,
    private val agentLog: AgentLog,
) : ViewModel() {

    private val _conversationId = MutableStateFlow<Long?>(null)
    val conversationId = _conversationId.asStateFlow()

    private val _messages = MutableStateFlow<List<MessageEntity>>(emptyList())
    val messages = _messages.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText = _streamingText.asStateFlow()

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming = _isStreaming.asStateFlow()

    private val _activities = MutableStateFlow<List<AgentActivity>>(emptyList())
    val activities = _activities.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError = _lastError.asStateFlow()

    private val _activeProvider = MutableStateFlow<ProviderConfig?>(null)
    val activeProvider = _activeProvider.asStateFlow()

    private val _workspaceUri = MutableStateFlow<String?>(null)
    val workspaceUri = _workspaceUri.asStateFlow()

    private val _attachments = MutableStateFlow<List<String>>(emptyList())
    val attachments = _attachments.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<DestructiveOp?>(null)
    val pendingConfirmation = _pendingConfirmation.asStateFlow()

    val providers: StateFlow<List<ProviderConfig>> =
        providerRepository.providers.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val conversations: StateFlow<List<ConversationEntity>> =
        chatRepository.observeConversations().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var streamJob: Job? = null
    private var confirmDeferred: CompletableDeferred<OpDecision>? = null
    private var lastRequestId: Long = 0

    fun onConversationChanged(id: Long) {
        _conversationId.value = id
        viewModelScope.launch {
            collectMessages(id)
            val conv = chatRepository.getConversation(id)
            if (conv != null) {
                _workspaceUri.value = conv.workspaceUri
                _activeProvider.value = when {
                    conv.providerId != null -> providerRepository.getById(conv.providerId)
                    else -> providerRepository.getLastEnabled()
                }
            }
            _lastError.value = null
        }
    }

    private suspend fun collectMessages(id: Long) {
        chatRepository.observeMessages(id).collect { list -> _messages.value = list }
    }

    /** Creates a fresh conversation and switches to it. */
    fun newConversation() {
        viewModelScope.launch {
            val provider = _activeProvider.value ?: providerRepository.getLastEnabled()
            val id = chatRepository.createConversation(
                title = "New chat",
                providerId = provider?.id,
                model = provider?.model,
                workspaceUri = _workspaceUri.value,
            )
            _messages.value = emptyList()
            _streamingText.value = ""
            _activities.value = emptyList()
            _lastError.value = null
            _attachments.value = emptyList()
            _conversationId.value = id
            collectMessages(id)
        }
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            chatRepository.delete(id)
            if (_conversationId.value == id) {
                _conversationId.value = null
                _messages.value = emptyList()
            }
        }
    }

    fun renameConversation(id: Long, title: String) {
        viewModelScope.launch { chatRepository.rename(id, title) }
    }

    fun clearConversation(id: Long) {
        viewModelScope.launch { chatRepository.clear(id) }
    }

    fun selectProvider(provider: ProviderConfig) {
        _activeProvider.value = provider
        viewModelScope.launch {
            _conversationId.value?.let { chatRepository.updateProvider(it, provider.id, provider.model) }
        }
    }

    fun setWorkspace(uri: String?) {
        _workspaceUri.value = uri
        viewModelScope.launch {
            _conversationId.value?.let { chatRepository.updateWorkspace(it, uri) }
        }
    }

    fun addAttachment(path: String) {
        if (path !in _attachments.value) _attachments.value = _attachments.value + path
    }

    fun removeAttachment(path: String) {
        _attachments.value = _attachments.value - path
    }

    fun answerConfirmation(allow: Boolean) {
        confirmDeferred?.complete(if (allow) OpDecision.Allow else OpDecision.Deny)
        confirmDeferred = null
        _pendingConfirmation.value = null
    }

    fun dismissError() {
        _lastError.value = null
    }

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _isStreaming.value) return
        viewModelScope.launch {
            val convId = ensureConversation()
            if (convId == null) return@launch
            val provider = _activeProvider.value ?: providerRepository.getLastEnabled()
            if (provider == null) {
                _lastError.value = "No provider configured. Add one in Settings."
                return@launch
            }
            val apiKey = providerRepository.decryptedKey(provider.id)
            if (apiKey.isNullOrBlank()) {
                _lastError.value = "The provider's API key is missing or could not be decrypted."
                return@launch
            }
            chatRepository.addUserMessage(convId, trimmed, _attachments.value)
            val attachNow = _attachments.value
            _attachments.value = emptyList()
            runAgent(convId, provider, apiKey, attachNow)
        }
    }

    fun regenerate() {
        if (_isStreaming.value) return
        viewModelScope.launch {
            val convId = _conversationId.value ?: return@launch
            val provider = _activeProvider.value ?: providerRepository.getLastEnabled() ?: return@launch
            val apiKey = providerRepository.decryptedKey(provider.id) ?: return@launch
            val last = _messages.value.lastOrNull()
            if (last?.role == "assistant") chatRepository.deleteMessage(last.id)
            runAgent(convId, provider, apiKey)
        }
    }

    fun retry() {
        if (_isStreaming.value) return
        viewModelScope.launch {
            val convId = _conversationId.value ?: return@launch
            val provider = _activeProvider.value ?: providerRepository.getLastEnabled() ?: return@launch
            val apiKey = providerRepository.decryptedKey(provider.id) ?: return@launch
            runAgent(convId, provider, apiKey)
        }
    }

    private suspend fun ensureConversation(): Long? {
        _conversationId.value?.let { return it }
        val provider = _activeProvider.value ?: providerRepository.getLastEnabled()
        val id = chatRepository.createConversation(
            title = "New chat",
            providerId = provider?.id,
            model = provider?.model,
            workspaceUri = _workspaceUri.value,
        )
        _conversationId.value = id
        collectMessages(id)
        return id
    }

    private fun runAgent(convId: Long, provider: ProviderConfig, apiKey: String, attachments: List<String> = emptyList()) {
        streamJob?.cancel()
        _isStreaming.value = true
        _lastError.value = null
        _streamingText.value = ""
        _activities.value = emptyList()
        _pendingConfirmation.value = null
        val requestId = ++lastRequestId

        streamJob = viewModelScope.launch {
            val history = chatRepository.historyForApi(convId)
            val uri = _workspaceUri.value?.let { Uri.parse(it) }
            val confirmDeletes = try { settings.confirmDestructive.first() } catch (e: Exception) { true }
            val policy = ConfirmationExecutionPolicy(confirmDeletes)
            try {
                val result = engine.run(
                    provider = provider,
                    apiKey = apiKey,
                    history = history,
                    workspaceUri = uri,
                    attachments = attachments,
                    policy = policy,
                    maxSteps = try { settings.agentMaxSteps.first() } catch (e: Exception) { 20 },
                ) { event -> handleEvent(event) }

                if (requestId != lastRequestId) return@launch
                if (result.content.isNotBlank()) {
                    chatRepository.addAssistantMessage(convId, result.content)
                } else if (result.toolCallsUsed == 0) {
                    _lastError.value = "The provider returned an empty response."
                }
            } catch (e: CancellationException) {
                if (requestId == lastRequestId && _streamingText.value.isNotBlank()) {
                    chatRepository.addAssistantMessage(convId, _streamingText.value)
                }
            } catch (e: Exception) {
                if (requestId == lastRequestId) {
                    _lastError.value = AppError.fromThrowable(e).userMessage
                }
            } finally {
                if (requestId == lastRequestId) {
                    _isStreaming.value = false
                    _streamingText.value = ""
                    _pendingConfirmation.value = null
                }
            }
        }
    }

    private fun handleEvent(event: AgentEvent) {
        when (event) {
            is AgentEvent.Delta -> _streamingText.value += event.text
            is AgentEvent.Activity -> {
                _activities.value = _activities.value + event.activity
                agentLog.add(event.activity)
            }
            is AgentEvent.ToolStarted -> Unit
            is AgentEvent.ToolFinished -> Unit
            is AgentEvent.ToolDenied -> Unit
            is AgentEvent.Error -> _lastError.value = event.error.userMessage
        }
    }

    fun stop() {
        streamJob?.cancel()
        streamJob = null
        answerConfirmation(false)
        val id = _conversationId.value
        if (id != null && _streamingText.value.isNotBlank() && _isStreaming.value) {
            viewModelScope.launch { chatRepository.addAssistantMessage(id, _streamingText.value) }
        }
        _isStreaming.value = false
        _streamingText.value = ""
    }

    /** Execution policy that asks the UI before deletes/renames. */
    private inner class ConfirmationExecutionPolicy(
        private val confirmDeletes: Boolean,
    ) : ExecutionPolicy {
        override suspend fun decide(op: DestructiveOp): OpDecision {
            if (op.kind == "delete" || op.kind == "rename") {
                if (!confirmDeletes) return OpDecision.Allow
                val deferred = CompletableDeferred<OpDecision>()
                confirmDeferred = deferred
                _pendingConfirmation.value = op
                return deferred.await()
            }
            return OpDecision.Allow
        }
    }
}
