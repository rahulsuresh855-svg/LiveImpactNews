package com.liveimpact.news.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.liveimpact.news.LiveImpactApp
import com.liveimpact.news.data.FeedHealth
import com.liveimpact.news.domain.ImpactLevel
import com.liveimpact.news.domain.MarketQuote
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.domain.NewsCategory
import com.liveimpact.news.domain.NewsSourceFeed
import com.liveimpact.news.domain.RefreshInterval
import com.liveimpact.news.domain.SortMode
import com.liveimpact.news.worker.LiveSyncForegroundService
import com.liveimpact.news.worker.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class NewsUiState(
    val allArticles: List<NewsArticle> = emptyList(),
    val filteredArticles: List<NewsArticle> = emptyList(),
    val groupedArticles: Map<ImpactLevel, List<NewsArticle>> = emptyMap(),
    val keralaArticles: List<NewsArticle> = emptyList(),
    val isKeralaRefreshing: Boolean = false,
    val keralaLastSyncMillis: Long = 0L,
    val keralaSyncedSources: Int = 0,
    val keralaTotalSources: Int = 5,
    val activeTotalCount: Int = 0,
    val highCount: Int = 0,
    val midCount: Int = 0,
    val lowCount: Int = 0,
    val bookmarkCount: Int = 0,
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
    val feedHealth: List<FeedHealth> = emptyList(),
    val customFeeds: List<NewsSourceFeed> = emptyList(),
    val refreshInterval: RefreshInterval = RefreshInterval.NORMAL,
    val isDarkMode: Boolean = true,
    val highImpactAlertsEnabled: Boolean = true,
    val isLiveNotificationEnabled: Boolean = false,
    val speakingArticleId: String? = null,
    val briefingQueue: List<NewsArticle> = emptyList(),
    val briefingIndex: Int = 0,
    val isBriefingActive: Boolean = false,
    val selectedArticle: NewsArticle? = null,
    val statusBannerMessage: String? = null,
    val marketQuotes: List<MarketQuote> = emptyList(),
    val isMarketRefreshing: Boolean = false
)

class NewsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LiveImpactApp
    private val storage = app.storage
    private val repository = app.repository
    private val marketRepository = app.marketRepository
    private val keralaRepository = app.keralaRepository

    private val _uiState = MutableStateFlow(
        NewsUiState(
            lastSyncMillis = storage.getLastSyncMillis(),
            keralaLastSyncMillis = storage.getKeralaLastSyncMillis(),
            keralaTotalSources = keralaRepository.feeds.size,
            refreshInterval = storage.getRefreshInterval(),
            isDarkMode = storage.isDarkMode(),
            highImpactAlertsEnabled = storage.isHighImpactAlertsEnabled(),
            isLiveNotificationEnabled = storage.isLiveBackgroundEnabled(),
            customFeeds = storage.getCustomFeeds(),
            totalSources = repository.allFeeds().size
        )
    )
    val uiState: StateFlow<NewsUiState> = _uiState.asStateFlow()

    // Isolated flow so 1-second timer ticks never recompose the entire news list
    private val _countdownSeconds = MutableStateFlow(storage.getRefreshInterval().seconds)
    val countdownSeconds: StateFlow<Int> = _countdownSeconds.asStateFlow()

    private var timerJob: Job? = null
    private var pendingDeepLinkId: String? = null

    init {
        if (!LiveSyncForegroundService.isRunning.value && storage.isLiveBackgroundEnabled()) {
            storage.setLiveBackgroundEnabled(false)
        }
        viewModelScope.launch {
            LiveSyncForegroundService.isRunning.collect { running ->
                _uiState.update { it.copy(isLiveNotificationEnabled = running) }
            }
        }
        viewModelScope.launch {
            val (cached, cachedQuotes, cachedKerala) = withContext(Dispatchers.IO) {
                Triple(
                    repository.loadCached(),
                    marketRepository.loadCachedQuotes(),
                    keralaRepository.loadCached()
                )
            }
            if (cached.isNotEmpty() || cachedQuotes.isNotEmpty() || cachedKerala.isNotEmpty()) {
                _uiState.update { state ->
                    recomputeDerived(
                        state.copy(
                            allArticles = cached,
                            marketQuotes = cachedQuotes,
                            keralaArticles = cachedKerala
                        )
                    )
                }
                resolvePendingDeepLink()
            }
            refreshNews(notifyNewHighImpact = false)
        }
        startAutoRefreshTimer()
    }

    fun refreshMarketQuotes() {
        if (_uiState.value.isMarketRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMarketRefreshing = true) }
            val quotes = marketRepository.fetchLiveQuotes()
            _uiState.update { it.copy(marketQuotes = quotes, isMarketRefreshing = false) }
        }
    }

    fun refreshKeralaNews() {
        if (_uiState.value.isKeralaRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isKeralaRefreshing = true) }
            val result = keralaRepository.fetchKeralaNews()
            _uiState.update { state ->
                recomputeDerived(
                    state.copy(
                        keralaArticles = result.articles,
                        isKeralaRefreshing = false,
                        keralaLastSyncMillis = result.fetchedAtMillis,
                        keralaSyncedSources = result.syncedSources,
                        keralaTotalSources = result.totalSources
                    )
                )
            }
        }
    }

    fun refreshNews(notifyNewHighImpact: Boolean = true) {
        if (_uiState.value.isRefreshing) return
        refreshMarketQuotes()
        refreshKeralaNews()
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, statusBannerMessage = null) }
            val result = repository.fetchLiveNews()

            if (notifyNewHighImpact && !result.fromCacheOnly && _uiState.value.highImpactAlertsEnabled) {
                val notified = storage.getNotifiedIds()
                val newHigh = result.articles
                    .filter { it.impactLevel == ImpactLevel.HIGH && !notified.contains(it.id) }
                    .take(1)
                newHigh.forEach { NotificationHelper.showHighImpactAlert(getApplication(), it) }
                storage.markNotified(newHigh.map { it.id })
            } else if (!result.fromCacheOnly) {
                val highIds = result.articles.filter { it.impactLevel == ImpactLevel.HIGH }.map { it.id }
                storage.markNotified(highIds)
            }

            _countdownSeconds.value = _uiState.value.refreshInterval.seconds
            _uiState.update { state ->
                val banner = if (result.fromCacheOnly) {
                    "Offline mode — showing cached stories. Pull to retry."
                } else if (result.syncedSources < result.totalSources) {
                    "${result.syncedSources}/${result.totalSources} sources synced (some feeds unavailable)."
                } else null

                recomputeDerived(
                    state.copy(
                        allArticles = result.articles,
                        isRefreshing = false,
                        lastSyncMillis = result.fetchedAtMillis,
                        syncedSources = result.syncedSources,
                        totalSources = result.totalSources,
                        fromCacheOnly = result.fromCacheOnly,
                        feedHealth = result.feedHealth,
                        statusBannerMessage = banner
                    )
                )
            }
            resolvePendingDeepLink()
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
                val remaining = _countdownSeconds.value - 1
                if (remaining <= 0) {
                    refreshNews(notifyNewHighImpact = true)
                } else {
                    _countdownSeconds.value = remaining
                }
            }
        }
    }

    fun openArticleById(articleId: String) {
        val match = _uiState.value.allArticles.find { it.id == articleId }
        if (match != null) {
            _uiState.update { it.copy(selectedArticle = match) }
            pendingDeepLinkId = null
        } else {
            pendingDeepLinkId = articleId
        }
    }

    private fun resolvePendingDeepLink() {
        val id = pendingDeepLinkId ?: return
        val match = _uiState.value.allArticles.find { it.id == id } ?: return
        pendingDeepLinkId = null
        _uiState.update { it.copy(selectedArticle = match) }
    }

    fun selectImpact(level: ImpactLevel?) {
        _uiState.update { recomputeDerived(it.copy(selectedImpact = level)) }
    }

    fun selectCategory(category: NewsCategory) {
        _uiState.update { recomputeDerived(it.copy(selectedCategory = category)) }
        if (category == NewsCategory.MALAYALAM && _uiState.value.keralaArticles.isEmpty()) {
            refreshKeralaNews()
        }
    }

    fun setSortMode(mode: SortMode) {
        _uiState.update { recomputeDerived(it.copy(sortMode = mode)) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { recomputeDerived(it.copy(searchQuery = query)) }
    }

    fun toggleBookmarksOnly() {
        _uiState.update { recomputeDerived(it.copy(bookmarksOnly = !it.bookmarksOnly)) }
    }

    fun toggleBookmark(article: NewsArticle) {
        val updatedBookmarks = storage.toggleBookmark(article)
        _uiState.update { state ->
            val updatedAll = state.allArticles.map {
                it.copy(isBookmarked = updatedBookmarks.contains(it.id))
            }
            val updatedKerala = state.keralaArticles.map {
                it.copy(isBookmarked = updatedBookmarks.contains(it.id))
            }
            val updatedSelected = state.selectedArticle?.let {
                if (it.id == article.id) it.copy(isBookmarked = updatedBookmarks.contains(it.id)) else it
            }
            recomputeDerived(
                state.copy(
                    allArticles = updatedAll,
                    keralaArticles = updatedKerala,
                    selectedArticle = updatedSelected
                )
            )
        }
    }

    fun addCustomFeed(name: String, url: String, category: NewsCategory) {
        val cleanUrl = url.trim()
        val cleanName = name.trim().ifBlank { cleanUrl.removePrefix("https://").substringBefore("/") }
        if (!cleanUrl.startsWith("https://", ignoreCase = true)) return
        val feed = NewsSourceFeed(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            url = cleanUrl,
            defaultCategory = category,
            authorityWeight = 9
        )
        storage.addCustomFeed(feed)
        _uiState.update {
            it.copy(
                customFeeds = storage.getCustomFeeds(),
                totalSources = repository.allFeeds().size
            )
        }
        refreshNews(notifyNewHighImpact = false)
    }

    fun removeCustomFeed(feedId: String) {
        storage.removeCustomFeed(feedId)
        _uiState.update {
            it.copy(
                customFeeds = storage.getCustomFeeds(),
                totalSources = repository.allFeeds().size
            )
        }
        refreshNews(notifyNewHighImpact = false)
    }

    fun setRefreshInterval(interval: RefreshInterval) {
        storage.setRefreshInterval(interval)
        _countdownSeconds.value = interval.seconds
        _uiState.update { it.copy(refreshInterval = interval) }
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

    fun setLiveNotificationEnabled(enabled: Boolean) {
        if (enabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    app,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    storage.setLiveBackgroundEnabled(false)
                    _uiState.update {
                        it.copy(
                            isLiveNotificationEnabled = false,
                            statusBannerMessage = "Notification permission is required for Live Background Notification. Enable it in App Settings."
                        )
                    }
                    return
                }
            }
            val started = LiveSyncForegroundService.start(app)
            storage.setLiveBackgroundEnabled(started)
            _uiState.update {
                it.copy(
                    isLiveNotificationEnabled = started,
                    statusBannerMessage = if (!started) {
                        "Unable to start live background service (Android 15 limit reached)."
                    } else null
                )
            }
        } else {
            storage.setLiveBackgroundEnabled(false)
            LiveSyncForegroundService.stop(app)
            _uiState.update { it.copy(isLiveNotificationEnabled = false) }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun startBriefing(highImpactOnly: Boolean = true): NewsArticle? {
        val pool = if (highImpactOnly) {
            _uiState.value.allArticles.filter { it.impactLevel == ImpactLevel.HIGH }
        } else {
            _uiState.value.filteredArticles
        }.ifEmpty { _uiState.value.filteredArticles }

        if (pool.isEmpty()) return null
        val first = pool.first()
        _uiState.update {
            it.copy(
                briefingQueue = pool,
                briefingIndex = 0,
                isBriefingActive = true,
                speakingArticleId = first.id
            )
        }
        return first
    }

    fun advanceBriefing(delta: Int): NewsArticle? {
        val state = _uiState.value
        if (!state.isBriefingActive || state.briefingQueue.isEmpty()) return null
        val nextIndex = state.briefingIndex + delta
        if (nextIndex !in state.briefingQueue.indices) {
            stopBriefing()
            return null
        }
        val nextArticle = state.briefingQueue[nextIndex]
        _uiState.update {
            it.copy(
                briefingIndex = nextIndex,
                speakingArticleId = nextArticle.id
            )
        }
        return nextArticle
    }

    fun stopBriefing() {
        _uiState.update {
            it.copy(
                isBriefingActive = false,
                briefingQueue = emptyList(),
                briefingIndex = 0,
                speakingArticleId = null
            )
        }
    }

    fun setSpeakingArticleId(articleId: String?) {
        _uiState.update {
            it.copy(
                speakingArticleId = articleId,
                isBriefingActive = if (articleId == null) false else it.isBriefingActive
            )
        }
    }

    fun openArticle(article: NewsArticle?) {
        if (article != null && _uiState.value.selectedArticle?.id == article.id) return
        _uiState.update { it.copy(selectedArticle = article) }
    }

    private fun recomputeDerived(state: NewsUiState): NewsUiState = NewsFeedFilter.compute(state)
}

object NewsFeedFilter {

    private const val MAX_FRESHNESS_PENALTY = 24.0

    /**
     * Maximum acceptable positive clock skew between RSS publisher timestamps and local system time.
     * Timestamps further in the future than 5 minutes are treated as malformed/untrusted (0L) so they
     * cannot artificially dominate LATEST_FIRST or freshness-weighted impact ranking.
     */
    const val MAX_FUTURE_CLOCK_SKEW_MILLIS = 5 * 60_000L

    fun validatedTimestamp(publishedAtMillis: Long, nowMillis: Long): Long {
        if (publishedAtMillis <= 0L) return 0L
        val safeNow = nowMillis.coerceAtLeast(0L)
        if (publishedAtMillis > safeNow) {
            val skew = publishedAtMillis - safeNow
            return if (skew <= MAX_FUTURE_CLOCK_SKEW_MILLIS) safeNow else 0L
        }
        return publishedAtMillis
    }

    fun effectiveRankScore(article: NewsArticle, nowMillis: Long): Double {
        val safeNow = nowMillis.coerceAtLeast(0L)
        val validTs = validatedTimestamp(article.publishedAtMillis, safeNow)
        if (validTs <= 0L) {
            return article.impactScore.toDouble() - MAX_FRESHNESS_PENALTY
        }
        val ageMillis = (safeNow - validTs).coerceAtLeast(0L)
        val ageHours = ageMillis.toDouble() / 3_600_000.0
        val freshnessPenalty = (ageHours * 0.5).coerceAtMost(MAX_FRESHNESS_PENALTY)
        return article.impactScore.toDouble() - freshnessPenalty
    }

    fun compute(state: NewsUiState, nowMillis: Long = System.currentTimeMillis()): NewsUiState {
        val isMalayalamSelected = state.selectedCategory == NewsCategory.MALAYALAM
        val includeKeralaInAll = !isMalayalamSelected &&
            state.selectedCategory == NewsCategory.ALL &&
            (state.searchQuery.isNotBlank() || state.bookmarksOnly)

        val feedPool = when {
            isMalayalamSelected -> state.keralaArticles
            includeKeralaInAll -> (state.allArticles + state.keralaArticles).distinctBy { it.id }
            else -> state.allArticles
        }

        val countPool = if (isMalayalamSelected) state.keralaArticles else state.allArticles

        val base = feedPool.filter { article ->
            val matchesImpact = state.selectedImpact == null || article.impactLevel == state.selectedImpact
            val matchesCategory = when (state.selectedCategory) {
                NewsCategory.ALL -> true
                NewsCategory.MALAYALAM -> article.keralaCategory != null || article.category == NewsCategory.MALAYALAM
                else -> article.category == state.selectedCategory
            }
            val matchesBookmark = !state.bookmarksOnly || article.isBookmarked
            val matchesSearch = state.searchQuery.isBlank() ||
                article.title.contains(state.searchQuery, ignoreCase = true) ||
                article.summary.contains(state.searchQuery, ignoreCase = true) ||
                article.sourceName.contains(state.searchQuery, ignoreCase = true)
            matchesImpact && matchesCategory && matchesBookmark && matchesSearch
        }

        val safeNow = nowMillis.coerceAtLeast(0L)
        val sorted = when (state.sortMode) {
            SortMode.LATEST_FIRST -> base.sortedWith(
                compareByDescending<NewsArticle> { validatedTimestamp(it.publishedAtMillis, safeNow) }
                    .thenByDescending { it.impactScore }
                    .thenBy { it.id }
            )
            SortMode.GROUPED_BY_IMPACT,
            SortMode.HIGH_IMPACT_FIRST -> base.sortedWith(
                compareByDescending<NewsArticle> { it.impactLevel.priority }
                    .thenByDescending { effectiveRankScore(it, safeNow) }
                    .thenByDescending { validatedTimestamp(it.publishedAtMillis, safeNow) }
                    .thenBy { it.id }
            )
        }

        val grouped = sorted.groupBy { it.impactLevel }

        val totalBookmarks = (state.allArticles + state.keralaArticles)
            .distinctBy { it.id }
            .count { it.isBookmarked }

        return state.copy(
            filteredArticles = sorted,
            groupedArticles = grouped,
            activeTotalCount = countPool.size,
            highCount = countPool.count { it.impactLevel == ImpactLevel.HIGH },
            midCount = countPool.count { it.impactLevel == ImpactLevel.MID },
            lowCount = countPool.count { it.impactLevel == ImpactLevel.LOW },
            bookmarkCount = totalBookmarks
        )
    }
}
