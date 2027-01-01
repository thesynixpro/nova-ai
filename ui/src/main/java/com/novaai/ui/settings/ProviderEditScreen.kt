package com.novaai.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novaai.providers.ProviderConfig
import com.novaai.providers.ProviderRepository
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
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinInject
import org.koin.androidx.compose.koinViewModel

@Composable
fun ProviderEditScreen(
    existing: ProviderConfig?,
    onBack: () -> Unit,
    viewModel: ProvidersViewModel = koinViewModel(),
    repository: ProviderRepository = koinInject(),
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var baseUrl by remember { mutableStateOf(existing?.baseUrl ?: "https://api.openai.com/v1") }
    var apiKey by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(existing?.model ?: "") }
    var temperature by remember { mutableStateOf((existing?.temperature ?: 0.7).toFloat()) }
    var maxTokens by remember { mutableStateOf(existing?.maxTokens?.toString() ?: "") }
    var timeout by remember { mutableStateOf((existing?.timeoutSeconds ?: 120).toString()) }
    var streamEnabled by remember { mutableStateOf(existing?.streamEnabled ?: true) }
    var agentMode by remember { mutableStateOf(existing?.agentModeEnabled ?: true) }
    var enabled by remember { mutableStateOf(existing?.enabled ?: true) }
    var headersText by remember {
        mutableStateOf(existing?.customHeaders?.entries?.joinToString("\n") { "${it.key}: ${it.value}" } ?: "")
    }
    var saveError by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val testStatus by viewModel.testStatus.collectAsState()

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B10))) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NovaText)
                }
                Text(if (existing == null) "New Provider" else "Edit Provider", color = NovaText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        if (name.isBlank() || baseUrl.isBlank()) {
                            saveError = "Name and Base URL are required."
                            return@Button
                        }
                        scope.launch {
                            repository.upsert(
                                name = name,
                                baseUrl = baseUrl,
                                apiKey = apiKey,
                                model = model,
                                temperature = temperature.toDouble(),
                                maxTokens = maxTokens.toIntOrNull(),
                                timeoutSeconds = timeout.toLongOrNull() ?: 120L,
                                streamEnabled = streamEnabled,
                                agentModeEnabled = agentMode,
                                customHeaders = parseHeaders(headersText),
                                enabled = enabled,
                                existing = existing,
                            )
                            saved = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NovaPurple),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Save", color = Color(0xFF1A0B2E), fontWeight = FontWeight.Bold) }
            }

            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "API-compatible: POST {base}/chat/completions · Bearer auth · JSON + SSE streaming",
                    color = NovaTextFaint,
                    style = MaterialTheme.typography.labelSmall,
                )

                Field(label = "Provider name *") {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        placeholder = { Text("My Custom AI", color = NovaTextFaint) },
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Field(label = "Base URL *") {
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        singleLine = true,
                        placeholder = { Text("https://example.com/v1", color = NovaTextFaint) },
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Field(label = if (existing == null) "API Key *" else "API Key (leave blank to keep current)") {
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        singleLine = true,
                        placeholder = { Text("sk-…", color = NovaTextFaint) },
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Field(label = "Model name *") {
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        singleLine = true,
                        placeholder = { Text("my-coding-model", color = NovaTextFaint) },
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Field(label = "Temperature: ${"%.2f".format(temperature)}") {
                    Slider(
                        value = temperature,
                        onValueChange = { temperature = it },
                        valueRange = 0f..2f,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(label = "Max output tokens", modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = maxTokens,
                            onValueChange = { maxTokens = it.filter(Char::isDigit) },
                            singleLine = true,
                            placeholder = { Text("unset", color = NovaTextFaint) },
                            colors = fieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Field(label = "Timeout (seconds)", modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = timeout,
                            onValueChange = { timeout = it.filter(Char::isDigit) },
                            singleLine = true,
                            colors = fieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                ToggleRow(label = "Streaming responses", checked = streamEnabled, onChecked = { streamEnabled = it })
                ToggleRow(label = "Agent mode (file tools)", checked = agentMode, onChecked = { agentMode = it }, hint = "Allows NOVA to read and edit files in your workspace")
                ToggleRow(label = "Enabled", checked = enabled, onChecked = { enabled = it })

                Field(label = "Custom headers (one per line, Key: Value)") {
                    OutlinedTextField(
                        value = headersText,
                        onValueChange = { headersText = it },
                        minLines = 3,
                        placeholder = { Text("X-Organization: org_123", color = NovaTextFaint) },
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // test connection
                GlassPanel(Modifier.fillMaxWidth(), cornerRadius = 14) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Test connection", color = NovaText, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Sends a tiny completion to verify URL, key and model.",
                            color = NovaTextFaint,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Spacer(Modifier.padding(6.dp))
                        Button(
                            onClick = {
                                viewModel.test(
                                    ProviderConfig(
                                        id = existing?.id ?: 0,
                                        name = name.ifBlank { "test" },
                                        baseUrl = baseUrl,
                                        model = model,
                                        temperature = temperature.toDouble(),
                                        maxTokens = maxTokens.toIntOrNull(),
                                        timeoutSeconds = timeout.toLongOrNull() ?: 120L,
                                        streamEnabled = streamEnabled,
                                        agentModeEnabled = agentMode,
                                        customHeaders = parseHeaders(headersText),
                                        enabled = enabled,
                                    ),
                                    apiKey,
                                )
                            },
                            enabled = apiKey.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = NovaSurfaceHigh),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test connection", color = NovaCyan)
                        }
                        Spacer(Modifier.padding(6.dp))
                        when (val status = testStatus) {
                            is TestStatus.Running -> Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NovaCyan)
                                Spacer(Modifier.width(8.dp))
                                Text("Testing…", color = NovaTextDim, style = MaterialTheme.typography.bodySmall)
                            }
                            is TestStatus.Success -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NovaSuccess, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Connected — model replied: \"${status.reply.take(40)}\"", color = NovaSuccess, style = MaterialTheme.typography.bodySmall)
                            }
                            is TestStatus.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = NovaError, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(status.message, color = NovaError, style = MaterialTheme.typography.bodySmall)
                            }
                            is TestStatus.Idle -> Unit
                        }
                    }
                }

                Spacer(Modifier.padding(20.dp))
            }
        }
    }

    if (saveError != null) {
        AlertDialog(
            onDismissRequest = { saveError = null },
            containerColor = NovaSurface,
            title = { Text("Cannot save", color = NovaText) },
            text = { Text(saveError ?: "", color = NovaTextDim) },
            confirmButton = {
                TextButton(onClick = { saveError = null }) { Text("OK", color = NovaPurple) }
            },
        )
    }

    if (saved) {
        androidx.compose.runtime.LaunchedEffect(saved) {
            onBack()
        }
    }
}

@Composable
private fun Field(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = NovaTextDim, style = MaterialTheme.typography.labelMedium)
        content()
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChecked: (Boolean) -> Unit, hint: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NovaSurfaceHigh.copy(alpha = 0.6f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = NovaText, style = MaterialTheme.typography.bodyMedium)
            hint?.let {
                Text(it, color = NovaTextFaint, style = MaterialTheme.typography.labelSmall)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(checkedTrackColor = NovaPurple, uncheckedTrackColor = NovaSurfaceHigh),
        )
    }
}

private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NovaPurple.copy(alpha = 0.7f),
    unfocusedBorderColor = com.novaai.ui.theme.NovaBorder,
    focusedTextColor = NovaText,
    unfocusedTextColor = NovaText,
    cursorColor = NovaPurple,
)

private fun parseHeaders(text: String): Map<String, String> =
    text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && it.contains(':') }
        .mapNotNull { line ->
            val idx = line.indexOf(':')
            val key = line.substring(0, idx).trim()
            val value = line.substring(idx + 1).trim()
            if (key.isNotEmpty() && value.isNotEmpty()) key to value else null
        }
        .toMap()
