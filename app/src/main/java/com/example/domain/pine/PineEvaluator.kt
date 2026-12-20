package com.example.domain.pine

import com.example.model.Candle
import com.example.model.PineError
import com.example.model.PineExecutionResult
import com.example.model.PineHLineOutput
import com.example.model.PineInputDef
import com.example.model.PineInputType
import com.example.model.PinePlotOutput
import com.example.model.PineShapeLocation
import com.example.model.PineShapeMarker
import com.example.model.PineShapeStyle
import com.example.model.PineStrategySummary
import com.example.model.PineStrategyTrade
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt

sealed interface PineValue {
    data class Num(val v: Double) : PineValue
    data class Bool(val v: Boolean) : PineValue
    data class Str(val v: String) : PineValue
    data class ColorVal(val argb: Long) : PineValue
    data class Tuple(val items: List<PineValue>) : PineValue
    data class ListVal(val items: List<PineValue>) : PineValue
    data object Na : PineValue
}

/**
 * Pure-Kotlin sandboxed interpreter for YouChart's Pine Script v5 subset.
 *
 * Security guarantees:
 * - Zero reflection, WebView, JavaScript, file I/O, network access, or system API calls.
 * - Strict caps on source size, token count, AST depth, step count, loop iterations,
 *   plot/hline/shape count, and wall-clock execution time.
 */
object PineEvaluator {
    const val MAX_EVAL_STEPS = 150_000
    const val MAX_LOOP_ITERS_PER_BAR = 500
    const val MAX_PLOTS = 16
    const val MAX_HLINES = 12
    const val MAX_SHAPES = 8
    const val EXECUTION_TIMEOUT_MS = 1_500L

    private val colorConstants: Map<String, Long> = mapOf(
        "color.red" to 0xFFF23645L,
        "color.green" to 0xFF089981L,
        "color.blue" to 0xFF2962FFL,
        "color.orange" to 0xFFFF9800L,
        "color.yellow" to 0xFFFFEB3BL,
        "color.purple" to 0xFF9C27B0L,
        "color.aqua" to 0xFF00BCD4L,
        "color.teal" to 0xFF009688L,
        "color.white" to 0xFFFFFFFFL,
        "color.gray" to 0xFF787B86L,
        "color.grey" to 0xFF787B86L,
        "color.black" to 0xFF131722L,
        "color.lime" to 0xFF00E676L,
        "color.fuchsia" to 0xFFE040FBL,
        "color.silver" to 0xFFB2B5BEL,
        "color.navy" to 0xFF1A237EL,
        "color.maroon" to 0xFF880E4FL
    )

    private val stringConstants: Map<String, String> = mapOf(
        "plot.style_line" to "line",
        "plot.style_linebr" to "line",
        "plot.style_histogram" to "histogram",
        "plot.style_columns" to "histogram",
        "plot.style_circles" to "circles",
        "plot.style_stepline" to "stepline",
        "plot.style_cross" to "cross",
        "hline.style_dashed" to "dashed",
        "hline.style_solid" to "solid",
        "hline.style_dotted" to "dotted",
        "shape.triangleup" to "shape.triangleup",
        "shape.triangledown" to "shape.triangledown",
        "shape.circle" to "shape.circle",
        "shape.diamond" to "shape.diamond",
        "shape.cross" to "shape.cross",
        "shape.labelup" to "shape.labelup",
        "shape.labeldown" to "shape.labeldown",
        "location.abovebar" to "location.abovebar",
        "location.belowbar" to "location.belowbar",
        "location.top" to "location.top",
        "location.bottom" to "location.bottom",
        "location.absolute" to "location.absolute",
        "strategy.long" to "long",
        "strategy.short" to "short"
    )

    fun execute(
        source: String,
        candles: List<Candle>,
        inputOverrides: Map<String, String> = emptyMap(),
        fallbackName: String = "Custom Script"
    ): PineExecutionResult {
        val startMs = System.currentTimeMillis()
        return try {
            val tokens = PineLexer.tokenize(source)
            val stmts = PineParser(tokens).parseProgram()
            val runtime = Runtime(candles, inputOverrides, fallbackName, startMs)
            runtime.run(stmts)
        } catch (ex: PineException) {
            PineExecutionResult(
                title = fallbackName,
                error = ex.error,
                executionTimeMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
            )
        } catch (ex: StackOverflowError) {
            PineExecutionResult(
                title = fallbackName,
                error = PineError(1, 1, "Script nesting exceeded stack safety limits."),
                executionTimeMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
            )
        } catch (ex: Throwable) {
            PineExecutionResult(
                title = fallbackName,
                error = PineError(1, 1, ex.message ?: "Unexpected script execution error."),
                executionTimeMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
            )
        }
    }

    /**
     * Lightweight parse/metadata probe used when saving a script to determine its overlay flag and type.
     */
    fun inspectMetadata(source: String, fallbackName: String): Triple<String, Boolean, Boolean> {
        val result = execute(source, emptyList(), emptyMap(), fallbackName)
        return Triple(result.title.ifBlank { fallbackName }, result.overlay, result.isStrategy)
    }

