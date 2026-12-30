# Impact Classification Final Correction & Validation Report — Live Impact News

**Project:** Live Impact News (`com.liveimpact.news`)  
**Date:** 2026-12-30  
**References:**
- [`IMPACT_CLASSIFICATION_AUDIT.md`](file:///home/antigravity/LiveImpactNews/docs/IMPACT_CLASSIFICATION_AUDIT.md)
- [`IMPACT_CLASSIFICATION_UPGRADE_REPORT.md`](file:///home/antigravity/LiveImpactNews/docs/IMPACT_CLASSIFICATION_UPGRADE_REPORT.md)
- [`IMPACT_CLASSIFICATION_SECOND_STAGE_AUDIT.md`](file:///home/antigravity/LiveImpactNews/docs/IMPACT_CLASSIFICATION_SECOND_STAGE_AUDIT.md)

---

## 1. Executive Summary

This final correction pass resolves the remaining confirmed defects from the second-stage adversarial audit of the Impact Classification Engine in **Live Impact News**:

1. **Decoupled Impact Severity from Freshness:** Removed the `+6` (`<= 30m`) and `+3` (`<= 120m`) breaking-news recency bonuses from [`ImpactClassifier.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt). Identical article content, source authority, and category now produce the exact same `score` and `ImpactLevel` regardless of publication age.
2. **Hardened Freshness Ranking:** Updated [`NewsFeedFilter.effectiveRankScore`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/NewsViewModel.kt#L449-L459) and [`NewsFeedFilter.compute`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/NewsViewModel.kt#L461-L520) to anchor freshness to actual `System.currentTimeMillis()`, clamp negative article ages to `0`, penalize missing/zero timestamps (`publishedAtMillis <= 0L`) by the maximum `24.0` penalty, prevent arithmetic overflow, and preserve deterministic tie-breaking.
3. **Malayalam & English Idiom Guards:** Added targeted idiom exclusions for Malayalam (`വ്യാപാര യുദ്ധം`, `ശീതയുദ്ധം`, `അടിയന്തര യോഗം`) and English (`lightning strike`, `bowling strike`, etc.) while keeping genuine disasters and strikes (`ഉരുൾപൊട്ടൽ`, `റെഡ് അലർട്ട്`, `പ്രളയം`, `ഭൂകമ്പം`, `വാഹനാപകടം`, `labour strike`, `missile strikes`, `military airstrike`) intact.
4. **Documentation & Test Verification:** Reconciled arithmetic in [`IMPACT_CLASSIFICATION_UPGRADE_REPORT.md`](file:///home/antigravity/LiveImpactNews/docs/IMPACT_CLASSIFICATION_UPGRADE_REPORT.md) and verified **55/55** unit tests, `lintDebug`, and `assembleDebug`.

---

## 2. Impact vs. Freshness Decoupling (`ImpactClassifier.kt`)

- **Change:** Removed the `+6` (`ageMinutes <= 30`) and `+3` (`ageMinutes <= 120`) recency bonuses from `ImpactClassifier.classify(...)`.
- **Resulting Formula:**
  $$\text{score} = \text{clamp}_{[5, 100]}\Big(12 + \text{sourceAuthorityWeight} + \min(56,\ \text{highGroupSum}) + \min(24,\ \text{midGroupSum}) + \text{lowSum} + \text{categoryBonus} - \text{speculationPenalty}\Big)$$
  with scoped `deEscalated` capping (`min(score - 25, 60)` when no `isSevereEvent` match is present).
- **Thresholds Preserved:** `HIGH` (`65–100`), `MID` (`38–64`), `LOW` (`5–37`).
- **Regression Verification:**
  - `ImpactClassifierAdversarialTest.impact classification is completely decoupled from publication age` verifies that `"Political crisis deepens"` (`POLITICS`, `auth=12`) scores `60` (`MID`) identically at `5m`, `3h`, and `72h`.
  - `ImpactClassifierTest.boundary between MID and HIGH at 64 and 65` verifies exact `64` (`MID`) vs `65` (`HIGH`) thresholds without recency assistance.

---

## 3. Freshness Ranking & Timestamp Safety (`NewsViewModel.kt`)

- **Changes in `NewsFeedFilter`:**
  - `effectiveRankScore(article: NewsArticle, nowMillis: Long)`:
    - If `article.publishedAtMillis <= 0L`, applies `MAX_FRESHNESS_PENALTY` (`24.0`) so missing/zero timestamps never rank as newly published.
    - Clamps `safeNow = nowMillis.coerceAtLeast(0L)` and `effectivePublished = article.publishedAtMillis.coerceAtMost(safeNow)`, preventing negative ages (future timestamps) and `Long` subtraction overflow.
    - Computes `ageHours = (safeNow - effectivePublished).toDouble() / 3_600_000.0` and `penalty = (ageHours * 0.5).coerceIn(0.0, 24.0)`.
  - `compute(state: NewsUiState, nowMillis: Long = System.currentTimeMillis())`:
    - Uses `safeNow` instead of the maximum `publishedAtMillis` in the feed, preventing a single future-dated RSS item from skewing freshness for all other articles.
    - `GROUPED_BY_IMPACT` and `HIGH_IMPACT_FIRST` sort by `impactLevel.priority` desc → `effectiveRankScore` desc → `publishedAtMillis` desc → `id` asc.
    - `LATEST_FIRST` remains strictly chronological (`publishedAtMillis` desc → `impactScore` desc → `id` asc).
- **Regression Verification:** `ImpactClassifierAdversarialTest.future, zero, and very old timestamps are handled safely without inflating rank score` verifies `now + 1h`, `Long.MAX_VALUE`, `0L`, `now - 365d`, `GROUPED_BY_IMPACT`, `LATEST_FIRST`, and deterministic `id` tie-breaking.

---

## 4. Malayalam Contextual Idiom Guards (`ImpactClassifier.kt`)

- **Added Regex Guards:**
  - `mlWarIdiomRegex`: `(?:വ്യാപാര|ശീത|വില|വാക്)\s*യുദ്ധ` — suppresses `"യുദ്ധം"` false positives on `"വ്യാപാര യുദ്ധം"` (trade war), `"ശീതയുദ്ധം"` (cold war), price/word wars unless a non-idiomatic military war match is also present.
  - `mlEmergencyIdiomRegex`: `അടിയന്തര\s*(?:യോഗ|സമ്മേളന|അറ്റകുറ്റപ്പണി)` — suppresses `"അടിയന്തര"` false positives on `"അടിയന്തര യോഗം"` (routine urgent meeting/conference/maintenance).
- **Preserved Severe Signals:** `"റെഡ് അലർട്ട്"`, `"ഉരുൾപൊട്ടൽ"`, `"പ്രളയം"`, `"ഭൂകമ്പം"`, and compound `"വാഹനാപകടം"` continue to classify as `HIGH` (disasters/red alert) and `MID` (traffic accidents).
- **Regression Verification:** `ImpactClassifierAdversarialTest.malayalam context idioms do not inflate while genuine disasters classify high` and `ImpactClassifierAdversarialTest.mixed Malayalam-English headlines and spelling variants classify appropriately`.

---

## 5. English Mid-Impact Idiom Guards (`ImpactClassifier.kt`)

- **Change:** Extended `isRuleMatched(rule, title, text)` filtering to `midImpactEnglishRules` (previously only `highImpactEnglishRules` passed through `isRuleMatched`).
- **Added Regex Guard:** `strikeIdiomRegex` (`\b(?:lightning|bowling|lucky|clock|gold)\s+strikes?\b`) filters out non-labor/non-military `"strike"` idioms while preserving `"labour strike"`, `"missile strikes"`, and `"military airstrike"`.
- **Regression Verification:** `ImpactClassifierAdversarialTest.movie shooting and strike idioms do not trigger false impact boosts`.

---

## 6. Deduplication Validation (`ArticleDeduplicator.kt`)

- Conservative cross-publisher deduplication in `ArticleDeduplicator` was preserved without weakening thresholds.
- Verified via `ImpactClassifierAdversarialTest` and `ImpactClassifierTest`:
  - Distinct accidents or protests in the same location remain separate (`deduplication separates distinct accidents or protests in same location`).
  - Generic Malayalam rain/alert headlines are not falsely merged (`deduplication does not merge Malayalam headlines sharing only generic words`).
  - Bookmarks, winning `sourceName`, `url`, and metadata are preserved when duplicates merge (`deduplication preserves bookmarks regardless of winner and ignores zero timestamps`).
  - Zero-timestamp items are not merged as same-window events, and ties are deterministic (`deduplication is deterministic regardless of input order on identical scores and timestamps`).

---

## 7. Upgrade Report Arithmetic Reconciliation

- Updated [`IMPACT_CLASSIFICATION_UPGRADE_REPORT.md`](file:///home/antigravity/LiveImpactNews/docs/IMPACT_CLASSIFICATION_UPGRADE_REPORT.md) Section 2.2, Section 2.3, and Section 3 to reflect the final decoupled formula (`24`, `22`, `100`, `63`, `100`, `79`, `41`, `5`), matching `ImpactClassifierAdversarialTest.verify exact scoring arithmetic for upgrade report examples` 1-to-1.

---

## 8. Verification & Automated Test Results

Executed `./gradlew testDebugUnitTest lintDebug assembleDebug --no-daemon --max-workers=2`:

| Check | Outcome | Details |
|---|---|---|
| `./gradlew testDebugUnitTest` | **PASSED (55/55)** | 0 failures, 0 errors, 0 skipped across 8 test suites (`ImpactClassifierTest`: 18, `ImpactClassifierAdversarialTest`: 10, `ArticleExtractorTest`: 7, `RssNewsParserTest`: 7, `KeralaNewsRepositoryTest`: 5, `AdBlockEngineTest`: 3, `ArticleUrlPolicyTest`: 3, `MarketQuoteParserTest`: 2). |
| `./gradlew lintDebug` | **PASSED** | `BUILD SUCCESSFUL` (0 errors). |
| `./gradlew assembleDebug` | **PASSED** | Debug APK built and copied to [`LiveImpactNews-debug.apk`](file:///home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/3ecfc113-6ea9-4758-8648-b824a495253a/LiveImpactNews-debug.apk). |
| Debug APK SHA-256 | Verified | `c168faf9cc0306e877ccb803ccae94bbfe4151af63b30393da386c5565ebf37f` |

---

## 9. Modified Files

| File | Summary of Changes |
|---|---|
| [`ImpactClassifier.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt) | Removed `+6`/`+3` recency bonuses; added `strikeIdiomRegex`, `mlWarIdiomRegex`, `mlEmergencyIdiomRegex`; wired `isRuleMatched` for `midRules`. |
| [`NewsViewModel.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/NewsViewModel.kt) | Updated `NewsFeedFilter.effectiveRankScore` and `NewsFeedFilter.compute` to use `System.currentTimeMillis()`, clamp negative ages, penalize `<= 0L` timestamps, and prevent overflow. |
| [`ImpactClassifierTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/ImpactClassifierTest.kt) | Updated age-independent formula/boundary tests and passed `nowMillis` to `NewsFeedFilter.compute`. |
| [`ImpactClassifierAdversarialTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/ImpactClassifierAdversarialTest.kt) | Updated arithmetic verification, replaced coupling test with decoupling test, and added Malayalam/English idiom, timestamp-safety, and deduplication assertions. |
| [`IMPACT_CLASSIFICATION_UPGRADE_REPORT.md`](file:///home/antigravity/LiveImpactNews/docs/IMPACT_CLASSIFICATION_UPGRADE_REPORT.md) | Reconciled scoring arithmetic and documented freshness decoupling. |
| [`IMPACT_CLASSIFICATION_FINAL_CORRECTION_REPORT.md`](file:///home/antigravity/LiveImpactNews/docs/IMPACT_CLASSIFICATION_FINAL_CORRECTION_REPORT.md) | Created this final correction & validation report. |

---

## 10. Scope Boundaries & Limitations

- **No UI, version, or release changes:** Application UI, feed sources, `versionName`/`versionCode`, and GitHub releases were left untouched.
- **No physical-device or emulator testing:** No Android device or emulator is attached in this build environment, so UI rendering and live-feed runtime behavior on-device were not executed here.
