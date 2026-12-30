# Device Testing Guide — Live Impact News v1.4.0

**Version:** `1.4.0` (`versionCode = 7`)  
**Package:** `com.liveimpact.news`  
**Debug APK:** `app/build/outputs/apk/debug/app-debug.apk`

Install on a test phone via `adb install -r app/build/outputs/apk/debug/app-debug.apk` (or sideload from device storage).

---

## Checklist (12 Controlled Device Test Cases)

### 1. Article Extraction
- Open headlines from **BBC**, **CNBC**, **Al Jazeera**, and **Tech & HN**.
- **Expected**: Headline, author (when present), publication date, estimated read time, and clean body paragraphs render in **Clean Reader** without nav bars, cookie banners, newsletter popups, or related-article sidebars.

### 2. Clean Reader Mode
- Adjust font size in the `⋮` overflow menu (**Smaller / Larger**, `14sp–24sp`).
- Scroll down and verify the top **reading progress bar** advances smoothly.
- Test **Listen (TTS)**, **Bookmark**, **Copy Article Link**, **Share Article**, and **Reload Article**.

### 3. Original WebView Mode
- Tap the **Reader / Web** chip in the reader top bar to switch to **Web** mode.
- **Expected**: Original publisher page loads inside the app; **Reader** chip switches back to Clean Reader.
- Verify **No JavaScript** is default (`Enable JavaScript` in `⋮` menu can be toggled if a page requires JS).

### 4. Advertisement Blocking
- In **Web** mode on an ad-heavy publisher page, verify ad banners and third-party tracker scripts are suppressed while article text and publisher images remain intact.
- Open the `⋮` menu -> **Disable Ad & Tracker Blocker**, reload, and confirm normal ad/tracker requests resume.

### 5. Blocked Request Counter
- In **Web** mode, observe the top-bar badge (`Blocked: N`).
- **Expected**: `N` increments as ad/tracker subresources are intercepted; toggling AdBlock OFF changes the badge to `AdBlock: OFF`.

### 6. Dark & Light Reading Themes
- Toggle **AMOLED Dark Mode** in **Settings & Live Sources** (`⚙`).
- Open Clean Reader and WebView in both **Dark** and **Light** modes.
- **Expected**: Clean Reader typography, cards, top bar, and WebView background/algorithmic darkening match the selected theme without blinding white flashes.

### 7. Article Images
- Open articles with a cover image (`og:image`) and inline `<figure>`/`<img>` images.
- **Expected**: Images load cleanly with captions, and broken/blocked images fail gracefully without crashing or showing `1x1` tracking pixels.

### 8. Back Navigation
- In **Web** mode, tap a link on the page to navigate forward, then press the Android **Back** button/gesture.
- **Expected**: Navigates back inside WebView history first; pressing Back at the root closes the reader and returns to the news feed without opening duplicate reader screens.

### 9. Offline Fallback
- Turn on **Airplane Mode** and tap an uncached article.
- **Expected**: Clean Reader displays the fallback card with the RSS summary, error message, and **Retry / Web View / Browser** buttons without crashing. Previously opened articles in the same session load from `LruCache`.

### 10. Malicious Redirect Protection
- Verify non-`https://` links (e.g., `javascript:`, `file:`, `content:`, `intent:`) are rejected by `ArticleUrlPolicy` and `shouldOverrideUrlLoading`.
- If an article uses `http://`, verify it is blocked from in-app loading and **Open in Browser** shows the **Unencrypted HTTP Link** confirmation dialog.

### 11. SSL Error Handling
- Navigate to a test page with an invalid/self-signed SSL certificate (e.g., `https://self-signed.badssl.com/` via a custom RSS item or link).
- **Expected**: `onReceivedSslError` cancels the request immediately (`handler?.cancel()`) and displays `"SSL certificate verification failed. Connection cancelled for your safety."` — never bypasses the error.

### 12. Battery & Memory Behavior
- Enable **Live Background Notification** (`60s (Rec)` default), minimize the app, and lock the screen for 15–30 minutes.
- **Expected**: Silent ongoing notification updates with `BTC`/`XAU` prices and sync time; **Stop Live Sync** stops all polling cleanly.
- Open and close 10+ large articles and rotate the screen; monitor memory via Android Studio Profiler or `adb shell dumpsys meminfo com.liveimpact.news` to confirm no `WebView` or `Bitmap` memory leaks.
