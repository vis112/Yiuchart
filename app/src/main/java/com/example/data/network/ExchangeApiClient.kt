package com.example.data.network

import com.example.model.Candle
import com.example.model.CandleResult
import com.example.model.ExchangeId
import com.example.model.MarketCategory
import com.example.model.MarketInstrument
import com.example.model.ProductType
import com.example.model.Timeframe
import com.example.model.TimeframeSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class FeedFetchResult(
    val items: List<MarketInstrument>,
    val durationMs: Long
)

class ExchangeApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun getJsonString(url: String): String {
        val ua = if (url.contains("finance.yahoo.com")) {
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        } else {
            "YouChart-Android/2.0"
        }
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", ua)
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val hint = when (resp.code) {
                    401 -> "Authentication required (HTTP 401)"
                    403, 451 -> "Region/WAF restricted (HTTP ${resp.code})"
                    429 -> "Rate limited (HTTP 429)"
                    else -> "HTTP ${resp.code}"
                }
                throw ExchangeHttpException(resp.code, hint)
            }
            return body
        }
    }

    private fun getWithFallback(urls: List<String>): String {
        var lastError: Exception? = null
        for (url in urls) {
            try {
                return getJsonString(url)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("No endpoint succeeded")
    }

    suspend fun fetchFeed(feedId: String): FeedFetchResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val items = when (feedId) {
            "binance:spot" -> fetchBinanceSpot()
            "binance:perpetual" -> fetchBinancePerp()
            "binance:options" -> fetchBinanceOptions(feedId)
            "bybit:spot" -> fetchBybit("spot", ProductType.SPOT, feedId)
            "bybit:perpetual" -> fetchBybit("linear", ProductType.PERPETUAL, feedId)
            "bybit:options" -> fetchBybitOptions(feedId)
            "bingx:spot" -> fetchBingxSpot(feedId)
            "bingx:perpetual" -> fetchBingxPerp(feedId)
            "okx:spot" -> fetchOkx("SPOT", ProductType.SPOT, feedId)
            "okx:perpetual" -> fetchOkx("SWAP", ProductType.PERPETUAL, feedId)
            "delta:perpetual" -> fetchDeltaByType("perpetual_futures", ProductType.PERPETUAL, feedId)
            "delta:options" -> fetchDeltaByType("call_options,put_options", ProductType.OPTIONS, feedId)
            "delta:spot" -> fetchDeltaByType("spot", ProductType.SPOT, feedId)
            "coinbase:spot" -> fetchCoinbaseSpot(feedId)
            "coindcx:spot" -> fetchCoinDcxSpot(feedId)
            "coindcx:perpetual" -> fetchCoinDcxPerp(feedId)
            "coinswitch:spot" -> fetchCoinSwitchSpot(feedId)
            "wazirx:spot" -> fetchWazirXSpot(feedId)
            "zebpay:spot" -> fetchZebPaySpot(feedId)
            "frankfurter:forex" -> fetchFrankfurterForex(feedId)
            "coingecko:dominance" -> fetchCoinGeckoDominance(feedId)
            "yahoo:commodities" -> fetchYahooCategoryFeed(MarketCategory.COMMODITIES, feedId)
            "yahoo:indices" -> fetchYahooCategoryFeed(MarketCategory.INDICES, feedId)
            "yahoo:stocks" -> fetchYahooCategoryFeed(MarketCategory.STOCKS, feedId)
            else -> emptyList()
        }
        FeedFetchResult(items, System.currentTimeMillis() - start)
    }

    private fun splitPair(sym: String, quotes: List<String>): Pair<String, String>? {
        for (q in quotes) {
            if (sym.endsWith(q) && sym.length > q.length) {
                return sym.removeSuffix(q) to q
            }
        }
        return null
    }

    private fun fetchBinanceSpot(): List<MarketInstrument> {
        val raw = getWithFallback(
            listOf(
                "https://data-api.binance.vision/api/v3/ticker/24hr",
                "https://api.binance.com/api/v3/ticker/24hr",
                "https://api1.binance.com/api/v3/ticker/24hr"
            )
        )
        val arr = JSONArray(raw)
        val quotes = listOf("USDT", "USDC", "FDUSD", "BTC", "ETH", "BNB", "EUR", "TRY")
        val out = ArrayList<MarketInstrument>(300)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val sym = o.optString("symbol")
            val last = o.optString("lastPrice").toDoubleOrNull() ?: continue
            val count = o.optLong("count", 1L)
            if (sym.isEmpty() || last <= 0.0 || count == 0L) continue
            val (base, quote) = splitPair(sym, quotes) ?: continue
            if (quote !in setOf("USDT", "USDC", "BTC", "ETH")) continue
            out.add(
                MarketInstrument(
                    key = "binance:spot:$sym",
                    feedId = "binance:spot",
                    source = ExchangeId.BINANCE,
                    product = ProductType.SPOT,
                    category = MarketCategory.CRYPTO,
                    symbol = "$base/$quote",
                    nativeSymbol = sym,
                    base = base,
                    quote = quote,
                    name = "$base Spot",
                    price = last,
                    change = o.optString("priceChange").toDoubleOrNull(),
                    changePercent = o.optString("priceChangePercent").toDoubleOrNull(),
                    open = o.optString("openPrice").toDoubleOrNull(),
                    high = o.optString("highPrice").toDoubleOrNull(),
                    low = o.optString("lowPrice").toDoubleOrNull(),
                    bid = o.optString("bidPrice").toDoubleOrNull(),
                    ask = o.optString("askPrice").toDoubleOrNull(),
                    volumeBase = o.optString("volume").toDoubleOrNull(),
                    volumeQuote = o.optString("quoteVolume").toDoubleOrNull(),
                    decimals = ExchangeCatalogData.inferDecimals(last),
                    refPrice = last,
                    asOf = o.optLong("closeTime", System.currentTimeMillis())
                )
            )
        }
        return out.sortedByDescending { it.volumeQuote ?: 0.0 }.take(250)
    }

    private fun fetchBinancePerp(): List<MarketInstrument> {
        val raw = getWithFallback(
            listOf(
                "https://fapi.binance.com/fapi/v1/ticker/24hr"
            )
        )
        val arr = JSONArray(raw)
        val quotes = listOf("USDT", "USDC", "BUSD")
        val out = ArrayList<MarketInstrument>(250)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val sym = o.optString("symbol")
            if (sym.isEmpty() || sym.contains("_")) continue
            val last = o.optString("lastPrice").toDoubleOrNull() ?: continue
            if (last <= 0.0) continue
            val (base, quote) = splitPair(sym, quotes) ?: continue
            out.add(
                MarketInstrument(
                    key = "binance:perpetual:$sym",
                    feedId = "binance:perpetual",
                    source = ExchangeId.BINANCE,
                    product = ProductType.PERPETUAL,
                    category = MarketCategory.CRYPTO,
                    symbol = "$base/$quote",
                    nativeSymbol = sym,
                    base = base,
                    quote = quote,
                    name = "$base Perpetual",
                    price = last,
                    change = o.optString("priceChange").toDoubleOrNull(),
                    changePercent = o.optString("priceChangePercent").toDoubleOrNull(),
                    open = o.optString("openPrice").toDoubleOrNull(),
                    high = o.optString("highPrice").toDoubleOrNull(),
                    low = o.optString("lowPrice").toDoubleOrNull(),
                    volumeBase = o.optString("volume").toDoubleOrNull(),
                    volumeQuote = o.optString("quoteVolume").toDoubleOrNull(),
                    decimals = ExchangeCatalogData.inferDecimals(last),
                    refPrice = last,
                    asOf = o.optLong("closeTime", System.currentTimeMillis())
                )
            )
        }
        return out.sortedByDescending { it.volumeQuote ?: 0.0 }.take(200)
    }

    private fun fetchBybit(categoryParam: String, product: ProductType, feedId: String): List<MarketInstrument> {
        val raw = getWithFallback(
            listOf(
                "https://api.bybit.com/v5/market/tickers?category=$categoryParam",
                "https://api.bytick.com/v5/market/tickers?category=$categoryParam"
            )
        )
        val root = JSONObject(raw)
        if (root.optInt("retCode", -1) != 0) throw IllegalStateException(root.optString("retMsg", "Bybit error"))
        val list = root.getJSONObject("result").getJSONArray("list")
        val time = root.optLong("time", System.currentTimeMillis())
        val quotes = listOf("USDT", "USDC", "BTC", "ETH", "EUR")
        val out = ArrayList<MarketInstrument>(250)
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            val sym = o.optString("symbol")
            if (sym.isEmpty() || sym.contains("-")) continue
            val last = o.optString("lastPrice").toDoubleOrNull() ?: continue
            if (last <= 0.0) continue
            val (base, quote) = splitPair(sym, quotes) ?: continue
            val prev = o.optString("prevPrice24h").toDoubleOrNull()
            val pcnt = o.optString("price24hPcnt").toDoubleOrNull()?.times(100.0)
            out.add(
                MarketInstrument(
                    key = "bybit:${product.id}:$sym",
                    feedId = feedId,
                    source = ExchangeId.BYBIT,
                    product = product,
                    category = MarketCategory.CRYPTO,
                    symbol = "$base/$quote",
                    nativeSymbol = sym,
                    base = base,
                    quote = quote,
                    name = "$base ${product.label}",
                    price = last,
                    change = if (prev != null) last - prev else null,
                    changePercent = pcnt,
                    open = prev,
                    high = o.optString("highPrice24h").toDoubleOrNull(),
                    low = o.optString("lowPrice24h").toDoubleOrNull(),
                    bid = o.optString("bid1Price").toDoubleOrNull(),
                    ask = o.optString("ask1Price").toDoubleOrNull(),
                    volumeBase = o.optString("volume24h").toDoubleOrNull(),
                    volumeQuote = o.optString("turnover24h").toDoubleOrNull(),
                    mark = o.optString("markPrice").toDoubleOrNull(),
                    index = o.optString("indexPrice").toDoubleOrNull(),
                    fundingRate = o.optString("fundingRate").toDoubleOrNull(),
                    decimals = ExchangeCatalogData.inferDecimals(last),
                    refPrice = last,
                    asOf = time
                )
            )
        }
        return out.sortedByDescending { it.volumeQuote ?: 0.0 }.take(200)
    }

    private fun fetchOkx(instType: String, product: ProductType, feedId: String): List<MarketInstrument> {
        val raw = getJsonString("https://www.okx.com/api/v5/market/tickers?instType=$instType")
        val root = JSONObject(raw)
        val data = root.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<MarketInstrument>(250)
        for (i in 0 until data.length()) {
            val o = data.getJSONObject(i)
            val instId = o.optString("instId")
            val parts = instId.split("-")
            if (parts.size < 2) continue
            val base = parts[0]
            val quote = parts[1]
            val last = o.optString("last").toDoubleOrNull() ?: continue
            val open24 = o.optString("open24h").toDoubleOrNull()
            val chg = if (open24 != null && open24 > 0) last - open24 else null
            val chgPct = if (chg != null && open24 != null && open24 > 0) (chg / open24) * 100.0 else null
            out.add(
                MarketInstrument(
                    key = "okx:${product.id}:$instId",
                    feedId = feedId,
                    source = ExchangeId.OKX,
                    product = product,
                    category = MarketCategory.CRYPTO,
                    symbol = "$base/$quote",
                    nativeSymbol = instId,
                    base = base,
                    quote = quote,
                    name = "$base ${product.label}",
                    price = last,
                    change = chg,
                    changePercent = chgPct,
                    open = open24,
                    high = o.optString("high24h").toDoubleOrNull(),
                    low = o.optString("low24h").toDoubleOrNull(),
                    bid = o.optString("bidPx").toDoubleOrNull(),
                    ask = o.optString("askPx").toDoubleOrNull(),
                    volumeBase = o.optString("vol24h").toDoubleOrNull(),
                    volumeQuote = o.optString("volCcy24h").toDoubleOrNull(),
                    decimals = ExchangeCatalogData.inferDecimals(last),
                    refPrice = last,
                    asOf = o.optLong("ts", System.currentTimeMillis())
                )
            )
        }
        return out.sortedByDescending { it.volumeQuote ?: 0.0 }.take(200)
    }

    private fun fetchBinanceOptions(feedId: String): List<MarketInstrument> {
        val raw = getJsonString("https://eapi.binance.com/eapi/v1/ticker")
        val arr = JSONArray(raw)
        val out = ArrayList<MarketInstrument>(120)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val sym = o.optString("symbol")
            if (sym.isEmpty()) continue
            val last = o.optString("lastPrice").toDoubleOrNull()?.takeIf { it > 0.0 }
                ?: o.optString("askPrice").toDoubleOrNull()?.takeIf { it > 0.0 }
                ?: continue
            val base = sym.substringBefore("-")
            out.add(
                MarketInstrument(
                    key = "$feedId:$sym",
                    feedId = feedId,
                    source = ExchangeId.BINANCE,
                    product = ProductType.OPTIONS,
                    category = MarketCategory.CRYPTO,
                    symbol = sym,
                    nativeSymbol = sym,
                    base = base,
                    quote = "USDT",
                    name = "$base Option ($sym)",
                    price = last,
                    change = o.optString("priceChange").toDoubleOrNull(),
                    changePercent = o.optString("priceChangePercent").toDoubleOrNull(),
                    high = o.optString("high").toDoubleOrNull(),
                    low = o.optString("low").toDoubleOrNull(),
                    volumeBase = o.optString("volume").toDoubleOrNull(),
                    volumeQuote = o.optString("amount").toDoubleOrNull(),
                    decimals = ExchangeCatalogData.inferDecimals(last),
                    refPrice = last,
                    asOf = o.optLong("closeTime", System.currentTimeMillis())
                )
            )
        }
        return out.sortedByDescending { it.volumeQuote ?: 0.0 }.take(120)
    }

    private fun fetchBybitOptions(feedId: String): List<MarketInstrument> {
        val out = ArrayList<MarketInstrument>(120)
        for (coin in listOf("BTC", "ETH", "SOL")) {
            try {
                val raw = getWithFallback(
                    listOf(
                        "https://api.bybit.com/v5/market/tickers?category=option&baseCoin=$coin",
                        "https://api.bytick.com/v5/market/tickers?category=option&baseCoin=$coin"
                    )
                )
                val root = JSONObject(raw)
                if (root.optInt("retCode", -1) != 0) continue
                val list = root.getJSONObject("result").getJSONArray("list")
                for (i in 0 until list.length()) {
                    val o = list.getJSONObject(i)
                    val sym = o.optString("symbol")
                    val last = o.optString("lastPrice").toDoubleOrNull()?.takeIf { it > 0.0 }
                        ?: o.optString("markPrice").toDoubleOrNull()?.takeIf { it > 0.0 }
                        ?: continue
                    out.add(
                        MarketInstrument(
                            key = "$feedId:$sym",
                            feedId = feedId,
                            source = ExchangeId.BYBIT,
                            product = ProductType.OPTIONS,
                            category = MarketCategory.CRYPTO,
                            symbol = sym,
                            nativeSymbol = sym,
                            base = coin,
                            quote = "USDC",
                            name = "$coin Option",
                            price = last,
                            changePercent = o.optString("change24h").toDoubleOrNull()?.times(100.0),
                            bid = o.optString("bid1Price").toDoubleOrNull(),
                            ask = o.optString("ask1Price").toDoubleOrNull(),
                            volumeBase = o.optString("volume24h").toDoubleOrNull(),
                            volumeQuote = o.optString("turnover24h").toDoubleOrNull(),
                            mark = o.optString("markPrice").toDoubleOrNull(),
                            index = o.optString("indexPrice").toDoubleOrNull(),
                            decimals = ExchangeCatalogData.inferDecimals(last),
                            refPrice = last,
                            asOf = System.currentTimeMillis()
                        )
                    )
                }
            } catch (_: Exception) {
                // continue remaining base coins
            }
        }
        return out.sortedByDescending { it.volumeQuote ?: 0.0 }.take(120)
    }

    private fun fetchBingxSpot(feedId: String): List<MarketInstrument> {
        val ts = System.currentTimeMillis()
        val raw = getJsonString("https://open-api.bingx.com/openApi/spot/v1/ticker/24hr?timestamp=$ts")
        val root = JSONObject(raw)
        val arr = root.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<MarketInstrument>(200)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val sym = o.optString("symbol")
            val parts = sym.split("-")
            if (parts.size != 2) continue
            val last = o.optString("lastPrice").toDoubleOrNull() ?: continue
            if (last <= 0.0) continue
            val base = parts[0]
            val quote = parts[1]
            if (quote !in setOf("USDT", "USDC", "BTC", "ETH")) continue
            val chgPctStr = o.optString("priceChangePercent").removeSuffix("%")
            out.add(
                MarketInstrument(
                    key = "$feedId:$sym",
                    feedId = feedId,
                    source = ExchangeId.BINGX,
                    product = ProductType.SPOT,
                    category = MarketCategory.CRYPTO,
                    symbol = "$base/$quote",
                    nativeSymbol = sym,
                    base = base,
                    quote = quote,
                    name = "$base Spot",
                    price = last,
                    open = o.optString("openPrice").toDoubleOrNull(),
                    high = o.optString("highPrice").toDoubleOrNull(),
                    low = o.optString("lowPrice").toDoubleOrNull(),
                    changePercent = chgPctStr.toDoubleOrNull(),
                    volumeBase = o.optString("volume").toDoubleOrNull(),
                    volumeQuote = o.optString("quoteVolume").toDoubleOrNull(),
                    decimals = ExchangeCatalogData.inferDecimals(last),
                    refPrice = last,
                    asOf = ts
                )
            )
        }
        return out.sortedByDescending { it.volumeQuote ?: 0.0 }.take(180)
    }

    private fun fetchBingxPerp(feedId: String): List<MarketInstrument> {
        val raw = getJsonString("https://open-api.bingx.com/openApi/swap/v2/quote/ticker")
        val root = JSONObject(raw)
        val arr = root.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<MarketInstrument>(200)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val sym = o.optString("symbol")
            val parts = sym.split("-")
            if (parts.size < 2) continue
            val last = o.optString("lastPrice").toDoubleOrNull() ?: continue
            if (last <= 0.0) continue
            val base = parts[0]
            val quote = parts[1]
            out.add(
                MarketInstrument(
                    key = "$feedId:$sym",
                    feedId = feedId,
                    source = ExchangeId.BINGX,
                    product = ProductType.PERPETUAL,
                    category = MarketCategory.CRYPTO,
                    symbol = "$base/$quote",
                    nativeSymbol = sym,
                    base = base,
                    quote = quote,
                    name = "$base Perpetual",
                    price = last,
                    change = o.optString("priceChange").toDoubleOrNull(),
                    changePercent = o.optString("priceChangePercent").toDoubleOrNull(),
                    open = o.optString("openPrice").toDoubleOrNull(),
                    high = o.optString("highPrice").toDoubleOrNull(),
                    low = o.optString("lowPrice").toDoubleOrNull(),
                    volumeBase = o.optString("volume").toDoubleOrNull(),
                    volumeQuote = o.optString("quoteVolume").toDoubleOrNull(),
                    decimals = ExchangeCatalogData.inferDecimals(last),
                    refPrice = last,
                    asOf = System.currentTimeMillis()
                )
            )
        }
        return out.sortedByDescending { it.volumeQuote ?: 0.0 }.take(180)
    }

    private fun fetchDeltaByType(contractTypes: String, product: ProductType, feedId: String): List<MarketInstrument> {
        val raw = getJsonString("https://api.india.delta.exchange/v2/tickers?contract_types=$contractTypes")
        val root = JSONObject(raw)
        if (!root.optBoolean("success", false)) throw IllegalStateException("Delta Exchange returned success=false")
        val arr = root.optJSONArray("result") ?: return emptyList()
        val out = ArrayList<MarketInstrument>(150)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val sym = o.optString("symbol")
            val last = o.optDouble("close").takeIf { !it.isNaN() && it > 0 }
                ?: o.optString("mark_price").toDoubleOrNull()?.takeIf { it > 0 }
                ?: continue
            val open = o.optDouble("open").takeIf { !it.isNaN() && it > 0 }
            val chg = if (open != null) last - open else null
            val chgPct = if (chg != null && open != null && open > 0) (chg / open) * 100.0 else null
            val base = o.optString("underlying_asset_symbol").ifEmpty { sym.removeSuffix("USD").removeSuffix("USDT") }
            val quote = o.optString("quoting_asset_symbol").ifEmpty { "USD" }
            val displaySym = if (product == ProductType.OPTIONS) sym else "$base/$quote"
            out.add(
                MarketInstrument(
                    key = "$feedId:$sym",
                    feedId = feedId,
                    source = ExchangeId.DELTA,
                    product = product,
                    category = MarketCategory.CRYPTO,
                    symbol = displaySym,
                    nativeSymbol = sym,
                    base = base,
                    quote = quote,
                    name = "$base ${product.label}",
                    price = last,
                    change = chg,
                    changePercent = chgPct,
                    open = open,
                    high = o.optDouble("high").takeIf { !it.isNaN() },
                    low = o.optDouble("low").takeIf { !it.isNaN() },
                    volumeQuote = o.optDouble("turnover_usd").takeIf { !it.isNaN() },
                    mark = o.optString("mark_price").toDoubleOrNull(),
                    fundingRate = o.optString("funding_rate").toDoubleOrNull(),
                    decimals = ExchangeCatalogData.inferDecimals(last),
                    refPrice = last,
                    asOf = System.currentTimeMillis()
                )
            )
        }
        return out.sortedByDescending { it.volumeQuote ?: 0.0 }.take(150)
    }

    private fun fetchCoinbaseSpot(feedId: String): List<MarketInstrument> {
        val usdRates = runCatching {
            val rateRaw = getJsonString("https://api.coinbase.com/v2/exchange-rates?currency=USD")
            val rateObj = JSONObject(rateRaw).getJSONObject("data").getJSONObject("rates")
            buildMap<String, Double> {
                val keys = rateObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    rateObj.optString(k).toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }?.let {
                        put(k.uppercase(Locale.US), it)
                    }
                }
            }
        }.getOrDefault(emptyMap())

        val raw = getJsonString("https://api.exchange.coinbase.com/products")
        val arr = JSONArray(raw)
        val out = ArrayList<MarketInstrument>(100)
        val now = System.currentTimeMillis()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = o.optString("id")
            val status = o.optString("status")
            val base = o.optString("base_currency")
            val quote = o.optString("quote_currency")
            if (status != "online" || quote !in setOf("USD", "USDC", "EUR")) continue
            val inc = o.optString("quote_increment").toDoubleOrNull()
            val incDec = if (inc != null && inc > 0 && inc < 1) {
                max(2, kotlin.math.ceil(-kotlin.math.log10(inc)).toInt())
            } else 2

            val basePerUsd = usdRates[base.uppercase(Locale.US)]
            val livePrice = when {
                basePerUsd == null || basePerUsd <= 0.0 -> null
                quote == "EUR" -> {
                    val eurPerUsd = usdRates["EUR"]
                    if (eurPerUsd != null && eurPerUsd > 0.0) eurPerUsd / basePerUsd else null
                }
                else -> 1.0 / basePerUsd
            }?.takeIf { it.isFinite() && it > 0.0 }

            val dec = if (livePrice != null) {
                max(incDec, ExchangeCatalogData.inferDecimals(livePrice))
            } else {
                incDec
            }
            out.add(
                MarketInstrument(
                    key = "coinbase:spot:$id",
                    feedId = feedId,
                    source = ExchangeId.COINBASE,
                    product = ProductType.SPOT,
                    category = MarketCategory.CRYPTO,
                    symbol = "$base/$quote",
                    nativeSymbol = id,
                    base = base,
                    quote = quote,
                    name = "$base Spot",
                    price = livePrice,
                    decimals = dec,
                    refPrice = livePrice ?: 100.0,
                    asOf = if (livePrice != null) now else null
                )
            )
        }
        return out.take(120)
    }

    private fun fetchCoinDcxSpot(feedId: String): List<MarketInstrument> {
        val raw = getJsonString("https://api.coindcx.com/exchange/ticker")
        val arr = JSONArray(raw)
        val quotes = listOf("INR", "USDT", "BTC", "ETH")
        val out = ArrayList<MarketInstrument>(150)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val mkt = o.optString("market")
            val last = o.optString("last_price").toDoubleOrNull() ?: continue
            if (last <= 0.0) continue
            val (base, quote) = splitPair(mkt, quotes) ?: continue
            out.add(
                MarketInstrument(
                    key = "coindcx:spot:$mkt",
                    feedId = feedId,
                    source = ExchangeId.COINDCX,
                    product = ProductType.SPOT,
                    category = MarketCategory.CRYPTO,
                    symbol = "$base/$quote",
                    nativeSymbol = mkt,
                    base = base,
                    quote = quote,
                    name = "$base Spot",
                    price = last,
                    changePercent = o.optString("change_24_hour").toDoubleOrNull(),
                    high = o.optString("high").toDoubleOrNull(),
                    low = o.optString("low").toDoubleOrNull(),
                    bid = o.optString("bid").toDoubleOrNull(),
                    ask = o.optString("ask").toDoubleOrNull(),
                    volumeQuote = o.optString("volume").toDoubleOrNull(),
                    decimals = ExchangeCatalogData.inferDecimals(last),
                    refPrice = last,
                    asOf = o.optLong("timestamp", System.currentTimeMillis() / 1000L) * 1000L
                )
            )
        }
        return out.sortedByDescending { it.volumeQuote ?: 0.0 }.take(150)
    }

    private fun fetchCoinDcxPerp(feedId: String): List<MarketInstrument> {
        val raw = getJsonString("https://public.coindcx.com/market_data/v3/current_prices/futures/rt")
        val root = JSONObject(raw)
        val prices = root.optJSONObject("prices") ?: root
        val keys = prices.keys()
        val out = ArrayList<MarketInstrument>(150)
        while (keys.hasNext()) {
            val sym = keys.next()
            val o = prices.optJSONObject(sym) ?: continue
            val last = o.optDouble("ls").takeIf { !it.isNaN() && it > 0 }
                ?: o.optDouble("mp").takeIf { !it.isNaN() && it > 0 }
                ?: continue
            val clean = sym.removePrefix("B-")
            val parts = clean.split("_")
            if (parts.size < 2) continue
            val base = parts[0]
            val quote = parts[1]
            out.add(
                MarketInstrument(
                    key = "$feedId:$sym",
                    feedId = feedId,
                    source = ExchangeId.COINDCX,
                    product = ProductType.PERPETUAL,
                    category = MarketCategory.CRYPTO,
                    symbol = "$base/$quote",
                    nativeSymbol = sym,
                    base = base,
                    quote = quote,
                    name = "$base Perpetual",
                    price = last,
                    changePercent = o.optDouble("pc").takeIf { !it.isNaN() },
                    high = o.optDouble("h").takeIf { !it.isNaN() },
                    low = o.optDouble("l").takeIf { !it.isNaN() },
                    volumeQuote = o.optDouble("v").takeIf { !it.isNaN() },
                    mark = o.optDouble("mp").takeIf { !it.isNaN() },
                    fundingRate = o.optDouble("fr").takeIf { !it.isNaN() },
                    decimals = ExchangeCatalogData.inferDecimals(last),
                    refPrice = last,
                    asOf = System.currentTimeMillis()
                )
            )
        }
        return out.sortedByDescending { it.volumeQuote ?: 0.0 }.take(150)
    }

    private fun fetchCoinSwitchSpot(feedId: String): List<MarketInstrument> {
        // Attempt CoinSwitch public exchange ticker; fallback cleanly if API restricts unauthenticated access
        val raw = getWithFallback(
            listOf(
                "https://coinswitch.co/api/v2/exchange/tickers",
                "https://api.coinswitch.co/trade/api/v2/24hr/all-pairs/ticker?exchange=coinswitchx"
            )
        )
        val root = JSONObject(raw)
        val data = root.optJSONObject("data") ?: JSONObject()
        val out = ArrayList<MarketInstrument>(100)
        val keys = data.keys()
        while (keys.hasNext()) {
            val pair = keys.next()
            val o = data.optJSONObject(pair) ?: continue
            val parts = pair.uppercase().split("/", "-", "_")
            if (parts.size < 2) continue
            val last = o.optDouble("lastPrice").takeIf { !it.isNaN() && it > 0 }
                ?: o.optString("lastPrice").toDoubleOrNull()?.takeIf { it > 0 }
                ?: continue
            out.add(
                MarketInstrument(
                    key = "$feedId:$pair",
                    feedId = feedId,
                    source = ExchangeId.COINSWITCH,
                    product = ProductType.SPOT,
                    category = MarketCategory.CRYPTO,
                    symbol = "${parts[0]}/${parts[1]}",
                    nativeSymbol = pair,
                    base = parts[0],
                    quote = parts[1],
                    name = "${parts[0]} CoinSwitch Spot",
                    price = last,
                    changePercent = o.optString("percentageChange").toDoubleOrNull(),
                    high = o.optString("highPrice").toDoubleOrNull(),
                    low = o.optString("lowPrice").toDoubleOrNull(),
                    volumeQuote = o.optString("quoteVolume").toDoubleOrNull(),
                    decimals = ExchangeCatalogData.inferDecimals(last),
                    refPrice = last,
                    asOf = System.currentTimeMillis()
                )
            )
        }
        return out
    }

    private fun fetchWazirXSpot(feedId: String): List<MarketInstrument> {
        val raw = getJsonString("https://api.wazirx.com/sapi/v1/tickers/24hr")
        val arr = JSONArray(raw)
        val out = ArrayList<MarketInstrument>(120)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val sym = o.optString("symbol").uppercase()
            val base = o.optString("baseAsset").uppercase()
            val quote = o.optString("quoteAsset").uppercase()
            val last = o.optString("lastPrice").toDoubleOrNull() ?: continue
            if (last <= 0.0 || base.isEmpty()) continue
            val open = o.optString("openPrice").toDoubleOrNull()
            val chg = if (open != null && open > 0) last - open else null
            val chgPct = if (chg != null && open != null && open > 0) (chg / open) * 100.0 else null
            out.add(
                MarketInstrument(
                    key = "wazirx:spot:$sym",
                    feedId = feedId,
                    source = ExchangeId.WAZIRX,
                    product = ProductType.SPOT,
                    category = MarketCategory.CRYPTO,
                    symbol = "$base/$quote",
                    nativeSymbol = sym,
                    base = base,
                    quote = quote,
                    name = "$base Spot",
                    price = last,
                    change = chg,
                    changePercent = chgPct,
                    open = open,
                    high = o.optString("highPrice").toDoubleOrNull(),
                    low = o.optString("lowPrice").toDoubleOrNull(),
                    bid = o.optString("bidPrice").toDoubleOrNull(),
                    ask = o.optString("askPrice").toDoubleOrNull(),
                    volumeBase = o.optString("volume").toDoubleOrNull(),
                    decimals = ExchangeCatalogData.inferDecimals(last),
                    refPrice = last,
                    asOf = o.optLong("at", System.currentTimeMillis())
                )
            )
        }
        return out.take(120)
    }

    private fun fetchZebPaySpot(feedId: String): List<MarketInstrument> {
        val raw = getWithFallback(
            listOf(
                "https://sapi.zebpay.com/api/v2/market/allTickers",
                "https://www.zebapi.com/pro/v1/market"
            )
        )
        val out = ArrayList<MarketInstrument>(100)
        if (raw.trim().startsWith("[")) {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val pair = o.optString("pair")
                val parts = pair.split("-")
                if (parts.size != 2) continue
                val last = o.optString("market").toDoubleOrNull() ?: continue
                if (last <= 0.0) continue
                out.add(
                    MarketInstrument(
                        key = "zebpay:spot:$pair",
                        feedId = feedId,
                        source = ExchangeId.ZEBPAY,
                        product = ProductType.SPOT,
                        category = MarketCategory.CRYPTO,
                        symbol = "${parts[0]}/${parts[1]}",
                        nativeSymbol = pair,
                        base = parts[0],
                        quote = parts[1],
                        name = "${parts[0]} Spot",
                        price = last,
                        changePercent = o.optString("pricechange").toDoubleOrNull(),
                        high = o.optString("24hoursHigh").toDoubleOrNull(),
                        low = o.optString("24hoursLow").toDoubleOrNull(),
                        volumeBase = o.optString("volume").toDoubleOrNull(),
                        decimals = ExchangeCatalogData.inferDecimals(last),
                        refPrice = last,
                        asOf = System.currentTimeMillis()
                    )
                )
            }
        } else {
            val root = JSONObject(raw)
            val data = root.optJSONObject("data") ?: root
            val keys = data.keys()
            while (keys.hasNext()) {
                val pair = keys.next()
                val o = data.optJSONObject(pair) ?: continue
                val parts = pair.split(Regex("[-_]"))
                if (parts.size < 2) continue
                val last = o.optDouble("last").takeIf { !it.isNaN() && it > 0 }
                    ?: o.optString("lastPrice").toDoubleOrNull() ?: continue
                out.add(
                    MarketInstrument(
                        key = "zebpay:spot:$pair",
                        feedId = feedId,
                        source = ExchangeId.ZEBPAY,
                        product = ProductType.SPOT,
                        category = MarketCategory.CRYPTO,
                        symbol = "${parts[0]}/${parts[1]}",
                        nativeSymbol = pair,
                        base = parts[0],
                        quote = parts[1],
                        name = "${parts[0]} Spot",
                        price = last,
                        changePercent = o.optDouble("priceChangePercent").takeIf { !it.isNaN() },
                        decimals = ExchangeCatalogData.inferDecimals(last),
                        refPrice = last,
                        asOf = System.currentTimeMillis()
                    )
                )
            }
        }
        return out
    }

    private fun fetchFrankfurterForex(feedId: String): List<MarketInstrument> {
        val raw = getJsonString("https://api.frankfurter.dev/v1/latest?base=USD")
        val root = JSONObject(raw)
        val rates = root.getJSONObject("rates")
        val pairs = listOf(
            Triple("EUR", "USD", true),
            Triple("GBP", "USD", true),
            Triple("AUD", "USD", true),
            Triple("NZD", "USD", true),
            Triple("USD", "JPY", false),
            Triple("USD", "INR", false),
            Triple("USD", "CAD", false),
            Triple("USD", "CHF", false)
        )
        val out = ArrayList<MarketInstrument>()
        for ((base, quote, invert) in pairs) {
            val rate = if (invert) {
                val r = rates.optDouble(base, Double.NaN)
                if (!r.isNaN() && r > 0) 1.0 / r else Double.NaN
            } else {
                rates.optDouble(quote, Double.NaN)
            }
            if (rate.isNaN()) continue
            val dec = if (quote == "JPY") 3 else 4
            out.add(
                MarketInstrument(
                    key = "frankfurter:forex:$base$quote",
                    feedId = feedId,
                    source = ExchangeId.FRANKFURTER,
                    product = ProductType.SPOT,
                    category = MarketCategory.FOREX,
                    symbol = "$base/$quote",
                    nativeSymbol = "$base$quote=X",
                    base = base,
                    quote = quote,
                    name = "$base / $quote Reference Rate",
                    price = rate,
                    decimals = dec,
                    refPrice = rate,
                    asOf = System.currentTimeMillis()
                )
            )
        }
        return out
    }

    private fun fetchCoinGeckoDominance(feedId: String): List<MarketInstrument> {
        val raw = getJsonString("https://api.coingecko.com/api/v3/global")
        val data = JSONObject(raw).getJSONObject("data")
        val pct = data.getJSONObject("market_cap_percentage")
        val out = ArrayList<MarketInstrument>()
        val keys = pct.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = pct.optDouble(k, Double.NaN)
            if (v.isNaN()) continue
            val sym = "${k.uppercase()}.D"
            out.add(
                MarketInstrument(
                    key = "coingecko:dominance:$sym",
                    feedId = feedId,
                    source = ExchangeId.COINGECKO,
                    product = ProductType.DOMINANCE,
                    category = MarketCategory.CRYPTO,
                    symbol = sym,
                    nativeSymbol = sym,
                    base = k.uppercase(),
                    quote = "%",
                    name = "${k.uppercase()} Market Cap Dominance",
                    price = v,
                    decimals = 2,
                    refPrice = v,
                    asOf = System.currentTimeMillis()
                )
            )
        }
        return out.sortedByDescending { it.price ?: 0.0 }
    }

    private fun fetchYahooCategoryFeed(category: MarketCategory, feedId: String): List<MarketInstrument> {
        val targets = ExchangeCatalogData.defaultInstruments.filter { it.category == category && it.source == ExchangeId.YAHOO }
        val out = ArrayList<MarketInstrument>(targets.size)
        for (inst in targets) {
            try {
                val encoded = java.net.URLEncoder.encode(inst.nativeSymbol, "UTF-8")
                val raw = getWithFallback(
                    listOf(
                        "https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=1d&range=5d",
                        "https://query2.finance.yahoo.com/v8/finance/chart/$encoded?interval=1d&range=5d"
                    )
                )
                val meta = JSONObject(raw)
                    .getJSONObject("chart")
                    .getJSONArray("result")
                    .getJSONObject(0)
                    .getJSONObject("meta")
                val last = meta.optDouble("regularMarketPrice", Double.NaN)
                val prev = meta.optDouble("chartPreviousClose", meta.optDouble("previousClose", Double.NaN))
                if (!last.isNaN() && last > 0.0) {
                    val chg = if (!prev.isNaN() && prev > 0.0) last - prev else null
                    val chgPct = if (chg != null && prev > 0.0) (chg / prev) * 100.0 else null
                    out.add(
                        inst.copy(
                            price = last,
                            change = chg,
                            changePercent = chgPct,
                            high = meta.optDouble("regularMarketDayHigh").takeIf { !it.isNaN() },
                            low = meta.optDouble("regularMarketDayLow").takeIf { !it.isNaN() },
                            volumeBase = meta.optDouble("regularMarketVolume").takeIf { !it.isNaN() },
                            refPrice = last,
                            asOf = System.currentTimeMillis()
                        )
                    )
                }
            } catch (_: Exception) {
                // Keep default catalog entry if a specific ticker fails
            }
        }
        return out
    }

    suspend fun fetchCandles(
        instrument: MarketInstrument,
        timeframe: Timeframe,
        limit: Int = 1000,
        endTimeMs: Long? = null,
        anchorPrice: Double? = null
    ): CandleResult = fetchCandles(instrument, TimeframeSpec.fromId(timeframe.id), limit, endTimeMs, anchorPrice)

    suspend fun fetchCandles(
        instrument: MarketInstrument,
        timeframe: TimeframeSpec,
        limit: Int = 1000,
        endTimeMs: Long? = null,
        anchorPrice: Double? = null
    ): CandleResult = withContext(Dispatchers.IO) {
        val nativeTf = timeframe.nativePreset()
        val baseTf = timeframe.baseFeedTimeframe()
        val factor = max(1L, (timeframe.ms / baseTf.ms)).toInt()
        val isResampled = nativeTf == null || timeframe.id == "1M"
        val fetchLimit = if (!isResampled) {
            limit
        } else {
            min(3000, max(limit, limit * factor + factor))
        }
        val effectiveEndMs = if (isResampled && endTimeMs != null) {
            (endTimeMs / timeframe.ms) * timeframe.ms
        } else {
            endTimeMs
        }
        try {
            val raw = fetchLiveForTimeframe(instrument, baseTf, fetchLimit, effectiveEndMs)
                .filter { c ->
                    c.o.isFinite() && c.h.isFinite() && c.l.isFinite() && c.c.isFinite() &&
                        c.o > 0.0 && c.h > 0.0 && c.l > 0.0 && c.c > 0.0
                }
                .let { list ->
                    val filtered = if (endTimeMs != null) list.filter { it.t < endTimeMs } else list
                    filtered.distinctBy { it.t }.sortedBy { it.t }
                }
            val finalCandles = if (raw.isNotEmpty()) {
                if (!isResampled) {
                    val keepCount = if (instrument.source in setOf(ExchangeId.YAHOO, ExchangeId.FRANKFURTER)) {
                        max(limit, 5000)
                    } else {
                        limit
                    }
                    raw.takeLast(keepCount)
                } else {
                    resampleCandles(raw, timeframe.ms)
                        .let { r -> if (endTimeMs != null) r.filter { it.t < endTimeMs } else r }
                        .filter { c ->
                            c.o.isFinite() && c.h.isFinite() && c.l.isFinite() && c.c.isFinite() &&
                                c.o > 0.0 && c.h > 0.0 && c.l > 0.0 && c.c > 0.0
                        }
                        .takeLast(limit)
                }
            } else {
                emptyList()
            }
            if (finalCandles.isNotEmpty() || endTimeMs != null) {
                val resampledNote = if (isResampled) {
                    "Resampled from ${baseTf.label}"
                } else null
                return@withContext CandleResult(
                    candles = finalCandles,
                    isSimulated = false,
                    sourceLabel = instrument.source.label,
                    note = resampledNote
                )
            }
        } catch (_: Exception) {
            if (endTimeMs != null) {
                // If live historical pagination hit an exchange boundary or transient error when paging live data,
                // don't mix simulated candles into a live chart unless the feed itself is simulated.
                return@withContext CandleResult(
                    candles = emptyList(),
                    isSimulated = false,
                    sourceLabel = instrument.source.label,
                    note = null
                )
            }
        }
        CandleResult(
            candles = generateSimulatedCandles(
                instrument = instrument,
                timeframeMs = timeframe.ms,
                count = limit.coerceIn(120, 1500),
                endTimeMs = endTimeMs,
                anchorEndPrice = anchorPrice
            ),
            isSimulated = true,
            sourceLabel = "Simulated",
            note = "Live candles unavailable — showing deterministic simulated feed"
        )
    }

    private fun fetchLiveForTimeframe(
        instrument: MarketInstrument,
        timeframe: Timeframe,
        limit: Int,
        endTimeMs: Long? = null
    ): List<Candle> = when (instrument.source) {
        ExchangeId.BINANCE -> {
            if (instrument.product == ProductType.OPTIONS) {
                fetchBinanceCandles(
                    instrument.copy(nativeSymbol = "${instrument.base}USDT", product = ProductType.SPOT),
                    timeframe,
                    limit,
                    endTimeMs
                )
            } else {
                fetchBinanceCandles(instrument, timeframe, limit, endTimeMs)
            }
        }
        ExchangeId.BYBIT -> {
            if (instrument.product == ProductType.OPTIONS) {
                fetchBybitCandles(
                    instrument.copy(nativeSymbol = "${instrument.base}USDT", product = ProductType.SPOT),
                    timeframe,
                    limit,
                    endTimeMs
                )
            } else {
                fetchBybitCandles(instrument, timeframe, limit, endTimeMs)
            }
        }
        ExchangeId.BINGX -> fetchBingxCandles(instrument, timeframe, limit, endTimeMs)
        ExchangeId.OKX -> fetchOkxCandles(instrument, timeframe, limit, endTimeMs)
        ExchangeId.COINBASE -> fetchCoinbaseCandles(instrument, timeframe, limit, endTimeMs)
        ExchangeId.DELTA -> {
            if (instrument.product == ProductType.OPTIONS) {
                fetchDeltaCandles(
                    instrument.copy(nativeSymbol = "${instrument.base}USD"),
                    timeframe,
                    limit,
                    endTimeMs
                )
            } else {
                fetchDeltaCandles(instrument, timeframe, limit, endTimeMs)
            }
        }
        ExchangeId.COINDCX -> {
            val dcx = runCatching { fetchCoinDcxCandles(instrument, timeframe, limit, endTimeMs) }.getOrDefault(emptyList())
            if (dcx.isNotEmpty()) {
                dcx
            } else if (instrument.quote in setOf("USDT", "USD", "USDC")) {
                fetchBinanceCandles(
                    instrument.copy(nativeSymbol = "${instrument.base}USDT", product = ProductType.SPOT),
                    timeframe,
                    limit,
                    endTimeMs
                )
            } else {
                emptyList()
            }
        }
        ExchangeId.WAZIRX -> {
            val wrx = runCatching { fetchWazirxCandles(instrument, timeframe, limit, endTimeMs) }.getOrDefault(emptyList())
            if (wrx.isNotEmpty()) {
                wrx
            } else if (instrument.quote in setOf("USDT", "USD", "USDC")) {
                fetchBinanceCandles(
                    instrument.copy(nativeSymbol = "${instrument.base}USDT", product = ProductType.SPOT),
                    timeframe,
                    limit,
                    endTimeMs
                )
            } else {
                emptyList()
            }
        }
        ExchangeId.YAHOO, ExchangeId.FRANKFURTER -> fetchYahooCandles(instrument, timeframe, limit, endTimeMs)
        else -> {
            if (instrument.category == MarketCategory.CRYPTO && instrument.quote in setOf("USDT", "USD", "USDC")) {
                val fallbackInst = instrument.copy(
                    nativeSymbol = "${instrument.base}USDT",
                    product = ProductType.SPOT
                )
                fetchBinanceCandles(fallbackInst, timeframe, limit, endTimeMs)
            } else {
                emptyList()
            }
        }
    }

    private fun resampleCandles(candles: List<Candle>, targetMs: Long): List<Candle> {
        if (candles.isEmpty() || targetMs <= 0L) return candles
        val buckets = LinkedHashMap<Long, MutableList<Candle>>()
        for (c in candles.sortedBy { it.t }) {
            val bucketKey = (c.t / targetMs) * targetMs
            buckets.getOrPut(bucketKey) { mutableListOf() }.add(c)
        }
        return buckets.entries.map { (bucketTime, group) ->
            Candle(
                t = bucketTime,
                o = group.first().o,
                h = group.maxOf { it.h },
                l = group.minOf { it.l },
                c = group.last().c,
                v = group.sumOf { it.v }
            )
        }
    }

    private fun fetchBinanceCandles(
        inst: MarketInstrument,
        tf: Timeframe,
        limit: Int,
        endTimeMs: Long? = null
    ): List<Candle> {
        val collected = ArrayList<Candle>(limit)
        var cursorEnd: Long? = endTimeMs?.let { it - 1L }
        val maxPages = ((limit + 999) / 1000).coerceIn(1, 4)

        for (page in 0 until maxPages) {
            val remaining = limit - collected.size
            if (remaining <= 0) break
            val batchLimit = min(remaining, 1000)
            val endParam = if (cursorEnd != null) "&endTime=$cursorEnd" else ""
            val urls = if (inst.product == ProductType.PERPETUAL) {
                listOf("https://fapi.binance.com/fapi/v1/klines?symbol=${inst.nativeSymbol}&interval=${tf.binanceId}&limit=$batchLimit$endParam")
            } else {
                listOf(
                    "https://data-api.binance.vision/api/v3/klines?symbol=${inst.nativeSymbol}&interval=${tf.binanceId}&limit=$batchLimit$endParam",
                    "https://api.binance.com/api/v3/klines?symbol=${inst.nativeSymbol}&interval=${tf.binanceId}&limit=$batchLimit$endParam"
                )
            }
            val arr = JSONArray(getWithFallback(urls))
            if (arr.length() == 0) break
            val batch = ArrayList<Candle>(arr.length())
            for (i in 0 until arr.length()) {
                val r = arr.getJSONArray(i)
                batch.add(
                    Candle(
                        t = r.getLong(0),
                        o = r.getString(1).toDouble(),
                        h = r.getString(2).toDouble(),
                        l = r.getString(3).toDouble(),
                        c = r.getString(4).toDouble(),
                        v = r.getString(5).toDouble()
                    )
                )
            }
            collected.addAll(batch)
            val oldestT = batch.first().t
            if (batch.size < batchLimit || (cursorEnd != null && oldestT > cursorEnd)) break
            cursorEnd = oldestT - 1L
        }
        return collected.distinctBy { it.t }.sortedBy { it.t }
    }

    private fun fetchBybitCandles(
        inst: MarketInstrument,
        tf: Timeframe,
        limit: Int,
        endTimeMs: Long? = null
    ): List<Candle> {
        val cat = if (inst.product == ProductType.SPOT) "spot" else "linear"
        val collected = ArrayList<Candle>(limit)
        var cursorEnd: Long? = endTimeMs?.let { it - 1L }
        val maxPages = ((limit + 999) / 1000).coerceIn(1, 4)

        for (page in 0 until maxPages) {
            val remaining = limit - collected.size
            if (remaining <= 0) break
            val batchLimit = min(remaining, 1000)
            val endParam = if (cursorEnd != null) "&end=$cursorEnd" else ""
            val raw = getWithFallback(
                listOf(
                    "https://api.bybit.com/v5/market/kline?category=$cat&symbol=${inst.nativeSymbol}&interval=${tf.bybitId}&limit=$batchLimit$endParam",
                    "https://api.bytick.com/v5/market/kline?category=$cat&symbol=${inst.nativeSymbol}&interval=${tf.bybitId}&limit=$batchLimit$endParam"
                )
            )
            val list = JSONObject(raw).getJSONObject("result").getJSONArray("list")
            if (list.length() == 0) break
            val batch = ArrayList<Candle>(list.length())
            for (i in list.length() - 1 downTo 0) {
                val r = list.getJSONArray(i)
                batch.add(
                    Candle(
                        t = r.getString(0).toLong(),
                        o = r.getString(1).toDouble(),
                        h = r.getString(2).toDouble(),
                        l = r.getString(3).toDouble(),
                        c = r.getString(4).toDouble(),
                        v = r.getString(5).toDouble()
                    )
                )
            }
            collected.addAll(batch)
            val oldestT = batch.first().t
            if (batch.size < batchLimit || (cursorEnd != null && oldestT > cursorEnd)) break
            cursorEnd = oldestT - 1L
        }
        return collected.distinctBy { it.t }.sortedBy { it.t }
    }

    private fun fetchOkxCandles(
        inst: MarketInstrument,
        tf: Timeframe,
        limit: Int,
        endTimeMs: Long? = null
    ): List<Candle> {
        val collected = ArrayList<Candle>(limit)
        var cursorAfter: Long? = endTimeMs
        val maxPages = ((limit + 299) / 300).coerceIn(1, 5)

        for (page in 0 until maxPages) {
            val remaining = limit - collected.size
            if (remaining <= 0) break
            val batchLimit = min(remaining, 300)
            val endpoint = if (page == 0 && cursorAfter == null) {
                "https://www.okx.com/api/v5/market/candles?instId=${inst.nativeSymbol}&bar=${tf.okxId}&limit=$batchLimit"
            } else {
                "https://www.okx.com/api/v5/market/history-candles?instId=${inst.nativeSymbol}&bar=${tf.okxId}&after=$cursorAfter&limit=$batchLimit"
            }
            val raw = getJsonString(endpoint)
            val arr = JSONObject(raw).getJSONArray("data")
            if (arr.length() == 0) break
            val batch = ArrayList<Candle>(arr.length())
            for (i in arr.length() - 1 downTo 0) {
                val r = arr.getJSONArray(i)
                batch.add(
                    Candle(
                        t = r.getString(0).toLong(),
                        o = r.getString(1).toDouble(),
                        h = r.getString(2).toDouble(),
                        l = r.getString(3).toDouble(),
                        c = r.getString(4).toDouble(),
                        v = r.getString(5).toDouble()
                    )
                )
            }
            collected.addAll(batch)
            val oldestT = batch.first().t
            if (batch.size < batchLimit || (cursorAfter != null && oldestT >= cursorAfter)) break
            cursorAfter = oldestT
        }
        return collected.distinctBy { it.t }.sortedBy { it.t }
    }

    private fun fetchCoinbaseCandles(
        inst: MarketInstrument,
        tf: Timeframe,
        limit: Int,
        endTimeMs: Long? = null
    ): List<Candle> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val granMs = tf.coinbaseSec.toLong() * 1000L
        val collected = ArrayList<Candle>(limit)
        var cursorEnd: Long? = endTimeMs?.let { it - 1000L }
        val maxPages = ((limit + 299) / 300).coerceIn(1, 5)

        for (page in 0 until maxPages) {
            if (collected.size >= limit) break
            val url = if (page == 0 && cursorEnd == null) {
                "https://api.exchange.coinbase.com/products/${inst.nativeSymbol}/candles?granularity=${tf.coinbaseSec}"
            } else {
                val endMs = cursorEnd ?: System.currentTimeMillis()
                val startMs = endMs - 299L * granMs
                "https://api.exchange.coinbase.com/products/${inst.nativeSymbol}/candles?granularity=${tf.coinbaseSec}&start=${isoFmt.format(Date(startMs))}&end=${isoFmt.format(Date(endMs))}"
            }
            val arr = JSONArray(getJsonString(url))
            if (arr.length() == 0) break
            val batch = ArrayList<Candle>(arr.length())
            for (i in arr.length() - 1 downTo 0) {
                val r = arr.getJSONArray(i)
                batch.add(
                    Candle(
                        t = r.getLong(0) * 1000L,
                        l = r.getDouble(1),
                        h = r.getDouble(2),
                        o = r.getDouble(3),
                        c = r.getDouble(4),
                        v = r.getDouble(5)
                    )
                )
            }
            batch.sortBy { it.t }
            collected.addAll(batch)
            val oldestT = batch.first().t
            if (cursorEnd != null && oldestT >= cursorEnd) break
            cursorEnd = oldestT - 1000L
        }
        return collected.distinctBy { it.t }.sortedBy { it.t }
    }

    private fun fetchDeltaCandles(
        inst: MarketInstrument,
        tf: Timeframe,
        limit: Int,
        endTimeMs: Long? = null
    ): List<Candle> {
        val endSec = ((endTimeMs ?: System.currentTimeMillis()) / 1000L) - (if (endTimeMs != null) 1L else 0L)
        val count = limit.coerceIn(50, 1500)
        val startSec = endSec - (tf.ms / 1000L) * count
        val raw = getJsonString("https://api.india.delta.exchange/v2/history/candles?symbol=${inst.nativeSymbol}&resolution=${tf.deltaId}&start=$startSec&end=$endSec")
        val arr = JSONObject(raw).getJSONArray("result")
        val out = ArrayList<Candle>(arr.length())
        for (i in 0 until arr.length()) {
            val r = arr.getJSONObject(i)
            out.add(
                Candle(
                    t = r.getLong("time") * 1000L,
                    o = r.getDouble("open"),
                    h = r.getDouble("high"),
                    l = r.getDouble("low"),
                    c = r.getDouble("close"),
                    v = r.optDouble("volume", 100.0)
                )
            )
        }
        return out.distinctBy { it.t }.sortedBy { it.t }
    }

    private fun fetchBingxCandles(
        inst: MarketInstrument,
        tf: Timeframe,
        limit: Int,
        endTimeMs: Long? = null
    ): List<Candle> {
        val collected = ArrayList<Candle>(limit)
        var cursorEnd: Long? = endTimeMs?.let { it - 1L }
        val maxPages = ((limit + 999) / 1000).coerceIn(1, 3)

        for (page in 0 until maxPages) {
            val remaining = limit - collected.size
            if (remaining <= 0) break
            val batchLimit = min(remaining, 1000)
            val endParam = if (cursorEnd != null) "&endTime=$cursorEnd" else ""
            val url = if (inst.product == ProductType.PERPETUAL) {
                "https://open-api.bingx.com/openApi/swap/v3/quote/klines?symbol=${inst.nativeSymbol}&interval=${tf.binanceId}&limit=$batchLimit$endParam"
            } else {
                "https://open-api.bingx.com/openApi/spot/v2/market/kline?symbol=${inst.nativeSymbol}&interval=${tf.binanceId}&limit=$batchLimit$endParam"
            }
            val root = JSONObject(getJsonString(url))
            val arr = root.optJSONArray("data") ?: break
            if (arr.length() == 0) break
            val batch = ArrayList<Candle>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.get(i)
                if (item is JSONArray) {
                    batch.add(
                        Candle(
                            t = item.getLong(0),
                            o = item.getDouble(1),
                            h = item.getDouble(2),
                            l = item.getDouble(3),
                            c = item.getDouble(4),
                            v = item.optDouble(5, 0.0)
                        )
                    )
                } else if (item is JSONObject) {
                    batch.add(
                        Candle(
                            t = item.getLong("time"),
                            o = item.getString("open").toDouble(),
                            h = item.getString("high").toDouble(),
                            l = item.getString("low").toDouble(),
                            c = item.getString("close").toDouble(),
                            v = item.optString("volume", "0").toDoubleOrNull() ?: 0.0
                        )
                    )
                }
            }
            batch.sortBy { it.t }
            collected.addAll(batch)
            val oldestT = batch.first().t
            if (batch.size < batchLimit || (cursorEnd != null && oldestT > cursorEnd)) break
            cursorEnd = oldestT - 1L
        }
        return collected.distinctBy { it.t }.sortedBy { it.t }
    }

    private fun fetchCoinDcxCandles(
        inst: MarketInstrument,
        tf: Timeframe,
        limit: Int,
        endTimeMs: Long? = null
    ): List<Candle> {
        val interval = when (tf) {
            Timeframe.TF_1M -> "1m"
            Timeframe.TF_3M, Timeframe.TF_5M -> "5m"
            Timeframe.TF_15M -> "15m"
            Timeframe.TF_30M -> "30m"
            Timeframe.TF_1H -> "1h"
            Timeframe.TF_2H -> "2h"
            Timeframe.TF_4H -> "4h"
            Timeframe.TF_6H, Timeframe.TF_12H -> "6h"
            Timeframe.TF_1D -> "1d"
            Timeframe.TF_3D -> "3d"
            Timeframe.TF_1W -> "1w"
        }
        val batchLimit = limit.coerceIn(50, 1000)
        val pairCandidates = if (inst.product == ProductType.PERPETUAL) {
            listOf(inst.nativeSymbol, "B-${inst.base}_${inst.quote}")
        } else if (inst.quote.equals("INR", ignoreCase = true)) {
            listOf("I-${inst.base}_INR", "B-${inst.base}_INR")
        } else {
            listOf("B-${inst.base}_${inst.quote}", "KC-${inst.base}_${inst.quote}", "HB-${inst.base}_${inst.quote}")
        }
        val endParam = if (endTimeMs != null) "&endTime=${endTimeMs - 1L}" else ""
        val urls = pairCandidates.distinct().map { pair ->
            "https://public.coindcx.com/market_data/candles?pair=$pair&interval=$interval&limit=$batchLimit$endParam"
        }
        val raw = getWithFallback(urls)
        val arr = JSONArray(raw)
        val out = ArrayList<Candle>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val tRaw = o.optLong("time", 0L)
            val tMs = if (tRaw in 1L..9_999_999_999L) tRaw * 1000L else tRaw
            val open = o.optDouble("open", Double.NaN)
            val high = o.optDouble("high", Double.NaN)
            val low = o.optDouble("low", Double.NaN)
            val close = o.optDouble("close", Double.NaN)
            if (tMs <= 0L || !open.isFinite() || !high.isFinite() || !low.isFinite() || !close.isFinite()) continue
            if (open <= 0.0 || high <= 0.0 || low <= 0.0 || close <= 0.0) continue
            val vol = o.optDouble("volume", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            if (endTimeMs == null || tMs < endTimeMs) {
                out.add(Candle(tMs, open, high, low, close, vol))
            }
        }
        return out.distinctBy { it.t }.sortedBy { it.t }
    }

    private fun fetchWazirxCandles(
        inst: MarketInstrument,
        tf: Timeframe,
        limit: Int,
        endTimeMs: Long? = null
    ): List<Candle> {
        val sym = inst.nativeSymbol.lowercase(Locale.US)
        val batchLimit = limit.coerceIn(50, 1000)
        val endParam = if (endTimeMs != null) "&endTime=${(endTimeMs / 1000L) - 1L}" else ""
        val raw = getJsonString(
            "https://api.wazirx.com/sapi/v1/klines?symbol=$sym&interval=${tf.binanceId}&limit=$batchLimit$endParam"
        )
        val arr = JSONArray(raw)
        val out = ArrayList<Candle>(arr.length())
        for (i in 0 until arr.length()) {
            val r = arr.optJSONArray(i) ?: continue
            if (r.length() < 5) continue
            val tRaw = r.optLong(0, 0L)
            val tMs = if (tRaw in 1L..9_999_999_999L) tRaw * 1000L else tRaw
            val open = r.optString(1).toDoubleOrNull() ?: r.optDouble(1, Double.NaN)
            val high = r.optString(2).toDoubleOrNull() ?: r.optDouble(2, Double.NaN)
            val low = r.optString(3).toDoubleOrNull() ?: r.optDouble(3, Double.NaN)
            val close = r.optString(4).toDoubleOrNull() ?: r.optDouble(4, Double.NaN)
            if (tMs <= 0L || !open.isFinite() || !high.isFinite() || !low.isFinite() || !close.isFinite()) continue
            if (open <= 0.0 || high <= 0.0 || low <= 0.0 || close <= 0.0) continue
            val vol = (r.optString(5).toDoubleOrNull() ?: r.optDouble(5, 0.0))
                .takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            if (endTimeMs == null || tMs < endTimeMs) {
                out.add(Candle(tMs, open, high, low, close, vol))
            }
        }
        return out.distinctBy { it.t }.sortedBy { it.t }
    }

    private fun fetchYahooCandles(
        inst: MarketInstrument,
        tf: Timeframe,
        limit: Int,
        endTimeMs: Long? = null
    ): List<Candle> {
        val yInterval = when (tf) {
            Timeframe.TF_1M -> "1m"
            Timeframe.TF_3M, Timeframe.TF_5M -> "5m"
            Timeframe.TF_15M -> "15m"
            Timeframe.TF_30M -> "30m"
            Timeframe.TF_1H, Timeframe.TF_2H, Timeframe.TF_4H, Timeframe.TF_6H, Timeframe.TF_12H -> "60m"
            Timeframe.TF_1D, Timeframe.TF_3D -> "1d"
            Timeframe.TF_1W -> "1wk"
        }
        val query = if (endTimeMs == null) {
            val yRange = when (tf) {
                Timeframe.TF_1M -> "7d"
                Timeframe.TF_3M, Timeframe.TF_5M, Timeframe.TF_15M, Timeframe.TF_30M -> "60d"
                Timeframe.TF_1H, Timeframe.TF_2H, Timeframe.TF_4H, Timeframe.TF_6H, Timeframe.TF_12H -> "730d"
                Timeframe.TF_1D, Timeframe.TF_3D, Timeframe.TF_1W -> "max"
            }
            "interval=$yInterval&range=$yRange"
        } else {
            val nowSec = System.currentTimeMillis() / 1000L
            val period2 = (endTimeMs / 1000L) - 1L
            val period1 = when (tf) {
                Timeframe.TF_1M -> max(period2 - 7L * 86_400L, nowSec - 29L * 86_400L)
                Timeframe.TF_3M, Timeframe.TF_5M, Timeframe.TF_15M, Timeframe.TF_30M ->
                    max(period2 - 58L * 86_400L, nowSec - 59L * 86_400L)
                Timeframe.TF_1H, Timeframe.TF_2H, Timeframe.TF_4H, Timeframe.TF_6H, Timeframe.TF_12H ->
                    max(period2 - 720L * 86_400L, nowSec - 729L * 86_400L)
                Timeframe.TF_1D, Timeframe.TF_3D, Timeframe.TF_1W -> 0L
            }
            if (period1 >= period2) return emptyList()
            "interval=$yInterval&period1=$period1&period2=$period2"
        }

        val yahooSym = if (inst.category == MarketCategory.FOREX && !inst.nativeSymbol.endsWith("=X", ignoreCase = true)) {
            "${inst.nativeSymbol}=X"
        } else {
            inst.nativeSymbol
        }
        val encoded = java.net.URLEncoder.encode(yahooSym, "UTF-8")
        val raw = getWithFallback(
            listOf(
                "https://query1.finance.yahoo.com/v8/finance/chart/$encoded?$query",
                "https://query2.finance.yahoo.com/v8/finance/chart/$encoded?$query"
            )
        )
        val result = JSONObject(raw).getJSONObject("chart").getJSONArray("result").getJSONObject(0)
        val timestamps = result.optJSONArray("timestamp") ?: return emptyList()
        val quoteObj = result.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0)
        val opens = quoteObj.getJSONArray("open")
        val highs = quoteObj.getJSONArray("high")
        val lows = quoteObj.getJSONArray("low")
        val closes = quoteObj.getJSONArray("close")
        val vols = quoteObj.optJSONArray("volume")
        val rawCandles = ArrayList<Candle>(timestamps.length())
        var prevValidClose: Double? = null
        for (i in 0 until timestamps.length()) {
            val rawO = opens.optDouble(i, Double.NaN)
            val rawH = highs.optDouble(i, Double.NaN)
            val rawL = lows.optDouble(i, Double.NaN)
            val rawC = closes.optDouble(i, Double.NaN)
            val safeC = when {
                rawC.isFinite() && rawC > 0.0 -> rawC
                rawO.isFinite() && rawO > 0.0 -> rawO
                else -> continue
            }
            val safeO = if (rawO.isFinite() && rawO > 0.0) rawO else (prevValidClose ?: safeC)
            val bodyHi = max(safeO, safeC)
            val bodyLo = min(safeO, safeC)
            val safeH = if (rawH.isFinite() && rawH > 0.0) max(rawH, bodyHi) else bodyHi
            val safeL = if (rawL.isFinite() && rawL > 0.0) min(rawL, bodyLo) else bodyLo
            prevValidClose = safeC

            val v = vols?.optDouble(i, 0.0)?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val tsMs = timestamps.getLong(i) * 1000L
            if (endTimeMs == null || tsMs < endTimeMs) {
                rawCandles.add(Candle(tsMs, safeO, safeH, safeL, safeC, v))
            }
        }
        val keepLimit = max(limit, 5000)
        return if (tf in setOf(Timeframe.TF_2H, Timeframe.TF_4H, Timeframe.TF_6H, Timeframe.TF_12H, Timeframe.TF_3D)) {
            resampleCandles(rawCandles, tf.ms).takeLast(keepLimit)
        } else {
            rawCandles.distinctBy { it.t }.sortedBy { it.t }.takeLast(keepLimit)
        }
    }

    fun generateSimulatedCandles(
        instrument: MarketInstrument,
        timeframeMs: Long,
        count: Int = 1000,
        endTimeMs: Long? = null,
        anchorEndPrice: Double? = null
    ): List<Candle> {
        val now = System.currentTimeMillis()
        val tfMs = timeframeMs.coerceAtLeast(60_000L)
        val alignedEnd = if (endTimeMs != null) {
            ((endTimeMs - tfMs) / tfMs) * tfMs
        } else {
            (now / tfMs) * tfMs
        }
        val seed = instrument.key.hashCode().toLong() xor tfMs xor (if (endTimeMs != null) alignedEnd else 0L)
        val rng = Random(seed)
        val targetRef = (anchorEndPrice ?: instrument.price ?: instrument.refPrice).coerceAtLeast(0.0001)
        val volScale = when (instrument.category) {
            MarketCategory.CRYPTO -> 0.011
            MarketCategory.COMMODITIES -> 0.0045
            MarketCategory.INDICES -> 0.0042
            MarketCategory.FOREX -> 0.0022
            MarketCategory.STOCKS -> 0.0068
        } * sqrt(tfMs / 3_600_000.0).coerceIn(0.35, 3.0)

        // Build random walk forward from a slightly shifted origin, then scale to match targetRef at end
        val safeCount = count.coerceAtLeast(10)
        val rawCloses = DoubleArray(safeCount)
        var price = targetRef * (0.90 + rng.nextDouble() * 0.12)
        for (i in 0 until safeCount) {
            val wave = sin(i * 0.14) * volScale * 0.35 + sin(i * 0.031) * volScale * 0.45
            val shock = (rng.nextDouble() - 0.49) * 2.0 * volScale
            price = max(price * (1.0 + wave + shock), targetRef * 0.2)
            rawCloses[i] = price
        }
        val scale = targetRef / rawCloses.last()

        val out = ArrayList<Candle>(safeCount)
        var prevClose = rawCloses[0] * scale * 0.997
        for (i in 0 until safeCount) {
            val t = alignedEnd - (safeCount - 1 - i) * tfMs
            val c = rawCloses[i] * scale
            val o = prevClose
            val bodyHigh = max(o, c)
            val bodyLow = min(o, c)
            val wickUp = abs(rng.nextDouble()) * volScale * c * 0.85
            val wickDown = abs(rng.nextDouble()) * volScale * c * 0.85
            val h = bodyHigh + wickUp
            val l = max(bodyLow - wickDown, targetRef * 0.0001)
            val vol = (150.0 + rng.nextDouble() * 1400.0) * (1.0 + abs(c - o) / max(o, 1e-6) * 35.0)
            out.add(Candle(t, o, h, l, c, vol))
            prevClose = c
        }
        return out
    }
}

class ExchangeHttpException(val code: Int, message: String) : Exception(message)
