package com.liveimpact.news.data

import com.liveimpact.news.domain.ImpactClassifier
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.domain.NewsSourceFeed
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.security.MessageDigest
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import javax.xml.parsers.DocumentBuilderFactory

object RssNewsParser {

    fun parse(
        xmlContent: String,
        feed: NewsSourceFeed,
        nowMillis: Long = System.currentTimeMillis()
    ): List<NewsArticle> {
        if (xmlContent.isBlank()) return emptyList()
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            try {
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            } catch (_: Exception) {
            }
        }
        val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xmlContent.trim())))
        val articles = mutableListOf<NewsArticle>()

        val rssItems = doc.getElementsByTagName("item")
        for (i in 0 until rssItems.length) {
            val node = rssItems.item(i)
            if (node.nodeType == Node.ELEMENT_NODE) {
                parseElement(node as Element, feed, nowMillis)?.let(articles::add)
            }
        }

        if (articles.isEmpty()) {
            val atomEntries = doc.getElementsByTagName("entry")
            for (i in 0 until atomEntries.length) {
                val node = atomEntries.item(i)
                if (node.nodeType == Node.ELEMENT_NODE) {
                    parseElement(node as Element, feed, nowMillis)?.let(articles::add)
                }
            }
        }

        return articles
    }

    private fun parseElement(
        element: Element,
        feed: NewsSourceFeed,
        nowMillis: Long
    ): NewsArticle? {
        val rawTitle = firstTagText(element, "title")
        val cleanTitle = cleanHtml(rawTitle)
        if (cleanTitle.isBlank()) return null

        val link = extractLink(element)
        if (link.isBlank()) return null

        val rawSummary = listOf("description", "summary", "content:encoded", "content")
            .map { firstTagText(element, it) }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()

        val cleanSummary = summarizeToBrief(cleanHtml(rawSummary).ifBlank { cleanTitle })

        val rawDate = listOf("pubDate", "published", "updated", "dc:date")
            .map { firstTagText(element, it) }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()

        val publishedAt = parseDateMillis(rawDate, nowMillis)
        val category = ImpactClassifier.inferCategory(
            title = cleanTitle,
            summary = cleanSummary,
            defaultCategory = feed.defaultCategory
        )
        val impact = ImpactClassifier.classify(
            title = cleanTitle,
            summary = cleanSummary,
            category = category,
            sourceAuthorityWeight = feed.authorityWeight,
            publishedAtMillis = publishedAt,
            nowMillis = nowMillis
        )

        return NewsArticle(
            id = stableId(link, cleanTitle),
            title = cleanTitle,
            summary = cleanSummary,
            url = link,
            sourceName = feed.name,
            category = category,
            publishedAtMillis = publishedAt,
            impactLevel = impact.level,
            impactScore = impact.score,
            impactReason = impact.reason
        )
    }

    private fun firstTagText(parent: Element, tagName: String): String {
        val nodes = parent.getElementsByTagName(tagName)
        if (nodes.length == 0) return ""
        return nodes.item(0)?.textContent?.trim().orEmpty()
    }

    private fun extractLink(parent: Element): String {
        val nodes = parent.getElementsByTagName("link")
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val href = el.getAttribute("href").trim()
            if (href.isNotBlank()) return href
            val text = el.textContent.trim()
            if (text.isNotBlank()) return text
        }
        return ""
    }

    fun cleanHtml(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace(Regex("<!\\[CDATA\\[(.*?)]]>", RegexOption.DOT_MATCHES_ALL), "$1")
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun summarizeToBrief(text: String, maxWords: Int = 60): String {
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size <= maxWords) return words.joinToString(" ")
        return words.take(maxWords).joinToString(" ") + "…"
    }

    fun parseDateMillis(raw: String, fallbackMillis: Long): Long {
        if (raw.isBlank()) return fallbackMillis
        val formatters = listOf(
            DateTimeFormatter.RFC_1123_DATE_TIME,
            DateTimeFormatter.ISO_OFFSET_DATE_TIME,
            DateTimeFormatter.ISO_ZONED_DATE_TIME,
            DateTimeFormatter.ISO_INSTANT
        )
        for (formatter in formatters) {
            try {
                return ZonedDateTime.parse(raw, formatter).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) {
            }
        }
        try {
            return Instant.parse(raw).toEpochMilli()
        } catch (_: DateTimeParseException) {
        }
        return fallbackMillis
    }

    private fun stableId(url: String, title: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$url|$title".toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
