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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Candle
import com.example.model.ChartSettings
import com.example.model.ChartType
import com.example.model.CrosshairMode
import com.example.model.IndicatorCategory
import com.example.model.IndicatorConfig
import com.example.model.IndicatorType
import com.example.model.ReplayState
import com.example.ui.components.FilterChipPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YcSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndicatorsSheet(
    activeIndicators: List<IndicatorConfig>,
    onAddIndicator: (IndicatorType) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onUpdatePeriod: (String, Int) -> Unit,
    onRemoveIndicator: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<IndicatorCategory?>(null) }

    val filteredTypes = remember(query, selectedCategory) {
        val q = query.trim().lowercase()
        IndicatorType.entries.filter { type ->
            val catMatch = selectedCategory == null || type.category == selectedCategory
            val textMatch = q.isEmpty() ||
                type.fullName.lowercase().contains(q) ||
                type.shortName.lowercase().contains(q) ||
                type.description.lowercase().contains(q)
            catMatch && textMatch
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = YcSurface,
        contentColor = YcInk
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Indicators & Strategies", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = YcInk)
                    Text("${IndicatorType.entries.size} built-in TradingView indicators", color = YcMuted, fontSize = 11.sp)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close indicators", tint = YcMuted)
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search SMA, Ichimoku, Supertrend, MFI...", color = YcMuted, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = YcMuted, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = YcMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = YcAccent,
                    unfocusedBorderColor = YcLine,
                    focusedContainerColor = YcCard,
                    unfocusedContainerColor = YcCard,
                    focusedTextColor = YcInk,
                    unfocusedTextColor = YcInk
                ),
                modifier = Modifier.fillMaxWidth().testTag("indicator_search_input")
            )

            Spacer(Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChipPill("All (${IndicatorType.entries.size})", selectedCategory == null) {
                    selectedCategory = null
                }
                IndicatorCategory.entries.forEach { cat ->
                    FilterChipPill(cat.label, selectedCategory == cat) {
                        selectedCategory = cat
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activeIndicators.isNotEmpty()) {
                    item {
                        Text("ACTIVE ON CHART (${activeIndicators.size})", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    items(activeIndicators, key = { it.id }) { cfg ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(YcCard)
                                .border(1.dp, YcLine, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(cfg.type.primaryColorHex))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cfg.displayLabel(), color = YcInk, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(if (cfg.type.overlay) "Price overlay" else "Oscillator pane", color = YcMuted, fontSize = 11.sp)
                            }
                            if (cfg.period > 0) {
                                TextButton(onClick = { onUpdatePeriod(cfg.id, (cfg.period - 5).coerceAtLeast(2)) }) {
                                    Text("-5", color = YcAccent, fontSize = 12.sp)
                                }
                                TextButton(onClick = { onUpdatePeriod(cfg.id, cfg.period + 5) }) {
                                    Text("+5", color = YcAccent, fontSize = 12.sp)
                                }
                            }
                            IconButton(onClick = { onToggleVisibility(cfg.id) }) {
                                Icon(
                                    imageVector = if (cfg.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle indicator visibility",
                                    tint = if (cfg.visible) YcInk else YcMuted
                                )
                            }
                            IconButton(onClick = { onRemoveIndicator(cfg.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove indicator", tint = YcNeg)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(6.dp)) }
                }

                item {
                    Text(
                        text = if (selectedCategory == null && query.isBlank()) "BUILT-IN INDICATORS" else "MATCHING INDICATORS (${filteredTypes.size})",
                        color = YcMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(filteredTypes, key = { it.id }) { type ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(YcCard)
                            .border(1.dp, YcLine, RoundedCornerShape(12.dp))
                            .clickable { onAddIndicator(type) }
                            .padding(12.dp)
                            .testTag("add_indicator_${type.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color(type.primaryColorHex))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(type.fullName, color = YcInk, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    text = if (type.overlay) "OVERLAY" else "PANE",
                                    color = YcAccent,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(YcAccent.copy(alpha = 0.14f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            Text("${type.category.label} · ${type.description}", color = YcMuted, fontSize = 11.sp)
                        }
                        Icon(Icons.Default.Add, contentDescription = "Add ${type.shortName}", tint = YcAccent)
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarReplaySheet(
    symbolLabel: String,
    candles: List<Candle>,
    replay: ReplayState,
    onStartReplay: (Int) -> Unit,
    onExitReplay: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxIdx = (candles.size - 1).coerceAtLeast(15)
    val minIdx = 15.coerceAtMost(maxIdx)
    var sliderIdx by remember(candles.size) {
        mutableFloatStateOf((if (replay.active) replay.visibleCount else (candles.size * 0.65f).roundToInt()).coerceIn(minIdx, maxIdx).toFloat())
    }
    val fmt = remember { SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US) }
    val selectedBarIdx = sliderIdx.roundToInt().coerceIn(0, candles.lastIndex.coerceAtLeast(0))
    val dateStr = candles.getOrNull(selectedBarIdx)?.let { fmt.format(Date(it.t)) } ?: "—"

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Bar Replay · $symbolLabel", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = YcInk, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close replay", tint = YcMuted)
                }
            }

            Text(
                text = "Replay historical OHLCV bars sequentially. Future candles after the starting bar stay hidden.",
                color = YcMuted,
                fontSize = 12.sp
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(YcCard)
                    .border(1.dp, YcLine, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text("Starting bar: $selectedBarIdx / ${candles.size}", color = YcMuted, fontSize = 11.sp)
                Text(dateStr, color = YcInk, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                Slider(
                    value = sliderIdx,
                    onValueChange = { sliderIdx = it },
                    valueRange = minIdx.toFloat()..maxIdx.toFloat(),
                    colors = SliderDefaults.colors(thumbColor = YcAccent, activeTrackColor = YcAccent)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (replay.active) {
                    OutlinedButton(
                        onClick = {
                            onExitReplay()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Exit Replay", color = YcNeg)
                    }
                }
                Button(
                    onClick = {
                        onStartReplay(selectedBarIdx)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = YcAccent),
                    modifier = Modifier.weight(1f).testTag("replay_start_button")
                ) {
                    Text(if (replay.active) "Jump Here" else "Start Replay", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChartSettingsSheet(
    settings: ChartSettings,
    chartType: ChartType,
    onUpdateSettings: (ChartSettings) -> Unit,
    onSelectChartType: (ChartType) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Chart Settings", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = YcInk, modifier = Modifier.weight(1f))
                TextButton(onClick = { onUpdateSettings(ChartSettings()) }) {
                    Text("Reset", color = YcAccent)
                }
            }

            Text("CHART STYLE", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ChartType.entries.forEach { ct ->
                    FilterChipPill(ct.label, ct == chartType) { onSelectChartType(ct) }
                }
            }

            Text("CROSSHAIR MODE", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CrosshairMode.entries.forEach { cm ->
                    FilterChipPill(cm.label, settings.crosshairMode == cm) {
                        onUpdateSettings(settings.copy(crosshairMode = cm))
                    }
                }
            }

            SettingToggleRow("Show left drawing toolbar", settings.showLeftRail) {
                onUpdateSettings(settings.copy(showLeftRail = it))
            }
            SettingToggleRow("Candle close countdown", settings.showCountdown) {
                onUpdateSettings(settings.copy(showCountdown = it))
            }
            SettingToggleRow("Grid lines", settings.showGrid) {
                onUpdateSettings(settings.copy(showGrid = it))
            }
            SettingToggleRow("Volume histogram", settings.showVolume) {
                onUpdateSettings(settings.copy(showVolume = it))
            }
            SettingToggleRow("Logarithmic price scale", settings.logScale) {
                onUpdateSettings(settings.copy(logScale = it))
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(YcCard)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, color = YcInk, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = YcBg, checkedTrackColor = YcAccent)
        )
    }
}
