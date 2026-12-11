package com.example.ui.components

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.network.ExchangeCatalogData
import com.example.model.ExchangeId
import com.example.model.FeedState
import com.example.model.FeedStatus
import com.example.model.MarketCategory
import com.example.model.MarketInstrument
import com.example.model.ProductType
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcAmber
import com.example.ui.theme.YcAmberBg
import com.example.ui.theme.YcAmberSoft
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstrumentPickerSheet(
    title: String,
    feeds: Map<String, FeedState>,
    allInstruments: Map<String, MarketInstrument>,
    isPickerModeForWatchlist: Boolean,
    memberKeys: Set<String>,
    onRequestFeeds: (List<String>) -> Unit,
    onSelectOrToggle: (MarketInstrument) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var category by remember { mutableStateOf(MarketCategory.CRYPTO) }
    var productFilter by remember { mutableStateOf<ProductType?>(null) }
    var sourceFilter by remember { mutableStateOf<ExchangeId?>(null) }
    var query by remember { mutableStateOf("") }
    var visibleLimit by remember { mutableIntStateOf(40) }

    // Fetch matching feeds when tab or source changes
    val relevantFeeds = remember(category, sourceFilter, productFilter) {
        ExchangeCatalogData.feedDefinitions.filter { def ->
            def.category == category &&
                (sourceFilter == null || def.source == sourceFilter) &&
                (productFilter == null || def.product == productFilter)
        }
    }

    LaunchedEffect(relevantFeeds) {
        val toLoad = relevantFeeds
            .filter { feeds[it.id]?.status == FeedStatus.IDLE }
            .map { it.id }
        if (toLoad.isNotEmpty()) {
            onRequestFeeds(toLoad)
        }
    }

    LaunchedEffect(category, productFilter, sourceFilter, query) {
        visibleLimit = 40
    }

    val filtered = remember(allInstruments, category, productFilter, sourceFilter, query) {
        allInstruments.values
            .filter { inst ->
                inst.category == category &&
                    (productFilter == null || inst.product == productFilter) &&
                    (sourceFilter == null || inst.source == sourceFilter) &&
                    ExchangeCatalogData.matchesQuery(inst, query)
            }
            .sortedWith(
                compareByDescending<MarketInstrument> { it.volumeQuote ?: 0.0 }
                    .thenBy { it.symbol }
            )
    }

    val loadingFeeds = relevantFeeds.count { feeds[it.id]?.status == FeedStatus.LOADING }
    val errorFeeds = relevantFeeds.mapNotNull { def ->
        val st = feeds[def.id]
        if (st?.status == FeedStatus.ERROR && st.errorMessage != null) def.label to st.errorMessage else null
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = YcInk,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    onRequestFeeds(relevantFeeds.map { it.id })
                }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reload feeds", tint = YcAccent)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("picker_close_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close picker", tint = YcMuted)
                }
            }

            // Category tabs: Crypto / Commodities / Indices / Forex / Stocks
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(12.dp))
                    .background(YcCard)
                    .border(1.dp, YcLine, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MarketCategory.entries.forEach { cat ->
                    val selected = category == cat
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) YcAccent else Color.Transparent)
                            .clickable {
                                category = cat
                                productFilter = null
                                sourceFilter = null
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("picker_cat_${cat.name.lowercase()}")
                    ) {
                        Text(
                            text = cat.label,
                            color = if (selected) Color.White else YcMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Search bar supporting .P, .D, exchange names, asset names
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = when (category) {
                            MarketCategory.CRYPTO -> "Search BTC, .P (perp), Options, BingX, CoinDCX…"
                            MarketCategory.COMMODITIES -> "Search XAUUSD, Gold, Silver, Crude Oil…"
                            MarketCategory.INDICES -> "Search NIFTY50, SPX, NDX, SENSEX, DXY…"
                            MarketCategory.FOREX -> "Search EUR/USD, USD/INR, JPY, GBP…"
                            MarketCategory.STOCKS -> "Search AAPL, NVDA, TSLA, RELIANCE, TCS…"
                        },
                        color = YcMuted,
                        fontSize = 13.sp
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = YcMuted) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = YcMuted)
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
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("instrument_search_input")
            )

            if (category == MarketCategory.CRYPTO) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChipPill("All types", productFilter == null) { productFilter = null }
                    listOf(
                        ProductType.SPOT,
                        ProductType.PERPETUAL,
                        ProductType.OPTIONS,
                        ProductType.DOMINANCE
                    ).forEach { pt ->
                        FilterChipPill(pt.label, productFilter == pt) { productFilter = pt }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChipPill("All sources", sourceFilter == null) { sourceFilter = null }
                    listOf(
                        ExchangeId.BINANCE,
                        ExchangeId.BYBIT,
                        ExchangeId.BINGX,
                        ExchangeId.BITGET,
                        ExchangeId.UPBIT,
                        ExchangeId.OKX,
                        ExchangeId.KUCOIN,
                        ExchangeId.COINDCX,
                        ExchangeId.COINSWITCH,
                        ExchangeId.DELTA,
                        ExchangeId.WAZIRX,
                        ExchangeId.ZEBPAY,
                        ExchangeId.MUDREX,
                        ExchangeId.COINMARKETCAP,
                        ExchangeId.COINGECKO,
                        ExchangeId.COINBASE
                    ).forEach { ex ->
                        FilterChipPill(ex.label, sourceFilter == ex) { sourceFilter = ex }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${filtered.size} instruments" + if (loadingFeeds > 0) " · loading $loadingFeeds feed(s)…" else "",
                    color = YcMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
            }

            errorFeeds.take(2).forEach { (label, msg) ->
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$label: $msg",
                    color = YcAmberSoft,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(YcAmberBg)
                        .border(1.dp, YcAmber.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(8.dp)
                )
            }

            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val page = filtered.take(visibleLimit)
                items(page, key = { it.key }) { inst ->
                    val isMember = inst.key in memberKeys
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(YcCard)
                            .border(1.dp, YcLine, RoundedCornerShape(16.dp))
                            .clickable { onSelectOrToggle(inst) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        AssetBadge(inst.base, inst.category, size = 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = inst.symbol,
                                    color = YcInk,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                ProductTag(inst.product)
                            }
                            Text(
                                text = "${inst.source.label} · ${inst.name}",
                                color = YcMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = ExchangeCatalogData.formatPrice(inst.price ?: inst.refPrice, inst.decimals),
                                color = YcInk,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            ChangePercentPill(inst.changePercent)
                        }
                        if (isPickerModeForWatchlist) {
                            Spacer(Modifier.width(10.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isMember) YcAccent else YcSurface)
                                    .border(1.dp, if (isMember) YcAccent else YcLine, CircleShape)
                            ) {
                                Icon(
                                    imageVector = if (isMember) Icons.Default.Check else Icons.Default.Add,
                                    contentDescription = if (isMember) "Remove from watchlist" else "Add to watchlist",
                                    tint = if (isMember) Color.White else YcAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (filtered.size > visibleLimit) {
                    item {
                        TextButton(
                            onClick = { visibleLimit += 40 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Show more (${filtered.size - visibleLimit} left)",
                                color = YcAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) YcAccent else YcSurface)
            .border(1.dp, if (selected) YcAccent else YcLine, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else YcMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
