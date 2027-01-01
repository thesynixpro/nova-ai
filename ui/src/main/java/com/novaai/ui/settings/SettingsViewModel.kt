package com.novaai.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novaai.agenttools.BackupStore
import com.novaai.chat.ChatRepository
import com.novaai.database.AppDatabase
import com.novaai.settings.AppSettings
import com.novaai.settings.SettingsSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settings: AppSettings,
    private val chatRepository: ChatRepository,
    private val database: AppDatabase,
    private val backups: BackupStore,
    private val context: Context,
) : ViewModel() {

    private val _snapshot = MutableStateFlow(initialSnapshot())
    val snapshot: StateFlow<SettingsSnapshot> = _snapshot.asStateFlow()

    private val _flash = MutableStateFlow<String?>(null)
    val flash = _flash.asStateFlow()

    init {
        refreshSnapshot()
    }

    private fun refreshSnapshot() {
        viewModelScope.launch {
            _snapshot.value = try {
                settings.snapshot()
            } catch (e: Exception) {
                initialSnapshot()
            }
        }
    }

    fun setReducedAnimations(v: Boolean) = launch { settings.setReducedAnimations(v); refreshSnapshot() }
    fun setThemeMode(v: String) = launch { settings.setThemeMode(v); refreshSnapshot() }
    fun setHaptics(v: Boolean) = launch { settings.setHaptics(v); refreshSnapshot() }
    fun setEditorWordWrap(v: Boolean) = launch { settings.setEditorWordWrap(v); refreshSnapshot() }
    fun setEditorLineNumbers(v: Boolean) = launch { settings.setEditorLineNumbers(v); refreshSnapshot() }
    fun setConfirmDestructive(v: Boolean) = launch { settings.setConfirmDestructive(v); refreshSnapshot() }
    fun setSendOnEnter(v: Boolean) = launch { settings.setSendOnEnter(v); refreshSnapshot() }
    fun setShowCodePreviews(v: Boolean) = launch { settings.setShowCodePreviews(v); refreshSnapshot() }
    fun setActivityLogEnabled(v: Boolean) = launch { settings.setActivityLogEnabled(v); refreshSnapshot() }
    fun setFontSize(v: Float) = launch { settings.setEditorFontSize(v); refreshSnapshot() }
    fun setAgentMaxSteps(v: Int) = launch { settings.setAgentMaxSteps(v); refreshSnapshot() }

    fun clearAllConversations() {
        launch {
            database.conversationDao().getAll().forEach { chatRepository.delete(it.id) }
            _flash.value = "All conversations cleared"
        }
    }

    fun wipeAll() {
        launch {
            context.deleteDatabase("novaai.db")
            backups.clear()
            context.getSharedPreferences("novaai_settings", Context.MODE_PRIVATE).edit().clear().apply()
            _flash.value = "All local data deleted"
        }
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private fun initialSnapshot(): SettingsSnapshot = SettingsSnapshot(
        defaultProviderId = null, reducedAnimations = false, themeMode = "dark", accent = "neon",
        editorFontSize = 14f, editorWordWrap = true, editorLineNumbers = true, editorTabSize = 4,
        sendOnEnter = true, confirmDestructive = true, haptics = true, temperature = 0.7,
        maxTokens = null, timeoutSeconds = 120, agentMaxSteps = 20, showCodePreviews = true,
        activityLogEnabled = true,
    )
}
