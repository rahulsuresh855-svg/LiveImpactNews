# Live Impact News

**Live Impact News** (`com.liveimpact.news`, `v1.4.0`) is a lightweight, real-time Android news and market-watch application built with Kotlin and Jetpack Compose. It fetches live RSS/Atom feeds on time, classifies every story into **High Impact**, **Mid Impact**, or **Low Impact** (in both English and Malayalam), displays live Market Watch prices, provides a Clean Reader Mode with an in-app Ad & Tracker Blocker, and supports optional background live monitoring on Android 15.

---

## Features

- **Live On-Time News & Blinking Green Indicator**: Parallel HTTPS RSS/Atom fetching (BBC World, BBC Business, CNBC Markets, NPR News, Al Jazeera, Tech/HN) plus **Malayalam Kerala News** (Mathrubhumi, Asianet News, News18 Malayalam, Reporter Live, Janmabhumi) with configurable auto-refresh (`30s`, `60s (Rec)`, `5m`, or `Manual`).
- **Calibrated High / Mid / Low Impact Classification**: Age-independent, synonym-capped, idiom-guarded English & Malayalam scoring (`5–100`) with context-aware severe-event floors, cross-publisher event deduplication, and timestamp-validated freshness ranking.
- **Clean Reader Mode & Hardened WebView**: Distraction-free Jsoup article extraction (`v1.23.2`), adjustable typography, reading progress, HTTPS-only navigation, SSL error cancellation, and a built-in local **Ad & Tracker Blocker**.
- **Market Watch**: Live ticker strip and expandable **All Markets** sheet tracking **Bitcoin (`BTC`)**, **Gold (`XAU/USD`)**, **Silver (`XAG/USD`)**, **S&P 500**, **NASDAQ**, **NIFTY 50**, **NVDA**, **AAPL**, **MSFT**, and **TSLA**.
- **60-Word Briefs & Text-to-Speech Briefings**: Concise summaries, single-article **Listen**, and a **High Impact Audio Briefing** queue with mini-player controls.
- **Live Background Notification (Optional)**: Opt-in `dataSync` foreground service in **Settings & Live Sources** with Android 15 `onTimeout()` handling and a **Stop Live Sync** action.
- **Offline Cache, Bookmarks & Custom Feeds**: Local persistence for saved stories, source health monitoring, custom `https://` RSS/Atom feeds, AMOLED Dark & Light Liquid Glass themes, and WorkManager 15-minute background sync.

---

## Screenshots

| Live Feed & Market Watch | Settings & Source Health |
|---|---|
| ![Live Feed & Market Watch](screenshots/live-feed.jpg) | ![Settings & Live Sources](screenshots/settings-sources.jpg) |

---

## Android Requirements

- **Package Name:** `com.liveimpact.news`
- **Version:** `1.4.0` (`versionCode = 7`)
- **Minimum SDK:** Android 8.0 (API 26)
- **Target / Compile SDK:** Android 15 (API 35)

---

## Build & Installation Instructions

To build a signed production release APK locally without committing secrets:

1. Create a release keystore (if you do not already have one):
   ```bash
   keytool -genkeypair -v -keystore release-keystore.jks -keyalg RSA -keysize 2048 -validity 10000 -alias liveimpact
   ```
2. Provide credentials via an ignored `keystore.properties` file in the project root (or via environment variables `LIVEIMPACT_KEYSTORE_PATH`, `LIVEIMPACT_KEYSTORE_PASSWORD`, `LIVEIMPACT_KEY_ALIAS`, `LIVEIMPACT_KEY_PASSWORD`):
   ```properties
   storeFile=/path/to/release-keystore.jks
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=liveimpact
   keyPassword=YOUR_KEY_PASSWORD
   ```
3. Build and verify:
   ```bash
   ./gradlew testDebugUnitTest lintDebug assembleRelease
   apksigner verify --verbose app/build/outputs/apk/release/app-release.apk
   ```

See [INSTALLATION.md](INSTALLATION.md) and [DEVICE_TESTING_GUIDE.md](DEVICE_TESTING_GUIDE.md) for ADB installation and manual device verification steps.

---

## Permissions Explanation

| Permission | Purpose |
|---|---|
| `android.permission.INTERNET` | Fetch live RSS/Atom news feeds and Market Watch quotes over HTTPS. |
| `android.permission.ACCESS_NETWORK_STATE` | Allow `WorkManager` to run background sync only when network connectivity is available. |
| `android.permission.POST_NOTIFICATIONS` | Display High Impact alerts and the optional Live Background Notification on Android 13+. |
| `android.permission.FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` | Support the opt-in `LiveSyncForegroundService` (`dataSync`) while minimized. |

*(WorkManager also merges `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, and `FOREGROUND_SERVICE` for scheduled 15-minute syncs.)*

---

## Background Monitoring & Android 15 Restrictions

- **Android 15 Six-Hour `dataSync` Limit**: On Android 15 (API 35), `dataSync` foreground services share a **6-hour rolling limit per 24 hours** while the app is in the background (reset when you open the app). When reached, `LiveSyncForegroundService.onTimeout()` stops the service cleanly (`START_NOT_STICKY`) to prevent ANRs.
- **Foreground-Only Start & Permission Guard**: The live service starts only on explicit user toggle in Settings and requires `POST_NOTIFICATIONS` permission on Android 13+.
- **`WorkManager` Fallback**: `NewsSyncWorker` runs every 15 minutes when the live service is not active.

---

## Security Audit Results

- **Audits**: See [docs/PRE_GITHUB_RELEASE_SECURITY_AND_BUG_AUDIT.md](docs/PRE_GITHUB_RELEASE_SECURITY_AND_BUG_AUDIT.md), [DEPENDENCY_SECURITY_REPORT.md](DEPENDENCY_SECURITY_REPORT.md), and [READER_MODE_FINAL_QA.md](READER_MODE_FINAL_QA.md).
- **Automated Checks**: `61/61` unit tests, `lintDebug`, `lintVitalRelease`, R8 release build (`isMinifyEnabled = true`, `isShrinkResources = true`), `allowBackup="false"`, `dataExtractionRules`, `usesCleartextTraffic="false"`, `0` OSV CVEs across `137` release Maven artifacts, and `0` hardcoded secrets.

---

## Known Limitations

- **Production Signing Key**: No private release keystore is committed to the repository; `assembleRelease` produces `app-release-unsigned.apk` unless `keystore.properties` or `LIVEIMPACT_KEYSTORE_*` environment variables are provided.
- **Physical-Device Testing Pending**: All automated checks ran on the host VM (`0` attached devices); physical Android device testing must be executed before public distribution.
- **Battery Impact at `30s`**: `60s (Rec)` is the recommended default; `30s` polling increases radio wakeups and battery drain.
