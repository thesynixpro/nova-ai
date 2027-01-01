package com.novaai.agenttools

import com.novaai.core.util.AppError
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/** An agent tool: name, description, JSON schema and executor. */
interface AgentTool {
    val name: String
    val description: String
    val parameters: JsonObject

    suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult
}

/** Lenient argument accessors for model-produced JSON. */
class ToolArgs(val raw: JsonObject) {

    companion object {
        val json: Json = Json { ignoreUnknownKeys = true; isLenient = true }
    }

    fun str(key: String): String? = (raw[key] as? JsonPrimitive)?.let { v ->
        if (v.isString) v.content else v.toString().trim('"')
    }

    fun bool(key: String): Boolean? = (raw[key] as? JsonPrimitive)?.booleanOrNull

    fun int(key: String): Int? = (raw[key] as? JsonPrimitive)?.intOrNull

    fun double(key: String): Double? = (raw[key] as? JsonPrimitive)?.doubleOrNull

    fun long(key: String): Long? = (raw[key] as? JsonPrimitive)?.longOrNull

    fun array(key: String): JsonArray? = raw[key] as? JsonArray

    fun obj(key: String): JsonObject? = raw[key] as? JsonObject

    /** Parses an argument that may arrive as JSON string or already-object. */
    fun parseObject(key: String): JsonObject? {
        val el = raw[key] ?: return null
        return when (el) {
            is JsonObject -> el
            is JsonPrimitive -> try { json.parseToJsonElement(el.content) as? JsonObject } catch (e: Exception) { null }
            else -> null
        }
    }

    fun requireStr(key: String, tool: String): String =
        str(key) ?: throw AppError.InvalidToolCall("$tool: missing or invalid argument '$key'")
}

fun invalidArgs(message: String): ToolResult = ToolResult.Failure(message)
