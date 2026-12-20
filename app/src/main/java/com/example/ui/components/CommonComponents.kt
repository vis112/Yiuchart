package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.network.ExchangeCatalogData
import com.example.model.MarketCategory
import com.example.model.ProductType
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcAmber
import com.example.ui.theme.YcAmberBg
import com.example.ui.theme.YcCardElevated
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YcNegBg
import com.example.ui.theme.YcPos
import com.example.ui.theme.YcPosBg
import com.example.ui.theme.YcPurple
import com.example.ui.theme.YcTeal

@Composable
fun YouChartLogoMark(size: Dp = 28.dp) {
    Image(
        painter = painterResource(id = R.drawable.yc_splash_logo),
        contentDescription = "YouChart logo",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, YcLine, RoundedCornerShape(8.dp))
    )
}

@Composable
fun AssetBadge(
    base: String,
    category: MarketCategory,
    size: Dp = 36.dp
) {
    val bg = when (category) {
        MarketCategory.CRYPTO -> YcAccent.copy(alpha = 0.22f)
        MarketCategory.COMMODITIES -> YcAmber.copy(alpha = 0.22f)
        MarketCategory.INDICES -> YcPurple.copy(alpha = 0.22f)
        MarketCategory.FOREX -> YcTeal.copy(alpha = 0.22f)
        MarketCategory.STOCKS -> YcPos.copy(alpha = 0.22f)
    }
    val fg = when (category) {
        MarketCategory.CRYPTO -> YcAccent
        MarketCategory.COMMODITIES -> YcAmber
        MarketCategory.INDICES -> YcPurple
        MarketCategory.FOREX -> YcTeal
        MarketCategory.STOCKS -> YcPos
    }
    val glyph = base.take(3).uppercase().ifEmpty { "?" }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.35f), CircleShape)
    ) {
        Text(
            text = glyph,
            color = fg,
            fontWeight = FontWeight.Bold,
            fontSize = if (glyph.length >= 3) 10.sp else 12.sp
        )
    }
}

@Composable
fun ProductTag(product: ProductType) {
    if (product == ProductType.SPOT) return
    val (bg, fg) = when (product) {
        ProductType.PERPETUAL -> YcAccent.copy(alpha = 0.18f) to YcAccent
        ProductType.FUTURES -> YcAmberBg to YcAmber
        ProductType.OPTIONS -> YcPurple.copy(alpha = 0.18f) to YcPurple
        ProductType.DOMINANCE -> YcTeal.copy(alpha = 0.18f) to YcTeal
        ProductType.MARKET_CAP -> YcPurple.copy(alpha = 0.22f) to YcPurple
        ProductType.SPOT -> YcCardElevated to YcMuted
    }
    Text(
        text = product.shortBadge,
        color = fg,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    )
}

@Composable
fun ChangePercentPill(changePercent: Double?) {
    if (changePercent == null || !changePercent.isFinite()) {
        Text(
            text = "—",
            color = YcMuted,
            fontFamily = JetBrainsMono,
            fontSize = 11.sp
        )
        return
    }
    val pos = changePercent >= 0.0
    val bg = if (pos) YcPosBg else YcNegBg
    val fg = if (pos) YcPos else YcNeg
    Text(
        text = ExchangeCatalogData.formatPercent(changePercent),
        color = fg,
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 2.dp)
    )
}

@Composable
fun FeedStatusBadge(upCount: Int, errorCount: Int, totalCount: Int) {
    val (dot, label) = when {
        totalCount == 0 -> YcMuted to "Idle"
        upCount == 0 && errorCount > 0 -> YcNeg to "Offline"
        errorCount > 0 -> YcAmber to "$upCount/$totalCount feeds"
        upCount > 0 -> YcPos to "$upCount live"
        else -> YcAccent to "Syncing"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(YcCardElevated)
            .border(1.dp, YcLine, RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dot)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = YcInk,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
