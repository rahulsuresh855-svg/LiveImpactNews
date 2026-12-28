# Final Security & Stability Report — Live Impact News v1.3.0

**Audit Date:** 2026-12-28  
**Expected / Verified Version:** `v1.3.0` (`versionCode = 6`)  
**Package Name:** `com.liveimpact.news`  
**SDK Versions:** `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35` (Android 15)  
**Final Verdict:** **FURTHER TESTING REQUIRED** *(host checks pass; physical-device testing and release signing are required before distribution)*

---

## 1. Executive Summary

An evidence-based, audit-only security and stability review was performed on the current `v1.3.0` codebase, merged release manifest, dependencies, and R8-minified release APK (`app-release-unsigned.apk`, 1.5 MB). All automated host checks passed: `14/14` unit tests, Android Lint (`lintDebug` and `lintVitalRelease`), R8 release compilation, secret/logging scans, and an OSV dependency scan across `176` Maven artifacts (`0` known CVEs).

No **CRITICAL** or **HIGH** unresolved code vulnerabilities were found. Two **INFORMATIONAL** / operational gaps remain before public release: (1) `app-release-unsigned.apk` is currently **unsigned** (no private keystore is stored in the repository), and (2) **physical Android 15 device testing has not been performed** because no device or emulator is attached to this VM.

---

## 2. Current Project Architecture

- **UI & State (`ui/`)**: Single-activity Jetpack Compose app (`MainActivity`, `singleTop`, edge-to-edge) backed by `NewsViewModel` (`AndroidViewModel`), `Theme.kt`, and `LiveNewsScreen.kt` (live feed, High/Mid/Low impact filters, Market Watch strip & sheet, TTS audio briefing queue, Settings & Live Sources).
- **Domain (`domain/`)**: `NewsModels.kt`, `MarketModels.kt`, `ImpactClassifier.kt` (regex word-boundary scoring, de-escalation dampening).
- **Data (`data/`)**: `LiveNewsRepository.kt` (6 HTTPS RSS/Atom feeds + custom `https://` feeds, 10 MB OkHttp disk cache, 2 MB response cap, `Mutex` + 5s coalescing), `MarketWatchRepository.kt` (10 Yahoo Finance tickers, 512 KB cap, `Mutex` + 5s coalescing), `RssNewsParser.kt`, `MarketQuoteParser.kt`, `NewsStorage.kt` (`MODE_PRIVATE` `SharedPreferences`).
- **Background Execution (`worker/`)**: `NewsSyncWorker` (`WorkManager`, 15m periodic, `NetworkType.CONNECTED`, `BackoffPolicy.EXPONENTIAL`), `LiveSyncForegroundService` (`foregroundServiceType="dataSync"`, `exported="false"`), and `NotificationHelper`.
- **Components in Merged Release Manifest**:
  - **Activities**: `MainActivity` (`exported="true"`, `MAIN`/`LAUNCHER`, `singleTop`).
  - **Services**: `LiveSyncForegroundService` (`exported="false"`, `dataSync`), WorkManager `SystemAlarmService` (`exported="false"`), `SystemJobService` (`exported="true"`, `BIND_JOB_SERVICE`), `SystemForegroundService` (`exported="false"`), Room `MultiInstanceInvalidationService` (`exported="false"`).
  - **Receivers / Providers**: `InitializationProvider` (`exported="false"`), WorkManager constraint/reschedule receivers (`exported="false"`), `DiagnosticsReceiver` & `ProfileInstallReceiver` (`exported="true"`, `DUMP` permission).

---

## 3. Security Findings & Device Security Impact Assessment

