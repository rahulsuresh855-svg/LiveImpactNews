package com.liveimpact.news.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.liveimpact.news.data.LiveNewsRepository
import com.liveimpact.news.data.NewsStorage
import com.liveimpact.news.domain.ImpactLevel
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.domain.NewsCategory
import com.liveimpact.news.domain.RefreshInterval
import com.liveimpact.news.domain.SortMode
import com.liveimpact.news.worker.NotificationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class NewsUiState(
    val allArticles: List<NewsArticle> = emptyList(),
    val selectedImpact: ImpactLevel? = null,
    val selectedCategory: NewsCategory = NewsCategory.ALL,
    val sortMode: SortMode = SortMode.GROUPED_BY_IMPACT,
    val searchQuery: String = "",
    val bookmarksOnly: Boolean = false,
    val isRefreshing: Boolean = false,
    val lastSyncMillis: Long = 0L,
    val syncedSources: Int = 0,
    val totalSources: Int = 6,
    val fromCacheOnly: Boolean = false,
    val refreshInterval: RefreshInterval = RefreshInterval.NORMAL,
    val secondsUntilRefresh: Int = RefreshInterval.NORMAL.seconds,
    val isDarkMode: Boolean = true,
    val highImpactAlertsEnabled: Boolean = true,
    val speakingArticleId: String? = null,
    val selectedArticle: NewsArticle? = null
) {
    val filteredArticles: List<NewsArticle>
        get() {
            val base = allArticles.filter { article ->
                val matchesImpact = selectedImpact == null || article.impactLevel == selectedImpact
                val matchesCategory = selectedCategory == NewsCategory.ALL || article.category == selectedCategory
                val matchesBookmark = !bookmarksOnly || article.isBookmarked
                val matchesSearch = searchQuery.isBlank() ||
                    article.title.contains(searchQuery, ignoreCase = true) ||
                    article.summary.contains(searchQuery, ignoreCase = true) ||
                    article.sourceName.contains(searchQuery, ignoreCase = true)
                matchesImpact && matchesCategory && matchesBookmark && matchesSearch
            }
            return when (sortMode) {
                SortMode.GROUPED_BY_IMPACT,
                SortMode.HIGH_IMPACT_FIRST -> base.sortedWith(
                    compareByDescending<NewsArticle> { it.impactLevel.priority }
                        .thenByDescending { it.publishedAtMillis }
                )
                SortMode.LATEST_FIRST -> base.sortedByDescending { it.publishedAtMillis }
            }
        }

    val highCount: Int get() = allArticles.count { it.impactLevel == ImpactLevel.HIGH }
    val midCount: Int get() = allArticles.count { it.impactLevel == ImpactLevel.MID }
    val lowCount: Int get() = allArticles.count { it.impactLevel == ImpactLevel.LOW }
    val bookmarkCount: Int get() = allArticles.count { it.isBookmarked }
}

class NewsViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = NewsStorage(application)
    private val repository = LiveNewsRepository(storage)

    private val _uiState = MutableStateFlow(
        NewsUiState(
            allArticles = repository.loadCached(),
            lastSyncMillis = storage.getLastSyncMillis(),
            refreshInterval = storage.getRefreshInterval(),
            secondsUntilRefresh = storage.getRefreshInterval().seconds,
            isDarkMode = storage.isDarkMode(),
            highImpactAlertsEnabled = storage.isHighImpactAlertsEnabled(),
            totalSources = repository.defaultFeeds.size
        )
    )
    val uiState: StateFlow<NewsUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null

    init {
        refreshNews(notifyNewHighImpact = false)
        startAutoRefreshTimer()
    }

    fun refreshNews(notifyNewHighImpact: Boolean = true) {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val result = repository.fetchLiveNews()

            if (notifyNewHighImpact && !result.fromCacheOnly && _uiState.value.highImpactAlertsEnabled) {
                val notified = storage.getNotifiedIds()
                val newHigh = result.articles
                    .filter { it.impactLevel == ImpactLevel.HIGH && !notified.contains(it.id) }
                    .take(1)
                newHigh.forEach { NotificationHelper.showHighImpactAlert(getApplication(), it) }
                storage.markNotified(newHigh.map { it.id })
            } else if (!result.fromCacheOnly) {
                // Seed initial notified IDs so first launch doesn't spam notifications
                val highIds = result.articles.filter { it.impactLevel == ImpactLevel.HIGH }.map { it.id }
                storage.markNotified(highIds)
            }

            _uiState.update { state ->
                state.copy(
                    allArticles = result.articles,
                    isRefreshing = false,
                    lastSyncMillis = result.fetchedAtMillis,
                    syncedSources = result.syncedSources,
                    totalSources = result.totalSources,
                    fromCacheOnly = result.fromCacheOnly,
                    secondsUntilRefresh = state.refreshInterval.seconds
                )
            }
        }
    }

    private fun startAutoRefreshTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val interval = _uiState.value.refreshInterval
                if (interval == RefreshInterval.MANUAL || _uiState.value.isRefreshing) {
                    continue
                }
                val remaining = _uiState.value.secondsUntilRefresh - 1
                if (remaining <= 0) {
                    refreshNews(notifyNewHighImpact = true)
                } else {
                    _uiState.update { it.copy(secondsUntilRefresh = remaining) }
                }
            }
        }
    }

    fun selectImpact(level: ImpactLevel?) {
        _uiState.update { it.copy(selectedImpact = level) }
    }

    fun selectCategory(category: NewsCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun setSortMode(mode: SortMode) {
        _uiState.update { it.copy(sortMode = mode) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleBookmarksOnly() {
        _uiState.update { it.copy(bookmarksOnly = !it.bookmarksOnly) }
    }

    fun toggleBookmark(articleId: String) {
        val updatedBookmarks = storage.toggleBookmark(articleId)
        _uiState.update { state ->
            state.copy(
                allArticles = state.allArticles.map {
                    it.copy(isBookmarked = updatedBookmarks.contains(it.id))
                },
                selectedArticle = state.selectedArticle?.let {
                    if (it.id == articleId) it.copy(isBookmarked = updatedBookmarks.contains(it.id)) else it
                }
            )
        }
    }

    fun setRefreshInterval(interval: RefreshInterval) {
        storage.setRefreshInterval(interval)
        _uiState.update {
            it.copy(
                refreshInterval = interval,
                secondsUntilRefresh = interval.seconds
            )
        }
    }

    fun toggleDarkMode() {
        val next = !_uiState.value.isDarkMode
        storage.setDarkMode(next)
        _uiState.update { it.copy(isDarkMode = next) }
    }

    fun setHighImpactAlertsEnabled(enabled: Boolean) {
        storage.setHighImpactAlertsEnabled(enabled)
        _uiState.update { it.copy(highImpactAlertsEnabled = enabled) }
    }

    fun setSpeakingArticleId(articleId: String?) {
        _uiState.update { it.copy(speakingArticleId = articleId) }
    }

    fun openArticle(article: NewsArticle?) {
        _uiState.update { it.copy(selectedArticle = article) }
    }
}
