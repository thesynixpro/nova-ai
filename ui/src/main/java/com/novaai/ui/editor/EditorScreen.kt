package com.novaai.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.WrapText
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaai.editor.CodeEditorView
import com.novaai.editor.EditorController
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
import com.novaai.workspace.WorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun EditorScreen(
    workspaceManager: WorkspaceManager,
    workspaceUri: String?,
    onBack: () -> Unit,
    session: EditorSession = koinViewModel(),
) {
    val tabs by session.tabs.collectAsState()
    val activePath by session.activePath.collectAsState()
    val fontSize by session.fontSize.collectAsState()
    val wordWrap by session.wordWrap.collectAsState()

    val controller = remember { EditorController() }
    var saveError by remember { mutableStateOf<String?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var replaceCount by remember { mutableStateOf<Int?>(null) }
    var savedFlash by remember { mutableStateOf(false) }

    val active = tabs.firstOrNull { it.path == activePath }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B10))) {
        Column(Modifier.fillMaxSize()) {
            // toolbar
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NovaText)
                }
                Text("Editor", color = NovaText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.width(8.dp))
                if (active != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (active.dirty) {
                            Box(Modifier.size(7.dp).background(NovaCyan, CircleShape))
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            active.path.substringAfterLast('/'),
                            color = if (active.dirty) NovaText else NovaTextDim,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (active != null) {
                    IconButton(onClick = { controller.undo(); syncFromEditor(controller, session, active.path) }) {
                        Icon(Icons.Filled.Undo, contentDescription = "Undo", tint = NovaTextDim)
                    }
                    IconButton(onClick = { controller.redo(); syncFromEditor(controller, session, active.path) }) {
                        Icon(Icons.Filled.Redo, contentDescription = "Redo", tint = NovaTextDim)
                    }
                    IconButton(onClick = { searchOpen = !searchOpen }) {
                        Icon(Icons.Filled.Search, contentDescription = "Search", tint = if (searchOpen) NovaPurple else NovaTextDim)
                    }
                    IconButton(onClick = { session.toggleWordWrap() }) {
                        Icon(Icons.Filled.WrapText, contentDescription = "Wrap", tint = if (wordWrap) NovaCyan else NovaTextFaint)
                    }
                    Text("${fontSize.toInt()}", color = NovaTextFaint, style = MaterialTheme.typography.labelSmall)
                    IconButton(onClick = { session.setFontSize(fontSize - 1f) }) { Text("-", color = NovaTextDim, fontSize = 18.sp) }
                    IconButton(onClick = { session.setFontSize(fontSize + 1f) }) { Text("+", color = NovaTextDim, fontSize = 18.sp) }
                    IconButton(onClick = {
                        saveFile(workspaceManager, workspaceUri, session, controller, active.path) { ok ->
                            savedFlash = ok
                            if (!ok) saveError = "No project folder is connected. Pick one in the Workspace tab first."
                        }
                    }) {
                        Icon(Icons.Filled.Save, contentDescription = "Save", tint = if (active.dirty) NovaSuccess else NovaTextFaint)
                    }
                }
            }

            // tabs
            if (tabs.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tabs.forEach { tab ->
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (tab.path == activePath) NovaSurfaceHigh else Color(0xFF14141C))
                                .clickable { session.setActive(tab.path) }
                                .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (tab.dirty) {
                                Box(Modifier.size(6.dp).background(NovaCyan, CircleShape))
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(
                                tab.path.substringAfterLast('/'),
                                color = if (tab.path == activePath) NovaText else NovaTextFaint,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                            IconButton(onClick = { session.close(tab.path) }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Close", tint = NovaTextFaint, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
            }

            if (searchOpen && active != null) {
                SearchBar(
                    query = searchQuery,
                    replace = replaceQuery,
                    onQuery = { searchQuery = it },
                    onReplace = { replaceQuery = it },
                    onFindNext = { if (!controller.findNext(searchQuery)) replaceCount = 0 },
                    onReplaceAll = {
                        val n = controller.replaceAll(searchQuery, replaceQuery)
                        replaceCount = n
                        syncFromEditor(controller, session, active.path)
                    },
                    replaceCount = replaceCount,
                )
            }

            if (active == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Open a file from the Workspace tab to edit it here.", color = NovaTextFaint)
                }
            } else {
                CodeEditorView(
                    controller = controller,
                    initialText = active.content,
                    fileName = active.path.substringAfterLast('/'),
                    fontSize = fontSize,
                    wordWrap = wordWrap,
                    lineNumbers = true,
                    modifier = Modifier.fillMaxSize(),
                )
                LaunchedEffect(active.path, active.content) {
                    controller.setText(active.content)
                }
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(600)
                        val text = controller.currentText()
                        val current = tabs.firstOrNull { it.path == activePath }
                        if (current != null && text != current.content) {
                            session.updateContent(activePath ?: "", text)
                        }
                        if (savedFlash) savedFlash = false
                    }
                }
            }
        }
    }

    if (saveError != null) {
        AlertDialog(
            onDismissRequest = { saveError = null },
            containerColor = NovaSurface,
            title = { Text("Save failed", color = NovaText) },
            text = { Text(saveError ?: "", color = NovaTextDim) },
            confirmButton = {
                TextButton(onClick = { saveError = null }) { Text("OK", color = NovaPurple) }
            },
        )
    }
}

@Composable
private fun SearchBar(
    query: String,
    replace: String,
    onQuery: (String) -> Unit,
    onReplace: (String) -> Unit,
    onFindNext: () -> Unit,
    onReplaceAll: () -> Unit,
    replaceCount: Int?,
) {
    GlassPanel(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), cornerRadius = 12) {
        Column(Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = NovaTextFaint, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = NovaText),
                    cursorBrush = SolidColor(NovaPurple),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) Text("Find…", color = NovaTextFaint, style = MaterialTheme.typography.bodyMedium)
                            inner()
                        }
                    },
                )
                TextButton(onClick = onFindNext) { Text("Next", color = NovaPurple, style = MaterialTheme.typography.labelMedium) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = NovaTextFaint, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                BasicTextField(
                    value = replace,
                    onValueChange = onReplace,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = NovaText),
                    cursorBrush = SolidColor(NovaPurple),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box {
                            if (replace.isEmpty()) Text("Replace…", color = NovaTextFaint, style = MaterialTheme.typography.bodyMedium)
                            inner()
                        }
                    },
                )
                TextButton(onClick = onReplaceAll) { Text("Replace all", color = NovaCyan, style = MaterialTheme.typography.labelMedium) }
            }
            replaceCount?.let {
                Text("$it replacement(s)", color = NovaTextFaint, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

private fun syncFromEditor(controller: EditorController, session: EditorSession, path: String) {
    session.updateContent(path, controller.currentText())
}

private fun saveFile(
    workspaceManager: WorkspaceManager,
    uri: String?,
    session: EditorSession,
    controller: EditorController,
    path: String,
    onResult: (Boolean) -> Unit,
) {
    val parsed = uri?.let { android.net.Uri.parse(it) }
    if (parsed == null) {
        onResult(false)
        return
    }
    val content = controller.currentText()
    kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
        try {
            workspaceManager.writeFile(parsed, path, content)
            session.markSaved(path)
            onResult(true)
        } catch (e: Exception) {
            onResult(false)
        }
    }
}
