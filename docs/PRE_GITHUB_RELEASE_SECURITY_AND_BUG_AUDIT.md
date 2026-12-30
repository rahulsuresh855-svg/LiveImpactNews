# Pre-GitHub Release Security & Bug Audit — Live Impact News

**Project:** Live Impact News (`/home/antigravity/LiveImpactNews`)  
**Package:** `com.liveimpact.news`  
**Version:** `1.4.0` (`versionCode = 7`)  
**Target / Compile / Min SDK:** `35` / `35` / `26`  
**Date:** 2026-12-30  

---

## 1. Executive Summary

A comprehensive pre-GitHub release bug, security, dependency, and build audit was performed across **Live Impact News** (`com.liveimpact.news` v1.4.0).

- **Critical / High Issues:** **0** confirmed in application code or dependencies.
- **Medium / Low Findings:**
  1. **Medium (Repo Hygiene):** `releases/app-debug.apk` is tracked in Git, and `.gitignore` lacked rules for `*.apk`, `*.aab`, `.env`, `*.pem`, `*.p12`, `*.pfx`, `*.key`, and `google-services.json`. (`.gitignore` was updated; `releases/app-debug.apk` remains in the existing index/history because history rewriting was out of scope.)
  2. **Low (Android 12+ Backup Exclusion):** `AndroidManifest.xml` set `android:allowBackup="false"` without `android:dataExtractionRules` for API 31–35 (flagged by `lintDebug`). Fixed by adding `data_extraction_rules.xml`.
  3. **Informational (Lint):** Remaining non-security Lint warnings (`OldTargetApi`, `AndroidGradlePluginVersion`, `GradleDependency`, `UseTomlInstead` for `org.json:json:20240303`).
- **Release Readiness:** Automated unit tests (**61/61**), `lintDebug`, `lintVitalRelease`, `assembleDebug`, `assembleRelease`, and live OSV CVE scanning (**137** Maven artifacts, **0** CVEs) all passed. However, `app-release-unsigned.apk` is **unsigned**, `releases/app-debug.apk` is still tracked in Git, and **no physical-device or emulator testing** has been performed in this environment.

---

## 2. Project & Build Configuration

- **Git Baseline:** Branch `main` at `f0b2a6d` (`Add hardened in-app WebView article reader on news click`) with uncommitted working-tree enhancements across classifier calibration, timestamp validation, reader mode, Liquid Glass UI, and Kerala news.
- **Gradle / Toolchain:** AGP `8.5.2`, Kotlin `2.0.20`, Compose BOM `2024.09.03`, OkHttp `4.12.0`, Jsoup `1.23.2`, WorkManager `2.9.1`, Haze `1.1.1`.
- **Release Build Config (`app/build.gradle.kts`):** `isMinifyEnabled = true`, `isShrinkResources = true`, `proguard-rules.pro` (targeted `AndroidViewModel` and `CoroutineWorker` keep rules only).
- **Components (`26` Kotlin source files):**
  - `LiveImpactApp`, `MainActivity`
  - Data: `RssNewsParser`, `LiveNewsRepository`, `KeralaNewsRepository`, `MarketWatchRepository`, `MarketQuoteParser`, `ArticleReaderRepository`, `ArticleExtractor`, `AdBlockEngine`, `NewsStorage`
  - Domain: `ImpactClassifier`, `ArticleDeduplicator`, `ArticleUrlPolicy`, `NewsModels`, `KeralaNewsModels`, `MarketModels`, `ReaderModels`
  - Background: `LiveSyncForegroundService`, `NewsSyncWorker`, `NotificationHelper`
  - UI: `NewsViewModel` (`NewsFeedFilter`), `LiveNewsScreen`, `InAppArticleReader`, `LiquidGlass`, `Theme`

---

## 3. Functional Audit Findings

