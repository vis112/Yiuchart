package com.example.ui.charts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SavedChartViewport
import com.example.data.network.ExchangeCatalogData
import com.example.model.Candle
import com.example.model.ChartDrawing
import com.example.model.ChartPoint
import com.example.model.ChartSettings
import com.example.model.ChartType
import com.example.model.ComputedIndicator
import com.example.model.CrosshairMode
import com.example.model.DrawingLineStyle
import com.example.model.DrawingTool
import com.example.model.IndicatorConfig
import com.example.model.IndicatorMarkerType
import com.example.model.PriceAlert
import com.example.model.TimeframeSpec
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalYcColors
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcAmber
import com.example.ui.theme.YcAmberSoft
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcCardElevated
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YouChartColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private data class CrosshairPos(
    val barIndex: Float,
    val price: Double?,
    val screenY: Float
)

private data class DrawingHit(
    val drawing: ChartDrawing,
    val handleIndex: Int?
)

@Composable
fun ChartCanvas(
    candles: List<Candle>,
    timeframe: TimeframeSpec,
    chartType: ChartType,
    settings: ChartSettings,
    decimals: Int,
    overlays: List<ComputedIndicator>,
    oscillators: List<ComputedIndicator>,
    alerts: List<PriceAlert>,
    drawings: List<ChartDrawing>,
    activeTool: DrawingTool,
    replayMode: Boolean,
    replaySelecting: Boolean = false,
    replayPreviewBarIndex: Int? = null,
    onReplayPreviewBarChanged: ((Int) -> Unit)? = null,
    onCrosshairBarChanged: (Int?) -> Unit,
    onAlertCreateAtPrice: (Double) -> Unit,
    onAlertEdit: (PriceAlert) -> Unit,
    onAlertMove: (PriceAlert, Double) -> Unit,
    onDrawingAdd: (DrawingTool, List<ChartPoint>) -> Unit,
    onDrawingUpdate: (ChartDrawing) -> Unit = {},
    onDrawingDelete: (String) -> Unit,
    onToggleAutoScale: (() -> Unit)? = null,
    onToggleLogScale: (() -> Unit)? = null,
    onToggleDrawingsLocked: (() -> Unit)? = null,
    onOpenDrawingSettings: ((ChartDrawing) -> Unit)? = null,
    onIndicatorClick: ((IndicatorConfig) -> Unit)? = null,
    onPaneCustomizeClick: ((IndicatorConfig) -> Unit)? = null,
    onIndicatorUpdate: ((IndicatorConfig) -> Unit)? = null,
    chartKey: String = "",
    initialViewport: SavedChartViewport? = null,
    onViewportChanged: ((SavedChartViewport) -> Unit)? = null,
    loadingMoreHistory: Boolean = false,
    hasMoreHistory: Boolean = true,
    onLoadMoreHistory: (() -> Unit)? = null,
    compactMode: Boolean = false,
    valueSuffix: String = "",
    compactUsd: Boolean = false,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val displayCandles = remember(candles, chartType) {
        if (chartType == ChartType.HEIKIN_ASHI) toHeikinAshi(candles) else candles
    }

    val resolvedDrawings = remember(drawings, displayCandles, timeframe.ms) {
        if (displayCandles.isEmpty()) drawings else drawings.map { d ->
            d.copy(
                points = d.points.map { pt ->
                    pt.copy(barIndex = resolvePointBarIndex(pt, displayCandles, timeframe.ms))
                }
            )
        }
    }

    val defaultRightOffsetBars = if (compactMode) 3f else 5f
    val targetInitialBars = if (compactMode) 40f else 60f
    val defaultBarSpacing = remember(compactMode, density.density) {
        with(density) { (if (compactMode) 4.8.dp else 5.8.dp).toPx() }
    }
    val minBarSpacing = remember(density.density) {
        with(density) { 1.4.dp.toPx() }
    }
    val maxBarSpacing = remember(density.density) {
        with(density) { 40.dp.toPx() }
    }
    fun balancedSpacingForWidth(widthPx: Float): Float {
        return if (widthPx > 80f) {
            (widthPx / targetInitialBars).coerceIn(minBarSpacing, maxBarSpacing)
        } else {
            defaultBarSpacing
        }
    }
    var barSpacing by remember {
        mutableFloatStateOf(
            initialViewport?.let {
                with(density) { it.barSpacingDp.dp.toPx() }.coerceIn(minBarSpacing, maxBarSpacing)
            } ?: defaultBarSpacing
        )
    }
    var rightOffsetBars by remember { mutableFloatStateOf(initialViewport?.rightOffsetBars ?: defaultRightOffsetBars) }
    var manualPriceLo by remember { mutableStateOf<Double?>(initialViewport?.manualPriceLo) }
    var manualPriceHi by remember { mutableStateOf<Double?>(initialViewport?.manualPriceHi) }
    var hasInitializedZoomForKey by remember { mutableStateOf(initialViewport != null) }
    var restoredSavedKey by remember { mutableStateOf(if (initialViewport != null) chartKey else "") }
    var userInteractedViewport by remember { mutableStateOf(false) }
    var xhOn by remember { mutableStateOf(false) }
    var xhPos by remember { mutableStateOf<CrosshairPos?>(null) }
    var drawingCrosshairPos by remember { mutableStateOf<Offset?>(null) }
    var showXhHint by remember { mutableStateOf(false) }
    var showLockedHint by remember { mutableStateOf(false) }
    var draftPoints by remember { mutableStateOf<List<ChartPoint>>(emptyList()) }
    var selectedDrawingId by remember { mutableStateOf<String?>(null) }
    var activeEditDrawing by remember { mutableStateOf<ChartDrawing?>(null) }
    var isDraggingDrawing by remember { mutableStateOf(false) }
    var autoSelectNextAdded by remember { mutableStateOf(false) }
    var prevDrawingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var draggingAlertId by remember { mutableStateOf<String?>(null) }
    var draggingAlertPrice by remember { mutableStateOf<Double?>(null) }
    var plotWidthPx by remember { mutableFloatStateOf(0f) }
    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    var livePaneRatios by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
    var oscManualRanges by remember { mutableStateOf<Map<String, Pair<Double, Double>>>(emptyMap()) }
    val oscBadgeBounds = remember { mutableMapOf<String, Pair<Float, Float>>() }
    val overlayBadgeBounds = remember { mutableMapOf<String, Rect>() }
    var prevFirstCandleT by remember { mutableLongStateOf(0L) }
    var prevLastCandleT by remember { mutableLongStateOf(0L) }
    var prevCandleCount by remember { mutableIntStateOf(0) }
    var activeResetKey by remember { mutableStateOf(chartKey) }

    val effectiveDrawings = remember(resolvedDrawings, activeEditDrawing) {
        val ed = activeEditDrawing
        if (ed == null) resolvedDrawings
        else resolvedDrawings.map { if (it.id == ed.id) ed else it }
    }

    val latestCandles by rememberUpdatedState(displayCandles)
    val latestAlerts by rememberUpdatedState(alerts)
    val latestDrawings by rememberUpdatedState(effectiveDrawings)
    val latestTool by rememberUpdatedState(activeTool)
    val latestSettings by rememberUpdatedState(settings)
    val latestOverlays by rememberUpdatedState(overlays)
    val latestOscillators by rememberUpdatedState(oscillators)
    val latestTimeframeMs by rememberUpdatedState(timeframe.ms)
    val latestReplayMode by rememberUpdatedState(replayMode)
    val latestReplaySelecting by rememberUpdatedState(replaySelecting)
    val latestReplayPreviewBarIndex by rememberUpdatedState(replayPreviewBarIndex)
    val latestOnReplayPreviewBarChanged by rememberUpdatedState(onReplayPreviewBarChanged)
    val latestHasMoreHistory by rememberUpdatedState(hasMoreHistory)
    val latestLoadingMoreHistory by rememberUpdatedState(loadingMoreHistory)
    val latestOnLoadMoreHistory by rememberUpdatedState(onLoadMoreHistory)
    val latestOnIndicatorClick by rememberUpdatedState(onIndicatorClick)
    val latestOnPaneCustomizeClick by rememberUpdatedState(onPaneCustomizeClick)
    val latestOnIndicatorUpdate by rememberUpdatedState(onIndicatorUpdate)
    val latestChartKey by rememberUpdatedState(chartKey)
    val latestOnViewportChanged by rememberUpdatedState(onViewportChanged)

    LaunchedEffect(chartKey) {
        if (chartKey.isNotEmpty() && chartKey != activeResetKey) {
            activeResetKey = chartKey
            userInteractedViewport = false
            val saved = initialViewport
            if (saved != null) {
                barSpacing = with(density) { saved.barSpacingDp.dp.toPx() }.coerceIn(minBarSpacing, maxBarSpacing)
                rightOffsetBars = saved.rightOffsetBars
                manualPriceLo = saved.manualPriceLo
                manualPriceHi = saved.manualPriceHi
                hasInitializedZoomForKey = true
                restoredSavedKey = chartKey
            } else {
                barSpacing = balancedSpacingForWidth(plotWidthPx)
                rightOffsetBars = defaultRightOffsetBars
                manualPriceLo = null
                manualPriceHi = null
                hasInitializedZoomForKey = plotWidthPx > 80f
                restoredSavedKey = ""
            }
            xhOn = false
            xhPos = null
            drawingCrosshairPos = null
            draftPoints = emptyList()
            selectedDrawingId = null
            activeEditDrawing = null
            prevFirstCandleT = 0L
            prevLastCandleT = 0L
            prevCandleCount = 0
        }
    }

    // Restore persisted viewport if it finishes loading asynchronously right after launch
    LaunchedEffect(chartKey, initialViewport) {
        val saved = initialViewport ?: return@LaunchedEffect
        if (!userInteractedViewport && restoredSavedKey != chartKey) {
            barSpacing = with(density) { saved.barSpacingDp.dp.toPx() }.coerceIn(minBarSpacing, maxBarSpacing)
            rightOffsetBars = saved.rightOffsetBars
            manualPriceLo = saved.manualPriceLo
            manualPriceHi = saved.manualPriceHi
            hasInitializedZoomForKey = true
            restoredSavedKey = chartKey
        }
    }

    // Apply balanced default zoom once on first layout only when no saved viewport exists
    LaunchedEffect(plotWidthPx, chartKey) {
        if (plotWidthPx > 80f && !hasInitializedZoomForKey && !userInteractedViewport && initialViewport == null) {
            barSpacing = balancedSpacingForWidth(plotWidthPx)
            rightOffsetBars = defaultRightOffsetBars
            hasInitializedZoomForKey = true
        }
    }

    // Persist user-selected zoom & pan position locally (debounced)
    LaunchedEffect(chartKey) {
        if (chartKey.isBlank()) return@LaunchedEffect
        snapshotFlow {
            SavedChartViewport(
                barSpacingDp = with(density) { barSpacing.toDp().value },
                rightOffsetBars = rightOffsetBars,
                manualPriceLo = manualPriceLo,
                manualPriceHi = manualPriceHi
            )
        }
            .distinctUntilChanged()
            .collect { vp ->
                if (userInteractedViewport && latestChartKey == chartKey) {
                    delay(300L)
                    latestOnViewportChanged?.invoke(vp)
                }
            }
    }

    LaunchedEffect(settings.autoScale) {
        if (settings.autoScale) {
            manualPriceLo = null
            manualPriceHi = null
        }
    }

    LaunchedEffect(displayCandles) {
        val newFirst = displayCandles.firstOrNull()?.t ?: 0L
        val newLast = displayCandles.lastOrNull()?.t ?: 0L
        val newCount = displayCandles.size
        if (prevFirstCandleT != 0L && newFirst != 0L && newFirst < prevFirstCandleT) {
            val added = displayCandles.indexOfFirst { it.t == prevFirstCandleT }
            if (added > 0) {
                xhPos = xhPos?.let { it.copy(barIndex = it.barIndex + added) }
                if (draftPoints.isNotEmpty()) {
                    draftPoints = draftPoints.map { it.copy(barIndex = it.barIndex + added) }
                }
            }
        } else if (
            prevFirstCandleT != 0L &&
            newFirst == prevFirstCandleT &&
            newLast > prevLastCandleT &&
            prevCandleCount > 0 &&
            newCount > prevCandleCount &&
            rightOffsetBars <= -0.8f
        ) {
            // Keep historical viewport anchored when new live candles append off-screen to the right
            val appended = newCount - prevCandleCount
            rightOffsetBars = (rightOffsetBars - appended).coerceIn(-newCount + 4f, 60f)
        }
        prevFirstCandleT = newFirst
        prevLastCandleT = newLast
        prevCandleCount = newCount
    }

    LaunchedEffect(Unit) {
        snapshotFlow {
            val data = latestCandles
            if (latestReplayMode || !latestHasMoreHistory || latestLoadingMoreHistory ||
                latestOnLoadMoreHistory == null || data.size < 40 || plotWidthPx <= 0f
            ) {
                false
            } else {
                val rightBar = (data.size - 1).toFloat() + rightOffsetBars
                val visibleBars = (plotWidthPx / barSpacing).coerceAtLeast(3f)
                val leftBar = rightBar - visibleBars
                leftBar <= 25f
            }
        }
            .distinctUntilChanged()
            .collect { shouldLoad ->
                if (shouldLoad) latestOnLoadMoreHistory?.invoke()
            }
    }

    LaunchedEffect(activeTool) {
        draftPoints = emptyList()
        drawingCrosshairPos = null
        val isCursor = activeTool == DrawingTool.CROSSHAIR || activeTool == DrawingTool.DOT_CURSOR
        if (!isCursor && activeTool != DrawingTool.ERASER) {
            xhOn = false
            xhPos = null
            selectedDrawingId = null
            onCrosshairBarChanged(null)
        }
    }

    LaunchedEffect(settings.drawingsLocked, replaySelecting) {
        if (settings.drawingsLocked || replaySelecting) {
            drawingCrosshairPos = null
        }
    }

    LaunchedEffect(drawings) {
        val sel = selectedDrawingId
        if (sel != null && drawings.none { it.id == sel }) {
            selectedDrawingId = null
        }
        val ed = activeEditDrawing
        if (ed != null && !isDraggingDrawing) {
            val persisted = drawings.firstOrNull { it.id == ed.id }
            if (persisted == null || (persisted.points.size == ed.points.size &&
                    persisted.points.indices.all { idx ->
                        abs(persisted.points[idx].price - ed.points[idx].price) < 1e-8 &&
                            abs(persisted.points[idx].barIndex - ed.points[idx].barIndex) < 1e-4f
                    })
            ) {
                activeEditDrawing = null
            }
        }
        if (autoSelectNextAdded) {
            val added = drawings.lastOrNull { it.id !in prevDrawingIds }
            if (added != null) {
                if (added.tool != DrawingTool.LONG_POS && added.tool != DrawingTool.SHORT_POS) {
                    selectedDrawingId = added.id
                }
                autoSelectNextAdded = false
            }
        }
        prevDrawingIds = drawings.mapTo(HashSet()) { it.id }
    }

    LaunchedEffect(activeEditDrawing, isDraggingDrawing) {
        if (activeEditDrawing != null && !isDraggingDrawing) {
            delay(500L)
            activeEditDrawing = null
        }
    }

    LaunchedEffect(showLockedHint) {
        if (showLockedHint) {
            delay(2600L)
            showLockedHint = false
        }
    }

    val palette = LocalYcColors.current
    val bullColor = Color(settings.bullCandleColorHex)
    val bearColor = Color(settings.bearCandleColorHex)
    val textCache = remember(palette.bg.value, decimals) { HashMap<String, TextLayoutResult>(192) }
    val reusableLinePath = remember { Path() }
    val reusableAreaPath = remember { Path() }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(settings.showCountdown, replayMode, timeframe.id) {
        nowMs = System.currentTimeMillis()
        if (settings.showCountdown && !replayMode) {
            while (true) {
                delay(1000L)
                nowMs = System.currentTimeMillis()
            }
        }
    }

    LaunchedEffect(showXhHint) {
        if (showXhHint) {
            delay(2400)
            showXhHint = false
        }
    }

    val dateFormatter = remember(timeframe.id) {
        if (timeframe.ms >= 86_400_000L) {
            SimpleDateFormat("MMM dd ''yy", Locale.US)
        } else {
            SimpleDateFormat("HH:mm", Locale.US)
        }
    }

    val crosshairDateFormatter = remember(timeframe.id) {
        if (timeframe.ms >= 86_400_000L) {
            SimpleDateFormat("MMM dd, yyyy", Locale.US)
        } else {
            SimpleDateFormat("MMM dd HH:mm", Locale.US)
        }
    }

    val samplePriceLabel = remember(displayCandles.lastOrNull()?.c, decimals, valueSuffix, compactUsd) {
        val samplePrice = displayCandles.lastOrNull()?.c ?: 100.0
        if (compactUsd) {
            ExchangeCatalogData.formatCompactUsd(samplePrice)
        } else {
            ExchangeCatalogData.formatPriceWithSuffix(samplePrice, decimals, valueSuffix)
        }
    }
    val axisWidthDp = remember(compactMode, samplePriceLabel, density.density) {
        val measuredSampleW = textMeasurer.measure(
            text = samplePriceLabel,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontSize = (if (compactMode) 8.8f else 9.8f).sp,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1,
            softWrap = false
        ).size.width.toFloat()
        val padPx = with(density) { (if (compactMode) 7.dp else 8.dp).toPx() }
        val minW = if (compactMode) 48.dp else 54.dp
        val maxW = if (compactMode) 82.dp else 94.dp
        with(density) { (measuredSampleW + padPx).toDp() }.coerceIn(minW, maxW)
    }
    val latestAxisWidthDp by rememberUpdatedState(axisWidthDp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(YcBg)
            .onSizeChanged { sz ->
                val axisPx = with(density) { axisWidthDp.toPx() }
                containerWidthPx = sz.width.toFloat()
                containerHeightPx = sz.height.toFloat()
                plotWidthPx = (sz.width - axisPx).coerceAtLeast(80f)
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .systemGestureExclusion()
                .pointerInput(compactMode) {
                    val timeH = (if (compactMode) 18 else 24).dp.toPx()
                    val totalH = size.height.toFloat()

                    fun currentAxisW(): Float = latestAxisWidthDp.toPx()
                    fun currentPlotW(): Float = (size.width - currentAxisW()).coerceAtLeast(80f)

                    fun currentOscHeights(activeOsc: List<ComputedIndicator>): List<Float> =
                        computeOscPaneHeightsPx(
                            totalH = totalH,
                            timeH = timeH,
                            activeOsc = activeOsc,
                            livePaneRatios = livePaneRatios,
                            minMainH = 68.dp.toPx(),
                            minPaneH = 38.dp.toPx()
                        )

                    fun currentMainH(): Float {
                        val activeOsc = latestOscillators.filter { it.config.visible }
                        val heights = currentOscHeights(activeOsc)
                        return (totalH - timeH - heights.sum()).coerceAtLeast(68.dp.toPx())
                    }

                    fun computeRange(data: List<Candle>, plotW: Float): Pair<Double, Double> {
                        val mLo = manualPriceLo
                        val mHi = manualPriceHi
                        if (mLo != null && mHi != null && mLo.isFinite() && mHi.isFinite() && mHi > mLo) {
                            return mLo to mHi
                        }
                        return computeVisiblePriceRange(
                            data = data,
                            plotW = plotW,
                            barSpacing = barSpacing,
                            rightOffsetBars = rightOffsetBars,
                            logScale = latestSettings.logScale
                        )
                    }

                    fun xOf(idx: Float, dataSize: Int, plotW: Float): Float {
                        val rightBar = (dataSize - 1).toFloat() + rightOffsetBars
                        return plotW - (rightBar - idx) * barSpacing
                    }

                    fun idxAt(x: Float, dataSize: Int, plotW: Float): Float {
                        val rightBar = (dataSize - 1).toFloat() + rightOffsetBars
                        return rightBar - (plotW - x) / barSpacing
                    }

                    fun yOf(price: Double, lo: Double, hi: Double, mainH: Float): Float {
                        if (latestSettings.logScale && lo > 0 && hi > lo) {
                            val lLo = ln(lo); val lHi = ln(hi); val lP = ln(max(price, 1e-9))
                            return mainH - (((lP - lLo) / (lHi - lLo)) * mainH).toFloat()
                        }
                        val span = (hi - lo).coerceAtLeast(1e-9)
                        return mainH - (((price - lo) / span) * mainH).toFloat()
                    }

                    fun priceAt(y: Float, lo: Double, hi: Double, mainH: Float): Double {
                        val frac = ((mainH - y) / mainH).coerceIn(-0.5f, 1.5f).toDouble()
                        if (latestSettings.logScale && lo > 0 && hi > lo) {
                            val lLo = ln(lo); val lHi = ln(hi)
                            return exp(lLo + frac * (lHi - lLo))
                        }
                        return lo + frac * (hi - lo)
                    }

                    fun snapPoint(rawIdx: Float, rawPrice: Double, data: List<Candle>): ChartPoint {
                        if (!latestSettings.magnetMode || data.isEmpty()) {
                            return ChartPoint(rawIdx, rawPrice, timeForBarIndex(rawIdx, data, latestTimeframeMs))
                        }
                        val nearestIdx = rawIdx.roundToInt().coerceIn(0, data.lastIndex)
                        val c = data[nearestIdx]
                        val candidates = listOf(c.h, c.l, c.o, c.c)
                        val snappedPrice = candidates.minByOrNull { abs(it - rawPrice) } ?: rawPrice
                        return ChartPoint(nearestIdx.toFloat(), snappedPrice, c.t)
                    }

                    var lastTapTime = 0L
                    var lastTapPos = Offset.Zero
                    var lastAxisTapTime = 0L
                    var lastTimeAxisTapTime = 0L

                    awaitPointerEventScope {
                        while (true) {
                            val downEv = awaitPointerEvent()
                            if (downEv.type == PointerEventType.Move || downEv.type == PointerEventType.Enter) {
                                val isDrawingToolActive = latestTool.requiredPoints >= 1 || latestTool.isFreehand
                                if (isDrawingToolActive && !latestReplaySelecting && !latestSettings.drawingsLocked) {
                                    val pos = downEv.changes.firstOrNull()?.position
                                    val plotW = currentPlotW()
                                    val mainH = currentMainH()
                                    drawingCrosshairPos = if (pos != null && pos.x in 0f..plotW && pos.y in 0f..mainH) pos else null
                                } else {
                                    drawingCrosshairPos = null
                                }
                                continue
                            }
                            if (downEv.type == PointerEventType.Exit) {
                                drawingCrosshairPos = null
                                continue
                            }
                            if (downEv.type != PointerEventType.Press) continue
                            val downChange = downEv.changes.firstOrNull { it.changedToDown() } ?: continue
                            val data = latestCandles
                            if (data.isEmpty()) continue
                            val plotW = currentPlotW()
                            val mainH = currentMainH()
                            val (lo, hi) = computeRange(data, plotW)
                            val downPos = downChange.position
                            val downTime = System.currentTimeMillis()
                            val panTouchSlop = 14.dp.toPx()
                            val densityFactor = density.density.coerceAtLeast(1f)
                            val activeOscList = latestOscillators.filter { it.config.visible }
                            val oscHeightsList = currentOscHeights(activeOscList)
                            val oscTops = mutableListOf<Float>()
                            run {
                                var yAcc = mainH
                                oscHeightsList.forEach { h ->
                                    oscTops.add(yAcc)
                                    yAcc += h
                                }
                            }

                            fun computeOscAutoBounds(osc: ComputedIndicator): Pair<Double, Double> {
                                val rBars = (data.size - 1).toFloat() + rightOffsetBars
                                val vBars = (plotW / barSpacing).coerceAtLeast(3f)
                                val lIdx = max(0, (rBars - vBars).toInt())
                                val hIdx = min(data.size - 1, rBars.toInt() + 1)
                                var oLo = osc.rangeMin ?: Double.POSITIVE_INFINITY
                                var oHi = osc.rangeMax ?: Double.NEGATIVE_INFINITY
                                if (osc.rangeMin == null || osc.rangeMax == null) {
                                    for (line in osc.lines) {
                                        for (i in lIdx..hIdx) {
                                            val v = line.data.getOrNull(i) ?: continue
                                            if (!v.isFinite()) continue
                                            if (osc.rangeMin == null) oLo = min(oLo, v)
                                            if (osc.rangeMax == null) oHi = max(oHi, v)
                                        }
                                    }
                                    for (lvl in osc.levels) {
                                        if (!lvl.isFinite()) continue
                                        if (osc.rangeMin == null) oLo = min(oLo, lvl)
                                        if (osc.rangeMax == null) oHi = max(oHi, lvl)
                                    }
                                    if (!oLo.isFinite() || !oHi.isFinite() || oHi <= oLo) {
                                        oLo = -1.0; oHi = 1.0
                                    } else {
                                        val pad = (oHi - oLo) * 0.1
                                        oLo -= pad; oHi += pad
                                    }
                                }
                                return oLo to oHi
                            }

                            // 0. Indicator Pane Divider Drag -> Freely Resize Any Indicator Pane Height
                            val hitDivIdx = if (activeOscList.isNotEmpty()) {
                                oscTops.indices.minByOrNull { abs(downPos.y - oscTops[it]) }
                                    ?.takeIf { abs(downPos.y - oscTops[it]) <= 18.dp.toPx() }
                            } else null
                            val onOscHeaderBadge = hitDivIdx != null &&
                                downPos.y >= oscTops[hitDivIdx] + 2.dp.toPx() &&
                                downPos.y <= oscTops[hitDivIdx] + 28.dp.toPx() &&
                                downPos.x <= 280.dp.toPx()

                            if (hitDivIdx != null && !onOscHeaderBadge) {
                                downChange.consume()
                                var divMoved = false
                                val paneBottom = if (hitDivIdx == 0 && activeOscList.size == 1) {
                                    totalH - timeH
                                } else {
                                    oscTops[hitDivIdx] + oscHeightsList[hitDivIdx]
                                }
                                val startTop = oscTops[hitDivIdx]
                                val minPaneH = 38.dp.toPx()
                                val minMainH = 68.dp.toPx()
                                var latestHeights = oscHeightsList.toMutableList()
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val pressed = ev.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
                                    val ch = pressed[0]
                                    val dy = ch.position.y - downPos.y
                                    if (abs(dy) > 5.dp.toPx()) divMoved = true
                                    if (divMoved && totalH > 120f) {
                                        if (hitDivIdx == 0) {
                                            val otherH = oscHeightsList.drop(1).sum()
                                            val maxPane0H = (totalH - timeH - minMainH - otherH).coerceAtLeast(minPaneH)
                                            val desiredH = (oscHeightsList[0] - dy).coerceIn(minPaneH, maxPane0H)
                                            latestHeights[0] = desiredH
                                            val targetOsc = activeOscList[0]
                                            livePaneRatios = livePaneRatios + (targetOsc.config.id to (desiredH / totalH).coerceIn(0.08f, 0.72f))
                                        } else {
                                            val pairTotal = (oscHeightsList[hitDivIdx - 1] + oscHeightsList[hitDivIdx]).coerceAtLeast(minPaneH * 2f)
                                            val newPrevH = (oscHeightsList[hitDivIdx - 1] + dy).coerceIn(minPaneH, pairTotal - minPaneH)
                                            val newCurH = (pairTotal - newPrevH).coerceAtLeast(minPaneH)
                                            latestHeights[hitDivIdx - 1] = newPrevH
                                            latestHeights[hitDivIdx] = newCurH
                                            val prevOsc = activeOscList[hitDivIdx - 1]
                                            val curOsc = activeOscList[hitDivIdx]
                                            livePaneRatios = livePaneRatios +
                                                (prevOsc.config.id to (newPrevH / totalH).coerceIn(0.08f, 0.72f)) +
                                                (curOsc.config.id to (newCurH / totalH).coerceIn(0.08f, 0.72f))
                                        }
                                    }
                                    ch.consume()
                                }
                                if (divMoved) {
                                    if (hitDivIdx == 0) {
                                        val targetOsc = activeOscList[0]
                                        val finalRatio = livePaneRatios[targetOsc.config.id] ?: targetOsc.config.paneHeightRatio
                                        latestOnIndicatorUpdate?.invoke(targetOsc.config.copy(paneHeightRatio = finalRatio))
                                    } else {
                                        val prevOsc = activeOscList[hitDivIdx - 1]
                                        val curOsc = activeOscList[hitDivIdx]
                                        latestOnIndicatorUpdate?.invoke(
                                            prevOsc.config.copy(paneHeightRatio = livePaneRatios[prevOsc.config.id] ?: prevOsc.config.paneHeightRatio)
                                        )
                                        latestOnIndicatorUpdate?.invoke(
                                            curOsc.config.copy(paneHeightRatio = livePaneRatios[curOsc.config.id] ?: curOsc.config.paneHeightRatio)
                                        )
                                    }
                                    livePaneRatios = emptyMap()
                                } else if (System.currentTimeMillis() - downTime < 350L) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastAxisTapTime < 360L) {
                                        lastAxisTapTime = 0L
                                        val targetOsc = activeOscList[hitDivIdx]
                                        latestOnIndicatorUpdate?.invoke(targetOsc.config.copy(paneHeightRatio = 0.22f))
                                    } else {
                                        lastAxisTapTime = now
                                    }
                                }
                                continue
                            }

                            // 0b. Oscillator Right Value Axis Drag -> Vertical Zoom & Double-Tap Reset
                            if (downPos.x > plotW && downPos.y > mainH && downPos.y < totalH - timeH && activeOscList.isNotEmpty()) {
                                val oscIdx = oscTops.indices.firstOrNull { idx ->
                                    downPos.y >= oscTops[idx] && downPos.y <= oscTops[idx] + oscHeightsList[idx]
                                }
                                if (oscIdx != null) {
                                    downChange.consume()
                                    val osc = activeOscList[oscIdx]
                                    val (baseLo, baseHi) = oscManualRanges[osc.config.id] ?: computeOscAutoBounds(osc)
                                    val mid = (baseLo + baseHi) * 0.5
                                    var curHalf = ((baseHi - baseLo) * 0.5).coerceAtLeast(1e-6)
                                    val startHalf = curHalf
                                    var axisMoved = false
                                    var prevY = downPos.y
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val pressed = ev.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) break
                                        val ch = pressed[0]
                                        if (abs(ch.position.y - downPos.y) > 5.dp.toPx()) axisMoved = true
                                        val dyDp = (ch.position.y - prevY) / densityFactor
                                        if (axisMoved && abs(dyDp) > 0.1f) {
                                            val scale = exp((dyDp * 0.008f).coerceIn(-0.08f, 0.08f))
                                            curHalf = (curHalf * scale).coerceIn(startHalf * 0.15, startHalf * 6.0)
                                            oscManualRanges = oscManualRanges + (osc.config.id to ((mid - curHalf) to (mid + curHalf)))
                                        }
                                        prevY = ch.position.y
                                        ch.consume()
                                    }
                                    if (!axisMoved && System.currentTimeMillis() - downTime < 350L) {
                                        val now = System.currentTimeMillis()
                                        if (now - lastAxisTapTime < 360L) {
                                            lastAxisTapTime = 0L
                                            oscManualRanges = oscManualRanges - osc.config.id
                                        } else {
                                            lastAxisTapTime = now
                                        }
                                    }
                                    continue
                                }
                            }

                            // 1. Right Price Axis Drag -> Vertical Zoom (Height adjustment) & Double-Tap Reset
                            if (downPos.x > plotW && downPos.y <= mainH) {
                                downChange.consume()
                                var axisMoved = false
                                var prevY = downPos.y
                                val startMid = (lo + hi) * 0.5
                                val baseHalf = ((hi - lo) * 0.5).coerceAtLeast(1e-9)
                                var curHalf = baseHalf
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val pressed = ev.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
                                    val ch = pressed[0]
                                    if (abs(ch.position.y - downPos.y) > 6.dp.toPx()) axisMoved = true
                                    val dyDp = (ch.position.y - prevY) / densityFactor
                                    if (axisMoved && abs(dyDp) > 0.1f) {
                                        val scale = exp((dyDp * 0.0065f).coerceIn(-0.07f, 0.07f))
                                        curHalf = (curHalf * scale).coerceIn(baseHalf * 0.12, baseHalf * 6.0)
                                        val nextLo = if (latestSettings.logScale) max(1e-8, startMid - curHalf) else startMid - curHalf
                                        val nextHi = max(nextLo + 1e-8, startMid + curHalf)
                                        manualPriceLo = nextLo
                                        manualPriceHi = nextHi
                                        userInteractedViewport = true
                                    }
                                    prevY = ch.position.y
                                    ch.consume()
                                }
                                if (!axisMoved && System.currentTimeMillis() - downTime < 350L) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastAxisTapTime < 360L) {
                                        lastAxisTapTime = 0L
                                        manualPriceLo = null
                                        manualPriceHi = null
                                        userInteractedViewport = true
                                    } else {
                                        lastAxisTapTime = now
                                    }
                                }
                                continue
                            }

                            // 2. Bottom Time Axis Drag -> Horizontal Zoom (Width / Bar Spacing) & Double-Tap Reset
                            if (downPos.y >= totalH - timeH && downPos.x <= plotW) {
                                downChange.consume()
                                var axisMoved = false
                                var prevX = downPos.x
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val pressed = ev.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
                                    val ch = pressed[0]
                                    if (abs(ch.position.x - downPos.x) > 6.dp.toPx()) axisMoved = true
                                    val dxDp = (ch.position.x - prevX) / densityFactor
                                    if (axisMoved && abs(dxDp) > 0.1f) {
                                        val scale = exp((dxDp * 0.0065f).coerceIn(-0.07f, 0.07f))
                                        barSpacing = (barSpacing * scale).coerceIn(minBarSpacing, maxBarSpacing)
                                        userInteractedViewport = true
                                    }
                                    prevX = ch.position.x
                                    ch.consume()
                                }
                                if (!axisMoved && System.currentTimeMillis() - downTime < 350L) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastTimeAxisTapTime < 360L) {
                                        lastTimeAxisTapTime = 0L
                                        barSpacing = balancedSpacingForWidth(currentPlotW())
                                        rightOffsetBars = defaultRightOffsetBars
                                        userInteractedViewport = true
                                    } else {
                                        lastTimeAxisTapTime = now
                                    }
                                }
                                continue
                            }

                            // 2b. Replay Cut-Line Grab & Drag
                            val replayMinBar = 10.coerceAtMost(data.lastIndex.coerceAtLeast(0))
                            if (latestReplaySelecting && latestReplayPreviewBarIndex != null &&
                                downPos.x <= plotW && downPos.y < totalH - timeH
                            ) {
                                val selBar = (latestReplayPreviewBarIndex ?: data.lastIndex).coerceIn(replayMinBar, data.lastIndex)
                                val lineX = xOf(selBar.toFloat(), data.size, plotW)
                                if (abs(downPos.x - lineX) <= 28.dp.toPx()) {
                                    downChange.consume()
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val pressed = ev.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) break
                                        val ch = pressed[0]
                                        val curX = ch.position.x.coerceIn(0f, plotW)
                                        val nextIdx = idxAt(curX, data.size, plotW).roundToInt().coerceIn(replayMinBar, data.lastIndex)
                                        latestOnReplayPreviewBarChanged?.invoke(nextIdx)
                                        ch.consume()
                                    }
                                    continue
                                }
                            }

                            // 3. Check "+" alert button hit on active crosshair
                            val currentXh = xhPos
                            if (!latestReplaySelecting && xhOn && currentXh != null && currentXh.price != null &&
                                latestSettings.crosshairMode == CrosshairMode.FULL &&
                                latestTool == DrawingTool.CROSSHAIR
                            ) {
                                val btnX = plotW - 18.dp.toPx()
                                val btnY = currentXh.screenY
                                if (hypot(downPos.x - btnX, downPos.y - btnY) <= 24.dp.toPx()) {
                                    val targetP = currentXh.price
                                    downChange.consume()
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        ev.changes.forEach { it.consume() }
                                        if (ev.changes.none { it.pressed }) break
                                    }
                                    onAlertCreateAtPrice(targetP)
                                    continue
                                }
                            }

                            // 4. Check alert line hit (drag to move, tap to edit)
                            var hitAlert: PriceAlert? = null
                            if (!latestReplaySelecting && downPos.x <= plotW && downPos.y <= mainH && latestTool == DrawingTool.CROSSHAIR) {
                                var bestDist = 14.dp.toPx()
                                for (al in latestAlerts) {
                                    val ay = yOf(al.price, lo, hi, mainH)
                                    val d = abs(ay - downPos.y)
                                    if (d < bestDist) {
                                        bestDist = d
                                        hitAlert = al
                                    }
                                }
                            }

                            if (hitAlert != null) {
                                var alertMoved = false
                                draggingAlertId = hitAlert.id
                                draggingAlertPrice = hitAlert.price
                                downChange.consume()
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull() ?: break
                                    if (!ch.pressed) {
                                        val finalP = draggingAlertPrice
                                        draggingAlertId = null
                                        draggingAlertPrice = null
                                        if (alertMoved && finalP != null) {
                                            onAlertMove(hitAlert, finalP)
                                        } else {
                                            onAlertEdit(hitAlert)
                                        }
                                        ch.consume()
                                        break
                                    }
                                    if (hypot(ch.position.x - downPos.x, ch.position.y - downPos.y) > 6.dp.toPx()) {
                                        alertMoved = true
                                    }
                                    if (alertMoved) {
                                        draggingAlertPrice = priceAt(ch.position.y.coerceIn(4f, mainH - 4f), lo, hi, mainH)
                                    }
                                    ch.consume()
                                }
                                continue
                            }

                            // 5. Check touchable drawing hit (1st-touch immediate select, resize handle, or move whole tool freely)
                            val isCursorTool = latestTool == DrawingTool.CROSSHAIR || latestTool == DrawingTool.DOT_CURSOR
                            if (!latestReplaySelecting && isCursorTool && !latestSettings.drawingsHidden && downPos.x <= plotW && downPos.y <= mainH) {
                                val visibleDrawings = latestDrawings
                                val hit = findHitDrawing(
                                    pos = downPos,
                                    drawings = visibleDrawings,
                                    selectedId = selectedDrawingId,
                                    handleTol = 32.dp.toPx(),
                                    bodyTol = 26.dp.toPx(),
                                    plotW = plotW,
                                    mainH = mainH,
                                    xOf = { idx -> xOf(idx, data.size, plotW) },
                                    yOf = { p -> yOf(p, lo, hi, mainH) }
                                )
                                if (hit != null) {
                                    selectedDrawingId = hit.drawing.id
                                    if (latestSettings.drawingsLocked || hit.drawing.locked) {
                                        showLockedHint = true
                                        downChange.consume()
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            ev.changes.forEach { it.consume() }
                                            if (ev.changes.none { it.pressed }) break
                                        }
                                        continue
                                    }

                                    downChange.consume()
                                    isDraggingDrawing = true
                                    if (hit.handleIndex != null) {
                                        drawingCrosshairPos = Offset(downPos.x.coerceIn(0f, plotW), downPos.y.coerceIn(0f, mainH))
                                    }
                                    val startPts = hit.drawing.points
                                    val startBar = idxAt(downPos.x, data.size, plotW)
                                    val startPrice = priceAt(downPos.y, lo, hi, mainH)
                                    var drwMoved = false
                                    var latestEdited = hit.drawing
                                    try {
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val pressed = ev.changes.filter { it.pressed }
                                            if (pressed.isEmpty()) break
                                            val ch = pressed[0]
                                            if (hypot(ch.position.x - downPos.x, ch.position.y - downPos.y) > 4.dp.toPx()) {
                                                drwMoved = true
                                            }
                                            if (drwMoved) {
                                                val curX = ch.position.x.coerceIn(0f, plotW)
                                                val curY = ch.position.y.coerceIn(4f, mainH - 4f)
                                                drawingCrosshairPos = Offset(curX, curY)
                                                val curBar = idxAt(curX, data.size, plotW)
                                                val curPrice = priceAt(curY, lo, hi, mainH)
                                            val nextPts = if (hit.handleIndex != null) {
                                                val snapped = snapPoint(curBar, curPrice, data)
                                                if (hit.drawing.tool == DrawingTool.RECTANGLE && startPts.size >= 2) {
                                                    val bLeft = min(startPts[0].barIndex, startPts[1].barIndex)
                                                    val bRight = max(startPts[0].barIndex, startPts[1].barIndex)
                                                    val pTop = max(startPts[0].price, startPts[1].price)
                                                    val pBot = min(startPts[0].price, startPts[1].price)
                                                    var nextLeft = bLeft
                                                    var nextRight = bRight
                                                    var nextTop = pTop
                                                    var nextBot = pBot
                                                    when (hit.handleIndex) {
                                                        0 -> { nextLeft = snapped.barIndex; nextTop = snapped.price }
                                                        1 -> { nextRight = snapped.barIndex; nextTop = snapped.price }
                                                        2 -> { nextRight = snapped.barIndex; nextBot = snapped.price }
                                                        3 -> { nextLeft = snapped.barIndex; nextBot = snapped.price }
                                                        4 -> { nextTop = snapped.price }
                                                        5 -> { nextBot = snapped.price }
                                                        6 -> { nextLeft = snapped.barIndex }
                                                        7 -> { nextRight = snapped.barIndex }
                                                    }
                                                    listOf(
                                                        ChartPoint(
                                                            nextLeft,
                                                            nextTop.coerceAtLeast(1e-8),
                                                            timeForBarIndex(nextLeft, data, latestTimeframeMs)
                                                        ),
                                                        ChartPoint(
                                                            nextRight,
                                                            nextBot.coerceAtLeast(1e-8),
                                                            timeForBarIndex(nextRight, data, latestTimeframeMs)
                                                        )
                                                    )
                                                } else if ((hit.drawing.tool == DrawingTool.LONG_POS || hit.drawing.tool == DrawingTool.SHORT_POS) && startPts.size >= 2) {
                                                    val baseDrawing = hit.drawing.copy(points = startPts)
                                                    val g = baseDrawing.resolvedPositionGeometry()
                                                    var nextLeft = g.leftBar
                                                    var nextRight = g.rightBar
                                                    var nextEntry = g.entryPrice
                                                    var nextTarget = g.targetPrice
                                                    var nextStop = g.stopPrice
                                                    val minGap = (nextEntry * 0.0005).coerceAtLeast(1e-8)
                                                    when (hit.handleIndex) {
                                                        0 -> {
                                                            nextLeft = snapped.barIndex
                                                            if (g.isLong) nextTarget = snapped.price.coerceAtLeast(nextEntry + minGap)
                                                            else nextStop = snapped.price.coerceAtLeast(nextEntry + minGap)
                                                        }
                                                        1 -> {
                                                            nextRight = snapped.barIndex
                                                            if (g.isLong) nextTarget = snapped.price.coerceAtLeast(nextEntry + minGap)
                                                            else nextStop = snapped.price.coerceAtLeast(nextEntry + minGap)
                                                        }
                                                        2 -> {
                                                            nextRight = snapped.barIndex
                                                            if (g.isLong) nextStop = snapped.price.coerceIn(1e-8, (nextEntry - minGap).coerceAtLeast(1e-8))
                                                            else nextTarget = snapped.price.coerceIn(1e-8, (nextEntry - minGap).coerceAtLeast(1e-8))
                                                        }
                                                        3 -> {
                                                            nextLeft = snapped.barIndex
                                                            if (g.isLong) nextStop = snapped.price.coerceIn(1e-8, (nextEntry - minGap).coerceAtLeast(1e-8))
                                                            else nextTarget = snapped.price.coerceIn(1e-8, (nextEntry - minGap).coerceAtLeast(1e-8))
                                                        }
                                                        4 -> {
                                                            if (g.isLong) nextTarget = snapped.price.coerceAtLeast(nextEntry + minGap)
                                                            else nextStop = snapped.price.coerceAtLeast(nextEntry + minGap)
                                                        }
                                                        5 -> {
                                                            if (g.isLong) nextStop = snapped.price.coerceIn(1e-8, (nextEntry - minGap).coerceAtLeast(1e-8))
                                                            else nextTarget = snapped.price.coerceIn(1e-8, (nextEntry - minGap).coerceAtLeast(1e-8))
                                                        }
                                                        6 -> { nextLeft = snapped.barIndex }
                                                        7 -> { nextRight = snapped.barIndex }
                                                        8 -> {
                                                            nextEntry = if (g.isLong) {
                                                                snapped.price.coerceIn(nextStop + minGap, (nextTarget - minGap).coerceAtLeast(nextStop + minGap))
                                                            } else {
                                                                snapped.price.coerceIn(nextTarget + minGap, (nextStop - minGap).coerceAtLeast(nextTarget + minGap))
                                                            }
                                                        }
                                                    }
                                                    val finalL = min(nextLeft, nextRight)
                                                    val finalR = max(nextLeft, nextRight)
                                                    listOf(
                                                        ChartPoint(finalL, nextEntry.coerceAtLeast(1e-8), timeForBarIndex(finalL, data, latestTimeframeMs)),
                                                        ChartPoint(finalR, nextTarget.coerceAtLeast(1e-8), timeForBarIndex(finalR, data, latestTimeframeMs)),
                                                        ChartPoint(finalR, nextStop.coerceAtLeast(1e-8), timeForBarIndex(finalR, data, latestTimeframeMs))
                                                    )
                                                } else {
                                                    startPts.mapIndexed { idx, pt ->
                                                        if (idx == hit.handleIndex) snapped else pt
                                                    }
                                                }
                                            } else {
                                                val dBar = curBar - startBar
                                                val dPrice = curPrice - startPrice
                                                val ratio = if (latestSettings.logScale && startPrice > 0) curPrice / startPrice else 1.0
                                                if ((hit.drawing.tool == DrawingTool.LONG_POS || hit.drawing.tool == DrawingTool.SHORT_POS) && startPts.size >= 2) {
                                                    val g = hit.drawing.copy(points = startPts).resolvedPositionGeometry()
                                                    fun shiftP(p: Double): Double = if (latestSettings.logScale && startPrice > 0) {
                                                        (p * ratio).coerceAtLeast(1e-8)
                                                    } else {
                                                        (p + dPrice).coerceAtLeast(1e-8)
                                                    }
                                                    val nL = g.leftBar + dBar
                                                    val nR = g.rightBar + dBar
                                                    listOf(
                                                        ChartPoint(nL, shiftP(g.entryPrice), timeForBarIndex(nL, data, latestTimeframeMs)),
                                                        ChartPoint(nR, shiftP(g.targetPrice), timeForBarIndex(nR, data, latestTimeframeMs)),
                                                        ChartPoint(nR, shiftP(g.stopPrice), timeForBarIndex(nR, data, latestTimeframeMs))
                                                    )
                                                } else {
                                                    startPts.map { pt ->
                                                        val nextP = if (latestSettings.logScale && startPrice > 0) {
                                                            (pt.price * ratio).coerceAtLeast(1e-8)
                                                        } else {
                                                            (pt.price + dPrice).coerceAtLeast(1e-8)
                                                        }
                                                        val nextBar = pt.barIndex + dBar
                                                        ChartPoint(nextBar, nextP, timeForBarIndex(nextBar, data, latestTimeframeMs))
                                                    }
                                                }
                                            }
                                            latestEdited = hit.drawing.copy(points = nextPts)
                                            activeEditDrawing = latestEdited
                                        }
                                            ch.consume()
                                        }
                                    } finally {
                                        drawingCrosshairPos = null
                                        isDraggingDrawing = false
                                    }
                                    if (drwMoved) {
                                        onDrawingUpdate(latestEdited)
                                    } else {
                                        activeEditDrawing = null
                                    }
                                    continue
                                }
                            }

                            // 6. Freehand Brush / Highlighter capture
                            if (!latestReplaySelecting && latestTool.isFreehand && downPos.x <= plotW && downPos.y <= mainH) {
                                if (latestSettings.drawingsLocked) {
                                    showLockedHint = true
                                    downChange.consume()
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        ev.changes.forEach { it.consume() }
                                        if (ev.changes.none { it.pressed }) break
                                    }
                                    continue
                                }
                                val freeTool = latestTool
                                val firstBar = idxAt(downPos.x, data.size, plotW)
                                val strokePts = mutableListOf(
                                    ChartPoint(firstBar, priceAt(downPos.y, lo, hi, mainH), timeForBarIndex(firstBar, data, latestTimeframeMs))
                                )
                                draftPoints = strokePts.toList()
                                drawingCrosshairPos = Offset(downPos.x.coerceIn(0f, plotW), downPos.y.coerceIn(0f, mainH))
                                var lastPtPos = downPos
                                downChange.consume()
                                try {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val pressed = ev.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) break
                                        val ch = pressed[0]
                                        val pos = ch.position
                                        drawingCrosshairPos = Offset(pos.x.coerceIn(0f, plotW), pos.y.coerceIn(0f, mainH))
                                        if (pos.x <= plotW && pos.y <= mainH && hypot(pos.x - lastPtPos.x, pos.y - lastPtPos.y) >= 6f) {
                                            val bIdx = idxAt(pos.x, data.size, plotW)
                                            strokePts.add(ChartPoint(bIdx, priceAt(pos.y, lo, hi, mainH), timeForBarIndex(bIdx, data, latestTimeframeMs)))
                                            draftPoints = strokePts.toList()
                                            lastPtPos = pos
                                        }
                                        ch.consume()
                                    }
                                } finally {
                                    drawingCrosshairPos = null
                                }
                                if (strokePts.size >= 2) {
                                    onDrawingAdd(freeTool, strokePts)
                                }
                                draftPoints = emptyList()
                                continue
                            }

                            // 7. Interactive drag-or-tap placement for 1-point, 2-point & multi-point drawing tools
                            if (!latestReplaySelecting && latestTool.requiredPoints >= 1 && downPos.x <= plotW && downPos.y <= mainH) {
                                if (latestSettings.drawingsLocked) {
                                    showLockedHint = true
                                    downChange.consume()
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        ev.changes.forEach { it.consume() }
                                        if (ev.changes.none { it.pressed }) break
                                    }
                                    continue
                                }
                                val drawTool = latestTool
                                val req = drawTool.requiredPoints
                                val basePts = draftPoints
                                val startPt = snapPoint(idxAt(downPos.x, data.size, plotW), priceAt(downPos.y, lo, hi, mainH), data)
                                var toolMoved = false
                                var toolMulti = false
                                var latestCurPt = startPt

                                if (req == 1 || basePts.isNotEmpty()) {
                                    draftPoints = basePts + startPt
                                }
                                drawingCrosshairPos = Offset(downPos.x.coerceIn(0f, plotW), downPos.y.coerceIn(0f, mainH))
                                downChange.consume()
                                try {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val pressed = ev.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) break
                                        if (pressed.size >= 2) {
                                            toolMulti = true
                                            drawingCrosshairPos = null
                                            draftPoints = basePts
                                            pressed.forEach { it.consume() }
                                            continue
                                        }
                                        if (!toolMulti) {
                                            val ch = pressed[0]
                                            if (hypot(ch.position.x - downPos.x, ch.position.y - downPos.y) > 8.dp.toPx()) {
                                                toolMoved = true
                                            }
                                            val curX = ch.position.x.coerceIn(0f, plotW)
                                            val curY = ch.position.y.coerceIn(4f, mainH - 4f)
                                            drawingCrosshairPos = Offset(curX, curY)
                                            val curPt = snapPoint(idxAt(curX, data.size, plotW), priceAt(curY, lo, hi, mainH), data)
                                            latestCurPt = curPt
                                            if (toolMoved || req == 1 || basePts.isNotEmpty()) {
                                                draftPoints = if (basePts.isEmpty()) {
                                                    if (req == 1) listOf(curPt) else listOf(startPt, curPt)
                                                } else {
                                                    basePts + curPt
                                                }
                                            }
                                            ch.consume()
                                        }
                                    }
                                } finally {
                                    drawingCrosshairPos = null
                                }
                                if (!toolMulti) {
                                    when {
                                        req == 1 -> {
                                            val finalPts = listOf(latestCurPt)
                                            autoSelectNextAdded = !latestSettings.stayInDrawingMode
                                            onDrawingAdd(drawTool, finalPts)
                                            draftPoints = emptyList()
                                        }
                                        basePts.isEmpty() && req == 2 -> {
                                            if (toolMoved && draftPoints.size == 2) {
                                                autoSelectNextAdded = !latestSettings.stayInDrawingMode
                                                onDrawingAdd(drawTool, draftPoints)
                                                draftPoints = emptyList()
                                            } else if (!toolMoved && System.currentTimeMillis() - downTime < 380L) {
                                                draftPoints = listOf(startPt)
                                            } else {
                                                draftPoints = emptyList()
                                            }
                                        }
                                        else -> {
                                            val nextPts = basePts + latestCurPt
                                            if (nextPts.size >= req) {
                                                autoSelectNextAdded = !latestSettings.stayInDrawingMode
                                                onDrawingAdd(drawTool, nextPts)
                                                draftPoints = emptyList()
                                            } else {
                                                draftPoints = nextPts
                                            }
                                        }
                                    }
                                }
                                continue
                            }

                            // 8. Check if grabbing active touch crosshair
                            var grabbingXh = false
                            if (xhOn && currentXh != null && isCursorTool && downPos.x <= plotW) {
                                val xhX = xOf(currentXh.barIndex, data.size, plotW)
                                if (abs(downPos.x - xhX) <= 32.dp.toPx() || abs(downPos.y - currentXh.screenY) <= 32.dp.toPx()) {
                                    grabbingXh = true
                                }
                            }

                            // 9. Main pointer tracking loop (damped pinch zoom + calm, controlled pan)
                            var moved = false
                            var multiTouch = false
                            var prevCentroid = downPos
                            var prevSpanX = 0f
                            var prevSpanY = 0f
                            val minPinchSpan = 48.dp.toPx()
                            val maxFrameDelta = 28.dp.toPx()
                            val panSensitivity = 0.72f

                            while (true) {
                                val ev = awaitPointerEvent()
                                val pressed = ev.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                if (pressed.size >= 2) {
                                    val p0 = pressed[0].position
                                    val p1 = pressed[1].position
                                    val centroid = Offset((p0.x + p1.x) * 0.5f, (p0.y + p1.y) * 0.5f)
                                    val spanX = abs(p1.x - p0.x)
                                    val spanY = abs(p1.y - p0.y)
                                    if (!multiTouch) {
                                        multiTouch = true
                                        grabbingXh = false
                                        prevCentroid = centroid
                                        prevSpanX = spanX
                                        prevSpanY = spanY
                                    } else {
                                        val focalIdx = idxAt(prevCentroid.x, data.size, plotW)
                                        val prevDist = hypot(prevSpanX, prevSpanY)
                                        val curDist = hypot(spanX, spanY)
                                        if (prevDist > minPinchSpan && curDist > minPinchSpan) {
                                            val isPureVerticalPinch = spanY > spanX * 1.85f && prevSpanY > minPinchSpan
                                            if (isPureVerticalPinch) {
                                                val (curLo, curHi) = computeRange(data, plotW)
                                                val mid = (curLo + curHi) * 0.5
                                                val rawRatio = (prevSpanY / spanY).toDouble()
                                                val dampedRatio = rawRatio.pow(0.55).coerceIn(0.95, 1.05)
                                                val nextHalf = ((curHi - curLo) * 0.5 * dampedRatio).coerceAtLeast(1e-9)
                                                manualPriceLo = if (latestSettings.logScale) max(1e-8, mid - nextHalf) else mid - nextHalf
                                                manualPriceHi = max((manualPriceLo ?: 0.0) + 1e-8, mid + nextHalf)
                                                userInteractedViewport = true
                                            } else {
                                                val rawZoom = (curDist / prevDist).toDouble()
                                                val dampedZoom = rawZoom.pow(0.65).toFloat().coerceIn(0.94f, 1.06f)
                                                barSpacing = (barSpacing * dampedZoom).coerceIn(minBarSpacing, maxBarSpacing)
                                                userInteractedViewport = true
                                            }
                                        }
                                        val rightBarAfter = focalIdx + (plotW - centroid.x) / barSpacing
                                        rightOffsetBars = (rightBarAfter - (data.size - 1)).coerceIn(-data.size + 4f, 60f)
                                        userInteractedViewport = true

                                        val dyC = ((centroid.y - prevCentroid.y) * panSensitivity).coerceIn(-maxFrameDelta, maxFrameDelta)
                                        if ((manualPriceLo != null && manualPriceHi != null) || !latestSettings.autoScale) {
                                            val (curLo, curHi) = computeRange(data, plotW)
                                            val span = (curHi - curLo).coerceAtLeast(1e-9)
                                            val shift = (dyC.toDouble() / mainH) * span
                                            val nextLo = if (latestSettings.logScale) max(1e-8, curLo + shift) else curLo + shift
                                            val nextHi = max(nextLo + 1e-8, curHi + shift)
                                            manualPriceLo = nextLo
                                            manualPriceHi = nextHi
                                            userInteractedViewport = true
                                        }
                                        prevCentroid = centroid
                                        prevSpanX = spanX
                                        prevSpanY = spanY
                                    }
                                    pressed.forEach { it.consume() }
                                } else {
                                    val ch = pressed[0]
                                    val pos = ch.position
                                    if (!multiTouch) {
                                        if (!moved && hypot(pos.x - downPos.x, pos.y - downPos.y) > panTouchSlop) {
                                            moved = true
                                            prevCentroid = pos
                                        } else if (grabbingXh) {
                                            val cx = pos.x.coerceIn(0f, plotW)
                                            val cy = pos.y.coerceIn(0f, mainH)
                                            val idx = idxAt(cx, data.size, plotW)
                                            val (curLo, curHi) = computeRange(data, plotW)
                                            val p = if (cy <= mainH) priceAt(cy, curLo, curHi, mainH) else null
                                            xhPos = CrosshairPos(idx, p, cy)
                                            val roundIdx = idx.roundToInt().coerceIn(0, data.size - 1)
                                            onCrosshairBarChanged(roundIdx)
                                            prevCentroid = pos
                                        } else if (moved) {
                                            val downOscIdx = if (downPos.x <= plotW && downPos.y > mainH && downPos.y < totalH - timeH) {
                                                oscTops.indices.firstOrNull { idx ->
                                                    downPos.y >= oscTops[idx] && downPos.y <= oscTops[idx] + oscHeightsList[idx]
                                                }
                                            } else null
                                            val canPanChart = isCursorTool || latestTool == DrawingTool.ERASER || latestSettings.drawingsLocked
                                            if (canPanChart) {
                                                val rawDx = (pos.x - prevCentroid.x).coerceIn(-maxFrameDelta, maxFrameDelta)
                                                val rawDy = (pos.y - prevCentroid.y).coerceIn(-maxFrameDelta, maxFrameDelta)
                                                val dx = rawDx * panSensitivity
                                                val dy = rawDy * panSensitivity
                                                // Finger right (dx > 0) -> candles move right -> rightOffsetBars decreases
                                                rightOffsetBars = (rightOffsetBars - dx / barSpacing).coerceIn(-data.size + 4f, 60f)
                                                userInteractedViewport = true
                                                if (downOscIdx != null) {
                                                    val osc = activeOscList[downOscIdx]
                                                    val paneH = oscHeightsList[downOscIdx].coerceAtLeast(40f)
                                                    val isVerticalIntent = oscManualRanges.containsKey(osc.config.id) || abs(rawDy) > abs(rawDx) * 1.25f
                                                    if (isVerticalIntent) {
                                                        val (curLo, curHi) = oscManualRanges[osc.config.id] ?: computeOscAutoBounds(osc)
                                                        val span = (curHi - curLo).coerceAtLeast(1e-6)
                                                        val shift = (dy.toDouble() / paneH) * span
                                                        oscManualRanges = oscManualRanges + (osc.config.id to ((curLo + shift) to (curHi + shift)))
                                                    }
                                                } else if ((manualPriceLo != null && manualPriceHi != null) || !latestSettings.autoScale) {
                                                    val (curLo, curHi) = computeRange(data, plotW)
                                                    val span = (curHi - curLo).coerceAtLeast(1e-9)
                                                    val shift = (dy.toDouble() / mainH) * span
                                                    val nextLo = if (latestSettings.logScale) max(1e-8, curLo + shift) else curLo + shift
                                                    val nextHi = max(nextLo + 1e-8, curHi + shift)
                                                    manualPriceLo = nextLo
                                                    manualPriceHi = nextHi
                                                }
                                            }
                                            prevCentroid = pos
                                        }
                                    }
                                    ch.consume()
                                }
                            }

                            // 10. Pointer up tap handling
                            val elapsed = System.currentTimeMillis() - downTime
                            if (latestReplaySelecting && !moved && !multiTouch && !grabbingXh && elapsed < 360 &&
                                downPos.x <= plotW && downPos.y < totalH - timeH
                            ) {
                                val nextIdx = idxAt(downPos.x, data.size, plotW).roundToInt().coerceIn(replayMinBar, data.lastIndex)
                                latestOnReplayPreviewBarChanged?.invoke(nextIdx)
                            } else if (!moved && !multiTouch && !grabbingXh && elapsed < 360 && downPos.x <= plotW && downPos.y <= mainH) {
                                val tool = latestTool
                                val (tapLo, tapHi) = computeRange(data, plotW)
                                if (tool == DrawingTool.ERASER) {
                                    if (latestSettings.drawingsLocked) {
                                        showLockedHint = true
                                    } else {
                                        val hit = findHitDrawing(
                                            pos = downPos,
                                            drawings = latestDrawings,
                                            selectedId = null,
                                            handleTol = 32.dp.toPx(),
                                            bodyTol = 26.dp.toPx(),
                                            plotW = plotW,
                                            mainH = mainH,
                                            xOf = { idx -> xOf(idx, data.size, plotW) },
                                            yOf = { p -> yOf(p, tapLo, tapHi, mainH) }
                                        )
                                        if (hit != null) {
                                            if (hit.drawing.locked) {
                                                selectedDrawingId = hit.drawing.id
                                                showLockedHint = true
                                            } else {
                                                if (selectedDrawingId == hit.drawing.id) selectedDrawingId = null
                                                onDrawingDelete(hit.drawing.id)
                                            }
                                        }
                                    }
                                } else if (isCursorTool) {
                                    val hitOverlayBadgeId = if (latestOnIndicatorClick != null) {
                                        overlayBadgeBounds.entries.firstOrNull { (_, r) ->
                                            downPos.x in (r.left - 4.dp.toPx())..(r.right + 4.dp.toPx()) &&
                                                downPos.y in (r.top - 4.dp.toPx())..(r.bottom + 4.dp.toPx())
                                        }?.key
                                    } else null
                                    val hitBadgeOverlay = hitOverlayBadgeId?.let { id ->
                                        latestOverlays.firstOrNull { it.config.id == id && it.config.visible }
                                    }
                                    if (hitBadgeOverlay != null) {
                                        selectedDrawingId = null
                                        latestOnIndicatorClick?.invoke(hitBadgeOverlay.config)
                                    } else {
                                        val hit = if (!latestSettings.drawingsHidden) {
                                            findHitDrawing(
                                                pos = downPos,
                                                drawings = latestDrawings,
                                                selectedId = selectedDrawingId,
                                                handleTol = 32.dp.toPx(),
                                                bodyTol = 26.dp.toPx(),
                                                plotW = plotW,
                                                mainH = mainH,
                                                xOf = { idx -> xOf(idx, data.size, plotW) },
                                                yOf = { p -> yOf(p, tapLo, tapHi, mainH) }
                                            )
                                        } else null

                                        if (hit != null) {
                                            selectedDrawingId = hit.drawing.id
                                        } else {
                                            val hitOverlayLine = if (latestOnIndicatorClick != null) {
                                                findHitOverlayIndicator(
                                                    pos = downPos,
                                                    overlays = latestOverlays,
                                                    candleCount = data.size,
                                                    plotW = plotW,
                                                    mainH = mainH,
                                                    barSpacing = barSpacing,
                                                    rightOffsetBars = rightOffsetBars,
                                                    priceLo = tapLo,
                                                    priceHi = tapHi,
                                                    logScale = latestSettings.logScale,
                                                    tolPx = 12.dp.toPx()
                                                )
                                            } else null

                                            if (hitOverlayLine != null) {
                                                selectedDrawingId = null
                                                latestOnIndicatorClick?.invoke(hitOverlayLine.config)
                                            } else {
                                                selectedDrawingId = null
                                                if (latestSettings.crosshairMode != CrosshairMode.OFF) {
                                                    val now = System.currentTimeMillis()
                                                    if (now - lastTapTime < 340L && hypot(downPos.x - lastTapPos.x, downPos.y - lastTapPos.y) < 36.dp.toPx()) {
                                                        lastTapTime = 0L
                                                        if (xhOn) {
                                                            xhOn = false
                                                            xhPos = null
                                                            showXhHint = false
                                                            onCrosshairBarChanged(null)
                                                        } else {
                                                            val idx = idxAt(downPos.x, data.size, plotW)
                                                            val p = priceAt(downPos.y, tapLo, tapHi, mainH)
                                                            xhPos = CrosshairPos(idx, p, downPos.y)
                                                            xhOn = true
                                                            showXhHint = true
                                                            onCrosshairBarChanged(idx.roundToInt().coerceIn(0, data.size - 1))
                                                        }
                                                    } else {
                                                        lastTapTime = now
                                                        lastTapPos = downPos
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else if (!moved && !multiTouch && !grabbingXh && elapsed < 360 &&
                                downPos.x <= plotW && downPos.y > mainH && downPos.y < (totalH - timeH)
                            ) {
                                val oscIdx = oscTops.indices.firstOrNull { idx ->
                                    downPos.y >= oscTops[idx] && downPos.y <= oscTops[idx] + oscHeightsList[idx]
                                }
                                if (oscIdx != null) {
                                    val paneTop = oscTops[oscIdx]
                                    val oscCfg = activeOscList[oscIdx].config
                                    val bounds = oscBadgeBounds[oscCfg.id]
                                    val indRightX = bounds?.first ?: 180.dp.toPx()
                                    val paneRightX = bounds?.second ?: (indRightX + 76.dp.toPx())
                                    if (downPos.y - paneTop <= 32.dp.toPx() && downPos.x <= paneRightX) {
                                        if (downPos.x > indRightX && latestOnPaneCustomizeClick != null) {
                                            latestOnPaneCustomizeClick?.invoke(oscCfg)
                                        } else {
                                            latestOnIndicatorClick?.invoke(oscCfg)
                                        }
                                    } else {
                                        val now = System.currentTimeMillis()
                                        if (now - lastTapTime < 340L && hypot(downPos.x - lastTapPos.x, downPos.y - lastTapPos.y) < 36.dp.toPx()) {
                                            lastTapTime = 0L
                                            oscManualRanges = oscManualRanges - oscCfg.id
                                        } else {
                                            lastTapTime = now
                                            lastTapPos = downPos
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            overlayBadgeBounds.clear()
            oscBadgeBounds.clear()
            if (displayCandles.isEmpty()) return@Canvas

            val axisW = axisWidthDp.toPx()
            val timeH = (if (compactMode) 18 else 24).dp.toPx()
            val plotW = (size.width - axisW).coerceAtLeast(80f)
            val totalH = size.height
            val activeOsc = oscillators.filter { it.config.visible }
            val oscHeights = computeOscPaneHeightsPx(
                totalH = totalH,
                timeH = timeH,
                activeOsc = activeOsc,
                livePaneRatios = livePaneRatios,
                minMainH = 68.dp.toPx(),
                minPaneH = 38.dp.toPx()
            )
            val oscCount = activeOsc.size
            val mainH = (totalH - timeH - oscHeights.sum()).coerceAtLeast(68.dp.toPx())

            val rightBar = (displayCandles.size - 1).toFloat() + rightOffsetBars
            val visibleBars = (plotW / barSpacing).coerceAtLeast(3f)
            val leftBar = rightBar - visibleBars
            val loIdx = max(0, leftBar.toInt())
            val hiIdx = min(displayCandles.size - 1, rightBar.toInt() + 1)

            var maxVol = 0.0
            for (i in loIdx..hiIdx) {
                maxVol = max(maxVol, displayCandles[i].v)
            }
            val (priceLo, priceHi) = run {
                val mLo = manualPriceLo
                val mHi = manualPriceHi
                if (mLo != null && mHi != null && mLo.isFinite() && mHi.isFinite() && mHi > mLo) {
                    mLo to mHi
                } else {
                    computeVisiblePriceRange(
                        data = displayCandles,
                        plotW = plotW,
                        barSpacing = barSpacing,
                        rightOffsetBars = rightOffsetBars,
                        logScale = settings.logScale
                    )
                }
            }

            fun xOf(idx: Float): Float = plotW - (rightBar - idx) * barSpacing
            fun yOf(price: Double): Float {
                if (settings.logScale && priceLo > 0 && priceHi > priceLo) {
                    val lLo = ln(priceLo); val lHi = ln(priceHi); val lP = ln(max(price, 1e-9))
                    return mainH - (((lP - lLo) / (lHi - lLo)) * mainH).toFloat()
                }
                val span = (priceHi - priceLo).coerceAtLeast(1e-9)
                return mainH - (((price - priceLo) / span) * mainH).toFloat()
            }

            val targetTickCount = (mainH / 26.dp.toPx()).roundToInt().coerceIn(if (compactMode) 4 else 6, 22)
            val niceTicks = computeNicePriceTicks(
                lo = priceLo,
                hi = priceHi,
                targetCount = targetTickCount,
                logScale = settings.logScale
            )

            // 0. Per-pane background fills (drawn under vertical grid lines)
            if (activeOsc.isNotEmpty()) {
                var bgY = mainH
                activeOsc.forEachIndexed { idx, osc ->
                    val ph = oscHeights[idx]
                    val bgHex = osc.config.paneBgColorHex
                    val bgAlpha = osc.config.paneBgAlpha.coerceIn(0f, 0.9f)
                    val bgCol = if (bgHex != 0L) Color(bgHex).copy(alpha = bgAlpha) else palette.surface.copy(alpha = bgAlpha)
                    drawRect(
                        color = bgCol,
                        topLeft = Offset(0f, bgY),
                        size = Size(size.width, ph)
                    )
                    bgY += ph
                }
            }

            // 1. Grid lines (crisp, high-visibility H/V grid clipped to chart plot area)
            val baseGridColor = when {
                settings.gridColorHex != 0L -> Color(settings.gridColorHex)
                palette.isDark -> Color(0xFF343B4E)
                else -> Color(0xFFCBD5E1)
            }
            val gridColor = baseGridColor.copy(alpha = settings.gridAlpha.coerceIn(0.15f, 1f))
            val gridStroke = max(1.4f, 0.85.dp.toPx())
            val gridEffect = if (settings.gridDashed) PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) else null

            if (settings.showGrid) {
                if (settings.gridShowHorizontal) {
                    clipRect(left = 0f, top = 0f, right = plotW, bottom = mainH) {
                        if (niceTicks.isNotEmpty()) {
                            for (tick in niceTicks) {
                                val gy = yOf(tick)
                                if (gy in 2f..(mainH - 2f)) {
                                    drawLine(
                                        color = gridColor,
                                        start = Offset(0f, gy),
                                        end = Offset(plotW, gy),
                                        strokeWidth = gridStroke,
                                        pathEffect = gridEffect
                                    )
                                }
                            }
                        } else {
                            val gridRows = if (compactMode) 5 else 8
                            for (r in 1 until gridRows) {
                                val gy = mainH * r / gridRows
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, gy),
                                    end = Offset(plotW, gy),
                                    strokeWidth = gridStroke,
                                    pathEffect = gridEffect
                                )
                            }
                        }
                    }
                }
                if (settings.gridShowVertical) {
                    clipRect(left = 0f, top = 0f, right = plotW, bottom = totalH - timeH) {
                        val stepBars = max(1, (visibleBars / (if (compactMode) 3.5f else 5f)).roundToInt())
                        var b = ((loIdx / stepBars) * stepBars)
                        while (b <= hiIdx) {
                            val gx = xOf(b.toFloat())
                            if (gx in 1f..(plotW - 1f)) {
                                drawLine(
                                    color = gridColor,
                                    start = Offset(gx, 0f),
                                    end = Offset(gx, totalH - timeH),
                                    strokeWidth = gridStroke,
                                    pathEffect = gridEffect
                                )
                            }
                            b += stepBars
                        }
                    }
                }
            }

            // 2-5. Main Plot Region: Volume, Candles/Line/Area, Overlays, Drawings (STRICTLY clipped to 0..plotW, 0..mainH)
            clipRect(left = 0f, top = 0f, right = plotW, bottom = mainH) {
                // 1b. Pine Script overlay bgcolor() bands behind candles
                for (ind in overlays) {
                    if (!ind.config.visible || ind.bgColors.isEmpty()) continue
                    for (i in loIdx..hiIdx) {
                        val bg = ind.bgColors.getOrNull(i) ?: continue
                        val x = xOf(i.toFloat())
                        drawRect(
                            color = Color(bg),
                            topLeft = Offset(x - barSpacing / 2f, 0f),
                            size = Size(barSpacing + 0.5f, mainH)
                        )
                    }
                }

                // 2. Volume bars
                if (settings.showVolume && maxVol > 0.0) {
                    val volMaxH = mainH * 0.17f
                    val barW = max(1.0f, barSpacing * 0.62f)
                    for (i in loIdx..hiIdx) {
                        val c = displayCandles[i]
                        val x = xOf(i.toFloat())
                        if (x < -barW || x > plotW + barW) continue
                        val vh = ((c.v / maxVol) * volMaxH).toFloat()
                        val col = if (c.c >= c.o) bullColor.copy(alpha = 0.25f) else bearColor.copy(alpha = 0.25f)
                        drawRect(col, Offset(x - barW / 2f, mainH - vh), Size(barW, vh))
                    }
                }

                // 3. Candlesticks / Hollow / Heikin Ashi / OHLC / Line / Area
                val bodyW = max(1.1f, barSpacing * 0.66f)
                when (chartType) {
                    ChartType.CANDLES, ChartType.HOLLOW, ChartType.HEIKIN_ASHI -> {
                        for (i in loIdx..hiIdx) {
                            val c = displayCandles[i]
                            val x = xOf(i.toFloat())
                            if (x < -bodyW || x > plotW + bodyW) continue
                            val up = c.c >= c.o
                            val col = if (up) bullColor else bearColor
                            val yH = yOf(c.h)
                            val yL = yOf(c.l)
                            val yO = yOf(c.o)
                            val yC = yOf(c.c)
                            drawLine(col, Offset(x, yH), Offset(x, yL), strokeWidth = max(1.0f, bodyW * 0.14f))
                            val top = min(yO, yC)
                            val h = max(1.5f, abs(yC - yO))
                            if (chartType == ChartType.HOLLOW && up) {
                                drawRect(palette.bg, Offset(x - bodyW / 2f, top), Size(bodyW, h))
                                drawRect(col, Offset(x - bodyW / 2f, top), Size(bodyW, h), style = Stroke(1.8f))
                            } else {
                                drawRect(col, Offset(x - bodyW / 2f, top), Size(bodyW, h))
                            }
                        }
                    }
                    ChartType.BARS -> {
                        val tick = max(2f, bodyW * 0.45f)
                        for (i in loIdx..hiIdx) {
                            val c = displayCandles[i]
                            val x = xOf(i.toFloat())
                            if (x < -tick || x > plotW + tick) continue
                            val col = if (c.c >= c.o) bullColor else bearColor
                            drawLine(col, Offset(x, yOf(c.h)), Offset(x, yOf(c.l)), strokeWidth = 2f)
                            drawLine(col, Offset(x - tick, yOf(c.o)), Offset(x, yOf(c.o)), strokeWidth = 2f)
                            drawLine(col, Offset(x, yOf(c.c)), Offset(x + tick, yOf(c.c)), strokeWidth = 2f)
                        }
                    }
                    ChartType.LINE, ChartType.AREA -> {
                        reusableLinePath.reset()
                        reusableAreaPath.reset()
                        var started = false
                        var firstX = 0f
                        var lastX = 0f
                        for (i in loIdx..hiIdx) {
                            val x = xOf(i.toFloat())
                            val y = yOf(displayCandles[i].c)
                            if (!started) {
                                reusableLinePath.moveTo(x, y)
                                reusableAreaPath.moveTo(x, mainH)
                                reusableAreaPath.lineTo(x, y)
                                firstX = x
                                started = true
                            } else {
                                reusableLinePath.lineTo(x, y)
                                reusableAreaPath.lineTo(x, y)
                            }
                            lastX = x
                        }
                        if (started) {
                            if (chartType == ChartType.AREA) {
                                reusableAreaPath.lineTo(lastX, mainH)
                                reusableAreaPath.lineTo(firstX, mainH)
                                reusableAreaPath.close()
                                drawPath(
                                    reusableAreaPath,
                                    Brush.verticalGradient(
                                        listOf(palette.accent.copy(alpha = 0.35f), palette.accent.copy(alpha = 0.02f)),
                                        0f,
                                        mainH
                                    )
                                )
                            }
                            drawPath(reusableLinePath, palette.accent, style = Stroke(width = 2.4f, cap = StrokeCap.Round))
                        }
                    }
                }

                // 4. Overlay Indicators
                for (ind in overlays) {
                    if (!ind.config.visible) continue
                    val ms = ind.marketStructure
                    if (ms != null) {
                        drawMarketStructureOverlay(
                            result = ms,
                            config = ind.config.marketStructure,
                            decimals = decimals,
                            compactMode = compactMode,
                            loIdx = loIdx,
                            hiIdx = hiIdx,
                            plotW = plotW,
                            mainH = mainH,
                            palette = palette,
                            textMeasurer = textMeasurer,
                            textCache = textCache,
                            xOf = ::xOf,
                            yOf = ::yOf
                        )
                        continue
                    }
                    for (line in ind.lines) {
                        val lineCol = Color(line.colorHex)
                        if (line.markerType != IndicatorMarkerType.NONE) {
                            val isUp = line.markerType == IndicatorMarkerType.CROSS_UP
                            val markerCol = if (isUp) bullColor else bearColor
                            val ms = max(4.5.dp.toPx(), min(7.dp.toPx(), barSpacing * 0.34f))
                            for (i in loIdx..hiIdx) {
                                val v = line.data.getOrNull(i) ?: continue
                                val x = xOf(i.toFloat())
                                val y = yOf(v)
                                if (y in 0f..mainH && x in 0f..plotW) {
                                    val cy = if (isUp) y + ms * 0.9f else y - ms * 0.9f
                                    val tri = Path().apply {
                                        if (isUp) {
                                            moveTo(x, cy - ms * 0.75f)
                                            lineTo(x - ms * 0.68f, cy + ms * 0.55f)
                                            lineTo(x + ms * 0.68f, cy + ms * 0.55f)
                                        } else {
                                            moveTo(x, cy + ms * 0.75f)
                                            lineTo(x - ms * 0.68f, cy - ms * 0.55f)
                                            lineTo(x + ms * 0.68f, cy - ms * 0.55f)
                                        }
                                        close()
                                    }
                                    drawPath(tri, markerCol)
                                    drawPath(tri, palette.bg, style = Stroke(width = 1f))
                                }
                            }
                        } else if (line.isCross) {
                            val r = max(2.5f, min(5f, barSpacing * 0.22f))
                            val strokeW = max(1.3f, 1.1.dp.toPx())
                            for (i in loIdx..hiIdx) {
                                val v = line.data.getOrNull(i) ?: continue
                                val x = xOf(i.toFloat())
                                val y = yOf(v)
                                if (y in 0f..mainH && x in 0f..plotW) {
                                    val c = line.barColorHexes?.getOrNull(i)?.let { Color(it) } ?: lineCol
                                    drawLine(c, Offset(x - r, y), Offset(x + r, y), strokeWidth = strokeW)
                                    drawLine(c, Offset(x, y - r), Offset(x, y + r), strokeWidth = strokeW)
                                }
                            }
                        } else if (line.isDots) {
                            val r = max(2f, min(4f, barSpacing * 0.16f))
                            for (i in loIdx..hiIdx) {
                                val v = line.data.getOrNull(i) ?: continue
                                val x = xOf(i.toFloat())
                                val y = yOf(v)
                                if (y in 0f..mainH && x in 0f..plotW) {
                                    val c = line.barColorHexes?.getOrNull(i)?.let { Color(it) } ?: lineCol
                                    drawCircle(c, radius = r, center = Offset(x, y))
                                }
                            }
                        } else {
                            reusableLinePath.reset()
                            var started = false
                            var prevY = 0f
                            for (i in loIdx..hiIdx) {
                                val v = line.data.getOrNull(i)
                                if (v == null) {
                                    started = false
                                    continue
                                }
                                val x = xOf(i.toFloat())
                                val y = yOf(v)
                                if (!started) {
                                    reusableLinePath.moveTo(x, y)
                                    started = true
                                } else {
                                    if (line.isStepLine) {
                                        reusableLinePath.lineTo(x, prevY)
                                    }
                                    reusableLinePath.lineTo(x, y)
                                }
                                prevY = y
                            }
                            if (started) {
                                val strokePx = line.lineWidthDp?.dp?.toPx()
                                    ?: if (line.isDashed) max(1.6f, 1.05.dp.toPx()) else max(2.2f, 1.3.dp.toPx())
                                drawPath(
                                    reusableLinePath,
                                    lineCol,
                                    style = Stroke(
                                        width = strokePx,
                                        cap = StrokeCap.Round,
                                        pathEffect = if (line.isDashed) PathEffect.dashPathEffect(floatArrayOf(10f, 6f)) else null
                                    )
                                )
                            }
                        }
                    }

                    // 4b. Pine Script plotshape / strategy markers
                    if (ind.shapes.isNotEmpty()) {
                        val ms = max(4.5.dp.toPx(), min(7.5.dp.toPx(), barSpacing * 0.36f))
                        for (sh in ind.shapes) {
                            if (sh.barIndex !in loIdx..hiIdx) continue
                            val candle = displayCandles.getOrNull(sh.barIndex) ?: continue
                            val sx = xOf(sh.barIndex.toFloat())
                            if (sx !in 0f..plotW) continue
                            val sy = when (sh.location) {
                                com.example.model.PineShapeLocation.ABOVE_BAR -> yOf(candle.h) - ms * 1.45f
                                com.example.model.PineShapeLocation.BELOW_BAR -> yOf(candle.l) + ms * 1.45f
                                com.example.model.PineShapeLocation.TOP -> ms * 1.8f
                                com.example.model.PineShapeLocation.BOTTOM -> mainH - ms * 1.8f
                                com.example.model.PineShapeLocation.ABSOLUTE -> sh.price?.let { yOf(it) } ?: yOf(candle.c)
                            }
                            if (sy !in 0f..mainH) continue
                            val scol = Color(sh.colorHex)
                            when (sh.style) {
                                com.example.model.PineShapeStyle.TRIANGLE_UP -> {
                                    val tri = Path().apply {
                                        moveTo(sx, sy - ms * 0.8f)
                                        lineTo(sx - ms * 0.72f, sy + ms * 0.55f)
                                        lineTo(sx + ms * 0.72f, sy + ms * 0.55f)
                                        close()
                                    }
                                    drawPath(tri, scol)
                                    drawPath(tri, palette.bg, style = Stroke(width = 1f))
                                }
                                com.example.model.PineShapeStyle.TRIANGLE_DOWN -> {
                                    val tri = Path().apply {
                                        moveTo(sx, sy + ms * 0.8f)
                                        lineTo(sx - ms * 0.72f, sy - ms * 0.55f)
                                        lineTo(sx + ms * 0.72f, sy - ms * 0.55f)
                                        close()
                                    }
                                    drawPath(tri, scol)
                                    drawPath(tri, palette.bg, style = Stroke(width = 1f))
                                }
                                com.example.model.PineShapeStyle.DIAMOND -> {
                                    val d = Path().apply {
                                        moveTo(sx, sy - ms * 0.75f)
                                        lineTo(sx + ms * 0.65f, sy)
                                        lineTo(sx, sy + ms * 0.75f)
                                        lineTo(sx - ms * 0.65f, sy)
                                        close()
                                    }
                                    drawPath(d, scol)
                                }
                                com.example.model.PineShapeStyle.CROSS -> {
                                    drawLine(scol, Offset(sx - ms * 0.6f, sy - ms * 0.6f), Offset(sx + ms * 0.6f, sy + ms * 0.6f), strokeWidth = 1.8.dp.toPx())
                                    drawLine(scol, Offset(sx - ms * 0.6f, sy + ms * 0.6f), Offset(sx + ms * 0.6f, sy - ms * 0.6f), strokeWidth = 1.8.dp.toPx())
                                }
                                com.example.model.PineShapeStyle.CIRCLE -> {
                                    drawCircle(scol, radius = ms * 0.52f, center = Offset(sx, sy))
                                }
                                com.example.model.PineShapeStyle.LABEL_UP,
                                com.example.model.PineShapeStyle.LABEL_DOWN -> {
                                    val lbl = sh.text.ifBlank { if (sh.style == com.example.model.PineShapeStyle.LABEL_UP) "▲" else "▼" }
                                    val lm = textCache.getOrPut("pine_lbl:$lbl") {
                                        textMeasurer.measure(
                                            lbl,
                                            TextStyle(fontFamily = PlusJakartaSans, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color.White),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    val pw = lm.size.width + 8.dp.toPx()
                                    val ph = lm.size.height + 3.dp.toPx()
                                    drawRoundRect(
                                        color = scol,
                                        topLeft = Offset(sx - pw / 2f, sy - ph / 2f),
                                        size = Size(pw, ph),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                    )
                                    drawText(lm, topLeft = Offset(sx - lm.size.width / 2f, sy - lm.size.height / 2f))
                                }
                            }
                            if (sh.text.isNotBlank() &&
                                sh.style != com.example.model.PineShapeStyle.LABEL_UP &&
                                sh.style != com.example.model.PineShapeStyle.LABEL_DOWN
                            ) {
                                val lm = textCache.getOrPut("pine_txt:${sh.text}:${sh.colorHex}") {
                                    textMeasurer.measure(
                                        sh.text,
                                        TextStyle(fontFamily = PlusJakartaSans, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = scol),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                val ty = if (sh.location == com.example.model.PineShapeLocation.BELOW_BAR) {
                                    sy + ms * 0.7f
                                } else {
                                    sy - ms * 0.85f - lm.size.height
                                }
                                drawText(lm, topLeft = Offset(sx - lm.size.width / 2f, ty))
                            }
                        }
                    }
                }

                // 5. Drawings + Draft preview
                val visibleDrawings = if (settings.drawingsHidden) emptyList() else effectiveDrawings
                drawChartDrawings(
                    drawings = visibleDrawings,
                    selectedDrawingId = selectedDrawingId,
                    draftTool = if (draftPoints.isNotEmpty()) activeTool else null,
                    draftPoints = draftPoints,
                    draftColorHex = settings.drawingColorHex,
                    palette = palette,
                    plotW = plotW,
                    mainH = mainH,
                    barSpacing = barSpacing,
                    xOf = ::xOf,
                    yOf = ::yOf,
                    textMeasurer = textMeasurer,
                    decimals = decimals
                )
            }

            // 6. Right Price Axis Background Ticks (drawn beneath live price & alert tags)
            val paneDividerCol = if (palette.isDark) Color(0xFF454E66) else Color(0xFF94A3B8)
            val lastCandle = candles.last()
            val lastClose = lastCandle.c
            val lastUp = lastCandle.c >= lastCandle.o
            val rawLastY = yOf(lastClose)
            val liveOffScreenUp = rawLastY < 2f
            val liveOffScreenDown = rawLastY > mainH - 2f
            val lastY = rawLastY.coerceIn(8f, mainH - 8f)
            val showLiveCountdown = settings.showCountdown && !replayMode && !liveOffScreenUp && !liveOffScreenDown
            val liveTopBound = if (showLiveCountdown) {
                val pH = 17.dp.toPx()
                val tH = 16.dp.toPx()
                (lastY - pH / 2f).coerceIn(2f, (mainH - pH - tH - 2f).coerceAtLeast(2f))
            } else {
                lastY - 9.dp.toPx()
            }
            val liveBottomBound = if (showLiveCountdown) {
                val pH = 17.dp.toPx()
                val tH = 16.dp.toPx()
                val tTop = (lastY - pH / 2f).coerceIn(2f, (mainH - pH - tH - 2f).coerceAtLeast(2f))
                tTop + pH + tH
            } else {
                lastY + 9.dp.toPx()
            }

            val axisBaseFontSp = if (compactMode) 8.8f else 9.8f
            val axisMaxTextW = (axisW - 6.dp.toPx()).coerceAtLeast(24f)
            val axisStyle = TextStyle(
                fontFamily = JetBrainsMono,
                fontSize = axisBaseFontSp.sp,
                color = palette.muted
            )
            val posAxisTagH = if (compactMode) 13.5.dp.toPx() else 15.dp.toPx()
            val posAxisGap = 1.5.dp.toPx()
            val posAxisItems = if (settings.drawingsHidden) {
                emptyList()
            } else {
                resolvePositionAxisTags(
                    drawings = effectiveDrawings,
                    decimals = decimals,
                    mainH = mainH,
                    tagH = posAxisTagH,
                    gapPx = posAxisGap,
                    liveTopBound = liveTopBound,
                    liveBottomBound = liveBottomBound,
                    defaultEntryColor = if (palette.isDark) Color(0xFF4F596E) else Color(0xFF475569),
                    yOf = ::yOf
                )
            }
            val minTickGapPx = if (compactMode) 12.dp.toPx() else 13.dp.toPx()
            val edgeMarginPx = 2.dp.toPx()
            var lastDrawnTickY = Float.NEGATIVE_INFINITY
            val tickPrices = if (niceTicks.isNotEmpty()) {
                niceTicks
            } else {
                val fallbackRows = if (compactMode) 5 else 10
                (1 until fallbackRows).map { r ->
                    val gy = mainH * r / fallbackRows
                    if (settings.logScale && priceLo > 0) {
                        val lLo = ln(priceLo); val lHi = ln(priceHi)
                        exp(lLo + ((mainH - gy) / mainH) * (lHi - lLo))
                    } else {
                        priceLo + ((mainH - gy) / mainH) * (priceHi - priceLo)
                    }
                }
            }
            clipRect(left = plotW, top = 0f, right = size.width, bottom = mainH) {
                for (tick in tickPrices) {
                    val gy = yOf(tick)
                    if (gy < edgeMarginPx || gy > mainH - edgeMarginPx) continue
                    if (abs(gy - lastDrawnTickY) < minTickGapPx) continue
                    val label = if (compactUsd) {
                        ExchangeCatalogData.formatCompactUsd(tick)
                    } else {
                        ExchangeCatalogData.formatPriceWithSuffix(tick, decimals, valueSuffix)
                    }
                    val m = textMeasurer.measureSingleLineAxisTextCached(
                        cache = textCache,
                        text = label,
                        color = palette.muted,
                        baseFontSizeSp = axisBaseFontSp,
                        maxWidthPx = axisMaxTextW
                    )
                    val halfH = m.size.height * 0.45f
                    if (gy + halfH > liveTopBound && gy - halfH < liveBottomBound) continue
                    if (posAxisItems.any { item -> gy + halfH > item.drawTop && gy - halfH < item.drawTop + posAxisTagH }) continue
                    drawText(m, topLeft = Offset(plotW + 3.dp.toPx(), gy - m.size.height / 2f))
                    lastDrawnTickY = gy
                }
            }

            // 7. Live Price Line + Axis Tag + Candle Close Countdown
            val liveCol = if (lastUp) bullColor else bearColor
            if (rawLastY in 0f..mainH) {
                clipRect(left = 0f, top = 0f, right = plotW, bottom = mainH) {
                    drawLine(
                        color = liveCol.copy(alpha = 0.65f),
                        start = Offset(0f, rawLastY),
                        end = Offset(plotW, rawLastY),
                        strokeWidth = 1.3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )
                }
            }
            clipRect(left = plotW, top = 0f, right = size.width, bottom = mainH) {
                val formattedLast = if (compactUsd) {
                    ExchangeCatalogData.formatCompactUsd(lastClose)
                } else {
                    ExchangeCatalogData.formatPriceWithSuffix(lastClose, decimals, valueSuffix)
                }
                if (liveOffScreenUp || liveOffScreenDown) {
                    val arrowPrefix = if (liveOffScreenUp) "▲ " else "▼ "
                    drawAxisTag(
                        textMeasurer = textMeasurer,
                        label = "$arrowPrefix$formattedLast",
                        y = if (liveOffScreenUp) 11.dp.toPx() else mainH - 11.dp.toPx(),
                        plotW = plotW,
                        axisW = axisW,
                        mainH = mainH,
                        bg = liveCol.copy(alpha = 0.9f),
                        fg = Color(0xFFFFFFFF)
                    )
                } else if (showLiveCountdown) {
                    val countdown = formatCandleCountdown(lastCandle.t, timeframe.ms, nowMs)
                    drawAxisLivePriceWithCountdown(
                        textMeasurer = textMeasurer,
                        priceLabel = formattedLast,
                        countdownLabel = countdown,
                        y = lastY,
                        plotW = plotW,
                        axisW = axisW,
                        mainH = mainH,
                        accent = liveCol,
                        timerBg = palette.surface.copy(alpha = 0.96f)
                    )
                } else {
                    drawAxisTag(
                        textMeasurer = textMeasurer,
                        label = formattedLast,
                        y = lastY,
                        plotW = plotW,
                        axisW = axisW,
                        mainH = mainH,
                        bg = liveCol,
                        fg = Color(0xFFFFFFFF)
                    )
                }
            }

            // 7b. Position Tool (SL / TP / Entry) Right-Side Price Scale Labels (never hides or replaces live price)
            if (posAxisItems.isNotEmpty()) {
                clipRect(left = plotW, top = 0f, right = size.width, bottom = mainH) {
                    for (item in posAxisItems) {
                        val centerY = item.drawTop + posAxisTagH * 0.5f
                        if (abs(centerY - item.rawY) > 3f && item.rawY in 0f..mainH) {
                            drawLine(
                                color = item.bg.copy(alpha = 0.85f),
                                start = Offset(plotW, item.rawY),
                                end = Offset(plotW + 2.dp.toPx(), centerY),
                                strokeWidth = 1.6f
                            )
                        }
                        drawCompactAxisTag(
                            textMeasurer = textMeasurer,
                            rolePrefix = item.rolePrefix,
                            priceText = item.priceLabel,
                            top = item.drawTop,
                            height = posAxisTagH,
                            plotW = plotW,
                            axisW = axisW,
                            bg = item.bg,
                            fg = item.fg,
                            compactMode = compactMode
                        )
                    }
                }
            }

            // 8. Price Alerts Horizontal Lines & Badges
            for (al in alerts) {
                val displayPrice = if (draggingAlertId == al.id && draggingAlertPrice != null) draggingAlertPrice!! else al.price
                val ay = yOf(displayPrice)
                if (ay < 0f || ay > mainH) continue
                val col = if (al.active) palette.amber else Color(0xFF7D8794)
                clipRect(left = 0f, top = 0f, right = plotW, bottom = mainH) {
                    drawLine(
                        color = col.copy(alpha = if (al.active) 0.95f else 0.65f),
                        start = Offset(0f, ay),
                        end = Offset(plotW, ay),
                        strokeWidth = 1.5f,
                        pathEffect = if (al.active) PathEffect.dashPathEffect(floatArrayOf(14f, 8f)) else PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
                    )
                    if (!compactMode) {
                        val badgeText = "${al.condition.glyph} ${ExchangeCatalogData.formatPrice(displayPrice, al.decimals)}"
                        val badgeStyle = TextStyle(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            color = if (al.active) palette.amberSoft else palette.muted
                        )
                        val measured = textMeasurer.measure(badgeText, badgeStyle)
                        val bw = measured.size.width + 12.dp.toPx()
                        val bh = 18.dp.toPx()
                        val bx = max(6f, plotW - 36.dp.toPx() - bw)
                        val by = (ay - bh / 2f).coerceIn(2f, mainH - bh - 2f)
                        drawRoundRect(
                            color = if (al.active) palette.surface.copy(alpha = 0.95f) else palette.card.copy(alpha = 0.95f),
                            topLeft = Offset(bx, by),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                        drawRoundRect(
                            color = col,
                            topLeft = Offset(bx, by),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = Stroke(1.1f)
                        )
                        drawText(measured, topLeft = Offset(bx + 6.dp.toPx(), by + (bh - measured.size.height) / 2f))
                    }
                }
                clipRect(left = plotW, top = 0f, right = size.width, bottom = mainH) {
                    drawAxisTag(
                        textMeasurer = textMeasurer,
                        label = ExchangeCatalogData.formatPrice(displayPrice, al.decimals),
                        y = ay,
                        plotW = plotW,
                        axisW = axisW,
                        mainH = mainH,
                        bg = col,
                        fg = palette.onAmber
                    )
                }
            }

            // 8b. Tappable Overlay Indicator Legend Badges (top-left of main plot)
            val activeOverlays = overlays.filter { it.config.visible }
            if (activeOverlays.isNotEmpty() && plotW > 80f && mainH > 40f) {
                clipRect(left = 0f, top = 0f, right = plotW, bottom = mainH) {
                    val padH = (if (compactMode) 5 else 6).dp.toPx()
                    val padV = (if (compactMode) 2f else 2.5f).dp.toPx()
                    val dotR = (if (compactMode) 2f else 2.5f).dp.toPx()
                    val gapX = 4.dp.toPx()
                    val gapY = 4.dp.toPx()
                    val startX = 6.dp.toPx()
                    var bx = startX
                    var by = if (replayMode || loadingMoreHistory) 32.dp.toPx() else 6.dp.toPx()
                    val maxBottom = mainH * 0.45f
                    val ovFontSp = if (compactMode) 8.5f else 9.5f

                    for (ov in activeOverlays) {
                        val ovLabel = ov.config.displayLabel()
                        val indCol = Color(ov.config.lineColorHex)
                        val m = textCache.getOrPut("ov_lbl:$ovLabel:$compactMode:${palette.ink.value}") {
                            textMeasurer.measure(
                                "$ovLabel  ⚙",
                                TextStyle(
                                    fontFamily = PlusJakartaSans,
                                    fontSize = ovFontSp.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.ink
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        val badgeW = padH * 2f + dotR * 2f + 5.dp.toPx() + m.size.width
                        val badgeH = m.size.height + padV * 2f
                        if (bx > startX && bx + badgeW > plotW - 6.dp.toPx()) {
                            bx = startX
                            by += badgeH + gapY
                        }
                        if (by + badgeH > maxBottom) break

                        drawRoundRect(
                            color = palette.surface.copy(alpha = 0.88f),
                            topLeft = Offset(bx, by),
                            size = Size(badgeW, badgeH),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        )
                        drawRoundRect(
                            color = indCol.copy(alpha = 0.55f),
                            topLeft = Offset(bx, by),
                            size = Size(badgeW, badgeH),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                            style = Stroke(1f)
                        )
                        drawCircle(
                            color = indCol,
                            radius = dotR,
                            center = Offset(bx + padH + dotR, by + badgeH / 2f)
                        )
                        drawText(
                            m,
                            topLeft = Offset(bx + padH + dotR * 2f + 5.dp.toPx(), by + padV)
                        )
                        overlayBadgeBounds[ov.config.id] = Rect(bx, by, bx + badgeW, by + badgeH)
                        bx += badgeW + gapX
                    }
                }
            }

            // 9. Oscillator Sub-Panes (STRICTLY clipped per pane)
            var curPaneTop = mainH
            activeOsc.forEachIndexed { idx, osc ->
                val paneH = oscHeights[idx]
                val paneTop = curPaneTop
                val paneBottom = paneTop + paneH
                curPaneTop = paneBottom

                val divColor = if (osc.config.paneDividerColorHex != 0L) Color(osc.config.paneDividerColorHex) else paneDividerCol
                val divStroke = osc.config.paneDividerWidthDp.coerceIn(0.1f, 4f).dp.toPx()
                drawLine(
                    color = divColor,
                    start = Offset(0f, paneTop),
                    end = Offset(size.width, paneTop),
                    strokeWidth = divStroke
                )
                if (!compactMode) {
                    val gripW = 30.dp.toPx()
                    val gripH = 3.2.dp.toPx()
                    drawRoundRect(
                        color = palette.muted.copy(alpha = 0.8f),
                        topLeft = Offset(plotW / 2f - gripW / 2f, paneTop - gripH / 2f),
                        size = Size(gripW, gripH),
                        cornerRadius = CornerRadius(gripH / 2f, gripH / 2f)
                    )
                }

                val manualRange = oscManualRanges[osc.config.id]
                var oLo = manualRange?.first ?: (osc.rangeMin ?: Double.POSITIVE_INFINITY)
                var oHi = manualRange?.second ?: (osc.rangeMax ?: Double.NEGATIVE_INFINITY)
                if (manualRange == null && (osc.rangeMin == null || osc.rangeMax == null)) {
                    for (line in osc.lines) {
                        for (i in loIdx..hiIdx) {
                            val v = line.data.getOrNull(i) ?: continue
                            if (!v.isFinite()) continue
                            if (osc.rangeMin == null) oLo = min(oLo, v)
                            if (osc.rangeMax == null) oHi = max(oHi, v)
                        }
                    }
                    for (lvl in osc.levels) {
                        if (!lvl.isFinite()) continue
                        if (osc.rangeMin == null) oLo = min(oLo, lvl)
                        if (osc.rangeMax == null) oHi = max(oHi, lvl)
                    }
                    if (!oLo.isFinite() || !oHi.isFinite() || oHi <= oLo) {
                        oLo = osc.rangeMin ?: -1.0
                        oHi = max(oLo + 1.0, osc.rangeMax ?: 1.0)
                    } else {
                        val p = (oHi - oLo) * 0.1
                        if (osc.rangeMin == null) oLo -= p
                        if (osc.rangeMax == null) oHi += p
                    }
                }
                val span = (oHi - oLo).coerceAtLeast(1e-9)
                fun oy(v: Double): Float {
                    val innerH = (paneH - 16.dp.toPx()).coerceAtLeast(16f)
                    return paneBottom - 6.dp.toPx() - (((v - oLo) / span) * innerH).toFloat()
                }

                clipRect(left = 0f, top = paneTop, right = plotW, bottom = paneBottom) {
                    if (osc.bgColors.isNotEmpty()) {
                        for (i in loIdx..hiIdx) {
                            val bg = osc.bgColors.getOrNull(i) ?: continue
                            val bx = xOf(i.toFloat())
                            drawRect(
                                color = Color(bg),
                                topLeft = Offset(bx - barSpacing / 2f, paneTop),
                                size = Size(barSpacing + 0.5f, paneH)
                            )
                        }
                    }
                    if (osc.config.paneShowGrid && osc.config.paneShowLevels) {
                        osc.levels.forEachIndexed { lvlIdx, lvl ->
                            val ly = oy(lvl)
                            if (ly in paneTop..paneBottom) {
                                val customLvlCol = osc.levelColors?.getOrNull(lvlIdx)?.let { Color(it).copy(alpha = 0.72f) }
                                drawLine(
                                    color = customLvlCol ?: (
                                        if (settings.showGrid) baseGridColor.copy(alpha = (settings.gridAlpha * 0.85f).coerceIn(0.25f, 0.9f))
                                        else palette.muted.copy(alpha = 0.45f)
                                        ),
                                    start = Offset(0f, ly),
                                    end = Offset(plotW, ly),
                                    strokeWidth = max(1.2f, 0.7.dp.toPx()),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                                )
                            }
                        }
                    }

                    for (line in osc.lines) {
                        if (line.markerType != IndicatorMarkerType.NONE) {
                            val isUp = line.markerType == IndicatorMarkerType.CROSS_UP
                            val markerCol = if (isUp) bullColor else bearColor
                            val ms = max(4.dp.toPx(), min(6.dp.toPx(), barSpacing * 0.3f))
                            for (i in loIdx..hiIdx) {
                                val v = line.data.getOrNull(i) ?: continue
                                val vx = xOf(i.toFloat())
                                val vy = oy(v)
                                if (vy in paneTop..paneBottom && vx in 0f..plotW) {
                                    val tri = Path().apply {
                                        if (isUp) {
                                            moveTo(vx, vy - ms * 0.65f)
                                            lineTo(vx - ms * 0.6f, vy + ms * 0.45f)
                                            lineTo(vx + ms * 0.6f, vy + ms * 0.45f)
                                        } else {
                                            moveTo(vx, vy + ms * 0.65f)
                                            lineTo(vx - ms * 0.6f, vy - ms * 0.45f)
                                            lineTo(vx + ms * 0.6f, vy - ms * 0.45f)
                                        }
                                        close()
                                    }
                                    drawPath(tri, markerCol)
                                }
                            }
                        } else if (line.isHistogram) {
                            val zeroY = oy(0.0).coerceIn(paneTop, paneBottom)
                            val hw = max(1.5f, barSpacing * 0.52f)
                            for (i in loIdx..hiIdx) {
                                val v = line.data.getOrNull(i) ?: continue
                                val vx = xOf(i.toFloat())
                                val vy = oy(v)
                                val customCol = line.barColorHexes?.getOrNull(i)
                                val col = when {
                                    customCol != null -> Color(customCol).copy(alpha = 0.86f)
                                    v >= 0 -> bullColor.copy(alpha = 0.72f)
                                    else -> bearColor.copy(alpha = 0.72f)
                                }
                                drawRect(
                                    color = col,
                                    topLeft = Offset(vx - hw / 2f, min(zeroY, vy)),
                                    size = Size(hw, max(1.5f, abs(vy - zeroY)))
                                )
                            }
                        } else if (line.isCross) {
                            val r = max(2.2f, min(4.5f, barSpacing * 0.2f))
                            val strokeW = max(1.2f, 1.dp.toPx())
                            val dotCol = Color(line.colorHex)
                            for (i in loIdx..hiIdx) {
                                val v = line.data.getOrNull(i) ?: continue
                                val vx = xOf(i.toFloat())
                                val vy = oy(v)
                                if (vy in paneTop..paneBottom && vx in 0f..plotW) {
                                    val c = line.barColorHexes?.getOrNull(i)?.let { Color(it) } ?: dotCol
                                    drawLine(c, Offset(vx - r, vy), Offset(vx + r, vy), strokeWidth = strokeW)
                                    drawLine(c, Offset(vx, vy - r), Offset(vx, vy + r), strokeWidth = strokeW)
                                }
                            }
                        } else if (line.isDots) {
                            val r = max(2f, min(3.8f, barSpacing * 0.15f))
                            val dotCol = Color(line.colorHex)
                            for (i in loIdx..hiIdx) {
                                val v = line.data.getOrNull(i) ?: continue
                                val vx = xOf(i.toFloat())
                                val vy = oy(v)
                                if (vy in paneTop..paneBottom && vx in 0f..plotW) {
                                    val c = line.barColorHexes?.getOrNull(i)?.let { Color(it) } ?: dotCol
                                    drawCircle(c, radius = r, center = Offset(vx, vy))
                                }
                            }
                        } else {
                            reusableLinePath.reset()
                            var started = false
                            var prevY = 0f
                            for (i in loIdx..hiIdx) {
                                val v = line.data.getOrNull(i)
                                if (v == null) { started = false; continue }
                                val vx = xOf(i.toFloat())
                                val vy = oy(v)
                                if (!started) {
                                    reusableLinePath.moveTo(vx, vy)
                                    started = true
                                } else {
                                    if (line.isStepLine) reusableLinePath.lineTo(vx, prevY)
                                    reusableLinePath.lineTo(vx, vy)
                                }
                                prevY = vy
                            }
                            if (started) {
                                val strokePx = line.lineWidthDp?.dp?.toPx()
                                    ?: if (line.isDashed) max(1.6f, 1.05.dp.toPx()) else max(2.2f, 1.3.dp.toPx())
                                drawPath(
                                    reusableLinePath,
                                    Color(line.colorHex),
                                    style = Stroke(
                                        width = strokePx,
                                        cap = StrokeCap.Round,
                                        pathEffect = if (line.isDashed) PathEffect.dashPathEffect(floatArrayOf(9f, 5f)) else null
                                    )
                                )
                            }
                        }
                    }

                    if (osc.shapes.isNotEmpty()) {
                        val ms = max(4.dp.toPx(), min(6.dp.toPx(), barSpacing * 0.3f))
                        for (sh in osc.shapes) {
                            if (sh.barIndex !in loIdx..hiIdx) continue
                            val sx = xOf(sh.barIndex.toFloat())
                            if (sx !in 0f..plotW) continue
                            val sy = when (sh.location) {
                                com.example.model.PineShapeLocation.BOTTOM, com.example.model.PineShapeLocation.BELOW_BAR -> paneBottom - ms * 1.4f
                                com.example.model.PineShapeLocation.ABSOLUTE -> sh.price?.let { oy(it) } ?: (paneTop + paneH / 2f)
                                else -> paneTop + ms * 1.8f
                            }
                            if (sy in paneTop..paneBottom) {
                                drawCircle(Color(sh.colorHex), radius = ms * 0.5f, center = Offset(sx, sy))
                            }
                        }
                    }

                    val oscLabel = osc.config.displayLabel()
                    val indCol = Color(osc.config.lineColorHex)
                    val m = textCache.getOrPut("osc_lbl:$oscLabel") {
                        textMeasurer.measure(
                            "$oscLabel  ⚙",
                            TextStyle(fontFamily = PlusJakartaSans, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = palette.ink),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    val padH = 6.dp.toPx()
                    val padV = 2.5.dp.toPx()
                    val dotR = 2.5.dp.toPx()
                    val badgeX = 6.dp.toPx()
                    val badgeY = paneTop + 3.dp.toPx()
                    val badgeW = padH * 2 + dotR * 2 + 5.dp.toPx() + m.size.width
                    val badgeH = m.size.height + padV * 2
                    drawRoundRect(
                        color = palette.surface.copy(alpha = 0.88f),
                        topLeft = Offset(badgeX, badgeY),
                        size = Size(badgeW, badgeH),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                    drawRoundRect(
                        color = indCol.copy(alpha = 0.5f),
                        topLeft = Offset(badgeX, badgeY),
                        size = Size(badgeW, badgeH),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                        style = Stroke(1f)
                    )
                    drawCircle(
                        color = indCol,
                        radius = dotR,
                        center = Offset(badgeX + padH + dotR, badgeY + badgeH / 2f)
                    )
                    drawText(
                        m,
                        topLeft = Offset(badgeX + padH + dotR * 2 + 5.dp.toPx(), badgeY + padV)
                    )

                    val paneText = "Pane ⚙"
                    val pm = textCache.getOrPut("osc_pane_btn") {
                        textMeasurer.measure(
                            paneText,
                            TextStyle(fontFamily = PlusJakartaSans, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = palette.accent),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    val pBadgeX = badgeX + badgeW + 5.dp.toPx()
                    val pBadgeW = padH * 1.6f + pm.size.width
                    if (pBadgeX + pBadgeW <= plotW - 4.dp.toPx()) {
                        drawRoundRect(
                            color = palette.surface.copy(alpha = 0.92f),
                            topLeft = Offset(pBadgeX, badgeY),
                            size = Size(pBadgeW, badgeH),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        )
                        drawRoundRect(
                            color = palette.accent.copy(alpha = 0.55f),
                            topLeft = Offset(pBadgeX, badgeY),
                            size = Size(pBadgeW, badgeH),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                            style = Stroke(1f)
                        )
                        drawText(pm, topLeft = Offset(pBadgeX + padH * 0.8f, badgeY + padV))
                        oscBadgeBounds[osc.config.id] = (badgeX + badgeW + 2.dp.toPx()) to (pBadgeX + pBadgeW + 4.dp.toPx())
                    } else {
                        oscBadgeBounds[osc.config.id] = (badgeX + badgeW + 4.dp.toPx()) to (badgeX + badgeW + 4.dp.toPx())
                    }
                }

                // Right-axis scale values for oscillator pane
                clipRect(left = plotW, top = paneTop, right = size.width, bottom = paneBottom) {
                    val oscTickValues = LinkedHashSet<Double>().apply {
                        osc.levels.forEach { if (it.isFinite()) add(it) }
                        if (this.size < 2) {
                            add(oHi)
                            if (oLo < 0.0 && oHi > 0.0) add(0.0)
                            add(oLo)
                        }
                    }.sortedDescending()
                    val oscMinY = paneTop + 7.dp.toPx()
                    val oscMaxY = paneBottom - 7.dp.toPx()
                    val oscGap = 11.dp.toPx()
                    val drawnOscYs = mutableListOf<Float>()
                    for (ov in oscTickValues) {
                        val ly = oy(ov).coerceIn(oscMinY, oscMaxY)
                        if (drawnOscYs.any { abs(it - ly) < oscGap }) continue
                        val om = textMeasurer.measureSingleLineAxisTextCached(
                            cache = textCache,
                            text = formatOscAxisLabel(ov),
                            color = palette.muted,
                            baseFontSizeSp = 8.2f,
                            maxWidthPx = axisMaxTextW
                        )
                        drawText(om, topLeft = Offset(plotW + 4.dp.toPx(), (ly - om.size.height / 2f).coerceIn(paneTop + 1f, paneBottom - om.size.height - 1f)))
                        drawnOscYs.add(ly)
                    }
                }
            }

            // 10. Bottom Time Axis
            val timeTop = totalH - timeH
            clipRect(left = 0f, top = timeTop, right = plotW, bottom = totalH) {
                val stepBars = max(1, (visibleBars / (if (compactMode) 3f else 4f)).roundToInt())
                var tb = ((loIdx / stepBars) * stepBars)
                while (tb <= hiIdx) {
                    if (tb in candles.indices) {
                        val tx = xOf(tb.toFloat())
                        if (tx in 22f..(plotW - 22f)) {
                            val tStr = dateFormatter.format(Date(candles[tb].t))
                            val tm = textCache.getOrPut("tm:$tStr") {
                                if (textCache.size > 240) textCache.clear()
                                textMeasurer.measure(tStr, axisStyle, maxLines = 1, softWrap = false)
                            }
                            drawText(tm, topLeft = Offset(tx - tm.size.width / 2f, timeTop + (timeH - tm.size.height) / 2f))
                        }
                    }
                    tb += stepBars
                }
            }

            // 10b. Interactive Replay Area Cut-Line & Future Shade Overlay
            if (replaySelecting && replayPreviewBarIndex != null && displayCandles.isNotEmpty()) {
                val selIdx = replayPreviewBarIndex.coerceIn(0, displayCandles.lastIndex)
                val lineX = xOf(selIdx.toFloat())
                clipRect(left = 0f, top = 0f, right = plotW, bottom = timeTop) {
                    if (lineX < plotW) {
                        val shadeLeft = max(0f, lineX)
                        val shadeW = (plotW - shadeLeft).coerceAtLeast(0f)
                        if (shadeW > 0f) {
                            drawRect(
                                color = palette.bg.copy(alpha = 0.64f),
                                topLeft = Offset(shadeLeft, 0f),
                                size = Size(shadeW, timeTop)
                            )
                            drawRect(
                                color = palette.amber.copy(alpha = 0.08f),
                                topLeft = Offset(shadeLeft, 0f),
                                size = Size(shadeW, timeTop)
                            )
                        }
                    }
                    if (lineX in -12f..(plotW + 12f)) {
                        drawLine(
                            color = palette.amber,
                            start = Offset(lineX, 0f),
                            end = Offset(lineX, timeTop),
                            strokeWidth = 2.dp.toPx()
                        )
                        val handleY = (mainH * 0.5f).coerceIn(22.dp.toPx(), (timeTop - 22.dp.toPx()).coerceAtLeast(22.dp.toPx()))
                        drawCircle(
                            color = palette.amber,
                            radius = 11.dp.toPx(),
                            center = Offset(lineX, handleY)
                        )
                        drawCircle(
                            color = palette.onAmber,
                            radius = 9.5.dp.toPx(),
                            center = Offset(lineX, handleY),
                            style = Stroke(1.2f)
                        )
                        val gripH = 4.5.dp.toPx()
                        val gripDx = 2.2.dp.toPx()
                        drawLine(
                            color = palette.onAmber,
                            start = Offset(lineX - gripDx, handleY - gripH),
                            end = Offset(lineX - gripDx, handleY + gripH),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = palette.onAmber,
                            start = Offset(lineX + gripDx, handleY - gripH),
                            end = Offset(lineX + gripDx, handleY + gripH),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        val tagM = textMeasurer.measure(
                            "Replay Cut",
                            TextStyle(fontFamily = PlusJakartaSans, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = palette.onAmber),
                            maxLines = 1,
                            softWrap = false
                        )
                        val tagPadH = 6.dp.toPx()
                        val tagPadV = 3.dp.toPx()
                        val tagW = tagM.size.width + tagPadH * 2
                        val tagH = tagM.size.height + tagPadV * 2
                        val tagX = (lineX - tagW / 2f).coerceIn(4.dp.toPx(), (plotW - tagW - 4.dp.toPx()).coerceAtLeast(4.dp.toPx()))
                        val tagY = 6.dp.toPx()
                        drawRoundRect(
                            color = palette.amber,
                            topLeft = Offset(tagX, tagY),
                            size = Size(tagW, tagH),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        )
                        drawText(tagM, topLeft = Offset(tagX + tagPadH, tagY + tagPadV))
                    }
                }
                if (lineX in -12f..(plotW + 12f)) {
                    val selTimeStr = crosshairDateFormatter.format(Date(displayCandles[selIdx].t))
                    val tm = textMeasurer.measure(
                        selTimeStr,
                        TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.onAmber),
                        maxLines = 1,
                        softWrap = false
                    )
                    val tw = tm.size.width + 12.dp.toPx()
                    val tx = (lineX - tw / 2f).coerceIn(4f, (plotW - tw - 4f).coerceAtLeast(4f))
                    clipRect(left = 0f, top = timeTop, right = plotW, bottom = totalH) {
                        drawRoundRect(palette.amber, Offset(tx, timeTop + 2f), Size(tw, timeH - 4f), CornerRadius(4.dp.toPx()))
                        drawText(tm, topLeft = Offset(tx + 6.dp.toPx(), timeTop + (timeH - tm.size.height) / 2f))
                    }
                }
            }

            // 11. Active Touch Crosshair + "+" Quick Alert Button
            val xh = xhPos
            if (xhOn && xh != null && settings.crosshairMode != CrosshairMode.OFF) {
                val cx = xOf(xh.barIndex).coerceIn(0f, plotW)
                val cy = xh.screenY.coerceIn(0f, mainH)
                clipRect(left = 0f, top = 0f, right = plotW, bottom = timeTop) {
                    if (settings.crosshairMode == CrosshairMode.FULL) {
                        drawLine(
                            color = palette.ink.copy(alpha = 0.55f),
                            start = Offset(cx, 0f),
                            end = Offset(cx, timeTop),
                            strokeWidth = 1.1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f))
                        )
                        drawLine(
                            color = palette.ink.copy(alpha = 0.55f),
                            start = Offset(0f, cy),
                            end = Offset(plotW, cy),
                            strokeWidth = 1.1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f))
                        )
                    }
                    drawCircle(palette.accent, radius = 4.5.dp.toPx(), center = Offset(cx, cy))
                }

                if (xh.price != null) {
                    clipRect(left = plotW, top = 0f, right = size.width, bottom = mainH) {
                        drawAxisTag(
                            textMeasurer = textMeasurer,
                            label = if (compactUsd) {
                                ExchangeCatalogData.formatCompactUsd(xh.price)
                            } else {
                                ExchangeCatalogData.formatPriceWithSuffix(xh.price, decimals, valueSuffix)
                            },
                            y = cy,
                            plotW = plotW,
                            axisW = axisW,
                            mainH = mainH,
                            bg = palette.card,
                            fg = palette.ink,
                            border = palette.accent
                        )
                    }
                }

                val bIdx = xh.barIndex.roundToInt().coerceIn(0, candles.size - 1)
                val bTimeStr = crosshairDateFormatter.format(Date(candles[bIdx].t))
                val tm = textMeasurer.measure(
                    bTimeStr,
                    TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = palette.ink),
                    maxLines = 1,
                    softWrap = false
                )
                val tw = tm.size.width + 12.dp.toPx()
                val tx = (cx - tw / 2f).coerceIn(4f, plotW - tw - 4f)
                clipRect(left = 0f, top = timeTop, right = plotW, bottom = totalH) {
                    drawRoundRect(palette.card, Offset(tx, timeTop + 2f), Size(tw, timeH - 4f), CornerRadius(4.dp.toPx()))
                    drawText(tm, topLeft = Offset(tx + 6.dp.toPx(), timeTop + (timeH - tm.size.height) / 2f))
                }

                if (settings.crosshairMode == CrosshairMode.FULL && activeTool == DrawingTool.CROSSHAIR && xh.price != null) {
                    val btnX = plotW - 18.dp.toPx()
                    val r = 11.dp.toPx()
                    drawCircle(palette.amber, radius = r, center = Offset(btnX, cy))
                    val arm = 4.8.dp.toPx()
                    drawLine(palette.onAmber, Offset(btnX - arm, cy), Offset(btnX + arm, cy), strokeWidth = 2.4f, cap = StrokeCap.Round)
                    drawLine(palette.onAmber, Offset(btnX, cy - arm), Offset(btnX, cy + arm), strokeWidth = 2.4f, cap = StrokeCap.Round)
                }
            }

            // 11b. Anchor Crosshair Guide Lines during drawing placement, hover, and anchor adjustment
            val dxh = drawingCrosshairPos
            if (dxh != null) {
                val gx = dxh.x.coerceIn(0f, plotW)
                val gy = dxh.y.coerceIn(0f, mainH)
                val guideCol = palette.ink.copy(alpha = if (palette.isDark) 0.42f else 0.36f)
                val guideStroke = max(0.8f, 0.75.dp.toPx())
                val guideDash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
                clipRect(left = 0f, top = 0f, right = plotW, bottom = timeTop) {
                    drawLine(
                        color = guideCol,
                        start = Offset(gx, 0f),
                        end = Offset(gx, timeTop),
                        strokeWidth = guideStroke,
                        pathEffect = guideDash
                    )
                    drawLine(
                        color = guideCol,
                        start = Offset(0f, gy),
                        end = Offset(plotW, gy),
                        strokeWidth = guideStroke,
                        pathEffect = guideDash
                    )
                }
            }
        }

        // Selected drawing draggable quick action bar (Drag / Settings / Lock / Delete / Close)
        val selectedDrawing = if (!settings.drawingsHidden) {
            effectiveDrawings.firstOrNull { it.id == selectedDrawingId }
        } else null
        if (selectedDrawing != null) {
            val isSelectionLocked = settings.drawingsLocked || selectedDrawing.locked
            var pillW by remember { mutableFloatStateOf(with(density) { 210.dp.toPx() }) }
            var pillH by remember { mutableFloatStateOf(with(density) { 34.dp.toPx() }) }
            var pillOffX by remember { mutableFloatStateOf(-1f) }
            var pillOffY by remember { mutableFloatStateOf(-1f) }
            val pillMargin = with(density) { 6.dp.toPx() }
            val maxPillX = (containerWidthPx - pillW - pillMargin).coerceAtLeast(pillMargin)
            val maxPillY = (containerHeightPx - pillH - pillMargin).coerceAtLeast(pillMargin)

            LaunchedEffect(containerWidthPx, containerHeightPx, pillW, pillH) {
                if (containerWidthPx > 0f && containerHeightPx > 0f) {
                    if (pillOffX < 0f || pillOffY < 0f) {
                        pillOffX = ((containerWidthPx - pillW) * 0.5f).coerceIn(pillMargin, maxPillX)
                        pillOffY = pillMargin
                    } else {
                        pillOffX = pillOffX.coerceIn(pillMargin, maxPillX)
                        pillOffY = pillOffY.coerceIn(pillMargin, maxPillY)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .offset {
                        val x = if (pillOffX >= 0f) pillOffX else ((containerWidthPx - pillW) * 0.5f).coerceAtLeast(pillMargin)
                        val y = if (pillOffY >= 0f) pillOffY else pillMargin
                        IntOffset(x.roundToInt(), y.roundToInt())
                    }
                    .onSizeChanged { sz ->
                        pillW = sz.width.toFloat()
                        pillH = sz.height.toFloat()
                    }
                    .clip(RoundedCornerShape(999.dp))
                    .background(YcCardElevated.copy(alpha = 0.96f))
                    .border(
                        1.dp,
                        if (isSelectionLocked) YcAmber.copy(alpha = 0.75f) else YcAccent.copy(alpha = 0.75f),
                        RoundedCornerShape(999.dp)
                    )
                    .pointerInput(maxPillX, maxPillY) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val curX = if (pillOffX >= 0f) pillOffX else ((containerWidthPx - pillW) * 0.5f).coerceAtLeast(pillMargin)
                            val curY = if (pillOffY >= 0f) pillOffY else pillMargin
                            pillOffX = (curX + dragAmount.x).coerceIn(pillMargin, maxPillX)
                            pillOffY = (curY + dragAmount.y).coerceIn(pillMargin, maxPillY)
                        }
                    }
                    .padding(start = 6.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                    .testTag("selected_drawing_bar")
            ) {
                Icon(
                    imageVector = Icons.Default.DragIndicator,
                    contentDescription = "Drag tool bar",
                    tint = YcMuted,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (isSelectionLocked) {
                        "${selectedDrawing.tool.label} · Locked"
                    } else {
                        selectedDrawing.tool.label
                    },
                    color = YcInk,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
                onOpenDrawingSettings?.let { openSettings ->
                    IconButton(
                        onClick = { openSettings(selectedDrawing) },
                        modifier = Modifier.size(28.dp).testTag("selected_drawing_settings")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Tool settings and customization",
                            tint = YcAccent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                IconButton(
                    onClick = {
                        if (settings.drawingsLocked) {
                            onToggleDrawingsLocked?.invoke()
                        } else {
                            onDrawingUpdate(selectedDrawing.copy(locked = !selectedDrawing.locked))
                        }
                    },
                    modifier = Modifier.size(28.dp).testTag("selected_drawing_lock_toggle")
                ) {
                    Icon(
                        imageVector = if (isSelectionLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = if (isSelectionLocked) "Unlock drawing" else "Lock drawing",
                        tint = if (isSelectionLocked) YcAmber else YcMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
                if (!isSelectionLocked) {
                    IconButton(
                        onClick = {
                            onDrawingDelete(selectedDrawing.id)
                            selectedDrawingId = null
                        },
                        modifier = Modifier.size(28.dp).testTag("selected_drawing_delete")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete selected drawing",
                            tint = YcNeg,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { selectedDrawingId = null },
                    modifier = Modifier.size(28.dp).testTag("selected_drawing_close")
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Deselect drawing",
                        tint = YcMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        // Bottom-right Go to Live floating button (shown when scrolled away from latest candle)
        val hasCandles = displayCandles.isNotEmpty()
        val showGoToLive by remember(replayMode, hasCandles) {
            derivedStateOf {
                hasCandles && !replayMode && (
                    rightOffsetBars <= -0.8f ||
                        (plotWidthPx > 0f && rightOffsetBars > 8f && rightOffsetBars * barSpacing > plotWidthPx * 0.92f)
                    )
            }
        }
        val bottomAboveAxisDp = remember(
            containerHeightPx,
            oscillators,
            livePaneRatios,
            compactMode,
            density.density
        ) {
            val timeHDp = if (compactMode) 18.dp else 24.dp
            val activeOsc = oscillators.filter { it.config.visible }
            if (activeOsc.isEmpty() || containerHeightPx <= 0f) {
                timeHDp
            } else {
                val timeHPx = with(density) { timeHDp.toPx() }
                val oscSumPx = computeOscPaneHeightsPx(
                    totalH = containerHeightPx,
                    timeH = timeHPx,
                    activeOsc = activeOsc,
                    livePaneRatios = livePaneRatios,
                    minMainH = with(density) { 68.dp.toPx() },
                    minPaneH = with(density) { 38.dp.toPx() }
                ).sum()
                timeHDp + with(density) { oscSumPx.toDp() }
            }
        }
        AnimatedVisibility(
            visible = showGoToLive,
            enter = fadeIn(animationSpec = tween(180)) + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ),
            exit = fadeOut(animationSpec = tween(140)) + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = axisWidthDp + (if (compactMode) 6.dp else 10.dp),
                    bottom = bottomAboveAxisDp + (if (compactMode) 2.dp else 4.dp)
                )
        ) {
            GoToLiveFloatingButton(
                compactMode = compactMode,
                palette = palette,
                onClick = {
                    rightOffsetBars = defaultRightOffsetBars
                    manualPriceLo = null
                    manualPriceHi = null
                    userInteractedViewport = true
                    if (xhOn) {
                        xhOn = false
                        xhPos = null
                        onCrosshairBarChanged(null)
                    }
                }
            )
        }

        // Bottom-right quick Log / Auto pills (TradingView style)
        val isAutoFitted = settings.autoScale && manualPriceLo == null && manualPriceHi == null
        if (!compactMode && (onToggleLogScale != null || onToggleAutoScale != null)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 3.dp)
            ) {
                onToggleLogScale?.let { toggle ->
                    AxisQuickPill("L", active = settings.logScale, onClick = toggle)
                }
                onToggleAutoScale?.let { toggle ->
                    AxisQuickPill(
                        label = "A",
                        active = isAutoFitted,
                        onClick = {
                            manualPriceLo = null
                            manualPriceHi = null
                            if (!settings.autoScale) toggle()
                        }
                    )
                }
            }
        }

        if (showLockedHint) {
            val selLockedOnly = selectedDrawing != null && selectedDrawing.locked && !settings.drawingsLocked
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.overlayTagBg)
                    .border(1.dp, YcAmber.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                    .then(
                        when {
                            selLockedOnly -> Modifier.clickable {
                                onDrawingUpdate(selectedDrawing!!.copy(locked = false))
                                showLockedHint = false
                            }
                            onToggleDrawingsLocked != null -> Modifier.clickable {
                                onToggleDrawingsLocked()
                                showLockedHint = false
                            }
                            else -> Modifier
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = YcAmber, modifier = Modifier.size(13.dp))
                Text(
                    text = if (selLockedOnly || onToggleDrawingsLocked != null) "Drawing locked · tap to Unlock" else "Drawings locked in Tools drawer",
                    color = YcInk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else if (showXhHint) {
            Text(
                text = "Crosshair on · double-tap to turn off",
                color = YcInk,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
                    .background(palette.overlayTagBg, RoundedCornerShape(999.dp))
                    .border(1.dp, YcLine, RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }

        if (replayMode) {
            Text(
                text = "REPLAY",
                color = YcAmberSoft,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(palette.amberBg, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        } else if (loadingMoreHistory) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.overlayTagBg)
                    .border(1.dp, YcLine, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(11.dp),
                    color = YcAccent,
                    strokeWidth = 1.8.dp
                )
                Text(
                    text = "Loading history…",
                    color = YcInk,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun timeForBarIndex(idx: Float, candles: List<Candle>, tfMs: Long): Long? {
    if (candles.isEmpty()) return null
    val safeTf = tfMs.coerceAtLeast(60_000L)
    if (idx <= 0f) {
        return candles.first().t + (idx * safeTf).toLong()
    }
    if (idx >= candles.lastIndex.toFloat()) {
        val extra = idx - candles.lastIndex.toFloat()
        return candles.last().t + (extra * safeTf).toLong()
    }
    val lo = idx.toInt().coerceIn(0, candles.lastIndex - 1)
    val frac = (idx - lo).coerceIn(0f, 1f)
    val span = (candles[lo + 1].t - candles[lo].t).coerceAtLeast(1L)
    return candles[lo].t + (frac * span).toLong()
}

private fun resolvePointBarIndex(pt: ChartPoint, candles: List<Candle>, tfMs: Long): Float {
    val tMs = pt.timeMs ?: return pt.barIndex
    if (candles.isEmpty()) return pt.barIndex
    val safeTf = tfMs.coerceAtLeast(60_000L)
    val firstT = candles.first().t
    if (tMs <= firstT) {
        return -((firstT - tMs).toFloat() / safeTf.toFloat())
    }
    val lastIdx = candles.lastIndex
    val lastT = candles[lastIdx].t
    if (tMs >= lastT) {
        return lastIdx.toFloat() + ((tMs - lastT).toFloat() / safeTf.toFloat())
    }
    var lo = 0
    var hi = lastIdx
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        val mt = candles[mid].t
        when {
            mt == tMs -> return mid.toFloat()
            mt < tMs -> lo = mid + 1
            else -> hi = mid - 1
        }
    }
    val left = (lo - 1).coerceIn(0, lastIdx - 1)
    val right = (left + 1).coerceIn(0, lastIdx)
    val span = (candles[right].t - candles[left].t).coerceAtLeast(1L)
    val frac = ((tMs - candles[left].t).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    return left.toFloat() + frac
}

private fun computeOscPaneHeightsPx(
    totalH: Float,
    timeH: Float,
    activeOsc: List<ComputedIndicator>,
    livePaneRatios: Map<String, Float>,
    minMainH: Float,
    minPaneH: Float
): List<Float> {
    if (activeOsc.isEmpty()) return emptyList()
    val availOscTotal = (totalH - timeH - minMainH).coerceAtLeast(minPaneH * activeOsc.size)
    val raw = activeOsc.map { osc ->
        val r = (livePaneRatios[osc.config.id] ?: osc.config.paneHeightRatio).coerceIn(0.08f, 0.72f)
        (totalH * r).coerceAtLeast(minPaneH)
    }
    val sum = raw.sum()
    return if (sum > availOscTotal && sum > 0f) {
        val scale = availOscTotal / sum
        raw.map { (it * scale).coerceAtLeast(minPaneH) }
    } else {
        raw
    }
}

@Composable
private fun GoToLiveFloatingButton(
    compactMode: Boolean,
    palette: YouChartColors,
    onClick: () -> Unit
) {
    val a11yDesc = stringResource(R.string.chart_go_to_live_cd)
    val interactionSource = remember { MutableInteractionSource() }
    val pillSize = if (compactMode) 28.dp else 32.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics(mergeDescendants = true) { contentDescription = a11yDesc }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("chart_go_to_live_button")
    ) {
        Surface(
            shape = CircleShape,
            color = palette.overlayTagBg,
            shadowElevation = 4.dp
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(pillSize)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = onClick
                    )
                    .border(
                        width = 1.dp,
                        color = palette.line,
                        shape = CircleShape
                    )
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardDoubleArrowRight,
                    contentDescription = null,
                    tint = YcInk,
                    modifier = Modifier.size(if (compactMode) 16.dp else 18.dp)
                )
            }
        }
    }
}

@Composable
private fun AxisQuickPill(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) YcAccent else YcCard)
            .border(1.dp, if (active) YcAccent else YcLine, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            color = if (active) Color.White else YcMuted,
            fontSize = 9.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun toHeikinAshi(candles: List<Candle>): List<Candle> {
    if (candles.isEmpty()) return candles
    val out = ArrayList<Candle>(candles.size)
    var prevOpen = (candles[0].o + candles[0].c) * 0.5
    var prevClose = (candles[0].o + candles[0].h + candles[0].l + candles[0].c) * 0.25
    out.add(
        Candle(
            t = candles[0].t,
            o = prevOpen,
            h = max(candles[0].h, max(prevOpen, prevClose)),
            l = min(candles[0].l, min(prevOpen, prevClose)),
            c = prevClose,
            v = candles[0].v
        )
    )
    for (i in 1 until candles.size) {
        val src = candles[i]
        val haClose = (src.o + src.h + src.l + src.c) * 0.25
        val haOpen = (prevOpen + prevClose) * 0.5
        val haHigh = max(src.h, max(haOpen, haClose))
        val haLow = min(src.l, min(haOpen, haClose))
        out.add(Candle(src.t, haOpen, haHigh, haLow, haClose, src.v))
        prevOpen = haOpen
        prevClose = haClose
    }
    return out
}

private fun TextMeasurer.measureSingleLineAxisTextCached(
    cache: HashMap<String, TextLayoutResult>,
    text: String,
    color: Color,
    baseFontSizeSp: Float,
    maxWidthPx: Float,
    fontWeight: FontWeight = FontWeight.Normal
): TextLayoutResult {
    val key = "$text|${color.value}|$baseFontSizeSp|${maxWidthPx.toInt()}|${fontWeight.weight}"
    cache[key]?.let { return it }
    if (cache.size > 240) cache.clear()
    val res = measureSingleLineAxisText(text, color, baseFontSizeSp, maxWidthPx, fontWeight)
    cache[key] = res
    return res
}

private fun TextMeasurer.measureSingleLineAxisText(
    text: String,
    color: Color,
    baseFontSizeSp: Float,
    maxWidthPx: Float,
    fontWeight: FontWeight = FontWeight.Normal
): TextLayoutResult {
    val candidates = listOf(baseFontSizeSp, max(7.5f, baseFontSizeSp - 1.2f), max(6.8f, baseFontSizeSp - 2.2f))
    var lastMeasured: TextLayoutResult? = null
    for (sz in candidates) {
        val measured = measure(
            text = text,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontSize = sz.sp,
                fontWeight = fontWeight,
                color = color
            ),
            maxLines = 1,
            softWrap = false
        )
        lastMeasured = measured
        if (measured.size.width <= maxWidthPx) return measured
    }
    return lastMeasured!!
}

private fun computeNicePriceTicks(
    lo: Double,
    hi: Double,
    targetCount: Int,
    logScale: Boolean
): List<Double> {
    if (!lo.isFinite() || !hi.isFinite() || hi <= lo) return emptyList()
    val safeTarget = targetCount.coerceIn(4, 24)
    val ticks = ArrayList<Double>(safeTarget + 8)

    if (logScale && lo > 0.0 && hi / lo > 2.2) {
        val minExp = floor(log10(lo)).toInt()
        val maxExp = ceil(log10(hi)).toInt()
        val mults = listOf(1.0, 2.0, 5.0)
        for (expVal in minExp..maxExp) {
            val base = 10.0.pow(expVal)
            for (m in mults) {
                val v = m * base
                if (v > lo && v < hi) ticks.add(v)
            }
        }
        if (ticks.size >= 4) return ticks.take(24)
        ticks.clear()
    }

    val span = hi - lo
    val rawStep = (span / safeTarget).coerceAtLeast(1e-12)
    val mag = 10.0.pow(floor(log10(rawStep)))
    val norm = rawStep / mag
    val niceNorm = when {
        norm <= 1.15 -> 1.0
        norm <= 1.65 -> 1.5
        norm <= 2.2 -> 2.0
        norm <= 2.7 -> 2.5
        norm <= 3.5 -> 3.0
        norm <= 4.5 -> 4.0
        norm <= 5.8 -> 5.0
        norm <= 7.8 -> 7.5
        norm <= 9.0 -> 8.0
        else -> 10.0
    }
    var step = niceNorm * mag
    if (!step.isFinite() || step <= 0.0) return emptyList()

    fun fillTicks(s: Double) {
        ticks.clear()
        val first = ceil(lo / s) * s
        var v = first
        var guard = 0
        while (v <= hi && guard < 36) {
            if (v > lo) ticks.add(v)
            v += s
            guard++
        }
    }

    fillTicks(step)
    if (ticks.size < (safeTarget / 2).coerceAtLeast(4) && step * 0.5 > 0.0) {
        step *= 0.5
        fillTicks(step)
    }
    return ticks
}

private fun formatOscAxisLabel(v: Double): String {
    if (!v.isFinite()) return "0"
    val av = abs(v)
    return when {
        av == 0.0 -> "0"
        av >= 1_000_000_000.0 -> String.format(Locale.US, "%.1fB", v / 1_000_000_000.0)
        av >= 1_000_000.0 -> String.format(Locale.US, "%.1fM", v / 1_000_000.0)
        av >= 1_000.0 -> String.format(Locale.US, "%.1fK", v / 1_000.0)
        abs(v - v.roundToInt()) < 1e-4 && av >= 1.0 -> v.roundToInt().toString()
        av >= 10.0 -> String.format(Locale.US, "%.1f", v)
        av >= 0.1 -> String.format(Locale.US, "%.2f", v)
        else -> String.format(Locale.US, "%.4f", v)
    }
}

private fun DrawScope.drawAxisTag(
    textMeasurer: TextMeasurer,
    label: String,
    y: Float,
    plotW: Float,
    axisW: Float,
    mainH: Float,
    bg: Color,
    fg: Color,
    border: Color? = null
) {
    val maxTextW = (axisW - 6.dp.toPx()).coerceAtLeast(24f)
    val m = textMeasurer.measureSingleLineAxisText(
        text = label,
        color = fg,
        baseFontSizeSp = 9.8f,
        maxWidthPx = maxTextW,
        fontWeight = FontWeight.SemiBold
    )
    val h = 18.dp.toPx()
    val maxTop = (mainH - h - 2f).coerceAtLeast(2f)
    val top = (y - h / 2f).coerceIn(2f, maxTop)
    drawRoundRect(
        color = bg,
        topLeft = Offset(plotW + 1.5.dp.toPx(), top),
        size = Size(axisW - 3.dp.toPx(), h),
        cornerRadius = CornerRadius(4.dp.toPx())
    )
    if (border != null) {
        drawRoundRect(
            color = border,
            topLeft = Offset(plotW + 1.5.dp.toPx(), top),
            size = Size(axisW - 3.dp.toPx(), h),
            cornerRadius = CornerRadius(4.dp.toPx()),
            style = Stroke(1.2f)
        )
    }
    drawText(m, topLeft = Offset(plotW + 3.5.dp.toPx(), top + (h - m.size.height) / 2f))
}

private fun DrawScope.drawAxisLivePriceWithCountdown(
    textMeasurer: TextMeasurer,
    priceLabel: String,
    countdownLabel: String,
    y: Float,
    plotW: Float,
    axisW: Float,
    mainH: Float,
    accent: Color,
    timerBg: Color
) {
    val maxTextW = (axisW - 6.dp.toPx()).coerceAtLeast(24f)
    val pm = textMeasurer.measureSingleLineAxisText(
        text = priceLabel,
        color = Color.White,
        baseFontSizeSp = 9.8f,
        maxWidthPx = maxTextW,
        fontWeight = FontWeight.SemiBold
    )
    val tm = textMeasurer.measureSingleLineAxisText(
        text = countdownLabel,
        color = accent,
        baseFontSizeSp = 8.8f,
        maxWidthPx = maxTextW,
        fontWeight = FontWeight.Bold
    )
    val priceH = 17.dp.toPx()
    val timerH = 16.dp.toPx()
    val totalH = priceH + timerH
    val maxTop = (mainH - totalH - 2f).coerceAtLeast(2f)
    val top = (y - priceH / 2f).coerceIn(2f, maxTop)
    val boxLeft = plotW + 1.5.dp.toPx()
    val boxW = axisW - 3.dp.toPx()

    // Top price badge
    drawRoundRect(
        color = accent,
        topLeft = Offset(boxLeft, top),
        size = Size(boxW, priceH),
        cornerRadius = CornerRadius(3.dp.toPx())
    )
    drawText(pm, topLeft = Offset(plotW + 3.5.dp.toPx(), top + (priceH - pm.size.height) / 2f))

    // Attached countdown timer pill underneath
    val timerTop = top + priceH
    drawRoundRect(
        color = timerBg,
        topLeft = Offset(boxLeft, timerTop),
        size = Size(boxW, timerH),
        cornerRadius = CornerRadius(3.dp.toPx())
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.78f),
        topLeft = Offset(boxLeft, timerTop),
        size = Size(boxW, timerH),
        cornerRadius = CornerRadius(3.dp.toPx()),
        style = Stroke(1f)
    )
    drawText(tm, topLeft = Offset(plotW + 3.5.dp.toPx(), timerTop + (timerH - tm.size.height) / 2f))
}

internal fun formatCandleCountdown(lastCandleTimeMs: Long, timeframeMs: Long, nowMs: Long): String {
    val tfMs = timeframeMs.coerceAtLeast(60_000L)
    val remMs = if (lastCandleTimeMs > 0L && lastCandleTimeMs + tfMs > nowMs) {
        lastCandleTimeMs + tfMs - nowMs
    } else {
        tfMs - (nowMs % tfMs)
    }
    val totalSec = (remMs / 1000L).coerceAtLeast(0L)
    val days = totalSec / 86_400L
    val hours = (totalSec % 86_400L) / 3_600L
    val mins = (totalSec % 3_600L) / 60L
    val secs = totalSec % 60L
    return when {
        days > 0L -> "${days}d ${hours}h"
        totalSec >= 3_600L -> String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
        else -> String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

private fun computeVisiblePriceRange(
    data: List<Candle>,
    plotW: Float,
    barSpacing: Float,
    rightOffsetBars: Float,
    logScale: Boolean
): Pair<Double, Double> {
    if (data.isEmpty()) return 0.0 to 1.0
    val rightBar = (data.size - 1).toFloat() + rightOffsetBars
    val visibleBars = (plotW / barSpacing).coerceAtLeast(3f)
    val leftBar = rightBar - visibleBars
    val loIdx = max(0, leftBar.toInt())
    val hiIdx = min(data.size - 1, rightBar.toInt() + 1)
    var lo = Double.POSITIVE_INFINITY
    var hi = Double.NEGATIVE_INFINITY
    for (i in loIdx..hiIdx) {
        lo = min(lo, data[i].l)
        hi = max(hi, data[i].h)
    }
    if (!lo.isFinite() || !hi.isFinite()) {
        lo = data.last().l
        hi = data.last().h
    }
    val span = hi - lo
    val pad = if (span > 1e-12) span * 0.08 else max(abs(hi) * 0.001, 1e-6)
    val outLo = if (logScale) max(1e-6, lo - pad) else lo - pad
    val outHi = max(outLo + 1e-8, hi + pad)
    return outLo to outHi
}

private data class PositionAxisItem(
    val rawY: Float,
    val desiredTop: Float,
    var drawTop: Float,
    val rolePrefix: String,
    val priceLabel: String,
    val bg: Color,
    val fg: Color
)

private fun contrastingTextColor(bg: Color): Color {
    return if (bg.luminance() > 0.52f) Color(0xFF0F172A) else Color.White
}

private fun resolvePositionAxisTags(
    drawings: List<ChartDrawing>,
    decimals: Int,
    mainH: Float,
    tagH: Float,
    gapPx: Float,
    liveTopBound: Float,
    liveBottomBound: Float,
    defaultEntryColor: Color,
    yOf: (Double) -> Float
): List<PositionAxisItem> {
    val maxTop = (mainH - tagH - 2f).coerceAtLeast(2f)
    val items = mutableListOf<PositionAxisItem>()
    for (d in drawings) {
        if ((d.tool != DrawingTool.LONG_POS && d.tool != DrawingTool.SHORT_POS) || d.points.size < 2) continue
        val g = d.resolvedPositionGeometry()
        val pCfg = d.resolvedPositionConfig()
        val profitCol = Color(pCfg.profitColorHex)
        val stopCol = Color(pCfg.stopColorHex)
        val entryCol = if (pCfg.entryColorHex != 0L) Color(pCfg.entryColorHex) else defaultEntryColor

        fun addTag(price: Double, role: String, bg: Color) {
            val rawY = yOf(price)
            val offUp = rawY < 2f
            val offDown = rawY > mainH - 2f
            val prefix = when {
                offUp -> "▲$role"
                offDown -> "▼$role"
                else -> role
            }
            val desiredTop = (rawY - tagH * 0.5f).coerceIn(2f, maxTop)
            items.add(
                PositionAxisItem(
                    rawY = rawY,
                    desiredTop = desiredTop,
                    drawTop = desiredTop,
                    rolePrefix = prefix,
                    priceLabel = ExchangeCatalogData.formatPrice(price, decimals),
                    bg = bg,
                    fg = contrastingTextColor(bg)
                )
            )
        }

        addTag(g.targetPrice, "TP", profitCol)
        addTag(g.entryPrice, "E", entryCol)
        addTag(g.stopPrice, "SL", stopCol)
    }
    if (items.isEmpty()) return emptyList()

    items.sortBy { it.desiredTop }
    val step = tagH + gapPx
    val obsTop = liveTopBound - gapPx
    val obsBot = liveBottomBound + gapPx

    // First push labels off the fixed live price label (choosing the nearer side when possible)
    for (item in items) {
        val bottom = item.drawTop + tagH
        if (bottom > obsTop && item.drawTop < obsBot) {
            val aboveTop = obsTop - tagH
            val belowTop = obsBot
            val aboveValid = aboveTop >= 2f
            val belowValid = belowTop <= maxTop
            item.drawTop = when {
                aboveValid && belowValid -> {
                    val distAbove = abs(item.desiredTop - aboveTop)
                    val distBelow = abs(item.desiredTop - belowTop)
                    if (distAbove <= distBelow) aboveTop else belowTop
                }
                aboveValid -> aboveTop
                belowValid -> belowTop
                else -> aboveTop.coerceIn(2f, maxTop)
            }
        }
    }

    // Re-sort after live-price avoidance and resolve pairwise collisions downward then upward
    items.sortBy { it.drawTop }
    for (i in 1 until items.size) {
        val prev = items[i - 1]
        val cur = items[i]
        val minAllowed = prev.drawTop + step
        if (cur.drawTop < minAllowed) {
            var nextTop = minAllowed
            if (nextTop + tagH > obsTop && nextTop < obsBot) {
                nextTop = obsBot
            }
            cur.drawTop = nextTop.coerceAtMost(maxTop)
        }
    }
    for (i in items.size - 2 downTo 0) {
        val cur = items[i]
        val next = items[i + 1]
        val maxAllowed = next.drawTop - step
        if (cur.drawTop > maxAllowed) {
            var nextTop = maxAllowed
            if (nextTop + tagH > obsTop && nextTop < obsBot) {
                nextTop = obsTop - tagH
            }
            cur.drawTop = nextTop.coerceAtLeast(2f)
        }
    }
    // Final safety pass skipping obstacle strictly if space allows
    for (item in items) {
        item.drawTop = item.drawTop.coerceIn(2f, maxTop)
    }
    return items
}

private fun DrawScope.drawCompactAxisTag(
    textMeasurer: TextMeasurer,
    rolePrefix: String,
    priceText: String,
    top: Float,
    height: Float,
    plotW: Float,
    axisW: Float,
    bg: Color,
    fg: Color,
    compactMode: Boolean
) {
    val maxTextW = (axisW - 5.dp.toPx()).coerceAtLeast(24f)
    val label = "$rolePrefix $priceText"
    val baseSp = if (compactMode) 7.4f else 8.0f
    val m = textMeasurer.measureSingleLineAxisText(
        text = label,
        color = fg,
        baseFontSizeSp = baseSp,
        maxWidthPx = maxTextW,
        fontWeight = FontWeight.Bold
    )
    val boxLeft = plotW + 1.5.dp.toPx()
    val boxW = axisW - 3.dp.toPx()
    drawRoundRect(
        color = bg,
        topLeft = Offset(boxLeft, top),
        size = Size(boxW, height),
        cornerRadius = CornerRadius(3.dp.toPx())
    )
    drawText(
        m,
        topLeft = Offset(
            plotW + 3.dp.toPx(),
            top + (height - m.size.height) * 0.5f
        )
    )
}

private fun distPointToSegment(p: Offset, a: Offset, b: Offset): Float {
    val abx = b.x - a.x
    val aby = b.y - a.y
    val lenSq = abx * abx + aby * aby
    if (lenSq < 1e-4f) return hypot(p.x - a.x, p.y - a.y)
    val t = (((p.x - a.x) * abx + (p.y - a.y) * aby) / lenSq).coerceIn(0f, 1f)
    return hypot(p.x - (a.x + t * abx), p.y - (a.y + t * aby))
}

private fun findHitOverlayIndicator(
    pos: Offset,
    overlays: List<ComputedIndicator>,
    candleCount: Int,
    plotW: Float,
    mainH: Float,
    barSpacing: Float,
    rightOffsetBars: Float,
    priceLo: Double,
    priceHi: Double,
    logScale: Boolean,
    tolPx: Float
): ComputedIndicator? {
    if (candleCount <= 0 || overlays.isEmpty()) return null
    val rightBar = (candleCount - 1).toFloat() + rightOffsetBars
    val visibleBars = (plotW / barSpacing).coerceAtLeast(3f)
    val leftBar = rightBar - visibleBars
    val loIdx = max(0, leftBar.toInt() - 1)
    val hiIdx = min(candleCount - 1, rightBar.toInt() + 1)

    fun xOf(idx: Float): Float = plotW - (rightBar - idx) * barSpacing
    fun yOf(price: Double): Float {
        if (logScale && priceLo > 0.0 && priceHi > priceLo) {
            val lLo = ln(priceLo)
            val lHi = ln(priceHi)
            val lP = ln(max(price, 1e-9))
            return mainH - (((lP - lLo) / (lHi - lLo)) * mainH).toFloat()
        }
        val span = (priceHi - priceLo).coerceAtLeast(1e-9)
        return mainH - (((price - priceLo) / span) * mainH).toFloat()
    }

    var bestOverlay: ComputedIndicator? = null
    var bestDist = tolPx

    for (ind in overlays.asReversed()) {
        if (!ind.config.visible) continue
        var minDist = Float.POSITIVE_INFINITY

        val ms = ind.marketStructure
        if (ms != null) {
            for (b in ms.breaks) {
                val y = yOf(b.price)
                val a = Offset(xOf(b.fromBar.toFloat()), y)
                val c = Offset(xOf(b.toBar.toFloat()), y)
                minDist = min(minDist, distPointToSegment(pos, a, c))
            }
            for (lvl in ms.activeLevels) {
                val y = yOf(lvl.price)
                val a = Offset(xOf(lvl.startBar.toFloat()), y)
                val c = Offset(xOf(lvl.endBar.toFloat()), y)
                minDist = min(minDist, distPointToSegment(pos, a, c))
            }
            for (htf in ms.htfLevels) {
                val y = yOf(htf.price)
                val a = Offset(xOf(htf.startBar.toFloat()), y)
                val c = Offset(xOf(htf.endBar.toFloat()), y)
                minDist = min(minDist, distPointToSegment(pos, a, c))
            }
            for (sp in ms.swingPoints) {
                if (sp.barIndex in loIdx..hiIdx) {
                    val d = hypot(pos.x - xOf(sp.barIndex.toFloat()), pos.y - yOf(sp.price))
                    minDist = min(minDist, d)
                }
            }
        } else {
            for (line in ind.lines) {
                if (line.markerType != IndicatorMarkerType.NONE || line.isDots) {
                    for (i in loIdx..hiIdx) {
                        val v = line.data.getOrNull(i) ?: continue
                        val d = hypot(pos.x - xOf(i.toFloat()), pos.y - yOf(v))
                        minDist = min(minDist, d)
                    }
                } else {
                    var prev: Offset? = null
                    for (i in loIdx..hiIdx) {
                        val v = line.data.getOrNull(i)
                        if (v == null) {
                            prev = null
                            continue
                        }
                        val cur = Offset(xOf(i.toFloat()), yOf(v))
                        val p = prev
                        if (p != null) {
                            minDist = min(minDist, distPointToSegment(pos, p, cur))
                        } else {
                            minDist = min(minDist, hypot(pos.x - cur.x, pos.y - cur.y))
                        }
                        prev = cur
                    }
                }
            }
        }

        if (minDist <= bestDist) {
            bestDist = minDist
            bestOverlay = ind
        }
    }
    return bestOverlay
}

private fun extendSegmentOffsets(
    a: Offset,
    b: Offset,
    extendLeft: Boolean,
    extendRight: Boolean,
    extLen: Float
): Pair<Offset, Offset> {
    if (!extendLeft && !extendRight) return a to b
    val aIsLeft = a.x < b.x || (a.x == b.x && a.y <= b.y)
    val leftPt = if (aIsLeft) a else b
    val rightPt = if (aIsLeft) b else a
    val dx = rightPt.x - leftPt.x
    val dy = rightPt.y - leftPt.y
    val mag = hypot(dx, dy)
    if (mag < 1e-3f) return leftPt to rightPt
    val ux = dx / mag
    val uy = dy / mag
    val start = if (extendLeft) Offset(leftPt.x - ux * extLen, leftPt.y - uy * extLen) else leftPt
    val end = if (extendRight) Offset(rightPt.x + ux * extLen, rightPt.y + uy * extLen) else rightPt
    return start to end
}

private fun extendLineToXSpan(
    a: Offset,
    b: Offset,
    minX: Float,
    maxX: Float,
    extendLeft: Boolean,
    extendRight: Boolean,
    extLen: Float
): Pair<Offset, Offset> {
    if (!extendLeft && !extendRight) return a to b
    val leftPt = if (a.x <= b.x) a else b
    val rightPt = if (a.x <= b.x) b else a
    val dx = rightPt.x - leftPt.x
    if (abs(dx) < 0.5f) return extendSegmentOffsets(a, b, extendLeft, extendRight, extLen)
    val slope = (rightPt.y - leftPt.y) / dx
    val startX = if (extendLeft) min(leftPt.x, minX) else leftPt.x
    val endX = if (extendRight) max(rightPt.x, maxX) else rightPt.x
    return Offset(startX, leftPt.y + slope * (startX - leftPt.x)) to
        Offset(endX, leftPt.y + slope * (endX - leftPt.x))
}

private fun findHitDrawing(
    pos: Offset,
    drawings: List<ChartDrawing>,
    selectedId: String?,
    handleTol: Float,
    bodyTol: Float,
    plotW: Float,
    mainH: Float,
    xOf: (Float) -> Float,
    yOf: (Double) -> Float
): DrawingHit? {
    val ordered = if (selectedId != null) {
        drawings.sortedByDescending { it.id == selectedId }
    } else drawings

    // 1. Check control handles first on the currently selected drawing (when adjust points are visible)
    val minRectEdgePx = bodyTol * 0.92f
    for (d in ordered) {
        if (d.id == selectedId && !d.tool.isFreehand) {
            if (d.tool == DrawingTool.RECTANGLE && d.points.size >= 2) {
                var bestIdx: Int? = null
                var bestDist = handleTol
                rectangleHandles(d, plotW, minRectEdgePx, xOf, yOf).forEach { (idx, center) ->
                    val dist = hypot(pos.x - center.x, pos.y - center.y)
                    if (dist <= bestDist) {
                        bestDist = dist
                        bestIdx = idx
                    }
                }
                if (bestIdx != null) return DrawingHit(d, bestIdx)
            } else if ((d.tool == DrawingTool.LONG_POS || d.tool == DrawingTool.SHORT_POS) && d.points.size >= 2) {
                var bestIdx: Int? = null
                var bestDist = handleTol
                positionHandles(d, plotW, xOf, yOf).forEach { (idx, center) ->
                    val dist = hypot(pos.x - center.x, pos.y - center.y)
                    if (dist <= bestDist) {
                        bestDist = dist
                        bestIdx = idx
                    }
                }
                if (bestIdx != null) return DrawingHit(d, bestIdx)
            } else {
                var bestIdx: Int? = null
                var bestDist = handleTol
                d.points.forEachIndexed { idx, pt ->
                    val hx = xOf(pt.barIndex)
                    val hy = yOf(pt.price)
                    val dist = hypot(pos.x - hx, pos.y - hy)
                    if (dist <= bestDist) {
                        bestDist = dist
                        bestIdx = idx
                    }
                }
                if (bestIdx != null) return DrawingHit(d, bestIdx)
            }
        }
    }

    // 2. Check full drawing geometry
    for (d in ordered) {
        val pts = d.points
        if (pts.isEmpty()) continue
        val hit = when (d.tool) {
            DrawingTool.HLINE -> abs(yOf(pts[0].price) - pos.y) <= bodyTol
            DrawingTool.VLINE -> abs(xOf(pts[0].barIndex) - pos.x) <= bodyTol
            DrawingTool.CROSS_LINE -> abs(yOf(pts[0].price) - pos.y) <= bodyTol || abs(xOf(pts[0].barIndex) - pos.x) <= bodyTol
            DrawingTool.HRAY -> (d.extendLeft || pos.x >= xOf(pts[0].barIndex) - bodyTol) && abs(yOf(pts[0].price) - pos.y) <= bodyTol
            DrawingTool.TRENDLINE, DrawingTool.TREND_ANGLE, DrawingTool.INFO_LINE -> {
                if (pts.size < 2) false else {
                    val (s, e) = extendSegmentOffsets(
                        Offset(xOf(pts[0].barIndex), yOf(pts[0].price)),
                        Offset(xOf(pts[1].barIndex), yOf(pts[1].price)),
                        d.extendLeft,
                        d.extendRight,
                        max(plotW, mainH) * 2.5f + 1600f
                    )
                    distPointToSegment(pos, s, e) <= bodyTol
                }
            }
            DrawingTool.ARROW -> {
                if (pts.size < 2) false else distPointToSegment(
                    pos,
                    Offset(xOf(pts[0].barIndex), yOf(pts[0].price)),
                    Offset(xOf(pts[1].barIndex), yOf(pts[1].price))
                ) <= bodyTol
            }
            DrawingTool.CALLOUT -> {
                if (pts.size < 2) false else {
                    val a = Offset(xOf(pts[0].barIndex), yOf(pts[0].price))
                    val b = Offset(xOf(pts[1].barIndex), yOf(pts[1].price))
                    val onStem = distPointToSegment(pos, a, b) <= bodyTol
                    val inBox = pos.x in (b.x - bodyTol)..(b.x + 115f + bodyTol) &&
                        pos.y in (b.y - 18f - bodyTol)..(b.y + 18f + bodyTol)
                    onStem || inBox
                }
            }
            DrawingTool.PRICE_LABEL -> {
                val x = xOf(pts[0].barIndex); val y = yOf(pts[0].price)
                pos.x in (x - bodyTol)..(x + 125f + bodyTol) &&
                    pos.y in (y - 16f - bodyTol)..(y + 16f + bodyTol)
            }
            DrawingTool.FLAG_MARK -> {
                val x = xOf(pts[0].barIndex); val y = yOf(pts[0].price)
                pos.x in (x - bodyTol)..(x + 48f + bodyTol) &&
                    pos.y in (y - 68f - bodyTol)..(y + bodyTol)
            }
            DrawingTool.RAY -> {
                if (pts.size < 2) false else {
                    val a = Offset(xOf(pts[0].barIndex), yOf(pts[0].price))
                    val b = Offset(xOf(pts[1].barIndex), yOf(pts[1].price))
                    val dx = b.x - a.x; val dy = b.y - a.y
                    val mag = hypot(dx, dy).coerceAtLeast(1f)
                    val start = if (d.extendLeft) Offset(a.x - dx / mag * 3000f, a.y - dy / mag * 3000f) else a
                    val far = Offset(a.x + dx / mag * 3000f, a.y + dy / mag * 3000f)
                    distPointToSegment(pos, start, far) <= bodyTol
                }
            }
            DrawingTool.EXTENDED -> {
                if (pts.size < 2) false else {
                    val a = Offset(xOf(pts[0].barIndex), yOf(pts[0].price))
                    val b = Offset(xOf(pts[1].barIndex), yOf(pts[1].price))
                    val dx = b.x - a.x; val dy = b.y - a.y
                    val mag = hypot(dx, dy).coerceAtLeast(1f)
                    val farA = Offset(a.x - dx / mag * 3000f, a.y - dy / mag * 3000f)
                    val farB = Offset(a.x + dx / mag * 3000f, a.y + dy / mag * 3000f)
                    distPointToSegment(pos, farA, farB) <= bodyTol
                }
            }
            DrawingTool.RECTANGLE -> {
                if (pts.size < 2) false else {
                    val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                    val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                    val l = (if (d.extendLeft) 0f else min(x1, x2)) - bodyTol
                    val r = (if (d.extendRight) plotW else max(x1, x2)) + bodyTol
                    val t = min(y1, y2) - bodyTol; val b = max(y1, y2) + bodyTol
                    pos.x in l..r && pos.y in t..b
                }
            }
            DrawingTool.ELLIPSE, DrawingTool.GANN_BOX,
            DrawingTool.DATE_PRICE_RANGE, DrawingTool.MEASURE -> {
                if (pts.size < 2) false else {
                    val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                    val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                    val l = min(x1, x2) - bodyTol; val r = max(x1, x2) + bodyTol
                    val t = min(y1, y2) - bodyTol; val b = max(y1, y2) + bodyTol
                    pos.x in l..r && pos.y in t..b
                }
            }
            DrawingTool.PRICE_RANGE -> {
                if (pts.size < 2) false else {
                    val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                    val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                    val rawL = min(x1, x2)
                    val rawR = max(max(x1, x2), rawL + 70f)
                    val l = (if (d.extendLeft) 0f else rawL) - bodyTol
                    val r = (if (d.extendRight) plotW else rawR) + bodyTol
                    val t = min(y1, y2) - bodyTol; val b = max(y1, y2) + bodyTol
                    pos.x in l..r && pos.y in t..b
                }
            }
            DrawingTool.DATE_RANGE -> {
                if (pts.size < 2) false else {
                    val x1 = xOf(pts[0].barIndex); val x2 = xOf(pts[1].barIndex)
                    val yMid = (yOf(pts[0].price) + yOf(pts[1].price)) * 0.5f
                    val l = min(x1, x2) - bodyTol; val r = max(x1, x2) + bodyTol
                    pos.x in l..r && pos.y in (yMid - 34f - bodyTol)..(yMid + 34f + bodyTol)
                }
            }
            DrawingTool.LONG_POS, DrawingTool.SHORT_POS -> {
                if (pts.size < 2) false else {
                    val g = d.resolvedPositionGeometry()
                    val rawL = xOf(g.leftBar)
                    val rawR = max(xOf(g.rightBar), rawL + 6f)
                    val xLeft = (if (d.extendLeft) 0f else rawL) - bodyTol
                    val xRight = (if (d.extendRight) plotW else rawR) + bodyTol
                    val yTop = min(yOf(g.targetPrice), yOf(g.stopPrice)) - bodyTol
                    val yBot = max(yOf(g.targetPrice), yOf(g.stopPrice)) + bodyTol
                    pos.x in xLeft..xRight && pos.y in yTop..yBot
                }
            }
            DrawingTool.CIRCLE -> {
                if (pts.size < 2) false else {
                    val cx = xOf(pts[0].barIndex); val cy = yOf(pts[0].price)
                    val rx = xOf(pts[1].barIndex); val ry = yOf(pts[1].price)
                    val r = hypot(rx - cx, ry - cy)
                    abs(hypot(pos.x - cx, pos.y - cy) - r) <= bodyTol || hypot(pos.x - cx, pos.y - cy) <= r
                }
            }
            DrawingTool.TRIANGLE -> {
                if (pts.size < 2) false else {
                    val p0 = Offset(xOf(pts[0].barIndex), yOf(pts[0].price))
                    val p1 = Offset(xOf(pts[1].barIndex), yOf(pts[1].price))
                    val hitEdge = distPointToSegment(pos, p0, p1) <= bodyTol
                    if (pts.size >= 3) {
                        val p2 = Offset(xOf(pts[2].barIndex), yOf(pts[2].price))
                        hitEdge ||
                            distPointToSegment(pos, p1, p2) <= bodyTol ||
                            distPointToSegment(pos, p2, p0) <= bodyTol
                    } else hitEdge
                }
            }
            DrawingTool.PARALLEL -> {
                if (pts.size < 2) false else {
                    val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                    val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                    val extLen = max(plotW, mainH) * 2.5f + 1600f
                    val (sBase, eBase) = extendSegmentOffsets(Offset(x1, y1), Offset(x2, y2), d.extendLeft, d.extendRight, extLen)
                    val baseHit = distPointToSegment(pos, sBase, eBase) <= bodyTol
                    if (pts.size >= 3) {
                        val dy = yOf(pts[2].price) - ((y1 + y2) / 2f)
                        val oppHit = distPointToSegment(pos, Offset(sBase.x, sBase.y + dy), Offset(eBase.x, eBase.y + dy)) <= bodyTol
                        val midHit = distPointToSegment(pos, Offset(sBase.x, sBase.y + dy * 0.5f), Offset(eBase.x, eBase.y + dy * 0.5f)) <= bodyTol
                        baseHit || oppHit || midHit
                    } else baseHit
                }
            }
            DrawingTool.FLAT_CHANNEL -> {
                if (pts.size < 2) false else {
                    val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                    val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                    val extLen = max(plotW, mainH) * 2.5f + 1600f
                    val (sBase, eBase) = extendLineToXSpan(Offset(x1, y1), Offset(x2, y2), -400f, plotW + 400f, d.extendLeft, d.extendRight, extLen)
                    val baseHit = distPointToSegment(pos, sBase, eBase) <= bodyTol
                    if (pts.size >= 3) {
                        val y3 = yOf(pts[2].price)
                        baseHit || distPointToSegment(pos, Offset(sBase.x, y3), Offset(eBase.x, y3)) <= bodyTol
                    } else baseHit
                }
            }
            DrawingTool.DISJOINT_CHANNEL -> {
                if (pts.size < 2) false else {
                    val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                    val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                    val extLen = max(plotW, mainH) * 2.5f + 1600f
                    val (sBase, eBase) = extendLineToXSpan(Offset(x1, y1), Offset(x2, y2), -400f, plotW + 400f, d.extendLeft, d.extendRight, extLen)
                    val baseHit = distPointToSegment(pos, sBase, eBase) <= bodyTol
                    if (pts.size >= 3) {
                        val y3 = yOf(pts[2].price)
                        val oppY2 = y3 - (y2 - y1)
                        val (sOpp, eOpp) = extendLineToXSpan(Offset(x1, y3), Offset(x2, oppY2), -400f, plotW + 400f, d.extendLeft, d.extendRight, extLen)
                        baseHit || distPointToSegment(pos, sOpp, eOpp) <= bodyTol
                    } else baseHit
                }
            }
            DrawingTool.FIB_CHANNEL -> {
                if (pts.size < 2) false else {
                    val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                    val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                    val extLen = max(plotW, mainH) * 2.5f + 1600f
                    val (sBase, eBase) = extendSegmentOffsets(Offset(x1, y1), Offset(x2, y2), d.extendLeft, d.extendRight, extLen)
                    val baseHit = distPointToSegment(pos, sBase, eBase) <= bodyTol
                    if (pts.size >= 3) {
                        val baseDy = yOf(pts[2].price) - ((y1 + y2) / 2f)
                        val enabledLvls = d.resolvedFibConfig().levels.filter { it.enabled }
                        baseHit || enabledLvls.any { lvl ->
                            val dy = baseDy * lvl.ratio.toFloat()
                            distPointToSegment(pos, Offset(sBase.x, sBase.y + dy), Offset(eBase.x, eBase.y + dy)) <= bodyTol
                        }
                    } else baseHit
                }
            }
            DrawingTool.PITCHFORK, DrawingTool.SCHIFF_PITCHFORK -> {
                if (pts.size < 2) false else {
                    val x0 = xOf(pts[0].barIndex); val y0 = yOf(pts[0].price)
                    val x1 = xOf(pts[1].barIndex); val y1 = yOf(pts[1].price)
                    if (pts.size >= 3) {
                        val x2 = xOf(pts[2].barIndex); val y2 = yOf(pts[2].price)
                        val oy = if (d.tool == DrawingTool.SCHIFF_PITCHFORK) (y0 + y1) * 0.5f else y0
                        val midX = (x1 + x2) * 0.5f; val midY = (y1 + y2) * 0.5f
                        val dx = midX - x0; val dy = midY - oy
                        val scale = if (abs(dx) > 0.5f || abs(dy) > 0.5f) 2400f / hypot(dx, dy) else 1f
                        distPointToSegment(pos, Offset(x1, y1), Offset(x2, y2)) <= bodyTol ||
                            distPointToSegment(pos, Offset(x0, oy), Offset(x0 + dx * scale, oy + dy * scale)) <= bodyTol ||
                            distPointToSegment(pos, Offset(x1, y1), Offset(x1 + dx * scale, y1 + dy * scale)) <= bodyTol ||
                            distPointToSegment(pos, Offset(x2, y2), Offset(x2 + dx * scale, y2 + dy * scale)) <= bodyTol
                    } else {
                        distPointToSegment(pos, Offset(x0, y0), Offset(x1, y1)) <= bodyTol
                    }
                }
            }
            DrawingTool.GANN_FAN -> {
                if (pts.size < 2) false else {
                    val ox = xOf(pts[0].barIndex); val oy = yOf(pts[0].price)
                    val dx = xOf(pts[1].barIndex) - ox; val dy = yOf(pts[1].price) - oy
                    listOf(0.25f, 0.5f, 1f, 2f, 4f).any { s ->
                        val sx = dx; val sy = dy * s
                        val mag = hypot(sx, sy)
                        if (mag > 0.5f) {
                            val sc = 2400f / mag
                            distPointToSegment(pos, Offset(ox, oy), Offset(ox + sx * sc, oy + sy * sc)) <= bodyTol
                        } else false
                    }
                }
            }
            DrawingTool.FIB_RET, DrawingTool.FIB_EXT -> {
                if (pts.size < 2) false else {
                    val cfg = d.resolvedFibConfig()
                    val x1 = xOf(pts[0].barIndex); val x2 = xOf(pts.last().barIndex)
                    val rawL = min(x1, x2); val rawR = max(max(x1, x2), rawL + 36f)
                    val l = (if (d.extendLeft) 0f else rawL) - bodyTol
                    val r = (if (d.extendRight) plotW else rawR) + bodyTol
                    val ys = pts.map { yOf(it.price) }.toMutableList()
                    val enabledLevels = cfg.levels.filter { it.enabled }
                    if (d.tool == DrawingTool.FIB_RET) {
                        val pStart = if (cfg.reverse) pts[1].price else pts[0].price
                        val pEnd = if (cfg.reverse) pts[0].price else pts[1].price
                        enabledLevels.forEach { lvl ->
                            ys.add(yOf(pEnd + (pStart - pEnd) * lvl.ratio))
                        }
                    } else {
                        val baseDiff = pts[1].price - pts[0].price
                        val dirDiff = if (cfg.reverse) -baseDiff else baseDiff
                        val anchor = if (pts.size >= 3) pts[2].price else pts[1].price
                        enabledLevels.forEach { lvl ->
                            ys.add(yOf(anchor + dirDiff * lvl.ratio))
                        }
                    }
                    val t = ys.min() - bodyTol; val b = ys.max() + bodyTol
                    pos.x in l..r && pos.y in t..b
                }
            }
            DrawingTool.FIB_TIME -> {
                if (pts.size < 2) false else {
                    val unitBars = max(1f, abs(pts[1].barIndex - pts[0].barIndex))
                    val dir = if (pts[1].barIndex >= pts[0].barIndex) 1f else -1f
                    val anchorHit = distPointToSegment(
                        pos,
                        Offset(xOf(pts[0].barIndex), yOf(pts[0].price)),
                        Offset(xOf(pts[1].barIndex), yOf(pts[1].price))
                    ) <= bodyTol
                    val enabledLevels = d.resolvedFibConfig().levels.filter { it.enabled }
                    anchorHit || enabledLevels.any { lvl ->
                        val bx = xOf(pts[0].barIndex + dir * unitBars * lvl.ratio.toFloat())
                        bx in 0f..plotW && abs(pos.x - bx) <= bodyTol
                    }
                }
            }
            else -> {
                if (pts.size == 1) {
                    hypot(pos.x - xOf(pts[0].barIndex), pos.y - yOf(pts[0].price)) <= bodyTol * 1.5f
                } else {
                    val segHit = (0 until pts.lastIndex).any { idx ->
                        distPointToSegment(
                            pos,
                            Offset(xOf(pts[idx].barIndex), yOf(pts[idx].price)),
                            Offset(xOf(pts[idx + 1].barIndex), yOf(pts[idx + 1].price))
                        ) <= bodyTol
                    }
                    val hsNeckHit = d.tool == DrawingTool.HEAD_SHOULDERS && pts.size >= 4 &&
                        distPointToSegment(
                            pos,
                            Offset(xOf(pts[1].barIndex), yOf(pts[1].price)),
                            Offset(xOf(pts[3].barIndex), yOf(pts[3].price))
                        ) <= bodyTol
                    segHit || hsNeckHit
                }
            }
        }
        if (hit && pos.y <= mainH) return DrawingHit(d, null)
    }
    return null
}

private fun DrawScope.drawChartDrawings(
    drawings: List<ChartDrawing>,
    selectedDrawingId: String?,
    draftTool: DrawingTool?,
    draftPoints: List<ChartPoint>,
    draftColorHex: Long,
    palette: YouChartColors,
    plotW: Float,
    mainH: Float,
    barSpacing: Float,
    xOf: (Float) -> Float,
    yOf: (Double) -> Float,
    textMeasurer: TextMeasurer,
    decimals: Int
) {
    val all = if (draftTool != null && draftPoints.isNotEmpty()) {
        val draftCol = if (draftTool == DrawingTool.HIGHLIGHTER) 0xFFF5A524L else draftColorHex
        drawings + ChartDrawing("draft", "", draftTool, draftPoints, draftCol, 2.2f)
    } else drawings

    fun drawSmallTag(text: String, x: Float, y: Float, borderCol: Color, bgCol: Color = palette.surface.copy(alpha = 0.92f), textCol: Color = palette.ink) {
        val m = textMeasurer.measure(text, TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = textCol))
        val bx = x.coerceIn(4f, max(4f, plotW - m.size.width - 12f))
        val by = y.coerceIn(4f, max(4f, mainH - m.size.height - 8f))
        drawRoundRect(bgCol, Offset(bx, by), Size(m.size.width + 8.dp.toPx(), m.size.height + 4.dp.toPx()), CornerRadius(4.dp.toPx()))
        drawRoundRect(borderCol, Offset(bx, by), Size(m.size.width + 8.dp.toPx(), m.size.height + 4.dp.toPx()), CornerRadius(4.dp.toPx()), style = Stroke(1f))
        drawText(m, topLeft = Offset(bx + 4.dp.toPx(), by + 2.dp.toPx()))
    }

    val placedPositionRects = mutableListOf<Rect>()

    fun drawPositionPill(
        text: String,
        preferredX: Float,
        preferredY: Float,
        borderCol: Color,
        bgCol: Color,
        textCol: Color,
        fontSp: Float,
        maxWidthPx: Float
    ) {
        val padH = 4.dp.toPx()
        val padV = 1.8.dp.toPx()
        val m = textMeasurer.measure(
            text = text,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontSize = fontSp.sp,
                fontWeight = FontWeight.Bold,
                color = textCol,
                lineHeight = (fontSp + 1.8f).sp
            ),
            constraints = androidx.compose.ui.unit.Constraints(
                maxWidth = maxWidthPx.roundToInt().coerceAtLeast(36)
            )
        )
        val pw = m.size.width + padH * 2f
        val ph = m.size.height + padV * 2f
        val bx = preferredX.coerceIn(3f, max(3f, plotW - pw - 3f))
        var by = preferredY.coerceIn(3f, max(3f, mainH - ph - 3f))

        // Avoid overlapping any previously placed position label
        var attempts = 0
        while (attempts < 8) {
            val candidate = Rect(bx, by, bx + pw, by + ph)
            val hit = placedPositionRects.firstOrNull { it.overlaps(candidate) } ?: break
            val downCandidate = hit.bottom + 2.dp.toPx()
            val upCandidate = hit.top - ph - 2.dp.toPx()
            by = when {
                downCandidate + ph <= mainH - 3f -> downCandidate
                upCandidate >= 3f -> upCandidate
                else -> by
            }
            attempts++
        }
        val finalRect = Rect(bx, by, bx + pw, by + ph)
        placedPositionRects.add(finalRect)

        drawRoundRect(
            color = bgCol,
            topLeft = Offset(bx, by),
            size = Size(pw, ph),
            cornerRadius = CornerRadius(3.dp.toPx())
        )
        drawRoundRect(
            color = borderCol,
            topLeft = Offset(bx, by),
            size = Size(pw, ph),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = Stroke(0.9f)
        )
        drawText(m, topLeft = Offset(bx + padH, by + padV))
    }

    for (d in all) {
        val col = Color(d.colorHex)
        val pts = d.points
        val isSelected = d.id == selectedDrawingId
        val fillA = d.fillAlpha.coerceIn(0f, 0.7f)
        val dashEffect = when (d.lineStyle) {
            DrawingLineStyle.SOLID -> null
            DrawingLineStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(d.strokeWidth * 4.5f + 8f, d.strokeWidth * 2.5f + 5f))
            DrawingLineStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(d.strokeWidth.coerceAtLeast(2f), d.strokeWidth * 2.5f + 4f))
        }
        if (pts.isEmpty()) continue
        val isDraft = d.id == "draft"
        if (!d.tool.isFreehand && (isSelected || isDraft)) {
            if (isSelected && d.tool == DrawingTool.RECTANGLE && pts.size >= 2) {
                val handles = rectangleHandles(d, plotW, 24.dp.toPx(), xOf, yOf)
                handles.forEach { (hIdx, center) ->
                    when (hIdx) {
                        4, 5 -> {
                            val pw = 13.dp.toPx()
                            val ph = 6.5.dp.toPx()
                            val tl = Offset(center.x - pw * 0.5f, center.y - ph * 0.5f)
                            val cr = CornerRadius(ph * 0.5f, ph * 0.5f)
                            drawRoundRect(palette.bg, topLeft = tl, size = Size(pw, ph), cornerRadius = cr)
                            drawRoundRect(palette.accent, topLeft = tl, size = Size(pw, ph), cornerRadius = cr, style = Stroke(2.0f))
                            drawRoundRect(
                                col,
                                topLeft = Offset(tl.x + 2.4.dp.toPx(), tl.y + 1.6.dp.toPx()),
                                size = Size(pw - 4.8.dp.toPx(), ph - 3.2.dp.toPx()),
                                cornerRadius = cr
                            )
                        }
                        6, 7 -> {
                            val pw = 6.5.dp.toPx()
                            val ph = 13.dp.toPx()
                            val tl = Offset(center.x - pw * 0.5f, center.y - ph * 0.5f)
                            val cr = CornerRadius(pw * 0.5f, pw * 0.5f)
                            drawRoundRect(palette.bg, topLeft = tl, size = Size(pw, ph), cornerRadius = cr)
                            drawRoundRect(palette.accent, topLeft = tl, size = Size(pw, ph), cornerRadius = cr, style = Stroke(2.0f))
                            drawRoundRect(
                                col,
                                topLeft = Offset(tl.x + 1.6.dp.toPx(), tl.y + 2.4.dp.toPx()),
                                size = Size(pw - 3.2.dp.toPx(), ph - 4.8.dp.toPx()),
                                cornerRadius = cr
                            )
                        }
                        else -> {
                            drawCircle(palette.bg, radius = 7.5.dp.toPx(), center = center)
                            drawCircle(palette.accent, radius = 7.5.dp.toPx(), center = center, style = Stroke(2.2f))
                            drawCircle(col, radius = 4.0.dp.toPx(), center = center)
                        }
                    }
                }
            } else if (isSelected && (d.tool == DrawingTool.LONG_POS || d.tool == DrawingTool.SHORT_POS) && pts.size >= 2) {
                val pCfg = d.resolvedPositionConfig()
                val isLong = d.tool == DrawingTool.LONG_POS
                val handles = positionHandles(d, plotW, xOf, yOf)
                handles.forEach { (hIdx, center) ->
                    val hColor = when (hIdx) {
                        0, 1, 4 -> Color(if (isLong) pCfg.profitColorHex else pCfg.stopColorHex)
                        2, 3, 5 -> Color(if (isLong) pCfg.stopColorHex else pCfg.profitColorHex)
                        8 -> if (pCfg.entryColorHex != 0L) Color(pCfg.entryColorHex) else palette.ink
                        else -> palette.accent
                    }
                    when (hIdx) {
                        4, 5, 8 -> {
                            val pw = 14.dp.toPx()
                            val ph = 6.8.dp.toPx()
                            val tl = Offset(center.x - pw * 0.5f, center.y - ph * 0.5f)
                            val cr = CornerRadius(ph * 0.5f, ph * 0.5f)
                            drawRoundRect(palette.bg, topLeft = tl, size = Size(pw, ph), cornerRadius = cr)
                            drawRoundRect(palette.accent, topLeft = tl, size = Size(pw, ph), cornerRadius = cr, style = Stroke(2.0f))
                            drawRoundRect(
                                hColor,
                                topLeft = Offset(tl.x + 2.4.dp.toPx(), tl.y + 1.6.dp.toPx()),
                                size = Size(pw - 4.8.dp.toPx(), ph - 3.2.dp.toPx()),
                                cornerRadius = cr
                            )
                        }
                        6, 7 -> {
                            val pw = 6.8.dp.toPx()
                            val ph = 14.dp.toPx()
                            val tl = Offset(center.x - pw * 0.5f, center.y - ph * 0.5f)
                            val cr = CornerRadius(pw * 0.5f, pw * 0.5f)
                            drawRoundRect(palette.bg, topLeft = tl, size = Size(pw, ph), cornerRadius = cr)
                            drawRoundRect(palette.accent, topLeft = tl, size = Size(pw, ph), cornerRadius = cr, style = Stroke(2.0f))
                            drawRoundRect(
                                hColor,
                                topLeft = Offset(tl.x + 1.6.dp.toPx(), tl.y + 2.4.dp.toPx()),
                                size = Size(pw - 3.2.dp.toPx(), ph - 4.8.dp.toPx()),
                                cornerRadius = cr
                            )
                        }
                        else -> {
                            drawCircle(palette.bg, radius = 7.5.dp.toPx(), center = center)
                            drawCircle(palette.accent, radius = 7.5.dp.toPx(), center = center, style = Stroke(2.2f))
                            drawCircle(hColor, radius = 4.0.dp.toPx(), center = center)
                        }
                    }
                }
            } else {
                pts.forEach { p ->
                    val center = Offset(xOf(p.barIndex), yOf(p.price))
                    if (isSelected) {
                        drawCircle(palette.bg, radius = 8.5.dp.toPx(), center = center)
                        drawCircle(palette.accent, radius = 8.5.dp.toPx(), center = center, style = Stroke(2.4f))
                        drawCircle(col, radius = 4.4.dp.toPx(), center = center)
                    } else {
                        drawCircle(palette.bg.copy(alpha = 0.85f), radius = 4.6.dp.toPx(), center = center)
                        drawCircle(col, radius = 3.6.dp.toPx(), center = center)
                    }
                }
                if (isSelected && d.tool == DrawingTool.HLINE) {
                    val hy = yOf(pts[0].price)
                    if (hy in 0f..mainH) {
                        val midCenter = Offset(plotW * 0.5f, hy)
                        drawCircle(palette.bg, radius = 7.5.dp.toPx(), center = midCenter)
                        drawCircle(palette.accent, radius = 7.5.dp.toPx(), center = midCenter, style = Stroke(2.2f))
                        drawCircle(col, radius = 3.8.dp.toPx(), center = midCenter)
                    }
                } else if (isSelected && d.tool == DrawingTool.VLINE) {
                    val vx = xOf(pts[0].barIndex)
                    if (vx in 0f..plotW) {
                        val midCenter = Offset(vx, mainH * 0.5f)
                        drawCircle(palette.bg, radius = 7.5.dp.toPx(), center = midCenter)
                        drawCircle(palette.accent, radius = 7.5.dp.toPx(), center = midCenter, style = Stroke(2.2f))
                        drawCircle(col, radius = 3.8.dp.toPx(), center = midCenter)
                    }
                }
            }
        }

        when (d.tool) {
            DrawingTool.HLINE -> {
                val y = yOf(pts[0].price)
                if (y in 0f..mainH) drawLine(col, Offset(0f, y), Offset(plotW, y), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
            }
            DrawingTool.VLINE -> {
                val x = xOf(pts[0].barIndex)
                if (x in 0f..plotW) drawLine(col, Offset(x, 0f), Offset(x, mainH), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
            }
            DrawingTool.CROSS_LINE -> {
                val x = xOf(pts[0].barIndex)
                val y = yOf(pts[0].price)
                if (y in 0f..mainH) drawLine(col, Offset(0f, y), Offset(plotW, y), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                if (x in 0f..plotW) drawLine(col, Offset(x, 0f), Offset(x, mainH), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
            }
            DrawingTool.HRAY -> {
                val x = xOf(pts[0].barIndex)
                val y = yOf(pts[0].price)
                val startX = if (d.extendLeft) 0f else x
                if (y in 0f..mainH) drawLine(col, Offset(startX, y), Offset(plotW, y), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
            }
            DrawingTool.TRENDLINE -> if (pts.size >= 2) {
                val extLen = max(plotW, mainH) * 2.5f + 1600f
                val (s, e) = extendSegmentOffsets(
                    Offset(xOf(pts[0].barIndex), yOf(pts[0].price)),
                    Offset(xOf(pts[1].barIndex), yOf(pts[1].price)),
                    d.extendLeft,
                    d.extendRight,
                    extLen
                )
                drawLine(col, s, e, strokeWidth = d.strokeWidth, pathEffect = dashEffect)
            }
            DrawingTool.TREND_ANGLE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val extLen = max(plotW, mainH) * 2.5f + 1600f
                val (s, e) = extendSegmentOffsets(Offset(x1, y1), Offset(x2, y2), d.extendLeft, d.extendRight, extLen)
                drawLine(col, s, e, strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                drawLine(col.copy(alpha = 0.5f), Offset(x1, y1), Offset(x2, y1), strokeWidth = 1.1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
                if (d.showLabels) {
                    val deg = Math.toDegrees(atan2((y1 - y2).toDouble(), (x2 - x1).toDouble()))
                    drawSmallTag("${"%.1f".format(deg)}°", (x1 + x2) * 0.5f - 18f, y1 - 24f, col)
                }
            }
            DrawingTool.INFO_LINE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val extLen = max(plotW, mainH) * 2.5f + 1600f
                val (s, e) = extendSegmentOffsets(Offset(x1, y1), Offset(x2, y2), d.extendLeft, d.extendRight, extLen)
                drawLine(col, s, e, strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                if (d.showLabels) {
                    val diff = pts[1].price - pts[0].price
                    val pct = if (pts[0].price != 0.0) (diff / pts[0].price) * 100.0 else 0.0
                    val bars = abs((pts[1].barIndex - pts[0].barIndex).roundToInt())
                    val lbl = "${if (diff >= 0) "+" else ""}${ExchangeCatalogData.formatPrice(diff, decimals)} (${"%.2f".format(pct)}%) · ${bars}b"
                    drawSmallTag(lbl, (x1 + x2) * 0.5f - 40f, (y1 + y2) * 0.5f - 24f, col)
                }
            }
            DrawingTool.ARROW -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                val headLen = 12.dp.toPx()
                val a1 = angle + Math.toRadians(150.0)
                val a2 = angle - Math.toRadians(150.0)
                drawLine(col, Offset(x2, y2), Offset(x2 + (headLen * cos(a1)).toFloat(), y2 + (headLen * sin(a1)).toFloat()), strokeWidth = d.strokeWidth)
                drawLine(col, Offset(x2, y2), Offset(x2 + (headLen * cos(a2)).toFloat(), y2 + (headLen * sin(a2)).toFloat()), strokeWidth = d.strokeWidth)
            }
            DrawingTool.ARROW_UP -> {
                val cx = xOf(pts[0].barIndex); val cy = yOf(pts[0].price)
                val s = 10.dp.toPx()
                val p = Path().apply {
                    moveTo(cx, cy - s)
                    lineTo(cx + s * 0.7f, cy)
                    lineTo(cx + s * 0.25f, cy)
                    lineTo(cx + s * 0.25f, cy + s * 0.9f)
                    lineTo(cx - s * 0.25f, cy + s * 0.9f)
                    lineTo(cx - s * 0.25f, cy)
                    lineTo(cx - s * 0.7f, cy)
                    close()
                }
                drawPath(p, if (d.colorHex != 0xFF089981L) col else palette.pos)
            }
            DrawingTool.ARROW_DOWN -> {
                val cx = xOf(pts[0].barIndex); val cy = yOf(pts[0].price)
                val s = 10.dp.toPx()
                val p = Path().apply {
                    moveTo(cx, cy + s)
                    lineTo(cx + s * 0.7f, cy)
                    lineTo(cx + s * 0.25f, cy)
                    lineTo(cx + s * 0.25f, cy - s * 0.9f)
                    lineTo(cx - s * 0.25f, cy - s * 0.9f)
                    lineTo(cx - s * 0.25f, cy)
                    lineTo(cx - s * 0.7f, cy)
                    close()
                }
                drawPath(p, if (d.colorHex != 0xFFF23645L) col else palette.neg)
            }
            DrawingTool.RAY -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val dx = x2 - x1; val dy = y2 - y1
                if (abs(dx) > 0.5f || abs(dy) > 0.5f) {
                    val scale = 3000f / hypot(dx, dy)
                    val start = if (d.extendLeft) Offset(x1 - dx * scale, y1 - dy * scale) else Offset(x1, y1)
                    drawLine(col, start, Offset(x1 + dx * scale, y1 + dy * scale), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                }
            }
            DrawingTool.EXTENDED -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val dx = x2 - x1; val dy = y2 - y1
                if (abs(dx) > 0.5f || abs(dy) > 0.5f) {
                    val scale = 3000f / hypot(dx, dy)
                    drawLine(col, Offset(x1 - dx * scale, y1 - dy * scale), Offset(x1 + dx * scale, y1 + dy * scale), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                }
            }
            DrawingTool.RECTANGLE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val left = if (d.extendLeft) -6f else min(x1, x2)
                val right = if (d.extendRight) plotW + 6f else max(x1, x2)
                val tl = Offset(min(left, right), min(y1, y2))
                val sz = Size(abs(right - left), abs(y2 - y1))
                if (fillA > 0.005f) drawRect(col.copy(alpha = fillA), tl, sz)
                drawRect(col, tl, sz, style = Stroke(d.strokeWidth, pathEffect = dashEffect))
            }
            DrawingTool.CIRCLE -> if (pts.size >= 2) {
                val cx = xOf(pts[0].barIndex); val cy = yOf(pts[0].price)
                val rx = xOf(pts[1].barIndex); val ry = yOf(pts[1].price)
                val r = hypot(rx - cx, ry - cy)
                if (fillA > 0.005f) drawCircle(col.copy(alpha = fillA), radius = r, center = Offset(cx, cy))
                drawCircle(col, radius = r, center = Offset(cx, cy), style = Stroke(d.strokeWidth, pathEffect = dashEffect))
            }
            DrawingTool.ELLIPSE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val tl = Offset(min(x1, x2), min(y1, y2))
                val sz = Size(abs(x2 - x1).coerceAtLeast(8f), abs(y2 - y1).coerceAtLeast(8f))
                if (fillA > 0.005f) drawOval(col.copy(alpha = fillA), tl, sz)
                drawOval(col, tl, sz, style = Stroke(d.strokeWidth, pathEffect = dashEffect))
            }
            DrawingTool.TRIANGLE -> if (pts.size >= 2) {
                val path = Path().apply {
                    moveTo(xOf(pts[0].barIndex), yOf(pts[0].price))
                    lineTo(xOf(pts[1].barIndex), yOf(pts[1].price))
                    if (pts.size >= 3) {
                        lineTo(xOf(pts[2].barIndex), yOf(pts[2].price))
                        close()
                    }
                }
                if (pts.size >= 3 && fillA > 0.005f) drawPath(path, col.copy(alpha = fillA))
                drawPath(path, col, style = Stroke(d.strokeWidth, pathEffect = dashEffect))
            }
            DrawingTool.BRUSH, DrawingTool.HIGHLIGHTER -> if (pts.size >= 2) {
                val p = Path().apply {
                    moveTo(xOf(pts[0].barIndex), yOf(pts[0].price))
                    for (i in 1 until pts.size) lineTo(xOf(pts[i].barIndex), yOf(pts[i].price))
                }
                val isHi = d.tool == DrawingTool.HIGHLIGHTER
                drawPath(
                    path = p,
                    color = if (isHi) col.copy(alpha = (d.fillAlpha * 2.4f).coerceIn(0.15f, 0.7f)) else col,
                    style = Stroke(width = if (isHi) 14.dp.toPx() else d.strokeWidth * 1.4f, cap = StrokeCap.Round, pathEffect = dashEffect)
                )
            }
            DrawingTool.POLYLINE -> if (pts.size >= 2) {
                val p = Path().apply {
                    moveTo(xOf(pts[0].barIndex), yOf(pts[0].price))
                    for (i in 1 until pts.size) lineTo(xOf(pts[i].barIndex), yOf(pts[i].price))
                }
                drawPath(p, col, style = Stroke(d.strokeWidth, cap = StrokeCap.Round, pathEffect = dashEffect))
            }
            DrawingTool.CURVE, DrawingTool.ARC -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                if (pts.size >= 3) {
                    val cx = xOf(pts[2].barIndex); val cy = yOf(pts[2].price)
                    val path = Path().apply {
                        moveTo(x1, y1)
                        quadraticTo(cx, cy, x2, y2)
                    }
                    drawPath(path, col, style = Stroke(d.strokeWidth, cap = StrokeCap.Round, pathEffect = dashEffect))
                } else {
                    drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                }
            }
            DrawingTool.PARALLEL -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val extLen = max(plotW, mainH) * 2.5f + 1600f
                val (sBase, eBase) = extendSegmentOffsets(Offset(x1, y1), Offset(x2, y2), d.extendLeft, d.extendRight, extLen)
                drawLine(col, sBase, eBase, strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                if (pts.size >= 3) {
                    val dy = yOf(pts[2].price) - ((y1 + y2) / 2f)
                    drawLine(col, Offset(sBase.x, sBase.y + dy), Offset(eBase.x, eBase.y + dy), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                    drawLine(col.copy(alpha = 0.65f), Offset(sBase.x, sBase.y + dy * 0.5f), Offset(eBase.x, eBase.y + dy * 0.5f), strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))
                    if (fillA > 0.005f) {
                        val fill = Path().apply {
                            moveTo(sBase.x, sBase.y); lineTo(eBase.x, eBase.y)
                            lineTo(eBase.x, eBase.y + dy); lineTo(sBase.x, sBase.y + dy); close()
                        }
                        drawPath(fill, col.copy(alpha = fillA))
                    }
                }
            }
            DrawingTool.FLAT_CHANNEL -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val extLen = max(plotW, mainH) * 2.5f + 1600f
                val (sBase, eBase) = extendLineToXSpan(Offset(x1, y1), Offset(x2, y2), -400f, plotW + 400f, d.extendLeft, d.extendRight, extLen)
                drawLine(col, sBase, eBase, strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                if (pts.size >= 3) {
                    val y3 = yOf(pts[2].price)
                    drawLine(col, Offset(sBase.x, y3), Offset(eBase.x, y3), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                    if (fillA > 0.005f) {
                        val fill = Path().apply { moveTo(sBase.x, sBase.y); lineTo(eBase.x, eBase.y); lineTo(eBase.x, y3); lineTo(sBase.x, y3); close() }
                        drawPath(fill, col.copy(alpha = fillA))
                    }
                }
            }
            DrawingTool.DISJOINT_CHANNEL -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val extLen = max(plotW, mainH) * 2.5f + 1600f
                val (sBase, eBase) = extendLineToXSpan(Offset(x1, y1), Offset(x2, y2), -400f, plotW + 400f, d.extendLeft, d.extendRight, extLen)
                drawLine(col, sBase, eBase, strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                if (pts.size >= 3) {
                    val y3 = yOf(pts[2].price)
                    val oppY2 = y3 - (y2 - y1)
                    val (sOpp, eOpp) = extendLineToXSpan(Offset(x1, y3), Offset(x2, oppY2), -400f, plotW + 400f, d.extendLeft, d.extendRight, extLen)
                    drawLine(col, sOpp, eOpp, strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                    if (fillA > 0.005f) {
                        val fill = Path().apply { moveTo(sBase.x, sBase.y); lineTo(eBase.x, eBase.y); lineTo(eOpp.x, eOpp.y); lineTo(sOpp.x, sOpp.y); close() }
                        drawPath(fill, col.copy(alpha = fillA))
                    }
                }
            }
            DrawingTool.PITCHFORK, DrawingTool.SCHIFF_PITCHFORK -> if (pts.size >= 2) {
                val x0raw = xOf(pts[0].barIndex); val y0raw = yOf(pts[0].price)
                val x1 = xOf(pts[1].barIndex); val y1 = yOf(pts[1].price)
                if (pts.size >= 3) {
                    val x2 = xOf(pts[2].barIndex); val y2 = yOf(pts[2].price)
                    val ox = x0raw
                    val oy = if (d.tool == DrawingTool.SCHIFF_PITCHFORK) (y0raw + y1) * 0.5f else y0raw
                    val midX = (x1 + x2) * 0.5f; val midY = (y1 + y2) * 0.5f
                    val dx = midX - ox; val dy = midY - oy
                    val scale = if (abs(dx) > 0.5f || abs(dy) > 0.5f) 2400f / hypot(dx, dy) else 1f
                    drawLine(col.copy(alpha = 0.7f), Offset(x1, y1), Offset(x2, y2), strokeWidth = 1.2f)
                    drawLine(col, Offset(ox, oy), Offset(ox + dx * scale, oy + dy * scale), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                    drawLine(col, Offset(x1, y1), Offset(x1 + dx * scale, y1 + dy * scale), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                    drawLine(col, Offset(x2, y2), Offset(x2 + dx * scale, y2 + dy * scale), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                } else {
                    drawLine(col, Offset(x0raw, y0raw), Offset(x1, y1), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                }
            }
            DrawingTool.FIB_RET -> if (pts.size >= 2) {
                val cfg = d.resolvedFibConfig()
                val x1 = xOf(pts[0].barIndex); val x2 = xOf(pts[1].barIndex)
                val y1 = yOf(pts[0].price); val y2 = yOf(pts[1].price)
                val rawLeft = min(x1, x2); val rawRight = max(max(x1, x2), rawLeft + 36f)
                val left = if (d.extendLeft) 0f else rawLeft
                val right = if (d.extendRight) plotW else rawRight
                if (cfg.showTrendLine && (isSelected || isDraft)) {
                    drawLine(
                        col.copy(alpha = 0.72f),
                        Offset(x1, y1),
                        Offset(x2, y2),
                        strokeWidth = 1.3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                    )
                }
                val pStart = if (cfg.reverse) pts[1].price else pts[0].price
                val pEnd = if (cfg.reverse) pts[0].price else pts[1].price
                val enabledLevels = cfg.levels.filter { it.enabled }.sortedBy { it.ratio }
                var prevFy: Float? = null
                enabledLevels.forEach { lvl ->
                    val fp = pEnd + (pStart - pEnd) * lvl.ratio
                    val fy = yOf(fp)
                    val fc = if (cfg.useSingleColor) col else Color(lvl.colorHex)
                    if (cfg.showBackground && prevFy != null && fillA > 0.005f) {
                        val pFy = prevFy!!
                        drawRect(fc.copy(alpha = fillA * 0.45f), Offset(left, min(fy, pFy)), Size(right - left, abs(fy - pFy)))
                    }
                    prevFy = fy
                    drawLine(fc, Offset(left, fy), Offset(right, fy), strokeWidth = (d.strokeWidth * 0.75f).coerceAtLeast(1.2f), pathEffect = dashEffect)
                    if (d.showLabels && (cfg.showRatios || cfg.showPrices)) {
                        val ratioStr = if (cfg.showRatios) formatFibRatioLabel(lvl.ratio, cfg.labelsAsPercent) else ""
                        val priceStr = if (cfg.showPrices) "(${ExchangeCatalogData.formatPrice(fp, decimals)})" else ""
                        val lbl = listOf(ratioStr, priceStr).filter { it.isNotEmpty() }.joinToString(" ")
                        val m = textMeasurer.measure(lbl, TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp, color = fc))
                        val tx = if (cfg.labelsOnRight) {
                            (min(right, plotW) - m.size.width - 4f).coerceAtLeast(4f)
                        } else {
                            max(left, 0f) + 4f
                        }
                        drawText(m, topLeft = Offset(tx, fy - m.size.height - 2f))
                    }
                }
            }
            DrawingTool.FIB_EXT -> if (pts.size >= 2) {
                val cfg = d.resolvedFibConfig()
                val rawLeft = min(xOf(pts[0].barIndex), xOf(pts.last().barIndex))
                val rawRight = max(max(xOf(pts[0].barIndex), xOf(pts.last().barIndex)), rawLeft + 36f)
                val xLeft = if (d.extendLeft) 0f else rawLeft
                val xRight = if (d.extendRight) plotW else rawRight
                if (cfg.showTrendLine && (isSelected || isDraft)) {
                    val trendDash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                    drawLine(col.copy(alpha = 0.72f), Offset(xOf(pts[0].barIndex), yOf(pts[0].price)), Offset(xOf(pts[1].barIndex), yOf(pts[1].price)), 1.3f, pathEffect = trendDash)
                    if (pts.size >= 3) {
                        drawLine(col.copy(alpha = 0.72f), Offset(xOf(pts[1].barIndex), yOf(pts[1].price)), Offset(xOf(pts[2].barIndex), yOf(pts[2].price)), 1.3f, pathEffect = trendDash)
                    }
                }
                val baseDiff = pts[1].price - pts[0].price
                val dirDiff = if (cfg.reverse) -baseDiff else baseDiff
                val anchor = if (pts.size >= 3) pts[2].price else pts[1].price
                val enabledLevels = cfg.levels.filter { it.enabled }.sortedBy { it.ratio }
                var prevFy: Float? = null
                enabledLevels.forEach { lvl ->
                    val fp = anchor + dirDiff * lvl.ratio
                    val fy = yOf(fp)
                    val fc = if (cfg.useSingleColor) col else Color(lvl.colorHex)
                    if (cfg.showBackground && prevFy != null && fillA > 0.005f) {
                        val pFy = prevFy!!
                        drawRect(fc.copy(alpha = fillA * 0.42f), Offset(xLeft, min(fy, pFy)), Size(xRight - xLeft, abs(fy - pFy)))
                    }
                    prevFy = fy
                    drawLine(fc, Offset(xLeft, fy), Offset(xRight, fy), strokeWidth = (d.strokeWidth * 0.75f).coerceAtLeast(1.2f), pathEffect = dashEffect)
                    if (d.showLabels && (cfg.showRatios || cfg.showPrices)) {
                        val ratioStr = if (cfg.showRatios) formatFibRatioLabel(lvl.ratio, cfg.labelsAsPercent) else ""
                        val priceStr = if (cfg.showPrices) "(${ExchangeCatalogData.formatPrice(fp, decimals)})" else ""
                        val lbl = listOf(ratioStr, priceStr).filter { it.isNotEmpty() }.joinToString(" ")
                        val m = textMeasurer.measure(lbl, TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp, color = fc))
                        val tx = if (cfg.labelsOnRight) {
                            (min(xRight, plotW) - m.size.width - 4f).coerceAtLeast(4f)
                        } else {
                            max(xLeft, 0f) + 4f
                        }
                        drawText(m, topLeft = Offset(tx, fy - m.size.height - 2f))
                    }
                }
            }
            DrawingTool.FIB_CHANNEL -> if (pts.size >= 2) {
                val cfg = d.resolvedFibConfig()
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val extLen = max(plotW, mainH) * 2.5f + 1600f
                val (sBase, eBase) = extendSegmentOffsets(Offset(x1, y1), Offset(x2, y2), d.extendLeft, d.extendRight, extLen)
                drawLine(col, sBase, eBase, strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                if (pts.size >= 3) {
                    val baseDy = yOf(pts[2].price) - ((y1 + y2) / 2f)
                    val enabledLevels = cfg.levels.filter { it.enabled }.sortedBy { it.ratio }
                    var prevDy = 0f
                    enabledLevels.forEachIndexed { idx, lvl ->
                        val dy = (baseDy * lvl.ratio).toFloat()
                        val fc = if (cfg.useSingleColor) col.copy(alpha = 0.85f) else Color(lvl.colorHex)
                        if (cfg.showBackground && fillA > 0.005f) {
                            val band = Path().apply {
                                moveTo(sBase.x, sBase.y + prevDy); lineTo(eBase.x, eBase.y + prevDy)
                                lineTo(eBase.x, eBase.y + dy); lineTo(sBase.x, sBase.y + dy); close()
                            }
                            drawPath(band, fc.copy(alpha = fillA * 0.4f))
                        }
                        prevDy = dy
                        drawLine(fc, Offset(sBase.x, sBase.y + dy), Offset(eBase.x, eBase.y + dy), strokeWidth = (d.strokeWidth * 0.75f).coerceAtLeast(1.2f), pathEffect = dashEffect)
                        if (d.showLabels && cfg.showRatios) {
                            val lbl = formatFibRatioLabel(lvl.ratio, cfg.labelsAsPercent)
                            val m = textMeasurer.measure(lbl, TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp, color = fc))
                            val lx = if (cfg.labelsOnRight) x2 - m.size.width - 4f else x1 + 4f
                            val ly = (if (cfg.labelsOnRight) y2 else y1) + dy - m.size.height - 2f
                            drawText(m, topLeft = Offset(lx.coerceIn(4f, max(4f, plotW - m.size.width - 4f)), ly))
                        }
                    }
                }
            }
            DrawingTool.FIB_TIME -> if (pts.size >= 2) {
                val cfg = d.resolvedFibConfig()
                val unitBars = max(1f, abs(pts[1].barIndex - pts[0].barIndex))
                val dir = if (pts[1].barIndex >= pts[0].barIndex) 1f else -1f
                if (cfg.showTrendLine && (isSelected || isDraft)) {
                    drawLine(
                        col.copy(alpha = 0.72f),
                        Offset(xOf(pts[0].barIndex), yOf(pts[0].price)),
                        Offset(xOf(pts[1].barIndex), yOf(pts[1].price)),
                        strokeWidth = 1.3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                    )
                }
                val enabledLevels = cfg.levels.filter { it.enabled }.sortedBy { it.ratio }
                var prevBx: Float? = null
                enabledLevels.forEach { lvl ->
                    val bx = xOf(pts[0].barIndex + dir * unitBars * lvl.ratio.toFloat())
                    val fc = if (cfg.useSingleColor) col.copy(alpha = 0.85f) else Color(lvl.colorHex)
                    if (cfg.showBackground && prevBx != null && fillA > 0.005f) {
                        val pBx = prevBx!!
                        val zL = min(pBx, bx).coerceIn(0f, plotW)
                        val zR = max(pBx, bx).coerceIn(0f, plotW)
                        if (zR > zL) {
                            drawRect(fc.copy(alpha = fillA * 0.35f), Offset(zL, 0f), Size(zR - zL, mainH))
                        }
                    }
                    prevBx = bx
                    if (bx in 0f..plotW) {
                        drawLine(fc, Offset(bx, 0f), Offset(bx, mainH), strokeWidth = (d.strokeWidth * 0.75f).coerceAtLeast(1.2f), pathEffect = dashEffect)
                        if (d.showLabels && cfg.showRatios) {
                            val lbl = formatFibRatioLabel(lvl.ratio, false)
                            val m = textMeasurer.measure(lbl, TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp, color = fc))
                            drawText(m, topLeft = Offset((bx + 3f).coerceAtMost(max(4f, plotW - m.size.width - 4f)), 6f))
                        }
                    }
                }
            }
            DrawingTool.GANN_BOX -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val l = min(x1, x2); val r = max(x1, x2)
                val t = min(y1, y2); val b = max(y1, y2)
                if (fillA > 0.005f) drawRect(col.copy(alpha = fillA * 0.6f), Offset(l, t), Size(r - l, b - t))
                drawRect(col, Offset(l, t), Size(r - l, b - t), style = Stroke(d.strokeWidth, pathEffect = dashEffect))
                listOf(0.25f, 0.5f, 0.75f).forEach { f ->
                    val gx = l + (r - l) * f
                    val gy = t + (b - t) * f
                    drawLine(col.copy(alpha = 0.55f), Offset(gx, t), Offset(gx, b), 1f)
                    drawLine(col.copy(alpha = 0.55f), Offset(l, gy), Offset(r, gy), 1f)
                }
                drawLine(col.copy(alpha = 0.8f), Offset(l, b), Offset(r, t), 1.3f)
                drawLine(col.copy(alpha = 0.8f), Offset(l, t), Offset(r, b), 1.3f)
            }
            DrawingTool.GANN_FAN -> if (pts.size >= 2) {
                val ox = xOf(pts[0].barIndex); val oy = yOf(pts[0].price)
                val dx = xOf(pts[1].barIndex) - ox; val dy = yOf(pts[1].price) - oy
                val slopes = listOf(0.25f, 0.5f, 1f, 2f, 4f)
                slopes.forEach { s ->
                    val sx = dx; val sy = dy * s
                    val mag = hypot(sx, sy)
                    if (mag > 0.5f) {
                        val sc = 2400f / mag
                        drawLine(col.copy(alpha = if (s == 1f) 1f else 0.7f), Offset(ox, oy), Offset(ox + sx * sc, oy + sy * sc), if (s == 1f) d.strokeWidth else 1.2f, pathEffect = dashEffect)
                    }
                }
            }
            DrawingTool.XABCD, DrawingTool.ABCD, DrawingTool.HEAD_SHOULDERS -> {
                val labels = when (d.tool) {
                    DrawingTool.XABCD -> listOf("X", "A", "B", "C", "D")
                    DrawingTool.ABCD -> listOf("A", "B", "C", "D")
                    else -> listOf("LS", "N1", "H", "N2", "RS")
                }
                val p = Path().apply {
                    moveTo(xOf(pts[0].barIndex), yOf(pts[0].price))
                    for (i in 1 until pts.size) lineTo(xOf(pts[i].barIndex), yOf(pts[i].price))
                }
                drawPath(p, col, style = Stroke(d.strokeWidth, pathEffect = dashEffect))
                if (d.tool == DrawingTool.XABCD && pts.size >= 3 && fillA > 0.005f) {
                    val tri1 = Path().apply {
                        moveTo(xOf(pts[0].barIndex), yOf(pts[0].price))
                        lineTo(xOf(pts[1].barIndex), yOf(pts[1].price))
                        lineTo(xOf(pts[2].barIndex), yOf(pts[2].price))
                        close()
                    }
                    drawPath(tri1, col.copy(alpha = fillA))
                    if (pts.size >= 5) {
                        val tri2 = Path().apply {
                            moveTo(xOf(pts[2].barIndex), yOf(pts[2].price))
                            lineTo(xOf(pts[3].barIndex), yOf(pts[3].price))
                            lineTo(xOf(pts[4].barIndex), yOf(pts[4].price))
                            close()
                        }
                        drawPath(tri2, col.copy(alpha = fillA))
                    }
                }
                if (d.tool == DrawingTool.HEAD_SHOULDERS && pts.size >= 4) {
                    drawLine(col.copy(alpha = 0.85f), Offset(xOf(pts[1].barIndex), yOf(pts[1].price)), Offset(xOf(pts[3].barIndex), yOf(pts[3].price)), 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                }
                if (d.showLabels) {
                    pts.forEachIndexed { i, pt ->
                        drawSmallTag(labels.getOrElse(i) { i.toString() }, xOf(pt.barIndex) - 10f, yOf(pt.price) - 22f, col)
                    }
                }
            }
            DrawingTool.ELLIOTT_IMPULSE, DrawingTool.ELLIOTT_CORRECTION -> {
                val labels = if (d.tool == DrawingTool.ELLIOTT_IMPULSE) listOf("(0)", "(1)", "(2)", "(3)", "(4)", "(5)") else listOf("(0)", "(A)", "(B)", "(C)")
                if (pts.size >= 2) {
                    val p = Path().apply {
                        moveTo(xOf(pts[0].barIndex), yOf(pts[0].price))
                        for (i in 1 until pts.size) lineTo(xOf(pts[i].barIndex), yOf(pts[i].price))
                    }
                    drawPath(p, col, style = Stroke(d.strokeWidth, pathEffect = dashEffect))
                }
                if (d.showLabels) {
                    pts.forEachIndexed { i, pt ->
                        drawSmallTag(labels.getOrElse(i) { "($i)" }, xOf(pt.barIndex) - 10f, yOf(pt.price) - 22f, col)
                    }
                }
            }
            DrawingTool.LONG_POS, DrawingTool.SHORT_POS -> if (pts.size >= 2) {
                val g = d.resolvedPositionGeometry()
                val pCfg = d.resolvedPositionConfig()
                val profitCol = Color(pCfg.profitColorHex)
                val stopCol = Color(pCfg.stopColorHex)
                val entryCol = if (pCfg.entryColorHex != 0L) Color(pCfg.entryColorHex) else palette.ink
                val rawLeft = xOf(g.leftBar)
                val rawRight = max(xOf(g.rightBar), rawLeft + 6f)
                val xLeft = if (d.extendLeft) 0f else rawLeft
                val xRight = if (d.extendRight) plotW else rawRight
                val boxW = (xRight - xLeft).coerceAtLeast(1f)
                val yEntry = yOf(g.entryPrice); val yTarget = yOf(g.targetPrice); val yStop = yOf(g.stopPrice)
                val posAlpha = (fillA * 1.5f).coerceIn(0.05f, 0.55f)
                val profitTop = min(yEntry, yTarget); val profitH = abs(yTarget - yEntry)
                drawRect(profitCol.copy(alpha = posAlpha), Offset(xLeft, profitTop), Size(boxW, profitH))
                val stopTop = min(yEntry, yStop); val stopH = abs(yStop - yEntry)
                drawRect(stopCol.copy(alpha = posAlpha), Offset(xLeft, stopTop), Size(boxW, stopH))
                if (pCfg.showEntryLine) {
                    drawLine(
                        entryCol,
                        Offset(xLeft, yEntry),
                        Offset(xRight, yEntry),
                        strokeWidth = pCfg.entryLineWidth.coerceIn(0.5f, 8f),
                        pathEffect = dashEffect
                    )
                }
                if (d.showLabels && !isDraft && (pCfg.alwaysShowDetails || isSelected)) {
                    val riskAmt = pCfg.accountSize * (pCfg.riskPercent / 100.0)
                    val qty = if (g.risk > 1e-12) riskAmt / g.risk else 0.0
                    val rewardAmt = qty * g.reward
                    val maxPillW = min(plotW * 0.46f, 152.dp.toPx()).coerceAtLeast(72.dp.toPx())
                    val isCompactView = !isSelected || pCfg.compactStats
                    val fontSp = if (isCompactView) 7.4f else 8.1f
                    // Prefer anchoring right of the position box to avoid covering candles
                    val anchorRight = xRight + 3.dp.toPx()
                    val tagX = if (anchorRight + maxPillW * 0.65f <= plotW - 3f) {
                        anchorRight
                    } else if (xLeft - maxPillW * 0.72f >= 3f && boxW < maxPillW * 0.6f) {
                        xLeft - maxPillW * 0.72f
                    } else {
                        max(xLeft + 3f, 3f)
                    }

                    val sideLbl = if (isCompactView) (if (g.isLong) "L" else "S") else (if (g.isLong) "LONG" else "SHORT")
                    val entryLbl = if (isSelected && !pCfg.compactStats) {
                        "$sideLbl · R:R ${"%.2f".format(g.riskReward)}\nQty ${formatPositionQty(qty)} · Risk $${"%.0f".format(riskAmt)}"
                    } else if (isSelected) {
                        "$sideLbl R:R ${"%.2f".format(g.riskReward)} · Q ${formatPositionQty(qty)}"
                    } else {
                        "$sideLbl R:R ${"%.2f".format(g.riskReward)}"
                    }
                    val entryBorder = if (pCfg.entryColorHex != 0L) entryCol else (if (g.isLong) profitCol else stopCol)
                    val entryBg = palette.surface.copy(alpha = 0.94f)
                    drawPositionPill(
                        text = entryLbl,
                        preferredX = tagX,
                        preferredY = yEntry - 9.dp.toPx(),
                        borderCol = entryBorder,
                        bgCol = entryBg,
                        textCol = palette.ink,
                        fontSp = fontSp,
                        maxWidthPx = maxPillW
                    )
                    if (pCfg.showTargetStopTags) {
                        val tpPips = com.example.model.PositionGeometry.formatPips(g.rewardPips(decimals))
                        val tpPts = com.example.model.PositionGeometry.formatPoints(g.rewardPoints(decimals))
                        val slPips = com.example.model.PositionGeometry.formatPips(g.riskPips(decimals))
                        val slPts = com.example.model.PositionGeometry.formatPoints(g.riskPoints(decimals))
                        val tpPrice = ExchangeCatalogData.formatPrice(g.targetPrice, decimals)
                        val slPrice = ExchangeCatalogData.formatPrice(g.stopPrice, decimals)
                        val tpLbl = if (isSelected && !pCfg.compactStats) {
                            "TP $tpPrice (${"%+.2f".format(g.targetPct)}%)\n+$${"%.0f".format(rewardAmt)} · +${tpPips}p · +${tpPts}pt"
                        } else if (isSelected) {
                            "TP $tpPrice (${"%+.2f".format(g.targetPct)}%)\n+${tpPips}p · +${tpPts}pt · +$${"%.0f".format(rewardAmt)}"
                        } else {
                            "TP $tpPrice ${"%+.2f".format(g.targetPct)}%\n+${tpPips}p · +${tpPts}pt"
                        }
                        val slLbl = if (isSelected && !pCfg.compactStats) {
                            "SL $slPrice (${"%+.2f".format(g.stopPct)}%)\n-$${"%.0f".format(riskAmt)} · -${slPips}p · -${slPts}pt"
                        } else if (isSelected) {
                            "SL $slPrice (${"%+.2f".format(g.stopPct)}%)\n-${slPips}p · -${slPts}pt · -$${"%.0f".format(riskAmt)}"
                        } else {
                            "SL $slPrice ${"%+.2f".format(g.stopPct)}%\n-${slPips}p · -${slPts}pt"
                        }
                        val tpY = if (g.isLong) yTarget - 22.dp.toPx() else yTarget + 3.dp.toPx()
                        val slY = if (g.isLong) yStop + 3.dp.toPx() else yStop - 22.dp.toPx()
                        drawPositionPill(
                            text = tpLbl,
                            preferredX = tagX,
                            preferredY = tpY,
                            borderCol = profitCol,
                            bgCol = profitCol.copy(alpha = 0.90f),
                            textCol = contrastingTextColor(profitCol),
                            fontSp = fontSp,
                            maxWidthPx = maxPillW
                        )
                        drawPositionPill(
                            text = slLbl,
                            preferredX = tagX,
                            preferredY = slY,
                            borderCol = stopCol,
                            bgCol = stopCol.copy(alpha = 0.90f),
                            textCol = contrastingTextColor(stopCol),
                            fontSp = fontSp,
                            maxWidthPx = maxPillW
                        )
                    }
                }
            }
            DrawingTool.PRICE_RANGE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val rawLeft = min(x1, x2); val rawRight = max(max(x1, x2), rawLeft + 70f)
                val left = if (d.extendLeft) 0f else rawLeft
                val right = if (d.extendRight) plotW else rawRight
                val top = min(y1, y2); val h = abs(y2 - y1)
                val diff = pts[1].price - pts[0].price
                val pct = if (pts[0].price != 0.0) (diff / pts[0].price) * 100.0 else 0.0
                val mc = if (diff >= 0) palette.pos else palette.neg
                if (fillA > 0.005f) drawRect(mc.copy(alpha = fillA), Offset(left, top), Size(right - left, h))
                drawLine(mc, Offset(left, y1), Offset(right, y1), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                drawLine(mc, Offset(left, y2), Offset(right, y2), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                if (d.showLabels) {
                    val lbl = "${if (diff >= 0) "+" else ""}${ExchangeCatalogData.formatPrice(diff, decimals)} (${"%.2f".format(pct)}%)"
                    drawSmallTag(lbl, max(left, 0f) + 4f, top + 4f, mc, mc.copy(alpha = 0.9f), Color.White)
                }
            }
            DrawingTool.DATE_RANGE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val x2 = xOf(pts[1].barIndex)
                val yMid = (yOf(pts[0].price) + yOf(pts[1].price)) * 0.5f
                val left = min(x1, x2); val right = max(x1, x2)
                val bars = abs((pts[1].barIndex - pts[0].barIndex).roundToInt())
                if (fillA > 0.005f) drawRect(col.copy(alpha = fillA), Offset(left, max(20f, yMid - 28f)), Size(max(10f, right - left), 56f))
                drawLine(col, Offset(left, yMid), Offset(right, yMid), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                if (d.showLabels) {
                    drawSmallTag("$bars bars", (left + right) * 0.5f - 22f, yMid - 24f, col, col.copy(alpha = 0.9f), Color.White)
                }
            }
            DrawingTool.MEASURE, DrawingTool.DATE_PRICE_RANGE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val diff = pts[1].price - pts[0].price
                val pct = if (pts[0].price != 0.0) (diff / pts[0].price) * 100.0 else 0.0
                val bars = abs((pts[1].barIndex - pts[0].barIndex).roundToInt())
                val mc = if (diff >= 0) palette.pos else palette.neg
                val tl = Offset(min(x1, x2), min(y1, y2))
                val sz = Size(abs(x2 - x1), abs(y2 - y1))
                if (fillA > 0.005f) drawRect(mc.copy(alpha = fillA), tl, sz)
                drawRect(mc, tl, sz, style = Stroke(d.strokeWidth, pathEffect = dashEffect))
                if (d.showLabels) {
                    val lbl = "${if (diff >= 0) "+" else ""}${ExchangeCatalogData.formatPrice(diff, decimals)} (${"%.2f".format(pct)}%) · $bars bars"
                    drawSmallTag(lbl, tl.x + sz.width * 0.5f - 45f, tl.y - 22f, mc, mc.copy(alpha = 0.92f), Color.White)
                }
            }
            DrawingTool.PRICE_LABEL -> {
                val x = xOf(pts[0].barIndex); val y = yOf(pts[0].price)
                val priceStr = ExchangeCatalogData.formatPrice(pts[0].price, decimals)
                val lbl = if (d.customText.isNotBlank()) "${d.customText} · $priceStr" else priceStr
                drawLine(col, Offset(x, y), Offset(x + 14.dp.toPx(), y), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                drawSmallTag(lbl, x + 14.dp.toPx(), y - 10f, col, col.copy(alpha = 0.92f), Color.White)
            }
            DrawingTool.CALLOUT -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                val lbl = d.customText.ifBlank { "@ ${ExchangeCatalogData.formatPrice(pts[0].price, decimals)}" }
                drawSmallTag(lbl, x2, y2 - 12f, col, palette.card, palette.ink)
            }
            DrawingTool.FLAG_MARK -> {
                val x = xOf(pts[0].barIndex); val y = yOf(pts[0].price)
                val h = 22.dp.toPx(); val fw = 16.dp.toPx()
                drawLine(col, Offset(x, y), Offset(x, y - h), strokeWidth = d.strokeWidth, pathEffect = dashEffect)
                val fp = Path().apply {
                    moveTo(x, y - h)
                    lineTo(x + fw, y - h + 6.dp.toPx())
                    lineTo(x, y - h + 12.dp.toPx())
                    close()
                }
                drawPath(fp, col)
                if (d.customText.isNotBlank() && d.showLabels) {
                    drawSmallTag(d.customText, x + fw + 4f, y - h, col)
                }
            }
            else -> Unit
        }

        if (d.customText.isNotBlank() && d.showLabels &&
            d.tool != DrawingTool.CALLOUT && d.tool != DrawingTool.PRICE_LABEL && d.tool != DrawingTool.FLAG_MARK
        ) {
            drawSmallTag(d.customText, xOf(pts[0].barIndex) + 8f, yOf(pts[0].price) - 22f, col)
        }
    }
}

private fun rectangleHandles(
    d: ChartDrawing,
    plotW: Float,
    minEdgePx: Float,
    xOf: (Float) -> Float,
    yOf: (Double) -> Float
): List<Pair<Int, Offset>> {
    val pts = d.points
    if (pts.size < 2) return emptyList()
    val x1 = xOf(pts[0].barIndex)
    val y1 = yOf(pts[0].price)
    val x2 = xOf(pts[1].barIndex)
    val y2 = yOf(pts[1].price)
    val xLeft = min(x1, x2)
    val xRight = max(x1, x2)
    val yTop = min(y1, y2)
    val yBot = max(y1, y2)
    val visLeft = if (d.extendLeft) 0f else xLeft.coerceIn(0f, plotW)
    val visRight = if (d.extendRight) plotW else xRight.coerceIn(0f, plotW)
    val midX = if (d.extendLeft || d.extendRight) (visLeft + visRight) * 0.5f else (xLeft + xRight) * 0.5f
    val midY = (yTop + yBot) * 0.5f
    val rectW = if (d.extendLeft || d.extendRight) abs(visRight - visLeft) else abs(xRight - xLeft)
    val rectH = abs(yBot - yTop)

    return buildList {
        if (!d.extendLeft) add(0 to Offset(xLeft, yTop))
        if (!d.extendRight) add(1 to Offset(xRight, yTop))
        if (!d.extendRight) add(2 to Offset(xRight, yBot))
        if (!d.extendLeft) add(3 to Offset(xLeft, yBot))
        if (d.extendLeft || d.extendRight || rectW >= minEdgePx) {
            add(4 to Offset(midX, yTop))
            add(5 to Offset(midX, yBot))
        }
        if (!d.extendLeft && rectH >= minEdgePx) add(6 to Offset(xLeft, midY))
        if (!d.extendRight && rectH >= minEdgePx) add(7 to Offset(xRight, midY))
    }
}

private fun positionHandles(
    d: ChartDrawing,
    plotW: Float,
    xOf: (Float) -> Float,
    yOf: (Double) -> Float
): List<Pair<Int, Offset>> {
    if (d.points.size < 2) return emptyList()
    val g = d.resolvedPositionGeometry()
    val xLeft = xOf(g.leftBar)
    val xRight = xOf(g.rightBar)
    val yEntry = yOf(g.entryPrice)
    val yTarget = yOf(g.targetPrice)
    val yStop = yOf(g.stopPrice)
    val yTop = min(yTarget, yStop)
    val yBot = max(yTarget, yStop)
    val visLeft = if (d.extendLeft) 0f else xLeft.coerceIn(0f, plotW)
    val visRight = if (d.extendRight) plotW else xRight.coerceIn(0f, plotW)
    val midX = if (d.extendLeft || d.extendRight) (visLeft + visRight) * 0.5f else (xLeft + xRight) * 0.5f

    return buildList {
        if (!d.extendLeft) add(0 to Offset(xLeft, yTop))
        if (!d.extendRight) add(1 to Offset(xRight, yTop))
        if (!d.extendRight) add(2 to Offset(xRight, yBot))
        if (!d.extendLeft) add(3 to Offset(xLeft, yBot))
        add(4 to Offset(midX, yTop))
        add(5 to Offset(midX, yBot))
        if (!d.extendLeft) add(6 to Offset(xLeft, yEntry))
        if (!d.extendRight) add(7 to Offset(xRight, yEntry))
        add(8 to Offset(midX, yEntry))
    }
}

private fun formatFibRatioLabel(ratio: Double, asPercent: Boolean): String {
    return if (asPercent) {
        val pct = ratio * 100.0
        val raw = String.format(Locale.US, "%.2f", pct).trimEnd('0').trimEnd('.')
        "$raw%"
    } else {
        val raw = String.format(Locale.US, "%.3f", ratio).trimEnd('0').trimEnd('.')
        if (raw == "-0") "0" else raw
    }
}

private fun formatPositionQty(qty: Double): String {
    if (!qty.isFinite() || qty <= 0.0) return "0"
    return when {
        qty >= 1000.0 -> String.format(Locale.US, "%.0f", qty)
        qty >= 10.0 -> String.format(Locale.US, "%.2f", qty)
        else -> String.format(Locale.US, "%.4f", qty)
    }
}
