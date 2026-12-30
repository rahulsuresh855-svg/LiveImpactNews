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
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

object RssNewsParser {

    private val numericEntityRegex = Regex("&#(x?[0-9a-fA-F]+);")
    private val spaceDateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
    private val rfcZoneTextFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.ENGLISH)
    private val rfcNoSecZoneTextFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm zzz", Locale.ENGLISH)
    private val rfcNoSecOffsetFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm Z", Locale.ENGLISH)

    private const val MAX_XML_CHARS = 2_500_000
    private const val MAX_ITEMS_PER_FEED = 100

    fun parse(
        xmlContent: String,
        feed: NewsSourceFeed,
        nowMillis: Long = System.currentTimeMillis()
    ): List<NewsArticle> {
        if (xmlContent.isBlank() || xmlContent.length > MAX_XML_CHARS) return emptyList()
        val doc = try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { isXIncludeAware = false }
                runCatching { isExpandEntityReferences = false }
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
            }
            factory.newDocumentBuilder().parse(InputSource(StringReader(xmlContent.trim())))
        } catch (_: Exception) {
            return emptyList()
        }

        val articles = mutableListOf<NewsArticle>()
        val undatedFallback = (nowMillis - 12 * 3_600_000L).coerceAtLeast(0L)

        val rssItems = doc.getElementsByTagName("item")
        val rssLimit = minOf(rssItems.length, MAX_ITEMS_PER_FEED)
        for (i in 0 until rssLimit) {
            val node = rssItems.item(i)
            if (node.nodeType == Node.ELEMENT_NODE) {
                parseElement(node as Element, feed, nowMillis, undatedFallback)?.let(articles::add)
            }
        }

        if (articles.isEmpty()) {
            val atomEntries = doc.getElementsByTagName("entry")
            val atomLimit = minOf(atomEntries.length, MAX_ITEMS_PER_FEED)
            for (i in 0 until atomLimit) {
                val node = atomEntries.item(i)
                if (node.nodeType == Node.ELEMENT_NODE) {
                    parseElement(node as Element, feed, nowMillis, undatedFallback)?.let(articles::add)
                }
            }
        }

        return articles
    }

    private fun parseElement(
        element: Element,
        feed: NewsSourceFeed,
        nowMillis: Long,
        undatedFallback: Long
    ): NewsArticle? {
        val rawTitle = firstTagText(element, "title")
        val cleanTitle = cleanHtml(rawTitle)
        if (cleanTitle.isBlank()) return null

        val link = extractLink(element)
        if (!isSafeWebUrl(link)) return null

        val rawSummary = listOf("description", "summary", "content:encoded", "content")
            .map { firstTagText(element, it) }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()

        val cleanSummary = summarizeToBrief(cleanHtml(rawSummary).ifBlank { cleanTitle })

        val rawDate = listOf("pubDate", "published", "updated", "dc:date")
            .map { firstTagText(element, it) }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()

        val publishedAt = parseDateMillis(rawDate, undatedFallback)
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

        val thumbnailUrl = extractThumbnailUrl(element, rawSummary)

        return NewsArticle(
            id = stableId(link),
            title = cleanTitle,
            summary = cleanSummary,
            url = link,
            sourceName = feed.name,
            category = category,
            publishedAtMillis = publishedAt,
            impactLevel = impact.level,
            impactScore = impact.score,
            impactReason = impact.reason,
            thumbnailUrl = thumbnailUrl
        )
    }

    private fun extractThumbnailUrl(parent: Element, rawSummary: String): String? {
        val candidates = mutableListOf<String>()
        for (tag in listOf("media:content", "media:thumbnail", "enclosure")) {
            val nodes = parent.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                val type = el.getAttribute("type").trim().lowercase(Locale.ROOT)
                if (tag == "enclosure" && type.isNotEmpty() && !type.startsWith("image/")) continue
                val url = el.getAttribute("url").trim()
                if (url.isNotBlank()) candidates.add(url)
            }
        }
        if (candidates.isEmpty() && rawSummary.isNotBlank()) {
            val imgMatch = Regex("<img[^>]+src\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
                .find(rawSummary)
            imgMatch?.groupValues?.getOrNull(1)?.trim()?.let { candidates.add(it) }
        }
        return candidates.firstOrNull { candidate ->
            val lower = candidate.lowercase(Locale.ROOT)
            lower.startsWith("https://") && isSafeWebUrl(candidate)
        }
    }

    private fun firstTagText(parent: Element, tagName: String): String {
        val nodes = parent.getElementsByTagName(tagName)
        if (nodes.length == 0) return ""
        return nodes.item(0)?.textContent?.trim().orEmpty()
    }

    private fun extractLink(parent: Element): String {
        val nodes = parent.getElementsByTagName("link")
        var fallbackLink = ""
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val rel = el.getAttribute("rel").trim().lowercase(Locale.ROOT)
            val href = el.getAttribute("href").trim()
            if (href.isNotBlank()) {
                if (rel == "alternate" || rel.isEmpty()) return href
                if (fallbackLink.isBlank() && rel != "self" && rel != "enclosure") {
                    fallbackLink = href
                }
                continue
            }
            val text = el.textContent.trim()
            if (text.isNotBlank() && fallbackLink.isBlank()) {
                fallbackLink = text
            }
        }
        return fallbackLink
    }

    fun cleanHtml(raw: String): String {
        if (raw.isBlank()) return ""
        var cleaned = raw
            .replace(Regex("<!\\[CDATA\\[(.*?)]]>", RegexOption.DOT_MATCHES_ALL), "$1")
            .replace(Regex("<[^>]*>"), " ")
        cleaned = decodeEntities(cleaned)
        // Strip again in case entities were double-escaped (e.g. &lt;p&gt;)
        cleaned = cleaned
            .replace(Regex("<[^>]*>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned
    }

    private fun decodeEntities(input: String): String {
        val namedDecoded = input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace("&rsquo;", "'")
            .replace("&lsquo;", "'")
            .replace("&ldquo;", "\"")
            .replace("&rdquo;", "\"")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")

        return numericEntityRegex.replace(namedDecoded) { match ->
            val code = match.groupValues[1]
            val cp = if (code.startsWith("x", ignoreCase = true)) {
                code.substring(1).toIntOrNull(16)
            } else {
                code.toIntOrNull(10)
            }
            if (cp != null && Character.isValidCodePoint(cp)) {
                String(Character.toChars(cp))
            } else {
                match.value
            }
        }
    }

    fun summarizeToBrief(text: String, maxWords: Int = 60): String {
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size <= maxWords) return words.joinToString(" ")
        return words.take(maxWords).joinToString(" ") + "…"
    }

    fun parseDateMillis(raw: String, fallbackMillis: Long): Long {
        if (raw.isBlank()) return fallbackMillis
        val trimmed = raw.trim()

        val zonedFormatters = listOf(
            DateTimeFormatter.RFC_1123_DATE_TIME,
            rfcZoneTextFormatter,
            rfcNoSecZoneTextFormatter,
            rfcNoSecOffsetFormatter,
            DateTimeFormatter.ISO_OFFSET_DATE_TIME,
            DateTimeFormatter.ISO_ZONED_DATE_TIME,
            DateTimeFormatter.ISO_INSTANT
        )
        for (formatter in zonedFormatters) {
            try {
                return ZonedDateTime.parse(trimmed, formatter).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) {
            }
        }

        try {
            return Instant.parse(trimmed).toEpochMilli()
        } catch (_: DateTimeParseException) {
        }

        val localFormatters = listOf(
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            spaceDateTimeFormatter
        )
        for (formatter in localFormatters) {
            try {
                return LocalDateTime.parse(trimmed, formatter).toInstant(ZoneOffset.UTC).toEpochMilli()
            } catch (_: DateTimeParseException) {
            }
        }

        try {
            return LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        } catch (_: DateTimeParseException) {
        }

        return fallbackMillis
    }

    private fun isSafeWebUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.ROOT)
        return lower.startsWith("https://") || lower.startsWith("http://")
    }

    private fun stableId(url: String): String {
        val normalized = url.trim().removeSuffix("/")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
