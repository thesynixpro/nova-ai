package com.novaai.editor

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import io.github.rosemoe.sora.widget.CodeEditor

/**
 * Holds a [CodeEditor] reference so screens can drive undo/redo, text loading
 * and search/replace without fighting Compose recomposition.
 */
class EditorController {
    var editor: CodeEditor? = null
        private set

    fun attach(editor: CodeEditor) {
        this.editor = editor
    }

    fun setText(text: String) {
        editor?.setText(text)
    }

    fun currentText(): String = editor?.text?.toString() ?: ""

    fun undo() = editor?.undo()
    fun redo() = editor?.redo()
    fun canUndo(): Boolean = editor?.canUndo() == true
    fun canRedo(): Boolean = editor?.canRedo() == true

    fun setLanguage(fileName: String) {
        editor?.setEditorLanguage(LanguageRegistry.forFile(fileName))
    }

    /** Replaces every occurrence; returns the number of replacements. */
    fun replaceAll(find: String, replace: String): Int {
        val ed = editor ?: return 0
        if (find.isEmpty()) return 0
        val text = ed.text.toString()
        val count = text.split(find).size - 1
        if (count == 0) return 0
        ed.setText(text.replace(find, replace))
        return count
    }

    /** Finds the first occurrence after the cursor; jumps to it. Returns true when found. */
    fun findNext(query: String): Boolean {
        val ed = editor ?: return false
        if (query.isEmpty()) return false
        val text = ed.text.toString()
        val cursor = ed.cursor.left()
        val start = cursor.index
        var idx = text.indexOf(query, start)
        if (idx < 0) idx = text.indexOf(query)
        if (idx < 0) return false
        var line = 0
        var pos = 0
        while (true) {
            val nl = text.indexOf('\n', pos)
            if (nl < 0 || nl >= idx) break
            line++
            pos = nl + 1
        }
        val lineStart = text.lastIndexOf('\n', idx - 1) + 1
        val column = idx - lineStart
        ed.setSelection(line, column)
        return true
    }

    /** Jumps to a 1-based line. */
    fun gotoLine(line1: Int) {
        val ed = editor ?: return
        val line = (line1 - 1).coerceAtLeast(0)
        ed.setSelection(line, 0)
    }
}

/**
 * Compose wrapper around the Sora editor. The editor instance is created once;
 * the [controller] exposes it for imperative actions.
 */
@Composable
fun CodeEditorView(
    controller: EditorController,
    initialText: String,
    fileName: String,
    fontSize: Float = 14f,
    wordWrap: Boolean = true,
    lineNumbers: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val holder = remember { EditorHolder() }

    DisposableEffect(Unit) {
        onDispose { holder.editor?.release() }
    }

    AndroidView(
        factory = { ctx ->
            val editor = EditorFactory.create(ctx)
            holder.editor = editor
            controller.attach(editor)
            editor.setText(initialText)
            editor.setEditorLanguage(LanguageRegistry.forFile(fileName))
            editor.setTextSize(fontSize)
            editor.isWordwrap = wordWrap
            editor.isLineNumberEnabled = lineNumbers
            editor
        },
        update = { editor ->
            editor.setTextSize(fontSize)
            editor.isWordwrap = wordWrap
            editor.isLineNumberEnabled = lineNumbers
        },
        modifier = modifier.fillMaxSize(),
    )
}

private class EditorHolder {
    var editor: CodeEditor? = null
}
