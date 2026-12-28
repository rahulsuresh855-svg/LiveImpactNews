package com.liveimpact.news.data

import android.content.Context
import com.liveimpact.news.domain.ImpactLevel
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.domain.NewsCategory
import com.liveimpact.news.domain.RefreshInterval
import org.json.JSONArray
import org.json.JSONObject

class NewsStorage(context: Context) {

    private val prefs = context.getSharedPreferences("live_impact_news_prefs", Context.MODE_PRIVATE)

    fun saveArticles(articles: List<NewsArticle>) {
        val array = JSONArray()
        articles.take(150).forEach { article ->
            val obj = JSONObject().apply {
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
            }
            array.put(obj)
        }
        prefs.edit()
            .putString(KEY_CACHED_ARTICLES, array.toString())
            .putLong(KEY_LAST_SYNC_MILLIS, System.currentTimeMillis())
            .apply()
    }

    fun loadCachedArticles(): List<NewsArticle> {
        val raw = prefs.getString(KEY_CACHED_ARTICLES, null) ?: return emptyList()
        val bookmarks = getBookmarkedIds()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val id = obj.getString("id")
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
                            isBookmarked = bookmarks.contains(id)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getLastSyncMillis(): Long = prefs.getLong(KEY_LAST_SYNC_MILLIS, 0L)

    fun getBookmarkedIds(): Set<String> =
        prefs.getStringSet(KEY_BOOKMARKS, emptySet()) ?: emptySet()

    fun toggleBookmark(articleId: String): Set<String> {
        val current = getBookmarkedIds().toMutableSet()
        if (!current.add(articleId)) {
            current.remove(articleId)
        }
        prefs.edit().putStringSet(KEY_BOOKMARKS, current).apply()
        return current
    }

    fun getNotifiedIds(): Set<String> =
        prefs.getStringSet(KEY_NOTIFIED_IDS, emptySet()) ?: emptySet()

    fun markNotified(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val updated = (getNotifiedIds() + ids).toList().takeLast(200).toSet()
        prefs.edit().putStringSet(KEY_NOTIFIED_IDS, updated).apply()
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

    companion object {
        private const val KEY_CACHED_ARTICLES = "cached_articles"
        private const val KEY_LAST_SYNC_MILLIS = "last_sync_millis"
        private const val KEY_BOOKMARKS = "bookmarked_ids"
        private const val KEY_NOTIFIED_IDS = "notified_ids"
        private const val KEY_REFRESH_INTERVAL = "refresh_interval"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_ALERTS_ENABLED = "high_impact_alerts"
    }
}
