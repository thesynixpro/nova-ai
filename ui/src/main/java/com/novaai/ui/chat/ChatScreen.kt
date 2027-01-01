package com.novaai.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novaai.engine.ActivityStatus
import com.novaai.ui.components.GlassPanel
import com.novaai.ui.components.ThinkingDots
import com.novaai.ui.markdown.MarkdownContent
import com.novaai.ui.theme.NovaBlue
import com.novaai.ui.theme.NovaBorder
import com.novaai.ui.theme.NovaCyan
import com.novaai.ui.theme.NovaError
import com.novaai.ui.theme.NovaPurple
import com.novaai.ui.theme.NovaSuccess
import com.novaai.ui.theme.NovaSurface
import com.novaai.ui.theme.NovaSurfaceHigh
import com.novaai.ui.theme.NovaText
import com.novaai.ui.theme.NovaTextDim
import com.novaai.ui.theme.NovaTextFaint
import com.novaai.ui.theme.NovaWarning
import org.koin.androidx.compose.koinViewModel

private val NOVA_ACTION = Regex("\\{\\{nova_tool:[\\s\\S]*?\\}\\}")

@Composable
fun ChatScreen(
    viewModel: ChatViewModel = koinViewModel(),
    onOpenConversations: () -> Unit = {},
    onPickWorkspace: () -> Unit = {},
) {
    val messages by viewModel.messages.collectAsState()
    val streamingText by viewModel.streamingText.collectAsState()
    val isStreaming by viewModel.isStreaming.collectAsState()
    val lastError by viewModel.lastError.collectAsState()
    val provider by viewModel.activeProvider.collectAsState()
    val providers by viewModel.providers.collectAsState()
    val workspaceUri by viewModel.workspaceUri.collectAsState()
    val attachments by viewModel.attachments.collectAsState()
    val activities by viewModel.activities.collectAsState()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsState()

    var input by remember { mutableStateOf(TextFieldValue()) }
    val listState = rememberLazyListState()
    val bottomIndex = messages.size + (if (isStreaming) 1 else 0)

    LaunchedEffect(messages.size, streamingText.length, isStreaming) {
        if (messages.isNotEmpty() || isStreaming) {
            listState.animateScrollToItem(bottomIndex)
        }
    }

    LaunchedEffect(Unit) {
        if (viewModel.conversationId.value == null && messages.isEmpty()) {
            // nothing persisted yet - stay on welcome state
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B10))) {
        Column(Modifier.fillMaxSize()) {
            ChatTopBar(
                provider = provider,
                providerNames = providers.map { it.name },
                workspaceSet = workspaceUri != null,
                onOpenConversations = onOpenConversations,
                onPickWorkspace = onPickWorkspace,
                onSelectProvider = { idx -> providers.getOrNull(idx)?.let { viewModel.selectProvider(it) } },
                onNewChat = { viewModel.newConversation() },
            )

            if (messages.isEmpty() && !isStreaming) {
                WelcomeState(Modifier.weight(1f))
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(messages, key = { it.id }) { message ->
                        MessageItem(message = message)
                    }
                    if (isStreaming) {
                        item(key = "streaming") {
                            StreamingMessage(
                                text = streamingText,
                                activities = activities,
                                error = lastError,
                            )
                        }
                    }
                }
            }

            if (lastError != null && !isStreaming) {
                ErrorBanner(
                    message = lastError ?: "",
                    onRetry = { viewModel.retry() },
                    onDismiss = { viewModel.dismissError() },
                )
            }

            if (attachments.isNotEmpty()) {
                AttachmentChips(
                    attachments = attachments,
                    onRemove = { viewModel.removeAttachment(it) },
                )
            }

            InputBar(
                value = input,
                isStreaming = isStreaming,
                onValueChange = { input = it },
                onSend = {
                    viewModel.send(input.text)
                    input = TextFieldValue()
                },
                onStop = { viewModel.stop() },
                onAttach = onPickWorkspace,
            )
        }

        pendingConfirmation?.let { op ->
            AlertDialog(
                onDismissRequest = { viewModel.answerConfirmation(false) },
                containerColor = NovaSurface,
                title = { Text("Confirm operation", color = NovaText, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "The AI wants to ${op.kind} \"${op.path}\".\n\n${op.detail}",
                        color = NovaTextDim,
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { viewModel.answerConfirmation(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = NovaError),
                    ) { Text("Allow") }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.answerConfirmation(false) }) {
                        Text("Deny", color = NovaTextDim)
                    }
                },
            )
        }
    }
}

// ---------------------------------------------------------------- top bar

@Composable
private fun ChatTopBar(
    provider: com.novaai.providers.ProviderConfig?,
    providerNames: List<String>,
    workspaceSet: Boolean,
    onOpenConversations: () -> Unit,
    onPickWorkspace: () -> Unit,
    onSelectProvider: (Int) -> Unit,
    onNewChat: () -> Unit,
) {
    var providerMenu by remember { mutableStateOf(false) }

    GlassPanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        cornerRadius = 20,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // NOVA branding
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(listOf(NovaPurple, NovaBlue, NovaCyan))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("N", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "NOVA AI",
                        color = NovaText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        provider?.let { "${it.name} · ${it.model}" } ?: "No provider configured",
                        color = NovaTextFaint,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }

            // workspace chip
            Row(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (workspaceSet) Color(0xFF14302A) else NovaSurfaceHigh)
                    .clickable(onClick = onPickWorkspace)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Folder, contentDescription = null, tint = if (workspaceSet) NovaSuccess else NovaTextDim, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (workspaceSet) "Project" else "Folder", color = if (workspaceSet) NovaSuccess else NovaTextDim, style = MaterialTheme.typography.labelSmall)
            }

            IconButton(onClick = onOpenConversations) {
                Icon(Icons.Filled.History, contentDescription = "Conversations", tint = NovaTextDim)
            }
            IconButton(onClick = onNewChat) {
                Icon(Icons.Filled.Add, contentDescription = "New chat", tint = NovaTextDim)
            }
        }
    }
}

