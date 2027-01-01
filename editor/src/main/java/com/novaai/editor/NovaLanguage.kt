package com.novaai.editor

import android.os.Bundle
import io.github.rosemoe.sora.lang.Language
import io.github.rosemoe.sora.lang.analysis.AnalyzeManager
import io.github.rosemoe.sora.lang.completion.CompletionCancelledException
import io.github.rosemoe.sora.lang.completion.CompletionPublisher
import io.github.rosemoe.sora.lang.format.Formatter
import io.github.rosemoe.sora.lang.smartEnter.NewlineHandleResult
import io.github.rosemoe.sora.lang.smartEnter.NewlineHandler
import io.github.rosemoe.sora.lang.styling.Styles
import io.github.rosemoe.sora.text.CharPosition
import io.github.rosemoe.sora.text.Content
import io.github.rosemoe.sora.text.ContentReference
import io.github.rosemoe.sora.widget.SymbolPairMatch

/**
 * Sora [Language] backed by [LanguageDef] + [NovaAnalyzeManager].
 * Provides highlighting, symbol pairing and indentation-copying newlines.
 */
class NovaLanguage(private val def: LanguageDef) : Language {

    private val manager = NovaAnalyzeManager(def)
    private val symbols: SymbolPairMatch = SymbolPairMatch.DefaultSymbolPairs()
    private val formatter = NoopFormatter()
    private val newlineHandlers: Array<NewlineHandler> = arrayOf(IndentNewlineHandler(def))

    override fun getAnalyzeManager(): AnalyzeManager = manager

    override fun getInterruptionLevel(): Int = Language.INTERRUPTION_LEVEL_SLIGHT

    override fun requireAutoComplete(
        content: ContentReference,
        position: CharPosition,
        publisher: CompletionPublisher,
        extraArguments: Bundle,
    ) { /* no auto-completion */ }

    override fun getIndentAdvance(content: ContentReference, line: Int, column: Int): Int = 0

    override fun useTab(): Boolean = false

    override fun getFormatter(): Formatter = formatter

    override fun getSymbolPairs(): SymbolPairMatch = symbols

    override fun getNewlineHandlers(): Array<NewlineHandler> = newlineHandlers

    override fun destroy() = manager.destroy()

    private class NoopFormatter : Formatter {
        override fun format(text: Content, cursorRange: io.github.rosemoe.sora.text.TextRange) { }
        override fun formatRegion(
            text: Content,
            rangeToFormat: io.github.rosemoe.sora.text.TextRange,
            cursorRange: io.github.rosemoe.sora.text.TextRange,
        ) { }
        override fun setReceiver(receiver: Formatter.FormatResultReceiver?) { }
        override fun destroy() { }
    }
}

/** Copies the current line's indentation on Enter; adds one level after `{`/`[`/`(`/`:` */
class IndentNewlineHandler(private val def: LanguageDef) : NewlineHandler {

    override fun matchesRequirement(text: Content, position: CharPosition, style: Styles?): Boolean =
        position.column > 0

    override fun handleNewline(text: Content, position: CharPosition, style: Styles?, tabSize: Int): NewlineHandleResult {
        val lineText = text.getLine(position.line).toString()
        val indent = lineText.takeWhile { it == ' ' || it == '\t' }
        val trimmed = lineText.trimEnd()
        val last = trimmed.lastOrNull()
        val extra = when {
            last == '{' || last == '[' || last == '(' || last == ':' -> "\t".repeat(if (tabSize > 0) 1 else 1).padEnd(4, ' ')
            else -> ""
        }
        return NewlineHandleResult("\n$indent$extra", 0)
    }
}
