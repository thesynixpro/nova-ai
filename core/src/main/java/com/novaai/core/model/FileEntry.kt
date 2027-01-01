package com.novaai.core.model

import kotlinx.serialization.Serializable

/**
 * A single entry in the workspace file tree.
 *
 * @param relativePath workspace-relative path using '/' separators, e.g. "app/src/main/MainActivity.kt"
 * @param name last path segment
 * @param isDirectory whether this node is a directory
 * @param sizeBytes file size, 0 for directories or unknown
 * @param modifiedAt epoch millis, 0 if unknown
 */
@Serializable
data class FileEntry(
    val relativePath: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long = 0,
    val modifiedAt: Long = 0,
) {
    val parentPath: String
        get() {
            val idx = relativePath.lastIndexOf('/')
            return if (idx <= 0) "" else relativePath.substring(0, idx)
        }

    val extension: String
        get() {
            val dot = name.lastIndexOf('.')
            return if (dot <= 0 || dot == name.length - 1) "" else name.substring(dot + 1).lowercase()
        }
}
