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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DrawingCategory
import com.example.model.DrawingTool
import com.example.ui.theme.JetBrainsMono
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
    0xFFD1D4DCL
)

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
        // Crosshair / Dot cursor button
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

        // 7 TradingView drawing categories with vector glyph + corner caret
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

        // Active drawing color swatch dot (tapping opens drawer with color bar)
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

        // Magnet Snap
        RailGlyphButton(
            active = magnetMode,
            activeTint = YcAccent,
            onClick = onToggleMagnet,
            testTag = "rail_magnet"
        ) { tint ->
            MagnetGlyph(tint = tint, size = 18.dp)
        }

        // Stay in Drawing Mode
        RailGlyphButton(
            active = stayInDrawingMode,
            activeTint = YcAccent,
            onClick = onToggleStayInDrawing,
            testTag = "rail_stay_drawing"
        ) { tint ->
            StayDrawingGlyph(tint = tint, size = 18.dp)
        }

        // Lock All Drawings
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

        // Hide All Drawings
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

        // Eraser Tool
        RailGlyphButton(
            active = activeTool == DrawingTool.ERASER,
            activeTint = YcNeg,
            onClick = { onSelectTool(DrawingTool.ERASER) },
            testTag = "rail_eraser"
        ) { tint ->
            TradingViewToolGlyph(tool = DrawingTool.ERASER, tint = tint, size = 18.dp)
        }

        // Clear all drawings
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
    activeTint: Color = YcAccent,
    defaultTint: Color = YcInk.copy(alpha = 0.78f),
    showCaret: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable (Color) -> Unit
) {
    val tint = if (active) activeTint else defaultTint
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 36.dp, height = 36.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) activeTint.copy(alpha = 0.20f) else Color.Transparent)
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
                drawPath(p, if (active) activeTint else YcMuted.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
fun TradingViewToolsDrawer(
    visible: Boolean,
    activeCategory: DrawingCategory?,
    activeTool: DrawingTool,
    favoriteTools: List<DrawingTool>,
    drawingColorHex: Long,
    stayInDrawingMode: Boolean,
    magnetMode: Boolean,
    drawingCount: Int,
    onSelectCategory: (DrawingCategory?) -> Unit,
    onSelectTool: (DrawingTool) -> Unit,
    onToggleFavorite: (DrawingTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onToggleStayInDrawing: () -> Unit,
    onToggleMagnet: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return

    var searchQuery by remember { mutableStateOf("") }

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim to dismiss
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(onClick = onDismiss)
        )

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 320.dp)
                    .fillMaxHeight()
                    .background(YcSurface)
                    .border(0.5.dp, YcLine)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 6.dp)
                ) {
                    Text(
                        text = "Drawing Tools",
                        color = YcInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${DrawingTool.entries.size}",
                        color = YcMuted,
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(YcBg)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    if (drawingCount > 0) {
                        Text(
                            text = "Clear ($drawingCount)",
                            color = YcNeg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .clickable {
                                    onClearAll()
                                    onDismiss()
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("drawer_clear_all")
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close tools drawer",
                            tint = YcMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Search bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(YcBg)
                        .border(0.8.dp, YcLine, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = YcMuted, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text("Search ${DrawingTool.entries.size} tools...", color = YcMuted, fontSize = 12.sp)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = YcInk, fontSize = 12.sp),
                            cursorBrush = SolidColor(YcAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drawer_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = YcMuted,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable { searchQuery = "" }
                        )
                    }
                }

                // Color & quick-mode bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        DRAWING_COLOR_SWATCHES.forEach { hex ->
                            val selectedColor = hex == drawingColorHex
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (selectedColor) 1.5.dp else 0.dp,
                                        color = if (selectedColor) YcInk else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectColor(hex) }
                                    .testTag("drawer_color_${hex.toString(16)}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DrawerModeChip(
                            label = "Stay in Drawing",
                            active = stayInDrawingMode,
                            onClick = onToggleStayInDrawing,
                            modifier = Modifier.weight(1f),
                            testTag = "drawer_stay_mode"
                        ) { tint ->
                            StayDrawingGlyph(tint = tint, size = 14.dp)
                        }
                        DrawerModeChip(
                            label = "Magnet Snap",
                            active = magnetMode,
                            onClick = onToggleMagnet,
                            modifier = Modifier.weight(1f),
                            testTag = "drawer_magnet_mode"
                        ) { tint ->
                            MagnetGlyph(tint = tint, size = 14.dp)
                        }
                    }
                }

                HorizontalDivider(color = YcLine, thickness = 0.6.dp)

                // Split body: Left Category Strip + Right Hairline Tool List
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    // Left category tab rail inside drawer
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(42.dp)
                            .fillMaxHeight()
                            .background(YcBg)
                            .border(0.5.dp, YcLine)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        DrawerCategoryTab(
                            selected = activeCategory == null,
                            onClick = { onSelectCategory(null) },
                            testTag = "drawer_tab_all"
                        ) { tint ->
                            Icon(Icons.Default.Apps, contentDescription = "All categories", tint = tint, modifier = Modifier.size(18.dp))
                        }

                        DrawingCategory.entries.forEach { cat ->
                            DrawerCategoryTab(
                                selected = activeCategory == cat,
                                onClick = { onSelectCategory(cat) },
                                testTag = "drawer_tab_${cat.name.lowercase()}"
                            ) { tint ->
                                TradingViewToolGlyph(
                                    tool = representativeToolForCategory(cat),
                                    tint = tint,
                                    size = 18.dp
                                )
                            }
                        }
                    }

                    // Right tool list
                    val trimmed = searchQuery.trim()
                    val showFavorites = trimmed.isEmpty() && activeCategory == null && favoriteTools.isNotEmpty()
                    val categoriesToShow = if (trimmed.isNotEmpty() || activeCategory == null) {
                        DrawingCategory.entries
                    } else {
                        listOf(activeCategory)
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        if (showFavorites) {
                            item(key = "hdr_favorites") {
                                SectionHeader("FAVORITES")
                            }
                            items(favoriteTools, key = { "fav_${it.id}" }) { tool ->
                                DrawerToolRow(
                                    tool = tool,
                                    selected = tool == activeTool,
                                    isFavorite = true,
                                    onSelect = {
                                        onSelectTool(tool)
                                        onDismiss()
                                    },
                                    onToggleFavorite = { onToggleFavorite(tool) }
                                )
                            }
                        }

                        categoriesToShow.forEach { cat ->
                            val tools = DrawingTool.entries.filter { t ->
                                t.category == cat && (
                                    trimmed.isEmpty() ||
                                        t.label.contains(trimmed, ignoreCase = true) ||
                                        cat.label.contains(trimmed, ignoreCase = true)
                                    )
                            }
                            if (tools.isNotEmpty()) {
                                item(key = "hdr_${cat.name}") {
                                    SectionHeader(cat.label.uppercase())
                                }
                                items(tools, key = { it.id }) { tool ->
                                    DrawerToolRow(
                                        tool = tool,
                                        selected = tool == activeTool,
                                        isFavorite = tool in favoriteTools,
                                        onSelect = {
                                            onSelectTool(tool)
                                            onDismiss()
                                        },
                                        onToggleFavorite = { onToggleFavorite(tool) }
                                    )
                                }
                            }
                        }

                        item { Spacer(Modifier.height(20.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerCategoryTab(
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable (Color) -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .background(if (selected) YcSurface else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(2.5.dp)
                    .height(22.dp)
                    .background(YcAccent)
            )
        }
        content(if (selected) YcAccent else YcMuted)
    }
}

@Composable
private fun DrawerModeChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
    iconContent: @Composable (Color) -> Unit
) {
    val tint = if (active) YcAccent else YcMuted
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(28.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (active) YcAccent.copy(alpha = 0.16f) else YcBg)
            .border(0.8.dp, if (active) YcAccent else YcLine, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp)
            .testTag(testTag)
    ) {
        iconContent(tint)
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = if (active) YcInk else YcMuted,
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(YcBg.copy(alpha = 0.55f))
    ) {
        Text(
            text = title,
            color = YcMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
        HorizontalDivider(color = YcLine.copy(alpha = 0.5f), thickness = 0.5.dp)
    }
}

@Composable
private fun DrawerToolRow(
    tool: DrawingTool,
    selected: Boolean,
    isFavorite: Boolean,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val pointsTag = when {
        tool.isFreehand -> "Free"
        tool.requiredPoints == 0 -> "Mode"
        else -> "${tool.requiredPoints}pt"
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(if (selected) YcAccent.copy(alpha = 0.14f) else Color.Transparent)
                .clickable(onClick = onSelect)
                .testTag("drawing_tool_${tool.id}")
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(if (selected) YcAccent else Color.Transparent)
            )
            Spacer(Modifier.width(7.dp))
            TradingViewToolGlyph(
                tool = tool,
                tint = if (selected) YcAccent else YcInk,
                size = 19.dp
            )
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tool.label,
                    color = if (selected) YcInk else YcInk.copy(alpha = 0.92f),
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tool.hint,
                    color = YcMuted,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = pointsTag,
                color = if (selected) YcAccent else YcMuted.copy(alpha = 0.8f),
                fontFamily = JetBrainsMono,
                fontSize = 9.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .size(32.dp)
                    .testTag("fav_tool_${tool.id}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                    tint = if (isFavorite) YcAmber else YcMuted.copy(alpha = 0.65f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        HorizontalDivider(color = YcLine.copy(alpha = 0.4f), thickness = 0.5.dp)
    }
}
