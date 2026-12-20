package com.example.model

import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

enum class IndicatorCategory(val label: String) {
    YOUCHART("YouChart"),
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
    SIGNAL("signal", "Line Cross"),
    LEVELS("levels", "OB/OS Cross");

    companion object {
        fun fromId(id: String): CrossoverMode = entries.find { it.id == id } ?: OFF
    }
}

enum class PivotMethod(val id: String, val label: String) {
    STANDARD("standard", "Standard"),
    FIBONACCI("fibonacci", "Fibonacci"),
    WOODIE("woodie", "Woodie"),
    CAMARILLA("camarilla", "Camarilla");

    companion object {
        fun fromId(id: String): PivotMethod = entries.find { it.id == id } ?: STANDARD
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
    SUPERTREND("supertrend", "Supertrend", "ST", IndicatorCategory.TREND, true, "ATR-based dynamic trend-following stop overlay", 10, defaultMult = 3.0, primaryColorHex = 0xFF089981L, secondaryColorHex = 0xFFF23645L, tertiaryColorHex = 0xFFF5A524L),
    PSAR("psar", "Parabolic SAR", "SAR", IndicatorCategory.TREND, true, "Stop-and-reverse trailing trend markers", 2, defaultMult = 0.02, primaryColorHex = 0xFF26C6DAL, secondaryColorHex = 0xFFF5A524L),
    ICHIMOKU("ichimoku", "Ichimoku Cloud", "Ichi", IndicatorCategory.TREND, true, "Tenkan, Kijun, Senkou Span A/B equilibrium cloud", 9, 26, 52, primaryColorHex = 0xFF2962FFL, secondaryColorHex = 0xFFF23645L, tertiaryColorHex = 0xFF089981L),
    PIVOTS("pivots", "Pivot Points Standard", "Pivots", IndicatorCategory.TREND, true, "Floor trader Pivot, R1/R2 & S1/S2 levels", 0, primaryColorHex = 0xFFF5A524L, secondaryColorHex = 0xFF089981L, tertiaryColorHex = 0xFFF23645L),

    // --- Volatility & Price Channels (Overlays) ---
    BB("bb", "Bollinger Bands", "BB", IndicatorCategory.VOLATILITY, true, "Basis MA with ±K standard deviation bands", 20, defaultMult = 2.0, primaryColorHex = 0xFF26C6DAL, secondaryColorHex = 0xFFF5A524L, tertiaryColorHex = 0xFF26C6DAL),
    KELTNER("kc", "Keltner Channels", "KC", IndicatorCategory.VOLATILITY, true, "Basis MA with ±K ATR volatility envelopes", 20, 10, defaultMult = 2.0, primaryColorHex = 0xFF2962FFL, secondaryColorHex = 0xFFF5A524L, tertiaryColorHex = 0xFF2962FFL),
    DONCHIAN("donchian", "Donchian Channels", "DC", IndicatorCategory.VOLATILITY, true, "Highest high / lowest low breakout channel", 20, primaryColorHex = 0xFF26A69AL, secondaryColorHex = 0xFFF5A524L, tertiaryColorHex = 0xFF26A69AL),
    ENVELOPE("env", "Moving Average Envelope", "Env", IndicatorCategory.VOLATILITY, true, "Fixed-percentage upper/lower bands around basis MA", 20, defaultMult = 2.5, primaryColorHex = 0xFFAB47BCL, secondaryColorHex = 0xFFF5A524L, tertiaryColorHex = 0xFFAB47BCL),
    VWAP("vwap", "VWAP", "VWAP", IndicatorCategory.VOLUME, true, "Session volume-weighted average price", 0, defaultMult = 1.5, primaryColorHex = 0xFFEC407AL, secondaryColorHex = 0xFF2962FFL, tertiaryColorHex = 0xFF26C6DAL),

    // --- Momentum & Oscillators (Sub-panes) ---
    RSI("rsi", "Relative Strength Index", "RSI", IndicatorCategory.MOMENTUM, false, "Momentum oscillator bounded 0–100 with MA & levels", 14, primaryColorHex = 0xFFAB47BCL, secondaryColorHex = 0xFFF5A524L),
    MACD("macd", "MACD", "MACD", IndicatorCategory.MOMENTUM, false, "Trend-following momentum (12, 26, 9)", 12, 26, 9, primaryColorHex = 0xFF2962FFL, secondaryColorHex = 0xFFF5A524L, tertiaryColorHex = 0xFF089981L),
    STOCH("stoch", "Stochastic", "Stoch", IndicatorCategory.MOMENTUM, false, "%K and %D close relative to high-low range", 14, 3, 3, primaryColorHex = 0xFF2962FFL, secondaryColorHex = 0xFFF5A524L),
    STOCH_RSI("stochrsi", "Stochastic RSI", "StochRSI", IndicatorCategory.MOMENTUM, false, "Stochastic oscillator applied to RSI values", 14, 14, 3, primaryColorHex = 0xFF26C6DAL, secondaryColorHex = 0xFFF5A524L),
    CCI("cci", "Commodity Channel Index", "CCI", IndicatorCategory.MOMENTUM, false, "Cyclical deviation from statistical mean with MA & levels", 20, defaultMult = 0.015, primaryColorHex = 0xFF26A69AL, secondaryColorHex = 0xFFF5A524L),
    WILLR("willr", "Williams %R", "%R", IndicatorCategory.MOMENTUM, false, "Overbought/oversold oscillator (-100 to 0)", 14, primaryColorHex = 0xFFEC407AL, secondaryColorHex = 0xFFF5A524L),
    ROC("roc", "Rate of Change", "ROC", IndicatorCategory.MOMENTUM, false, "Percentage price change over N bars", 12, primaryColorHex = 0xFF2962FFL, secondaryColorHex = 0xFFF5A524L),
    MOM("mom", "Momentum", "Mom", IndicatorCategory.MOMENTUM, false, "Net price difference over N bars", 10, primaryColorHex = 0xFFF5A524L, secondaryColorHex = 0xFF2962FFL),
    AO("ao", "Awesome Oscillator", "AO", IndicatorCategory.MOMENTUM, false, "34-bar vs 5-bar median price SMA histogram", 5, 34, primaryColorHex = 0xFF089981L, secondaryColorHex = 0xFFF5A524L, tertiaryColorHex = 0xFFF23645L),
    TRIX("trix", "TRIX", "TRIX", IndicatorCategory.MOMENTUM, false, "1-bar ROC of triple-smoothed EMA", 15, primaryColorHex = 0xFF26C6DAL, secondaryColorHex = 0xFFF5A524L),
    UO("uo", "Ultimate Oscillator", "UO", IndicatorCategory.MOMENTUM, false, "Multi-timeframe weighted buying pressure (7/14/28)", 7, 14, 28, primaryColorHex = 0xFFAB47BCL, secondaryColorHex = 0xFFF5A524L),
    ADX("adx", "ADX / DMI", "ADX", IndicatorCategory.TREND, false, "Average Directional Index with +DI and -DI", 14, primaryColorHex = 0xFFF5A524L, secondaryColorHex = 0xFF089981L, tertiaryColorHex = 0xFFF23645L),
    AROON("aroon", "Aroon", "Aroon", IndicatorCategory.TREND, false, "Time since N-bar high (Up) and N-bar low (Down)", 14, primaryColorHex = 0xFF089981L, secondaryColorHex = 0xFFF23645L),
    ZSCORE("zscore", "Rolling Z-Score", "Z", IndicatorCategory.MOMENTUM, false, "Standard score of price relative to N-bar mean", 30, primaryColorHex = 0xFF2962FFL, secondaryColorHex = 0xFFF5A524L),

    // --- Volatility & Volume Sub-panes ---
    VOLUME("volume", "Volume", "Vol", IndicatorCategory.VOLUME, false, "Trading volume histogram with optional Volume MA & crossover", 20, primaryColorHex = 0xFF089981L, secondaryColorHex = 0xFFF5A524L, tertiaryColorHex = 0xFFF23645L),
    ATR("atr", "Average True Range", "ATR", IndicatorCategory.VOLATILITY, false, "Average true range volatility", 14, primaryColorHex = 0xFFF5A524L, secondaryColorHex = 0xFF2962FFL),
    BBW("bbw", "Bollinger Bands Width", "BBW", IndicatorCategory.VOLATILITY, false, "Normalized bandwidth measuring volatility squeeze", 20, defaultMult = 2.0, primaryColorHex = 0xFF26C6DAL, secondaryColorHex = 0xFFF5A524L),
    CMF("cmf", "Chaikin Money Flow", "CMF", IndicatorCategory.VOLUME, false, "Volume-weighted accumulation/distribution (-1 to +1)", 20, primaryColorHex = 0xFF089981L, secondaryColorHex = 0xFFF5A524L),
    MFI("mfi", "Money Flow Index", "MFI", IndicatorCategory.VOLUME, false, "Volume-weighted RSI (0–100)", 14, primaryColorHex = 0xFFAB47BCL, secondaryColorHex = 0xFFF5A524L),
    OBV("obv", "On-Balance Volume", "OBV", IndicatorCategory.VOLUME, false, "Cumulative directional volume flow", 0, primaryColorHex = 0xFF26C6DAL, secondaryColorHex = 0xFFF5A524L),
    CVD("cvd", "Cumulative Volume Delta", "CVD", IndicatorCategory.VOLUME, false, "Estimated net buying vs selling volume delta", 0, primaryColorHex = 0xFF089981L, secondaryColorHex = 0xFFF5A524L),

    // --- YouChart Indicators (Overlays) ---
    MARKET_STRUCTURE(
        id = "market_structure",
        fullName = "YouChart Market Structure",
        shortName = "Market Structure",
        category = IndicatorCategory.YOUCHART,
        overlay = true,
        description = "Internal & External BOS/CHoCH, High/Low & Weekly/Monthly levels",
        defaultPeriod = 5,
        defaultPeriod2 = 20,
        primaryColorHex = 0xFF2962FFL,
        secondaryColorHex = 0xFF089981L,
        tertiaryColorHex = 0xFFF23645L
    ),
    CUSTOM_SCRIPT(
        id = "custom_script",
        fullName = "Custom Pine Script",
        shortName = "Pine",
        category = IndicatorCategory.YOUCHART,
        overlay = true,
        description = "User-authored Pine Script v5 subset indicator or strategy",
        defaultPeriod = 0,
        primaryColorHex = 0xFF00BCD4L,
        secondaryColorHex = 0xFFFF9800L,
        tertiaryColorHex = 0xFF9C27B0L
    );

    val supportsSource: Boolean
        get() = this in setOf(
            SMA, EMA, WMA, DEMA, TEMA, HMA, SMMA, VWMA,
            TRIPLE_SMA, TRIPLE_EMA, TRIPLE_MA,
            SUPERTREND, BB, KELTNER, ENVELOPE, VWAP,
            RSI, MACD, STOCH, STOCH_RSI, CCI, WILLR, ROC, MOM, AO, TRIX, UO, ZSCORE, BBW, MFI, OBV
        )

    val supportsBasisMaType: Boolean
        get() = this in setOf(
            TRIPLE_MA, BB, KELTNER, ENVELOPE, BBW,
            RSI, MACD, STOCH, STOCH_RSI, CCI, ATR, SUPERTREND, VOLUME
        )

    val maMethodLabel: String
        get() = when (this) {
            TRIPLE_MA -> "MA METHOD"
            BB, ENVELOPE, BBW -> "BASIS MA METHOD"
            KELTNER -> "BASIS MA METHOD"
            RSI -> "RSI SMOOTHING METHOD"
            CCI -> "CCI BASIS MA METHOD"
            MACD -> "SIGNAL & LINE MA METHOD"
            STOCH, STOCH_RSI -> "%D SMOOTHING MA"
            ATR, SUPERTREND -> "ATR SMOOTHING METHOD"
            VOLUME -> "VOLUME MA METHOD"
            else -> "MA METHOD"
        }

    val defaultPeriod4: Int
        get() = when (this) {
            STOCH_RSI -> 3
            else -> 0
        }

    val hasEditableUpperLowerLevels: Boolean
        get() = this in setOf(RSI, CCI, STOCH, STOCH_RSI, WILLR, UO, AROON, ZSCORE, MFI)

    val hasSingleThresholdLevel: Boolean
        get() = this == ADX

    val supportedCrossoverModes: List<CrossoverMode>
        get() = when (this) {
            SMA, EMA, WMA, DEMA, TEMA, HMA, SMMA, VWMA, VWAP, BB, KELTNER, ENVELOPE, DONCHIAN ->
                listOf(CrossoverMode.OFF, CrossoverMode.PRICE, CrossoverMode.MA)
            TRIPLE_SMA, TRIPLE_EMA, TRIPLE_MA ->
                listOf(CrossoverMode.OFF, CrossoverMode.SIGNAL, CrossoverMode.PRICE, CrossoverMode.MA)
            SUPERTREND, ICHIMOKU ->
                listOf(CrossoverMode.OFF, CrossoverMode.SIGNAL, CrossoverMode.PRICE, CrossoverMode.MA)
            PSAR ->
                listOf(CrossoverMode.OFF, CrossoverMode.SIGNAL, CrossoverMode.PRICE, CrossoverMode.MA)
            PIVOTS ->
                listOf(CrossoverMode.OFF, CrossoverMode.PRICE, CrossoverMode.MA)
            RSI, CCI, WILLR, UO, ZSCORE, MFI ->
                listOf(CrossoverMode.OFF, CrossoverMode.MA, CrossoverMode.SIGNAL, CrossoverMode.LEVELS)
            MACD, STOCH, STOCH_RSI, ADX, AROON ->
                listOf(CrossoverMode.OFF, CrossoverMode.SIGNAL, CrossoverMode.MA, CrossoverMode.LEVELS)
            ROC, MOM, AO, TRIX, CMF, CVD ->
                listOf(CrossoverMode.OFF, CrossoverMode.MA, CrossoverMode.SIGNAL)
            VOLUME ->
                listOf(CrossoverMode.OFF, CrossoverMode.MA, CrossoverMode.SIGNAL)
            ATR, BBW, OBV ->
                listOf(CrossoverMode.OFF, CrossoverMode.MA)
            MARKET_STRUCTURE, CUSTOM_SCRIPT -> emptyList()
        }

    fun defaultSource(): IndicatorSource = when (this) {
        VWAP, CCI, MFI -> IndicatorSource.HLC3
        AO -> IndicatorSource.HL2
        else -> IndicatorSource.CLOSE
    }

    fun defaultMaType(): IndicatorMaType = when (this) {
        RSI, ATR, SUPERTREND -> IndicatorMaType.SMMA
        EMA, KELTNER, MACD, TRIPLE_MA -> IndicatorMaType.EMA
        else -> IndicatorMaType.SMA
    }

    fun defaultMult2(): Double = when (this) {
        PSAR -> 0.20
        else -> 0.0
    }

    fun defaultUpperLevel(): Double = when (this) {
        RSI, UO, AROON -> 70.0
        STOCH, STOCH_RSI, MFI -> 80.0
        CCI -> 100.0
        WILLR -> -20.0
        ADX -> 25.0
        ZSCORE -> 2.0
        else -> 0.0
    }

    fun defaultMidLevel(): Double = when (this) {
        RSI, UO, STOCH, STOCH_RSI, AROON -> 50.0
        WILLR -> -50.0
        else -> 0.0
    }

    fun defaultLowerLevel(): Double = when (this) {
        RSI, UO, AROON -> 30.0
        STOCH, STOCH_RSI, MFI -> 20.0
        CCI -> -100.0
        WILLR -> -80.0
        ZSCORE -> -2.0
        else -> 0.0
    }

    fun defaultCrossoverMode(): CrossoverMode = when (this) {
        RSI, CCI -> CrossoverMode.MA
        else -> CrossoverMode.OFF
    }

    fun defaultCrossoverPeriod(): Int = when (this) {
        EMA -> 200
        SMA, WMA, DEMA, TEMA, HMA, SMMA, VWMA, TRIPLE_SMA, TRIPLE_EMA, TRIPLE_MA,
        BB, KELTNER, ENVELOPE, DONCHIAN, VWAP, SUPERTREND, ICHIMOKU -> 50
        VOLUME -> 20
        else -> 14
    }

    fun defaultCrossoverMaType(): IndicatorMaType = when (this) {
        EMA, DEMA, TEMA, KELTNER, TRIPLE_EMA -> IndicatorMaType.EMA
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
    val period4: Int = type.defaultPeriod4,
    val mult: Double = type.defaultMult,
    val mult2: Double = type.defaultMult2(),
    val visible: Boolean = true,
    val source: IndicatorSource = type.defaultSource(),
    val crossoverMode: CrossoverMode = type.defaultCrossoverMode(),
    val crossoverPeriod: Int = type.defaultCrossoverPeriod(),
    val crossoverMaType: IndicatorMaType = type.defaultCrossoverMaType(),
    val maType: IndicatorMaType = type.defaultMaType(),
    val upperLevel: Double = type.defaultUpperLevel(),
    val midLevel: Double = type.defaultMidLevel(),
    val lowerLevel: Double = type.defaultLowerLevel(),
    val showSecondary: Boolean = type != IndicatorType.VWAP,
    val pivotMethod: PivotMethod = PivotMethod.STANDARD,
    val lineColorHex: Long = type.primaryColorHex,
    val secondaryColorHex: Long = type.secondaryColorHex,
    val tertiaryColorHex: Long = type.tertiaryColorHex,
    val paneHeightRatio: Float = 0.22f,
    val paneBgColorHex: Long = 0L,
    val paneBgAlpha: Float = 0.34f,
    val paneDividerColorHex: Long = 0L,
    val paneDividerWidthDp: Float = 1.6f,
    val paneShowGrid: Boolean = true,
    val paneShowLevels: Boolean = true,
    val paneAutoScale: Boolean = true,
    val paneMinValue: Double? = null,
    val paneMaxValue: Double? = null,
    val marketStructure: MarketStructureConfig = MarketStructureConfig(),
    val customScriptId: String? = null,
    val customScriptName: String? = null,
    val customScriptOverlay: Boolean = true,
    val customScriptLineWidth: Float = 1.6f,
    val customScriptInputOverrides: Map<String, String> = emptyMap()
) {
    val isOverlay: Boolean
        get() = if (type == IndicatorType.CUSTOM_SCRIPT) customScriptOverlay else type.overlay

    fun displayLabel(): String {
        if (type == IndicatorType.CUSTOM_SCRIPT) {
            return customScriptName?.takeIf { it.isNotBlank() } ?: "Pine Script"
        }
        if (type == IndicatorType.MARKET_STRUCTURE) {
            return "${type.shortName} (${marketStructure.internalSwingLength}/${marketStructure.externalSwingLength})"
        }
        val base = when (type) {
            IndicatorType.VWAP, IndicatorType.OBV, IndicatorType.CVD -> type.shortName
            IndicatorType.VOLUME -> if (showSecondary) "${type.shortName} $period" else type.shortName
            IndicatorType.PIVOTS -> "${type.shortName} ${pivotMethod.label.take(3)}"
            IndicatorType.BB, IndicatorType.BBW, IndicatorType.SUPERTREND, IndicatorType.ENVELOPE ->
                "${type.shortName} $period ${"%.1f".format(mult)}"
            IndicatorType.KELTNER -> "${type.shortName} $period $period2 ${"%.1f".format(mult)}"
            IndicatorType.MACD, IndicatorType.ICHIMOKU, IndicatorType.UO ->
                "${type.shortName} $period $period2 $period3"
            IndicatorType.STOCH -> "${type.shortName} $period $period3 $period2"
            IndicatorType.STOCH_RSI -> "${type.shortName} $period $period2 $period3 $period4"
            IndicatorType.TRIPLE_SMA, IndicatorType.TRIPLE_EMA ->
                "${type.shortName} $period/$period2/$period3"
            IndicatorType.TRIPLE_MA ->
                "3${maType.label} $period/$period2/$period3"
            IndicatorType.AO -> "${type.shortName} $period $period2"
            IndicatorType.PSAR -> "${type.shortName} ${"%.2f".format(mult)}/${"%.2f".format(mult2)}"
            else -> "${type.shortName} $period"
        }
        val srcSuffix = if (type.supportsSource && source != type.defaultSource()) " · ${source.shortLabel}" else ""
        val crossSuffix = when (crossoverMode) {
            CrossoverMode.OFF -> ""
            CrossoverMode.MA -> " × ${crossoverMaType.label}$crossoverPeriod"
            CrossoverMode.PRICE -> " × P"
            CrossoverMode.SIGNAL -> " ×"
            CrossoverMode.LEVELS -> " × Lvl"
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
    val isStepLine: Boolean = false,
    val isCross: Boolean = false,
    val lineWidthDp: Float? = null,
    val markerType: IndicatorMarkerType = IndicatorMarkerType.NONE,
    val barColorHexes: List<Long?>? = null
)

data class ComputedIndicator(
    val config: IndicatorConfig,
    val lines: List<IndicatorLine>,
    val levels: List<Double> = emptyList(),
    val levelColors: List<Long>? = null,
    val rangeMin: Double? = null,
    val rangeMax: Double? = null,
    val marketStructure: MarketStructureResult? = null,
    val shapes: List<PineShapeMarker> = emptyList(),
    val bgColors: List<Long?> = emptyList(),
    val strategySummary: PineStrategySummary? = null,
    val scriptError: PineError? = null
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

    val supportsExtendLeft: Boolean
        get() = this in setOf(
            TRENDLINE, RAY, INFO_LINE, TREND_ANGLE, HRAY,
            PARALLEL, FLAT_CHANNEL, DISJOINT_CHANNEL,
            FIB_RET, FIB_EXT, FIB_CHANNEL,
            LONG_POS, SHORT_POS, PRICE_RANGE, RECTANGLE
        )

    val supportsExtendRight: Boolean
        get() = this in setOf(
            TRENDLINE, INFO_LINE, TREND_ANGLE,
            PARALLEL, FLAT_CHANNEL, DISJOINT_CHANNEL,
            FIB_RET, FIB_EXT, FIB_CHANNEL,
            LONG_POS, SHORT_POS, PRICE_RANGE, RECTANGLE
        )

    companion object {
        fun fromId(id: String): DrawingTool = entries.find { it.id == id } ?: CROSSHAIR
    }
}

data class ChartPoint(
    val barIndex: Float,
    val price: Double,
    val timeMs: Long? = null
)

enum class DrawingLineStyle(val id: String, val label: String) {
    SOLID("solid", "Solid"),
    DASHED("dashed", "Dashed"),
    DOTTED("dotted", "Dotted");

    companion object {
        fun fromId(id: String): DrawingLineStyle = entries.find { it.id == id } ?: SOLID
    }
}

data class FibLevelConfig(
    val ratio: Double,
    val enabled: Boolean = true,
    val colorHex: Long = 0xFF2962FFL
)

data class FibSettingsConfig(
    val levels: List<FibLevelConfig> = defaultRetracementLevels(),
    val showPrices: Boolean = true,
    val showRatios: Boolean = true,
    val labelsAsPercent: Boolean = false,
    val showTrendLine: Boolean = true,
    val reverse: Boolean = false,
    val useSingleColor: Boolean = false,
    val labelsOnRight: Boolean = false,
    val showBackground: Boolean = true
) {
    companion object {
        fun defaultRetracementLevels(): List<FibLevelConfig> = listOf(
            FibLevelConfig(0.0, true, 0xFF929DADL),
            FibLevelConfig(0.236, true, 0xFFF23645L),
            FibLevelConfig(0.382, true, 0xFFF5A524L),
            FibLevelConfig(0.5, true, 0xFF089981L),
            FibLevelConfig(0.618, true, 0xFF26C6DAL),
            FibLevelConfig(0.786, true, 0xFF2962FFL),
            FibLevelConfig(1.0, true, 0xFFAB47BCL)
        )

        fun defaultExtensionLevels(): List<FibLevelConfig> = listOf(
            FibLevelConfig(0.0, true, 0xFF929DADL),
            FibLevelConfig(0.382, true, 0xFFF5A524L),
            FibLevelConfig(0.618, true, 0xFF089981L),
            FibLevelConfig(1.0, true, 0xFF2962FFL),
            FibLevelConfig(1.272, true, 0xFF26C6DAL),
            FibLevelConfig(1.618, true, 0xFFAB47BCL),
            FibLevelConfig(2.0, true, 0xFFEC407AL)
        )

        fun defaultChannelLevels(): List<FibLevelConfig> = listOf(
            FibLevelConfig(0.382, true, 0xFFF5A524L),
            FibLevelConfig(0.618, true, 0xFF089981L),
            FibLevelConfig(1.0, true, 0xFF2962FFL),
            FibLevelConfig(1.618, true, 0xFFAB47BCL)
        )

        fun defaultTimeZoneLevels(): List<FibLevelConfig> = listOf(
            FibLevelConfig(0.0, true, 0xFFF5A524L),
            FibLevelConfig(1.0, true, 0xFFF5A524L),
            FibLevelConfig(2.0, true, 0xFFF5A524L),
            FibLevelConfig(3.0, true, 0xFFF5A524L),
            FibLevelConfig(5.0, true, 0xFFF5A524L),
            FibLevelConfig(8.0, true, 0xFFF5A524L),
            FibLevelConfig(13.0, true, 0xFFF5A524L),
            FibLevelConfig(21.0, true, 0xFFF5A524L),
            FibLevelConfig(34.0, true, 0xFFF5A524L)
        )

        fun defaultFor(tool: DrawingTool): FibSettingsConfig = when (tool) {
            DrawingTool.FIB_EXT -> FibSettingsConfig(
                levels = defaultExtensionLevels(),
                showBackground = false
            )
            DrawingTool.FIB_CHANNEL -> FibSettingsConfig(
                levels = defaultChannelLevels(),
                showPrices = false,
                useSingleColor = true,
                showBackground = false
            )
            DrawingTool.FIB_TIME -> FibSettingsConfig(
                levels = defaultTimeZoneLevels(),
                showPrices = false,
                showTrendLine = false,
                useSingleColor = true,
                showBackground = false
            )
            else -> FibSettingsConfig(
                levels = defaultRetracementLevels(),
                showBackground = true
            )
        }
    }
}

data class PositionSettingsConfig(
    val accountSize: Double = 10_000.0,
    val riskPercent: Double = 1.0,
    val defaultRiskReward: Double = 2.0,
    val profitColorHex: Long = 0xFF089981L,
    val stopColorHex: Long = 0xFFF23645L,
    val entryColorHex: Long = 0L,
    val compactStats: Boolean = false,
    val showTargetStopTags: Boolean = true,
    val showEntryLine: Boolean = true,
    val entryLineWidth: Float = 2f,
    val alwaysShowDetails: Boolean = false
)

data class PositionGeometry(
    val isLong: Boolean,
    val leftBar: Float,
    val rightBar: Float,
    val entryPrice: Double,
    val targetPrice: Double,
    val stopPrice: Double
) {
    val reward: Double get() = kotlin.math.abs(targetPrice - entryPrice)
    val risk: Double get() = kotlin.math.abs(entryPrice - stopPrice)
    val riskReward: Double get() = if (risk > 1e-12) reward / risk else 0.0
    val targetPct: Double get() = if (entryPrice > 1e-12) ((targetPrice - entryPrice) / entryPrice) * 100.0 else 0.0
    val stopPct: Double get() = if (entryPrice > 1e-12) ((stopPrice - entryPrice) / entryPrice) * 100.0 else 0.0

    fun rewardPips(decimals: Int): Double = reward / positionPipSize(decimals)
    fun riskPips(decimals: Int): Double = risk / positionPipSize(decimals)
    fun rewardPoints(decimals: Int): Double = reward / positionPointSize(decimals)
    fun riskPoints(decimals: Int): Double = risk / positionPointSize(decimals)

    companion object {
        fun positionPointSize(decimals: Int): Double = 10.0.pow(-decimals.coerceIn(0, 8))

        fun positionPipSize(decimals: Int): Double {
            val d = decimals.coerceIn(0, 8)
            val point = positionPointSize(d)
            return if (d == 2 || d == 3 || d == 5) point * 10.0 else point
        }

        fun formatPips(pips: Double): String {
            if (!pips.isFinite()) return "0"
            val rounded = (pips * 10.0).roundToLong() / 10.0
            return if (abs(rounded - rounded.toLong()) < 1e-6) {
                String.format(Locale.US, "%,d", rounded.toLong())
            } else {
                String.format(Locale.US, "%,.1f", rounded)
            }
        }

        fun formatPoints(points: Double): String {
            if (!points.isFinite()) return "0"
            return String.format(Locale.US, "%,d", points.roundToLong())
        }
    }
}

data class ChartDrawing(
    val id: String,
    val instrumentKey: String,
    val tool: DrawingTool,
    val points: List<ChartPoint>,
    val colorHex: Long = 0xFF2962FFL,
    val strokeWidth: Float = 2f,
    val lineStyle: DrawingLineStyle = DrawingLineStyle.SOLID,
    val fillAlpha: Float = 0.14f,
    val showLabels: Boolean = true,
    val customText: String = "",
    val locked: Boolean = false,
    val extendLeft: Boolean = false,
    val extendRight: Boolean = false,
    val fibConfig: FibSettingsConfig? = null,
    val positionConfig: PositionSettingsConfig? = null
) {
    fun resolvedFibConfig(): FibSettingsConfig = fibConfig ?: FibSettingsConfig.defaultFor(tool)

    fun resolvedPositionConfig(): PositionSettingsConfig = positionConfig ?: PositionSettingsConfig()

    fun resolvedPositionGeometry(): PositionGeometry {
        val isLong = tool != DrawingTool.SHORT_POS
        val posCfg = resolvedPositionConfig()
        val p0 = points.getOrNull(0) ?: ChartPoint(0f, 1.0)
        val p1 = points.getOrNull(1) ?: p0
        val leftBar = kotlin.math.min(p0.barIndex, p1.barIndex)
        val rightBar = kotlin.math.max(p0.barIndex, p1.barIndex)
        val entry = p0.price.coerceAtLeast(1e-8)
        val minDelta = (entry * 0.0005).coerceAtLeast(1e-8)
        return if (points.size >= 3) {
            val rawTarget = points[1].price.coerceAtLeast(1e-8)
            val rawStop = points[2].price.coerceAtLeast(1e-8)
            if (isLong) {
                PositionGeometry(
                    isLong = true,
                    leftBar = leftBar,
                    rightBar = rightBar,
                    entryPrice = entry,
                    targetPrice = rawTarget.coerceAtLeast(entry + minDelta),
                    stopPrice = rawStop.coerceIn(1e-8, (entry - minDelta).coerceAtLeast(1e-8))
                )
            } else {
                PositionGeometry(
                    isLong = false,
                    leftBar = leftBar,
                    rightBar = rightBar,
                    entryPrice = entry,
                    targetPrice = rawTarget.coerceIn(1e-8, (entry - minDelta).coerceAtLeast(1e-8)),
                    stopPrice = rawStop.coerceAtLeast(entry + minDelta)
                )
            }
        } else {
            val reward = kotlin.math.abs(p1.price - entry).coerceAtLeast(entry * 0.002)
            val rr = posCfg.defaultRiskReward.coerceIn(0.2, 20.0)
            val risk = (reward / rr).coerceAtLeast(minDelta)
            val target = if (isLong) entry + reward else (entry - reward).coerceAtLeast(1e-8)
            val stop = if (isLong) (entry - risk).coerceAtLeast(1e-8) else entry + risk
            PositionGeometry(
                isLong = isLong,
                leftBar = leftBar,
                rightBar = rightBar,
                entryPrice = entry,
                targetPrice = target,
                stopPrice = stop
            )
        }
    }
}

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
    val gridShowHorizontal: Boolean = true,
    val gridShowVertical: Boolean = true,
    val gridDashed: Boolean = false,
    val gridAlpha: Float = 0.20f,
    val gridColorHex: Long = 0L,
    val showVolume: Boolean = false,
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
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val textScale: Float = 1.0f
)

data class ReplayState(
    val active: Boolean = false,
    val playing: Boolean = false,
    val visibleCount: Int = 0,
    val totalCount: Int = 0,
    val speed: Float = 1f,
    val selecting: Boolean = false,
    val previewBarIndex: Int = 0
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
