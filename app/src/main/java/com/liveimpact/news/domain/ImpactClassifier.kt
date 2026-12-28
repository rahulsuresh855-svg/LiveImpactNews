package com.liveimpact.news.domain

import kotlin.math.min

data class ImpactAssessment(
    val level: ImpactLevel,
    val score: Int,
    val reason: String
)

object ImpactClassifier {

    private val highImpactKeywords = mapOf(
        "breaking" to 32,
        "emergency" to 30,
        "war" to 32,
        "ceasefire" to 28,
        "missile" to 28,
        "attack" to 26,
        "crash" to 28,
        "collapse" to 28,
        "recession" to 30,
        "inflation" to 24,
        "interest rate" to 28,
        "rate cut" to 28,
        "rate hike" to 28,
        "federal reserve" to 26,
        "fed " to 22,
        "central bank" to 26,
        "rbi" to 24,
        "earthquake" to 30,
        "tsunami" to 32,
        "hurricane" to 28,
        "evacuation" to 28,
        "cyberattack" to 28,
        "data breach" to 25,
        "sanctions" to 24,
        "default" to 26,
        "bankruptcy" to 26,
        "pandemic" to 30,
        "outbreak" to 24,
        "assassination" to 32,
        "coup" to 30,
        "surge" to 18,
        "plunge" to 24,
        "crisis" to 26,
        "urgent" to 24
    )

    private val midImpactKeywords = mapOf(
        "election" to 18,
        "parliament" to 15,
        "policy" to 15,
        "tariff" to 18,
        "trade deal" to 17,
        "earnings" to 16,
        "gdp" to 18,
        "jobs report" to 18,
        "unemployment" to 17,
        "ipo" to 15,
        "acquisition" to 16,
        "merger" to 16,
        "regulation" to 15,
        "antitrust" to 16,
        "lawsuit" to 14,
        "ai " to 14,
        "artificial intelligence" to 14,
        "semiconductor" to 15,
        "oil" to 15,
        "opec" to 17,
        "summit" to 15,
        "treaty" to 16,
        "protest" to 16,
        "strike" to 15,
        "launch" to 12,
        "forecast" to 13,
        "climate" to 14
    )

    private val lowImpactKeywords = mapOf(
        "review" to -12,
        "opinion" to -14,
        "podcast" to -15,
        "newsletter" to -15,
        "lifestyle" to -15,
        "travel" to -12,
        "recipe" to -18,
        "movie" to -12,
        "celebrity" to -14,
        "entertainment" to -10,
        "horoscope" to -20,
        "quiz" to -18,
        "guide" to -10,
        "tips" to -10,
        "weekend" to -10
    )

    fun classify(
        title: String,
        summary: String,
        category: NewsCategory,
        sourceAuthorityWeight: Int,
        publishedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): ImpactAssessment {
        val text = "${title.lowercase()} ${summary.lowercase()}"
        var score = 20 + sourceAuthorityWeight

        val matchedHigh = mutableListOf<String>()
        val matchedMid = mutableListOf<String>()
        val matchedLow = mutableListOf<String>()

        for ((keyword, weight) in highImpactKeywords) {
            if (text.contains(keyword)) {
                val titleBonus = if (title.lowercase().contains(keyword)) 8 else 0
                score += weight + titleBonus
                matchedHigh.add(keyword.trim())
            }
        }

        var midBonus = 0
        for ((keyword, weight) in midImpactKeywords) {
            if (text.contains(keyword)) {
                val titleBonus = if (title.lowercase().contains(keyword)) 4 else 0
                midBonus += weight + titleBonus
                matchedMid.add(keyword.trim())
            }
        }
        score += min(24, midBonus)

        for ((keyword, weight) in lowImpactKeywords) {
            if (text.contains(keyword)) {
                score += weight
                matchedLow.add(keyword.trim())
            }
        }

        // Category boost for markets & world affairs
        score += when (category) {
            NewsCategory.MARKETS -> 8
            NewsCategory.WORLD -> 6
            NewsCategory.POLITICS -> 5
            NewsCategory.TECH -> 3
            else -> 0
        }

        // Recency boost: very fresh news (< 2 hours) gets a timeliness boost
        val ageMinutes = ((nowMillis - publishedAtMillis).coerceAtLeast(0L)) / 60_000L
        score += when {
            ageMinutes <= 30 -> 10
            ageMinutes <= 120 -> 5
            else -> 0
        }

        val clampedScore = score.coerceIn(5, 100)

        val level = when {
            clampedScore >= 65 -> ImpactLevel.HIGH
            clampedScore >= 38 -> ImpactLevel.MID
            else -> ImpactLevel.LOW
        }

        val reason = when {
            matchedHigh.isNotEmpty() ->
                "High-impact signals: ${matchedHigh.distinct().take(3).joinToString(", ")}"
            matchedMid.isNotEmpty() ->
                "Notable signals: ${matchedMid.distinct().take(3).joinToString(", ")}"
            matchedLow.isNotEmpty() ->
                "Feature / routine topic (${matchedLow.distinct().take(2).joinToString(", ")})"
            level == ImpactLevel.MID ->
                "Developing ${category.label.lowercase()} update"
            else ->
                "General ${category.label.lowercase()} coverage"
        }

        return ImpactAssessment(
            level = level,
            score = min(100, clampedScore),
            reason = reason
        )
    }

    fun inferCategory(title: String, summary: String, defaultCategory: NewsCategory): NewsCategory {
        val text = "${title.lowercase()} ${summary.lowercase()}"
        return when {
            listOf("stock", "market", "fed ", "inflation", "gdp", "earnings", "oil", "crypto", "rbi", "sensex", "nifty")
                .any { text.contains(it) } -> NewsCategory.MARKETS
            listOf("ai ", "artificial intelligence", "software", "chip", "apple", "google", "microsoft", "cyber", "startup")
                .any { text.contains(it) } -> NewsCategory.TECH
            listOf("election", "parliament", "senate", "minister", "president", "bill ", "lawmakers")
                .any { text.contains(it) } -> NewsCategory.POLITICS
            else -> defaultCategory
        }
    }
}
