<div align="center">

# Live Impact News

**Real-time Android news & market-watch app with English & Malayalam impact classification, Clean Reader Mode, built-in ad blocking, and an AMOLED Liquid Glass UI.**

[![Release](https://img.shields.io/github/v/release/rahulsuresh855-svg/LiveImpactNews?style=for-the-badge&color=22C55E)](https://github.com/rahulsuresh855-svg/LiveImpactNews/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026–35)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Tests](https://img.shields.io/badge/Unit%20Tests-61%2F61%20Passing-22C55E?style=for-the-badge)](docs/PRE_GITHUB_RELEASE_SECURITY_AND_BUG_AUDIT.md)
[![OSV Scan](https://img.shields.io/badge/OSV%20CVEs-0%20Found-0EA5E9?style=for-the-badge)](DEPENDENCY_SECURITY_REPORT.md)

[Download APK (v1.4.0)](https://github.com/rahulsuresh855-svg/LiveImpactNews/releases/download/v1.4.0/LiveImpactNews-v1.4.0-release.apk) · [Release Notes](https://github.com/rahulsuresh855-svg/LiveImpactNews/releases/tag/v1.4.0) · [Features](#features) · [Screenshots](#screenshots) · [Build & Sign](#build--installation) · [Security](#security--audits)

</div>

---

## Overview

**Live Impact News** (`com.liveimpact.news`) aggregates live international and Kerala Malayalam RSS/Atom feeds in parallel over HTTPS, scores every headline into **High**, **Mid**, or **Low** impact, tracks live **Market Watch** prices, and opens stories inside a distraction-free **Clean Reader** with a hardened WebView and local **Ad & Tracker Blocker**.

---

## Features

| Area | Highlights |
|---|---|
| **Live Multi-Source Feeds** | Parallel HTTPS RSS/Atom fetching (BBC World, BBC Business, CNBC Markets, NPR News, Al Jazeera, Tech & HN) + **Malayalam Kerala News** (Mathrubhumi, Asianet News, News18 Malayalam, Reporter Live, Janmabhumi) + custom `https://` feeds. |
| **Calibrated Impact Engine** | Age-independent English & Malayalam scoring (`5–100`), idiom guards, context-aware severe-event floors, cross-publisher event deduplication, and 5-minute clock-skew validated freshness ranking. |
| **Clean Reader & Ad Blocker** | Jsoup `1.23.2` article extraction, adjustable typography, reading progress, HTTPS-only WebView navigation, SSL error cancellation, and a built-in host/path ad & tracker blocker. |
| **Market Watch** | Live ticker strip and **All Markets** sheet for `BTC`, `XAU/USD`, `XAG/USD`, `S&P 500`, `NASDAQ`, `NIFTY 50`, `NVDA`, `AAPL`, `MSFT`, and `TSLA` with tap-to-filter news. |
| **Audio & Background Sync** | 60-word briefs, Text-to-Speech **High Impact Audio Briefing**, opt-in Android 15 `dataSync` foreground notification with **Stop Live Sync**, and 15-minute `WorkManager` fallback. |
| **AMOLED Liquid Glass UI** | Pure black AMOLED dark mode & adaptive light mode, compact static header, bookmarks, search, and offline cache persistence. |

---

## Screenshots

<div align="center">

| Live Feed & Market Watch | Settings & Live Sources |
| :---: | :---: |
| <img src="screenshots/live-feed.jpg" width="300" alt="Live Feed & Market Watch" /> | <img src="screenshots/settings-sources.jpg" width="300" alt="Settings & Live Sources" /> |

</div>

---

## Direct Download (v1.4.0)

- **Signed APK:** [`LiveImpactNews-v1.4.0-release.apk`](https://github.com/rahulsuresh855-svg/LiveImpactNews/releases/download/v1.4.0/LiveImpactNews-v1.4.0-release.apk) (`1,617,190` bytes / `~1.54 MB`)
- **SHA-256:** `adfcd63297c73c8f54d43d62bd46e08b5247e2eba75d640d470be5d85638a67a`
- **Requirements:** Android 8.0+ (`minSdk = 26`, `targetSdk = 35`)

```bash
adb install -r LiveImpactNews-v1.4.0-release.apk
```

---

## Tech Stack

- **Language & UI:** Kotlin `2.0.20`, Jetpack Compose (BOM `2024.09.03`), Material 3, Haze `1.1.1`
- **Networking & Parsing:** OkHttp `4.12.0`, Jsoup `1.23.2`, Android `DocumentBuilderFactory` (XXE-hardened)
- **Background & Persistence:** WorkManager `2.9.1`, `LiveSyncForegroundService` (`dataSync`), `SharedPreferences`
- **Release Optimization:** R8 (`isMinifyEnabled = true`, `isShrinkResources = true`), `en`/`ml` resource filtering

---

## Build & Installation

<details>
<summary>Expand local build and production signing instructions</summary>

1. Create a release keystore (kept outside Git):
   ```bash
   keytool -genkeypair -v -keystore release-keystore.p12 -storetype PKCS12 \
     -keyalg RSA -keysize 2048 -validity 10000 -alias liveimpact
   ```
2. Configure credentials via an ignored `keystore.properties` in the project root (or `LIVEIMPACT_KEYSTORE_PATH`, `LIVEIMPACT_KEYSTORE_PASSWORD`, `LIVEIMPACT_KEY_ALIAS`, `LIVEIMPACT_KEY_PASSWORD` environment variables):
   ```properties
   storeFile=/path/to/release-keystore.p12
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=liveimpact
   keyPassword=YOUR_KEY_PASSWORD
   ```
3. Run tests, lint, and build the signed release APK:
   ```bash
   ./gradlew testDebugUnitTest lintDebug assembleRelease
   apksigner verify --verbose app/build/outputs/apk/release/app-release.apk
   ```

See [INSTALLATION.md](INSTALLATION.md) and [DEVICE_TESTING_GUIDE.md](DEVICE_TESTING_GUIDE.md) for full details.

</details>

---

## Permissions

| Permission | Purpose |
|---|---|
| `INTERNET` | Fetch live RSS/Atom feeds and Market Watch quotes over HTTPS. |
| `ACCESS_NETWORK_STATE` | Run `WorkManager` background sync only when connected. |
| `POST_NOTIFICATIONS` | Show High Impact alerts and opt-in Live Background Notification (Android 13+). |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` | Support opt-in continuous live sync while minimized (subject to Android 15's 6-hour/24h `dataSync` background limit). |

---

## Security & Audits

- **61/61** unit tests passing (`./gradlew testDebugUnitTest`), `lintDebug` & `lintVitalRelease` clean (`0` errors), and **0 OSV CVEs** across `137` resolved `releaseRuntimeClasspath` Maven artifacts.
- Hardened `WebView` (`javaScriptEnabled = false` by default, no `@JavascriptInterface`, file/content/mixed-content disabled, HTTPS-only navigation, SSL errors cancelled) and XXE-protected XML parsing.
- `allowBackup="false"`, `dataExtractionRules`, `usesCleartextTraffic="false"`, and `0` hardcoded secrets.
- Full reports: [Pre-Release Security & Bug Audit](docs/PRE_GITHUB_RELEASE_SECURITY_AND_BUG_AUDIT.md) · [Severity Calibration](docs/IMPACT_CLASSIFICATION_SEVERITY_CALIBRATION_REPORT.md) · [Dependency Scan](DEPENDENCY_SECURITY_REPORT.md) · [Reader QA](READER_MODE_FINAL_QA.md)

---

## Known Limitations

- **Physical-Device Verification:** Automated tests, lint, R8 builds, and `apksigner` checks passed on the build host (`0` attached devices); on-device runtime verification should follow [DEVICE_TESTING_GUIDE.md](DEVICE_TESTING_GUIDE.md).
- **Android 15 `dataSync` Limit:** Background `LiveSyncForegroundService` stops cleanly via `onTimeout()` (`START_NOT_STICKY`) if the 6-hour/24h background quota is reached; `WorkManager` continues 15-minute periodic syncs.
