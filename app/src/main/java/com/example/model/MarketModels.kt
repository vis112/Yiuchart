package com.example.model

enum class MarketCategory(val label: String) {
    CRYPTO("Crypto"),
    COMMODITIES("Commodities"),
    INDICES("Indices"),
    FOREX("Forex"),
    STOCKS("Stocks")
}

enum class ProductType(val id: String, val label: String, val shortBadge: String) {
    SPOT("spot", "Spot", "SPOT"),
    PERPETUAL("perpetual", "Perpetual", "PERP"),
    FUTURES("futures", "Futures", "FUT"),
    OPTIONS("options", "Options", "OPT"),
    DOMINANCE("dominance", "Dominance", "DOM"),
    MARKET_CAP("market_cap", "Market Cap", "MCAP")
}

enum class ExchangeId(val id: String, val label: String) {
    BINANCE("binance", "Binance"),
    BYBIT("bybit", "Bybit"),
    BINGX("bingx", "BingX"),
    BITGET("bitget", "Bitget"),
    UPBIT("upbit", "Upbit"),
    KUCOIN("kucoin", "KuCoin"),
    COINDCX("coindcx", "CoinDCX"),
    DELTA("delta", "Delta India"),
    ZEBPAY("zebpay", "ZebPay"),
    COINSWITCH("coinswitch", "CoinSwitch"),
    WAZIRX("wazirx", "WazirX"),
    MUDREX("mudrex", "Mudrex"),
    OKX("okx", "OKX"),
    COINBASE("coinbase", "Coinbase"),
    COINMARKETCAP("coinmarketcap", "CoinMarketCap"),
    FRANKFURTER("frankfurter", "Frankfurter FX"),
    COINGECKO("coingecko", "CoinGecko"),
    CME("cme", "CME"),
    YAHOO("yahoo", "Yahoo Finance"),
    BUILTIN("builtin", "Reference")
}

data class ExchangeDescriptor(
    val exchange: ExchangeId,
    val products: List<ProductType>,
    val summary: String
)

enum class FeedStatus {
    IDLE, LOADING, OK, ERROR
}

data class FeedDefinition(
    val id: String,
    val source: ExchangeId,
    val product: ProductType,
    val category: MarketCategory,
    val label: String,
    val endpoint: String,
    val intervalMs: Long
)

data class FeedState(
    val id: String,
    val label: String,
    val source: ExchangeId,
    val product: ProductType,
    val endpoint: String,
    val status: FeedStatus = FeedStatus.IDLE,
    val items: List<MarketInstrument> = emptyList(),
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val durationMs: Long? = null,
    val updatedAt: Long? = null
)

data class MarketInstrument(
    val key: String,
    val feedId: String,
    val source: ExchangeId,
    val product: ProductType,
    val category: MarketCategory,
    val symbol: String,
    val nativeSymbol: String,
    val base: String,
    val quote: String?,
    val name: String,
    val price: Double? = null,
    val change: Double? = null,
    val changePercent: Double? = null,
    val open: Double? = null,
    val high: Double? = null,
    val low: Double? = null,
    val bid: Double? = null,
    val ask: Double? = null,
    val volumeBase: Double? = null,
    val volumeQuote: Double? = null,
    val mark: Double? = null,
    val index: Double? = null,
    val fundingRate: Double? = null,
    val expiry: String? = null,
    val decimals: Int? = null,
    val refPrice: Double = 100.0,
    val asOf: Long? = null
)

data class Candle(
    val t: Long,
    val o: Double,
    val h: Double,
    val l: Double,
    val c: Double,
    val v: Double
)

data class CandleResult(
    val candles: List<Candle>,
    val isSimulated: Boolean,
    val sourceLabel: String,
    val note: String? = null,
    val isUnavailable: Boolean = false
)

enum class Timeframe(
    val id: String,
    val label: String,
    val ms: Long,
    val binanceId: String,
    val bybitId: String,
    val okxId: String,
    val deltaId: String,
    val coinbaseSec: Int
) {
    TF_1M("1m", "1m", 60_000L, "1m", "1", "1m", "1m", 60),
    TF_3M("3m", "3m", 3 * 60_000L, "3m", "3", "3m", "3m", 300),
    TF_5M("5m", "5m", 5 * 60_000L, "5m", "5", "5m", "5m", 300),
    TF_15M("15m", "15m", 15 * 60_000L, "15m", "15", "15m", "15m", 900),
    TF_30M("30m", "30m", 30 * 60_000L, "30m", "30", "30m", "30m", 900),
    TF_1H("1h", "1H", 3_600_000L, "1h", "60", "1H", "1h", 3600),
    TF_2H("2h", "2H", 2 * 3_600_000L, "2h", "120", "2H", "2h", 3600),
    TF_4H("4h", "4H", 4 * 3_600_000L, "4h", "240", "4H", "4h", 21600),
    TF_6H("6h", "6H", 6 * 3_600_000L, "6h", "360", "6H", "6h", 21600),
    TF_12H("12h", "12H", 12 * 3_600_000L, "12h", "720", "12H", "12h", 21600),
    TF_1D("1d", "1D", 86_400_000L, "1d", "D", "1D", "1d", 86400),
    TF_3D("3d", "3D", 3 * 86_400_000L, "3d", "D", "3D", "1d", 86400),
    TF_1W("1w", "1W", 7 * 86_400_000L, "1w", "W", "1W", "1w", 86400);

    companion object {
        fun fromId(id: String): Timeframe = entries.find { it.id == id } ?: TF_1H
    }
}

