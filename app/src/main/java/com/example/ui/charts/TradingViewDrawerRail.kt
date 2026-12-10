package com.example.ui.charts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DrawingCategory
import com.example.model.DrawingTool
import com.example.ui.theme.LocalYcColors
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcAmber
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YcSurface

private val DRAWING_COLOR_SWATCHES = listOf(
    0xFF2962FFL,
    0xFF26C6DAL,
    0xFF089981L,
    0xFFF23645L,
    0xFFF5A524L,
    0xFFAB47BCL,
    0xFFEC407AL,
    0xFF64748BL
)

private val POPULAR_TOOLS = listOf(
    DrawingTool.TRENDLINE,
    DrawingTool.RAY,
    DrawingTool.HLINE,
    DrawingTool.VLINE,
    DrawingTool.PARALLEL,
    DrawingTool.FIB_RET,
    DrawingTool.LONG_POS,
    DrawingTool.SHORT_POS,
    DrawingTool.PRICE_RANGE,
    DrawingTool.RECTANGLE,
    DrawingTool.BRUSH,
    DrawingTool.CALLOUT
)

private enum class SimpleToolTab(val label: String, val category: DrawingCategory?) {
    POPULAR("Popular", null),
    LINES("Lines", DrawingCategory.TREND),
    CHANNELS("Channels", DrawingCategory.CHANNELS),
    FIB("Fib", DrawingCategory.FIB),
    POSITIONS("Positions", DrawingCategory.PROJECTION),
    SHAPES("Shapes", DrawingCategory.SHAPES),
    ALL("All", null);

    companion object {
        fun fromCategory(category: DrawingCategory?): SimpleToolTab = when (category) {
            null -> POPULAR
            DrawingCategory.TREND -> LINES
            DrawingCategory.CHANNELS -> CHANNELS
            DrawingCategory.FIB -> FIB
            DrawingCategory.PROJECTION -> POSITIONS
            DrawingCategory.SHAPES -> SHAPES
            DrawingCategory.CURSOR,
            DrawingCategory.PATTERNS,
            DrawingCategory.ANNOTATION -> ALL
        }
    }
}

private fun representativeToolForCategory(category: DrawingCategory): DrawingTool = when (category) {
    DrawingCategory.CURSOR -> DrawingTool.CROSSHAIR
    DrawingCategory.TREND -> DrawingTool.TRENDLINE
    DrawingCategory.CHANNELS -> DrawingTool.PARALLEL
    DrawingCategory.FIB -> DrawingTool.FIB_RET
    DrawingCategory.PATTERNS -> DrawingTool.XABCD
    DrawingCategory.PROJECTION -> DrawingTool.LONG_POS
    DrawingCategory.SHAPES -> DrawingTool.BRUSH
    DrawingCategory.ANNOTATION -> DrawingTool.CALLOUT
}

private val RAIL_DRAWING_CATEGORIES = listOf(
    DrawingCategory.TREND,
    DrawingCategory.CHANNELS,
    DrawingCategory.FIB,
    DrawingCategory.PATTERNS,
    DrawingCategory.PROJECTION,
    DrawingCategory.SHAPES,
    DrawingCategory.ANNOTATION
)

