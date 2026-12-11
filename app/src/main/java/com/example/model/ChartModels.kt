package com.example.model

enum class IndicatorCategory(val label: String) {
    TREND("Trend & MAs"),
    VOLATILITY("Volatility & Channels"),
    MOMENTUM("Momentum & Oscillators"),
    VOLUME("Volume")
}

enum class IndicatorSource(val id: String, val label: String, val shortLabel: String) {
    CLOSE("close", "Close", "C"),
    OPEN("open", "Open", "O"),
    HIGH("high", "High", "H"),
    LOW("low", "Low", "L"),
    HL2("hl2", "HL/2 (Median)", "HL2"),
    HLC3("hlc3", "HLC/3 (Typical)", "HLC3"),
    OHLC4("ohlc4", "OHLC/4 (Avg)", "OHLC4"),
    HLCC4("hlcc4", "HLCC/4 (Wtd)", "HLCC4");

    companion object {
        fun fromId(id: String): IndicatorSource = entries.find { it.id == id } ?: CLOSE
    }
}

enum class IndicatorMaType(val id: String, val label: String) {
    SMA("sma", "SMA"),
    EMA("ema", "EMA"),
    WMA("wma", "WMA"),
    SMMA("smma", "SMMA"),
    HMA("hma", "HMA");

    companion object {
        fun fromId(id: String): IndicatorMaType = entries.find { it.id == id } ?: SMA
    }
}

enum class CrossoverMode(val id: String, val label: String) {
    OFF("off", "Off"),
    PRICE("price", "Price Cross"),
    MA("ma", "MA Cross"),
    SIGNAL("signal", "Line Cross");

    companion object {
        fun fromId(id: String): CrossoverMode = entries.find { it.id == id } ?: OFF
    }
}

enum class IndicatorMarkerType {
    NONE,
    CROSS_UP,
    CROSS_DOWN
}

