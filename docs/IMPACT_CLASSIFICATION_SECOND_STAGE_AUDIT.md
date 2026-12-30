# Second-Stage Adversarial Audit — Impact Classification Engine

**Project:** Live Impact News (`com.liveimpact.news`)  
**Date:** 2026-12-30  
**Scope:** Adversarial verification of `ImpactClassifier.kt`, `ArticleDeduplicator.kt`, `NewsFeedFilter` (`NewsViewModel.kt`), and arithmetic in `IMPACT_CLASSIFICATION_UPGRADE_REPORT.md`.

---

## 1. Confirmed Bugs (With File & Line References)

### Fixed & Verified by Passing Regression Tests
1. **Malayalam Sandhi Compound Miss on `വാഹനാപകടം` ([`ImpactClassifier.kt:173`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt#L173)):**
   - **Bug:** `mlRule("അപകടം", "അപകട", 14)` failed to match `"വാഹനാപകടം"` (`ദേശീയപാതയിൽ വാഹനാപകടം`) because Malayalam vowel sandhi (`ന + അ = നാ`) turns `അപകടം` into `പകടം` inside compounds. Our adversarial test caught `expected:<47> but was:<29>`.
   - **Fix & Regression Test:** Updated pattern to `അപകട|പകടം|പകടങ്ങ`; verified by `verify exact scoring arithmetic for upgrade report examples` in [`ImpactClassifierAdversarialTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/ImpactClassifierAdversarialTest.kt#L89-L93).
2. **Bookmark Loss on Losing Duplicate ([`ArticleDeduplicator.kt:41-52`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ArticleDeduplicator.kt#L41-L52)):**
   - **Bug:** When a higher-scored `existing` article beat a bookmarked `candidate` duplicate, `candidate.isBookmarked` was dropped.
   - **Fix & Regression Test:** Merged `existing.isBookmarked || candidate.isBookmarked` onto whichever article wins; verified by `deduplication preserves bookmarks regardless of winner and ignores zero timestamps`.
3. **Non-Deterministic Tie-Breaking & Zero-Timestamp Collision in Deduplication ([`ArticleDeduplicator.kt:32-46`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ArticleDeduplicator.kt#L32-L46)):**
   - **Bug:** Two cross-publisher duplicates with equal `impactScore` and `publishedAtMillis` depended on input list order, and two undated (`0L`) articles satisfied `abs(0L - 0L) <= 6h`.
   - **Fix & Regression Test:** Added `publishedAtMillis > 0L` guard and deterministic `candidate.id < existing.id` tie-breaker; verified in `ImpactClassifierAdversarialTest.kt`.
4. **Movie/Photo Shooting Idiom False Positive ([`ImpactClassifier.kt:61-64, 348-349`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt#L61-L64)):**
   - **Bug:** `"Actor injured during movie shooting"` triggered `shootings?` (`+24`, `isSevereEvent = true`).
   - **Fix & Regression Test:** Added `shootingIdiomRegex` guard in `isRuleMatched`; verified by `movie shooting idiom does not trigger HIGH impact`.

### Open / Unfixed Issues (Documented Only — Not Modified)
5. **Freshness-Severity Coupling in `ImpactClassifier` ([`ImpactClassifier.kt:290-294`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt#L290-L294)):**
   - **Finding:** `ageMinutes <= 30 -> +6` and `ageMinutes <= 120 -> +3` still sit inside `ImpactClassifier.classify`. A `59`-point `POLITICS` crisis (`"Political crisis deepens"`, `auth=12`) classifies as `HIGH` (`66`) when `<= 30m` old, then drops to `MID` (`60`) if reclassified 3 hours later. Verified by `breaking news bonus still couples freshness to classification boundary`.
6. **Malayalam `യുദ്ധം` & `അടിയന്തര` Context Ambiguity ([`ImpactClassifier.kt:163, 166`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt#L163-L166)):**
   - `യുദ്ധ` matches compound/metaphorical terms (`വ്യാപാര യുദ്ധം`, `ശീതയുദ്ധം`), and `അടിയന്തര` (`+24`) matches routine `"അടിയന്തര യോഗം"` (urgent meeting).
7. **Mid-Impact `strike` Lacks Idiom Guard ([`ImpactClassifier.kt:252`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt#L252)):**
   - `midImpactEnglishRules` uses raw `regex.containsMatchIn(text)` without `isRuleMatched`, so `"lightning strike"` or `"bowling strike"` still adds `+15` (`+4` title).

---

## 2. Scoring Arithmetic Verification (`IMPACT_CLASSIFICATION_UPGRADE_REPORT.md`)

Recalculated all 8 before/after examples in `IMPACT_CLASSIFICATION_UPGRADE_REPORT.md` against `ImpactClassifier.kt` and verified them in [`verify exact scoring arithmetic for upgrade report examples`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/ImpactClassifierAdversarialTest.kt#L42-L101):

| Example | Report Claimed | Actual Implementation | Discrepancy Explanation |
|---|---:|---:|---|
| 1. *"App updates default dark theme settings"* (`TECH`, `auth=9`, `10m`) | `27` (LOW) | **`30` (LOW)** | Report omitted `NewsCategory.TECH` (`+3`): `12+9+3+6 = 30`. |
| 2. *"Retailers enter price war after browser crash fix"* (`GENERAL`, `auth=10`, `10m`) | `28` (LOW) | **`28` (LOW)** | Exact match (`12+10+0+6 = 28`). |
| 3. *"Missile strikes and earthquakes hit region"* (`WORLD`, `auth=11`, `15m`) | `90` (HIGH) | **`100` (HIGH)** | Report omitted Mid-impact `strike` (`15+4 = +19`): `23+56+19+5+6 = 109 → 100`. |
| 4. *"Severe flooding hits coastal towns"* (`WORLD`, `auth=12`, `10m`) | `69` (HIGH) | **`69` (HIGH)** | Exact match (`12+12+26+8+5+6 = 69`). |
| 5. *"Missile attack strikes port; economists say no recession expected"* (`WORLD`, `auth=12`, `10m`) | `91` (HIGH) | **`100` (HIGH)** | Report omitted Mid-impact `strike` (`+19`): `24+56+19+5+6 = 110 → 100`. |
| 6. *"വയനാട്ടിൽ ഉരുൾപൊട്ടൽ; ജില്ലയിൽ റെഡ് അലർട്ട് പ്രഖ്യാപിച്ചു"* (`MALAYALAM`, `auth=11`, `10m`) | `85` (HIGH) | **`85` (HIGH)** | Exact match (`12+11+56+0+6 = 85`). |
| 7. *"ദേശീയപാതയിൽ വാഹനാപകടം; ഗതാഗത തടസ്സം"* (`MALAYALAM`, `auth=11`, `20m`) | `47` (MID) | **`47` (MID)** | Exact match after fixing sandhi `പകടം` (`12+11+18+0+6 = 47`). |
| 8. *"പുതിയ സിനിമ വിശേഷങ്ങളും രുചിക്കൂട്ടുകളും"* (`MALAYALAM`, `auth=11`, `60m`) | `5` (LOW) | **`5` (LOW)** | Exact match (`12+11-14-16+3 = -4 → 5`). |

Boundaries `37`/`38` (`LOW`/`MID`) and `64`/`65` (`MID`/`HIGH`) are verified by passing unit tests in `ImpactClassifierTest.kt`.

---

## 3. Freshness, Ranking & Deduplication Trade-Offs

- **Future, zero, and very old timestamps:** `effectiveRankScore` uses `(referenceTimeMillis - publishedAtMillis).coerceAtLeast(0L)` where `referenceTimeMillis = base.maxOfOrNull { it.publishedAtMillis }`, preventing negative-age inflation. Tie-breaking is deterministic (`priority` → `effectiveRankScore` → `publishedAtMillis` → `id`).
- **Deduplication collision risks & trade-offs:**
  - `ArticleDeduplicator` requires `intersection >= 4` AND (`jaccard >= 0.60` OR `overlap >= 0.75`) across different `sourceName`s within 6 hours.
  - Distinct events in the same location (*"Bus accident in Kochi leaves five injured"* vs. *"Bus accident in Kochi leaves two dead"*, or *"Protesters clash with police in Kochi over fuel prices"* vs. *"bus fare"*) have Jaccard `0.50` and Overlap `0.67`, so they are **not** falsely merged.
  - Generic Malayalam rain headlines (*"കേരളത്തിൽ ശക്തമായ മഴ; ജില്ലകളിൽ അലർട്ട്"* vs. *"സ്കൂളുകൾക്ക് അവധി"*) share only 3 tokens and remain separate.
  - **Trade-off:** Requiring `>= 4` shared non-stopword tokens avoids false merges on local news, at the cost of not merging very short 3-word wire headlines (e.g. `"Fed cuts rates"`) or heavily paraphrased cross-publisher headlines.

---

## 4. Test & Build Results

- **`./gradlew testDebugUnitTest`**: **54/54 tests passed, 0 failed** (45 prior tests + 9 new tests in [`ImpactClassifierAdversarialTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/ImpactClassifierAdversarialTest.kt)).
- **`./gradlew lintDebug`**: **Passed** (0 errors).
- **`./gradlew assembleDebug`**: **Passed** (`BUILD SUCCESSFUL in 49s`, APK SHA-256: `7046c34aa4265d6f6cc75cf6282d594ce4eb64d28e932d6646f6e712f95c6dda`).
- Physical-device runtime testing was not performed (no device/emulator attached).

---

## 5. Recommended Fixes Ordered by Severity

1. **Medium — Decouple breaking-news `+6/+3` boost from `ImpactClassifier.classify`:** Move the recency bonus solely into `NewsFeedFilter.effectiveRankScore` so an article's `ImpactLevel` (`HIGH`/`MID`/`LOW`) never changes purely because 31 minutes elapsed before a refresh.
2. **Low — Guard Malayalam compound metaphors (`വ്യാപാര യുദ്ധം`, `അടിയന്തര യോഗം`):** Add negative-context guards similar to `warIdiomRegex` for Malayalam economic/meeting idioms.
3. **Low — Extend `isRuleMatched` idiom filtering to `midImpactEnglishRules`:** Prevent `"lightning strike"` or `"bowling strike"` from matching `strike` (`+15`).
4. **Low — Correct arithmetic typos in `docs/IMPACT_CLASSIFICATION_UPGRADE_REPORT.md`:** Update Examples 1, 3, and 5 to `30`, `100`, and `100` respectively to match the verified implementation.
