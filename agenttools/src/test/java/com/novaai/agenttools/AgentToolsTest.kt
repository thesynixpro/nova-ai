package com.novaai.agenttools

import com.novaai.agenttools.tools.LineDiff
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentToolsTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun `registry exposes all nine tools`() {
        val registry = AgentToolRegistry()
        assertEquals(9, registry.names.size)
        listOf(
            "list_files", "read_file", "create_file", "edit_file", "delete_file",
            "create_directory", "rename_file", "search_files", "search_in_files",
        ).forEach { assertNotNull(registry.byName(it)) }
        assertNull(registry.byName("rm -rf"))
    }

    @Test
    fun `openai specs are valid function schemas`() {
        val registry = AgentToolRegistry()
        val specs = registry.openAiSpecs()
        assertEquals(9, specs.size)
        specs.forEach { spec ->
            assertEquals("function", spec.type)
            assertTrue(spec.function.name.isNotBlank())
            assertEquals("object", spec.function.parameters["type"]?.toString()?.trim('"'))
        }
    }

    @Test
    fun `structured action parser finds blocks`() {
        val text = "I'll check the project.\n{{nova_tool:{\"tool\":\"list_files\",\"args\":{\"path\":\"\"}}}}\nDone."
        val payload = StructuredActionParser.find(text)
        assertNotNull(payload)
        val action = StructuredActionParser.parse(json, payload!!)
        assertEquals("list_files", action?.get("tool")?.toString()?.trim('"'))
    }

    @Test
    fun `structured action parser ignores plain text`() {
        assertNull(StructuredActionParser.find("no action here"))
    }

    @Test
    fun `line diff previews additions and removals`() {
        val before = "a\nb\nc"
        val after = "a\nB\nc"
        val diff = LineDiff.preview(before, after)
        assertTrue(diff.contains("- b"))
        assertTrue(diff.contains("+ B"))
    }

    @Test
    fun `tool args accessors handle lenient json`() {
        val args = json.parseToJsonElement("""{"path":"a/b.txt","replace_all":true,"max":3}""").jsonObject
        val a = ToolArgs(json, args)
        assertEquals("a/b.txt", a.str("path"))
        assertEquals(true, a.bool("replace_all"))
        assertEquals(3, a.int("max"))
    }
}
