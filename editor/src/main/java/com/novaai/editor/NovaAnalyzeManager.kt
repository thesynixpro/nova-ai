package com.novaai.editor

import io.github.rosemoe.sora.lang.analysis.SimpleAnalyzeManager
import io.github.rosemoe.sora.lang.styling.MappedSpans
import io.github.rosemoe.sora.lang.styling.Span
import io.github.rosemoe.sora.lang.styling.Styles
import io.github.rosemoe.sora.lang.styling.textStyle
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

/**
 * Whole-file analyzer for [LanguageDef]. Tokenizes every line on a background
 * thread and produces per-line [Span] lists for the editor.
 */
class NovaAnalyzeManager(private val def: LanguageDef) : SimpleAnalyzeManager<Unit>() {

    override fun analyze(text: StringBuilder, delegate: Delegate<Unit>): Styles {
        val builder = MappedSpans.Builder()
        val lines = text.toString().split('\n')
        var inBlockComment = false
        var inMarkdownFence = false

        for ((index, rawLine) in lines.withIndex()) {
            if (delegate.isCancelled) break
            val line = rawLine.removeSuffix("\r")
            val spans = ArrayList<Span>()

            when {
                def.markdown -> tokenizeMarkdown(line, spans) { fence -> inMarkdownFence = fence }
                def.htmlLike -> tokenizeHtml(line, spans)
                else -> tokenizeCstyle(line, spans) { block -> inBlockComment = block }
            }

            // Lines the tokenizer left untouched still need a base span.
            if (spans.isEmpty()) {
                spans.add(Span.obtain(0, textStyle(EditorColorScheme.TEXT_NORMAL)))
            } else if (spans.first().column != 0) {
                spans.add(0, Span.obtain(0, textStyle(EditorColorScheme.TEXT_NORMAL)))
            }
            spans.forEach { builder.add(index, it) }
        }
        builder.addNormalIfNull()
        return Styles(builder.build())
    }

    // ------------------------------------------------------------- C-like

    private fun tokenizeCstyle(line: String, spans: MutableList<Span>, setBlock: (Boolean) -> Unit) {
        var i = 0
        var inBlock = false
        val len = line.length

        fun add(start: Int, end: Int, color: Int, bold: Boolean = false, italic: Boolean = false) {
            if (end > start) spans.add(Span.obtain(start, textStyle(color, 0, bold, italic, false, false)))
        }

        while (i < len) {
            val c = line[i]
            when {
                inBlock -> {
                    val endDef = def.blockCommentEnd ?: return
                    val end = line.indexOf(endDef, i)
                    if (end < 0) {
                        add(i, len, EditorColorScheme.COMMENT, italic = true)
                        i = len
                    } else {
                        add(i, end + endDef.length, EditorColorScheme.COMMENT, italic = true)
                        i = end + endDef.length
                        inBlock = false
                    }
                }
                def.lineComment != null && line.startsWith(def.lineComment, i) -> {
                    add(i, len, EditorColorScheme.COMMENT, italic = true)
                    i = len
                }
                def.blockCommentStart != null && def.blockCommentEnd != null &&
                    line.startsWith(def.blockCommentStart, i) -> {
                    val end = line.indexOf(def.blockCommentEnd, i + def.blockCommentStart.length)
                    if (end < 0) {
                        add(i, len, EditorColorScheme.COMMENT, italic = true)
                        i = len
                        inBlock = true
                    } else {
                        add(i, end + def.blockCommentEnd.length, EditorColorScheme.COMMENT, italic = true)
                        i = end + def.blockCommentEnd.length
                    }
                }
                c in def.quotes -> {
                    val end = scanString(line, i, c, def.escapesInStrings)
                    add(i, end, EditorColorScheme.LITERAL)
                    i = end
                }
                c.isDigit() || (c == '.' && i + 1 < len && line[i + 1].isDigit()) -> {
                    val end = scanNumber(line, i)
                    add(i, end, EditorColorScheme.LITERAL)
                    i = end
                }
                def.hasIdentifiers && (c.isLetter() || c == '_') -> {
                    val end = scanWord(line, i)
                    val word = line.substring(i, end)
                    val color = classifyWord(word)
                    if (color != null) add(i, end, color)
                    i = end
                }
                c in def.operators -> {
                    add(i, i + 1, EditorColorScheme.OPERATOR)
                    i++
                }
                else -> i++
            }
        }
        setBlock(inBlock)
    }

    private fun scanString(line: String, start: Int, quote: Char, escapes: Boolean): Int {
        var i = start + 1
        while (i < line.length) {
            val c = line[i]
            if (c == '\\' && escapes && i + 1 < line.length) { i += 2; continue }
            if (c == quote) return i + 1
            i++
        }
        return line.length
    }

    private fun scanNumber(line: String, start: Int): Int {
        var i = start
        while (i < line.length) {
            val c = line[i]
            if (c.isDigit() || c == '.' || c == '_' || c == 'x' || c == 'X' || c == 'e' || c == 'E' ||
                c == '+' || c == '-' || (c in 'a'..'f') || (c in 'A'..'F')
            ) {
                // only continue when it plausibly belongs to the number
                val next = if (i + 1 < line.length) line[i + 1] else ' '
                if ((c == '+' || c == '-') && next != 'e' && next != 'E') break
                i++
            } else break
        }
        return i
    }

    private fun scanWord(line: String, start: Int): Int {
        var i = start
        while (i < line.length) {
            val c = line[i]
            if (c.isLetterOrDigit() || c == '_' || c == '$' || c == '-' || c == '#') i++ else break
        }
        return i
    }

