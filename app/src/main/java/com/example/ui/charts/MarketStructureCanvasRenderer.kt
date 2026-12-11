package com.example.ui.charts

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.network.ExchangeCatalogData
import com.example.model.HtfLevelKind
import com.example.model.MarketStructureConfig
import com.example.model.MarketStructureResult
import com.example.model.StructureBreakKind
import com.example.model.StructureExtremeKind
import com.example.model.StructureLabelSize
import com.example.model.StructureLineStyle
import com.example.model.StructureScope
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.YouChartColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal fun DrawScope.drawMarketStructureOverlay(
    result: MarketStructureResult,
    config: MarketStructureConfig,
    decimals: Int,
    compactMode: Boolean,
    loIdx: Int,
    hiIdx: Int,
    plotW: Float,
    mainH: Float,
    palette: YouChartColors,
    textMeasurer: TextMeasurer,
    textCache: HashMap<String, TextLayoutResult>,
    xOf: (Float) -> Float,
    yOf: (Double) -> Float
) {
    val labelScale = if (compactMode) 0.88f else 1.0f
    val usedRightLabelYs = mutableListOf<Float>()

    fun measureCached(
        key: String,
        text: String,
        color: Color,
        size: StructureLabelSize,
        bold: Boolean,
        mono: Boolean = false
    ): TextLayoutResult {
        val spSize = (size.fontSizeSp * labelScale).sp
        val fullKey = "ms:$key:$text:${color.value}:${spSize.value}:$bold:$mono"
        return textCache.getOrPut(fullKey) {
            if (textCache.size > 360) textCache.clear()
            textMeasurer.measure(
                text = text,
                style = TextStyle(
                    fontFamily = if (mono) JetBrainsMono else PlusJakartaSans,
                    fontSize = spSize,
                    fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
                    color = color
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }

    // 1. Weekly / Monthly Higher-Timeframe Levels
    val htfStrokePx = max(1.5f, 1.05.dp.toPx())
    val minLabelGapPx = 14.dp.toPx()
    for (lvl in result.htfLevels) {
        val rawColor = Color(
            when (lvl.kind) {
                HtfLevelKind.WEEKLY_HIGH -> config.weeklyHighColorHex
                HtfLevelKind.WEEKLY_LOW -> config.weeklyLowColorHex
                HtfLevelKind.MONTHLY_HIGH -> config.monthlyHighColorHex
                HtfLevelKind.MONTHLY_LOW -> config.monthlyLowColorHex
            }
        )
        val lineStyle = when (lvl.kind) {
            HtfLevelKind.WEEKLY_HIGH, HtfLevelKind.WEEKLY_LOW -> config.weeklyLineStyle
            HtfLevelKind.MONTHLY_HIGH, HtfLevelKind.MONTHLY_LOW -> config.monthlyLineStyle
        }
        val y = yOf(lvl.price)
        if (y < -4f || y > mainH + 4f) continue

        val startX = xOf(lvl.startBar.toFloat()).coerceIn(0f, plotW - 12.dp.toPx())
        val alpha = if (lvl.isCurrentPeriod) 0.88f else 0.52f
        val lineCol = rawColor.copy(alpha = alpha)

        drawLine(
            color = lineCol,
            start = Offset(startX, y),
            end = Offset(plotW, y),
            strokeWidth = if (lvl.isCurrentPeriod) htfStrokePx * 1.15f else htfStrokePx,
            pathEffect = structurePathEffect(lineStyle)
        )

        val priceStr = ExchangeCatalogData.formatPrice(lvl.price, decimals)
        val labelText = if (compactMode) lvl.label else "${lvl.label} · $priceStr"
        val measured = measureCached(
            key = "htf_${lvl.kind.name}_${lvl.isCurrentPeriod}",
            text = labelText,
            color = lineCol,
            size = config.htfLabelSize,
            bold = lvl.isCurrentPeriod,
            mono = true
        )
        val padH = 5.dp.toPx()
        val padV = 2.dp.toPx()
        val bw = measured.size.width + padH * 2
        val bh = measured.size.height + padV * 2
        val bx = (plotW - bw - 6.dp.toPx()).coerceAtLeast(startX + 4f)
        var by = (y - bh - 2.dp.toPx()).coerceIn(2f, mainH - bh - 2f)
        while (usedRightLabelYs.any { abs(it - by) < minLabelGapPx } && by + bh + minLabelGapPx < mainH) {
            by += minLabelGapPx
        }
        usedRightLabelYs.add(by)

        drawRoundRect(
            color = palette.bg.copy(alpha = 0.84f),
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
        drawRoundRect(
            color = lineCol.copy(alpha = 0.55f),
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(width = 1f)
        )
        drawText(measured, topLeft = Offset(bx + padH, by + padV))
    }

    // 2. Active Internal & External High / Low Structural Levels
    for (lvl in result.activeLevels) {
        val isExternal = lvl.scope == StructureScope.EXTERNAL
        val rawCol = Color(
            when {
                isExternal && lvl.kind == StructureExtremeKind.HIGH -> config.externalHighColorHex
                isExternal && lvl.kind == StructureExtremeKind.LOW -> config.externalLowColorHex
                !isExternal && lvl.kind == StructureExtremeKind.HIGH -> config.internalHighColorHex
                else -> config.internalLowColorHex
            }
        )
        val lineStyle = if (isExternal) config.externalLineStyle else config.internalLineStyle
        val labelSize = if (isExternal) config.externalLabelSize else config.internalLabelSize
        val y = yOf(lvl.price)
        if (y < -4f || y > mainH + 4f) continue

        val startX = xOf(lvl.startBar.toFloat()).coerceIn(0f, plotW - 14.dp.toPx())
        val strokeW = if (isExternal) max(2.4f, 1.7.dp.toPx()) else max(1.3f, 0.95.dp.toPx())
        val lineCol = rawCol.copy(alpha = if (isExternal) 0.95f else 0.78f)

        drawLine(
            color = lineCol,
            start = Offset(startX, y),
            end = Offset(plotW, y),
            strokeWidth = strokeW,
            pathEffect = structurePathEffect(lineStyle)
        )

        val priceStr = ExchangeCatalogData.formatPrice(lvl.price, decimals)
        val badgeText = if (compactMode) lvl.label else "${lvl.label} · $priceStr"
        val measured = measureCached(
            key = "act_${lvl.scope.name}_${lvl.kind.name}",
            text = badgeText,
            color = if (isExternal) rawCol else lineCol,
            size = labelSize,
            bold = isExternal,
            mono = false
        )
        val padH = if (isExternal) 6.dp.toPx() else 4.dp.toPx()
        val padV = 2.dp.toPx()
        val bw = measured.size.width + padH * 2
        val bh = measured.size.height + padV * 2
        val bx = max(startX + 4.dp.toPx(), min(plotW - bw - 6.dp.toPx(), startX + 8.dp.toPx()))
        var by = if (lvl.kind == StructureExtremeKind.HIGH) {
            (y - bh - 2.dp.toPx()).coerceIn(2f, mainH - bh - 2f)
        } else {
            (y + 2.dp.toPx()).coerceIn(2f, mainH - bh - 2f)
        }
        if (bx + bw > plotW * 0.62f) {
            while (usedRightLabelYs.any { abs(it - by) < minLabelGapPx } && by + bh + minLabelGapPx < mainH) {
                by += minLabelGapPx
            }
            usedRightLabelYs.add(by)
        }

        drawRoundRect(
            color = palette.bg.copy(alpha = if (isExternal) 0.88f else 0.72f),
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
        if (isExternal) {
            drawRoundRect(
                color = rawCol.copy(alpha = 0.75f),
                topLeft = Offset(bx, by),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = Stroke(width = 1.2f)
            )
        }
        drawText(measured, topLeft = Offset(bx + padH, by + padV))
    }

    // 3. Confirmed Swing Point Markers (HH / LH / HL / LL)
    var lastExtHighX = Float.NEGATIVE_INFINITY
    var lastExtLowX = Float.NEGATIVE_INFINITY
    var lastIntHighX = Float.NEGATIVE_INFINITY
    var lastIntLowX = Float.NEGATIVE_INFINITY
    val minExtGap = 28.dp.toPx()
    val minIntGap = 22.dp.toPx()

    for (sp in result.swingPoints) {
        if (sp.barIndex < loIdx - 2 || sp.barIndex > hiIdx + 2) continue
        val x = xOf(sp.barIndex.toFloat())
        val y = yOf(sp.price)
        if (x < 4f || x > plotW - 4f || y < 6f || y > mainH - 6f) continue

        val isExternal = sp.scope == StructureScope.EXTERNAL
        val isHigh = sp.kind == StructureExtremeKind.HIGH
        val minGap = if (isExternal) minExtGap else minIntGap
        val prevX = when {
            isExternal && isHigh -> lastExtHighX
            isExternal && !isHigh -> lastExtLowX
            !isExternal && isHigh -> lastIntHighX
            else -> lastIntLowX
        }
        if (x - prevX < minGap) continue
        when {
            isExternal && isHigh -> lastExtHighX = x
            isExternal && !isHigh -> lastExtLowX = x
            !isExternal && isHigh -> lastIntHighX = x
            else -> lastIntLowX = x
        }

        val rawCol = Color(
            when {
                isExternal && isHigh -> config.externalHighColorHex
                isExternal && !isHigh -> config.externalLowColorHex
                !isExternal && isHigh -> config.internalHighColorHex
                else -> config.internalLowColorHex
            }
        )
        val labelSize = if (isExternal) config.externalLabelSize else config.internalLabelSize
        val measured = measureCached(
            key = "sp_${sp.scope.name}_${sp.kind.name}",
            text = sp.tag,
            color = if (isExternal) rawCol else rawCol.copy(alpha = 0.86f),
            size = labelSize,
            bold = isExternal
        )

        val padH = if (isExternal) 4.dp.toPx() else 2.5.dp.toPx()
        val padV = if (isExternal) 1.5.dp.toPx() else 1.dp.toPx()
        val bw = measured.size.width + padH * 2
        val bh = measured.size.height + padV * 2
        val bx = (x - bw / 2f).coerceIn(2f, plotW - bw - 2f)
        val gapFromCandle = if (isExternal) 5.dp.toPx() else 3.dp.toPx()
        val by = if (isHigh) {
            (y - bh - gapFromCandle).coerceIn(2f, mainH - bh - 2f)
        } else {
            (y + gapFromCandle).coerceIn(2f, mainH - bh - 2f)
        }

        drawCircle(
            color = rawCol.copy(alpha = if (isExternal) 0.95f else 0.72f),
            radius = if (isExternal) 2.6.dp.toPx() else 1.8.dp.toPx(),
            center = Offset(x, y)
        )
        drawRoundRect(
            color = palette.bg.copy(alpha = if (isExternal) 0.88f else 0.7f),
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
        )
        if (isExternal) {
            drawRoundRect(
                color = rawCol.copy(alpha = 0.65f),
                topLeft = Offset(bx, by),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx()),
                style = Stroke(width = 1f)
            )
        }
        drawText(measured, topLeft = Offset(bx + padH, by + padV))
    }

    // 4. Internal & External BOS / CHoCH Break Lines & Labels
    val drawnBreakBadges = mutableListOf<Pair<Float, Float>>()
    for (ev in result.breaks) {
        if (ev.toBar < loIdx - 2 || ev.fromBar > hiIdx + 2) continue
        val y = yOf(ev.price)
        if (y < 4f || y > mainH - 4f) continue

        val rawX1 = xOf(ev.fromBar.toFloat())
        val rawX2 = xOf(ev.toBar.toFloat())
        val x1 = rawX1.coerceIn(0f, plotW)
        val x2 = rawX2.coerceIn(0f, plotW)
        if (x2 - x1 < 4f) continue

        val isExternal = ev.scope == StructureScope.EXTERNAL
        val isChoch = ev.kind == StructureBreakKind.CHOCH
        val rawCol = Color(
            when {
                isExternal && ev.isBullish -> config.externalBullColorHex
                isExternal && !ev.isBullish -> config.externalBearColorHex
                !isExternal && ev.isBullish -> config.internalBullColorHex
                else -> config.internalBearColorHex
            }
        )
        val lineStyle = if (isExternal) config.externalLineStyle else config.internalLineStyle
        val labelSize = if (isExternal) config.externalLabelSize else config.internalLabelSize
        val strokeW = when {
            isExternal && isChoch -> max(3.0f, 2.0.dp.toPx())
            isExternal -> max(2.4f, 1.65.dp.toPx())
            isChoch -> max(1.7f, 1.15.dp.toPx())
            else -> max(1.3f, 0.9.dp.toPx())
        }
        val lineAlpha = if (isExternal) 0.96f else 0.84f
        val lineCol = rawCol.copy(alpha = lineAlpha)

        drawLine(
            color = lineCol,
            start = Offset(x1, y),
            end = Offset(x2, y),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
            pathEffect = structurePathEffect(lineStyle)
        )
        // Small vertical break tick at breakout candle x2 to visually anchor break
        if (rawX2 in 2f..(plotW - 2f)) {
            val tickDir = if (ev.isBullish) -4.dp.toPx() else 4.dp.toPx()
            drawLine(
                color = lineCol,
                start = Offset(x2, y),
                end = Offset(x2, (y + tickDir).coerceIn(2f, mainH - 2f)),
                strokeWidth = strokeW
            )
        }

        val tagText = when {
            isExternal && isChoch -> "CHoCH"
            isExternal -> "BOS"
            isChoch -> "iCHoCH"
            else -> "iBOS"
        }
        val measured = measureCached(
            key = "brk_${ev.scope.name}_${ev.kind.name}_${ev.isBullish}",
            text = tagText,
            color = lineCol,
            size = labelSize,
            bold = isExternal || isChoch
        )
        val padH = if (isExternal) 5.dp.toPx() else 3.dp.toPx()
        val padV = if (isExternal) 1.8.dp.toPx() else 1.dp.toPx()
        val bw = measured.size.width + padH * 2
        val bh = measured.size.height + padV * 2
        if (x2 - x1 < bw * 0.65f && !isExternal) continue

        val midX = (x1 + x2) * 0.5f
        val bx = (midX - bw * 0.5f).coerceIn(2f, plotW - bw - 2f)
        val by = if (ev.isBullish) {
            (y - bh - 2.5.dp.toPx()).coerceIn(2f, mainH - bh - 2f)
        } else {
            (y + 2.5.dp.toPx()).coerceIn(2f, mainH - bh - 2f)
        }

        val collides = drawnBreakBadges.any { (px, py) ->
            abs(px - bx) < bw * 0.85f && abs(py - by) < bh * 0.9f
        }
        if (collides && !isExternal) continue
        drawnBreakBadges.add(bx to by)

        drawRoundRect(
            color = palette.bg.copy(alpha = if (isExternal) 0.9f else 0.75f),
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
        )
        if (isExternal) {
            drawRoundRect(
                color = lineCol.copy(alpha = if (isChoch) 0.85f else 0.5f),
                topLeft = Offset(bx, by),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx()),
                style = Stroke(width = if (isChoch) 1.3f else 0.9f)
            )
        }
        drawText(measured, topLeft = Offset(bx + padH, by + padV))
    }
}

private fun structurePathEffect(style: StructureLineStyle): PathEffect? = when (style) {
    StructureLineStyle.SOLID -> null
    StructureLineStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(12f, 7f))
    StructureLineStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
}
