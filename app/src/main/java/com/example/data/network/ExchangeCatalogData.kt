package com.example.data.network

import com.example.model.ExchangeDescriptor
import com.example.model.ExchangeId
import com.example.model.FeedDefinition
import com.example.model.MarketCategory
import com.example.model.MarketInstrument
import com.example.model.ProductType
import java.util.Locale
import kotlin.math.abs

object ExchangeCatalogData {

    val exchanges: List<ExchangeDescriptor> = listOf(
        ExchangeDescriptor(
            exchange = ExchangeId.BINANCE,
            products = listOf(ProductType.SPOT, ProductType.PERPETUAL, ProductType.OPTIONS),
            summary = "Spot, USDⓈ-M perpetuals & European options (public REST)."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.BYBIT,
            products = listOf(ProductType.SPOT, ProductType.PERPETUAL, ProductType.OPTIONS),
            summary = "Bybit v5 public tickers & klines (spot, linear perpetuals, options)."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.BINGX,
            products = listOf(ProductType.SPOT, ProductType.PERPETUAL),
            summary = "BingX public spot & perpetual swap tickers and klines."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.BITGET,
            products = listOf(ProductType.SPOT, ProductType.PERPETUAL),
            summary = "Bitget v2 public spot & USDT-Futures perpetual tickers and klines."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.UPBIT,
            products = listOf(ProductType.SPOT),
            summary = "Upbit public KRW/BTC/USDT spot tickers and historical candles."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.OKX,
            products = listOf(ProductType.SPOT, ProductType.PERPETUAL),
            summary = "OKX v5 public tickers & candles (spot, swaps)."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.KUCOIN,
            products = listOf(ProductType.SPOT, ProductType.PERPETUAL),
            summary = "KuCoin public spot & futures perpetual tickers and historical klines."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.COINDCX,
            products = listOf(ProductType.SPOT, ProductType.PERPETUAL),
            summary = "CoinDCX public INR/USDT spot tickers and USDT-M futures."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.DELTA,
            products = listOf(ProductType.PERPETUAL, ProductType.OPTIONS, ProductType.SPOT),
            summary = "Delta Exchange India perpetuals, options & history candles."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.ZEBPAY,
            products = listOf(ProductType.SPOT, ProductType.PERPETUAL),
            summary = "ZebPay public INR/USDT spot tickers and futures perpetuals."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.COINSWITCH,
            products = listOf(ProductType.SPOT, ProductType.PERPETUAL),
            summary = "CoinSwitch India INR/USDT spot & perpetual futures crypto markets."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.WAZIRX,
            products = listOf(ProductType.SPOT),
            summary = "WazirX public 24h INR/USDT spot tickers & klines."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.MUDREX,
            products = listOf(ProductType.PERPETUAL),
            summary = "Mudrex perpetual futures public klines and live prices."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.COINBASE,
            products = listOf(ProductType.SPOT),
            summary = "Coinbase Exchange public product tickers & OHLCV candles."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.COINMARKETCAP,
            products = listOf(ProductType.SPOT, ProductType.DOMINANCE, ProductType.MARKET_CAP),
            summary = "CoinMarketCap global crypto listings, dominance & market-cap indices."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.CME,
            products = listOf(ProductType.FUTURES),
            summary = "CME Group Bitcoin (BTC1!) & Micro Bitcoin (MBT1!) futures via Yahoo Finance."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.YAHOO,
            products = listOf(ProductType.SPOT, ProductType.FUTURES),
            summary = "Global Commodities, Indices (NIFTY, S&P 500, NASDAQ), Forex & Stocks."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.FRANKFURTER,
            products = listOf(ProductType.SPOT),
            summary = "Frankfurter daily ECB forex reference rates."
        ),
        ExchangeDescriptor(
            exchange = ExchangeId.COINGECKO,
            products = listOf(ProductType.SPOT, ProductType.DOMINANCE, ProductType.MARKET_CAP),
            summary = "CoinGecko spot crypto market rankings, OHLC & .D dominance indices."
        )
    )

