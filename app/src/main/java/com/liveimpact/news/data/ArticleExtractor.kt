package com.liveimpact.news.data

import com.liveimpact.news.domain.ArticleBlock
import com.liveimpact.news.domain.ArticleUrlPolicy
import com.liveimpact.news.domain.ExtractedArticle
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import kotlin.math.max

object ArticleExtractor {

    private const val MAX_HTML_CHARS = 3_000_000
    private const val MAX_BLOCKS = 120

    private val noiseSelector = listOf(
        "script", "style", "noscript", "iframe", "svg", "canvas",
        "form", "input", "button", "select", "textarea",
        "nav", "aside", "footer", "header",
        "[role=navigation]", "[role=banner]", "[role=complementary]", "[aria-hidden=true]"
    ).joinToString(", ")

    private val noiseClassOrIdRegex = Regex(
        "(^|[-_\\s])(ad|ads|advert|advertisement|sponsor|sponsored|promo|promotion|newsletter|subscribe|subscription|signup|sign-up|related|recommend|recommended|most-read|trending|popular|social|share|sharing|comment|comments|cookie|consent|gdpr|popup|modal|outbrain|taboola|sidebar|rail|ticker|paywall-banner)([-_\\s]|$)",
        RegexOption.IGNORE_CASE
    )

    private val paywallRegex = Regex(
        "(subscribe to continue|already a subscriber|create a free account|sign in to read|for subscribers only|unlock this article)",
        RegexOption.IGNORE_CASE
    )

    private val semanticBodySelectors = listOf(
        "[itemprop=articleBody]",
        "article",
        "[role=main] article",
        ".article-body",
        ".story-body",
        ".ArticleBody-articleBody",
        ".content__article-body",
        ".post-content",
        ".entry-content",
        "main"
    )

    fun extract(
        rawHtml: String,
        articleUrl: String,
        fallbackTitle: String
    ): ExtractedArticle? {
        if (rawHtml.isBlank() || rawHtml.length > MAX_HTML_CHARS) return null
        if (!ArticleUrlPolicy.isAllowedInAppUrl(articleUrl)) return null

        val doc = try {
            Jsoup.parse(rawHtml, articleUrl)
        } catch (_: Exception) {
            return null
        }

        val jsonLd = parseArticleJsonLd(doc)

        val title = sequenceOf(
            jsonLd.headline,
            metaContent(doc, "meta[property=og:title]"),
            metaContent(doc, "meta[name=twitter:title]"),
            doc.selectFirst("h1")?.text(),
            doc.title()
        ).mapNotNull { it?.trim() }
            .firstOrNull { it.isNotBlank() }
            ?: fallbackTitle

        val author = sequenceOf(
            jsonLd.author,
            metaContent(doc, "meta[name=author]"),
            metaContent(doc, "meta[property=article:author]"),
            doc.selectFirst("[rel=author], [itemprop=author], .byline__name, .byline")?.text()
        ).mapNotNull { it?.trim() }
            .firstOrNull { it.isNotBlank() && it.length <= 120 && !it.startsWith("http") }

        val publishedDate = sequenceOf(
            jsonLd.datePublished,
            metaContent(doc, "meta[property=article:published_time]"),
            metaContent(doc, "meta[name=pubdate]"),
            doc.selectFirst("time[datetime]")?.attr("datetime"),
            doc.selectFirst("time")?.text()
        ).mapNotNull { it?.trim() }
            .firstOrNull { it.isNotBlank() && it.length <= 64 }

        val coverImageUrl = sequenceOf(
            jsonLd.imageUrl,
            metaContent(doc, "meta[property=og:image]"),
            metaContent(doc, "meta[name=twitter:image]")
        ).mapNotNull { normalizeSafeImageUrl(it, articleUrl) }
            .firstOrNull()

        val paywalled = paywallRegex.containsMatchIn(doc.text())

        // Strip ads, nav, forms, scripts, and tracking widgets before body extraction
        stripNoise(doc)

        val semanticContainer = semanticBodySelectors
            .asSequence()
            .mapNotNull { doc.selectFirst(it) }
            .firstOrNull { candidate ->
                candidate.select("p").sumOf { it.text().length } >= 180
            }

        val (bodyRoot, method) = if (semanticContainer != null) {
            semanticContainer to if (jsonLd.headline != null) "JSON-LD / Semantic" else "Semantic HTML"
        } else {
            val heuristic = findBestContentContainer(doc)
            if (heuristic != null) {
                heuristic to "Readability Heuristic"
            } else {
                doc.body() to "Fallback Body"
            }
        }

        val blocks = extractBlocks(bodyRoot, articleUrl, coverImageUrl)
        val totalWords = blocks.sumOf { block ->
            when (block) {
                is ArticleBlock.Paragraph -> block.text.split(Regex("\\s+")).size
                is ArticleBlock.Heading -> block.text.split(Regex("\\s+")).size
                is ArticleBlock.Quote -> block.text.split(Regex("\\s+")).size
                is ArticleBlock.BulletItem -> block.text.split(Regex("\\s+")).size
                is ArticleBlock.Image -> 0
            }
        }

        val minWords = if (paywalled) 12 else 25
        if (totalWords < minWords) return null

        return ExtractedArticle(
            url = articleUrl,
            title = title,
            author = author,
            publishedDate = publishedDate,
            coverImageUrl = coverImageUrl,
            blocks = blocks,
            estimatedReadMinutes = max(1, totalWords / 220),
            isPartialOrPaywalled = paywalled,
            extractionMethod = method
        )
    }

