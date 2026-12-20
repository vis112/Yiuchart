package com.example.model

/**
 * Saved Pine Script (v5 subset) record persisted locally for guests and
 * synced per-user in Firestore when signed in with Google.
 */
data class PineScriptRecord(
    val id: String,
    val name: String,
    val code: String,
    val overlay: Boolean = true,
    val isStrategy: Boolean = false,
    val description: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Auto-saved editor draft so unsaved work survives leaving the editor or restarting the app.
 */
data class PineDraft(
    val scriptId: String? = null,
    val name: String = "Untitled Script",
    val code: String = PineStarterTemplates.defaultCode,
    val updatedAtMs: Long = 0L
)

/**
 * Structured compile/runtime error with 1-based line and column positions.
 */
data class PineError(
    val line: Int,
    val column: Int,
    val message: String
)

enum class PineShapeStyle(val id: String) {
    TRIANGLE_UP("triangleup"),
    TRIANGLE_DOWN("triangledown"),
    CIRCLE("circle"),
    DIAMOND("diamond"),
    CROSS("cross"),
    LABEL_UP("labelup"),
    LABEL_DOWN("labeldown");

    companion object {
        fun fromPine(raw: String): PineShapeStyle = when (raw.lowercase()) {
            "shape.triangleup", "triangleup" -> TRIANGLE_UP
            "shape.triangledown", "triangledown" -> TRIANGLE_DOWN
            "shape.circle", "circle" -> CIRCLE
            "shape.diamond", "diamond" -> DIAMOND
            "shape.cross", "cross" -> CROSS
            "shape.labelup", "labelup" -> LABEL_UP
            "shape.labeldown", "labeldown" -> LABEL_DOWN
            else -> CIRCLE
        }
    }
}

enum class PineShapeLocation(val id: String) {
    ABOVE_BAR("abovebar"),
    BELOW_BAR("belowbar"),
    TOP("top"),
    BOTTOM("bottom"),
    ABSOLUTE("absolute");

    companion object {
        fun fromPine(raw: String): PineShapeLocation = when (raw.lowercase()) {
            "location.abovebar", "abovebar" -> ABOVE_BAR
            "location.belowbar", "belowbar" -> BELOW_BAR
            "location.top", "top" -> TOP
            "location.bottom", "bottom" -> BOTTOM
            "location.absolute", "absolute" -> ABSOLUTE
            else -> ABOVE_BAR
        }
    }
}

/**
 * Rendered marker produced by `plotshape(...)` or strategy entry/exit signals.
 */
data class PineShapeMarker(
    val barIndex: Int,
    val style: PineShapeStyle,
    val location: PineShapeLocation,
    val colorHex: Long,
    val text: String = "",
    val price: Double? = null
)

data class PinePlotOutput(
    val title: String,
    val values: List<Double?>,
    val colorHex: Long,
    val lineWidthDp: Float = 1.6f,
    val isHistogram: Boolean = false,
    val isDots: Boolean = false,
    val isStepLine: Boolean = false,
    val isCross: Boolean = false,
    val colorPerBar: List<Long?> = emptyList()
)

data class PineHLineOutput(
    val price: Double,
    val title: String,
    val colorHex: Long,
    val style: String = "dashed" // solid, dashed, dotted
)

enum class PineInputType {
    INT, FLOAT, BOOL, STRING, SOURCE
}

data class PineInputDef(
    val key: String,
    val title: String,
    val type: PineInputType,
    val defaultValue: String,
    val minValue: Double? = null,
    val maxValue: Double? = null,
    val options: List<String> = emptyList()
)

data class PineStrategyTrade(
    val id: String,
    val direction: String, // "long" or "short"
    val entryIndex: Int,
    val entryPrice: Double,
    val exitIndex: Int? = null,
    val exitPrice: Double? = null,
    val pnlPercent: Double? = null
)

data class PineStrategySummary(
    val totalTrades: Int,
    val winningTrades: Int,
    val netPnlPercent: Double,
    val openPositionDirection: String? = null,
    val trades: List<PineStrategyTrade> = emptyList()
)

data class PineExecutionResult(
    val title: String = "Custom Script",
    val shortTitle: String = "",
    val overlay: Boolean = true,
    val isStrategy: Boolean = false,
    val plots: List<PinePlotOutput> = emptyList(),
    val hlines: List<PineHLineOutput> = emptyList(),
    val shapes: List<PineShapeMarker> = emptyList(),
    val bgColors: List<Long?> = emptyList(),
    val inputs: List<PineInputDef> = emptyList(),
    val strategySummary: PineStrategySummary? = null,
    val error: PineError? = null,
    val executionTimeMs: Long = 0L
) {
    val isSuccess: Boolean get() = error == null
}

/**
 * Live preview session kept in ChartsViewModel while testing a script on the active chart.
 */
data class PinePreviewState(
    val scriptId: String? = null,
    val name: String,
    val code: String,
    val visible: Boolean = true,
    val revision: Int = 1,
    val lastResult: PineExecutionResult? = null
)

data class PineStarterTemplate(
    val id: String,
    val name: String,
    val subtitle: String,
    val overlay: Boolean,
    val isStrategy: Boolean,
    val code: String
)

object PineStarterTemplates {
    val templates: List<PineStarterTemplate> = listOf(
        PineStarterTemplate(
            id = "ema_cross",
            name = "EMA Cross",
            subtitle = "Fast & slow EMA with buy/sell signals",
            overlay = true,
            isStrategy = false,
            code = """
//@version=5
indicator("EMA Cross", shorttitle="EMAX", overlay=true)
fastLen = input.int(9, title="Fast Length", minval=1)
slowLen = input.int(21, title="Slow Length", minval=2)

fastEma = ta.ema(close, fastLen)
slowEma = ta.ema(close, slowLen)

plot(fastEma, title="Fast EMA", color=color.aqua, linewidth=2)
plot(slowEma, title="Slow EMA", color=color.orange, linewidth=2)

bull = ta.crossover(fastEma, slowEma)
bear = ta.crossunder(fastEma, slowEma)

plotshape(bull, title="Buy", style=shape.triangleup, location=location.belowbar, color=color.green, text="BUY")
plotshape(bear, title="Sell", style=shape.triangledown, location=location.abovebar, color=color.red, text="SELL")
            """.trimIndent()
        ),
        PineStarterTemplate(
            id = "rsi_panel",
            name = "RSI + OB/OS",
            subtitle = "Momentum oscillator with background highlights",
            overlay = false,
            isStrategy = false,
            code = """
//@version=5
indicator("RSI Zones", shorttitle="RSI+", overlay=false)
len = input.int(14, title="RSI Length", minval=2)
ob = input.int(70, title="Overbought")
os = input.int(30, title="Oversold")

r = ta.rsi(close, len)
plot(r, title="RSI", color=color.purple, linewidth=2)
hline(ob, title="OB", color=color.red, linestyle=hline.style_dashed)
hline(50, title="Mid", color=color.gray, linestyle=hline.style_dotted)
hline(os, title="OS", color=color.green, linestyle=hline.style_dashed)

bg = r > ob ? color.new(color.red, 85) : r < os ? color.new(color.green, 85) : na
bgcolor(bg)
            """.trimIndent()
        ),
        PineStarterTemplate(
            id = "bollinger",
            name = "Bollinger Bands",
            subtitle = "SMA basis with upper & lower deviation bands",
            overlay = true,
            isStrategy = false,
            code = """
//@version=5
indicator("Bollinger Bands", shorttitle="BB", overlay=true)
len = input.int(20, title="Length", minval=2)
mult = input.float(2.0, title="Multiplier", minval=0.1)

basis = ta.sma(close, len)
dev = mult * ta.stdev(close, len)
upper = basis + dev
lower = basis - dev

plot(basis, title="Basis", color=color.orange, linewidth=1)
plot(upper, title="Upper", color=color.aqua, linewidth=1)
plot(lower, title="Lower", color=color.aqua, linewidth=1)
            """.trimIndent()
        ),
        PineStarterTemplate(
            id = "sma_strategy",
            name = "SMA Cross Strategy",
            subtitle = "Simulated backtest with trade markers & P&L",
            overlay = true,
            isStrategy = true,
            code = """
//@version=5
strategy("SMA Cross Strategy", shorttitle="SMAS", overlay=true)
fastLen = input.int(10, title="Fast SMA", minval=1)
slowLen = input.int(30, title="Slow SMA", minval=2)

fast = ta.sma(close, fastLen)
slow = ta.sma(close, slowLen)

plot(fast, title="Fast SMA", color=color.lime, linewidth=2)
plot(slow, title="Slow SMA", color=color.red, linewidth=2)

if ta.crossover(fast, slow)
    strategy.entry("Long", strategy.long)

if ta.crossunder(fast, slow)
    strategy.close("Long")
            """.trimIndent()
        )
    )

    val defaultCode: String = templates.first().code
}

/**
 * Honest specification of the sandboxed Pine Script v5 subset supported by YouChart.
 */
object PineCompatibilitySpec {
    const val versionLabel = "Pine Script v5 Subset"
    const val securitySummary =
        "Scripts execute inside a pure-Kotlin sandboxed interpreter with no network, " +
            "file system, app data, or system command access."

    val resourceLimits: List<String> = listOf(
        "Max source length: 25,000 characters",
        "Max tokens: 8,000 | Max AST depth: 48",
        "Max evaluation steps per run: 150,000",
        "Max loop iterations per bar: 500",
        "Max plots: 16 | Max hlines: 12 | Max plotshapes: 8",
        "Execution timeout: 1,500 ms"
    )

    val supportedFeatures: List<Pair<String, String>> = listOf(
        "Declarations" to "indicator(), strategy()",
        "Built-in Series" to "open, high, low, close, volume, hl2, hlc3, ohlc4, hlcc4, bar_index, time, na",
        "History & Vars" to "series[n], var declarations, := reassignment, tuple destructuring",
        "Control Flow" to "if / else if / else, for i = a to b, ternary ? :, and / or / not",
        "Inputs" to "input.int, input.float, input.bool, input.string, input.source",
        "Technical (ta.*)" to "sma, ema, rma, wma, hma, rsi, macd, atr, stdev, highest, lowest, tr, crossover, crossunder, cross, change, mom, roc, cci, stoch, vwap",
        "Math & Utils" to "math.abs/max/min/round/sqrt/pow/log/floor/ceil, nz, na, fixnan, iff",
        "Colors" to "color.* constants, #RRGGBB / #AARRGGBB hex, color.new, color.rgb",
        "Chart Outputs" to "plot (line, histogram, circles, stepline, cross), hline, plotshape, bgcolor",
        "Strategy" to "strategy.entry, strategy.close, strategy.exit (long/short simulated P&L)"
    )

    val unsupportedNotes: List<String> = listOf(
        "Not full TradingView Pine Script compatibility.",
        "No request.security(), arrays, matrices, maps, tables, labels, boxes, or polylines.",
        "No custom user-defined functions, multi-timeframe resampling, or broker commission models.",
        "No live order execution or external API calls."
    )
}
