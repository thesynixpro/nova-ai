package com.novaai.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.novaai.providers.ProviderRepository
import com.novaai.ui.activity.ActivityScreen
import com.novaai.ui.chat.AgentLog
import com.novaai.ui.chat.ChatScreen
import com.novaai.ui.chat.ChatViewModel
import com.novaai.ui.chat.ConversationsScreen
import com.novaai.ui.editor.EditorScreen
import com.novaai.ui.editor.EditorSession
import com.novaai.ui.settings.ProviderEditScreen
import com.novaai.ui.settings.ProviderListScreen
import com.novaai.ui.settings.SettingsScreen
import com.novaai.ui.theme.NovaBorder
import com.novaai.ui.theme.NovaPurple
import com.novaai.ui.theme.NovaSurface
import com.novaai.ui.theme.NovaText
import com.novaai.ui.theme.NovaTextFaint
import com.novaai.ui.workspace.WorkspaceScreen
import com.novaai.ui.workspace.WorkspaceViewModel
import com.novaai.workspace.WorkspaceManager
import org.koin.androidx.compose.koinInject
import org.koin.androidx.compose.koinViewModel

private object Routes {
    const val CHAT = "chat"
    const val WORKSPACE = "workspace"
    const val ACTIVITY = "activity"
    const val SETTINGS = "settings"
    const val CONVERSATIONS = "conversations"
    const val PROVIDERS = "providers"
    const val PROVIDER_EDIT = "provider_edit/{providerId}"
    const val EDITOR = "editor"

    val tabs = setOf(CHAT, WORKSPACE, ACTIVITY, SETTINGS)
}

private data class TabSpec(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabSpec(Routes.CHAT, "Chat", Icons.AutoMirrored.Filled.Chat),
    TabSpec(Routes.WORKSPACE, "Files", Icons.Filled.Folder),
    TabSpec(Routes.ACTIVITY, "Agent", Icons.Filled.Memory),
    TabSpec(Routes.SETTINGS, "Settings", Icons.Filled.Settings),
)

@Composable
fun NovaNavHost(
    workspaceManager: WorkspaceManager = koinInject(),
    agentLog: AgentLog = koinInject(),
    providerRepository: ProviderRepository = koinInject(),
) {
    val navController = rememberNavController()
    val chatViewModel: ChatViewModel = koinViewModel()
    val workspaceViewModel: WorkspaceViewModel = koinViewModel()
    val editorSession: EditorSession = koinViewModel()
    val workspaceUri by workspaceViewModel.workspaceUri.collectAsState()

    // SAF workspace picker - persists permission and applies to chat + workspace
    val workspacePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            workspaceManager.persistPermission(uri)
            val uriString = uri.toString()
            chatViewModel.setWorkspace(uriString)
            workspaceViewModel.setWorkspace(uriString)
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in Routes.tabs

    Scaffold(
        containerColor = Color(0xFF0B0B10),
        bottomBar = {
            if (showBottomBar) {
                NovaBottomBar(
                    currentRoute = currentRoute,
                    onSelect = { route -> navController.navigate(route) { popUpTo(Routes.CHAT) { saveState = true }; launchSingleTop = true; restoreState = true } },
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            NavHost(navController = navController, startDestination = Routes.CHAT) {
                composable(Routes.CHAT) {
                    ChatScreen(
                        viewModel = chatViewModel,
                        onOpenConversations = { navController.navigate(Routes.CONVERSATIONS) },
                        onPickWorkspace = { workspacePicker.launch(null) },
                    )
                }
                composable(Routes.WORKSPACE) {
                    WorkspaceScreen(
                        viewModel = workspaceViewModel,
                        onOpenFile = { path ->
                            openFileInEditor(
                                workspaceManager = workspaceManager,
                                workspaceUri = workspaceUri,
                                session = editorSession,
                                path = path,
                                onReady = { navController.navigate(Routes.EDITOR) },
                            )
                        },
                        onPickWorkspace = { workspacePicker.launch(null) },
                    )
                }
                composable(Routes.ACTIVITY) {
                    ActivityScreen(agentLog = agentLog)
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenProviders = { navController.navigate(Routes.PROVIDERS) },
                    )
                }
                composable(Routes.CONVERSATIONS) {
                    ConversationsScreen(
                        onBack = { navController.popBackStack() },
                        onOpen = { id ->
                            chatViewModel.onConversationChanged(id)
                            val uri = chatViewModel.workspaceUri.value
                            workspaceViewModel.setWorkspace(uri)
                            navController.popBackStack()
                        },
                        viewModel = chatViewModel,
                    )
                }
                composable(Routes.PROVIDERS) {
                    ProviderListScreen(
                        onBack = { navController.popBackStack() },
                        onEdit = { provider ->
                            val id = provider?.id ?: -1
                            navController.navigate("provider_edit/$id")
                        },
                    )
                }
                composable(
                    route = Routes.PROVIDER_EDIT,
                    arguments = listOf(navArgument("providerId") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments?.getLong("providerId") ?: -1L
                    val existing = if (id > 0) {
                        // fetched on a background-safe path via repository
                        rememberProvider(providerRepository, id)
                    } else null
                    ProviderEditScreen(
                        existing = existing,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.EDITOR) {
                    EditorScreen(
                        workspaceManager = workspaceManager,
                        workspaceUri = workspaceUri,
                        onBack = { navController.popBackStack() },
                        session = editorSession,
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberProvider(repository: ProviderRepository, id: Long): com.novaai.providers.ProviderConfig? {
    var provider by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.novaai.providers.ProviderConfig?>(null) }
    androidx.compose.runtime.LaunchedEffect(id) {
        provider = repository.getById(id)
    }
    return provider
}

private fun openFileInEditor(
    workspaceManager: WorkspaceManager,
    workspaceUri: String?,
    session: EditorSession,
    path: String,
    onReady: () -> Unit,
) {
    val uri = workspaceUri?.let { android.net.Uri.parse(it) }
    if (uri == null) return
    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
        try {
            val read = workspaceManager.read(uri, path)
            session.open(path, read.content)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { onReady() }
        } catch (e: Exception) {
            // surface silently - the workspace screen shows errors
        }
    }
}

@Composable
private fun NovaBottomBar(currentRoute: String?, onSelect: (String) -> Unit) {
    NavigationBar(
        containerColor = NovaSurface.copy(alpha = 0.96f),
        tonalElevation = 0.dp,
    ) {
        tabs.forEach { tab ->
            val selected = currentRoute == tab.route
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab.route) },
                icon = {
                    Icon(
                        tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) NovaPurple else NovaTextFaint,
                        modifier = Modifier.size(22.dp),
                    )
                },
                label = { Text(tab.label, color = if (selected) NovaPurple else NovaTextFaint, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = NovaPurple,
                    selectedTextColor = NovaPurple,
                    indicatorColor = NovaPurple.copy(alpha = 0.14f),
                    unselectedIconColor = NovaTextFaint,
                    unselectedTextColor = NovaTextFaint,
                ),
            )
        }
    }
}
