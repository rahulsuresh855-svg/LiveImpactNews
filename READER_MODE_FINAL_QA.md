# Final Reader Mode Integration QA — Live Impact News

**Date:** 2026-12-29  
**Version:** `1.3.0` (`versionCode = 6`, `com.liveimpact.news`)  
**Parser:** `org.jsoup:jsoup:1.23.2` (`0` OSV CVEs across `177` release artifacts)  
**Environment:** Remote Linux VM (`adb devices`: **0 devices/emulators attached**)

---

## 1. Automated Host Tests & Build Verification (Executed & Passed)

| Check | Command / Tool | Result |
|---|---|---|
| **Unit Tests** | `./gradlew testDebugUnitTest` | **PASSED** (`27/27` tests across `ArticleExtractorTest`, `AdBlockEngineTest`, `ArticleUrlPolicyTest`, `ImpactClassifierTest`, `RssNewsParserTest`, `MarketQuoteParserTest`) |
| **Android Lint** | `./gradlew lintDebug` & `lintVitalRelease` | **PASSED** (`0` errors) |
| **Release Build** | `./gradlew assembleRelease` | **PASSED** (`app-release-unsigned.apk`, `1.7 MB`, R8-minified, `application-debuggable` absent) |
| **Manifest & Permissions** | `aapt2 dump badging` | `com.liveimpact.news`, `versionCode=6`, `versionName=1.3.0`, `targetSdk=35`, no new permissions added |

---

## 2. Live Publisher & Extraction Testing (VM Network Probe vs. Unit Tests)

- **Live Publisher HTTP Probe (Executed from VM)**:
  - **BBC** (`https://www.bbc.co.uk/news/articles/cm4gg0p7ljnyo?...`): `HTTP 200`, `438,089 bytes`, `83 ms` fetch time.
  - **CNBC** (`https://www.cnbc.com/2026/12/29/what-2027-has-in-store-for-prediction-markets.html`): `HTTP 200`, `773,666 bytes`, `297 ms` fetch time.
  - **Al Jazeera** (`https://www.aljazeera.com/news/2026/12/29/argentina-raises-price-of-golden-passport-offering-investors-citizenship?...`): `HTTP 200`, `213,170 bytes`, `96 ms` fetch time.
  - **The Guardian** (`https://www.theguardian.com/world`): `HTTP 403` (`111 ms`) — anti-bot check on bare datacenter client.
  - **NPR** (`https://www.npr.org/...`): `HTTP 403` — anti-bot check on bare datacenter client.
  - **Reuters** (`https://www.reuters.com/world/`): `HTTP 401` (`97 ms`) — anti-bot protection.
- **Extraction Verification (Automated Unit Tests)**:
  - Verified JSON-LD / OpenGraph / semantic `<article>` extraction (`headline`, `author`, `datePublished`, `og:image`, embedded `<figure>`/`<img>`), ad/nav/newsletter/related-article removal, paywall detection (12-word preview floor without bypassing), malformed HTML, oversized HTML (> 3M chars), and 400-level deeply nested namespaced XML.
  - **Fallback Behavior**: Publishers returning `HTTP 401/403` or JS-only shells trigger `ArticleFallbackCard` with the RSS summary and **Retry**, **Web View**, and **Browser** buttons.

---

## 3. Ad Blocking, WebView Security & Performance (Code-Verified vs. Device Required)

| Area | Automated / Static Verification | Physical-Device Testing Required |
|---|---|---|
| **Ad Blocking (`AdBlockEngine`)** | `AdBlockEngineTest` verified blocking of `doubleclick.net`, `googlesyndication.com`, `google-analytics.com`, `taboola.com`, `outbrain.com`, `connect.facebook.net`, `scorecardresearch.com`, while preserving publisher CDNs (`ichef.bbci.co.uk`, `i.guim.co.uk`, `image.cnbcfm.com`, `media.npr.org`) and main-frame URLs. | Verify live `Blocked: N` counter and `Disable Ad & Tracker Blocker` overflow toggle in **Web** mode on an Android device. |
| **WebView Security (`InAppArticleReader.kt`)** | Confirmed `javaScriptEnabled = false` by default, zero `addJavascriptInterface`, `safeBrowsingEnabled = true`, `allowFileAccess = false`, `allowContentAccess = false`, `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`, `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW`, `CookieManager.setAcceptThirdPartyCookies(false)`, `setDownloadListener` blocking, `onReceivedSslError` -> `handler?.cancel()`, and `shouldOverrideUrlLoading` enforcing `ArticleUrlPolicy.isAllowedInAppUrl()` (`https://` only). | Verify runtime SSL error fallback, malicious redirect blocking, and Back navigation in WebView on-device. |
| **Performance & Caching** | `ArticleReaderRepository` uses `LruCache(25)` for extracted articles, `LruCache(12)` for downsampled `ImageBitmap`s (`1.5 MB` cap), `2.5 MB` HTML cap, and `invokeOnCancellation { call.cancel() }` on reader close. | Measure real-device extraction latency, memory footprint (`dumpsys meminfo`), and rotation/lifecycle behavior on Android 15. |

---

## 4. Final Sign-Off

- **Host Automated QA (Tests, Lint, Release Build, CVE Scan)**: **PASS**
- **Physical-Device & Live WebView QA**: **PENDING** (awaiting your approval to build/sign or publish a new GitHub release after device verification).