enum class IndicatorType(
    val id: String,
    val fullName: String,
    val shortName: String,
    val category: IndicatorCategory,
    val overlay: Boolean,
    val description: String,
    val defaultPeriod: Int,
    val defaultPeriod2: Int = 0,
    val defaultPeriod3: Int = 0,
    val defaultMult: Double = 2.0,
    val primaryColorHex: Long,
    val secondaryColorHex: Long = 0xFFF5A524L,
    val tertiaryColorHex: Long = 0xFF089981L
) {
    // --- Trend & Moving Averages (Overlays) ---
    SMA("sma", "Simple Moving Average", "SMA", IndicatorCategory.TREND, true, "Arithmetic average over N bars", 20, primaryColorHex = 0xFFF5A524L, secondaryColorHex = 0xFF2962FFL),
    EMA("ema", "Exponential Moving Average", "EMA", IndicatorCategory.TREND, true, "Exponentially weighted moving average", 50, primaryColorHex = 0xFF2962FFL, secondaryColorHex = 0xFFF5A524L),
    WMA("wma", "Weighted Moving Average", "WMA", IndicatorCategory.TREND, true, "Linearly weighted moving average", 21, primaryColorHex = 0xFFAB47BCL, secondaryColorHex = 0xFF26C6DAL),
    DEMA("dema", "Double EMA", "DEMA", IndicatorCategory.TREND, true, "Reduced-lag double exponential moving average", 20, primaryColorHex = 0xFF26C6DAL, secondaryColorHex = 0xFFF5A524L),
    TEMA("tema", "TEMA (Zero-Lag Triple EMA)", "TEMA", IndicatorCategory.TREND, true, "Ultra-responsive single-line triple exponential average", 20, primaryColorHex = 0xFFEC407AL, secondaryColorHex = 0xFF2962FFL),
    HMA("hma", "Hull Moving Average", "HMA", IndicatorCategory.TREND, true, "Fast, smooth moving average using weighted diffs", 20, primaryColorHex = 0xFF26A69AL, secondaryColorHex = 0xFFF5A524L),
    SMMA("smma", "Smoothed Moving Average (RMA)", "SMMA", IndicatorCategory.TREND, true, "Wilder's smoothed moving average", 21, primaryColorHex = 0xFFFFB74DL, secondaryColorHex = 0xFF2962FFL),
    VWMA("vwma", "Volume Weighted MA", "VWMA", IndicatorCategory.TREND, true, "Moving average weighted by bar volume", 20, primaryColorHex = 0xFF7E57C2L, secondaryColorHex = 0xFF26C6DAL),
    TRIPLE_SMA("triple_sma", "Triple SMA", "3SMA", IndicatorCategory.TREND, true, "Three Simple Moving Averages (Fast / Mid / Slow) with crossovers", 9, 21, 50, primaryColorHex = 0xFFF5A524L, secondaryColorHex = 0xFF2962FFL, tertiaryColorHex = 0xFF089981L),
    TRIPLE_EMA("triple_ema", "Triple EMA", "3EMA", IndicatorCategory.TREND, true, "Three Exponential Moving Averages (Fast / Mid / Slow) with crossovers", 9, 21, 50, primaryColorHex = 0xFF26C6DAL, secondaryColorHex = 0xFF2962FFL, tertiaryColorHex = 0xFFEC407AL),
    TRIPLE_MA("triple_ma", "Triple MA", "3MA", IndicatorCategory.TREND, true, "Three configurable Moving Averages (SMA/EMA/WMA/SMMA/HMA) with crossovers", 10, 20, 50, primaryColorHex = 0xFFAB47BCL, secondaryColorHex = 0xFFF5A524L, tertiaryColorHex = 0xFF089981L),
    SUPERTREND("supertrend", "Supertrend", "ST", IndicatorCategory.TREND, true, "ATR-based dynamic trend-following stop overlay", 10, defaultMult = 3.0, primaryColorHex = 0xFF089981L, secondaryColorHex = 0xFFF23645L),
    PSAR("psar", "Parabolic SAR", "SAR", IndicatorCategory.TREND, true, "Stop-and-reverse trailing trend markers", 2, defaultMult = 0.02, primaryColorHex = 0xFF26C6DAL),
    ICHIMOKU("ichimoku", "Ichimoku Cloud", "Ichi", IndicatorCategory.TREND, true, "Tenkan, Kijun, Senkou Span A/B equilibrium cloud", 9, 26, 52, primaryColorHex = 0xFF2962FFL, secondaryColorHex = 0xFFF23645L, tertiaryColorHex = 0xFF089981L),
    PIVOTS("pivots", "Pivot Points Standard", "Pivots", IndicatorCategory.TREND, true, "Classic floor trader Pivot, R1/R2 & S1/S2 levels", 0, primaryColorHex = 0xFFF5A524L, secondaryColorHex = 0xFF089981L, tertiaryColorHex = 0xFFF23645L),

    // --- Volatility & Price Channels (Overlays) ---
    BB("bb", "Bollinger Bands", "BB", IndicatorCategory.VOLATILITY, true, "SMA basis with ±K standard deviation bands", 20, defaultMult = 2.0, primaryColorHex = 0xFF26C6DAL, secondaryColorHex = 0xFFF5A524L, tertiaryColorHex = 0xFF26C6DAL),
    KELTNER("kc", "Keltner Channels", "KC", IndicatorCategory.VOLATILITY, true, "EMA basis with ±K ATR volatility envelopes", 20, 10, defaultMult = 2.0, primaryColorHex = 0xFF2962FFL, secondaryColorHex = 0xFFF5A524L, tertiaryColorHex = 0xFF2962FFL),
    DONCHIAN("donchian", "Donchian Channels", "DC", IndicatorCategory.VOLATILITY, true, "Highest high / lowest low breakout channel", 20, primaryColorHex = 0xFF26A69AL, secondaryColorHex = 0xFF26A69AL),
    ENVELOPE("env", "Moving Average Envelope", "Env", IndicatorCategory.VOLATILITY, true, "Fixed-percentage upper/lower bands around SMA", 20, defaultMult = 2.5, primaryColorHex = 0xFFAB47BCL, secondaryColorHex = 0xFFF5A524L, tertiaryColorHex = 0xFFAB47BCL),
    VWAP("vwap", "VWAP", "VWAP", IndicatorCategory.VOLUME, true, "Session volume-weighted average price", 0, primaryColorHex = 0xFFEC407AL, secondaryColorHex = 0xFF2962FFL),

    // --- Momentum & Oscillators (Sub-panes) ---
    RSI("rsi", "Relative Strength Index", "RSI", IndicatorCategory.MOMENTUM, false, "Momentum oscillator bounded 0–100", 14, primaryColorHex = 0xFFAB47BCL),
    MACD("macd", "MACD", "MACD", IndicatorCategory.MOMENTUM, false, "Trend-following momentum (12, 26, 9)", 12, 26, 9, primaryColorHex = 0xFF2962FFL, secondaryColorHex = 0xFFF5A524L, tertiaryColorHex = 0xFF089981L),
    STOCH("stoch", "Stochastic", "Stoch", IndicatorCategory.MOMENTUM, false, "%K and %D close relative to high-low range", 14, 3, primaryColorHex = 0xFF2962FFL, secondaryColorHex = 0xFFF5A524L),
    STOCH_RSI("stochrsi", "Stochastic RSI", "StochRSI", IndicatorCategory.MOMENTUM, false, "Stochastic oscillator applied to RSI values", 14, 14, 3, primaryColorHex = 0xFF26C6DAL, secondaryColorHex = 0xFFF5A524L),
    CCI("cci", "Commodity Channel Index", "CCI", IndicatorCategory.MOMENTUM, false, "Cyclical deviation from statistical mean", 20, primaryColorHex = 0xFF26A69AL),
    WILLR("willr", "Williams %R", "%R", IndicatorCategory.MOMENTUM, false, "Overbought/oversold oscillator (-100 to 0)", 14, primaryColorHex = 0xFFEC407AL),
    ROC("roc", "Rate of Change", "ROC", IndicatorCategory.MOMENTUM, false, "Percentage price change over N bars", 12, primaryColorHex = 0xFF2962FFL),
    MOM("mom", "Momentum", "Mom", IndicatorCategory.MOMENTUM, false, "Net price difference over N bars", 10, primaryColorHex = 0xFFF5A524L),
    AO("ao", "Awesome Oscillator", "AO", IndicatorCategory.MOMENTUM, false, "34-bar vs 5-bar median price SMA histogram", 5, 34, primaryColorHex = 0xFF089981L),
    TRIX("trix", "TRIX", "TRIX", IndicatorCategory.MOMENTUM, false, "1-bar ROC of triple-smoothed EMA", 15, primaryColorHex = 0xFF26C6DAL),
    UO("uo", "Ultimate Oscillator", "UO", IndicatorCategory.MOMENTUM, false, "Multi-timeframe weighted buying pressure (7/14/28)", 7, 14, 28, primaryColorHex = 0xFFAB47BCL),
    ADX("adx", "ADX / DMI", "ADX", IndicatorCategory.TREND, false, "Average Directional Index with +DI and -DI", 14, primaryColorHex = 0xFFF5A524L, secondaryColorHex = 0xFF089981L, tertiaryColorHex = 0xFFF23645L),
    AROON("aroon", "Aroon", "Aroon", IndicatorCategory.TREND, false, "Time since N-bar high (Up) and N-bar low (Down)", 14, primaryColorHex = 0xFF089981L, secondaryColorHex = 0xFFF23645L),
    ZSCORE("zscore", "Rolling Z-Score", "Z", IndicatorCategory.MOMENTUM, false, "Standard score of price relative to N-bar mean", 30, primaryColorHex = 0xFF2962FFL),

    // --- Volatility & Volume Sub-panes ---
    ATR("atr", "Average True Range", "ATR", IndicatorCategory.VOLATILITY, false, "Average true range volatility", 14, primaryColorHex = 0xFFF5A524L),
    BBW("bbw", "Bollinger Bands Width", "BBW", IndicatorCategory.VOLATILITY, false, "Normalized bandwidth measuring volatility squeeze", 20, defaultMult = 2.0, primaryColorHex = 0xFF26C6DAL),
    CMF("cmf", "Chaikin Money Flow", "CMF", IndicatorCategory.VOLUME, false, "Volume-weighted accumulation/distribution (-1 to +1)", 20, primaryColorHex = 0xFF089981L),
    MFI("mfi", "Money Flow Index", "MFI", IndicatorCategory.VOLUME, false, "Volume-weighted RSI (0–100)", 14, primaryColorHex = 0xFFAB47BCL),
    OBV("obv", "On-Balance Volume", "OBV", IndicatorCategory.VOLUME, false, "Cumulative directional volume flow", 0, primaryColorHex = 0xFF26C6DAL),
    CVD("cvd", "Cumulative Volume Delta", "CVD", IndicatorCategory.VOLUME, false, "Estimated net buying vs selling volume delta", 0, primaryColorHex = 0xFF089981L);

    val supportsSource: Boolean
        get() = this in setOf(
            SMA, EMA, WMA, DEMA, TEMA, HMA, SMMA, VWMA,
            TRIPLE_SMA, TRIPLE_EMA, TRIPLE_MA,
            BB, KELTNER, ENVELOPE, VWAP,
            RSI, MACD, STOCH_RSI, CCI, ROC, MOM, TRIX, ZSCORE, BBW
        )

    val supportedCrossoverModes: List<CrossoverMode>
        get() = when (this) {
            SMA, EMA, WMA, DEMA, TEMA, HMA, SMMA, VWMA, VWAP, BB, KELTNER, ENVELOPE ->
                listOf(CrossoverMode.OFF, CrossoverMode.PRICE, CrossoverMode.MA)
            TRIPLE_SMA, TRIPLE_EMA, TRIPLE_MA ->
                listOf(CrossoverMode.OFF, CrossoverMode.SIGNAL, CrossoverMode.PRICE)
            MACD, STOCH, STOCH_RSI, ICHIMOKU, ADX, AROON,
            RSI, CCI, ROC, MOM, AO, TRIX, ZSCORE, CMF ->
                listOf(CrossoverMode.OFF, CrossoverMode.SIGNAL)
            else -> emptyList()
        }

    fun defaultSource(): IndicatorSource = when (this) {
        VWAP, CCI -> IndicatorSource.HLC3
        else -> IndicatorSource.CLOSE
    }

    fun defaultCrossoverPeriod(): Int = when (this) {
        EMA -> 200
        else -> 50
    }

    fun defaultCrossoverMaType(): IndicatorMaType = when (this) {
        EMA, DEMA, TEMA, KELTNER -> IndicatorMaType.EMA
        WMA -> IndicatorMaType.WMA
        SMMA -> IndicatorMaType.SMMA
        HMA -> IndicatorMaType.HMA
        else -> IndicatorMaType.SMA
    }

    companion object {
        fun fromId(id: String): IndicatorType? = entries.find { it.id == id }
    }
}