    private class Runtime(
        private val candles: List<Candle>,
        private val inputOverrides: Map<String, String>,
        fallbackName: String,
        private val startMs: Long
    ) {
        private var steps = 0
        private var barIndex = 0
        private val barCount = candles.size

        private var title: String = fallbackName
        private var shortTitle: String = ""
        private var overlay: Boolean = true
        private var isStrategy: Boolean = false

        private val inputs = LinkedHashMap<String, PineInputDef>()
        private val inputValues = HashMap<String, PineValue>()

        private val varNames = HashSet<String>()
        private val varPersistentValues = HashMap<String, PineValue>()
        private val env = HashMap<String, PineValue>()
        private val seriesHistory = HashMap<String, ArrayList<PineValue>>()

        // Per-call-site series buffers & stateful accumulators for ta.* functions
        private val siteSeries = HashMap<Int, ArrayList<Double?>>()
        private val siteState = HashMap<Int, Double?>()
        private val siteState2 = HashMap<Int, Double?>()
        private val siteBoolPrevA = HashMap<Int, Double?>()
        private val siteBoolPrevB = HashMap<Int, Double?>()

        private val plotMap = LinkedHashMap<Int, PlotAcc>()
        private val hlineMap = LinkedHashMap<Int, PineHLineOutput>()
        private val shapeSites = HashSet<Int>()
        private val shapes = ArrayList<PineShapeMarker>()
        private val bgColors = ArrayList<Long?>(barCount)

        // Strategy state
        private var openPosDir: String? = null
        private var openPosId: String? = null
        private var openPosEntryIdx: Int = -1
        private var openPosEntryPrice: Double = 0.0
        private val trades = ArrayList<PineStrategyTrade>()

        private class PlotAcc(
            val title: String,
            val values: ArrayList<Double?>,
            var colorHex: Long,
            val lineWidthDp: Float,
            val isHistogram: Boolean,
            val isDots: Boolean,
            val isStepLine: Boolean,
            val isCross: Boolean,
            val colorPerBar: ArrayList<Long?>
        )

        fun run(stmts: List<PineStmt>): PineExecutionResult {
            if (candles.isEmpty()) {
                // Validate declarations/inputs even without candle data
                barIndex = 0
                seedBuiltinsForMissingBar()
                stmts.forEach { execStmt(it) }
                return buildResult()
            }

            repeat(barCount) { idx ->
                barIndex = idx
                checkLimits(1, 1)
                env.clear()
                // Restore persistent `var` values
                for (name in varNames) {
                    varPersistentValues[name]?.let { env[name] = it }
                }
                seedBuiltins(candles[idx])

                // Track whether bgcolor was called on this bar
                val bgBefore = bgColors.size
                stmts.forEach { execStmt(it) }
                if (bgColors.size == bgBefore) {
                    bgColors.add(null)
                }

                // Pad any plot that was skipped inside an `if` branch on this bar
                for (acc in plotMap.values) {
                    while (acc.values.size < idx + 1) {
                        acc.values.add(null)
                        acc.colorPerBar.add(null)
                    }
                }

                // Snapshot variable series history for `name[n]` lookup on subsequent bars
                for ((k, v) in env) {
                    val list = seriesHistory.getOrPut(k) { ArrayList(min(barCount, 256)) }
                    while (list.size < idx) list.add(PineValue.Na)
                    if (list.size == idx) list.add(v) else list[idx] = v
                }
                for (name in varNames) {
                    env[name]?.let { varPersistentValues[name] = it }
                }
            }
            return buildResult()
        }

        private fun buildResult(): PineExecutionResult {
            val plots = plotMap.values.map {
                PinePlotOutput(
                    title = it.title,
                    values = it.values,
                    colorHex = it.colorHex,
                    lineWidthDp = it.lineWidthDp,
                    isHistogram = it.isHistogram,
                    isDots = it.isDots,
                    isStepLine = it.isStepLine,
                    isCross = it.isCross,
                    colorPerBar = it.colorPerBar
                )
            }
            val strategySummary = if (isStrategy) {
                val closed = trades.filter { it.pnlPercent != null }
                val wins = closed.count { (it.pnlPercent ?: 0.0) > 0.0 }
                val net = closed.sumOf { it.pnlPercent ?: 0.0 }
                PineStrategySummary(
                    totalTrades = trades.size,
                    winningTrades = wins,
                    netPnlPercent = net,
                    openPositionDirection = openPosDir,
                    trades = trades.toList()
                )
            } else {
                null
            }
            return PineExecutionResult(
                title = title,
                shortTitle = shortTitle,
                overlay = overlay,
                isStrategy = isStrategy,
                plots = plots,
                hlines = hlineMap.values.toList(),
                shapes = shapes,
                bgColors = bgColors,
                inputs = inputs.values.toList(),
                strategySummary = strategySummary,
                error = null,
                executionTimeMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
            )
        }

        private fun seedBuiltins(c: Candle) {
            env["open"] = PineValue.Num(c.o)
            env["high"] = PineValue.Num(c.h)
            env["low"] = PineValue.Num(c.l)
            env["close"] = PineValue.Num(c.c)
            env["volume"] = PineValue.Num(c.v)
            env["hl2"] = PineValue.Num((c.h + c.l) / 2.0)
            env["hlc3"] = PineValue.Num((c.h + c.l + c.c) / 3.0)
            env["ohlc4"] = PineValue.Num((c.o + c.h + c.l + c.c) / 4.0)
            env["hlcc4"] = PineValue.Num((c.h + c.l + c.c * 2.0) / 4.0)
            env["bar_index"] = PineValue.Num(barIndex.toDouble())
            env["time"] = PineValue.Num(c.t.toDouble())
        }

        private fun seedBuiltinsForMissingBar() {
            listOf("open", "high", "low", "close", "volume", "hl2", "hlc3", "ohlc4", "hlcc4", "bar_index", "time").forEach {
                env[it] = PineValue.Num(0.0)
            }
        }

        private fun checkLimits(line: Int, col: Int) {
            steps++
            if (steps > MAX_EVAL_STEPS) {
                throw PineException(
                    PineError(line, col, "Execution step limit exceeded ($MAX_EVAL_STEPS steps).")
                )
            }
            if (steps % 256 == 0 && (System.currentTimeMillis() - startMs) > EXECUTION_TIMEOUT_MS) {
                throw PineException(
                    PineError(line, col, "Script execution timed out (${EXECUTION_TIMEOUT_MS}ms limit).")
                )
            }
        }

        private fun execStmt(stmt: PineStmt) {
            checkLimits(stmt.line, stmt.column)
            when (stmt) {
                is VarAssignStmt -> {
                    if (stmt.isVar) {
                        varNames.add(stmt.name)
                        if (!varPersistentValues.containsKey(stmt.name)) {
                            val v = evalExpr(stmt.value)
                            varPersistentValues[stmt.name] = v
                            env[stmt.name] = v
                        } else {
                            env[stmt.name] = varPersistentValues[stmt.name] ?: PineValue.Na
                        }
                    } else if (stmt.isReassign) {
                        val v = evalExpr(stmt.value)
                        env[stmt.name] = v
                        if (stmt.name in varNames) {
                            varPersistentValues[stmt.name] = v
                        }
                    } else {
                        val v = evalExpr(stmt.value)
                        env[stmt.name] = v
                    }
                }
                is TupleAssignStmt -> {
                    val value = evalExpr(stmt.value)
                    if (value is PineValue.Tuple) {
                        stmt.names.forEachIndexed { i, n ->
                            env[n] = value.items.getOrElse(i) { PineValue.Na }
                        }
                    } else {
                        stmt.names.forEach { n -> env[n] = PineValue.Na }
                    }
                }
                is IfStmt -> {
                    var ran = false
                    for (branch in stmt.branches) {
                        if (toBool(evalExpr(branch.condition))) {
                            branch.body.forEach { execStmt(it) }
                            ran = true
                            break
                        }
                    }
                    if (!ran) {
                        stmt.elseBody.forEach { execStmt(it) }
                    }
                }
                is ForStmt -> {
                    val startV = toNum(evalExpr(stmt.start)) ?: return
                    val endV = toNum(evalExpr(stmt.end)) ?: return
                    val stepV = stmt.step?.let { toNum(evalExpr(it)) } ?: if (endV >= startV) 1.0 else -1.0
                    if (stepV == 0.0) {
                        throw PineException(PineError(stmt.line, stmt.column, "Loop step cannot be zero."))
                    }
                    var current = startV
                    var iter = 0
                    while (if (stepV > 0) current <= endV else current >= endV) {
                        iter++
                        if (iter > MAX_LOOP_ITERS_PER_BAR) {
                            throw PineException(
                                PineError(stmt.line, stmt.column, "Loop exceeded max $MAX_LOOP_ITERS_PER_BAR iterations per bar.")
                            )
                        }
                        env[stmt.loopVar] = PineValue.Num(current)
                        stmt.body.forEach { execStmt(it) }
                        current += stepV
                    }
                }
                is ExprStmt -> evalExpr(stmt.expr)
            }
        }

        private fun evalExpr(expr: PineExpr): PineValue {
            checkLimits(expr.line, expr.column)
            return when (expr) {
                is NumberLit -> safeNum(expr.value)
                is StringLit -> PineValue.Str(expr.value)
                is BoolLit -> PineValue.Bool(expr.value)
                is ColorLit -> PineValue.ColorVal(expr.argb)
                is NaLit -> PineValue.Na
                is ListLit -> PineValue.ListVal(expr.items.map { evalExpr(it) })
                is IdentExpr -> env[expr.name] ?: PineValue.Na
                is MemberExpr -> evalMember(expr)
                is UnaryExpr -> {
                    val v = evalExpr(expr.operand)
                    when (expr.op) {
                        "-" -> toNum(v)?.let { safeNum(-it) } ?: PineValue.Na
                        "+" -> toNum(v)?.let { safeNum(it) } ?: PineValue.Na
                        "not" -> PineValue.Bool(!toBool(v))
                        else -> PineValue.Na
                    }
                }
                is BinaryExpr -> evalBinary(expr)
                is TernaryExpr -> {
                    if (toBool(evalExpr(expr.condition))) evalExpr(expr.thenExpr) else evalExpr(expr.elseExpr)
                }
                is IndexExpr -> evalIndex(expr)
                is CallExpr -> evalCall(expr)
            }
        }

        private fun evalMember(expr: MemberExpr): PineValue {
            val full = flattenName(expr) ?: return PineValue.Na
            colorConstants[full]?.let { return PineValue.ColorVal(it) }
            stringConstants[full]?.let { return PineValue.Str(it) }
            return PineValue.Na
        }

        private fun flattenName(expr: PineExpr): String? = when (expr) {
            is IdentExpr -> expr.name
            is MemberExpr -> flattenName(expr.target)?.let { "$it.${expr.member}" }
            else -> null
        }

        private fun evalIndex(expr: IndexExpr): PineValue {
            val offset = toNum(evalExpr(expr.offset))?.toInt() ?: return PineValue.Na
            if (offset < 0) return PineValue.Na
            if (offset == 0) return evalExpr(expr.target)
            val targetIdx = barIndex - offset
            if (targetIdx < 0) return PineValue.Na
            val name = flattenName(expr.target)
            if (name != null) {
                val hist = seriesHistory[name]
                if (hist != null && targetIdx < hist.size) return hist[targetIdx]
                if (candles.isNotEmpty() && targetIdx < candles.size) {
                    val c = candles[targetIdx]
                    return when (name) {
                        "open" -> PineValue.Num(c.o)
                        "high" -> PineValue.Num(c.h)
                        "low" -> PineValue.Num(c.l)
                        "close" -> PineValue.Num(c.c)
                        "volume" -> PineValue.Num(c.v)
                        "hl2" -> PineValue.Num((c.h + c.l) / 2.0)
                        "hlc3" -> PineValue.Num((c.h + c.l + c.c) / 3.0)
                        "ohlc4" -> PineValue.Num((c.o + c.h + c.l + c.c) / 4.0)
                        "hlcc4" -> PineValue.Num((c.h + c.l + c.c * 2.0) / 4.0)
                        "bar_index" -> PineValue.Num(targetIdx.toDouble())
                        "time" -> PineValue.Num(c.t.toDouble())
                        else -> PineValue.Na
                    }
                }
            }
            return PineValue.Na
        }

        private fun evalBinary(expr: BinaryExpr): PineValue {
            when (expr.op) {
                "and" -> {
                    val l = toBool(evalExpr(expr.left))
                    return PineValue.Bool(l && toBool(evalExpr(expr.right)))
                }
                "or" -> {
                    val l = toBool(evalExpr(expr.left))
                    return PineValue.Bool(l || toBool(evalExpr(expr.right)))
                }
            }
            val l = evalExpr(expr.left)
            val r = evalExpr(expr.right)
            if (expr.op == "==" || expr.op == "!=") {
                val eq = valuesEqual(l, r)
                return PineValue.Bool(if (expr.op == "==") eq else !eq)
            }
            val ln = toNum(l) ?: return PineValue.Na
            val rn = toNum(r) ?: return PineValue.Na
            return when (expr.op) {
                "+" -> safeNum(ln + rn)
                "-" -> safeNum(ln - rn)
                "*" -> safeNum(ln * rn)
                "/" -> if (rn == 0.0) PineValue.Na else safeNum(ln / rn)
                "%" -> if (rn == 0.0) PineValue.Na else safeNum(ln % rn)
                "<" -> PineValue.Bool(ln < rn)
                "<=" -> PineValue.Bool(ln <= rn)
                ">" -> PineValue.Bool(ln > rn)
                ">=" -> PineValue.Bool(ln >= rn)
                else -> PineValue.Na
            }
        }

        private fun valuesEqual(a: PineValue, b: PineValue): Boolean = when {
            a is PineValue.Na && b is PineValue.Na -> true
            a is PineValue.Num && b is PineValue.Num -> a.v == b.v
            a is PineValue.Bool && b is PineValue.Bool -> a.v == b.v
            a is PineValue.Str && b is PineValue.Str -> a.v == b.v
            a is PineValue.ColorVal && b is PineValue.ColorVal -> a.argb == b.argb
            else -> false
        }

        private fun evalCall(expr: CallExpr): PineValue {
            val name = expr.calleeName
            // Lazy/positional arg helper
            val argValues = expr.args.map { it.name to evalExpr(it.value) }
            fun arg(idx: Int, vararg names: String): PineValue? {
                for (n in names) {
                    val found = argValues.firstOrNull { it.first == n }
                    if (found != null) return found.second
                }
                return argValues.getOrNull(idx)?.takeIf { it.first == null }?.second
            }
            val argByNames: (Int, Array<out String>) -> PineValue? = { idx, names ->
                arg(idx, *names)
            }

            return when (name) {
                "indicator", "strategy" -> {
                    if (barIndex == 0) {
                        isStrategy = name == "strategy"
                        arg(0, "title")?.let { if (it is PineValue.Str && it.v.isNotBlank()) title = it.v.take(60) }
                        arg(1, "shorttitle")?.let { if (it is PineValue.Str) shortTitle = it.v.take(16) }
                        arg(2, "overlay")?.let { overlay = toBool(it) }
                    }
                    PineValue.Na
                }
                "input.int", "input.float", "input.bool", "input.string", "input.source" -> {
                    evalInput(name, expr.siteId, argByNames)
                }
                "plot" -> { evalPlot(expr, argByNames); PineValue.Na }
                "hline" -> { evalHLine(expr, argByNames); PineValue.Na }
                "plotshape" -> { evalPlotShape(expr, argByNames); PineValue.Na }
                "bgcolor" -> {
                    val c = arg(0, "color")
                    val argb = (c as? PineValue.ColorVal)?.argb
                    while (bgColors.size <= barIndex) bgColors.add(null)
                    bgColors[barIndex] = argb
                    PineValue.Na
                }
                "strategy.entry" -> { evalStrategyEntry(argByNames); PineValue.Na }
                "strategy.close", "strategy.exit" -> { evalStrategyClose(argByNames); PineValue.Na }

                // Colors
                "color.new" -> {
                    val base = (arg(0, "color") as? PineValue.ColorVal)?.argb ?: return PineValue.Na
                    val transp = (toNum(arg(1, "transp")) ?: 0.0).coerceIn(0.0, 100.0)
                    val alpha = (((100.0 - transp) / 100.0) * 255.0).toInt().coerceIn(0, 255)
                    PineValue.ColorVal(((alpha.toLong() shl 24) or (base and 0x00FFFFFFL)) and 0xFFFFFFFFL)
                }
                "color.rgb" -> {
                    val r = (toNum(arg(0, "red")) ?: 255.0).toInt().coerceIn(0, 255)
                    val g = (toNum(arg(1, "green")) ?: 255.0).toInt().coerceIn(0, 255)
                    val b = (toNum(arg(2, "blue")) ?: 255.0).toInt().coerceIn(0, 255)
                    val transp = (toNum(arg(3, "transp")) ?: 0.0).coerceIn(0.0, 100.0)
                    val a = (((100.0 - transp) / 100.0) * 255.0).toInt().coerceIn(0, 255)
                    PineValue.ColorVal(((a.toLong() shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()) and 0xFFFFFFFFL)
                }

                // Utility
                "nz" -> {
                    val v = arg(0, "source")
                    if (v == null || v is PineValue.Na) arg(1, "replacement") ?: PineValue.Num(0.0) else v
                }
                "na" -> {
                    val v = arg(0, "x")
                    PineValue.Bool(v == null || v is PineValue.Na)
                }
                "fixnan" -> {
                    val v = toNum(arg(0, "source"))
                    val prev = siteState[expr.siteId]
                    val out = v ?: prev
                    if (v != null) siteState[expr.siteId] = v
                    out?.let { safeNum(it) } ?: PineValue.Na
                }
                "iff" -> if (toBool(arg(0, "condition"))) arg(1, "then") ?: PineValue.Na else arg(2, "else") ?: PineValue.Na

                // Math
                "math.abs" -> toNum(arg(0))?.let { safeNum(abs(it)) } ?: PineValue.Na
                "math.max" -> {
                    val a = toNum(arg(0)) ?: return PineValue.Na
                    val b = toNum(arg(1)) ?: return PineValue.Na
                    safeNum(max(a, b))
                }
                "math.min" -> {
                    val a = toNum(arg(0)) ?: return PineValue.Na
                    val b = toNum(arg(1)) ?: return PineValue.Na
                    safeNum(min(a, b))
                }
                "math.round" -> toNum(arg(0))?.let { safeNum(round(it)) } ?: PineValue.Na
                "math.floor" -> toNum(arg(0))?.let { safeNum(floor(it)) } ?: PineValue.Na
                "math.ceil" -> toNum(arg(0))?.let { safeNum(ceil(it)) } ?: PineValue.Na
                "math.sqrt" -> toNum(arg(0))?.let { if (it < 0) PineValue.Na else safeNum(sqrt(it)) } ?: PineValue.Na
                "math.pow" -> {
                    val a = toNum(arg(0)) ?: return PineValue.Na
                    val b = toNum(arg(1)) ?: return PineValue.Na
                    safeNum(a.pow(b))
                }
                "math.log" -> toNum(arg(0))?.let { if (it <= 0) PineValue.Na else safeNum(ln(it)) } ?: PineValue.Na

                // Technical Analysis (ta.*)
                "ta.sma" -> taSma(expr.siteId, toNum(arg(0, "source")), toIntLen(arg(1, "length"), 14))
                "ta.ema" -> taEma(expr.siteId, toNum(arg(0, "source")), toIntLen(arg(1, "length"), 14))
                "ta.rma" -> taRma(expr.siteId, toNum(arg(0, "source")), toIntLen(arg(1, "length"), 14))
                "ta.wma" -> taWma(expr.siteId, toNum(arg(0, "source")), toIntLen(arg(1, "length"), 14))
                "ta.hma" -> taHma(expr.siteId, toNum(arg(0, "source")), toIntLen(arg(1, "length"), 14))
                "ta.rsi" -> taRsi(expr.siteId, toNum(arg(0, "source")), toIntLen(arg(1, "length"), 14))
                "ta.macd" -> taMacd(
                    expr.siteId,
                    toNum(arg(0, "source")),
                    toIntLen(arg(1, "fastlen"), 12),
                    toIntLen(arg(2, "slowlen"), 26),
                    toIntLen(arg(3, "siglen"), 9)
                )
                "ta.stdev" -> taStdev(expr.siteId, toNum(arg(0, "source")), toIntLen(arg(1, "length"), 20))
                "ta.highest" -> taExtreme(expr.siteId, toNum(arg(0, "source")) ?: currentHigh(), toIntLen(arg(1, "length"), 14), isMax = true)
                "ta.lowest" -> taExtreme(expr.siteId, toNum(arg(0, "source")) ?: currentLow(), toIntLen(arg(1, "length"), 14), isMax = false)
                "ta.tr" -> safeNum(computeTr())
                "ta.atr" -> taAtr(expr.siteId, toIntLen(arg(0, "length"), 14))
                "ta.crossover" -> taCross(expr.siteId, toNum(arg(0)), toNum(arg(1)), direction = 1)
                "ta.crossunder" -> taCross(expr.siteId, toNum(arg(0)), toNum(arg(1)), direction = -1)
                "ta.cross" -> taCross(expr.siteId, toNum(arg(0)), toNum(arg(1)), direction = 0)
                "ta.change" -> taChange(expr.siteId, toNum(arg(0, "source")), toIntLen(arg(1, "length"), 1))
                "ta.mom" -> taChange(expr.siteId, toNum(arg(0, "source")), toIntLen(arg(1, "length"), 10))
                "ta.roc" -> taRoc(expr.siteId, toNum(arg(0, "source")), toIntLen(arg(1, "length"), 9))
                "ta.cci" -> taCci(expr.siteId, toNum(arg(0, "source")), toIntLen(arg(1, "length"), 20))
                "ta.stoch" -> taStoch(
                    expr.siteId,
                    toNum(arg(0, "source")) ?: currentClose(),
                    toNum(arg(1, "high")) ?: currentHigh(),
                    toNum(arg(2, "low")) ?: currentLow(),
                    toIntLen(arg(3, "length"), 14)
                )
                "ta.vwap" -> taVwap(expr.siteId)
                else -> throw PineException(
                    PineError(expr.line, expr.column, "Unsupported function '$name'. Tap Compatibility (?) to see supported v5 subset.")
                )
            }
        }

        private fun evalInput(
            name: String,
            siteId: Int,
            arg: (Int, Array<out String>) -> PineValue?
        ): PineValue {
            val defVal = arg(0, arrayOf("defval"))
            val label = (arg(1, arrayOf("title")) as? PineValue.Str)?.v?.takeIf { it.isNotBlank() }
                ?: "Input #$siteId"
            val key = "in_$siteId"
            if (barIndex == 0 && !inputs.containsKey(key)) {
                val type = when (name) {
                    "input.int" -> PineInputType.INT
                    "input.float" -> PineInputType.FLOAT
                    "input.bool" -> PineInputType.BOOL
                    "input.string" -> PineInputType.STRING
                    else -> PineInputType.SOURCE
                }
                val defStr = when (defVal) {
                    is PineValue.Num -> if (type == PineInputType.INT) defVal.v.toInt().toString() else defVal.v.toString()
                    is PineValue.Bool -> defVal.v.toString()
                    is PineValue.Str -> defVal.v
                    else -> if (type == PineInputType.SOURCE) "close" else ""
                }
                val opts = (arg(2, arrayOf("options")) as? PineValue.ListVal)
                    ?.items
                    ?.mapNotNull { (it as? PineValue.Str)?.v }
                    ?: emptyList()
                inputs[key] = PineInputDef(
                    key = key,
                    title = label,
                    type = type,
                    defaultValue = defStr,
                    minValue = toNum(arg(2, arrayOf("minval"))),
                    maxValue = toNum(arg(3, arrayOf("maxval"))),
                    options = opts
                )
                val override = inputOverrides[key] ?: inputOverrides[label]
                val resolved = when (type) {
                    PineInputType.INT -> PineValue.Num((override?.toIntOrNull()?.toDouble() ?: toNum(defVal) ?: 1.0))
                    PineInputType.FLOAT -> PineValue.Num((override?.toDoubleOrNull() ?: toNum(defVal) ?: 1.0))
                    PineInputType.BOOL -> PineValue.Bool(override?.toBooleanStrictOrNull() ?: toBool(defVal))
                    PineInputType.STRING -> PineValue.Str(override ?: defStr)
                    PineInputType.SOURCE -> PineValue.Str(override ?: defStr)
                }
                inputValues[key] = resolved
            }
            val value = inputValues[key] ?: defVal ?: PineValue.Na
            if (name == "input.source" && value is PineValue.Str) {
                return env[value.v.lowercase()] ?: env["close"] ?: PineValue.Na
            }
            return value
        }

        private fun evalPlot(expr: CallExpr, arg: (Int, Array<out String>) -> PineValue?) {
            val existing = plotMap[expr.siteId]
            if (existing == null && plotMap.size >= MAX_PLOTS) {
                throw PineException(PineError(expr.line, expr.column, "Max plot limit ($MAX_PLOTS) exceeded."))
            }
            val valNum = toNum(arg(0, arrayOf("series")))
            val colorArg = (arg(2, arrayOf("color")) as? PineValue.ColorVal)?.argb
            val acc = existing ?: run {
                val pTitle = (arg(1, arrayOf("title")) as? PineValue.Str)?.v?.takeIf { it.isNotBlank() }
                    ?: "Plot ${plotMap.size + 1}"
                val lw = (toNum(arg(3, arrayOf("linewidth"))) ?: 1.6).toFloat().coerceIn(0.5f, 5f)
                val styleStr = (arg(4, arrayOf("style")) as? PineValue.Str)?.v ?: "line"
                val defaultColor = defaultPlotColors[plotMap.size % defaultPlotColors.size]
                PlotAcc(
                    title = pTitle,
                    values = ArrayList(barCount),
                    colorHex = colorArg ?: defaultColor,
                    lineWidthDp = lw,
                    isHistogram = styleStr == "histogram",
                    isDots = styleStr == "circles",
                    isStepLine = styleStr == "stepline",
                    isCross = styleStr == "cross",
                    colorPerBar = ArrayList(barCount)
                ).also { plotMap[expr.siteId] = it }
            }
            while (acc.values.size < barIndex) {
                acc.values.add(null)
                acc.colorPerBar.add(null)
            }
            if (acc.values.size == barIndex) {
                acc.values.add(valNum)
                acc.colorPerBar.add(colorArg)
            } else {
                acc.values[barIndex] = valNum
                acc.colorPerBar[barIndex] = colorArg
            }
        }

        private fun evalHLine(expr: CallExpr, arg: (Int, Array<out String>) -> PineValue?) {
            if (hlineMap.containsKey(expr.siteId) || barIndex > 0) return
            if (hlineMap.size >= MAX_HLINES) {
                throw PineException(PineError(expr.line, expr.column, "Max hline limit ($MAX_HLINES) exceeded."))
            }
            val price = toNum(arg(0, arrayOf("price"))) ?: return
            val label = (arg(1, arrayOf("title")) as? PineValue.Str)?.v ?: ""
            val color = (arg(2, arrayOf("color")) as? PineValue.ColorVal)?.argb ?: 0xFF787B86L
            val style = (arg(3, arrayOf("linestyle")) as? PineValue.Str)?.v ?: "dashed"
            hlineMap[expr.siteId] = PineHLineOutput(price = price, title = label, colorHex = color, style = style)
        }

        private fun evalPlotShape(expr: CallExpr, arg: (Int, Array<out String>) -> PineValue?) {
            if (!shapeSites.contains(expr.siteId)) {
                if (shapeSites.size >= MAX_SHAPES) {
                    throw PineException(PineError(expr.line, expr.column, "Max plotshape limit ($MAX_SHAPES) exceeded."))
                }
                shapeSites.add(expr.siteId)
            }
            val condVal = arg(0, arrayOf("series"))
            val show = when (condVal) {
                is PineValue.Bool -> condVal.v
                is PineValue.Num -> condVal.v != 0.0
                else -> false
            }
            if (!show || candles.isEmpty()) return
            val styleStr = (arg(2, arrayOf("style")) as? PineValue.Str)?.v ?: "shape.circle"
            val locStr = (arg(3, arrayOf("location")) as? PineValue.Str)?.v ?: "location.abovebar"
            val color = (arg(4, arrayOf("color")) as? PineValue.ColorVal)?.argb ?: 0xFF00BCD4L
            val text = (arg(5, arrayOf("text")) as? PineValue.Str)?.v?.take(12) ?: ""
            val priceVal = if (locStr == "location.absolute") toNum(condVal) else null
            if (shapes.size < 400) {
                shapes.add(
                    PineShapeMarker(
                        barIndex = barIndex,
                        style = PineShapeStyle.fromPine(styleStr),
                        location = PineShapeLocation.fromPine(locStr),
                        colorHex = color,
                        text = text,
                        price = priceVal
                    )
                )
            }
        }

        private fun evalStrategyEntry(arg: (Int, Array<out String>) -> PineValue?) {
            if (!isStrategy || candles.isEmpty()) return
            val id = (arg(0, arrayOf("id")) as? PineValue.Str)?.v ?: "Entry"
            val dir = ((arg(1, arrayOf("direction")) as? PineValue.Str)?.v ?: "long").lowercase()
            val price = candles[barIndex].c
            if (openPosDir == dir) return
            if (openPosDir != null) {
                closeOpenPosition(price)
            }
            openPosDir = dir
            openPosId = id
            openPosEntryIdx = barIndex
            openPosEntryPrice = price
            if (shapes.size < 400) {
                shapes.add(
                    PineShapeMarker(
                        barIndex = barIndex,
                        style = if (dir == "long") PineShapeStyle.LABEL_UP else PineShapeStyle.LABEL_DOWN,
                        location = if (dir == "long") PineShapeLocation.BELOW_BAR else PineShapeLocation.ABOVE_BAR,
                        colorHex = if (dir == "long") 0xFF089981L else 0xFFF23645L,
                        text = if (dir == "long") "L" else "S"
                    )
                )
            }
        }

        private fun evalStrategyClose(arg: (Int, Array<out String>) -> PineValue?) {
            if (!isStrategy || candles.isEmpty() || openPosDir == null) return
            val id = (arg(0, arrayOf("id")) as? PineValue.Str)?.v
            if (id != null && openPosId != null && id != openPosId) {
                // Allow strategy.exit(from_entry=...) matching too
                val fromEntry = (arg(1, arrayOf("from_entry")) as? PineValue.Str)?.v
                if (fromEntry != openPosId) return
            }
            closeOpenPosition(candles[barIndex].c)
        }

        private fun closeOpenPosition(exitPrice: Double) {
            val dir = openPosDir ?: return
            val entry = openPosEntryPrice
            val pnl = if (entry > 0.0) {
                if (dir == "long") ((exitPrice - entry) / entry) * 100.0 else ((entry - exitPrice) / entry) * 100.0
            } else {
                0.0
            }
            trades.add(
                PineStrategyTrade(
                    id = openPosId ?: "Trade",
                    direction = dir,
                    entryIndex = openPosEntryIdx,
                    entryPrice = entry,
                    exitIndex = barIndex,
                    exitPrice = exitPrice,
                    pnlPercent = pnl
                )
            )
            if (shapes.size < 400) {
                shapes.add(
                    PineShapeMarker(
                        barIndex = barIndex,
                        style = PineShapeStyle.CROSS,
                        location = if (dir == "long") PineShapeLocation.ABOVE_BAR else PineShapeLocation.BELOW_BAR,
                        colorHex = if (pnl >= 0) 0xFF00E676L else 0xFFFF9800L,
                        text = "X"
                    )
                )
            }
            openPosDir = null
            openPosId = null
            openPosEntryIdx = -1
            openPosEntryPrice = 0.0
        }

        // --- TA helpers (bar-by-bar stateful per AST call site) ---

        private fun recordSeries(siteId: Int, value: Double?): ArrayList<Double?> {
            val list = siteSeries.getOrPut(siteId) { ArrayList(min(barCount, 256)) }
            while (list.size < barIndex) list.add(null)
            if (list.size == barIndex) list.add(value) else list[barIndex] = value
            return list
        }

        private fun taSma(siteId: Int, src: Double?, len: Int): PineValue {
            val hist = recordSeries(siteId, src)
            if (barIndex + 1 < len) return PineValue.Na
            var sum = 0.0
            for (i in barIndex - len + 1..barIndex) {
                val v = hist[i] ?: return PineValue.Na
                sum += v
            }
            return safeNum(sum / len)
        }

        private fun taEma(siteId: Int, src: Double?, len: Int): PineValue {
            val hist = recordSeries(siteId, src)
            if (src == null) return PineValue.Na
            val prev = siteState[siteId]
            val k = 2.0 / (len + 1.0)
            val next = if (prev == null) {
                if (barIndex + 1 < len) {
                    return PineValue.Na
                }
                var sum = 0.0
                for (i in barIndex - len + 1..barIndex) {
                    sum += hist[i] ?: return PineValue.Na
                }
                sum / len
            } else {
                src * k + prev * (1.0 - k)
            }
            siteState[siteId] = next
            return safeNum(next)
        }

        private fun taRma(siteId: Int, src: Double?, len: Int): PineValue {
            val hist = recordSeries(siteId, src)
            if (src == null) return PineValue.Na
            val prev = siteState[siteId]
            val alpha = 1.0 / len
            val next = if (prev == null) {
                if (barIndex + 1 < len) return PineValue.Na
                var sum = 0.0
                for (i in barIndex - len + 1..barIndex) {
                    sum += hist[i] ?: return PineValue.Na
                }
                sum / len
            } else {
                alpha * src + (1.0 - alpha) * prev
            }
            siteState[siteId] = next
            return safeNum(next)
        }

        private fun taWma(siteId: Int, src: Double?, len: Int): PineValue {
            val hist = recordSeries(siteId, src)
            if (barIndex + 1 < len) return PineValue.Na
            var weighted = 0.0
            var denom = 0.0
            for (k in 0 until len) {
                val w = (len - k).toDouble()
                val v = hist[barIndex - k] ?: return PineValue.Na
                weighted += v * w
                denom += w
            }
            return if (denom == 0.0) PineValue.Na else safeNum(weighted / denom)
        }

        private fun taHma(siteId: Int, src: Double?, len: Int): PineValue {
            val half = max(1, len / 2)
            val sq = max(1, sqrt(len.toDouble()).toInt())
            val w1 = toNum(taWma(siteId * 1000 + 1, src, half))
            val w2 = toNum(taWma(siteId * 1000 + 2, src, len))
            val diff = if (w1 != null && w2 != null) 2.0 * w1 - w2 else null
            return taWma(siteId * 1000 + 3, diff, sq)
        }

        private fun taRsi(siteId: Int, src: Double?, len: Int): PineValue {
            val prevSrc = siteBoolPrevA[siteId]
            siteBoolPrevA[siteId] = src
            if (src == null || prevSrc == null) return PineValue.Na
            val delta = src - prevSrc
            val gain = max(0.0, delta)
            val loss = max(0.0, -delta)
            val avgGain = toNum(taRma(siteId * 1000 + 11, gain, len))
            val avgLoss = toNum(taRma(siteId * 1000 + 12, loss, len))
            if (avgGain == null || avgLoss == null) return PineValue.Na
            if (avgLoss == 0.0) return PineValue.Num(100.0)
            val rs = avgGain / avgLoss
            return safeNum(100.0 - 100.0 / (1.0 + rs))
        }

        private fun taMacd(siteId: Int, src: Double?, fastLen: Int, slowLen: Int, sigLen: Int): PineValue {
            val f = toNum(taEma(siteId * 1000 + 21, src, fastLen))
            val s = toNum(taEma(siteId * 1000 + 22, src, slowLen))
            val macd = if (f != null && s != null) f - s else null
            val sig = toNum(taEma(siteId * 1000 + 23, macd, sigLen))
            val hist = if (macd != null && sig != null) macd - sig else null
            return PineValue.Tuple(
                listOf(
                    macd?.let { safeNum(it) } ?: PineValue.Na,
                    sig?.let { safeNum(it) } ?: PineValue.Na,
                    hist?.let { safeNum(it) } ?: PineValue.Na
                )
            )
        }

        private fun taStdev(siteId: Int, src: Double?, len: Int): PineValue {
            val hist = recordSeries(siteId, src)
            if (barIndex + 1 < len) return PineValue.Na
            var sum = 0.0
            for (i in barIndex - len + 1..barIndex) {
                sum += hist[i] ?: return PineValue.Na
            }
            val mean = sum / len
            var sq = 0.0
            for (i in barIndex - len + 1..barIndex) {
                val d = (hist[i] ?: return PineValue.Na) - mean
                sq += d * d
            }
            return safeNum(sqrt(sq / len))
        }

        private fun taExtreme(siteId: Int, src: Double, len: Int, isMax: Boolean): PineValue {
            val hist = recordSeries(siteId, src)
            if (barIndex + 1 < len) return PineValue.Na
            var best = hist[barIndex - len + 1] ?: return PineValue.Na
            for (i in barIndex - len + 2..barIndex) {
                val v = hist[i] ?: continue
                best = if (isMax) max(best, v) else min(best, v)
            }
            return safeNum(best)
        }

        private fun computeTr(): Double {
            if (candles.isEmpty()) return 0.0
            val c = candles[barIndex]
            return if (barIndex == 0) {
                c.h - c.l
            } else {
                val prevClose = candles[barIndex - 1].c
                max(c.h - c.l, max(abs(c.h - prevClose), abs(c.l - prevClose)))
            }
        }

        private fun taAtr(siteId: Int, len: Int): PineValue =
            taRma(siteId * 1000 + 31, computeTr(), len)

        private fun taCross(siteId: Int, a: Double?, b: Double?, direction: Int): PineValue {
            val prevA = siteBoolPrevA[siteId]
            val prevB = siteBoolPrevB[siteId]
            siteBoolPrevA[siteId] = a
            siteBoolPrevB[siteId] = b
            if (a == null || b == null || prevA == null || prevB == null) return PineValue.Bool(false)
            val up = prevA <= prevB && a > b
            val down = prevA >= prevB && a < b
            return PineValue.Bool(
                when (direction) {
                    1 -> up
                    -1 -> down
                    else -> up || down
                }
            )
        }

        private fun taChange(siteId: Int, src: Double?, len: Int): PineValue {
            val hist = recordSeries(siteId, src)
            if (src == null || barIndex < len) return PineValue.Na
            val prev = hist[barIndex - len] ?: return PineValue.Na
            return safeNum(src - prev)
        }

        private fun taRoc(siteId: Int, src: Double?, len: Int): PineValue {
            val hist = recordSeries(siteId, src)
            if (src == null || barIndex < len) return PineValue.Na
            val prev = hist[barIndex - len] ?: return PineValue.Na
            if (prev == 0.0) return PineValue.Na
            return safeNum(((src - prev) / prev) * 100.0)
        }

        private fun taCci(siteId: Int, src: Double?, len: Int): PineValue {
            val s = src ?: (candles.getOrNull(barIndex)?.let { (it.h + it.l + it.c) / 3.0 }) ?: return PineValue.Na
            val hist = recordSeries(siteId, s)
            if (barIndex + 1 < len) return PineValue.Na
            var sum = 0.0
            for (i in barIndex - len + 1..barIndex) sum += hist[i] ?: return PineValue.Na
            val sma = sum / len
            var dev = 0.0
            for (i in barIndex - len + 1..barIndex) dev += abs((hist[i] ?: return PineValue.Na) - sma)
            val md = dev / len
            return if (md == 0.0) PineValue.Num(0.0) else safeNum((s - sma) / (0.015 * md))
        }

        private fun taStoch(siteId: Int, src: Double, highVal: Double, lowVal: Double, len: Int): PineValue {
            val highs = recordSeries(siteId * 1000 + 41, highVal)
            val lows = recordSeries(siteId * 1000 + 42, lowVal)
            if (barIndex + 1 < len) return PineValue.Na
            var hh = Double.NEGATIVE_INFINITY
            var ll = Double.POSITIVE_INFINITY
            for (i in barIndex - len + 1..barIndex) {
                highs[i]?.let { hh = max(hh, it) }
                lows[i]?.let { ll = min(ll, it) }
            }
            val range = hh - ll
            return if (range <= 0.0) PineValue.Num(50.0) else safeNum(((src - ll) / range) * 100.0)
        }

        private fun taVwap(siteId: Int): PineValue {
            if (candles.isEmpty()) return PineValue.Na
            val c = candles[barIndex]
            val typ = (c.h + c.l + c.c) / 3.0
            val vol = c.v.coerceAtLeast(0.0)
            val prevPV = siteState[siteId] ?: 0.0
            val prevV = siteState2[siteId] ?: 0.0
            val nextPV = prevPV + typ * vol
            val nextV = prevV + vol
            siteState[siteId] = nextPV
            siteState2[siteId] = nextV
            return if (nextV <= 0.0) PineValue.Na else safeNum(nextPV / nextV)
        }

        private fun currentHigh(): Double = candles.getOrNull(barIndex)?.h ?: 0.0
        private fun currentLow(): Double = candles.getOrNull(barIndex)?.l ?: 0.0
        private fun currentClose(): Double = candles.getOrNull(barIndex)?.c ?: 0.0

        private fun safeNum(v: Double): PineValue =
            if (v.isNaN() || v.isInfinite()) PineValue.Na else PineValue.Num(v)

        private fun toNum(v: PineValue?): Double? = when (v) {
            is PineValue.Num -> if (v.v.isNaN() || v.v.isInfinite()) null else v.v
            is PineValue.Bool -> if (v.v) 1.0 else 0.0
            else -> null
        }

        private fun toBool(v: PineValue?): Boolean = when (v) {
            is PineValue.Bool -> v.v
            is PineValue.Num -> v.v != 0.0 && !v.v.isNaN()
            is PineValue.Str -> v.v.isNotEmpty()
            is PineValue.ColorVal -> true
            else -> false
        }

        private fun toIntLen(v: PineValue?, defaultLen: Int): Int =
            (toNum(v)?.toInt() ?: defaultLen).coerceIn(1, 500)
    }

    private val defaultPlotColors = listOf(
        0xFF00BCD4L,
        0xFFFF9800L,
        0xFF9C27B0L,
        0xFF089981L,
        0xFFF23645L,
        0xFF2962FFL,
        0xFFFFEB3BL,
        0xFFE040FBL
    )
}
