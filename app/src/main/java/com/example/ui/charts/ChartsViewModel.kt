package com.example.ui.charts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.SavedChartViewport
import com.example.data.local.SettingsDataStore
import com.example.data.local.WorkspacePreferences
import com.example.data.network.ExchangeCatalogData
import com.example.data.repository.AlertsAndDrawingsRepository
import com.example.data.repository.MarketRepository
import com.example.data.repository.PineScriptRepository
import com.example.domain.IndicatorEngine
import com.example.domain.pine.PineEvaluator
import com.example.model.AlertCondition
import com.example.model.AlertHistoryEntry
import com.example.model.AlertTriggerMode
import com.example.model.Candle
import com.example.model.ChartDrawing
import com.example.model.ChartPoint
import com.example.model.ChartSettings
import com.example.model.ChartType
import com.example.model.ComputedIndicator
import com.example.model.CrosshairMode
import com.example.model.CustomTimeframeUnit
import com.example.model.DrawingTool
import com.example.model.FeedState
import com.example.model.IndicatorConfig
import com.example.model.IndicatorType
import com.example.model.LayoutPreset
import com.example.model.MarketInstrument
import com.example.model.PineDraft
import com.example.model.PineExecutionResult
import com.example.model.PinePreviewState
import com.example.model.PineScriptRecord
import com.example.model.PriceAlert
import com.example.model.ProductType
import com.example.model.ReplayState
import com.example.model.TimeframeSpec
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.UUID

data class ChartPaneUiState(
    val index: Int = 0,
    val instrument: MarketInstrument = ExchangeCatalogData.defaultInstruments.first(),
    val timeframe: TimeframeSpec = TimeframeSpec.fromId("4h"),
    val candles: List<Candle> = emptyList(),
    val visibleCandles: List<Candle> = emptyList(),
    val overlays: List<ComputedIndicator> = emptyList(),
    val oscillators: List<ComputedIndicator> = emptyList(),
    val drawings: List<ChartDrawing> = emptyList(),
    val alerts: List<PriceAlert> = emptyList(),
    val isSimulated: Boolean = false,
    val isUnavailable: Boolean = false,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMoreHistory: Boolean = true,
    val statusNote: String? = null
)

data class ChartsUiState(
    val panes: List<ChartPaneUiState> = listOf(ChartPaneUiState()),
    val activePaneIndex: Int = 0,
    val chartType: ChartType = ChartType.CANDLES,
    val settings: ChartSettings = ChartSettings(),
    val customTimeframes: List<TimeframeSpec> = emptyList(),
    val pinnedTimeframes: List<TimeframeSpec> = TimeframeSpec.DEFAULT_PINNED.map { TimeframeSpec.fromId(it) },
    val favoriteTools: List<DrawingTool> = emptyList(),
    val indicators: List<IndicatorConfig> = emptyList(),
    val indicatorDefaults: Map<IndicatorType, IndicatorConfig> = emptyMap(),
    val drawingToolDefaults: Map<DrawingTool, ChartDrawing> = emptyMap(),
    val activeTool: DrawingTool = DrawingTool.CROSSHAIR,
    val allAlerts: List<PriceAlert> = emptyList(),
    val alertHistory: List<AlertHistoryEntry> = emptyList(),
    val replay: ReplayState = ReplayState(),
    val hoveredBarIndex: Int? = null,
    val savedScripts: List<PineScriptRecord> = emptyList(),
    val pineDraft: PineDraft = PineDraft(),
    val pinePreview: PinePreviewState? = null
) {
    val activePane: ChartPaneUiState
        get() = panes.getOrElse(activePaneIndex) { panes.first() }

    val primaryInstrument: MarketInstrument
        get() = activePane.instrument

    val timeframe: TimeframeSpec
        get() = activePane.timeframe

    val candles: List<Candle>
        get() = activePane.candles

    val visibleCandles: List<Candle>
        get() = activePane.visibleCandles

    val isSimulated: Boolean
        get() = activePane.isSimulated

    val isUnavailable: Boolean
        get() = activePane.isUnavailable

    val loadingCandles: Boolean
        get() = activePane.loading

    val statusNote: String?
        get() = activePane.statusNote

    val overlays: List<ComputedIndicator>
        get() = activePane.overlays

    val oscillators: List<ComputedIndicator>
        get() = activePane.oscillators

    val drawings: List<ChartDrawing>
        get() = activePane.drawings

    val alertsForSymbol: List<PriceAlert>
        get() = activePane.alerts

    val inspectedCandle: Candle?
        get() {
            val vis = visibleCandles
            if (vis.isEmpty()) return null
            val idx = hoveredBarIndex
            return if (idx != null && idx in vis.indices) vis[idx] else vis.last()
        }
}

private data class PaneCandleData(
    val candles: List<Candle> = emptyList(),
    val isSimulated: Boolean = false,
    val isUnavailable: Boolean = false,
    val sourceLabel: String? = null,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMoreHistory: Boolean = true,
    val note: String? = null
)

