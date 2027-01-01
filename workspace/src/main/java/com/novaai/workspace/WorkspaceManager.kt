package com.novaai.workspace

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.novaai.core.model.FileEntry
import com.novaai.core.model.WorkspacePath
import com.novaai.core.util.AppError
import com.novaai.core.util.AppDispatchers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

data class ReadResult(val content: String, val truncated: Boolean, val sizeBytes: Long)

data class SearchHit(val relativePath: String, val line: Int, val snippet: String)

/**
 * All file access to the user-selected workspace, mediated by the Storage
 * Access Framework. Paths are always workspace-relative; escaping the root is
 * prevented both by [WorkspacePath] validation and by SAF's own hierarchy.
 */
class WorkspaceManager(
    private val context: Context,
    private val dispatchers: AppDispatchers = AppDispatchers(),
) {
    companion object {
        /** Files larger than this are never read into memory. */
        const val MAX_READ_BYTES = 2 * 1024 * 1024
        const val MAX_SEARCH_RESULTS = 200
        const val MAX_TREE_ENTRIES = 4000
    }

    private val resolver get() = context.contentResolver

    // ------------------------------------------------------------------ URIs

    /** Persists read+write access for the tree so it survives restarts. */
    fun persistPermission(uri: Uri) {
        try {
            resolver.takePersistableUriPermission(
                uri,
                IntentCompatFlags.readWriteFlags(),
            )
        } catch (e: Exception) {
            // Some providers do not support persistable grants - acceptable.
        }
    }

    fun forgetPermission(uri: Uri) {
        try {
            resolver.releasePersistableUriPermission(
                uri,
                IntentCompatFlags.readWriteFlags(),
            )
        } catch (e: Exception) { /* ignore */ }
    }

    fun hasPersistedPermission(uri: Uri): Boolean {
        val flags = IntentCompatFlags.readWriteFlags()
        return resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission && it.isWritePermission }
    }

    // -------------------------------------------------------------- resolve

    private fun root(uri: Uri): DocumentFile? =
        DocumentFile.fromTreeUri(context, uri)

    fun exists(uri: Uri, relPath: String): Boolean = withContextSafe {
        val root = root(uri) ?: return@withContextSafe false
        resolve(root, relPath) != null
    }

    fun isDirectory(uri: Uri, relPath: String): Boolean = withContextSafe {
        val root = root(uri) ?: return@withContextSafe false
        resolve(root, relPath)?.isDirectory == true
    }

    private fun resolve(root: DocumentFile, relPath: String): DocumentFile? {
        var current: DocumentFile = root
        for (segment in relPath.split('/')) {
            if (segment.isEmpty() || segment == ".") continue
            current = current.findFile(segment) ?: return null
        }
        return current
    }

    // ---------------------------------------------------------------- listing

    suspend fun listDirectory(uri: Uri, relPath: String): List<FileEntry> = withContext(dispatchers.io) {
        val root = root(uri) ?: throw AppError.File(message = "Workspace is not accessible. Pick the folder again.")
        val dir = if (relPath.isEmpty()) root else resolve(root, relPath)
            ?: throw AppError.File(message = "Folder not found: $relPath")
        if (!dir.isDirectory) throw AppError.File(message = "Not a folder: $relPath")
        dir.listFiles()
            .map { it.toEntry(relPath) }
            .sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    /** Recursive listing up to [maxDepth] deep with a hard cap. */
    suspend fun listRecursive(uri: Uri, relPath: String = "", maxDepth: Int = 8): List<FileEntry> {
        val out = ArrayList<FileEntry>()
        walk(uri, relPath, 0, maxDepth, out)
        return out
    }

    private suspend fun walk(uri: Uri, relPath: String, depth: Int, maxDepth: Int, out: MutableList<FileEntry>) {
        if (out.size >= MAX_TREE_ENTRIES) return
        val entries = listDirectory(uri, relPath)
        for (e in entries) {
            if (out.size >= MAX_TREE_ENTRIES) return
            out.add(e)
            if (e.isDirectory && depth < maxDepth) {
                walk(uri, e.relativePath, depth + 1, maxDepth, out)
            }
        }
    }

    // ----------------------------------------------------------------- read

    suspend fun read(uri: Uri, relPath: String): ReadResult = withContext(dispatchers.io) {
        val root = root(uri) ?: throw AppError.File(message = "Workspace is not accessible.")
        val file = resolve(root, relPath) ?: throw AppError.File(message = "File not found: $relPath")
        if (!file.isFile) throw AppError.File(message = "Not a file: $relPath")
        val stream = resolver.openInputStream(file.uri) ?: throw AppError.File(message = "Cannot open: $relPath")
        try {
            val bytes = stream.readBytesLimited(MAX_READ_BYTES)
            ReadResult(
                content = String(bytes, Charsets.UTF_8),
                truncated = bytes.size >= MAX_READ_BYTES,
                sizeBytes = file.length(),
            )
        } catch (e: IOException) {
            throw AppError.File(message = "Read failed: $relPath", cause = e)
        } finally {
            stream.close()
        }
    }

    // ----------------------------------------------------------------- write

    suspend fun createFile(uri: Uri, relPath: String, content: String): FileEntry = withContext(dispatchers.io) {
        val root = root(uri) ?: throw AppError.File(message = "Workspace is not accessible.")
        val path = WorkspacePath.require(relPath)
        val parent = path.parent?.let { ensureDirectory(root, it) } ?: root
        val name = path.name
        val existing = parent.findFile(name)
        if (existing != null && existing.isFile) {
            writeDocument(existing, content)
            existing.toEntry(path.parent ?: "")
        } else {
            val created = parent.createFile(mimeFor(name), name)
                ?: throw AppError.File(message = "Could not create file: $relPath")
            writeDocument(created, content)
            created.toEntry(path.parent ?: "")
        }
    }

    /** Overwrites an existing file. */
    suspend fun writeFile(uri: Uri, relPath: String, content: String): FileEntry = withContext(dispatchers.io) {
        val root = root(uri) ?: throw AppError.File(message = "Workspace is not accessible.")
        val path = WorkspacePath.require(relPath)
        val file = resolve(root, relPath) ?: throw AppError.File(message = "File not found: $relPath")
        if (!file.isFile) throw AppError.File(message = "Not a file: $relPath")
        writeDocument(file, content)
        file.toEntry(path.parent ?: "")
    }

    suspend fun createDirectory(uri: Uri, relPath: String): FileEntry = withContext(dispatchers.io) {
        val root = root(uri) ?: throw AppError.File(message = "Workspace is not accessible.")
        val path = WorkspacePath.require(relPath)
        val created = ensureDirectory(root, relPath)
        created.toEntry(path.parent ?: "")
    }

    suspend fun rename(uri: Uri, relPath: String, newName: String): FileEntry = withContext(dispatchers.io) {
        val root = root(uri) ?: throw AppError.File(message = "Workspace is not accessible.")
        if (newName.isBlank() || newName.contains('/') || newName.contains('\\') || newName == ".." || newName == ".") {
            throw AppError.File(message = "Invalid name: $newName")
        }
        val path = WorkspacePath.require(relPath)
        val file = resolve(root, relPath) ?: throw AppError.File(message = "Not found: $relPath")
        if (!file.renameTo(newName)) throw AppError.File(message = "Rename failed: $relPath")
        (path.parent?.let { resolve(root, it) } ?: root)?.findFile(newName)?.toEntry(path.parent ?: "")
            ?: FileEntry(relativePath = (path.parent?.plus("/") ?: "") + newName, name = newName, isDirectory = file.isDirectory)
    }

    suspend fun delete(uri: Uri, relPath: String): Boolean = withContext(dispatchers.io) {
        val root = root(uri) ?: throw AppError.File(message = "Workspace is not accessible.")
        val file = resolve(root, relPath) ?: return@withContext false
        file.delete()
    }

    // ---------------------------------------------------------------- search

    suspend fun searchFiles(uri: Uri, query: String, maxResults: Int = 100): List<FileEntry> = withContext(dispatchers.io) {
        if (query.isBlank()) return@withContext emptyList()
        val q = query.lowercase()
        val out = ArrayList<FileEntry>()
        walkFiltered(uri, "", 0, 6, out) { e ->
            e.name.lowercase().contains(q)
        }
        out.take(maxResults)
    }

    /** Content search: returns file paths with matching lines, recursive. */
    suspend fun searchInFiles(uri: Uri, query: String, maxResults: Int = 50): List<SearchHit> = withContext(dispatchers.io) {
        if (query.isBlank()) return@withContext emptyList()
        val hits = ArrayList<SearchHit>()
        val candidates = ArrayList<FileEntry>()
        walkFiltered(uri, "", 0, 6, candidates) { !it.isDirectory }
        for (e in candidates) {
            if (hits.size >= maxResults) break
            searchFileContent(uri, e, query, hits, maxResults)
        }
        hits
    }

    private suspend fun searchFileContent(uri: Uri, entry: FileEntry, query: String, hits: MutableList<SearchHit>, maxResults: Int) {
        if (hits.size >= maxResults) return
        if (entry.sizeBytes > MAX_READ_BYTES) return
        val read = read(uri, entry.relativePath)
        if (read.truncated) return
        val lower = read.content.lowercase()
        if (!lower.contains(query.lowercase())) return
        read.content.lineSequence().forEachIndexed { index, line ->
            if (hits.size >= maxResults) return
            if (line.contains(query, ignoreCase = true)) {
                hits.add(SearchHit(entry.relativePath, index + 1, line.trim().take(120)))
            }
        }
    }

    // ----------------------------------------------------------------- help

    private suspend fun ensureDirectory(root: DocumentFile, relPath: String): DocumentFile {
        var current = root
        for (segment in relPath.split('/')) {
            if (segment.isEmpty() || segment == ".") continue
            current = current.findFile(segment)?.takeIf { it.isDirectory }
                ?: current.createDirectory(segment)
                ?: throw AppError.File(message = "Could not create folder: $relPath")
        }
        return current
    }

    private fun writeDocument(file: DocumentFile, content: String) {
        val stream = resolver.openOutputStream(file.uri, "wt")
            ?: throw AppError.File(message = "Cannot write: ${file.name}")
        try {
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        } catch (e: IOException) {
            throw AppError.File(message = "Write failed: ${file.name}", cause = e)
        } finally {
            try { stream.close() } catch (e: IOException) { /* ignore */ }
        }
    }

    private suspend fun walkFiltered(
        uri: Uri,
        relPath: String,
        depth: Int,
        maxDepth: Int,
        out: MutableList<FileEntry>,
        filter: (FileEntry) -> Boolean,
    ) {
        val entries = listDirectory(uri, relPath)
        for (e in entries) {
            if (e.isDirectory) {
                if (depth < maxDepth) walkFiltered(uri, e.relativePath, depth + 1, maxDepth, out, filter)
            } else if (filter(e)) {
                out.add(e)
            }
        }
    }

    private fun DocumentFile.toEntry(parentRel: String): FileEntry {
        val rel = if (parentRel.isEmpty()) name ?: "" else "$parentRel/${name ?: ""}"
        return FileEntry(
            relativePath = rel,
            name = name ?: "",
            isDirectory = isDirectory,
            sizeBytes = if (isDirectory) 0 else length(),
            modifiedAt = lastModified(),
        )
    }

    private fun mimeFor(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "kt", "kts", "java", "js", "ts", "py", "go", "rs", "dart", "php", "c", "h", "cpp", "hpp" -> "text/plain"
        "json" -> "application/json"
        "xml", "html", "css", "md", "yml", "yaml", "txt", "toml", "gradle" -> "text/plain"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "svg" -> "image/svg+xml"
        else -> "application/octet-stream"
    }

    private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = 0
        while (true) {
            val n = read(chunk)
            if (n < 0) break
            total += n
            if (total > limit) {
                // keep only the first `limit` bytes
                val remaining = limit - (total - n)
                buffer.write(chunk, 0, remaining)
                break
            }
            buffer.write(chunk, 0, n)
        }
        return buffer.toByteArray()
    }

    private fun withContextSafe(block: () -> Boolean): Boolean =
        try { block() } catch (e: Exception) { false }

    /** Small helper to keep flag handling in one place. */
    private object IntentCompatFlags {
        fun readWriteFlags(): Int =
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
    }
}

/** Resolves a persisted tree URI (returns null when invalid). */
fun Uri.asWorkspaceTree(context: Context): DocumentFile? = DocumentFile.fromTreeUri(context, this)