    val feedDefinitions: List<FeedDefinition> = listOf(
        FeedDefinition("binance:spot", ExchangeId.BINANCE, ProductType.SPOT, MarketCategory.CRYPTO, "Binance Spot", "data-api.binance.vision /api/v3/ticker/24hr", 20_000L),
        FeedDefinition("binance:perpetual", ExchangeId.BINANCE, ProductType.PERPETUAL, MarketCategory.CRYPTO, "Binance USDⓈ-M Perp", "fapi.binance.com /fapi/v1/ticker/24hr", 20_000L),
        FeedDefinition("binance:options", ExchangeId.BINANCE, ProductType.OPTIONS, MarketCategory.CRYPTO, "Binance Options", "eapi.binance.com /eapi/v1/ticker", 30_000L),

        FeedDefinition("bybit:spot", ExchangeId.BYBIT, ProductType.SPOT, MarketCategory.CRYPTO, "Bybit Spot", "api.bybit.com /v5/market/tickers?category=spot", 20_000L),
        FeedDefinition("bybit:perpetual", ExchangeId.BYBIT, ProductType.PERPETUAL, MarketCategory.CRYPTO, "Bybit Linear Perp", "api.bybit.com /v5/market/tickers?category=linear", 20_000L),
        FeedDefinition("bybit:options", ExchangeId.BYBIT, ProductType.OPTIONS, MarketCategory.CRYPTO, "Bybit Options", "api.bybit.com /v5/market/tickers?category=option", 30_000L),

        FeedDefinition("bingx:spot", ExchangeId.BINGX, ProductType.SPOT, MarketCategory.CRYPTO, "BingX Spot", "open-api.bingx.com /openApi/spot/v1/ticker/24hr", 25_000L),
        FeedDefinition("bingx:perpetual", ExchangeId.BINGX, ProductType.PERPETUAL, MarketCategory.CRYPTO, "BingX Perp Swap", "open-api.bingx.com /openApi/swap/v2/quote/ticker", 25_000L),

        FeedDefinition("bitget:spot", ExchangeId.BITGET, ProductType.SPOT, MarketCategory.CRYPTO, "Bitget Spot", "api.bitget.com /api/v2/spot/market/tickers", 20_000L),
        FeedDefinition("bitget:perpetual", ExchangeId.BITGET, ProductType.PERPETUAL, MarketCategory.CRYPTO, "Bitget USDT-M Perp", "api.bitget.com /api/v2/mix/market/tickers?productType=USDT-FUTURES", 20_000L),

        FeedDefinition("upbit:spot", ExchangeId.UPBIT, ProductType.SPOT, MarketCategory.CRYPTO, "Upbit Spot", "api.upbit.com /v1/ticker/all", 25_000L),

        FeedDefinition("kucoin:spot", ExchangeId.KUCOIN, ProductType.SPOT, MarketCategory.CRYPTO, "KuCoin Spot", "api.kucoin.com /api/v1/market/allTickers", 20_000L),
        FeedDefinition("kucoin:perpetual", ExchangeId.KUCOIN, ProductType.PERPETUAL, MarketCategory.CRYPTO, "KuCoin Futures Perp", "api-futures.kucoin.com /api/v1/contracts/active", 20_000L),

        FeedDefinition("coindcx:spot", ExchangeId.COINDCX, ProductType.SPOT, MarketCategory.CRYPTO, "CoinDCX Spot", "api.coindcx.com /exchange/ticker", 25_000L),
        FeedDefinition("coindcx:perpetual", ExchangeId.COINDCX, ProductType.PERPETUAL, MarketCategory.CRYPTO, "CoinDCX Futures Perp", "public.coindcx.com /market_data/v3/current_prices/futures/rt", 25_000L),

        FeedDefinition("delta:perpetual", ExchangeId.DELTA, ProductType.PERPETUAL, MarketCategory.CRYPTO, "Delta India Perp", "api.india.delta.exchange /v2/tickers?contract_types=perpetual_futures", 25_000L),
        FeedDefinition("delta:options", ExchangeId.DELTA, ProductType.OPTIONS, MarketCategory.CRYPTO, "Delta India Options", "api.india.delta.exchange /v2/tickers?contract_types=call_options,put_options", 30_000L),
        FeedDefinition("delta:spot", ExchangeId.DELTA, ProductType.SPOT, MarketCategory.CRYPTO, "Delta India Spot", "api.india.delta.exchange /v2/tickers?contract_types=spot", 30_000L),

        FeedDefinition("zebpay:spot", ExchangeId.ZEBPAY, ProductType.SPOT, MarketCategory.CRYPTO, "ZebPay Spot", "sapi.zebpay.com /api/v2/market/allTickers", 25_000L),
        FeedDefinition("zebpay:perpetual", ExchangeId.ZEBPAY, ProductType.PERPETUAL, MarketCategory.CRYPTO, "ZebPay Futures Perp", "futuresbe.zebpay.com /api/v1/market/markets", 30_000L),
        FeedDefinition("coinswitch:spot", ExchangeId.COINSWITCH, ProductType.SPOT, MarketCategory.CRYPTO, "CoinSwitch Spot", "coinswitch.co /trade/api/v2/24hr/all-pairs/ticker", 30_000L),
        FeedDefinition("coinswitch:perpetual", ExchangeId.COINSWITCH, ProductType.PERPETUAL, MarketCategory.CRYPTO, "CoinSwitch Futures Perp", "coinswitch.co /trade/api/v2/futures/all-pairs/ticker", 30_000L),
        FeedDefinition("wazirx:spot", ExchangeId.WAZIRX, ProductType.SPOT, MarketCategory.CRYPTO, "WazirX Spot", "api.wazirx.com /sapi/v1/tickers/24hr", 25_000L),
        FeedDefinition("mudrex:perpetual", ExchangeId.MUDREX, ProductType.PERPETUAL, MarketCategory.CRYPTO, "Mudrex Futures Perp", "trade.mudrex.com /fapi/v1/price/kline", 25_000L),

        FeedDefinition("okx:spot", ExchangeId.OKX, ProductType.SPOT, MarketCategory.CRYPTO, "OKX Spot", "www.okx.com /api/v5/market/tickers?instType=SPOT", 20_000L),
        FeedDefinition("okx:perpetual", ExchangeId.OKX, ProductType.PERPETUAL, MarketCategory.CRYPTO, "OKX Swap Perp", "www.okx.com /api/v5/market/tickers?instType=SWAP", 20_000L),
        FeedDefinition("coinbase:spot", ExchangeId.COINBASE, ProductType.SPOT, MarketCategory.CRYPTO, "Coinbase Spot", "api.exchange.coinbase.com /products", 45_000L),
        FeedDefinition("coinmarketcap:spot", ExchangeId.COINMARKETCAP, ProductType.SPOT, MarketCategory.CRYPTO, "CoinMarketCap Listings", "pro-api.coinmarketcap.com /public-api/v3/cryptocurrency/listings/latest", 60_000L),
        FeedDefinition("coingecko:spot", ExchangeId.COINGECKO, ProductType.SPOT, MarketCategory.CRYPTO, "CoinGecko Spot Markets", "api.coingecko.com /api/v3/coins/markets", 60_000L),
        FeedDefinition("coingecko:dominance", ExchangeId.COINGECKO, ProductType.DOMINANCE, MarketCategory.CRYPTO, "Crypto Dominance Indices", "api.coingecko.com /api/v3/global + CoinMarketCap", 120_000L),
        FeedDefinition("cmc:marketcap", ExchangeId.COINMARKETCAP, ProductType.MARKET_CAP, MarketCategory.CRYPTO, "Crypto Market-Cap Indices", "api.coinmarketcap.com /data-api/v3/global-metrics/quotes/latest", 120_000L),
        FeedDefinition("cme:futures", ExchangeId.CME, ProductType.FUTURES, MarketCategory.CRYPTO, "CME Bitcoin Futures", "query1.finance.yahoo.com /v8/finance/chart (BTC=F, MBT=F)", 60_000L),

        FeedDefinition("frankfurter:forex", ExchangeId.FRANKFURTER, ProductType.SPOT, MarketCategory.FOREX, "Frankfurter FX", "api.frankfurter.dev /v1/latest", 300_000L),
        FeedDefinition("yahoo:commodities", ExchangeId.YAHOO, ProductType.FUTURES, MarketCategory.COMMODITIES, "Commodities Futures", "query1.finance.yahoo.com /v8/finance/chart", 60_000L),
        FeedDefinition("yahoo:indices", ExchangeId.YAHOO, ProductType.SPOT, MarketCategory.INDICES, "Global Indices", "query1.finance.yahoo.com /v8/finance/chart", 60_000L),
        FeedDefinition("yahoo:stocks", ExchangeId.YAHOO, ProductType.SPOT, MarketCategory.STOCKS, "US & India Equities", "query1.finance.yahoo.com /v8/finance/chart", 60_000L)
    )