data class IndicatorConfig(
    val id: String,
    val type: IndicatorType,
    val period: Int = type.defaultPeriod,
    val period2: Int = type.defaultPeriod2,
    val period3: Int = type.defaultPeriod3,
    val mult: Double = type.defaultMult,
    val visible: Boolean = true,
    val source: IndicatorSource = type.defaultSource(),
    val crossoverMode: CrossoverMode = CrossoverMode.OFF,
    val crossoverPeriod: Int = type.defaultCrossoverPeriod(),
    val crossoverMaType: IndicatorMaType = type.defaultCrossoverMaType(),
    val maType: IndicatorMaType = IndicatorMaType.EMA
) {
    fun displayLabel(): String {
        val base = when (type) {
            IndicatorType.VWAP, IndicatorType.OBV, IndicatorType.CVD, IndicatorType.PIVOTS -> type.shortName
            IndicatorType.BB, IndicatorType.BBW, IndicatorType.SUPERTREND, IndicatorType.ENVELOPE ->
                "${type.shortName} $period ${"%.1f".format(mult)}"
            IndicatorType.KELTNER -> "${type.shortName} $period $period2 ${"%.1f".format(mult)}"
            IndicatorType.MACD, IndicatorType.ICHIMOKU, IndicatorType.STOCH_RSI, IndicatorType.UO ->
                "${type.shortName} $period $period2 $period3"
            IndicatorType.TRIPLE_SMA, IndicatorType.TRIPLE_EMA ->
                "${type.shortName} $period/$period2/$period3"
            IndicatorType.TRIPLE_MA ->
                "3${maType.label} $period/$period2/$period3"
            IndicatorType.STOCH, IndicatorType.AO -> "${type.shortName} $period $period2"
            IndicatorType.PSAR -> "${type.shortName} ${"%.2f".format(mult)}"
            else -> "${type.shortName} $period"
        }
        val srcSuffix = if (type.supportsSource && source != type.defaultSource()) " · ${source.shortLabel}" else ""
        val crossSuffix = when (crossoverMode) {
            CrossoverMode.OFF -> ""
            CrossoverMode.MA -> " × ${crossoverMaType.label}$crossoverPeriod"
            CrossoverMode.PRICE -> " × P"
            CrossoverMode.SIGNAL -> " ×"
        }
        return "$base$srcSuffix$crossSuffix"
    }
}

