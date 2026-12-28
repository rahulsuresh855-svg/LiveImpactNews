package com.liveimpact.news.worker

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.liveimpact.news.LiveImpactApp
import com.liveimpact.news.domain.ImpactLevel
import com.liveimpact.news.domain.RefreshInterval
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LiveSyncForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var syncLoopJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            (application as? LiveImpactApp)?.storage?.setLiveBackgroundEnabled(false)
            stopSyncAndSelf()
            return START_NOT_STICKY
        }

        val initialNotification = NotificationHelper.buildLiveSyncNotification(
            context = this,
            title = "Live Impact • Starting live sync…",
            body = "Monitoring breaking news & market prices"
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NotificationHelper.LIVE_SYNC_NOTIFICATION_ID,
                    initialNotification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NotificationHelper.LIVE_SYNC_NOTIFICATION_ID, initialNotification)
            }
        } catch (_: Exception) {
            (application as? LiveImpactApp)?.storage?.setLiveBackgroundEnabled(false)
            _isRunning.value = false
            stopSelf()
            return START_NOT_STICKY
        }

        _isRunning.value = true
        startSyncLoop()
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15 (API 35) 6-hour dataSync limit reached: must stopSelf() immediately to avoid ANR.
        (application as? LiveImpactApp)?.storage?.setLiveBackgroundEnabled(false)
        stopSyncAndSelf()
        super.onTimeout(startId, fgsType)
    }

    private fun startSyncLoop() {
        if (syncLoopJob?.isActive == true) return
        syncLoopJob = serviceScope.launch {
            val app = application as? LiveImpactApp ?: run {
                stopSyncAndSelf()
                return@launch
            }
            val storage = app.storage
            val newsRepo = app.repository
            val marketRepo = app.marketRepository
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            while (isActive) {
                val newsResult = newsRepo.fetchLiveNews()
                val quotes = marketRepo.fetchLiveQuotes()

                if (!newsResult.fromCacheOnly && storage.isHighImpactAlertsEnabled()) {
                    val notified = storage.getNotifiedIds()
                    val freshHigh = newsResult.articles
                        .filter { it.impactLevel == ImpactLevel.HIGH && !notified.contains(it.id) }
                        .take(1)
                    freshHigh.forEach { NotificationHelper.showHighImpactAlert(this@LiveSyncForegroundService, it) }
                    storage.markNotified(freshHigh.map { it.id })
                }

                val highCount = newsResult.articles.count { it.impactLevel == ImpactLevel.HIGH }
                val topHeadline = newsResult.articles
                    .firstOrNull { it.impactLevel == ImpactLevel.HIGH }
                    ?.title
                    ?: newsResult.articles.firstOrNull()?.title

                val btc = quotes.firstOrNull { it.displaySymbol == "BTC" }
                val gold = quotes.firstOrNull { it.displaySymbol == "XAU/USD" }
                val marketSnippet = listOfNotNull(
                    btc?.let { "BTC $${String.format(Locale.US, "%,.0f", it.price)}" },
                    gold?.let { "XAU $${String.format(Locale.US, "%,.0f", it.price)}" }
                ).joinToString(" • ")

                val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                    .format(Date(newsResult.fetchedAtMillis))
                val title = "Live Impact • $highCount High • $timeStr"
                val body = buildString {
                    if (marketSnippet.isNotBlank()) {
                        append(marketSnippet)
                        if (!topHeadline.isNullOrBlank()) append("\n")
                    }
                    if (!topHeadline.isNullOrBlank()) {
                        append(topHeadline)
                    } else {
                        append("${newsResult.syncedSources}/${newsResult.totalSources} sources active")
                    }
                }

                val updated = NotificationHelper.buildLiveSyncNotification(
                    context = this@LiveSyncForegroundService,
                    title = title,
                    body = body
                )
                manager.notify(NotificationHelper.LIVE_SYNC_NOTIFICATION_ID, updated)

                val intervalSecs = when (val pref = storage.getRefreshInterval()) {
                    RefreshInterval.MANUAL -> 60
                    else -> pref.seconds
                }
                delay(intervalSecs * 1_000L)
            }
        }
    }

    private fun stopSyncAndSelf() {
        syncLoopJob?.cancel()
        _isRunning.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        syncLoopJob?.cancel()
        _isRunning.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.liveimpact.news.action.STOP_LIVE_SYNC"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context): Boolean {
            return try {
                val intent = Intent(context, LiveSyncForegroundService::class.java)
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (_: Exception) {
                false
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, LiveSyncForegroundService::class.java))
            } catch (_: Exception) {
            }
            _isRunning.value = false
        }
    }
}