    private fun crypto(
        base: String,
        name: String,
        ref: Double,
        source: ExchangeId = ExchangeId.BINANCE,
        product: ProductType = ProductType.SPOT,
        quote: String = "USDT",
        nativeOverride: String? = null
    ): MarketInstrument {
        val feedId = "${source.id}:${product.id}"
        val native = nativeOverride ?: when (source) {
            ExchangeId.BINGX -> "$base-$quote"
            ExchangeId.ZEBPAY -> if (product == ProductType.PERPETUAL) "$base$quote" else "$base-$quote"
            ExchangeId.OKX -> if (product == ProductType.PERPETUAL) "$base-$quote-SWAP" else "$base-$quote"
            ExchangeId.KUCOIN -> if (product == ProductType.PERPETUAL) {
                val b = if (base == "BTC") "XBT" else base
                "$b${quote}M"
            } else "$base-$quote"
            ExchangeId.UPBIT -> "$quote-$base"
            ExchangeId.MUDREX -> "$base/$quote"
            ExchangeId.COINDCX -> if (product == ProductType.PERPETUAL) "B-${base}_$quote" else "$base$quote"
            else -> "$base$quote"
        }
        return MarketInstrument(
            key = "$feedId:$native",
            feedId = feedId,
            source = source,
            product = product,
            category = MarketCategory.CRYPTO,
            symbol = "$base/$quote",
            nativeSymbol = native,
            base = base,
            quote = quote,
            name = name,
            refPrice = ref,
            decimals = inferDecimals(ref)
        )
    }

    private fun option(
        source: ExchangeId,
        base: String,
        contract: String,
        name: String,
        ref: Double
    ): MarketInstrument {
        val feedId = "${source.id}:options"
        return MarketInstrument(
            key = "$feedId:$contract",
            feedId = feedId,
            source = source,
            product = ProductType.OPTIONS,
            category = MarketCategory.CRYPTO,
            symbol = contract,
            nativeSymbol = contract,
            base = base,
            quote = "USDT",
            name = name,
            refPrice = ref,
            decimals = inferDecimals(ref)
        )
    }

    private fun fx(base: String, quote: String, name: String, ref: Double, dec: Int = 4) = MarketInstrument(
        key = "frankfurter:forex:$base$quote",
        feedId = "frankfurter:forex",
        source = ExchangeId.FRANKFURTER,
        product = ProductType.SPOT,
        category = MarketCategory.FOREX,
        symbol = "$base/$quote",
        nativeSymbol = "$base$quote=X",
        base = base,
        quote = quote,
        name = name,
        refPrice = ref,
        decimals = dec
    )

