package com.example.ui.menu

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.network.ExchangeCatalogData
import com.example.model.FeedState
import com.example.model.FeedStatus
import com.example.ui.components.YouChartLogoMark
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcAmber
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YcPos

@Composable
fun MenuScreen(
    savedWatchlistCount: Int,
    activeAlertsCount: Int,
    feeds: Map<String, FeedState>,
    onNavigateHome: () -> Unit,
    onNavigateWatchlist: () -> Unit,
    onNavigateCharts: () -> Unit,
    onNavigateSignals: () -> Unit,
    onOpenAlertsPanel: () -> Unit,
    onRefreshFeeds: () -> Unit,
    modifier: Modifier = Modifier
) {
    val feedList = feeds.values.toList()
    val upCount = feedList.count { it.status == FeedStatus.OK }
    val errCount = feedList.count { it.status == FeedStatus.ERROR }
    val feedSummaryColor = when {
        feedList.isEmpty() -> YcMuted
        upCount == 0 && errCount > 0 -> YcNeg
        errCount > 0 -> YcAmber
        else -> YcPos
    }
    var diagnosticsExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(YcBg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Brand Hero Card
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(YcAccent.copy(alpha = 0.25f), YcCard)))
                    .border(1.dp, YcLine, RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                YouChartLogoMark(size = 48.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = buildAnnotatedString {
                            append("You")
                            withStyle(SpanStyle(color = YcAccent)) { append("Chart") }
                        },
                        color = YcInk,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.tagline),
                        color = YcMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Explore
        item { SectionHeader("Explore") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MenuActionRow("Home overview", onClick = onNavigateHome, testTag = "menu_home")
                MenuActionRow("Watchlist", rightText = "$savedWatchlistCount saved", onClick = onNavigateWatchlist, testTag = "menu_watchlist")
                MenuActionRow("Chart workspace", onClick = onNavigateCharts, testTag = "menu_charts")
                MenuActionRow("AI Overview & Signals", onClick = onNavigateSignals, testTag = "menu_signals")
                MenuActionRow(
                    title = "Price Alerts & History",
                    rightText = if (activeAlertsCount > 0) "$activeAlertsCount active" else "Manage",
                    onClick = onOpenAlertsPanel,
                    testTag = "menu_alerts"
                )
            }
        }

        // Data & Provider Diagnostics
        item { SectionHeader("Data & Diagnostics") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MenuInfoRow("Watchlist ($savedWatchlistCount)", "This device")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(YcCard)
                        .clickable { diagnosticsExpanded = !diagnosticsExpanded }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("provider_diagnostics_toggle")
                ) {
                    Text("Provider diagnostics", color = YcInk, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text(
                        text = "$upCount up · $errCount down",
                        color = feedSummaryColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(onClick = onRefreshFeeds, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh all feeds", tint = YcAccent, modifier = Modifier.size(16.dp))
                    }
                    Icon(
                        imageVector = if (diagnosticsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = YcMuted
                    )
                }
                AnimatedVisibility(visible = diagnosticsExpanded) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        feedList.forEach { f ->
                            val dot = when (f.status) {
                                FeedStatus.OK -> YcPos
                                FeedStatus.LOADING -> YcAccent
                                FeedStatus.ERROR -> YcNeg
                                FeedStatus.IDLE -> YcMuted
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(YcCard)
                                    .border(1.dp, YcLine, RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
                                    Spacer(Modifier.width(8.dp))
                                    Text(f.label, color = YcInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    val right = when (f.status) {
                                        FeedStatus.OK -> "${f.items.size} items · ${f.durationMs ?: 0}ms"
                                        FeedStatus.LOADING -> "Loading…"
                                        FeedStatus.ERROR -> f.errorCode ?: "Error"
                                        FeedStatus.IDLE -> "Idle"
                                    }
                                    Text(right, color = dot, fontFamily = JetBrainsMono, fontSize = 11.sp)
                                }
                                Text(f.endpoint, color = YcMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 3.dp))
                                f.errorMessage?.let {
                                    Text(it, color = YcNeg, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Data Sources
        item { SectionHeader("Data sources") }
        items(ExchangeCatalogData.exchanges, key = { it.exchange.id }) { ex ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(YcCard)
                    .padding(14.dp)
            ) {
                Text(ex.exchange.label, color = YcInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(ex.summary, color = YcMuted, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }

        // About
        item { SectionHeader("About") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MenuInfoRow("Version", "2.0")
                Text(
                    text = stringResource(R.string.disclaimer_about),
                    color = YcMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        color = YcMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun MenuActionRow(
    title: String,
    rightText: String? = null,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(YcCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag(testTag)
    ) {
        Text(title, color = YcInk, fontSize = 14.sp, modifier = Modifier.weight(1f))
        if (rightText != null) {
            Text(rightText, color = YcMuted, fontSize = 12.sp)
            Spacer(Modifier.width(4.dp))
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = YcMuted)
    }
}

@Composable
private fun MenuInfoRow(title: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(YcCard)
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Text(title, color = YcInk, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = YcMuted, fontSize = 13.sp)
    }
}
