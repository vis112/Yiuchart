package com.example.domain.pine

import com.example.model.PineError

class PineException(val error: PineError) : RuntimeException(error.message)

enum class PineTokenType {
    NUMBER,
    STRING,
    COLOR_HEX,
    IDENT,
    TRUE,
    FALSE,
    NA,
    IF,
    ELSE,
    ELIF,
    FOR,
    TO,
    BY,
    VAR,
    AND,
    OR,
    NOT,
    ASSIGN,     // =
    REASSIGN,   // :=
    EQ,         // ==
    NEQ,        // !=
    LT,         // <
    LTE,        // <=
    GT,         // >
    GTE,        // >=
    PLUS,       // +
    MINUS,      // -
    STAR,       // *
    SLASH,      // /
    PERCENT,    // %
    QUESTION,   // ?
    COLON,      // :
    COMMA,      // ,
    DOT,        // .
    LPAREN,     // (
    RPAREN,     // )
    LBRACKET,   // [
    RBRACKET,   // ]
    NEWLINE,
    INDENT,
    DEDENT,
    EOF
}

data class PineToken(
    val type: PineTokenType,
    val lexeme: String,
    val line: Int,
    val column: Int
)

/**
 * Sandboxed Pine Script v5 subset lexer with strict source-size and token-count limits.
 * Produces INDENT/DEDENT tokens to support Pine's indentation-based blocks.
 */
object PineLexer {
    const val MAX_SOURCE_CHARS = 25_000
    const val MAX_TOKENS = 8_000

    private val keywords = mapOf(
        "true" to PineTokenType.TRUE,
        "false" to PineTokenType.FALSE,
        "na" to PineTokenType.NA,
        "if" to PineTokenType.IF,
        "else" to PineTokenType.ELSE,
        "elif" to PineTokenType.ELIF,
        "for" to PineTokenType.FOR,
        "to" to PineTokenType.TO,
        "by" to PineTokenType.BY,
        "var" to PineTokenType.VAR,
        "and" to PineTokenType.AND,
        "or" to PineTokenType.OR,
        "not" to PineTokenType.NOT
    )

