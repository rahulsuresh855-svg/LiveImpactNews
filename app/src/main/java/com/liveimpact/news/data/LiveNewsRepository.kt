package com.liveimpact.news.data

import android.content.Context
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.domain.NewsCategory
import com.liveimpact.news.domain.NewsSourceFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class FeedHealth(
    val name: String,
    val isOk: Boolean,
    val articleCount: Int,
    val error: String? = null
)

data class FetchResult(
    val articles: List<NewsArticle>,
    val syncedSources: Int,
    val totalSources: Int,
    val fetchedAtMillis: Long,
    val fromCacheOnly: Boolean,
    val feedHealth: List<FeedHealth> = emptyList()
)

class LiveNewsRepository(
    private val storage: NewsStorage,
    private val client: OkHttpClient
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

    private val fetchMutex = Mutex()
    @Volatile
    private var lastResult: FetchResult? = null

    fun allFeeds(): List<NewsSourceFeed> = defaultFeeds + storage.getCustomFeeds()

    suspend fun fetchLiveNews(): FetchResult = fetchMutex.withLock {
        val recent = lastResult
        val now = System.currentTimeMillis()
        if (recent != null && !recent.fromCacheOnly && (now - recent.fetchedAtMillis) < 5_000L) {
            return@withLock recent
        }
        fetchLiveNewsInternal(now).also { lastResult = it }
    }

    private suspend fun fetchLiveNewsInternal(now: Long): FetchResult = withContext(Dispatchers.IO) {
        val bookmarks = storage.getBookmarkedIds()
        val feeds = allFeeds()
        val previousCached = storage.loadCachedArticles()

        val perFeedResults = coroutineScope {
            feeds.map { feed ->
                async {
                    feed to fetchSingleFeed(feed, now)
                }
            }.awaitAll()
        }

        val healthList = perFeedResults.map { (feed, res) ->
            res.fold(
                onSuccess = { list -> FeedHealth(feed.name, isOk = true, articleCount = list.size) },
                onFailure = { err -> FeedHealth(feed.name, isOk = false, articleCount = 0, error = err.message) }
            )
        }

        val successfulFeeds = perFeedResults.count { it.second.isSuccess }
        val failedSourceNames = perFeedResults.filter { it.second.isFailure }.map { it.first.name }.toSet()

        val freshArticles = perFeedResults.flatMap { it.second.getOrDefault(emptyList()) }

        if (freshArticles.isNotEmpty()) {
            // Preserve cached articles from temporarily failed feeds + bookmarked items
            val preservedFromFailed = previousCached.filter {
                failedSourceNames.contains(it.sourceName) || bookmarks.contains(it.id)
            }
            val merged = (freshArticles + preservedFromFailed)
                .distinctBy { it.id }
                .distinctBy { it.title.lowercase().trim() }
                .sortedByDescending { it.publishedAtMillis }
                .map { it.copy(isBookmarked = bookmarks.contains(it.id)) }

            storage.saveArticles(merged)
            FetchResult(
                articles = merged,
                syncedSources = successfulFeeds,
                totalSources = feeds.size,
                fetchedAtMillis = now,
                fromCacheOnly = false,
                feedHealth = healthList
            )
        } else {
            FetchResult(
                articles = previousCached,
                syncedSources = 0,
                totalSources = feeds.size,
                fetchedAtMillis = storage.getLastSyncMillis().takeIf { it > 0L } ?: now,
                fromCacheOnly = true,
                feedHealth = healthList
            )
        }
    }

    fun loadCached(): List<NewsArticle> = storage.loadCachedArticles()

    private suspend fun fetchSingleFeed(feed: NewsSourceFeed, nowMillis: Long): Result<List<NewsArticle>> {
        val request = Request.Builder()
            .url(feed.url)
            .header("User-Agent", "LiveImpactNews/1.1 (Android)")
            .build()

        return suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resume(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        if (!res.isSuccessful) {
                            if (cont.isActive) {
                                cont.resume(Result.failure(IllegalStateException("HTTP ${res.code}")))
                            }
                            return
                        }
                        val bodyBytes = res.body?.source()?.let { source ->
                            source.request(MAX_FEED_BYTES + 1)
                            val size = minOf(source.buffer.size, MAX_FEED_BYTES)
                            source.buffer.clone().readByteArray(size)
                        }
                        val body = bodyBytes?.toString(Charsets.UTF_8).orEmpty()
                        if (body.isBlank()) {
                            if (cont.isActive) {
                                cont.resume(Result.failure(IllegalStateException("Empty feed")))
                            }
                            return
                        }
                        val parsed = RssNewsParser.parse(body, feed, nowMillis)
                        if (cont.isActive) cont.resume(Result.success(parsed))
                    }
                }
            })
        }
    }

    companion object {
        private const val MAX_FEED_BYTES = 2L * 1024L * 1024L // 2 MB cap per feed

        fun createSharedOkHttpClient(context: Context): OkHttpClient {
            val cacheDir = File(context.cacheDir, "http_rss_cache")
            val cache = Cache(cacheDir, 10L * 1024L * 1024L)
            return OkHttpClient.Builder()
                .cache(cache)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .build()
        }
    }
}
