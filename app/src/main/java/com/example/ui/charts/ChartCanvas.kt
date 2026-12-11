package com.example.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.network.ExchangeCatalogData
import com.example.model.Candle
import com.example.model.ChartDrawing
import com.example.model.ChartPoint
import com.example.model.ChartSettings
import com.example.model.ChartType
import com.example.model.ComputedIndicator
import com.example.model.CrosshairMode
import com.example.model.DrawingTool
import com.example.model.IndicatorConfig
import com.example.model.IndicatorMarkerType
import com.example.model.PriceAlert
import com.example.model.TimeframeSpec
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalYcColors
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.YcAccent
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
    onCrosshairBarChanged: (Int?) -> Unit,
    onAlertCreateAtPrice: (Double) -> Unit,
    onAlertEdit: (PriceAlert) -> Unit,
    onAlertMove: (PriceAlert, Double) -> Unit,
    onDrawingAdd: (DrawingTool, List<ChartPoint>) -> Unit,
    onDrawingUpdate: (ChartDrawing) -> Unit = {},
    onDrawingDelete: (String) -> Unit,
    onToggleAutoScale: (() -> Unit)? = null,
    onToggleLogScale: (() -> Unit)? = null,
    onIndicatorClick: ((IndicatorConfig) -> Unit)? = null,
    chartKey: String = "",
    loadingMoreHistory: Boolean = false,
    hasMoreHistory: Boolean = true,
    onLoadMoreHistory: (() -> Unit)? = null,
    compactMode: Boolean = false,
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

    var barSpacing by remember { mutableFloatStateOf(if (compactMode) 11f else 15f) }
    var rightOffsetBars by remember { mutableFloatStateOf(3f) }
    var manualPriceLo by remember { mutableStateOf<Double?>(null) }
    var manualPriceHi by remember { mutableStateOf<Double?>(null) }
    var xhOn by remember { mutableStateOf(false) }
    var xhPos by remember { mutableStateOf<CrosshairPos?>(null) }
    var showXhHint by remember { mutableStateOf(false) }
    var draftPoints by remember { mutableStateOf<List<ChartPoint>>(emptyList()) }
    var selectedDrawingId by remember { mutableStateOf<String?>(null) }
    var activeEditDrawing by remember { mutableStateOf<ChartDrawing?>(null) }
    var draggingAlertId by remember { mutableStateOf<String?>(null) }
    var draggingAlertPrice by remember { mutableStateOf<Double?>(null) }
    var plotWidthPx by remember { mutableFloatStateOf(0f) }
    var prevFirstCandleT by remember { mutableLongStateOf(0L) }
    var activeResetKey by remember { mutableStateOf(chartKey) }

    val latestCandles by rememberUpdatedState(displayCandles)
    val latestAlerts by rememberUpdatedState(alerts)
    val latestDrawings by rememberUpdatedState(resolvedDrawings)
    val latestTool by rememberUpdatedState(activeTool)
    val latestSettings by rememberUpdatedState(settings)
    val latestOscillators by rememberUpdatedState(oscillators)
    val latestTimeframeMs by rememberUpdatedState(timeframe.ms)
    val latestReplayMode by rememberUpdatedState(replayMode)
    val latestHasMoreHistory by rememberUpdatedState(hasMoreHistory)
    val latestLoadingMoreHistory by rememberUpdatedState(loadingMoreHistory)
    val latestOnLoadMoreHistory by rememberUpdatedState(onLoadMoreHistory)
    val latestOnIndicatorClick by rememberUpdatedState(onIndicatorClick)

    LaunchedEffect(chartKey) {
        if (chartKey.isNotEmpty() && chartKey != activeResetKey) {
            activeResetKey = chartKey
            rightOffsetBars = 3f
            manualPriceLo = null
            manualPriceHi = null
            xhOn = false
            xhPos = null
            draftPoints = emptyList()
            selectedDrawingId = null
            prevFirstCandleT = 0L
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
        if (prevFirstCandleT != 0L && newFirst != 0L && newFirst < prevFirstCandleT) {
            val added = displayCandles.indexOfFirst { it.t == prevFirstCandleT }
            if (added > 0) {
                xhPos = xhPos?.let { it.copy(barIndex = it.barIndex + added) }
                if (draftPoints.isNotEmpty()) {
                    draftPoints = draftPoints.map { it.copy(barIndex = it.barIndex + added) }
                }
            }
        }
        prevFirstCandleT = newFirst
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
        val isCursor = activeTool == DrawingTool.CROSSHAIR || activeTool == DrawingTool.DOT_CURSOR
        if (!isCursor && activeTool != DrawingTool.ERASER) {
            xhOn = false
            xhPos = null
            selectedDrawingId = null
            onCrosshairBarChanged(null)
        }
    }

    LaunchedEffect(drawings) {
        val sel = selectedDrawingId
        if (sel != null && drawings.none { it.id == sel }) {
            selectedDrawingId = null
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

    val samplePriceLabel = remember(displayCandles.lastOrNull()?.c, decimals) {
        val samplePrice = displayCandles.lastOrNull()?.c ?: 100.0
        ExchangeCatalogData.formatPrice(samplePrice, decimals)
    }
    val axisWidthDp = remember(compactMode, samplePriceLabel) {
        val minW = if (compactMode) 60f else 70f
        val maxW = if (compactMode) 86f else 100f
        val charCount = max(samplePriceLabel.length, 6)
        (charCount * (if (compactMode) 6.4f else 7.1f) + 14f).coerceIn(minW, maxW).dp
    }
    val latestAxisWidthDp by rememberUpdatedState(axisWidthDp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(YcBg)
            .onSizeChanged { sz ->
                val axisPx = with(density) { axisWidthDp.toPx() }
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

                    fun currentMainH(): Float {
                        val oscCount = latestOscillators.count { it.config.visible }
                        val oscHeightEach = if (oscCount > 0) min(84.dp.toPx(), totalH * 0.21f) else 0f
                        return (totalH - timeH - oscCount * oscHeightEach).coerceAtLeast(80f)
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
                            if (downEv.type != PointerEventType.Press) continue
                            val downChange = downEv.changes.firstOrNull { it.changedToDown() } ?: continue
                            val data = latestCandles
                            if (data.isEmpty()) continue
                            val plotW = currentPlotW()
                            val mainH = currentMainH()
                            val (lo, hi) = computeRange(data, plotW)
                            val downPos = downChange.position
                            val downTime = System.currentTimeMillis()
                            val touchSlop = 10.dp.toPx()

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
                                    if (abs(ch.position.y - downPos.y) > 4.dp.toPx()) axisMoved = true
                                    val dy = ch.position.y - prevY
                                    if (axisMoved && abs(dy) > 0.2f) {
                                        curHalf = (curHalf * exp(dy * 0.0045f)).coerceIn(baseHalf * 0.12, baseHalf * 6.0)
                                        val nextLo = if (latestSettings.logScale) max(1e-8, startMid - curHalf) else startMid - curHalf
                                        val nextHi = max(nextLo + 1e-8, startMid + curHalf)
                                        manualPriceLo = nextLo
                                        manualPriceHi = nextHi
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
                                    if (abs(ch.position.x - downPos.x) > 4.dp.toPx()) axisMoved = true
                                    val dx = ch.position.x - prevX
                                    if (axisMoved && abs(dx) > 0.2f) {
                                        barSpacing = (barSpacing * exp(dx * 0.0045f)).coerceIn(1.6f, 80f)
                                    }
                                    prevX = ch.position.x
                                    ch.consume()
                                }
                                if (!axisMoved && System.currentTimeMillis() - downTime < 350L) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastTimeAxisTapTime < 360L) {
                                        lastTimeAxisTapTime = 0L
                                        barSpacing = if (compactMode) 11f else 15f
                                        rightOffsetBars = 3f
                                    } else {
                                        lastTimeAxisTapTime = now
                                    }
                                }
                                continue
                            }

                            // 3. Check "+" alert button hit on active crosshair
                            val currentXh = xhPos
                            if (xhOn && currentXh != null && currentXh.price != null &&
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
                            if (downPos.x <= plotW && downPos.y <= mainH && latestTool == DrawingTool.CROSSHAIR) {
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

                            // 5. Check touchable drawing hit (select, drag handle to resize, or drag body to move)
                            val isCursorTool = latestTool == DrawingTool.CROSSHAIR || latestTool == DrawingTool.DOT_CURSOR
                            if (isCursorTool && !latestSettings.drawingsHidden && downPos.x <= plotW && downPos.y <= mainH) {
                                val visibleDrawings = latestDrawings
                                val hit = findHitDrawing(
                                    pos = downPos,
                                    drawings = visibleDrawings,
                                    selectedId = selectedDrawingId,
                                    handleTol = 26.dp.toPx(),
                                    bodyTol = 20.dp.toPx(),
                                    plotW = plotW,
                                    mainH = mainH,
                                    xOf = { idx -> xOf(idx, data.size, plotW) },
                                    yOf = { p -> yOf(p, lo, hi, mainH) }
                                )
                                val canGrab = hit != null && !latestSettings.drawingsLocked &&
                                    (hit.handleIndex != null || hit.drawing.id == selectedDrawingId)
                                if (canGrab && hit != null) {
                                    selectedDrawingId = hit.drawing.id
                                    downChange.consume()
                                    val startPts = hit.drawing.points
                                    val startBar = idxAt(downPos.x, data.size, plotW)
                                    val startPrice = priceAt(downPos.y, lo, hi, mainH)
                                    var drwMoved = false
                                    var latestEdited = hit.drawing
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val pressed = ev.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) break
                                        val ch = pressed[0]
                                        if (hypot(ch.position.x - downPos.x, ch.position.y - downPos.y) > 5.dp.toPx()) {
                                            drwMoved = true
                                        }
                                        if (drwMoved) {
                                            val curX = ch.position.x.coerceIn(0f, plotW)
                                            val curY = ch.position.y.coerceIn(4f, mainH - 4f)
                                            val curBar = idxAt(curX, data.size, plotW)
                                            val curPrice = priceAt(curY, lo, hi, mainH)
                                            val nextPts = if (hit.handleIndex != null) {
                                                val snapped = snapPoint(curBar, curPrice, data)
                                                startPts.mapIndexed { idx, pt ->
                                                    if (idx == hit.handleIndex) snapped else pt
                                                }
                                            } else {
                                                val dBar = curBar - startBar
                                                val dPrice = curPrice - startPrice
                                                val ratio = if (latestSettings.logScale && startPrice > 0) curPrice / startPrice else 1.0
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
                                            latestEdited = hit.drawing.copy(points = nextPts)
                                            activeEditDrawing = latestEdited
                                        }
                                        ch.consume()
                                    }
                                    if (drwMoved) {
                                        onDrawingUpdate(latestEdited)
                                    }
                                    activeEditDrawing = null
                                    continue
                                }
                            }

                            // 6. Freehand Brush / Highlighter capture
                            if (latestTool.isFreehand && !latestSettings.drawingsLocked && downPos.x <= plotW && downPos.y <= mainH) {
                                val freeTool = latestTool
                                val firstBar = idxAt(downPos.x, data.size, plotW)
                                val strokePts = mutableListOf(
                                    ChartPoint(firstBar, priceAt(downPos.y, lo, hi, mainH), timeForBarIndex(firstBar, data, latestTimeframeMs))
                                )
                                draftPoints = strokePts.toList()
                                var lastPtPos = downPos
                                downChange.consume()
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val pressed = ev.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
                                    val ch = pressed[0]
                                    val pos = ch.position
                                    if (pos.x <= plotW && pos.y <= mainH && hypot(pos.x - lastPtPos.x, pos.y - lastPtPos.y) >= 6f) {
                                        val bIdx = idxAt(pos.x, data.size, plotW)
                                        strokePts.add(ChartPoint(bIdx, priceAt(pos.y, lo, hi, mainH), timeForBarIndex(bIdx, data, latestTimeframeMs)))
                                        draftPoints = strokePts.toList()
                                        lastPtPos = pos
                                    }
                                    ch.consume()
                                }
                                if (strokePts.size >= 2) {
                                    onDrawingAdd(freeTool, strokePts)
                                }
                                draftPoints = emptyList()
                                continue
                            }

                            // 7. Drag-to-draw for 2-point drawing tools (keeps chart still while drawing!)
                            if (latestTool.requiredPoints == 2 && !latestSettings.drawingsLocked &&
                                draftPoints.isEmpty() && downPos.x <= plotW && downPos.y <= mainH
                            ) {
                                val drawTool = latestTool
                                val startPt = snapPoint(idxAt(downPos.x, data.size, plotW), priceAt(downPos.y, lo, hi, mainH), data)
                                var toolMoved = false
                                var toolMulti = false
                                downChange.consume()
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val pressed = ev.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
                                    if (pressed.size >= 2) {
                                        toolMulti = true
                                        draftPoints = emptyList()
                                        pressed.forEach { it.consume() }
                                        continue
                                    }
                                    if (!toolMulti) {
                                        val ch = pressed[0]
                                        if (hypot(ch.position.x - downPos.x, ch.position.y - downPos.y) > 10.dp.toPx()) {
                                            toolMoved = true
                                        }
                                        if (toolMoved) {
                                            val curX = ch.position.x.coerceIn(0f, plotW)
                                            val curY = ch.position.y.coerceIn(4f, mainH - 4f)
                                            val endPt = snapPoint(idxAt(curX, data.size, plotW), priceAt(curY, lo, hi, mainH), data)
                                            draftPoints = listOf(startPt, endPt)
                                        }
                                        ch.consume()
                                    }
                                }
                                if (!toolMulti) {
                                    if (toolMoved && draftPoints.size == 2) {
                                        onDrawingAdd(drawTool, draftPoints)
                                        draftPoints = emptyList()
                                    } else if (!toolMoved && System.currentTimeMillis() - downTime < 360L) {
                                        draftPoints = listOf(startPt)
                                    } else {
                                        draftPoints = emptyList()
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

                            // 9. Main pointer tracking loop (2-finger focal pinch zoom + 1:1 natural pan)
                            var moved = false
                            var multiTouch = false
                            var prevCentroid = downPos
                            var prevSpanX = 0f
                            var prevSpanY = 0f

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
                                        if (prevSpanX > 64f && spanX > 64f && spanX >= spanY * 0.5f) {
                                            val zoomX = (spanX / prevSpanX).coerceIn(0.88f, 1.14f)
                                            barSpacing = (barSpacing * zoomX).coerceIn(1.6f, 80f)
                                        }
                                        val rightBarAfter = focalIdx + (plotW - centroid.x) / barSpacing
                                        rightOffsetBars = (rightBarAfter - (data.size - 1)).coerceIn(-data.size + 4f, 60f)

                                        if (prevSpanY > 88f && spanY > 88f && spanY > spanX * 1.25f) {
                                            val (curLo, curHi) = computeRange(data, plotW)
                                            val mid = (curLo + curHi) * 0.5
                                            val ratio = (prevSpanY / spanY).toDouble().coerceIn(0.88, 1.14)
                                            val nextHalf = ((curHi - curLo) * 0.5 * ratio).coerceAtLeast(1e-9)
                                            manualPriceLo = if (latestSettings.logScale) max(1e-8, mid - nextHalf) else mid - nextHalf
                                            manualPriceHi = max((manualPriceLo ?: 0.0) + 1e-8, mid + nextHalf)
                                        }

                                        val dyC = (centroid.y - prevCentroid.y).coerceIn(-100f, 100f)
                                        if ((manualPriceLo != null && manualPriceHi != null) || !latestSettings.autoScale) {
                                            val (curLo, curHi) = computeRange(data, plotW)
                                            val span = (curHi - curLo).coerceAtLeast(1e-9)
                                            val shift = (dyC.toDouble() / mainH) * span
                                            val nextLo = if (latestSettings.logScale) max(1e-8, curLo + shift) else curLo + shift
                                            val nextHi = max(nextLo + 1e-8, curHi + shift)
                                            manualPriceLo = nextLo
                                            manualPriceHi = nextHi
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
                                        if (!moved && hypot(pos.x - downPos.x, pos.y - downPos.y) > touchSlop) {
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
                                            val canPanChart = isCursorTool || latestTool == DrawingTool.ERASER || latestSettings.drawingsLocked
                                            if (canPanChart) {
                                                val dx = (pos.x - prevCentroid.x).coerceIn(-120f, 120f)
                                                val dy = (pos.y - prevCentroid.y).coerceIn(-120f, 120f)
                                                // Finger right (dx > 0) -> candles move right -> rightOffsetBars decreases
                                                rightOffsetBars = (rightOffsetBars - dx / barSpacing).coerceIn(-data.size + 4f, 60f)
                                                if ((manualPriceLo != null && manualPriceHi != null) || !latestSettings.autoScale) {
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
                            if (!moved && !multiTouch && !grabbingXh && elapsed < 360 && downPos.x <= plotW && downPos.y <= mainH) {
                                val tool = latestTool
                                val (tapLo, tapHi) = computeRange(data, plotW)
                                if (tool == DrawingTool.ERASER && !latestSettings.drawingsLocked) {
                                    val hit = findHitDrawing(
                                        pos = downPos,
                                        drawings = latestDrawings,
                                        selectedId = null,
                                        handleTol = 26.dp.toPx(),
                                        bodyTol = 22.dp.toPx(),
                                        plotW = plotW,
                                        mainH = mainH,
                                        xOf = { idx -> xOf(idx, data.size, plotW) },
                                        yOf = { p -> yOf(p, tapLo, tapHi, mainH) }
                                    )
                                    if (hit != null) {
                                        if (selectedDrawingId == hit.drawing.id) selectedDrawingId = null
                                        onDrawingDelete(hit.drawing.id)
                                    }
                                } else if (tool.requiredPoints > 0 && !latestSettings.drawingsLocked) {
                                    val rawIdx = idxAt(downPos.x, data.size, plotW)
                                    val rawPrice = priceAt(downPos.y, tapLo, tapHi, mainH)
                                    val pt = snapPoint(rawIdx, rawPrice, data)
                                    val nextPts = draftPoints + pt
                                    if (nextPts.size >= tool.requiredPoints) {
                                        onDrawingAdd(tool, nextPts)
                                        draftPoints = emptyList()
                                    } else {
                                        draftPoints = nextPts
                                    }
                                } else if (isCursorTool) {
                                    val hit = if (!latestSettings.drawingsHidden) {
                                        findHitDrawing(
                                            pos = downPos,
                                            drawings = latestDrawings,
                                            selectedId = selectedDrawingId,
                                            handleTol = 26.dp.toPx(),
                                            bodyTol = 20.dp.toPx(),
                                            plotW = plotW,
                                            mainH = mainH,
                                            xOf = { idx -> xOf(idx, data.size, plotW) },
                                            yOf = { p -> yOf(p, tapLo, tapHi, mainH) }
                                        )
                                    } else null

                                    if (hit != null) {
                                        selectedDrawingId = if (selectedDrawingId == hit.drawing.id) null else hit.drawing.id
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
                            } else if (!moved && !multiTouch && !grabbingXh && elapsed < 360 &&
                                downPos.x <= plotW && downPos.y > mainH && downPos.y < (totalH - timeH)
                            ) {
                                val activeOsc = latestOscillators.filter { it.config.visible }
                                val oscHeightEach = if (activeOsc.isNotEmpty()) min(84.dp.toPx(), totalH * 0.21f) else 0f
                                if (oscHeightEach > 0f) {
                                    val oscIdx = ((downPos.y - mainH) / oscHeightEach).toInt()
                                    if (oscIdx in activeOsc.indices) {
                                        val paneTop = mainH + oscIdx * oscHeightEach
                                        if (downPos.y - paneTop <= 28.dp.toPx() && downPos.x <= 210.dp.toPx()) {
                                            latestOnIndicatorClick?.invoke(activeOsc[oscIdx].config)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            if (displayCandles.isEmpty()) return@Canvas

            val axisW = axisWidthDp.toPx()
            val timeH = (if (compactMode) 18 else 24).dp.toPx()
            val plotW = (size.width - axisW).coerceAtLeast(80f)
            val totalH = size.height
            val oscCount = oscillators.count { it.config.visible }
            val oscHeightEach = if (oscCount > 0) min(84.dp.toPx(), totalH * 0.21f) else 0f
            val mainH = (totalH - timeH - oscCount * oscHeightEach).coerceAtLeast(80f)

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

            val niceTicks = computeNicePriceTicks(
                lo = priceLo,
                hi = priceHi,
                targetCount = if (compactMode) 6 else 10,
                logScale = settings.logScale
            )

            // 1. Grid lines (clipped to chart plot area)
            if (settings.showGrid) {
                clipRect(left = 0f, top = 0f, right = plotW, bottom = mainH) {
                    if (niceTicks.isNotEmpty()) {
                        for (tick in niceTicks) {
                            val gy = yOf(tick)
                            if (gy in 2f..(mainH - 2f)) {
                                drawLine(palette.line.copy(alpha = 0.7f), Offset(0f, gy), Offset(plotW, gy), strokeWidth = 1f)
                            }
                        }
                    } else {
                        val gridRows = if (compactMode) 5 else 8
                        for (r in 1 until gridRows) {
                            val gy = mainH * r / gridRows
                            drawLine(palette.line.copy(alpha = 0.7f), Offset(0f, gy), Offset(plotW, gy), strokeWidth = 1f)
                        }
                    }
                }
                clipRect(left = 0f, top = 0f, right = plotW, bottom = totalH - timeH) {
                    val stepBars = max(1, (visibleBars / 4f).roundToInt())
                    var b = ((loIdx / stepBars) * stepBars)
                    while (b <= hiIdx) {
                        val gx = xOf(b.toFloat())
                        if (gx in 0f..plotW) {
                            drawLine(palette.line.copy(alpha = 0.7f), Offset(gx, 0f), Offset(gx, totalH - timeH), strokeWidth = 1f)
                        }
                        b += stepBars
                    }
                }
            }

            // 2-5. Main Plot Region: Volume, Candles/Line/Area, Overlays, Drawings (STRICTLY clipped to 0..plotW, 0..mainH)
            clipRect(left = 0f, top = 0f, right = plotW, bottom = mainH) {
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
                        } else if (line.isDots) {
                            val r = max(2f, min(4f, barSpacing * 0.16f))
                            for (i in loIdx..hiIdx) {
                                val v = line.data.getOrNull(i) ?: continue
                                val x = xOf(i.toFloat())
                                val y = yOf(v)
                                if (y in 0f..mainH && x in 0f..plotW) {
                                    drawCircle(lineCol, radius = r, center = Offset(x, y))
                                }
                            }
                        } else {
                            reusableLinePath.reset()
                            var started = false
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
                                    reusableLinePath.lineTo(x, y)
                                }
                            }
                            if (started) {
                                drawPath(
                                    reusableLinePath,
                                    lineCol,
                                    style = Stroke(
                                        width = if (line.isDashed) 1.6f else 1.9f,
                                        cap = StrokeCap.Round,
                                        pathEffect = if (line.isDashed) PathEffect.dashPathEffect(floatArrayOf(10f, 6f)) else null
                                    )
                                )
                            }
                        }
                    }
                }

                // 5. Drawings + Draft preview
                val rawVisibleDrawings = if (settings.drawingsHidden) emptyList() else resolvedDrawings
                val edited = activeEditDrawing
                val visibleDrawings = if (edited != null) {
                    rawVisibleDrawings.map { if (it.id == edited.id) edited else it }
                } else {
                    rawVisibleDrawings
                }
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
            drawLine(palette.line, Offset(plotW, 0f), Offset(plotW, totalH - timeH), strokeWidth = 1.2f)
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
                (lastY - pH / 2f).coerceIn(2f, (mainH - pH - tH - 2f).coerceAtLeast(2f)) - 2.dp.toPx()
            } else {
                lastY - 10.dp.toPx()
            }
            val liveBottomBound = if (showLiveCountdown) {
                val pH = 17.dp.toPx()
                val tH = 16.dp.toPx()
                val tTop = (lastY - pH / 2f).coerceIn(2f, (mainH - pH - tH - 2f).coerceAtLeast(2f))
                tTop + pH + tH + 2.dp.toPx()
            } else {
                lastY + 10.dp.toPx()
            }

            val axisBaseFontSp = if (compactMode) 8.8f else 9.8f
            val axisMaxTextW = (axisW - 7.dp.toPx()).coerceAtLeast(28f)
            val axisStyle = TextStyle(
                fontFamily = JetBrainsMono,
                fontSize = axisBaseFontSp.sp,
                color = palette.muted
            )
            val minTickGapPx = if (compactMode) 14.dp.toPx() else 15.dp.toPx()
            val edgeMarginPx = 4.dp.toPx()
            var lastDrawnTickY = Float.NEGATIVE_INFINITY
            val tickPrices = if (niceTicks.isNotEmpty()) {
                niceTicks
            } else {
                val fallbackRows = if (compactMode) 5 else 8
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
                    if (gy in liveTopBound..liveBottomBound) continue
                    if (abs(gy - lastDrawnTickY) < minTickGapPx) continue
                    val label = ExchangeCatalogData.formatPrice(tick, decimals)
                    val m = textMeasurer.measureSingleLineAxisTextCached(
                        cache = textCache,
                        text = label,
                        color = palette.muted,
                        baseFontSizeSp = axisBaseFontSp,
                        maxWidthPx = axisMaxTextW
                    )
                    drawText(m, topLeft = Offset(plotW + 4.dp.toPx(), gy - m.size.height / 2f))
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
                val formattedLast = ExchangeCatalogData.formatPrice(lastClose, decimals)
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

            // 9. Oscillator Sub-Panes (STRICTLY clipped per pane)
            val activeOsc = oscillators.filter { it.config.visible }
            activeOsc.forEachIndexed { idx, osc ->
                val paneTop = mainH + idx * oscHeightEach
                val paneBottom = paneTop + oscHeightEach
                drawLine(palette.line, Offset(0f, paneTop), Offset(size.width, paneTop), strokeWidth = 1.2f)

                var oLo = osc.rangeMin ?: Double.POSITIVE_INFINITY
                var oHi = osc.rangeMax ?: Double.NEGATIVE_INFINITY
                if (osc.rangeMin == null || osc.rangeMax == null) {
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
                        oLo = -1.0; oHi = 1.0
                    } else {
                        val p = (oHi - oLo) * 0.1
                        oLo -= p; oHi += p
                    }
                }
                val span = (oHi - oLo).coerceAtLeast(1e-9)
                fun oy(v: Double): Float {
                    val innerH = oscHeightEach - 16.dp.toPx()
                    return paneBottom - 6.dp.toPx() - (((v - oLo) / span) * innerH).toFloat()
                }

                clipRect(left = 0f, top = paneTop, right = plotW, bottom = paneBottom) {
                    for (lvl in osc.levels) {
                        val ly = oy(lvl)
                        if (ly in paneTop..paneBottom) {
                            drawLine(
                                color = palette.muted.copy(alpha = 0.32f),
                                start = Offset(0f, ly),
                                end = Offset(plotW, ly),
                                strokeWidth = 1f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                            )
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
                                val col = if (v >= 0) bullColor.copy(alpha = 0.72f) else bearColor.copy(alpha = 0.72f)
                                drawRect(
                                    color = col,
                                    topLeft = Offset(vx - hw / 2f, min(zeroY, vy)),
                                    size = Size(hw, max(1.5f, abs(vy - zeroY)))
                                )
                            }
                        } else if (line.isDots) {
                            val r = max(2f, min(3.8f, barSpacing * 0.15f))
                            val dotCol = Color(line.colorHex)
                            for (i in loIdx..hiIdx) {
                                val v = line.data.getOrNull(i) ?: continue
                                val vx = xOf(i.toFloat())
                                val vy = oy(v)
                                if (vy in paneTop..paneBottom && vx in 0f..plotW) {
                                    drawCircle(dotCol, radius = r, center = Offset(vx, vy))
                                }
                            }
                        } else {
                            reusableLinePath.reset()
                            var started = false
                            for (i in loIdx..hiIdx) {
                                val v = line.data.getOrNull(i)
                                if (v == null) { started = false; continue }
                                val vx = xOf(i.toFloat())
                                val vy = oy(v)
                                if (!started) { reusableLinePath.moveTo(vx, vy); started = true } else reusableLinePath.lineTo(vx, vy)
                            }
                            if (started) {
                                drawPath(
                                    reusableLinePath,
                                    Color(line.colorHex),
                                    style = Stroke(
                                        width = if (line.isDashed) 1.5f else 1.8f,
                                        cap = StrokeCap.Round,
                                        pathEffect = if (line.isDashed) PathEffect.dashPathEffect(floatArrayOf(9f, 5f)) else null
                                    )
                                )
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
            drawLine(palette.line, Offset(0f, timeTop), Offset(size.width, timeTop), strokeWidth = 1.2f)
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
                            label = ExchangeCatalogData.formatPrice(xh.price, decimals),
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
        }

        // Selected drawing quick action bar (Delete / Done)
        val selectedDrawing = if (!settings.drawingsHidden) {
            resolvedDrawings.firstOrNull { it.id == selectedDrawingId }
        } else null
        if (selectedDrawing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(YcCardElevated.copy(alpha = 0.95f))
                    .border(1.dp, YcAccent.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                    .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
            ) {
                Text(
                    text = "${selectedDrawing.tool.label} · drag dots or line",
                    color = YcInk,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (!settings.drawingsLocked) {
                    IconButton(
                        onClick = {
                            onDrawingDelete(selectedDrawing.id)
                            selectedDrawingId = null
                        },
                        modifier = Modifier.size(28.dp)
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
                    modifier = Modifier.size(28.dp)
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

        if (showXhHint) {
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
    val safeTarget = targetCount.coerceIn(4, 14)
    val ticks = ArrayList<Double>(safeTarget + 6)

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
        if (ticks.size >= 4) return ticks.take(18)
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
        norm <= 3.6 -> 3.0
        norm <= 5.5 -> 5.0
        norm <= 8.0 -> 7.5
        else -> 10.0
    }
    var step = niceNorm * mag
    if (!step.isFinite() || step <= 0.0) return emptyList()

    fun fillTicks(s: Double) {
        ticks.clear()
        val first = ceil(lo / s) * s
        var v = first
        var guard = 0
        while (v <= hi && guard < 24) {
            if (v > lo) ticks.add(v)
            v += s
            guard++
        }
    }

    fillTicks(step)
    if (ticks.size < 4 && step * 0.5 > 0.0) {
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
    val maxTextW = (axisW - 8.dp.toPx()).coerceAtLeast(24f)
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
        topLeft = Offset(plotW + 2.dp.toPx(), top),
        size = Size(axisW - 4.dp.toPx(), h),
        cornerRadius = CornerRadius(4.dp.toPx())
    )
    if (border != null) {
        drawRoundRect(
            color = border,
            topLeft = Offset(plotW + 2.dp.toPx(), top),
            size = Size(axisW - 4.dp.toPx(), h),
            cornerRadius = CornerRadius(4.dp.toPx()),
            style = Stroke(1.2f)
        )
    }
    drawText(m, topLeft = Offset(plotW + 4.dp.toPx(), top + (h - m.size.height) / 2f))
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
    val maxTextW = (axisW - 8.dp.toPx()).coerceAtLeast(24f)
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
    val boxLeft = plotW + 2.dp.toPx()
    val boxW = axisW - 4.dp.toPx()

    // Top price badge
    drawRoundRect(
        color = accent,
        topLeft = Offset(boxLeft, top),
        size = Size(boxW, priceH),
        cornerRadius = CornerRadius(3.dp.toPx())
    )
    drawText(pm, topLeft = Offset(plotW + 4.dp.toPx(), top + (priceH - pm.size.height) / 2f))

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
    drawText(tm, topLeft = Offset(plotW + 4.dp.toPx(), timerTop + (timerH - tm.size.height) / 2f))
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
    val pad = max((hi - lo) * 0.12, hi * 0.002)
    val outLo = if (logScale) max(1e-6, lo - pad) else lo - pad
    val outHi = max(outLo + 1e-8, hi + pad)
    return outLo to outHi
}

private fun distPointToSegment(p: Offset, a: Offset, b: Offset): Float {
    val abx = b.x - a.x
    val aby = b.y - a.y
    val lenSq = abx * abx + aby * aby
    if (lenSq < 1e-4f) return hypot(p.x - a.x, p.y - a.y)
    val t = (((p.x - a.x) * abx + (p.y - a.y) * aby) / lenSq).coerceIn(0f, 1f)
    return hypot(p.x - (a.x + t * abx), p.y - (a.y + t * aby))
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

    // 1. Check control handles first for accurate resizing
    for (d in ordered) {
        if (!d.tool.isFreehand) {
            d.points.forEachIndexed { idx, pt ->
                val hx = xOf(pt.barIndex)
                val hy = yOf(pt.price)
                if (hypot(pos.x - hx, pos.y - hy) <= handleTol) {
                    return DrawingHit(d, idx)
                }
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
            DrawingTool.HRAY -> pos.x >= xOf(pts[0].barIndex) - bodyTol && abs(yOf(pts[0].price) - pos.y) <= bodyTol
            DrawingTool.TRENDLINE, DrawingTool.TREND_ANGLE, DrawingTool.INFO_LINE, DrawingTool.ARROW, DrawingTool.CALLOUT -> {
                if (pts.size < 2) false else distPointToSegment(
                    pos,
                    Offset(xOf(pts[0].barIndex), yOf(pts[0].price)),
                    Offset(xOf(pts[1].barIndex), yOf(pts[1].price))
                ) <= bodyTol
            }
            DrawingTool.RAY -> {
                if (pts.size < 2) false else {
                    val a = Offset(xOf(pts[0].barIndex), yOf(pts[0].price))
                    val b = Offset(xOf(pts[1].barIndex), yOf(pts[1].price))
                    val dx = b.x - a.x; val dy = b.y - a.y
                    val mag = hypot(dx, dy).coerceAtLeast(1f)
                    val far = Offset(a.x + dx / mag * 3000f, a.y + dy / mag * 3000f)
                    distPointToSegment(pos, a, far) <= bodyTol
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
            DrawingTool.RECTANGLE, DrawingTool.ELLIPSE, DrawingTool.GANN_BOX,
            DrawingTool.PRICE_RANGE, DrawingTool.DATE_RANGE, DrawingTool.DATE_PRICE_RANGE, DrawingTool.MEASURE -> {
                if (pts.size < 2) false else {
                    val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                    val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                    val l = min(x1, x2) - bodyTol; val r = max(x1, x2) + bodyTol
                    val t = min(y1, y2) - bodyTol; val b = max(y1, y2) + bodyTol
                    pos.x in l..r && pos.y in t..b
                }
            }
            DrawingTool.LONG_POS, DrawingTool.SHORT_POS -> {
                if (pts.size < 2) false else {
                    val isLong = d.tool == DrawingTool.LONG_POS
                    val entry = pts[0].price
                    val reward = abs(pts[1].price - entry).coerceAtLeast(entry * 0.002)
                    val target = if (isLong) entry + reward else max(1e-6, entry - reward)
                    val stop = if (isLong) max(1e-6, entry - reward * 0.5) else entry + reward * 0.5
                    val xLeft = min(xOf(pts[0].barIndex), xOf(pts[1].barIndex)) - bodyTol
                    val xRight = max(max(xOf(pts[0].barIndex), xOf(pts[1].barIndex)), xLeft + 120f) + bodyTol
                    val yTop = min(yOf(target), yOf(stop)) - bodyTol
                    val yBot = max(yOf(target), yOf(stop)) + bodyTol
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
            DrawingTool.FIB_RET, DrawingTool.FIB_EXT -> {
                if (pts.size < 2) false else {
                    val x1 = xOf(pts[0].barIndex); val x2 = xOf(pts.last().barIndex)
                    val l = min(x1, x2) - bodyTol; val r = max(max(x1, x2), l + 110f) + bodyTol
                    val ys = pts.map { yOf(it.price) }
                    val t = ys.min() - bodyTol; val b = ys.max() + bodyTol
                    pos.x in l..r && pos.y in t..b
                }
            }
            DrawingTool.FIB_TIME -> {
                if (pts.size < 2) false else {
                    val unitBars = max(1f, abs(pts[1].barIndex - pts[0].barIndex))
                    val dir = if (pts[1].barIndex >= pts[0].barIndex) 1f else -1f
                    listOf(0, 1, 2, 3, 5, 8, 13, 21, 34).any { f ->
                        val bx = xOf(pts[0].barIndex + dir * unitBars * f)
                        bx in 0f..plotW && abs(pos.x - bx) <= bodyTol
                    }
                }
            }
            else -> {
                if (pts.size == 1) {
                    hypot(pos.x - xOf(pts[0].barIndex), pos.y - yOf(pts[0].price)) <= bodyTol * 1.4f
                } else {
                    (0 until pts.lastIndex).any { idx ->
                        distPointToSegment(
                            pos,
                            Offset(xOf(pts[idx].barIndex), yOf(pts[idx].price)),
                            Offset(xOf(pts[idx + 1].barIndex), yOf(pts[idx + 1].price))
                        ) <= bodyTol
                    }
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

    for (d in all) {
        val col = Color(d.colorHex)
        val pts = d.points
        val isSelected = d.id == selectedDrawingId
        if (pts.isEmpty()) continue
        if (!d.tool.isFreehand) {
            pts.forEach { p ->
                val center = Offset(xOf(p.barIndex), yOf(p.price))
                if (isSelected) {
                    drawCircle(palette.bg, radius = 7.dp.toPx(), center = center)
                    drawCircle(palette.accent, radius = 7.dp.toPx(), center = center, style = Stroke(2.2f))
                    drawCircle(col, radius = 3.8.dp.toPx(), center = center)
                } else {
                    drawCircle(col, radius = 3.4.dp.toPx(), center = center)
                }
            }
        }

        when (d.tool) {
            DrawingTool.HLINE -> {
                val y = yOf(pts[0].price)
                if (y in 0f..mainH) drawLine(col, Offset(0f, y), Offset(plotW, y), strokeWidth = d.strokeWidth)
            }
            DrawingTool.VLINE -> {
                val x = xOf(pts[0].barIndex)
                if (x in 0f..plotW) drawLine(col, Offset(x, 0f), Offset(x, mainH), strokeWidth = d.strokeWidth)
            }
            DrawingTool.CROSS_LINE -> {
                val x = xOf(pts[0].barIndex)
                val y = yOf(pts[0].price)
                if (y in 0f..mainH) drawLine(col, Offset(0f, y), Offset(plotW, y), strokeWidth = d.strokeWidth)
                if (x in 0f..plotW) drawLine(col, Offset(x, 0f), Offset(x, mainH), strokeWidth = d.strokeWidth)
            }
            DrawingTool.HRAY -> {
                val x = xOf(pts[0].barIndex)
                val y = yOf(pts[0].price)
                if (y in 0f..mainH) drawLine(col, Offset(x, y), Offset(plotW, y), strokeWidth = d.strokeWidth)
            }
            DrawingTool.TRENDLINE -> if (pts.size >= 2) {
                drawLine(col, Offset(xOf(pts[0].barIndex), yOf(pts[0].price)), Offset(xOf(pts[1].barIndex), yOf(pts[1].price)), strokeWidth = d.strokeWidth)
            }
            DrawingTool.TREND_ANGLE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = d.strokeWidth)
                drawLine(col.copy(alpha = 0.5f), Offset(x1, y1), Offset(x2, y1), strokeWidth = 1.1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
                val deg = Math.toDegrees(atan2((y1 - y2).toDouble(), (x2 - x1).toDouble()))
                drawSmallTag("${"%.1f".format(deg)}°", (x1 + x2) * 0.5f - 18f, y1 - 24f, col)
            }
            DrawingTool.INFO_LINE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = d.strokeWidth)
                val diff = pts[1].price - pts[0].price
                val pct = if (pts[0].price != 0.0) (diff / pts[0].price) * 100.0 else 0.0
                val bars = abs((pts[1].barIndex - pts[0].barIndex).roundToInt())
                val lbl = "${if (diff >= 0) "+" else ""}${ExchangeCatalogData.formatPrice(diff, decimals)} (${"%.2f".format(pct)}%) · ${bars}b"
                drawSmallTag(lbl, (x1 + x2) * 0.5f - 40f, (y1 + y2) * 0.5f - 24f, col)
            }
            DrawingTool.ARROW -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = d.strokeWidth)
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
                drawPath(p, palette.pos)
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
                drawPath(p, palette.neg)
            }
            DrawingTool.RAY -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val dx = x2 - x1; val dy = y2 - y1
                if (abs(dx) > 0.5f || abs(dy) > 0.5f) {
                    val scale = 3000f / hypot(dx, dy)
                    drawLine(col, Offset(x1, y1), Offset(x1 + dx * scale, y1 + dy * scale), strokeWidth = d.strokeWidth)
                }
            }
            DrawingTool.EXTENDED -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val dx = x2 - x1; val dy = y2 - y1
                if (abs(dx) > 0.5f || abs(dy) > 0.5f) {
                    val scale = 3000f / hypot(dx, dy)
                    drawLine(col, Offset(x1 - dx * scale, y1 - dy * scale), Offset(x1 + dx * scale, y1 + dy * scale), strokeWidth = d.strokeWidth)
                }
            }
            DrawingTool.RECTANGLE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val tl = Offset(min(x1, x2), min(y1, y2))
                val sz = Size(abs(x2 - x1), abs(y2 - y1))
                drawRect(col.copy(alpha = 0.14f), tl, sz)
                drawRect(col, tl, sz, style = Stroke(d.strokeWidth))
            }
            DrawingTool.CIRCLE -> if (pts.size >= 2) {
                val cx = xOf(pts[0].barIndex); val cy = yOf(pts[0].price)
                val rx = xOf(pts[1].barIndex); val ry = yOf(pts[1].price)
                val r = hypot(rx - cx, ry - cy)
                drawCircle(col.copy(alpha = 0.12f), radius = r, center = Offset(cx, cy))
                drawCircle(col, radius = r, center = Offset(cx, cy), style = Stroke(d.strokeWidth))
            }
            DrawingTool.ELLIPSE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val tl = Offset(min(x1, x2), min(y1, y2))
                val sz = Size(abs(x2 - x1).coerceAtLeast(8f), abs(y2 - y1).coerceAtLeast(8f))
                drawOval(col.copy(alpha = 0.14f), tl, sz)
                drawOval(col, tl, sz, style = Stroke(d.strokeWidth))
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
                if (pts.size >= 3) drawPath(path, col.copy(alpha = 0.14f))
                drawPath(path, col, style = Stroke(d.strokeWidth))
            }
            DrawingTool.BRUSH, DrawingTool.HIGHLIGHTER -> if (pts.size >= 2) {
                val p = Path().apply {
                    moveTo(xOf(pts[0].barIndex), yOf(pts[0].price))
                    for (i in 1 until pts.size) lineTo(xOf(pts[i].barIndex), yOf(pts[i].price))
                }
                val isHi = d.tool == DrawingTool.HIGHLIGHTER
                drawPath(
                    path = p,
                    color = if (isHi) col.copy(alpha = 0.34f) else col,
                    style = Stroke(width = if (isHi) 14.dp.toPx() else d.strokeWidth * 1.4f, cap = StrokeCap.Round)
                )
            }
            DrawingTool.POLYLINE -> if (pts.size >= 2) {
                val p = Path().apply {
                    moveTo(xOf(pts[0].barIndex), yOf(pts[0].price))
                    for (i in 1 until pts.size) lineTo(xOf(pts[i].barIndex), yOf(pts[i].price))
                }
                drawPath(p, col, style = Stroke(d.strokeWidth, cap = StrokeCap.Round))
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
                    drawPath(path, col, style = Stroke(d.strokeWidth, cap = StrokeCap.Round))
                } else {
                    drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = d.strokeWidth)
                }
            }
            DrawingTool.PARALLEL -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = d.strokeWidth)
                if (pts.size >= 3) {
                    val dy = yOf(pts[2].price) - ((y1 + y2) / 2f)
                    drawLine(col, Offset(x1, y1 + dy), Offset(x2, y2 + dy), strokeWidth = d.strokeWidth)
                    drawLine(col.copy(alpha = 0.65f), Offset(x1, y1 + dy * 0.5f), Offset(x2, y2 + dy * 0.5f), strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))
                    val fill = Path().apply {
                        moveTo(x1, y1); lineTo(x2, y2); lineTo(x2, y2 + dy); lineTo(x1, y1 + dy); close()
                    }
                    drawPath(fill, col.copy(alpha = 0.12f))
                }
            }
            DrawingTool.FLAT_CHANNEL -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = d.strokeWidth)
                if (pts.size >= 3) {
                    val y3 = yOf(pts[2].price)
                    drawLine(col, Offset(x1, y3), Offset(x2, y3), strokeWidth = d.strokeWidth)
                    val fill = Path().apply { moveTo(x1, y1); lineTo(x2, y2); lineTo(x2, y3); lineTo(x1, y3); close() }
                    drawPath(fill, col.copy(alpha = 0.12f))
                }
            }
            DrawingTool.DISJOINT_CHANNEL -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = d.strokeWidth)
                if (pts.size >= 3) {
                    val y3 = yOf(pts[2].price)
                    val oppY2 = y3 - (y2 - y1)
                    drawLine(col, Offset(x1, y3), Offset(x2, oppY2), strokeWidth = d.strokeWidth)
                    val fill = Path().apply { moveTo(x1, y1); lineTo(x2, y2); lineTo(x2, oppY2); lineTo(x1, y3); close() }
                    drawPath(fill, col.copy(alpha = 0.12f))
                }
            }
            DrawingTool.PITCHFORK, DrawingTool.SCHIFF_PITCHFORK -> if (pts.size >= 2) {
                val x0raw = xOf(pts[0].barIndex); val y0raw = yOf(pts[0].price)
                val x1 = xOf(pts[1].barIndex); val y1 = yOf(pts[1].price)
                if (pts.size >= 3) {
                    val x2 = xOf(pts[2].barIndex); val y2 = yOf(pts[2].price)
                    val ox = if (d.tool == DrawingTool.SCHIFF_PITCHFORK) x0raw else x0raw
                    val oy = if (d.tool == DrawingTool.SCHIFF_PITCHFORK) (y0raw + y1) * 0.5f else y0raw
                    val midX = (x1 + x2) * 0.5f; val midY = (y1 + y2) * 0.5f
                    val dx = midX - ox; val dy = midY - oy
                    val scale = if (abs(dx) > 0.5f || abs(dy) > 0.5f) 2400f / hypot(dx, dy) else 1f
                    drawLine(col.copy(alpha = 0.7f), Offset(x1, y1), Offset(x2, y2), strokeWidth = 1.2f)
                    // Median line
                    drawLine(col, Offset(ox, oy), Offset(ox + dx * scale, oy + dy * scale), strokeWidth = d.strokeWidth)
                    // Upper & lower tines
                    drawLine(col, Offset(x1, y1), Offset(x1 + dx * scale, y1 + dy * scale), strokeWidth = d.strokeWidth)
                    drawLine(col, Offset(x2, y2), Offset(x2 + dx * scale, y2 + dy * scale), strokeWidth = d.strokeWidth)
                } else {
                    drawLine(col, Offset(x0raw, y0raw), Offset(x1, y1), strokeWidth = d.strokeWidth)
                }
            }
            DrawingTool.FIB_RET -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val x2 = xOf(pts[1].barIndex)
                val left = min(x1, x2); val right = max(max(x1, x2), left + 90f)
                val pStart = pts[0].price; val pEnd = pts[1].price
                val fibs = listOf(0.0, 0.236, 0.382, 0.5, 0.618, 0.786, 1.0)
                val fibColors = listOf(0xFF929DADL, 0xFFF23645L, 0xFFF5A524L, 0xFF089981L, 0xFF26C6DAL, 0xFF2962FFL, 0xFFAB47BCL)
                fibs.forEachIndexed { idx, ratio ->
                    val fp = pEnd + (pStart - pEnd) * ratio
                    val fy = yOf(fp)
                    val fc = Color(fibColors[idx])
                    if (idx > 0) {
                        val prevFy = yOf(pEnd + (pStart - pEnd) * fibs[idx - 1])
                        drawRect(fc.copy(alpha = 0.06f), Offset(left, min(fy, prevFy)), Size(right - left, abs(fy - prevFy)))
                    }
                    drawLine(fc, Offset(left, fy), Offset(right, fy), strokeWidth = 1.4f)
                    val lbl = "${"%.3f".format(ratio).trimEnd('0').trimEnd('.')} (${ExchangeCatalogData.formatPrice(fp, decimals)})"
                    val m = textMeasurer.measure(lbl, TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp, color = fc))
                    drawText(m, topLeft = Offset(left + 4f, fy - m.size.height - 2f))
                }
            }
            DrawingTool.FIB_EXT -> if (pts.size >= 2) {
                val xLeft = min(xOf(pts[0].barIndex), xOf(pts.last().barIndex))
                val xRight = max(max(xOf(pts[0].barIndex), xOf(pts.last().barIndex)), xLeft + 110f)
                val baseDiff = pts[1].price - pts[0].price
                val anchor = if (pts.size >= 3) pts[2].price else pts[1].price
                val extRatios = listOf(0.0, 0.382, 0.618, 1.0, 1.272, 1.618, 2.0)
                val extColors = listOf(0xFF929DADL, 0xFFF5A524L, 0xFF089981L, 0xFF2962FFL, 0xFF26C6DAL, 0xFFAB47BCL, 0xFFEC407AL)
                extRatios.forEachIndexed { idx, ratio ->
                    val fp = anchor + baseDiff * ratio
                    val fy = yOf(fp)
                    val fc = Color(extColors[idx])
                    drawLine(fc, Offset(xLeft, fy), Offset(xRight, fy), strokeWidth = 1.4f)
                    val lbl = "${"%.3f".format(ratio).trimEnd('0').trimEnd('.')} (${ExchangeCatalogData.formatPrice(fp, decimals)})"
                    val m = textMeasurer.measure(lbl, TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp, color = fc))
                    drawText(m, topLeft = Offset(xLeft + 4f, fy - m.size.height - 2f))
                }
            }
            DrawingTool.FIB_CHANNEL -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = d.strokeWidth)
                if (pts.size >= 3) {
                    val baseDy = yOf(pts[2].price) - ((y1 + y2) / 2f)
                    listOf(0.382f, 0.618f, 1.0f, 1.618f).forEach { r ->
                        val dy = baseDy * r
                        drawLine(col.copy(alpha = 0.78f), Offset(x1, y1 + dy), Offset(x2, y2 + dy), strokeWidth = 1.2f)
                    }
                }
            }
            DrawingTool.FIB_TIME -> if (pts.size >= 2) {
                val unitBars = max(1f, abs(pts[1].barIndex - pts[0].barIndex))
                val dir = if (pts[1].barIndex >= pts[0].barIndex) 1f else -1f
                listOf(0, 1, 2, 3, 5, 8, 13, 21, 34).forEach { f ->
                    val bx = xOf(pts[0].barIndex + dir * unitBars * f)
                    if (bx in 0f..plotW) {
                        drawLine(col.copy(alpha = 0.75f), Offset(bx, 0f), Offset(bx, mainH), strokeWidth = 1.2f)
                        val m = textMeasurer.measure(f.toString(), TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp, color = col))
                        drawText(m, topLeft = Offset(bx + 3f, 6f))
                    }
                }
            }
            DrawingTool.GANN_BOX -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val l = min(x1, x2); val r = max(x1, x2)
                val t = min(y1, y2); val b = max(y1, y2)
                drawRect(col.copy(alpha = 0.08f), Offset(l, t), Size(r - l, b - t))
                drawRect(col, Offset(l, t), Size(r - l, b - t), style = Stroke(1.5f))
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
                        drawLine(col.copy(alpha = if (s == 1f) 1f else 0.7f), Offset(ox, oy), Offset(ox + sx * sc, oy + sy * sc), if (s == 1f) 2f else 1.2f)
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
                drawPath(p, col, style = Stroke(d.strokeWidth))
                if (d.tool == DrawingTool.XABCD && pts.size >= 3) {
                    val tri1 = Path().apply {
                        moveTo(xOf(pts[0].barIndex), yOf(pts[0].price))
                        lineTo(xOf(pts[1].barIndex), yOf(pts[1].price))
                        lineTo(xOf(pts[2].barIndex), yOf(pts[2].price))
                        close()
                    }
                    drawPath(tri1, col.copy(alpha = 0.14f))
                    if (pts.size >= 5) {
                        val tri2 = Path().apply {
                            moveTo(xOf(pts[2].barIndex), yOf(pts[2].price))
                            lineTo(xOf(pts[3].barIndex), yOf(pts[3].price))
                            lineTo(xOf(pts[4].barIndex), yOf(pts[4].price))
                            close()
                        }
                        drawPath(tri2, col.copy(alpha = 0.14f))
                    }
                }
                if (d.tool == DrawingTool.HEAD_SHOULDERS && pts.size >= 4) {
                    drawLine(col.copy(alpha = 0.85f), Offset(xOf(pts[1].barIndex), yOf(pts[1].price)), Offset(xOf(pts[3].barIndex), yOf(pts[3].price)), 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                }
                pts.forEachIndexed { i, pt ->
                    drawSmallTag(labels.getOrElse(i) { i.toString() }, xOf(pt.barIndex) - 10f, yOf(pt.price) - 22f, col)
                }
            }
            DrawingTool.ELLIOTT_IMPULSE, DrawingTool.ELLIOTT_CORRECTION -> {
                val labels = if (d.tool == DrawingTool.ELLIOTT_IMPULSE) listOf("(0)", "(1)", "(2)", "(3)", "(4)", "(5)") else listOf("(0)", "(A)", "(B)", "(C)")
                if (pts.size >= 2) {
                    val p = Path().apply {
                        moveTo(xOf(pts[0].barIndex), yOf(pts[0].price))
                        for (i in 1 until pts.size) lineTo(xOf(pts[i].barIndex), yOf(pts[i].price))
                    }
                    drawPath(p, col, style = Stroke(d.strokeWidth))
                }
                pts.forEachIndexed { i, pt ->
                    drawSmallTag(labels.getOrElse(i) { "($i)" }, xOf(pt.barIndex) - 10f, yOf(pt.price) - 22f, col)
                }
            }
            DrawingTool.LONG_POS, DrawingTool.SHORT_POS -> if (pts.size >= 2) {
                val isLong = d.tool == DrawingTool.LONG_POS
                val entry = pts[0].price
                val reward = abs(pts[1].price - entry).coerceAtLeast(entry * 0.002)
                val target = if (isLong) entry + reward else max(1e-6, entry - reward)
                val stop = if (isLong) max(1e-6, entry - reward * 0.5) else entry + reward * 0.5
                val xLeft = min(xOf(pts[0].barIndex), xOf(pts[1].barIndex))
                val xRight = max(max(xOf(pts[0].barIndex), xOf(pts[1].barIndex)), xLeft + 120f)
                val yEntry = yOf(entry); val yTarget = yOf(target); val yStop = yOf(stop)
                val profitTop = min(yEntry, yTarget); val profitH = abs(yTarget - yEntry)
                drawRect(palette.pos.copy(alpha = 0.22f), Offset(xLeft, profitTop), Size(xRight - xLeft, profitH))
                drawRect(palette.pos, Offset(xLeft, profitTop), Size(xRight - xLeft, profitH), style = Stroke(1.2f))
                val stopTop = min(yEntry, yStop); val stopH = abs(yStop - yEntry)
                drawRect(palette.neg.copy(alpha = 0.22f), Offset(xLeft, stopTop), Size(xRight - xLeft, stopH))
                drawRect(palette.neg, Offset(xLeft, stopTop), Size(xRight - xLeft, stopH), style = Stroke(1.2f))
                drawLine(palette.ink, Offset(xLeft, yEntry), Offset(xRight, yEntry), strokeWidth = 1.6f)
                val rr = reward / max(1e-9, abs(entry - stop))
                drawSmallTag("${if (isLong) "LONG" else "SHORT"} · R:R ${"%.1f".format(rr)}", xLeft + 4f, yEntry - 20f, if (isLong) palette.pos else palette.neg)
            }
            DrawingTool.PRICE_RANGE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                val left = min(x1, x2); val right = max(max(x1, x2), left + 70f)
                val top = min(y1, y2); val h = abs(y2 - y1)
                val diff = pts[1].price - pts[0].price
                val pct = if (pts[0].price != 0.0) (diff / pts[0].price) * 100.0 else 0.0
                val mc = if (diff >= 0) palette.pos else palette.neg
                drawRect(mc.copy(alpha = 0.16f), Offset(left, top), Size(right - left, h))
                drawLine(mc, Offset(left, y1), Offset(right, y1), strokeWidth = 1.5f)
                drawLine(mc, Offset(left, y2), Offset(right, y2), strokeWidth = 1.5f)
                val lbl = "${if (diff >= 0) "+" else ""}${ExchangeCatalogData.formatPrice(diff, decimals)} (${"%.2f".format(pct)}%)"
                drawSmallTag(lbl, left + 4f, top + 4f, mc, mc.copy(alpha = 0.9f), Color.White)
            }
            DrawingTool.DATE_RANGE -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val x2 = xOf(pts[1].barIndex)
                val yMid = (yOf(pts[0].price) + yOf(pts[1].price)) * 0.5f
                val left = min(x1, x2); val right = max(x1, x2)
                val bars = abs((pts[1].barIndex - pts[0].barIndex).roundToInt())
                drawRect(col.copy(alpha = 0.15f), Offset(left, max(20f, yMid - 28f)), Size(max(10f, right - left), 56f))
                drawLine(col, Offset(left, yMid), Offset(right, yMid), strokeWidth = 1.5f)
                drawSmallTag("$bars bars", (left + right) * 0.5f - 22f, yMid - 24f, col, col.copy(alpha = 0.9f), Color.White)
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
                drawRect(mc.copy(alpha = 0.16f), tl, sz)
                drawRect(mc, tl, sz, style = Stroke(1.4f))
                val lbl = "${if (diff >= 0) "+" else ""}${ExchangeCatalogData.formatPrice(diff, decimals)} (${"%.2f".format(pct)}%) · $bars bars"
                drawSmallTag(lbl, tl.x + sz.width * 0.5f - 45f, tl.y - 22f, mc, mc.copy(alpha = 0.92f), Color.White)
            }
            DrawingTool.PRICE_LABEL -> {
                val x = xOf(pts[0].barIndex); val y = yOf(pts[0].price)
                val lbl = ExchangeCatalogData.formatPrice(pts[0].price, decimals)
                drawLine(col, Offset(x, y), Offset(x + 14.dp.toPx(), y), strokeWidth = 1.5f)
                drawSmallTag(lbl, x + 14.dp.toPx(), y - 10f, col, col.copy(alpha = 0.92f), Color.White)
            }
            DrawingTool.CALLOUT -> if (pts.size >= 2) {
                val x1 = xOf(pts[0].barIndex); val y1 = yOf(pts[0].price)
                val x2 = xOf(pts[1].barIndex); val y2 = yOf(pts[1].price)
                drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = 1.5f)
                val lbl = "@ ${ExchangeCatalogData.formatPrice(pts[0].price, decimals)}"
                drawSmallTag(lbl, x2, y2 - 12f, col, palette.card, palette.ink)
            }
            DrawingTool.FLAG_MARK -> {
                val x = xOf(pts[0].barIndex); val y = yOf(pts[0].price)
                val h = 22.dp.toPx(); val fw = 16.dp.toPx()
                drawLine(col, Offset(x, y), Offset(x, y - h), strokeWidth = 2f)
                val fp = Path().apply {
                    moveTo(x, y - h)
                    lineTo(x + fw, y - h + 6.dp.toPx())
                    lineTo(x, y - h + 12.dp.toPx())
                    close()
                }
                drawPath(fp, col)
            }
            else -> Unit
        }
    }
}
