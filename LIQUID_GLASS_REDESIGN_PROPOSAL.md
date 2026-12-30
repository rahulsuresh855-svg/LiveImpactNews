# Liquid Glass Design System & Redesign Proposal — Live Impact News

**Target App:** Live Impact News (`com.liveimpact.news`, `v1.4.0`, `minSdk = 26`, `targetSdk = 35`)  
**Stack:** Kotlin `2.0.20`, Jetpack Compose (BOM `2024.09.03`), Material 3  
**Status:** Design Proposal (No source code modified)

---

## 1. Skill Inspection Results

An inspection of the available agent skills (`list_skills`) and environment (`which android`) showed:

- **Available:** `android-cli` (covers Android SDK/AVD management, `android layout`/`screen` inspection, and `android skills`, though the `android` CLI binary is not installed in this VM).
- **Not present in skill registry:** No pre-installed **UI/UX Pro Max**, **Compose Motion**, or **Android Accessibility** skills exist in the current environment.
- **Native Kotlin + Jetpack Compose Implementation Strategy:**
  - Build natively on your existing **Material 3 + Jetpack Compose** stack (`Compose BOM 2024.09.03`), without SwiftUI-only patterns or unnecessary third-party UI libraries.
  - Use Compose `graphicsLayer`, `Brush`, `Spring` physics, `ModalBottomSheet`, `WindowInsets`, and `semantics` to achieve a responsive, accessible Liquid Glass aesthetic across Android 8.0–15 (API 26–35).

---

## 2. Liquid Glass Design System

### A. Selective Glass & Performance Rules
- **Selective application:** Apply frosted glass **only** to floating chrome, navigation bars, mini-players, bottom sheets, filter/ticker strips, and modal overlays. Do **not** apply real-time blur to every scrolling `NewsArticleCard` inside `LazyColumn` (prevents GPU overdraw and frame drops).
- **API 26–35 Compatibility (`minSdk = 26`):**
  - **API 31+ (Android 12+):** Use `RenderEffect.createBlurEffect` / `BlurEffect` via `Modifier.graphicsLayer` on bounded overlay/chrome layers where appropriate, paired with translucent tinting.
  - **API 26–30:** Automatic fallback to high-craft frosted tinting (layered translucent fill + subtle specular sheen gradient + `1.dp` luminous hairline border) with zero runtime crashes.
- **Contrast & Accessibility:**
  - Maintain WCAG AA contrast (`>= 4.5:1` for body text, `>= 3:1` for large text and icons) via tinted backing scrims behind text on glass.
  - Enforce minimum `48.dp` touch targets on all interactive controls, add `semantics` labels on custom pills and indicators, keep layouts safe for system font scaling (no fixed-height text clipping), and respect reduced-motion preferences (skip or shorten spring/pulse animations when system animator scale is `0`).

### B. Core Design Tokens ([Theme.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/Theme.kt) + proposed `LiquidGlass.kt`)

| Token Category | Dark Mode | Light Mode | Purpose |
|---|---|---|---|
| **Ambient Canvas** | `#050914` → `#0B1324` vertical/radial depth | `#F2F6FC` → `#E6EEF9` soft daylight depth | Gives translucent glass surfaces visible depth |
| **`glassChrome`** | Translucent obsidian (`alpha 0.72`) + specular sheen | Translucent frost (`alpha 0.78`) + specular sheen | Floating top bar, bottom navigation pill, `BriefingMiniPlayer` |
| **`glassElevated`** | Deep slate glass (`alpha 0.84`) | Frosted alabaster (`alpha 0.88`) | Bottom sheets, settings sheet, banners, dialogs |
| **`glassCard`** | Tonal dark surface (`alpha 0.78`) | Crisp translucent white (`alpha 0.85`) | `NewsArticleCard` and Market Watch tiles (no per-card blur) |
| **Luminous Border** | `1.dp` `Brush.linearGradient` (`white @ 0.26` → `white @ 0.05`) | `1.dp` `Brush.linearGradient` (`white @ 0.85` → `slate @ 0.14`) | Subtle glass edge refraction |
| **Impact & Live Accents** | Preserved `HighImpactColor`, `MidImpactColor`, `LowImpactColor`, `LiveGreen` | Preserved high-contrast light variants (`HighImpactTextLight`, etc.) | Semantic impact and live-status clarity |

### C. Typography & Motion
- **Typography:** Preserve `EditorialTypography` in [Theme.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/Theme.kt) and add `fontFeatureSettings = "tnum"` (tabular numerals) for Market Watch prices, percentage deltas, and sync countdowns so live numbers never jitter.
- **Motion & Springs:**
  - `GlassSpringSnappy` (`dampingRatio = 0.78f`, `stiffness = 480f`) for pill selection, press-scale (`0.97f`), and filter chip transitions.
  - `GlassSpringGentle` (`dampingRatio = 0.85f`, `stiffness = 280f`) for bottom sheets, banners, and `BriefingMiniPlayer` entrance/exit.

---

