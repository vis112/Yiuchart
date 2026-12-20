package com.example.domain.pine

import com.example.model.PineError

sealed interface PineStmt {
    val line: Int
    val column: Int
}

data class VarAssignStmt(
    val name: String,
    val value: PineExpr,
    val isVar: Boolean,
    val isReassign: Boolean,
    override val line: Int,
    override val column: Int
) : PineStmt

data class TupleAssignStmt(
    val names: List<String>,
    val value: PineExpr,
    override val line: Int,
    override val column: Int
) : PineStmt

data class IfBranch(
    val condition: PineExpr,
    val body: List<PineStmt>
)

data class IfStmt(
    val branches: List<IfBranch>,
    val elseBody: List<PineStmt>,
    override val line: Int,
    override val column: Int
) : PineStmt

data class ForStmt(
    val loopVar: String,
    val start: PineExpr,
    val end: PineExpr,
    val step: PineExpr?,
    val body: List<PineStmt>,
    override val line: Int,
    override val column: Int
) : PineStmt

data class ExprStmt(
    val expr: PineExpr,
    override val line: Int,
    override val column: Int
) : PineStmt

sealed interface PineExpr {
    val line: Int
    val column: Int
}

data class NumberLit(val value: Double, override val line: Int, override val column: Int) : PineExpr
data class StringLit(val value: String, override val line: Int, override val column: Int) : PineExpr
data class BoolLit(val value: Boolean, override val line: Int, override val column: Int) : PineExpr
data class ColorLit(val argb: Long, override val line: Int, override val column: Int) : PineExpr
data class NaLit(override val line: Int, override val column: Int) : PineExpr
data class IdentExpr(val name: String, override val line: Int, override val column: Int) : PineExpr
data class ListLit(val items: List<PineExpr>, override val line: Int, override val column: Int) : PineExpr

data class MemberExpr(
    val target: PineExpr,
    val member: String,
    override val line: Int,
    override val column: Int
) : PineExpr

data class UnaryExpr(
    val op: String,
    val operand: PineExpr,
    override val line: Int,
    override val column: Int
) : PineExpr

data class BinaryExpr(
    val left: PineExpr,
    val op: String,
    val right: PineExpr,
    override val line: Int,
    override val column: Int
) : PineExpr

data class TernaryExpr(
    val condition: PineExpr,
    val thenExpr: PineExpr,
    val elseExpr: PineExpr,
    override val line: Int,
    override val column: Int
) : PineExpr

data class IndexExpr(
    val target: PineExpr,
    val offset: PineExpr,
    override val line: Int,
    override val column: Int
) : PineExpr

data class CallArg(
    val name: String?,
    val value: PineExpr
)

data class CallExpr(
    val calleeName: String,
    val args: List<CallArg>,
    val siteId: Int,
    override val line: Int,
    override val column: Int
) : PineExpr

/**
 * Recursive-descent parser for the YouChart Pine Script v5 subset.
 */
class PineParser(private val tokens: List<PineToken>) {
    private var pos = 0
    private var depth = 0
    private var nextSiteId = 1

    fun parseProgram(): List<PineStmt> {
        val stmts = ArrayList<PineStmt>()
        skipNewlines()
        while (!check(PineTokenType.EOF)) {
            stmts.add(parseStatement())
            skipNewlines()
        }
        return stmts
    }

    private fun parseStatement(): PineStmt {
        enterDepth()
        try {
            skipNewlines()
            val tok = peek()
            return when (tok.type) {
                PineTokenType.VAR -> parseVarStmt()
                PineTokenType.IF -> parseIfStmt()
                PineTokenType.FOR -> parseForStmt()
                PineTokenType.LBRACKET -> parseTupleAssignOrExpr()
                PineTokenType.IDENT -> {
                    val next = peek(1)
                    if (next.type == PineTokenType.ASSIGN || next.type == PineTokenType.REASSIGN) {
                        val name = advance().lexeme
                        val isReassign = advance().type == PineTokenType.REASSIGN
                        val expr = parseExpr()
                        consumeOptionalNewline()
                        VarAssignStmt(name, expr, isVar = false, isReassign = isReassign, line = tok.line, column = tok.column)
                    } else {
                        val expr = parseExpr()
                        consumeOptionalNewline()
                        ExprStmt(expr, tok.line, tok.column)
                    }
                }
                else -> {
                    val expr = parseExpr()
                    consumeOptionalNewline()
                    ExprStmt(expr, tok.line, tok.column)
                }
            }
        } finally {
            depth--
        }
    }

