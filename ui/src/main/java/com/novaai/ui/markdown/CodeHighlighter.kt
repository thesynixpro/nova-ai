package com.novaai.ui.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import com.novaai.editor.LanguageDef
import com.novaai.editor.LanguageDefs
import com.novaai.ui.theme.NovaBlue
import com.novaai.ui.theme.NovaCyan
import com.novaai.ui.theme.NovaPurple
import com.novaai.ui.theme.NovaText
import com.novaai.ui.theme.NovaTextFaint

/**
 * Lightweight regex/tokenizer-based highlighter for markdown code blocks.
 * Produces an [AnnotatedString] with monospace + color spans.
 */
object CodeHighlighter {

    val Mono = FontFamily.Monospace

    private val strColor = Color(0xFFA5D6A7)
    private val commentColor = NovaTextFaint

    fun highlight(code: String, language: String): AnnotatedString {
        val def = languageDef(language)
        val builder = AnnotatedString.Builder()
        var inBlock = false

        code.split('\n').forEach { rawLine ->
            val line = rawLine.removeSuffix("\r")
            val segments = tokenizeLine(def, line) { block -> inBlock = block }
            if (segments.isEmpty()) {
                builder.append(line)
            } else {
                var pos = 0
                segments.forEach { (start, end, color) ->
                    if (start > pos) builder.append(line.substring(pos, start))
                    builder.append(line.substring(start, end), SpanStyle(color = color, fontFamily = Mono))
                    pos = end
                }
                if (pos < line.length) builder.append(line.substring(pos))
            }
            builder.append('\n')
        }
        return builder.toAnnotatedString()
    }

    private fun languageDef(language: String): LanguageDef {
        val ext = language.trim().lowercase().trimStart('.')
        return LanguageDefs.byExtension[ext] ?: LanguageDefs.PLAIN
    }

    private data class Seg(val start: Int, val end: Int, val color: Color)

    private fun tokenizeLine(def: LanguageDef, line: String, setBlock: (Boolean) -> Unit): List<Seg> {
        val out = ArrayList<Seg>()
        var i = 0
        var inBlock = false
        val len = line.length

        fun add(start: Int, end: Int, color: Color) {
            if (end > start) out.add(Seg(start, end, color))
        }

        while (i < len) {
            val c = line[i]
            when {
                inBlock -> {
                    val endDef = def.blockCommentEnd
                    if (endDef == null) { i = len; continue }
                    val end = line.indexOf(endDef, i)
                    if (end < 0) { add(i, len, commentColor); i = len }
                    else { add(i, end + endDef.length, commentColor); i = end + endDef.length; inBlock = false }
                }
                def.lineComment != null && line.startsWith(def.lineComment, i) -> {
                    add(i, len, commentColor); i = len
                }
                def.blockCommentStart != null && def.blockCommentEnd != null &&
                    line.startsWith(def.blockCommentStart, i) -> {
                    val end = line.indexOf(def.blockCommentEnd, i + def.blockCommentStart.length)
                    if (end < 0) { add(i, len, commentColor); i = len; inBlock = true }
                    else { add(i, end + def.blockCommentEnd.length, commentColor); i = end + def.blockCommentEnd.length }
                }
                c in def.quotes -> {
                    val end = scanString(line, i, c, def.escapesInStrings)
                    add(i, end, strColor); i = end
                }
                c.isDigit() -> {
                    val end = scanNumber(line, i)
                    add(i, end, NovaCyan); i = end
                }
                def.hasIdentifiers && (c.isLetter() || c == '_') -> {
                    val end = scanWord(line, i)
                    val word = line.substring(i, end)
                    val color = classify(def, word)
                    if (color != null) add(i, end, color)
                    i = end
                }
                c in def.operators -> {
                    add(i, i + 1, NovaBlue); i++
                }
                else -> i++
            }
        }
        setBlock(inBlock)
        return out
    }

    private fun classify(def: LanguageDef, word: String): Color? {
        val w = if (def.caseInsensitiveKeywords) word.lowercase() else word
        return when {
            def.literalKeywords.contains(w) -> NovaCyan
            def.keywords.contains(w) -> NovaPurple
            def.typeKeywords.contains(w) -> NovaBlue
            w.startsWith('#') && word.length > 1 -> NovaCyan
            else -> null
        }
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

    /** Converts a color-tagged code string to the annotated string with italic comments. */
    fun styleFor(color: Color): SpanStyle = SpanStyle(color = color, fontFamily = Mono)
}

/** Reused by the renderer for inline code. */
val InlineCodeStyle = SpanStyle(
    color = Color(0xFFB9E6FF),
    background = Color(0xFF1A2233),
    fontFamily = FontFamily.Monospace,
)
