package com.novaai.editor

import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import io.github.rosemoe.sora.widget.schemes.SchemeDarcula

/**
 * NOVA's dark editor color scheme: deep charcoal background with neon accents.
 */
class NovaEditorColorScheme : SchemeDarcula() {

    override fun applyDefault() {
        super.applyDefault()
        setColor(EditorColorScheme.BACKGROUND, 0xFF0E0E14.toInt())
        setColor(EditorColorScheme.WHOLE_BACKGROUND, 0xFF0B0B10.toInt())
        setColor(EditorColorScheme.TEXT_NORMAL, 0xFFE6E6EF.toInt())
        setColor(EditorColorScheme.KEYWORD, 0xFFB388FF.toInt())
        setColor(EditorColorScheme.OPERATOR, 0xFF64B5F6.toInt())
        setColor(EditorColorScheme.LITERAL, 0xFF4DD0E1.toInt())
        setColor(EditorColorScheme.COMMENT, 0xFF6E6E80.toInt())
        setColor(EditorColorScheme.FUNCTION_NAME, 0xFF82AAFF.toInt())
        setColor(EditorColorScheme.IDENTIFIER_NAME, 0xFFE6E6EF.toInt())
        setColor(EditorColorScheme.IDENTIFIER_VAR, 0xFFE6E6EF.toInt())
        setColor(EditorColorScheme.FUNCTION_NAME, 0xFF80CBC4.toInt())
        setColor(EditorColorScheme.ANNOTATION, 0xFFFFAB91.toInt())
        setColor(EditorColorScheme.HTML_TAG, 0xFFFF8A65.toInt())
        setColor(EditorColorScheme.ATTRIBUTE_NAME, 0xFF82AAFF.toInt())
        setColor(EditorColorScheme.ATTRIBUTE_VALUE, 0xFFA5D6A7.toInt())
        setColor(EditorColorScheme.LINE_NUMBER, 0xFF4A4A5C.toInt())
        setColor(EditorColorScheme.LINE_NUMBER_BACKGROUND, 0xFF101017.toInt())
        setColor(EditorColorScheme.LINE_NUMBER_CURRENT, 0xFFB388FF.toInt())
        setColor(EditorColorScheme.LINE_DIVIDER, 0xFF1E1E2A.toInt())
        setColor(EditorColorScheme.CURRENT_LINE, 0xFF15151E.toInt())
        setColor(EditorColorScheme.SELECTION_INSERT, 0xFFB388FF.toInt())
        setColor(EditorColorScheme.SELECTION_HANDLE, 0xFFB388FF.toInt())
        setColor(EditorColorScheme.SELECTED_TEXT_BACKGROUND, 0xFF2A2A3E.toInt())
        setColor(EditorColorScheme.MATCHED_TEXT_BACKGROUND, 0xFF33263F.toInt())
        setColor(EditorColorScheme.HIGHLIGHTED_DELIMITERS_BACKGROUND, 0xFF2A2A3E.toInt())
        setColor(EditorColorScheme.HIGHLIGHTED_DELIMITERS_FOREGROUND, 0xFFBB86FC.toInt())
        setColor(EditorColorScheme.HIGHLIGHTED_DELIMITERS_UNDERLINE, 0xFFBB86FC.toInt())
        setColor(EditorColorScheme.COMPLETION_WND_BACKGROUND, 0xFF16161F.toInt())
        setColor(EditorColorScheme.COMPLETION_WND_CORNER, 0xFF16161F.toInt())
        setColor(EditorColorScheme.COMPLETION_WND_TEXT_PRIMARY, 0xFFE6E6EF.toInt())
        setColor(EditorColorScheme.COMPLETION_WND_TEXT_SECONDARY, 0xFF9A9AB0.toInt())
        setColor(EditorColorScheme.COMPLETION_WND_ITEM_CURRENT, 0xFF2A2A3E.toInt())
        setColor(EditorColorScheme.SCROLL_BAR_TRACK, 0xFF101017.toInt())
        setColor(EditorColorScheme.SCROLL_BAR_THUMB, 0xFF3A3A50.toInt())
        setColor(EditorColorScheme.SCROLL_BAR_THUMB_PRESSED, 0xFFBB86FC.toInt())
        setColor(EditorColorScheme.BLOCK_LINE, 0xFF22222E.toInt())
        setColor(EditorColorScheme.BLOCK_LINE_CURRENT, 0xFFB388FF.toInt())
    }
}

object EditorFactory {
    fun create(context: android.content.Context): io.github.rosemoe.sora.widget.CodeEditor {
        val editor = io.github.rosemoe.sora.widget.CodeEditor(context)
        editor.colorScheme = NovaEditorColorScheme()
        editor.isLineNumberEnabled = true
        editor.isWordwrap = true
        editor.tabWidth = 4
        editor.isUndoEnabled = true
        editor.setTextSize(14f)
        editor.isHighlightCurrentLine = true
        editor.isHighlightBracketPair = true
        editor.isCursorAnimationEnabled = false
        return editor
    }
}
