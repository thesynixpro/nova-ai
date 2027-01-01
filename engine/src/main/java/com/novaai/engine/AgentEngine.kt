package com.novaai.engine

import com.novaai.agenttools.AgentToolRegistry
import com.novaai.agenttools.BackupStore
import com.novaai.agenttools.ExecutionPolicy
import com.novaai.agenttools.OpDecision
import com.novaai.agenttools.StructuredActionParser
import com.novaai.agenttools.ToolContext
import com.novaai.agenttools.ToolResult
import com.novaai.agenttools.ToolArgs
import com.novaai.core.util.AppError
import com.novaai.core.util.Time
import com.novaai.network.OpenAIClient
import com.novaai.network.model.ChatMessage
import com.novaai.network.model.OpenAIEndpoint
import com.novaai.network.model.ToolCall
import com.novaai.providers.ProviderConfig
import com.novaai.workspace.WorkspaceManager
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import android.net.Uri

enum class ActivityStatus { Pending, Running, Done, Failed, Denied }

/** One row in the agent activity panel. */
data class AgentActivity(
    val id: Long,
    val text: String,
    val status: ActivityStatus,
    val timestamp: Long,
)

/** Events the engine emits; the UI renders them as streaming text / cards. */
sealed class AgentEvent {
    data class Delta(val text: String) : AgentEvent()
    data class Activity(val activity: AgentActivity) : AgentEvent()
    data class ToolStarted(val toolName: String, val summary: String) : AgentEvent()
    data class ToolFinished(val toolName: String, val success: Boolean, val message: String, val durationMs: Long) : AgentEvent()
    data class ToolDenied(val toolName: String, val message: String) : AgentEvent()
    data class Error(val error: AppError) : AgentEvent()
}

data class AgentRunResult(
    val content: String,
    val steps: Int,
    val toolCallsUsed: Int,
)

/**
 * Runs the multi-step coding agent: stream the model, execute requested tools,
 * feed results back, repeat until the model finishes or the step limit / user
 * cancellation stops the loop.
 */
