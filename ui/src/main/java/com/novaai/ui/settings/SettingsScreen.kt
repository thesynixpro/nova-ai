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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novaai.ui.components.GlassPanel
import com.novaai.ui.theme.NovaCyan
import com.novaai.ui.theme.NovaError
import com.novaai.ui.theme.NovaPurple
import com.novaai.ui.theme.NovaSurface
import com.novaai.ui.theme.NovaSurfaceHigh
import com.novaai.ui.theme.NovaText
import com.novaai.ui.theme.NovaTextDim
import com.novaai.ui.theme.NovaTextFaint
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenProviders: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val snapshot by viewModel.snapshot.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B10))) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NovaText)
                }
                Text("Settings", color = NovaText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    SectionCard(
                        title = "AI Providers",
                        icon = { Icon(Icons.Filled.Shield, contentDescription = null, tint = NovaPurple, modifier = Modifier.size(18.dp)) },
                        onClick = onOpenProviders,
                        trailing = { Text("${snapshot.defaultProviderId?.let { "default set" } ?: "no default"}", color = NovaTextFaint, style = MaterialTheme.typography.labelSmall) },
                    )
                }

                item { SectionHeader("Appearance") }
                item {
                    GlassPanel(Modifier.fillMaxWidth(), cornerRadius = 16) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            SettingSwitchRow(
                                icon = { Icon(Icons.Filled.DarkMode, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(18.dp)) },
                                title = "Dark theme",
                                checked = true,
                                onChecked = {},
                                locked = true,
                            )
                            SettingSwitchRow(
                                icon = { Icon(Icons.Filled.Palette, contentDescription = null, tint = NovaPurple, modifier = Modifier.size(18.dp)) },
                                title = "Reduced animations",
                                hint = "For low-end devices",
                                checked = snapshot.reducedAnimations,
                                onChecked = { viewModel.setReducedAnimations(it) },
                            )
                            SettingSwitchRow(
                                icon = { Icon(Icons.Filled.Tune, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(18.dp)) },
                                title = "Haptic feedback",
                                checked = snapshot.haptics,
                                onChecked = { viewModel.setHaptics(it) },
                            )
                        }
                    }
                }

                item { SectionHeader("Editor") }
                item {
                    GlassPanel(Modifier.fillMaxWidth(), cornerRadius = 16) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            SettingSwitchRow(
                                icon = { Icon(Icons.Filled.Settings, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(18.dp)) },
                                title = "Word wrap",
                                checked = snapshot.editorWordWrap,
                                onChecked = { viewModel.setEditorWordWrap(it) },
                            )
                            SettingSwitchRow(
                                icon = { Icon(Icons.Filled.Settings, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(18.dp)) },
                                title = "Line numbers",
                                checked = snapshot.editorLineNumbers,
                                onChecked = { viewModel.setEditorLineNumbers(it) },
                            )
                            SettingSwitchRow(
                                icon = { Icon(Icons.Filled.Settings, contentDescription = null, tint = NovaPurple, modifier = Modifier.size(18.dp)) },
                                title = "Confirm file deletions",
                                checked = snapshot.confirmDestructive,
                                onChecked = { viewModel.setConfirmDestructive(it) },
                            )
                            SettingSwitchRow(
                                icon = { Icon(Icons.Filled.Settings, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(18.dp)) },
                                title = "Send on Enter",
                                checked = snapshot.sendOnEnter,
                                onChecked = { viewModel.setSendOnEnter(it) },
                            )
                        }
                    }
                }

                item { SectionHeader("Agent") }
                item {
                    GlassPanel(Modifier.fillMaxWidth(), cornerRadius = 16) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            SettingSwitchRow(
                                icon = { Icon(Icons.Filled.Info, contentDescription = null, tint = NovaPurple, modifier = Modifier.size(18.dp)) },
                                title = "Show code previews",
                                checked = snapshot.showCodePreviews,
                                onChecked = { viewModel.setShowCodePreviews(it) },
                            )
                            SettingSwitchRow(
                                icon = { Icon(Icons.Filled.Info, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(18.dp)) },
                                title = "Activity log",
                                checked = snapshot.activityLogEnabled,
                                onChecked = { viewModel.setActivityLogEnabled(it) },
                            )
                            Text(
                                "Max agent steps: ${snapshot.agentMaxSteps}",
                                color = NovaTextDim,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 6.dp),
                            )
                        }
                    }
                }

                item { SectionHeader("Network") }
                item {
                    GlassPanel(Modifier.fillMaxWidth(), cornerRadius = 16) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Text("Temperature: ${"%.2f".format(snapshot.temperature)}", color = NovaTextDim, style = MaterialTheme.typography.bodyMedium)
                            Text("Timeout: ${snapshot.timeoutSeconds}s", color = NovaTextDim, style = MaterialTheme.typography.bodyMedium)
                            Text("Keys are encrypted with the Android Keystore.", color = NovaTextFaint, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                item { SectionHeader("Data") }
                item {
                    GlassPanel(Modifier.fillMaxWidth(), cornerRadius = 16) {
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            DangerRow(
                                icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = NovaError, modifier = Modifier.size(18.dp)) },
                                title = "Clear all conversations",
                                onClick = { confirmClear = true },
                            )
                            DangerRow(
                                icon = { Icon(Icons.Filled.Storage, contentDescription = null, tint = NovaError, modifier = Modifier.size(18.dp)) },
                                title = "Delete all data (conversations, providers, backups)",
                                onClick = { confirmWipe = true },
                            )
                        }
                    }
                }

                item { SectionHeader("About") }
                item {
                    GlassPanel(Modifier.fillMaxWidth(), cornerRadius = 16) {
                        Column(Modifier.padding(14.dp)) {
                            Text("NOVA AI", color = NovaText, fontWeight = FontWeight.Bold)
                            Text("Version 1.0.0", color = NovaTextFaint, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.padding(4.dp))
                            Text(
                                "A private AI coding agent for Android. Connect your own OpenAI-compatible API. Nothing leaves your device except your requests to the provider you choose.",
                                color = NovaTextDim,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                item { Spacer(Modifier.padding(16.dp)) }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = NovaSurface,
            title = { Text("Clear all conversations?", color = NovaText) },
            text = { Text("All chat history is removed from this device.", color = NovaTextDim) },
            confirmButton = {
                TextButton(onClick = { viewModel.clearAllConversations(); confirmClear = false }) { Text("Clear", color = NovaError) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = NovaTextDim) } },
        )
    }
    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            containerColor = NovaSurface,
            title = { Text("Delete everything?", color = NovaText) },
            text = { Text("Removes all conversations, all providers and all file backups. This cannot be undone.", color = NovaTextDim) },
            confirmButton = {
                TextButton(onClick = { viewModel.wipeAll(); confirmWipe = false }) { Text("Delete everything", color = NovaError) }
            },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Cancel", color = NovaTextDim) } },
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        color = NovaTextFaint,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(start = 6.dp, top = 6.dp),
    )
}

@Composable
private fun SectionCard(
    title: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit,
) {
    GlassPanel(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        cornerRadius = 16,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = NovaText, fontWeight = FontWeight.SemiBold)
                Text("Custom OpenAI-compatible endpoints", color = NovaTextFaint, style = MaterialTheme.typography.labelSmall)
            }
            trailing()
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = NovaTextFaint, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun SettingSwitchRow(
    icon: @Composable () -> Unit,
    title: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    hint: String? = null,
    locked: Boolean = false,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = NovaText, style = MaterialTheme.typography.bodyMedium)
            hint?.let { Text(it, color = NovaTextFaint, style = MaterialTheme.typography.labelSmall) }
        }
        Switch(
            checked = checked,
            onCheckedChange = if (locked) null else onChecked,
            colors = SwitchDefaults.colors(checkedTrackColor = NovaPurple, uncheckedTrackColor = NovaSurfaceHigh),
        )
    }
}

@Composable
private fun DangerRow(icon: @Composable () -> Unit, title: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(12.dp))
        Text(title, color = NovaError, style = MaterialTheme.typography.bodyMedium)
    }
}
