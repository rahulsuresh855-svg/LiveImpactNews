package com.liveimpact.news

import com.liveimpact.news.domain.ArticleDeduplicator
import com.liveimpact.news.domain.ImpactClassifier
import com.liveimpact.news.domain.ImpactLevel
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.domain.NewsCategory
import com.liveimpact.news.domain.SortMode
import com.liveimpact.news.ui.NewsFeedFilter
import com.liveimpact.news.ui.NewsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImpactClassifierAdversarialTest {

    private val now = 1_700_000_000_000L

    private fun article(
        id: String,
        title: String,
        source: String = "BBC World",
        category: NewsCategory = NewsCategory.WORLD,
        publishedAtMillis: Long = now - 10 * 60_000L,
        score: Int = 50,
        level: ImpactLevel = ImpactLevel.MID,
        bookmarked: Boolean = false
    ) = NewsArticle(
        id = id,
        title = title,
        summary = "Summary for $id",
        url = "https://example.com/$id",
        sourceName = source,
        category = category,
        publishedAtMillis = publishedAtMillis,
        impactLevel = level,
        impactScore = score,
        impactReason = "Reason",
        isBookmarked = bookmarked
    )

    // 1. Verify exact arithmetic of every example from IMPACT_CLASSIFICATION_UPGRADE_REPORT.md
    @Test
    fun `verify exact scoring arithmetic for upgrade report examples`() {
        // Ex 1: 12 + 9 + 3 (TECH) = 24 (LOW)
        val ex1 = ImpactClassifier.classify(
            "App updates default dark theme settings", "", NewsCategory.TECH, 9, now - 10 * 60_000L, now
        )
        assertEquals(24, ex1.score)
        assertEquals(ImpactLevel.LOW, ex1.level)

        // Ex 2: 12 + 10 = 22 (LOW)
        val ex2 = ImpactClassifier.classify(
            "Retailers enter price war after browser crash fix", "", NewsCategory.GENERAL, 10, now - 10 * 60_000L, now
        )
        assertEquals(22, ex2.score)
        assertEquals(ImpactLevel.LOW, ex2.level)

        // Ex 3: 12 + 11 + min(56, 36+38) + (15+4 strike) + 5 (WORLD) = 103 -> 100 (HIGH)
        val ex3 = ImpactClassifier.classify(
            "Missile strikes and earthquakes hit region", "", NewsCategory.WORLD, 11, now - 15 * 60_000L, now
        )
        assertEquals(100, ex3.score)
        assertEquals(ImpactLevel.HIGH, ex3.level)

        // Ex 4: 12 + 12 + 26 + 8 + 5 = 63 -> raised to SEVERE_EVENT_FLOOR (66, HIGH)
        val ex4 = ImpactClassifier.classify(
            "Severe flooding hits coastal towns", "", NewsCategory.WORLD, 12, now - 10 * 60_000L, now
        )
        assertEquals(66, ex4.score)
        assertEquals(ImpactLevel.HIGH, ex4.level)

        // Ex 5: 12 + 12 + min(56, 36+34) + (15+4 strike) + 5 = 104 -> 100 (HIGH)
        val ex5 = ImpactClassifier.classify(
            "Missile attack strikes port; economists say no recession expected", "", NewsCategory.WORLD, 12, now - 10 * 60_000L, now
        )
        assertEquals(100, ex5.score)
        assertEquals(ImpactLevel.HIGH, ex5.level)

        // Ex 6: 12 + 11 + min(56, 40+40) = 79 (HIGH)
        val ex6 = ImpactClassifier.classify(
            "വയനാട്ടിൽ ഉരുൾപൊട്ടൽ; ജില്ലയിൽ റെഡ് അലർട്ട് പ്രഖ്യാപിച്ചു", "", NewsCategory.MALAYALAM, 11, now - 10 * 60_000L, now
        )
        assertEquals(79, ex6.score)
        assertEquals(ImpactLevel.HIGH, ex6.level)

        // Ex 7: 12 + 11 + (14+4) = 41 (MID)
        val ex7 = ImpactClassifier.classify(
            "ദേശീയപാതയിൽ വാഹനാപകടം; ഗതാഗത തടസ്സം", "", NewsCategory.MALAYALAM, 11, now - 20 * 60_000L, now
        )
        assertEquals(41, ex7.score)
        assertEquals(ImpactLevel.MID, ex7.level)

        // Ex 8: 12 + 11 - 14 - 16 = -7 -> 5 (LOW)
        val ex8 = ImpactClassifier.classify(
            "പുതിയ സിനിമ വിശേഷങ്ങളും രുചിക്കൂട്ടുകളും", "", NewsCategory.MALAYALAM, 11, now - 60 * 60_000L, now
        )
        assertEquals(5, ex8.score)
        assertEquals(ImpactLevel.LOW, ex8.level)
    }

    // 2. Freshness, timestamps, decoupling, and deterministic tie-breaking
    @Test
    fun `future, zero, negative, and Long_MAX_VALUE timestamps are validated and cannot dominate sorting`() {
        val minorSkewArticle = article("a_skew", "Minor skew story", publishedAtMillis = now + 2 * 60_000L, score = 70, level = ImpactLevel.HIGH)
        val futureArticle = article("a_future", "Future story", publishedAtMillis = now + 3_600_000L, score = 70, level = ImpactLevel.HIGH)
        val currentArticle = article("a_now", "Current story", publishedAtMillis = now, score = 70, level = ImpactLevel.HIGH)
        val recentArticle = article("a_recent", "Recent story", publishedAtMillis = now - 60 * 60_000L, score = 70, level = ImpactLevel.HIGH)
        val zeroArticle = article("a_zero", "Zero story", publishedAtMillis = 0L, score = 70, level = ImpactLevel.HIGH)
        val negativeArticle = article("a_neg", "Negative story", publishedAtMillis = -5000L, score = 70, level = ImpactLevel.HIGH)
        val overflowArticle = article("a_max", "Max story", publishedAtMillis = Long.MAX_VALUE, score = 70, level = ImpactLevel.HIGH)

        // Minor clock skew (<= 5 min) clamps to now; implausible future (> 5 min), zero, negative, Long.MAX_VALUE -> 0L
        assertEquals(now, NewsFeedFilter.validatedTimestamp(minorSkewArticle.publishedAtMillis, now))
        assertEquals(0L, NewsFeedFilter.validatedTimestamp(futureArticle.publishedAtMillis, now))
        assertEquals(0L, NewsFeedFilter.validatedTimestamp(zeroArticle.publishedAtMillis, now))
        assertEquals(0L, NewsFeedFilter.validatedTimestamp(negativeArticle.publishedAtMillis, now))
        assertEquals(0L, NewsFeedFilter.validatedTimestamp(overflowArticle.publishedAtMillis, now))

        assertEquals(70.0, NewsFeedFilter.effectiveRankScore(minorSkewArticle, now), 0.0001)
        assertEquals(70.0 - 24.0, NewsFeedFilter.effectiveRankScore(futureArticle, now), 0.0001)
        assertEquals(70.0 - 24.0, NewsFeedFilter.effectiveRankScore(overflowArticle, now), 0.0001)
        assertEquals(70.0 - 24.0, NewsFeedFilter.effectiveRankScore(zeroArticle, now), 0.0001)
        assertEquals(70.0 - 24.0, NewsFeedFilter.effectiveRankScore(negativeArticle, now), 0.0001)

        val pool = listOf(zeroArticle, overflowArticle, recentArticle, futureArticle, currentArticle, negativeArticle)

        // In GROUPED_BY_IMPACT, valid current & recent articles must beat implausible future, zero, negative, and Long.MAX_VALUE
        val ranked = NewsFeedFilter.compute(
            NewsUiState(allArticles = pool, sortMode = SortMode.GROUPED_BY_IMPACT),
            nowMillis = now
        ).filteredArticles
        assertEquals(
            listOf("a_now", "a_recent", "a_future", "a_max", "a_neg", "a_zero"),
            ranked.map { it.id }
        )

        // In LATEST_FIRST, valid chronology stays intact and malformed future timestamps sort at the bottom deterministically
        val latest = NewsFeedFilter.compute(
            NewsUiState(allArticles = pool, sortMode = SortMode.LATEST_FIRST),
            nowMillis = now
        ).filteredArticles
        assertEquals(
            listOf("a_now", "a_recent", "a_future", "a_max", "a_neg", "a_zero"),
            latest.map { it.id }
        )

        // Deterministic tie-breaking when validated timestamps and scores are identical
        val t1 = article("id_b", "Tie B", publishedAtMillis = now, score = 80, level = ImpactLevel.HIGH)
        val t2 = article("id_a", "Tie A", publishedAtMillis = now, score = 80, level = ImpactLevel.HIGH)
        val res1 = NewsFeedFilter.compute(NewsUiState(allArticles = listOf(t1, t2), sortMode = SortMode.GROUPED_BY_IMPACT), nowMillis = now)
        val res2 = NewsFeedFilter.compute(NewsUiState(allArticles = listOf(t2, t1), sortMode = SortMode.GROUPED_BY_IMPACT), nowMillis = now)
        assertEquals(listOf("id_a", "id_b"), res1.filteredArticles.map { it.id })
        assertEquals(res1.filteredArticles.map { it.id }, res2.filteredArticles.map { it.id })
    }

    @Test
    fun `impact classification is completely decoupled from publication age`() {
        // 12 + 12 (auth) + 24 (crisis) + 8 (title) + 4 (POLITICS) = 60 (MID) regardless of age
        val fresh = ImpactClassifier.classify("Political crisis deepens", "", NewsCategory.POLITICS, 12, now - 5 * 60_000L, now)
        val threeHours = ImpactClassifier.classify("Political crisis deepens", "", NewsCategory.POLITICS, 12, now - 180 * 60_000L, now)
        val threeDays = ImpactClassifier.classify("Political crisis deepens", "", NewsCategory.POLITICS, 12, now - 72 * 3_600_000L, now)

        assertEquals(60, fresh.score)
        assertEquals(fresh.score, threeHours.score)
        assertEquals(fresh.score, threeDays.score)
        assertEquals(ImpactLevel.MID, fresh.level)
        assertEquals(fresh.level, threeHours.level)
        assertEquals(fresh.level, threeDays.level)
    }

    // 3. Deduplication stress tests
    @Test
    fun `deduplication separates distinct accidents or protests in same location`() {
        val acc1 = article("acc1", "Bus accident in Kochi leaves five injured", source = "Mathrubhumi", category = NewsCategory.MALAYALAM)
        val acc2 = article("acc2", "Bus accident in Kochi leaves two dead", source = "Asianet News", category = NewsCategory.MALAYALAM)
        val prot1 = article("p1", "Protesters clash with police in Kochi over fuel prices", source = "Mathrubhumi", category = NewsCategory.MALAYALAM)
        val prot2 = article("p2", "Protesters clash with police in Kochi over bus fare", source = "Reporter Live", category = NewsCategory.MALAYALAM)

        val deduped = ArticleDeduplicator.deduplicate(listOf(acc1, acc2, prot1, prot2))
        assertEquals(4, deduped.size)
    }

    @Test
    fun `deduplication does not merge Malayalam headlines sharing only generic words`() {
        val ml1 = article("ml1", "കേരളത്തിൽ ശക്തമായ മഴ; ജില്ലകളിൽ അലർട്ട്", source = "Mathrubhumi", category = NewsCategory.MALAYALAM)
        val ml2 = article("ml2", "കേരളത്തിൽ ശക്തമായ മഴ; സ്കൂളുകൾക്ക് അവധി", source = "Asianet News", category = NewsCategory.MALAYALAM)
        val deduped = ArticleDeduplicator.deduplicate(listOf(ml1, ml2))
        assertEquals(2, deduped.size)
    }

    @Test
    fun `deduplication preserves bookmarks regardless of winner and ignores zero timestamps`() {
        val winner = article("id_win", "Federal Reserve announces emergency interest rate cut amid turmoil", source = "BBC", score = 90, bookmarked = false)
        val loserBookmarked = article("id_lose", "Federal Reserve announces emergency interest rate cut in surprise move", source = "CNBC", score = 80, bookmarked = true)

        val deduped = ArticleDeduplicator.deduplicate(listOf(winner, loserBookmarked))
        assertEquals(1, deduped.size)
        assertEquals("id_win", deduped[0].id)
        assertEquals("BBC", deduped[0].sourceName)
        assertEquals("https://example.com/id_win", deduped[0].url)
        assertTrue(deduped[0].isBookmarked)

        // Zero timestamp articles should not be merged as same-window events
        val z1 = article("z1", "Federal Reserve announces emergency interest rate cut amid turmoil", source = "BBC", publishedAtMillis = 0L)
        val z2 = article("z2", "Federal Reserve announces emergency interest rate cut in surprise move", source = "CNBC", publishedAtMillis = 0L)
        assertEquals(2, ArticleDeduplicator.deduplicate(listOf(z1, z2)).size)
    }

    @Test
    fun `deduplication is deterministic regardless of input order on identical scores and timestamps`() {
        val a = article("id_a", "Federal Reserve announces emergency interest rate cut amid turmoil", source = "BBC", publishedAtMillis = now, score = 90)
        val b = article("id_b", "Federal Reserve announces emergency interest rate cut in surprise move", source = "CNBC", publishedAtMillis = now, score = 90)

        val forward = ArticleDeduplicator.deduplicate(listOf(a, b))
        val reverse = ArticleDeduplicator.deduplicate(listOf(b, a))
        assertEquals(1, forward.size)
        assertEquals(1, reverse.size)
        assertEquals(forward[0].id, reverse[0].id)
    }

    // 4. Adversarial language tests
    @Test
    fun `movie shooting and strike idioms do not trigger false impact boosts`() {
        val movieShoot = ImpactClassifier.classify(
            title = "Actor injured during movie shooting in Mumbai",
            summary = "Production paused for two days.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now - 10 * 60_000L,
            nowMillis = now
        )
        assertEquals(ImpactLevel.LOW, movieShoot.level)

        val lightningStrike = ImpactClassifier.classify(
            title = "Lightning strike delays evening football match",
            summary = "Fans waited in the stands.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.LOW, lightningStrike.level)
        assertFalse(lightningStrike.reason.contains("strike"))

        val bowlingStrike = ImpactClassifier.classify(
            title = "Pro bowler scores another bowling strike in finals",
            summary = "Championship concludes tonight.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.LOW, bowlingStrike.level)
        assertFalse(bowlingStrike.reason.contains("strike"))

        val labourStrike = ImpactClassifier.classify(
            title = "Transit workers launch labour strike across capital",
            summary = "Commuters face delays.",
            category = NewsCategory.POLITICS,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertTrue(labourStrike.reason.contains("strike"))
        assertEquals(ImpactLevel.MID, labourStrike.level)
    }

    @Test
    fun `malayalam context idioms do not inflate while genuine disasters classify high`() {
        val tradeWar = ImpactClassifier.classify(
            title = "ആഗോള വിപണിയിൽ വ്യാപാര യുദ്ധം ശക്തമാകുന്നു",
            summary = "തീരുവ വർധനവ് ചർച്ചയാകുന്നു.",
            category = NewsCategory.MALAYALAM,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertTrue(tradeWar.level != ImpactLevel.HIGH)

        val coldWar = ImpactClassifier.classify(
            title = "ശീതയുദ്ധം ചരിത്രത്തിലൂടെ ഒരു തിരിഞ്ഞുനോട്ടം",
            summary = "പുസ്തക പ്രകാശനം നടന്നു.",
            category = NewsCategory.MALAYALAM,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.LOW, coldWar.level)

        val urgentMeeting = ImpactClassifier.classify(
            title = "സമിതിയുടെ അടിയന്തര യോഗം നാളെ ചേരും",
            summary = "പതിവ് അജണ്ടകൾ ചർച്ച ചെയ്യും.",
            category = NewsCategory.MALAYALAM,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.LOW, urgentMeeting.level)

        val earthquake = ImpactClassifier.classify(
            title = "ജില്ലയിൽ ശക്തമായ ഭൂകമ്പം; പ്രളയം മുന്നറിയിപ്പ്",
            summary = "രക്ഷാപ്രവർത്തനം തുടരുന്നു.",
            category = NewsCategory.MALAYALAM,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, earthquake.level)
    }

    @Test
    fun `mixed Malayalam-English headlines and spelling variants classify appropriately`() {
        val mixedHigh = ImpactClassifier.classify(
            title = "കേരളത്തിൽ തീപിടുത്തം; Fire force emergency രക്ഷാപ്രവർത്തനം",
            summary = "പ്രളയ മുന്നറിയിപ്പ്.",
            category = NewsCategory.MALAYALAM,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now - 10 * 60_000L,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, mixedHigh.level)

        val hartal = ImpactClassifier.classify(
            title = "സംസ്ഥാനത്ത് നാളെ ഹർത്താൽ; കടകൾ അടഞ്ഞുകിടക്കും",
            summary = "പ്രതിഷേധം ശക്തം.",
            category = NewsCategory.MALAYALAM,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now - 10 * 60_000L,
            nowMillis = now
        )
        assertTrue(hartal.level != ImpactLevel.LOW)
    }

    // 5. Severe-event score calibration (severe vs routine/historical)
    @Test
    fun `severe flooding reaches HIGH without secondary keywords while routine local flooding does not`() {
        val severeFlood = ImpactClassifier.classify(
            title = "Severe flooding hits coastal towns",
            summary = "Residents moved to shelters.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, severeFlood.level)
        assertEquals(66, severeFlood.score)

        val routineFlood = ImpactClassifier.classify(
            title = "Minor local flooding reported on side street",
            summary = "Traffic cleared after brief rain.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertTrue(routineFlood.level != ImpactLevel.HIGH)
    }

    @Test
    fun `major earthquake reaches HIGH while minor earthquake stays below HIGH`() {
        val majorQuake = ImpactClassifier.classify(
            title = "Magnitude 7.2 earthquake rocks island region",
            summary = "Assessments underway.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, majorQuake.level)
        assertTrue(majorQuake.score >= 65)

        val minorQuake = ImpactClassifier.classify(
            title = "Minor magnitude 3.1 earthquake felt near town",
            summary = "No damage reported.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertTrue(minorQuake.level != ImpactLevel.HIGH)
    }

    @Test
    fun `major cyclone reaches HIGH while routine weather reporting does not`() {
        val majorCyclone = ImpactClassifier.classify(
            title = "Category 4 cyclone makes landfall along coast",
            summary = "High winds reported.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, majorCyclone.level)

        val routineWeather = ImpactClassifier.classify(
            title = "Weather office monitors seasonal storm formation",
            summary = "Light rain and gusty winds forecast for weekend.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.LOW, routineWeather.level)
    }

    @Test
    fun `major landslide reaches HIGH while historical landslide reference does not`() {
        val majorLandslide = ImpactClassifier.classify(
            title = "Major landslide buries mountain highway",
            summary = "Rescue teams deployed.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, majorLandslide.level)

        val historical = ImpactClassifier.classify(
            title = "Remembering the 2018 landslide on its anniversary",
            summary = "Community holds memorial service.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertTrue(historical.level != ImpactLevel.HIGH)
    }

    @Test
    fun `nuclear emergency, major explosion, mass casualty, and major transport disasters reach HIGH`() {
        val nuclear = ImpactClassifier.classify(
            title = "Nuclear emergency declared at power facility",
            summary = "Safety protocols activated.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, nuclear.level)

        val explosion = ImpactClassifier.classify(
            title = "Massive explosion rocks industrial port",
            summary = "Smoke visible across city.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, explosion.level)

        val massCasualty = ImpactClassifier.classify(
            title = "At least 25 killed in factory collapse",
            summary = "Search operations continue.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, massCasualty.level)

        val transportDisaster = ImpactClassifier.classify(
            title = "Fatal train derailment leaves 18 dead",
            summary = "Rail services suspended.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, transportDisaster.level)

        val routineTraffic = ImpactClassifier.classify(
            title = "Minor traffic delay on highway after fender bender",
            summary = "One lane briefly closed.",
            category = NewsCategory.GENERAL,
            sourceAuthorityWeight = 10,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.LOW, routineTraffic.level)
    }

    @Test
    fun `malayalam severe disaster and mixed headlines reach HIGH while equal validated timestamps sort deterministically`() {
        val mlFlood = ImpactClassifier.classify(
            title = "സംസ്ഥാനത്ത് മഹാപ്രളയം; രക്ഷാപ്രവർത്തനം ഊർജ്ജിതം",
            summary = "ദുരിതാശ്വാസ ക്യാമ്പുകൾ തുറന്നു.",
            category = NewsCategory.MALAYALAM,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, mlFlood.level)

        val mixedFlood = ImpactClassifier.classify(
            title = "സംസ്ഥാനത്ത് Severe flooding; റെഡ് അലർട്ട് പ്രഖ്യാപിച്ചു",
            summary = "ജാഗ്രതാ നിർദേശം.",
            category = NewsCategory.MALAYALAM,
            sourceAuthorityWeight = 11,
            publishedAtMillis = now,
            nowMillis = now
        )
        assertEquals(ImpactLevel.HIGH, mixedFlood.level)

        // Equal validated timestamps (both 0L from implausible future vs zero) sort deterministically by score then id
        val fLow = article("z_future", "Future 70", publishedAtMillis = now + 7_200_000L, score = 70, level = ImpactLevel.HIGH)
        val zHigh = article("a_zero", "Zero 85", publishedAtMillis = 0L, score = 85, level = ImpactLevel.HIGH)
        val res = NewsFeedFilter.compute(
            NewsUiState(allArticles = listOf(fLow, zHigh), sortMode = SortMode.LATEST_FIRST),
            nowMillis = now
        ).filteredArticles
        assertEquals(listOf("a_zero", "z_future"), res.map { it.id })
    }
}
