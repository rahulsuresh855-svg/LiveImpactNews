package com.liveimpact.news.domain

enum class ImpactLevel(val label: String, val priority: Int) {
    HIGH("High Impact", 3),
    MID("Mid Impact", 2),
    LOW("Low Impact", 1)
}

enum class NewsCategory(val label: String) {
    ALL("All"),
    WORLD("World"),
    MARKETS("Markets"),
    TECH("Tech"),
    POLITICS("Politics"),
    MALAYALAM("Malayalam News"),
    GENERAL("General")
}

enum class SortMode(val label: String) {
    GROUPED_BY_IMPACT("Grouped by Impact"),
    HIGH_IMPACT_FIRST("High Impact First"),
    LATEST_FIRST("Latest First")
}

enum class RefreshInterval(val label: String, val seconds: Int) {
    FAST("30s", 30),
    NORMAL("60s", 60),
    RELAXED("5m", 300),
    MANUAL("Manual", 0)
}

data class NewsSourceFeed(
    val id: String,
    val name: String,
    val url: String,
    val defaultCategory: NewsCategory,
    val authorityWeight: Int = 10
)

data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val url: String,
    val sourceName: String,
    val category: NewsCategory,
    val publishedAtMillis: Long,
    val impactLevel: ImpactLevel,
    val impactScore: Int,
    val impactReason: String,
    val isBookmarked: Boolean = false,
    val thumbnailUrl: String? = null,
    val keralaCategory: KeralaNewsCategory? = null
)
