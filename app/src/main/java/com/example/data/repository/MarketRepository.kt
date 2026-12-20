package com.example.data.repository

import com.example.data.network.ExchangeApiClient
import com.example.data.network.ExchangeCatalogData
import com.example.data.network.ExchangeHttpException
import com.example.model.CandleResult
import com.example.model.FeedState
import com.example.model.FeedStatus
import com.example.model.MarketInstrument
import com.example.model.Timeframe
import com.example.model.TimeframeSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class MarketRepository(
    private val api: ExchangeApiClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val initialFeeds: Map<String, FeedState> = ExchangeCatalogData.feedDefinitions.associate { def ->
        def.id to FeedState(
            id = def.id,
            label = def.label,
            source = def.source,
            product = def.product,
            endpoint = def.endpoint,
            status = FeedStatus.IDLE
        )
    }

    private val _feeds = MutableStateFlow(initialFeeds)
    val feeds: StateFlow<Map<String, FeedState>> = _feeds.asStateFlow()

    private val _instruments = MutableStateFlow(
        ExchangeCatalogData.defaultInstruments.associateBy { it.key }
    )
    val instruments: StateFlow<Map<String, MarketInstrument>> = _instruments.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val activeLoads = ConcurrentHashMap.newKeySet<String>()
    private var pollingJob: Job? = null

    fun startCoreFeedPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = scope.launch {
            // Load primary Binance + Frankfurter + Dominance + Market-Cap + CME futures immediately
            refreshFeed("binance:spot")
            refreshFeed("frankfurter:forex")
            launch { refreshFeed("coingecko:dominance") }
            launch { refreshFeed("cmc:marketcap") }
            launch { refreshFeed("cme:futures") }

            var cycle = 0
            while (isActive) {
                delay(20_000L)
                cycle++
                refreshFeed("binance:spot")
                if (cycle % 3 == 0) {
                    launch { refreshFeed("coingecko:dominance") }
                    launch { refreshFeed("cmc:marketcap") }
                    launch { refreshFeed("cme:futures") }
                }
            }
        }
    }

    fun refreshFeeds(feedIds: Collection<String>) {
        feedIds.distinct().forEach { id ->
            scope.launch { refreshFeed(id) }
        }
    }

    fun refreshAllLoadedOrCore() {
        val targets = _feeds.value.values
            .filter { it.status == FeedStatus.OK || it.id in listOf("binance:spot", "binance:perpetual", "bybit:spot", "okx:spot", "frankfurter:forex") }
            .map { it.id }
            .ifEmpty { listOf("binance:spot", "frankfurter:forex") }
        refreshFeeds(targets)
    }

    suspend fun refreshFeed(feedId: String) {
        if (!activeLoads.add(feedId)) return
        _refreshing.value = activeLoads.isNotEmpty()
        _feeds.update { map ->
            val current = map[feedId] ?: return@update map
            map + (feedId to current.copy(status = FeedStatus.LOADING, errorMessage = null))
        }
        try {
            val result = api.fetchFeed(feedId)
            _feeds.update { map ->
                val current = map[feedId] ?: return@update map
                map + (feedId to current.copy(
                    status = FeedStatus.OK,
                    items = result.items,
                    errorCode = null,
                    errorMessage = null,
                    durationMs = result.durationMs,
                    updatedAt = System.currentTimeMillis()
                ))
            }
            if (result.items.isNotEmpty()) {
                _instruments.update { existing ->
                    val mutable = existing.toMutableMap()
                    result.items.forEach { mutable[it.key] = it }
                    mutable
                }
            }
        } catch (e: Exception) {
            val code = if (e is ExchangeHttpException) "http_${e.code}" else "network"
            _feeds.update { map ->
                val current = map[feedId] ?: return@update map
                map + (feedId to current.copy(
                    status = FeedStatus.ERROR,
                    errorCode = code,
                    errorMessage = e.message ?: "Feed unavailable",
                    updatedAt = System.currentTimeMillis()
                ))
            }
        } finally {
            activeLoads.remove(feedId)
            _refreshing.value = activeLoads.isNotEmpty()
        }
    }

    fun rememberInstrument(instrument: MarketInstrument) {
        _instruments.update { it + (instrument.key to instrument) }
    }

    fun getInstrument(key: String): MarketInstrument? {
        _instruments.value[key]?.let { return it }
        ExchangeCatalogData.defaultInstruments.find { it.key == key }?.let { return it }
        return reconstructInstrument(key)?.also { reconstructed ->
            _instruments.update { existing ->
                if (existing.containsKey(key)) existing else existing + (key to reconstructed)
            }
            val feedId = reconstructed.feedId
            if (_feeds.value[feedId]?.status == FeedStatus.IDLE) {
                scope.launch { refreshFeed(feedId) }
            }
        }
    }

    private fun reconstructInstrument(key: String): MarketInstrument? {
        val parts = key.split(":", limit = 3)
        if (parts.size != 3) return null
        val sourceId = parts[0]
        val productId = parts[1]
        val native = parts[2]
        if (native.isBlank()) return null
        val feedId = "$sourceId:$productId"
        val def = ExchangeCatalogData.feedDefinitions.find { it.id == feedId } ?: return null
        val isDominance = def.product == com.example.model.ProductType.DOMINANCE
        val isMarketCap = def.product == com.example.model.ProductType.MARKET_CAP
        val isCme = def.source == com.example.model.ExchangeId.CME
        val resolvedNative = when {
            isCme && native.equals("BTC1!", ignoreCase = true) -> "BTC=F"
            isCme && native.equals("MBT1!", ignoreCase = true) -> "MBT=F"
            isCme && !native.contains(".") && !native.contains("=") -> "$native.CME"
            else -> native
        }
        val (base, quote) = parseBaseQuote(def.source, def.product, native)
        val displaySym = if (
            def.product == com.example.model.ProductType.OPTIONS ||
            isDominance ||
            isMarketCap ||
            isCme
        ) {
            native
        } else if (quote != null) {
            "$base/$quote"
        } else {
            base
        }
        return MarketInstrument(
            key = key,
            feedId = feedId,
            source = def.source,
            product = def.product,
            category = def.category,
            symbol = displaySym,
            nativeSymbol = resolvedNative,
            base = base,
            quote = quote,
            name = when {
                isDominance -> "$base Market Cap Dominance"
                isMarketCap -> "$base Crypto Market Cap"
                isCme -> "CME Bitcoin Futures ($native)"
                else -> "$base ${def.product.label}"
            },
            decimals = if (isMarketCap) 0 else 2,
            refPrice = if (isDominance || isMarketCap || isCme) 0.0 else 100.0
        )
    }

    private fun parseBaseQuote(
        source: com.example.model.ExchangeId,
        product: com.example.model.ProductType,
        native: String
    ): Pair<String, String?> {
        if (product == com.example.model.ProductType.DOMINANCE) {
            return native.removeSuffix(".D") to "%"
        }
        if (product == com.example.model.ProductType.MARKET_CAP) {
            return native.uppercase() to "USD"
        }
        if (source == com.example.model.ExchangeId.CME) {
            return (if (native.uppercase().startsWith("MBT")) "MBT" else "BTC") to "USD"
        }
        if (source == com.example.model.ExchangeId.UPBIT && native.contains("-")) {
            val p = native.split("-", limit = 2)
            return p[1].uppercase() to p[0].uppercase()
        }
        if (source == com.example.model.ExchangeId.OKX && native.contains("-")) {
            val p = native.split("-")
            if (p.size >= 2) return p[0].uppercase() to p[1].uppercase()
        }
        if (source == com.example.model.ExchangeId.COINDCX) {
            val clean = native.removePrefix("B-").removePrefix("I-").removePrefix("KC-").removePrefix("HB-")
            if (clean.contains("_")) {
                val p = clean.split("_", limit = 2)
                return p[0].uppercase() to p[1].uppercase()
            }
        }
        if (source == com.example.model.ExchangeId.KUCOIN && product == com.example.model.ProductType.PERPETUAL) {
            val upper = native.uppercase().removeSuffix("M")
            val quotes = listOf("USDT", "USDC", "USD")
            for (q in quotes) {
                if (upper.endsWith(q) && upper.length > q.length) {
                    val rawBase = upper.removeSuffix(q)
                    val base = if (rawBase == "XBT") "BTC" else rawBase
                    return base to q
                }
            }
        }
        if (source == com.example.model.ExchangeId.COINGECKO && product == com.example.model.ProductType.SPOT) {
            return native.uppercase() to "USD"
        }
        for (sep in listOf("/", "-", "_")) {
            if (native.contains(sep)) {
                val p = native.split(sep, limit = 2)
                if (p[0].isNotBlank() && p[1].isNotBlank()) {
                    return p[0].uppercase() to p[1].uppercase()
                }
            }
        }
        val upper = native.uppercase().removeSuffix("=X")
        for (q in listOf("USDT", "USDC", "FDUSD", "BUSD", "INR", "KRW", "EUR", "JPY", "GBP", "BTC", "ETH", "USD")) {
            if (upper.endsWith(q) && upper.length > q.length) {
                return upper.removeSuffix(q) to q
            }
        }
        return upper to null
    }

    suspend fun fetchCandles(
        instrument: MarketInstrument,
        timeframe: Timeframe,
        limit: Int = 1000,
        endTimeMs: Long? = null,
        anchorPrice: Double? = null
    ): CandleResult {
        return api.fetchCandles(instrument, timeframe, limit, endTimeMs, anchorPrice)
    }

    suspend fun fetchCandles(
        instrument: MarketInstrument,
        timeframe: TimeframeSpec,
        limit: Int = 1000,
        endTimeMs: Long? = null,
        anchorPrice: Double? = null
    ): CandleResult {
        return api.fetchCandles(instrument, timeframe, limit, endTimeMs, anchorPrice)
    }

    suspend fun fetchLatestDominancePoint(
        instrument: MarketInstrument
    ): com.example.data.network.DominanceLivePoint? {
        return api.fetchLatestDominancePoint(instrument)
    }

    suspend fun fetchLatestMarketCapPoint(
        instrument: MarketInstrument
    ): com.example.data.network.DominanceLivePoint? {
        return api.fetchLatestMarketCapPoint(instrument)
    }

    fun updateLivePrice(key: String, price: Double, asOfMs: Long) {
        if (!price.isFinite() || price <= 0.0) return
        _instruments.update { map ->
            val current = map[key] ?: return@update map
            map + (key to current.copy(price = price, refPrice = price, asOf = asOfMs))
        }
    }
}
