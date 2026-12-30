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

    @Test
    fun `substring false positives like award software orbit and said do not inflate to HIGH`() {
        val now = 1_700_000_000_000L
        val assessment = ImpactClassifier.classify(
            title = "Software award winners announced as couple said orbit looks forward",
            summary = "Olive oil and stuffed peppers featured in default recipe guide.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now - 10 * 60_000L,
            nowMillis = now
        )

        assertEquals(ImpactLevel.LOW, assessment.level)
    }

    @Test
    fun `de-escalating headline dampens high impact score`() {
        val now = 1_700_000_000_000L
        val assessment = ImpactClassifier.classify(
            title = "No recession expected as inflation fears ease, economists say",
            summary = "Analysts noted recession risks have been ruled out for now.",
            category = NewsCategory.MARKETS,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now - 60 * 60_000L,
            nowMillis = now
        )

        assertTrue(assessment.level != ImpactLevel.HIGH)
        assertTrue(assessment.reason.contains("De-escalating"))
    }

    @Test
    fun `exact score calculation matches formula`() {
        val now = 1_700_000_000_000L
        // 12 (base) + 12 (authority) + 26 (flooding) + 8 (title) + 5 (WORLD) = 63
        val assessment = ImpactClassifier.classify(
            title = "Local flooding reported on coastal road",
            summary = "Crews clear storm drains.",
            category = NewsCategory.WORLD,
            sourceAuthorityWeight = 12,
            publishedAtMillis = now - 10 * 60_000L,
            nowMillis = now
        )
        assertEquals(63, assessment.score)
        assertEquals(ImpactLevel.MID, assessment.level)
    }

    @Test
    fun `boundary between LOW and MID at 37 and 38`() {
        val now = 1_700_000_000_000L
        // 12 + 12 (auth) + 13 (forecast in summary) = 37 -> LOW
        val at37 = ImpactClassifier.classify(
            title = "Weekly briefing",
            summary = "Annual forecast released today.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 12,
            publishedAtMillis = now - 5 * 3_600_000L,
            nowMillis = now
        )
        assertEquals(37, at37.score)
        assertEquals(ImpactLevel.LOW, at37.level)

        // 12 + 10 (auth) + 16 (treaty in summary) = 38 -> MID
        val at38 = ImpactClassifier.classify(
            title = "Diplomatic note",
            summary = "Officials discussed a bilateral treaty.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now - 5 * 3_600_000L,
            nowMillis = now
        )
        assertEquals(38, at38.score)
        assertEquals(ImpactLevel.MID, at38.level)
    }

    @Test
    fun `boundary between MID and HIGH at 64 and 65`() {
        val now = 1_700_000_000_000L
        // 12 + 12 (auth) + 26 (bankruptcy) + 8 (title) + 6 (MARKETS) = 64 -> MID
        val at64 = ImpactClassifier.classify(
            title = "Firm files for bankruptcy",
            summary = "Court proceedings begin next week.",
            category = NewsCategory.MARKETS,
            sourceAuthorityWeight = 12,
            publishedAtMillis = now - 5 * 3_600_000L,
            nowMillis = now
        )
        assertEquals(64, at64.score)
        assertEquals(ImpactLevel.MID, at64.level)

        // 12 + 12 (auth) + 28 (war) + 8 (title) + 5 (WORLD) = 65 -> HIGH
        val at65 = ImpactClassifier.classify(
            title = "Border war escalates",
            summary = "Regional forces mobilized.",
            category = NewsCategory.WORLD,
            sourceAuthorityWeight = 12,
            publishedAtMillis = now - 10 * 60_000L,
            nowMillis = now
        )
        assertEquals(65, at65.score)
        assertEquals(ImpactLevel.HIGH, at65.level)
    }

    @Test
    fun `plural and inflected keywords are matched accurately`() {
        val now = 1_700_000_000_000L
        val assessment = ImpactClassifier.classify(
            title = "Missile strikes and earthquakes hit region",
            summary = "Multiple attacks and floods reported across provinces.",
            category = NewsCategory.WORLD,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now - 15 * 60_000L,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, assessment.level)
        assertTrue(assessment.score >= 65)
    }

    @Test
    fun `ambiguous words like default and idiom metaphors do not trigger HIGH`() {
        val now = 1_700_000_000_000L
        val defaultApp = ImpactClassifier.classify(
            title = "App updates default dark theme settings",
            summary = "Users can change the default font size.",
            category = NewsCategory.TECH,
            sourceAuthorityWeight = 9,
            publishedAtMillis = now - 10 * 60_000L,
            nowMillis = now
        )
        assertEquals(ImpactLevel.LOW, defaultApp.level)

        val idiomHeadline = ImpactClassifier.classify(
            title = "Retailers enter price war after browser crash fix",
            summary = "Shoppers avoid panic attack during holiday sales.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now - 10 * 60_000L,
            nowMillis = now
        )
        assertEquals(ImpactLevel.LOW, idiomHeadline.level)
    }

    @Test
    fun `newly added disaster and security keywords classify as HIGH`() {
        val now = 1_700_000_000_000L
        val cyclone = ImpactClassifier.classify(
            title = "Cyclone makes landfall triggering mass evacuation",
            summary = "Wildfires and train derailment also disrupted transit.",
            category = NewsCategory.WORLD,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now - 20 * 60_000L,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, cyclone.level)
    }

    @Test
    fun `synonymous high impact keywords do not stack past group and high bonus caps`() {
        val now = 1_700_000_000_000L
        // "interest rate" + "rate cut" + "rate hike" share group "rates"; "fed" + "central bank" share "central_bank"
        val assessment = ImpactClassifier.classify(
            title = "Fed and central bank debate interest rate cut or rate hike",
            summary = "Decision expected later today.",
            category = NewsCategory.MARKETS,
            sourceAuthorityWeight = 12,
            publishedAtMillis = now - 5 * 3_600_000L,
            nowMillis = now
        )
        // Base 24 + rates(36) + central_bank(32) -> highSum 68 capped at 56 + MARKETS(6) = 86 (not 100!)
        assertEquals(86, assessment.score)
        assertEquals(ImpactLevel.HIGH, assessment.level)
    }

    @Test
    fun `economic de-escalation does not suppress unrelated severe physical event`() {
        val now = 1_700_000_000_000L
        val assessment = ImpactClassifier.classify(
            title = "Missile attack strikes port; economists say no recession expected",
            summary = "Emergency crews responded to the blast.",
            category = NewsCategory.WORLD,
            sourceAuthorityWeight = 12,
            publishedAtMillis = now - 10 * 60_000L,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, assessment.level)
        assertTrue(assessment.score >= 65)
    }

    @Test
    fun `old high impact event retains HIGH classification without age penalty`() {
        val now = 1_700_000_000_000L
        val oldEvent = ImpactClassifier.classify(
            title = "Major earthquake triggers tsunami warning",
            summary = "Coastal evacuation ordered.",
            category = NewsCategory.WORLD,
            sourceAuthorityWeight = 12,
            publishedAtMillis = now - 72 * 3_600_000L,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, oldEvent.level)
    }

    @Test
    fun `malayalam high mid and low headlines classify accurately`() {
        val now = 1_700_000_000_000L

        val mlHigh = ImpactClassifier.classify(
            title = "വയനാട്ടിൽ ഉരുൾപൊട്ടൽ; ജില്ലയിൽ റെഡ് അലർട്ട് പ്രഖ്യാപിച്ചു",
            summary = "അടിയന്തര രക്ഷാപ്രവർത്തനം തുടരുന്നു.",
            category = NewsCategory.MALAYALAM,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now - 10 * 60_000L,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, mlHigh.level)

        val mlMidAccident = ImpactClassifier.classify(
            title = "ദേശീയപാതയിൽ വാഹനാപകടം; ഗതാഗത തടസ്സം",
            summary = "പോലീസ് സ്ഥലത്തെത്തി.",
            category = NewsCategory.MALAYALAM,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now - 20 * 60_000L,
            nowMillis = now
        )
        assertEquals(ImpactLevel.MID, mlMidAccident.level)

        val mlLow = ImpactClassifier.classify(
            title = "പുതിയ സിനിമ വിശേഷങ്ങളും രുചിക്കൂട്ടുകളും",
            summary = "താരത്തിന്റെ അഭിമുഖം.",
            category = NewsCategory.MALAYALAM,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now - 60 * 60_000L,
            nowMillis = now
        )
        assertEquals(ImpactLevel.LOW, mlLow.level)
    }

    @Test
    fun `speculative rumours are dampened compared to confirmed events`() {
        val now = 1_700_000_000_000L
        val speculative = ImpactClassifier.classify(
            title = "Unconfirmed rumours of bank crisis amid speculation",
            summary = "Analysts predict volatility might happen.",
            category = NewsCategory.MARKETS,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now - 10 * 60_000L,
            nowMillis = now
        )
        val confirmed = ImpactClassifier.classify(
            title = "Bank crisis deepens after regulatory intervention",
            summary = "Depositors queued outside branches.",
            category = NewsCategory.MARKETS,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now - 10 * 60_000L,
            nowMillis = now
        )
        assertTrue(speculative.score < confirmed.score)
        assertTrue(speculative.level != ImpactLevel.HIGH)
    }

    @Test
    fun `cross publisher duplicate events are merged while distinct events remain`() {
        val now = 1_700_000_000_000L
        val a1 = com.liveimpact.news.domain.NewsArticle(
            id = "id1",
            title = "Federal Reserve announces emergency interest rate cut amid market turmoil",
            summary = "Summary 1",
            url = "https://bbc.example.com/1",
            sourceName = "BBC Business",
            category = NewsCategory.MARKETS,
            publishedAtMillis = now - 10 * 60_000L,
            impactLevel = ImpactLevel.HIGH,
            impactScore = 88,
            impactReason = "High"
        )
        val a2 = com.liveimpact.news.domain.NewsArticle(
            id = "id2",
            title = "Federal Reserve announces emergency interest rate cut in surprise move",
            summary = "Summary 2",
            url = "https://cnbc.example.com/2",
            sourceName = "CNBC Markets",
            category = NewsCategory.MARKETS,
            publishedAtMillis = now - 5 * 60_000L,
            impactLevel = ImpactLevel.HIGH,
            impactScore = 92,
            impactReason = "High"
        )
        val distinct = com.liveimpact.news.domain.NewsArticle(
            id = "id3",
            title = "Tech company launches new AI developer platform",
            summary = "Summary 3",
            url = "https://hn.example.com/3",
            sourceName = "Tech & HN",
            category = NewsCategory.TECH,
            publishedAtMillis = now - 3 * 60_000L,
            impactLevel = ImpactLevel.MID,
            impactScore = 44,
            impactReason = "Mid"
        )

        val deduped = com.liveimpact.news.domain.ArticleDeduplicator.deduplicate(listOf(a1, a2, distinct))
        assertEquals(2, deduped.size)
        assertTrue(deduped.any { it.id == "id2" })
        assertTrue(deduped.any { it.id == "id3" })
    }

    @Test
    fun `sorting prioritizes impact tier then score and freshness while Latest First is chronological`() {
        val now = 1_700_000_000_000L
        val highStrong = com.liveimpact.news.domain.NewsArticle(
            id = "h_strong", title = "H1", summary = "S", url = "https://e.com/1",
            sourceName = "BBC", category = NewsCategory.WORLD,
            publishedAtMillis = now - 20 * 60_000L,
            impactLevel = ImpactLevel.HIGH, impactScore = 95, impactReason = "H"
        )
        val highBorderline = com.liveimpact.news.domain.NewsArticle(
            id = "h_border", title = "H2", summary = "S", url = "https://e.com/2",
            sourceName = "BBC", category = NewsCategory.WORLD,
            publishedAtMillis = now - 10 * 60_000L,
            impactLevel = ImpactLevel.HIGH, impactScore = 66, impactReason = "H"
        )
        val highStale = com.liveimpact.news.domain.NewsArticle(
            id = "h_stale", title = "H3", summary = "S", url = "https://e.com/3",
            sourceName = "BBC", category = NewsCategory.WORLD,
            publishedAtMillis = now - 48 * 3_600_000L,
            impactLevel = ImpactLevel.HIGH, impactScore = 72, impactReason = "H"
        )
        val midFresh = com.liveimpact.news.domain.NewsArticle(
            id = "m_fresh", title = "M1", summary = "S", url = "https://e.com/4",
            sourceName = "NPR", category = NewsCategory.POLITICS,
            publishedAtMillis = now - 2 * 60_000L,
            impactLevel = ImpactLevel.MID, impactScore = 55, impactReason = "M"
        )

        val state = com.liveimpact.news.ui.NewsUiState(
            allArticles = listOf(midFresh, highStale, highBorderline, highStrong),
            sortMode = com.liveimpact.news.domain.SortMode.GROUPED_BY_IMPACT
        )
        val groupedResult = com.liveimpact.news.ui.NewsFeedFilter.compute(state, nowMillis = now)
        assertEquals(
            listOf("h_strong", "h_border", "h_stale", "m_fresh"),
            groupedResult.filteredArticles.map { it.id }
        )

        val latestResult = com.liveimpact.news.ui.NewsFeedFilter.compute(
            state.copy(sortMode = com.liveimpact.news.domain.SortMode.LATEST_FIRST),
            nowMillis = now
        )
        assertEquals(
            listOf("m_fresh", "h_border", "h_strong", "h_stale"),
            latestResult.filteredArticles.map { it.id }
        )
    }
}