    private fun comm(symbol: String, yahooTicker: String, name: String, ref: Double, dec: Int = 2) = MarketInstrument(
        key = "yahoo:commodities:$symbol",
        feedId = "yahoo:commodities",
        source = ExchangeId.YAHOO,
        product = ProductType.FUTURES,
        category = MarketCategory.COMMODITIES,
        symbol = symbol,
        nativeSymbol = yahooTicker,
        base = symbol,
        quote = "USD",
        name = name,
        refPrice = ref,
        decimals = dec
    )

    private fun indexInst(symbol: String, yahooTicker: String, name: String, quote: String, ref: Double, dec: Int = 2) = MarketInstrument(
        key = "yahoo:indices:$symbol",
        feedId = "yahoo:indices",
        source = ExchangeId.YAHOO,
        product = ProductType.SPOT,
        category = MarketCategory.INDICES,
        symbol = symbol,
        nativeSymbol = yahooTicker,
        base = symbol,
        quote = quote,
        name = name,
        refPrice = ref,
        decimals = dec
    )

    private fun dominanceInst(base: String, name: String) = MarketInstrument(
        key = "coingecko:dominance:$base.D",
        feedId = "coingecko:dominance",
        source = ExchangeId.COINGECKO,
        product = ProductType.DOMINANCE,
        category = MarketCategory.CRYPTO,
        symbol = "$base.D",
        nativeSymbol = "$base.D",
        base = base,
        quote = "%",
        name = name,
        price = null,
        refPrice = 0.0,
        decimals = 2
    )

    private fun marketCapInst(symbol: String, name: String) = MarketInstrument(
        key = "coinmarketcap:market_cap:$symbol",
        feedId = "cmc:marketcap",
        source = ExchangeId.COINMARKETCAP,
        product = ProductType.MARKET_CAP,
        category = MarketCategory.CRYPTO,
        symbol = symbol,
        nativeSymbol = symbol,
        base = symbol,
        quote = "USD",
        name = name,
        price = null,
        refPrice = 0.0,
        decimals = 0
    )

    private fun cmeFuturesInst(symbol: String, yahooTicker: String, name: String, expiry: String? = null) = MarketInstrument(
        key = "cme:futures:$symbol",
        feedId = "cme:futures",
        source = ExchangeId.CME,
        product = ProductType.FUTURES,
        category = MarketCategory.CRYPTO,
        symbol = symbol,
        nativeSymbol = yahooTicker,
        base = if (symbol.startsWith("MBT")) "MBT" else "BTC",
        quote = "USD",
        name = name,
        price = null,
        refPrice = 0.0,
        expiry = expiry,
        decimals = 2
    )

    private fun stockInst(symbol: String, yahooTicker: String, name: String, quote: String, ref: Double, dec: Int = 2) = MarketInstrument(
        key = "yahoo:stocks:$symbol",
        feedId = "yahoo:stocks",
        source = ExchangeId.YAHOO,
        product = ProductType.SPOT,
        category = MarketCategory.STOCKS,
        symbol = symbol,
        nativeSymbol = yahooTicker,
        base = symbol.substringBefore('.'),
        quote = quote,
        name = name,
        refPrice = ref,
        decimals = dec
    )

