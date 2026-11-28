# SHADOW TRADER AI — Android starter project

A Kotlin + Jetpack Compose market-intelligence app foundation.

## Implemented
- Compose dark dashboard and navigation
- Real public Binance 24-hour ticker and 1-hour OHLCV candle retrieval
- Explicit LIVE / DISCONNECTED state
- RSI(14), SMA(20), SMA(50), MACD(12,26), close-price dispersion
- Gemini REST integration using a user-entered API key
- Gemini key kept in memory only for the current app process/session
- No trade execution and no fabricated quote fallback

## Not yet implemented
- Forex, equities, indices and commodities provider adapters
- Persistent Room history and WorkManager refresh scheduling
- Full candlestick chart visualization
- Backend proxy
- Encrypted local credential storage

These are deliberately not represented as complete features.

## Requirements
- Android Studio compatible Gradle project
- JDK 17
- Android SDK platform 36
- Gradle 8.13 compatible wrapper
- Internet access for dependency resolution

## Build
From the project root, with a compatible Gradle installation:
```bash
gradle :app:assembleDebug
```
APK output:
`app/build/outputs/apk/debug/app-debug.apk`

If using Termux, Android SDK / build-tools and JDK setup can be complicated. A Gradle command alone does not install the Android SDK.

## Market data
The included adapter uses Binance public REST endpoints:
- `https://api.binance.com/api/v3/ticker/24hr`
- `https://api.binance.com/api/v3/klines`

Availability and regional access may vary. Binance public data may be delayed, rate-limited, unavailable, or restricted. The app reports an error rather than inventing data.

## Gemini
The app calls:
`https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent`

Enter an API key and a model ID enabled for your Google AI Studio / Gemini API project. Model names and quotas can change. For production, use a backend proxy; a mobile APK cannot reliably protect a provider secret.

## Safety
This is educational market information, not personalized financial advice. It does not place orders or guarantee outcomes. Verify all provider data and terms before relying on it.
