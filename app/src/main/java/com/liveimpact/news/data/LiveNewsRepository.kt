package com.liveimpact.news.data

import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.domain.NewsCategory
import com.liveimpact.news.domain.NewsSourceFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class FetchResult(
    val articles: List<NewsArticle>,
    val syncedSources: Int,
    val totalSources: Int,
    val fetchedAtMillis: Long,
    val fromCacheOnly: Boolean
)

class LiveNewsRepository(
    private val storage: NewsStorage,
    private val client: OkHttpClient = defaultOkHttpClient()
) {

    val defaultFeeds: List<NewsSourceFeed> = listOf(
        NewsSourceFeed(
            id = "bbc_world",
            name = "BBC World",
            url = "https://feeds.bbci.co.uk/news/world/rss.xml",
            defaultCategory = NewsCategory.WORLD,
            authorityWeight = 12
        ),
        NewsSourceFeed(
            id = "bbc_business",
            name = "BBC Business",
            url = "https://feeds.bbci.co.uk/news/business/rss.xml",
            defaultCategory = NewsCategory.MARKETS,
            authorityWeight = 12
        ),
        NewsSourceFeed(
            id = "cnbc_markets",
            name = "CNBC Markets",
            url = "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=10000664",
            defaultCategory = NewsCategory.MARKETS,
            authorityWeight = 12
        ),
        NewsSourceFeed(
            id = "npr_news",
            name = "NPR News",
            url = "https://feeds.npr.org/1001/rss.xml",
            defaultCategory = NewsCategory.POLITICS,
            authorityWeight = 11
        ),
        NewsSourceFeed(
            id = "aljazeera",
            name = "Al Jazeera",
            url = "https://www.aljazeera.com/xml/rss/all.xml",
            defaultCategory = NewsCategory.WORLD,
            authorityWeight = 10
        ),
        NewsSourceFeed(
            id = "hacker_news",
            name = "Tech & HN",
            url = "https://hnrss.org/frontpage",
            defaultCategory = NewsCategory.TECH,
            authorityWeight = 9
        )
    )

    suspend fun fetchLiveNews(): FetchResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val bookmarks = storage.getBookmarkedIds()

        val perFeedResults = coroutineScope {
            defaultFeeds.map { feed ->
                async {
                    fetchSingleFeed(feed, now)
                }
            }.awaitAll()
        }

        val successfulFeeds = perFeedResults.count { it.isSuccess }
        val combined = perFeedResults
            .flatMap { it.getOrDefault(emptyList()) }
            .distinctBy { it.title.lowercase().trim() }
            .sortedByDescending { it.publishedAtMillis }
            .map { it.copy(isBookmarked = bookmarks.contains(it.id)) }

        if (combined.isNotEmpty()) {
            storage.saveArticles(combined)
            FetchResult(
                articles = combined,
                syncedSources = successfulFeeds,
                totalSources = defaultFeeds.size,
                fetchedAtMillis = now,
                fromCacheOnly = false
            )
        } else {
            val cached = storage.loadCachedArticles()
            FetchResult(
                articles = cached,
                syncedSources = 0,
                totalSources = defaultFeeds.size,
                fetchedAtMillis = storage.getLastSyncMillis().takeIf { it > 0L } ?: now,
                fromCacheOnly = true
            )
        }
    }

    fun loadCached(): List<NewsArticle> = storage.loadCachedArticles()

    private fun fetchSingleFeed(feed: NewsSourceFeed, nowMillis: Long): Result<List<NewsArticle>> {
        return try {
            val request = Request.Builder()
                .url(feed.url)
                .header("User-Agent", "LiveImpactNews/1.0 (Android)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return Result.failure(IllegalStateException("HTTP ${response.code} for ${feed.name}"))
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return Result.failure(IllegalStateException("Empty body for ${feed.name}"))
                }
                Result.success(RssNewsParser.parse(body, feed, nowMillis))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .build()
        }
    }
}