| # | Severity | Area / Finding | Evidence & Affected Files | Device Security Impact |
|---|---|---|---|---|
| 1 | **MEDIUM** *(Operational)* | **Unsigned Release APK**: `assembleRelease` outputs `app-release-unsigned.apk` because no release keystore is configured. | `app/build/outputs/apk/release/app-release-unsigned.apk`, `apksigner verify` (`ERROR: Missing META-INF/MANIFEST.MF`). | Cannot be installed on Android devices without signing; does not expose data or execute code. |
| 2 | **LOW** | **External `http://` Links Allowed After Warning**: While in-app traffic blocks cleartext (`usesCleartextTraffic="false"`), an RSS `<link>` using `http://` can be opened in the external browser if the user confirms **Open Anyway**. | `LiveNewsScreen.kt` (`pendingHttpUrl` dialog, `openUrlInBrowser`), `RssNewsParser.kt` (`isSafeWebUrl`). | Theoretical MITM on the external browser page only if the user explicitly confirms; cannot compromise app sandbox or local data. |
| 3 | **LOW** | **`SharedPreferences` Plaintext Storage**: Cached articles, market quotes, and custom feed URLs are stored unencrypted in app-private `SharedPreferences` (`MODE_PRIVATE`). | `NewsStorage.kt` (`live_impact_news_prefs`). | Low risk: contains only public news/quotes and user-entered feed URLs (no PII, passwords, or tokens); `allowBackup="false"` blocks ADB/cloud backup. |
| 4 | **INFORMATIONAL** | **Unauthenticated Third-Party Feeds & Quotes**: Public RSS feeds and Yahoo Finance chart API could return malformed data or rate-limit requests. | `LiveNewsRepository.kt`, `MarketWatchRepository.kt`. | Mitigated by XXE hardening, 2 MB / 512 KB byte caps, `MAX_ITEMS_PER_FEED = 100`, and safe `try/catch` parsing. Cannot execute code or escape sandbox. |

**Device Security Assessment**: Based on static and build inspection, no identified issue can expose user PII, allow unauthorized third-party app actions, execute malicious code, escape the Android sandbox, or compromise the device.

---

## 4. Vulnerabilities Fixed in Previous Versions (Re-Verified Present)

1. **External URL Scheme Injection (`MEDIUM` -> Fixed)**: `RssNewsParser.isSafeWebUrl()` drops non-`http(s)` links at parse time; `openUrlInBrowser()` validates `https`/`http` schemes; `pendingHttpUrl` prompts before opening `http://` links (`LiveNewsScreen.kt`, `RssNewsParser.kt`).
2. **Unminified Release Build (`MEDIUM` -> Fixed)**: `app/build.gradle.kts` enables `isMinifyEnabled = true` and `isShrinkResources = true`; `app/proguard-rules.pro` uses only two narrow `-keepclassmembers` rules for `AndroidViewModel(Application)` and `CoroutineWorker(Context, WorkerParameters)`.
3. **Backup Exposure (`LOW` -> Fixed)**: `AndroidManifest.xml` sets `android:allowBackup="false"`.
4. **Insecure Custom Feed URLs (`LOW` -> Fixed)**: `NewsViewModel.addCustomFeed()` and `SettingsDialog` enforce `https://` only.
5. **Unbounded XML/JSON Reads & XXE (`LOW` -> Fixed)**: `RssNewsParser.kt` sets `disallow-doctype-decl`, `isXIncludeAware = false`, `isExpandEntityReferences = false`, external entity flags disabled, `MAX_XML_CHARS = 2_500_000`, `MAX_ITEMS_PER_FEED = 100`; `MarketWatchRepository.kt` caps reads at `512 KB`.
6. **Android 15 FGS Timeout & Background Start (`HIGH`/`MEDIUM` -> Fixed)**: `LiveSyncForegroundService` implements `onTimeout(startId, fgsType)` and `START_NOT_STICKY`; `NewsViewModel.init()` no longer auto-starts the service; `setLiveNotificationEnabled(true)` verifies `POST_NOTIFICATIONS` on Android 13+.

---

## 5. Current Unresolved Vulnerabilities

- **Code-level CRITICAL / HIGH / MEDIUM vulnerabilities**: **None identified.**
- **Operational blocker**: Release APK signing is left to the developer's private keystore (by design, to avoid storing signing secrets in the repo).

---

## 6. Android 15 (API 35) Compatibility