data class IndicatorLine(
    val name: String,
    val data: List<Double?>,
    val colorHex: Long,
    val isHistogram: Boolean = false,
    val isArea: Boolean = false,
    val isDots: Boolean = false,
    val isDashed: Boolean = false,
    val markerType: IndicatorMarkerType = IndicatorMarkerType.NONE
)

data class ComputedIndicator(
    val config: IndicatorConfig,
    val lines: List<IndicatorLine>,
    val levels: List<Double> = emptyList(),
    val rangeMin: Double? = null,
    val rangeMax: Double? = null
)

enum class DrawingCategory(val label: String) {
    CURSOR("Cursors"),
    TREND("Trend Lines"),
    CHANNELS("Channels & Pitchforks"),
    FIB("Fib & Gann"),
    PATTERNS("Patterns & Elliott"),
    PROJECTION("Forecast & Measure"),
    SHAPES("Brushes & Shapes"),
    ANNOTATION("Markers & Labels")
}

enum class DrawingTool(
    val id: String,
    val label: String,
    val category: DrawingCategory,
    val requiredPoints: Int, // 0 = cursor/eraser, -1 = freehand drag, >0 = tap points
    val hint: String
) {
    // Cursors
    CROSSHAIR("crosshair", "Crosshair", DrawingCategory.CURSOR, 0, "Double-tap chart to toggle crosshair"),
    DOT_CURSOR("dotcursor", "Dot Cursor", DrawingCategory.CURSOR, 0, "Minimal dot cursor"),
    ERASER("eraser", "Eraser", DrawingCategory.CURSOR, 0, "Tap any drawing on chart to erase it"),

    // Trend Line Tools
    TRENDLINE("trendline", "Trend Line", DrawingCategory.TREND, 2, "Tap start and end points"),
    RAY("ray", "Ray", DrawingCategory.TREND, 2, "Tap origin and direction"),
    INFO_LINE("infoline", "Info Line", DrawingCategory.TREND, 2, "Shows price delta, %, bars & angle"),
    EXTENDED("extended", "Extended Line", DrawingCategory.TREND, 2, "Infinite line through two points"),
    TREND_ANGLE("trendangle", "Trend Angle", DrawingCategory.TREND, 2, "Displays slope angle in degrees"),
    HLINE("hline", "Horizontal Line", DrawingCategory.TREND, 1, "Full-width horizontal price level"),
    HRAY("hray", "Horizontal Ray", DrawingCategory.TREND, 1, "Horizontal ray extending right"),
    VLINE("vline", "Vertical Line", DrawingCategory.TREND, 1, "Vertical time marker"),
    CROSS_LINE("crossline", "Cross Line", DrawingCategory.TREND, 1, "Horizontal + vertical crosshairs"),

    // Channels & Pitchforks
    PARALLEL("parallel", "Parallel Channel", DrawingCategory.CHANNELS, 3, "2 trend points + 3rd point for channel width"),
    FLAT_CHANNEL("flatchannel", "Flat Top / Bottom", DrawingCategory.CHANNELS, 3, "2 trend points + flat boundary point"),
    DISJOINT_CHANNEL("disjointchannel", "Disjoint Channel", DrawingCategory.CHANNELS, 3, "Diverging/converging channel"),
    PITCHFORK("pitchfork", "Andrews' Pitchfork", DrawingCategory.CHANNELS, 3, "Handle, then swing high & swing low"),
    SCHIFF_PITCHFORK("schiffpitchfork", "Schiff Pitchfork", DrawingCategory.CHANNELS, 3, "Modified median pitchfork (3 points)"),

    // Fib & Gann
    FIB_RET("fibret", "Fib Retracement", DrawingCategory.FIB, 2, "Tap swing start and swing end"),
    FIB_EXT("fibext", "Trend-Based Fib Ext", DrawingCategory.FIB, 3, "Tap swing low, high, and retracement"),
    FIB_CHANNEL("fibchannel", "Fib Channel", DrawingCategory.FIB, 3, "2 trend points + 3rd channel width point"),
    FIB_TIME("fibtime", "Fib Time Zone", DrawingCategory.FIB, 2, "2 points setting unit time interval"),
    GANN_BOX("gannbox", "Gann Box", DrawingCategory.FIB, 2, "Tap opposite box corners"),
    GANN_FAN("gannfan", "Gann Fan", DrawingCategory.FIB, 2, "Tap origin, then 1x1 slope point"),

    // Patterns & Elliott Wave
    XABCD("xabcd", "XABCD Harmonic", DrawingCategory.PATTERNS, 5, "Tap 5 harmonic pivots: X, A, B, C, D"),
    ABCD("abcd", "ABCD Pattern", DrawingCategory.PATTERNS, 4, "Tap 4 pivots: A, B, C, D"),
    HEAD_SHOULDERS("headshoulders", "Head & Shoulders", DrawingCategory.PATTERNS, 5, "Left shoulder, neckline, head, neckline, right shoulder"),
    ELLIOTT_IMPULSE("elliottimpulse", "Elliott Impulse (12345)", DrawingCategory.PATTERNS, 6, "Tap wave origin (0) through waves 1–5"),
    ELLIOTT_CORRECTION("elliottabc", "Elliott Correction (ABC)", DrawingCategory.PATTERNS, 4, "Tap origin (0), then waves A, B, C"),

    // Forecast & Measurement
    LONG_POS("longpos", "Long Position", DrawingCategory.PROJECTION, 2, "Tap entry, then target (auto-places stop)"),
    SHORT_POS("shortpos", "Short Position", DrawingCategory.PROJECTION, 2, "Tap entry, then target (auto-places stop)"),
    PRICE_RANGE("pricerange", "Price Range", DrawingCategory.PROJECTION, 2, "Measure vertical price move & %"),
    DATE_RANGE("daterange", "Date Range", DrawingCategory.PROJECTION, 2, "Measure horizontal bar & time span"),
    DATE_PRICE_RANGE("datepricerange", "Date & Price Range", DrawingCategory.PROJECTION, 2, "Measure price, % and bar count"),
    MEASURE("measure", "Measure Ruler", DrawingCategory.PROJECTION, 2, "Quick ruler between two bars"),

    // Brushes & Geometric Shapes
    BRUSH("brush", "Brush", DrawingCategory.SHAPES, -1, "Drag across chart for freehand stroke"),
    HIGHLIGHTER("highlighter", "Highlighter", DrawingCategory.SHAPES, -1, "Drag across chart to highlight zone"),
    POLYLINE("polyline", "Polyline Path", DrawingCategory.SHAPES, 4, "Tap 4 connected path vertices"),
    CURVE("curve", "Curve", DrawingCategory.SHAPES, 3, "Tap start, end, and curve control"),
    RECTANGLE("rect", "Rectangle", DrawingCategory.SHAPES, 2, "Tap opposite corners"),
    CIRCLE("circle", "Circle", DrawingCategory.SHAPES, 2, "Tap center, then radius"),
    ELLIPSE("ellipse", "Ellipse", DrawingCategory.SHAPES, 2, "Tap opposite bounding corners"),
    TRIANGLE("triangle", "Triangle", DrawingCategory.SHAPES, 3, "Tap three vertices"),
    ARC("arc", "Arc", DrawingCategory.SHAPES, 3, "Tap start, end, and arc peak"),
    ARROW("arrow", "Arrow Line", DrawingCategory.SHAPES, 2, "Tap tail, then arrowhead"),
    ARROW_UP("arrowup", "Arrow Mark Up", DrawingCategory.SHAPES, 1, "Place bullish up-arrow marker"),
    ARROW_DOWN("arrowdown", "Arrow Mark Down", DrawingCategory.SHAPES, 1, "Place bearish down-arrow marker"),

    // Annotations & Markers
    PRICE_LABEL("pricelabel", "Price Label", DrawingCategory.ANNOTATION, 1, "Pin exact price tag on chart"),
    CALLOUT("callout", "Callout", DrawingCategory.ANNOTATION, 2, "Tap anchor point, then label position"),
    FLAG_MARK("flagmark", "Flag Mark", DrawingCategory.ANNOTATION, 1, "Place marker flag at price & bar");

    val isFreehand: Boolean get() = requiredPoints == -1

    companion object {
        fun fromId(id: String): DrawingTool = entries.find { it.id == id } ?: CROSSHAIR
    }
}

