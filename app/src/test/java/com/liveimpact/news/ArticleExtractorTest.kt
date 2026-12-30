package com.liveimpact.news

import com.liveimpact.news.data.ArticleExtractor
import com.liveimpact.news.domain.ArticleBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleExtractorTest {

    @Test
    fun `extracts semantic article with JSON-LD metadata and strips ads, nav, and scripts`() {
        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <title>BBC News - Global Markets Rally</title>
              <meta property="og:image" content="https://ichef.bbci.co.uk/news/1024/cover.jpg" />
              <script type="application/ld+json">
                {
                  "@type": "NewsArticle",
                  "headline": "Global Markets Rally After Central Bank Signals Pause",
                  "datePublished": "2026-12-29T10:15:00Z",
                  "author": {"name": "Jane Doe"}
                }
              </script>
            </head>
            <body>
              <nav>Home | World | Business | Tech</nav>
              <div class="ad-banner">Buy Crypto Now!</div>
              <article>
                <h1>Global Markets Rally After Central Bank Signals Pause</h1>
                <p>Global equity markets rose sharply on Tuesday after policymakers signaled a pause in rate hikes.</p>
                <div class="newsletter-signup"><p>Subscribe to our daily newsletter for free updates!</p></div>
                <figure>
                  <img src="https://ichef.bbci.co.uk/news/800/chart.jpg" />
                  <figcaption>European indices climbed 2.1 percent in morning trading.</figcaption>
                </figure>
                <p>Analysts said moderating inflation expectations helped calm bond yields across major economies.</p>
                <script>alert('xss')</script>
              </article>
              <aside class="related-articles"><p>Recommended: 10 tips for your weekend</p></aside>
            </body>
            </html>
        """.trimIndent()

        val extracted = ArticleExtractor.extract(html, "https://www.bbc.com/news/business-123", "Fallback")
        assertNotNull(extracted)
        assertEquals("Global Markets Rally After Central Bank Signals Pause", extracted!!.title)
        assertEquals("Jane Doe", extracted.author)
        assertEquals("2026-12-29T10:15:00Z", extracted.publishedDate)
        assertEquals("https://ichef.bbci.co.uk/news/1024/cover.jpg", extracted.coverImageUrl)
        assertFalse(extracted.isPartialOrPaywalled)

        val allText = extracted.blocks.filterIsInstance<ArticleBlock.Paragraph>().joinToString(" ") { it.text }
        assertTrue(allText.contains("Global equity markets rose sharply"))
        assertTrue(allText.contains("moderating inflation expectations"))
        assertFalse(allText.contains("Buy Crypto Now"))
        assertFalse(allText.contains("Subscribe to our daily newsletter"))
        assertFalse(allText.contains("Recommended: 10 tips"))
        assertFalse(allText.contains("alert('xss')"))

        val images = extracted.blocks.filterIsInstance<ArticleBlock.Image>()
        assertEquals(1, images.size)
        assertEquals("https://ichef.bbci.co.uk/news/800/chart.jpg", images[0].url)
    }

    @Test
    fun `detects paywalled article without bypassing`() {
        val html = """
            <html><body>
              <article>
                <h1>Exclusive Analysis on Semiconductor Supply</h1>
                <p>Global chipmakers are adjusting capacity ahead of next year's demand cycle across Asia and Europe.</p>
                <p>Subscribe to continue reading this exclusive report for subscribers only.</p>
              </article>
            </body></html>
        """.trimIndent()

        val extracted = ArticleExtractor.extract(html, "https://www.reuters.com/tech/chips", "Fallback")
        assertNotNull(extracted)
        assertTrue(extracted!!.isPartialOrPaywalled)
    }

    @Test
    fun `rejects unsafe image schemes and tracking pixels`() {
        val html = """
            <html><body>
              <article>
                <h1>Security Test Story</h1>
                <p>First legitimate paragraph with enough words to pass the minimum length threshold for clean extraction.</p>
                <p>Second legitimate paragraph describing policy developments and market reactions in detail for readers.</p>
                <img src="javascript:alert(1)" />
                <img src="file:///etc/passwd" />
                <img src="https://pixel.facebook.com/tr?id=123" />
                <img src="https://ichef.bbci.co.uk/1x1.gif" width="1" height="1" />
              </article>
            </body></html>
        """.trimIndent()

        val extracted = ArticleExtractor.extract(html, "https://www.theguardian.com/world/story", "Fallback")
        assertNotNull(extracted)
        val images = extracted!!.blocks.filterIsInstance<ArticleBlock.Image>()
        assertTrue(images.isEmpty())
    }

    @Test
    fun `handles malformed HTML and non-https article URLs safely`() {
        assertNull(ArticleExtractor.extract("<html<<<broken", "https://example.com/a", "Fallback"))
        assertNull(ArticleExtractor.extract("<html><body><p>Hello</p></body></html>", "http://example.com/a", "Fallback"))
        assertNull(ArticleExtractor.extract("<html><body><p>Hello</p></body></html>", "javascript:alert(1)", "Fallback"))
    }

    @Test
    fun `rejects oversized HTML exceeding 3 million characters`() {
        val oversized = "<html><body><article><p>${"a".repeat(3_000_100)}</p></article></body></html>"
        assertNull(ArticleExtractor.extract(oversized, "https://www.bbc.com/news/oversized", "Fallback"))
    }

    @Test
    fun `strips malicious scripts, iframes, svg, and control-char tags so extracted blocks contain no markup`() {
        val html = """
            <html><body>
              <article>
                <h1>Clean Headline</h1>
                <p>First valid paragraph discussing monetary policy and inflation trends across major economies.</p>
                <p>Second valid paragraph covering bond yields and equity market reactions to central bank guidance.</p>
                <iframe src="https://evil.example/frame"></iframe>
                <svg><script>alert('svg-xss')</script></svg>
                <script\u0000>alert('ctrl-xss')</script>
                <img\u0007 src="https://ichef.bbci.co.uk/news/800/ok.jpg" onerror="alert(1)" />
              </article>
            </body></html>
        """.trimIndent()

        val extracted = ArticleExtractor.extract(html, "https://www.bbc.com/news/clean-1", "Fallback")
        assertNotNull(extracted)
        val joined = extracted!!.blocks.joinToString(" ") {
            when (it) {
                is ArticleBlock.Paragraph -> it.text
                is ArticleBlock.Heading -> it.text
                is ArticleBlock.Quote -> it.text
                is ArticleBlock.BulletItem -> it.text
                is ArticleBlock.Image -> it.url + " " + (it.caption ?: "")
            }
        }
        assertFalse(joined.contains("<script", ignoreCase = true))
        assertFalse(joined.contains("<iframe", ignoreCase = true))
        assertFalse(joined.contains("alert(", ignoreCase = true))
        assertFalse(joined.contains("onerror", ignoreCase = true))
    }

    @Test
    fun `handles deeply nested namespaced XML without OOM`() {
        val depth = 400
        val openTags = (0 until depth).joinToString("") { i -> "<ns$i:box xmlns:ns$i=\"https://example.com/$i\">" }
        val closeTags = (depth - 1 downTo 0).joinToString("") { i -> "</ns$i:box>" }
        val xml = "<?xml version=\"1.0\"?><root>$openTags<p>Hello world</p>$closeTags</root>"
        // Should complete safely without throwing OutOfMemoryError or StackOverflowError
        ArticleExtractor.extract(xml, "https://www.bbc.com/news/nested", "Fallback")
    }
}
