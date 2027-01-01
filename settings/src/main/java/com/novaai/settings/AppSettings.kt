package com.novaai.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "novaai_settings")

/**
 * User preferences persisted with DataStore. Used for defaults, appearance,
 * editor and network settings.
 */
class AppSettings(private val context: Context) {

    companion object {
        private val KEY_DEFAULT_PROVIDER_ID = longPreferencesKey("default_provider_id")
        private val KEY_REDUCED_ANIMATIONS = booleanPreferencesKey("reduced_animations")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode") // dark | light | system
        private val KEY_ACCENT = stringPreferencesKey("accent")
        private val KEY_EDITOR_FONT_SIZE = floatPreferencesKey("editor_font_size")
        private val KEY_EDITOR_WORD_WRAP = booleanPreferencesKey("editor_word_wrap")
        private val KEY_EDITOR_LINE_NUMBERS = booleanPreferencesKey("editor_line_numbers")
        private val KEY_EDITOR_TAB_SIZE = intPreferencesKey("editor_tab_size")
        private val KEY_SEND_ON_ENTER = booleanPreferencesKey("send_on_enter")
        private val KEY_CONFIRM_DESTRUCTIVE = booleanPreferencesKey("confirm_destructive")
        private val KEY_HAPTICS = booleanPreferencesKey("haptics")
        private val KEY_TEMPERATURE = doublePreferencesKey("default_temperature")
        private val KEY_MAX_TOKENS = intPreferencesKey("default_max_tokens")
        private val KEY_TIMEOUT = longPreferencesKey("default_timeout_seconds")
        private val KEY_AGENT_MAX_STEPS = intPreferencesKey("agent_max_steps")
        private val KEY_SHOW_CODE_PREVIEWS = booleanPreferencesKey("show_code_previews")
        private val KEY_ACTIVITY_LOG = booleanPreferencesKey("activity_log_enabled")
    }

