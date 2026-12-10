package com.example.domain

import com.example.model.Candle
import com.example.model.ComputedIndicator
import com.example.model.CrossoverMode
import com.example.model.IndicatorConfig
import com.example.model.IndicatorLine
import com.example.model.IndicatorMaType
import com.example.model.IndicatorMarkerType
import com.example.model.IndicatorSource
import com.example.model.IndicatorType
import com.example.model.MarketInstrument
import com.example.model.SignalBias
import com.example.model.TechnicalSignal
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object IndicatorEngine {

    fun sma(values: List<Double>, period: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        if (period <= 0 || values.size < period) return out
        var sum = 0.0
        for (i in values.indices) {
            sum += values[i]
            if (i >= period) sum -= values[i - period]
            if (i >= period - 1) out[i] = sum / period
        }
        return out
    }

    fun ema(values: List<Double>, period: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        if (period <= 0 || values.size < period) return out
        val k = 2.0 / (period + 1)
        var prev = values.take(period).average()
        out[period - 1] = prev
        for (i in period until values.size) {
            prev = values[i] * k + prev * (1.0 - k)
            out[i] = prev
        }
        return out
    }

    private fun emaNullable(values: List<Double?>, period: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        val nonNullIndices = values.indices.filter { values[it] != null }
        if (period <= 0 || nonNullIndices.size < period) return out
        val k = 2.0 / (period + 1)
        var sum = 0.0
        for (j in 0 until period) sum += values[nonNullIndices[j]]!!
        var prev = sum / period
        out[nonNullIndices[period - 1]] = prev
        for (j in period until nonNullIndices.size) {
            val idx = nonNullIndices[j]
            prev = values[idx]!! * k + prev * (1.0 - k)
            out[idx] = prev
        }
        return out
    }

    fun wma(values: List<Double>, period: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        if (period <= 0 || values.size < period) return out
        val denom = period * (period + 1) / 2.0
        for (i in period - 1 until values.size) {
            var num = 0.0
            for (w in 1..period) {
                num += values[i - period + w] * w
            }
            out[i] = num / denom
        }
        return out
    }

    private fun wmaNullable(values: List<Double?>, period: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        val nonNullIndices = values.indices.filter { values[it] != null }
        if (period <= 0 || nonNullIndices.size < period) return out
        val denom = period * (period + 1) / 2.0
        for (k in period - 1 until nonNullIndices.size) {
            var num = 0.0
            for (w in 1..period) {
                num += values[nonNullIndices[k - period + w]]!! * w
            }
            out[nonNullIndices[k]] = num / denom
        }
        return out
    }

    fun smma(values: List<Double>, period: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        if (period <= 0 || values.size < period) return out
        var prev = values.take(period).average()
        out[period - 1] = prev
        for (i in period until values.size) {
            prev = (prev * (period - 1) + values[i]) / period
            out[i] = prev
        }
        return out
    }

    fun dema(values: List<Double>, period: Int): List<Double?> {
        val e1 = ema(values, period)
        val e2 = emaNullable(e1, period)
        return values.indices.map { i ->
            val v1 = e1[i]; val v2 = e2[i]
            if (v1 != null && v2 != null) 2.0 * v1 - v2 else null
        }
    }

    fun tema(values: List<Double>, period: Int): List<Double?> {
        val e1 = ema(values, period)
        val e2 = emaNullable(e1, period)
        val e3 = emaNullable(e2, period)
        return values.indices.map { i ->
            val v1 = e1[i]; val v2 = e2[i]; val v3 = e3[i]
            if (v1 != null && v2 != null && v3 != null) 3.0 * v1 - 3.0 * v2 + v3 else null
        }
    }

    fun hma(values: List<Double>, period: Int): List<Double?> {
        val p = period.coerceAtLeast(2)
        val half = max(1, p / 2)
        val sqrtP = max(1, sqrt(p.toDouble()).roundToInt())
        val wHalf = wma(values, half)
        val wFull = wma(values, p)
        val diff = values.indices.map { i ->
            val a = wHalf[i]; val b = wFull[i]
            if (a != null && b != null) 2.0 * a - b else null
        }
        return wmaNullable(diff, sqrtP)
    }

    fun vwma(
        candles: List<Candle>,
        period: Int,
        values: List<Double> = candles.map { it.c }
    ): List<Double?> {
        val p = period.coerceAtLeast(1)
        val out = MutableList<Double?>(candles.size) { null }
        if (candles.size < p) return out
        for (i in p - 1 until candles.size) {
            var pv = 0.0
            var vSum = 0.0
            for (j in i - p + 1..i) {
                pv += values[j] * candles[j].v
                vSum += candles[j].v
            }
            out[i] = if (vSum > 0.0) pv / vSum else values[i]
        }
        return out
    }

    fun sourceSeries(candles: List<Candle>, source: IndicatorSource): List<Double> =
        candles.map { c ->
            when (source) {
                IndicatorSource.CLOSE -> c.c
                IndicatorSource.OPEN -> c.o
                IndicatorSource.HIGH -> c.h
                IndicatorSource.LOW -> c.l
                IndicatorSource.HL2 -> (c.h + c.l) * 0.5
                IndicatorSource.HLC3 -> (c.h + c.l + c.c) / 3.0
                IndicatorSource.OHLC4 -> (c.o + c.h + c.l + c.c) * 0.25
                IndicatorSource.HLCC4 -> (c.h + c.l + c.c + c.c) * 0.25
            }
        }

    private fun computeMa(
        src: List<Double>,
        maType: IndicatorMaType,
        period: Int
    ): List<Double?> = when (maType) {
        IndicatorMaType.SMA -> sma(src, period)
        IndicatorMaType.EMA -> ema(src, period)
        IndicatorMaType.WMA -> wma(src, period)
        IndicatorMaType.SMMA -> smma(src, period)
        IndicatorMaType.HMA -> hma(src, period)
    }

    private fun buildCrossoverLines(
        lineA: List<Double?>,
        lineB: List<Double?>,
        upName: String = "Cross Up",
        downName: String = "Cross Down"
    ): List<IndicatorLine> {
        val n = min(lineA.size, lineB.size)
        val up = MutableList<Double?>(n) { null }
        val down = MutableList<Double?>(n) { null }
        for (i in 1 until n) {
            val prevA = lineA[i - 1]
            val prevB = lineB[i - 1]
            val curA = lineA[i]
            val curB = lineB[i]
            if (prevA != null && prevB != null && curA != null && curB != null) {
                if (prevA <= prevB && curA > curB) {
                    up[i] = curA
                } else if (prevA >= prevB && curA < curB) {
                    down[i] = curA
                }
            }
        }
        return listOf(
            IndicatorLine(upName, up, 0xFF089981L, markerType = IndicatorMarkerType.CROSS_UP),
            IndicatorLine(downName, down, 0xFFF23645L, markerType = IndicatorMarkerType.CROSS_DOWN)
        )
    }

    private fun buildLevelCrossoverLines(
        line: List<Double?>,
        level: Double
    ): List<IndicatorLine> {
        val up = MutableList<Double?>(line.size) { null }
        val down = MutableList<Double?>(line.size) { null }
        for (i in 1 until line.size) {
            val prev = line[i - 1]
            val cur = line[i]
            if (prev != null && cur != null) {
                if (prev <= level && cur > level) up[i] = cur
                else if (prev >= level && cur < level) down[i] = cur
            }
        }
        return listOf(
            IndicatorLine("Cross Up", up, 0xFF089981L, markerType = IndicatorMarkerType.CROSS_UP),
            IndicatorLine("Cross Down", down, 0xFFF23645L, markerType = IndicatorMarkerType.CROSS_DOWN)
        )
    }

    private fun withOverlayCrossovers(
        baseLines: List<IndicatorLine>,
        primaryLine: List<Double?>,
        src: List<Double>,
        config: IndicatorConfig
    ): List<IndicatorLine> = when (config.crossoverMode) {
        CrossoverMode.OFF -> baseLines
        CrossoverMode.PRICE -> baseLines + buildCrossoverLines(src.map { it as Double? }, primaryLine)
        CrossoverMode.MA -> {
            val crossPeriod = config.crossoverPeriod.coerceAtLeast(1)
            val crossMa = computeMa(src, config.crossoverMaType, crossPeriod)
            baseLines +
                IndicatorLine(
                    name = "${config.crossoverMaType.label} $crossPeriod",
                    data = crossMa,
                    colorHex = config.type.secondaryColorHex,
                    isDashed = true
                ) +
                buildCrossoverLines(primaryLine, crossMa)
        }
        CrossoverMode.SIGNAL -> baseLines
    }

    fun stdDev(values: List<Double>, period: Int, means: List<Double?>): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        if (period <= 1 || values.size < period) return out
        for (i in period - 1 until values.size) {
            val m = means[i] ?: continue
            var sumSq = 0.0
            for (j in i - period + 1..i) {
                val d = values[j] - m
                sumSq += d * d
            }
            out[i] = sqrt(sumSq / period)
        }
        return out
    }

    fun rsi(closes: List<Double>, period: Int = 14): List<Double?> {
        val out = MutableList<Double?>(closes.size) { null }
        if (period <= 0 || closes.size <= period) return out
        var gain = 0.0
        var loss = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff >= 0) gain += diff else loss -= diff
        }
        gain /= period
        loss /= period
        out[period] = if (loss == 0.0) 100.0 else 100.0 - 100.0 / (1.0 + gain / loss)
        for (i in period + 1 until closes.size) {
            val diff = closes[i] - closes[i - 1]
            gain = (gain * (period - 1) + max(diff, 0.0)) / period
            loss = (loss * (period - 1) + max(-diff, 0.0)) / period
            out[i] = if (loss == 0.0) 100.0 else 100.0 - 100.0 / (1.0 + gain / loss)
        }
        return out
    }

    data class MacdResult(
        val macd: List<Double?>,
        val signal: List<Double?>,
        val hist: List<Double?>
    )

    fun macd(closes: List<Double>, fast: Int = 12, slow: Int = 26, signalPeriod: Int = 9): MacdResult {
        val f = ema(closes, fast)
        val s = ema(closes, slow)
        val line = closes.indices.map { i ->
            val fv = f[i]
            val sv = s[i]
            if (fv != null && sv != null) fv - sv else null
        }
        val sig = emaNullable(line, signalPeriod)
        val hist = closes.indices.map { i ->
            val l = line[i]
            val sg = sig[i]
            if (l != null && sg != null) l - sg else null
        }
        return MacdResult(line, sig, hist)
    }

    fun atr(candles: List<Candle>, period: Int = 14): List<Double?> {
        val out = MutableList<Double?>(candles.size) { null }
        if (period <= 0 || candles.size <= period) return out
        val trs = DoubleArray(candles.size)
        trs[0] = candles[0].h - candles[0].l
        for (i in 1 until candles.size) {
            val c = candles[i]
            val prevC = candles[i - 1].c
            trs[i] = max(c.h - c.l, max(abs(c.h - prevC), abs(c.l - prevC)))
        }
        var avg = trs.slice(1..period).average()
        out[period] = avg
        for (i in period + 1 until candles.size) {
            avg = (avg * (period - 1) + trs[i]) / period
            out[i] = avg
        }
        return out
    }

    fun compute(candles: List<Candle>, config: IndicatorConfig): ComputedIndicator {
        if (candles.isEmpty()) return ComputedIndicator(config, emptyList())
        val src = sourceSeries(candles, config.source)
        val p = config.period.coerceAtLeast(1)

        return when (config.type) {
            IndicatorType.SMA -> {
                val line = sma(src, p)
                ComputedIndicator(
                    config,
                    withOverlayCrossovers(listOf(IndicatorLine("SMA", line, config.type.primaryColorHex)), line, src, config)
                )
            }

            IndicatorType.EMA -> {
                val line = ema(src, p)
                ComputedIndicator(
                    config,
                    withOverlayCrossovers(listOf(IndicatorLine("EMA", line, config.type.primaryColorHex)), line, src, config)
                )
            }

            IndicatorType.WMA -> {
                val line = wma(src, p)
                ComputedIndicator(
                    config,
                    withOverlayCrossovers(listOf(IndicatorLine("WMA", line, config.type.primaryColorHex)), line, src, config)
                )
            }

            IndicatorType.DEMA -> {
                val line = dema(src, p)
                ComputedIndicator(
                    config,
                    withOverlayCrossovers(listOf(IndicatorLine("DEMA", line, config.type.primaryColorHex)), line, src, config)
                )
            }

            IndicatorType.TEMA -> {
                val line = tema(src, p)
                ComputedIndicator(
                    config,
                    withOverlayCrossovers(listOf(IndicatorLine("TEMA", line, config.type.primaryColorHex)), line, src, config)
                )
            }

            IndicatorType.HMA -> {
                val line = hma(src, p)
                ComputedIndicator(
                    config,
                    withOverlayCrossovers(listOf(IndicatorLine("HMA", line, config.type.primaryColorHex)), line, src, config)
                )
            }

            IndicatorType.SMMA -> {
                val line = smma(src, p)
                ComputedIndicator(
                    config,
                    withOverlayCrossovers(listOf(IndicatorLine("SMMA", line, config.type.primaryColorHex)), line, src, config)
                )
            }

            IndicatorType.VWMA -> {
                val line = vwma(candles, p, src)
                ComputedIndicator(
                    config,
                    withOverlayCrossovers(listOf(IndicatorLine("VWMA", line, config.type.primaryColorHex)), line, src, config)
                )
            }

            IndicatorType.TRIPLE_SMA -> {
                val p2 = config.period2.coerceAtLeast(1)
                val p3 = config.period3.coerceAtLeast(1)
                val l1 = sma(src, p)
                val l2 = sma(src, p2)
                val l3 = sma(src, p3)
                val base = listOf(
                    IndicatorLine("SMA $p", l1, config.type.primaryColorHex),
                    IndicatorLine("SMA $p2", l2, config.type.secondaryColorHex),
                    IndicatorLine("SMA $p3", l3, config.type.tertiaryColorHex)
                )
                val extra = when (config.crossoverMode) {
                    CrossoverMode.SIGNAL -> buildCrossoverLines(l1, l2, "Fast×Mid Up", "Fast×Mid Dn") +
                        buildCrossoverLines(l2, l3, "Mid×Slow Up", "Mid×Slow Dn")
                    CrossoverMode.PRICE -> buildCrossoverLines(src.map { it as Double? }, l1)
                    else -> emptyList()
                }
                ComputedIndicator(config, base + extra)
            }

            IndicatorType.TRIPLE_EMA -> {
                val p2 = config.period2.coerceAtLeast(1)
                val p3 = config.period3.coerceAtLeast(1)
                val l1 = ema(src, p)
                val l2 = ema(src, p2)
                val l3 = ema(src, p3)
                val base = listOf(
                    IndicatorLine("EMA $p", l1, config.type.primaryColorHex),
                    IndicatorLine("EMA $p2", l2, config.type.secondaryColorHex),
                    IndicatorLine("EMA $p3", l3, config.type.tertiaryColorHex)
                )
                val extra = when (config.crossoverMode) {
                    CrossoverMode.SIGNAL -> buildCrossoverLines(l1, l2, "Fast×Mid Up", "Fast×Mid Dn") +
                        buildCrossoverLines(l2, l3, "Mid×Slow Up", "Mid×Slow Dn")
                    CrossoverMode.PRICE -> buildCrossoverLines(src.map { it as Double? }, l1)
                    else -> emptyList()
                }
                ComputedIndicator(config, base + extra)
            }

            IndicatorType.TRIPLE_MA -> {
                val p2 = config.period2.coerceAtLeast(1)
                val p3 = config.period3.coerceAtLeast(1)
                val l1 = computeMa(src, config.maType, p)
                val l2 = computeMa(src, config.maType, p2)
                val l3 = computeMa(src, config.maType, p3)
                val lbl = config.maType.label
                val base = listOf(
                    IndicatorLine("$lbl $p", l1, config.type.primaryColorHex),
                    IndicatorLine("$lbl $p2", l2, config.type.secondaryColorHex),
                    IndicatorLine("$lbl $p3", l3, config.type.tertiaryColorHex)
                )
                val extra = when (config.crossoverMode) {
                    CrossoverMode.SIGNAL -> buildCrossoverLines(l1, l2, "Fast×Mid Up", "Fast×Mid Dn") +
                        buildCrossoverLines(l2, l3, "Mid×Slow Up", "Mid×Slow Dn")
                    CrossoverMode.PRICE -> buildCrossoverLines(src.map { it as Double? }, l1)
                    else -> emptyList()
                }
                ComputedIndicator(config, base + extra)
            }

            IndicatorType.SUPERTREND -> {
                val atrVals = atr(candles, p)
                val mult = config.mult.coerceAtLeast(0.5)
                val upTrend = MutableList<Double?>(candles.size) { null }
                val dnTrend = MutableList<Double?>(candles.size) { null }
                val finalUpper = DoubleArray(candles.size)
                val finalLower = DoubleArray(candles.size)
                var bull = true
                for (i in candles.indices) {
                    val a = atrVals[i] ?: continue
                    val hl2 = (candles[i].h + candles[i].l) * 0.5
                    val basicUp = hl2 + mult * a
                    val basicDn = hl2 - mult * a
                    if (i == 0 || atrVals[i - 1] == null) {
                        finalUpper[i] = basicUp
                        finalLower[i] = basicDn
                    } else {
                        finalUpper[i] = if (basicUp < finalUpper[i - 1] || candles[i - 1].c > finalUpper[i - 1]) basicUp else finalUpper[i - 1]
                        finalLower[i] = if (basicDn > finalLower[i - 1] || candles[i - 1].c < finalLower[i - 1]) basicDn else finalLower[i - 1]
                        bull = when {
                            bull && candles[i].c < finalLower[i] -> false
                            !bull && candles[i].c > finalUpper[i] -> true
                            else -> bull
                        }
                    }
                    if (bull) upTrend[i] = finalLower[i] else dnTrend[i] = finalUpper[i]
                }
                ComputedIndicator(
                    config,
                    listOf(
                        IndicatorLine("Bull", upTrend, config.type.primaryColorHex),
                        IndicatorLine("Bear", dnTrend, config.type.secondaryColorHex)
                    )
                )
            }

            IndicatorType.PSAR -> {
                val step = config.mult.coerceIn(0.005, 0.2)
                val maxAf = 0.20
                val sarLine = MutableList<Double?>(candles.size) { null }
                if (candles.size >= 3) {
                    var up = candles[1].c >= candles[0].c
                    var sar = if (up) candles[0].l else candles[0].h
                    var ep = if (up) candles[1].h else candles[1].l
                    var af = step
                    for (i in 2 until candles.size) {
                        sar += af * (ep - sar)
                        if (up) {
                            sar = min(sar, min(candles[i - 1].l, candles[i - 2].l))
                            if (candles[i].l < sar) {
                                up = false
                                sar = ep
                                ep = candles[i].l
                                af = step
                            } else if (candles[i].h > ep) {
                                ep = candles[i].h
                                af = min(maxAf, af + step)
                            }
                        } else {
                            sar = max(sar, max(candles[i - 1].h, candles[i - 2].h))
                            if (candles[i].h > sar) {
                                up = true
                                sar = ep
                                ep = candles[i].h
                                af = step
                            } else if (candles[i].l < ep) {
                                ep = candles[i].l
                                af = min(maxAf, af + step)
                            }
                        }
                        sarLine[i] = sar
                    }
                }
                ComputedIndicator(
                    config,
                    listOf(IndicatorLine("PSAR", sarLine, config.type.primaryColorHex, isDots = true))
                )
            }

            IndicatorType.ICHIMOKU -> {
                val convLen = p
                val baseLen = config.period2.coerceAtLeast(2)
                val spanBLen = config.period3.coerceAtLeast(4)
                fun midpoint(len: Int, i: Int): Double? {
                    if (i < len - 1) return null
                    var hi = Double.NEGATIVE_INFINITY
                    var lo = Double.POSITIVE_INFINITY
                    for (j in i - len + 1..i) {
                        hi = max(hi, candles[j].h)
                        lo = min(lo, candles[j].l)
                    }
                    return (hi + lo) * 0.5
                }
                val tenkan = candles.indices.map { midpoint(convLen, it) }
                val kijun = candles.indices.map { midpoint(baseLen, it) }
                val spanA = candles.indices.map { i ->
                    val t = tenkan[i]; val k = kijun[i]
                    if (t != null && k != null) (t + k) * 0.5 else null
                }
                val spanB = candles.indices.map { midpoint(spanBLen, it) }
                val base = listOf(
                    IndicatorLine("Tenkan", tenkan, config.type.primaryColorHex),
                    IndicatorLine("Kijun", kijun, config.type.secondaryColorHex),
                    IndicatorLine("Span A", spanA, config.type.tertiaryColorHex),
                    IndicatorLine("Span B", spanB, 0xFFE57373L)
                )
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) {
                    buildCrossoverLines(tenkan, kijun, "TK Cross Up", "TK Cross Dn")
                } else emptyList()
                ComputedIndicator(config, base + extra)
            }

            IndicatorType.PIVOTS -> {
                val pivot = MutableList<Double?>(candles.size) { null }
                val r1 = MutableList<Double?>(candles.size) { null }
                val s1 = MutableList<Double?>(candles.size) { null }
                var curDay = -1L
                var dayHi = Double.NEGATIVE_INFINITY
                var dayLo = Double.POSITIVE_INFINITY
                var dayCl = candles.first().c
                var activeP: Double? = null
                var activeR1: Double? = null
                var activeS1: Double? = null
                for (i in candles.indices) {
                    val c = candles[i]
                    val day = c.t / 86_400_000L
                    if (day != curDay) {
                        if (curDay != -1L && dayHi.isFinite() && dayLo.isFinite()) {
                            val pp = (dayHi + dayLo + dayCl) / 3.0
                            activeP = pp
                            activeR1 = 2.0 * pp - dayLo
                            activeS1 = 2.0 * pp - dayHi
                        }
                        curDay = day
                        dayHi = c.h
                        dayLo = c.l
                        dayCl = c.c
                    } else {
                        dayHi = max(dayHi, c.h)
                        dayLo = min(dayLo, c.l)
                        dayCl = c.c
                    }
                    pivot[i] = activeP
                    r1[i] = activeR1
                    s1[i] = activeS1
                }
                ComputedIndicator(
                    config,
                    listOf(
                        IndicatorLine("P", pivot, config.type.primaryColorHex),
                        IndicatorLine("R1", r1, config.type.secondaryColorHex),
                        IndicatorLine("S1", s1, config.type.tertiaryColorHex)
                    )
                )
            }

            IndicatorType.BB -> {
                val mid = sma(src, p)
                val sd = stdDev(src, p, mid)
                val upper = src.indices.map { i ->
                    val m = mid[i]; val d = sd[i]
                    if (m != null && d != null) m + config.mult * d else null
                }
                val lower = src.indices.map { i ->
                    val m = mid[i]; val d = sd[i]
                    if (m != null && d != null) m - config.mult * d else null
                }
                val base = listOf(
                    IndicatorLine("Upper", upper, config.type.primaryColorHex),
                    IndicatorLine("Basis", mid, config.type.secondaryColorHex),
                    IndicatorLine("Lower", lower, config.type.tertiaryColorHex)
                )
                ComputedIndicator(config, withOverlayCrossovers(base, mid, src, config))
            }

            IndicatorType.KELTNER -> {
                val emaLen = p
                val atrLen = config.period2.coerceAtLeast(1)
                val mid = ema(src, emaLen)
                val a = atr(candles, atrLen)
                val upper = src.indices.map { i ->
                    val m = mid[i]; val av = a[i]
                    if (m != null && av != null) m + config.mult * av else null
                }
                val lower = src.indices.map { i ->
                    val m = mid[i]; val av = a[i]
                    if (m != null && av != null) m - config.mult * av else null
                }
                val base = listOf(
                    IndicatorLine("Upper", upper, config.type.primaryColorHex),
                    IndicatorLine("Basis", mid, config.type.secondaryColorHex),
                    IndicatorLine("Lower", lower, config.type.tertiaryColorHex)
                )
                ComputedIndicator(config, withOverlayCrossovers(base, mid, src, config))
            }

            IndicatorType.DONCHIAN -> {
                val dp = p.coerceAtLeast(2)
                val upper = MutableList<Double?>(candles.size) { null }
                val lower = MutableList<Double?>(candles.size) { null }
                for (i in dp - 1 until candles.size) {
                    var hi = Double.NEGATIVE_INFINITY
                    var lo = Double.POSITIVE_INFINITY
                    for (j in i - dp + 1..i) {
                        hi = max(hi, candles[j].h)
                        lo = min(lo, candles[j].l)
                    }
                    upper[i] = hi
                    lower[i] = lo
                }
                ComputedIndicator(
                    config,
                    listOf(
                        IndicatorLine("Upper", upper, config.type.primaryColorHex),
                        IndicatorLine("Lower", lower, config.type.secondaryColorHex)
                    )
                )
            }

            IndicatorType.ENVELOPE -> {
                val mid = sma(src, p)
                val frac = (config.mult / 100.0).coerceAtLeast(0.002)
                val upper = mid.map { it?.times(1.0 + frac) }
                val lower = mid.map { it?.times(1.0 - frac) }
                val base = listOf(
                    IndicatorLine("Upper", upper, config.type.primaryColorHex),
                    IndicatorLine("Basis", mid, config.type.secondaryColorHex),
                    IndicatorLine("Lower", lower, config.type.tertiaryColorHex)
                )
                ComputedIndicator(config, withOverlayCrossovers(base, mid, src, config))
            }

            IndicatorType.VWAP -> {
                var cumPv = 0.0
                var cumV = 0.0
                var lastDay = -1L
                val vwap = candles.mapIndexed { i, c ->
                    val day = c.t / 86_400_000L
                    if (day != lastDay) {
                        cumPv = 0.0
                        cumV = 0.0
                        lastDay = day
                    }
                    val typical = src[i]
                    cumPv += typical * c.v
                    cumV += c.v
                    if (cumV > 0.0) cumPv / cumV else typical
                }
                ComputedIndicator(
                    config,
                    withOverlayCrossovers(listOf(IndicatorLine("VWAP", vwap, config.type.primaryColorHex)), vwap, src, config)
                )
            }

            IndicatorType.RSI -> {
                val line = rsi(src, p)
                val base = listOf(IndicatorLine("RSI", line, config.type.primaryColorHex))
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) buildLevelCrossoverLines(line, 50.0) else emptyList()
                ComputedIndicator(
                    config,
                    base + extra,
                    levels = listOf(30.0, 50.0, 70.0),
                    rangeMin = 0.0,
                    rangeMax = 100.0
                )
            }

            IndicatorType.MACD -> {
                val m = macd(src, p, config.period2.coerceAtLeast(p + 1), config.period3.coerceAtLeast(1))
                val base = listOf(
                    IndicatorLine("Hist", m.hist, config.type.tertiaryColorHex, isHistogram = true),
                    IndicatorLine("MACD", m.macd, config.type.primaryColorHex),
                    IndicatorLine("Signal", m.signal, config.type.secondaryColorHex)
                )
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) buildCrossoverLines(m.macd, m.signal) else emptyList()
                ComputedIndicator(
                    config,
                    base + extra,
                    levels = listOf(0.0)
                )
            }

            IndicatorType.STOCH -> {
                val kLen = p
                val dLen = config.period2.coerceAtLeast(1)
                val kLine = MutableList<Double?>(candles.size) { null }
                for (i in kLen - 1 until candles.size) {
                    var hi = Double.NEGATIVE_INFINITY
                    var lo = Double.POSITIVE_INFINITY
                    for (j in i - kLen + 1..i) {
                        hi = max(hi, candles[j].h)
                        lo = min(lo, candles[j].l)
                    }
                    kLine[i] = if (hi == lo) 50.0 else ((candles[i].c - lo) / (hi - lo)) * 100.0
                }
                val dLine = MutableList<Double?>(candles.size) { null }
                for (i in kLen - 1 + dLen - 1 until candles.size) {
                    val vals = (i - dLen + 1..i).mapNotNull { kLine[it] }
                    if (vals.size == dLen) dLine[i] = vals.average()
                }
                val base = listOf(
                    IndicatorLine("%K", kLine, config.type.primaryColorHex),
                    IndicatorLine("%D", dLine, config.type.secondaryColorHex)
                )
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) buildCrossoverLines(kLine, dLine) else emptyList()
                ComputedIndicator(
                    config,
                    base + extra,
                    levels = listOf(20.0, 80.0),
                    rangeMin = 0.0,
                    rangeMax = 100.0
                )
            }

            IndicatorType.STOCH_RSI -> {
                val rsiLen = p
                val stochLen = config.period2.coerceAtLeast(2)
                val smoothD = config.period3.coerceAtLeast(1)
                val rsiVals = rsi(src, rsiLen)
                val kLine = MutableList<Double?>(candles.size) { null }
                for (i in candles.indices) {
                    if (i < stochLen - 1) continue
                    val window = (i - stochLen + 1..i).mapNotNull { rsiVals[it] }
                    if (window.size < stochLen) continue
                    val lo = window.min()
                    val hi = window.max()
                    val cur = rsiVals[i] ?: continue
                    kLine[i] = if (hi == lo) 50.0 else ((cur - lo) / (hi - lo)) * 100.0
                }
                val dLine = MutableList<Double?>(candles.size) { null }
                for (i in candles.indices) {
                    if (i < smoothD - 1) continue
                    val window = (i - smoothD + 1..i).mapNotNull { kLine[it] }
                    if (window.size == smoothD) dLine[i] = window.average()
                }
                val base = listOf(
                    IndicatorLine("%K", kLine, config.type.primaryColorHex),
                    IndicatorLine("%D", dLine, config.type.secondaryColorHex)
                )
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) buildCrossoverLines(kLine, dLine) else emptyList()
                ComputedIndicator(
                    config,
                    base + extra,
                    levels = listOf(20.0, 80.0),
                    rangeMin = 0.0,
                    rangeMax = 100.0
                )
            }

            IndicatorType.CCI -> {
                val cp = p.coerceAtLeast(2)
                val tp = src
                val tpSma = sma(tp, cp)
                val cci = MutableList<Double?>(candles.size) { null }
                for (i in cp - 1 until candles.size) {
                    val m = tpSma[i] ?: continue
                    var devSum = 0.0
                    for (j in i - cp + 1..i) devSum += abs(tp[j] - m)
                    val md = devSum / cp
                    cci[i] = if (md == 0.0) 0.0 else (tp[i] - m) / (0.015 * md)
                }
                val base = listOf(IndicatorLine("CCI", cci, config.type.primaryColorHex))
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) buildLevelCrossoverLines(cci, 0.0) else emptyList()
                ComputedIndicator(
                    config,
                    base + extra,
                    levels = listOf(-100.0, 0.0, 100.0)
                )
            }

            IndicatorType.WILLR -> {
                val wp = p.coerceAtLeast(2)
                val line = MutableList<Double?>(candles.size) { null }
                for (i in wp - 1 until candles.size) {
                    var hi = Double.NEGATIVE_INFINITY
                    var lo = Double.POSITIVE_INFINITY
                    for (j in i - wp + 1..i) {
                        hi = max(hi, candles[j].h)
                        lo = min(lo, candles[j].l)
                    }
                    line[i] = if (hi == lo) -50.0 else ((hi - candles[i].c) / (hi - lo)) * -100.0
                }
                ComputedIndicator(
                    config,
                    listOf(IndicatorLine("%R", line, config.type.primaryColorHex)),
                    levels = listOf(-80.0, -20.0),
                    rangeMin = -100.0,
                    rangeMax = 0.0
                )
            }

            IndicatorType.ROC -> {
                val line = src.indices.map { i ->
                    if (i >= p && src[i - p] != 0.0) ((src[i] - src[i - p]) / src[i - p]) * 100.0 else null
                }
                val base = listOf(IndicatorLine("ROC", line, config.type.primaryColorHex))
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) buildLevelCrossoverLines(line, 0.0) else emptyList()
                ComputedIndicator(
                    config,
                    base + extra,
                    levels = listOf(0.0)
                )
            }

            IndicatorType.MOM -> {
                val line = src.indices.map { i ->
                    if (i >= p) src[i] - src[i - p] else null
                }
                val base = listOf(IndicatorLine("Mom", line, config.type.primaryColorHex))
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) buildLevelCrossoverLines(line, 0.0) else emptyList()
                ComputedIndicator(
                    config,
                    base + extra,
                    levels = listOf(0.0)
                )
            }

            IndicatorType.AO -> {
                val fastLen = p
                val slowLen = config.period2.coerceAtLeast(fastLen + 1)
                val medians = candles.map { (it.h + it.l) * 0.5 }
                val sFast = sma(medians, fastLen)
                val sSlow = sma(medians, slowLen)
                val ao = candles.indices.map { i ->
                    val f = sFast[i]; val s = sSlow[i]
                    if (f != null && s != null) f - s else null
                }
                val base = listOf(IndicatorLine("AO", ao, config.type.primaryColorHex, isHistogram = true))
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) buildLevelCrossoverLines(ao, 0.0) else emptyList()
                ComputedIndicator(
                    config,
                    base + extra,
                    levels = listOf(0.0)
                )
            }

            IndicatorType.TRIX -> {
                val e1 = ema(src, p)
                val e2 = emaNullable(e1, p)
                val e3 = emaNullable(e2, p)
                val line = MutableList<Double?>(candles.size) { null }
                for (i in 1 until candles.size) {
                    val cur = e3[i]; val prev = e3[i - 1]
                    if (cur != null && prev != null && prev != 0.0) {
                        line[i] = ((cur - prev) / prev) * 100.0
                    }
                }
                val base = listOf(IndicatorLine("TRIX", line, config.type.primaryColorHex))
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) buildLevelCrossoverLines(line, 0.0) else emptyList()
                ComputedIndicator(
                    config,
                    base + extra,
                    levels = listOf(0.0)
                )
            }

            IndicatorType.UO -> {
                val p1 = p
                val p2 = config.period2.coerceAtLeast(p1 + 1)
                val p3 = config.period3.coerceAtLeast(p2 + 1)
                val bp = DoubleArray(candles.size)
                val tr = DoubleArray(candles.size)
                for (i in 1 until candles.size) {
                    val prevC = candles[i - 1].c
                    val trueLow = min(candles[i].l, prevC)
                    val trueHigh = max(candles[i].h, prevC)
                    bp[i] = candles[i].c - trueLow
                    tr[i] = max(1e-9, trueHigh - trueLow)
                }
                fun avgRatio(len: Int, i: Int): Double? {
                    if (i < len) return null
                    var sumBp = 0.0; var sumTr = 0.0
                    for (j in i - len + 1..i) { sumBp += bp[j]; sumTr += tr[j] }
                    return if (sumTr > 0.0) sumBp / sumTr else 0.0
                }
                val uo = candles.indices.map { i ->
                    val a1 = avgRatio(p1, i)
                    val a2 = avgRatio(p2, i)
                    val a3 = avgRatio(p3, i)
                    if (a1 != null && a2 != null && a3 != null) 100.0 * (4.0 * a1 + 2.0 * a2 + a3) / 7.0 else null
                }
                ComputedIndicator(
                    config,
                    listOf(IndicatorLine("UO", uo, config.type.primaryColorHex)),
                    levels = listOf(30.0, 70.0),
                    rangeMin = 0.0,
                    rangeMax = 100.0
                )
            }

            IndicatorType.ADX -> {
                val ap = p.coerceAtLeast(2)
                val plusDi = MutableList<Double?>(candles.size) { null }
                val minusDi = MutableList<Double?>(candles.size) { null }
                val adxLine = MutableList<Double?>(candles.size) { null }
                if (candles.size > ap * 2) {
                    val trs = DoubleArray(candles.size)
                    val dmPlus = DoubleArray(candles.size)
                    val dmMinus = DoubleArray(candles.size)
                    for (i in 1 until candles.size) {
                        val c = candles[i]; val prev = candles[i - 1]
                        trs[i] = max(c.h - c.l, max(abs(c.h - prev.c), abs(c.l - prev.c)))
                        val upMove = c.h - prev.h
                        val dnMove = prev.l - c.l
                        dmPlus[i] = if (upMove > dnMove && upMove > 0) upMove else 0.0
                        dmMinus[i] = if (dnMove > upMove && dnMove > 0) dnMove else 0.0
                    }
                    var smTr = trs.slice(1..ap).sum()
                    var smPlus = dmPlus.slice(1..ap).sum()
                    var smMinus = dmMinus.slice(1..ap).sum()
                    val dxList = MutableList<Double?>(candles.size) { null }
                    for (i in ap until candles.size) {
                        if (i > ap) {
                            smTr = smTr - smTr / ap + trs[i]
                            smPlus = smPlus - smPlus / ap + dmPlus[i]
                            smMinus = smMinus - smMinus / ap + dmMinus[i]
                        }
                        if (smTr > 0) {
                            val pdi = 100.0 * smPlus / smTr
                            val mdi = 100.0 * smMinus / smTr
                            plusDi[i] = pdi
                            minusDi[i] = mdi
                            val sumDi = pdi + mdi
                            dxList[i] = if (sumDi > 0) 100.0 * abs(pdi - mdi) / sumDi else 0.0
                        }
                    }
                    val firstValid = dxList.indices.filter { dxList[it] != null }
                    if (firstValid.size >= ap) {
                        var adxVal = (0 until ap).sumOf { dxList[firstValid[it]]!! } / ap
                        adxLine[firstValid[ap - 1]] = adxVal
                        for (k in ap until firstValid.size) {
                            val idx = firstValid[k]
                            adxVal = (adxVal * (ap - 1) + dxList[idx]!!) / ap
                            adxLine[idx] = adxVal
                        }
                    }
                }
                val adxBase = listOf(
                    IndicatorLine("ADX", adxLine, config.type.primaryColorHex),
                    IndicatorLine("+DI", plusDi, config.type.secondaryColorHex),
                    IndicatorLine("-DI", minusDi, config.type.tertiaryColorHex)
                )
                val adxExtra = if (config.crossoverMode == CrossoverMode.SIGNAL) {
                    buildCrossoverLines(plusDi, minusDi, "+DI×-DI Up", "+DI×-DI Dn")
                } else emptyList()
                ComputedIndicator(
                    config,
                    adxBase + adxExtra,
                    levels = listOf(25.0),
                    rangeMin = 0.0,
                    rangeMax = 100.0
                )
            }

            IndicatorType.AROON -> {
                val up = MutableList<Double?>(candles.size) { null }
                val down = MutableList<Double?>(candles.size) { null }
                for (i in p until candles.size) {
                    var hiIdx = i; var loIdx = i
                    for (j in i - p..i) {
                        if (candles[j].h >= candles[hiIdx].h) hiIdx = j
                        if (candles[j].l <= candles[loIdx].l) loIdx = j
                    }
                    up[i] = ((p - (i - hiIdx)) * 100.0) / p
                    down[i] = ((p - (i - loIdx)) * 100.0) / p
                }
                val base = listOf(
                    IndicatorLine("Up", up, config.type.primaryColorHex),
                    IndicatorLine("Down", down, config.type.secondaryColorHex)
                )
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) buildCrossoverLines(up, down) else emptyList()
                ComputedIndicator(
                    config,
                    base + extra,
                    levels = listOf(30.0, 70.0),
                    rangeMin = 0.0,
                    rangeMax = 100.0
                )
            }

            IndicatorType.ZSCORE -> {
                val zp = p.coerceAtLeast(2)
                val means = sma(src, zp)
                val sds = stdDev(src, zp, means)
                val z = src.indices.map { i ->
                    val m = means[i]; val s = sds[i]
                    if (m != null && s != null && s > 0) (src[i] - m) / s else null
                }
                val base = listOf(IndicatorLine("Z", z, config.type.primaryColorHex))
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) buildLevelCrossoverLines(z, 0.0) else emptyList()
                ComputedIndicator(
                    config,
                    base + extra,
                    levels = listOf(-2.0, 0.0, 2.0)
                )
            }

            IndicatorType.ATR -> ComputedIndicator(
                config,
                listOf(IndicatorLine("ATR", atr(candles, p), config.type.primaryColorHex))
            )

            IndicatorType.BBW -> {
                val mid = sma(src, p)
                val sd = stdDev(src, p, mid)
                val bbw = src.indices.map { i ->
                    val m = mid[i]; val d = sd[i]
                    if (m != null && d != null && m > 0.0) (2.0 * config.mult * d / m) * 100.0 else null
                }
                ComputedIndicator(
                    config,
                    listOf(IndicatorLine("BBW%", bbw, config.type.primaryColorHex))
                )
            }

            IndicatorType.CMF -> {
                val cmf = MutableList<Double?>(candles.size) { null }
                val mfv = DoubleArray(candles.size) { i ->
                    val c = candles[i]
                    val rng = c.h - c.l
                    if (rng > 0.0) (((c.c - c.l) - (c.h - c.c)) / rng) * c.v else 0.0
                }
                for (i in p - 1 until candles.size) {
                    var sumMfv = 0.0; var sumVol = 0.0
                    for (j in i - p + 1..i) {
                        sumMfv += mfv[j]
                        sumVol += candles[j].v
                    }
                    cmf[i] = if (sumVol > 0.0) sumMfv / sumVol else 0.0
                }
                val base = listOf(IndicatorLine("CMF", cmf, config.type.primaryColorHex, isArea = true))
                val extra = if (config.crossoverMode == CrossoverMode.SIGNAL) buildLevelCrossoverLines(cmf, 0.0) else emptyList()
                ComputedIndicator(
                    config,
                    base + extra,
                    levels = listOf(0.0),
                    rangeMin = -1.0,
                    rangeMax = 1.0
                )
            }

            IndicatorType.MFI -> {
                val mfi = MutableList<Double?>(candles.size) { null }
                if (candles.size > p) {
                    val tp = candles.map { (it.h + it.l + it.c) / 3.0 }
                    val rmf = DoubleArray(candles.size) { tp[it] * candles[it].v }
                    for (i in p until candles.size) {
                        var pos = 0.0; var neg = 0.0
                        for (j in i - p + 1..i) {
                            if (tp[j] > tp[j - 1]) pos += rmf[j]
                            else if (tp[j] < tp[j - 1]) neg += rmf[j]
                        }
                        mfi[i] = if (neg == 0.0) 100.0 else 100.0 - 100.0 / (1.0 + pos / neg)
                    }
                }
                ComputedIndicator(
                    config,
                    listOf(IndicatorLine("MFI", mfi, config.type.primaryColorHex)),
                    levels = listOf(20.0, 80.0),
                    rangeMin = 0.0,
                    rangeMax = 100.0
                )
            }

            IndicatorType.OBV -> {
                var obv = 0.0
                val line = candles.mapIndexed { i, c ->
                    if (i > 0) {
                        if (c.c > candles[i - 1].c) obv += c.v
                        else if (c.c < candles[i - 1].c) obv -= c.v
                    }
                    obv
                }
                ComputedIndicator(config, listOf(IndicatorLine("OBV", line, config.type.primaryColorHex)))
            }

            IndicatorType.CVD -> {
                var cvd = 0.0
                val line = candles.map { c ->
                    val range = c.h - c.l
                    if (range > 0) cvd += c.v * (((c.c - c.l) - (c.h - c.c)) / range)
                    cvd
                }
                ComputedIndicator(
                    config,
                    listOf(IndicatorLine("CVD", line, config.type.primaryColorHex, isArea = true)),
                    levels = listOf(0.0)
                )
            }
        }
    }

    /** On-device technical signal scanner across watchlist symbols. */
    fun analyzeSignal(
        instrument: MarketInstrument,
        candles: List<Candle>,
        isSimulated: Boolean
    ): TechnicalSignal? {
        if (candles.size < 60) return null
        val closes = candles.map { it.c }
        val last = candles.last()
        val prev = candles[candles.size - 2]
        val ema20 = ema(closes, 20).lastOrNull() ?: last.c
        val ema50 = ema(closes, 50).lastOrNull() ?: last.c
        val rsiVal = rsi(closes, 14).lastOrNull()
        val macdRes = macd(closes)
        val histNow = macdRes.hist.lastOrNull()
        val histPrev = macdRes.hist.getOrNull(macdRes.hist.size - 2)
        val atrVal = atr(candles, 14).lastOrNull()
        val atrPct = if (atrVal != null && last.c > 0) (atrVal / last.c) * 100.0 else null

        val lookback = candles.subList(max(0, candles.size - 21), candles.size - 1)
        val rangeHigh = lookback.maxOf { it.h }
        val rangeLow = lookback.minOf { it.l }

        var score = 0
        val reasons = mutableListOf<String>()

        if (ema20 > ema50) {
            score += 1
            reasons.add("EMA 20 is above EMA 50 (uptrend structure)")
        } else if (ema20 < ema50) {
            score -= 1
            reasons.add("EMA 20 is below EMA 50 (downtrend structure)")
        }

        if (last.c > ema20 && last.c > ema50) {
            score += 1
            reasons.add("Price trading above both EMA 20 and EMA 50")
        } else if (last.c < ema20 && last.c < ema50) {
            score -= 1
            reasons.add("Price trading below both EMA 20 and EMA 50")
        }

        if (rsiVal != null) {
            when {
                rsiVal >= 70.0 -> {
                    score -= 1
                    reasons.add("RSI ${rsiVal.toInt()} signals overbought exhaustion")
                }
                rsiVal <= 30.0 -> {
                    score += 1
                    reasons.add("RSI ${rsiVal.toInt()} signals oversold bounce zone")
                }
                rsiVal > 55.0 -> {
                    score += 1
                    reasons.add("RSI ${rsiVal.toInt()} shows bullish momentum")
                }
                rsiVal < 45.0 -> {
                    score -= 1
                    reasons.add("RSI ${rsiVal.toInt()} shows bearish momentum")
                }
            }
        }

        if (histNow != null && histPrev != null) {
            if (histNow > 0 && histPrev <= 0) {
                score += 2
                reasons.add("MACD histogram crossed positive")
            } else if (histNow < 0 && histPrev >= 0) {
                score -= 2
                reasons.add("MACD histogram crossed negative")
            } else if (histNow > histPrev) {
                score += 1
                reasons.add("MACD momentum expanding upward")
            } else if (histNow < histPrev) {
                score -= 1
                reasons.add("MACD momentum fading downward")
            }
        }

        if (last.c > rangeHigh && prev.c <= rangeHigh) {
            score += 2
            reasons.add("20-bar range high breakout")
        } else if (last.c < rangeLow && prev.c >= rangeLow) {
            score -= 2
            reasons.add("20-bar range low breakdown")
        }

        val bias = when {
            score >= 2 -> SignalBias.BULLISH
            score <= -2 -> SignalBias.BEARISH
            else -> SignalBias.NEUTRAL
        }
        val signalLabel = when {
            score >= 4 -> "STRONG BUY"
            score >= 2 -> "BUY"
            score <= -4 -> "STRONG SELL"
            score <= -2 -> "SELL"
            else -> "HOLD"
        }
        val confidence = (45 + abs(score) * 9).coerceIn(30, 96)
        val chgPct = instrument.changePercent ?: run {
            val baseOpen = candles.first().o
            if (baseOpen > 0) ((last.c - baseOpen) / baseOpen) * 100.0 else null
        }

        return TechnicalSignal(
            instrument = instrument,
            price = instrument.price ?: last.c,
            changePct = chgPct,
            bias = bias,
            signalLabel = signalLabel,
            confidence = confidence,
            rsi = rsiVal,
            macdHist = histNow,
            ema20 = ema20,
            ema50 = ema50,
            atrPct = atrPct,
            reasons = reasons.ifEmpty { listOf("Consolidating near short-term equilibrium") },
            isSimulated = isSimulated
        )
    }
}
