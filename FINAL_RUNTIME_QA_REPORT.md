# Final Runtime-Focused QA Report — Live Impact News v1.3.0

**Date:** 2026-12-28  
**Version:** `1.3.0` (`versionCode = 6`, `com.liveimpact.news`)  
**Environment:** Remote Linux VM (`adb devices`: **0 devices/emulators attached**)

---

## 1. Host-Verified Automated Checks (Executed & Passed)

| Check | Command | Result |
|---|---|---|
| **Unit Tests** | `./gradlew testDebugUnitTest` | **PASSED** (`14/14` tests across `ImpactClassifierTest`, `RssNewsParserTest`, `MarketQuoteParserTest`) |
| **Android Lint** | `./gradlew lintDebug` & `lintVitalRelease` | **PASSED** (`0` errors, `0` code/manifest/Compose warnings) |
| **Release Build** | `./gradlew assembleRelease` | **PASSED** (`app/build/outputs/apk/release/app-release-unsigned.apk`, R8-minified & resource-shrunk) |
| **Device Check** | `adb devices` | **0 devices attached** (no physical device or emulator available in this VM) |

---

## 2. Test Scenarios (Code-Path Verified vs. Physical-Device Required)

> **Important:** Because no Android device or emulator is connected to this VM, **none of the 12 runtime scenarios below have been executed on a physical device**. Table status reflects **static/code-path readiness** vs. **actual device execution**.

| # | Scenario | Code-Path Readiness (Host) | Physical-Device Status |
|---|---|---|---|
| 1 | Start Live Background Notification | Ready: `SettingsDialog` switch calls `NewsViewModel.setLiveNotificationEnabled(true)` -> `LiveSyncForegroundService.start(app)` -> `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_DATA_SYNC)`. | **Not Executed (Requires Device)** |
| 2 | Minimize app & verify polling continues | Ready: `LiveSyncForegroundService` runs `syncLoopJob` on `Dispatchers.IO` independently of `MainActivity` lifecycle. | **Not Executed (Requires Device)** |
| 3 | Lock screen & verify ongoing notification | Ready: `NotificationHelper.buildLiveSyncNotification()` sets `setOngoing(true)`, `IMPORTANCE_LOW`, `setOnlyAlertOnce(true)`. | **Not Executed (Requires Device)** |
| 4 | Verify live news updates appear | Ready: Loop calls `newsRepo.fetchLiveNews()` and updates notification title/body with `highCount`, `HH:mm:ss`, and top headline. | **Not Executed (Requires Device)** |
| 5 | Verify BTC and XAU prices update | Ready: Loop calls `marketRepo.fetchLiveQuotes()` and formats `BTC` and `XAU/USD` into `marketSnippet` in notification body. | **Not Executed (Requires Device)** |
| 6 | Tap Stop Live Sync & verify polling stops | Ready: `ACTION_STOP` `PendingIntent` calls `stopSyncAndSelf()` (`syncLoopJob?.cancel()`, `stopForeground(STOP_FOREGROUND_REMOVE)`, `stopSelf()`) and persists `false`. | **Not Executed (Requires Device)** |
| 7 | Disable and re-enable the service | Ready: Toggle updates `NewsStorage.setLiveBackgroundEnabled()`, calls `stopService()` / `startForegroundService()`, and observes `LiveSyncForegroundService.isRunning`. | **Not Executed (Requires Device)** |
| 8 | Network disconnection and reconnection | Ready: `LiveNewsRepository` / `MarketWatchRepository` fall back to cached items on failure; loop continues and recovers on next interval. | **Not Executed (Requires Device)** |
| 9 | Verify no duplicate notifications | Ready: Fixed `LIVE_SYNC_NOTIFICATION_ID = 9001` updates in-place; High Impact alerts deduplicate via FIFO-ordered `notified_ids_ordered`. | **Not Executed (Requires Device)** |
| 10 | Verify no overlapping network requests | Ready: Both `LiveNewsRepository.fetchLiveNews()` and `MarketWatchRepository.fetchLiveQuotes()` use `Mutex` + 5-second result coalescing. | **Not Executed (Requires Device)** |
| 11 | WorkManager continues scheduled work | Ready: `LiveImpactApp.onCreate()` schedules `NewsSyncWorker` (`15m`, `NetworkType.CONNECTED`, `BackoffPolicy.EXPONENTIAL`), sharing `Mutex`-guarded repos. | **Not Executed (Requires Device)** |
| 12 | Android 15 timeout & `START_NOT_STICKY` | Ready: `onTimeout(startId, fgsType)` clears preference and calls `stopSyncAndSelf()`; `onStartCommand` returns `START_NOT_STICKY`. | **Not Executed (Requires Device)** |

