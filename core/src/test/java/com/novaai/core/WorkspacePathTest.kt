package com.novaai.core

import com.novaai.core.model.WorkspacePath
import com.novaai.core.util.AppError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class WorkspacePathTest {

    @Test
    fun `normalizes simple paths`() {
        assertEquals("app/src/Main.kt", WorkspacePath.require("app/src/Main.kt").relative)
        assertEquals("a/b/c.txt", WorkspacePath.require("a//b/./c.txt").relative)
    }

    @Test
    fun `rejects traversal`() {
        assertThrows(AppError.InvalidToolCall::class.java) { WorkspacePath.require("../etc/passwd") }
        assertThrows(AppError.InvalidToolCall::class.java) { WorkspacePath.require("a/../../b") }
        assertThrows(AppError.InvalidToolCall::class.java) { WorkspacePath.require("..") }
    }

    @Test
    fun `rejects absolute and backslash paths`() {
        assertThrows(AppError.InvalidToolCall::class.java) { WorkspacePath.require("/etc/passwd") }
        assertThrows(AppError.InvalidToolCall::class.java) { WorkspacePath.require("..\\..\\x") }
    }

    @Test
    fun `tryRequire returns null instead of throwing`() {
        assertNull(WorkspacePath.tryRequire("../escape"))
        assertEquals("ok.txt", WorkspacePath.tryRequire("ok.txt")?.relative)
    }

    @Test
    fun `parent and name`() {
        val p = WorkspacePath.require("app/src/main.kt")
        assertEquals("app/src", p.parent)
        assertEquals("main.kt", p.name)
        assertEquals(null, WorkspacePath.require("main.kt").parent)
    }
}
