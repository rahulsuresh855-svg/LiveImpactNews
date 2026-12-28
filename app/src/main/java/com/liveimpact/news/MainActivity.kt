package com.liveimpact.news

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.ui.LiveImpactNewsTheme
import com.liveimpact.news.ui.LiveNewsScreen
import com.liveimpact.news.ui.NewsViewModel
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private val viewModel: NewsViewModel by viewModels()
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            LiveImpactNewsTheme(darkTheme = state.isDarkMode) {
                LiveNewsScreen(
                    state = state,
                    onRefresh = { viewModel.refreshNews(notifyNewHighImpact = true) },
                    onSelectImpact = viewModel::selectImpact,
                    onSelectCategory = viewModel::selectCategory,
                    onSelectSortMode = viewModel::setSortMode,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onToggleBookmarksOnly = viewModel::toggleBookmarksOnly,
                    onToggleBookmark = viewModel::toggleBookmark,
                    onToggleSpeak = ::handleSpeakToggle,
                    onOpenArticle = viewModel::openArticle,
                    onSetRefreshInterval = viewModel::setRefreshInterval,
                    onToggleDarkMode = viewModel::toggleDarkMode,
                    onToggleHighImpactAlerts = viewModel::setHighImpactAlertsEnabled
                )
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    runOnUiThread { viewModel.setSpeakingArticleId(null) }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    runOnUiThread { viewModel.setSpeakingArticleId(null) }
                }
            })
            ttsReady = true
        }
    }

    private fun handleSpeakToggle(article: NewsArticle) {
        val currentId = viewModel.uiState.value.speakingArticleId
        if (currentId == article.id) {
            tts?.stop()
            viewModel.setSpeakingArticleId(null)
            return
        }
        if (!ttsReady) return
        val spokenText = "${article.impactLevel.label}. ${article.sourceName}. ${article.title}. ${article.summary}"
        viewModel.setSpeakingArticleId(article.id)
        tts?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, article.id)
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