data class ChartPoint(
    val barIndex: Float,
    val price: Double,
    val timeMs: Long? = null
)

data class ChartDrawing(
    val id: String,
    val instrumentKey: String,
    val tool: DrawingTool,
    val points: List<ChartPoint>,
    val colorHex: Long = 0xFF2962FFL,
    val strokeWidth: Float = 2f
)

enum class AlertCondition(val id: String, val label: String, val glyph: String) {
    CROSSING("cross", "Crossing", "⇅"),
    CROSSING_UP("crossUp", "Crossing up", "↑"),
    CROSSING_DOWN("crossDown", "Crossing down", "↓"),
    ABOVE("gt", "Above price", ">"),
    BELOW("lt", "Below price", "<");

    companion object {
        fun fromId(id: String): AlertCondition = entries.find { it.id == id } ?: CROSSING
    }
}

enum class AlertTriggerMode(val id: String, val label: String) {
    ONCE("once", "Only once"),
    EVERY("every", "Every time");

    companion object {
        fun fromId(id: String): AlertTriggerMode = entries.find { it.id == id } ?: ONCE
    }
}

data class PriceAlert(
    val id: String,
    val instrumentKey: String,
    val symbolLabel: String,
    val condition: AlertCondition,
    val price: Double,
    val triggerMode: AlertTriggerMode,
    val active: Boolean = true,
    val message: String = "",
    val decimals: Int = 2,
    val lastEvaluatedPrice: Double? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val triggeredCount: Int = 0,
    val lastTriggeredAt: Long? = null
)

