package com.novaai.ui.settings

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaai.providers.ProviderConfig
import com.novaai.ui.components.GlassPanel
import com.novaai.ui.theme.NovaCyan
import com.novaai.ui.theme.NovaError
import com.novaai.ui.theme.NovaPurple
import com.novaai.ui.theme.NovaSuccess
import com.novaai.ui.theme.NovaSurface
import com.novaai.ui.theme.NovaSurfaceHigh
import com.novaai.ui.theme.NovaText
import com.novaai.ui.theme.NovaTextDim
import com.novaai.ui.theme.NovaTextFaint
import org.koin.androidx.compose.koinViewModel

@Composable
fun ProviderListScreen(
    onBack: () -> Unit,
    onEdit: (ProviderConfig?) -> Unit,
    viewModel: ProvidersViewModel = koinViewModel(),
) {
    val providers by viewModel.providers.collectAsState()
    val testStatus by viewModel.testStatus.collectAsState()
    val defaultId by viewModel.defaultProviderId.collectAsState()
    var deleteTarget by remember { mutableStateOf<ProviderConfig?>(null) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B10))) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NovaText)
                }
                Text("AI Providers", color = NovaText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onEdit(null) }) {
                    Icon(Icons.Filled.Add, contentDescription = "Add provider", tint = NovaPurple)
                }
            }

            Text(
                "Connect any OpenAI-compatible API. Keys are encrypted on-device.",
                color = NovaTextFaint,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )

            if (providers.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = NovaTextFaint, modifier = Modifier.size(42.dp))
                        Spacer(Modifier.padding(8.dp))
                        Text("No providers yet", color = NovaTextFaint)
                        TextButton(onClick = { onEdit(null) }) { Text("Add your first provider", color = NovaPurple) }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(providers, key = { it.id }) { provider ->
                        ProviderRow(
                            provider = provider,
                            isDefault = provider.id == defaultId,
                            testing = testStatus is TestStatus.Running,
                            onToggle = { viewModel.toggleEnabled(provider, it) },
                            onEdit = { onEdit(provider) },
                            onDelete = { deleteTarget = provider },
                            onSetDefault = { viewModel.setDefault(provider.id) },
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = NovaSurface,
            title = { Text("Delete provider?", color = NovaText) },
            text = { Text("\"${target.name}\" will be removed. Conversations keep their history.", color = NovaTextDim) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(target); deleteTarget = null }) { Text("Delete", color = NovaError) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = NovaTextDim) }
            },
        )
    }
}

@Composable
private fun ProviderRow(
    provider: ProviderConfig,
    isDefault: Boolean,
    testing: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetDefault: () -> Unit,
) {
    GlassPanel(Modifier.fillMaxWidth(), cornerRadius = 16) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(provider.name, color = NovaText, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    if (isDefault) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.Star, contentDescription = "Default", tint = NovaWarning, modifier = Modifier.size(14.dp))
                    }
                }
                Text(
                    provider.model.ifBlank { "no model" },
                    color = NovaTextFaint,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
                Text(
                    provider.baseUrl,
                    color = NovaTextFaint,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            }
            if (testing) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NovaCyan)
                Spacer(Modifier.width(8.dp))
            }
            IconButton(onClick = onSetDefault) {
                Icon(
                    if (isDefault) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = "Set default",
                    tint = if (isDefault) NovaWarning else NovaTextFaint,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = NovaTextDim)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = NovaError.copy(alpha = 0.8f))
            }
            Switch(
                checked = provider.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(checkedTrackColor = NovaPurple, uncheckedTrackColor = NovaSurfaceHigh),
            )
        }
    }
}

private val NovaWarning = androidx.compose.ui.graphics.Color(0xFFFFD54F)
