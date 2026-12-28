# Final Pre-Release Verification Report — Live Impact News

**Date:** 2026-12-28  
**Package:** `com.liveimpact.news`  
**Version Code:** `5`  
**Version Name:** `1.2.1`  
**Release Artifact:** `app/build/outputs/apk/release/app-release-unsigned.apk` (1.5 MB)

---

## 1. Verified Pre-Release Checklist (Host & Static/Build Evidence)

| # | Check | Status | Evidence |
|---|---|---|---|
| 1 | **Previous security fixes present** | **Verified** | Confirmed in source: `allowBackup="false"`, `usesCleartextTraffic="false"` (`AndroidManifest.xml`), `isSafeWebUrl` + XXE flags + `MAX_XML_CHARS = 2_500_000` + `MAX_ITEMS_PER_FEED = 100` (`RssNewsParser.kt`), `MAX_QUOTE_BYTES = 512 KB` (`MarketWatchRepository.kt`), `pendingHttpUrl` confirmation dialog (`LiveNewsScreen.kt`), and `https://`-only `addCustomFeed` (`NewsViewModel.kt`). |
| 2 | **Release manifest & merged permissions** | **Verified** | Inspected `processReleaseMainManifest/AndroidManifest.xml` and `aapt2 dump badging`: only `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS` (declared) + WorkManager's `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, and AndroidX `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (`signature`). `MainActivity` (`MAIN`/`LAUNCHER`, `singleTop`) is the only unpermissioned exported component. |
| 3 | **Release APK is non-debuggable** | **Verified** | `aapt2 dump badging` on `app-release-unsigned.apk` shows `application-debuggable` is absent. |
| 4 | **R8 & resource shrinking configuration** | **Verified** | `app/build.gradle.kts` sets `isMinifyEnabled = true` and `isShrinkResources = true` in `release`. `minifyReleaseWithR8` and `shrinkReleaseRes` ran, producing `mapping.txt` and a 1.5 MB APK (vs. 17.5 MB debug). |
| 5 | **ProGuard rules inspection** | **Verified** | `app/proguard-rules.pro` contains only two narrow `-keepclassmembers` rules for `AndroidViewModel(Application)` and `CoroutineWorker(Context, WorkerParameters)` constructors — no broad `-keep class **` rules. |
| 6 | **No secrets, debug endpoints, or test configs** | **Verified** | `rg` scan across `app/src/main/` for `api_key`, `apikey`, `secret`, `password`, `bearer `, `-----BEGIN`, `localhost`, `127.0.0.1`, and `10.0.2.2` returned zero matches. `androidx.ui.tooling` is scoped to `debugImplementation`. |
| 7 | **All network requests use HTTPS** | **Verified** | All 6 default RSS feeds (`LiveNewsRepository.kt`) and the Yahoo Finance quote endpoint (`MarketWatchRepository.kt`) use `https://`. Custom feeds require `https://` in UI and ViewModel. `usesCleartextTraffic="false"` blocks cleartext in-app traffic. |
| 8 | **External HTTP links require explicit confirmation** | **Verified** | `LiveNewsScreen.kt` intercepts `http://` article URLs in `onOpenExternal` via `pendingHttpUrl` and presents an `Unencrypted HTTP Link` `AlertDialog` (**Cancel** / **Open Anyway**). Non-`http(s)` schemes are blocked by both `RssNewsParser.isSafeWebUrl()` and `openUrlInBrowser()`. |
| 9 | **APK package name, versionCode & versionName** | **Verified** | `output-metadata.json` and `aapt2 dump badging` confirm `applicationId = "com.liveimpact.news"`, `versionCode = 5`, `versionName = "1.2.1"`, `minSdk = 26`, `targetSdk = 35`. |
| 10 | **Release APK signing readiness** | **Verified (Tooling Ready)** | `zipalign -c -v 4 app-release-unsigned.apk` passed (`Verification succesful`). `/opt/android-sdk/build-tools/35.0.0/apksigner` is available to sign and verify once a private release keystore is supplied. No keystore or password was generated or committed. |

---

## 2. Automated Checks Summary

- **Unit Tests (`./gradlew testDebugUnitTest`)**: `14/14` passing (`ImpactClassifierTest`, `RssNewsParserTest`, `MarketQuoteParserTest`).
- **Release Build & Lint (`./gradlew assembleRelease`)**: Succeeded with `lintVitalRelease` passing.
- **Dependency CVE Check**: `176` release runtime Maven artifacts queried against `api.osv.dev/v1/querybatch` (`0` known CVEs).

---

## 3. Tests Requiring a Physical Android Device (Not Yet Performed)

Full release readiness is **NOT** declared until the following are executed on a physical Android device (or emulator) using the **signed** release APK:

1. **Release Signing & Verification**:
   ```bash
   apksigner sign --ks <your-release-keystore.jks> --out app-release-signed.apk app/build/outputs/apk/release/app-release-unsigned.apk
   apksigner verify --verbose app-release-signed.apk
   ```
2. **R8 Runtime Smoke Test**: Verify `NewsViewModel`, `NewsSyncWorker`, `OkHttp`, `Org.json`, and Jetpack Compose UI run without `ClassNotFoundException` or missing-method errors under R8 minification.
3. **Background Sync & Notification Deep-Linking**: Verify `WorkManager` 15-minute periodic sync, Android 13+ `POST_NOTIFICATIONS` prompt, and tapping a High Impact notification opens `ArticleDetailSheet` for the alerted story.
4. **Live UI & Audio Playback**: Verify Market Watch live prices, TTS audio briefing queue (`MainActivity` `TextToSpeech`), `Unencrypted HTTP Link` dialog, and offline cache fallback.
