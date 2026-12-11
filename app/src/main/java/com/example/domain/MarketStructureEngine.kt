package com.example.domain

import com.example.model.ActiveStructureLevel
import com.example.model.Candle
import com.example.model.HtfLevelKind
import com.example.model.HtfStructureLevel
import com.example.model.MarketStructureConfig
import com.example.model.MarketStructureResult
import com.example.model.StructureBreakEvent
import com.example.model.StructureBreakKind
import com.example.model.StructureExtremeKind
import com.example.model.StructureScope
import com.example.model.SwingPointMarker
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min

object MarketStructureEngine {

    private const val DAY_MS = 86_400_000L
    private const val WEEK_MS = 7L * DAY_MS
    // 1970-01-01 UTC was Thursday; adding 3 days aligns Monday 00:00 UTC to week boundaries.
    private const val MONDAY_EPOCH_SHIFT_MS = 3L * DAY_MS

    private data class PivotState(
        val barIndex: Int,
        val price: Double,
        var crossed: Boolean = false
    )

    private data class ScopeAnalysis(
        val breaks: List<StructureBreakEvent>,
        val swingPoints: List<SwingPointMarker>,
        val activeHigh: ActiveStructureLevel?,
        val activeLow: ActiveStructureLevel?
    )

    fun compute(candles: List<Candle>, config: MarketStructureConfig): MarketStructureResult {
        if (candles.isEmpty()) {
            return MarketStructureResult(
                breaks = emptyList(),
                swingPoints = emptyList(),
                activeLevels = emptyList(),
                htfLevels = emptyList()
            )
        }

        val maxExternalLen = max(3, (candles.size - 3) / 4)
        val extLen = config.externalSwingLength.coerceIn(3, 60).coerceAtMost(maxExternalLen)
        val intLen = config.internalSwingLength.coerceIn(2, 30).coerceAtMost(max(2, extLen - 1))

        val internalNeeded = config.showInternalChoch ||
            config.showInternalBos ||
            config.showInternalHigh ||
            config.showInternalLow
        val externalNeeded = config.showExternalChoch ||
            config.showExternalBos ||
            config.showExternalHigh ||
            config.showExternalLow

        val internalRes = if (internalNeeded && candles.size >= intLen * 2 + 2) {
            analyzeScope(candles = candles, scope = StructureScope.INTERNAL, swingLen = intLen)
        } else null

        val externalRes = if (externalNeeded && candles.size >= extLen * 2 + 2) {
            analyzeScope(candles = candles, scope = StructureScope.EXTERNAL, swingLen = extLen)
        } else null

        val breaks = buildList {
            if (internalRes != null) {
                internalRes.breaks.forEach { ev ->
                    val show = when (ev.kind) {
                        StructureBreakKind.CHOCH -> config.showInternalChoch
                        StructureBreakKind.BOS -> config.showInternalBos
                    }
                    if (show) add(ev)
                }
            }
            if (externalRes != null) {
                externalRes.breaks.forEach { ev ->
                    val show = when (ev.kind) {
                        StructureBreakKind.CHOCH -> config.showExternalChoch
                        StructureBreakKind.BOS -> config.showExternalBos
                    }
                    if (show) add(ev)
                }
            }
        }

        val swingPoints = buildList {
            if (internalRes != null) {
                internalRes.swingPoints.forEach { sp ->
                    val show = when (sp.kind) {
                        StructureExtremeKind.HIGH -> config.showInternalHigh
                        StructureExtremeKind.LOW -> config.showInternalLow
                    }
                    if (show) add(sp)
                }
            }
            if (externalRes != null) {
                externalRes.swingPoints.forEach { sp ->
                    val show = when (sp.kind) {
                        StructureExtremeKind.HIGH -> config.showExternalHigh
                        StructureExtremeKind.LOW -> config.showExternalLow
                    }
                    if (show) add(sp)
                }
            }
        }

        val activeLevels = buildList {
            if (internalRes != null) {
                if (config.showInternalHigh) internalRes.activeHigh?.let(::add)
                if (config.showInternalLow) internalRes.activeLow?.let(::add)
            }
            if (externalRes != null) {
                if (config.showExternalHigh) externalRes.activeHigh?.let(::add)
                if (config.showExternalLow) externalRes.activeLow?.let(::add)
            }
        }

        val htfLevels = computeHtfLevels(candles, config)

        return MarketStructureResult(
            breaks = breaks,
            swingPoints = swingPoints,
            activeLevels = activeLevels,
            htfLevels = htfLevels
        )
    }

