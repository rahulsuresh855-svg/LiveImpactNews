package com.liveimpact.news

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.ui.LiveImpactNewsTheme
import com.liveimpact.news.ui.LiveNewsScreen
import com.liveimpact.news.ui.NewsViewModel
import com.liveimpact.news.worker.NotificationHelper
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private val viewModel: NewsViewModel by viewModels()
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        handleDeepLink(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val countdown by viewModel.countdownSeconds.collectAsStateWithLifecycle()

            LiveImpactNewsTheme(darkTheme = state.isDarkMode) {
                LiveNewsScreen(
                    state = state,
                    countdownSeconds = countdown,
                    onRefresh = { viewModel.refreshNews(notifyNewHighImpact = true) },
                    onRefreshMarket = viewModel::refreshMarketQuotes,
                    onSelectImpact = viewModel::selectImpact,
                    onSelectCategory = viewModel::selectCategory,
                    onSelectSortMode = viewModel::setSortMode,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onToggleBookmarksOnly = viewModel::toggleBookmarksOnly,
                    onToggleBookmark = viewModel::toggleBookmark,
                    onToggleSpeak = ::handleSpeakToggle,
                    onStartBriefing = ::handleStartBriefing,
                    onNextBriefing = { handleAdvanceBriefing(1) },
                    onPrevBriefing = { handleAdvanceBriefing(-1) },
                    onStopBriefing = ::handleStopBriefing,
                    onOpenArticle = viewModel::openArticle,
                    onSetRefreshInterval = viewModel::setRefreshInterval,
                    onToggleDarkMode = viewModel::toggleDarkMode,
                    onToggleHighImpactAlerts = viewModel::setHighImpactAlertsEnabled,
                    onToggleLiveNotification = viewModel::setLiveNotificationEnabled,
                    onAddCustomFeed = viewModel::addCustomFeed,
                    onRemoveCustomFeed = viewModel::removeCustomFeed,
                    onDismissBanner = viewModel::dismissBanner
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val articleId = intent?.getStringExtra(NotificationHelper.EXTRA_ARTICLE_ID)
        if (!articleId.isNullOrBlank()) {
            viewModel.openArticleById(articleId)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.US)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.getDefault()
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    runOnUiThread {
                        if (viewModel.uiState.value.isBriefingActive) {
                            val next = viewModel.advanceBriefing(1)
                            if (next != null) {
                                speakArticle(next)
                            }
                        } else {
                            viewModel.setSpeakingArticleId(null)
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    runOnUiThread { viewModel.stopBriefing() }
                }
            })
            ttsReady = true
        }
    }

    private fun handleSpeakToggle(article: NewsArticle) {
        val currentId = viewModel.uiState.value.speakingArticleId
        if (currentId == article.id) {
            tts?.stop()
            viewModel.stopBriefing()
            return
        }
        if (!ttsReady) {
            Toast.makeText(this, "Audio engine is still initializing…", Toast.LENGTH_SHORT).show()
            return
        }
        viewModel.stopBriefing()
        viewModel.setSpeakingArticleId(article.id)
        speakArticle(article)
    }

    private fun handleStartBriefing() {
        if (!ttsReady) {
            Toast.makeText(this, "Audio engine is still initializing…", Toast.LENGTH_SHORT).show()
            return
        }
        val first = viewModel.startBriefing(highImpactOnly = true) ?: return
        speakArticle(first)
    }

    private fun handleAdvanceBriefing(delta: Int) {
        tts?.stop()
        val next = viewModel.advanceBriefing(delta) ?: return
        speakArticle(next)
    }

    private fun handleStopBriefing() {
        tts?.stop()
        viewModel.stopBriefing()
    }

    private fun speakArticle(article: NewsArticle) {
        val isKerala = article.keralaCategory != null
        if (isKerala) {
            val mlLocale = Locale("ml", "IN")
            val mlStatus = tts?.isLanguageAvailable(mlLocale) ?: TextToSpeech.LANG_NOT_SUPPORTED
            if (mlStatus >= TextToSpeech.LANG_AVAILABLE) {
                tts?.language = mlLocale
            }
        } else {
            tts?.language = Locale.US
        }
        val spokenText = if (isKerala) {
            "${article.sourceName}. ${article.title}. ${article.summary}"
        } else {
            "${article.impactLevel.label}. ${article.sourceName}. ${article.title}. ${article.summary}"
        }
        tts?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, article.id)
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        viewModel.stopBriefing()
        super.onDestroy()
    }
}