class AgentEngine(
    private val client: OpenAIClient,
    private val registry: AgentToolRegistry,
    private val workspace: WorkspaceManager,
    private val backups: BackupStore,
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true },
) {

    suspend fun run(
        provider: ProviderConfig,
        apiKey: String,
        history: List<ChatMessage>,
        workspaceUri: Uri?,
        attachments: List<String> = emptyList(),
        policy: ExecutionPolicy,
        maxSteps: Int = 20,
        emit: (AgentEvent) -> Unit,
    ): AgentRunResult {
        val agentMode = provider.agentModeEnabled
        var toolCallsUsed = 0
        var steps = 0
        var lastError: AppError? = null

        // Workspace context + attachments get folded into the system message.
        val systemPrompt = buildSystemPrompt(workspaceUri, attachments)
        val working = ArrayList<ChatMessage>()
        working.add(ChatMessage.system(systemPrompt))
        working.addAll(history)

        val endpoint = provider.toEndpoint(apiKey)
        val toolSpecs = if (agentMode) registry.openAiSpecs() else null

        while (currentCoroutineContext().isActive && steps < maxSteps) {
            steps++
            emit(AgentEvent.Activity(AgentActivity(nextId(), "Step $steps: consulting the model", ActivityStatus.Running, Time.nowMillis())))

            val outcome = try {
                client.streamChat(
                    endpoint = endpoint,
                    messages = working,
                    tools = toolSpecs,
                    onDelta = { emit(AgentEvent.Delta(it)) },
                )
            } catch (e: AppError) {
                if (e is AppError.Cancelled) throw e
                // Retry once without tools when the provider rejects function calling.
                if (toolSpecs != null && (e is AppError.BadRequest || e is AppError.NotFound)) {
                    val msg = e.message.orEmpty()
                    if (msg.contains("tool", ignoreCase = true) || msg.contains("function", ignoreCase = true)) {
                        emit(AgentEvent.Activity(AgentActivity(nextId(), "Provider rejected tools - retrying without function calling", ActivityStatus.Done, Time.nowMillis())))
                        client.streamChat(
                            endpoint = endpoint,
                            messages = working,
                            tools = null,
                            onDelta = { emit(AgentEvent.Delta(it)) },
                        )
                    } else throw e
                } else throw e
            }

            emit(AgentEvent.Activity(AgentActivity(nextId(), "Step $steps: model responded", ActivityStatus.Done, Time.nowMillis())))

            // 1) Native function calls
            if (!outcome.toolCalls.isNullOrEmpty()) {
                working.add(ChatMessage.assistant(toolCalls = outcome.toolCalls))
                for (call in outcome.toolCalls) {
                    if (!currentCoroutineContext().isActive) break
                    val result = executeTool(call, provider, workspaceUri, policy, emit)
                    working.add(ChatMessage.toolResult(call.id, result))
                    toolCallsUsed++
                }
                continue
            }

            // 2) Structured action blocks (fallback format)
            val actionPayload = StructuredActionParser.find(outcome.content)
            if (actionPayload != null) {
                val action = StructuredActionParser.parse(json, actionPayload)
                if (action != null) {
                    working.add(ChatMessage.assistant(toolCalls = listOf(ToolCall(id = "nova_${toolCallsUsed}", function = com.novaai.network.model.ToolCallFunction(name = action["tool"]?.toString()?.trim('"').orEmpty(), arguments = action["args"]?.toString().orEmpty())))))
                    val result = executeParsedAction(action, provider, workspaceUri, policy, emit)
                    working.add(ChatMessage.toolResult("nova_${toolCallsUsed}", result))
                    toolCallsUsed++
                    continue
                }
            }

            // 3) Final answer
            return AgentRunResult(content = outcome.content, steps = steps, toolCallsUsed = toolCallsUsed)
        }

        if (steps >= maxSteps) {
            emit(AgentEvent.Error(AppError.Unknown(message = "Stopped after $maxSteps agent steps. The task may need to be split into smaller requests.")))
        }
        return AgentRunResult(content = "", steps = steps, toolCallsUsed = toolCallsUsed)
    }

    // ------------------------------------------------------------------ tools

    private suspend fun executeTool(call: ToolCall, provider: ProviderConfig, workspaceUri: Uri?, policy: ExecutionPolicy, emit: (AgentEvent) -> Unit): String {
        val name = call.function.name
        val argsText = call.function.arguments
        val args = try {
            json.parseToJsonElement(argsText) as? JsonObject ?: buildJsonObject { }
        } catch (e: Exception) {
            buildJsonObject { }
        }
        return execute(name, args, provider, workspaceUri, policy, emit)
    }

    private suspend fun executeParsedAction(action: JsonObject, provider: ProviderConfig, workspaceUri: Uri?, policy: ExecutionPolicy, emit: (AgentEvent) -> Unit): String {
        val name = action["tool"]?.toString()?.trim('"') ?: return "{\"error\":\"missing tool name\"}"
        val args = action["args"] as? JsonObject ?: buildJsonObject { }
        return execute(name, args, provider, workspaceUri, policy, emit)
    }

    private suspend fun execute(name: String, args: JsonObject, provider: ProviderConfig, workspaceUri: Uri?, policy: ExecutionPolicy, emit: (AgentEvent) -> Unit): String {
        val tool = registry.byName(name)
        if (tool == null) {
            return json.encodeToString(JsonObject.serializer(), buildJsonObject {
                put("error", "Unknown tool '$name'. Available: ${registry.names.joinToString(", ")}")
            })
        }
        if (workspaceUri == null) {
            return json.encodeToString(JsonObject.serializer(), buildJsonObject {
                put("error", "No workspace is selected. Ask the user to pick a project folder first.")
            })
        }
        val started = Time.nowMillis()
        val summary = summarizeArgs(tool.name, args)
        emit(AgentEvent.ToolStarted(tool.name, summary))
        emit(AgentEvent.Activity(AgentActivity(nextId(), "Running ${tool.name} $summary", ActivityStatus.Running, started)))

        val ctx = ToolContext(
            workspaceUri = workspaceUri,
            workspace = workspace,
            backups = backups,
            policy = policy,
        )
        val result = try {
            tool.execute(args, ctx)
        } catch (e: AppError) {
            ToolResult.Failure(e.userMessage)
        } catch (e: Exception) {
            ToolResult.Failure("Tool crashed: ${e.message ?: "unknown error"}")
        }
        val durationMs = Time.nowMillis() - started

        return when (result) {
            is ToolResult.Success -> {
                emit(AgentEvent.Activity(AgentActivity(nextId(), "${tool.name} succeeded", ActivityStatus.Done, Time.nowMillis())))
                emit(AgentEvent.ToolFinished(tool.name, true, result.summary, durationMs))
                json.encodeToString(JsonObject.serializer(), buildJsonObject {
                    put("ok", true)
                    put("summary", result.summary)
                    put("detail", result.detail)
                })
            }
            is ToolResult.Denied -> {
                emit(AgentEvent.Activity(AgentActivity(nextId(), "${tool.name} denied by user", ActivityStatus.Denied, Time.nowMillis())))
                emit(AgentEvent.ToolDenied(tool.name, result.message))
                json.encodeToString(JsonObject.serializer(), buildJsonObject {
                    put("ok", false)
                    put("error", result.message)
                    put("denied", true)
                })
            }
            is ToolResult.Failure -> {
                emit(AgentEvent.Activity(AgentActivity(nextId(), "${tool.name} failed: ${result.message}", ActivityStatus.Failed, Time.nowMillis())))
                emit(AgentEvent.ToolFinished(tool.name, false, result.message, durationMs))
                json.encodeToString(JsonObject.serializer(), buildJsonObject {
                    put("ok", false)
                    put("error", result.message)
                })
            }
        }
    }

    private fun summarizeArgs(toolName: String, args: JsonObject): String = when (toolName) {
        "list_files" -> args["path"]?.toString()?.trim('"') ?: ""
        "read_file", "create_file", "edit_file", "delete_file", "create_directory", "rename_file" ->
            args["path"]?.toString()?.trim('"') ?: ""
        "search_files", "search_in_files" -> "\"${args["query"]?.toString()?.trim('"').orEmpty()}\""
        else -> ""
    }

    private suspend fun buildSystemPrompt(workspaceUri: Uri?, attachments: List<String>): String {
        val sb = StringBuilder()
        sb.appendLine("You are NOVA, a professional AI coding agent running on Android inside the NOVA AI app.")
        sb.appendLine("You help the user build and maintain software projects. You act autonomously inside their selected project folder using workspace tools.")
        sb.appendLine()
        sb.appendLine("RULES:")
        sb.appendLine("- Only operate inside the selected workspace. Never attempt paths outside it.")
        sb.appendLine("- Use tools to inspect the project before making changes: list_files, read_file, search_in_files.")
        sb.appendLine("- Make focused edits; after editing a file, re-read it to verify the change before reporting success.")
        sb.appendLine("- Never claim a file was created or modified if a tool failed. Report failures honestly.")
        sb.appendLine("- Deleting and renaming ask the user for confirmation automatically - never bypass this.")
        sb.appendLine("- If a tool result is an error, fix your approach and retry; do not loop more than necessary.")
        sb.appendLine("- Prefer exact, minimal edits. Keep the project consistent across related files.")
        sb.appendLine("- When the task is complete, summarize what changed and note anything the user must do next.")
        sb.appendLine()
        if (workspaceUri != null) {
            try {
                val top = workspace.listDirectory(workspaceUri, "").take(40)
                if (top.isNotEmpty()) {
                    sb.appendLine("Current project root contains:")
                    top.forEach { sb.appendLine("  ${if (it.isDirectory) "[dir] " else "      "}${it.name}") }
                }
            } catch (e: Exception) {
                sb.appendLine("(Workspace listing is currently unavailable: ${e.message})")
            }
        }
        if (attachments.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("The user attached these files - treat them as authoritative context:")
            for (rel in attachments.take(10)) {
                sb.appendLine("- $rel")
                if (workspaceUri != null) {
                    try {
                        val read = workspace.read(workspaceUri, rel)
                        val content = if (read.truncated) read.content.takeLast(4000) else read.content
                        sb.appendLine("  Content of $rel:")
                        content.lineSequence().take(400).forEach { sb.appendLine("  | $it") }
                    } catch (e: Exception) {
                        sb.appendLine("  (could not read $rel)")
                    }
                }
            }
        }
        sb.appendLine()
        sb.appendLine(registry.promptDescription())
        return sb.toString()
    }

    private var idCounter = 0L
    private fun nextId(): Long = ++idCounter
}
