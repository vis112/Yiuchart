package com.example.ui.charts

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppThemeMode
import com.example.model.Candle
import com.example.model.ChartSettings
import com.example.model.ChartType
import com.example.model.CrossoverMode
import com.example.model.CrosshairMode
import com.example.model.IndicatorCategory
import com.example.model.IndicatorConfig
import com.example.model.IndicatorMaType
import com.example.model.IndicatorSource
import com.example.model.IndicatorType
import com.example.model.MarketStructureConfig
import com.example.model.PivotMethod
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
import com.example.ui.theme.YcPos
import com.example.ui.theme.YcSurface
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndicatorsSheet(
    activeIndicators: List<IndicatorConfig>,
    savedScripts: List<com.example.model.PineScriptRecord> = emptyList(),
    onAddIndicator: (IndicatorType) -> Unit,
    onAddCustomScript: ((com.example.model.PineScriptRecord) -> Unit)? = null,
    onOpenPineEditor: ((scriptId: String?) -> Unit)? = null,
    onToggleVisibility: (String) -> Unit,
    onUpdateIndicator: (IndicatorConfig) -> Unit,
    onSaveIndicatorDefault: ((IndicatorConfig) -> Unit)? = null,
    onRemoveIndicator: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<IndicatorCategory?>(null) }
    var editingIndicator by remember { mutableStateOf<IndicatorConfig?>(null) }

    val builtInTypes = remember {
        IndicatorType.entries.filter { it != IndicatorType.CUSTOM_SCRIPT }
    }
    val filteredTypes = remember(query, selectedCategory) {
        val q = query.trim().lowercase()
        builtInTypes.filter { type ->
            val catMatch = selectedCategory == null || type.category == selectedCategory
            val textMatch = q.isEmpty() ||
                type.fullName.lowercase().contains(q) ||
                type.shortName.lowercase().contains(q) ||
                type.description.lowercase().contains(q)
            catMatch && textMatch
        }
    }
    val filteredScripts = remember(query, savedScripts) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) savedScripts
        else savedScripts.filter { it.name.lowercase().contains(q) || it.description.lowercase().contains(q) }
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
                    Text("${builtInTypes.size} built-in + ${savedScripts.size} custom Pine scripts", color = YcMuted, fontSize = 11.sp)
                }
                if (onOpenPineEditor != null) {
                    OutlinedButton(
                        onClick = { onOpenPineEditor(null) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(36.dp).testTag("indicators_open_pine_editor")
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, tint = YcAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pine Editor", color = YcAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(4.dp))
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
                placeholder = { Text("Search Volume, RSI, CCI, SMA, Ichimoku...", color = YcMuted, fontSize = 13.sp) },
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
                FilterChipPill("All (${builtInTypes.size + savedScripts.size})", selectedCategory == null) {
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
                                .clickable { editingIndicator = cfg }
                                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                                .testTag("active_indicator_row_${cfg.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(cfg.lineColorHex))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cfg.displayLabel(), color = YcInk, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(
                                    text = when {
                                        cfg.type == IndicatorType.CUSTOM_SCRIPT ->
                                            if (cfg.isOverlay) "Custom Pine Script · Overlay" else "Custom Pine Script · Sub-pane"
                                        cfg.type == IndicatorType.MARKET_STRUCTURE ->
                                            "Price overlay · Tap for Internal, External & Weekly/Monthly controls"
                                        cfg.isOverlay -> "Price overlay · Tap for Source, Levels & Crossovers"
                                        else -> "Oscillator pane · Tap for Source, Levels & Crossovers"
                                    },
                                    color = YcMuted,
                                    fontSize = 10.5.sp
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(YcAccent.copy(alpha = 0.14f))
                                    .border(0.8.dp, YcAccent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .clickable { editingIndicator = cfg }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .testTag("indicator_settings_${cfg.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Customize ${cfg.displayLabel()}",
                                    tint = YcAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("Setup", color = YcAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = { onToggleVisibility(cfg.id) },
                                modifier = Modifier.testTag("indicator_visibility_${cfg.id}")
                            ) {
                                Icon(
                                    imageVector = if (cfg.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle indicator visibility",
                                    tint = if (cfg.visible) YcInk else YcMuted
                                )
                            }
                            IconButton(
                                onClick = { onRemoveIndicator(cfg.id) },
                                modifier = Modifier.testTag("indicator_remove_${cfg.id}")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove indicator", tint = YcNeg)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(6.dp)) }
                }

                if (filteredScripts.isNotEmpty() && (selectedCategory == null || selectedCategory == IndicatorCategory.YOUCHART)) {
                    item {
                        Text(
                            text = "MY PINE SCRIPTS (${filteredScripts.size})",
                            color = YcAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(filteredScripts, key = { "ps_${it.id}" }) { script ->
                        val active = activeIndicators.any { it.type == IndicatorType.CUSTOM_SCRIPT && it.customScriptId == script.id }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(YcCard)
                                .border(1.dp, if (active) YcAccent.copy(alpha = 0.5f) else YcLine, RoundedCornerShape(12.dp))
                                .clickable { onAddCustomScript?.invoke(script) }
                                .padding(12.dp)
                                .testTag("add_pine_script_${script.id}")
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = YcAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(script.name, color = YcInk, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                                    Text(
                                        text = when {
                                            script.isStrategy -> "STRATEGY"
                                            script.overlay -> "OVERLAY"
                                            else -> "PANE"
                                        },
                                        color = YcAccent,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(YcAccent.copy(alpha = 0.14f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                Text(
                                    text = if (active) "Added to chart · Tap to focus" else "Custom Pine Script v5 subset",
                                    color = YcMuted,
                                    fontSize = 10.5.sp
                                )
                            }
                            if (onOpenPineEditor != null) {
                                IconButton(
                                    onClick = { onOpenPineEditor(script.id) },
                                    modifier = Modifier.testTag("edit_pine_script_${script.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit ${script.name}", tint = YcMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                            Icon(Icons.Default.Add, contentDescription = "Add ${script.name}", tint = YcAccent)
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
                    val existing = activeIndicators.firstOrNull { it.type == type }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(YcCard)
                            .border(1.dp, if (existing != null) YcAccent.copy(alpha = 0.4f) else YcLine, RoundedCornerShape(12.dp))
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
                        if (existing != null) {
                            IconButton(
                                onClick = { editingIndicator = existing },
                                modifier = Modifier.size(34.dp).testTag("catalog_settings_${type.id}")
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "Customize ${type.shortName}", tint = YcAccent, modifier = Modifier.size(18.dp))
                            }
                        }
                        Icon(Icons.Default.Add, contentDescription = "Add ${type.shortName}", tint = YcAccent)
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    editingIndicator?.let { current ->
        IndicatorSettingsDialog(
            config = current,
            onSave = { updated ->
                onUpdateIndicator(updated)
                editingIndicator = null
            },
            onSaveAsDefault = onSaveIndicatorDefault,
            onEditCustomScript = if (current.type == IndicatorType.CUSTOM_SCRIPT && onOpenPineEditor != null) {
                {
                    val sid = current.customScriptId
                    editingIndicator = null
                    onOpenPineEditor(sid)
                }
            } else null,
            onRemove = {
                onRemoveIndicator(current.id)
                editingIndicator = null
            },
            onDismiss = { editingIndicator = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IndicatorSettingsDialog(
    config: IndicatorConfig,
    onSave: (IndicatorConfig) -> Unit,
    onRemove: () -> Unit,
    onSaveAsDefault: ((IndicatorConfig) -> Unit)? = null,
    onOpenPaneSettings: (() -> Unit)? = null,
    onEditCustomScript: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val type = config.type
    val showPeriod1 = type.defaultPeriod > 0 && type != IndicatorType.PSAR
    val showPeriod2 = type.defaultPeriod2 > 0
    val showPeriod3 = type.defaultPeriod3 > 0
    val showPeriod4 = type.defaultPeriod4 > 0
    val showSecondaryToggle = type == IndicatorType.DONCHIAN || type == IndicatorType.VWAP || type == IndicatorType.VOLUME
    val showMult2 = type == IndicatorType.PSAR
    val showPivotMethod = type == IndicatorType.PIVOTS
    val showBasisMa = type.supportsBasisMaType
    val supportedCrossovers = type.supportedCrossoverModes

    var p1Text by remember(config.id) { mutableStateOf(config.period.toString()) }
    var p2Text by remember(config.id) { mutableStateOf(config.period2.toString()) }
    var p3Text by remember(config.id) { mutableStateOf(config.period3.toString()) }
    var p4Text by remember(config.id) { mutableStateOf(config.period4.toString()) }
    var multText by remember(config.id) {
        mutableStateOf(
            when (type) {
                IndicatorType.PSAR -> String.format(Locale.US, "%.2f", config.mult)
                IndicatorType.CCI -> String.format(Locale.US, "%.3f", config.mult)
                else -> String.format(Locale.US, "%.1f", config.mult)
            }
        )
    }
    var mult2Text by remember(config.id) { mutableStateOf(String.format(Locale.US, "%.2f", config.mult2)) }
    var selectedSource by remember(config.id) { mutableStateOf(config.source) }
    var selectedMaType by remember(config.id) { mutableStateOf(config.maType) }
    var selectedCrossover by remember(config.id) { mutableStateOf(config.crossoverMode) }
    var crossPeriodText by remember(config.id) { mutableStateOf(config.crossoverPeriod.toString()) }
    var crossMaType by remember(config.id) { mutableStateOf(config.crossoverMaType) }
    var upperText by remember(config.id) { mutableStateOf(formatLevelNum(config.upperLevel, type)) }
    var midText by remember(config.id) { mutableStateOf(formatLevelNum(config.midLevel, type)) }
    var lowerText by remember(config.id) { mutableStateOf(formatLevelNum(config.lowerLevel, type)) }
    var showSecondary by remember(config.id) { mutableStateOf(config.showSecondary) }
    var pivotMethod by remember(config.id) { mutableStateOf(config.pivotMethod) }
    var lineColorHex by remember(config.id) { mutableStateOf(config.lineColorHex) }
    var secondaryColorHex by remember(config.id) { mutableStateOf(config.secondaryColorHex) }
    var tertiaryColorHex by remember(config.id) { mutableStateOf(config.tertiaryColorHex) }
    var visible by remember(config.id) { mutableStateOf(config.visible) }
    var msConfig by remember(config.id) { mutableStateOf(config.marketStructure) }
    var savedDefaultFeedback by remember(config.id) { mutableStateOf(false) }

    LaunchedEffect(savedDefaultFeedback) {
        if (savedDefaultFeedback) {
            delay(1800L)
            savedDefaultFeedback = false
        }
    }

    val showMult = type in setOf(
        IndicatorType.SUPERTREND,
        IndicatorType.PSAR,
        IndicatorType.BB,
        IndicatorType.KELTNER,
        IndicatorType.ENVELOPE,
        IndicatorType.BBW,
        IndicatorType.CCI
    ) || (type == IndicatorType.VWAP && showSecondary)

    val p1Label = when (type) {
        IndicatorType.MACD -> "Fast Length"
        IndicatorType.AO -> "Fast Period"
        IndicatorType.ICHIMOKU -> "Conversion Line (Tenkan)"
        IndicatorType.STOCH, IndicatorType.STOCH_RSI -> "%K Length"
        IndicatorType.UO -> "Short Period"
        IndicatorType.TRIPLE_SMA, IndicatorType.TRIPLE_EMA, IndicatorType.TRIPLE_MA -> "Fast Length"
        IndicatorType.VOLUME -> "Volume MA Length"
        else -> "Length / Period"
    }
    val p2Label = when (type) {
        IndicatorType.MACD -> "Slow Length"
        IndicatorType.AO -> "Slow Period"
        IndicatorType.ICHIMOKU -> "Base Line (Kijun)"
        IndicatorType.KELTNER -> "ATR Length"
        IndicatorType.STOCH -> "%D Smoothing"
        IndicatorType.STOCH_RSI -> "RSI Length"
        IndicatorType.UO -> "Medium Period"
        IndicatorType.TRIPLE_SMA, IndicatorType.TRIPLE_EMA, IndicatorType.TRIPLE_MA -> "Medium Length"
        else -> "Period 2"
    }
    val p3Label = when (type) {
        IndicatorType.MACD -> "Signal Smoothing"
        IndicatorType.ICHIMOKU -> "Leading Span B"
        IndicatorType.STOCH, IndicatorType.STOCH_RSI -> "%K Smoothing"
        IndicatorType.UO -> "Long Period"
        IndicatorType.TRIPLE_SMA, IndicatorType.TRIPLE_EMA, IndicatorType.TRIPLE_MA -> "Slow Length"
        else -> "Period 3"
    }
    val multLabel = when (type) {
        IndicatorType.PSAR -> "Acceleration Step"
        IndicatorType.ENVELOPE -> "Deviation %"
        IndicatorType.BB, IndicatorType.BBW, IndicatorType.VWAP -> "StdDev Multiplier"
        IndicatorType.CCI -> "Constant (0.015)"
        else -> "Multiplier"
    }

    val hasMidLevel = type in setOf(
        IndicatorType.RSI, IndicatorType.CCI, IndicatorType.WILLR,
        IndicatorType.UO, IndicatorType.ZSCORE, IndicatorType.MFI,
        IndicatorType.STOCH, IndicatorType.STOCH_RSI, IndicatorType.AROON
    )
    val levelStep = if (type == IndicatorType.ZSCORE) 0.5 else 5.0
    val levelDecimals = if (type == IndicatorType.ZSCORE) 1 else 0

    val hasSecondaryColor = selectedCrossover == CrossoverMode.MA ||
        (CrossoverMode.MA in supportedCrossovers) ||
        type in setOf(
            IndicatorType.TRIPLE_SMA, IndicatorType.TRIPLE_EMA, IndicatorType.TRIPLE_MA,
            IndicatorType.SUPERTREND, IndicatorType.ICHIMOKU, IndicatorType.PIVOTS,
            IndicatorType.BB, IndicatorType.KELTNER, IndicatorType.DONCHIAN,
            IndicatorType.ENVELOPE, IndicatorType.MACD, IndicatorType.STOCH,
            IndicatorType.STOCH_RSI, IndicatorType.ADX, IndicatorType.AROON, IndicatorType.VOLUME
        )
    val hasTertiaryColor = type in setOf(
        IndicatorType.TRIPLE_SMA, IndicatorType.TRIPLE_EMA, IndicatorType.TRIPLE_MA,
        IndicatorType.ICHIMOKU, IndicatorType.PIVOTS, IndicatorType.BB,
        IndicatorType.KELTNER, IndicatorType.DONCHIAN, IndicatorType.ENVELOPE,
        IndicatorType.VWAP, IndicatorType.MACD, IndicatorType.AO, IndicatorType.ADX, IndicatorType.VOLUME
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = YcSurface,
        titleContentColor = YcInk,
        textContentColor = YcInk,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color(lineColorHex))
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (type == IndicatorType.CUSTOM_SCRIPT) (config.customScriptName ?: type.fullName) else type.fullName,
                        color = YcInk,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (config.isOverlay) "Price overlay · ${type.category.label}" else "Oscillator pane · ${type.category.label}",
                        color = YcMuted,
                        fontSize = 11.sp
                    )
                }
                TextButton(
                    onClick = {
                        p1Text = type.defaultPeriod.toString()
                        p2Text = type.defaultPeriod2.toString()
                        p3Text = type.defaultPeriod3.toString()
                        p4Text = type.defaultPeriod4.toString()
                        multText = when (type) {
                            IndicatorType.PSAR -> String.format(Locale.US, "%.2f", type.defaultMult)
                            IndicatorType.CCI -> String.format(Locale.US, "%.3f", type.defaultMult)
                            else -> String.format(Locale.US, "%.1f", type.defaultMult)
                        }
                        mult2Text = String.format(Locale.US, "%.2f", type.defaultMult2())
                        selectedSource = type.defaultSource()
                        selectedMaType = type.defaultMaType()
                        selectedCrossover = type.defaultCrossoverMode()
                        crossPeriodText = type.defaultCrossoverPeriod().toString()
                        crossMaType = type.defaultCrossoverMaType()
                        upperText = formatLevelNum(type.defaultUpperLevel(), type)
                        midText = formatLevelNum(type.defaultMidLevel(), type)
                        lowerText = formatLevelNum(type.defaultLowerLevel(), type)
                        showSecondary = type != IndicatorType.VWAP
                        pivotMethod = PivotMethod.STANDARD
                        lineColorHex = type.primaryColorHex
                        secondaryColorHex = type.secondaryColorHex
                        tertiaryColorHex = type.tertiaryColorHex
                        visible = true
                        msConfig = MarketStructureConfig()
                    },
                    modifier = Modifier.testTag("indicator_settings_reset")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = YcAccent, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset", color = YcAccent, fontSize = 12.sp)
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (type == IndicatorType.CUSTOM_SCRIPT) {
                    Text(
                        text = "Custom Pine Script v5 subset indicator. Edit source code, inputs, or plot styles directly in the Pine Editor.",
                        color = YcMuted,
                        fontSize = 12.sp
                    )
                    if (onEditCustomScript != null) {
                        Button(
                            onClick = onEditCustomScript,
                            colors = ButtonDefaults.buttonColors(containerColor = YcAccent),
                            modifier = Modifier.fillMaxWidth().testTag("indicator_edit_pine_source")
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit Source in Pine Editor", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                    if (!config.isOverlay && onOpenPaneSettings != null) {
                        OutlinedButton(
                            onClick = onOpenPaneSettings,
                            modifier = Modifier.fillMaxWidth().testTag("indicator_open_pane_settings")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = YcAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pane Height, Scale & Appearance", color = YcAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                } else if (type == IndicatorType.MARKET_STRUCTURE) {
                    MarketStructureSettingsContent(
                        config = msConfig,
                        onChange = { msConfig = it }
                    )
                } else {
                if (showPivotMethod) {
                    Text("PIVOT METHOD", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PivotMethod.entries.forEach { pm ->
                            FilterChipPill(pm.label, pivotMethod == pm) {
                                pivotMethod = pm
                            }
                        }
                    }
                }

                if (showBasisMa) {
                    Text(type.maMethodLabel, color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IndicatorMaType.entries.forEach { m ->
                            FilterChipPill(m.label, selectedMaType == m) {
                                selectedMaType = m
                            }
                        }
                    }
                }

                if (showPeriod1) {
                    IntParameterRow(
                        label = p1Label,
                        valueText = p1Text,
                        onValueChange = { p1Text = it },
                        min = 1,
                        max = 500,
                        testTag = "indicator_param_p1"
                    )
                }
                if (showPeriod2) {
                    IntParameterRow(
                        label = p2Label,
                        valueText = p2Text,
                        onValueChange = { p2Text = it },
                        min = 1,
                        max = 500,
                        testTag = "indicator_param_p2"
                    )
                }
                if (showPeriod3) {
                    IntParameterRow(
                        label = p3Label,
                        valueText = p3Text,
                        onValueChange = { p3Text = it },
                        min = 1,
                        max = 500,
                        testTag = "indicator_param_p3"
                    )
                }
                if (showPeriod4) {
                    IntParameterRow(
                        label = "%D Smoothing",
                        valueText = p4Text,
                        onValueChange = { p4Text = it },
                        min = 1,
                        max = 100,
                        testTag = "indicator_param_p4"
                    )
                }
                if (showSecondaryToggle) {
                    SettingToggleRow(
                        label = when (type) {
                            IndicatorType.DONCHIAN -> "Show midline basis"
                            IndicatorType.VOLUME -> "Show Volume MA line"
                            else -> "Show ±StdDev bands"
                        },
                        checked = showSecondary,
                        onChange = { showSecondary = it }
                    )
                }
                if (showMult) {
                    DoubleParameterRow(
                        label = multLabel,
                        valueText = multText,
                        onValueChange = { multText = it },
                        step = when (type) {
                            IndicatorType.PSAR -> 0.01
                            IndicatorType.CCI -> 0.005
                            else -> 0.5
                        },
                        min = when (type) {
                            IndicatorType.PSAR -> 0.005
                            IndicatorType.CCI -> 0.005
                            else -> 0.1
                        },
                        max = when (type) {
                            IndicatorType.PSAR -> 0.2
                            IndicatorType.CCI -> 0.1
                            else -> 25.0
                        },
                        decimals = when (type) {
                            IndicatorType.PSAR -> 2
                            IndicatorType.CCI -> 3
                            else -> 1
                        },
                        testTag = "indicator_param_mult"
                    )
                }
                if (showMult2) {
                    DoubleParameterRow(
                        label = "Max Acceleration (AF)",
                        valueText = mult2Text,
                        onValueChange = { mult2Text = it },
                        step = 0.02,
                        min = 0.05,
                        max = 0.60,
                        decimals = 2,
                        testTag = "indicator_param_mult2"
                    )
                }

                if (supportedCrossovers.isNotEmpty()) {
                    HorizontalDivider(color = YcLine)
                    Text("CROSSOVER LINE & MA (SMA / EMA / WMA)", color = YcAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        supportedCrossovers.forEach { mode ->
                            val label = crossoverOptionLabel(type, mode)
                            FilterChipPill(label, selectedCrossover == mode) {
                                selectedCrossover = mode
                            }
                        }
                    }

                    if (CrossoverMode.MA in supportedCrossovers) {
                        Text("CROSSOVER MA TYPE (SMA / EMA / WMA / SMMA / HMA)", color = YcMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IndicatorMaType.entries.forEach { m ->
                                val isActiveMa = crossMaType == m && selectedCrossover == CrossoverMode.MA
                                FilterChipPill(m.label, isActiveMa) {
                                    crossMaType = m
                                    selectedCrossover = CrossoverMode.MA
                                }
                            }
                        }
                        IntParameterRow(
                            label = "Crossover MA Length",
                            valueText = crossPeriodText,
                            onValueChange = {
                                crossPeriodText = it
                                if (selectedCrossover == CrossoverMode.OFF) {
                                    selectedCrossover = CrossoverMode.MA
                                }
                            },
                            min = 1,
                            max = 500,
                            testTag = "indicator_param_cross_period"
                        )
                    }
                }

                if (type.supportsSource) {
                    HorizontalDivider(color = YcLine)
                    Text("SOURCE", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IndicatorSource.entries.forEach { src ->
                            FilterChipPill(src.label, selectedSource == src) {
                                selectedSource = src
                            }
                        }
                    }
                }

                if (type.hasEditableUpperLowerLevels || type.hasSingleThresholdLevel) {
                    HorizontalDivider(color = YcLine)
                    Text("LEVELS & THRESHOLDS", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    if (type.hasSingleThresholdLevel) {
                        DoubleParameterRow(
                            label = "Trend Threshold",
                            valueText = upperText,
                            onValueChange = { upperText = it },
                            step = 5.0,
                            min = 5.0,
                            max = 80.0,
                            decimals = 0,
                            testTag = "indicator_param_upper_level"
                        )
                    } else {
                        DoubleParameterRow(
                            label = "Overbought / Upper",
                            valueText = upperText,
                            onValueChange = { upperText = it },
                            step = levelStep,
                            min = -500.0,
                            max = 500.0,
                            decimals = levelDecimals,
                            allowNegative = true,
                            testTag = "indicator_param_upper_level"
                        )
                        if (hasMidLevel) {
                            DoubleParameterRow(
                                label = "Midline",
                                valueText = midText,
                                onValueChange = { midText = it },
                                step = levelStep,
                                min = -500.0,
                                max = 500.0,
                                decimals = levelDecimals,
                                allowNegative = true,
                                testTag = "indicator_param_mid_level"
                            )
                        }
                        DoubleParameterRow(
                            label = "Oversold / Lower",
                            valueText = lowerText,
                            onValueChange = { lowerText = it },
                            step = levelStep,
                            min = -500.0,
                            max = 500.0,
                            decimals = levelDecimals,
                            allowNegative = true,
                            testTag = "indicator_param_lower_level"
                        )
                    }
                }

                HorizontalDivider(color = YcLine)
                Text("COLORS & STYLE", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                CandleSwatchRow(
                    label = when (type) {
                        IndicatorType.BB, IndicatorType.KELTNER, IndicatorType.DONCHIAN, IndicatorType.ENVELOPE -> "Upper Band"
                        IndicatorType.TRIPLE_SMA, IndicatorType.TRIPLE_EMA, IndicatorType.TRIPLE_MA -> "Fast Line"
                        IndicatorType.SUPERTREND -> "Bullish Stop"
                        IndicatorType.PIVOTS -> "Pivot (P)"
                        IndicatorType.VOLUME -> "Up Volume Bar"
                        IndicatorType.AO -> "Growing Bar"
                        else -> "Primary Line"
                    },
                    selectedHex = lineColorHex,
                    testTagPrefix = "ind_primary_color",
                    onSelect = { lineColorHex = it }
                )
                if (hasSecondaryColor) {
                    CandleSwatchRow(
                        label = when {
                            type == IndicatorType.VOLUME -> "Volume MA / Crossover"
                            selectedCrossover == CrossoverMode.MA || (CrossoverMode.MA in supportedCrossovers && type !in setOf(
                                IndicatorType.BB, IndicatorType.KELTNER, IndicatorType.DONCHIAN, IndicatorType.ENVELOPE,
                                IndicatorType.TRIPLE_SMA, IndicatorType.TRIPLE_EMA, IndicatorType.TRIPLE_MA,
                                IndicatorType.SUPERTREND, IndicatorType.MACD, IndicatorType.STOCH, IndicatorType.STOCH_RSI, IndicatorType.PIVOTS
                            )) -> "Crossover MA Line"
                            type in setOf(IndicatorType.BB, IndicatorType.KELTNER, IndicatorType.ENVELOPE) -> "Basis Line"
                            type == IndicatorType.DONCHIAN -> "Midline"
                            type in setOf(IndicatorType.TRIPLE_SMA, IndicatorType.TRIPLE_EMA, IndicatorType.TRIPLE_MA) -> "Medium Line"
                            type == IndicatorType.SUPERTREND -> "Bearish Stop"
                            type == IndicatorType.MACD -> "Signal Line"
                            type in setOf(IndicatorType.STOCH, IndicatorType.STOCH_RSI) -> "%D Line"
                            type == IndicatorType.PIVOTS -> "Resistance (R1)"
                            else -> "Secondary / Crossover Line"
                        },
                        selectedHex = secondaryColorHex,
                        testTagPrefix = "ind_secondary_color",
                        onSelect = { secondaryColorHex = it }
                    )
                }
                if (hasTertiaryColor) {
                    CandleSwatchRow(
                        label = when (type) {
                            IndicatorType.BB, IndicatorType.KELTNER, IndicatorType.DONCHIAN, IndicatorType.ENVELOPE -> "Lower Band"
                            IndicatorType.VWAP -> "StdDev Bands"
                            IndicatorType.TRIPLE_SMA, IndicatorType.TRIPLE_EMA, IndicatorType.TRIPLE_MA -> "Slow Line"
                            IndicatorType.MACD -> "Histogram"
                            IndicatorType.PIVOTS -> "Support (S1)"
                            IndicatorType.VOLUME -> "Down Volume Bar"
                            IndicatorType.AO -> "Falling Bar"
                            else -> "Third Line"
                        },
                        selectedHex = tertiaryColorHex,
                        testTagPrefix = "ind_tertiary_color",
                        onSelect = { tertiaryColorHex = it }
                    )
                }

                HorizontalDivider(color = YcLine)

                if (!config.isOverlay && onOpenPaneSettings != null) {
                    OutlinedButton(
                        onClick = onOpenPaneSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("indicator_open_pane_settings")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = YcAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pane Height, Scale & Appearance", color = YcAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                }

                SettingToggleRow("Visible on chart", visible) { visible = it }

                fun currentDraftConfig(): IndicatorConfig {
                    return if (type == IndicatorType.MARKET_STRUCTURE) {
                        config.copy(
                            period = msConfig.internalSwingLength,
                            period2 = msConfig.externalSwingLength,
                            visible = visible,
                            marketStructure = msConfig
                        )
                    } else {
                        val p1 = p1Text.toIntOrNull()?.coerceIn(1, 500) ?: config.period
                        val p2 = p2Text.toIntOrNull()?.coerceIn(1, 500) ?: config.period2
                        val p3 = p3Text.toIntOrNull()?.coerceIn(1, 500) ?: config.period3
                        val p4 = p4Text.toIntOrNull()?.coerceIn(1, 100) ?: config.period4
                        val mult = multText.toDoubleOrNull()?.coerceIn(0.001, 50.0) ?: config.mult
                        val mult2 = mult2Text.toDoubleOrNull()?.coerceIn(0.05, 0.60) ?: config.mult2
                        val crossP = crossPeriodText.toIntOrNull()?.coerceIn(1, 500) ?: config.crossoverPeriod
                        val upper = upperText.toDoubleOrNull()?.coerceIn(-1000.0, 1000.0) ?: config.upperLevel
                        val mid = midText.toDoubleOrNull()?.coerceIn(-1000.0, 1000.0) ?: config.midLevel
                        val lower = lowerText.toDoubleOrNull()?.coerceIn(-1000.0, 1000.0) ?: config.lowerLevel
                        config.copy(
                            period = if (showPeriod1) p1 else config.period,
                            period2 = if (showPeriod2) p2 else config.period2,
                            period3 = if (showPeriod3) p3 else config.period3,
                            period4 = if (showPeriod4) p4 else config.period4,
                            mult = if (showMult) mult else config.mult,
                            mult2 = if (showMult2) mult2 else config.mult2,
                            visible = visible,
                            source = if (type.supportsSource) selectedSource else config.source,
                            crossoverMode = if (supportedCrossovers.isNotEmpty()) selectedCrossover else CrossoverMode.OFF,
                            crossoverPeriod = crossP,
                            crossoverMaType = crossMaType,
                            maType = selectedMaType,
                            upperLevel = upper,
                            midLevel = mid,
                            lowerLevel = lower,
                            showSecondary = showSecondary,
                            pivotMethod = pivotMethod,
                            lineColorHex = lineColorHex,
                            secondaryColorHex = secondaryColorHex,
                            tertiaryColorHex = tertiaryColorHex
                        )
                    }
                }

                if (onSaveAsDefault != null) {
                    OutlinedButton(
                        onClick = {
                            onSaveAsDefault(currentDraftConfig())
                            savedDefaultFeedback = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("indicator_settings_save_default")
                    ) {
                        Icon(
                            Icons.Default.BookmarkAdded,
                            contentDescription = "Save current ${type.shortName} settings as default",
                            tint = if (savedDefaultFeedback) YcPos else YcAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (savedDefaultFeedback) "Default Saved ✓" else "Save as Default",
                            color = if (savedDefaultFeedback) YcPos else YcAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRemove,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = YcNeg),
                    modifier = Modifier.testTag("indicator_settings_remove")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = {
                        if (type == IndicatorType.MARKET_STRUCTURE) {
                            onSave(
                                config.copy(
                                    period = msConfig.internalSwingLength,
                                    period2 = msConfig.externalSwingLength,
                                    visible = visible,
                                    marketStructure = msConfig
                                )
                            )
                        } else {
                            val p1 = p1Text.toIntOrNull()?.coerceIn(1, 500) ?: config.period
                            val p2 = p2Text.toIntOrNull()?.coerceIn(1, 500) ?: config.period2
                            val p3 = p3Text.toIntOrNull()?.coerceIn(1, 500) ?: config.period3
                            val p4 = p4Text.toIntOrNull()?.coerceIn(1, 100) ?: config.period4
                            val mult = multText.toDoubleOrNull()?.coerceIn(0.001, 50.0) ?: config.mult
                            val mult2 = mult2Text.toDoubleOrNull()?.coerceIn(0.05, 0.60) ?: config.mult2
                            val crossP = crossPeriodText.toIntOrNull()?.coerceIn(1, 500) ?: config.crossoverPeriod
                            val upper = upperText.toDoubleOrNull()?.coerceIn(-1000.0, 1000.0) ?: config.upperLevel
                            val mid = midText.toDoubleOrNull()?.coerceIn(-1000.0, 1000.0) ?: config.midLevel
                            val lower = lowerText.toDoubleOrNull()?.coerceIn(-1000.0, 1000.0) ?: config.lowerLevel
                            onSave(
                                config.copy(
                                    period = if (showPeriod1) p1 else config.period,
                                    period2 = if (showPeriod2) p2 else config.period2,
                                    period3 = if (showPeriod3) p3 else config.period3,
                                    period4 = if (showPeriod4) p4 else config.period4,
                                    mult = if (showMult) mult else config.mult,
                                    mult2 = if (showMult2) mult2 else config.mult2,
                                    visible = visible,
                                    source = if (type.supportsSource) selectedSource else config.source,
                                    crossoverMode = if (supportedCrossovers.isNotEmpty()) selectedCrossover else CrossoverMode.OFF,
                                    crossoverPeriod = crossP,
                                    crossoverMaType = crossMaType,
                                    maType = selectedMaType,
                                    upperLevel = upper,
                                    midLevel = mid,
                                    lowerLevel = lower,
                                    showSecondary = showSecondary,
                                    pivotMethod = pivotMethod,
                                    lineColorHex = lineColorHex,
                                    secondaryColorHex = secondaryColorHex,
                                    tertiaryColorHex = tertiaryColorHex
                                )
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = YcAccent, contentColor = Color.White),
                    modifier = Modifier.testTag("indicator_settings_save")
                ) {
                    Text("Apply", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = YcMuted)
            }
        }
    )
}

private fun formatLevelNum(value: Double, type: IndicatorType): String {
    return if (type == IndicatorType.ZSCORE) {
        String.format(Locale.US, "%.1f", value)
    } else {
        value.roundToInt().toString()
    }
}

private fun crossoverOptionLabel(type: IndicatorType, mode: CrossoverMode): String = when (mode) {
    CrossoverMode.OFF -> "Off"
    CrossoverMode.MA -> "MA Cross (SMA/EMA/WMA)"
    CrossoverMode.PRICE -> when (type) {
        IndicatorType.ICHIMOKU -> "Price × Kijun"
        IndicatorType.PIVOTS -> "Price × Pivot"
        IndicatorType.DONCHIAN -> "Price × Mid"
        else -> "Price Cross"
    }
    CrossoverMode.SIGNAL -> when (type) {
        IndicatorType.TRIPLE_SMA, IndicatorType.TRIPLE_EMA, IndicatorType.TRIPLE_MA -> "Fast × Mid × Slow"
        IndicatorType.MACD -> "MACD × Signal"
        IndicatorType.STOCH, IndicatorType.STOCH_RSI -> "%K × %D"
        IndicatorType.ICHIMOKU -> "Tenkan × Kijun"
        IndicatorType.ADX -> "+DI × -DI"
        IndicatorType.AROON -> "Up × Down"
        IndicatorType.SUPERTREND, IndicatorType.PSAR -> "Trend Flip"
        IndicatorType.VOLUME -> "Vol × Vol MA"
        else -> "Midline Cross"
    }
    CrossoverMode.LEVELS -> when (type) {
        IndicatorType.MACD -> "Zero Line Cross"
        IndicatorType.ADX, IndicatorType.AROON -> "Threshold Cross"
        else -> "OB / OS Cross"
    }
}

@Composable
internal fun IntParameterRow(
    label: String,
    valueText: String,
    onValueChange: (String) -> Unit,
    min: Int,
    max: Int,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(YcCard)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, color = YcInk, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        IconButton(
            onClick = {
                val cur = valueText.toIntOrNull() ?: min
                onValueChange((cur - 1).coerceIn(min, max).toString())
            },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(Icons.Default.Remove, contentDescription = "Decrease $label", tint = YcAccent, modifier = Modifier.size(18.dp))
        }
        OutlinedTextField(
            value = valueText,
            onValueChange = { raw ->
                val filtered = raw.filter { it.isDigit() }.take(3)
                onValueChange(filtered)
            },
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
            modifier = Modifier
                .width(68.dp)
                .testTag(testTag)
        )
        IconButton(
            onClick = {
                val cur = valueText.toIntOrNull() ?: min
                onValueChange((cur + 1).coerceIn(min, max).toString())
            },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Increase $label", tint = YcAccent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun DoubleParameterRow(
    label: String,
    valueText: String,
    onValueChange: (String) -> Unit,
    step: Double,
    min: Double,
    max: Double,
    decimals: Int,
    testTag: String,
    allowNegative: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(YcCard)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, color = YcInk, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        IconButton(
            onClick = {
                val cur = valueText.toDoubleOrNull() ?: min
                val next = (cur - step).coerceIn(min, max)
                onValueChange(String.format(Locale.US, "%.${decimals}f", next))
            },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(Icons.Default.Remove, contentDescription = "Decrease $label", tint = YcAccent, modifier = Modifier.size(18.dp))
        }
        OutlinedTextField(
            value = valueText,
            onValueChange = { raw ->
                val filtered = raw.filter { ch ->
                    ch.isDigit() || ch == '.' || (allowNegative && ch == '-')
                }.take(6)
                onValueChange(filtered)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (allowNegative) KeyboardType.Text else KeyboardType.Decimal
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = YcAccent,
                unfocusedBorderColor = YcLine,
                focusedContainerColor = YcBg,
                unfocusedContainerColor = YcBg,
                focusedTextColor = YcInk,
                unfocusedTextColor = YcInk
            ),
            modifier = Modifier
                .width(78.dp)
                .testTag(testTag)
        )
        IconButton(
            onClick = {
                val cur = valueText.toDoubleOrNull() ?: min
                val next = (cur + step).coerceIn(min, max)
                onValueChange(String.format(Locale.US, "%.${decimals}f", next))
            },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Increase $label", tint = YcAccent, modifier = Modifier.size(18.dp))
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
    onSelectByLine: (() -> Unit)? = null,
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

            if (onSelectByLine != null) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSelectByLine()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("replay_select_by_line_button")
                ) {
                    Text("Select Area by Line on Chart", color = YcAccent, fontWeight = FontWeight.Bold)
                }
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

private data class CandleColorPreset(
    val label: String,
    val bullHex: Long,
    val bearHex: Long
)

private val CANDLE_COLOR_PRESETS = listOf(
    CandleColorPreset("Classic", 0xFF089981L, 0xFFF23645L),
    CandleColorPreset("Emerald / Rose", 0xFF00C853L, 0xFFFF1744L),
    CandleColorPreset("Blue / Pink", 0xFF2962FFL, 0xFFEC407AL),
    CandleColorPreset("Cyan / Amber", 0xFF26C6DAL, 0xFFF5A524L),
    CandleColorPreset("Mono", 0xFFE2E8F0L, 0xFF64748BL)
)

private val CANDLE_SWATCH_PALETTE = listOf(
    0xFF089981L, // TradingView Teal
    0xFF00C853L, // Emerald
    0xFF2962FFL, // Pro Blue
    0xFF26C6DAL, // Cyan
    0xFFF23645L, // TradingView Red
    0xFFFF1744L, // Crimson
    0xFFF5A524L, // Amber
    0xFFEC407AL, // Pink
    0xFFAB47BCL, // Purple
    0xFFE2E8F0L, // Light Slate
    0xFF1E293BL  // Charcoal
)

private val GRID_SWATCH_PALETTE = listOf(
    0L,            // Auto contrast
    0xFF343B4EL,   // Pro Slate
    0xFF475569L,   // Steel
    0xFF2962FFL,   // Blue Accent
    0xFF26C6DAL,   // Cyan
    0xFFF5A524L,   // Amber
    0xFFCBD5E1L    // Light Gray
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChartSettingsSheet(
    settings: ChartSettings,
    chartType: ChartType,
    activeIndicators: List<IndicatorConfig> = emptyList(),
    onUpdateSettings: (ChartSettings) -> Unit,
    onSelectChartType: (ChartType) -> Unit,
    onOpenDrawingPreferences: () -> Unit = {},
    onOpenPanePreferences: (() -> Unit)? = null,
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
                .fillMaxHeight(0.86f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Chart Settings", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = YcInk, modifier = Modifier.weight(1f))
                TextButton(onClick = { onUpdateSettings(ChartSettings(themeMode = settings.themeMode, textScale = settings.textScale)) }) {
                    Text("Reset", color = YcAccent)
                }
            }

            // Theme selector (Dark / White)
            Text("THEME", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AppThemeMode.entries.forEach { mode ->
                    val selected = settings.themeMode == mode
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) YcAccent else YcCard)
                            .border(1.dp, if (selected) YcAccent else YcLine, RoundedCornerShape(10.dp))
                            .clickable { onUpdateSettings(settings.copy(themeMode = mode)) }
                            .padding(vertical = 10.dp)
                            .testTag("settings_theme_${mode.id}")
                    ) {
                        Icon(
                            imageVector = if (mode == AppThemeMode.DARK) Icons.Default.DarkMode else Icons.Default.LightMode,
                            contentDescription = null,
                            tint = if (selected) Color.White else YcMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${mode.label} Theme",
                            color = if (selected) Color.White else YcInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Text("CHART STYLE", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ChartType.entries.forEach { ct ->
                    FilterChipPill(ct.label, ct == chartType) { onSelectChartType(ct) }
                }
            }

            // Candle Color Editor
            Text("CANDLE COLOURS", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(YcCard)
                    .border(1.dp, YcLine, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live mini candle preview + presets
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CandlePreviewBox(
                        bullColor = Color(settings.bullCandleColorHex),
                        bearColor = Color(settings.bearCandleColorHex)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Presets", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            CANDLE_COLOR_PRESETS.forEach { preset ->
                                val active = settings.bullCandleColorHex == preset.bullHex &&
                                    settings.bearCandleColorHex == preset.bearHex
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) YcAccent.copy(alpha = 0.16f) else YcSurface)
                                        .border(1.dp, if (active) YcAccent else YcLine, RoundedCornerShape(8.dp))
                                        .clickable {
                                            onUpdateSettings(
                                                settings.copy(
                                                    bullCandleColorHex = preset.bullHex,
                                                    bearCandleColorHex = preset.bearHex
                                                )
                                            )
                                        }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(preset.bullHex)))
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(preset.bearHex)))
                                    Text(preset.label, color = YcInk, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }

                CandleSwatchRow(
                    label = "Bullish (Up)",
                    selectedHex = settings.bullCandleColorHex,
                    testTagPrefix = "bull_color",
                    onSelect = { hex ->
                        onUpdateSettings(settings.copy(bullCandleColorHex = hex))
                    }
                )

                CandleSwatchRow(
                    label = "Bearish (Down)",
                    selectedHex = settings.bearCandleColorHex,
                    testTagPrefix = "bear_color",
                    onSelect = { hex ->
                        onUpdateSettings(settings.copy(bearCandleColorHex = hex))
                    }
                )
            }

            Text("GRID LINES & CUSTOMIZATION", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(YcCard)
                    .border(1.dp, YcLine, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingToggleRow("Show grid lines", settings.showGrid) {
                    onUpdateSettings(settings.copy(showGrid = it))
                }
                if (settings.showGrid) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChipPill("Horizontal", settings.gridShowHorizontal) {
                            onUpdateSettings(settings.copy(gridShowHorizontal = !settings.gridShowHorizontal))
                        }
                        FilterChipPill("Vertical", settings.gridShowVertical) {
                            onUpdateSettings(settings.copy(gridShowVertical = !settings.gridShowVertical))
                        }
                        FilterChipPill("Solid", !settings.gridDashed) {
                            onUpdateSettings(settings.copy(gridDashed = false))
                        }
                        FilterChipPill("Dashed", settings.gridDashed) {
                            onUpdateSettings(settings.copy(gridDashed = true))
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Grid Visibility", color = YcInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text("${(settings.gridAlpha * 100).roundToInt()}%", color = YcAccent, fontFamily = JetBrainsMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = settings.gridAlpha.coerceIn(0.2f, 1f),
                        onValueChange = { onUpdateSettings(settings.copy(gridAlpha = it)) },
                        valueRange = 0.2f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = YcAccent, activeTrackColor = YcAccent)
                    )

                    Text("Grid Colour", color = YcInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        GRID_SWATCH_PALETTE.forEach { hex ->
                            val selected = settings.gridColorHex == hex
                            val previewColor = if (hex == 0L) Color(0xFF343B4E) else Color(hex)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(previewColor)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) YcAccent else YcLine, CircleShape)
                                    .clickable { onUpdateSettings(settings.copy(gridColorHex = hex)) }
                                    .testTag("grid_color_${hex.toString(16)}")
                            ) {
                                if (hex == 0L) {
                                    Text("A", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                } else if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected grid color",
                                        tint = if (previewColor.luminance() > 0.5f) Color.Black else Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text("TOOLS & PANES", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(YcCard)
                    .border(1.dp, YcLine, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenDrawingPreferences,
                    modifier = Modifier.fillMaxWidth().testTag("settings_open_drawing_prefs")
                ) {
                    Text("Drawing Tool Setup", color = YcAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (activeIndicators.any { !it.isOverlay && it.visible } && onOpenPanePreferences != null) {
                    OutlinedButton(
                        onClick = onOpenPanePreferences,
                        modifier = Modifier.fillMaxWidth().testTag("settings_open_pane_prefs")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = YcAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pane Height, Scale & Appearance", color = YcAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text("CROSSHAIR & AXES", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CrosshairMode.entries.forEach { cm ->
                    FilterChipPill(cm.label, settings.crosshairMode == cm) {
                        onUpdateSettings(settings.copy(crosshairMode = cm))
                    }
                }
            }

            SettingToggleRow("Show left toolbar (landscape)", settings.showLeftRail) {
                onUpdateSettings(settings.copy(showLeftRail = it))
            }
            SettingToggleRow("Candle close countdown", settings.showCountdown) {
                onUpdateSettings(settings.copy(showCountdown = it))
            }
            SettingToggleRow("Logarithmic price scale", settings.logScale) {
                onUpdateSettings(settings.copy(logScale = it))
            }
            SettingToggleRow("Auto-scale price axis", settings.autoScale) {
                onUpdateSettings(settings.copy(autoScale = it))
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CandlePreviewBox(bullColor: Color, bearColor: Color) {
    val bg = YcBg
    val line = YcLine
    Canvas(
        modifier = Modifier
            .size(width = 64.dp, height = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, line, RoundedCornerShape(8.dp))
    ) {
        val w = size.width
        val h = size.height
        // Bull candle
        val bx = w * 0.34f
        drawLine(bullColor, Offset(bx, h * 0.14f), Offset(bx, h * 0.84f), strokeWidth = 2.2f)
        drawRect(bullColor, Offset(bx - 6.dp.toPx(), h * 0.28f), Size(12.dp.toPx(), h * 0.42f))
        // Bear candle
        val rx = w * 0.68f
        drawLine(bearColor, Offset(rx, h * 0.18f), Offset(rx, h * 0.88f), strokeWidth = 2.2f)
        drawRect(bearColor, Offset(rx - 6.dp.toPx(), h * 0.34f), Size(12.dp.toPx(), h * 0.40f))
    }
}

@Composable
internal fun CandleSwatchRow(
    label: String,
    selectedHex: Long,
    testTagPrefix: String,
    onSelect: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = YcInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            CANDLE_SWATCH_PALETTE.forEach { hex ->
                val col = Color(hex)
                val selected = hex == selectedHex
                val checkTint = if (col.luminance() > 0.5f) Color.Black else Color.White
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(col)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) YcAccent else YcLine,
                            shape = CircleShape
                        )
                        .clickable { onSelect(hex) }
                        .testTag("${testTagPrefix}_${hex.toString(16)}")
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected $label color",
                            tint = checkTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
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
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = YcAccent)
        )
    }
}