    val defaultInstruments: List<MarketInstrument> = listOf(
        // Binance Spot
        crypto("BTC", "Bitcoin", 96500.0),
        crypto("ETH", "Ethereum", 3450.0),
        crypto("SOL", "Solana", 210.0),
        crypto("BNB", "BNB", 660.0),
        crypto("XRP", "XRP", 2.25),
        crypto("DOGE", "Dogecoin", 0.38),
        crypto("ADA", "Cardano", 0.98),
        crypto("AVAX", "Avalanche", 42.0),
        crypto("LINK", "Chainlink", 24.5),
        crypto("DOT", "Polkadot", 7.8),
        crypto("TRX", "TRON", 0.26),
        crypto("LTC", "Litecoin", 112.0),
        crypto("TON", "Toncoin", 5.9),
        crypto("NEAR", "NEAR Protocol", 5.8),
        crypto("SUI", "Sui", 4.1),
        crypto("UNI", "Uniswap", 14.5),
        crypto("ARB", "Arbitrum", 0.95),

        // Binance Perpetual
        crypto("BTC", "Bitcoin Perpetual", 96520.0, ExchangeId.BINANCE, ProductType.PERPETUAL),
        crypto("ETH", "Ethereum Perpetual", 3452.0, ExchangeId.BINANCE, ProductType.PERPETUAL),
        crypto("SOL", "Solana Perpetual", 210.4, ExchangeId.BINANCE, ProductType.PERPETUAL),

        // Bybit Spot & Perpetual
        crypto("BTC", "Bitcoin Bybit Spot", 96500.0, ExchangeId.BYBIT, ProductType.SPOT),
        crypto("BTC", "Bitcoin Bybit Perp", 96530.0, ExchangeId.BYBIT, ProductType.PERPETUAL),
        crypto("ETH", "Ethereum Bybit Perp", 3451.0, ExchangeId.BYBIT, ProductType.PERPETUAL),

        // BingX Spot & Perpetual
        crypto("BTC", "Bitcoin BingX Spot", 96490.0, ExchangeId.BINGX, ProductType.SPOT),
        crypto("ETH", "Ethereum BingX Spot", 3448.0, ExchangeId.BINGX, ProductType.SPOT),
        crypto("BTC", "Bitcoin BingX Perp", 96515.0, ExchangeId.BINGX, ProductType.PERPETUAL),
        crypto("ETH", "Ethereum BingX Perp", 3450.0, ExchangeId.BINGX, ProductType.PERPETUAL),
        crypto("SOL", "Solana BingX Perp", 210.2, ExchangeId.BINGX, ProductType.PERPETUAL),

        // Bitget Spot & Perpetual
        crypto("BTC", "Bitcoin Bitget Spot", 96500.0, ExchangeId.BITGET, ProductType.SPOT),
        crypto("ETH", "Ethereum Bitget Spot", 3450.0, ExchangeId.BITGET, ProductType.SPOT),
        crypto("BTC", "Bitcoin Bitget Perp", 96520.0, ExchangeId.BITGET, ProductType.PERPETUAL),
        crypto("ETH", "Ethereum Bitget Perp", 3452.0, ExchangeId.BITGET, ProductType.PERPETUAL),
        crypto("SOL", "Solana Bitget Perp", 210.4, ExchangeId.BITGET, ProductType.PERPETUAL),

        // Upbit Spot
        crypto("BTC", "Bitcoin Upbit KRW", 136500000.0, ExchangeId.UPBIT, ProductType.SPOT, "KRW"),
        crypto("ETH", "Ethereum Upbit KRW", 4880000.0, ExchangeId.UPBIT, ProductType.SPOT, "KRW"),
        crypto("BTC", "Bitcoin Upbit USDT", 96500.0, ExchangeId.UPBIT, ProductType.SPOT, "USDT"),

        // OKX Spot & Perpetual
        crypto("BTC", "Bitcoin OKX Spot", 96500.0, ExchangeId.OKX, ProductType.SPOT),
        crypto("BTC", "Bitcoin OKX Perp", 96520.0, ExchangeId.OKX, ProductType.PERPETUAL),
        crypto("ETH", "Ethereum OKX Perp", 3451.0, ExchangeId.OKX, ProductType.PERPETUAL),

        // KuCoin Spot & Perpetual
        crypto("BTC", "Bitcoin KuCoin Spot", 96500.0, ExchangeId.KUCOIN, ProductType.SPOT),
        crypto("ETH", "Ethereum KuCoin Spot", 3450.0, ExchangeId.KUCOIN, ProductType.SPOT),
        crypto("BTC", "Bitcoin KuCoin Perp", 96525.0, ExchangeId.KUCOIN, ProductType.PERPETUAL, "USDT", "XBTUSDTM"),
        crypto("ETH", "Ethereum KuCoin Perp", 3452.0, ExchangeId.KUCOIN, ProductType.PERPETUAL, "USDT", "ETHUSDTM"),

        // CoinDCX Spot & Perpetual
        crypto("BTC", "Bitcoin CoinDCX INR", 8185000.0, ExchangeId.COINDCX, ProductType.SPOT, "INR"),
        crypto("ETH", "Ethereum CoinDCX INR", 292500.0, ExchangeId.COINDCX, ProductType.SPOT, "INR"),
        crypto("BTC", "Bitcoin CoinDCX Perp", 96510.0, ExchangeId.COINDCX, ProductType.PERPETUAL),
        crypto("ETH", "Ethereum CoinDCX Perp", 3450.0, ExchangeId.COINDCX, ProductType.PERPETUAL),

        // Delta India Spot, Perpetual & Options
        crypto("BTC", "Bitcoin Delta India Perp", 96525.0, ExchangeId.DELTA, ProductType.PERPETUAL, "USD", "BTCUSD"),
        crypto("ETH", "Ethereum Delta India Perp", 3451.0, ExchangeId.DELTA, ProductType.PERPETUAL, "USD", "ETHUSD"),
        crypto("SOL", "Solana Delta India Perp", 210.3, ExchangeId.DELTA, ProductType.PERPETUAL, "USD", "SOLUSD"),
        crypto("BTC", "Bitcoin Delta India Spot", 96500.0, ExchangeId.DELTA, ProductType.SPOT, "USDT", "BTCUSDT"),

        // ZebPay Spot & Perpetual
        crypto("BTC", "Bitcoin ZebPay INR", 8190000.0, ExchangeId.ZEBPAY, ProductType.SPOT, "INR"),
        crypto("ETH", "Ethereum ZebPay INR", 293000.0, ExchangeId.ZEBPAY, ProductType.SPOT, "INR"),
        crypto("BTC", "Bitcoin ZebPay USDT", 96480.0, ExchangeId.ZEBPAY, ProductType.SPOT, "USDT"),
        crypto("BTC", "Bitcoin ZebPay Perp", 8195000.0, ExchangeId.ZEBPAY, ProductType.PERPETUAL, "INR", "BTCINR"),
        crypto("ETH", "Ethereum ZebPay Perp", 293500.0, ExchangeId.ZEBPAY, ProductType.PERPETUAL, "INR", "ETHINR"),

        // CoinSwitch Spot & Perpetual
        crypto("BTC", "Bitcoin CoinSwitch INR", 8182000.0, ExchangeId.COINSWITCH, ProductType.SPOT, "INR"),
        crypto("ETH", "Ethereum CoinSwitch INR", 292100.0, ExchangeId.COINSWITCH, ProductType.SPOT, "INR"),
        crypto("SOL", "Solana CoinSwitch INR", 17850.0, ExchangeId.COINSWITCH, ProductType.SPOT, "INR"),
        crypto("BTC", "Bitcoin CoinSwitch USDT", 96500.0, ExchangeId.COINSWITCH, ProductType.SPOT, "USDT"),
        crypto("ETH", "Ethereum CoinSwitch USDT", 3449.0, ExchangeId.COINSWITCH, ProductType.SPOT, "USDT"),
        crypto("BTC", "Bitcoin CoinSwitch Perp", 96520.0, ExchangeId.COINSWITCH, ProductType.PERPETUAL, "USDT", "BTCUSDT"),

        // WazirX Spot
        crypto("BTC", "Bitcoin WazirX INR", 8180000.0, ExchangeId.WAZIRX, ProductType.SPOT, "INR"),
        crypto("ETH", "Ethereum WazirX INR", 291800.0, ExchangeId.WAZIRX, ProductType.SPOT, "INR"),
        crypto("BTC", "Bitcoin WazirX USDT", 96490.0, ExchangeId.WAZIRX, ProductType.SPOT, "USDT"),

        // Mudrex Perpetual
        crypto("BTC", "Bitcoin Mudrex Perp", 96510.0, ExchangeId.MUDREX, ProductType.PERPETUAL),
        crypto("ETH", "Ethereum Mudrex Perp", 3451.0, ExchangeId.MUDREX, ProductType.PERPETUAL),
        crypto("SOL", "Solana Mudrex Perp", 210.2, ExchangeId.MUDREX, ProductType.PERPETUAL),

        // CoinMarketCap Spot
        crypto("BTC", "Bitcoin (CoinMarketCap)", 96500.0, ExchangeId.COINMARKETCAP, ProductType.SPOT, "USD", "1"),
        crypto("ETH", "Ethereum (CoinMarketCap)", 3450.0, ExchangeId.COINMARKETCAP, ProductType.SPOT, "USD", "1027"),
        crypto("SOL", "Solana (CoinMarketCap)", 210.0, ExchangeId.COINMARKETCAP, ProductType.SPOT, "USD", "5426"),

        // CoinGecko Spot
        crypto("BTC", "Bitcoin (CoinGecko)", 96500.0, ExchangeId.COINGECKO, ProductType.SPOT, "USD", "bitcoin"),
        crypto("ETH", "Ethereum (CoinGecko)", 3450.0, ExchangeId.COINGECKO, ProductType.SPOT, "USD", "ethereum"),
        crypto("SOL", "Solana (CoinGecko)", 210.0, ExchangeId.COINGECKO, ProductType.SPOT, "USD", "solana"),

        // Seeded Crypto Options (Binance, Bybit, Delta India — live feeds overwrite/expand)
        option(ExchangeId.BINANCE, "BTC", "BTC-100000-C", "BTC Call Option 100k", 2450.0),
        option(ExchangeId.BINANCE, "BTC", "BTC-90000-P", "BTC Put Option 90k", 1620.0),
        option(ExchangeId.BYBIT, "BTC", "BTC-98000-C", "Bybit BTC Call 98k", 2890.0),
        option(ExchangeId.BYBIT, "ETH", "ETH-3600-C", "Bybit ETH Call 3600", 142.5),
        option(ExchangeId.DELTA, "BTC", "C-BTC-98000", "Delta India BTC Call 98k", 2120.0),
        option(ExchangeId.DELTA, "BTC", "P-BTC-94000", "Delta India BTC Put 94k", 1480.0),
        option(ExchangeId.DELTA, "ETH", "C-ETH-3500", "Delta India ETH Call 3500", 165.0),

        // Crypto Dominance Indices (no placeholder prices — live feeds populate dynamically)
        dominanceInst("BTC", "Bitcoin Market Cap Dominance"),
        dominanceInst("ETH", "Ethereum Market Cap Dominance"),
        dominanceInst("USDT", "Tether Market Cap Dominance"),
        dominanceInst("USDC", "USDC Market Cap Dominance"),
        dominanceInst("OTHERS", "Other Cryptocurrencies Dominance (Excl. Top 10)"),

        // Crypto Market-Cap Indices (no placeholder prices — live feeds populate)
        marketCapInst("TOTAL", "Total Crypto Market Cap"),
        marketCapInst("TOTAL2", "Crypto Market Cap Excl. BTC"),
        marketCapInst("TOTAL3", "Crypto Market Cap Excl. BTC & ETH"),
        marketCapInst("OTHERS", "Other Crypto Market Cap (Excl. Top 10)"),

        // Bitcoin CME Futures (continuous front-month; dated expirations discovered dynamically from Yahoo Finance)
        cmeFuturesInst("BTC1!", "BTC=F", "CME Bitcoin Futures (Continuous Front-Month)"),
        cmeFuturesInst("MBT1!", "MBT=F", "CME Micro Bitcoin Futures (Continuous Front-Month)"),

        // Forex
        fx("EUR", "USD", "Euro / US Dollar", 1.055),
        fx("GBP", "USD", "British Pound / US Dollar", 1.275),
        fx("USD", "JPY", "US Dollar / Japanese Yen", 151.4, 3),
        fx("USD", "INR", "US Dollar / Indian Rupee", 84.7, 4),
        fx("AUD", "USD", "Australian Dollar / US Dollar", 0.642),
        fx("USD", "CAD", "US Dollar / Canadian Dollar", 1.412),
        fx("USD", "CHF", "US Dollar / Swiss Franc", 0.884),
        fx("NZD", "USD", "New Zealand Dollar / US Dollar", 0.586),
        fx("EUR", "GBP", "Euro / British Pound", 0.828),
        fx("EUR", "JPY", "Euro / Japanese Yen", 159.7, 3),
        fx("GBP", "JPY", "British Pound / Japanese Yen", 193.0, 3),

        // Commodities
        comm("XAUUSD", "GC=F", "Gold Futures / Spot", 2680.0, 2),
        comm("XAGUSD", "SI=F", "Silver Futures / Spot", 31.4, 3),
        comm("WTI", "CL=F", "Crude Oil (WTI)", 69.8, 2),
        comm("BRENT", "BZ=F", "Brent Crude Oil", 73.4, 2),
        comm("NATGAS", "NG=F", "Natural Gas", 3.18, 3),
        comm("COPPER", "HG=F", "High Grade Copper", 4.19, 3),
        comm("PLATINUM", "PL=F", "Platinum Futures", 948.0, 2),

        // Global Indices
        indexInst("SPX", "^GSPC", "S&P 500 Index", "USD", 6050.0),
        indexInst("NDX", "^NDX", "NASDAQ 100 Index", "USD", 21450.0),
        indexInst("DJI", "^DJI", "Dow Jones Industrial 30", "USD", 44200.0),
        indexInst("NIFTY50", "^NSEI", "NSE NIFTY 50 India", "INR", 24650.0),
        indexInst("SENSEX", "^BSESN", "BSE SENSEX India", "INR", 81500.0),
        indexInst("BANKNIFTY", "^NSEBANK", "NSE NIFTY Bank", "INR", 53200.0),
        indexInst("DAX", "^GDAXI", "DAX 40 Germany", "EUR", 20350.0),
        indexInst("FTSE100", "^FTSE", "FTSE 100 UK", "GBP", 8310.0),
        indexInst("NIKKEI", "^N225", "Nikkei 225 Japan", "JPY", 39300.0),
        indexInst("DXY", "DX-Y.NYB", "US Dollar Index", "USD", 106.4),
        indexInst("VIX", "^VIX", "CBOE Volatility Index", "USD", 13.8),

        // Stocks (US & India)
        stockInst("AAPL", "AAPL", "Apple Inc.", "USD", 246.0),
        stockInst("NVDA", "NVDA", "NVIDIA Corp.", "USD", 139.0),
        stockInst("MSFT", "MSFT", "Microsoft Corp.", "USD", 446.0),
        stockInst("TSLA", "TSLA", "Tesla Inc.", "USD", 402.0),
        stockInst("AMZN", "AMZN", "Amazon.com Inc.", "USD", 225.0),
        stockInst("GOOGL", "GOOGL", "Alphabet Inc.", "USD", 186.0),
        stockInst("META", "META", "Meta Platforms", "USD", 620.0),
        stockInst("COIN", "COIN", "Coinbase Global", "USD", 312.0),
        stockInst("MSTR", "MSTR", "Strategy (MicroStrategy)", "USD", 385.0),
        stockInst("RELIANCE", "RELIANCE.NS", "Reliance Industries (NSE)", "INR", 1295.0),
        stockInst("TCS", "TCS.NS", "Tata Consultancy Services (NSE)", "INR", 4420.0),
        stockInst("HDFCBANK", "HDFCBANK.NS", "HDFC Bank (NSE)", "INR", 1855.0),
        stockInst("INFY", "INFY.NS", "Infosys Ltd (NSE)", "INR", 1965.0),
        stockInst("TATAMOTORS", "TATAMOTORS.NS", "Tata Motors (NSE)", "INR", 805.0)
    )

