package com.example.ui.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MarketStructureConfig
import com.example.model.StructureLabelSize
import com.example.model.StructureLineStyle
import com.example.ui.components.FilterChipPill
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MarketStructureSettingsContent(
    config: MarketStructureConfig,
    onChange: (MarketStructureConfig) -> Unit
) {
    // 1. Internal Structure
    SectionHeaderCard(
        title = "1. INTERNAL STRUCTURE",
        subtitle = "Short-term swing structure (visually lighter than External)"
    )
    SettingToggleRow("Internal CHoCH", config.showInternalChoch) {
        onChange(config.copy(showInternalChoch = it))
    }
    SettingToggleRow("Internal BOS", config.showInternalBos) {
        onChange(config.copy(showInternalBos = it))
    }
    SettingToggleRow("Internal High", config.showInternalHigh) {
        onChange(config.copy(showInternalHigh = it))
    }
    SettingToggleRow("Internal Low", config.showInternalLow) {
        onChange(config.copy(showInternalLow = it))
    }

    Text("INTERNAL LINE STYLE", color = YcMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StructureLineStyle.entries.forEach { style ->
            FilterChipPill(style.label, config.internalLineStyle == style) {
                onChange(config.copy(internalLineStyle = style))
            }
        }
    }

    Text("INTERNAL LABEL SIZE", color = YcMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StructureLabelSize.entries.forEach { sz ->
            FilterChipPill(sz.label, config.internalLabelSize == sz) {
                onChange(config.copy(internalLabelSize = sz))
            }
        }
    }

    IntParameterRow(
        label = "Internal Pivot Length",
        valueText = config.internalSwingLength.toString(),
        onValueChange = { raw ->
            val v = raw.toIntOrNull()?.coerceIn(2, 30) ?: config.internalSwingLength
            onChange(config.copy(internalSwingLength = v))
        },
        min = 2,
        max = 30,
        testTag = "ms_internal_swing_length"
    )

    CandleSwatchRow(
        label = "Internal Bullish (BOS / CHoCH)",
        selectedHex = config.internalBullColorHex,
        testTagPrefix = "ms_int_bull_col",
        onSelect = { onChange(config.copy(internalBullColorHex = it)) }
    )
    CandleSwatchRow(
        label = "Internal Bearish (BOS / CHoCH)",
        selectedHex = config.internalBearColorHex,
        testTagPrefix = "ms_int_bear_col",
        onSelect = { onChange(config.copy(internalBearColorHex = it)) }
    )
    CandleSwatchRow(
        label = "Internal High",
        selectedHex = config.internalHighColorHex,
        testTagPrefix = "ms_int_high_col",
        onSelect = { onChange(config.copy(internalHighColorHex = it)) }
    )
    CandleSwatchRow(
        label = "Internal Low",
        selectedHex = config.internalLowColorHex,
        testTagPrefix = "ms_int_low_col",
        onSelect = { onChange(config.copy(internalLowColorHex = it)) }
    )

    HorizontalDivider(color = YcLine)

    // 2. External Structure
    SectionHeaderCard(
        title = "2. EXTERNAL STRUCTURE",
        subtitle = "Primary swing structure (bold emphasis & bordered tags)"
    )
    SettingToggleRow("External CHoCH", config.showExternalChoch) {
        onChange(config.copy(showExternalChoch = it))
    }
    SettingToggleRow("External BOS", config.showExternalBos) {
        onChange(config.copy(showExternalBos = it))
    }
    SettingToggleRow("External High", config.showExternalHigh) {
        onChange(config.copy(showExternalHigh = it))
    }
    SettingToggleRow("External Low", config.showExternalLow) {
        onChange(config.copy(showExternalLow = it))
    }

    Text("EXTERNAL LINE STYLE", color = YcMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StructureLineStyle.entries.forEach { style ->
            FilterChipPill(style.label, config.externalLineStyle == style) {
                onChange(config.copy(externalLineStyle = style))
            }
        }
    }

    Text("EXTERNAL LABEL SIZE", color = YcMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StructureLabelSize.entries.forEach { sz ->
            FilterChipPill(sz.label, config.externalLabelSize == sz) {
                onChange(config.copy(externalLabelSize = sz))
            }
        }
    }

    IntParameterRow(
        label = "External Pivot Length",
        valueText = config.externalSwingLength.toString(),
        onValueChange = { raw ->
            val v = raw.toIntOrNull()?.coerceIn(6, 60) ?: config.externalSwingLength
            onChange(config.copy(externalSwingLength = v))
        },
        min = 6,
        max = 60,
        testTag = "ms_external_swing_length"
    )

    CandleSwatchRow(
        label = "External Bullish (BOS / CHoCH)",
        selectedHex = config.externalBullColorHex,
        testTagPrefix = "ms_ext_bull_col",
        onSelect = { onChange(config.copy(externalBullColorHex = it)) }
    )
    CandleSwatchRow(
        label = "External Bearish (BOS / CHoCH)",
        selectedHex = config.externalBearColorHex,
        testTagPrefix = "ms_ext_bear_col",
        onSelect = { onChange(config.copy(externalBearColorHex = it)) }
    )
    CandleSwatchRow(
        label = "External High",
        selectedHex = config.externalHighColorHex,
        testTagPrefix = "ms_ext_high_col",
        onSelect = { onChange(config.copy(externalHighColorHex = it)) }
    )
    CandleSwatchRow(
        label = "External Low",
        selectedHex = config.externalLowColorHex,
        testTagPrefix = "ms_ext_low_col",
        onSelect = { onChange(config.copy(externalLowColorHex = it)) }
    )

    HorizontalDivider(color = YcLine)

    // 3. Weekly / Monthly Levels
    SectionHeaderCard(
        title = "3. WEEKLY / MONTHLY LEVELS",
        subtitle = "Higher-timeframe OHLC highs & lows updated live"
    )
    SettingToggleRow("Weekly High", config.showWeeklyHigh) {
        onChange(config.copy(showWeeklyHigh = it))
    }
    SettingToggleRow("Weekly Low", config.showWeeklyLow) {
        onChange(config.copy(showWeeklyLow = it))
    }
    SettingToggleRow("Monthly High", config.showMonthlyHigh) {
        onChange(config.copy(showMonthlyHigh = it))
    }
    SettingToggleRow("Monthly Low", config.showMonthlyLow) {
        onChange(config.copy(showMonthlyLow = it))
    }

    Text("WEEKLY LINE STYLE", color = YcMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StructureLineStyle.entries.forEach { style ->
            FilterChipPill(style.label, config.weeklyLineStyle == style) {
                onChange(config.copy(weeklyLineStyle = style))
            }
        }
    }

    Text("MONTHLY LINE STYLE", color = YcMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StructureLineStyle.entries.forEach { style ->
            FilterChipPill(style.label, config.monthlyLineStyle == style) {
                onChange(config.copy(monthlyLineStyle = style))
            }
        }
    }

    Text("WEEKLY / MONTHLY LABEL SIZE", color = YcMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StructureLabelSize.entries.forEach { sz ->
            FilterChipPill(sz.label, config.htfLabelSize == sz) {
                onChange(config.copy(htfLabelSize = sz))
            }
        }
    }

    CandleSwatchRow(
        label = "Weekly High",
        selectedHex = config.weeklyHighColorHex,
        testTagPrefix = "ms_wh_col",
        onSelect = { onChange(config.copy(weeklyHighColorHex = it)) }
    )
    CandleSwatchRow(
        label = "Weekly Low",
        selectedHex = config.weeklyLowColorHex,
        testTagPrefix = "ms_wl_col",
        onSelect = { onChange(config.copy(weeklyLowColorHex = it)) }
    )
    CandleSwatchRow(
        label = "Monthly High",
        selectedHex = config.monthlyHighColorHex,
        testTagPrefix = "ms_mh_col",
        onSelect = { onChange(config.copy(monthlyHighColorHex = it)) }
    )
    CandleSwatchRow(
        label = "Monthly Low",
        selectedHex = config.monthlyLowColorHex,
        testTagPrefix = "ms_ml_col",
        onSelect = { onChange(config.copy(monthlyLowColorHex = it)) }
    )
}

@Composable
private fun SectionHeaderCard(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(YcCard)
            .border(1.dp, YcAccent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = YcAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Text(subtitle, color = YcMuted, fontSize = 10.5.sp)
    }
}