    val defaultProviderId: Flow<Long?> =
        context.dataStore.data.map { it[KEY_DEFAULT_PROVIDER_ID] }
    val reducedAnimations: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_REDUCED_ANIMATIONS] ?: false }
    val themeMode: Flow<String> =
        context.dataStore.data.map { it[KEY_THEME_MODE] ?: "dark" }
    val accent: Flow<String> =
        context.dataStore.data.map { it[KEY_ACCENT] ?: "neon" }
    val editorFontSize: Flow<Float> =
        context.dataStore.data.map { it[KEY_EDITOR_FONT_SIZE] ?: 14f }
    val editorWordWrap: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_EDITOR_WORD_WRAP] ?: true }
    val editorLineNumbers: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_EDITOR_LINE_NUMBERS] ?: true }
    val editorTabSize: Flow<Int> =
        context.dataStore.data.map { it[KEY_EDITOR_TAB_SIZE] ?: 4 }
    val sendOnEnter: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_SEND_ON_ENTER] ?: true }
    val confirmDestructive: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_CONFIRM_DESTRUCTIVE] ?: true }
    val haptics: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_HAPTICS] ?: true }
    val temperature: Flow<Double> =
        context.dataStore.data.map { it[KEY_TEMPERATURE] ?: 0.7 }
    val maxTokens: Flow<Int?> =
        context.dataStore.data.map { it[KEY_MAX_TOKENS] }
    val timeoutSeconds: Flow<Long> =
        context.dataStore.data.map { it[KEY_TIMEOUT] ?: 120L }
    val agentMaxSteps: Flow<Int> =
        context.dataStore.data.map { it[KEY_AGENT_MAX_STEPS] ?: 20 }
    val showCodePreviews: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_SHOW_CODE_PREVIEWS] ?: true }
    val activityLogEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_ACTIVITY_LOG] ?: true }

    suspend fun setDefaultProviderId(id: Long?) =
        context.dataStore.edit {
            if (id != null) it[KEY_DEFAULT_PROVIDER_ID] = id else it.remove(KEY_DEFAULT_PROVIDER_ID)
        }

    suspend fun setReducedAnimations(v: Boolean) =
        context.dataStore.edit { it[KEY_REDUCED_ANIMATIONS] = v }

    suspend fun setThemeMode(v: String) =
        context.dataStore.edit { it[KEY_THEME_MODE] = v }

    suspend fun setAccent(v: String) =
        context.dataStore.edit { it[KEY_ACCENT] = v }

    suspend fun setEditorFontSize(v: Float) =
        context.dataStore.edit { it[KEY_EDITOR_FONT_SIZE] = v }

    suspend fun setEditorWordWrap(v: Boolean) =
        context.dataStore.edit { it[KEY_EDITOR_WORD_WRAP] = v }

    suspend fun setEditorLineNumbers(v: Boolean) =
        context.dataStore.edit { it[KEY_EDITOR_LINE_NUMBERS] = v }

    suspend fun setEditorTabSize(v: Int) =
        context.dataStore.edit { it[KEY_EDITOR_TAB_SIZE] = v }

    suspend fun setSendOnEnter(v: Boolean) =
        context.dataStore.edit { it[KEY_SEND_ON_ENTER] = v }

    suspend fun setConfirmDestructive(v: Boolean) =
        context.dataStore.edit { it[KEY_CONFIRM_DESTRUCTIVE] = v }

    suspend fun setHaptics(v: Boolean) =
        context.dataStore.edit { it[KEY_HAPTICS] = v }

    suspend fun setTemperature(v: Double) =
        context.dataStore.edit { it[KEY_TEMPERATURE] = v }

    suspend fun setMaxTokens(v: Int?) =
        context.dataStore.edit {
            if (v != null) it[KEY_MAX_TOKENS] = v else it.remove(KEY_MAX_TOKENS)
        }

    suspend fun setTimeoutSeconds(v: Long) =
        context.dataStore.edit { it[KEY_TIMEOUT] = v }

    suspend fun setAgentMaxSteps(v: Int) =
        context.dataStore.edit { it[KEY_AGENT_MAX_STEPS] = v }

    suspend fun setShowCodePreviews(v: Boolean) =
        context.dataStore.edit { it[KEY_SHOW_CODE_PREVIEWS] = v }

    suspend fun setActivityLogEnabled(v: Boolean) =
        context.dataStore.edit { it[KEY_ACTIVITY_LOG] = v }

    /** Snapshot of the whole settings for the editor/settings screens. */
    suspend fun snapshot(): SettingsSnapshot = SettingsSnapshot(
        defaultProviderId = defaultProviderId.first(),
        reducedAnimations = reducedAnimations.first(),
        themeMode = themeMode.first(),
        accent = accent.first(),
        editorFontSize = editorFontSize.first(),
        editorWordWrap = editorWordWrap.first(),
        editorLineNumbers = editorLineNumbers.first(),
        editorTabSize = editorTabSize.first(),
        sendOnEnter = sendOnEnter.first(),
        confirmDestructive = confirmDestructive.first(),
        haptics = haptics.first(),
        temperature = temperature.first(),
        maxTokens = maxTokens.first(),
        timeoutSeconds = timeoutSeconds.first(),
        agentMaxSteps = agentMaxSteps.first(),
        showCodePreviews = showCodePreviews.first(),
        activityLogEnabled = activityLogEnabled.first(),
    )
}

data class SettingsSnapshot(
    val defaultProviderId: Long?,
    val reducedAnimations: Boolean,
    val themeMode: String,
    val accent: String,
    val editorFontSize: Float,
    val editorWordWrap: Boolean,
    val editorLineNumbers: Boolean,
    val editorTabSize: Int,
    val sendOnEnter: Boolean,
    val confirmDestructive: Boolean,
    val haptics: Boolean,
    val temperature: Double,
    val maxTokens: Int?,
    val timeoutSeconds: Long,
    val agentMaxSteps: Int,
    val showCodePreviews: Boolean,
    val activityLogEnabled: Boolean,
)
