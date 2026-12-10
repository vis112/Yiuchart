package com.example.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.DrawingTool

@Composable
fun TradingViewToolGlyph(
    tool: DrawingTool,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.45.dp.toPx()
        val dotR = 2.0.dp.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(), 2.dp.toPx()))

        fun node(x: Float, y: Float) {
            drawCircle(tint, radius = dotR, center = Offset(x, y))
        }

        when (tool) {
            DrawingTool.CROSSHAIR -> {
                drawLine(tint, Offset(w * 0.5f, h * 0.1f), Offset(w * 0.5f, h * 0.9f), sw, pathEffect = dash)
                drawLine(tint, Offset(w * 0.1f, h * 0.5f), Offset(w * 0.9f, h * 0.5f), sw, pathEffect = dash)
                drawCircle(tint, radius = 1.6.dp.toPx(), center = Offset(w * 0.5f, h * 0.5f))
            }
            DrawingTool.DOT_CURSOR -> {
                drawCircle(tint, radius = 3.2.dp.toPx(), center = Offset(w * 0.5f, h * 0.5f))
                drawCircle(tint.copy(alpha = 0.35f), radius = 6.dp.toPx(), center = Offset(w * 0.5f, h * 0.5f), style = Stroke(1.dp.toPx()))
            }
            DrawingTool.ERASER -> {
                val p = Path().apply {
                    moveTo(w * 0.45f, h * 0.22f)
                    lineTo(w * 0.82f, h * 0.56f)
                    lineTo(w * 0.52f, h * 0.84f)
                    lineTo(w * 0.18f, h * 0.52f)
                    close()
                }
                drawPath(p, tint, style = Stroke(sw, join = StrokeJoin.Round))
                drawLine(tint, Offset(w * 0.15f, h * 0.85f), Offset(w * 0.85f, h * 0.85f), sw)
            }
            DrawingTool.TRENDLINE -> {
                drawLine(tint, Offset(w * 0.18f, h * 0.80f), Offset(w * 0.82f, h * 0.20f), sw, cap = StrokeCap.Round)
                node(w * 0.18f, h * 0.80f)
                node(w * 0.82f, h * 0.20f)
            }
            DrawingTool.RAY -> {
                drawLine(tint, Offset(w * 0.18f, h * 0.78f), Offset(w * 0.88f, h * 0.16f), sw, cap = StrokeCap.Round)
                node(w * 0.18f, h * 0.78f)
                node(w * 0.54f, h * 0.46f)
            }
            DrawingTool.INFO_LINE -> {
                drawLine(tint, Offset(w * 0.16f, h * 0.78f), Offset(w * 0.84f, h * 0.28f), sw)
                drawRoundRect(tint.copy(alpha = 0.22f), Offset(w * 0.32f, h * 0.14f), Size(w * 0.44f, h * 0.28f), CornerRadius(2.dp.toPx()))
                drawRoundRect(tint, Offset(w * 0.32f, h * 0.14f), Size(w * 0.44f, h * 0.28f), CornerRadius(2.dp.toPx()), style = Stroke(1.dp.toPx()))
                node(w * 0.16f, h * 0.78f)
                node(w * 0.84f, h * 0.28f)
            }
            DrawingTool.EXTENDED -> {
                drawLine(tint, Offset(w * 0.10f, h * 0.86f), Offset(w * 0.90f, h * 0.14f), sw)
                node(w * 0.35f, h * 0.63f)
                node(w * 0.65f, h * 0.36f)
            }
            DrawingTool.TREND_ANGLE -> {
                drawLine(tint, Offset(w * 0.18f, h * 0.78f), Offset(w * 0.86f, h * 0.78f), sw, pathEffect = dash)
                drawLine(tint, Offset(w * 0.18f, h * 0.78f), Offset(w * 0.80f, h * 0.22f), sw)
                drawArc(tint, startAngle = -42f, sweepAngle = 42f, useCenter = false, topLeft = Offset(w * 0.04f, h * 0.42f), size = Size(w * 0.68f, h * 0.68f), style = Stroke(1.2.dp.toPx()))
                node(w * 0.18f, h * 0.78f)
                node(w * 0.80f, h * 0.22f)
            }
            DrawingTool.HLINE -> {
                drawLine(tint, Offset(w * 0.10f, h * 0.50f), Offset(w * 0.90f, h * 0.50f), sw)
                node(w * 0.50f, h * 0.50f)
            }
            DrawingTool.HRAY -> {
                drawLine(tint, Offset(w * 0.26f, h * 0.50f), Offset(w * 0.90f, h * 0.50f), sw)
                node(w * 0.26f, h * 0.50f)
            }
            DrawingTool.VLINE -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.10f), Offset(w * 0.50f, h * 0.90f), sw)
                node(w * 0.50f, h * 0.50f)
            }
            DrawingTool.CROSS_LINE -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.12f), Offset(w * 0.50f, h * 0.88f), sw)
                drawLine(tint, Offset(w * 0.12f, h * 0.50f), Offset(w * 0.88f, h * 0.50f), sw)
                node(w * 0.50f, h * 0.50f)
            }
            DrawingTool.PARALLEL -> {
                drawLine(tint, Offset(w * 0.14f, h * 0.58f), Offset(w * 0.82f, h * 0.18f), sw)
                drawLine(tint, Offset(w * 0.18f, h * 0.84f), Offset(w * 0.86f, h * 0.44f), sw)
                drawLine(tint.copy(alpha = 0.6f), Offset(w * 0.16f, h * 0.71f), Offset(w * 0.84f, h * 0.31f), 1.dp.toPx(), pathEffect = dash)
                node(w * 0.14f, h * 0.58f)
                node(w * 0.82f, h * 0.18f)
            }
            DrawingTool.FLAT_CHANNEL -> {
                drawLine(tint, Offset(w * 0.14f, h * 0.24f), Offset(w * 0.86f, h * 0.24f), sw)
                drawLine(tint, Offset(w * 0.16f, h * 0.82f), Offset(w * 0.86f, h * 0.52f), sw)
                node(w * 0.16f, h * 0.82f)
                node(w * 0.86f, h * 0.52f)
            }
            DrawingTool.DISJOINT_CHANNEL -> {
                drawLine(tint, Offset(w * 0.14f, h * 0.36f), Offset(w * 0.86f, h * 0.18f), sw)
                drawLine(tint, Offset(w * 0.14f, h * 0.70f), Offset(w * 0.86f, h * 0.84f), sw)
                node(w * 0.14f, h * 0.36f)
                node(w * 0.86f, h * 0.84f)
            }
            DrawingTool.PITCHFORK, DrawingTool.SCHIFF_PITCHFORK -> {
                drawLine(tint, Offset(w * 0.16f, h * 0.82f), Offset(w * 0.86f, h * 0.18f), sw)
                drawLine(tint, Offset(w * 0.28f, h * 0.44f), Offset(w * 0.74f, h * 0.72f), 1.1.dp.toPx())
                drawLine(tint, Offset(w * 0.28f, h * 0.44f), Offset(w * 0.72f, h * 0.12f), sw)
                drawLine(tint, Offset(w * 0.44f, h * 0.86f), Offset(w * 0.90f, h * 0.44f), sw)
                node(w * 0.16f, h * 0.82f)
            }
            DrawingTool.FIB_RET, DrawingTool.FIB_EXT -> {
                for (i in 0..3) {
                    val y = h * (0.20f + i * 0.20f)
                    drawLine(tint, Offset(w * 0.14f, y), Offset(w * 0.86f, y), if (i == 0 || i == 3) sw else 1.1.dp.toPx(), pathEffect = if (i in 1..2) dash else null)
                }
                node(w * 0.22f, h * 0.20f)
                node(w * 0.78f, h * 0.80f)
            }
            DrawingTool.FIB_CHANNEL -> {
                drawLine(tint, Offset(w * 0.14f, h * 0.50f), Offset(w * 0.82f, h * 0.16f), sw)
                drawLine(tint, Offset(w * 0.16f, h * 0.68f), Offset(w * 0.84f, h * 0.34f), 1.1.dp.toPx(), pathEffect = dash)
                drawLine(tint, Offset(w * 0.18f, h * 0.86f), Offset(w * 0.86f, h * 0.52f), sw)
            }
            DrawingTool.FIB_TIME -> {
                listOf(0.18f, 0.32f, 0.50f, 0.78f).forEach { xf ->
                    drawLine(tint, Offset(w * xf, h * 0.14f), Offset(w * xf, h * 0.86f), sw)
                }
            }
            DrawingTool.GANN_BOX -> {
                drawRect(tint, Offset(w * 0.16f, h * 0.16f), Size(w * 0.68f, h * 0.68f), style = Stroke(sw))
                drawLine(tint, Offset(w * 0.16f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), 1.dp.toPx())
                drawLine(tint, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.84f), 1.dp.toPx())
                drawLine(tint, Offset(w * 0.16f, h * 0.84f), Offset(w * 0.84f, h * 0.16f), 1.dp.toPx())
            }
            DrawingTool.GANN_FAN -> {
                val ox = w * 0.16f; val oy = h * 0.84f
                drawLine(tint, Offset(ox, oy), Offset(w * 0.42f, h * 0.14f), sw)
                drawLine(tint, Offset(ox, oy), Offset(w * 0.76f, h * 0.22f), sw)
                drawLine(tint, Offset(ox, oy), Offset(w * 0.88f, h * 0.54f), sw)
                drawLine(tint, Offset(ox, oy), Offset(w * 0.88f, h * 0.84f), 1.dp.toPx(), pathEffect = dash)
                node(ox, oy)
            }
            DrawingTool.XABCD, DrawingTool.ABCD -> {
                val p = Path().apply {
                    moveTo(w * 0.12f, h * 0.76f)
                    lineTo(w * 0.32f, h * 0.24f)
                    lineTo(w * 0.52f, h * 0.62f)
                    lineTo(w * 0.70f, h * 0.20f)
                    lineTo(w * 0.88f, h * 0.72f)
                }
                drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                node(w * 0.12f, h * 0.76f); node(w * 0.32f, h * 0.24f); node(w * 0.88f, h * 0.72f)
            }
            DrawingTool.HEAD_SHOULDERS -> {
                val p = Path().apply {
                    moveTo(w * 0.10f, h * 0.76f)
                    lineTo(w * 0.26f, h * 0.44f)
                    lineTo(w * 0.38f, h * 0.70f)
                    lineTo(w * 0.50f, h * 0.20f)
                    lineTo(w * 0.62f, h * 0.70f)
                    lineTo(w * 0.74f, h * 0.44f)
                    lineTo(w * 0.90f, h * 0.76f)
                }
                drawPath(p, tint, style = Stroke(sw, join = StrokeJoin.Round))
                drawLine(tint.copy(alpha = 0.65f), Offset(w * 0.22f, h * 0.70f), Offset(w * 0.78f, h * 0.70f), 1.dp.toPx(), pathEffect = dash)
            }
            DrawingTool.ELLIOTT_IMPULSE, DrawingTool.ELLIOTT_CORRECTION -> {
                val p = Path().apply {
                    moveTo(w * 0.12f, h * 0.78f)
                    lineTo(w * 0.34f, h * 0.46f)
                    lineTo(w * 0.48f, h * 0.64f)
                    lineTo(w * 0.72f, h * 0.18f)
                    lineTo(w * 0.88f, h * 0.38f)
                }
                drawPath(p, tint, style = Stroke(sw, join = StrokeJoin.Round))
                node(w * 0.34f, h * 0.46f); node(w * 0.72f, h * 0.18f)
            }
            DrawingTool.LONG_POS -> {
                drawRect(Color(0xFF089981).copy(alpha = 0.38f), Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.38f))
                drawRect(Color(0xFFF23645).copy(alpha = 0.38f), Offset(w * 0.18f, h * 0.56f), Size(w * 0.64f, h * 0.26f))
                drawLine(tint, Offset(w * 0.18f, h * 0.56f), Offset(w * 0.82f, h * 0.56f), sw)
            }
            DrawingTool.SHORT_POS -> {
                drawRect(Color(0xFFF23645).copy(alpha = 0.38f), Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.26f))
                drawRect(Color(0xFF089981).copy(alpha = 0.38f), Offset(w * 0.18f, h * 0.44f), Size(w * 0.64f, h * 0.38f))
                drawLine(tint, Offset(w * 0.18f, h * 0.44f), Offset(w * 0.82f, h * 0.44f), sw)
            }
            DrawingTool.PRICE_RANGE -> {
                drawRect(tint.copy(alpha = 0.18f), Offset(w * 0.22f, h * 0.20f), Size(w * 0.56f, h * 0.60f))
                drawLine(tint, Offset(w * 0.18f, h * 0.20f), Offset(w * 0.82f, h * 0.20f), sw)
                drawLine(tint, Offset(w * 0.18f, h * 0.80f), Offset(w * 0.82f, h * 0.80f), sw)
                drawLine(tint, Offset(w * 0.50f, h * 0.24f), Offset(w * 0.50f, h * 0.76f), sw)
            }
            DrawingTool.DATE_RANGE -> {
                drawRect(tint.copy(alpha = 0.18f), Offset(w * 0.18f, h * 0.24f), Size(w * 0.64f, h * 0.52f))
                drawLine(tint, Offset(w * 0.18f, h * 0.18f), Offset(w * 0.18f, h * 0.82f), sw)
                drawLine(tint, Offset(w * 0.82f, h * 0.18f), Offset(w * 0.82f, h * 0.82f), sw)
                drawLine(tint, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.78f, h * 0.50f), sw)
            }
            DrawingTool.DATE_PRICE_RANGE -> {
                drawRect(tint.copy(alpha = 0.18f), Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.64f))
                drawRect(tint, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.64f), style = Stroke(1.2.dp.toPx()))
                drawLine(tint, Offset(w * 0.50f, h * 0.24f), Offset(w * 0.50f, h * 0.76f), 1.1.dp.toPx())
                drawLine(tint, Offset(w * 0.24f, h * 0.50f), Offset(w * 0.76f, h * 0.50f), 1.1.dp.toPx())
            }
            DrawingTool.MEASURE -> {
                val p = Path().apply {
                    moveTo(w * 0.14f, h * 0.66f)
                    lineTo(w * 0.66f, h * 0.14f)
                    lineTo(w * 0.86f, h * 0.34f)
                    lineTo(w * 0.34f, h * 0.86f)
                    close()
                }
                drawPath(p, tint, style = Stroke(sw, join = StrokeJoin.Round))
                drawLine(tint, Offset(w * 0.36f, h * 0.44f), Offset(w * 0.44f, h * 0.52f), 1.1.dp.toPx())
                drawLine(tint, Offset(w * 0.52f, h * 0.28f), Offset(w * 0.60f, h * 0.36f), 1.1.dp.toPx())
            }
            DrawingTool.BRUSH -> {
                val p = Path().apply {
                    moveTo(w * 0.16f, h * 0.68f)
                    cubicTo(w * 0.35f, h * 0.16f, w * 0.58f, h * 0.86f, w * 0.86f, h * 0.30f)
                }
                drawPath(p, tint, style = Stroke(sw * 1.2f, cap = StrokeCap.Round))
            }
            DrawingTool.HIGHLIGHTER -> {
                drawLine(tint.copy(alpha = 0.45f), Offset(w * 0.18f, h * 0.62f), Offset(w * 0.82f, h * 0.38f), 5.5.dp.toPx(), cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.18f, h * 0.62f), Offset(w * 0.82f, h * 0.38f), 1.4.dp.toPx(), cap = StrokeCap.Round)
            }
            DrawingTool.POLYLINE -> {
                val p = Path().apply {
                    moveTo(w * 0.16f, h * 0.72f)
                    lineTo(w * 0.40f, h * 0.24f)
                    lineTo(w * 0.66f, h * 0.68f)
                    lineTo(w * 0.84f, h * 0.28f)
                }
                drawPath(p, tint, style = Stroke(sw, join = StrokeJoin.Round))
                node(w * 0.16f, h * 0.72f); node(w * 0.40f, h * 0.24f); node(w * 0.84f, h * 0.28f)
            }
            DrawingTool.CURVE, DrawingTool.ARC -> {
                val p = Path().apply {
                    moveTo(w * 0.16f, h * 0.74f)
                    quadraticTo(w * 0.50f, h * 0.08f, w * 0.84f, h * 0.74f)
                }
                drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round))
                node(w * 0.16f, h * 0.74f); node(w * 0.84f, h * 0.74f)
            }
            DrawingTool.RECTANGLE -> {
                drawRect(tint.copy(alpha = 0.14f), Offset(w * 0.16f, h * 0.24f), Size(w * 0.68f, h * 0.52f))
                drawRect(tint, Offset(w * 0.16f, h * 0.24f), Size(w * 0.68f, h * 0.52f), style = Stroke(sw))
            }
            DrawingTool.CIRCLE -> {
                drawCircle(tint.copy(alpha = 0.12f), radius = w * 0.34f, center = Offset(w * 0.50f, h * 0.50f))
                drawCircle(tint, radius = w * 0.34f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(sw))
            }
            DrawingTool.ELLIPSE -> {
                drawOval(tint.copy(alpha = 0.12f), Offset(w * 0.12f, h * 0.28f), Size(w * 0.76f, h * 0.44f))
                drawOval(tint, Offset(w * 0.12f, h * 0.28f), Size(w * 0.76f, h * 0.44f), style = Stroke(sw))
            }
            DrawingTool.TRIANGLE -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.18f)
                    lineTo(w * 0.84f, h * 0.80f)
                    lineTo(w * 0.16f, h * 0.80f)
                    close()
                }
                drawPath(p, tint.copy(alpha = 0.14f))
                drawPath(p, tint, style = Stroke(sw, join = StrokeJoin.Round))
            }
            DrawingTool.ARROW -> {
                drawLine(tint, Offset(w * 0.18f, h * 0.80f), Offset(w * 0.82f, h * 0.20f), sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.54f, h * 0.20f), Offset(w * 0.82f, h * 0.20f), sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.82f, h * 0.48f), Offset(w * 0.82f, h * 0.20f), sw, cap = StrokeCap.Round)
            }
            DrawingTool.ARROW_UP -> {
                val col = Color(0xFF089981)
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.80f, h * 0.52f)
                    lineTo(w * 0.62f, h * 0.52f)
                    lineTo(w * 0.62f, h * 0.84f)
                    lineTo(w * 0.38f, h * 0.84f)
                    lineTo(w * 0.38f, h * 0.52f)
                    lineTo(w * 0.20f, h * 0.52f)
                    close()
                }
                drawPath(p, col)
            }
            DrawingTool.ARROW_DOWN -> {
                val col = Color(0xFFF23645)
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.84f)
                    lineTo(w * 0.80f, h * 0.48f)
                    lineTo(w * 0.62f, h * 0.48f)
                    lineTo(w * 0.62f, h * 0.16f)
                    lineTo(w * 0.38f, h * 0.16f)
                    lineTo(w * 0.38f, h * 0.48f)
                    lineTo(w * 0.20f, h * 0.48f)
                    close()
                }
                drawPath(p, col)
            }
            DrawingTool.PRICE_LABEL -> {
                val p = Path().apply {
                    moveTo(w * 0.16f, h * 0.50f)
                    lineTo(w * 0.36f, h * 0.26f)
                    lineTo(w * 0.86f, h * 0.26f)
                    lineTo(w * 0.86f, h * 0.74f)
                    lineTo(w * 0.36f, h * 0.74f)
                    close()
                }
                drawPath(p, tint.copy(alpha = 0.18f))
                drawPath(p, tint, style = Stroke(sw, join = StrokeJoin.Round))
            }
            DrawingTool.CALLOUT -> {
                drawRoundRect(tint.copy(alpha = 0.16f), Offset(w * 0.24f, h * 0.18f), Size(w * 0.64f, h * 0.42f), CornerRadius(3.dp.toPx()))
                drawRoundRect(tint, Offset(w * 0.24f, h * 0.18f), Size(w * 0.64f, h * 0.42f), CornerRadius(3.dp.toPx()), style = Stroke(sw))
                drawLine(tint, Offset(w * 0.38f, h * 0.60f), Offset(w * 0.16f, h * 0.84f), sw)
                node(w * 0.16f, h * 0.84f)
            }
            DrawingTool.FLAG_MARK -> {
                drawLine(tint, Offset(w * 0.26f, h * 0.16f), Offset(w * 0.26f, h * 0.86f), sw)
                val p = Path().apply {
                    moveTo(w * 0.26f, h * 0.18f)
                    lineTo(w * 0.82f, h * 0.34f)
                    lineTo(w * 0.26f, h * 0.50f)
                    close()
                }
                drawPath(p, tint.copy(alpha = 0.75f))
            }
        }
    }
}

@Composable
fun MagnetGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        val sw = 1.8.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.24f, h * 0.22f)
            lineTo(w * 0.24f, h * 0.54f)
            cubicTo(w * 0.24f, h * 0.86f, w * 0.76f, h * 0.86f, w * 0.76f, h * 0.54f)
            lineTo(w * 0.76f, h * 0.22f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Butt))
        drawLine(tint, Offset(w * 0.18f, h * 0.26f), Offset(w * 0.30f, h * 0.26f), sw * 1.1f)
        drawLine(tint, Offset(w * 0.70f, h * 0.26f), Offset(w * 0.82f, h * 0.26f), sw * 1.1f)
    }
}

@Composable
fun StayDrawingGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        val sw = 1.5.dp.toPx()
        // Pencil diagonal + small lock dot
        drawLine(tint, Offset(w * 0.22f, h * 0.78f), Offset(w * 0.72f, h * 0.28f), sw * 1.3f, cap = StrokeCap.Round)
        drawCircle(tint, radius = 2.6.dp.toPx(), center = Offset(w * 0.74f, h * 0.74f), style = Stroke(1.3.dp.toPx()))
    }
}
