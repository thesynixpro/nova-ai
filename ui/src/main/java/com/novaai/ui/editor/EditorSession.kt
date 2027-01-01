package com.novaai.ui.editor

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One open file in the editor tabs. */
data class EditorTab(
    val path: String,
    var content: String,
    var original: String,
    var dirty: Boolean = false,
)

/**
 * Holds the open editor tabs for the whole session. Not tied to Room - tabs
 * are ephemeral; saving persists to the workspace.
 */
class EditorSession : ViewModel() {

    private val _tabs = MutableStateFlow<List<EditorTab>>(emptyList())
    val tabs: StateFlow<List<EditorTab>> = _tabs.asStateFlow()

    private val _activePath = MutableStateFlow<String?>(null)
    val activePath: StateFlow<String?> = _activePath.asStateFlow()

    private val _fontSize = MutableStateFlow(14f)
    val fontSize: StateFlow<Float> = _fontSize.asStateFlow()

    private val _wordWrap = MutableStateFlow(true)
    val wordWrap: StateFlow<Boolean> = _wordWrap.asStateFlow()

    fun open(path: String, content: String) {
        val existing = _tabs.value.firstOrNull { it.path == path }
        if (existing != null) {
            if (!existing.dirty && existing.content != content) {
                existing.content = content
                existing.original = content
            }
            _activePath.value = path
            _tabs.value = _tabs.value.toList()
            return
        }
        _tabs.value = _tabs.value + EditorTab(path = path, content = content, original = content)
        _activePath.value = path
    }

    fun setActive(path: String) {
        _activePath.value = path
    }

    fun updateContent(path: String, content: String) {
        val idx = _tabs.value.indexOfFirst { it.path == path }
        if (idx >= 0) {
            val tab = _tabs.value[idx]
            if (tab.content != content) {
                tab.content = content
                tab.dirty = content != tab.original
                _tabs.value = _tabs.value.toList()
            }
        }
    }

    fun markSaved(path: String) {
        val idx = _tabs.value.indexOfFirst { it.path == path }
        if (idx >= 0) {
            val tab = _tabs.value[idx]
            tab.original = tab.content
            tab.dirty = false
            _tabs.value = _tabs.value.toList()
        }
    }

    fun close(path: String) {
        _tabs.value = _tabs.value.filter { it.path != path }
        if (_activePath.value == path) {
            _activePath.value = _tabs.value.lastOrNull()?.path
        }
    }

    fun closeAll() {
        _tabs.value = emptyList()
        _activePath.value = null
    }

    fun setFontSize(v: Float) {
        _fontSize.value = v.coerceIn(8f, 28f)
    }

    fun toggleWordWrap() {
        _wordWrap.value = !_wordWrap.value
    }

    fun activeTab(): EditorTab? = _tabs.value.firstOrNull { it.path == _activePath.value }
}
