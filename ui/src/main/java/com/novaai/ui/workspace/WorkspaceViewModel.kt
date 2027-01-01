package com.novaai.ui.workspace

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novaai.agenttools.BackupStore
import com.novaai.core.model.FileEntry
import com.novaai.core.model.WorkspacePath
import com.novaai.core.util.AppError
import com.novaai.workspace.SearchHit
import com.novaai.workspace.WorkspaceManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WorkspaceViewModel(
    private val workspaceManager: WorkspaceManager,
    private val backups: BackupStore,
) : ViewModel() {

    private val _workspaceUri = MutableStateFlow<String?>(null)
    val workspaceUri = _workspaceUri.asStateFlow()

    private val _currentDir = MutableStateFlow("")
    val currentDir = _currentDir.asStateFlow()

    private val _entries = MutableStateFlow<List<FileEntry>>(emptyList())
    val entries = _entries.asStateFlow()

    private val _searchMode = MutableStateFlow(false)
    val searchMode = _searchMode.asStateFlow()

    private val _searchResults = MutableStateFlow<List<FileEntry>>(emptyList())
    val searchResults = _searchResults.asStateFlow()

    private val _contentHits = MutableStateFlow<List<SearchHit>>(emptyList())
    val contentHits = _contentHits.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    private val _recent = MutableStateFlow<List<String>>(emptyList())
    val recent = _recent.asStateFlow()

    private var loadJob: Job? = null

    val uri: Uri?
        get() = _workspaceUri.value?.let { Uri.parse(it) }

    fun setWorkspace(uriString: String?, persist: Boolean = true) {
        _workspaceUri.value = uriString
        if (uriString != null && persist) {
            workspaceManager.persistPermission(Uri.parse(uriString))
        }
        _currentDir.value = ""
        refresh()
    }

    fun navigateTo(dir: String) {
        _currentDir.value = dir
        refresh()
    }

    fun navigateUp() {
        val dir = _currentDir.value
        val parent = dir.substringBeforeLast('/', "")
        _currentDir.value = parent
        refresh()
    }

    fun refresh() {
        val uri = uri ?: return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try {
                _entries.value = workspaceManager.listDirectory(uri, _currentDir.value)
            } catch (e: AppError) {
                _error.value = e.userMessage
            } finally {
                _busy.value = false
            }
        }
    }

    fun enterSearch(mode: Boolean) {
        _searchMode.value = mode
        if (!mode) {
            _searchResults.value = emptyList()
            _contentHits.value = emptyList()
        }
    }

    fun search(query: String) {
        val uri = uri ?: return
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            _contentHits.value = emptyList()
            return
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _busy.value = true
            try {
                if (_searchMode.value) {
                    _contentHits.value = workspaceManager.searchInFiles(uri, query, 80)
                    _searchResults.value = emptyList()
                } else {
                    _searchResults.value = workspaceManager.searchFiles(uri, query, 120)
                    _contentHits.value = emptyList()
                }
            } catch (e: AppError) {
                _error.value = e.userMessage
            } finally {
                _busy.value = false
            }
        }
    }

    fun createFile(relPath: String, content: String = "") {
        val uri = uri ?: return
        viewModelScope.launch {
            try {
                val full = joinPath(_currentDir.value, relPath)
                workspaceManager.createFile(uri, full, content)
                refresh()
            } catch (e: AppError) {
                _error.value = e.userMessage
            }
        }
    }

    fun createDirectory(relPath: String) {
        val uri = uri ?: return
        viewModelScope.launch {
            try {
                val full = joinPath(_currentDir.value, relPath)
                workspaceManager.createDirectory(uri, full)
                refresh()
            } catch (e: AppError) {
                _error.value = e.userMessage
            }
        }
    }

    fun rename(relPath: String, newName: String) {
        val uri = uri ?: return
        viewModelScope.launch {
            try {
                workspaceManager.rename(uri, relPath, newName)
                refresh()
            } catch (e: AppError) {
                _error.value = e.userMessage
            }
        }
    }

    fun delete(relPath: String) {
        val uri = uri ?: return
        viewModelScope.launch {
            try {
                // snapshot for undo before deleting
                val isDir = workspaceManager.isDirectory(uri, relPath)
                if (!isDir) {
                    try {
                        val read = workspaceManager.read(uri, relPath)
                        backups.snapshot(relPath, read.content)
                    } catch (e: Exception) { /* best effort */ }
                }
                workspaceManager.delete(uri, relPath)
                refresh()
            } catch (e: AppError) {
                _error.value = e.userMessage
            }
        }
    }

    /** Marks a file as recently opened (most recent first). */
    fun recordRecent(path: String) {
        _recent.value = (listOf(path) + _recent.value.filter { it != path }).take(12)
    }

    fun dismissError() {
        _error.value = null
    }

    /** The relative path the chat layer should attach. */
    fun attachPath(relPath: String): String = relPath

    private fun joinPath(dir: String, name: String): String =
        if (dir.isEmpty()) WorkspacePath.require(name).relative
        else WorkspacePath.require("$dir/${WorkspacePath.require(name).relative}").relative
}

/** Simple file-type icons: colored tile + extension label. */
object FileIcon {
    data class Style(val color: Long, val label: String)

    private val colors = mapOf(
        "kt" to 0xFFB388FF, "kts" to 0xFFB388FF, "java" to 0xFFFF7043,
        "js" to 0xFFFFD54F, "ts" to 0xFF64B5F6, "py" to 0xFF4DD0E1,
        "json" to 0xFFA5D6A7, "xml" to 0xFFFF8A65, "html" to 0xFFFF7043,
        "css" to 0xFF42A5F5, "md" to 0xFF90A4AE, "yml" to 0xFFEF5350,
        "yaml" to 0xFFEF5350, "go" to 0xFF4DD0E1, "rs" to 0xFFF48FB1,
        "c" to 0xFF7E9BF5, "h" to 0xFF7E9BF5, "cpp" to 0xFF7E9BF5,
        "hpp" to 0xFF7E9BF5, "dart" to 0xFF4FC3F7, "php" to 0xFF7986CB,
        "sql" to 0xFFFFCC80, "sh" to 0xFF81C784, "toml" to 0xFFBCAAA4,
        "gradle" to 0xFF80CBC4, "properties" to 0xFFA1887F, "txt" to 0xFF9E9E9E,
        "log" to 0xFF8D6E63, "png" to 0xFF80DEEA, "jpg" to 0xFF80DEEA,
        "jpeg" to 0xFF80DEEA, "svg" to 0xFF80DEEA, "pdf" to 0xFFEF5350,
    )

    fun forFile(name: String): Style {
        val ext = name.substringAfterLast('.', "").lowercase()
        val color = colors[ext] ?: 0xFF9E9E9E
        val label = when (ext) {
            "kt", "kts" -> "KT"
            "java" -> "JA"
            "js" -> "JS"
            "ts" -> "TS"
            "py" -> "PY"
            "json" -> "{}"
            "xml" -> "</>"
            "html" -> "<>"
            "css" -> "#"
            "md" -> "MD"
            "yml", "yaml" -> "YM"
            "go" -> "GO"
            "rs" -> "RS"
            "cpp", "c", "h", "hpp" -> "C++"
            "dart" -> "DA"
            "php" -> "PHP"
            "sql" -> "SQL"
            "sh" -> "sh"
            "gradle" -> "GR"
            "toml" -> "TOML"
            "properties" -> "PR"
            "log" -> "LOG"
            "txt" -> "TXT"
            else -> ext.take(3).uppercase()
        }
        return Style(color, label)
    }
}