    val defaultWatchlistKeys: List<String> = listOf(
        "binance:spot:BTCUSDT",
        "binance:spot:ETHUSDT",
        "binance:spot:SOLUSDT",
        "yahoo:commodities:XAUUSD",
        "yahoo:indices:NIFTY50",
        "yahoo:indices:SPX",
        "frankfurter:forex:EURUSD",
        "yahoo:stocks:NVDA"
    )

    fun inferDecimals(price: Double?): Int {
        if (price == null || !price.isFinite()) return 2
        val a = abs(price)
        return when {
            a >= 100.0 -> 2
            a >= 1.0 -> 4
            a >= 0.01 -> 5
            a >= 0.0005 -> 6
            else -> 8
        }
    }

    fun formatPrice(price: Double?, decimals: Int? = null): String {
        if (price == null || !price.isFinite()) return "—"
        val d = (decimals ?: inferDecimals(price)).coerceIn(0, 8)
        return String.format(Locale.US, "%,.${d}f", price)
    }

    fun formatPriceWithSuffix(price: Double?, decimals: Int? = null, suffix: String = ""): String {
        val base = formatPrice(price, decimals)
        return if (base == "—" || suffix.isEmpty()) base else "$base$suffix"
    }

    fun formatPercent(pct: Double?): String {
        if (pct == null || !pct.isFinite()) return "—"
        val sign = if (pct >= 0) "+" else ""
        return String.format(Locale.US, "%s%.2f%%", sign, pct)
    }

