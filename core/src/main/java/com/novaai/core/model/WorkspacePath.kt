package com.novaai.core.model

import com.novaai.core.util.AppError

/**
 * Validates and normalizes workspace-relative paths.
 *
 * The agent only ever works with [relative] paths which are resolved against
 * the selected SAF tree. Every segment is checked so that `..`, absolute paths,
 * null bytes and backslashes can never escape the workspace root.
 */
data class WorkspacePath private constructor(val relative: String) {

    companion object {
        private val BAD_SEGMENT = Regex("^(\\.\\.|\\.|)$")

        /**
         * @throws AppError.InvalidToolCall when the path could escape the workspace
         */
        fun require(rel: String?): WorkspacePath {
            if (rel.isNullOrBlank()) throw AppError.InvalidToolCall("Empty path")
            val trimmed = rel.trim()
            if (trimmed.startsWith("/") || trimmed.contains('\\')) {
                throw AppError.InvalidToolCall("Absolute or backslash paths are not allowed: $trimmed")
            }
            if ('\u0000' in trimmed) throw AppError.InvalidToolCall("Path contains invalid characters")
            val segments = trimmed.split('/')
            val out = ArrayList<String>(segments.size)
            for (s in segments) {
                if (s.isEmpty() || s == ".") continue
                if (s == "..") throw AppError.InvalidToolCall("Path traversal is blocked: $trimmed")
                if (BAD_SEGMENT.matches(s)) throw AppError.InvalidToolCall("Invalid path segment in: $trimmed")
                out.add(s)
            }
            if (out.isEmpty()) throw AppError.InvalidToolCall("Path resolves to the workspace root")
            return WorkspacePath(out.joinToString("/"))
        }

        /** Returns null instead of throwing - useful for UI validation. */
        fun tryRequire(rel: String?): WorkspacePath? = try { require(rel) } catch (e: AppError) { null }
    }

    val segments: List<String> get() = relative.split('/')

    /** Parent relative path, or null when this is a top-level entry. */
    val parent: String?
        get() {
            val idx = relative.lastIndexOf('/')
            return if (idx <= 0) null else relative.substring(0, idx)
        }

    val name: String get() = relative.substringAfterLast('/')

    fun child(childName: String): WorkspacePath {
        if (childName.contains('/') || childName.contains('\\') || childName == ".." || childName == "." || childName.isBlank()) {
            throw AppError.InvalidToolCall("Invalid child name: $childName")
        }
        return WorkspacePath("$relative/$childName")
    }

    override fun toString(): String = relative
}
