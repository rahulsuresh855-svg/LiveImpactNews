package com.liveimpact.news.domain

import java.util.Locale
import kotlin.math.abs

object ArticleDeduplicator {

    private const val EVENT_WINDOW_MILLIS = 6L * 3_600_000L
    private val nonWordRegex = Regex("[^\\p{L}\\p{N}\\s]")
    private val whitespaceRegex = Regex("\\s+")

    private val stopWords = setOf(
        "the", "a", "an", "in", "on", "of", "to", "for", "and", "or", "is", "are",
        "was", "were", "with", "after", "amid", "says", "say", "as", "at", "by",
        "from", "over", "into", "new", "live", "update", "updates", "breaking"
    )

    fun deduplicate(articles: List<NewsArticle>): List<NewsArticle> {
        if (articles.size <= 1) return articles

        val uniqueByIdAndTitle = articles
            .distinctBy { it.id }
            .distinctBy { it.title.lowercase(Locale.ROOT).trim() }

        val kept = ArrayList<NewsArticle>(uniqueByIdAndTitle.size)
        val keptTokens = ArrayList<Set<String>>(uniqueByIdAndTitle.size)

        for (candidate in uniqueByIdAndTitle) {
            val candTokens = tokenize(candidate.title)
            var isDuplicateEvent = false

            if (candTokens.size >= 4 && candidate.publishedAtMillis > 0L) {
                for (i in kept.indices) {
                    val existing = kept[i]
                    if (existing.publishedAtMillis <= 0L) continue
                    if (existing.sourceName == candidate.sourceName) continue
                    if (abs(existing.publishedAtMillis - candidate.publishedAtMillis) > EVENT_WINDOW_MILLIS) continue

                    val existingTokens = keptTokens[i]
                    if (existingTokens.size < 4) continue

                    if (isSimilarEvent(existingTokens, candTokens)) {
                        val mergedBookmark = existing.isBookmarked || candidate.isBookmarked
                        val candidateWins = candidate.impactScore > existing.impactScore ||
                            (candidate.impactScore == existing.impactScore &&
                                (candidate.publishedAtMillis > existing.publishedAtMillis ||
                                    (candidate.publishedAtMillis == existing.publishedAtMillis &&
                                        candidate.id < existing.id)))
                        if (candidateWins) {
                            kept[i] = candidate.copy(isBookmarked = mergedBookmark)
                            keptTokens[i] = candTokens
                        } else if (mergedBookmark && !existing.isBookmarked) {
                            kept[i] = existing.copy(isBookmarked = true)
                        }
                        isDuplicateEvent = true
                        break
                    }
                }
            }

            if (!isDuplicateEvent) {
                kept.add(candidate)
                keptTokens.add(candTokens)
            }
        }

        return kept
    }

    internal fun tokenize(title: String): Set<String> {
        val cleaned = nonWordRegex.replace(title.lowercase(Locale.ROOT), " ")
        return cleaned.split(whitespaceRegex)
            .asSequence()
            .map { it.trim() }
            .filter { it.length >= 2 && it !in stopWords }
            .toSet()
    }

    internal fun isSimilarEvent(a: Set<String>, b: Set<String>): Boolean {
        val intersection = a.count { it in b }
        if (intersection < 4) return false
        val union = a.size + b.size - intersection
        val jaccard = intersection.toDouble() / union.toDouble()
        val minSize = minOf(a.size, b.size)
        val overlap = intersection.toDouble() / minSize.toDouble()
        return jaccard >= 0.60 || overlap >= 0.75
    }
}
