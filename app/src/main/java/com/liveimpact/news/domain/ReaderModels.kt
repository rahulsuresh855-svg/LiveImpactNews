package com.liveimpact.news.domain

sealed class ArticleBlock {
    data class Heading(val text: String) : ArticleBlock()
    data class Paragraph(val text: String) : ArticleBlock()
    data class Quote(val text: String) : ArticleBlock()
    data class BulletItem(val text: String) : ArticleBlock()
    data class Image(val url: String, val caption: String? = null) : ArticleBlock()
}

data class ExtractedArticle(
    val url: String,
    val title: String,
    val author: String?,
    val publishedDate: String?,
    val coverImageUrl: String?,
    val blocks: List<ArticleBlock>,
    val estimatedReadMinutes: Int,
    val isPartialOrPaywalled: Boolean,
    val extractionMethod: String
)