- **`dataSync` 6-Hour Limit & `onTimeout`**: `LiveSyncForegroundService` declares `foregroundServiceType="dataSync"` + `FOREGROUND_SERVICE_DATA_SYNC`, overrides `onTimeout(int, int)` to clear `isLiveBackgroundEnabled(false)` and call `stopSyncAndSelf()` (`stopForeground` + `stopSelf()`), and returns `START_NOT_STICKY`.
- **Foreground-Only Start & Process Death**: Starts only via `setLiveNotificationEnabled(true)` on user interaction (`try/catch` guarded); `NewsViewModel.init()` resets stale flags instead of auto-starting.
- **`BOOT_COMPLETED` Compliance**: No `BOOT_COMPLETED` receiver starts `LiveSyncForegroundService`; only WorkManager's `RescheduleReceiver` is present.
- **Notification Permission (`POST_NOTIFICATIONS`)**: Checked before starting `LiveSyncForegroundService` on Android 13+, and checked in `NotificationHelper.showHighImpactAlert()`.

---

## 7. Background Service & Battery Assessment

- **Polling Frequency**: Configurable (`30s`, `60s (Rec)` default, `5m`, `Manual`). Each cycle executes `16` HTTPS requests (`6` RSS + `10` Market Watch).
  - `60s` (default): `16` req/min; `30s`: `32` req/min; `5m`: `3.2` req/min.
- **Duplicate Prevention & Cancellation**: Both repositories serialize calls with `Mutex` + 5-second coalescing; `NewsSyncWorker.doWork()` returns early if `LiveSyncForegroundService.isRunning.value` is `true`; `stopSyncAndSelf()` / `onDestroy()` cancel `syncLoopJob` and in-flight OkHttp `Call`s.
- **Notification Updates & Battery**: `1` silent (`IMPORTANCE_LOW`, `setOnlyAlertOnce(true)`) notification update per cycle. `30s` polling causes higher radio wakeups/battery drain than `60s` or `5m`, mitigated by opt-in activation and Android 15's 6-hour cap.

---

## 8. Dependency CVE Scan Results

- **Tool**: `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` + batch query to `https://api.osv.dev/v1/querybatch`.
- **Scope**: `176` unique direct and transitive Maven artifacts.
- **Result**: **`0` known CVEs** (`CVEs found: []`).

---

## 9. Automated Test & Verification Results (Host-Executed)

| Check | Command / Tool | Result |
|---|---|---|
| Unit Tests | `./gradlew testDebugUnitTest` | **PASSED** (`14/14` tests) |
| Android Lint | `./gradlew lintDebug` & `lintVitalRelease` | **PASSED** (`0` errors) |
| Release Build | `./gradlew assembleRelease` | **PASSED** (`1.5 MB` R8-minified APK) |
| APK Metadata | `aapt2 dump badging` | `com.liveimpact.news`, `versionCode=6`, `versionName=1.3.0`, `targetSdk=35`, `application-debuggable` **absent** |
| Secret / Log Scan | `rg` across `app/src/main/` | `0` secrets, `0` debug endpoints, `0` `Log.*`/`println`/`printStackTrace` calls |
| Device Check | `adb devices` | **0 devices/emulators attached** |

---

## 10. Physical-Device Tests Still Required

1. Sign `app-release-unsigned.apk` with your private keystore and verify with `apksigner verify --verbose`.
2. Install on a physical Android 15 device and smoke-test R8-minified execution (Compose UI, TTS briefings, WorkManager sync, notification deep-linking).
3. Test `POST_NOTIFICATIONS` denial -> **Live Background Notification** toggle stays OFF with banner.
4. Test **Live Background Notification** while minimized & screen locked, **Stop Live Sync** button, Airplane Mode disconnect/reconnect, and Android 15 `onTimeout` behavior.

---

## 11. APK Signing Status

- **Artifact**: `app/build/outputs/apk/release/app-release-unsigned.apk`
- **SHA-256**: `3a7492b7c93fff647239dbc9c52bce914c5517bc5fd9770f565e60b5159a22a3`
- **Status**: **UNSIGNED** (`apksigner verify`: `ERROR: Missing META-INF/MANIFEST.MF`). Must be signed with your private release keystore before installation.

---

## 12. Release Readiness Recommendation

- **Verdict**: **FURTHER TESTING REQUIRED**
- **Rationale**: Code, manifest, dependency CVEs, R8 build, and unit tests pass on the host, and no critical/high vulnerabilities remain. Final sign-off for public release requires signing the release APK with your private keystore and completing the physical Android 15 device tests listed in Section 10.
