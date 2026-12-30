package com.liveimpact.news.data

import com.liveimpact.news.domain.KeralaCategoryClassifier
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
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume

class KeralaNewsRepository(
    private val cache: KeralaNewsCache,
    private val client: OkHttpClient,
    val feeds: List<NewsSourceFeed> = defaultKeralaFeeds
) {

    private val fetchMutex = Mutex()

    @Volatile
    private var lastResult: FetchResult? = null

    suspend fun fetchKeralaNews(): FetchResult = fetchMutex.withLock {
        val recent = lastResult
        val now = System.currentTimeMillis()
        if (recent != null && !recent.fromCacheOnly && (now - recent.fetchedAtMillis) < DEDUP_WINDOW_MS) {
            return@withLock recent
        }
        fetchKeralaNewsInternal(now).also { lastResult = it }
    }

    private suspend fun fetchKeralaNewsInternal(now: Long): FetchResult = withContext(Dispatchers.IO) {
        val bookmarks = cache.getBookmarkedIds()
        val previousCached = cache.loadCachedKeralaArticles()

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
            val preservedFromFailed = previousCached.filter {
                failedSourceNames.contains(it.sourceName) || bookmarks.contains(it.id)
            }
            val merged = com.liveimpact.news.domain.ArticleDeduplicator
                .deduplicate(freshArticles + preservedFromFailed)
                .sortedByDescending { it.publishedAtMillis }
                .map { article ->
                    val keralaCat = article.keralaCategory
                        ?: KeralaCategoryClassifier.classify(article.title, article.summary)
                    article.copy(
                        isBookmarked = bookmarks.contains(article.id),
                        keralaCategory = keralaCat
                    )
                }

            cache.saveKeralaArticles(merged)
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
                fetchedAtMillis = cache.getKeralaLastSyncMillis().takeIf { it > 0L } ?: now,
                fromCacheOnly = true,
                feedHealth = healthList
            )
        }
    }

    fun loadCached(): List<NewsArticle> = cache.loadCachedKeralaArticles()

    private suspend fun fetchSingleFeed(feed: NewsSourceFeed, nowMillis: Long): Result<List<NewsArticle>> {
        if (!feed.url.trim().lowercase(Locale.ROOT).startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Only HTTPS feed URLs are allowed"))
        }

        val request = Request.Builder()
            .url(feed.url)
            .header("User-Agent", "LiveImpactNews/1.4 (Android; RSS Reader)")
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
                        val parsed = RssNewsParser.parse(body, feed, nowMillis).map { article ->
                            article.copy(
                                category = NewsCategory.MALAYALAM,
                                keralaCategory = KeralaCategoryClassifier.classify(article.title, article.summary)
                            )
                        }
                        if (cont.isActive) cont.resume(Result.success(parsed))
                    }
                }
            })
        }
    }

    companion object {
        private const val MAX_FEED_BYTES = 2L * 1024L * 1024L
        private const val DEDUP_WINDOW_MS = 5_000L

        val defaultKeralaFeeds: List<NewsSourceFeed> = listOf(
            NewsSourceFeed(
                id = "mathrubhumi_ml",
                name = "Mathrubhumi",
                url = "https://www.mathrubhumi.com/rss",
                defaultCategory = NewsCategory.GENERAL,
                authorityWeight = 11
            ),
            NewsSourceFeed(
                id = "asianet_ml",
                name = "Asianet News",
                url = "https://www.asianetnews.com/rss",
                defaultCategory = NewsCategory.GENERAL,
                authorityWeight = 11
            ),
            NewsSourceFeed(
                id = "news18_kerala_ml",
                name = "News18 Malayalam",
                url = "https://malayalam.news18.com/commonfeeds/v1/mal/rss/kerala.xml",
                defaultCategory = NewsCategory.GENERAL,
                authorityWeight = 10
            ),
            NewsSourceFeed(
                id = "reporter_live_ml",
                name = "Reporter Live",
                url = "https://www.reporterlive.com/feed",
                defaultCategory = NewsCategory.GENERAL,
                authorityWeight = 10
            ),
            NewsSourceFeed(
                id = "janmabhumi_ml",
                name = "Janmabhumi",
                url = "https://janmabhumi.in/feed",
                defaultCategory = NewsCategory.GENERAL,
                authorityWeight = 9
            )
        )
    }
}