    private fun parseVarStmt(): PineStmt {
        val varTok = advance()
        // Optional type hint like `var float x = na` or `var int count = 0`
        val firstIdent = expect(PineTokenType.IDENT, "Expected variable name after 'var'.")
        val name = if (check(PineTokenType.IDENT)) {
            advance().lexeme
        } else {
            firstIdent.lexeme
        }
        expect(PineTokenType.ASSIGN, "Expected '=' in var declaration.")
        val value = parseExpr()
        consumeOptionalNewline()
        return VarAssignStmt(name, value, isVar = true, isReassign = false, line = varTok.line, column = varTok.column)
    }

    private fun parseTupleAssignOrExpr(): PineStmt {
        val start = peek()
        val saved = pos
        val names = ArrayList<String>()
        advance() // '['
        if (check(PineTokenType.IDENT)) {
            names.add(advance().lexeme)
            while (match(PineTokenType.COMMA)) {
                if (!check(PineTokenType.IDENT)) {
                    pos = saved
                    val expr = parseExpr()
                    consumeOptionalNewline()
                    return ExprStmt(expr, start.line, start.column)
                }
                names.add(advance().lexeme)
            }
            if (match(PineTokenType.RBRACKET) && match(PineTokenType.ASSIGN)) {
                val value = parseExpr()
                consumeOptionalNewline()
                return TupleAssignStmt(names, value, start.line, start.column)
            }
        }
        pos = saved
        val expr = parseExpr()
        consumeOptionalNewline()
        return ExprStmt(expr, start.line, start.column)
    }

    private fun parseIfStmt(): PineStmt {
        val ifTok = advance()
        val branches = ArrayList<IfBranch>()
        val cond = parseExpr()
        val body = parseBlock()
        branches.add(IfBranch(cond, body))

        var elseBody: List<PineStmt> = emptyList()
        while (true) {
            skipNewlines()
            if (match(PineTokenType.ELIF)) {
                val c = parseExpr()
                branches.add(IfBranch(c, parseBlock()))
            } else if (match(PineTokenType.ELSE)) {
                if (match(PineTokenType.IF)) {
                    val c = parseExpr()
                    branches.add(IfBranch(c, parseBlock()))
                } else {
                    elseBody = parseBlock()
                    break
                }
            } else {
                break
            }
        }
        return IfStmt(branches, elseBody, ifTok.line, ifTok.column)
    }

    private fun parseForStmt(): PineStmt {
        val forTok = advance()
        val loopVar = expect(PineTokenType.IDENT, "Expected loop variable name after 'for'.").lexeme
        expect(PineTokenType.ASSIGN, "Expected '=' in for loop.")
        val start = parseExpr()
        expect(PineTokenType.TO, "Expected 'to' in for loop.")
        val end = parseExpr()
        val step = if (match(PineTokenType.BY)) parseExpr() else null
        val body = parseBlock()
        return ForStmt(loopVar, start, end, step, body, forTok.line, forTok.column)
    }

    private fun parseBlock(): List<PineStmt> {
        val stmts = ArrayList<PineStmt>()
        if (check(PineTokenType.NEWLINE)) {
            skipNewlines()
            if (match(PineTokenType.INDENT)) {
                skipNewlines()
                while (!check(PineTokenType.DEDENT) && !check(PineTokenType.EOF)) {
                    stmts.add(parseStatement())
                    skipNewlines()
                }
                match(PineTokenType.DEDENT)
                return stmts
            }
        }
        // Single-line inline body fallback
        if (!check(PineTokenType.EOF) && !check(PineTokenType.NEWLINE) && !check(PineTokenType.DEDENT)) {
            stmts.add(parseStatement())
            return stmts
        }
        throw PineException(PineError(peek().line, peek().column, "Expected indented block."))
    }