private data class IndicatorCacheKey(
    val firstT: Long,
    val lastT: Long,
    val lastC: Double,
    val size: Int,
    val indicators: List<IndicatorConfig>,
    val scriptsSignature: Int,
    val previewSignature: Int
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChartsViewModel(
    private val marketRepo: MarketRepository,
    private val alertsDrawingsRepo: AlertsAndDrawingsRepository,
    private val settingsStore: SettingsDataStore,
    private val pineRepo: PineScriptRepository? = null
) : ViewModel() {

    private val _paneCandles = MutableStateFlow<Map<Int, PaneCandleData>>(emptyMap())
    private val _activePaneIndex = MutableStateFlow(0)
    private val _activeTool = MutableStateFlow(DrawingTool.CROSSHAIR)
    private val _replay = MutableStateFlow(ReplayState())
    private val _hoveredBar = MutableStateFlow<Int?>(null)
    private val _pinePreview = MutableStateFlow<PinePreviewState?>(null)
    private val _pineDraftFallback = MutableStateFlow(PineDraft())
    private val _pineScriptsFallback = MutableStateFlow<List<PineScriptRecord>>(emptyList())

    private var replayJob: Job? = null
    private var pollJob: Job? = null
    private var historyLoadGeneration = 0L
    private var lastSignature: PaneLoadSignature? = null
    private val paneSignatures = ConcurrentHashMap<Int, String>()
    private val indicatorCache = ConcurrentHashMap<Int, Pair<IndicatorCacheKey, List<ComputedIndicator>>>()
    private val _savedViewports = MutableStateFlow<Map<String, SavedChartViewport>>(emptyMap())
    val savedViewports: StateFlow<Map<String, SavedChartViewport>> = _savedViewports

    val feeds: StateFlow<Map<String, FeedState>> = marketRepo.feeds
    val allInstruments: StateFlow<Map<String, MarketInstrument>> = marketRepo.instruments

    private val activeKeyFlow = combine(
        settingsStore.preferences.map { it.paneInstrumentKeys }.distinctUntilChanged(),
        _activePaneIndex
    ) { keys, idx ->
        keys.getOrElse(idx) { keys.firstOrNull() ?: "binance:spot:BTCUSDT" }
    }.distinctUntilChanged()

    private val activeDrawingsFlow = activeKeyFlow.flatMapLatest { key ->
        alertsDrawingsRepo.observeDrawings(key)
    }

    private val interactiveBundle = combine(
        _activePaneIndex,
        _activeTool,
        _replay,
        _hoveredBar,
        activeDrawingsFlow
    ) { paneIdx, tool, rep, hov, drw ->
        InteractiveBundle(paneIdx, tool, rep, hov, drw)
    }

    private val pineBundleFlow = combine(
        pineRepo?.scripts ?: _pineScriptsFallback,
        pineRepo?.draft ?: _pineDraftFallback,
        _pinePreview
    ) { scripts, draft, preview ->
        Triple(scripts, draft, preview)
    }

    val uiState: StateFlow<ChartsUiState> = combine(
        settingsStore.preferences,
        marketRepo.instruments,
        _paneCandles,
        interactiveBundle,
        combine(
            combine(alertsDrawingsRepo.alerts, alertsDrawingsRepo.history) { a, h -> a to h },
            pineBundleFlow
        ) { alertPair, pineTriple -> alertPair to pineTriple }
    ) { prefs: WorkspacePreferences, instMap, paneMap, iBun, metaPair ->
        val paneCount = prefs.settings.layoutPreset.paneCount
        val clampedActive = iBun.activePaneIdx.coerceIn(0, paneCount - 1)
        val (allAlerts, history) = metaPair.first
        val (savedScripts, pineDraft, pinePreview) = metaPair.second
        val scriptMap = savedScripts.associateBy { it.id }

        val panes = (0 until paneCount).map { idx ->
            val key = prefs.paneInstrumentKeys.getOrElse(idx) { prefs.activeInstrumentKey }
            val fallbackIdx = idx.coerceAtMost(ExchangeCatalogData.defaultInstruments.lastIndex)
            val inst = instMap[key] ?: marketRepo.getInstrument(key) ?: ExchangeCatalogData.defaultInstruments[fallbackIdx]
            val tfId = if (prefs.settings.syncTimeframe) {
                prefs.timeframe.id
            } else {
                prefs.paneTimeframeIds.getOrElse(idx) { prefs.timeframe.id }
            }
            val tf = TimeframeSpec.fromId(tfId)
            val data = paneMap[idx] ?: PaneCandleData(loading = true)
            val isAct = idx == clampedActive
            val visCandles = if (isAct && iBun.replay.active && iBun.replay.visibleCount in 1..data.candles.size) {
                data.candles.subList(0, iBun.replay.visibleCount)
            } else {
                data.candles
            }
            val targetInds = if (isAct || paneCount <= 2) {
                prefs.indicators
            } else {
                prefs.indicators.filter { it.isOverlay }
            }
            val previewForPane = if (isAct) pinePreview else null
            val computed = computeMemoizedIndicators(idx, visCandles, targetInds, scriptMap, previewForPane)
            val overlays = computed.filter { it.config.isOverlay }
            val oscillators = if (isAct) computed.filter { !it.config.isOverlay } else emptyList()
            val symAlerts = allAlerts.filter { it.instrumentKey == inst.key }
            val paneDrawings = if (isAct) iBun.drawings else emptyList()

            ChartPaneUiState(
                index = idx,
                instrument = inst,
                timeframe = tf,
                candles = data.candles,
                visibleCandles = visCandles,
                overlays = overlays,
                oscillators = oscillators,
                drawings = paneDrawings,
                alerts = symAlerts,
                isSimulated = data.isSimulated,
                isUnavailable = data.isUnavailable,
                loading = data.loading,
                loadingMore = data.loadingMore,
                hasMoreHistory = data.hasMoreHistory,
                statusNote = data.note
            )
        }

        val pinnedSpecs = prefs.pinnedTimeframes
            .map { TimeframeSpec.fromId(it) }
            .distinctBy { it.id.lowercase() }
            .sortedWith(compareBy<TimeframeSpec> { it.ms }.thenBy { it.label })
        val customSpecs = prefs.customTimeframes
            .distinctBy { it.id.lowercase() }
            .sortedWith(compareBy<TimeframeSpec> { it.ms }.thenBy { it.label })
        val favTools = prefs.favoriteTools.map { DrawingTool.fromId(it) }.distinct()

        ChartsUiState(
            panes = panes,
            activePaneIndex = clampedActive,
            chartType = prefs.chartType,
            settings = prefs.settings,
            customTimeframes = customSpecs,
            pinnedTimeframes = pinnedSpecs,
            favoriteTools = favTools,
            indicators = prefs.indicators,
            indicatorDefaults = prefs.indicatorDefaults,
            drawingToolDefaults = prefs.drawingToolDefaults,
            activeTool = iBun.tool,
            allAlerts = allAlerts,
            alertHistory = history,
            replay = iBun.replay,
            hoveredBarIndex = iBun.hoveredBar,
            savedScripts = savedScripts,
            pineDraft = pineDraft,
            pinePreview = pinePreview
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ChartsUiState())

    init {
        viewModelScope.launch {
            val loaded = settingsStore.getChartViewportsOnce()
            if (loaded.isNotEmpty()) {
                _savedViewports.update { cur -> loaded + cur }
            }
        }
        viewModelScope.launch {
            settingsStore.preferences
                .map { prefs ->
                    PaneLoadSignature(
                        paneCount = prefs.settings.layoutPreset.paneCount,
                        keys = prefs.paneInstrumentKeys.take(prefs.settings.layoutPreset.paneCount),
                        tfs = if (prefs.settings.syncTimeframe) {
                            List(prefs.settings.layoutPreset.paneCount) { prefs.timeframe.id }
                        } else {
                            prefs.paneTimeframeIds.take(prefs.settings.layoutPreset.paneCount)
                        }
                    )
                }
                .distinctUntilChanged()
                .collect { sig ->
                    lastSignature = sig
                    loadAllPanes(sig)
                    startLiveCandlePolling(sig)
                }
        }
    }

    fun saveChartViewport(chartKey: String, viewport: SavedChartViewport) {
        if (chartKey.isBlank()) return
        _savedViewports.update { it + (chartKey to viewport) }
        viewModelScope.launch {
            settingsStore.saveChartViewport(chartKey, viewport)
        }
    }

    fun reloadChart() {
        val cur = uiState.value
        val sig = lastSignature ?: PaneLoadSignature(
            paneCount = cur.panes.size,
            keys = cur.panes.map { it.instrument.key },
            tfs = cur.panes.map { it.timeframe.id }
        )
        val feedIds = sig.keys.mapNotNull { marketRepo.getInstrument(it)?.feedId }.distinct()
        if (feedIds.isNotEmpty()) {
            marketRepo.refreshFeeds(feedIds)
        }
        indicatorCache.clear()
        viewModelScope.launch {
            loadAllPanes(sig)
            startLiveCandlePolling(sig)
        }
    }

    private fun computeMemoizedIndicators(
        paneIdx: Int,
        candles: List<Candle>,
        indicators: List<IndicatorConfig>,
        scriptMap: Map<String, PineScriptRecord>,
        preview: PinePreviewState?
    ): List<ComputedIndicator> {
        val hasPreview = preview != null && preview.visible
        if ((indicators.isEmpty() && !hasPreview) || candles.isEmpty()) return emptyList()
        val first = candles.first()
        val last = candles.last()
        val scriptsSig = indicators.fold(0) { acc, ind ->
            val rec = ind.customScriptId?.let { scriptMap[it] }
            31 * acc + (rec?.updatedAtMs?.hashCode() ?: 0)
        }
        val previewSig = if (hasPreview) (preview!!.revision * 31 + preview.code.hashCode()) else 0
        val key = IndicatorCacheKey(
            firstT = first.t,
            lastT = last.t,
            lastC = last.c,
            size = candles.size,
            indicators = indicators,
            scriptsSignature = scriptsSig,
            previewSignature = previewSig
        )
        val cached = indicatorCache[paneIdx]
        if (cached != null && cached.first == key) {
            return cached.second
        }
        val computed = ArrayList<ComputedIndicator>(indicators.size + if (hasPreview) 1 else 0)
        for (cfg in indicators) {
            if (cfg.type == IndicatorType.CUSTOM_SCRIPT) {
                val rec = cfg.customScriptId?.let { scriptMap[it] }
                if (rec != null) {
                    val res = PineEvaluator.execute(
                        source = rec.code,
                        candles = candles,
                        inputOverrides = cfg.customScriptInputOverrides,
                        fallbackName = rec.name
                    )
                    val effectiveCfg = cfg.copy(
                        customScriptName = cfg.customScriptName ?: rec.name,
                        customScriptOverlay = res.overlay
                    )
                    computed.add(IndicatorEngine.fromPineResult(effectiveCfg, res))
                } else {
                    computed.add(ComputedIndicator(cfg, emptyList()))
                }
            } else {
                computed.add(IndicatorEngine.compute(candles, cfg))
            }
        }
        if (hasPreview && preview != null) {
            val res = PineEvaluator.execute(
                source = preview.code,
                candles = candles,
                inputOverrides = emptyMap(),
                fallbackName = preview.name
            )
            val prevCfg = IndicatorConfig(
                id = "__pine_preview__",
                type = IndicatorType.CUSTOM_SCRIPT,
                visible = preview.visible,
                customScriptId = preview.scriptId,
                customScriptName = "Preview: ${preview.name}",
                customScriptOverlay = res.overlay
            )
            computed.add(IndicatorEngine.fromPineResult(prevCfg, res))
        }
        indicatorCache[paneIdx] = key to computed
        return computed
    }

    private suspend fun loadAllPanes(sig: PaneLoadSignature) {
        _replay.value = ReplayState()
        replayJob?.cancel()
        val gen = ++historyLoadGeneration
        for (i in 0 until sig.paneCount) {
            val k = sig.keys.getOrElse(i) { "binance:spot:BTCUSDT" }
            val tf = sig.tfs.getOrElse(i) { "4h" }
            paneSignatures[i] = "$k|$tf"
        }
        _paneCandles.update { cur ->
            val next = cur.toMutableMap()
            for (i in 0 until sig.paneCount) {
                next[i] = (next[i] ?: PaneCandleData()).copy(
                    loading = true,
                    loadingMore = false,
                    hasMoreHistory = true
                )
            }
            next
        }

        val results = coroutineScope {
            (0 until sig.paneCount).map { idx ->
                async {
                    val key = sig.keys.getOrElse(idx) { "binance:spot:BTCUSDT" }
                    val tf = TimeframeSpec.fromId(sig.tfs.getOrElse(idx) { "4h" })
                    val fallbackIdx = idx.coerceAtMost(ExchangeCatalogData.defaultInstruments.lastIndex)
                    val inst = marketRepo.getInstrument(key) ?: ExchangeCatalogData.defaultInstruments[fallbackIdx]
                    val limit = if (sig.paneCount == 1) 1500 else 600
                    val res = marketRepo.fetchCandles(inst, tf, limit)
                    res.candles.lastOrNull()?.let { last ->
                        alertsDrawingsRepo.evaluateTick(inst.key, last.c)
                        if ((inst.product == ProductType.DOMINANCE || inst.product == ProductType.MARKET_CAP) && !res.isSimulated && !res.isUnavailable) {
                            marketRepo.updateLivePrice(inst.key, last.c, last.t)
                        }
                    }
                    idx to PaneCandleData(
                        candles = res.candles,
                        isSimulated = res.isSimulated,
                        isUnavailable = res.isUnavailable,
                        sourceLabel = res.sourceLabel,
                        loading = false,
                        loadingMore = false,
                        hasMoreHistory = !res.isUnavailable && res.candles.size >= 40,
                        note = res.note
                    )
                }
            }.awaitAll()
        }

        if (gen != historyLoadGeneration) return
        _paneCandles.update { cur ->
            val next = cur.toMutableMap()
            results.forEach { (idx, data) -> next[idx] = data }
            next
        }
    }

    fun loadOlderHistory(paneIndex: Int) {
        val currentMap = _paneCandles.value
        val cur = currentMap[paneIndex] ?: return
        if (cur.loading || cur.loadingMore || !cur.hasMoreHistory || _replay.value.active) return
        if (cur.candles.size >= 10_000) {
            _paneCandles.update { m ->
                val p = m[paneIndex] ?: return@update m
                m + (paneIndex to p.copy(hasMoreHistory = false, loadingMore = false))
            }
            return
        }
        val earliest = cur.candles.firstOrNull() ?: return
        val paneState = uiState.value.panes.getOrNull(paneIndex) ?: return
        val inst = paneState.instrument
        val tf = paneState.timeframe
        val capturedGen = historyLoadGeneration
        val capturedSig = paneSignatures[paneIndex] ?: "${inst.key}|${tf.id}"

        _paneCandles.update { m ->
            val p = m[paneIndex] ?: return@update m
            m + (paneIndex to p.copy(loadingMore = true))
        }

        viewModelScope.launch {
            val res = marketRepo.fetchCandles(
                instrument = inst,
                timeframe = tf,
                limit = 1000,
                endTimeMs = earliest.t,
                anchorPrice = earliest.o
            )
            if (capturedGen != historyLoadGeneration || paneSignatures[paneIndex] != capturedSig) {
                return@launch
            }
            var addedCount = 0
            _paneCandles.update { m ->
                val latestPane = m[paneIndex] ?: return@update m
                val currentEarliestT = latestPane.candles.firstOrNull()?.t ?: earliest.t
                val older = res.candles.filter { it.t < currentEarliestT }
                if (older.isEmpty()) {
                    m + (paneIndex to latestPane.copy(loadingMore = false, hasMoreHistory = false))
                } else {
                    val combined = (older + latestPane.candles)
                        .distinctBy { it.t }
                        .sortedBy { it.t }
                    addedCount = (combined.size - latestPane.candles.size).coerceAtLeast(0)
                    m + (paneIndex to latestPane.copy(
                        candles = combined,
                        loadingMore = false,
                        hasMoreHistory = addedCount > 0 && combined.size < 10_000
                    ))
                }
            }
            if (addedCount > 0 && paneIndex == _activePaneIndex.value) {
                _hoveredBar.update { idx -> idx?.plus(addedCount) }
                _replay.update { rep ->
                    if (rep.selecting) {
                        val total = _paneCandles.value[paneIndex]?.candles?.size ?: rep.totalCount
                        rep.copy(
                            previewBarIndex = (rep.previewBarIndex + addedCount).coerceIn(10, (total - 1).coerceAtLeast(10)),
                            totalCount = total
                        )
                    } else rep
                }
            }
        }
    }

    private fun startLiveCandlePolling(sig: PaneLoadSignature) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            var pollCycle = 0
            while (isActive) {
                delay(12_000L)
                pollCycle++
                if (_replay.value.active) continue
                for (idx in 0 until sig.paneCount) {
                    val key = sig.keys.getOrElse(idx) { continue }
                    val tf = TimeframeSpec.fromId(sig.tfs.getOrElse(idx) { "4h" })
                    val inst = marketRepo.getInstrument(key) ?: continue
                    if (inst.product == ProductType.DOMINANCE || inst.product == ProductType.MARKET_CAP) {
                        // Poll dominance and market-cap indices at a respectful 60s cadence and keep live updates on the same source index
                        if (pollCycle % 5 != 0) continue
                        val existing = _paneCandles.value[idx]
                        if (existing == null || existing.candles.isEmpty() || existing.isUnavailable) {
                            val retryLimit = if (sig.paneCount == 1) 1500 else 600
                            val res = marketRepo.fetchCandles(inst, tf, limit = retryLimit)
                            if (!res.isSimulated && !res.isUnavailable && res.candles.isNotEmpty()) {
                                val last = res.candles.last()
                                _paneCandles.update { cur ->
                                    cur + (idx to PaneCandleData(
                                        candles = res.candles,
                                        isSimulated = false,
                                        isUnavailable = false,
                                        sourceLabel = res.sourceLabel,
                                        loading = false,
                                        loadingMore = false,
                                        hasMoreHistory = res.candles.size >= 40,
                                        note = res.note
                                    ))
                                }
                                marketRepo.updateLivePrice(inst.key, last.c, last.t)
                                alertsDrawingsRepo.evaluateTick(inst.key, last.c)
                            }
                        } else {
                            val live = if (inst.product == ProductType.MARKET_CAP) {
                                marketRepo.fetchLatestMarketCapPoint(inst)
                            } else {
                                marketRepo.fetchLatestDominancePoint(inst)
                            }
                            if (live != null && live.source.equals(existing.sourceLabel, ignoreCase = true)) {
                                _paneCandles.update { cur ->
                                    val currentPane = cur[idx] ?: return@update cur
                                    if (currentPane.candles.isEmpty()) return@update cur
                                    val list = currentPane.candles.toMutableList()
                                    val last = list.last()
                                    val bucketT = (live.timestampMs / tf.ms) * tf.ms
                                    if (bucketT == last.t) {
                                        list[list.lastIndex] = last.copy(
                                            h = maxOf(last.h, live.percent),
                                            l = minOf(last.l, live.percent),
                                            c = live.percent
                                        )
                                    } else if (bucketT > last.t) {
                                        list.add(
                                            Candle(
                                                t = bucketT,
                                                o = last.c,
                                                h = maxOf(last.c, live.percent),
                                                l = minOf(last.c, live.percent),
                                                c = live.percent,
                                                v = 0.0
                                            )
                                        )
                                    } else {
                                        return@update cur
                                    }
                                    cur + (idx to currentPane.copy(candles = list))
                                }
                                marketRepo.updateLivePrice(inst.key, live.percent, live.timestampMs)
                                alertsDrawingsRepo.evaluateTick(inst.key, live.percent)
                            }
                        }
                        continue
                    }
                    val res = marketRepo.fetchCandles(inst, tf, limit = 100)
                    if (!res.isSimulated && !res.isUnavailable && res.candles.isNotEmpty()) {
                        _paneCandles.update { cur ->
                            val existing = cur[idx]
                            val merged = if (existing == null || existing.candles.isEmpty()) {
                                res.candles
                            } else {
                                mergeRecentCandles(existing.candles, res.candles)
                            }
                            cur + (idx to PaneCandleData(
                                candles = merged,
                                isSimulated = false,
                                isUnavailable = false,
                                sourceLabel = res.sourceLabel,
                                loading = false,
                                loadingMore = existing?.loadingMore ?: false,
                                hasMoreHistory = existing?.hasMoreHistory ?: true,
                                note = res.note ?: existing?.note
                            ))
                        }
                        alertsDrawingsRepo.evaluateTick(inst.key, res.candles.last().c)
                    }
                }
            }
        }
    }

    private fun mergeRecentCandles(existing: List<Candle>, recent: List<Candle>): List<Candle> {
        if (existing.isEmpty()) return recent
        if (recent.isEmpty()) return existing
        val cutoff = recent.first().t
        val prefix = existing.filter { it.t < cutoff }
        val combined = (prefix + recent).distinctBy { it.t }.sortedBy { it.t }
        return if (combined.size > 10_000) combined.takeLast(10_000) else combined
    }

    fun setActivePane(index: Int) {
        val count = uiState.value.settings.layoutPreset.paneCount
        _activePaneIndex.value = index.coerceIn(0, count - 1)
        _hoveredBar.value = null
    }

    fun selectInstrument(instrument: MarketInstrument, paneIndex: Int = _activePaneIndex.value) {
        marketRepo.rememberInstrument(instrument)
        val syncAll = uiState.value.settings.syncSymbol
        viewModelScope.launch {
            settingsStore.setPaneInstrument(paneIndex, instrument.key, syncAll = syncAll)
        }
    }

    fun setTimeframe(spec: TimeframeSpec, paneIndex: Int = _activePaneIndex.value) {
        val syncAll = uiState.value.settings.syncTimeframe
        viewModelScope.launch {
            settingsStore.setTimeframe(spec, paneIndex = paneIndex, syncAll = syncAll)
        }
    }

    fun addCustomTimeframe(value: Int, unit: CustomTimeframeUnit) {
        val spec = TimeframeSpec.createCustom(value, unit)
        val existingCustom = uiState.value.customTimeframes
        val nextCustom = (existingCustom.filterNot { it.id.equals(spec.id, ignoreCase = true) } + spec)
            .sortedWith(compareBy<TimeframeSpec> { it.ms }.thenBy { it.label })
        val nextPinned = (uiState.value.pinnedTimeframes.map { it.id } + spec.id)
            .distinctBy { it.lowercase() }
            .sortedBy { TimeframeSpec.fromId(it).ms }
        viewModelScope.launch {
            if (spec.isCustom) settingsStore.saveCustomTimeframes(nextCustom)
            settingsStore.savePinnedTimeframes(nextPinned)
            settingsStore.setTimeframe(spec, _activePaneIndex.value, uiState.value.settings.syncTimeframe)
        }
    }

    fun removeCustomTimeframe(id: String) {
        val nextCustom = uiState.value.customTimeframes.filterNot { it.id.equals(id, ignoreCase = true) }
        val nextPinned = uiState.value.pinnedTimeframes.map { it.id }
            .filterNot { it.equals(id, ignoreCase = true) }
            .ifEmpty { TimeframeSpec.DEFAULT_PINNED }
            .sortedBy { TimeframeSpec.fromId(it).ms }
        viewModelScope.launch {
            settingsStore.saveCustomTimeframes(nextCustom)
            settingsStore.savePinnedTimeframes(nextPinned)
        }
    }

    fun togglePinTimeframe(id: String) {
        val cur = uiState.value.pinnedTimeframes.map { it.id }
        val next = (if (cur.any { it.equals(id, ignoreCase = true) }) {
            if (cur.size > 1) cur.filterNot { it.equals(id, ignoreCase = true) } else cur
        } else {
            cur + id
        }).distinctBy { it.lowercase() }.sortedBy { TimeframeSpec.fromId(it).ms }
        viewModelScope.launch { settingsStore.savePinnedTimeframes(next) }
    }

    fun setChartType(type: ChartType) {
        viewModelScope.launch { settingsStore.setChartType(type) }
    }

    fun updateSettings(settings: ChartSettings) {
        viewModelScope.launch { settingsStore.updateSettings(settings) }
    }

    fun setLayoutPreset(preset: LayoutPreset) {
        val current = uiState.value.settings
        if (_activePaneIndex.value >= preset.paneCount) {
            _activePaneIndex.value = preset.paneCount - 1
        }
        updateSettings(current.copy(layoutPreset = preset))
    }

    fun toggleMagnetMode() {
        val cur = uiState.value.settings
        updateSettings(cur.copy(magnetMode = !cur.magnetMode))
    }

    fun toggleStayInDrawingMode() {
        val cur = uiState.value.settings
        updateSettings(cur.copy(stayInDrawingMode = !cur.stayInDrawingMode))
    }

    fun setDrawingColor(colorHex: Long) {
        val cur = uiState.value.settings
        updateSettings(cur.copy(drawingColorHex = colorHex))
    }

    fun toggleFavoriteTool(tool: DrawingTool) {
        val cur = uiState.value.favoriteTools.map { it.id }
        val next = if (tool.id in cur) cur.filterNot { it == tool.id } else cur + tool.id
        viewModelScope.launch { settingsStore.saveFavoriteTools(next) }
    }

    fun toggleDrawingsLocked() {
        val cur = uiState.value.settings
        updateSettings(cur.copy(drawingsLocked = !cur.drawingsLocked))
    }

    fun toggleDrawingsHidden() {
        val cur = uiState.value.settings
        updateSettings(cur.copy(drawingsHidden = !cur.drawingsHidden))
    }

    fun toggleLeftRail() {
        val cur = uiState.value.settings
        updateSettings(cur.copy(showLeftRail = !cur.showLeftRail))
    }

    fun toggleAutoScale() {
        val cur = uiState.value.settings
        updateSettings(cur.copy(autoScale = !cur.autoScale))
    }

    fun toggleLogScale() {
        val cur = uiState.value.settings
        updateSettings(cur.copy(logScale = !cur.logScale))
    }

    fun setHoveredBarIndex(idx: Int?) {
        _hoveredBar.value = idx
    }

    fun addIndicator(type: IndicatorType) {
        val list = uiState.value.indicators
        val savedDefault = uiState.value.indicatorDefaults[type]
        val cfg = savedDefault?.copy(
            id = "ind_${UUID.randomUUID().toString().take(6)}",
            visible = true
        ) ?: IndicatorConfig(
            id = "ind_${UUID.randomUUID().toString().take(6)}",
            type = type
        )
        viewModelScope.launch { settingsStore.setIndicators(list + cfg) }
    }

    fun saveIndicatorAsDefault(config: IndicatorConfig) {
        val normalized = normalizeIndicatorConfig(config)
        viewModelScope.launch { settingsStore.saveIndicatorDefault(normalized) }
    }

    fun toggleIndicatorVisibility(id: String) {
        val next = uiState.value.indicators.map {
            if (it.id == id) it.copy(visible = !it.visible) else it
        }
        viewModelScope.launch { settingsStore.setIndicators(next) }
    }

    fun updateIndicatorPeriod(id: String, period: Int) {
        val next = uiState.value.indicators.map {
            if (it.id == id) it.copy(period = period.coerceIn(1, 300)) else it
        }
        viewModelScope.launch { settingsStore.setIndicators(next) }
    }

    private fun normalizeIndicatorConfig(updated: IndicatorConfig): IndicatorConfig {
        val normalizedMs = updated.marketStructure.copy(
            internalSwingLength = updated.marketStructure.internalSwingLength.coerceIn(2, 30),
            externalSwingLength = updated.marketStructure.externalSwingLength.coerceIn(6, 60)
        )
        return updated.copy(
            period = if (updated.type == IndicatorType.MARKET_STRUCTURE) normalizedMs.internalSwingLength
            else if (updated.type.defaultPeriod > 0) updated.period.coerceIn(1, 500) else 0,
            period2 = if (updated.type == IndicatorType.MARKET_STRUCTURE) normalizedMs.externalSwingLength
            else if (updated.type.defaultPeriod2 > 0) updated.period2.coerceIn(1, 500) else 0,
            period3 = if (updated.type.defaultPeriod3 > 0) updated.period3.coerceIn(1, 500) else 0,
            period4 = if (updated.type.defaultPeriod4 > 0) updated.period4.coerceIn(1, 100) else 0,
            mult = updated.mult.coerceIn(0.001, 50.0),
            mult2 = updated.mult2.coerceIn(0.0, 1.0),
            crossoverPeriod = updated.crossoverPeriod.coerceIn(1, 500),
            upperLevel = updated.upperLevel.coerceIn(-1000.0, 1000.0),
            midLevel = updated.midLevel.coerceIn(-1000.0, 1000.0),
            lowerLevel = updated.lowerLevel.coerceIn(-1000.0, 1000.0),
            paneHeightRatio = updated.paneHeightRatio.coerceIn(0.08f, 0.72f),
            paneBgAlpha = updated.paneBgAlpha.coerceIn(0f, 0.9f),
            paneDividerWidthDp = updated.paneDividerWidthDp.coerceIn(0.1f, 4f),
            marketStructure = normalizedMs
        )
    }

    fun updateIndicator(updated: IndicatorConfig) {
        val clamped = normalizeIndicatorConfig(updated)
        val next = uiState.value.indicators.map {
            if (it.id == clamped.id) clamped else it
        }
        viewModelScope.launch { settingsStore.setIndicators(next) }
    }

    fun moveIndicatorPane(id: String, direction: Int) {
        val list = uiState.value.indicators.toMutableList()
        val oscIndices = list.indices.filter { !list[it].isOverlay && list[it].visible }
        val posInOsc = oscIndices.indexOfFirst { list[it].id == id }
        if (posInOsc < 0) return
        val targetPosInOsc = (posInOsc + direction).coerceIn(0, oscIndices.lastIndex)
        if (targetPosInOsc == posInOsc) return
        val idxA = oscIndices[posInOsc]
        val idxB = oscIndices[targetPosInOsc]
        val tmp = list[idxA]
        list[idxA] = list[idxB]
        list[idxB] = tmp
        viewModelScope.launch { settingsStore.setIndicators(list) }
    }

    fun resetIndicatorPane(id: String) {
        val next = uiState.value.indicators.map {
            if (it.id == id) {
                it.copy(
                    paneHeightRatio = 0.22f,
                    paneBgColorHex = 0L,
                    paneBgAlpha = 0.34f,
                    paneDividerColorHex = 0L,
                    paneDividerWidthDp = 0.1f,
                    paneShowGrid = true,
                    paneShowLevels = true,
                    paneAutoScale = true,
                    paneMinValue = null,
                    paneMaxValue = null
                )
            } else it
        }
        viewModelScope.launch { settingsStore.setIndicators(next) }
    }

    fun removeIndicator(id: String) {
        val next = uiState.value.indicators.filterNot { it.id == id }
        viewModelScope.launch { settingsStore.setIndicators(next) }
    }

    // --- Pine Script Actions ---

    fun addCustomScriptIndicator(record: PineScriptRecord) {
        val existing = uiState.value.indicators.firstOrNull {
            it.type == IndicatorType.CUSTOM_SCRIPT && it.customScriptId == record.id
        }
        if (existing != null) {
            val next = uiState.value.indicators.map {
                if (it.id == existing.id) {
                    it.copy(
                        visible = true,
                        customScriptName = record.name,
                        customScriptOverlay = record.overlay
                    )
                } else it
            }
            viewModelScope.launch { settingsStore.setIndicators(next) }
            return
        }
        val cfg = IndicatorConfig(
            id = "ind_ps_${UUID.randomUUID().toString().take(6)}",
            type = IndicatorType.CUSTOM_SCRIPT,
            visible = true,
            customScriptId = record.id,
            customScriptName = record.name,
            customScriptOverlay = record.overlay
        )
        viewModelScope.launch { settingsStore.setIndicators(uiState.value.indicators + cfg) }
    }

    fun previewPineScript(code: String, name: String, scriptId: String?): PineExecutionResult {
        val candles = uiState.value.visibleCandles
        val result = PineEvaluator.execute(
            source = code,
            candles = candles,
            inputOverrides = emptyMap(),
            fallbackName = name.ifBlank { "Untitled Script" }
        )
        val nextRev = (_pinePreview.value?.revision ?: 0) + 1
        _pinePreview.value = PinePreviewState(
            scriptId = scriptId,
            name = name.ifBlank { result.title.ifBlank { "Untitled Script" } },
            code = code,
            visible = result.isSuccess,
            revision = nextRev,
            lastResult = result
        )
        indicatorCache.clear()
        return result
    }

    fun clearPinePreview() {
        _pinePreview.value = null
        indicatorCache.clear()
    }

    fun savePineScript(
        scriptId: String?,
        name: String,
        code: String,
        onSaved: (PineScriptRecord) -> Unit = {}
    ) {
        val repo = pineRepo ?: return
        val (_, overlay, isStrategy) = PineEvaluator.inspectMetadata(code, name)
        viewModelScope.launch {
            val saved = repo.saveScript(
                id = scriptId,
                name = name,
                code = code,
                overlay = overlay,
                isStrategy = isStrategy
            )
            // Keep any active indicator linked to this script in sync
            val updatedIndicators = uiState.value.indicators.map { cfg ->
                if (cfg.type == IndicatorType.CUSTOM_SCRIPT && cfg.customScriptId == saved.id) {
                    cfg.copy(
                        customScriptName = saved.name,
                        customScriptOverlay = saved.overlay
                    )
                } else cfg
            }
            if (updatedIndicators != uiState.value.indicators) {
                settingsStore.setIndicators(updatedIndicators)
            }
            indicatorCache.clear()
            onSaved(saved)
        }
    }

    fun autoSavePineDraft(scriptId: String?, name: String, code: String) {
        val repo = pineRepo ?: return
        viewModelScope.launch { repo.saveDraft(scriptId, name, code) }
    }

    fun duplicatePineScript(source: PineScriptRecord) {
        val repo = pineRepo ?: return
        viewModelScope.launch { repo.duplicateScript(source) }
    }

    fun renamePineScript(id: String, newName: String) {
        val repo = pineRepo ?: return
        viewModelScope.launch {
            val renamed = repo.renameScript(id, newName) ?: return@launch
            val next = uiState.value.indicators.map { cfg ->
                if (cfg.type == IndicatorType.CUSTOM_SCRIPT && cfg.customScriptId == id) {
                    cfg.copy(customScriptName = renamed.name)
                } else cfg
            }
            if (next != uiState.value.indicators) settingsStore.setIndicators(next)
        }
    }

    fun deletePineScript(id: String) {
        val repo = pineRepo ?: return
        viewModelScope.launch {
            repo.deleteScript(id)
            val next = uiState.value.indicators.filterNot {
                it.type == IndicatorType.CUSTOM_SCRIPT && it.customScriptId == id
            }
            if (next.size != uiState.value.indicators.size) {
                settingsStore.setIndicators(next)
            }
            if (_pinePreview.value?.scriptId == id) {
                _pinePreview.value = null
            }
            indicatorCache.clear()
        }
    }

    fun setDrawingTool(tool: DrawingTool) {
        _activeTool.value = tool
        val cur = uiState.value.settings
        if (tool == DrawingTool.DOT_CURSOR && cur.crosshairMode != CrosshairMode.DOT) {
            updateSettings(cur.copy(crosshairMode = CrosshairMode.DOT))
        } else if (tool == DrawingTool.CROSSHAIR && cur.crosshairMode == CrosshairMode.DOT) {
            updateSettings(cur.copy(crosshairMode = CrosshairMode.FULL))
        }
    }

    fun addDrawing(tool: DrawingTool, points: List<ChartPoint>, paneIndex: Int = _activePaneIndex.value) {
        if (uiState.value.settings.drawingsLocked) {
            _activeTool.value = DrawingTool.CROSSHAIR
            return
        }
        val key = uiState.value.panes.getOrElse(paneIndex) { uiState.value.activePane }.instrument.key
        val tpl = uiState.value.drawingToolDefaults[tool]
        val chosenColor = uiState.value.settings.drawingColorHex
        val defaultColor = when (tool) {
            DrawingTool.FIB_RET, DrawingTool.FIB_EXT -> 0xFFF5A524L
            DrawingTool.LONG_POS, DrawingTool.ARROW_UP -> 0xFF089981L
            DrawingTool.SHORT_POS, DrawingTool.ARROW_DOWN -> 0xFFF23645L
            DrawingTool.HIGHLIGHTER -> 0xFFF5A524L
            else -> chosenColor
        }
        val finalPoints = if ((tool == DrawingTool.LONG_POS || tool == DrawingTool.SHORT_POS) && points.size == 2) {
            val isLong = tool == DrawingTool.LONG_POS
            val entryPrice = points[0].price.coerceAtLeast(1e-8)
            val minDelta = (entryPrice * 0.001).coerceAtLeast(1e-8)
            val rawReward = kotlin.math.abs(points[1].price - entryPrice).coerceAtLeast(entryPrice * 0.004)
            val targetPrice = if (isLong) entryPrice + rawReward else (entryPrice - rawReward).coerceAtLeast(1e-8)
            val rr = (tpl?.positionConfig?.defaultRiskReward ?: 2.0).coerceIn(0.2, 20.0)
            val risk = (rawReward / rr).coerceAtLeast(minDelta)
            val stopPrice = if (isLong) (entryPrice - risk).coerceAtLeast(1e-8) else entryPrice + risk
            val leftBar = kotlin.math.min(points[0].barIndex, points[1].barIndex)
            val rawRightBar = kotlin.math.max(points[0].barIndex, points[1].barIndex)
            val rightBar = if (rawRightBar - leftBar < 2f) leftBar + 10f else rawRightBar
            listOf(
                ChartPoint(leftBar, entryPrice, points[0].timeMs),
                ChartPoint(rightBar, targetPrice, points[1].timeMs),
                ChartPoint(rightBar, stopPrice, points[1].timeMs)
            )
        } else {
            points
        }
        val drawing = ChartDrawing(
            id = "drw_${UUID.randomUUID().toString().take(8)}",
            instrumentKey = key,
            tool = tool,
            points = finalPoints,
            colorHex = tpl?.colorHex ?: defaultColor,
            strokeWidth = tpl?.strokeWidth ?: 2f,
            lineStyle = tpl?.lineStyle ?: com.example.model.DrawingLineStyle.SOLID,
            fillAlpha = tpl?.fillAlpha ?: 0.14f,
            showLabels = tpl?.showLabels ?: true,
            extendLeft = tpl?.extendLeft ?: false,
            extendRight = tpl?.extendRight ?: false,
            fibConfig = tpl?.fibConfig,
            positionConfig = tpl?.positionConfig
        )
        viewModelScope.launch { alertsDrawingsRepo.saveDrawing(drawing) }
        if (!uiState.value.settings.stayInDrawingMode && !tool.isFreehand) {
            _activeTool.value = DrawingTool.CROSSHAIR
        }
    }

    fun saveDrawingAsDefault(drawing: ChartDrawing) {
        viewModelScope.launch { settingsStore.saveDrawingToolDefault(drawing) }
    }

    fun updateDrawing(drawing: ChartDrawing) {
        viewModelScope.launch { alertsDrawingsRepo.saveDrawing(drawing) }
    }

    fun deleteDrawing(id: String) {
        viewModelScope.launch { alertsDrawingsRepo.deleteDrawing(id) }
    }

    fun clearDrawings() {
        val key = uiState.value.primaryInstrument.key
        viewModelScope.launch { alertsDrawingsRepo.clearDrawings(key) }
    }

    // Price Alerts
    fun createAlert(
        condition: AlertCondition,
        price: Double,
        triggerMode: AlertTriggerMode,
        message: String
    ) {
        val inst = uiState.value.primaryInstrument
        val currentPrice = uiState.value.candles.lastOrNull()?.c ?: inst.price
        val dec = inst.decimals ?: ExchangeCatalogData.inferDecimals(price)
        viewModelScope.launch {
            alertsDrawingsRepo.createAlert(
                instrumentKey = inst.key,
                symbolLabel = inst.symbol,
                condition = condition,
                price = price,
                triggerMode = triggerMode,
                message = message,
                decimals = dec,
                currentPrice = currentPrice
            )
        }
    }

    fun updateAlert(alert: PriceAlert) {
        viewModelScope.launch { alertsDrawingsRepo.updateAlert(alert) }
    }

    fun moveAlertPrice(alert: PriceAlert, newPrice: Double) {
        viewModelScope.launch { alertsDrawingsRepo.moveAlertPrice(alert, newPrice) }
    }

    fun toggleAlertActive(alert: PriceAlert) {
        viewModelScope.launch { alertsDrawingsRepo.toggleAlertActive(alert) }
    }

    fun deleteAlert(id: String) {
        viewModelScope.launch { alertsDrawingsRepo.deleteAlert(id) }
    }

    fun clearAlertHistory() {
        viewModelScope.launch { alertsDrawingsRepo.clearHistory() }
    }

    // Bar Replay
    fun beginReplayLineSelection() {
        val total = uiState.value.candles.size
        if (total < 10) return
        replayJob?.cancel()
        val cur = _replay.value
        val initialIdx = if (cur.active && cur.visibleCount in 10 until total) {
            cur.visibleCount
        } else {
            (total * 0.65f).toInt().coerceIn(10, total - 1)
        }
        _replay.value = ReplayState(
            active = false,
            playing = false,
            visibleCount = 0,
            totalCount = total,
            speed = cur.speed,
            selecting = true,
            previewBarIndex = initialIdx
        )
    }

    fun updateReplayPreviewBar(barIndex: Int) {
        val cur = _replay.value
        if (!cur.selecting) return
        val total = uiState.value.candles.size.takeIf { it > 10 } ?: cur.totalCount
        if (total <= 10) return
        val clamped = barIndex.coerceIn(10, total - 1)
        if (clamped != cur.previewBarIndex || total != cur.totalCount) {
            _replay.value = cur.copy(previewBarIndex = clamped, totalCount = total)
        }
    }

    fun cancelReplaySelection() {
        _replay.value = ReplayState(speed = _replay.value.speed)
    }

    fun confirmReplaySelection() {
        val cur = _replay.value
        if (!cur.selecting) return
        startReplay(cur.previewBarIndex)
    }

    fun startReplay(startBarCount: Int) {
        val total = uiState.value.candles.size
        if (total < 10) return
        val clamped = startBarCount.coerceIn(10, total - 1)
        replayJob?.cancel()
        _replay.value = ReplayState(
            active = true,
            playing = false,
            visibleCount = clamped,
            totalCount = total,
            speed = _replay.value.speed,
            selecting = false,
            previewBarIndex = clamped
        )
    }

    fun toggleReplayPlay() {
        val cur = _replay.value
        if (!cur.active) return
        val nextPlaying = !cur.playing
        _replay.value = cur.copy(playing = nextPlaying)
        replayJob?.cancel()
        if (nextPlaying) {
            replayJob = viewModelScope.launch {
                while (isActive) {
                    val st = _replay.value
                    if (!st.active || !st.playing) break
                    val delayMs = (1000f / st.speed).toLong().coerceIn(80L, 2000L)
                    delay(delayMs)
                    val curCount = _replay.value.visibleCount
                    val total = uiState.value.candles.size
                    if (curCount >= total) {
                        _replay.value = _replay.value.copy(playing = false)
                        break
                    }
                    _replay.value = _replay.value.copy(visibleCount = curCount + 1)
                }
            }
        }
    }

    fun stepReplay() {
        val cur = _replay.value
        if (!cur.active) return
        val total = uiState.value.candles.size
        if (cur.visibleCount < total) {
            _replay.value = cur.copy(visibleCount = cur.visibleCount + 1, playing = false)
            replayJob?.cancel()
        }
    }

    fun setReplaySpeed(speed: Float) {
        _replay.value = _replay.value.copy(speed = speed)
    }

    fun exitReplay() {
        replayJob?.cancel()
        _replay.value = ReplayState()
    }

    fun requestFeeds(feedIds: List<String>) {
        marketRepo.refreshFeeds(feedIds)
    }

    private data class PaneLoadSignature(
        val paneCount: Int,
        val keys: List<String>,
        val tfs: List<String>
    )

    private data class InteractiveBundle(
        val activePaneIdx: Int,
        val tool: DrawingTool,
        val replay: ReplayState,
        val hoveredBar: Int?,
        val drawings: List<ChartDrawing>
    )

    class Factory(
        private val marketRepo: MarketRepository,
        private val alertsDrawingsRepo: AlertsAndDrawingsRepository,
        private val settingsStore: SettingsDataStore,
        private val pineRepo: PineScriptRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChartsViewModel(marketRepo, alertsDrawingsRepo, settingsStore, pineRepo) as T
        }
    }
}