    fun formatCompactUsd(value: Double?): String {
        if (value == null || !value.isFinite() || value <= 0.0) return "—"
        return when {
            value >= 1_000_000_000_000.0 -> String.format(Locale.US, "$%.2fT", value / 1_000_000_000_000.0)
            value >= 1_000_000_000.0 -> String.format(Locale.US, "$%.2fB", value / 1_000_000_000.0)
            value >= 1_000_000.0 -> String.format(Locale.US, "$%.2fM", value / 1_000_000.0)
            value >= 1_000.0 -> String.format(Locale.US, "$%.1fK", value / 1_000.0)
            else -> String.format(Locale.US, "$%.2f", value)
        }
    }

    fun formatInstrumentValue(price: Double?, product: ProductType, decimals: Int? = null): String = when (product) {
        ProductType.DOMINANCE -> if (price == null || !price.isFinite() || price <= 0.0) "—" else formatPriceWithSuffix(price, 2, "%")
        ProductType.MARKET_CAP -> formatCompactUsd(price)
        else -> formatPrice(price, decimals)
    }

    fun formatCompactVolume(vol: Double?): String {
        if (vol == null || !vol.isFinite() || vol <= 0) return "—"
        return when {
            vol >= 1_000_000_000 -> String.format(Locale.US, "%.2fB", vol / 1_000_000_000)
            vol >= 1_000_000 -> String.format(Locale.US, "%.2fM", vol / 1_000_000)
            vol >= 1_000 -> String.format(Locale.US, "%.1fK", vol / 1_000)
            else -> String.format(Locale.US, "%.2f", vol)
        }
    }

