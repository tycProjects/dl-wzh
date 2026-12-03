# Tonex (TONORA) — Android, Kotlin + Jetpack Compose + Gradle

Open the folder in Android Studio (Koala+), let Gradle sync, run on a device/emulator with Android 11+ (minSdk 30).
If `gradlew` is missing run `gradle wrapper --gradle-version 8.9` once.

## What is real
- Balances, jettons, transactions, NFTs: TON Center v2/v3 (configure `AppConfig.TONCENTER_API_KEY` in `AppConfig.kt` to avoid the 1 req/s limit).
- Indicative USD prices: CoinGecko public API.
- Send: `ton://transfer` deep link (TON & USDT jetton) – the user's wallet app signs. Receive: QR of the same link.
- Every financial action requires BiometricPrompt (biometrics or screen lock).
- Only public addresses and preferences are stored (DataStore). No keys, seeds, CVV, PIN, card numbers.

## Integration points
- `TonConnectClient` (data/Data.kt) – plug the official TON Connect SDK + manifest URL via `AppConfig.TONCONNECT_MANIFEST_URL`.
- `CardProvider` – set `AppConfig.CARD_LINK_URL` to an official provider's OAuth endpoint; callback `tonex://card?state=…` marks PENDING. CONNECTED must only be set after server-side verification by the provider. Top-up/withdraw/history require the provider's official API.
- `Config.GIFT_COLLECTIONS` – official Telegram Gifts collection addresses.
- Verify the jetton/NFT JSON parsing against live TON Center v3 responses.

## v1.1
- Dependencies pinned explicitly (no BOM) – Compose 1.7.2, Material3 1.3.0.
- Passcode (6 digits): PBKDF2-SHA256 hash + salt only, timed lockout after 5 wrong attempts, optional biometrics, used for app lock and to confirm every operation.
- Material You Expressive: dynamic color, morphing buttons, cookie shapes, wavy progress, grouped settings, floating toolbar, condensed numerals.