@Composable
fun TradingViewLeftRail(
    activeTool: DrawingTool,
    selectedCategory: DrawingCategory?,
    drawerOpen: Boolean,
    magnetMode: Boolean,
    stayInDrawingMode: Boolean,
    drawingsLocked: Boolean,
    drawingsHidden: Boolean,
    drawingColorHex: Long,
    drawingCount: Int,
    onSelectCategoryOrToggleDrawer: (DrawingCategory) -> Unit,
    onSelectTool: (DrawingTool) -> Unit,
    onOpenToolsDrawer: () -> Unit,
    onToggleMagnet: () -> Unit,
    onToggleStayInDrawing: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleHide: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(42.dp)
            .fillMaxHeight()
            .background(YcSurface)
            .border(0.5.dp, YcLine)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val cursorGlyph = if (activeTool == DrawingTool.DOT_CURSOR) DrawingTool.DOT_CURSOR else DrawingTool.CROSSHAIR
        val cursorActive = (activeTool == DrawingTool.CROSSHAIR || activeTool == DrawingTool.DOT_CURSOR) && !drawerOpen
        RailGlyphButton(
            active = cursorActive || (drawerOpen && selectedCategory == DrawingCategory.CURSOR),
            showCaret = true,
            onClick = {
                if (activeTool == DrawingTool.CROSSHAIR || activeTool == DrawingTool.DOT_CURSOR) {
                    onSelectCategoryOrToggleDrawer(DrawingCategory.CURSOR)
                } else {
                    onSelectTool(DrawingTool.CROSSHAIR)
                }
            },
            testTag = "rail_crosshair"
        ) { tint ->
            TradingViewToolGlyph(tool = cursorGlyph, tint = tint, size = 20.dp)
        }

        HorizontalDivider(color = YcLine, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))

        RAIL_DRAWING_CATEGORIES.forEach { cat ->
            val catActive = (drawerOpen && selectedCategory == cat) ||
                (!drawerOpen && activeTool.category == cat && activeTool != DrawingTool.CROSSHAIR)
            val glyphTool = if (activeTool.category == cat) activeTool else representativeToolForCategory(cat)
            RailGlyphButton(
                active = catActive,
                showCaret = true,
                onClick = { onSelectCategoryOrToggleDrawer(cat) },
                testTag = "rail_cat_${cat.name.lowercase()}"
            ) { tint ->
                TradingViewToolGlyph(tool = glyphTool, tint = tint, size = 20.dp)
            }
        }

        HorizontalDivider(color = YcLine, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onOpenToolsDrawer)
                .testTag("rail_color_dot")
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color(drawingColorHex))
                    .border(1.5.dp, YcInk.copy(alpha = 0.7f), CircleShape)
            )
        }

        RailGlyphButton(
            active = magnetMode,
            activeTint = YcAccent,
            onClick = onToggleMagnet,
            testTag = "rail_magnet"
        ) { tint ->
            MagnetGlyph(tint = tint, size = 18.dp)
        }

        RailGlyphButton(
            active = stayInDrawingMode,
            activeTint = YcAccent,
            onClick = onToggleStayInDrawing,
            testTag = "rail_stay_drawing"
        ) { tint ->
            StayDrawingGlyph(tint = tint, size = 18.dp)
        }

        RailGlyphButton(
            active = drawingsLocked,
            activeTint = YcAmber,
            onClick = onToggleLock,
            testTag = "rail_lock"
        ) { tint ->
            Icon(
                imageVector = if (drawingsLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = "Lock all drawings",
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }

        RailGlyphButton(
            active = drawingsHidden,
            activeTint = YcAmber,
            onClick = onToggleHide,
            testTag = "rail_hide"
        ) { tint ->
            Icon(
                imageVector = if (drawingsHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = "Hide all drawings",
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }

        RailGlyphButton(
            active = activeTool == DrawingTool.ERASER,
            activeTint = YcNeg,
            onClick = { onSelectTool(DrawingTool.ERASER) },
            testTag = "rail_eraser"
        ) { tint ->
            TradingViewToolGlyph(tool = DrawingTool.ERASER, tint = tint, size = 18.dp)
        }

        if (drawingCount > 0) {
            RailGlyphButton(
                active = false,
                defaultTint = YcNeg,
                onClick = onClearAll,
                testTag = "rail_clear"
            ) { tint ->
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Clear all drawings",
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun RailGlyphButton(
    active: Boolean,
    activeTint: Color = Color.Unspecified,
    defaultTint: Color = Color.Unspecified,
    showCaret: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable (Color) -> Unit
) {
    val resolvedActive = if (activeTint != Color.Unspecified) activeTint else YcAccent
    val resolvedDefault = if (defaultTint != Color.Unspecified) defaultTint else YcInk.copy(alpha = 0.78f)
    val caretColor = if (active) resolvedActive else YcMuted.copy(alpha = 0.7f)
    val tint = if (active) resolvedActive else resolvedDefault

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 36.dp, height = 36.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) resolvedActive.copy(alpha = 0.20f) else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        content(tint)
        if (showCaret) {
            Canvas(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 3.dp, bottom = 3.dp)
                    .size(5.dp)
            ) {
                val p = Path().apply {
                    moveTo(size.width, 0f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(p, caretColor)
            }
        }
    }
}

@Composable
fun TradingViewToolsDrawer(
    visible: Boolean,
    activeCategory: DrawingCategory?,
    activeTool: DrawingTool,
    drawingColorHex: Long,
    stayInDrawingMode: Boolean,
    magnetMode: Boolean,
    drawingsLocked: Boolean,
    drawingsHidden: Boolean,
    drawingCount: Int,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onToggleStayInDrawing: () -> Unit,
    onToggleMagnet: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleHide: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return

    var selectedTab by remember(activeCategory, visible) {
        mutableStateOf(SimpleToolTab.fromCategory(activeCategory))
    }
    val scrimColor = LocalYcColors.current.scrim

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(onClick = onDismiss)
        )

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .widthIn(max = 300.dp)
                    .fillMaxHeight()
                    .background(YcSurface)
                    .border(0.5.dp, YcLine)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 4.dp)
                ) {
                    Text(
                        text = "Tools",
                        color = YcInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(Modifier.weight(1f))
                    if (drawingCount > 0) {
                        Text(
                            text = "Clear ($drawingCount)",
                            color = YcNeg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    onClearAll()
                                    onDismiss()
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("drawer_clear_all")
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("drawer_close")
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close tools drawer",
                            tint = YcMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Quick actions strip (keeps Lock / Hide / Eraser / Magnet / Keep Mode reachable in portrait)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    QuickActionPill(
                        label = "Cursor",
                        active = activeTool == DrawingTool.CROSSHAIR,
                        activeColor = YcAccent,
                        onClick = {
                            onSelectTool(DrawingTool.CROSSHAIR)
                            onDismiss()
                        },
                        testTag = "drawer_crosshair"
                    ) { tint ->
                        TradingViewToolGlyph(tool = DrawingTool.CROSSHAIR, tint = tint, size = 14.dp)
                    }
                    QuickActionPill(
                        label = "Eraser",
                        active = activeTool == DrawingTool.ERASER,
                        activeColor = YcNeg,
                        onClick = {
                            onSelectTool(DrawingTool.ERASER)
                            onDismiss()
                        },
                        testTag = "drawer_eraser"
                    ) { tint ->
                        TradingViewToolGlyph(tool = DrawingTool.ERASER, tint = tint, size = 14.dp)
                    }
                    QuickActionPill(
                        label = "Magnet",
                        active = magnetMode,
                        activeColor = YcAccent,
                        onClick = onToggleMagnet,
                        testTag = "drawer_magnet_mode"
                    ) { tint ->
                        MagnetGlyph(tint = tint, size = 14.dp)
                    }
                    QuickActionPill(
                        label = "Keep",
                        active = stayInDrawingMode,
                        activeColor = YcAccent,
                        onClick = onToggleStayInDrawing,
                        testTag = "drawer_stay_mode"
                    ) { tint ->
                        StayDrawingGlyph(tint = tint, size = 14.dp)
                    }
                    QuickActionPill(
                        label = if (drawingsLocked) "Locked" else "Lock",
                        active = drawingsLocked,
                        activeColor = YcAmber,
                        onClick = onToggleLock,
                        testTag = "drawer_lock_mode"
                    ) { tint ->
                        Icon(
                            imageVector = if (drawingsLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    QuickActionPill(
                        label = if (drawingsHidden) "Hidden" else "Hide",
                        active = drawingsHidden,
                        activeColor = YcAmber,
                        onClick = onToggleHide,
                        testTag = "drawer_hide_mode"
                    ) { tint ->
                        Icon(
                            imageVector = if (drawingsHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Drawing color swatches
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    DRAWING_COLOR_SWATCHES.forEach { hex ->
                        val selectedColor = hex == drawingColorHex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (selectedColor) 1.8.dp else 0.dp,
                                    color = if (selectedColor) YcInk else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { onSelectColor(hex) }
                                .testTag("drawer_color_${hex.toString(16)}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(0.8.dp, YcLine, CircleShape)
                            )
                        }
                    }
                }

                // Simple category tabs
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    SimpleToolTab.entries.forEach { tab ->
                        val isSelected = selectedTab == tab
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) YcAccent.copy(alpha = 0.16f) else YcBg)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) YcAccent else YcLine,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedTab = tab }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("drawer_tab_${tab.name.lowercase()}")
                        ) {
                            Text(
                                text = tab.label,
                                color = if (isSelected) YcAccent else YcMuted,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                HorizontalDivider(color = YcLine, thickness = 0.6.dp)

                // Clean 2-column tool grid
                val toolsForTab = remember(selectedTab) {
                    when (selectedTab) {
                        SimpleToolTab.POPULAR -> POPULAR_TOOLS
                        SimpleToolTab.ALL -> DrawingTool.entries.filter {
                            it != DrawingTool.CROSSHAIR &&
                                it != DrawingTool.DOT_CURSOR &&
                                it != DrawingTool.ERASER
                        }
                        else -> DrawingTool.entries.filter { it.category == selectedTab.category }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(toolsForTab, key = { it.id }) { tool ->
                        val isSelected = tool == activeTool
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) YcAccent.copy(alpha = 0.16f) else YcBg)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) YcAccent else YcLine,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    onSelectTool(tool)
                                    onDismiss()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("drawing_tool_${tool.id}")
                        ) {
                            TradingViewToolGlyph(
                                tool = tool,
                                tint = if (isSelected) YcAccent else YcInk,
                                size = 18.dp
                            )
                            Text(
                                text = tool.label,
                                color = if (isSelected) YcAccent else YcInk,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String,
    iconContent: @Composable (Color) -> Unit
) {
    val tint = if (active) activeColor else YcMuted
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) activeColor.copy(alpha = 0.16f) else YcBg)
            .border(1.dp, if (active) activeColor else YcLine, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        iconContent(tint)
        Text(
            text = label,
            color = if (active) YcInk else YcMuted,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
