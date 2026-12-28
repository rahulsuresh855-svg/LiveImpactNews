# Second-Round Security Review — Live Impact News

**Date:** 2026-12-28  
**App Version:** `1.2.1` (`versionCode = 5`)  
**Package:** `com.liveimpact.news`

---

## 1. Dependency & CVE Scan

- **CLI Scanners**: `osv-scanner`, `trivy`, `grype`, and `dependency-check` are not installed on this VM.
- **OSV API Batch Query (`https://api.osv.dev/v1/querybatch`)**:
  - Extracted the complete `releaseRuntimeClasspath` via `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` (**176 unique direct and transitive Maven artifacts**).
  - Queried all 176 `(Maven, group:artifact, version)` tuples against `api.osv.dev/v1/querybatch`.
  - **Result**: `0` known CVEs (`Vulnerabilities found: []`).
- **Outdated / Version Notes**:
  - Core libraries (`OkHttp 4.12.0`, `WorkManager 2.9.1`, `Compose BOM 2024.09.03`, `Kotlin 2.0.20`, `Coroutines 1.8.1`, `Lifecycle 2.8.6`) are current stable releases. Android Lint `GradleDependency` notices exist for newer minor/major releases (e.g. `AGP 8.5.2` vs `compileSdk 35`), which are maintenance updates rather than known CVEs.

---

## 2. Second-Round Findings & Fixes

| # | Area | Severity | Evidence | Fix Implemented |
|---|---|---|---|---|
| 1 | **HTTP External Article Links** | **Low** | `LiveNewsScreen.kt` `openUrlInBrowser()` previously launched `http://` links directly without user warning, even though in-app traffic enforces `usesCleartextTraffic="false"`. | Added an `Unencrypted HTTP Link` confirmation `AlertDialog` (`pendingHttpUrl` in `LiveNewsScreen.kt`) before opening any `http://` external article link. |
| 2 | **Pathological / Oversized XML** | **Low** | `RssNewsParser.parse()` relied solely on network-layer byte caps (`2 MB` in `LiveNewsRepository`); a feed with thousands of `<item>` elements or direct oversized input could still consume excess memory/CPU. | Added `MAX_XML_CHARS = 2_500_000` and `MAX_ITEMS_PER_FEED = 100` caps in `RssNewsParser.kt` plus a unit test (`caps parsed items at 100 per feed for pathological XML`). |
| 3 | **R8 Reflection Keep Rules** | **Low** | `app/build/outputs/mapping/release/mapping.txt` showed `NewsViewModel` obfuscated to `Q1.l0`. While Lifecycle/WorkManager consumer rules keep constructors, `app/proguard-rules.pro` had no explicit app-level rules. | Added explicit `-keepclassmembers` rules in `app/proguard-rules.pro` for `AndroidViewModel(Application)` and `CoroutineWorker(Context, WorkerParameters)` constructors. |

---

## 3. Targeted Review of Remaining Areas (No New Issues)

- **WorkManager (`NewsSyncWorker.kt`, `LiveImpactApp.kt`)**:
  - Uses `NetworkType.CONNECTED` and `BackoffPolicy.EXPONENTIAL`. Fetches only public RSS feeds, writes only to `MODE_PRIVATE` `SharedPreferences`, and sends no user PII or device identifiers.
- **Notification `PendingIntent` (`NotificationHelper.kt`)**:
  - Uses an explicit component `Intent(context, MainActivity::class.java)` with `PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE`. Extra `EXTRA_ARTICLE_ID` contains only a 24-character hex SHA-256 URL hash.
- **Merged Release Manifest (`processReleaseMainManifest/AndroidManifest.xml`)**:
  - `MainActivity` is the only unpermissioned exported component (`MAIN`/`LAUNCHER`, `singleTop`).
  - `SystemJobService` is protected by `BIND_JOB_SERVICE`; `DiagnosticsReceiver` and `ProfileInstallReceiver` are protected by `DUMP`.
  - `android:allowBackup="false"`, `android:usesCleartextTraffic="false"`.
- **Debug Logging & Test-Only Code**:
  - `rg` across `app/src/main/` found `0` `Log.*`, `println(`, or `printStackTrace(` calls.
  - `androidx.ui.tooling` is scoped strictly to `debugImplementation` in `app/build.gradle.kts`.

---

## 4. Tests Performed

- **Automated Unit Tests (`./gradlew testDebugUnitTest`)**: All **14 unit tests** passed (`ImpactClassifierTest`, `RssNewsParserTest`, `MarketQuoteParserTest`), including the new `MAX_ITEMS_PER_FEED` cap test.
- **Release Build (`./gradlew assembleRelease`)**: Rebuilt `app/build/outputs/apk/release/app-release-unsigned.apk` with R8 minification and resource shrinking enabled.
- **Physical / Emulator Device Testing**: **Not performed** (no Android device or emulator is connected in this remote VM).

---

## 5. Remaining Risks

1. **Unsigned Release APK**: `app-release-unsigned.apk` must be signed with your private release keystore before installation or distribution.
2. **Unverified R8 Runtime Execution on Device**: Because no device/emulator is attached, R8 behavior for WorkManager, TTS, and Compose navigation should be smoke-tested on a physical device after signing.
3. **External `http://` Links**: Users who explicitly choose **Open Anyway** on an `http://` article link will open that URL in their external browser over unencrypted HTTP.
