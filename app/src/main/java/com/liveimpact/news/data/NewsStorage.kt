package com.liveimpact.news.data

import android.content.Context
import com.liveimpact.news.domain.ImpactLevel
import com.liveimpact.news.domain.KeralaNewsCategory
import com.liveimpact.news.domain.MarketAssetType
import com.liveimpact.news.domain.MarketQuote
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.domain.NewsCategory
import com.liveimpact.news.domain.NewsSourceFeed
import com.liveimpact.news.domain.RefreshInterval
import org.json.JSONArray
import org.json.JSONObject

interface KeralaNewsCache {
    fun saveKeralaArticles(articles: List<NewsArticle>)
    fun loadCachedKeralaArticles(): List<NewsArticle>
    fun getKeralaLastSyncMillis(): Long
    fun getBookmarkedIds(): Set<String>
}

class NewsStorage(context: Context) : KeralaNewsCache {

    private val prefs = context.getSharedPreferences("live_impact_news_prefs", Context.MODE_PRIVATE)
    private val lock = Any()

    fun saveArticles(articles: List<NewsArticle>) {
        synchronized(lock) {
            prefs.edit()
                .putString(KEY_CACHED_ARTICLES, encodeArticles(articles.take(180)).toString())
                .putLong(KEY_LAST_SYNC_MILLIS, System.currentTimeMillis())
                .apply()
        }
    }

    fun loadCachedArticles(): List<NewsArticle> {
        synchronized(lock) {
            val bookmarks = getBookmarkedIdsLocked()
            val cached = decodeArticles(prefs.getString(KEY_CACHED_ARTICLES, null), bookmarks)
            val savedBookmarks = decodeArticles(prefs.getString(KEY_BOOKMARKED_ARTICLES, null), bookmarks)
            val byId = LinkedHashMap<String, NewsArticle>()
            cached.forEach { byId[it.id] = it }
            savedBookmarks.forEach { if (bookmarks.contains(it.id)) byId.putIfAbsent(it.id, it) }
            return byId.values.sortedByDescending { it.publishedAtMillis }
        }
    }

    fun getLastSyncMillis(): Long = prefs.getLong(KEY_LAST_SYNC_MILLIS, 0L)

    override fun getBookmarkedIds(): Set<String> = synchronized(lock) { getBookmarkedIdsLocked() }

    private fun getBookmarkedIdsLocked(): Set<String> =
        prefs.getStringSet(KEY_BOOKMARKS, emptySet())?.toSet() ?: emptySet()

    fun toggleBookmark(article: NewsArticle): Set<String> {
        synchronized(lock) {
            val current = getBookmarkedIdsLocked().toMutableSet()
            val savedMap = decodeArticles(prefs.getString(KEY_BOOKMARKED_ARTICLES, null), current)
                .associateBy { it.id }
                .toMutableMap()

            if (current.add(article.id)) {
                savedMap[article.id] = article.copy(isBookmarked = true)
            } else {
                current.remove(article.id)
                savedMap.remove(article.id)
            }

            prefs.edit()
                .putStringSet(KEY_BOOKMARKS, current)
                .putString(KEY_BOOKMARKED_ARTICLES, encodeArticles(savedMap.values.toList()).toString())
                .apply()
            return current
        }
    }

    fun getNotifiedIds(): Set<String> {
        synchronized(lock) {
            val raw = prefs.getString(KEY_NOTIFIED_ORDERED, null) ?: return emptySet()
            return try {
                val array = JSONArray(raw)
                buildSet {
                    for (i in 0 until array.length()) {
                        add(array.getString(i))
                    }
                }
            } catch (_: Exception) {
                emptySet()
            }
        }
    }

    fun markNotified(ids: Collection<String>) {
        if (ids.isEmpty()) return
        synchronized(lock) {
            val ordered = mutableListOf<String>()
            val raw = prefs.getString(KEY_NOTIFIED_ORDERED, null)
            if (!raw.isNullOrBlank()) {
                try {
                    val array = JSONArray(raw)
                    for (i in 0 until array.length()) {
                        ordered.add(array.getString(i))
                    }
                } catch (_: Exception) {
                }
            }
            val existing = ordered.toMutableSet()
            ids.forEach { id ->
                if (existing.add(id)) ordered.add(id)
            }
            val trimmed = if (ordered.size > 250) ordered.takeLast(250) else ordered
            val out = JSONArray()
            trimmed.forEach { out.put(it) }
            prefs.edit().putString(KEY_NOTIFIED_ORDERED, out.toString()).apply()
        }
    }