    private fun parseExpr(): PineExpr = parseTernary()

    private fun parseTernary(): PineExpr {
        enterDepth()
        try {
            val cond = parseOr()
            if (match(PineTokenType.QUESTION)) {
                val thenExpr = parseTernary()
                expect(PineTokenType.COLON, "Expected ':' in ternary expression.")
                val elseExpr = parseTernary()
                return TernaryExpr(cond, thenExpr, elseExpr, cond.line, cond.column)
            }
            return cond
        } finally {
            depth--
        }
    }

    private fun parseOr(): PineExpr {
        var expr = parseAnd()
        while (match(PineTokenType.OR)) {
            val right = parseAnd()
            expr = BinaryExpr(expr, "or", right, expr.line, expr.column)
        }
        return expr
    }

    private fun parseAnd(): PineExpr {
        var expr = parseEquality()
        while (match(PineTokenType.AND)) {
            val right = parseEquality()
            expr = BinaryExpr(expr, "and", right, expr.line, expr.column)
        }
        return expr
    }

    private fun parseEquality(): PineExpr {
        var expr = parseComparison()
        while (check(PineTokenType.EQ) || check(PineTokenType.NEQ)) {
            val op = advance().lexeme
            val right = parseComparison()
            expr = BinaryExpr(expr, op, right, expr.line, expr.column)
        }
        return expr
    }

    private fun parseComparison(): PineExpr {
        var expr = parseAdditive()
        while (check(PineTokenType.LT) || check(PineTokenType.LTE) || check(PineTokenType.GT) || check(PineTokenType.GTE)) {
            val op = advance().lexeme
            val right = parseAdditive()
            expr = BinaryExpr(expr, op, right, expr.line, expr.column)
        }
        return expr
    }

    private fun parseAdditive(): PineExpr {
        var expr = parseMultiplicative()
        while (check(PineTokenType.PLUS) || check(PineTokenType.MINUS)) {
            val op = advance().lexeme
            val right = parseMultiplicative()
            expr = BinaryExpr(expr, op, right, expr.line, expr.column)
        }
        return expr
    }

    private fun parseMultiplicative(): PineExpr {
        var expr = parseUnary()
        while (check(PineTokenType.STAR) || check(PineTokenType.SLASH) || check(PineTokenType.PERCENT)) {
            val op = advance().lexeme
            val right = parseUnary()
            expr = BinaryExpr(expr, op, right, expr.line, expr.column)
        }
        return expr
    }

    private fun parseUnary(): PineExpr {
        val tok = peek()
        return when {
            match(PineTokenType.MINUS) -> UnaryExpr("-", parseUnary(), tok.line, tok.column)
            match(PineTokenType.PLUS) -> UnaryExpr("+", parseUnary(), tok.line, tok.column)
            match(PineTokenType.NOT) -> UnaryExpr("not", parseUnary(), tok.line, tok.column)
            else -> parsePostfix()
        }
    }

    private fun parsePostfix(): PineExpr {
        var expr = parsePrimary()
        while (true) {
            when {
                match(PineTokenType.DOT) -> {
                    val memberTok = expect(PineTokenType.IDENT, "Expected identifier after '.'.")
                    expr = MemberExpr(expr, memberTok.lexeme, expr.line, expr.column)
                }
                match(PineTokenType.LBRACKET) -> {
                    val offset = parseExpr()
                    expect(PineTokenType.RBRACKET, "Expected ']' after series offset.")
                    expr = IndexExpr(expr, offset, expr.line, expr.column)
                }
                match(PineTokenType.LPAREN) -> {
                    val calleeName = flattenCalleeName(expr)
                        ?: throw PineException(PineError(expr.line, expr.column, "Invalid function call target."))
                    val args = ArrayList<CallArg>()
                    if (!check(PineTokenType.RPAREN)) {
                        do {
                            if (check(PineTokenType.IDENT) && peek(1).type == PineTokenType.ASSIGN) {
                                val argName = advance().lexeme
                                advance() // '='
                                args.add(CallArg(argName, parseExpr()))
                            } else {
                                args.add(CallArg(null, parseExpr()))
                            }
                        } while (match(PineTokenType.COMMA))
                    }
                    expect(PineTokenType.RPAREN, "Expected ')' after function arguments.")
                    expr = CallExpr(calleeName, args, nextSiteId++, expr.line, expr.column)
                }
                else -> break
            }
        }
        return expr
    }

