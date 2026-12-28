package com.liveimpact.news

import android.app.Application
import com.liveimpact.news.data.LiveNewsRepository
import com.liveimpact.news.data.NewsStorage
import com.liveimpact.news.worker.NewsSyncWorker
import com.liveimpact.news.worker.NotificationHelper

class LiveImpactApp : Application() {

    lateinit var storage: NewsStorage
        private set

    lateinit var repository: LiveNewsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        storage = NewsStorage(this)
        val okHttp = LiveNewsRepository.createSharedOkHttpClient(this)
        repository = LiveNewsRepository(storage, okHttp)
        NotificationHelper.ensureChannel(this)
        NewsSyncWorker.schedule(this)
    }
}
