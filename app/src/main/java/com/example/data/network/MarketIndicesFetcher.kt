package com.example.data.network

import com.example.model.Candle
import com.example.model.CandleResult
import com.example.model.ExchangeId
import com.example.model.MarketCategory
import com.example.model.MarketInstrument
import com.example.model.ProductType
import com.example.model.TimeframeSpec
import org.json.JSONObject
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Fetches genuine cryptocurrency aggregate market-cap indices (TOTAL, TOTAL2, TOTAL3, OTHERS)
 * strictly from real global market-cap and constituent asset market-cap endpoints.
 * Never fabricates candles, interpolates missing observations, or falls back to simulated data.
 */
internal class MarketIndicesFetcher(
    private val getJsonString: (String) -> String,
    private val dominanceFetcher: DominanceDataFetcher
) {
    fun fetchMarketCapDiscovery(feedId: String): List<MarketInstrument> {
        val values = linkedMapOf<String, Triple<Double?, ExchangeId, Long?>>()
        var cmcAsOf: Long? = null

        // 1. Primary: CoinMarketCap global-metrics/quotes/latest
        runCatching {
            val raw = getJsonString("https://api.coinmarketcap.com/data-api/v3/global-metrics/quotes/latest?convert=USD")
            val data = JSONObject(raw).optJSONObject("data") ?: return@runCatching
            val ts = dominanceFetcher.parseIsoOrEpochMs(data.optString("lastUpdated")) ?: System.currentTimeMillis()
            cmcAsOf = ts
            val quote = data.optJSONArray("quotes")?.optJSONObject(0) ?: return@runCatching
            val totalCap = quote.optDouble("totalMarketCap", Double.NaN).takeIf { it.isFinite() && it > 1_000_000_000.0 }
            val altCap = quote.optDouble("altcoinMarketCap", Double.NaN).takeIf { it.isFinite() && it > 1_000_000_000.0 }
            val btcDom = data.optDouble("btcDominance", Double.NaN).takeIf { it.isFinite() && it in 1.0..99.0 }
            val ethDom = data.optDouble("ethDominance", Double.NaN).takeIf { it.isFinite() && it in 0.5..90.0 }

            if (totalCap != null) {
                values["TOTAL"] = Triple(totalCap, ExchangeId.COINMARKETCAP, ts)
                val total2 = altCap ?: btcDom?.let { totalCap * (1.0 - it / 100.0) }
                if (total2 != null && total2 > 1_000_000_000.0) {
                    values["TOTAL2"] = Triple(total2, ExchangeId.COINMARKETCAP, ts)
                }
                if (btcDom != null && ethDom != null) {
                    val total3 = totalCap * (1.0 - (btcDom + ethDom) / 100.0)
                    if (total3 > 1_000_000_000.0) {
                        values["TOTAL3"] = Triple(total3, ExchangeId.COINMARKETCAP, ts)
                    }
                }
                // Compute OTHERS (excl. top 10) from live CoinMarketCap top-10 listing when available
                runCatching {
                    val listRaw = getJsonString(
                        "https://api.coinmarketcap.com/data-api/v3/cryptocurrency/listing?start=1&limit=10&sortBy=market_cap&sortType=desc&convert=USD"
                    )
                    val listArr = JSONObject(listRaw).optJSONObject("data")?.optJSONArray("cryptoCurrencyList")
                    if (listArr != null && listArr.length() >= 10) {
                        var top10Sum = 0.0
                        val top10Pairs = ArrayList<Pair<String, Int>>(10)
                        for (i in 0 until 10) {
                            val o = listArr.optJSONObject(i) ?: continue
                            val id = o.optInt("id", -1)
                            val sym = o.optString("symbol").uppercase(Locale.US)
                            val mcap = o.optJSONArray("quotes")?.optJSONObject(0)?.optDouble("marketCap", Double.NaN)
                                ?: Double.NaN
                            if (id > 0 && sym.isNotBlank() && mcap.isFinite() && mcap > 0.0) {
                                top10Sum += mcap
                                top10Pairs.add(sym to id)
                            }
                        }
                        if (top10Pairs.size == 10 && top10Sum < totalCap) {
                            dominanceFetcher.updateTop10Cmc(top10Pairs)
                            values["OTHERS"] = Triple(totalCap - top10Sum, ExchangeId.COINMARKETCAP, ts)
                        }
                    }
                }
            }
        }

        // 2. Fallback for any missing index using CoinGecko /api/v3/global
        if (values.size < 4) {
            runCatching {
                val raw = getJsonString("https://api.coingecko.com/api/v3/global")
                val data = JSONObject(raw).optJSONObject("data") ?: return@runCatching
                val totalCap = data.optJSONObject("total_market_cap")?.optDouble("usd", Double.NaN)
                    ?.takeIf { it.isFinite() && it > 1_000_000_000.0 } ?: return@runCatching
                val pctObj = data.optJSONObject("market_cap_percentage") ?: return@runCatching
                val updatedSec = data.optLong("updated_at", 0L)
                val ts = if (updatedSec > 0L) updatedSec * 1000L else (cmcAsOf ?: System.currentTimeMillis())

                values.putIfAbsent("TOTAL", Triple(totalCap, ExchangeId.COINGECKO, ts))
                val btcPct = pctObj.optDouble("btc", Double.NaN).takeIf { it.isFinite() && it in 1.0..99.0 }
                val ethPct = pctObj.optDouble("eth", Double.NaN).takeIf { it.isFinite() && it in 0.5..90.0 }
                if (btcPct != null) {
                    values.putIfAbsent("TOTAL2", Triple(totalCap * (1.0 - btcPct / 100.0), ExchangeId.COINGECKO, ts))
                }
                if (btcPct != null && ethPct != null) {
                    values.putIfAbsent("TOTAL3", Triple(totalCap * (1.0 - (btcPct + ethPct) / 100.0), ExchangeId.COINGECKO, ts))
                }
                var sum = 0.0
                var count = 0
                val keys = pctObj.keys()
                while (keys.hasNext()) {
                    val v = pctObj.optDouble(keys.next(), Double.NaN)
                    if (v.isFinite() && v > 0.0) {
                        sum += v
                        count++
                    }
                }
                if (count >= 10 && sum in 45.0..99.9) {
                    values.putIfAbsent("OTHERS", Triple(totalCap * (1.0 - sum / 100.0), ExchangeId.COINGECKO, ts))
                }
            }
        }

        val descriptors = listOf(
            "TOTAL" to "Total Crypto Market Cap",
            "TOTAL2" to "Crypto Market Cap Excl. BTC",
            "TOTAL3" to "Crypto Market Cap Excl. BTC & ETH",
            "OTHERS" to "Other Crypto Market Cap (Excl. Top 10)"
        )
        return descriptors.map { (sym, name) ->
            val entry = values[sym]
            val price = entry?.first
            MarketInstrument(
                key = "coinmarketcap:market_cap:$sym",
                feedId = feedId,
                source = entry?.second ?: ExchangeId.COINMARKETCAP,
                product = ProductType.MARKET_CAP,
                category = MarketCategory.CRYPTO,
                symbol = sym,
                nativeSymbol = sym,
                base = sym,
                quote = "USD",
                name = name,
                price = price,
                decimals = 0,
                refPrice = price ?: 0.0,
                asOf = entry?.third
            )
        }
    }

    fun fetchMarketCapCandles(
        instrument: MarketInstrument,
        timeframe: TimeframeSpec,
        limit: Int,
        endTimeMs: Long? = null
    ): CandleResult {
        val sym = instrument.base.ifBlank { instrument.symbol }.trim().uppercase(Locale.US)
        val effectiveEndMs = endTimeMs ?: System.currentTimeMillis()
        val rangeParam = dominanceFetcher.selectCmcRange(timeframe.ms)
        val (cmcInterval, startSec, endSec) = dominanceFetcher.selectCmcWindow(timeframe.ms, effectiveEndMs)
        val maxGapMs = if (timeframe.ms >= 86_400_000L) {
            12L * 3_600_000L
        } else {
            min(max(timeframe.ms, 5L * 60_000L), 3_600_000L)
        }

        val samples: List<Pair<Long, Double>> = when (sym) {
            "TOTAL" -> runCatching {
                dominanceFetcher.fetchCmcTotalMarketCapSeries(cmcInterval, startSec, endSec)
            }.getOrDefault(emptyList())

            "TOTAL2" -> {
                val directAlt = runCatching {
                    fetchCmcAltcoinMarketCapSeries(cmcInterval, startSec, endSec)
                }.getOrDefault(emptyList())
                if (directAlt.isNotEmpty()) {
                    directAlt
                } else {
                    val total = runCatching {
                        dominanceFetcher.fetchCmcTotalMarketCapSeries(cmcInterval, startSec, endSec)
                    }.getOrDefault(emptyList())
                    val btc = runCatching {
                        dominanceFetcher.fetchCmcAssetMarketCapSeries(1, rangeParam)
                    }.getOrDefault(emptyList())
                    subtractAligned(total, listOf(btc), maxGapMs)
                }
            }

            "TOTAL3" -> {
                val total = runCatching {
                    dominanceFetcher.fetchCmcTotalMarketCapSeries(cmcInterval, startSec, endSec)
                }.getOrDefault(emptyList())
                val btc = runCatching {
                    dominanceFetcher.fetchCmcAssetMarketCapSeries(1, rangeParam)
                }.getOrDefault(emptyList())
                val eth = runCatching {
                    dominanceFetcher.fetchCmcAssetMarketCapSeries(1027, rangeParam)
                }.getOrDefault(emptyList())
                if (total.isNotEmpty() && btc.isNotEmpty() && eth.isNotEmpty()) {
                    subtractAligned(total, listOf(btc, eth), maxGapMs)
                } else {
                    emptyList()
                }
            }

            "OTHERS" -> {
                val total = runCatching {
                    dominanceFetcher.fetchCmcTotalMarketCapSeries(cmcInterval, startSec, endSec)
                }.getOrDefault(emptyList())
                if (total.isNotEmpty()) {
                    dominanceFetcher.computeOthersMarketCapSeries(total, rangeParam, maxGapMs)
                } else {
                    emptyList()
                }
            }

            else -> emptyList()
        }

        val cleaned = samples
            .filter { (t, v) -> t > 0L && v.isFinite() && v > 1_000_000_000.0 && (endTimeMs == null || t < endTimeMs) }
            .distinctBy { it.first }
            .sortedBy { it.first }

        if (cleaned.isEmpty()) {
            return CandleResult(
                candles = emptyList(),
                isSimulated = false,
                isUnavailable = true,
                sourceLabel = "CoinMarketCap",
                note = "Genuine $sym historical market-cap data is currently unavailable"
            )
        }

        val candles = dominanceFetcher.aggregateToOhlc(cleaned, timeframe.ms)
            .let { list -> if (endTimeMs != null) list.filter { it.t < endTimeMs } else list }
            .toMutableList()

        // Same-source live tail update
        if (endTimeMs == null && candles.isNotEmpty()) {
            val live = runCatching { fetchLatestMarketCapPoint(instrument) }.getOrNull()
            if (live != null && live.source == "CoinMarketCap" && live.timestampMs >= candles.last().t && live.percent > 1_000_000_000.0) {
                val bucketT = (live.timestampMs / timeframe.ms) * timeframe.ms
                val last = candles.last()
                if (bucketT == last.t) {
                    candles[candles.lastIndex] = last.copy(
                        h = max(last.h, live.percent),
                        l = min(last.l, live.percent),
                        c = live.percent
                    )
                } else if (bucketT > last.t) {
                    candles.add(
                        Candle(
                            t = bucketT,
                            o = last.c,
                            h = max(last.c, live.percent),
                            l = min(last.c, live.percent),
                            c = live.percent,
                            v = 0.0
                        )
                    )
                }
            }
        }

        if (candles.isEmpty()) {
            return CandleResult(
                candles = emptyList(),
                isSimulated = false,
                isUnavailable = true,
                sourceLabel = "CoinMarketCap",
                note = "Genuine $sym historical market-cap data is currently unavailable"
            )
        }

        val defNote = when (sym) {
            "TOTAL2" -> "excl. BTC"
            "TOTAL3" -> "excl. BTC & ETH"
            "OTHERS" -> "excl. top 10"
            else -> "USD"
        }
        val resLabel = dominanceFetcher.describeSourceResolution(cleaned)
        val note = if (resLabel != null) {
            "CoinMarketCap $sym ($defNote) · $resLabel"
        } else {
            "CoinMarketCap $sym ($defNote)"
        }
        return CandleResult(
            candles = candles.takeLast(limit),
            isSimulated = false,
            isUnavailable = false,
            sourceLabel = "CoinMarketCap",
            note = note
        )
    }

    fun fetchLatestMarketCapPoint(instrument: MarketInstrument): DominanceLivePoint? {
        val sym = instrument.base.ifBlank { instrument.symbol }.trim().uppercase(Locale.US)
        if (sym == "OTHERS") return null // avoid mixing mismatched live top-10 snapshot with historical series
        val raw = getJsonString("https://api.coinmarketcap.com/data-api/v3/global-metrics/quotes/latest?convert=USD")
        val data = JSONObject(raw).optJSONObject("data") ?: return null
        val ts = dominanceFetcher.parseIsoOrEpochMs(data.optString("lastUpdated")) ?: System.currentTimeMillis()
        val quote = data.optJSONArray("quotes")?.optJSONObject(0) ?: return null
        val totalCap = quote.optDouble("totalMarketCap", Double.NaN).takeIf { it.isFinite() && it > 1_000_000_000.0 }
            ?: return null
        val altCap = quote.optDouble("altcoinMarketCap", Double.NaN).takeIf { it.isFinite() && it > 1_000_000_000.0 }
        val btcDom = data.optDouble("btcDominance", Double.NaN).takeIf { it.isFinite() && it in 1.0..99.0 }
        val ethDom = data.optDouble("ethDominance", Double.NaN).takeIf { it.isFinite() && it in 0.5..90.0 }
        val value = when (sym) {
            "TOTAL" -> totalCap
            "TOTAL2" -> altCap ?: btcDom?.let { totalCap * (1.0 - it / 100.0) }
            "TOTAL3" -> if (btcDom != null && ethDom != null) totalCap * (1.0 - (btcDom + ethDom) / 100.0) else null
            else -> null
        } ?: return null
        if (!value.isFinite() || value <= 1_000_000_000.0) return null
        return DominanceLivePoint(ts, value, "CoinMarketCap")
    }

    private fun fetchCmcAltcoinMarketCapSeries(
        interval: String,
        startSec: Long,
        endSec: Long
    ): List<Pair<Long, Double>> {
        val urls = listOf(
            "https://api.coinmarketcap.com/data-api/v3/global-metrics/quotes/historical?format=chart_altcoin&interval=$interval&timeStart=$startSec&timeEnd=$endSec",
            "https://api.coinmarketcap.com/data-api/v3/global-metrics/quotes/historical?interval=$interval&timeStart=$startSec&timeEnd=$endSec&convert=USD"
        )
        for (url in urls) {
            try {
                val data = JSONObject(getJsonString(url)).optJSONObject("data") ?: continue
                val out = ArrayList<Pair<Long, Double>>()
                val quotes = data.optJSONArray("quotes")
                if (quotes != null) {
                    for (i in 0 until quotes.length()) {
                        val q = quotes.optJSONObject(i) ?: continue
                        val tsMs = dominanceFetcher.parseIsoOrEpochMs(q.optString("timestamp"))
                            ?: dominanceFetcher.parseEpochMs(q.optLong("timestamp", 0L))
                            ?: continue
                        val cap = q.optDouble("altcoinMarketCap", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
                            ?: q.optJSONArray("quote")?.optJSONObject(0)?.optDouble("altcoinMarketCap", Double.NaN)
                                ?.takeIf { it.isFinite() && it > 0.0 }
                        if (cap != null && cap > 1_000_000_000.0) {
                            out.add(tsMs to cap)
                        }
                    }
                }
                if (out.isEmpty() && url.contains("format=chart_altcoin")) {
                    val points = data.optJSONObject("points")
                    if (points != null) {
                        val keys = points.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val tsMs = dominanceFetcher.parseEpochMs(k.toLongOrNull() ?: 0L) ?: continue
                            val arr = points.optJSONObject(k)?.optJSONArray("v") ?: continue
                            val cap = arr.optDouble(0, Double.NaN)
                            if (cap.isFinite() && cap > 1_000_000_000.0) {
                                out.add(tsMs to cap)
                            }
                        }
                    }
                }
                if (out.size >= 2) return out.distinctBy { it.first }.sortedBy { it.first }
            } catch (_: Exception) {
                // try next variant
            }
        }
        return emptyList()
    }

    private fun subtractAligned(
        totalSeries: List<Pair<Long, Double>>,
        subtrahends: List<List<Pair<Long, Double>>>,
        maxGapMs: Long
    ): List<Pair<Long, Double>> {
        if (totalSeries.isEmpty() || subtrahends.any { it.isEmpty() }) return emptyList()
        val out = ArrayList<Pair<Long, Double>>(totalSeries.size)
        for ((ts, totalCap) in totalSeries) {
            var subSum = 0.0
            var complete = true
            for (sub in subtrahends) {
                val v = dominanceFetcher.findNearestWithin(sub, ts, maxGapMs)
                if (v == null || !v.isFinite() || v <= 0.0) {
                    complete = false
                    break
                }
                subSum += v
            }
            if (!complete) continue
            val diff = totalCap - subSum
            if (diff.isFinite() && diff > 1_000_000_000.0 && diff < totalCap) {
                out.add(ts to diff)
            }
        }
        return out
    }
}
