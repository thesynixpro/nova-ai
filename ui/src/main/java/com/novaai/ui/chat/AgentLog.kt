package com.novaai.ui.chat

import com.novaai.engine.AgentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Session-scoped log of agent activities, shared between the chat screen
 * (inline cards) and the Activity tab (timeline).
 */
class AgentLog {
    private val _entries = MutableStateFlow<List<AgentActivity>>(emptyList())
    val entries: StateFlow<List<AgentActivity>> = _entries.asStateFlow()

    fun clear() {
        _entries.value = emptyList()
    }

    fun add(activity: AgentActivity) {
        _entries.value = _entries.value + activity
    }
}
