package com.novaai.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novaai.database.entity.ConversationEntity
import com.novaai.ui.components.GlassPanel
import com.novaai.ui.theme.NovaCyan
import com.novaai.ui.theme.NovaError
import com.novaai.ui.theme.NovaPurple
import com.novaai.ui.theme.NovaSurface
import com.novaai.ui.theme.NovaText
import com.novaai.ui.theme.NovaTextDim
import com.novaai.ui.theme.NovaTextFaint
import org.koin.androidx.compose.koinViewModel

@Composable
fun ConversationsScreen(
    onBack: () -> Unit,
    onOpen: (Long) -> Unit,
    viewModel: ChatViewModel = koinViewModel(),
) {
    val conversations by viewModel.conversations.collectAsState()
    val currentId by viewModel.conversationId.collectAsState()
    var renameTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ConversationEntity?>(null) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B10))) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NovaText)
                }
                Text("Conversations", color = NovaText, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 18.sp)
            }

            if (conversations.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No conversations yet", color = NovaTextFaint)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(conversations, key = { it.id }) { conv ->
                        ConversationRow(
                            conv = conv,
                            selected = conv.id == currentId,
                            onClick = { onOpen(conv.id) },
                            onRename = { renameTarget = conv },
                            onDelete = { deleteTarget = conv },
                            onClear = { viewModel.clearConversation(conv.id) },
                        )
                    }
                }
            }
        }
    }

    renameTarget?.let { conv ->
        var title by remember(conv.id) { mutableStateOf(conv.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = NovaSurface,
            title = { Text("Rename conversation", color = NovaText) },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameConversation(conv.id, title.ifBlank { "Untitled" })
                    renameTarget = null
                }) { Text("Save", color = NovaPurple) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = NovaTextDim) }
            },
        )
    }

    deleteTarget?.let { conv ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = NovaSurface,
            title = { Text("Delete conversation?", color = NovaText) },
            text = { Text("This removes \"${conv.title}\" and all its messages.", color = NovaTextDim) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteConversation(conv.id)
                    deleteTarget = null
                }) { Text("Delete", color = NovaError) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = NovaTextDim) }
            },
        )
    }
}

@Composable
private fun ConversationRow(
    conv: ConversationEntity,
    selected: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit,
) {
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        cornerRadius = 16,
        borderColor = if (selected) NovaPurple.copy(alpha = 0.6f) else com.novaai.ui.theme.NovaBorder,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Chat, contentDescription = null, tint = if (selected) NovaPurple else NovaTextFaint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(conv.title, color = NovaText, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(
                    "${conv.model ?: "no model"}",
                    color = NovaTextFaint,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            }
            IconButton(onClick = onRename, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Filled.Edit, contentDescription = "Rename", tint = NovaTextDim, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onClear, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Filled.ClearAll, contentDescription = "Clear", tint = NovaTextDim, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = NovaError.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
            }
        }
    }
}
