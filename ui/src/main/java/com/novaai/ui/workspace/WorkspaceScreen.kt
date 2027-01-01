package com.novaai.ui.workspace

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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowUpward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaai.core.model.FileEntry
import com.novaai.ui.components.GlassPanel
import com.novaai.ui.theme.NovaBorder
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
fun WorkspaceScreen(
    onOpenFile: (String) -> Unit,
    onPickWorkspace: () -> Unit,
    viewModel: WorkspaceViewModel = koinViewModel(),
) {
    val uri by viewModel.workspaceUri.collectAsState()
    val dir by viewModel.currentDir.collectAsState()
    val entries by viewModel.entries.collectAsState()
    val searchMode by viewModel.searchMode.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val contentHits by viewModel.contentHits.collectAsState()
    val error by viewModel.error.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val recent by viewModel.recent.collectAsState()

    var query by remember { mutableStateOf("") }
    var createFileDialog by remember { mutableStateOf(false) }
    var createDirDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<FileEntry?>(null) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B10))) {
        Column(Modifier.fillMaxSize()) {
            // header
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Workspace", color = NovaText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        if (uri != null) "Project folder connected" else "No project folder selected",
                        color = if (uri != null) NovaCyan else NovaTextFaint,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (uri != null) {
                    IconButton(onClick = { viewModel.enterSearch(!searchMode) }) {
                        Icon(Icons.Filled.Search, contentDescription = "Search", tint = if (searchMode) NovaPurple else NovaTextDim)
                    }
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = NovaTextDim)
                    }
                }
                IconButton(onClick = onPickWorkspace) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = "Pick folder", tint = NovaCyan)
                }
            }

            if (uri == null) {
                EmptyWorkspace(onPick = onPickWorkspace)
                return@Box
            }

            // search bar
            if (searchMode) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassPanel(Modifier.weight(1f), cornerRadius = 14) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = NovaTextFaint, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it; viewModel.search(it) },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = NovaText),
                                cursorBrush = SolidColor(NovaPurple),
                                modifier = Modifier.weight(1f),
                                decorationBox = { inner ->
                                    Box {
                                        if (query.isEmpty()) Text("Search file contents…", color = NovaTextFaint, style = MaterialTheme.typography.bodyMedium)
                                        inner()
                                    }
                                },
                            )
                            IconButton(onClick = { viewModel.enterSearch(false); query = "" }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Close", tint = NovaTextFaint, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.padding(4.dp))

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(contentHits, key = { "${it.relativePath}:${it.line}" }) { hit ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NovaSurfaceHigh)
                                .clickable { onOpenFile(hit.relativePath); viewModel.recordRecent(hit.relativePath) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${hit.relativePath}:${hit.line}", color = NovaText, style = MaterialTheme.typography.labelSmall)
                                Text(hit.snippet, color = NovaTextFaint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                    if (query.isNotEmpty() && contentHits.isEmpty() && !busy) {
                        item { Text("No content matches", color = NovaTextFaint, modifier = Modifier.padding(12.dp)) }
                    }
                }
                return@Box
            }

            // breadcrumb
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (dir.isNotEmpty()) {
                    IconButton(onClick = { viewModel.navigateUp() }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowUpward, contentDescription = "Up", tint = NovaCyan, modifier = Modifier.size(18.dp))
                    }
                }
                Text(
                    if (dir.isEmpty()) "Project root" else dir,
                    color = NovaTextDim,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }

            // file list
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(entries, key = { it.relativePath }) { entry ->
                    FileRow(
                        entry = entry,
                        onClick = {
                            if (entry.isDirectory) {
                                viewModel.navigateTo(entry.relativePath)
                            } else {
                                viewModel.recordRecent(entry.relativePath)
                                onOpenFile(entry.relativePath)
                            }
                        },
                        onRename = { renameTarget = entry },
                        onDelete = { deleteTarget = entry },
                    )
                }
                if (entries.isEmpty() && !busy) {
                    item { Text("Empty folder", color = NovaTextFaint, modifier = Modifier.padding(16.dp)) }
                }
            }

            // recent files
            if (recent.isNotEmpty() && dir.isEmpty()) {
                Spacer(Modifier.padding(4.dp))
                Text("Recent", color = NovaTextFaint, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 16.dp))
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(recent, key = { it }) { path ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NovaSurfaceHigh.copy(alpha = 0.6f))
                                .clickable { onOpenFile(path) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = NovaTextFaint, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(path, color = NovaTextDim, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }

            // bottom actions
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ActionButton(label = "New file", icon = { Icon(Icons.Filled.Add, contentDescription = null, tint = NovaPurple, modifier = Modifier.size(16.dp)) }, onClick = { createFileDialog = true })
                ActionButton(label = "New folder", icon = { Icon(Icons.Filled.CreateNewFolder, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(16.dp)) }, onClick = { createDirDialog = true })
            }
        }
    }

    if (error != null) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = NovaSurface,
            title = { Text("Workspace", color = NovaText) },
            text = { Text(error ?: "", color = NovaTextDim) },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissError() }) { Text("OK", color = NovaPurple) }
            },
        )
    }

    if (createFileDialog) {
        NameDialog(
            title = "New file",
            hint = "e.g. MainActivity.kt",
            onConfirm = { name -> viewModel.createFile(name); createFileDialog = false },
            onDismiss = { createFileDialog = false },
        )
    }
    if (createDirDialog) {
        NameDialog(
            title = "New folder",
            hint = "folder name",
            onConfirm = { name -> viewModel.createDirectory(name); createDirDialog = false },
            onDismiss = { createDirDialog = false },
        )
    }
    renameTarget?.let { target ->
        NameDialog(
            title = "Rename",
            hint = target.name,
            initial = target.name,
            onConfirm = { name -> viewModel.rename(target.relativePath, name); renameTarget = null },
            onDismiss = { renameTarget = null },
        )
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = NovaSurface,
            title = { Text("Delete ${if (target.isDirectory) "folder" else "file"}?", color = NovaText) },
            text = { Text(target.relativePath, color = NovaTextDim) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(target.relativePath); deleteTarget = null }) {
                    Text("Delete", color = NovaError)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = NovaTextDim) }
            },
        )
    }
}