---

## 3. Performance & Power Analysis

- **Network Requests per Minute (Theoretical / Code-Derived)**:
  - Each sync cycle fetches `6` RSS feeds + `10` Market Watch tickers = **`16` HTTPS requests/cycle** (plus any user-added custom feeds).
  - At `30s` interval: **`32` req/min**; at `60s` interval: **`16` req/min**; at `5m` interval: **`3.2` req/min**.
  - `Mutex` + 5-second coalescing prevents simultaneous UI + Service + Worker overlap, and `LiveNewsRepository` uses a 10 MB OkHttp disk `Cache`. (`MarketWatchRepository` uses `CacheControl.FORCE_NETWORK` for live prices.)
- **Notification Update Frequency**:
  - Exactly **1** `NotificationManager.notify(9001, ...)` call per sync cycle (`IMPORTANCE_LOW`, `setOnlyAlertOnce(true)`, `setSilent(true)`), avoiding notification-rate throttling or sound/vibration wakeups.
- **Wakeups & Battery**:
  - `LiveSyncForegroundService` uses coroutine `delay(intervalSecs * 1_000L)` while held active as a foreground service (no `AlarmManager` wakeups). However, **`30s` background polling keeps the cellular/Wi-Fi radio active frequently** and will cause noticeable battery drain over multi-hour sessions; `60s` or `5m` is recommended for extended use.
- **CPU & Memory Usage**:
  - **Not measured on device** (Android Studio Profiler / `adb shell dumpsys meminfo` / `Battery Historian` require a connected device or emulator).

---

## 4. Security Verification (Static & Merged Manifest)

- **Service Visibility & Legitimate Start**:
  - Verified in `processReleaseMainManifest/AndroidManifest.xml`: `LiveSyncForegroundService` is declared with **`android:exported="false"`** and `android:foregroundServiceType="dataSync"`. External apps cannot bind to or start the service directly.
  - `LiveSyncForegroundService.start()` is only invoked from `NewsViewModel` (via user toggle or `init` when previously enabled by the user).
- **`Stop Live Sync` Action Abuse Prevention**:
  - Because `LiveSyncForegroundService` has `android:exported="false"`, external apps cannot send `ACTION_STOP` intents to it. Only the app itself and its own `PendingIntent` can deliver `ACTION_STOP`.
- **`PendingIntent` Flags & Component Visibility**:
  - `NotificationHelper.buildLiveSyncNotification()` and `showHighImpactAlert()` use explicit component `Intent`s (`MainActivity::class.java` / `LiveSyncForegroundService::class.java`) with `PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE`.
- **Notification Content Privacy**:
  - Live notification displays only public High Impact counts, sync timestamp, public `BTC`/`XAU` prices, and public RSS headlines. No user PII, device IDs, or private data appear in notifications.

---

## 5. Final Sign-Off Status

- **Host Build, Lint & Unit Tests**: **PASS**
- **Physical-Device Runtime QA**: **PENDING** — Must be executed on an Android 15 physical device (including `adb shell am compat enable` / 6-hour `dataSync` timeout verification, lock-screen behavior, network toggle, and Android Profiler CPU/memory/battery measurement) before final production release sign-off.
