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
            // Load primary Binance + Frankfurter + CoinGecko immediately
            refreshFeed("binance:spot")
            refreshFeed("frankfurter:forex")
            launch { refreshFeed("coingecko:dominance") }

            while (isActive) {
                delay(20_000L)
                refreshFeed("binance:spot")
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
        return _instruments.value[key]
            ?: ExchangeCatalogData.defaultInstruments.find { it.key == key }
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
}
