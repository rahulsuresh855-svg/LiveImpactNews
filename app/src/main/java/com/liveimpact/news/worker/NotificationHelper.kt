package com.liveimpact.news.worker

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.liveimpact.news.MainActivity
import com.liveimpact.news.R
import com.liveimpact.news.domain.NewsArticle

object NotificationHelper {

    const val CHANNEL_ID = "high_impact_news_channel"
    const val LIVE_SYNC_CHANNEL_ID = "live_sync_status_channel"
    const val LIVE_SYNC_NOTIFICATION_ID = 9001
    const val EXTRA_ARTICLE_ID = "extra_article_id"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "High Impact Breaking News",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for newly detected high-impact live news stories"
            }
            manager.createNotificationChannel(channel)
        }
        if (manager.getNotificationChannel(LIVE_SYNC_CHANNEL_ID) == null) {
            val liveChannel = NotificationChannel(
                LIVE_SYNC_CHANNEL_ID,
                "Live Feed Background Sync",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Ongoing live status notification for continuous news and market updates"
                setShowBadge(false)
            }
            manager.createNotificationChannel(liveChannel)
        }
    }

    fun buildLiveSyncNotification(
        context: Context,
        title: String,
        body: String
    ): Notification {
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            LIVE_SYNC_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, LiveSyncForegroundService::class.java).apply {
            action = LiveSyncForegroundService.ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            context,
            LIVE_SYNC_NOTIFICATION_ID + 1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, LIVE_SYNC_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setColor(0xFF22C55E.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, "Stop Live Sync", stopPending)
            .build()
    }

    fun showHighImpactAlert(context: Context, article: NewsArticle) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ARTICLE_ID, article.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            article.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setColor(0xFFEF4444.toInt())
            .setContentTitle("HIGH IMPACT • ${article.sourceName}")
            .setContentText(article.title)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${article.title}\n\n${article.impactReason}")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(article.id.hashCode(), notification)
    }
}
