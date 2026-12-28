# Live Impact News

**Live Impact News** (`com.liveimpact.news`, `v1.3.0`) is a lightweight, real-time Android news and market-watch application built with Kotlin and Jetpack Compose. It fetches live RSS/Atom feeds on time, classifies every story into **High Impact**, **Mid Impact**, or **Low Impact**, summarizes articles into 60-word briefs, displays live Market Watch prices, and supports optional background live monitoring on Android 15.

---

## Features

- **Live On-Time News & Blinking Green Indicator**: Parallel HTTPS RSS/Atom fetching (BBC World, BBC Business, CNBC Markets, NPR News, Al Jazeera, Tech/HN) with configurable auto-refresh (`30s`, `60s (Rec)`, `5m`, or `Manual`) and a tappable blinking green status light.
- **High / Mid / Low Impact Classification**: Deterministic word-boundary keyword, source-authority, category, de-escalation, and recency scoring (`0–100`) with color-coded badges, 3-bar volatility indicators, and impact reasons.
- **Market Watch**: Live ticker strip and expandable **All Markets** sheet tracking **Bitcoin (`BTC`)**, **Gold (`XAU/USD`)**, **Silver (`XAG/USD`)**, **S&P 500**, **NASDAQ**, **NIFTY 50**, **NVDA**, **AAPL**, **MSFT**, and **TSLA**, with tap-to-filter related news.
- **60-Word Briefs & Text-to-Speech Briefings**: Concise summaries, single-article **Listen**, and a **High Impact Audio Briefing** queue with a mini-player bar (Previous / Next / Stop).
- **Live Background Notification (Optional)**: Opt-in `dataSync` foreground service in **Settings & Live Sources** displaying High Impact count, sync time, `BTC`/`XAU` prices, top headline, and a **Stop Live Sync** action.
- **Offline Cache, Bookmarks & Custom Feeds**: Local persistence for saved stories, source health monitoring, custom `https://` RSS/Atom feeds, AMOLED Dark & Light themes, and WorkManager 15-minute background sync.

---

## Screenshots

| Live Feed & Market Watch | Settings & Source Health |
|---|---|
| ![Live Feed & Market Watch](screenshots/live-feed.jpg) | ![Settings & Live Sources](screenshots/settings-sources.jpg) |

---

## Android Requirements

- **Package Name:** `com.liveimpact.news`
- **Version:** `1.3.0` (`versionCode = 6`)
- **Minimum SDK:** Android 8.0 (API 26)
- **Target / Compile SDK:** Android 15 (API 35)

---

## Installation Instructions

See [INSTALLATION.md](INSTALLATION.md) for full instructions on building, creating a release keystore, signing `app-release-unsigned.apk` with `apksigner`, verifying with `zipalign`, and installing via `adb`.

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

- **Audits**: See [SECURITY_AUDIT_REPORT.md](SECURITY_AUDIT_REPORT.md), [SECOND_ROUND_AUDIT.md](SECOND_ROUND_AUDIT.md), [FOREGROUND_SERVICE_REVIEW.md](FOREGROUND_SERVICE_REVIEW.md), [FINAL_RUNTIME_QA_REPORT.md](FINAL_RUNTIME_QA_REPORT.md), and [FINAL_SECURITY_REPORT_v1.3.0.md](FINAL_SECURITY_REPORT_v1.3.0.md).
- **Automated Checks**: `14/14` unit tests, `lintDebug`, `lintVitalRelease`, R8 release build (`isMinifyEnabled = true`, `isShrinkResources = true`), `allowBackup="false"`, `usesCleartextTraffic="false"`, `0` OSV CVEs across `176` release Maven artifacts, and `0` hardcoded secrets.

---

## Known Limitations

- **Unsigned Release Build**: No private release keystore is included in the repository; `assembleRelease` produces `app-release-unsigned.apk`, which must be signed locally before installation.
- **Physical-Device Testing Pending**: All automated checks ran on the host VM (`0` attached devices); physical Android 15 device testing (6-hour timeout, lock-screen notification, TTS, and WorkManager) has not yet been executed.
- **Battery Impact at `30s`**: `60s (Rec)` is the recommended default; `30s` polling increases radio wakeups and battery drain.
