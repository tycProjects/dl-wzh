# TradePilot AI (2026) — Android paper-trading simulator

Package `com.tradepilot.ai` · Kotlin · XML + Material 3 · SQLite · OkHttp WebSocket · FastAPI + DeepSeek

**Paper trading only.** All balances, orders and positions are virtual. No exchange account, no trading key, no real order code exists in this project.

## Build the APK
1. Android Studio (Koala or newer, JDK 17). `File > Open` the `TradePilotAI` folder, let Gradle sync
   (if no wrapper jar is present, Android Studio uses its bundled Gradle; or run `gradle wrapper` once).
2. `Build > Build APK(s)` -> `app/build/outputs/apk/debug/app-debug.apk` (installable on any Android 8.0+ device).
   For a release APK, create a signing key via `Build > Generate Signed Bundle / APK`.

## Run the AI backend (DeepSeek key stays on the server)
```
cd backend
cp .env.example .env        # put DEEPSEEK_API_KEY=... in .env
pip install -r requirements.txt
uvicorn main:app --host 0.0.0.0 --port 8000
```
In the app: Settings > API configuration. Emulator: `http://10.0.2.2:8000`. Real phone: `http://<your-PC-LAN-IP>:8000`
(debug builds allow http; for release deploy behind https and enter the https URL). Press *Test connection*.

## Architecture
| Piece | File |
|---|---|
| Live prices (WebSocket + REST fallback), candles | `Market.kt` (Binance public market-data endpoints, no key) |
| RSI / MACD / EMA, signals, explanations, 3 strategies | `Indicators.kt` |
| Virtual account, orders, SL/TP, limits | `Paper.kt`, `Db.kt` (SQLite) |
| Auto bot (start/pause/stop/emergency), always-on SL/TP watcher | `TradingBot.kt` |
| AI assistant client + market-snapshot context | `AiClient.kt` -> `backend/main.py` -> DeepSeek |
| Screens | `HomeFragment`, `MarketsFragment`, `BotFragment`, `HistoryFragment`, `SettingsFragment` |

## Notes
- The bot runs while the app process is alive (no foreground service); stop-loss/take-profit are checked every 3 s, new signals every 30 s.
- Spanish covers the main UI; missing strings fall back to English.
- Market data hosts (`*.binance.vision`) may be blocked in some networks/regions.
