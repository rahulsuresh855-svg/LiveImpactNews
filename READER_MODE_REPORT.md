# Clean Reader + Ad Blocker Report — Live Impact News

**Date:** 2026-12-29  
**Components:** `InAppArticleReader.kt`, `ArticleExtractor.kt`, `ArticleReaderRepository.kt`, `AdBlockEngine.kt`, `ArticleUrlPolicy.kt`, `ReaderModels.kt`  
**Parser:** `org.jsoup:jsoup:1.23.2` (CVE-2026-75140 & CVE-2026-71497 resolved)

---

## 1. Architecture & Features Implemented

- **Clean Reader Mode (`ArticleExtractor` + `ArticleReaderRepository`)**:
  - Fetches original `https://` article HTML via shared `OkHttpClient` (`2.5 MB` response cap, `text/html` / `application/xhtml+xml` validation, coroutine-cancellable).
  - Extracts structured metadata (`JSON-LD` `NewsArticle` / `Article`, `og:title`, `og:image`, `article:published_time`, `author`) and semantic body containers (`[itemprop=articleBody]`, `article`, publisher body classes) with a readability-style paragraph/link-density heuristic fallback.
  - Strips `<script>`, `<style>`, `<iframe>`, `<nav>`, `<aside>`, `<footer>`, ad banners, newsletter signups, social widgets, and related-article blocks, rendering clean native Jetpack Compose serif typography (`14sp–24sp` adjustable), cover/embedded images (`1.5 MB` cap, downsampled), and scroll reading progress.
- **Webpage Mode + Local Ad & Tracker Blocker (`AdBlockEngine`)**:
  - Toggleable **Reader / Web** chip in the reader top bar.
  - `WebViewClient.shouldInterceptRequest()` blocks known ad networks, analytics beacons, and social tracking pixels (`AdBlockEngine`, 68+ curated domains + tracking path patterns), showing a live `Blocked: N` indicator and an overflow option to disable blocking for compatibility testing.
- **Reader Actions**: Back navigation (`BackHandler` -> WebView history or close), Reload, Text Size (`A-` / `A+`), Listen (TTS), Bookmark, Copy Link, Share, and Open Original Website.

---

## 2. Extraction & Publisher Testing Results

- **Unit Test Suite (`./gradlew testDebugUnitTest`)**: **23/23 tests passed** across:
  - `ArticleExtractorTest`: BBC-style semantic HTML + JSON-LD extraction, Reuters-style paywall detection (without bypassing), Guardian-style unsafe image & 1x1 pixel filtering, malformed HTML, and non-HTTPS rejection.
  - `AdBlockEngineTest`: Verified blocking of `doubleclick.net`, `googlesyndication.com`, `google-analytics.com`, `taboola.com`, `outbrain.com`, `connect.facebook.net`, `scorecardresearch.com` while preserving publisher CDNs (`ichef.bbci.co.uk`, `i.guim.co.uk`, `image.cnbcfm.com`, `media.npr.org`) and main-frame URLs.
  - `ArticleUrlPolicyTest`: Verified `https://` publisher URLs allowed and `http://`, `javascript:`, `file:`, `content:`, `intent:`, `data:`, `vbscript:` blocked.
- **Live Publisher Reachability (VM `curl` check)**:
  - `https://www.bbc.com/news` -> `HTTP 200`
  - `https://www.aljazeera.com/news/` -> `HTTP 200`
  - `https://www.cnbc.com/world/` -> `HTTP 200`
  - `https://www.theguardian.com/world` -> `HTTP 403` (anti-bot/header check on bare client)
  - `https://www.npr.org/sections/news/` -> `HTTP 403` (anti-bot/header check on bare client)
- **Failed / Partial Extraction Handling**:
  - When a publisher returns `HTTP 403`, a paywall, or a JS-only shell (< 25 words / < 12 words if paywalled), `InAppArticleReaderDialog` displays the RSS summary + error notice with **Retry**, **Web View**, and **Browser** buttons instead of a blank screen.

---

## 3. Ad-Blocking Limitations

- `AdBlockEngine` is a lightweight host + path blocker and **does not** claim complete ad blocking.
- First-party server-stitched ads, dynamic inline DOM ad slots in **Web View** mode, and newly rotated ad domains not in the local list will not be blocked in Webpage mode (whereas **Clean Reader Mode** strips all scripts and ad containers during HTML extraction).

---

## 4. Security Measures Verified

- **WebView Hardening (`InAppArticleReader.kt`)**:
  - `javaScriptEnabled = false` and `domStorageEnabled = false` by default (optional per-session `Enable JavaScript` in overflow menu; **zero** `addJavascriptInterface` calls).
  - `safeBrowsingEnabled = true`, `allowFileAccess = false`, `allowContentAccess = false`, `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`, `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW`.
  - `CookieManager.setAcceptThirdPartyCookies(webView, false)`.
  - `onReceivedSslError` calls `handler?.cancel()` (never `proceed()`).
  - File downloads disabled via `setDownloadListener`.
  - `shouldOverrideUrlLoading` validates all redirects with `ArticleUrlPolicy.isAllowedInAppUrl()` (`https://` only).
- **Extraction Hardening**:
  - `2.5 MB` HTML cap, `1.5 MB` image cap, `Content-Type` check, `Jsoup 1.23.2` plain-text/block extraction (zero remote script execution), and `ArticleUrlPolicy` validation on all cover/embedded image URLs.

---

## 5. Performance & Automated Verification

- **Caching & Lifecycle**: `ArticleReaderRepository` caches up to `25` extracted articles and `12` downsampled `ImageBitmap`s in `LruCache`, cancels in-flight OkHttp calls on reader close, and pauses/destroys `WebView` with `LocalLifecycleOwner`.
- **Automated Checks**: `./gradlew testDebugUnitTest lintDebug assembleRelease` passed (`BUILD SUCCESSFUL`, `23/23` unit tests, `0` lint errors, R8 release APK built). Physical-device UI testing has not been performed on this VM.