    private fun parsePrimary(): PineExpr {
        enterDepth()
        try {
            val tok = peek()
            return when (tok.type) {
                PineTokenType.NUMBER -> {
                    advance()
                    val num = tok.lexeme.toDoubleOrNull()
                        ?: throw PineException(PineError(tok.line, tok.column, "Invalid number '${tok.lexeme}'."))
                    NumberLit(num, tok.line, tok.column)
                }
                PineTokenType.STRING -> {
                    advance()
                    StringLit(tok.lexeme, tok.line, tok.column)
                }
                PineTokenType.TRUE -> { advance(); BoolLit(true, tok.line, tok.column) }
                PineTokenType.FALSE -> { advance(); BoolLit(false, tok.line, tok.column) }
                PineTokenType.NA -> { advance(); NaLit(tok.line, tok.column) }
                PineTokenType.COLOR_HEX -> {
                    advance()
                    ColorLit(parseHexColor(tok.lexeme), tok.line, tok.column)
                }
                PineTokenType.IDENT -> {
                    advance()
                    IdentExpr(tok.lexeme, tok.line, tok.column)
                }
                PineTokenType.LPAREN -> {
                    advance()
                    val inner = parseExpr()
                    expect(PineTokenType.RPAREN, "Expected closing ')'.")
                    inner
                }
                PineTokenType.LBRACKET -> {
                    advance()
                    val items = ArrayList<PineExpr>()
                    if (!check(PineTokenType.RBRACKET)) {
                        do {
                            items.add(parseExpr())
                        } while (match(PineTokenType.COMMA))
                    }
                    expect(PineTokenType.RBRACKET, "Expected closing ']'.")
                    ListLit(items, tok.line, tok.column)
                }
                else -> throw PineException(
                    PineError(tok.line, tok.column, "Unexpected token '${tok.lexeme.ifEmpty { tok.type.name }}'.")
                )
            }
        } finally {
            depth--
        }
    }

    private fun flattenCalleeName(expr: PineExpr): String? = when (expr) {
        is IdentExpr -> expr.name
        is MemberExpr -> flattenCalleeName(expr.target)?.let { "$it.${expr.member}" }
        else -> null
    }

    private fun parseHexColor(hex: String): Long {
        val raw = hex.removePrefix("#")
        return if (raw.length == 6) {
            (0xFF000000L or raw.toLong(16)) and 0xFFFFFFFFL
        } else {
            raw.toLong(16) and 0xFFFFFFFFL
        }
    }

    private fun enterDepth() {
        depth++
        if (depth > MAX_AST_DEPTH) {
            val tok = peek()
            throw PineException(PineError(tok.line, tok.column, "Expression nesting exceeds max depth ($MAX_AST_DEPTH)."))
        }
    }

    private fun skipNewlines() {
        while (check(PineTokenType.NEWLINE)) advance()
    }

    private fun consumeOptionalNewline() {
        while (check(PineTokenType.NEWLINE)) advance()
    }

    private fun check(type: PineTokenType): Boolean = peek().type == type

    private fun match(type: PineTokenType): Boolean {
        if (check(type)) {
            advance()
            return true
        }
        return false
    }

    private fun expect(type: PineTokenType, message: String): PineToken {
        if (check(type)) return advance()
        val tok = peek()
        throw PineException(PineError(tok.line, tok.column, message))
    }

    private fun peek(offset: Int = 0): PineToken {
        val idx = pos + offset
        return if (idx < tokens.size) tokens[idx] else tokens.last()
    }

    private fun advance(): PineToken {
        val tok = peek()
        if (pos < tokens.size - 1) pos++
        return tok
    }

    companion object {
        const val MAX_AST_DEPTH = 48
    }
}
