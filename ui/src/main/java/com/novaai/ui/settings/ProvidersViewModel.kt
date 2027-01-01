package com.novaai.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novaai.core.util.AppError
import com.novaai.providers.ProviderConfig
import com.novaai.providers.ProviderRepository
import com.novaai.settings.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class TestStatus {
    object Idle : TestStatus()
    object Running : TestStatus()
    data class Success(val reply: String) : TestStatus()
    data class Failed(val message: String) : TestStatus()
}

class ProvidersViewModel(
    private val repository: ProviderRepository,
    private val settings: AppSettings,
) : ViewModel() {

    val providers: StateFlow<List<ProviderConfig>> =
        repository.providers.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _testStatus = MutableStateFlow<TestStatus>(TestStatus.Idle)
    val testStatus = _testStatus.asStateFlow()

    val defaultProviderId: StateFlow<Long?> =
        settings.defaultProviderId.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun toggleEnabled(provider: ProviderConfig, enabled: Boolean) {
        viewModelScope.launch { repository.setEnabled(provider.id, enabled) }
    }

    fun delete(provider: ProviderConfig) {
        viewModelScope.launch { repository.delete(provider.id) }
    }

    fun setDefault(providerId: Long?) {
        viewModelScope.launch { settings.setDefaultProviderId(providerId) }
    }

    fun test(config: ProviderConfig, apiKey: String) {
        _testStatus.value = TestStatus.Running
        viewModelScope.launch {
            _testStatus.value = try {
                val reply = repository.testConnection(config, apiKey)
                TestStatus.Success(reply)
            } catch (e: AppError) {
                TestStatus.Failed(e.userMessage)
            } catch (e: Exception) {
                TestStatus.Failed(e.message ?: "Connection failed")
            }
        }
    }
}
