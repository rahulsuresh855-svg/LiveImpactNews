package com.liveimpact.news

import com.liveimpact.news.domain.ImpactClassifier
import com.liveimpact.news.domain.ImpactLevel
import com.liveimpact.news.domain.NewsCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImpactClassifierTest {

    @Test
    fun `breaking central bank rate cut is classified as HIGH impact`() {
        val now = 1_700_000_000_000L
        val assessment = ImpactClassifier.classify(
            title = "Breaking: Federal Reserve announces emergency interest rate cut amid market crash fears",
            summary = "Central bank policymakers acted urgently as inflation and recession risks surge.",
            category = NewsCategory.MARKETS,
            sourceAuthorityWeight = 12,
            publishedAtMillis = now - 5 * 60_000L,
            nowMillis = now
        )

        assertEquals(ImpactLevel.HIGH, assessment.level)
        assertTrue(assessment.score >= 65)
        assertTrue(assessment.reason.contains("High-impact"))
    }

    @Test
    fun `policy or earnings update is classified as MID impact`() {
        val now = 1_700_000_000_000L
        val assessment = ImpactClassifier.classify(
            title = "Tech giant reports quarterly earnings and new AI chip launch",
            summary = "Company leadership outlined its regulation and trade deal outlook.",
            category = NewsCategory.TECH,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now - 90 * 60_000L,
            nowMillis = now
        )

        assertEquals(ImpactLevel.MID, assessment.level)
        assertTrue(assessment.score in 38..64)
    }

    @Test
    fun `lifestyle or weekend review is classified as LOW impact`() {
        val now = 1_700_000_000_000L
        val assessment = ImpactClassifier.classify(
            title = "Weekend travel guide: best coffee recipes and podcast picks",
            summary = "A relaxing lifestyle opinion piece for your Sunday morning.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 8,
            publishedAtMillis = now - 360 * 60_000L,
            nowMillis = now
        )

        assertEquals(ImpactLevel.LOW, assessment.level)
        assertTrue(assessment.score < 38)
    }
}
