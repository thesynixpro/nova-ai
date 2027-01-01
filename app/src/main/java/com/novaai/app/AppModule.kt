package com.novaai.app

import android.content.Context
import com.novaai.agenttools.AgentToolRegistry
import com.novaai.agenttools.BackupStore
import com.novaai.chat.ChatRepository
import com.novaai.database.AppDatabase
import com.novaai.engine.AgentEngine
import com.novaai.network.OpenAIClient
import com.novaai.providers.ProviderRepository
import com.novaai.settings.AppSettings
import com.novaai.core.security.KeystoreCrypto
import com.novaai.ui.chat.AgentLog
import com.novaai.ui.chat.ChatViewModel
import com.novaai.ui.editor.EditorSession
import com.novaai.ui.settings.ProvidersViewModel
import com.novaai.ui.settings.SettingsViewModel
import com.novaai.ui.workspace.WorkspaceViewModel
import com.novaai.workspace.WorkspaceManager
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module
import java.io.File

val appModule = module {
    single { KeystoreCrypto() }

    single { AppDatabase.get(androidContext()) }
    single { get<AppDatabase>().providerDao() }
    single { get<AppDatabase>().conversationDao() }
    single { get<AppDatabase>().messageDao() }

    single { OpenAIClient() }
    single {
        ProviderRepository(
            dao = get(),
            crypto = get(),
            client = get(),
        )
    }
    single { AppSettings(androidContext()) }
    single { WorkspaceManager(androidContext()) }
    single {
        BackupStore(File(androidContext().filesDir, "novaai_backups"))
    }
    single { AgentToolRegistry() }
    single {
        AgentEngine(
            client = get(),
            registry = get(),
            workspace = get(),
            backups = get(),
        )
    }
    single { ChatRepository(conversationDao = get(), messageDao = get()) }
    single { AgentLog() }

    viewModel { ChatViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { WorkspaceViewModel(get(), get()) }
    viewModel { EditorSession() }
    viewModel { ProvidersViewModel(get(), get()) }
    viewModel { SettingsViewModel(get(), get(), get(), get(), get<Context>()) }
}
