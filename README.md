# YouChart (Android)

Native Android rewrite of **YouChart** (`vis112/Yiuchart`) built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, and **OkHttp**.

## Features

- **Multi-Exchange Watchlist**: Manage multiple custom watchlists (create, rename, delete, switch active, undo deletion), filter by category (`All`, `Crypto`, `Perps`, `Dominance`, `Forex`, `Commodities`), search across exchanges, sort, and expand live metrics.
- **Instrument Picker**: Multi-exchange search supporting Spot, Perpetual (`.P`), Dominance (`.D`), Forex, and Commodities feeds.
- **Interactive Chart Workspace**:
  - Custom Compose `Canvas` charting supporting Candlesticks, Hollow Candles, OHLC Bars, Line, and Area styles plus Volume histogram.
  - 10 timeframes (`1m` to `1W`), pinch-to-zoom, pan, and Split 2-Pane layout.
  - 15 technical indicators (SMA, EMA, WMA, Bollinger Bands, VWAP, Donchian, RSI, MACD, Stochastic, ATR, CCI, OBV, Williams %R, CVD, Rolling Z-Score).
  - 14 drawing tools (Crosshair, Eraser, Trendline, Ray, Extended Line, H-Line, V-Line, H-Ray, Parallel Channel, Fib Retracement, Rectangle, Circle, Triangle, Measure).
  - Bar Replay mode with timeline slider, Play/Pause, Step +1, and 1x–10x speed controls.
  - Double-tap touch crosshair with quick `+` price alert creation.
  - Interactive Price Alerts (create, edit, toggle, delete, drag-move on chart, alert history, and live trigger notifications).
- **AI & Signals**: On-device technical scanner (EMA 20/50, RSI 14, MACD histogram, ATR %, 20-bar breakout) with Overview and Signals views.
- **Menu & Diagnostics**: Brand overview, Home explore screen, live per-exchange feed diagnostics, and data source disclaimers.

## Data Sources

Live public REST market feeds via OkHttp (`Binance`, `Bybit`, `OKX`, `Delta India`, `Coinbase`, `CoinDCX`, `WazirX`, `ZebPay`, `Frankfurter`, and `CoinGecko`), with a deterministic offline candle fallback explicitly labeled as `Simulated feed` when a feed is unreachable.

*Disclaimer: For informational and educational charting use only; not financial advice.*