data class AlertHistoryEntry(
    val id: String,
    val alertId: String,
    val instrumentKey: String,
    val symbolLabel: String,
    val condition: AlertCondition,
    val targetPrice: Double,
    val hitPrice: Double,
    val message: String,
    val decimals: Int,
    val triggeredAt: Long = System.currentTimeMillis()
)

enum class AppThemeMode(val id: String, val label: String) {
    DARK("dark", "Dark"),
    WHITE("white", "White");

    companion object {
        fun fromId(id: String): AppThemeMode = entries.find { it.id == id } ?: DARK
    }
}

data class ChartSettings(
    val crosshairMode: CrosshairMode = CrosshairMode.FULL,
    val showGrid: Boolean = true,
    val showVolume: Boolean = true,
    val logScale: Boolean = false,
    val autoScale: Boolean = true,
    val layoutPreset: LayoutPreset = LayoutPreset.SINGLE,
    val syncSymbol: Boolean = false,
    val syncTimeframe: Boolean = true,
    val magnetMode: Boolean = false,
    val stayInDrawingMode: Boolean = false,
    val drawingsLocked: Boolean = false,
    val drawingsHidden: Boolean = false,
    val showLeftRail: Boolean = true,
    val showCountdown: Boolean = true,
    val drawingColorHex: Long = 0xFF2962FFL,
    val bullCandleColorHex: Long = 0xFF089981L,
    val bearCandleColorHex: Long = 0xFFF23645L,
    val themeMode: AppThemeMode = AppThemeMode.DARK
)

data class ReplayState(
    val active: Boolean = false,
    val playing: Boolean = false,
    val visibleCount: Int = 0,
    val totalCount: Int = 0,
    val speed: Float = 1f
)

enum class SignalBias(val label: String) {
    BULLISH("Bullish bias"),
    BEARISH("Bearish bias"),
    NEUTRAL("Neutral")
}

data class TechnicalSignal(
    val instrument: MarketInstrument,
    val price: Double,
    val changePct: Double?,
    val bias: SignalBias,
    val signalLabel: String,
    val confidence: Int,
    val rsi: Double?,
    val macdHist: Double?,
    val ema20: Double,
    val ema50: Double,
    val atrPct: Double?,
    val reasons: List<String>,
    val isSimulated: Boolean
)
