package com.liveimpact.news

import com.liveimpact.news.data.KeralaNewsCache
import com.liveimpact.news.data.KeralaNewsRepository
import com.liveimpact.news.data.RssNewsParser
import com.liveimpact.news.domain.KeralaCategoryClassifier
import com.liveimpact.news.domain.KeralaNewsCategory
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.domain.NewsCategory
import com.liveimpact.news.domain.NewsSourceFeed
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeralaNewsRepositoryTest {

    private class InMemoryKeralaCache(
        initial: List<NewsArticle> = emptyList(),
        private val bookmarks: Set<String> = emptySet()
    ) : KeralaNewsCache {
        private var stored: List<NewsArticle> = initial
        private var lastSync: Long = if (initial.isNotEmpty()) 1_000L else 0L

        override fun saveKeralaArticles(articles: List<NewsArticle>) {
            stored = articles
            lastSync = System.currentTimeMillis()
        }

        override fun loadCachedKeralaArticles(): List<NewsArticle> = stored
        override fun getKeralaLastSyncMillis(): Long = lastSync
        override fun getBookmarkedIds(): Set<String> = bookmarks
    }

    private fun mockClient(handler: (String) -> Pair<Int, String>): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val url = chain.request().url.toString()
                val (code, body) = handler(url)
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message(if (code == 200) "OK" else "Error")
                    .body(body.toResponseBody("application/rss+xml; charset=utf-8".toMediaType()))
                    .build()
            })
            .build()
    }

    @Test
    fun `preserves Malayalam UTF-8 encoding and HTTPS thumbnails during RSS parsing`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
              <channel>
                <item>
                  <title>തിരുവനന്തപുരത്ത് കനത്ത മഴ; വിദ്യാഭ്യാസ സ്ഥാപനങ്ങൾക്ക് അവധി</title>
                  <description><![CDATA[<p>തിരുവനന്തപുരം ജില്ലയിൽ ശക്തമായ മഴ തുടരുന്നു.</p>]]></description>
                  <link>https://example.com/ml/rain-alert</link>
                  <pubDate>Wed, 30 Dec 2026 08:30:00 +0530</pubDate>
                  <media:content url="https://cdn.example.com/rain.jpg" type="image/jpeg" />
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val feed = NewsSourceFeed("k1", "Mathrubhumi", "https://example.com/rss", NewsCategory.GENERAL)
        val parsed = RssNewsParser.parse(xml, feed)

        assertEquals(1, parsed.size)
        assertEquals("തിരുവനന്തപുരത്ത് കനത്ത മഴ; വിദ്യാഭ്യാസ സ്ഥാപനങ്ങൾക്ക് അവധി", parsed[0].title)
        assertTrue(parsed[0].summary.contains("തിരുവനന്തപുരം"))
        assertEquals("https://cdn.example.com/rain.jpg", parsed[0].thumbnailUrl)
    }

    @Test
    fun `rejects unsafe article URLs and non-HTTPS thumbnails`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
              <channel>
                <item>
                  <title>അസാധുവായ ലിങ്ക്</title>
                  <link>javascript:alert(1)</link>
                  <pubDate>Wed, 30 Dec 2026 08:30:00 +0530</pubDate>
                </item>
                <item>
                  <title>കൊച്ചി മെട്രോ പുതിയ സർവീസ്</title>
                  <link>https://example.com/kochi-metro</link>
                  <media:thumbnail url="http://insecure.example.com/thumb.jpg" />
                  <pubDate>Wed, 30 Dec 2026 08:30:00 +0530</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val feed = NewsSourceFeed("k1", "Asianet News", "https://example.com/rss", NewsCategory.GENERAL)
        val parsed = RssNewsParser.parse(xml, feed)

        assertEquals(1, parsed.size)
        assertEquals("https://example.com/kochi-metro", parsed[0].url)
        assertNull(parsed[0].thumbnailUrl)
    }

    @Test
    fun `classifies Kerala categories accurately without false location assignment`() {
        assertEquals(
            KeralaNewsCategory.THIRUVANANTHAPURAM,
            KeralaCategoryClassifier.classify("തിരുവനന്തപുരത്ത് ഗതാഗത നിയന്ത്രണം", "")
        )
        assertEquals(
            KeralaNewsCategory.KOCHI,
            KeralaCategoryClassifier.classify("കൊച്ചിയിൽ പുതിയ ഐടി പാർക്ക്", "")
        )
        assertEquals(
            KeralaNewsCategory.SPORTS,
            KeralaCategoryClassifier.classify("കേരള ബ്ലാസ്റ്റേഴ്സ് ജയിച്ചു", "ഫുട്ബോൾ മത്സരം")
        )
        assertEquals(
            KeralaNewsCategory.ALL,
            KeralaCategoryClassifier.classify("കേരളത്തിൽ പുതിയ പദ്ധതി", "സംസ്ഥാനതല ഉദ്ഘാടനം നടന്നു")
        )
    }

    @Test
    fun `deduplicates identical headlines and isolates failing feeds`() = runBlocking {
        val workingFeed = NewsSourceFeed("ok1", "News18 Malayalam", "https://ok1.example.com/rss", NewsCategory.GENERAL)
        val dupFeed = NewsSourceFeed("ok2", "Reporter Live", "https://ok2.example.com/rss", NewsCategory.GENERAL)
        val failingFeed = NewsSourceFeed("fail", "Blocked Publisher", "https://fail.example.com/rss", NewsCategory.GENERAL)
        val httpFeed = NewsSourceFeed("http_bad", "Insecure Feed", "http://insecure.example.com/rss", NewsCategory.GENERAL)

        val xml1 = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel>
              <item>
                <title>കൊച്ചിയിൽ മെട്രോ വികസനം</title>
                <description>കൊച്ചി നഗരത്തിൽ പുതിയ പാത.</description>
                <link>https://ok1.example.com/a1</link>
                <pubDate>Wed, 30 Dec 2026 09:00:00 +0530</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()

        val xml2 = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel>
              <item>
                <title>കൊച്ചിയിൽ മെട്രോ വികസനം</title>
                <description>അതേ വാർത്ത മറ്റൊരു സൈറ്റിൽ.</description>
                <link>https://ok2.example.com/a1-dup</link>
                <pubDate>Wed, 30 Dec 2026 08:55:00 +0530</pubDate>
              </item>
              <item>
                <title>സംസ്ഥാന സ്കൂൾ കലോത്സവം തുടങ്ങി</title>
                <description>വിദ്യാഭ്യാസ വകുപ്പ് അറിയിപ്പ്.</description>
                <link>https://ok2.example.com/a2</link>
                <pubDate>Wed, 30 Dec 2026 08:50:00 +0530</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()

        val cachedFromFailed = NewsArticle(
            id = "cached_fail_1",
            title = "പഴയ വാർത്ത",
            summary = "കാഷെ ചെയ്ത വാർത്ത",
            url = "https://fail.example.com/old",
            sourceName = "Blocked Publisher",
            category = NewsCategory.GENERAL,
            publishedAtMillis = 1_000L,
            impactLevel = com.liveimpact.news.domain.ImpactLevel.LOW,
            impactScore = 20,
            impactReason = "Cached",
            keralaCategory = KeralaNewsCategory.ALL
        )

        val cache = InMemoryKeralaCache(initial = listOf(cachedFromFailed))
        val client = mockClient { url ->
            when {
                url.contains("ok1.example.com") -> 200 to xml1
                url.contains("ok2.example.com") -> 200 to xml2
                else -> 403 to "Forbidden"
            }
        }

        val repo = KeralaNewsRepository(
            cache = cache,
            client = client,
            feeds = listOf(workingFeed, dupFeed, failingFeed, httpFeed)
        )

        val result = repo.fetchKeralaNews()

        assertFalse(result.fromCacheOnly)
        assertEquals(2, result.syncedSources)
        assertEquals(4, result.totalSources)
        // 2 unique fresh articles + 1 preserved from failed feed = 3
        assertEquals(3, result.articles.size)
        assertEquals(1, result.articles.count { it.title == "കൊച്ചിയിൽ മെട്രോ വികസനം" })
        assertTrue(result.articles.any { it.id == "cached_fail_1" })
        assertTrue(result.articles.any { it.keralaCategory == KeralaNewsCategory.EDUCATION })
    }

    @Test
    fun `switching category filters isolates Malayalam News and preserves international categories`() {
        val intlWorld = NewsArticle(
            id = "w1",
            title = "UN summit opens",
            summary = "Global leaders meet",
            url = "https://example.com/w1",
            sourceName = "BBC World",
            category = NewsCategory.WORLD,
            publishedAtMillis = 1_000L,
            impactLevel = com.liveimpact.news.domain.ImpactLevel.HIGH,
            impactScore = 85,
            impactReason = "Global summit"
        )
        val intlMarket = NewsArticle(
            id = "m1",
            title = "Bitcoin rallies",
            summary = "Crypto market rises",
            url = "https://example.com/m1",
            sourceName = "CNBC Markets",
            category = NewsCategory.MARKETS,
            publishedAtMillis = 900L,
            impactLevel = com.liveimpact.news.domain.ImpactLevel.MID,
            impactScore = 55,
            impactReason = "Market move"
        )
        val intlTech = NewsArticle(
            id = "t1",
            title = "New AI chip announced",
            summary = "Tech update",
            url = "https://example.com/t1",
            sourceName = "Tech & HN",
            category = NewsCategory.TECH,
            publishedAtMillis = 800L,
            impactLevel = com.liveimpact.news.domain.ImpactLevel.LOW,
            impactScore = 30,
            impactReason = "Tech release"
        )
        val intlPolitics = NewsArticle(
            id = "p1",
            title = "Parliament passes bill",
            summary = "Policy update",
            url = "https://example.com/p1",
            sourceName = "NPR News",
            category = NewsCategory.POLITICS,
            publishedAtMillis = 700L,
            impactLevel = com.liveimpact.news.domain.ImpactLevel.MID,
            impactScore = 60,
            impactReason = "Policy"
        )
        val mlArticle = NewsArticle(
            id = "ml1",
            title = "കൊച്ചി മെട്രോ പുതിയ സർവീസ്",
            summary = "കേരള വാർത്ത",
            url = "https://example.com/ml1",
            sourceName = "Asianet News",
            category = NewsCategory.MALAYALAM,
            publishedAtMillis = 1_100L,
            impactLevel = com.liveimpact.news.domain.ImpactLevel.LOW,
            impactScore = 25,
            impactReason = "Local",
            keralaCategory = KeralaNewsCategory.KOCHI
        )

        val baseState = com.liveimpact.news.ui.NewsUiState(
            allArticles = listOf(intlWorld, intlMarket, intlTech, intlPolitics),
            keralaArticles = listOf(mlArticle)
        )

        val allState = com.liveimpact.news.ui.NewsFeedFilter.compute(baseState.copy(selectedCategory = NewsCategory.ALL))
        assertEquals(4, allState.filteredArticles.size)
        assertEquals(4, allState.activeTotalCount)
        assertFalse(allState.filteredArticles.any { it.id == "ml1" })

        val worldState = com.liveimpact.news.ui.NewsFeedFilter.compute(baseState.copy(selectedCategory = NewsCategory.WORLD))
        assertEquals(listOf("w1"), worldState.filteredArticles.map { it.id })

        val marketsState = com.liveimpact.news.ui.NewsFeedFilter.compute(baseState.copy(selectedCategory = NewsCategory.MARKETS))
        assertEquals(listOf("m1"), marketsState.filteredArticles.map { it.id })

        val techState = com.liveimpact.news.ui.NewsFeedFilter.compute(baseState.copy(selectedCategory = NewsCategory.TECH))
        assertEquals(listOf("t1"), techState.filteredArticles.map { it.id })

        val politicsState = com.liveimpact.news.ui.NewsFeedFilter.compute(baseState.copy(selectedCategory = NewsCategory.POLITICS))
        assertEquals(listOf("p1"), politicsState.filteredArticles.map { it.id })

        val malayalamState = com.liveimpact.news.ui.NewsFeedFilter.compute(baseState.copy(selectedCategory = NewsCategory.MALAYALAM))
        assertEquals(listOf("ml1"), malayalamState.filteredArticles.map { it.id })
        assertEquals(1, malayalamState.activeTotalCount)
        assertEquals(1, malayalamState.lowCount)
    }
}