enum class CustomTimeframeUnit(val suffix: String, val label: String, val unitMs: Long) {
    MINUTES("m", "Minutes", 60_000L),
    HOURS("H", "Hours", 3_600_000L),
    DAYS("D", "Days", 86_400_000L),
    WEEKS("W", "Weeks", 7 * 86_400_000L);

    companion object {
        fun fromSuffix(s: String): CustomTimeframeUnit =
            entries.find { it.suffix.equals(s, ignoreCase = true) } ?: MINUTES
    }
}

data class TimeframeSpec(
    val id: String,
    val label: String,
    val ms: Long,
    val isCustom: Boolean = false
) {
    fun nativePreset(): Timeframe? = Timeframe.entries.find { it.id.equals(id, ignoreCase = true) }

    fun baseFeedTimeframe(): Timeframe {
        nativePreset()?.let { return it }
        return when {
            ms < 15 * 60_000L -> Timeframe.TF_1M
            ms < 3_600_000L -> Timeframe.TF_5M
            ms < 4 * 3_600_000L -> Timeframe.TF_15M
            ms < 86_400_000L -> Timeframe.TF_1H
            else -> Timeframe.TF_1D
        }
    }

    companion object {
        val DEFAULT_PINNED: List<String> = listOf("1m", "5m", "15m", "1h", "4h", "1d", "1w")

        val BUILTIN_PRESETS: List<TimeframeSpec> = listOf(
            TimeframeSpec("1m", "1m", 60_000L),
            TimeframeSpec("3m", "3m", 3 * 60_000L),
            TimeframeSpec("5m", "5m", 5 * 60_000L),
            TimeframeSpec("15m", "15m", 15 * 60_000L),
            TimeframeSpec("30m", "30m", 30 * 60_000L),
            TimeframeSpec("45m", "45m", 45 * 60_000L, isCustom = true),
            TimeframeSpec("1h", "1H", 3_600_000L),
            TimeframeSpec("2h", "2H", 2 * 3_600_000L),
            TimeframeSpec("3h", "3H", 3 * 3_600_000L, isCustom = true),
            TimeframeSpec("4h", "4H", 4 * 3_600_000L),
            TimeframeSpec("6h", "6H", 6 * 3_600_000L),
            TimeframeSpec("12h", "12H", 12 * 3_600_000L),
            TimeframeSpec("1d", "1D", 86_400_000L),
            TimeframeSpec("3d", "3D", 3 * 86_400_000L),
            TimeframeSpec("1w", "1W", 7 * 86_400_000L),
            TimeframeSpec("1M", "1M", 30 * 86_400_000L, isCustom = true)
        )

        fun createCustom(value: Int, unit: CustomTimeframeUnit): TimeframeSpec {
            val clamped = value.coerceIn(1, 999)
            val id = "${clamped}${if (unit == CustomTimeframeUnit.MINUTES) "m" else unit.suffix.lowercase()}"
            val label = "${clamped}${unit.suffix}"
            val presetMatch = BUILTIN_PRESETS.find { it.id == id && !it.isCustom }
            return presetMatch ?: TimeframeSpec(id = id, label = label, ms = clamped * unit.unitMs, isCustom = true)
        }

        fun fromId(rawId: String): TimeframeSpec {
            val id = rawId.trim()
            if (id == "1M") return TimeframeSpec("1M", "1M", 30 * 86_400_000L, isCustom = true)
            BUILTIN_PRESETS.find { it.id.equals(id, ignoreCase = true) }?.let { return it }
            val match = Regex("^(\\d+)([mhdwMHDW])$").find(id)
            if (match != null) {
                val num = match.groupValues[1].toIntOrNull()?.coerceIn(1, 999) ?: 1
                val sfx = match.groupValues[2]
                if (sfx == "M") return TimeframeSpec("${num}M", "${num}M", num * 30L * 86_400_000L, isCustom = true)
                val unit = CustomTimeframeUnit.fromSuffix(sfx)
                return createCustom(num, unit)
            }
            return BUILTIN_PRESETS.first { it.id == "1h" }
        }
    }
}

enum class ChartType(val id: String, val label: String) {
    CANDLES("candles", "Candles"),
    HOLLOW("hollow", "Hollow"),
    HEIKIN_ASHI("ha", "Heikin Ashi"),
    BARS("bars", "OHLC Bars"),
    LINE("line", "Line"),
    AREA("area", "Area");

    companion object {
        fun fromId(id: String): ChartType = entries.find { it.id == id } ?: CANDLES
    }
}

enum class CrosshairMode(val id: String, val label: String) {
    FULL("full", "Full Crosshair"),
    DOT("dot", "Dot"),
    OFF("off", "Off");

    companion object {
        fun fromId(id: String): CrosshairMode = entries.find { it.id == id } ?: FULL
    }
}

enum class LayoutPreset(val id: String, val label: String, val paneCount: Int) {
    SINGLE("single", "1 Chart", 1),
    SPLIT_2_H("split_2_h", "2 Columns", 2),
    SPLIT_2_V("split_2_v", "2 Rows", 2),
    SPLIT_3_TOP("split_3_top", "1 + 2 Split", 3),
    GRID_4("grid_4", "4 Grid (2×2)", 4);

    companion object {
        fun fromId(id: String): LayoutPreset = entries.find { it.id == id } ?: SINGLE
    }
}
