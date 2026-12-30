package com.liveimpact.news

import com.liveimpact.news.data.RssNewsParser
import com.liveimpact.news.domain.ImpactLevel
import com.liveimpact.news.domain.NewsCategory
import com.liveimpact.news.domain.NewsSourceFeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RssNewsParserTest {

    private val feed = NewsSourceFeed(
        id = "test_feed",
        name = "Test Wire",
        url = "https://example.com/rss.xml",
        defaultCategory = NewsCategory.WORLD,
        authorityWeight = 12
    )

    @Test
    fun `parses RSS 2_0 items with HTML cleanup and impact classification`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>Test Wire</title>
                <item>
                  <title>Breaking: Earthquake triggers tsunami warning</title>
                  <description><![CDATA[<p>Coastal <b>evacuation</b> ordered after major tremor.</p>]]></description>
                  <link>https://example.com/story-1</link>
                  <pubDate>Mon, 28 Dec 2026 12:55:00 GMT</pubDate>
                </item>
                <item>
                  <title>Weekend movie review and travel tips</title>
                  <description>A light lifestyle quiz and recipe collection.</description>
                  <link>https://example.com/story-2</link>
                  <pubDate>Mon, 28 Dec 2026 08:00:00 GMT</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val now = RssNewsParser.parseDateMillis("Mon, 28 Dec 2026 13:00:00 GMT", 0L)
        val articles = RssNewsParser.parse(xml, feed, nowMillis = now)

        assertEquals(2, articles.size)
        assertEquals(ImpactLevel.HIGH, articles[0].impactLevel)
        assertEquals("Coastal evacuation ordered after major tremor.", articles[0].summary)
        assertEquals(ImpactLevel.LOW, articles[1].impactLevel)
    }

    @Test
    fun `parses Atom entries preferring rel alternate and truncates to 60 words`() {
        val longBody = (1..80).joinToString(" ") { "word$it" }
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Semiconductor merger talks advance</title>
                <summary>$longBody</summary>
                <link rel="self" href="https://example.com/self.xml" />
                <link rel="alternate" href="https://example.com/atom-1" />
                <updated>2026-12-28T12:45:00Z</updated>
              </entry>
            </feed>
        """.trimIndent()

        val now = RssNewsParser.parseDateMillis("2026-12-28T13:00:00Z", 0L)
        val articles = RssNewsParser.parse(xml, feed, nowMillis = now)

        assertEquals(1, articles.size)
        assertEquals("https://example.com/atom-1", articles[0].url)
        assertTrue(articles[0].summary.endsWith("…"))
        assertEquals(60, articles[0].summary.removeSuffix("…").split(" ").size)
    }

    @Test
    fun `decodes numeric and double-escaped HTML entities and handles malformed XML safely`() {
        val cleaned = RssNewsParser.cleanHtml("&lt;p&gt;Fed&#8217;s &ldquo;urgent&rdquo; move &mdash; update&lt;/p&gt;")
        assertEquals("Fed’s \"urgent\" move — update", cleaned)

        val broken = RssNewsParser.parse("<rss><broken", feed)
        assertTrue(broken.isEmpty())
    }

    @Test
    fun `parses space-separated, offsetless ISO, and no-seconds RFC dates`() {
        val fallback = 100L
        assertTrue(RssNewsParser.parseDateMillis("2026-12-28 12:30:00", fallback) > fallback)
        assertTrue(RssNewsParser.parseDateMillis("2026-12-28T12:30:00", fallback) > fallback)
        assertTrue(RssNewsParser.parseDateMillis("2026-12-28", fallback) > fallback)
        assertTrue(RssNewsParser.parseDateMillis("Mon, 28 Dec 2026 14:48 GMT", fallback) > fallback)
    }

    @Test
    fun `rejects unsafe non-http link schemes in RSS items`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <item>
                  <title>Malicious link item</title>
                  <link>javascript:alert(1)</link>
                </item>
                <item>
                  <title>File link item</title>
                  <link>file:///etc/passwd</link>
                </item>
              </channel>
            </rss>
        """.trimIndent()
        val articles = RssNewsParser.parse(xml, feed)
        assertTrue(articles.isEmpty())
    }

    @Test
    fun `caps parsed items at 100 per feed for pathological XML`() {
        val items = (1..130).joinToString("\n") { idx ->
            "<item><title>Story $idx</title><link>https://example.com/$idx</link></item>"
        }
        val xml = "<rss version=\"2.0\"><channel>$items</channel></rss>"
        val articles = RssNewsParser.parse(xml, feed)
        assertEquals(100, articles.size)
    }

    @Test
    fun `handles deeply nested namespaced XML safely without OOM`() {
        val depth = 350
        val openTags = (0 until depth).joinToString("") { i -> "<ns$i:wrap xmlns:ns$i=\"https://example.com/$i\">" }
        val closeTags = (depth - 1 downTo 0).joinToString("") { i -> "</ns$i:wrap>" }
        val xml = "<rss version=\"2.0\"><channel>$openTags<item><title>Nested</title><link>https://example.com/1</link></item>$closeTags</channel></rss>"
        val articles = RssNewsParser.parse(xml, feed)
        assertEquals(1, articles.size)
    }
}