    private fun stripNoise(doc: Document) {
        doc.select(noiseSelector).remove()
        val candidates = doc.select("*").toList()
        for (el in candidates) {
            if (el.tagName() in setOf("html", "body", "article", "main")) continue
            val classAndId = "${el.className()} ${el.id()}"
            if (classAndId.isNotBlank() && noiseClassOrIdRegex.containsMatchIn(classAndId)) {
                // Keep if it contains substantial article paragraphs and is not explicitly an ad container
                val textLen = el.select("p").sumOf { it.text().length }
                val isExplicitAd = classAndId.contains("ad", ignoreCase = true) ||
                    classAndId.contains("promo", ignoreCase = true) ||
                    classAndId.contains("newsletter", ignoreCase = true) ||
                    classAndId.contains("related", ignoreCase = true) ||
                    classAndId.contains("sidebar", ignoreCase = true)
                if (isExplicitAd || textLen < 200) {
                    el.remove()
                }
            }
        }
    }

    private fun findBestContentContainer(doc: Document): Element? {
        var best: Element? = null
        var bestScore = 0.0
        for (el in doc.select("div, section")) {
            val paragraphs = el.select("> p, > div > p")
            if (paragraphs.size < 2) continue
            val textLen = paragraphs.sumOf { it.text().length }
            if (textLen < 200) continue
            val linkTextLen = el.select("a").sumOf { it.text().length }
            val linkDensity = linkTextLen.toDouble() / max(1, textLen)
            if (linkDensity > 0.45) continue
            val commas = paragraphs.sumOf { it.text().count { c -> c == ',' } }
            val score = textLen * (1.0 - linkDensity) + commas * 15.0
            if (score > bestScore) {
                bestScore = score
                best = el
            }
        }
        return best
    }

    private fun extractBlocks(
        root: Element?,
        baseUrl: String,
        coverImageUrl: String?
    ): List<ArticleBlock> {
        if (root == null) return emptyList()
        val blocks = mutableListOf<ArticleBlock>()
        val seenText = HashSet<String>()
        val seenImages = HashSet<String>()
        if (coverImageUrl != null) seenImages.add(normalizeImageKey(coverImageUrl))

        val elements = root.select("h2, h3, p, blockquote, li, figure, img")
        for (el in elements) {
            if (blocks.size >= MAX_BLOCKS) break
            when (el.tagName().lowercase()) {
                "h2", "h3" -> {
                    val text = el.text().trim()
                    if (text.length in 4..200 && seenText.add(text)) {
                        blocks.add(ArticleBlock.Heading(text))
                    }
                }
                "blockquote" -> {
                    val text = el.text().trim()
                    if (text.length >= 20 && seenText.add(text)) {
                        blocks.add(ArticleBlock.Quote(text))
                    }
                }
                "li" -> {
                    if (el.parents().any { it.tagName() == "nav" }) continue
                    val text = el.text().trim()
                    if (text.length >= 15 && seenText.add(text)) {
                        blocks.add(ArticleBlock.BulletItem(text))
                    }
                }
                "p" -> {
                    if (el.parents().any { it.tagName() == "blockquote" || it.tagName() == "figcaption" }) continue
                    val text = el.text().trim()
                    if (text.length >= 25 && !isBoilerplateLine(text) && seenText.add(text)) {
                        blocks.add(ArticleBlock.Paragraph(text))
                    }
                }
                "figure" -> {
                    val img = el.selectFirst("img") ?: continue
                    val imgUrl = resolveImageFromElement(img, baseUrl) ?: continue
                    if (seenImages.add(normalizeImageKey(imgUrl))) {
                        val caption = el.selectFirst("figcaption")?.text()?.trim()?.takeIf { it.isNotBlank() }
                        blocks.add(ArticleBlock.Image(imgUrl, caption))
                    }
                }
                "img" -> {
                    if (el.parents().any { it.tagName() == "figure" }) continue
                    val imgUrl = resolveImageFromElement(el, baseUrl) ?: continue
                    if (seenImages.add(normalizeImageKey(imgUrl))) {
                        val alt = el.attr("alt").trim().takeIf { it.length in 6..180 }
                        blocks.add(ArticleBlock.Image(imgUrl, alt))
                    }
                }
            }
        }
        return blocks
    }

