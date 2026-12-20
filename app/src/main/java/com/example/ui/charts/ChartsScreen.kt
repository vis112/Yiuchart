package com.example.ui.charts

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Code
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.network.ExchangeCatalogData
import com.example.model.ChartType
import com.example.model.DrawingCategory
import com.example.model.DrawingTool
import com.example.model.IndicatorConfig
import com.example.model.LayoutPreset
import com.example.model.PriceAlert
import com.example.model.ProductType
import com.example.ui.components.ChangePercentPill
import com.example.ui.components.InstrumentPickerSheet
import com.example.ui.components.ProductTag
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalYcColors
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
import com.example.ui.theme.YcPos
import com.example.ui.theme.YcSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChartsScreen(
    viewModel: ChartsViewModel,
    openAlertsTrigger: Int = 0,
    isFullscreen: Boolean = false,
    isSignedIn: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val feeds by viewModel.feeds.collectAsStateWithLifecycle()
    val allInstruments by viewModel.allInstruments.collectAsStateWithLifecycle()
    val savedViewports by viewModel.savedViewports.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val rootView = LocalView.current

    var pickerTargetPaneIndex by remember { mutableStateOf<Int?>(null) }
    var showChartTypeMenu by remember { mutableStateOf(false) }
    var showTimeframeSheet by remember { mutableStateOf(false) }
    var showLayoutSheet by remember { mutableStateOf(false) }
    var showIndicators by remember { mutableStateOf(false) }
    var showPineEditor by remember { mutableStateOf(false) }
    var pineEditorScriptId by remember { mutableStateOf<String?>(null) }
    var toolsDrawerOpen by remember { mutableStateOf(false) }
    var toolsDrawerCategory by remember { mutableStateOf<DrawingCategory?>(null) }
    var editingDrawingId by remember { mutableStateOf<String?>(null) }
    var showDrawingPrefsPopup by remember { mutableStateOf(false) }
    var showReplay by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAlertsPanel by remember(openAlertsTrigger) { mutableStateOf(openAlertsTrigger > 0) }
    var alertDialogPrice by remember { mutableStateOf<Double?>(null) }
    var showCreateAlertDialog by remember { mutableStateOf(false) }
    var editingAlert by remember { mutableStateOf<PriceAlert?>(null) }
    var editingIndicatorId by remember { mutableStateOf<String?>(null) }
    var customizingPaneIndicatorId by remember { mutableStateOf<String?>(null) }
    val isDarkTheme = LocalYcColors.current.isDark

    // Innermost BackHandler inside NavHost's Charts destination so edge-swipe never navigates back to Watchlist
    BackHandler(enabled = true) {
        when {
            showPineEditor -> showPineEditor = false
            editingIndicatorId != null -> editingIndicatorId = null
            customizingPaneIndicatorId != null -> customizingPaneIndicatorId = null
            editingDrawingId != null -> editingDrawingId = null
            showDrawingPrefsPopup -> showDrawingPrefsPopup = false
            toolsDrawerOpen -> toolsDrawerOpen = false
            showSettings -> showSettings = false
            showIndicators -> showIndicators = false
            showTimeframeSheet -> showTimeframeSheet = false
            showLayoutSheet -> showLayoutSheet = false
            showReplay -> showReplay = false
            state.replay.selecting -> viewModel.cancelReplaySelection()
            showAlertsPanel -> showAlertsPanel = false
            showCreateAlertDialog -> {
                showCreateAlertDialog = false
                editingAlert = null
            }
            pickerTargetPaneIndex != null -> pickerTargetPaneIndex = null
            isFullscreen -> onToggleFullscreen()
            else -> {
                // Intentionally absorb back / edge-swipe on Chart so user stays on Chart
            }
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val chartGraphicsLayer = rememberGraphicsLayer()
    var chartCaptureBounds by remember { mutableStateOf<Rect?>(null) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val inst = state.primaryInstrument
    val isDominance = inst.product == ProductType.DOMINANCE
    val isMarketCap = inst.product == ProductType.MARKET_CAP
    val isNoPlaceholder = isDominance || isMarketCap || inst.source == com.example.model.ExchangeId.CME
    val valueSuffix = if (isDominance) "%" else ""
    val lastCandle = state.visibleCandles.lastOrNull()
    val livePrice = if (isNoPlaceholder) {
        lastCandle?.c ?: inst.price
    } else {
        lastCandle?.c ?: inst.price ?: inst.refPrice
    }
    val dec = when {
        isDominance -> 2
        isMarketCap -> 0
        else -> maxOf(
            inst.decimals ?: 2,
            ExchangeCatalogData.inferDecimals(livePrice)
        ).coerceIn(2, 8)
    }
    val formatPrimaryValue: (Double?) -> String = { v ->
        if (isMarketCap) {
            ExchangeCatalogData.formatCompactUsd(v)
        } else {
            ExchangeCatalogData.formatPriceWithSuffix(v, dec, valueSuffix)
        }
    }

    val bullColor = Color(state.settings.bullCandleColorHex)
    val bearColor = Color(state.settings.bearCandleColorHex)
    val onAmberColor = LocalYcColors.current.onAmber
    val candleTimeFmt = remember(state.timeframe.id) {
        if (state.timeframe.ms >= 86_400_000L) {
            SimpleDateFormat("MMM dd, yy", Locale.US)
        } else {
            SimpleDateFormat("MMM dd HH:mm", Locale.US)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(YcBg)) {
        val isLandscape = maxWidth > maxHeight
        val topIconBtnSize = if (isLandscape) 25.dp else 29.dp
        val topSettingsBtnSize = if (isLandscape) 26.dp else 32.dp
        val topIconGlyphSize = if (isLandscape) 15.dp else 17.dp

        Column(modifier = Modifier.fillMaxSize()) {
        // 1. TradingView Top Bar (compact single-line in landscape only)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(YcSurface)
                .border(0.5.dp, YcLine)
                .padding(horizontal = 6.dp, vertical = if (isLandscape) 2.dp else 5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(YcCard)
                    .border(1.dp, YcLine, RoundedCornerShape(8.dp))
                    .clickable { pickerTargetPaneIndex = state.activePaneIndex }
                    .padding(horizontal = if (isLandscape) 6.dp else 7.dp, vertical = if (isLandscape) 2.dp else 4.dp)
                    .testTag("chart_symbol_button")
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = "Select instrument",
                    tint = YcAccent,
                    modifier = Modifier.size(if (isLandscape) 13.dp else 14.dp)
                )
                Spacer(Modifier.width(4.dp))
                if (isLandscape) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = inst.symbol,
                            color = YcInk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        ProductTag(inst.product)
                        Text(
                            text = "· ${state.timeframe.label}",
                            color = YcMuted,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = inst.symbol,
                                color = YcInk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            ProductTag(inst.product)
                        }
                        Text(
                            text = "${inst.source.label} · ${state.timeframe.label}",
                            color = YcMuted,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            if (isLandscape) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = formatPrimaryValue(livePrice),
                        color = YcInk,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    ChangePercentPill(inst.changePercent)
                    val barCountSuffix = if (state.candles.isNotEmpty()) " · ${state.candles.size}" else ""
                    Text(
                        text = when {
                            state.isUnavailable -> "Unavailable"
                            state.isSimulated -> "Sim$barCountSuffix"
                            else -> (state.statusNote ?: "${inst.source.label} live") + barCountSuffix
                        },
                        color = when {
                            state.isUnavailable -> YcNeg
                            state.isSimulated -> YcAmber
                            else -> YcPos
                        },
                        fontSize = 8.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatPrimaryValue(livePrice),
                        color = YcInk,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ChangePercentPill(inst.changePercent)
                        val barCountSuffix = if (state.candles.isNotEmpty()) " · ${state.candles.size}" else ""
                        Text(
                            text = when {
                                state.isUnavailable -> "Unavailable"
                                state.isSimulated -> "Sim$barCountSuffix"
                                else -> (state.statusNote ?: "${inst.source.label} live") + barCountSuffix
                            },
                            color = when {
                                state.isUnavailable -> YcNeg
                                state.isSimulated -> YcAmber
                                else -> YcPos
                            },
                            fontSize = 9.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Reload Chart Button (shows spinner while loading)
            IconButton(
                onClick = { viewModel.reloadChart() },
                enabled = !state.loadingCandles,
                modifier = Modifier.size(topIconBtnSize).testTag("chart_reload_button")
            ) {
                if (state.loadingCandles) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = YcAccent,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Reload chart",
                        tint = YcMuted,
                        modifier = Modifier.size(topIconGlyphSize)
                    )
                }
            }

            // Camera Screenshot Button
            IconButton(
                onClick = {
                    coroutineScope.launch {
                        capturedBitmap = ChartCaptureHelper.captureChartBounds(
                            view = rootView,
                            bounds = chartCaptureBounds,
                            isDarkTheme = isDarkTheme,
                            chartLayer = chartGraphicsLayer
                        )
                    }
                },
                modifier = Modifier.size(topIconBtnSize).testTag("chart_screenshot_button")
            ) {
                Icon(Icons.Default.PhotoCamera, contentDescription = "Chart snapshot", tint = YcMuted, modifier = Modifier.size(topIconGlyphSize))
            }

            // Multi-chart Layout Picker Button
            Box {
                IconButton(
                    onClick = { showLayoutSheet = true },
                    modifier = Modifier.size(topIconBtnSize).testTag("chart_layout_button")
                ) {
                    Icon(
                        Icons.Default.GridView,
                        contentDescription = "Layout options",
                        tint = if (state.settings.layoutPreset != LayoutPreset.SINGLE) YcAccent else YcMuted,
                        modifier = Modifier.size(topIconGlyphSize)
                    )
                }
                if (state.settings.layoutPreset.paneCount > 1) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 1.dp, end = 1.dp)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(YcAccent)
                    ) {
                        Text("${state.settings.layoutPreset.paneCount}", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Alerts bell with badge
            Box {
                IconButton(
                    onClick = { showAlertsPanel = true },
                    modifier = Modifier.size(topIconBtnSize).testTag("chart_alerts_button")
                ) {
                    Icon(
                        Icons.Default.NotificationsActive,
                        contentDescription = "Price alerts",
                        tint = if (state.alertsForSymbol.any { it.active }) YcAmber else YcMuted,
                        modifier = Modifier.size(topIconGlyphSize)
                    )
                }
                val activeCount = state.alertsForSymbol.count { it.active }
                if (activeCount > 0) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 1.dp, end = 1.dp)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(YcAmber)
                    ) {
                        Text(activeCount.toString(), color = onAmberColor, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            IconButton(
                onClick = { showSettings = true },
                modifier = Modifier
                    .size(topSettingsBtnSize)
                    .clip(RoundedCornerShape(8.dp))
                    .background(YcCard)
                    .testTag("chart_settings_top_button")
            ) {
                Icon(Icons.Default.Tune, contentDescription = "Chart settings & customization", tint = YcAccent, modifier = Modifier.size(topIconGlyphSize + 1.dp))
            }

            // Fullscreen / Landscape toggle button
            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier.size(topIconBtnSize).testTag("chart_fullscreen_button")
            ) {
                Icon(
                    imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                    contentDescription = if (isFullscreen) "Exit full screen" else "Full screen landscape",
                    tint = if (isFullscreen) YcAccent else YcMuted,
                    modifier = Modifier.size(topIconGlyphSize + 1.dp)
                )
            }
        }

        // 2. OHLCV Crosshair / Latest Bar Readout + Pinned Candle Countdown
        state.inspectedCandle?.let { c ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(YcBg)
                    .padding(end = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = if (isLandscape) 1.dp else 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val col = if (c.c >= c.o) bullColor else bearColor
                    Text(
                        text = candleTimeFmt.format(Date(c.t)),
                        color = YcMuted,
                        fontFamily = JetBrainsMono,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.testTag("ohlcv_candle_time")
                    )
                    OhlcTag("O", formatPrimaryValue(c.o), col)
                    OhlcTag("H", formatPrimaryValue(c.h), col)
                    OhlcTag("L", formatPrimaryValue(c.l), col)
                    OhlcTag("C", formatPrimaryValue(c.c), col)
                    OhlcTag("V", ExchangeCatalogData.formatCompactVolume(c.v), YcMuted)

                    if (state.chartType == ChartType.HEIKIN_ASHI) {
                        BadgeTag("HA", YcAccent)
                    }
                    if (state.settings.magnetMode) {
                        BadgeTag("MAG", YcAmber, onClick = { viewModel.toggleMagnetMode() })
                    }
                    if (state.settings.stayInDrawingMode) {
                        BadgeTag("CONT", YcAccent, onClick = { viewModel.toggleStayInDrawingMode() })
                    }
                    if (state.settings.drawingsLocked) {
                        BadgeTag("LOCK", YcAmber, onClick = { viewModel.toggleDrawingsLocked() })
                    }
                }

                if (state.settings.showCountdown && !state.replay.active && lastCandle != null) {
                    val timerColor = if (lastCandle.c >= lastCandle.o) bullColor else bearColor
                    CandleCountdownPill(
                        lastCandleTimeMs = lastCandle.t,
                        timeframeMs = state.timeframe.ms,
                        timerColor = timerColor
                    )
                }
            }
        }

        // 3. Active Drawing Tool Banner
        if (state.activeTool != DrawingTool.CROSSHAIR && state.activeTool != DrawingTool.DOT_CURSOR) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(YcAccent.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = if (isLandscape) 2.dp else 5.dp)
            ) {
                Text(
                    text = when {
                        state.settings.drawingsLocked ->
                            "Drawings are locked"
                        state.activeTool.isFreehand ->
                            "Freehand ${state.activeTool.label}: drag across chart to draw"
                        state.settings.stayInDrawingMode ->
                            "${state.activeTool.label} (Continuous): ${state.activeTool.hint}"
                        else ->
                            "${state.activeTool.label}: ${state.activeTool.hint}"
                    },
                    color = YcInk,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isLandscape) {
                    if (state.settings.drawingsLocked) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { viewModel.toggleDrawingsLocked() }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("Unlock", color = YcAmber, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { viewModel.setDrawingTool(DrawingTool.CROSSHAIR) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text("Done", color = YcAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                } else {
                    if (state.settings.drawingsLocked) {
                        TextButton(onClick = { viewModel.toggleDrawingsLocked() }) {
                            Text("Unlock", color = YcAmber, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                    TextButton(onClick = { viewModel.setDrawingTool(DrawingTool.CROSSHAIR) }) {
                        Text("Done", color = YcAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }

        // 4. Main Workspace: Landscape-only Left Tools Rail + Multi-Pane Charts + Simplified Tools Drawer
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val workspaceLandscape = maxWidth > maxHeight
            Row(modifier = Modifier.fillMaxSize()) {
                if (workspaceLandscape && state.settings.showLeftRail) {
                    TradingViewLeftRail(
                        activeTool = state.activeTool,
                        selectedCategory = toolsDrawerCategory,
                        drawerOpen = toolsDrawerOpen,
                        magnetMode = state.settings.magnetMode,
                        stayInDrawingMode = state.settings.stayInDrawingMode,
                        drawingsLocked = state.settings.drawingsLocked,
                        drawingsHidden = state.settings.drawingsHidden,
                        drawingColorHex = state.settings.drawingColorHex,
                        drawingCount = state.drawings.size,
                        onSelectCategoryOrToggleDrawer = { cat ->
                            if (toolsDrawerOpen && toolsDrawerCategory == cat) {
                                toolsDrawerOpen = false
                            } else {
                                toolsDrawerCategory = cat
                                toolsDrawerOpen = true
                            }
                        },
                        onSelectTool = { tool ->
                            viewModel.setDrawingTool(tool)
                            toolsDrawerOpen = false
                        },
                        onOpenToolsDrawer = {
                            toolsDrawerCategory = null
                            toolsDrawerOpen = true
                        },
                        onToggleMagnet = { viewModel.toggleMagnetMode() },
                        onToggleStayInDrawing = { viewModel.toggleStayInDrawingMode() },
                        onToggleLock = { viewModel.toggleDrawingsLocked() },
                        onToggleHide = { viewModel.toggleDrawingsHidden() },
                        onClearAll = { viewModel.clearDrawings() }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clipToBounds()
                        .drawWithContent {
                            chartGraphicsLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(chartGraphicsLayer)
                        }
                        .onGloballyPositioned { coords ->
                            chartCaptureBounds = coords.boundsInRoot()
                        }
                ) {
                    MultiPaneChartGrid(
                        state = state,
                        onFocusPane = { viewModel.setActivePane(it) },
                        onPickPaneSymbol = { pickerTargetPaneIndex = it },
                        onCrosshairBarChanged = { viewModel.setHoveredBarIndex(it) },
                        onAlertCreateAtPrice = { p ->
                            alertDialogPrice = p
                            editingAlert = null
                            showCreateAlertDialog = true
                        },
                        onAlertEdit = { al ->
                            editingAlert = al
                            showCreateAlertDialog = true
                        },
                        onAlertMove = { al, newPrice ->
                            viewModel.moveAlertPrice(al, newPrice)
                        },
                        onDrawingAdd = { tool, pts, paneIdx ->
                            viewModel.addDrawing(tool, pts, paneIdx)
                        },
                        onDrawingUpdate = { viewModel.updateDrawing(it) },
                        onDrawingDelete = { viewModel.deleteDrawing(it) },
                        onToggleAutoScale = { viewModel.toggleAutoScale() },
                        onToggleLogScale = { viewModel.toggleLogScale() },
                        onToggleDrawingsLocked = { viewModel.toggleDrawingsLocked() },
                        onOpenDrawingSettings = { drw ->
                            editingDrawingId = drw.id
                            showDrawingPrefsPopup = false
                            customizingPaneIndicatorId = null
                        },
                        onIndicatorClick = { editingIndicatorId = it.id },
                        onPaneCustomizeClick = { ind ->
                            customizingPaneIndicatorId = ind.id
                            showDrawingPrefsPopup = false
                            editingDrawingId = null
                        },
                        onIndicatorUpdate = { viewModel.updateIndicator(it) },
                        onLoadMoreHistory = { paneIdx -> viewModel.loadOlderHistory(paneIdx) },
                        onReplayPreviewBarChanged = { viewModel.updateReplayPreviewBar(it) },
                        savedViewports = savedViewports,
                        onViewportChanged = { key, vp -> viewModel.saveChartViewport(key, vp) }
                    )

                    if (!state.loadingCandles && state.visibleCandles.isEmpty() && state.isUnavailable) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp)
                                .testTag("chart_data_unavailable_overlay")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(YcSurface.copy(alpha = 0.96f))
                                    .border(1.dp, YcLine, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 20.dp, vertical = 16.dp)
                            ) {
                                Text(
                                    text = "${inst.symbol} Data Unavailable",
                                    color = YcInk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = state.statusNote
                                        ?: "Genuine historical data for ${inst.symbol} could not be retrieved. No synthetic candles are shown.",
                                    color = YcMuted,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                                TextButton(
                                    onClick = { viewModel.reloadChart() },
                                    modifier = Modifier.testTag("chart_data_unavailable_retry")
                                ) {
                                    Text(
                                        text = "Retry",
                                        color = YcAccent,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
                                    )
                                }
                            }
                        }
                    }

                    TradingViewToolsDrawer(
                        visible = toolsDrawerOpen,
                        activeCategory = toolsDrawerCategory,
                        activeTool = state.activeTool,
                        favoriteTools = state.favoriteTools,
                        drawingColorHex = state.settings.drawingColorHex,
                        stayInDrawingMode = state.settings.stayInDrawingMode,
                        magnetMode = state.settings.magnetMode,
                        drawingsLocked = state.settings.drawingsLocked,
                        drawingsHidden = state.settings.drawingsHidden,
                        drawingCount = state.drawings.size,
                        onSelectTool = { viewModel.setDrawingTool(it) },
                        onToggleFavorite = { viewModel.toggleFavoriteTool(it) },
                        onSelectColor = { viewModel.setDrawingColor(it) },
                        onToggleStayInDrawing = { viewModel.toggleStayInDrawingMode() },
                        onToggleMagnet = { viewModel.toggleMagnetMode() },
                        onToggleLock = { viewModel.toggleDrawingsLocked() },
                        onToggleHide = { viewModel.toggleDrawingsHidden() },
                        onClearAll = { viewModel.clearDrawings() },
                        onOpenToolSettings = {
                            toolsDrawerOpen = false
                            showDrawingPrefsPopup = true
                        },
                        onDismiss = { toolsDrawerOpen = false }
                    )

                    val paneOscillators = state.indicators.filter { !it.isOverlay && it.visible }
                    val paneTargetInd = customizingPaneIndicatorId?.let { pid ->
                        paneOscillators.firstOrNull { it.id == pid }
                    }
                    val editingDrawing = editingDrawingId?.let { targetId ->
                        state.drawings.firstOrNull { it.id == targetId }
                    }
                    if (paneTargetInd != null) {
                        PaneCustomizationPopup(
                            paneIndicators = paneOscillators,
                            selectedConfig = paneTargetInd,
                            onSelectPane = { customizingPaneIndicatorId = it.id },
                            onUpdateIndicator = { viewModel.updateIndicator(it) },
                            onMovePane = { id, dir -> viewModel.moveIndicatorPane(id, dir) },
                            onResetPane = { viewModel.resetIndicatorPane(it) },
                            onOpenIndicatorSettings = { ind ->
                                customizingPaneIndicatorId = null
                                editingIndicatorId = ind.id
                            },
                            onDismiss = { customizingPaneIndicatorId = null }
                        )
                    } else if (editingDrawing != null) {
                        DrawingToolSettingsPopup(
                            drawing = editingDrawing,
                            decimals = dec,
                            onUpdate = { viewModel.updateDrawing(it) },
                            onDelete = { id ->
                                viewModel.deleteDrawing(id)
                                editingDrawingId = null
                            },
                            onSaveDefault = { viewModel.saveDrawingAsDefault(it) },
                            onDismiss = { editingDrawingId = null }
                        )
                    } else if (showDrawingPrefsPopup) {
                        DrawingPreferencesPopup(
                            settings = state.settings,
                            drawings = state.drawings,
                            onSelectColor = { viewModel.setDrawingColor(it) },
                            onToggleMagnet = { viewModel.toggleMagnetMode() },
                            onToggleStayInDrawing = { viewModel.toggleStayInDrawingMode() },
                            onToggleLockAll = { viewModel.toggleDrawingsLocked() },
                            onToggleHideAll = { viewModel.toggleDrawingsHidden() },
                            onSelectDrawingForEdit = { drw ->
                                showDrawingPrefsPopup = false
                                editingDrawingId = drw.id
                            },
                            onDeleteDrawing = { viewModel.deleteDrawing(it) },
                            onClearAll = { viewModel.clearDrawings() },
                            onDismiss = { showDrawingPrefsPopup = false }
                        )
                    }

                // Floating Bar Replay Line Selection Bar
                if (state.replay.selecting && !state.replay.active) {
                    val selIdx = state.replay.previewBarIndex.coerceIn(0, (state.candles.size - 1).coerceAtLeast(0))
                    val selDate = state.candles.getOrNull(selIdx)?.let { candleTimeFmt.format(Date(it.t)) } ?: "—"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(YcCardElevated.copy(alpha = 0.96f))
                            .border(1.dp, YcAmber.copy(alpha = 0.75f), RoundedCornerShape(999.dp))
                            .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                            .testTag("replay_line_selection_bar")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FastForward,
                            contentDescription = "Select replay line",
                            tint = YcAmberSoft,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = selDate,
                            color = YcInk,
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(YcAccent)
                                .clickable { viewModel.confirmReplaySelection() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("replay_line_confirm")
                        ) {
                            Text(
                                text = "Start",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                        TextButton(
                            onClick = {
                                viewModel.cancelReplaySelection()
                                showReplay = true
                            },
                            modifier = Modifier.testTag("replay_open_slider")
                        ) {
                            Text("Slider", color = YcMuted, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                        }
                        IconButton(
                            onClick = { viewModel.cancelReplaySelection() },
                            modifier = Modifier.size(32.dp).testTag("replay_line_cancel")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel replay selection", tint = YcNeg, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Floating Pine Script Live Preview Pill (non-blocking so chart stays interactive)
                state.pinePreview?.takeIf { it.lastResult?.isSuccess == true }?.let { prev ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp, start = 12.dp, end = 12.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(YcCardElevated.copy(alpha = 0.94f))
                            .border(1.dp, YcAccent.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                            .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                            .testTag("pine_preview_banner")
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, tint = YcAccent, modifier = Modifier.size(15.dp))
                        Text(
                            text = "Preview: ${prev.name}",
                            color = YcInk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        TextButton(
                            onClick = {
                                pineEditorScriptId = prev.scriptId
                                showPineEditor = true
                            },
                            modifier = Modifier.testTag("pine_preview_edit")
                        ) {
                            Text("Edit", color = YcAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        TextButton(
                            onClick = {
                                viewModel.savePineScript(prev.scriptId, prev.name, prev.code) { saved ->
                                    viewModel.addCustomScriptIndicator(saved)
                                    viewModel.clearPinePreview()
                                }
                            },
                            modifier = Modifier.testTag("pine_preview_save")
                        ) {
                            Text("Save", color = YcPos, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        IconButton(
                            onClick = { viewModel.clearPinePreview() },
                            modifier = Modifier.size(32.dp).testTag("pine_preview_close")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close script preview", tint = YcMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Floating Bar Replay Control Bar
                if (state.replay.active) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(YcCardElevated.copy(alpha = 0.96f))
                            .border(1.dp, YcAmber.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        IconButton(onClick = { viewModel.toggleReplayPlay() }, modifier = Modifier.size(36.dp).testTag("replay_play_pause")) {
                            Icon(
                                imageVector = if (state.replay.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play or pause replay",
                                tint = YcAmberSoft
                            )
                        }
                        IconButton(onClick = { viewModel.stepReplay() }, modifier = Modifier.size(36.dp).testTag("replay_step")) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Step forward", tint = YcInk)
                        }
                        Text(
                            text = "${state.replay.visibleCount}/${state.replay.totalCount}",
                            color = YcMuted,
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp
                        )
                        TextButton(onClick = {
                            val nextSpeed = when (state.replay.speed) {
                                1f -> 2f
                                2f -> 5f
                                5f -> 10f
                                else -> 1f
                            }
                            viewModel.setReplaySpeed(nextSpeed)
                        }) {
                            Text("${state.replay.speed.toInt()}×", color = YcAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        IconButton(onClick = { viewModel.exitReplay() }, modifier = Modifier.size(36.dp).testTag("replay_exit")) {
                            Icon(Icons.Default.Close, contentDescription = "Exit replay", tint = YcNeg)
                        }
                    }
                }
            }
        }
    }

        // 5. Bottom TradingView Timeframe Strip + Quick Actions
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(YcSurface)
                .border(0.5.dp, YcLine)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Timeframe pills always strictly sorted in ascending chronological order
            val stripTimeframes = remember(state.pinnedTimeframes, state.timeframe) {
                buildList {
                    addAll(state.pinnedTimeframes)
                    if (none { it.id.equals(state.timeframe.id, ignoreCase = true) }) {
                        add(state.timeframe)
                    }
                }
                    .distinctBy { it.id.lowercase() }
                    .sortedWith(compareBy({ it.ms }, { it.id }))
            }
            val pinnedIds = remember(state.pinnedTimeframes) {
                state.pinnedTimeframes.map { it.id.lowercase() }.toSet()
            }
            stripTimeframes.forEach { tfSpec ->
                val isSelected = tfSpec.id.equals(state.timeframe.id, ignoreCase = true)
                val isPinned = tfSpec.id.lowercase() in pinnedIds
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelected) YcAccent.copy(alpha = 0.24f) else Color.Transparent)
                        .border(1.dp, if (isSelected) YcAccent else Color.Transparent, RoundedCornerShape(6.dp))
                        .clickable {
                            if (isPinned) viewModel.setTimeframe(tfSpec) else showTimeframeSheet = true
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag(if (isPinned) "quick_tf_${tfSpec.id}" else "active_unpinned_tf")
                ) {
                    Text(
                        text = tfSpec.label,
                        color = if (isSelected) YcInk else YcMuted,
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }

            ToolbarPillButton(
                label = "Custom",
                icon = Icons.Default.Add,
                active = false,
                onClick = { showTimeframeSheet = true },
                testTag = "toolbar_timeframe"
            )

            Box {
                ToolbarPillButton(
                    label = state.chartType.label,
                    icon = Icons.Default.CandlestickChart,
                    active = false,
                    onClick = { showChartTypeMenu = true },
                    testTag = "toolbar_chart_type"
                )
                DropdownMenu(
                    expanded = showChartTypeMenu,
                    onDismissRequest = { showChartTypeMenu = false },
                    containerColor = YcCardElevated
                ) {
                    ChartType.entries.forEach { ct ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    ct.label,
                                    color = if (ct == state.chartType) YcAccent else YcInk,
                                    fontWeight = if (ct == state.chartType) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                viewModel.setChartType(ct)
                                showChartTypeMenu = false
                            }
                        )
                    }
                }
            }

            ToolbarPillButton(
                label = "fx (${state.indicators.size})",
                icon = Icons.Default.Functions,
                active = state.indicators.isNotEmpty(),
                onClick = { showIndicators = true },
                testTag = "toolbar_indicators"
            )
            ToolbarPillButton(
                label = "Pine",
                icon = Icons.Default.Code,
                active = showPineEditor || state.pinePreview != null,
                onClick = {
                    pineEditorScriptId = state.pinePreview?.scriptId
                    showPineEditor = true
                },
                testTag = "toolbar_pine_editor"
            )
            val isCursorMode = state.activeTool == DrawingTool.CROSSHAIR || state.activeTool == DrawingTool.DOT_CURSOR
            ToolbarPillButton(
                label = if (isCursorMode) "Tools" else state.activeTool.label,
                icon = Icons.Default.Brush,
                active = toolsDrawerOpen || !isCursorMode,
                onClick = {
                    toolsDrawerCategory = null
                    toolsDrawerOpen = !toolsDrawerOpen
                },
                testTag = "toolbar_draw"
            )
            ToolbarPillButton(
                label = "Replay",
                icon = Icons.Default.FastForward,
                active = state.replay.active || state.replay.selecting,
                onClick = {
                    when {
                        state.replay.selecting -> viewModel.cancelReplaySelection()
                        state.replay.active -> showReplay = true
                        else -> viewModel.beginReplayLineSelection()
                    }
                },
                testTag = "toolbar_replay"
            )
            ToolbarPillButton(
                label = "Settings",
                icon = Icons.Default.Tune,
                active = showSettings,
                onClick = { showSettings = true },
                testTag = "toolbar_settings"
            )
        }
        }
    }

    // Instrument Picker Modal for active or tapped pane
    pickerTargetPaneIndex?.let { paneIdx ->
        InstrumentPickerSheet(
            title = if (state.panes.size > 1) "Select instrument · Pane ${paneIdx + 1}" else "Select instrument",
            feeds = feeds,
            allInstruments = allInstruments,
            isPickerModeForWatchlist = false,
            memberKeys = emptySet(),
            onRequestFeeds = { viewModel.requestFeeds(it) },
            onSelectOrToggle = { selected ->
                viewModel.selectInstrument(selected, paneIndex = paneIdx)
                pickerTargetPaneIndex = null
            },
            onDismiss = { pickerTargetPaneIndex = null }
        )
    }

    if (showTimeframeSheet) {
        TimeframePickerSheet(
            activeTimeframe = state.timeframe,
            customTimeframes = state.customTimeframes,
            pinnedTimeframes = state.pinnedTimeframes,
            onSelectTimeframe = { viewModel.setTimeframe(it) },
            onAddCustomTimeframe = { valNum, unit -> viewModel.addCustomTimeframe(valNum, unit) },
            onRemoveCustomTimeframe = { viewModel.removeCustomTimeframe(it) },
            onTogglePin = { viewModel.togglePinTimeframe(it) },
            onDismiss = { showTimeframeSheet = false }
        )
    }

    if (showLayoutSheet) {
        LayoutOptionsSheet(
            settings = state.settings,
            panes = state.panes,
            activePaneIndex = state.activePaneIndex,
            onSelectPreset = { viewModel.setLayoutPreset(it) },
            onUpdateSettings = { viewModel.updateSettings(it) },
            onSelectPaneSymbol = { paneIdx -> pickerTargetPaneIndex = paneIdx },
            onDismiss = { showLayoutSheet = false }
        )
    }

    if (showIndicators) {
        IndicatorsSheet(
            activeIndicators = state.indicators,
            savedScripts = state.savedScripts,
            onAddIndicator = { viewModel.addIndicator(it) },
            onAddCustomScript = { script ->
                viewModel.addCustomScriptIndicator(script)
                showIndicators = false
            },
            onOpenPineEditor = { scriptId ->
                showIndicators = false
                pineEditorScriptId = scriptId
                showPineEditor = true
            },
            onToggleVisibility = { viewModel.toggleIndicatorVisibility(it) },
            onUpdateIndicator = { viewModel.updateIndicator(it) },
            onSaveIndicatorDefault = { viewModel.saveIndicatorAsDefault(it) },
            onRemoveIndicator = { viewModel.removeIndicator(it) },
            onDismiss = { showIndicators = false }
        )
    }

    val editingIndicator = editingIndicatorId?.let { id ->
        state.indicators.firstOrNull { it.id == id }
    }
    editingIndicator?.let { ind ->
        IndicatorSettingsDialog(
            config = ind,
            onSave = { updated ->
                viewModel.updateIndicator(updated)
                editingIndicatorId = null
            },
            onRemove = {
                viewModel.removeIndicator(ind.id)
                editingIndicatorId = null
            },
            onSaveAsDefault = { viewModel.saveIndicatorAsDefault(it) },
            onEditCustomScript = if (ind.type == com.example.model.IndicatorType.CUSTOM_SCRIPT) {
                {
                    pineEditorScriptId = ind.customScriptId
                    editingIndicatorId = null
                    showPineEditor = true
                }
            } else null,
            onOpenPaneSettings = if (!ind.isOverlay) {
                {
                    editingIndicatorId = null
                    customizingPaneIndicatorId = ind.id
                    showDrawingPrefsPopup = false
                    editingDrawingId = null
                }
            } else null,
            onDismiss = { editingIndicatorId = null }
        )
    }

    if (showPineEditor) {
        PineEditorDialog(
            savedScripts = state.savedScripts,
            draft = state.pineDraft,
            initialScriptId = pineEditorScriptId,
            lastPreviewResult = state.pinePreview?.lastResult,
            isSignedIn = isSignedIn,
            onDismiss = { showPineEditor = false },
            onPreview = { code, name, scriptId, minimizeEditor ->
                val result = viewModel.previewPineScript(code, name, scriptId)
                if (minimizeEditor && result.isSuccess) {
                    showPineEditor = false
                }
            },
            onSave = { scriptId, name, code, onSaved ->
                viewModel.savePineScript(scriptId, name, code, onSaved)
            },
            onAutoSaveDraft = { scriptId, name, code ->
                viewModel.autoSavePineDraft(scriptId, name, code)
            },
            onDuplicate = { viewModel.duplicatePineScript(it) },
            onRename = { id, newName -> viewModel.renamePineScript(id, newName) },
            onDelete = { id -> viewModel.deletePineScript(id) },
            onAddToChart = { record ->
                viewModel.addCustomScriptIndicator(record)
                showPineEditor = false
            }
        )
    }

    if (showReplay) {
        BarReplaySheet(
            symbolLabel = inst.symbol,
            candles = state.candles,
            replay = state.replay,
            onStartReplay = { viewModel.startReplay(it) },
            onExitReplay = { viewModel.exitReplay() },
            onSelectByLine = { viewModel.beginReplayLineSelection() },
            onDismiss = { showReplay = false }
        )
    }

    if (showSettings) {
        ChartSettingsSheet(
            settings = state.settings,
            chartType = state.chartType,
            activeIndicators = state.indicators,
            onUpdateSettings = { viewModel.updateSettings(it) },
            onSelectChartType = { viewModel.setChartType(it) },
            onOpenDrawingPreferences = {
                showSettings = false
                customizingPaneIndicatorId = null
                showDrawingPrefsPopup = true
            },
            onOpenPanePreferences = {
                showSettings = false
                val firstOsc = state.indicators.firstOrNull { !it.isOverlay && it.visible }
                if (firstOsc != null) {
                    customizingPaneIndicatorId = firstOsc.id
                    showDrawingPrefsPopup = false
                    editingDrawingId = null
                }
            },
            onDismiss = { showSettings = false }
        )
    }

    capturedBitmap?.let { bmp ->
        SnapshotPreviewDialog(
            bitmap = bmp,
            symbolLabel = inst.symbol,
            timeframeLabel = state.timeframe.label,
            onSave = { ChartCaptureHelper.saveSnapshotToGallery(context, bmp, inst.symbol) },
            onShare = { ChartCaptureHelper.shareSnapshot(context, bmp, inst.symbol) },
            onDismiss = { capturedBitmap = null }
        )
    }

    if (showAlertsPanel) {
        AlertsManagerSheet(
            symbolLabel = inst.symbol,
            lastPrice = livePrice,
            decimals = dec,
            alerts = state.allAlerts,
            history = state.alertHistory,
            onCreateNew = {
                showAlertsPanel = false
                alertDialogPrice = livePrice
                editingAlert = null
                showCreateAlertDialog = true
            },
            onEditAlert = { al ->
                showAlertsPanel = false
                editingAlert = al
                showCreateAlertDialog = true
            },
            onToggleActive = { viewModel.toggleAlertActive(it) },
            onDeleteAlert = { viewModel.deleteAlert(it) },
            onClearHistory = { viewModel.clearAlertHistory() },
            onDismiss = { showAlertsPanel = false }
        )
    }

    if (showCreateAlertDialog) {
        PriceAlertDialog(
            symbolLabel = inst.symbol,
            lastPrice = livePrice,
            decimals = dec,
            initialPrice = alertDialogPrice,
            editingAlert = editingAlert,
            onSave = { cond, price, mode, msg ->
                val ed = editingAlert
                if (ed != null) {
                    viewModel.updateAlert(
                        ed.copy(
                            condition = cond,
                            price = price,
                            triggerMode = mode,
                            message = msg,
                            lastEvaluatedPrice = null
                        )
                    )
                } else {
                    viewModel.createAlert(cond, price, mode, msg)
                }
                showCreateAlertDialog = false
                editingAlert = null
            },
            onDelete = { id ->
                viewModel.deleteAlert(id)
                showCreateAlertDialog = false
                editingAlert = null
            },
            onDismiss = {
                showCreateAlertDialog = false
                editingAlert = null
            }
        )
    }
}

@Composable
private fun MultiPaneChartGrid(
    state: ChartsUiState,
    onFocusPane: (Int) -> Unit,
    onPickPaneSymbol: (Int) -> Unit,
    onCrosshairBarChanged: (Int?) -> Unit,
    onAlertCreateAtPrice: (Double) -> Unit,
    onAlertEdit: (PriceAlert) -> Unit,
    onAlertMove: (PriceAlert, Double) -> Unit,
    onDrawingAdd: (DrawingTool, List<com.example.model.ChartPoint>, Int) -> Unit,
    onDrawingUpdate: (com.example.model.ChartDrawing) -> Unit,
    onDrawingDelete: (String) -> Unit,
    onToggleAutoScale: () -> Unit,
    onToggleLogScale: () -> Unit,
    onToggleDrawingsLocked: () -> Unit,
    onOpenDrawingSettings: (com.example.model.ChartDrawing) -> Unit,
    onIndicatorClick: (IndicatorConfig) -> Unit,
    onPaneCustomizeClick: (IndicatorConfig) -> Unit,
    onIndicatorUpdate: (IndicatorConfig) -> Unit,
    onLoadMoreHistory: (Int) -> Unit,
    onReplayPreviewBarChanged: (Int) -> Unit,
    savedViewports: Map<String, com.example.data.local.SavedChartViewport>,
    onViewportChanged: (String, com.example.data.local.SavedChartViewport) -> Unit
) {
    val panes = state.panes
    val preset = state.settings.layoutPreset

    @Composable
    fun PaneSlot(paneIdx: Int, modifier: Modifier) {
        val pane = panes.getOrNull(paneIdx) ?: return
        val isActive = paneIdx == state.activePaneIndex
        val multiPane = panes.size > 1
        val paneIsDom = pane.instrument.product == ProductType.DOMINANCE
        val paneIsMcap = pane.instrument.product == ProductType.MARKET_CAP
        val paneNoPlaceholder = paneIsDom || paneIsMcap || pane.instrument.source == com.example.model.ExchangeId.CME
        val paneSuffix = if (paneIsDom) "%" else ""
        val panePrice = if (paneNoPlaceholder) {
            pane.visibleCandles.lastOrNull()?.c ?: pane.instrument.price
        } else {
            pane.visibleCandles.lastOrNull()?.c ?: pane.instrument.price ?: pane.instrument.refPrice
        }
        val dec = when {
            paneIsDom -> 2
            paneIsMcap -> 0
            else -> maxOf(
                pane.instrument.decimals ?: 2,
                ExchangeCatalogData.inferDecimals(panePrice)
            ).coerceIn(2, 8)
        }

        Column(
            modifier = modifier
                .then(
                    if (multiPane) {
                        Modifier.border(
                            width = if (isActive) 1.5.dp else 0.5.dp,
                            color = if (isActive) YcAccent else YcLine
                        )
                    } else Modifier
                )
        ) {
            if (multiPane) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isActive) YcCardElevated else YcSurface)
                        .clickable { onFocusPane(paneIdx) }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${pane.instrument.symbol} · ${pane.timeframe.label}",
                        color = if (isActive) YcInk else YcMuted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onPickPaneSymbol(paneIdx) }
                            .padding(end = 4.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    val pVal = if (paneNoPlaceholder) {
                        pane.visibleCandles.lastOrNull()?.c ?: pane.instrument.price
                    } else {
                        pane.visibleCandles.lastOrNull()?.c ?: pane.instrument.price ?: pane.instrument.refPrice
                    }
                    Text(
                        text = if (paneIsMcap) {
                            ExchangeCatalogData.formatCompactUsd(pVal)
                        } else {
                            ExchangeCatalogData.formatPriceWithSuffix(pVal, dec, paneSuffix)
                        },
                        color = YcInk,
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp
                    )
                }
            }

            ChartCanvas(
                candles = pane.visibleCandles,
                timeframe = pane.timeframe,
                chartType = state.chartType,
                settings = state.settings,
                decimals = dec,
                overlays = pane.overlays,
                oscillators = pane.oscillators,
                alerts = pane.alerts,
                drawings = pane.drawings,
                activeTool = if (isActive) state.activeTool else DrawingTool.CROSSHAIR,
                replayMode = isActive && state.replay.active,
                replaySelecting = isActive && state.replay.selecting && !state.replay.active,
                replayPreviewBarIndex = if (isActive && state.replay.selecting) state.replay.previewBarIndex else null,
                onReplayPreviewBarChanged = { if (isActive) onReplayPreviewBarChanged(it) },
                onCrosshairBarChanged = { if (isActive) onCrosshairBarChanged(it) },
                onAlertCreateAtPrice = { if (isActive) onAlertCreateAtPrice(it) },
                onAlertEdit = { if (isActive) onAlertEdit(it) },
                onAlertMove = { al, np -> if (isActive) onAlertMove(al, np) },
                onDrawingAdd = { tool, pts ->
                    onFocusPane(paneIdx)
                    onDrawingAdd(tool, pts, paneIdx)
                },
                onDrawingUpdate = onDrawingUpdate,
                onDrawingDelete = onDrawingDelete,
                onToggleAutoScale = if (!multiPane) onToggleAutoScale else null,
                onToggleLogScale = if (!multiPane) onToggleLogScale else null,
                onToggleDrawingsLocked = onToggleDrawingsLocked,
                onOpenDrawingSettings = onOpenDrawingSettings,
                onIndicatorClick = { ind ->
                    onFocusPane(paneIdx)
                    onIndicatorClick(ind)
                },
                onPaneCustomizeClick = { ind ->
                    onFocusPane(paneIdx)
                    onPaneCustomizeClick(ind)
                },
                onIndicatorUpdate = { ind -> if (isActive) onIndicatorUpdate(ind) },
                chartKey = "${pane.instrument.key}:${pane.timeframe.id}",
                initialViewport = savedViewports["${pane.instrument.key}:${pane.timeframe.id}"],
                onViewportChanged = { vp ->
                    onViewportChanged("${pane.instrument.key}:${pane.timeframe.id}", vp)
                },
                loadingMoreHistory = pane.loadingMore,
                hasMoreHistory = pane.hasMoreHistory,
                onLoadMoreHistory = { onLoadMoreHistory(paneIdx) },
                compactMode = multiPane,
                valueSuffix = paneSuffix,
                compactUsd = paneIsMcap,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }

    when (preset) {
        LayoutPreset.SINGLE -> {
            PaneSlot(0, Modifier.fillMaxSize())
        }
        LayoutPreset.SPLIT_2_H -> {
            Row(Modifier.fillMaxSize()) {
                PaneSlot(0, Modifier.weight(1f).fillMaxHeight())
                PaneSlot(1, Modifier.weight(1f).fillMaxHeight())
            }
        }
        LayoutPreset.SPLIT_2_V -> {
            Column(Modifier.fillMaxSize()) {
                PaneSlot(0, Modifier.weight(1f).fillMaxWidth())
                PaneSlot(1, Modifier.weight(1f).fillMaxWidth())
            }
        }
        LayoutPreset.SPLIT_3_TOP -> {
            Column(Modifier.fillMaxSize()) {
                PaneSlot(0, Modifier.weight(1f).fillMaxWidth())
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    PaneSlot(1, Modifier.weight(1f).fillMaxHeight())
                    PaneSlot(2, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
        LayoutPreset.GRID_4 -> {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    PaneSlot(0, Modifier.weight(1f).fillMaxHeight())
                    PaneSlot(1, Modifier.weight(1f).fillMaxHeight())
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    PaneSlot(2, Modifier.weight(1f).fillMaxHeight())
                    PaneSlot(3, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun CandleCountdownPill(
    lastCandleTimeMs: Long,
    timeframeMs: Long,
    timerColor: Color
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lastCandleTimeMs, timeframeMs) {
        nowMs = System.currentTimeMillis()
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val remText = formatCandleCountdown(lastCandleTimeMs, timeframeMs, nowMs)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .padding(start = 4.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(timerColor.copy(alpha = 0.14f))
            .border(0.6.dp, timerColor.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
            .testTag("ohlcv_candle_countdown")
    ) {
        Icon(
            Icons.Default.Schedule,
            contentDescription = "Candle close countdown",
            tint = timerColor,
            modifier = Modifier.size(10.dp)
        )
        Text(
            text = remText,
            color = timerColor,
            fontFamily = JetBrainsMono,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun OhlcTag(prefix: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$prefix", color = YcMuted, fontSize = 9.5.sp)
        Text(value, color = color, fontFamily = JetBrainsMono, fontSize = 9.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun BadgeTag(text: String, color: Color, onClick: (() -> Unit)? = null) {
    Text(
        text = text,
        color = color,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.16f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    )
}

@Composable
private fun ToolbarPillButton(
    label: String,
    icon: ImageVector?,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) YcAccent.copy(alpha = 0.22f) else YcCard)
            .border(1.dp, if (active) YcAccent else YcLine, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (active) YcAccent else YcMuted, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, color = if (active) YcInk else YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}
