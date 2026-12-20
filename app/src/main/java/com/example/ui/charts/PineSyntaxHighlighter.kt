package com.example.ui.charts

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Lightweight syntax highlighter for Pine Script v5 subset inside a Compose text field.
 */
class PineSyntaxHighlighter(
    private val isDark: Boolean = true,
    private val errorLine: Int? = null
) : VisualTransformation {

    private val commentColor = if (isDark) Color(0xFF6A788E) else Color(0xFF64748B)
    private val stringColor = if (isDark) Color(0xFF98C379) else Color(0xFF15803D)
    private val numberColor = if (isDark) Color(0xFFE5C07B) else Color(0xFFB45309)
    private val keywordColor = if (isDark) Color(0xFFC678DD) else Color(0xFF7E22CE)
    private val builtinFnColor = if (isDark) Color(0xFF61AFEF) else Color(0xFF1D4ED8)
    private val namespaceColor = if (isDark) Color(0xFF56B6C2) else Color(0xFF0E7490)
    private val seriesColor = if (isDark) Color(0xFFFFB86C) else Color(0xFFC2410C)
    private val operatorColor = if (isDark) Color(0xFFABB2BF) else Color(0xFF475569)
    private val errorLineBg = if (isDark) Color(0x38F23645) else Color(0x22DC2626)

    private val keywords = setOf(
        "if", "else", "elif", "for", "to", "by", "var",
        "and", "or", "not", "true", "false", "na"
    )
    private val builtins = setOf(
        "indicator", "strategy", "plot", "plotshape", "hline", "bgcolor",
        "nz", "fixnan", "iff"
    )
    private val namespaces = setOf("ta", "math", "input", "color", "plot", "hline", "shape", "location", "strategy")
    private val series = setOf("open", "high", "low", "close", "volume", "hl2", "hlc3", "ohlc4", "hlcc4", "bar_index", "time")

    override fun filter(text: AnnotatedString): TransformedText {
        val src = text.text
        val highlighted = buildAnnotatedString {
            append(src)
            val len = src.length
            var lineNum = 1
            var lineStart = 0

            // Highlight error line background first
            if (errorLine != null && errorLine > 0) {
                var idx = 0
                while (idx <= len) {
                    if (idx == len || src[idx] == '\n') {
                        if (lineNum == errorLine && idx > lineStart) {
                            addStyle(SpanStyle(background = errorLineBg), lineStart, idx)
                        }
                        lineNum++
                        lineStart = idx + 1
                    }
                    idx++
                }
            }

            var i = 0
            while (i < len) {
                val c = src[i]
                when {
                    // Comment
                    c == '/' && i + 1 < len && src[i + 1] == '/' -> {
                        val start = i
                        while (i < len && src[i] != '\n') i++
                        addStyle(
                            SpanStyle(color = commentColor, fontStyle = FontStyle.Italic),
                            start,
                            i
                        )
                    }
                    // String
                    c == '"' || c == '\'' -> {
                        val quote = c
                        val start = i
                        i++
                        while (i < len) {
                            if (src[i] == '\\' && i + 1 < len) {
                                i += 2
                            } else if (src[i] == quote) {
                                i++
                                break
                            } else if (src[i] == '\n') {
                                break
                            } else {
                                i++
                            }
                        }
                        addStyle(SpanStyle(color = stringColor), start, i)
                    }
                    // Hex color literal
                    c == '#' -> {
                        val start = i
                        i++
                        while (i < len && (src[i].isDigit() || src[i] in 'a'..'f' || src[i] in 'A'..'F')) i++
                        val hex = src.substring(start + 1, i)
                        val parsedColor = if (hex.length == 6 || hex.length == 8) {
                            runCatching {
                                val raw = if (hex.length == 6) 0xFF000000L or hex.toLong(16) else hex.toLong(16)
                                Color(raw)
                            }.getOrNull()
                        } else null
                        addStyle(
                            SpanStyle(color = parsedColor ?: numberColor, fontWeight = FontWeight.SemiBold),
                            start,
                            i
                        )
                    }
                    // Number
                    c.isDigit() -> {
                        val start = i
                        while (i < len && (src[i].isDigit() || src[i] == '.')) i++
                        addStyle(SpanStyle(color = numberColor), start, i)
                    }
                    // Identifier / Keyword / Namespace
                    c.isLetter() || c == '_' -> {
                        val start = i
                        while (i < len && (src[i].isLetterOrDigit() || src[i] == '_')) i++
                        val word = src.substring(start, i)
                        val followedByDot = i < len && src[i] == '.'
                        val followedByParen = i < len && src[i] == '('
                        val style = when {
                            word in keywords -> SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold)
                            word in namespaces && followedByDot -> SpanStyle(color = namespaceColor, fontWeight = FontWeight.SemiBold)
                            word in builtins && followedByParen -> SpanStyle(color = builtinFnColor, fontWeight = FontWeight.SemiBold)
                            word in series -> SpanStyle(color = seriesColor)
                            followedByParen -> SpanStyle(color = builtinFnColor)
                            else -> null
                        }
                        if (style != null) addStyle(style, start, i)
                    }
                    c == ':' || c == '=' || c == '?' || c == '!' || c == '<' || c == '>' -> {
                        addStyle(SpanStyle(color = operatorColor, fontWeight = FontWeight.Medium), i, i + 1)
                        i++
                    }
                    else -> i++
                }
            }
        }
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}

/**
 * Applies smart indentation when the user inserts a newline (Enter key) in the Pine editor.
 */
fun applyPineAutoIndent(previous: String, next: String, cursorAfterEdit: Int): Pair<String, Int>? {
    if (next.length != previous.length + 1) return null
    val insertedIdx = (cursorAfterEdit - 1).coerceIn(0, next.lastIndex)
    if (next[insertedIdx] != '\n') return null

    val lineStart = next.lastIndexOf('\n', startIndex = (insertedIdx - 1).coerceAtLeast(0))
        .let { if (it < 0) 0 else it + 1 }
    val prevLine = if (insertedIdx > lineStart) next.substring(lineStart, insertedIdx) else ""
    val baseIndent = prevLine.takeWhile { it == ' ' || it == '\t' }.replace("\t", "    ")
    val trimmed = prevLine.trim()
    val extraIndent = if (
        trimmed.startsWith("if ") ||
        trimmed.startsWith("elif ") ||
        trimmed == "else" ||
        trimmed.startsWith("else if ") ||
        trimmed.startsWith("for ")
    ) {
        "    "
    } else {
        ""
    }
    val indent = baseIndent + extraIndent
    if (indent.isEmpty()) return null
    val updated = next.substring(0, insertedIdx + 1) + indent + next.substring(insertedIdx + 1)
    return updated to (insertedIdx + 1 + indent.length)
}
