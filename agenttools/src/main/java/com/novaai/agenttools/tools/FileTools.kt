package com.novaai.agenttools.tools

import com.novaai.agenttools.AgentTool
import com.novaai.agenttools.DestructiveOp
import com.novaai.agenttools.OpDecision
import com.novaai.agenttools.ToolArgs
import com.novaai.agenttools.ToolContext
import com.novaai.agenttools.ToolResult
import com.novaai.agenttools.ToolSchemas
import com.novaai.core.model.WorkspacePath
import com.novaai.core.util.AppError
import com.novaai.workspace.WorkspaceManager
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * The nine workspace tools. Every path goes through [WorkspacePath.require]
 * so traversal and absolute paths are rejected before touching the file system.
 */
class FileTools(private val json: Json) {

    val all: List<AgentTool> = listOf(
        ListFiles, ReadFile, CreateFile, EditFile, DeleteFile, CreateDirectory, RenameFile, SearchFiles, SearchInFiles,
    )

    // ---------------------------------------------------------------- list

    private object ListFiles : AgentTool {
        override val name = "list_files"
        override val description = "List files and folders in a directory of the workspace."
        override val parameters = ToolSchemas.listFiles

        override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
            val a = ToolArgs(json, args)
            val rel = a.str("path").orEmpty()
            if (rel != "" && WorkspacePath.tryRequire(rel) == null) return ToolResult.Failure("Invalid path: $rel")
            return try {
                val entries = ctx.workspace.listDirectory(ctx.workspaceUri, rel)
                if (entries.isEmpty()) return ToolResult.Success("Directory '$rel' is empty.")
                val sb = StringBuilder("Directory: ${rel.ifEmpty { "/" }}\n")
                entries.forEach { e ->
                    sb.append(if (e.isDirectory) "[dir]  " else "       ")
                    sb.append(e.name)
                    if (!e.isDirectory && e.sizeBytes > 0) sb.append("  (${e.sizeBytes} bytes)")
                    sb.append('\n')
                }
                ToolResult.Success(sb.toString().trimEnd())
            } catch (e: AppError) {
                ToolResult.Failure(e.userMessage)
            }
        }
    }

    // ---------------------------------------------------------------- read

    private object ReadFile : AgentTool {
        override val name = "read_file"
        override val description = "Read the content of a text file in the workspace."
        override val parameters = ToolSchemas.readFile

        override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
            val a = ToolArgs(json, args)
            return try {
                val rel = a.requireStr("path", name)
                WorkspacePath.require(rel)
                val result = ctx.workspace.read(ctx.workspaceUri, rel)
                val note = if (result.truncated) "\n\n[File truncated: larger than ${WorkspaceManager.MAX_READ_BYTES} bytes - only the beginning was read.]" else ""
                ToolResult.Success(
                    summary = "Read ${result.sizeBytes} bytes from $rel",
                    detail = result.content + note,
                )
            } catch (e: AppError) {
                ToolResult.Failure(e.userMessage)
            }
        }
    }

    // --------------------------------------------------------------- create

    private object CreateFile : AgentTool {
        override val name = "create_file"
        override val description = "Create a new file with the given content. Parent folders are created automatically."
        override val parameters = ToolSchemas.createFile

        override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
            val a = ToolArgs(json, args)
            return try {
                val rel = a.requireStr("path", name)
                WorkspacePath.require(rel)
                val content = a.requireStr("content", name)
                val entry = ctx.workspace.createFile(ctx.workspaceUri, rel, content)
                ToolResult.Success("Created ${entry.relativePath} (${content.length} characters).")
            } catch (e: AppError) {
                ToolResult.Failure(e.userMessage)
            }
        }
    }

    // ----------------------------------------------------------------- edit

    private object EditFile : AgentTool {
        override val name = "edit_file"
        override val description = "Replace exact text inside an existing file. Use create_file to write a whole new file."
        override val parameters = ToolSchemas.editFile

        override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
            val a = ToolArgs(json, args)
            return try {
                val rel = a.requireStr("path", name)
                WorkspacePath.require(rel)
                val old = a.requireStr("old_string", name)
                val new = a.requireStr("new_string", name)
                val replaceAll = a.bool("replace_all") ?: false

                val read = ctx.workspace.read(ctx.workspaceUri, rel)
                if (read.truncated) return ToolResult.Failure("$rel is too large to edit safely in one pass.")
                val content = read.content

                val occurrences = content.indexOf(old)
                if (occurrences < 0) {
                    return ToolResult.Failure("old_string was not found in $rel. Provide the exact text including whitespace.")
                }
                val count = content.split(old).size - 1
                if (count > 1 && !replaceAll) {
                    return ToolResult.Failure("old_string occurs $count times in $rel. Add more context or set replace_all=true.")
                }
                val updated = if (replaceAll) content.replace(old, new) else content.replaceFirst(old, new)
                if (updated == content) return ToolResult.Failure("No change was made.")

                ctx.backups.snapshot(rel, content)
                ctx.workspace.writeFile(ctx.workspaceUri, rel, updated)
                ToolResult.Success(
                    summary = "Edited $rel (${if (replaceAll) "$count replacements" else "1 replacement"}).",
                    detail = "Change preview:\n" + LineDiff.preview(content, updated),
                )
            } catch (e: AppError) {
                ToolResult.Failure(e.userMessage)
            }
        }
    }

    // --------------------------------------------------------------- delete

    private object DeleteFile : AgentTool {
        override val name = "delete_file"
        override val description = "Delete a file or folder. Folders require recursive=true. User confirmation is required."
        override val parameters = ToolSchemas.deleteFile

        override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
            val a = ToolArgs(json, args)
            return try {
                val rel = a.requireStr("path", name)
                WorkspacePath.require(rel)
                val recursive = a.bool("recursive") ?: false
                if (ctx.workspace.isDirectory(ctx.workspaceUri, rel) && !recursive) {
                    return ToolResult.Failure("$rel is a folder. Pass recursive=true to delete it and its contents.")
                }
                when (ctx.policy.decide(DestructiveOp("delete", rel, "Delete $rel?"))) {
                    OpDecision.Deny -> return ToolResult.Denied("The user denied deleting $rel.")
                    OpDecision.Allow -> Unit
                }
                if (!ctx.workspace.isDirectory(ctx.workspaceUri, rel)) {
                    try {
                        ctx.backups.snapshot(rel, ctx.workspace.read(ctx.workspaceUri, rel).content)
                    } catch (e: Exception) { /* backup is best-effort */ }
                }
                val ok = ctx.workspace.delete(ctx.workspaceUri, rel)
                if (ok) ToolResult.Success("Deleted $rel.") else ToolResult.Failure("Could not delete $rel.")
            } catch (e: AppError) {
                ToolResult.Failure(e.userMessage)
            }
        }
    }

    // ----------------------------------------------------------- directory

    private object CreateDirectory : AgentTool {
        override val name = "create_directory"
        override val description = "Create a folder (and missing parents) in the workspace."
        override val parameters = ToolSchemas.createDirectory

        override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
            val a = ToolArgs(json, args)
            return try {
                val rel = a.requireStr("path", name)
                WorkspacePath.require(rel)
                val entry = ctx.workspace.createDirectory(ctx.workspaceUri, rel)
                ToolResult.Success("Created folder ${entry.relativePath}.")
            } catch (e: AppError) {
                ToolResult.Failure(e.userMessage)
            }
        }
    }

    // ---------------------------------------------------------------- rename

    private object RenameFile : AgentTool {
        override val name = "rename_file"
        override val description = "Rename a file or folder in the workspace."
        override val parameters = ToolSchemas.renameFile

        override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
            val a = ToolArgs(json, args)
            return try {
                val rel = a.requireStr("path", name)
                WorkspacePath.require(rel)
                val newName = a.requireStr("new_name", name)
                when (ctx.policy.decide(DestructiveOp("rename", rel, "Rename $rel to $newName?"))) {
                    OpDecision.Deny -> return ToolResult.Denied("The user denied renaming $rel.")
                    OpDecision.Allow -> Unit
                }
                val entry = ctx.workspace.rename(ctx.workspaceUri, rel, newName)
                ToolResult.Success("Renamed $rel to ${entry.name}.")
            } catch (e: AppError) {
                ToolResult.Failure(e.userMessage)
            }
        }
    }

    // ---------------------------------------------------------------- search

    private object SearchFiles : AgentTool {
        override val name = "search_files"
        override val description = "Find files whose names contain a query string."
        override val parameters = ToolSchemas.searchFiles

        override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
            val a = ToolArgs(json, args)
            return try {
                val query = a.requireStr("query", name)
                val max = a.int("max_results") ?: 50
                val hits = ctx.workspace.searchFiles(ctx.workspaceUri, query, max)
                if (hits.isEmpty()) return ToolResult.Success("No files match '$query'.")
                val sb = StringBuilder("Files matching '$query':\n")
                hits.forEach { sb.append(it.relativePath).append('\n') }
                ToolResult.Success(sb.toString().trimEnd())
            } catch (e: AppError) {
                ToolResult.Failure(e.userMessage)
            }
        }
    }

    private object SearchInFiles : AgentTool {
        override val name = "search_in_files"
        override val description = "Search the content of workspace files for a text query. Returns matching lines with line numbers."
        override val parameters = ToolSchemas.searchInFiles

        override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
            val a = ToolArgs(json, args)
            return try {
                val query = a.requireStr("query", name)
                val max = a.int("max_results") ?: 30
                val hits = ctx.workspace.searchInFiles(ctx.workspaceUri, query, max)
                if (hits.isEmpty()) return ToolResult.Success("No matches for '$query'.")
                val sb = StringBuilder("Matches for '$query':\n")
                hits.forEach { sb.append("${it.relativePath}:${it.line}: ${it.snippet}\n") }
                ToolResult.Success(sb.toString().trimEnd())
            } catch (e: AppError) {
                ToolResult.Failure(e.userMessage)
            }
        }
    }
}

/** Minimal line diff used for change previews shown to the user and model. */
object LineDiff {
    fun preview(before: String, after: String, maxLines: Int = 60): String {
        val oldLines = before.split('\n')
        val newLines = after.split('\n')
        val sb = StringBuilder()
        var shown = 0
        var i = 0
        var j = 0
        while (i < oldLines.size && j < newLines.size && shown < maxLines) {
            if (oldLines[i] == newLines[j]) { i++; j++; continue }
            sb.append("- ${oldLines[i]}\n")
            sb.append("+ ${newLines[j]}\n")
            shown += 2
            i++; j++
        }
        while (i < oldLines.size && shown < maxLines) { sb.append("- ${oldLines[i++]}\n"); shown++ }
        while (j < newLines.size && shown < maxLines) { sb.append("+ ${newLines[j++]}\n"); shown++ }
        if (shown >= maxLines) sb.append("... (truncated preview)")
        return sb.toString().trimEnd()
    }
}