    fun getCustomFeeds(): List<NewsSourceFeed> {
        synchronized(lock) {
            val raw = prefs.getString(KEY_CUSTOM_FEEDS, null) ?: return emptyList()
            return try {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        add(
                            NewsSourceFeed(
                                id = obj.getString("id"),
                                name = obj.getString("name"),
                                url = obj.getString("url"),
                                defaultCategory = NewsCategory.entries.find {
                                    it.name == obj.optString("category")
                                } ?: NewsCategory.GENERAL,
                                authorityWeight = obj.optInt("weight", 9)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    fun addCustomFeed(feed: NewsSourceFeed) {
        synchronized(lock) {
            val updated = (getCustomFeeds().filterNot { it.url == feed.url } + feed)
            saveCustomFeedsLocked(updated)
        }
    }

    fun removeCustomFeed(feedId: String) {
        synchronized(lock) {
            val updated = getCustomFeeds().filterNot { it.id == feedId }
            saveCustomFeedsLocked(updated)
        }
    }

    private fun saveCustomFeedsLocked(feeds: List<NewsSourceFeed>) {
        val array = JSONArray()
        feeds.forEach { feed ->
            array.put(
                JSONObject().apply {
                    put("id", feed.id)
                    put("name", feed.name)
                    put("url", feed.url)
                    put("category", feed.defaultCategory.name)
                    put("weight", feed.authorityWeight)
                }
            )
        }
        prefs.edit().putString(KEY_CUSTOM_FEEDS, array.toString()).apply()
    }

    fun getRefreshInterval(): RefreshInterval {
        val name = prefs.getString(KEY_REFRESH_INTERVAL, RefreshInterval.NORMAL.name)
        return RefreshInterval.entries.find { it.name == name } ?: RefreshInterval.NORMAL
    }

    fun setRefreshInterval(interval: RefreshInterval) {
        prefs.edit().putString(KEY_REFRESH_INTERVAL, interval.name).apply()
    }

    fun isDarkMode(): Boolean = prefs.getBoolean(KEY_DARK_MODE, true)

    fun setDarkMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
    }

    fun isHighImpactAlertsEnabled(): Boolean = prefs.getBoolean(KEY_ALERTS_ENABLED, true)

    fun setHighImpactAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ALERTS_ENABLED, enabled).apply()
    }

    fun isLiveBackgroundEnabled(): Boolean = prefs.getBoolean(KEY_LIVE_BACKGROUND_ENABLED, false)

    fun setLiveBackgroundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LIVE_BACKGROUND_ENABLED, enabled).apply()
    }

    fun saveMarketQuotes(quotes: List<MarketQuote>) {
        synchronized(lock) {
            val array = JSONArray()
            quotes.forEach { q ->
                array.put(
                    JSONObject().apply {
                        put("symbol", q.symbol)
                        put("displaySymbol", q.displaySymbol)
                        put("name", q.name)
                        put("type", q.type.name)
                        put("searchKeyword", q.searchKeyword)
                        put("price", q.price)
                        put("previousClose", q.previousClose)
                        put("currency", q.currency)
                        put("updatedAtMillis", q.updatedAtMillis)
                    }
                )
            }
            prefs.edit().putString(KEY_MARKET_QUOTES, array.toString()).apply()
        }
    }

