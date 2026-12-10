package com.example.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.network.ExchangeCatalogData
import com.example.model.MarketInstrument
import com.example.model.PriceAlert
import com.example.ui.components.AssetBadge
import com.example.ui.components.ChangePercentPill
import com.example.ui.components.ProductTag
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.watchlist.WatchlistRow

@Composable
fun HomeScreen(
    rows: List<WatchlistRow>,
    activeAlerts: List<PriceAlert>,
    onBack: () -> Unit,
    onOpenCharts: () -> Unit,
    onOpenWatchlist: () -> Unit,
    onOpenInstrumentChart: (MarketInstrument) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = modifier.fillMaxSize().background(YcBg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("home_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = YcInk)
                }
                Text("Home overview", color = YcInk, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Welcome hero card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(YcAccent.copy(alpha = 0.25f), YcCard)))
                    .border(1.dp, YcLine, RoundedCornerShape(18.dp))
                    .padding(20.dp)
            ) {
                Text(
                    text = stringResource(R.string.welcome_title),
                    color = YcInk,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.tagline),
                    color = YcMuted,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onOpenCharts,
                    colors = ButtonDefaults.buttonColors(containerColor = YcAccent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("home_open_charts_button")
                ) {
                    Text(stringResource(R.string.open_charts), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Watchlist Preview
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Watchlist",
                    color = YcInk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onOpenWatchlist) {
                    Text("See all", color = YcAccent)
                }
            }
        }

        if (rows.isEmpty()) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, YcLine, RoundedCornerShape(16.dp))
                        .padding(20.dp)
                ) {
                    Text("Your watchlist is empty.", color = YcMuted, fontSize = 13.sp)
                    TextButton(onClick = onOpenWatchlist) {
                        Text("Open Watchlist", color = YcAccent)
                    }
                }
            }
        } else {
            items(rows.take(5), key = { it.entity.id }) { row ->
                val inst = row.instrument
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(YcCard)
                        .border(1.dp, YcLine, RoundedCornerShape(16.dp))
                        .clickable { onOpenInstrumentChart(inst) }
                        .padding(12.dp)
                ) {
                    AssetBadge(inst.base, inst.category, size = 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(inst.symbol, color = YcInk, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            ProductTag(inst.product)
                        }
                        Text(inst.source.label, color = YcMuted, fontSize = 12.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = ExchangeCatalogData.formatPrice(inst.price ?: inst.refPrice, inst.decimals),
                            color = YcInk,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        ChangePercentPill(inst.changePercent)
                    }
                }
            }
        }

        if (activeAlerts.isNotEmpty()) {
            item {
                Text(
                    text = "Active Price Alerts (${activeAlerts.size})",
                    color = YcInk,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(activeAlerts.take(3), key = { it.id }) { al ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(YcCard)
                        .border(1.dp, YcLine, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "${al.symbolLabel} · ${al.condition.label}",
                        color = YcInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = ExchangeCatalogData.formatPrice(al.price, al.decimals),
                        color = YcAccent,
                        fontFamily = JetBrainsMono,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
