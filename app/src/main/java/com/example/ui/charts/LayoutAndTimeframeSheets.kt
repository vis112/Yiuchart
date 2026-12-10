package com.example.ui.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ChartSettings
import com.example.model.CustomTimeframeUnit
import com.example.model.LayoutPreset
import com.example.model.TimeframeSpec
import com.example.ui.components.FilterChipPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcAmber
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YcSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayoutOptionsSheet(
    settings: ChartSettings,
    panes: List<ChartPaneUiState>,
    activePaneIndex: Int,
    onSelectPreset: (LayoutPreset) -> Unit,
    onUpdateSettings: (ChartSettings) -> Unit,
    onSelectPaneSymbol: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = YcSurface,
        contentColor = YcInk
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Select Layout", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = YcInk, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close layout options", tint = YcMuted)
                }
            }

            // Layout Preset Thumbnails
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                LayoutPreset.entries.forEach { preset ->
                    val selected = preset == settings.layoutPreset
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(92.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) YcAccent.copy(alpha = 0.18f) else YcCard)
                            .border(1.5.dp, if (selected) YcAccent else YcLine, RoundedCornerShape(10.dp))
                            .clickable { onSelectPreset(preset) }
                            .padding(10.dp)
                            .testTag("layout_preset_${preset.id}")
                    ) {
                        LayoutThumbnail(preset = preset, selected = selected)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = preset.label,
                            color = if (selected) YcInk else YcMuted,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            Text("SYNC IN LAYOUT", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            LayoutSwitchRow("Sync symbol across charts", settings.syncSymbol) {
                onUpdateSettings(settings.copy(syncSymbol = it))
            }
            LayoutSwitchRow("Sync timeframe interval", settings.syncTimeframe) {
                onUpdateSettings(settings.copy(syncTimeframe = it))
            }

            if (panes.size > 1) {
                Text("PANES IN ACTIVE LAYOUT", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    panes.forEach { pane ->
                        val isAct = pane.index == activePaneIndex
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(YcCard)
                                .border(1.dp, if (isAct) YcAccent else YcLine, RoundedCornerShape(10.dp))
                                .clickable {
                                    onSelectPaneSymbol(pane.index)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Pane ${pane.index + 1}",
                                color = if (isAct) YcAccent else YcMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(pane.instrument.symbol, color = YcInk, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text("${pane.timeframe.label} · ${pane.instrument.source.label}", color = YcMuted, fontSize = 11.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun LayoutThumbnail(preset: LayoutPreset, selected: Boolean) {
    val cellBg = if (selected) YcAccent.copy(alpha = 0.35f) else YcSurface
    val cellBorder = if (selected) YcAccent else YcMuted.copy(alpha = 0.55f)

    Box(modifier = Modifier.size(width = 56.dp, height = 38.dp)) {
        when (preset) {
            LayoutPreset.SINGLE -> {
                PaneBox(Modifier.fillMaxSize(), cellBg, cellBorder)
            }
            LayoutPreset.SPLIT_2_H -> {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    PaneBox(Modifier.weight(1f).fillMaxHeight(), cellBg, cellBorder)
                    PaneBox(Modifier.weight(1f).fillMaxHeight(), cellBg, cellBorder)
                }
            }
            LayoutPreset.SPLIT_2_V -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    PaneBox(Modifier.weight(1f).fillMaxWidth(), cellBg, cellBorder)
                    PaneBox(Modifier.weight(1f).fillMaxWidth(), cellBg, cellBorder)
                }
            }
            LayoutPreset.SPLIT_3_TOP -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    PaneBox(Modifier.weight(1f).fillMaxWidth(), cellBg, cellBorder)
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        PaneBox(Modifier.weight(1f).fillMaxHeight(), cellBg, cellBorder)
                        PaneBox(Modifier.weight(1f).fillMaxHeight(), cellBg, cellBorder)
                    }
                }
            }
            LayoutPreset.GRID_4 -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        PaneBox(Modifier.weight(1f).fillMaxHeight(), cellBg, cellBorder)
                        PaneBox(Modifier.weight(1f).fillMaxHeight(), cellBg, cellBorder)
                    }
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        PaneBox(Modifier.weight(1f).fillMaxHeight(), cellBg, cellBorder)
                        PaneBox(Modifier.weight(1f).fillMaxHeight(), cellBg, cellBorder)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaneBox(modifier: Modifier, bg: Color, border: Color) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(3.dp))
    )
}

@Composable
private fun LayoutSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(YcCard)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(label, color = YcInk, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = YcBg, checkedTrackColor = YcAccent)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimeframePickerSheet(
    activeTimeframe: TimeframeSpec,
    customTimeframes: List<TimeframeSpec>,
    pinnedTimeframes: List<TimeframeSpec>,
    onSelectTimeframe: (TimeframeSpec) -> Unit,
    onAddCustomTimeframe: (Int, CustomTimeframeUnit) -> Unit,
    onRemoveCustomTimeframe: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customValText by remember { mutableStateOf("45") }
    var customUnit by remember { mutableStateOf(CustomTimeframeUnit.MINUTES) }
    val pinnedIds = remember(pinnedTimeframes) { pinnedTimeframes.map { it.id }.toSet() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = YcSurface,
        contentColor = YcInk
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Timeframe & Custom Interval", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = YcInk, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close timeframes", tint = YcMuted)
                    }
                }
            }

            // Custom Timeframe Builder Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(YcCard)
                        .border(1.dp, YcLine, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("ADD CUSTOM TIMEFRAME", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customValText,
                            onValueChange = { next ->
                                if (next.length <= 3 && next.all { it.isDigit() }) customValText = next
                            },
                            singleLine = true,
                            label = { Text("Interval", fontSize = 11.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = YcAccent,
                                unfocusedBorderColor = YcLine,
                                focusedTextColor = YcInk,
                                unfocusedTextColor = YcInk
                            ),
                            modifier = Modifier.width(105.dp).testTag("custom_tf_input")
                        )

                        Button(
                            onClick = {
                                val v = customValText.toIntOrNull()?.coerceIn(1, 999) ?: 15
                                onAddCustomTimeframe(v, customUnit)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = YcAccent),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("custom_tf_add_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add & Apply", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CustomTimeframeUnit.entries.forEach { u ->
                            FilterChipPill(u.label, u == customUnit) { customUnit = u }
                        }
                    }
                }
            }

            // Presets Grid with Pinning
            item {
                Text("STANDARD INTERVALS (TAP STAR TO PIN)", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeframeSpec.BUILTIN_PRESETS.forEach { spec ->
                        TimeframeTile(
                            spec = spec,
                            selected = spec.id.equals(activeTimeframe.id, ignoreCase = true),
                            pinned = spec.id in pinnedIds,
                            canDelete = false,
                            onSelect = {
                                onSelectTimeframe(spec)
                                onDismiss()
                            },
                            onTogglePin = { onTogglePin(spec.id) },
                            onDelete = {}
                        )
                    }
                }
            }

            // Custom Saved Intervals
            if (customTimeframes.isNotEmpty()) {
                item {
                    Text("CUSTOM INTERVALS", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        customTimeframes.distinctBy { it.id }.forEach { spec ->
                            TimeframeTile(
                                spec = spec,
                                selected = spec.id.equals(activeTimeframe.id, ignoreCase = true),
                                pinned = spec.id in pinnedIds,
                                canDelete = !spec.id.equals(activeTimeframe.id, ignoreCase = true),
                                onSelect = {
                                    onSelectTimeframe(spec)
                                    onDismiss()
                                },
                                onTogglePin = { onTogglePin(spec.id) },
                                onDelete = { onRemoveCustomTimeframe(spec.id) }
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(18.dp)) }
        }
    }
}

@Composable
private fun TimeframeTile(
    spec: TimeframeSpec,
    selected: Boolean,
    pinned: Boolean,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) YcAccent.copy(alpha = 0.22f) else YcCard)
            .border(1.dp, if (selected) YcAccent else YcLine, RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect)
            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            .testTag("tf_tile_${spec.id}")
    ) {
        Text(
            text = spec.label,
            color = if (selected) YcInk else YcMuted,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = if (pinned) Icons.Default.Star else Icons.Default.StarBorder,
            contentDescription = "Pin timeframe",
            tint = if (pinned) YcAmber else YcMuted,
            modifier = Modifier
                .size(18.dp)
                .clickable(onClick = onTogglePin)
                .padding(1.dp)
        )
        if (canDelete) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Delete custom timeframe",
                tint = YcNeg,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(onClick = onDelete)
                    .padding(1.dp)
            )
        }
    }
}
