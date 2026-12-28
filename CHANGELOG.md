# Changelog

## [1.3.0] — 2026-12-28

### New Features
- Added optional **Live Background Notification** (`LiveSyncForegroundService`, `foregroundServiceType="dataSync"`) in **Settings & Live Sources** to keep live news and Market Watch prices updating while minimized, with a **Stop Live Sync** action in the notification shade.
- Marked `60s (Rec)` as the recommended default polling interval while preserving `30s`, `5m`, and `Manual`.

### Android 15 & Stability Hardening
- Implemented `Service.onTimeout(startId, fgsType)` and `START_NOT_STICKY` in `LiveSyncForegroundService` to comply with Android 15's 6-hour `dataSync` background limit without ANRs or restart loops.
- Removed automatic foreground service start from `NewsViewModel.init()` so the service starts only via explicit user interaction.
- Added `POST_NOTIFICATIONS` permission verification on Android 13+ before starting `LiveSyncForegroundService`.
- Added `Mutex` + 5-second request coalescing in `LiveNewsRepository` and `MarketWatchRepository`, and skipped redundant `NewsSyncWorker` runs while `LiveSyncForegroundService` is active.
- Added [FOREGROUND_SERVICE_REVIEW.md](FOREGROUND_SERVICE_REVIEW.md), [FINAL_RUNTIME_QA_REPORT.md](FINAL_RUNTIME_QA_REPORT.md), and [FINAL_SECURITY_REPORT_v1.3.0.md](FINAL_SECURITY_REPORT_v1.3.0.md).

## [1.2.1] — 2026-12-28
- Enabled R8 minification & resource shrinking, set `android:allowBackup="false"`, added `https`/`http` URL validation + **Unencrypted HTTP Link** warning dialog, restricted custom feeds to `https://`, hardened XML parsing (`MAX_XML_CHARS = 2_500_000`, `MAX_ITEMS_PER_FEED = 100`), capped Market Watch reads at `512 KB`, and fixed CNBC no-seconds `<pubDate>` parsing.

## [1.2.0] — 2026-12-28
- Added **Market Watch** live ticker strip and **All Markets** sheet for Bitcoin, Gold (`XAU/USD`), Silver (`XAG/USD`), S&P 500, NASDAQ, NIFTY 50, NVDA, AAPL, MSFT, and TSLA.

## [1.1.1] — 2026-12-28
- Replaced the `LIVE` pill with a tappable blinking green LED indicator (`BlinkingGreenLight`).

## [1.1.0] — 2026-12-28
- Switched `ImpactClassifier` to regex word boundaries with de-escalation dampening; added continuous TTS briefing queue, notification deep-linking, source health, custom feeds, and Compose performance improvements.

## [1.0.0] — 2026-12-28
- Initial release of Live Impact News.
