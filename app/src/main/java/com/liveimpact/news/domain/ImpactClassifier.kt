package com.liveimpact.news.domain

import kotlin.math.min

data class ImpactAssessment(
    val level: ImpactLevel,
    val score: Int,
    val reason: String
)

object ImpactClassifier {

    private data class KeywordRule(
        val label: String,
        val regex: Regex,
        val weight: Int
    )

    private fun buildRules(map: Map<String, Int>): List<KeywordRule> =
        map.map { (kw, weight) ->
            val trimmed = kw.trim()
            val pattern = "\\b${Regex.escape(trimmed)}\\b"
            KeywordRule(
                label = trimmed,
                regex = Regex(pattern, RegexOption.IGNORE_CASE),
                weight = weight
            )
        }

    private val highImpactRules = buildRules(
        mapOf(
            "breaking" to 30,
            "emergency" to 28,
            "war" to 30,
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
            "fed" to 22,
            "central bank" to 26,
            "rbi" to 24,
            "earthquake" to 30,
            "tsunami" to 32,
            "hurricane" to 28,
            "evacuation" to 28,
            "cyberattack" to 28,
            "data breach" to 25,
            "sanctions" to 24,
            "default" to 24,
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
    )

    private val midImpactRules = buildRules(
        mapOf(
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
            "ai" to 14,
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
    )

    private val lowImpactRules = buildRules(
        mapOf(
            "review" to -14,
            "opinion" to -16,
            "podcast" to -18,
            "newsletter" to -18,
            "lifestyle" to -16,
            "travel" to -14,
            "recipe" to -20,
            "movie" to -14,
            "celebrity" to -16,
            "entertainment" to -12,
            "horoscope" to -22,
            "quiz" to -20,
            "guide" to -12,
            "tips" to -12,
            "weekend" to -12
        )
    )

    private val deEscalationRegex = Regex(
        "\\b(no recession|fears ease|avoids? shutdown|false alarm|unlikely to|ruled out|eases? fears)\\b",
        RegexOption.IGNORE_CASE
    )

    private val marketsCategoryRegex = Regex(
        "\\b(stock|stocks|market|markets|fed|inflation|gdp|earnings|oil|crypto|rbi|sensex|nifty|nasdaq|dow)\\b",
        RegexOption.IGNORE_CASE
    )
    private val techCategoryRegex = Regex(
        "\\b(ai|artificial intelligence|software|chip|semiconductor|apple|google|microsoft|cyber|cyberattack|startup)\\b",
        RegexOption.IGNORE_CASE
    )
    private val politicsCategoryRegex = Regex(
        "\\b(election|parliament|senate|minister|president|bill|lawmakers|congress|white house)\\b",
        RegexOption.IGNORE_CASE
    )

    fun classify(
        title: String,
        summary: String,
        category: NewsCategory,
        sourceAuthorityWeight: Int,
        publishedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): ImpactAssessment {
        val text = "$title $summary"
        var score = 12 + sourceAuthorityWeight

        val matchedHigh = mutableListOf<String>()
        val matchedMid = mutableListOf<String>()
        val matchedLow = mutableListOf<String>()

        for (rule in highImpactRules) {
            if (rule.regex.containsMatchIn(text)) {
                val titleBonus = if (rule.regex.containsMatchIn(title)) 8 else 0
                score += rule.weight + titleBonus
                matchedHigh.add(rule.label)
            }
        }

        var midBonus = 0
        for (rule in midImpactRules) {
            if (rule.regex.containsMatchIn(text)) {
                val titleBonus = if (rule.regex.containsMatchIn(title)) 4 else 0
                midBonus += rule.weight + titleBonus
                matchedMid.add(rule.label)
            }
        }
        score += min(24, midBonus)

        for (rule in lowImpactRules) {
            if (rule.regex.containsMatchIn(text)) {
                score += rule.weight
                matchedLow.add(rule.label)
            }
        }

        val deEscalated = deEscalationRegex.containsMatchIn(text)

        score += when (category) {
            NewsCategory.MARKETS -> 6
            NewsCategory.WORLD -> 5
            NewsCategory.POLITICS -> 4
            NewsCategory.TECH -> 3
            else -> 0
        }

        val ageMinutes = ((nowMillis - publishedAtMillis).coerceAtLeast(0L)) / 60_000L
        score += when {
            ageMinutes <= 30 -> 8
            ageMinutes <= 120 -> 4
            ageMinutes >= 2880 -> -6
            else -> 0
        }

        if (deEscalated) {
            score = min(score - 25, 60)
        }

        val clampedScore = score.coerceIn(5, 100)

        val level = when {
            clampedScore >= 65 -> ImpactLevel.HIGH
            clampedScore >= 38 -> ImpactLevel.MID
            else -> ImpactLevel.LOW
        }

        val reason = when {
            matchedLow.isNotEmpty() && level == ImpactLevel.LOW ->
                "Feature / routine topic (${matchedLow.distinct().take(2).joinToString(", ")})"
            deEscalated && matchedHigh.isNotEmpty() ->
                "De-escalating update (${matchedHigh.distinct().take(2).joinToString(", ")})"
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
        val scores = mapOf(
            NewsCategory.MARKETS to marketsCategoryRegex.findAll("$title $summary").count(),
            NewsCategory.TECH to techCategoryRegex.findAll("$title $summary").count(),
            NewsCategory.POLITICS to politicsCategoryRegex.findAll("$title $summary").count()
        )
        val best = scores.maxByOrNull { it.value }
        return if (best != null && best.value > 0) best.key else defaultCategory
    }
}
