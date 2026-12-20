package com.example.data.network

import com.example.model.Candle
import com.example.model.CandleResult
import com.example.model.ExchangeId
import com.example.model.MarketCategory
import com.example.model.MarketInstrument
import com.example.model.ProductType
import com.example.model.TimeframeSpec
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class DominanceLivePoint(
    val timestampMs: Long,
    val percent: Double,
    val source: String
)

/**
 * Fetches genuine cryptocurrency market-cap dominance (%) series and live updates
 * strictly from real market-cap / dominance endpoints. Never fabricates candles,
 * interpolates synthetic wicks, or falls back to trading pairs (e.g. USDT/USDT).
 */
internal class DominanceDataFetcher(
    private val getJsonString: (String) -> String
) {
    private val defaultCmcIds: Map<String, Int> = mapOf(
        "BTC" to 1,
        "ETH" to 1027,
        "USDT" to 825,
        "USDC" to 3408,
        "BNB" to 1839,
        "SOL" to 5426,
        "XRP" to 52,
        "DOGE" to 74,
        "ADA" to 2010,
        "TRX" to 1958,
        "DAI" to 4943,
        "FDUSD" to 26081,
        "STETH" to 8085
    )

    private val defaultGeckoIds: Map<String, String> = mapOf(
        "BTC" to "bitcoin",
        "ETH" to "ethereum",
        "USDT" to "tether",
        "USDC" to "usd-coin",
        "BNB" to "binancecoin",
        "SOL" to "solana",
        "XRP" to "ripple",
        "DOGE" to "dogecoin",
        "ADA" to "cardano",
        "TRX" to "tron",
        "DAI" to "dai"
    )

    private val dynamicCmcIds = ConcurrentHashMap<String, Int>()
    private val dynamicGeckoIds = ConcurrentHashMap<String, String>()
    @Volatile
    private var top10CmcList: List<Pair<String, Int>> = listOf(
        "BTC" to 1, "ETH" to 1027, "USDT" to 825, "USDC" to 3408, "BNB" to 1839,
        "SOL" to 5426, "XRP" to 52, "DOGE" to 74, "ADA" to 2010, "TRX" to 1958
    )

    internal fun registerDynamicIds(cmcMap: Map<String, Int>, geckoMap: Map<String, String> = emptyMap()) {
        cmcMap.forEach { (sym, id) -> if (id > 0) dynamicCmcIds[sym.uppercase(Locale.US)] = id }
        geckoMap.forEach { (sym, id) -> if (id.isNotBlank()) dynamicGeckoIds[sym.uppercase(Locale.US)] = id }
    }

    internal fun updateTop10Cmc(entries: List<Pair<String, Int>>) {
        if (entries.size >= 10) {
            top10CmcList = entries.take(10)
            entries.forEach { (sym, id) -> if (id > 0) dynamicCmcIds[sym.uppercase(Locale.US)] = id }
        }
    }

    internal fun getTop10Cmc(): List<Pair<String, Int>> = top10CmcList

    internal fun resolveCmcId(base: String): Int? =
        dynamicCmcIds[base.uppercase(Locale.US)] ?: defaultCmcIds[base.uppercase(Locale.US)]

    internal fun resolveGeckoId(base: String): String? =
        dynamicGeckoIds[base.uppercase(Locale.US)] ?: defaultGeckoIds[base.uppercase(Locale.US)]

    fun normalizeBase(instrument: MarketInstrument): String {
        val raw = instrument.base.ifBlank { instrument.symbol }
        return raw.trim().uppercase(Locale.US).removeSuffix(".D")
    }

    private fun isSaneDominance(base: String, pct: Double): Boolean {
        if (!pct.isFinite() || pct <= 0.0 || pct > 100.0) return false
        // Guard against accidentally mapping USDT.D to Tether's ~$1 peg or full 100%
        if (base == "USDT" && pct !in 0.2..50.0) return false
        if (base == "OTHERS" && pct !in 0.5..65.0) return false
        return true
    }

    fun fetchDominanceCandles(
        instrument: MarketInstrument,
        timeframe: TimeframeSpec,
        limit: Int,
        endTimeMs: Long? = null
    ): CandleResult {
        val base = normalizeBase(instrument)
        val cmcId = resolveCmcId(base)
        val sym = "$base.D"
        val nowMs = System.currentTimeMillis()
        val effectiveEndMs = endTimeMs ?: nowMs
        val rangeParam = selectCmcRange(timeframe.ms)
        val (cmcInterval, startSec, endSec) = selectCmcWindow(timeframe.ms, effectiveEndMs)

        // 1. Prefer direct single-source dominance chart when CoinMarketCap provides this asset
        var sourceName = "CoinMarketCap"
        var samples = runCatching {
            fetchCmcDirectDominanceSeries(base, cmcId, rangeParam)
        }.getOrDefault(emptyList())

        // 2. For BTC / ETH, quotes/historical often contains direct dominance percentages
        if (samples.isEmpty() && (base == "BTC" || base == "ETH")) {
            samples = runCatching {
                fetchCmcGlobalQuotesDirectDominance(base, cmcInterval, startSec, endSec)
            }.getOrDefault(emptyList())
        }

        // 3. For OTHERS.D, derive strictly from Total minus all Top-10 market caps when direct series absent
        if (samples.isEmpty() && base == "OTHERS") {
            val totalCapSeries = runCatching {
                fetchCmcTotalMarketCapSeries(cmcInterval, startSec, endSec)
            }.getOrDefault(emptyList())
            if (totalCapSeries.isNotEmpty()) {
                val maxGapMs = if (timeframe.ms >= 86_400_000L) 12L * 3_600_000L else min(max(timeframe.ms, 5L * 60_000L), 3_600_000L)
                val othersCapSeries = computeOthersMarketCapSeries(totalCapSeries, rangeParam, maxGapMs)
                samples = alignMarketCapRatio("OTHERS", othersCapSeries, totalCapSeries, maxGapMs)
                sourceName = "CoinMarketCap"
            }
        }

        // 4. Otherwise derive exact dominance = (Asset Market Cap USD / Total Crypto Market Cap USD) * 100
        if (samples.isEmpty() && base != "OTHERS") {
            val totalCapSeries = runCatching {
                fetchCmcTotalMarketCapSeries(cmcInterval, startSec, endSec)
            }.getOrDefault(emptyList())

            if (totalCapSeries.isNotEmpty()) {
                val assetCapSeries = runCatching {
                    if (cmcId != null) fetchCmcAssetMarketCapSeries(cmcId, rangeParam) else emptyList()
                }.getOrDefault(emptyList()).ifEmpty {
                    val gId = resolveGeckoId(base)
                    if (gId != null && endTimeMs == null) {
                        runCatching { fetchCoinGeckoAssetMarketCapSeries(gId, timeframe.ms) }
                            .getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                }

                if (assetCapSeries.isNotEmpty()) {
                    val maxGapMs = if (timeframe.ms >= 86_400_000L) {
                        12L * 3_600_000L
                    } else {
                        min(max(timeframe.ms, 5L * 60_000L), 3_600_000L)
                    }
                    samples = alignMarketCapRatio(base, assetCapSeries, totalCapSeries, maxGapMs)
                    sourceName = "CoinMarketCap"
                }
            }
        }

        val cleanedSamples = samples
            .filter { (t, v) -> t > 0L && isSaneDominance(base, v) && (endTimeMs == null || t < endTimeMs) }
            .distinctBy { it.first }
            .sortedBy { it.first }

        if (cleanedSamples.isEmpty()) {
            return CandleResult(
                candles = emptyList(),
                isSimulated = false,
                isUnavailable = true,
                sourceLabel = "Dominance",
                note = "Genuine $sym historical OHLC data is currently unavailable"
            )
        }

        // Aggregate real observations into timeframe buckets (no synthetic/interpolated bars)
        val rawCandles = aggregateToOhlc(cleanedSamples, timeframe.ms)
            .let { list -> if (endTimeMs != null) list.filter { it.t < endTimeMs } else list }
            .toMutableList()

        // Keep live tail continuous using the SAME underlying source when possible
        if (endTimeMs == null && rawCandles.isNotEmpty()) {
            val live = runCatching { fetchCmcLiveDominancePoint(base, cmcId) }.getOrNull()
            if (live != null && isSaneDominance(base, live.percent) && live.timestampMs >= rawCandles.last().t) {
                val bucketT = (live.timestampMs / timeframe.ms) * timeframe.ms
                val last = rawCandles.last()
                if (bucketT == last.t) {
                    rawCandles[rawCandles.lastIndex] = last.copy(
                        h = max(last.h, live.percent),
                        l = min(last.l, live.percent),
                        c = live.percent
                    )
                } else if (bucketT > last.t) {
                    rawCandles.add(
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

        if (rawCandles.isEmpty()) {
            return CandleResult(
                candles = emptyList(),
                isSimulated = false,
                isUnavailable = true,
                sourceLabel = "Dominance",
                note = "Genuine $sym historical OHLC data is currently unavailable"
            )
        }

        val resLabel = describeSourceResolution(cleanedSamples)
        val defSuffix = if (base == "OTHERS") " excl. top 10" else ""
        val note = if (resLabel != null) {
            "$sourceName $sym (%$defSuffix) · $resLabel"
        } else {
            "$sourceName $sym (%$defSuffix)"
        }
        return CandleResult(
            candles = rawCandles.takeLast(limit),
            isSimulated = false,
            isUnavailable = false,
            sourceLabel = sourceName,
            note = note
        )
    }

    /**
     * Discovers all provider-supported dominance indices dynamically from CoinGecko /global
     * and augments with CoinMarketCap top market-cap listings (plus computed OTHERS.D).
     */
    fun fetchDominanceDiscovery(feedId: String): List<MarketInstrument> {
        val byBase = LinkedHashMap<String, MarketInstrument>()
        var asOfMs = System.currentTimeMillis()
        var geckoOk = false

        // 1. CoinGecko /api/v3/global returns live top dominance percentages dynamically
        runCatching {
            val raw = getJsonString("https://api.coingecko.com/api/v3/global")
            val data = JSONObject(raw).getJSONObject("data")
            val pct = data.getJSONObject("market_cap_percentage")
            val updatedSec = data.optLong("updated_at", 0L)
            if (updatedSec > 0L) asOfMs = updatedSec * 1000L
            val keys = pct.keys()
            var topSum = 0.0
            var topCount = 0
            while (keys.hasNext()) {
                val k = keys.next()
                val v = pct.optDouble(k, Double.NaN)
                val upper = k.uppercase(Locale.US)
                if (!isSaneDominance(upper, v)) continue
                topSum += v
                topCount++
                val sym = "$upper.D"
                byBase[upper] = MarketInstrument(
                    key = "coingecko:dominance:$sym",
                    feedId = feedId,
                    source = ExchangeId.COINGECKO,
                    product = ProductType.DOMINANCE,
                    category = MarketCategory.CRYPTO,
                    symbol = sym,
                    nativeSymbol = sym,
                    base = upper,
                    quote = "%",
                    name = "$upper Market Cap Dominance",
                    price = v,
                    decimals = 2,
                    refPrice = v,
                    asOf = asOfMs
                )
            }
            if (topCount >= 10 && topSum in 45.0..99.9) {
                val othersPct = (100.0 - topSum).coerceIn(0.0, 100.0)
                if (isSaneDominance("OTHERS", othersPct)) {
                    byBase["OTHERS"] = MarketInstrument(
                        key = "coingecko:dominance:OTHERS.D",
                        feedId = feedId,
                        source = ExchangeId.COINGECKO,
                        product = ProductType.DOMINANCE,
                        category = MarketCategory.CRYPTO,
                        symbol = "OTHERS.D",
                        nativeSymbol = "OTHERS.D",
                        base = "OTHERS",
                        quote = "%",
                        name = "Other Cryptocurrencies Dominance (Excl. Top 10)",
                        price = othersPct,
                        decimals = 2,
                        refPrice = othersPct,
                        asOf = asOfMs
                    )
                }
            }
            geckoOk = byBase.isNotEmpty()
        }

        // 2. Augment dynamically with CoinMarketCap top-50 assets (registers real CMC IDs for charts)
        runCatching {
            val latestRaw = getJsonString("https://api.coinmarketcap.com/data-api/v3/global-metrics/quotes/latest?convert=USD")
            val latestData = JSONObject(latestRaw).optJSONObject("data")
            val cmcAsOf = parseIsoOrEpochMs(latestData?.optString("lastUpdated")) ?: System.currentTimeMillis()
            val totalCap = latestData?.optJSONArray("quotes")?.optJSONObject(0)?.optDouble("totalMarketCap", Double.NaN)
                ?: Double.NaN

            if (totalCap.isFinite() && totalCap > 1_000_000_000.0) {
                val listRaw = getJsonString(
                    "https://api.coinmarketcap.com/data-api/v3/cryptocurrency/listing?start=1&limit=50&sortBy=market_cap&sortType=desc&convert=USD"
                )
                val listArr = JSONObject(listRaw).optJSONObject("data")?.optJSONArray("cryptoCurrencyList")
                if (listArr != null && listArr.length() > 0) {
                    val top10 = ArrayList<Pair<String, Int>>(10)
                    val idMap = HashMap<String, Int>(listArr.length())
                    for (i in 0 until listArr.length()) {
                        val o = listArr.optJSONObject(i) ?: continue
                        val id = o.optInt("id", -1)
                        val upper = o.optString("symbol").uppercase(Locale.US)
                        val assetName = o.optString("name").ifBlank { upper }
                        if (id <= 0 || upper.isBlank()) continue
                        idMap[upper] = id
                        if (top10.size < 10) top10.add(upper to id)
                        if (byBase.containsKey(upper)) continue

                        val quotes = o.optJSONArray("quotes") ?: continue
                        val mcap = quotes.optJSONObject(0)?.optDouble("marketCap", Double.NaN) ?: Double.NaN
                        if (!mcap.isFinite() || mcap <= 0.0) continue
                        val domPct = (mcap / totalCap) * 100.0
                        if (!isSaneDominance(upper, domPct) || domPct < 0.05) continue
                        val sym = "$upper.D"
                        byBase[upper] = MarketInstrument(
                            key = "coingecko:dominance:$sym",
                            feedId = feedId,
                            source = ExchangeId.COINMARKETCAP,
                            product = ProductType.DOMINANCE,
                            category = MarketCategory.CRYPTO,
                            symbol = sym,
                            nativeSymbol = sym,
                            base = upper,
                            quote = "%",
                            name = "$assetName Dominance",
                            price = domPct,
                            decimals = 2,
                            refPrice = domPct,
                            asOf = cmcAsOf
                        )
                    }
                    registerDynamicIds(idMap)
                    updateTop10Cmc(top10)
                }
            }
        }

        if (!geckoOk && byBase.isEmpty()) {
            throw IllegalStateException("Dominance data unavailable from CoinGecko and CoinMarketCap")
        }
        return byBase.values.sortedWith(
            compareByDescending<MarketInstrument> { if (it.base == "OTHERS") -1.0 else (it.price ?: 0.0) }
                .thenBy { it.symbol }
        )
    }

    internal fun computeOthersMarketCapSeries(
        totalSeries: List<Pair<Long, Double>>,
        rangeParam: String,
        maxGapMs: Long
    ): List<Pair<Long, Double>> {
        val top10 = top10CmcList
        if (top10.size < 10 || totalSeries.isEmpty()) return emptyList()
        val constituentSeries = top10.map { (_, id) ->
            runCatching { fetchCmcAssetMarketCapSeries(id, rangeParam) }.getOrDefault(emptyList())
        }
        // Strict integrity: require all 10 top constituents so OTHERS is never artificially inflated
        if (constituentSeries.any { it.isEmpty() }) return emptyList()
        val out = ArrayList<Pair<Long, Double>>(totalSeries.size)
        for ((ts, totalCap) in totalSeries) {
            var topSum = 0.0
            var complete = true
            for (series in constituentSeries) {
                val cCap = findNearestWithin(series, ts, maxGapMs)
                if (cCap == null || !cCap.isFinite() || cCap <= 0.0) {
                    complete = false
                    break
                }
                topSum += cCap
            }
            if (!complete) continue
            val others = totalCap - topSum
            if (others.isFinite() && others > 1_000_000_000.0 && others < totalCap) {
                out.add(ts to others)
            }
        }
        return out
    }

    fun fetchLatestDominancePoint(instrument: MarketInstrument): DominanceLivePoint? {
        val base = normalizeBase(instrument)
        val cmcId = resolveCmcId(base)
        runCatching { fetchCmcLiveDominancePoint(base, cmcId) }.getOrNull()?.let { return it }
        return runCatching { fetchCoinGeckoLiveDominancePoint(base) }.getOrNull()
    }

    private fun fetchCmcLiveDominancePoint(base: String, cmcId: Int?): DominanceLivePoint? {
        val latestRaw = getJsonString("https://api.coinmarketcap.com/data-api/v3/global-metrics/quotes/latest?convert=USD")
        val data = JSONObject(latestRaw).optJSONObject("data") ?: return null
        val ts = parseIsoOrEpochMs(data.optString("lastUpdated")) ?: System.currentTimeMillis()

        if (base == "BTC") {
            val dom = data.optDouble("btcDominance", Double.NaN)
            if (isSaneDominance(base, dom)) return DominanceLivePoint(ts, dom, "CoinMarketCap")
        }
        if (base == "ETH") {
            val dom = data.optDouble("ethDominance", Double.NaN)
            if (isSaneDominance(base, dom)) return DominanceLivePoint(ts, dom, "CoinMarketCap")
        }
        if (base == "OTHERS") {
            // Pull latest point only if CoinMarketCap directly publishes an OTHERS series
            val direct = runCatching { fetchCmcDirectDominanceSeries("OTHERS", null, "1D") }.getOrDefault(emptyList())
            val last = direct.maxByOrNull { it.first } ?: return null
            if (isSaneDominance("OTHERS", last.second)) return DominanceLivePoint(max(ts, last.first), last.second, "CoinMarketCap")
            return null
        }

        val quotes = data.optJSONArray("quotes") ?: return null
        val totalCap = quotes.optJSONObject(0)?.optDouble("totalMarketCap", Double.NaN) ?: Double.NaN
        if (!totalCap.isFinite() || totalCap <= 0.0 || cmcId == null) return null

        // Derive live asset market cap from the exact same CoinMarketCap index
        val chartSeries = runCatching { fetchCmcAssetMarketCapSeries(cmcId, "1D") }.getOrDefault(emptyList())
        val latestAsset = chartSeries.maxByOrNull { it.first } ?: return null
        val pct = (latestAsset.second / totalCap) * 100.0
        if (!isSaneDominance(base, pct)) return null
        return DominanceLivePoint(max(ts, latestAsset.first), pct, "CoinMarketCap")
    }

    private fun fetchCoinGeckoLiveDominancePoint(base: String): DominanceLivePoint? {
        val raw = getJsonString("https://api.coingecko.com/api/v3/global")
        val data = JSONObject(raw).optJSONObject("data") ?: return null
        val pctObj = data.optJSONObject("market_cap_percentage") ?: return null
        val updatedSec = data.optLong("updated_at", 0L)
        val tsMs = if (updatedSec > 0L) updatedSec * 1000L else System.currentTimeMillis()
        if (base == "OTHERS") {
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
                val others = (100.0 - sum).coerceIn(0.0, 100.0)
                if (isSaneDominance("OTHERS", others)) return DominanceLivePoint(tsMs, others, "CoinGecko")
            }
            return null
        }
        val dom = pctObj.optDouble(base.lowercase(Locale.US), Double.NaN)
        if (!isSaneDominance(base, dom)) return null
        return DominanceLivePoint(tsMs, dom, "CoinGecko")
    }

    private fun fetchCmcDirectDominanceSeries(
        base: String,
        cmcId: Int?,
        rangeParam: String
    ): List<Pair<Long, Double>> {
        val urls = buildList {
            add("https://api.coinmarketcap.com/data-api/v3/global-metrics/dominance/chart?range=$rangeParam")
            if (cmcId != null) {
                add("https://api.coinmarketcap.com/data-api/v3/global-metrics/dominance/coin/chart?id=$cmcId&range=$rangeParam")
            }
        }
        for (url in urls) {
            try {
                val root = JSONObject(getJsonString(url))
                val data = root.optJSONObject("data") ?: continue
                val configs = data.optJSONArray("configs")
                var targetIdx = -1
                if (configs != null) {
                    for (i in 0 until configs.length()) {
                        val c = configs.optJSONObject(i) ?: continue
                        val sym = c.optString("symbol").uppercase(Locale.US)
                        val cid = c.optInt("id", -1)
                        val matchOthers = base == "OTHERS" && (sym == "OTHERS" || sym == "OTHER")
                        if (sym == base || matchOthers || (cmcId != null && cid == cmcId)) {
                            targetIdx = i
                            break
                        }
                    }
                    if (targetIdx < 0) continue
                } else if (configs == null && !url.contains("coin/chart")) {
                    continue
                } else {
                    targetIdx = 0
                }

                val out = ArrayList<Pair<Long, Double>>()
                val pointsObj = data.optJSONObject("points")
                if (pointsObj != null) {
                    val keys = pointsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val entry = pointsObj.optJSONObject(k) ?: continue
                        val tsMs = parseEpochMs(entry.optLong("timestamp", 0L))
                            ?: parseEpochMs(k.toLongOrNull() ?: 0L)
                            ?: continue
                        val arr = entry.optJSONArray("values") ?: entry.optJSONArray("v") ?: continue
                        val pct = arr.optDouble(targetIdx, Double.NaN)
                        if (isSaneDominance(base, pct)) {
                            out.add(tsMs to pct)
                        }
                    }
                } else {
                    val pointsArr = data.optJSONArray("points") ?: continue
                    for (i in 0 until pointsArr.length()) {
                        val entry = pointsArr.optJSONObject(i) ?: continue
                        val tsMs = parseIsoOrEpochMs(entry.optString("timestamp"))
                            ?: parseEpochMs(entry.optLong("timestamp", 0L))
                            ?: continue
                        val arr = entry.optJSONArray("values") ?: entry.optJSONArray("v") ?: continue
                        val pct = arr.optDouble(targetIdx, Double.NaN)
                        if (isSaneDominance(base, pct)) {
                            out.add(tsMs to pct)
                        }
                    }
                }
                if (out.size >= 2) return out.distinctBy { it.first }.sortedBy { it.first }
            } catch (_: Exception) {
                // try next endpoint
            }
        }
        return emptyList()
    }

    private fun fetchCmcGlobalQuotesDirectDominance(
        base: String,
        interval: String,
        startSec: Long,
        endSec: Long
    ): List<Pair<Long, Double>> {
        val url = "https://api.coinmarketcap.com/data-api/v3/global-metrics/quotes/historical" +
            "?interval=$interval&timeStart=$startSec&timeEnd=$endSec&convert=USD"
        val data = JSONObject(getJsonString(url)).optJSONObject("data") ?: return emptyList()
        val quotes = data.optJSONArray("quotes") ?: return emptyList()
        val out = ArrayList<Pair<Long, Double>>(quotes.length())
        for (i in 0 until quotes.length()) {
            val q = quotes.optJSONObject(i) ?: continue
            val tsMs = parseIsoOrEpochMs(q.optString("timestamp")) ?: continue
            val key = if (base == "BTC") "btcDominance" else "ethDominance"
            val dom = q.optDouble(key, Double.NaN).takeIf { it.isFinite() }
                ?: q.optJSONArray("quote")?.optJSONObject(0)?.optDouble(key, Double.NaN)
                ?: Double.NaN
            if (isSaneDominance(base, dom)) {
                out.add(tsMs to dom)
            }
        }
        return out.distinctBy { it.first }.sortedBy { it.first }
    }

    internal fun fetchCmcTotalMarketCapSeries(
        interval: String,
        startSec: Long,
        endSec: Long
    ): List<Pair<Long, Double>> {
        val urls = listOf(
            "https://api.coinmarketcap.com/data-api/v3/global-metrics/quotes/historical?format=chart&interval=$interval&timeStart=$startSec&timeEnd=$endSec",
            "https://api.coinmarketcap.com/data-api/v3/global-metrics/quotes/historical?format=chart_altcoin&interval=$interval&timeStart=$startSec&timeEnd=$endSec",
            "https://api.coinmarketcap.com/data-api/v3/global-metrics/quotes/historical?interval=$interval&timeStart=$startSec&timeEnd=$endSec&convert=USD"
        )
        for (url in urls) {
            try {
                val root = JSONObject(getJsonString(url))
                val data = root.optJSONObject("data") ?: continue
                val out = ArrayList<Pair<Long, Double>>()

                val quotes = data.optJSONArray("quotes")
                if (quotes != null) {
                    for (i in 0 until quotes.length()) {
                        val q = quotes.optJSONObject(i) ?: continue
                        val tsMs = parseIsoOrEpochMs(q.optString("timestamp"))
                            ?: parseEpochMs(q.optLong("timestamp", 0L))
                            ?: continue
                        val cap = extractTotalMarketCapFromQuote(q)
                        if (cap != null && cap > 1_000_000_000.0) {
                            out.add(tsMs to cap)
                        }
                    }
                }

                if (out.isEmpty()) {
                    val points = data.optJSONObject("points")
                    if (points != null) {
                        val keys = points.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val tsMs = parseEpochMs(k.toLongOrNull() ?: 0L) ?: continue
                            val entry = points.optJSONObject(k) ?: continue
                            val arr = entry.optJSONArray("v") ?: entry.optJSONArray("values") ?: continue
                            val cap = arr.optDouble(0, Double.NaN)
                            if (cap.isFinite() && cap > 1_000_000_000.0) {
                                out.add(tsMs to cap)
                            }
                        }
                    }
                }

                if (out.size >= 2) return out.distinctBy { it.first }.sortedBy { it.first }
            } catch (_: Exception) {
                // try next format variant
            }
        }
        return emptyList()
    }

    private fun extractTotalMarketCapFromQuote(q: JSONObject): Double? {
        q.optDouble("totalMarketCap", Double.NaN).takeIf { it.isFinite() && it > 0.0 }?.let { return it }
        val qArr = q.optJSONArray("quote")
        if (qArr != null && qArr.length() > 0) {
            qArr.optJSONObject(0)?.optDouble("totalMarketCap", Double.NaN)
                ?.takeIf { it.isFinite() && it > 0.0 }?.let { return it }
        }
        val qObj = q.optJSONObject("quote")?.optJSONObject("USD")
        if (qObj != null) {
            qObj.optDouble("total_market_cap", Double.NaN)
                .takeIf { it.isFinite() && it > 0.0 }?.let { return it }
            qObj.optDouble("totalMarketCap", Double.NaN)
                .takeIf { it.isFinite() && it > 0.0 }?.let { return it }
        }
        return null
    }

    internal fun fetchCmcAssetMarketCapSeries(cmcId: Int, rangeParam: String): List<Pair<Long, Double>> {
        val url = "https://api.coinmarketcap.com/data-api/v3/cryptocurrency/detail/chart?id=$cmcId&range=$rangeParam"
        val data = JSONObject(getJsonString(url)).optJSONObject("data") ?: return emptyList()
        val points = data.optJSONObject("points") ?: return emptyList()
        val out = ArrayList<Pair<Long, Double>>()
        val keys = points.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val tsMs = parseEpochMs(k.toLongOrNull() ?: 0L) ?: continue
            val entry = points.optJSONObject(k) ?: continue
            val v = entry.optJSONArray("v") ?: continue
            if (v.length() < 3) continue
            val marketCap = v.optDouble(2, Double.NaN)
            // Strict guard: reject price-like numbers so we never confuse USDT price (~1.0) with market cap
            if (marketCap.isFinite() && marketCap > 1_000_000.0) {
                out.add(tsMs to marketCap)
            }
        }
        return out.distinctBy { it.first }.sortedBy { it.first }
    }

    internal fun fetchCoinGeckoAssetMarketCapSeries(geckoId: String, tfMs: Long): List<Pair<Long, Double>> {
        val days = when {
            tfMs <= 15L * 60_000L -> "1"
            tfMs <= 4L * 3_600_000L -> "30"
            else -> "365"
        }
        val url = "https://api.coingecko.com/api/v3/coins/$geckoId/market_chart?vs_currency=usd&days=$days"
        val caps = JSONObject(getJsonString(url)).optJSONArray("market_caps") ?: return emptyList()
        val out = ArrayList<Pair<Long, Double>>(caps.length())
        for (i in 0 until caps.length()) {
            val pair = caps.optJSONArray(i) ?: continue
            val tsMs = pair.optLong(0, 0L)
            val cap = pair.optDouble(1, Double.NaN)
            if (tsMs > 0L && cap.isFinite() && cap > 1_000_000.0) {
                out.add(tsMs to cap)
            }
        }
        return out.distinctBy { it.first }.sortedBy { it.first }
    }

    private fun alignMarketCapRatio(
        base: String,
        assetSeries: List<Pair<Long, Double>>,
        totalSeries: List<Pair<Long, Double>>,
        maxGapMs: Long
    ): List<Pair<Long, Double>> {
        if (assetSeries.isEmpty() || totalSeries.isEmpty()) return emptyList()
        val out = ArrayList<Pair<Long, Double>>(assetSeries.size)
        for ((ts, assetCap) in assetSeries) {
            val nearestTotal = findNearestWithin(totalSeries, ts, maxGapMs) ?: continue
            if (nearestTotal <= 0.0) continue
            val pct = (assetCap / nearestTotal) * 100.0
            if (isSaneDominance(base, pct)) {
                out.add(ts to pct)
            }
        }
        return out
    }

    internal fun findNearestWithin(
        sorted: List<Pair<Long, Double>>,
        targetTs: Long,
        maxGapMs: Long
    ): Double? {
        var lo = 0
        var hi = sorted.lastIndex
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (sorted[mid].first < targetTs) lo = mid + 1 else hi = mid
        }
        val candA = sorted[lo]
        val candB = if (lo > 0) sorted[lo - 1] else null
        val best = if (candB != null && abs(candB.first - targetTs) <= abs(candA.first - targetTs)) {
            candB
        } else {
            candA
        }
        return if (abs(best.first - targetTs) <= maxGapMs) best.second else null
    }

    internal fun aggregateToOhlc(samples: List<Pair<Long, Double>>, targetMs: Long): List<Candle> {
        if (samples.isEmpty() || targetMs <= 0L) return emptyList()
        val buckets = LinkedHashMap<Long, MutableList<Double>>()
        for ((t, v) in samples.sortedBy { it.first }) {
            val key = (t / targetMs) * targetMs
            buckets.getOrPut(key) { mutableListOf() }.add(v)
        }
        return buckets.entries.map { (bucketTime, vals) ->
            Candle(
                t = bucketTime,
                o = vals.first(),
                h = vals.max(),
                l = vals.min(),
                c = vals.last(),
                v = 0.0
            )
        }
    }

    internal fun describeSourceResolution(samples: List<Pair<Long, Double>>): String? {
        if (samples.size < 3) return null
        val gaps = ArrayList<Long>(min(samples.size - 1, 200))
        val start = max(1, samples.size - 200)
        for (i in start until samples.size) {
            val d = samples[i].first - samples[i - 1].first
            if (d > 0L) gaps.add(d)
        }
        if (gaps.isEmpty()) return null
        gaps.sort()
        val median = gaps[gaps.size / 2]
        return when {
            median <= 10L * 60_000L -> "~5m samples"
            median <= 30L * 60_000L -> "~15m samples"
            median <= 2L * 3_600_000L -> "~1h samples"
            median <= 8L * 3_600_000L -> "~4h samples"
            else -> "daily samples"
        }
    }

    internal fun selectCmcRange(tfMs: Long): String = when {
        tfMs <= 15L * 60_000L -> "1D"
        tfMs <= 30L * 60_000L -> "7D"
        tfMs <= 4L * 3_600_000L -> "1M"
        tfMs <= 12L * 3_600_000L -> "3M"
        tfMs <= 3L * 86_400_000L -> "1Y"
        else -> "ALL"
    }

    internal fun selectCmcWindow(tfMs: Long, endMs: Long): Triple<String, Long, Long> {
        val endSec = endMs / 1000L
        return when {
            tfMs <= 15L * 60_000L -> Triple("5m", endSec - 2L * 86_400L, endSec)
            tfMs <= 30L * 60_000L -> Triple("15m", endSec - 8L * 86_400L, endSec)
            tfMs <= 4L * 3_600_000L -> Triple("1h", endSec - 35L * 86_400L, endSec)
            tfMs <= 12L * 3_600_000L -> Triple("1h", endSec - 95L * 86_400L, endSec)
            tfMs <= 3L * 86_400_000L -> Triple("1d", endSec - 380L * 86_400L, endSec)
            else -> Triple("1d", endSec - 1_500L * 86_400L, endSec)
        }
    }

    internal fun parseEpochMs(raw: Long): Long? {
        if (raw <= 0L) return null
        return if (raw < 10_000_000_000L) raw * 1000L else raw
    }

    internal fun parseIsoOrEpochMs(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        raw.toLongOrNull()?.let { return parseEpochMs(it) }
        val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'")
        for (p in patterns) {
            val fmt = SimpleDateFormat(p, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            val parsed = runCatching { fmt.parse(raw)?.time }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }
}
