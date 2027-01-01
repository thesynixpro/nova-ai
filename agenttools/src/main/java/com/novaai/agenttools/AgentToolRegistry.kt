package com.novaai.agenttools

import com.novaai.agenttools.tools.FileTools
import com.novaai.network.model.FunctionSpec
import com.novaai.network.model.ToolSpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Registry of all agent tools. Also converts them into the OpenAI `tools`
 * payload used for function calling.
 */
class AgentToolRegistry(json: Json = Json { ignoreUnknownKeys = true }) {

    private val tools: List<AgentTool> = FileTools(json).all

    fun byName(name: String): AgentTool? = tools.firstOrNull { it.name == name }

    val names: List<String> get() = tools.map { it.name }

    /** OpenAI function-calling spec for every tool. */
    fun openAiSpecs(): List<ToolSpec> = tools.map { tool ->
        ToolSpec(
            type = "function",
            function = FunctionSpec(
                name = tool.name,
                description = tool.description,
                parameters = tool.parameters,
            ),
        )
    }

    /** The system-prompt description of the tools for providers without function calling. */
    fun promptDescription(): String = buildString {
        appendLine("You can use these workspace tools. To call a tool, output a single JSON block on its own line in exactly this form:")
        appendLine("{{nova_tool:{\"tool\":\"tool_name\",\"args\":{...}}}}")
        appendLine("Available tools:")
        tools.forEach { tool ->
            appendLine("- ${tool.name}: ${tool.description}")
        }
        appendLine("After a tool result, continue working toward the user's goal. Never invent results - only report what tools actually returned.")
    }
}

/** Parses a `{{nova_tool:{...}}}` block from assistant text; returns the JSON object or null. */
object StructuredActionParser {
    private val regex = Regex("\\{\\{nova_tool:([\\s\\S]*?)\\}\\}")

    fun find(text: String): String? = regex.find(text)?.groupValues?.get(1)?.trim()

    fun findAll(text: String): List<String> = regex.findAll(text).map { it.groupValues[1].trim() }.toList()

    fun parse(json: Json, payload: String): JsonObject? = try {
        json.parseToJsonElement(payload) as? JsonObject
    } catch (e: Exception) {
        null
    }
}
