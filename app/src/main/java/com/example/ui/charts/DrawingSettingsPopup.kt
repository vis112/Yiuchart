package com.example.ui.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.network.ExchangeCatalogData
import com.example.model.ChartDrawing
import com.example.model.ChartSettings
import com.example.model.DrawingLineStyle
import com.example.model.DrawingTool
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcAmber
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YcPos
import com.example.ui.theme.YcSurface
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val TOOL_SETTINGS_COLORS = listOf(
    0xFF2962FFL,
    0xFF26C6DAL,
    0xFF089981L,
    0xFFF23645L,
    0xFFF5A524L,
    0xFFAB47BCL,
    0xFFEC407AL,
    0xFFE2E8F0L,
    0xFF64748BL
)

private val STROKE_OPTIONS = listOf(1f, 2f, 3f, 4f, 6f)

@Composable
fun DrawingToolSettingsPopup(
    drawing: ChartDrawing,
    decimals: Int,
    onUpdate: (ChartDrawing) -> Unit,
    onDelete: (String) -> Unit,
    onSaveDefault: ((ChartDrawing) -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var cardWidthPx by remember { mutableFloatStateOf(with(density) { 296.dp.toPx() }) }
    var cardHeightPx by remember { mutableFloatStateOf(with(density) { 360.dp.toPx() }) }
    var offsetX by remember { mutableFloatStateOf(-1f) }
    var offsetY by remember { mutableFloatStateOf(-1f) }

    var customTextDraft by remember(drawing.id) { mutableStateOf(drawing.customText) }
    val safeDec = decimals.coerceIn(0, 8)
    var priceInputs by remember(drawing.id) {
        mutableStateOf(drawing.points.map { String.format(java.util.Locale.US, "%.${safeDec}f", it.price) })
    }
    var savedDefaultFeedback by remember(drawing.id) { mutableStateOf(false) }

    LaunchedEffect(drawing.points) {
        val current = priceInputs
        if (current.size != drawing.points.size || drawing.points.indices.any { idx ->
                val p = current.getOrNull(idx)?.replace(",", "")?.trim()?.toDoubleOrNull()
                p == null || kotlin.math.abs(p - drawing.points[idx].price) > 1e-9
            }
        ) {
            priceInputs = drawing.points.map { String.format(java.util.Locale.US, "%.${safeDec}f", it.price) }
        }
    }

    LaunchedEffect(savedDefaultFeedback) {
        if (savedDefaultFeedback) {
            delay(1800L)
            savedDefaultFeedback = false
        }
    }

    LaunchedEffect(drawing.customText) {
        if (drawing.customText != customTextDraft) {
            customTextDraft = drawing.customText
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val marginPx = with(density) { 8.dp.toPx() }
        val maxOffX = (maxW - cardWidthPx - marginPx).coerceAtLeast(marginPx)
        val maxOffY = (maxH - cardHeightPx - marginPx).coerceAtLeast(marginPx)

        LaunchedEffect(maxW, maxH, cardWidthPx, cardHeightPx) {
            if (offsetX < 0f || offsetY < 0f) {
                offsetX = ((maxW - cardWidthPx) * 0.5f).coerceIn(marginPx, maxOffX)
                offsetY = ((maxH - cardHeightPx) * 0.25f).coerceIn(marginPx, maxOffY)
            } else {
                offsetX = offsetX.coerceIn(marginPx, maxOffX)
                offsetY = offsetY.coerceIn(marginPx, maxOffY)
            }
        }

        Column(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .width(308.dp)
                .heightIn(max = minOf(440.dp, (maxHeight - 16.dp).coerceAtLeast(180.dp)))
                .onSizeChanged { sz ->
                    cardWidthPx = sz.width.toFloat()
                    cardHeightPx = sz.height.toFloat()
                }
                .clip(RoundedCornerShape(14.dp))
                .background(YcSurface.copy(alpha = 0.98f))
                .border(1.2.dp, YcAccent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .testTag("drawing_tool_settings_popup")
        ) {
            // Draggable Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(YcCard)
                    .pointerInput(maxOffX, maxOffY) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount.x).coerceIn(marginPx, maxOffX)
                            offsetY = (offsetY + dragAmount.y).coerceIn(marginPx, maxOffY)
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("drawing_settings_drag_handle")
            ) {
                Icon(
                    imageVector = Icons.Default.DragIndicator,
                    contentDescription = "Drag popup to move",
                    tint = YcMuted,
                    modifier = Modifier.size(16.dp)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(drawing.colorHex))
                        .border(1.dp, YcInk.copy(alpha = 0.6f), CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${drawing.tool.label} Settings",
                        color = YcInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Drag bar to move",
                        color = YcMuted,
                        fontSize = 9.sp
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .testTag("drawing_settings_close")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close tool settings",
                        tint = YcMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            HorizontalDivider(color = YcLine)

            // Scrollable Settings Body
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // 1. Color Swatches
                SectionLabel("COLOR")
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TOOL_SETTINGS_COLORS.forEach { hex ->
                        val selected = hex == drawing.colorHex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) YcInk else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { onUpdate(drawing.copy(colorHex = hex)) }
                                .testTag("tool_settings_color_${hex.toString(16)}")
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

                // 1b. Extend Left / Right (prominent near top for Trend Line, Rectangle, Channels, Fib, Positions)
                if (drawing.tool.supportsExtendLeft || drawing.tool.supportsExtendRight) {
                    SectionLabel("EXTEND LEFT / RIGHT")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (drawing.tool.supportsExtendLeft) {
                            StyleChip(
                                label = "Extend Left",
                                selected = drawing.extendLeft,
                                onClick = { onUpdate(drawing.copy(extendLeft = !drawing.extendLeft)) },
                                modifier = Modifier.weight(1f),
                                testTag = "tool_settings_extend_left"
                            )
                        }
                        if (drawing.tool.supportsExtendRight) {
                            StyleChip(
                                label = "Extend Right",
                                selected = drawing.extendRight,
                                onClick = { onUpdate(drawing.copy(extendRight = !drawing.extendRight)) },
                                modifier = Modifier.weight(1f),
                                testTag = "tool_settings_extend_right"
                            )
                        }
                    }
                }

                // 2. Stroke Width
                SectionLabel("THICKNESS")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    STROKE_OPTIONS.forEach { w ->
                        val active = kotlin.math.abs(drawing.strokeWidth - w) < 0.2f
                        StyleChip(
                            label = "${w.toInt()}px",
                            selected = active,
                            onClick = { onUpdate(drawing.copy(strokeWidth = w)) },
                            modifier = Modifier.weight(1f),
                            testTag = "tool_settings_stroke_${w.toInt()}"
                        )
                    }
                }

                // 3. Line Style
                SectionLabel("LINE STYLE")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DrawingLineStyle.entries.forEach { style ->
                        val active = drawing.lineStyle == style
                        StyleChip(
                            label = style.label,
                            selected = active,
                            onClick = { onUpdate(drawing.copy(lineStyle = style)) },
                            modifier = Modifier.weight(1f),
                            testTag = "tool_settings_style_${style.id}"
                        )
                    }
                }

                // 4. Fill Opacity
                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SectionLabel("FILL OPACITY")
                        Text(
                            text = "${(drawing.fillAlpha * 100f).roundToInt()}%",
                            color = YcInk,
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Slider(
                        value = drawing.fillAlpha.coerceIn(0f, 0.6f),
                        onValueChange = { onUpdate(drawing.copy(fillAlpha = it)) },
                        valueRange = 0f..0.6f,
                        colors = SliderDefaults.colors(
                            thumbColor = YcAccent,
                            activeTrackColor = YcAccent,
                            inactiveTrackColor = YcLine
                        ),
                        modifier = Modifier.height(28.dp)
                    )
                }

                // 5. Custom Label / Note
                SectionLabel("CUSTOM LABEL / NOTE")
                OutlinedTextField(
                    value = customTextDraft,
                    onValueChange = { next ->
                        customTextDraft = next
                        onUpdate(drawing.copy(customText = next))
                    },
                    placeholder = { Text("Optional text or tag on chart", color = YcMuted, fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = YcInk,
                        unfocusedTextColor = YcInk,
                        focusedBorderColor = YcAccent,
                        unfocusedBorderColor = YcLine
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_settings_custom_text")
                )

                val isFibTool = drawing.tool in setOf(
                    DrawingTool.FIB_RET,
                    DrawingTool.FIB_EXT,
                    DrawingTool.FIB_CHANNEL,
                    DrawingTool.FIB_TIME
                )
                val isPosTool = drawing.tool == DrawingTool.LONG_POS || drawing.tool == DrawingTool.SHORT_POS

                if (isFibTool) {
                    FibToolSettingsSection(
                        drawing = drawing,
                        onUpdate = onUpdate
                    )
                }

                if (isPosTool) {
                    PositionToolSettingsSection(
                        drawing = drawing,
                        decimals = decimals,
                        onUpdate = onUpdate
                    )
                }

                // 6. Exact Coordinates (Prices) — Position tools edit Entry/TP/SL in PositionToolSettingsSection
                if (drawing.points.isNotEmpty() && !isPosTool) {
                    SectionLabel("EXACT PRICE LEVELS")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        drawing.points.take(4).forEachIndexed { idx, _ ->
                            val inputVal = priceInputs.getOrNull(idx) ?: ""
                            val ptLabel = when (drawing.tool) {
                                DrawingTool.FIB_RET -> if (idx == 0) "Start" else "End"
                                DrawingTool.FIB_EXT -> when (idx) {
                                    0 -> "Pt A"
                                    1 -> "Pt B"
                                    else -> "Pt C"
                                }
                                else -> "P${idx + 1}"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = ptLabel,
                                    color = YcMuted,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(38.dp)
                                )
                                OutlinedTextField(
                                    value = inputVal,
                                    onValueChange = { raw ->
                                        val nextList = priceInputs.toMutableList()
                                        if (idx in nextList.indices) nextList[idx] = raw
                                        priceInputs = nextList
                                        val parsed = raw.replace(",", "").trim().toDoubleOrNull()
                                        if (parsed != null && parsed > 0.0 && parsed.isFinite()) {
                                            val updatedPts = drawing.points.mapIndexed { pIdx, oldPt ->
                                                if (pIdx == idx) oldPt.copy(price = parsed) else oldPt
                                            }
                                            onUpdate(drawing.copy(points = updatedPts))
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = YcInk,
                                        unfocusedTextColor = YcInk,
                                        focusedBorderColor = YcAccent,
                                        unfocusedBorderColor = YcLine
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 7. Toggles: Show Labels & Lock Position
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Show labels & values", color = YcInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Switch(
                        checked = drawing.showLabels,
                        onCheckedChange = { onUpdate(drawing.copy(showLabels = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = YcAccent),
                        modifier = Modifier.testTag("tool_settings_show_labels")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (drawing.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = if (drawing.locked) YcAmber else YcMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Text("Lock movement", color = YcInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    Switch(
                        checked = drawing.locked,
                        onCheckedChange = { onUpdate(drawing.copy(locked = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = YcAmber),
                        modifier = Modifier.testTag("tool_settings_lock_switch")
                    )
                }
            }

            HorizontalDivider(color = YcLine)

            // Footer Actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(YcCard)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                TextButton(
                    onClick = {
                        customTextDraft = ""
                        val resetColor = when (drawing.tool) {
                            DrawingTool.FIB_RET, DrawingTool.FIB_EXT -> 0xFFF5A524L
                            DrawingTool.LONG_POS, DrawingTool.ARROW_UP -> 0xFF089981L
                            DrawingTool.SHORT_POS, DrawingTool.ARROW_DOWN -> 0xFFF23645L
                            else -> 0xFF2962FFL
                        }
                        onUpdate(
                            drawing.copy(
                                colorHex = resetColor,
                                strokeWidth = 2f,
                                lineStyle = DrawingLineStyle.SOLID,
                                fillAlpha = 0.14f,
                                showLabels = true,
                                customText = "",
                                locked = false,
                                extendLeft = false,
                                extendRight = false,
                                fibConfig = null,
                                positionConfig = null
                            )
                        )
                    },
                    modifier = Modifier.testTag("tool_settings_reset")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, tint = YcMuted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("Reset", color = YcMuted, fontSize = 10.5.sp)
                }

                if (onSaveDefault != null) {
                    TextButton(
                        onClick = {
                            onSaveDefault(drawing)
                            savedDefaultFeedback = true
                        },
                        modifier = Modifier.testTag("tool_settings_save_default")
                    ) {
                        Icon(
                            Icons.Default.BookmarkAdded,
                            contentDescription = "Save as default for ${drawing.tool.label}",
                            tint = if (savedDefaultFeedback) YcPos else YcAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = if (savedDefaultFeedback) "Saved ✓" else "Save Default",
                            color = if (savedDefaultFeedback) YcPos else YcAccent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                TextButton(
                    onClick = {
                        onDelete(drawing.id)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("tool_settings_delete")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = YcNeg, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("Del", color = YcNeg, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("tool_settings_done")
                ) {
                    Text("Done", color = YcAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun DrawingPreferencesPopup(
    settings: ChartSettings,
    drawings: List<ChartDrawing>,
    onSelectColor: (Long) -> Unit,
    onToggleMagnet: () -> Unit,
    onToggleStayInDrawing: () -> Unit,
    onToggleLockAll: () -> Unit,
    onToggleHideAll: () -> Unit,
    onSelectDrawingForEdit: (ChartDrawing) -> Unit,
    onDeleteDrawing: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var cardWidthPx by remember { mutableFloatStateOf(with(density) { 290.dp.toPx() }) }
    var cardHeightPx by remember { mutableFloatStateOf(with(density) { 350.dp.toPx() }) }
    var offsetX by remember { mutableFloatStateOf(-1f) }
    var offsetY by remember { mutableFloatStateOf(-1f) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val marginPx = with(density) { 8.dp.toPx() }
        val maxOffX = (maxW - cardWidthPx - marginPx).coerceAtLeast(marginPx)
        val maxOffY = (maxH - cardHeightPx - marginPx).coerceAtLeast(marginPx)

        LaunchedEffect(maxW, maxH, cardWidthPx, cardHeightPx) {
            if (offsetX < 0f || offsetY < 0f) {
                offsetX = ((maxW - cardWidthPx) * 0.5f).coerceIn(marginPx, maxOffX)
                offsetY = ((maxH - cardHeightPx) * 0.25f).coerceIn(marginPx, maxOffY)
            } else {
                offsetX = offsetX.coerceIn(marginPx, maxOffX)
                offsetY = offsetY.coerceIn(marginPx, maxOffY)
            }
        }

        Column(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .width(290.dp)
                .heightIn(max = 380.dp)
                .onSizeChanged { sz ->
                    cardWidthPx = sz.width.toFloat()
                    cardHeightPx = sz.height.toFloat()
                }
                .clip(RoundedCornerShape(14.dp))
                .background(YcSurface.copy(alpha = 0.98f))
                .border(1.2.dp, YcAccent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .testTag("drawing_preferences_popup")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(YcCard)
                    .pointerInput(maxOffX, maxOffY) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount.x).coerceIn(marginPx, maxOffX)
                            offsetY = (offsetY + dragAmount.y).coerceIn(marginPx, maxOffY)
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("drawing_prefs_drag_handle")
            ) {
                Icon(Icons.Default.DragIndicator, contentDescription = "Drag popup to move", tint = YcMuted, modifier = Modifier.size(16.dp))
                Icon(Icons.Default.Settings, contentDescription = null, tint = YcAccent, modifier = Modifier.size(15.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tool Settings & Drawings", color = YcInk, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Drag bar to move", color = YcMuted, fontSize = 9.sp)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .testTag("drawing_prefs_close")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = YcMuted, modifier = Modifier.size(16.dp))
                }
            }

            HorizontalDivider(color = YcLine)

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                SectionLabel("DEFAULT TOOL COLOR")
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TOOL_SETTINGS_COLORS.forEach { hex ->
                        val selected = hex == settings.drawingColorHex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(25.dp)
                                .clip(CircleShape)
                                .border(if (selected) 2.dp else 0.dp, if (selected) YcInk else Color.Transparent, CircleShape)
                                .clickable { onSelectColor(hex) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(17.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(0.8.dp, YcLine, CircleShape)
                            )
                        }
                    }
                }

                ToggleRow("Magnet Snap to OHLC", settings.magnetMode) { onToggleMagnet() }
                ToggleRow("Stay in Drawing Mode", settings.stayInDrawingMode) { onToggleStayInDrawing() }
                ToggleRow("Lock All Drawings", settings.drawingsLocked) { onToggleLockAll() }
                ToggleRow("Hide All Drawings", settings.drawingsHidden) { onToggleHideAll() }

                HorizontalDivider(color = YcLine)

                SectionLabel("ON THIS CHART (${drawings.size})")
                if (drawings.isEmpty()) {
                    Text(
                        text = "No drawings yet. Pick a tool from Tools or tap any drawing on the chart to customize it.",
                        color = YcMuted,
                        fontSize = 11.sp
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        drawings.forEach { drw ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(YcCard)
                                    .border(0.8.dp, YcLine, RoundedCornerShape(8.dp))
                                    .clickable {
                                        onSelectDrawingForEdit(drw)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(drw.colorHex))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = drw.tool.label + if (drw.customText.isNotBlank()) " · ${drw.customText}" else "",
                                        color = YcInk,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${drw.lineStyle.label} · ${drw.strokeWidth.toInt()}px" + if (drw.locked) " · Locked" else "",
                                        color = YcMuted,
                                        fontSize = 9.5.sp
                                    )
                                }
                                Icon(Icons.Default.Settings, contentDescription = "Customize ${drw.tool.label}", tint = YcAccent, modifier = Modifier.size(15.dp))
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .clickable { onDeleteDrawing(drw.id) }
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = YcNeg, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = YcLine)

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(YcCard)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                if (drawings.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text("Clear All", color = YcNeg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                TextButton(onClick = onDismiss) {
                    Text("Done", color = YcAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = YcMuted,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp
    )
}

@Composable
private fun StyleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) YcAccent.copy(alpha = 0.2f) else YcBg)
            .border(1.dp, if (selected) YcAccent else YcLine, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        Text(
            text = label,
            color = if (selected) YcAccent else YcInk,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, color = YcInk, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = YcAccent)
        )
    }
}
