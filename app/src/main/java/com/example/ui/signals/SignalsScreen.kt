package com.example.ui.signals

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.network.ExchangeCatalogData
import com.example.model.MarketInstrument
import com.example.model.SignalBias
import com.example.model.TechnicalSignal
import com.example.model.Timeframe
import com.example.ui.components.ChangePercentPill
import com.example.ui.components.FilterChipPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcAmber
import com.example.ui.theme.YcAmberBg
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcCardElevated
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YcNegBg
import com.example.ui.theme.YcPos
import com.example.ui.theme.YcPosBg

@Composable
fun SignalsScreen(
    viewModel: SignalsViewModel,
    onOpenChart: (MarketInstrument) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val bullishCount = state.signals.count { it.bias == SignalBias.BULLISH }
    val bearishCount = state.signals.count { it.bias == SignalBias.BEARISH }
    val neutralCount = state.signals.count { it.bias == SignalBias.NEUTRAL }
    val anySimulated = state.signals.any { it.isSimulated }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(YcBg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Overview & Signals",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = YcInk
                    )
                    Text(
                        text = "Technical structure, momentum & breakout scan",
                        color = YcMuted,
                        fontSize = 12.sp
                    )
                }
                IconButton(
                    onClick = { viewModel.scanSignals() },
                    modifier = Modifier.testTag("signals_refresh_button")
                ) {
                    if (state.loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = YcAccent, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Rescan signals", tint = YcAccent)
                    }
                }
            }
        }

        // Overview / Signals segmented tabs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(YcCard)
                    .border(1.dp, YcLine, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SignalsTab.entries.forEach { tab ->
                    val selected = state.activeTab == tab
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) YcAccent else Color.Transparent)
                            .clickable { viewModel.setTab(tab) }
                            .padding(vertical = 8.dp)
                            .testTag("signals_tab_${tab.name.lowercase()}")
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) Color.White else YcMuted,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Timeframe selector
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(Timeframe.TF_15M, Timeframe.TF_1H, Timeframe.TF_4H, Timeframe.TF_1D).forEach { tf ->
                    FilterChipPill(tf.label, state.timeframe == tf) {
                        viewModel.setTimeframe(tf)
                    }
                }
            }
        }

        if (state.activeTab == SignalsTab.OVERVIEW) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BiasSummaryCard("Bullish", bullishCount, YcPos, YcPosBg, Modifier.weight(1f))
                    BiasSummaryCard("Bearish", bearishCount, YcNeg, YcNegBg, Modifier.weight(1f))
                    BiasSummaryCard("Neutral", neutralCount, YcMuted, YcCardElevated, Modifier.weight(1f))
                }
            }

            items(state.signals, key = { "ov_${it.instrument.key}" }) { sig ->
                OverviewSignalCard(sig, onClick = { onOpenChart(sig.instrument) })
            }
        } else {
            items(state.signals, key = { "sig_${it.instrument.key}" }) { sig ->
                DetailedSignalCard(sig, onClick = { onOpenChart(sig.instrument) })
            }
        }

        if (anySimulated) {
            item {
                Text(
                    text = "Some instruments use simulated prices because their live feed is unreachable.",
                    color = YcAmber,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(YcAmberBg)
                        .padding(12.dp)
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.disclaimer_signals),
                color = YcMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(bottom = 72.dp)
            )
        }
    }
}

@Composable
private fun BiasSummaryCard(
    label: String,
    count: Int,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, YcLine, RoundedCornerShape(14.dp))
            .padding(vertical = 12.dp)
    ) {
        Text(text = count.toString(), color = fg, fontFamily = JetBrainsMono, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(text = label, color = YcMuted, fontSize = 11.sp)
    }
}

@Composable
private fun OverviewSignalCard(
    sig: TechnicalSignal,
    onClick: () -> Unit
) {
    val biasColor = when (sig.bias) {
        SignalBias.BULLISH -> YcPos
        SignalBias.BEARISH -> YcNeg
        SignalBias.NEUTRAL -> YcMuted
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(YcCard)
            .border(1.dp, YcLine, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = sig.instrument.symbol,
                color = YcInk,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = ExchangeCatalogData.formatPrice(sig.price, sig.instrument.decimals),
                color = YcInk,
                fontFamily = JetBrainsMono,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(8.dp))
            ChangePercentPill(sig.changePct)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = biasColor, fontWeight = FontWeight.Bold)) {
                    append(sig.bias.label)
                }
                append(". ")
                append(sig.reasons.take(3).joinToString(". "))
                append(".")
            },
            color = YcMuted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun DetailedSignalCard(
    sig: TechnicalSignal,
    onClick: () -> Unit
) {
    val (fg, bg) = when (sig.bias) {
        SignalBias.BULLISH -> YcPos to YcPosBg
        SignalBias.BEARISH -> YcNeg to YcNegBg
        SignalBias.NEUTRAL -> YcMuted to YcCardElevated
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(YcCard)
            .border(1.dp, YcLine, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sig.instrument.symbol,
                    color = YcInk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = ExchangeCatalogData.formatPrice(sig.price, sig.instrument.decimals),
                        color = YcInk,
                        fontFamily = JetBrainsMono,
                        fontSize = 12.sp
                    )
                    ChangePercentPill(sig.changePct)
                }
            }
            Text(
                text = sig.signalLabel,
                color = fg,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(bg)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Confidence ${sig.confidence}%",
                color = YcMuted,
                fontSize = 11.sp
            )
            LinearProgressIndicator(
                progress = { sig.confidence / 100f },
                color = fg,
                trackColor = Color.White.copy(alpha = 0.08f),
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            sig.rsi?.let { SignalChip("RSI ${it.toInt()}") }
            SignalChip("MACD ${if ((sig.macdHist ?: 0.0) >= 0) "▲" else "▼"}")
            SignalChip("Trend ${if (sig.ema20 > sig.ema50) "Up" else "Down"}")
            sig.atrPct?.let { SignalChip("Volatility ${"%.1f".format(it)}%") }
            if (sig.isSimulated) {
                Text(
                    text = "Simulated data",
                    color = YcAmber,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(YcAmberBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SignalChip(label: String) {
    Text(
        text = label,
        color = YcMuted,
        fontSize = 11.sp,
        fontFamily = JetBrainsMono,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