    fun tokenize(source: String): List<PineToken> {
        if (source.length > MAX_SOURCE_CHARS) {
            throw PineException(
                PineError(1, 1, "Script exceeds max length of $MAX_SOURCE_CHARS characters.")
            )
        }
        val tokens = ArrayList<PineToken>(minOf(source.length / 2 + 16, MAX_TOKENS))
        val indentStack = ArrayDeque<Int>()
        indentStack.addLast(0)

        var parenDepth = 0
        var bracketDepth = 0
        val lines = source.replace("\r\n", "\n").replace("\r", "\n").split('\n')

        fun emit(type: PineTokenType, lexeme: String, line: Int, col: Int) {
            if (tokens.size >= MAX_TOKENS) {
                throw PineException(
                    PineError(line, col, "Script exceeds max token limit ($MAX_TOKENS tokens).")
                )
            }
            tokens.add(PineToken(type, lexeme, line, col))
        }

        for (lineIdx in lines.indices) {
            val lineNum = lineIdx + 1
            val raw = lines[lineIdx]
            var i = 0
            val len = raw.length

            // Count leading spaces/tabs (tab = 4 spaces). Skip blank & comment-only lines.
            var indent = 0
            while (i < len && (raw[i] == ' ' || raw[i] == '\t')) {
                indent += if (raw[i] == '\t') 4 else 1
                i++
            }
            if (i >= len || (raw[i] == '/' && i + 1 < len && raw[i + 1] == '/')) {
                continue
            }

            if (parenDepth == 0 && bracketDepth == 0) {
                val top = indentStack.last()
                if (indent > top) {
                    indentStack.addLast(indent)
                    emit(PineTokenType.INDENT, "", lineNum, 1)
                } else if (indent < top) {
                    while (indentStack.isNotEmpty() && indentStack.last() > indent) {
                        indentStack.removeLast()
                        emit(PineTokenType.DEDENT, "", lineNum, 1)
                    }
                    if (indentStack.last() != indent) {
                        throw PineException(
                            PineError(lineNum, indent + 1, "Inconsistent indentation level.")
                        )
                    }
                }
            }

            while (i < len) {
                val c = raw[i]
                val col = i + 1
                when {
                    c == ' ' || c == '\t' -> i++
                    c == '/' && i + 1 < len && raw[i + 1] == '/' -> break // line comment
                    c == '"' || c == '\'' -> {
                        val quote = c
                        i++
                        val sb = StringBuilder()
                        var closed = false
                        while (i < len) {
                            val ch = raw[i]
                            if (ch == '\\' && i + 1 < len) {
                                i++
                                when (raw[i]) {
                                    'n' -> sb.append('\n')
                                    't' -> sb.append('\t')
                                    '\\' -> sb.append('\\')
                                    '"' -> sb.append('"')
                                    '\'' -> sb.append('\'')
                                    else -> sb.append(raw[i])
                                }
                                i++
                            } else if (ch == quote) {
                                closed = true
                                i++
                                break
                            } else {
                                sb.append(ch)
                                i++
                            }
                        }
                        if (!closed) {
                            throw PineException(PineError(lineNum, col, "Unterminated string literal."))
                        }
                        emit(PineTokenType.STRING, sb.toString(), lineNum, col)
                    }
                    c == '#' -> {
                        val start = i
                        i++
                        while (i < len && raw[i].isHexDigit()) i++
                        val hex = raw.substring(start, i)
                        val digits = hex.length - 1
                        if (digits != 6 && digits != 8) {
                            throw PineException(
                                PineError(lineNum, col, "Invalid color hex '$hex'. Use #RRGGBB or #AARRGGBB.")
                            )
                        }
                        emit(PineTokenType.COLOR_HEX, hex, lineNum, col)
                    }
                    c.isDigit() || (c == '.' && i + 1 < len && raw[i + 1].isDigit()) -> {
                        val start = i
                        var seenDot = false
                        while (i < len) {
                            val ch = raw[i]
                            if (ch.isDigit()) {
                                i++
                            } else if (ch == '.' && !seenDot) {
                                seenDot = true
                                i++
                            } else {
                                break
                            }
                        }
                        if (i < len && (raw[i] == 'e' || raw[i] == 'E')) {
                            i++
                            if (i < len && (raw[i] == '+' || raw[i] == '-')) i++
                            while (i < len && raw[i].isDigit()) i++
                        }
                        emit(PineTokenType.NUMBER, raw.substring(start, i), lineNum, col)
                    }
                    c.isLetter() || c == '_' -> {
                        val start = i
                        while (i < len && (raw[i].isLetterOrDigit() || raw[i] == '_')) i++
                        val word = raw.substring(start, i)
                        val kwType = keywords[word]
                        emit(kwType ?: PineTokenType.IDENT, word, lineNum, col)
                    }
                    c == ':' && i + 1 < len && raw[i + 1] == '=' -> {
                        emit(PineTokenType.REASSIGN, ":=", lineNum, col)
                        i += 2
                    }
                    c == '=' && i + 1 < len && raw[i + 1] == '=' -> {
                        emit(PineTokenType.EQ, "==", lineNum, col)
                        i += 2
                    }
                    c == '!' && i + 1 < len && raw[i + 1] == '=' -> {
                        emit(PineTokenType.NEQ, "!=", lineNum, col)
                        i += 2
                    }
                    c == '<' && i + 1 < len && raw[i + 1] == '=' -> {
                        emit(PineTokenType.LTE, "<=", lineNum, col)
                        i += 2
                    }
                    c == '>' && i + 1 < len && raw[i + 1] == '=' -> {
                        emit(PineTokenType.GTE, ">=", lineNum, col)
                        i += 2
                    }
                    c == '=' -> { emit(PineTokenType.ASSIGN, "=", lineNum, col); i++ }
                    c == '<' -> { emit(PineTokenType.LT, "<", lineNum, col); i++ }
                    c == '>' -> { emit(PineTokenType.GT, ">", lineNum, col); i++ }
                    c == '+' -> { emit(PineTokenType.PLUS, "+", lineNum, col); i++ }
                    c == '-' -> { emit(PineTokenType.MINUS, "-", lineNum, col); i++ }
                    c == '*' -> { emit(PineTokenType.STAR, "*", lineNum, col); i++ }
                    c == '/' -> { emit(PineTokenType.SLASH, "/", lineNum, col); i++ }
                    c == '%' -> { emit(PineTokenType.PERCENT, "%", lineNum, col); i++ }
                    c == '?' -> { emit(PineTokenType.QUESTION, "?", lineNum, col); i++ }
                    c == ':' -> { emit(PineTokenType.COLON, ":", lineNum, col); i++ }
                    c == ',' -> { emit(PineTokenType.COMMA, ",", lineNum, col); i++ }
                    c == '.' -> { emit(PineTokenType.DOT, ".", lineNum, col); i++ }
                    c == '(' -> { parenDepth++; emit(PineTokenType.LPAREN, "(", lineNum, col); i++ }
                    c == ')' -> {
                        if (parenDepth > 0) parenDepth--
                        emit(PineTokenType.RPAREN, ")", lineNum, col)
                        i++
                    }
                    c == '[' -> { bracketDepth++; emit(PineTokenType.LBRACKET, "[", lineNum, col); i++ }
                    c == ']' -> {
                        if (bracketDepth > 0) bracketDepth--
                        emit(PineTokenType.RBRACKET, "]", lineNum, col)
                        i++
                    }
                    else -> throw PineException(
                        PineError(lineNum, col, "Unexpected character '$c'.")
                    )
                }
            }

            if (parenDepth == 0 && bracketDepth == 0) {
                emit(PineTokenType.NEWLINE, "\n", lineNum, len + 1)
            }
        }

        val lastLine = lines.size.coerceAtLeast(1)
        while (indentStack.size > 1) {
            indentStack.removeLast()
            emit(PineTokenType.DEDENT, "", lastLine, 1)
        }
        emit(PineTokenType.EOF, "", lastLine, 1)
        return tokens
    }

    private fun Char.isHexDigit(): Boolean =
        this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
}
