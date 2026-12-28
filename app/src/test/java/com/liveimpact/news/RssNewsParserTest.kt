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
    fun `parses Atom entries and truncates long summaries to 60 words`() {
        val longBody = (1..80).joinToString(" ") { "word$it" }
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Semiconductor merger talks advance</title>
                <summary>$longBody</summary>
                <link href="https://example.com/atom-1" />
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
}