    private fun analyzeScope(
        candles: List<Candle>,
        scope: StructureScope,
        swingLen: Int
    ): ScopeAnalysis {
        val n = candles.size
        val breaks = mutableListOf<StructureBreakEvent>()
        val swingPoints = mutableListOf<SwingPointMarker>()

        var trend = 0 // +1 bullish, -1 bearish, 0 undetermined
        var lastSwingHigh: PivotState? = null
        var lastSwingLow: PivotState? = null
        var prevConfirmedHigh: Double? = null
        var prevConfirmedLow: Double? = null

        var protectedLowBar = 0
        var protectedLowPrice = candles[0].l
        var protectedHighBar = 0
        var protectedHighPrice = candles[0].h

        var trailingHighBar = 0
        var trailingHighPrice = candles[0].h
        var trailingLowBar = 0
        var trailingLowPrice = candles[0].l

        for (i in candles.indices) {
            val c = candles[i]

            // Maintain trailing extremes since last structure event / start
            if (c.h >= trailingHighPrice) {
                trailingHighPrice = c.h
                trailingHighBar = i
            }
            if (c.l <= trailingLowPrice) {
                trailingLowPrice = c.l
                trailingLowBar = i
            }

            // 1. Check whether bar (i - swingLen) confirms as a swing high or swing low
            val p = i - swingLen
            if (p >= swingLen && p + swingLen < n) {
                if (isPivotHigh(candles, p, swingLen)) {
                    val pPrice = candles[p].h
                    val tag = when {
                        prevConfirmedHigh == null -> if (scope == StructureScope.EXTERNAL) "HH" else "hh"
                        pPrice > prevConfirmedHigh -> if (scope == StructureScope.EXTERNAL) "HH" else "hh"
                        else -> if (scope == StructureScope.EXTERNAL) "LH" else "lh"
                    }
                    prevConfirmedHigh = pPrice
                    lastSwingHigh = PivotState(barIndex = p, price = pPrice, crossed = false)
                    swingPoints.add(
                        SwingPointMarker(
                            scope = scope,
                            kind = StructureExtremeKind.HIGH,
                            barIndex = p,
                            price = pPrice,
                            tag = tag
                        )
                    )
                    if (trend <= 0) {
                        protectedHighBar = p
                        protectedHighPrice = pPrice
                    }
                    // Reset trailing high window from pivot p..i
                    var thBar = p
                    var thPrice = pPrice
                    for (k in p..i) {
                        if (candles[k].h >= thPrice) {
                            thPrice = candles[k].h
                            thBar = k
                        }
                    }
                    trailingHighBar = thBar
                    trailingHighPrice = thPrice
                }

                if (isPivotLow(candles, p, swingLen)) {
                    val pPrice = candles[p].l
                    val tag = when {
                        prevConfirmedLow == null -> if (scope == StructureScope.EXTERNAL) "LL" else "ll"
                        pPrice > prevConfirmedLow -> if (scope == StructureScope.EXTERNAL) "HL" else "hl"
                        else -> if (scope == StructureScope.EXTERNAL) "LL" else "ll"
                    }
                    prevConfirmedLow = pPrice
                    lastSwingLow = PivotState(barIndex = p, price = pPrice, crossed = false)
                    swingPoints.add(
                        SwingPointMarker(
                            scope = scope,
                            kind = StructureExtremeKind.LOW,
                            barIndex = p,
                            price = pPrice,
                            tag = tag
                        )
                    )
                    if (trend >= 0) {
                        protectedLowBar = p
                        protectedLowPrice = pPrice
                    }
                    // Reset trailing low window from pivot p..i
                    var tlBar = p
                    var tlPrice = pPrice
                    for (k in p..i) {
                        if (candles[k].l <= tlPrice) {
                            tlPrice = candles[k].l
                            tlBar = k
                        }
                    }
                    trailingLowBar = tlBar
                    trailingLowPrice = tlPrice
                }
            }

            // 2. Check close-based structural breaks (BOS / CHoCH)
            val highTarget = lastSwingHigh
            if (highTarget != null && !highTarget.crossed && c.c > highTarget.price) {
                highTarget.crossed = true
                val kind = if (trend == -1) StructureBreakKind.CHOCH else StructureBreakKind.BOS
                breaks.add(
                    StructureBreakEvent(
                        scope = scope,
                        kind = kind,
                        isBullish = true,
                        fromBar = highTarget.barIndex,
                        toBar = i,
                        price = highTarget.price
                    )
                )
                trend = 1
                // Lowest low between broken swing high and current breakout bar becomes protected low
                var minBar = highTarget.barIndex
                var minPrice = candles[minBar].l
                for (k in highTarget.barIndex..i) {
                    if (candles[k].l <= minPrice) {
                        minPrice = candles[k].l
                        minBar = k
                    }
                }
                protectedLowBar = minBar
                protectedLowPrice = minPrice
                trailingHighBar = i
                trailingHighPrice = c.h
            }

            val lowTarget = lastSwingLow
            if (lowTarget != null && !lowTarget.crossed && c.c < lowTarget.price) {
                lowTarget.crossed = true
                val kind = if (trend == 1) StructureBreakKind.CHOCH else StructureBreakKind.BOS
                breaks.add(
                    StructureBreakEvent(
                        scope = scope,
                        kind = kind,
                        isBullish = false,
                        fromBar = lowTarget.barIndex,
                        toBar = i,
                        price = lowTarget.price
                    )
                )
                trend = -1
                // Highest high between broken swing low and current breakdown bar becomes protected high
                var maxBar = lowTarget.barIndex
                var maxPrice = candles[maxBar].h
                for (k in lowTarget.barIndex..i) {
                    if (candles[k].h >= maxPrice) {
                        maxPrice = candles[k].h
                        maxBar = k
                    }
                }
                protectedHighBar = maxBar
                protectedHighPrice = maxPrice
                trailingLowBar = i
                trailingLowPrice = c.l
            }
        }

        val lastIdx = n - 1
        val highLabel = if (scope == StructureScope.EXTERNAL) "Ext High" else "Int High"
        val lowLabel = if (scope == StructureScope.EXTERNAL) "Ext Low" else "Int Low"

        val activeHighPair: Pair<Int, Double> = when {
            lastSwingHigh != null && !lastSwingHigh.crossed -> lastSwingHigh.barIndex to lastSwingHigh.price
            trend == -1 && protectedHighBar in 0..lastIdx -> protectedHighBar to protectedHighPrice
            else -> trailingHighBar to trailingHighPrice
        }

        val activeLowPair: Pair<Int, Double> = when {
            lastSwingLow != null && !lastSwingLow.crossed -> lastSwingLow.barIndex to lastSwingLow.price
            trend == 1 && protectedLowBar in 0..lastIdx -> protectedLowBar to protectedLowPrice
            else -> trailingLowBar to trailingLowPrice
        }

        val activeHigh = ActiveStructureLevel(
            scope = scope,
            kind = StructureExtremeKind.HIGH,
            startBar = activeHighPair.first.coerceIn(0, lastIdx),
            endBar = lastIdx,
            price = activeHighPair.second,
            label = highLabel
        )
        val activeLow = ActiveStructureLevel(
            scope = scope,
            kind = StructureExtremeKind.LOW,
            startBar = activeLowPair.first.coerceIn(0, lastIdx),
            endBar = lastIdx,
            price = activeLowPair.second,
            label = lowLabel
        )

        return ScopeAnalysis(
            breaks = breaks,
            swingPoints = swingPoints,
            activeHigh = activeHigh,
            activeLow = activeLow
        )
    }

