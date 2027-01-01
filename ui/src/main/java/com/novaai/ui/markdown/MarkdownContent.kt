package com.novaai.ui.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberHorizontalScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import com.novaai.ui.theme.NovaBlue
import com.novaai.ui.theme.NovaBorder
import com.novaai.ui.theme.NovaCyan
import com.novaai.ui.theme.NovaPurple
import com.novaai.ui.theme.NovaSuccess
import com.novaai.ui.theme.NovaSurfaceHigh
import com.novaai.ui.theme.NovaText
import com.novaai.ui.theme.NovaTextDim
import com.novaai.ui.theme.NovaTextFaint

private sealed class Block {
    data class Code(val language: String, val code: String) : Block()
    data class Heading(val level: Int, val text: String) : Block()
    data class ListItem(val text: String, val ordered: Boolean, val number: Int) : Block()
    data class Quote(val text: String) : Block()
    data class Paragraph(val text: String) : Block()
    object Rule : Block()
}

private fun parseMarkdown(markdown: String): List<Block> {
    val blocks = ArrayList<Block>()
    val lines = markdown.split('\n')
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        // code fence
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            val lang = trimmed.drop(3).trim()
            val code = StringBuilder()
            i++
            while (i < lines.size) {
                val l = lines[i]
                if (l.trimStart().startsWith("```") || l.trimStart().startsWith("~~~")) { i++; break }
                code.append(l).append('\n')
                i++
            }
            blocks.add(Block.Code(lang, code.toString().trimEnd('\n')))
            continue
        }
        // heading
        val hash = trimmed.takeWhile { it == '#' }
        if (hash.isNotEmpty() && hash.length <= 6 && (trimmed.length == hash.length || trimmed[hash.length] == ' ')) {
            blocks.add(Block.Heading(hash.length, trimmed.drop(hash.length).trim()))
            i++
            continue
        }
        // horizontal rule
        if (trimmed.matches(Regex("(-{3,}|\\*{3,}|_{3,})"))) {
            blocks.add(Block.Rule)
            i++
            continue
        }
        // blockquote
        if (trimmed.startsWith(">")) {
            val quote = trimmed.drop(1).trim()
            val acc = StringBuilder(quote)
            i++
            while (i < lines.size && lines[i].trimStart().startsWith(">")) {
                acc.append('\n').append(lines[i].trim().drop(1).trim())
                i++
            }
            blocks.add(Block.Quote(acc.toString()))
            continue
        }
        // list
        val ul = Regex("^([-*+])\\s+(.*)$").matchEntire(trimmed)
        if (ul != null) {
            blocks.add(Block.ListItem(ul.groupValues[2], ordered = false, number = 0))
            i++
            continue
        }
        val ol = Regex("^(\\d+)[.)]\\s+(.*)$").matchEntire(trimmed)
        if (ol != null) {
            blocks.add(Block.ListItem(ol.groupValues[2], ordered = true, number = ol.groupValues[1].toInt()))
            i++
            continue
        }
        // blank -> paragraph break
        if (trimmed.isEmpty()) {
            i++
            continue
        }
        // paragraph: consume until blank / special line
        val acc = StringBuilder(trimmed)
        i++
        while (i < lines.size) {
            val next = lines[i].trim()
            if (next.isEmpty() || next.startsWith("#") || next.startsWith("```") || next.startsWith(">") ||
                Regex("^([-*+]|\\d+[.)])\\s+").containsMatchIn(next)
            ) break
            acc.append('\n').append(next)
            i++
        }
        blocks.add(Block.Paragraph(acc.toString()))
    }
    return blocks
}

/** Inline formatting: `code`, **bold**, *italic*, [text](url). */
private fun formatInline(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = text.length
    while (i < len) {
        val c = text[i]
        when {
            c == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > 0) {
                    append(text.substring(i + 1, end), InlineCodeStyle)
                    i = end + 1
                } else { append(c); i++ }
            }
            (c == '*' || c == '_') && i + 1 < len && text[i + 1] == c -> {
                val marker = c.toString() + c
                val end = text.indexOf(marker, i + 2)
                if (end > 0) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(text.substring(i + 2, end)) }
                    i = end + 2
                } else { append(c); i++ }
            }
            (c == '*' || c == '_') -> {
                val end = text.indexOf(c, i + 1)
                if (end > 0) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(text.substring(i + 1, end)) }
                    i = end + 1
                } else { append(c); i++ }
            }
            c == '[' -> {
                val close = text.indexOf(']', i)
                if (close > 0 && close + 1 < len && text[close + 1] == '(') {
                    val urlEnd = text.indexOf(')', close + 2)
                    if (urlEnd > 0) {
                        withStyle(SpanStyle(color = NovaBlue, textDecoration = TextDecoration.Underline)) {
                            append(text.substring(i + 1, close))
                        }
                        i = urlEnd + 1
                    } else { append(c); i++ }
                } else { append(c); i++ }
            }
            else -> { append(c); i++ }
        }
    }
}

/**
 * Renders markdown as a column of blocks. Code blocks are syntax-highlighted,
 * horizontally scrollable and copyable.
 */
@Composable
fun MarkdownContent(
    markdown: String,
    modifier: Modifier = Modifier,
    maxCodeHeight: Int = 340,
    onCopy: ((String) -> Unit)? = null,
) {
    val blocks = remember(markdown) { parseMarkdown(markdown) }
    val clipboard = LocalClipboardManager.current

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { block ->
            when (block) {
                is Block.Code -> CodeBlock(block, maxCodeHeight, onCopy ?: { clipboard.setText(AnnotatedString(it)) })
                is Block.Heading -> {
                    val color = when (block.level) {
                        1 -> NovaPurple
                        2 -> NovaCyan
                        else -> NovaText
                    }
                    Text(
                        text = formatInline(block.text),
                        style = when (block.level) {
                            1 -> MaterialTheme.typography.titleLarge
                            2 -> MaterialTheme.typography.titleMedium
                            else -> MaterialTheme.typography.bodyLarge
                        },
                        color = color,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                    )
                }
                is Block.ListItem -> Row {
                    Text(
                        text = if (block.ordered) "${block.number}." else "•",
                        color = NovaPurple,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    Text(text = formatInline(block.text), color = NovaText)
                }
                is Block.Quote -> Text(
                    text = formatInline(block.text),
                    color = NovaTextDim,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF14141E), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                )
                is Block.Rule -> androidx.compose.foundation.layout.Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(NovaBorder, RoundedCornerShape(2.dp))
                        .padding(horizontal = 0.dp, vertical = 0.5.dp),
                )
                is Block.Paragraph -> SelectionContainer {
                    Text(text = formatInline(block.text), color = NovaText, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun CodeBlock(block: Block.Code, maxHeight: Int, onCopy: (String) -> Unit) {
    val annotated = remember(block.code, block.language) { CodeHighlighter.highlight(block.code, block.language) }
    val langLabel = block.language.ifBlank { "code" }

    Column(
        Modifier
            .fillMaxWidth()
            .background(NovaSurfaceHigh, RoundedCornerShape(12.dp))
            .padding(0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF16161F))
                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = langLabel,
                color = NovaTextFaint,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
            IconButton(onClick = { onCopy(block.code) }, modifier = Modifier.padding(0.dp)) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy code", tint = NovaTextDim)
            }
        }
        SelectionContainer {
            Text(
                text = annotated,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                color = NovaText,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight.dp)
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberHorizontalScrollState())
                    .padding(12.dp),
            )
        }
    }
}
