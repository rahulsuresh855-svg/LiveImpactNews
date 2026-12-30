package com.liveimpact.news

import com.liveimpact.news.domain.ArticleUrlPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleUrlPolicyTest {

    @Test
    fun `allows valid https publisher URLs in-app`() {
        assertTrue(ArticleUrlPolicy.isAllowedInAppUrl("https://www.bbc.co.uk/news/world-12345"))
        assertTrue(ArticleUrlPolicy.isAllowedInAppUrl("https://www.cnbc.com/2026/12/28/markets.html"))
        assertTrue(ArticleUrlPolicy.isAllowedInAppUrl("https://www.npr.org/2026/12/28/story"))
        assertTrue(ArticleUrlPolicy.isAllowedInAppUrl("https://www.aljazeera.com/news/2026/12/28/story"))
        assertTrue(ArticleUrlPolicy.isAllowedInAppUrl("https://news.ycombinator.com/item?id=12345"))
    }

    @Test
    fun `blocks http, invalid, and malicious URL schemes in-app`() {
        assertFalse(ArticleUrlPolicy.isAllowedInAppUrl("http://example.com/article"))
        assertFalse(ArticleUrlPolicy.isAllowedInAppUrl("javascript:alert(1)"))
        assertFalse(ArticleUrlPolicy.isAllowedInAppUrl("file:///etc/passwd"))
        assertFalse(ArticleUrlPolicy.isAllowedInAppUrl("content://com.example/provider"))
        assertFalse(ArticleUrlPolicy.isAllowedInAppUrl("intent://scan/#Intent;end"))
        assertFalse(ArticleUrlPolicy.isAllowedInAppUrl("data:text/html,<script>alert(1)</script>"))
        assertFalse(ArticleUrlPolicy.isAllowedInAppUrl("vbscript:msgbox(1)"))
        assertFalse(ArticleUrlPolicy.isAllowedInAppUrl(""))
        assertFalse(ArticleUrlPolicy.isAllowedInAppUrl("https://"))
        assertFalse(ArticleUrlPolicy.isAllowedInAppUrl("not a valid url"))
    }

    @Test
    fun `external browser policy allows http and https but blocks unsafe schemes`() {
        assertTrue(ArticleUrlPolicy.isSafeExternalUrl("https://example.com/news"))
        assertTrue(ArticleUrlPolicy.isSafeExternalUrl("http://example.com/news"))
        assertTrue(ArticleUrlPolicy.isCleartextHttpUrl("http://example.com/news"))
        assertFalse(ArticleUrlPolicy.isCleartextHttpUrl("https://example.com/news"))
        assertFalse(ArticleUrlPolicy.isSafeExternalUrl("javascript:alert(1)"))
        assertFalse(ArticleUrlPolicy.isSafeExternalUrl("intent://example.com"))
        assertFalse(ArticleUrlPolicy.isSafeExternalUrl("file:///data/local/tmp/test.html"))
    }
}