    private fun classifyWord(word: String): Int? {
        val w = if (def.caseInsensitiveKeywords) word.lowercase() else word
        return when {
            def.literalKeywords.contains(w) -> EditorColorScheme.LITERAL
            def.keywords.contains(w) -> EditorColorScheme.KEYWORD
            def.typeKeywords.contains(w) -> EditorColorScheme.FUNCTION_NAME
            w.startsWith('#') && word.length > 1 -> EditorColorScheme.LITERAL // css hex
            else -> null
        }
    }

    // --------------------------------------------------------------- HTML

    private fun tokenizeHtml(line: String, spans: MutableList<Span>) {
        var i = 0
        val len = line.length

        fun add(start: Int, end: Int, color: Int, bold: Boolean = false, italic: Boolean = false) {
            if (end > start) spans.add(Span.obtain(start, textStyle(color, 0, bold, italic, false, false)))
        }

        while (i < len) {
            if (line.startsWith("<!--", i)) {
                val end = line.indexOf("-->", i + 4)
                if (end < 0) { add(i, len, EditorColorScheme.COMMENT, italic = true); i = len }
                else { add(i, end + 3, EditorColorScheme.COMMENT, italic = true); i = end + 3 }
                continue
            }
            if (line[i] == '<') {
                val tagEnd = line.indexOf('>', i)
                val region = if (tagEnd < 0) len else tagEnd + 1
                // closing tag
                if (i + 1 < len && (line[i + 1] == '/' || line[i + 1] == '!')) {
                    add(i, region, EditorColorScheme.HTML_TAG)
                    i = region
                    continue
                }
                add(i, i + 1, EditorColorScheme.HTML_TAG) // '<'
                i++
                // tag name
                val nameStart = i
                while (i < region && (line[i].isLetterOrDigit() || line[i] in "-_:.")) i++
                add(nameStart, i, EditorColorScheme.HTML_TAG, bold = true)
                // attributes
                while (i < region) {
                    val ch = line[i]
                    if (ch.isWhitespace() || ch == '/') { i++; continue }
                    if (ch == '>') { i++; break }
                    if (ch == '=') { i++; continue }
                    if (ch == '"' || ch == '\'') {
                        val quote = ch
                        val vStart = i
                        i++
                        while (i < region && line[i] != quote) i++
                        if (i < region) i++
                        add(vStart, i, EditorColorScheme.ATTRIBUTE_VALUE)
                        continue
                    }
                    val aStart = i
                    while (i < region && !line[i].isWhitespace() && line[i] != '=' && line[i] != '>' && line[i] != '/' && line[i] != '"' && line[i] != '\'') i++
                    add(aStart, i, EditorColorScheme.ATTRIBUTE_NAME)
                }
                continue
            }
            // entities
            if (line[i] == '&') {
                val end = line.indexOf(';', i)
                if (end > 0 && end - i < 12) {
                    add(i, end + 1, EditorColorScheme.LITERAL)
                    i = end + 1
                    continue
                }
            }
            i++
        }
    }

    // ----------------------------------------------------------- Markdown

    private fun tokenizeMarkdown(line: String, spans: MutableList<Span>, setFence: (Boolean) -> Unit) {
        fun add(start: Int, end: Int, color: Int, bold: Boolean = false, italic: Boolean = false) {
            if (end > start) spans.add(Span.obtain(start, textStyle(color, 0, bold, italic, false, false)))
        }

        // code fence
        if (line.trimStart().startsWith("```") || line.trimStart().startsWith("~~~")) {
            val start = line.indexOfFirst { it == '`' || it == '~' }.coerceAtLeast(0)
            add(start, line.length, EditorColorScheme.LITERAL)
            setFence(!(line.trimStart().startsWith("```") && line.trim().length > 3))
            return
        }
        // headings
        val trimmed = line.trimStart()
        if (trimmed.startsWith("#") && trimmed.takeWhile { it == '#' }.length in 1..6) {
            val hashCount = trimmed.takeWhile { it == '#' }.length
            val indent = line.length - trimmed.length
            add(indent, indent + hashCount, EditorColorScheme.KEYWORD, bold = true)
            if (trimmed.length > hashCount) add(indent + hashCount, line.length, EditorColorScheme.TEXT_NORMAL, bold = true)
            return
        }
        // blockquote / hr
        if (trimmed.startsWith(">")) {
            add(line.length - trimmed.length, line.length, EditorColorScheme.COMMENT, italic = true)
            return
        }
        // inline pass: backticks, bold, italic, links
        var i = 0
        while (i < line.length) {
            when {
                line[i] == '`' -> {
                    val end = line.indexOf('`', i + 1)
                    if (end > 0) { add(i, end + 1, EditorColorScheme.LITERAL); i = end + 1 } else i++
                }
                (line[i] == '*' || line[i] == '_') -> {
                    if (i + 1 < line.length && line[i + 1] == line[i]) {
                        val end = line.indexOf(line[i].toString() + line[i], i + 2)
                        if (end > 0) { add(i, end + 2, EditorColorScheme.OPERATOR); i = end + 2 } else i++
                    } else i++
                }
                line[i] == '[' -> {
                    val close = line.indexOf(']', i)
                    if (close > 0 && close + 1 < line.length && line[close + 1] == '(') {
                        val urlEnd = line.indexOf(')', close + 2)
                        if (urlEnd > 0) {
                            add(i, close + 1, EditorColorScheme.KEYWORD)
                            add(close + 2, urlEnd, EditorColorScheme.LITERAL)
                            i = urlEnd + 1
                        } else i++
                    } else i++
                }
                else -> i++
            }
        }
    }
}