@Composable
private fun EmptyWorkspace(onPick: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.Folder, contentDescription = null, tint = NovaTextFaint, modifier = Modifier.size(48.dp))
            Spacer(Modifier.padding(10.dp))
            Text("No workspace selected", color = NovaTextDim)
            Spacer(Modifier.padding(6.dp))
            TextButton(onClick = onPick) {
                Text("Choose a project folder", color = NovaPurple, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun FileRow(entry: FileEntry, onClick: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (entry.isDirectory) NovaSurfaceHigh.copy(alpha = 0.7f) else NovaSurfaceHigh.copy(alpha = 0.35f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (entry.isDirectory) {
            Icon(Icons.Filled.Folder, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(20.dp))
        } else {
            val style = FileIcon.forFile(entry.name)
            Box(
                Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(style.color).copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(style.label, color = Color(style.color), fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.name, color = NovaText, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Text(
                if (entry.isDirectory) "folder" else "${formatSize(entry.sizeBytes)}",
                color = NovaTextFaint,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        IconButton(onClick = onRename, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Filled.Edit, contentDescription = "Rename", tint = NovaTextFaint, modifier = Modifier.size(14.dp))
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = NovaError.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun ActionButton(label: String, icon: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(NovaSurfaceHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(6.dp))
        Text(label, color = NovaTextDim, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun NameDialog(
    title: String,
    hint: String,
    initial: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NovaSurface,
        title = { Text(title, color = NovaText) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(hint, color = NovaTextFaint) },
            )
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onConfirm(name.trim()) }) {
                Text("Create", color = NovaPurple)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = NovaTextDim) }
        },
    )
}

private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> "${bytes / (1024 * 1024)} MB"
}
