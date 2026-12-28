# Changelog

## [1.3.0] — 2026-12-28
- Added optional **Live Background Notification** (`LiveSyncForegroundService`, `foregroundServiceType="dataSync"`) in **Settings & Live Sources** to keep the live news feed and Market Watch prices updating continuously while the app is minimized, with a **Stop Live Sync** action in the notification shade.

## [1.2.1] — 2026-12-28

### Security & Stability Hardening
- Enabled R8 code minification and resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) for release builds with explicit `AndroidViewModel` and `CoroutineWorker` keep rules in `app/proguard-rules.pro`.
- Set `android:allowBackup="false"` in `AndroidManifest.xml`.
- Validated external article URL schemes (`https`/`http` only) in `RssNewsParser` and `openUrlInBrowser()`, and added an **Unencrypted HTTP Link** confirmation dialog before opening `http://` links.
- Restricted custom RSS/Atom feeds to `https://` in UI and `NewsViewModel`.
- Hardened `RssNewsParser` XML parsing with defense-in-depth XXE flags, `MAX_XML_CHARS = 2_500_000`, and `MAX_ITEMS_PER_FEED = 100`.
- Capped `MarketWatchRepository` response reads at `512 KB`.
- Added [SECURITY_AUDIT_REPORT.md](SECURITY_AUDIT_REPORT.md), [SECOND_ROUND_AUDIT.md](SECOND_ROUND_AUDIT.md), and [FINAL_PRE_RELEASE_REPORT.md](FINAL_PRE_RELEASE_REPORT.md).

### Bug Fixes
- Added no-seconds RFC date formatters (`EEE, dd MMM yyyy HH:mm zzz`) in `RssNewsParser` for CNBC-style `<pubDate>` timestamps.
- Prevented the search keyboard from auto-opening when filtering news from Market Watch.

## [1.2.0] — 2026-12-28
- Added **Market Watch** live ticker strip and **All Markets** bottom sheet for Bitcoin (`BTC`), Gold (`XAU/USD`), Silver (`XAG/USD`), S&P 500, NASDAQ, NIFTY 50, NVDA, AAPL, MSFT, and TSLA.

## [1.1.1] — 2026-12-28
- Replaced the `LIVE` pill with a tappable blinking green LED indicator (`BlinkingGreenLight`) in the top bar.

## [1.1.0] — 2026-12-28
- Switched `ImpactClassifier` to regex word boundaries with de-escalation dampening.
- Added continuous High-Impact TTS audio briefing queue, notification deep-linking, source health tracking, custom feeds, per-feed cache merge, and Compose performance/contrast improvements.

## [1.0.0] — 2026-12-28
- Initial release of Live Impact News with live RSS feeds, High/Mid/Low impact classification, 60-word briefs, TTS listen, bookmarks, and WorkManager background alerts.