    private fun normalizeImageKey(url: String): String {
        val noFragment = url.substringBefore('#')
        val noQuery = noFragment.substringBefore('?')
        return noQuery.trimEnd('/').lowercase()
    }

    private fun resolveImageFromElement(img: Element, baseUrl: String): String? {
        val width = img.attr("width").toIntOrNull()
        val height = img.attr("height").toIntOrNull()
        if ((width != null && width <= 4) || (height != null && height <= 4)) return null

        val candidate = listOf("src", "data-src", "data-original")
            .map { img.absUrl(it).ifBlank { img.attr(it) } }
            .firstOrNull { it.isNotBlank() }
            ?: return null

        return normalizeSafeImageUrl(candidate, baseUrl)
    }

    private fun normalizeSafeImageUrl(raw: String?, baseUrl: String): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        val resolved = if (trimmed.startsWith("//")) "https:$trimmed"
        else if (trimmed.startsWith("/")) {
            val origin = Regex("^(https://[^/]+)").find(baseUrl)?.groupValues?.getOrNull(1) ?: return null
            "$origin$trimmed"
        } else trimmed

        if (!ArticleUrlPolicy.isAllowedInAppUrl(resolved)) return null
        if (AdBlockEngine.shouldBlock(resolved, isMainFrame = false)) return null
        return resolved
    }

    private fun isBoilerplateLine(text: String): Boolean {
        val lower = text.lowercase()
        return lower.startsWith("sign up for ") ||
            lower.startsWith("subscribe to ") ||
            lower.contains("all rights reserved") ||
            lower.contains("cookie policy") ||
            lower.contains("privacy policy")
    }

    private fun metaContent(doc: Document, selector: String): String? {
        return doc.selectFirst(selector)?.attr("content")?.trim()?.takeIf { it.isNotBlank() }
    }

    private data class JsonLdArticleMeta(
        val headline: String? = null,
        val author: String? = null,
        val datePublished: String? = null,
        val imageUrl: String? = null
    )

    private fun parseArticleJsonLd(doc: Document): JsonLdArticleMeta {
        for (script in doc.select("script[type=application/ld+json]")) {
            val raw = script.data().trim()
            if (raw.isBlank()) continue
            try {
                val root = if (raw.startsWith("[")) JSONArray(raw).optJSONObject(0) else JSONObject(raw)
                val target = findArticleNode(root) ?: continue
                val headline = target.optString("headline").takeIf { it.isNotBlank() }
                val date = target.optString("datePublished").takeIf { it.isNotBlank() }
                val author = when (val a = target.opt("author")) {
                    is JSONObject -> a.optString("name").takeIf { it.isNotBlank() }
                    is JSONArray -> a.optJSONObject(0)?.optString("name")?.takeIf { it.isNotBlank() }
                    is String -> a.takeIf { it.isNotBlank() }
                    else -> null
                }
                val image = when (val img = target.opt("image")) {
                    is JSONObject -> img.optString("url").takeIf { it.isNotBlank() }
                    is JSONArray -> {
                        val first = img.opt(0)
                        when (first) {
                            is JSONObject -> first.optString("url").takeIf { it.isNotBlank() }
                            is String -> first.takeIf { it.isNotBlank() }
                            else -> null
                        }
                    }
                    is String -> img.takeIf { it.isNotBlank() }
                    else -> null
                }
                if (headline != null || author != null || date != null || image != null) {
                    return JsonLdArticleMeta(headline, author, date, image)
                }
            } catch (_: Exception) {
            }
        }
        return JsonLdArticleMeta()
    }

    private fun findArticleNode(obj: JSONObject?): JSONObject? {
        if (obj == null) return null
        val type = obj.opt("@type")?.toString().orEmpty()
        if (type.contains("Article", ignoreCase = true) || type.contains("NewsArticle", ignoreCase = true)) {
            return obj
        }
        val graph = obj.optJSONArray("@graph") ?: return null
        for (i in 0 until graph.length()) {
            val child = graph.optJSONObject(i) ?: continue
            val childType = child.opt("@type")?.toString().orEmpty()
            if (childType.contains("Article", ignoreCase = true)) return child
        }
        return null
    }
}
