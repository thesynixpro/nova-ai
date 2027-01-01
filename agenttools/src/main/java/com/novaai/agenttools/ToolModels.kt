package com.novaai.agenttools

import android.net.Uri
import com.novaai.workspace.WorkspaceManager
import java.io.File

/** A pending destructive operation the policy layer can ask about. */
data class DestructiveOp(
    val kind: String,
    val path: String,
    val detail: String,
)

/** Decision the execution layer needs from the caller. */
enum class OpDecision { Allow, Deny }

/**
 * Called before destructive operations. The engine wires this to a UI
 * confirmation dialog or to an automatic policy.
 */
fun interface ExecutionPolicy {
    suspend fun decide(op: DestructiveOp): OpDecision
}

/** Everything a tool needs to act on the workspace. */
data class ToolContext(
    val workspaceUri: Uri,
    val workspace: WorkspaceManager,
    val backups: BackupStore,
    val policy: ExecutionPolicy,
)

sealed class ToolResult {
    /** Success message handed back to the model (and shown in the UI). */
    data class Success(val summary: String, val detail: String = "") : ToolResult()

    /** Recoverable failure shown to the model so it can retry differently. */
    data class Failure(val message: String) : ToolResult()

    /** The user denied a destructive operation. */
    data class Denied(val message: String) : ToolResult()
}

/** The backup store lives under filesDir/novaai_backups/<provider-name>/... */
class BackupStore(private val rootDir: File) {

    private val root: File get() = rootDir

    /** Saves the current content before a modification. Returns backup path or null. */
    fun snapshot(relativePath: String, content: String): String? {
        return try {
            val safeName = relativePath.replace('/', '_').take(80)
            val file = File(root, "${System.currentTimeMillis()}_$safeName.bak")
            file.parentFile?.mkdirs()
            file.writeText(content)
            file.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    /** Newest snapshot for a path, or null. */
    fun latest(relativePath: String): File? {
        val safeName = relativePath.replace('/', '_').take(80)
        return root.listFiles()
            ?.filter { it.name.endsWith("_$safeName.bak") }
            ?.maxByOrNull { it.lastModified() }
    }

    /** Restores the newest snapshot. Returns true on success. */
    fun restore(relativePath: String): Boolean {
        val file = latest(relativePath) ?: return false
        return try { file.copyTo(File(file.parentFile, "restore_target.tmp"), overwrite = true); true } catch (e: Exception) { false }
    }

    fun clear() {
        root.listFiles()?.forEach { it.delete() }
    }
}