// ------------------------------------------------------------ welcome

@Composable
private fun WelcomeState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(64.dp).clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(NovaPurple, NovaBlue, NovaCyan))),
                contentAlignment = Alignment.Center,
            ) {
                Text("N", color = Color.White, fontWeight = FontWeight.Black, fontSize = 32.sp)
            }
            Spacer(Modifier.height(16.dp))
            Text("Welcome to NOVA AI", color = NovaText, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Your AI coding agent on Android.\nDescribe a task or attach a project folder to get started.",
                color = NovaTextDim,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

// -------------------------------------------------------------- messages

@Composable
private fun MessageItem(message: com.novaai.database.entity.MessageEntity) {
    if (message.role == "user") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier
                    .widthIn(max = 320.dp)
                    .clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                    .background(Brush.linearGradient(listOf(NovaPurple.copy(alpha = 0.85f), NovaBlue.copy(alpha = 0.75f))))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(message.content, color = Color.White, style = MaterialTheme.typography.bodyLarge)
            }
        }
    } else {
        val clean = NOVA_ACTION.replace(message.content, "")
        GlassPanel(Modifier.fillMaxWidth(), cornerRadius = 16) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Memory, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("NOVA", color = NovaCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
                Spacer(Modifier.height(6.dp))
                if (clean.isBlank()) {
                    Text("_", color = NovaTextFaint)
                } else {
                    MarkdownContent(clean)
                }
            }
        }
    }
}

@Composable
private fun StreamingMessage(text: String, activities: List<com.novaai.engine.AgentActivity>, error: String?) {
    GlassPanel(Modifier.fillMaxWidth(), cornerRadius = 16) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Memory, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text("NOVA", color = NovaCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.weight(1f))
                ThinkingDots(reduced = false)
            }
            Spacer(Modifier.height(8.dp))

            if (activities.isNotEmpty()) {
                ActivityChips(activities.takeLast(6))
                Spacer(Modifier.height(8.dp))
            }

            val clean = NOVA_ACTION.replace(text, "")
            if (clean.isBlank() && error == null) {
                Text("Working on it…", color = NovaTextFaint, style = MaterialTheme.typography.bodyMedium)
            } else if (clean.isNotBlank()) {
                MarkdownContent(clean)
            }
        }
    }
}

@Composable
private fun ActivityChips(activities: List<com.novaai.engine.AgentActivity>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        activities.takeLast(4).forEach { a ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                val (icon, tint) = when (a.status) {
                    ActivityStatus.Running -> Icons.Filled.Memory to NovaCyan
                    ActivityStatus.Done -> Icons.Filled.Check to NovaSuccess
                    ActivityStatus.Failed -> Icons.Filled.ErrorOutline to NovaError
                    ActivityStatus.Denied -> Icons.Filled.Close to NovaWarning
                    ActivityStatus.Pending -> Icons.Filled.Memory to NovaTextFaint
                }
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    a.text,
                    color = NovaTextDim,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            }
        }
    }
}

// ----------------------------------------------------------------- error

@Composable
private fun ErrorBanner(message: String, onRetry: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(NovaError.copy(alpha = 0.14f))
            .border(1.dp, NovaError.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = NovaError, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(message, color = NovaError, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        TextButton(onClick = onRetry) { Text("Retry", color = NovaError, fontWeight = FontWeight.Bold) }
        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = NovaError, modifier = Modifier.size(16.dp))
        }
    }
}

// ----------------------------------------------------------- attachments

@Composable
private fun AttachmentChips(attachments: List<String>, onRemove: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        attachments.forEach { path ->
            Row(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(NovaSurfaceHigh)
                    .border(1.dp, NovaBorder, RoundedCornerShape(10.dp))
                    .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Description, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(path.substringAfterLast('/'), color = NovaTextDim, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                IconButton(onClick = { onRemove(path) }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove", tint = NovaTextFaint, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

// --------------------------------------------------------------- input

@Composable
private fun InputBar(
    value: TextFieldValue,
    isStreaming: Boolean,
    onValueChange: (TextFieldValue) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onAttach: () -> Unit,
) {
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .navigationBarsPadding()
            .imePadding(),
        cornerRadius = 22,
        borderColor = NovaBorder,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            IconButton(onClick = onAttach) {
                Icon(Icons.Filled.AttachFile, contentDescription = "Attach file", tint = NovaTextDim)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = NovaText),
                cursorBrush = SolidColor(NovaPurple),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp, max = 140.dp)
                    .padding(vertical = 8.dp),
                decorationBox = { inner ->
                    Box {
                        if (value.text.isEmpty()) {
                            Text("Ask NOVA to build, edit or explain code…", color = NovaTextFaint, style = MaterialTheme.typography.bodyLarge)
                        }
                        inner()
                    }
                },
            )
            if (isStreaming) {
                IconButton(onClick = onStop) {
                    Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = NovaError)
                }
            } else {
                IconButton(
                    onClick = onSend,
                    enabled = value.text.isNotBlank(),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (value.text.isNotBlank()) NovaPurple else NovaTextFaint,
                    )
                }
            }
        }
    }
}