    /** Multi-exchange search matching YouChart rules: .P, .D, TOTAL/TOTAL2/TOTAL3/OTHERS, CME futures, asset names, pairs, products, exchanges. */
    fun matchesQuery(inst: MarketInstrument, rawQuery: String): Boolean {
        val q = rawQuery.trim()
        if (q.isEmpty()) return true
        val normQuery = q.lowercase(Locale.US)
            .replace("coinmarket cap", "coinmarketcap")
            .replace("coin market cap", "coinmarketcap")
            .replace("coin gecko", "coingecko")
            .replace("market cap", "marketcap")
        val tokens = normQuery.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val normSymbol = inst.symbol.lowercase(Locale.US).replace("/", "")
        val normNative = inst.nativeSymbol.lowercase(Locale.US)
        val normName = inst.name.lowercase(Locale.US)
        val normSource = inst.source.label.lowercase(Locale.US)
        val normSourceId = inst.source.id.lowercase(Locale.US)

        return tokens.all { rawTok ->
            val tok = when (rawTok) {
                "coinswith" -> "coinswitch"
                "cmc" -> "coinmarketcap"
                "cg" -> "coingecko"
                "mcap" -> "marketcap"
                else -> rawTok
            }
            when {
                tok == ".p" || tok == "perp" || tok == "perpetual" ->
                    inst.product == ProductType.PERPETUAL
                tok == ".d" || tok == "dominance" || tok == "dom" ->
                    inst.product == ProductType.DOMINANCE
                tok == "marketcap" || tok == "cap" ->
                    inst.product == ProductType.MARKET_CAP
                tok == "cme" ->
                    inst.source == ExchangeId.CME || normName.contains("cme")
                tok.endsWith(".p") -> {
                    val sym = tok.removeSuffix(".p").replace("/", "")
                    inst.product == ProductType.PERPETUAL && (normSymbol.contains(sym) || normNative.contains(sym))
                }
                tok.endsWith(".d") -> {
                    val sym = tok.removeSuffix(".d")
                    inst.product == ProductType.DOMINANCE && (normSymbol.contains(sym) || inst.base.lowercase(Locale.US).contains(sym))
                }
                tok == "spot" -> inst.product == ProductType.SPOT
                tok == "futures" || tok == "fut" -> inst.product == ProductType.FUTURES
                tok == "options" || tok == "option" || tok == "opt" -> inst.product == ProductType.OPTIONS
                else -> {
                    val clean = tok.replace("/", "")
                    normSymbol.contains(clean) ||
                        normNative.contains(clean) ||
                        normName.contains(tok) ||
                        normSource.contains(tok) ||
                        normSourceId.contains(tok)
                }
            }
        }
    }
}
