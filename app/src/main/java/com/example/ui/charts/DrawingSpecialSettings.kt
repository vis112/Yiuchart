package com.example.ui.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.network.ExchangeCatalogData
import com.example.model.ChartDrawing
import com.example.model.ChartPoint
import com.example.model.DrawingTool
import com.example.model.FibLevelConfig
import com.example.model.FibSettingsConfig
import com.example.model.PositionSettingsConfig
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YcPos
import java.util.Locale
import kotlin.math.abs

private val FIB_LEVEL_COLORS = listOf(
    0xFF929DADL,
    0xFFF23645L,
    0xFFF5A524L,
    0xFF089981L,
    0xFF26C6DAL,
    0xFF2962FFL,
    0xFFAB47BCL,
    0xFFEC407AL,
    0xFFE2E8F0L
)

private val POS_ENTRY_COLORS = listOf(
    0L,
    0xFFE2E8F0L,
    0xFF2962FFL,
    0xFFF5A524L,
    0xFF26C6DAL,
    0xFF64748BL
)

private val POS_ENTRY_WIDTH_OPTIONS = listOf(0.5f, 1f, 2f, 3f, 4f, 6f)

@Composable
fun FibToolSettingsSection(
    drawing: ChartDrawing,
    onUpdate: (ChartDrawing) -> Unit
) {
    val cfg = drawing.resolvedFibConfig()
    val isTime = drawing.tool == DrawingTool.FIB_TIME
    val isChannel = drawing.tool == DrawingTool.FIB_CHANNEL
    val isRetOrExt = drawing.tool == DrawingTool.FIB_RET || drawing.tool == DrawingTool.FIB_EXT

    var newRatioText by remember(drawing.id) { mutableStateOf("") }
    var editingColorIndex by remember(drawing.id) { mutableIntStateOf(-1) }

    fun updateFib(next: FibSettingsConfig) {
        onUpdate(drawing.copy(fibConfig = next))
    }

    HorizontalDivider(color = YcLine)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "FIBONACCI OPTIONS",
            color = YcMuted,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
        TextButton(
            onClick = { updateFib(FibSettingsConfig.defaultFor(drawing.tool)) },
            modifier = Modifier.testTag("fib_reset_levels")
        ) {
            Icon(Icons.Default.RestartAlt, contentDescription = null, tint = YcAccent, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(3.dp))
            Text("Reset Levels", color = YcAccent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (isRetOrExt) {
            FibToggleRow("Show prices", cfg.showPrices, "fib_toggle_prices") {
                updateFib(cfg.copy(showPrices = it))
            }
        }
        FibToggleRow(if (isTime) "Show zone numbers" else "Show levels / ratios", cfg.showRatios, "fib_toggle_ratios") {
            updateFib(cfg.copy(showRatios = it))
        }
        if (!isTime) {
            FibToggleRow("Display as percent (%)", cfg.labelsAsPercent, "fib_toggle_percent") {
                updateFib(cfg.copy(labelsAsPercent = it))
            }
            FibToggleRow("Labels on right", cfg.labelsOnRight, "fib_toggle_labels_right") {
                updateFib(cfg.copy(labelsOnRight = it))
            }
        }
        if (isRetOrExt) {
            FibToggleRow("Reverse levels", cfg.reverse, "fib_toggle_reverse") {
                updateFib(cfg.copy(reverse = it))
            }
        }
        FibToggleRow("Anchor trend line", cfg.showTrendLine, "fib_toggle_trendline") {
            updateFib(cfg.copy(showTrendLine = it))
        }
        FibToggleRow("Background fill", cfg.showBackground, "fib_toggle_bg") {
            updateFib(cfg.copy(showBackground = it))
        }
        FibToggleRow("Use single color", cfg.useSingleColor, "fib_toggle_single_color") {
            updateFib(cfg.copy(useSingleColor = it))
        }
    }

    HorizontalDivider(color = YcLine)
    Text(
        text = if (isTime) "FIB TIME ZONES (${cfg.levels.size})" else "FIB LEVELS (${cfg.levels.size})",
        color = YcMuted,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp
    )

    val quickPresets = if (isTime) {
        listOf(1.0, 2.0, 3.0, 5.0, 8.0, 13.0, 21.0, 34.0, 55.0, 89.0)
    } else {
        listOf(-0.272, 0.236, 0.382, 0.5, 0.618, 0.786, 1.0, 1.272, 1.414, 1.618, 2.618)
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        quickPresets.forEach { preset ->
            val exists = cfg.levels.any { abs(it.ratio - preset) < 1e-4 }
            val lbl = formatPresetNum(preset)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (exists) YcAccent.copy(alpha = 0.16f) else YcBg)
                    .border(1.dp, if (exists) YcAccent else YcLine, RoundedCornerShape(6.dp))
                    .clickable {
                        if (!exists) {
                            val nextLevels = (cfg.levels + FibLevelConfig(preset, true, drawing.colorHex))
                                .sortedBy { it.ratio }
                            updateFib(cfg.copy(levels = nextLevels))
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (exists) lbl else "+$lbl",
                    color = if (exists) YcAccent else YcInk,
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    // Custom level add row
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = newRatioText,
            onValueChange = { newRatioText = it },
            placeholder = { Text(if (isTime) "Add zone (e.g. 55)" else "Add ratio (e.g. 0.886)", color = YcMuted, fontSize = 10.5.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = YcInk,
                unfocusedTextColor = YcInk,
                focusedBorderColor = YcAccent,
                unfocusedBorderColor = YcLine
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("fib_add_ratio_input")
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .background(YcAccent)
                .clickable {
                    val parsed = newRatioText.trim().toDoubleOrNull()
                    if (parsed != null && parsed.isFinite()) {
                        val nextColor = FIB_LEVEL_COLORS[cfg.levels.size % FIB_LEVEL_COLORS.size]
                        val updated = (cfg.levels.filterNot { abs(it.ratio - parsed) < 1e-4 } +
                            FibLevelConfig(parsed, true, nextColor))
                            .sortedBy { it.ratio }
                        updateFib(cfg.copy(levels = updated))
                        newRatioText = ""
                    }
                }
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag("fib_add_ratio_button")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(Icons.Default.Add, contentDescription = "Add Fib level", tint = Color.White, modifier = Modifier.size(15.dp))
                Text("Add", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // Existing levels list
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        cfg.levels.forEachIndexed { idx, lvl ->
            var ratioDraft by remember(drawing.id, idx, lvl.ratio) {
                mutableStateOf(formatPresetNum(lvl.ratio))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(YcCard)
                    .border(0.8.dp, YcLine, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Enable/Disable toggle
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (lvl.enabled) YcAccent else YcBg)
                            .border(1.dp, if (lvl.enabled) YcAccent else YcLine, RoundedCornerShape(5.dp))
                            .clickable {
                                val next = cfg.levels.mapIndexed { i, item ->
                                    if (i == idx) item.copy(enabled = !item.enabled) else item
                                }
                                updateFib(cfg.copy(levels = next))
                            }
                            .testTag("fib_level_toggle_$idx")
                    ) {
                        if (lvl.enabled) {
                            Icon(Icons.Default.Check, contentDescription = "Enabled", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }

                    // Color swatch dot
                    val lvlColor = if (cfg.useSingleColor) drawing.colorHex else lvl.colorHex
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color(lvlColor))
                            .border(1.2.dp, if (editingColorIndex == idx) YcInk else YcLine, CircleShape)
                            .clickable(enabled = !cfg.useSingleColor) {
                                editingColorIndex = if (editingColorIndex == idx) -1 else idx
                            }
                            .testTag("fib_level_color_$idx")
                    ) {}

                    OutlinedTextField(
                        value = ratioDraft,
                        onValueChange = { raw ->
                            ratioDraft = raw
                            val parsed = raw.trim().toDoubleOrNull()
                            if (parsed != null && parsed.isFinite()) {
                                val next = cfg.levels.mapIndexed { i, item ->
                                    if (i == idx) item.copy(ratio = parsed) else item
                                }
                                updateFib(cfg.copy(levels = next))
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

                    if (cfg.levels.size > 1) {
                        IconButton(
                            onClick = {
                                val next = cfg.levels.filterIndexed { i, _ -> i != idx }
                                if (editingColorIndex == idx) editingColorIndex = -1
                                updateFib(cfg.copy(levels = next))
                            },
                            modifier = Modifier.testTag("fib_level_delete_$idx")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Remove level", tint = YcNeg, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (editingColorIndex == idx && !cfg.useSingleColor) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FIB_LEVEL_COLORS.forEach { hex ->
                            val selected = hex == lvl.colorHex
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .border(if (selected) 2.dp else 0.dp, if (selected) YcInk else Color.Transparent, CircleShape)
                                    .clickable {
                                        val next = cfg.levels.mapIndexed { i, item ->
                                            if (i == idx) item.copy(colorHex = hex) else item
                                        }
                                        updateFib(cfg.copy(levels = next))
                                        editingColorIndex = -1
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(15.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(0.6.dp, YcLine, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PositionToolSettingsSection(
    drawing: ChartDrawing,
    decimals: Int,
    onUpdate: (ChartDrawing) -> Unit
) {
    val g = drawing.resolvedPositionGeometry()
    val pCfg = drawing.resolvedPositionConfig()
    val isLong = g.isLong
    val safeDec = decimals.coerceIn(0, 8)

    fun fmtPlainPrice(v: Double): String = String.format(Locale.US, "%.${safeDec}f", v)

    var entryText by remember(drawing.id) { mutableStateOf(fmtPlainPrice(g.entryPrice)) }
    var targetText by remember(drawing.id) { mutableStateOf(fmtPlainPrice(g.targetPrice)) }
    var stopText by remember(drawing.id) { mutableStateOf(fmtPlainPrice(g.stopPrice)) }
    var accountText by remember(drawing.id) { mutableStateOf(formatPresetNum(pCfg.accountSize)) }
    var riskPctText by remember(drawing.id) { mutableStateOf(formatPresetNum(pCfg.riskPercent)) }
    var defaultRrText by remember(drawing.id) { mutableStateOf(formatPresetNum(pCfg.defaultRiskReward)) }

    androidx.compose.runtime.LaunchedEffect(g.entryPrice) {
        val parsed = entryText.replace(",", "").trim().toDoubleOrNull()
        if (parsed == null || abs(parsed - g.entryPrice) > 1e-9) {
            entryText = fmtPlainPrice(g.entryPrice)
        }
    }
    androidx.compose.runtime.LaunchedEffect(g.targetPrice) {
        val parsed = targetText.replace(",", "").trim().toDoubleOrNull()
        if (parsed == null || abs(parsed - g.targetPrice) > 1e-9) {
            targetText = fmtPlainPrice(g.targetPrice)
        }
    }
    androidx.compose.runtime.LaunchedEffect(g.stopPrice) {
        val parsed = stopText.replace(",", "").trim().toDoubleOrNull()
        if (parsed == null || abs(parsed - g.stopPrice) > 1e-9) {
            stopText = fmtPlainPrice(g.stopPrice)
        }
    }

    fun applyPrices(newEntry: Double, newTarget: Double, newStop: Double) {
        val e = newEntry.coerceAtLeast(1e-8)
        val minGap = (e * 0.0005).coerceAtLeast(1e-8)
        val t = if (isLong) newTarget.coerceAtLeast(e + minGap) else newTarget.coerceIn(1e-8, (e - minGap).coerceAtLeast(1e-8))
        val s = if (isLong) newStop.coerceIn(1e-8, (e - minGap).coerceAtLeast(1e-8)) else newStop.coerceAtLeast(e + minGap)
        val p0Time = drawing.points.getOrNull(0)?.timeMs
        val p1Time = drawing.points.getOrNull(1)?.timeMs
        onUpdate(
            drawing.copy(
                points = listOf(
                    ChartPoint(g.leftBar, e, p0Time),
                    ChartPoint(g.rightBar, t, p1Time),
                    ChartPoint(g.rightBar, s, p1Time)
                )
            )
        )
    }

    fun updatePosCfg(next: PositionSettingsConfig) {
        onUpdate(drawing.copy(positionConfig = next))
    }

    val riskAmt = pCfg.accountSize * (pCfg.riskPercent / 100.0)
    val qty = if (g.risk > 1e-12) riskAmt / g.risk else 0.0
    val rewardAmt = qty * g.reward

    HorizontalDivider(color = YcLine)
    Text(
        text = if (isLong) "LONG POSITION RISK & TARGETS" else "SHORT POSITION RISK & TARGETS",
        color = YcMuted,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp
    )

    // Summary stats card
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(YcCard)
            .border(0.8.dp, YcLine, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column {
            Text("R:R Ratio", color = YcMuted, fontSize = 9.sp)
            Text(
                text = "1 : ${"%.2f".format(g.riskReward)}",
                color = YcInk,
                fontFamily = JetBrainsMono,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Target P&L", color = YcMuted, fontSize = 9.sp)
            Text(
                text = "+$${"%.0f".format(rewardAmt)} (${"%+.2f".format(g.targetPct)}%)",
                color = Color(pCfg.profitColorHex),
                fontFamily = JetBrainsMono,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "+${com.example.model.PositionGeometry.formatPips(g.rewardPips(safeDec))}p · +${com.example.model.PositionGeometry.formatPoints(g.rewardPoints(safeDec))}pts",
                color = Color(pCfg.profitColorHex).copy(alpha = 0.85f),
                fontFamily = JetBrainsMono,
                fontSize = 9.sp
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("Risk ($)", color = YcMuted, fontSize = 9.sp)
            Text(
                text = "-$${"%.0f".format(riskAmt)} (${"%+.2f".format(g.stopPct)}%)",
                color = Color(pCfg.stopColorHex),
                fontFamily = JetBrainsMono,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "-${com.example.model.PositionGeometry.formatPips(g.riskPips(safeDec))}p · -${com.example.model.PositionGeometry.formatPoints(g.riskPoints(safeDec))}pts",
                color = Color(pCfg.stopColorHex).copy(alpha = 0.85f),
                fontFamily = JetBrainsMono,
                fontSize = 9.sp
            )
        }
    }

    // Entry / Take Profit / Stop Loss inputs
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PositionPriceField(
            label = "Entry Price",
            value = entryText,
            accent = if (pCfg.entryColorHex != 0L) Color(pCfg.entryColorHex) else YcInk,
            testTag = "pos_entry_price_input"
        ) { raw ->
            entryText = raw
            raw.replace(",", "").trim().toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }?.let { v ->
                applyPrices(v, g.targetPrice, g.stopPrice)
            }
        }
        PositionPriceField(
            label = "Take Profit",
            value = targetText,
            accent = Color(pCfg.profitColorHex),
            testTag = "pos_tp_price_input"
        ) { raw ->
            targetText = raw
            raw.replace(",", "").trim().toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }?.let { v ->
                applyPrices(g.entryPrice, v, g.stopPrice)
            }
        }
        PositionPriceField(
            label = "Stop Loss",
            value = stopText,
            accent = Color(pCfg.stopColorHex),
            testTag = "pos_sl_price_input"
        ) { raw ->
            stopText = raw
            raw.replace(",", "").trim().toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }?.let { v ->
                applyPrices(g.entryPrice, g.targetPrice, v)
            }
        }
    }

    HorizontalDivider(color = YcLine)
    Text(
        text = "ACCOUNT & SIZING",
        color = YcMuted,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Account ($)", color = YcMuted, fontSize = 9.5.sp)
            OutlinedTextField(
                value = accountText,
                onValueChange = { raw ->
                    accountText = raw
                    raw.trim().toDoubleOrNull()?.takeIf { it >= 1.0 && it.isFinite() }?.let { v ->
                        updatePosCfg(pCfg.copy(accountSize = v))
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
                modifier = Modifier.fillMaxWidth().testTag("pos_account_input")
            )
        }
        Column(modifier = Modifier.weight(0.75f)) {
            Text("Risk %", color = YcMuted, fontSize = 9.5.sp)
            OutlinedTextField(
                value = riskPctText,
                onValueChange = { raw ->
                    riskPctText = raw
                    raw.trim().toDoubleOrNull()?.takeIf { it in 0.05..100.0 }?.let { v ->
                        updatePosCfg(pCfg.copy(riskPercent = v))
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
                modifier = Modifier.fillMaxWidth().testTag("pos_risk_pct_input")
            )
        }
        Column(modifier = Modifier.weight(0.75f)) {
            Text("Init R:R", color = YcMuted, fontSize = 9.5.sp)
            OutlinedTextField(
                value = defaultRrText,
                onValueChange = { raw ->
                    defaultRrText = raw
                    raw.trim().toDoubleOrNull()?.takeIf { it in 0.2..20.0 }?.let { v ->
                        updatePosCfg(pCfg.copy(defaultRiskReward = v))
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
                modifier = Modifier.fillMaxWidth().testTag("pos_default_rr_input")
            )
        }
    }

    HorizontalDivider(color = YcLine)
    Text(
        text = "ZONE COLORS & LABELS",
        color = YcMuted,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp
    )
    PositionColorRow("Profit Zone", pCfg.profitColorHex, FIB_LEVEL_COLORS) {
        updatePosCfg(pCfg.copy(profitColorHex = it))
    }
    PositionColorRow("Stop Zone", pCfg.stopColorHex, FIB_LEVEL_COLORS) {
        updatePosCfg(pCfg.copy(stopColorHex = it))
    }
    PositionColorRow("Entry Line", pCfg.entryColorHex, POS_ENTRY_COLORS) {
        updatePosCfg(pCfg.copy(entryColorHex = it))
    }
    FibToggleRow("Show entry line", pCfg.showEntryLine, "pos_toggle_entry_line") {
        updatePosCfg(pCfg.copy(showEntryLine = it))
    }
    if (pCfg.showEntryLine) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Entry Line Thickness", color = YcMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                POS_ENTRY_WIDTH_OPTIONS.forEach { w ->
                    val active = abs(pCfg.entryLineWidth - w) < 0.2f
                    val label = if (w % 1f == 0f) "${w.toInt()}px" else "${w}px"
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (active) YcAccent.copy(alpha = 0.2f) else YcBg)
                            .border(1.dp, if (active) YcAccent else YcLine, RoundedCornerShape(7.dp))
                            .clickable { updatePosCfg(pCfg.copy(entryLineWidth = w)) }
                            .padding(vertical = 6.dp)
                            .testTag("pos_entry_width_$label")
                    ) {
                        Text(
                            text = label,
                            color = if (active) YcAccent else YcInk,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }

    FibToggleRow("Always show value details", pCfg.alwaysShowDetails, "pos_toggle_always_details") { checked ->
        onUpdate(
            drawing.copy(
                showLabels = if (checked) true else drawing.showLabels,
                positionConfig = pCfg.copy(alwaysShowDetails = checked)
            )
        )
    }
    FibToggleRow("Show TP / SL price tags", pCfg.showTargetStopTags, "pos_toggle_tp_sl_tags") {
        updatePosCfg(pCfg.copy(showTargetStopTags = it))
    }
    FibToggleRow("Compact labels", pCfg.compactStats, "pos_toggle_compact") {
        updatePosCfg(pCfg.copy(compactStats = it))
    }
}

@Composable
private fun FibToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, color = YcInk, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = YcAccent),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PositionPriceField(
    label: String,
    value: String,
    accent: Color,
    testTag: String,
    onValueChange: (String) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = label,
            color = YcMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(72.dp)
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = YcInk,
                unfocusedTextColor = YcInk,
                focusedBorderColor = accent,
                unfocusedBorderColor = YcLine
            ),
            modifier = Modifier.weight(1f).testTag(testTag)
        )
    }
}

@Composable
private fun PositionColorRow(
    label: String,
    selectedHex: Long,
    colors: List<Long>,
    onSelect: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = YcMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            colors.forEach { hex ->
                val selected = hex == selectedHex
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(22.dp)
                        .clip(CircleShape)
                        .border(if (selected) 2.dp else 0.dp, if (selected) YcInk else Color.Transparent, CircleShape)
                        .clickable { onSelect(hex) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (hex == 0L) YcInk.copy(alpha = 0.7f) else Color(hex))
                            .border(0.8.dp, YcLine, CircleShape)
                    )
                }
            }
        }
    }
}

private fun formatPresetNum(v: Double): String {
    val raw = String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')
    return if (raw == "-0") "0" else raw
}
