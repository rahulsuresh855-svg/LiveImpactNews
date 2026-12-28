# Security & Stability Audit Report — Live Impact News

**Date:** 2026-12-28  
**App Version:** `1.2.1` (`versionCode = 5`)  
**Package:** `com.liveimpact.news`  
**Target / Compile SDK:** Android 15 (API 35), `minSdk = 26`  
**Stack:** Kotlin 2.0.20, Jetpack Compose (BOM `2024.09.03`), OkHttp `4.12.0`, WorkManager `2.9.1`

---

## 1. Executive Summary

A proportional security and stability audit was performed on **Live Impact News**, a lightweight RSS/Atom news reader and market-watch Android app. All identified medium/low-severity code and configuration issues were fixed, verified with unit tests (`13/13` passing), Android Lint (`lintDebug` and `lintVitalRelease`), and an R8-minified release build (`assembleRelease`).

No critical or high-severity unresolved vulnerabilities were found in the application code. However, `assembleRelease` currently produces an **unsigned** APK (`app-release-unsigned.apk`) because no release signing keystore is configured in the repository, and runtime UI/device execution on a physical device or emulator was not performed in this environment.

---

## 2. Inspection Summary

- **Manifest & Components (`app/src/main/AndroidManifest.xml`)**:
  - Single exported activity: `MainActivity` (`android:exported="true"`, `android:launchMode="singleTop"`), launched via standard `MAIN`/`LAUNCHER` intent filter. No custom deep-link `VIEW` intent filters or exported services/receivers.
  - `android:usesCleartextTraffic="false"` is enforced globally.
  - `android:allowBackup="false"` (updated from `true`).
- **Permissions**:
  - Declared: `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`.
  - Merged from `androidx.work:work-runtime-ktx`: `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `com.liveimpact.news.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
  - No location, camera, contacts, storage, or microphone permissions are requested.
- **WebView & Secrets**:
  - No `WebView` is used anywhere in the codebase; external articles open in the system browser.
  - Secret scan (`api_key`, `apikey`, `secret`, `password`, `bearer `, `-----BEGIN`) across `app/src/main/` returned zero hardcoded credentials or tokens.

---

## 3. Issues Discovered & Fixes Implemented

| # | Severity | Issue | Affected Files | Fix Implemented |
|---|---|---|---|---|
| 1 | **Medium** | External URLs from RSS/Atom `<link>` tags were passed directly to `Intent(Intent.ACTION_VIEW, Uri.parse(url))` without scheme validation (risk of `javascript:`, `file:`, `intent:`, or `content:` URI handling). | `LiveNewsScreen.kt`, `RssNewsParser.kt` | Added `isSafeWebUrl()` in `RssNewsParser` to drop non-`http(s)` links at parse time, and enforced `https`/`http` scheme validation in `openUrlInBrowser()`. |
| 2 | **Medium** | Release build had `isMinifyEnabled = false`, shipping un-obfuscated bytecode and unused resources. | `app/build.gradle.kts` | Enabled `isMinifyEnabled = true` and `isShrinkResources = true` for `release` builds (reducing release APK size to 1.5 MB). |
| 3 | **Low** | `android:allowBackup="true"` allowed cloud/ADB backup of local news cache, market quotes, and custom feed URLs. | `AndroidManifest.xml` | Set `android:allowBackup="false"`. |
| 4 | **Low** | Custom RSS feed input allowed `http://` URLs even though `usesCleartextTraffic="false"` blocks cleartext HTTP at runtime. | `NewsViewModel.kt`, `LiveNewsScreen.kt` | Restricted custom feed URL validation to `https://` only in both UI and ViewModel. |
| 5 | **Low** | `MarketWatchRepository` read response bodies with unbounded `res.body?.string()`, risking OOM on oversized responses. | `MarketWatchRepository.kt` | Capped response reads at `512 KB` (`MAX_QUOTE_BYTES = 512L * 1024L`). |
| 6 | **Low** | `DocumentBuilderFactory` disabled `disallow-doctype-decl`, but did not explicitly disable XInclude or external entity features as defense-in-depth. | `RssNewsParser.kt` | Disabled `isXIncludeAware`, `isExpandEntityReferences`, `external-general-entities`, `external-parameter-entities`, and `load-external-dtd`. |

---

## 4. Tests & Verification Performed

1. **Unit Tests (`./gradlew testDebugUnitTest`)**:
   - **13 tests passed, 0 failed** across `ImpactClassifierTest`, `RssNewsParserTest`, and `MarketQuoteParserTest` (including new test verifying rejection of `javascript:` and `file://` RSS links).
2. **Android Lint (`./gradlew lintDebug` & `lintVitalRelease`)**:
   - Passed with **0 errors** and **0 security/manifest/Compose warnings** (only dependency version notices: `OldTargetApi`, `GradleDependency`, `AndroidGradlePluginVersion`, `UseTomlInstead`).
3. **Release Build & APK Inspection (`./gradlew assembleRelease`)**:
   - Built `app/build/outputs/apk/release/app-release-unsigned.apk` (1.5 MB, R8-minified).
   - Verified via `aapt2 dump badging`: `application-debuggable` is absent (not debuggable), `targetSdkVersion='35'`, and only expected permissions are present.
   - Verified via `apksigner verify --verbose`: confirmed `app-release-unsigned.apk` is unsigned (`ERROR: Missing META-INF/MANIFEST.MF`), as expected without a configured release keystore.
4. **Live Endpoint Reachability**:
   - Verified all 6 default RSS feeds return `HTTP 200` and all 10 Market Watch tickers return live JSON quotes.

---

## 5. Tests That Could Not Be Performed

- **On-device / Emulator Runtime & UI Instrumentation Tests**: No Android emulator or physical device is attached in this remote Linux VM, so live runtime behavior (TTS audio playback, WorkManager background execution, notification tap deep-linking, and R8 runtime reflection behavior) was not executed on-device.
- **Automated Dependency CVE Scanner**: No third-party vulnerability scanner (e.g., OWASP Dependency-Check) was run; dependency versions (`OkHttp 4.12.0`, `WorkManager 2.9.1`, `Compose BOM 2024.09.03`) are modern stable releases.

---

## 6. Remaining Risks

- **Unsigned Release APK**: `assembleRelease` outputs an unsigned APK. Before distributing or installing the release build on a device, sign it with a private release keystore via `apksigner` or Android Studio's **Generate Signed Bundle / APK**.
- **Third-Party Feed & Quote Availability**: Live news and Market Watch rely on public RSS/Atom feeds and Yahoo Finance's unauthenticated chart endpoint, which may rate-limit or change format without notice (mitigated by local caching and per-feed error isolation).
- **Cleartext `http://` Links in External Browser**: While in-app network requests block cleartext HTTP (`usesCleartextTraffic="false"`), tapping a headline whose `<link>` uses `http://` opens it in the user's external browser.

---

## 7. Final Installation Recommendation

- **Debug Build (`app-debug.apk`)**: Suitable for immediate testing and personal sideloading.
- **Release Build (`app-release-unsigned.apk`)**: **Sign with your release keystore first** (`apksigner sign --ks <your-keystore.jks> ...`) and verify on a test device (especially WorkManager sync and notification deep-linking under R8 minification) before distributing.