## 3. Screen-by-Screen Redesign Proposal

| # | Area | Current Implementation | Proposed Liquid Glass Redesign |
|---|---|---|---|
| **1** | **Home News Feed** ([LiveNewsScreen.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/LiveNewsScreen.kt)) | Solid `Surface` top header, `ImpactSummaryBar`, `CategoryFilterRow`, `NewsArticleCard` list. | • Layered ambient canvas behind the feed.<br>• **Floating Glass Top Header** with refined `BlinkingGreenLight` (soft radial halo pulse), tabular sync countdown, and glass action pills.<br>• **Glass Filter Pills** (`ImpactSummaryBar` & `CategoryFilterRow`) with animated spring selection.<br>• **Tonal Glass `NewsArticleCard`** with `1.dp` luminous border, crisp impact accent bar, press-scale micro-interaction, and high-contrast typography. |
| **2** | **Market Watch** (`MarketWatchStrip` & `MarketWatchSheet` in [LiveNewsScreen.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/LiveNewsScreen.kt)) | Horizontal ticker strip + modal sheet for BTC, XAUUSD, Silver, and major stocks. | • **Frosted Ticker Strip** with glass pills, tabular numerals, and emerald/crimson delta badges.<br>• **`MarketWatchSheet`** upgraded to a translucent glass `ModalBottomSheet` with a luminous drag handle, grouped asset cards, and smooth spring refresh transitions. |
| **3** | **Article Reader** (`InAppArticleReaderDialog` & `SecureArticleWebView` in [InAppArticleReader.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/InAppArticleReader.kt)) | Full-screen dialog with top bar, progress indicator, WebView/Reader toggle, and action buttons. | • **Floating Glass Top Chrome** over scrollable content with a thin luminous loading progress bar.<br>• **Floating Glass Bottom Action Pill** (Back, Reader/Web toggle, AdBlock counter badge, Share, Open in Browser) with edge-to-edge `WindowInsets` padding.<br>• All WebView security settings (Safe Browsing, JS off by default, scheme blocking, SSL error cancel, no JS interfaces) remain unchanged. |
| **4** | **Clean Reader Mode** (`CleanReaderBody`, `ArticleExtractingSkeleton`, `ArticleFallbackCard` in [InAppArticleReader.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/InAppArticleReader.kt)) | Clean editorial layout with font size controls, cover image, and loading skeleton. | • **Glass Metadata Header Card** (source, author, date, reading progress) above a clean, high-contrast editorial reading column.<br>• **Floating Glass Font-Size & Theme Popover Pill**.<br>• **Luminous Shimmer Skeleton** (`ArticleExtractingSkeleton`) and glass-styled `ArticleFallbackCard` for paywalled or failed extractions. |
| **5** | **Settings** (`SettingsDialog` in [LiveNewsScreen.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/LiveNewsScreen.kt)) | Standard `AlertDialog` with toggles, refresh interval, and custom RSS feeds. | • Upgrade to a **Frosted Glass `ModalBottomSheet`** with grouped glass sections:<br>  1. Appearance & Reading (Dark/Light theme)<br>  2. Live Sync & Alerts (Refresh interval pills, High-Impact Alerts, Live Background Notification)<br>  3. Custom HTTPS Feeds (preserving existing `https://` validation). |
| **6** | **Navigation & Bottom Sheets** ([LiveNewsScreen.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/LiveNewsScreen.kt)) | `ArticleDetailSheet`, `BriefingMiniPlayer`, `MarketWatchSheet`, `SettingsDialog`. | • **Floating Glass `BriefingMiniPlayer`** docked above the bottom inset with spring entrance/exit and `48.dp` playback controls.<br>• Unified **Glass `ModalBottomSheet`** styling with `1.dp` luminous top-edge rim and dimmed scrim behind sheets. |
| **7** | **Notifications & Interactive Controls** ([LiveNewsScreen.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/LiveNewsScreen.kt), [NotificationHelper.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/worker/NotificationHelper.kt)) | In-app status/error banners, bookmark/TTS buttons, system notifications (`LiveSyncForegroundService` & high-impact alerts). | • **In-App Floating Glass Banners** for network/status messages with spring slide-in and tap/swipe dismiss.<br>• **Interactive Controls:** Tactile press-scale (`0.97f`) and clear visual feedback on bookmark, TTS speak, and filter chips.<br>• **System Notifications:** Preserve existing `NotificationHelper` channels, `PendingIntent.FLAG_IMMUTABLE`, silent ongoing `LiveSyncForegroundService` (`dataSync`), and "Stop Live Sync" action without altering security or Android 15 behavior. |

---

## 4. Preserved Functionality & Security Guarantees

- **Zero changes** to `NewsViewModel` state/logic, `LiveNewsRepository`, `MarketWatchRepository`, `ArticleExtractor`, `AdBlockEngine`, `ArticleUrlPolicy`, `RssNewsParser`, `LiveSyncForegroundService`, `NewsSyncWorker`, or `AndroidManifest.xml` permissions and security settings.