    private fun isPivotHigh(candles: List<Candle>, p: Int, len: Int): Boolean {
        val h = candles[p].h
        for (j in (p - len) until p) {
            if (candles[j].h > h) return false
        }
        for (j in (p + 1)..(p + len)) {
            if (candles[j].h >= h) return false
        }
        return true
    }

    private fun isPivotLow(candles: List<Candle>, p: Int, len: Int): Boolean {
        val l = candles[p].l
        for (j in (p - len) until p) {
            if (candles[j].l < l) return false
        }
        for (j in (p + 1)..(p + len)) {
            if (candles[j].l <= l) return false
        }
        return true
    }

    private fun computeHtfLevels(
        candles: List<Candle>,
        config: MarketStructureConfig
    ): List<HtfStructureLevel> {
        val wantWeekly = config.showWeeklyHigh || config.showWeeklyLow
        val wantMonthly = config.showMonthlyHigh || config.showMonthlyLow
        if (!wantWeekly && !wantMonthly) return emptyList()

        val lastIdx = candles.lastIndex
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))

        var curWeekKey = Long.MIN_VALUE
        var curWeekStart = 0
        var curWeekHigh = Double.NEGATIVE_INFINITY
        var curWeekLow = Double.POSITIVE_INFINITY

        var prevWeekStart = -1
        var prevWeekHigh = Double.NaN
        var prevWeekLow = Double.NaN

        var curMonthKey = Long.MIN_VALUE
        var curMonthStart = 0
        var curMonthHigh = Double.NEGATIVE_INFINITY
        var curMonthLow = Double.POSITIVE_INFINITY

        var prevMonthStart = -1
        var prevMonthHigh = Double.NaN
        var prevMonthLow = Double.NaN

        for (i in candles.indices) {
            val c = candles[i]
            if (wantWeekly) {
                val wk = (c.t + MONDAY_EPOCH_SHIFT_MS) / WEEK_MS
                if (curWeekKey == Long.MIN_VALUE) {
                    curWeekKey = wk
                    curWeekStart = i
                    curWeekHigh = c.h
                    curWeekLow = c.l
                } else if (wk != curWeekKey) {
                    prevWeekStart = curWeekStart
                    prevWeekHigh = curWeekHigh
                    prevWeekLow = curWeekLow
                    curWeekKey = wk
                    curWeekStart = i
                    curWeekHigh = c.h
                    curWeekLow = c.l
                } else {
                    curWeekHigh = max(curWeekHigh, c.h)
                    curWeekLow = min(curWeekLow, c.l)
                }
            }

            if (wantMonthly) {
                cal.timeInMillis = c.t
                val mk = cal.get(Calendar.YEAR).toLong() * 12L + cal.get(Calendar.MONTH).toLong()
                if (curMonthKey == Long.MIN_VALUE) {
                    curMonthKey = mk
                    curMonthStart = i
                    curMonthHigh = c.h
                    curMonthLow = c.l
                } else if (mk != curMonthKey) {
                    prevMonthStart = curMonthStart
                    prevMonthHigh = curMonthHigh
                    prevMonthLow = curMonthLow
                    curMonthKey = mk
                    curMonthStart = i
                    curMonthHigh = c.h
                    curMonthLow = c.l
                } else {
                    curMonthHigh = max(curMonthHigh, c.h)
                    curMonthLow = min(curMonthLow, c.l)
                }
            }
        }

        return buildList {
            if (config.showWeeklyHigh) {
                if (prevWeekStart >= 0 && prevWeekHigh.isFinite()) {
                    add(
                        HtfStructureLevel(
                            kind = HtfLevelKind.WEEKLY_HIGH,
                            startBar = prevWeekStart,
                            endBar = lastIdx,
                            price = prevWeekHigh,
                            label = "PWH",
                            isCurrentPeriod = false
                        )
                    )
                }
                if (curWeekHigh.isFinite()) {
                    add(
                        HtfStructureLevel(
                            kind = HtfLevelKind.WEEKLY_HIGH,
                            startBar = curWeekStart,
                            endBar = lastIdx,
                            price = curWeekHigh,
                            label = "WH",
                            isCurrentPeriod = true
                        )
                    )
                }
            }

            if (config.showWeeklyLow) {
                if (prevWeekStart >= 0 && prevWeekLow.isFinite()) {
                    add(
                        HtfStructureLevel(
                            kind = HtfLevelKind.WEEKLY_LOW,
                            startBar = prevWeekStart,
                            endBar = lastIdx,
                            price = prevWeekLow,
                            label = "PWL",
                            isCurrentPeriod = false
                        )
                    )
                }
                if (curWeekLow.isFinite()) {
                    add(
                        HtfStructureLevel(
                            kind = HtfLevelKind.WEEKLY_LOW,
                            startBar = curWeekStart,
                            endBar = lastIdx,
                            price = curWeekLow,
                            label = "WL",
                            isCurrentPeriod = true
                        )
                    )
                }
            }

            if (config.showMonthlyHigh) {
                if (prevMonthStart >= 0 && prevMonthHigh.isFinite()) {
                    add(
                        HtfStructureLevel(
                            kind = HtfLevelKind.MONTHLY_HIGH,
                            startBar = prevMonthStart,
                            endBar = lastIdx,
                            price = prevMonthHigh,
                            label = "PMH",
                            isCurrentPeriod = false
                        )
                    )
                }
                if (curMonthHigh.isFinite()) {
                    add(
                        HtfStructureLevel(
                            kind = HtfLevelKind.MONTHLY_HIGH,
                            startBar = curMonthStart,
                            endBar = lastIdx,
                            price = curMonthHigh,
                            label = "MH",
                            isCurrentPeriod = true
                        )
                    )
                }
            }

            if (config.showMonthlyLow) {
                if (prevMonthStart >= 0 && prevMonthLow.isFinite()) {
                    add(
                        HtfStructureLevel(
                            kind = HtfLevelKind.MONTHLY_LOW,
                            startBar = prevMonthStart,
                            endBar = lastIdx,
                            price = prevMonthLow,
                            label = "PML",
                            isCurrentPeriod = false
                        )
                    )
                }
                if (curMonthLow.isFinite()) {
                    add(
                        HtfStructureLevel(
                            kind = HtfLevelKind.MONTHLY_LOW,
                            startBar = curMonthStart,
                            endBar = lastIdx,
                            price = curMonthLow,
                            label = "ML",
                            isCurrentPeriod = true
                        )
                    )
                }
            }
        }
    }
}
