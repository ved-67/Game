# Quotexx

Quotexx is an independent Android practice-trading simulator. It uses live public cryptocurrency prices and historical candles from Binance public market-data endpoints. Orders and the account balance are virtual only; the app does not connect to deposits, withdrawals, payment services, or a brokerage.

## Build

Open this directory as an Android Gradle project, or use the repository's GitHub Actions workflow to build a debug APK.

- Android Gradle Plugin: 8.7.3
- Kotlin: 2.0.21
- JDK: 17
- Minimum Android: 8.0 (API 26)
- Market data: Binance public REST API (BTC, ETH, SOL, BNB, XRP pairs against USDT)

## Notes

- Live data requires an internet connection and availability of the public market-data endpoint.
- If the feed is unavailable, the app shows a reconnecting state rather than fabricating live prices.
- The current version samples the live ticker into the latest candle and loads recent one-minute candles on startup/asset change.
- FX, indices, and simulated OTC instruments are not yet included.