| Area | Status | Evidence & Notes |
|---|---|---|
| RSS / Atom Parsing | **Pass** | [`RssNewsParser.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/RssNewsParser.kt): Caps `MAX_XML_CHARS = 2_500_000`, `MAX_ITEMS_PER_FEED = 100`; handles malformed XML, empty feeds, and multiple date formats gracefully. |
| International & Kerala Repos | **Pass** | [`LiveNewsRepository.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/LiveNewsRepository.kt), [`KeralaNewsRepository.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/KeralaNewsRepository.kt): `Mutex` + 5s dedup window, per-feed failure isolation, `MAX_FEED_BYTES = 2 MB`, `Dispatchers.IO`, `res.use` + `call.cancel()`. |
| Classification & Severity Floors | **Pass** | [`ImpactClassifier.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt): Age-independent, synonym-capped, idiom-guarded (English & Malayalam), `SEVERE_EVENT_FLOOR = 66` with minor/historical/de-escalation guards. |
| Event Deduplication | **Pass** | [`ArticleDeduplicator.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ArticleDeduplicator.kt): Preserves bookmarks, URLs, and source attribution; ignores `0L` timestamps; deterministic tie-breaking. |
| Bookmarks & Storage | **Pass** | [`NewsStorage.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/NewsStorage.kt): Synchronized `SharedPreferences`; `KEY_BOOKMARKED_ARTICLES` preserves bookmarked items even beyond the 180-article cache cap. |
| Filtering & Timestamp Ranking | **Pass** | [`NewsViewModel.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/NewsViewModel.kt): `validatedTimestamp` enforces `MAX_FUTURE_CLOCK_SKEW_MILLIS = 5m`, maps implausible future/zero/negative/`Long.MAX_VALUE` timestamps to `0L`, and preserves deterministic sorting. |
| Market Watch | **Pass** | [`MarketWatchRepository.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/MarketWatchRepository.kt), [`MarketQuoteParser.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/MarketQuoteParser.kt): `512 KB` cap, `NaN`/non-positive price guards, cached fallback on failure. |
| Article Extraction & Reader | **Pass** | [`ArticleExtractor.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/ArticleExtractor.kt), [`ArticleReaderRepository.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/ArticleReaderRepository.kt): `MAX_HTML_BYTES = 2.5 MB`, `MAX_IMAGE_BYTES = 1.5 MB`, `inSampleSize` bitmap sampling, `LruCache`, coroutine cancellation. |
| Ad & Tracker Blocking | **Pass** | [`AdBlockEngine.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/AdBlockEngine.kt): Host + tracking-path blocklist; never blocks main-frame documents; UI thread updates posted safely via `view?.post`. |
| Notifications, WorkManager & FGS | **Pass** | [`LiveSyncForegroundService.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/worker/LiveSyncForegroundService.kt), [`NewsSyncWorker.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/worker/NewsSyncWorker.kt): `onTimeout()` stops cleanly (`START_NOT_STICKY`), `POST_NOTIFICATIONS` checked, worker skips if FGS is active. |

---

## 4. Security Findings

- **Manifest & Components (`AndroidManifest.xml` & `aapt2 dump xmltree`):**
  - Permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` (plus WorkManager's `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`).
  - `MainActivity` (`exported="true"`, `LAUNCHER` only, no custom deep-link `VIEW` filters); `LiveSyncForegroundService` (`exported="false"`, `foregroundServiceType="dataSync"`).
  - `android:usesCleartextTraffic="false"`, `android:allowBackup="false"`, and (newly added) `android:dataExtractionRules="@xml/data_extraction_rules"`.
  - Release APK is non-debuggable (`android:debuggable` absent).
- **WebView Security (`InAppArticleReader.kt`):**
  - `javaScriptEnabled = false` by default, `domStorageEnabled = jsEnabled`, `allowFileAccess = false`, `allowContentAccess = false`, `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`, `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW`, `safeBrowsingEnabled = true`, third-party cookies disabled, downloads blocked, no `@JavascriptInterface`.
  - `shouldOverrideUrlLoading` enforces `ArticleUrlPolicy.isAllowedInAppUrl` (`https://` only); `onReceivedSslError` calls `handler?.cancel()`.
- **XML / XXE & Untrusted Input:**
  - `RssNewsParser` disables `doctype-decl`, external general/parameter entities, external DTDs, XInclude, and entity expansion.
  - `ArticleExtractor` strips `<script>`, `<iframe>`, `<svg>`, `<form>`, and ad containers and extracts plain text only.
- **PendingIntent & Secrets:**
  - `NotificationHelper` uses `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE` with explicit `ComponentName` intents; no sensitive data in notifications.
  - Secret scan (`rg` across `app/src/` and `gradle/`) and `Log.`/`println(` scan returned **0** matches.

---

## 5. Dependency Scan Results

- Executed live batch query against `https://api.osv.dev/v1/querybatch` for all **137** unique Maven artifacts resolved in `:app:releaseRuntimeClasspath` (including `org.jsoup:jsoup:1.23.2`, `com.squareup.okhttp3:okhttp:4.12.0`, `androidx.work:work-runtime-ktx:2.9.1`).
- **Result:** `OSV vulns found: []` (**0 confirmed vulnerabilities**).

---

## 6. GitHub Repository Hygiene Findings

