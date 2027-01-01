package com.novaai.agenttools

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Builds the JSON Schema parameter objects for each tool. */
object ToolSchemas {

    private fun str(description: String, required: Boolean = false, enum: List<String>? = null): JsonObject =
        buildJsonObject {
            put("type", "string")
            put("description", description)
            if (enum != null) putJsonArray("enum") { enum.forEach { add(JsonPrimitive(it)) } }
            if (required) put("nullable", false)
        }

    private fun int(description: String): JsonObject =
        buildJsonObject { put("type", "integer"); put("description", description) }

    private fun bool(description: String): JsonObject =
        buildJsonObject { put("type", "boolean"); put("description", description) }

    private fun objectSchema(
        properties: Map<String, JsonObject>,
        required: List<String> = emptyList(),
    ): JsonObject = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") { properties.forEach { (k, v) -> put(k, v) } }
        putJsonArray("required") { required.forEach { add(JsonPrimitive(it)) } }
        put("additionalProperties", false)
    }

    val listFiles = objectSchema(
        mapOf(
            "path" to str("Directory relative to the workspace root. Empty string lists the root.", required = true),
        ),
        required = listOf("path"),
    )

    val readFile = objectSchema(
        mapOf(
            "path" to str("File path relative to the workspace root.", required = true),
        ),
        required = listOf("path"),
    )

    val createFile = objectSchema(
        mapOf(
            "path" to str("File path relative to the workspace root (parent folders are created).", required = true),
            "content" to str("Full file content.", required = true),
        ),
        required = listOf("path", "content"),
    )

    val editFile = objectSchema(
        mapOf(
            "path" to str("File path relative to the workspace root.", required = true),
            "old_string" to str("Exact text to find. Must appear exactly once unless replace_all is true.", required = true),
            "new_string" to str("Replacement text.", required = true),
            "replace_all" to bool("When true, replace every occurrence of old_string."),
        ),
        required = listOf("path", "old_string", "new_string"),
    )

    val deleteFile = objectSchema(
        mapOf(
            "path" to str("File or folder path relative to the workspace root.", required = true),
            "recursive" to bool("Delete folders recursively. Required for folders."),
        ),
        required = listOf("path"),
    )

    val createDirectory = objectSchema(
        mapOf(
            "path" to str("Folder path relative to the workspace root.", required = true),
        ),
        required = listOf("path"),
    )

    val renameFile = objectSchema(
        mapOf(
            "path" to str("Current path relative to the workspace root.", required = true),
            "new_name" to str("New name for the file or folder (no slashes).", required = true),
        ),
        required = listOf("path", "new_name"),
    )

    val searchFiles = objectSchema(
        mapOf(
            "query" to str("Name fragment to look for.", required = true),
            "max_results" to int("Maximum number of results (default 50)."),
        ),
        required = listOf("query"),
    )

    val searchInFiles = objectSchema(
        mapOf(
            "query" to str("Text to search inside file contents.", required = true),
            "max_results" to int("Maximum number of matching lines (default 30)."),
        ),
        required = listOf("query"),
    )
}
