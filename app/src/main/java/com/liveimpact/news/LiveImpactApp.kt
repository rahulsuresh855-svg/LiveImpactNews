package com.liveimpact.news

import android.app.Application
import com.liveimpact.news.worker.NewsSyncWorker
import com.liveimpact.news.worker.NotificationHelper

class LiveImpactApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)
        NewsSyncWorker.schedule(this)
    }
}
