package com.example.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcAmber
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcSurface

enum class LegalDocumentType(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    ABOUT(
        title = "About YouChart",
        subtitle = "Version 2.0 · Multi-Exchange Charting & Market Tools",
        icon = Icons.Default.Info
    ),
    TERMS(
        title = "Terms of Service",
        subtitle = "Effective 2026 · Usage Terms & Conditions",
        icon = Icons.Default.Gavel
    ),
    PRIVACY(
        title = "Privacy Policy",
        subtitle = "On-Device Storage & Public Market Data Policy",
        icon = Icons.Default.PrivacyTip
    ),
    DISCLAIMER(
        title = "Disclaimer",
        subtitle = "Market Data, Technical Signals & Risk Notice",
        icon = Icons.Default.WarningAmber
    )
}

private data class LegalSection(
    val heading: String,
    val body: String
)

private fun sectionsFor(doc: LegalDocumentType): List<LegalSection> = when (doc) {
    LegalDocumentType.ABOUT -> listOf(
        LegalSection(
            "What YouChart Does",
            "YouChart brings multi-exchange market tracking, interactive candlestick charting, custom watchlists, price alerts, drawing tools, bar replay, and on-device technical signal scans together in a fast native Android workspace."
        ),
        LegalSection(
            "Supported Market Feeds",
            "Public spot, futures, and market endpoints from Binance, Bybit, OKX, Coinbase, Kraken, and Yahoo Finance are queried directly for OHLCV candles and live ticker quotes."
        ),
        LegalSection(
            "Key Charting Features",
            "Includes Candlesticks, Hollow Candles, Heikin Ashi, Line, Area, and OHLC bars; 30+ overlay and oscillator indicators; multi-pane layouts; custom candle colors; dark and white themes; live candle-close countdowns; and local chart snapshots."
        )
    )

    LegalDocumentType.TERMS -> listOf(
        LegalSection(
            "1. Acceptance of Terms",
            "By opening or using YouChart, you agree to use the application solely for lawful personal, informational, and educational market research."
        ),
        LegalSection(
            "2. Informational Use Only",
            "YouChart is a charting and technical visualization utility. It does not execute trades, hold custody of funds, provide brokerage services, or offer regulated investment advice."
        ),
        LegalSection(
            "3. Third-Party Feeds & Availability",
            "Market prices and historical candles depend on public third-party exchange APIs. Feeds may experience rate limits, maintenance, regional restrictions, or downtime without notice, and YouChart provides no uptime or real-time accuracy warranty."
        ),
        LegalSection(
            "4. User Responsibility",
            "You are solely responsible for verifying prices directly with your exchange or broker before making any financial decision, as well as managing your device-stored watchlists, drawings, and alert preferences."
        )
    )

    LegalDocumentType.PRIVACY -> listOf(
        LegalSection(
            "1. Local-First Data Storage",
            "YouChart stores your watchlists, chart drawings, price alerts, theme choice, candle colors, and workspace settings exclusively on your device using Android Room and DataStore."
        ),
        LegalSection(
            "2. No Account or Tracking",
            "YouChart does not require user registration, does not collect personal identity profiles, and does not sell or share personal data with advertisers or data brokers."
        ),
        LegalSection(
            "3. Market API Network Requests",
            "When refreshing quotes or loading charts, your device connects directly to public exchange market-data endpoints (such as Binance, Bybit, OKX, Coinbase, Kraken, and Yahoo Finance) to retrieve public ticker and candle data."
        ),
        LegalSection(
            "4. Chart Snapshots & Sharing",
            "Chart screenshots are captured only when you tap the camera snapshot button and are saved or shared strictly through your explicit action using the Android share sheet or gallery."
        )
    )

    LegalDocumentType.DISCLAIMER -> listOf(
        LegalSection(
            "1. No Financial Advice",
            "All charts, indicators, price alerts, and AI/technical signals displayed in YouChart are for educational and informational purposes only. Nothing in this app constitutes financial, investment, trading, legal, or tax advice."
        ),
        LegalSection(
            "2. Market Data & Simulated Fallback",
            "Live quotes come from public exchange APIs. If an exchange endpoint is unreachable, blocked, or times out, YouChart clearly indicates Simulated feed status and uses synthetic fallback candles for display continuity."
        ),
        LegalSection(
            "3. Technical Signals Notice",
            "Signals on the AI & Signals tab are computed locally on your device from deterministic indicator rules (such as EMA, RSI, MACD, and range breakouts) over historical bars and do not predict or guarantee future market outcomes."
        ),
        LegalSection(
            "4. Trading Risk Warning",
            "Trading cryptocurrencies, equities, forex, indices, and commodities involves significant risk of capital loss. Past price behavior and backtested or replayed patterns are not indicative of future results."
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalInfoSheet(
    document: LegalDocumentType,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sections = sectionsFor(document)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = YcSurface,
        contentColor = YcInk
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .padding(horizontal = 18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = document.icon,
                    contentDescription = null,
                    tint = if (document == LegalDocumentType.DISCLAIMER) YcAmber else YcAccent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = document.title,
                        color = YcInk,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = document.subtitle,
                        color = YcMuted,
                        fontSize = 11.sp
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("legal_sheet_close")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = YcMuted)
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = YcLine)
            Spacer(Modifier.height(12.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                sections.forEach { sec ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(YcCard)
                            .border(1.dp, YcLine, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = sec.heading,
                            color = YcInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = sec.body,
                            color = YcMuted,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
