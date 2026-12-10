package com.example.ui.watchlist

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.network.ExchangeCatalogData
import com.example.data.repository.WatchlistActionResult
import com.example.model.MarketCategory
import com.example.model.MarketInstrument
import com.example.ui.components.AssetBadge
import com.example.ui.components.ChangePercentPill
import com.example.ui.components.FeedStatusBadge
import com.example.ui.components.FilterChipPill
import com.example.ui.components.InstrumentPickerSheet
import com.example.ui.components.ProductTag
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcCardElevated
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YcSurface
import kotlinx.coroutines.launch

@Composable
fun WatchlistScreen(
    viewModel: WatchlistViewModel,
    onOpenChart: (MarketInstrument) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val feeds by viewModel.feeds.collectAsStateWithLifecycle()
    val allInstruments by viewModel.allInstruments.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var expandedKey by remember { mutableStateOf<String?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize().background(YcBg)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Watchlist",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = YcInk,
                        modifier = Modifier.weight(1f)
                    )
                    FeedStatusBadge(state.feedsUp, state.feedsError, state.feedsTotal)
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { showPicker = true },
                        colors = ButtonDefaults.buttonColors(containerColor = YcAccent, contentColor = Color.White),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("watchlist_add_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(
                        onClick = { viewModel.refreshNow() },
                        modifier = Modifier.testTag("watchlist_refresh_button")
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Refresh live prices",
                            tint = if (state.refreshing) YcAccent else YcMuted
                        )
                    }
                }
            }

            // Watchlist selector tabs + New list
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    state.lists.forEach { wl ->
                        val selected = wl.id == state.activeList?.id
                        FilterChipPill(
                            label = "${wl.name} (${wl.items.size})",
                            selected = selected,
                            onClick = { viewModel.selectWatchlist(wl.id) }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.dp, YcAccent.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                            .clickable { showCreateDialog = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("new_watchlist_button")
                    ) {
                        Text(
                            text = "+ New list",
                            color = YcAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Active list bar + Rename/Delete + Sort
            state.activeList?.let { active ->
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = active.name,
                                color = YcInk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${active.items.size} instrument${if (active.items.size == 1) "" else "s"}",
                                color = YcMuted,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = { showRenameDialog = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename watchlist", tint = YcMuted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete watchlist", tint = YcMuted, modifier = Modifier.size(18.dp))
                        }
                        Box {
                            TextButton(onClick = { showSortMenu = true }) {
                                Text(state.sort.label, color = YcAccent, fontSize = 12.sp)
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                containerColor = YcCardElevated
                            ) {
                                WatchlistSort.entries.forEach { srt ->
                                    DropdownMenuItem(
                                        text = { Text(srt.label, color = YcInk, fontSize = 13.sp) },
                                        onClick = {
                                            viewModel.setSort(srt)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Search & Category filter chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        singleLine = true,
                        placeholder = { Text("Filter watchlist…", color = YcMuted, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = YcMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = YcAccent,
                            unfocusedBorderColor = YcLine,
                            focusedContainerColor = YcSurface,
                            unfocusedContainerColor = YcSurface,
                            focusedTextColor = YcInk,
                            unfocusedTextColor = YcInk
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("watchlist_filter_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChipPill("All", state.categoryFilter == null) { viewModel.setCategoryFilter(null) }
                        MarketCategory.entries.forEach { cat ->
                            FilterChipPill(cat.label, state.categoryFilter == cat) { viewModel.setCategoryFilter(cat) }
                        }
                    }
                }
            }

            // Empty or Instrument Rows
            if (state.rows.isEmpty()) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, YcLine, RoundedCornerShape(18.dp))
                            .padding(28.dp)
                    ) {
                        Text(
                            text = if (state.searchQuery.isNotBlank()) {
                                "No instruments match \"${state.searchQuery.trim()}\"."
                            } else {
                                "This watchlist is empty. Tap + Add to browse Binance, Bybit, BingX, CoinDCX, Delta India, ZebPay, CoinSwitch, WazirX, Commodities, Indices, Forex, and Stocks."
                            },
                            color = YcMuted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { showPicker = true },
                            colors = ButtonDefaults.buttonColors(containerColor = YcAccent)
                        ) {
                            Text("Add instruments", color = Color.White)
                        }
                    }
                }
            } else {
                items(state.rows, key = { it.entity.id }) { row ->
                    val inst = row.instrument
                    val expanded = expandedKey == row.entity.instrumentKey
                    WatchlistInstrumentCard(
                        instrument = inst,
                        expanded = expanded,
                        onClick = {
                            expandedKey = if (expanded) null else row.entity.instrumentKey
                        },
                        onOpenChart = { onOpenChart(inst) },
                        onRemove = { viewModel.removeRow(row) }
                    )
                }

                item {
                    Text(
                        text = stringResource(R.string.disclaimer_prices),
                        color = YcMuted,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 15.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }

        // Undo snackbar
        AnimatedVisibility(
            visible = state.undoItem != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            state.undoItem?.let { removed ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(YcCardElevated)
                        .border(1.dp, YcLine, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Removed ${removed.symbol}",
                        color = YcInk,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.undoRemove() }) {
                        Text("Undo", color = YcAccent, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { viewModel.dismissUndo() }) {
                        Text("Dismiss", color = YcMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    // Instrument Picker Modal
    if (showPicker) {
        val activeMembers = state.activeList?.items?.map { it.instrumentKey }?.toSet().orEmpty()
        InstrumentPickerSheet(
            title = "Add to \"${state.activeList?.name ?: "Watchlist"}\"",
            feeds = feeds,
            allInstruments = allInstruments,
            isPickerModeForWatchlist = true,
            memberKeys = activeMembers,
            onRequestFeeds = { viewModel.requestFeeds(it) },
            onSelectOrToggle = { inst ->
                viewModel.toggleInstrumentInActiveList(inst, inst.key in activeMembers)
            },
            onDismiss = { showPicker = false }
        )
    }

    // Create / Rename Watchlist Dialog
    if (showCreateDialog || showRenameDialog) {
        val isRename = showRenameDialog
        var nameInput by remember(isRename, state.activeList?.name) {
            mutableStateOf(if (isRename) state.activeList?.name.orEmpty() else "")
        }
        var errMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = {
                showCreateDialog = false
                showRenameDialog = false
            },
            containerColor = YcCardElevated,
            titleContentColor = YcInk,
            title = { Text(if (isRename) "Rename watchlist" else "New watchlist", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = {
                            nameInput = it.take(30)
                            errMsg = null
                        },
                        singleLine = true,
                        placeholder = { Text("e.g. Majors, Perps, FX", color = YcMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = YcAccent,
                            unfocusedBorderColor = YcLine,
                            focusedTextColor = YcInk,
                            unfocusedTextColor = YcInk
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    errMsg?.let { Text(it, color = YcNeg, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val res = if (isRename && state.activeList != null) {
                                viewModel.renameWatchlist(state.activeList!!.id, nameInput)
                            } else {
                                viewModel.createWatchlist(nameInput)
                            }
                            when (res) {
                                is WatchlistActionResult.Ok -> {
                                    showCreateDialog = false
                                    showRenameDialog = false
                                }
                                is WatchlistActionResult.Error -> errMsg = res.message
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = YcAccent)
                ) {
                    Text(if (isRename) "Save" else "Create", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateDialog = false
                    showRenameDialog = false
                }) {
                    Text("Cancel", color = YcMuted)
                }
            }
        )
    }

    // Delete Watchlist Confirm
    if (showDeleteDialog && state.activeList != null) {
        val wl = state.activeList!!
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = YcCardElevated,
            titleContentColor = YcInk,
            title = { Text("Delete \"${wl.name}\"?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = if (state.lists.size <= 1) {
                        "This is your only watchlist. A fresh empty default list will be created."
                    } else {
                        "Its ${wl.items.size} saved instruments will be removed from this list."
                    },
                    color = YcMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteWatchlist(wl.id)
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = YcNeg)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel", color = YcMuted)
                }
            }
        )
    }
}

@Composable
private fun WatchlistInstrumentCard(
    instrument: MarketInstrument,
    expanded: Boolean,
    onClick: () -> Unit,
    onOpenChart: () -> Unit,
    onRemove: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(YcCard)
            .border(1.dp, if (expanded) YcAccent.copy(alpha = 0.55f) else YcLine, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag("watchlist_row_${instrument.nativeSymbol}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            AssetBadge(instrument.base, instrument.category, size = 38.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = instrument.symbol,
                        color = YcInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    ProductTag(instrument.product)
                }
                Text(
                    text = "${instrument.source.label} · ${instrument.name}",
                    color = YcMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = ExchangeCatalogData.formatPrice(instrument.price ?: instrument.refPrice, instrument.decimals),
                    color = YcInk,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(2.dp))
                ChangePercentPill(instrument.changePercent)
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(YcLine))
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricItem("24h High", ExchangeCatalogData.formatPrice(instrument.high, instrument.decimals))
                    MetricItem("24h Low", ExchangeCatalogData.formatPrice(instrument.low, instrument.decimals))
                    MetricItem("24h Vol", ExchangeCatalogData.formatCompactVolume(instrument.volumeQuote ?: instrument.volumeBase))
                    if (instrument.fundingRate != null) {
                        MetricItem("Funding", String.format("%.4f%%", instrument.fundingRate * 100.0))
                    } else {
                        MetricItem("Open", ExchangeCatalogData.formatPrice(instrument.open, instrument.decimals))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenChart,
                        colors = ButtonDefaults.buttonColors(containerColor = YcAccent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("open_chart_${instrument.nativeSymbol}")
                    ) {
                        Icon(Icons.Default.ShowChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Chart", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onRemove,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, YcLine)
                    ) {
                        Text("Remove", color = YcNeg, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricItem(label: String, value: String) {
    Column {
        Text(text = label, color = YcMuted, fontSize = 10.sp)
        Text(text = value, color = YcInk, fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