    fun loadCachedMarketQuotes(): List<MarketQuote> {
        synchronized(lock) {
            val raw = prefs.getString(KEY_MARKET_QUOTES, null) ?: return emptyList()
            return try {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        add(
                            MarketQuote(
                                symbol = obj.getString("symbol"),
                                displaySymbol = obj.getString("displaySymbol"),
                                name = obj.getString("name"),
                                type = MarketAssetType.entries.find { it.name == obj.optString("type") }
                                    ?: MarketAssetType.STOCK,
                                searchKeyword = obj.optString("searchKeyword", ""),
                                price = obj.getDouble("price"),
                                previousClose = obj.getDouble("previousClose"),
                                currency = obj.optString("currency", "USD"),
                                updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    override fun saveKeralaArticles(articles: List<NewsArticle>) {
        synchronized(lock) {
            prefs.edit()
                .putString(KEY_KERALA_CACHED_ARTICLES, encodeArticles(articles.take(150)).toString())
                .putLong(KEY_KERALA_LAST_SYNC_MILLIS, System.currentTimeMillis())
                .apply()
        }
    }

    override fun loadCachedKeralaArticles(): List<NewsArticle> {
        synchronized(lock) {
            val bookmarks = getBookmarkedIdsLocked()
            return decodeArticles(prefs.getString(KEY_KERALA_CACHED_ARTICLES, null), bookmarks)
                .sortedByDescending { it.publishedAtMillis }
        }
    }

    override fun getKeralaLastSyncMillis(): Long = prefs.getLong(KEY_KERALA_LAST_SYNC_MILLIS, 0L)

    private fun encodeArticles(articles: List<NewsArticle>): JSONArray {
        val array = JSONArray()
        articles.forEach { article ->
            array.put(
                JSONObject().apply {
                    put("id", article.id)
                    put("title", article.title)
                    put("summary", article.summary)
                    put("url", article.url)
                    put("sourceName", article.sourceName)
                    put("category", article.category.name)
                    put("publishedAtMillis", article.publishedAtMillis)
                    put("impactLevel", article.impactLevel.name)
                    put("impactScore", article.impactScore)
                    put("impactReason", article.impactReason)
                    article.thumbnailUrl?.let { put("thumbnailUrl", it) }
                    article.keralaCategory?.let { put("keralaCategory", it.name) }
                }
            )
        }
        return array
    }

    private fun decodeArticles(raw: String?, bookmarks: Set<String>): List<NewsArticle> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val id = obj.getString("id")
                    val keralaCatName = obj.optString("keralaCategory", "")
                    val keralaCat = if (keralaCatName.isNotBlank()) {
                        KeralaNewsCategory.entries.find { it.name == keralaCatName }
                    } else {
                        null
                    }
                    add(
                        NewsArticle(
                            id = id,
                            title = obj.getString("title"),
                            summary = obj.getString("summary"),
                            url = obj.getString("url"),
                            sourceName = obj.getString("sourceName"),
                            category = NewsCategory.entries.find { it.name == obj.optString("category") }
                                ?: NewsCategory.GENERAL,
                            publishedAtMillis = obj.getLong("publishedAtMillis"),
                            impactLevel = ImpactLevel.entries.find { it.name == obj.optString("impactLevel") }
                                ?: ImpactLevel.LOW,
                            impactScore = obj.optInt("impactScore", 25),
                            impactReason = obj.optString("impactReason", ""),
                            isBookmarked = bookmarks.contains(id),
                            thumbnailUrl = obj.optString("thumbnailUrl", "").takeIf { it.isNotBlank() },
                            keralaCategory = keralaCat
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val KEY_CACHED_ARTICLES = "cached_articles"
        private const val KEY_BOOKMARKED_ARTICLES = "bookmarked_articles"
        private const val KEY_LAST_SYNC_MILLIS = "last_sync_millis"
        private const val KEY_KERALA_CACHED_ARTICLES = "kerala_cached_articles"
        private const val KEY_KERALA_LAST_SYNC_MILLIS = "kerala_last_sync_millis"
        private const val KEY_BOOKMARKS = "bookmarked_ids"
        private const val KEY_NOTIFIED_ORDERED = "notified_ids_ordered"
        private const val KEY_CUSTOM_FEEDS = "custom_feeds"
        private const val KEY_REFRESH_INTERVAL = "refresh_interval"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_ALERTS_ENABLED = "high_impact_alerts"
        private const val KEY_LIVE_BACKGROUND_ENABLED = "live_background_enabled"
        private const val KEY_MARKET_QUOTES = "cached_market_quotes"
    }
}
