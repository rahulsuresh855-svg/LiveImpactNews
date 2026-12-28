# Live Impact News

**Live Impact News** is a lightweight, real-time Android news and market-watch application built with Kotlin and Jetpack Compose. It fetches live RSS/Atom feeds on time, classifies every story into **High Impact**, **Mid Impact**, or **Low Impact**, summarizes articles into 60-word briefs, and displays live prices for Bitcoin, Gold (`XAU/USD`), Silver (`XAG/USD`), major indices, and top stocks.

---

## Features

- **Live On-Time News & Blinking Green Indicator**: Parallel RSS/Atom fetching (BBC World, BBC Business, CNBC Markets, NPR News, Al Jazeera, Tech/HN) with configurable auto-refresh (`30s`, `60s`, `5m`, or `Manual`) and a tappable blinking green status light.
- **High / Mid / Low Impact Classification**: Deterministic keyword, source-authority, category, de-escalation, and recency scoring (`0–100`) with color-coded badges, 3-bar volatility indicators, and transparent impact reasons.
- **Market Watch**: Live ticker strip and expandable Market Watch sheet tracking **Bitcoin (`BTC`)**, **Gold (`XAU/USD`)**, **Silver (`XAG/USD`)**, **S&P 500**, **NASDAQ**, **NIFTY 50**, **NVDA**, **AAPL**, **MSFT**, and **TSLA**, with tap-to-filter related news.
- **60-Word Briefs & Text-to-Speech Briefings**: Inshorts-style summaries, single-article **Listen**, and a **High Impact Audio Briefing** queue with a mini-player bar (Previous / Next / Stop).
- **Offline Cache, Bookmarks & Custom Feeds**: Local persistence for offline reading and saved stories, source health monitoring, custom `https://` RSS/Atom feed management, AMOLED Dark & Light themes, and WorkManager 15-minute background sync with High Impact notifications.

---

## Screenshots

| Live Feed & Market Watch | Settings & Source Health |
|---|---|
| ![Live Feed & Market Watch](screenshots/live-feed.jpg) | ![Settings & Live Sources](screenshots/settings-sources.jpg) |

---

## Installation Instructions

### Option 1: Build & Sign from Source (Recommended for Release)
1. Clone this repository and open it in Android Studio (or build via Gradle 8.8+ with JDK 17/21 and Android SDK 35).
2. Build the R8-minified release APK:
   ```bash
   ./gradlew assembleRelease
   ```
3. Sign `app/build/outputs/apk/release/app-release-unsigned.apk` with your own release keystore before installing:
   ```bash
   apksigner sign --ks <your-keystore.jks> --out app-release-signed.apk app/build/outputs/apk/release/app-release-unsigned.apk
   apksigner verify --verbose app-release-signed.apk
   adb install app-release-signed.apk
   ```

### Option 2: Debug APK (Testing Only)
- If you want to test immediately without signing a release build, download `app-debug.apk` from the GitHub Release assets or `releases/app-debug.apk` and enable **Install from unknown sources** on your Android device.

---

## Android Requirements

- **Minimum SDK:** Android 8.0 (API 26)
- **Target / Compile SDK:** Android 15 (API 35)
- **Package Name:** `com.liveimpact.news`
- **Version:** `1.2.1` (`versionCode = 5`)

---

## Permissions Explanation

| Permission | Purpose |
|---|---|
| `android.permission.INTERNET` | Fetch live RSS/Atom news feeds and Market Watch quotes over HTTPS. |
| `android.permission.ACCESS_NETWORK_STATE` | Allow `WorkManager` to schedule background sync only when network connectivity is available. |
| `android.permission.POST_NOTIFICATIONS` | Display optional High Impact breaking news alerts on Android 13+. |

*(WorkManager also merges `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, and `FOREGROUND_SERVICE` for reliable scheduled background syncs.)*

---

## Known Limitations

- **Unsigned Release Build**: The repository does not include a private signing keystore; `assembleRelease` outputs `app-release-unsigned.apk`, which must be signed locally before distribution.
- **No On-Device Automated UI Tests Yet**: All 14 unit tests, Android Lint, and R8 release builds pass on the host, but physical-device/emulator runtime verification (TTS, WorkManager, notification deep-linking) has not yet been executed.
- **Third-Party Feed Availability**: Live news and Market Watch rely on public RSS/Atom feeds and Yahoo Finance's chart endpoint, which may occasionally rate-limit or change structure.
