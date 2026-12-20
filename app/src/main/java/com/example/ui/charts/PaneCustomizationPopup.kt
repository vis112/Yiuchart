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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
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
import com.example.model.IndicatorConfig
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcSurface
import kotlin.math.roundToInt

private val PANE_BG_SWATCHES = listOf(
    0L,
    0xFF131722L,
    0xFF1E293BL,
    0xFF1E3A8AL,
    0xFF0F766EL,
    0xFF581C87L,
    0xFF78350FL
)

private val PANE_DIVIDER_SWATCHES = listOf(
    0L,
    0xFF454E66L,
    0xFF94A3B8L,
    0xFFE2E8F0L,
    0xFF2962FFL,
    0xFF26C6DAL,
    0xFF089981L,
    0xFFF5A524L,
    0xFFF23645L,
    0xFF8B5CF6L,
    0xFF1E293BL
)

private val DIVIDER_WIDTH_OPTIONS = listOf(0.1f, 0.5f, 1.0f, 1.6f, 2.5f, 3.5f)

@Composable
fun PaneCustomizationPopup(
    paneIndicators: List<IndicatorConfig>,
    selectedConfig: IndicatorConfig,
    onSelectPane: (IndicatorConfig) -> Unit,
    onUpdateIndicator: (IndicatorConfig) -> Unit,
    onMovePane: (String, Int) -> Unit,
    onResetPane: (String) -> Unit,
    onOpenIndicatorSettings: (IndicatorConfig) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var cardWidthPx by remember { mutableFloatStateOf(with(density) { 298.dp.toPx() }) }
    var cardHeightPx by remember { mutableFloatStateOf(with(density) { 380.dp.toPx() }) }
    var offsetX by remember { mutableFloatStateOf(-1f) }
    var offsetY by remember { mutableFloatStateOf(-1f) }

    var minText by remember(selectedConfig.id, selectedConfig.paneMinValue) {
        mutableStateOf(selectedConfig.paneMinValue?.toString() ?: "")
    }
    var maxText by remember(selectedConfig.id, selectedConfig.paneMaxValue) {
        mutableStateOf(selectedConfig.paneMaxValue?.toString() ?: "")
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
                .width(298.dp)
                .heightIn(max = 410.dp)
                .onSizeChanged { sz ->
                    cardWidthPx = sz.width.toFloat()
                    cardHeightPx = sz.height.toFloat()
                }
                .clip(RoundedCornerShape(14.dp))
                .background(YcSurface.copy(alpha = 0.98f))
                .border(1.2.dp, YcAccent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                .testTag("pane_customization_popup")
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
                    .testTag("pane_popup_drag_handle")
            ) {
                Icon(Icons.Default.DragIndicator, contentDescription = "Drag pane settings", tint = YcMuted, modifier = Modifier.size(16.dp))
                Icon(Icons.Default.Tune, contentDescription = null, tint = YcAccent, modifier = Modifier.size(15.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pane Customization", color = YcInk, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Drag header to move · Drag divider on chart to resize", color = YcMuted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .testTag("pane_popup_close")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close pane settings", tint = YcMuted, modifier = Modifier.size(16.dp))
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
                if (paneIndicators.size > 1) {
                    Text("SELECT INDICATOR PANE", color = YcMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        paneIndicators.forEach { ind ->
                            val selected = ind.id == selectedConfig.id
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) YcAccent.copy(alpha = 0.2f) else YcCard)
                                    .border(1.dp, if (selected) YcAccent else YcLine, RoundedCornerShape(8.dp))
                                    .clickable { onSelectPane(ind) }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(ind.lineColorHex)))
                                Text(ind.displayLabel(), color = if (selected) YcAccent else YcInk, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PaneSmallAction(
                            label = "Move Up",
                            icon = Icons.Default.ArrowUpward,
                            onClick = { onMovePane(selectedConfig.id, -1) },
                            modifier = Modifier.weight(1f)
                        )
                        PaneSmallAction(
                            label = "Move Down",
                            icon = Icons.Default.ArrowDownward,
                            onClick = { onMovePane(selectedConfig.id, +1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Height adjustment slider + presets
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("PANE HEIGHT", color = YcMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    Text(
                        text = "${(selectedConfig.paneHeightRatio * 100).roundToInt()}%",
                        color = YcAccent,
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = selectedConfig.paneHeightRatio.coerceIn(0.08f, 0.72f),
                    onValueChange = { onUpdateIndicator(selectedConfig.copy(paneHeightRatio = it)) },
                    valueRange = 0.08f..0.72f,
                    colors = SliderDefaults.colors(thumbColor = YcAccent, activeTrackColor = YcAccent)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        "Compact" to 0.14f,
                        "Normal" to 0.22f,
                        "Tall" to 0.38f,
                        "Large" to 0.58f
                    ).forEach { (label, ratio) ->
                        val active = kotlin.math.abs(selectedConfig.paneHeightRatio - ratio) < 0.03f
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) YcAccent.copy(alpha = 0.2f) else YcBg)
                                .border(1.dp, if (active) YcAccent else YcLine, RoundedCornerShape(7.dp))
                                .clickable { onUpdateIndicator(selectedConfig.copy(paneHeightRatio = ratio)) }
                                .padding(vertical = 5.dp)
                        ) {
                            Text(label, color = if (active) YcAccent else YcInk, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                HorizontalDivider(color = YcLine)

                // Scale & Range
                Text("PANE SCALE & RANGE", color = YcMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                PaneToggleRow("Auto-scale Y axis", selectedConfig.paneAutoScale) { checked ->
                    onUpdateIndicator(selectedConfig.copy(paneAutoScale = checked))
                }
                if (!selectedConfig.paneAutoScale) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = minText,
                            onValueChange = { raw ->
                                minText = raw
                                val lo = raw.toDoubleOrNull()
                                val hi = maxText.toDoubleOrNull()
                                if (lo != null && hi != null && hi > lo) {
                                    onUpdateIndicator(selectedConfig.copy(paneMinValue = lo, paneMaxValue = hi))
                                }
                            },
                            label = { Text("Min", fontSize = 10.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = YcAccent,
                                unfocusedBorderColor = YcLine,
                                focusedContainerColor = YcBg,
                                unfocusedContainerColor = YcBg,
                                focusedTextColor = YcInk,
                                unfocusedTextColor = YcInk
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxText,
                            onValueChange = { raw ->
                                maxText = raw
                                val lo = minText.toDoubleOrNull()
                                val hi = raw.toDoubleOrNull()
                                if (lo != null && hi != null && hi > lo) {
                                    onUpdateIndicator(selectedConfig.copy(paneMinValue = lo, paneMaxValue = hi))
                                }
                            },
                            label = { Text("Max", fontSize = 10.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = YcAccent,
                                unfocusedBorderColor = YcLine,
                                focusedContainerColor = YcBg,
                                unfocusedContainerColor = YcBg,
                                focusedTextColor = YcInk,
                                unfocusedTextColor = YcInk
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = YcLine)

                // Background & Divider appearance
                Text("PANE BACKGROUND & OPACITY", color = YcMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PANE_BG_SWATCHES.forEach { hex ->
                        val selected = hex == selectedConfig.paneBgColorHex
                        val swatchCol = if (hex == 0L) YcSurface else Color(hex)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .border(if (selected) 2.dp else 1.dp, if (selected) YcAccent else YcLine, CircleShape)
                                .clickable { onUpdateIndicator(selectedConfig.copy(paneBgColorHex = hex)) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(19.dp).clip(CircleShape).background(swatchCol)
                            ) {
                                if (hex == 0L) Text("A", color = YcInk, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Background Opacity", color = YcInk, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    Text("${(selectedConfig.paneBgAlpha * 100).roundToInt()}%", color = YcAccent, fontFamily = JetBrainsMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = selectedConfig.paneBgAlpha.coerceIn(0f, 0.85f),
                    onValueChange = { onUpdateIndicator(selectedConfig.copy(paneBgAlpha = it)) },
                    valueRange = 0f..0.85f,
                    colors = SliderDefaults.colors(thumbColor = YcAccent, activeTrackColor = YcAccent)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("PANE SEPARATOR LINE", color = YcMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    val previewColor = if (selectedConfig.paneDividerColorHex == 0L) YcMuted else Color(selectedConfig.paneDividerColorHex)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(selectedConfig.paneDividerWidthDp.coerceIn(0.5f, 4f).dp)
                            .background(previewColor)
                    )
                    Text(
                        text = "${selectedConfig.paneDividerWidthDp}dp",
                        color = YcAccent,
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    PANE_DIVIDER_SWATCHES.forEach { hex ->
                        val selected = hex == selectedConfig.paneDividerColorHex
                        val col = if (hex == 0L) YcMuted else Color(hex)
                        val isLight = hex == 0xFFE2E8F0L || hex == 0xFF94A3B8L || hex == 0xFFF5A524L
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .border(if (selected) 2.dp else 1.dp, if (selected) YcAccent else YcLine, CircleShape)
                                .clickable { onUpdateIndicator(selectedConfig.copy(paneDividerColorHex = hex)) }
                                .testTag("pane_divider_color_${hex.toString(16)}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(21.dp).clip(CircleShape).background(col)
                            ) {
                                if (hex == 0L) {
                                    Text("A", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                } else if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected divider color",
                                        tint = if (isLight) Color(0xFF0F172A) else Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    DIVIDER_WIDTH_OPTIONS.forEach { w ->
                        val active = kotlin.math.abs(selectedConfig.paneDividerWidthDp - w) < 0.05f
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) YcAccent.copy(alpha = 0.2f) else YcBg)
                                .border(1.dp, if (active) YcAccent else YcLine, RoundedCornerShape(7.dp))
                                .clickable { onUpdateIndicator(selectedConfig.copy(paneDividerWidthDp = w)) }
                                .padding(vertical = 5.dp)
                                .testTag("pane_divider_width_$w")
                        ) {
                            Text(
                                text = "${w}dp",
                                color = if (active) YcAccent else YcInk,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                PaneToggleRow("Show Pane Grid Lines", selectedConfig.paneShowGrid) {
                    onUpdateIndicator(selectedConfig.copy(paneShowGrid = it))
                }
                PaneToggleRow("Show Level Lines (70/30, ±100)", selectedConfig.paneShowLevels) {
                    onUpdateIndicator(selectedConfig.copy(paneShowLevels = it))
                }
            }

            HorizontalDivider(color = YcLine)

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(YcCard)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                TextButton(onClick = { onResetPane(selectedConfig.id) }) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, tint = YcMuted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Reset", color = YcMuted, fontSize = 11.sp)
                }
                TextButton(onClick = { onOpenIndicatorSettings(selectedConfig) }) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = YcAccent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Indicator Setup", color = YcAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onDismiss) {
                    Text("Done", color = YcAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PaneSmallAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(YcBg)
            .border(0.8.dp, YcLine, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = YcAccent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = YcInk, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PaneToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, color = YcInk, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = YcAccent)
        )
    }
}