- **`.gitignore`:** Updated to ignore `*.apk`, `*.aab`, `*.p12`, `*.pfx`, `*.pem`, `*.key`, `.env`, `.env.*`, and `google-services.json` alongside existing `*.jks` and `*.keystore`.
- **Tracked Binary Artifact (Unresolved Blocker for Clean Repo):** `releases/app-debug.apk` is currently tracked in Git (`git ls-files`). No history rewrite or `git rm` was executed during this audit.

---

## 7. Fixes Implemented

| Severity | Issue | Fix |
|---|---|---|
| **Medium** | `.gitignore` lacked rules for APKs, AABs, `.env`, and private key formats. | Updated [`.gitignore`](file:///home/antigravity/LiveImpactNews/.gitignore). |
| **Low** | Android 12+ (`API 31+`) lacked `android:dataExtractionRules` (`lintDebug` `DataExtractionRules` warning). | Added [`data_extraction_rules.xml`](file:///home/antigravity/LiveImpactNews/app/src/main/res/xml/data_extraction_rules.xml) and wired `android:dataExtractionRules` in [`AndroidManifest.xml`](file:///home/antigravity/LiveImpactNews/app/src/main/AndroidManifest.xml#L13). |

---

## 8. Remaining Unresolved Issues

1. **Unsigned Release APK:** No release keystore is configured in the build environment; `app-release-unsigned.apk` cannot be installed on Android devices without signing.
2. **Tracked Debug APK in Git:** `releases/app-debug.apk` is still tracked in Git (`git rm --cached releases/app-debug.apk` recommended before tagging/releasing).
3. **Non-Security Lint Warnings:** `OldTargetApi`, `AndroidGradlePluginVersion`, `GradleDependency`, and `UseTomlInstead` (`org.json:json:20240303`).
4. **No Physical-Device Verification:** Runtime UI, WebView rendering, live RSS/Market Watch network responses, and Android 15 foreground service behavior have not been executed on a physical device or emulator.

---

## 9. Test Results

- `./gradlew testDebugUnitTest`: **61/61 passed** (`0` failures, `0` errors, `0` skipped) across 8 test suites (`ImpactClassifierTest`: 18, `ImpactClassifierAdversarialTest`: 16, `ArticleExtractorTest`: 7, `RssNewsParserTest`: 7, `KeralaNewsRepositoryTest`: 5, `AdBlockEngineTest`: 3, `ArticleUrlPolicyTest`: 3, `MarketQuoteParserTest`: 2).
- `./gradlew lintDebug`: **Passed** (`0` errors).
- `./gradlew lintVitalRelease`: **Passed** (`0` errors).

---

## 10. Debug & Release Build Results

- `./gradlew clean testDebugUnitTest lintDebug assembleDebug assembleRelease --no-daemon --max-workers=2`: **BUILD SUCCESSFUL**.
- **Debug APK:** [`LiveImpactNews-debug.apk`](file:///home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/3ecfc113-6ea9-4758-8648-b824a495253a/LiveImpactNews-debug.apk)  
  - SHA-256: `fa90400e950fe259159c087cd037448b51f3f5eab14ae3c963a432892b252855`
- **Release APK:** [`app-release-unsigned.apk`](file:///home/antigravity/LiveImpactNews/app/build/outputs/apk/release/app-release-unsigned.apk) (`1,760,873` bytes, R8-minified + resource-shrunk)  
  - SHA-256: `85d7f7f7baeeec6e918e1dfa594c92e5f25c9d3b7be65319455138c1b78f7c21`

---

## 11. APK Signing Status

- Verified via `apksigner verify --verbose app/build/outputs/apk/release/app-release-unsigned.apk`:
  - **`DOES NOT VERIFY`** (`ERROR: Missing META-INF/MANIFEST.MF`).
- The release APK is **unsigned** and must be signed with a private release keystore before distribution.

---

## 12. Physical-Device Testing Status

- **Not performed.** No Android physical device or emulator is attached in this environment. Follow [`DEVICE_TESTING_GUIDE.md`](file:///home/antigravity/LiveImpactNews/DEVICE_TESTING_GUIDE.md) on a physical Android device before public release.

---

## 13. Final Release Recommendation

**Conditional Go (Not Yet Ready for Public Binary Release Until Blockers Are Cleared):**
The codebase, WebView hardening, XML/HTML sanitization, dependency hygiene (**0** OSV CVEs across 137 artifacts), unit tests (**61/61**), and R8 release build pass automated verification. Before pushing a public GitHub release:
1. Remove `releases/app-debug.apk` from Git tracking (`git rm --cached releases/app-debug.apk`).
2. Sign `app-release-unsigned.apk` with your private release keystore and verify with `apksigner`.
3. Complete physical-device smoke testing per `DEVICE_TESTING_GUIDE.md`.
