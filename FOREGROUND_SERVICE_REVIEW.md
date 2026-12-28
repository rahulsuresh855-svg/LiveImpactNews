# Android 15 Foreground Service Review — `LiveSyncForegroundService`

**Date:** 2026-12-28  
**Target SDK:** Android 15 (API 35)  
**Service:** `com.liveimpact.news.worker.LiveSyncForegroundService` (`foregroundServiceType="dataSync"`)

---

## 1. Investigation & Findings Across All 10 Criteria

### 1. Android 15 Six-Hour `dataSync` Runtime Restriction
- Per Android 15 behavior changes, all `dataSync` foreground services in an app share a **6-hour rolling limit in any 24-hour window** while the app is in the background.
- Bringing the app back to the foreground resets the 6-hour timer.
- Attempting to start a `dataSync` service after the 6-hour limit is exhausted throws `ForegroundServiceStartNotAllowedException`.

### 2. `Service.onTimeout(int startId, int fgsType)` Implementation
- **Previous Gap**: `LiveSyncForegroundService` did not override `onTimeout(int, int)`. On Android 15, failing to call `stopSelf()` within a few seconds of timeout triggers an ANR (`"A foreground service of dataSync did not stop within its timeout"`).
- **Fix**: Implemented `override fun onTimeout(startId: Int, fgsType: Int)` to immediately clear `isLiveBackgroundEnabled(false)` and call `stopSyncAndSelf()` (`syncLoopJob?.cancel()`, `ServiceCompat.stopForeground(this, STOP_FOREGROUND_REMOVE)`, `stopSelf()`).

### 3. Behavior When Six-Hour Limit Is Reached & 4. No Crash / Restart Loop
- **Previous Gap**: `onStartCommand` returned `START_STICKY`, which instructs Android to restart the service after system termination. On Android 15 after 6-hour exhaustion, a background restart would throw `ForegroundServiceStartNotAllowedException`.
- **Fix**: Changed `onStartCommand` to return `START_NOT_STICKY` and wrapped `ContextCompat.startForegroundService()` and `ServiceCompat.startForeground()` in `try/catch` blocks so quota exhaustion fails gracefully without crashing or restart-looping. `NewsViewModel.setLiveNotificationEnabled()` surfaces a clear banner if start is rejected.

### 5. Android 15 `BOOT_COMPLETED` Restriction
- Apps targeting Android 15 are **prohibited** from launching `dataSync` foreground services from `BOOT_COMPLETED` broadcast receivers.
- **Verified**: `LiveImpactNews` declares **no** `BOOT_COMPLETED` receiver to start `LiveSyncForegroundService`. Only WorkManager's internal `RescheduleReceiver` uses `BOOT_COMPLETED` to reschedule periodic `WorkManager` jobs (`NewsSyncWorker`), which is permitted.

### 6. Behavior After Minimization, Task Removal, Process Death & Force-Stop
- **App Minimization**: `LiveSyncForegroundService` continues running in the background (up to the 6-hour Android 15 limit) and updates the live notification.
- **Task Removal / Process Death**: With `START_NOT_STICKY`, if the OS kills the service/process, it will not attempt an illegal background `dataSync` restart; `NewsSyncWorker` (`WorkManager`, 15m interval) remains scheduled.
- **Force-Stop**: Force-stopping the app in Android Settings terminates all services and `WorkManager` jobs until the user manually reopens the app (standard Android OS behavior).

### 7. Battery Consumption with 30-Second Polling
- Polling 6 RSS feeds + 10 Market Watch endpoints every `30s` keeps the network radio active frequently and increases battery usage during extended sessions.
- **Mitigations**: `LiveNewsRepository` uses a 10 MB OkHttp HTTP disk cache, `Mutex` + 5-second request coalescing prevents duplicate calls, and `LiveSyncForegroundService` is **opt-in** (default `false`) and capped at 6 hours in background by Android 15.

### 8. Ongoing Notification & Stop Action
- **Verified**: `LIVE_SYNC_CHANNEL_ID` (`NotificationManager.IMPORTANCE_LOW`, `setShowBadge(false)`) and `buildLiveSyncNotification()` use `setOngoing(true)`, `setOnlyAlertOnce(true)`, `setSilent(true)`, `PRIORITY_LOW`, and a **Stop Live Sync** `PendingIntent.getService` action (`FLAG_IMMUTABLE`).
- Tapping **Stop Live Sync** cancels `syncLoopJob`, sets `isLiveBackgroundEnabled(false)`, removes the foreground notification, and calls `stopSelf()`.

### 9. Duplicate Services & Overlapping Network Requests
- `startSyncLoop()` guards against duplicate loops (`if (syncLoopJob?.isActive == true) return`).
- **Fix**: Added `Mutex` + 5-second result coalescing to both `LiveNewsRepository.fetchLiveNews()` and `MarketWatchRepository.fetchLiveQuotes()` so concurrent calls from `NewsViewModel`, `LiveSyncForegroundService`, and `NewsSyncWorker` never trigger overlapping HTTP requests.

### 10. Reliable User Disablement
- Users can disable monitoring either via the **Live Background Notification** switch in **Settings & Live Sources** (which calls `context.stopService(...)` and persists `false`) or directly from the notification's **Stop Live Sync** button (which updates `LiveSyncForegroundService.isRunning` and persists `false`).

---

## 2. Recommended Android Architecture for Continuous News Monitoring

Per Android 15 guidance, `dataSync` foreground services are intended for **user-initiated, bounded sessions** (< 6 hours), not indefinite 24/7 polling:
1. **Indefinite Background Sync (15+ min)**: `WorkManager` (`NewsSyncWorker`, already implemented).
2. **True Real-Time Breaking Alerts (Zero Polling / No 6h Limit)**: **Firebase Cloud Messaging (FCM)** push notifications from a backend server when breaking news arrives.
3. **Active Session Live Monitoring (< 6 hours)**: `LiveSyncForegroundService` (`dataSync`) started from foreground user interaction with `onTimeout()` + `START_NOT_STICKY`.

---

## 3. Tests Performed & Limitations

- **Executed on Host**: `./gradlew testDebugUnitTest lintDebug` (results pending/verified below; release APK not modified yet).
- **Not Executed**: Physical Android 15 device/emulator testing of the 6-hour timeout (`adb shell cmd jobscheduler` / `am compat` timeout simulation) and notification shade interaction could not be performed because no device is connected to this VM.
