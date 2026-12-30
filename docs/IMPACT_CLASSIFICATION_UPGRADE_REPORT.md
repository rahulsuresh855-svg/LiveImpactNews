# Impact Classification Engine Upgrade Report — Live Impact News

**Project:** Live Impact News (`com.liveimpact.news`)  
**Date:** 2026-12-30  
**Baseline:** [docs/IMPACT_CLASSIFICATION_AUDIT.md](file:///home/antigravity/LiveImpactNews/docs/IMPACT_CLASSIFICATION_AUDIT.md)

---

## 1. Original Problems Identified

1. **Ambiguous standalone keywords:** `"default"` (`+24`) inflated routine technology/app stories, while `"war"`, `"crash"`, and `"attack"` matched non-crisis idioms (`"price war"`, `"browser crash"`, `"heart attack"`).
2. **No plural/inflection matching:** Exact `\bkeyword\b` patterns missed `attacks`, `earthquakes`, `missiles`, `wars`, `strikes`, `protests`, and `collapses`.
3. **Missing disaster & security terms:** `flooding`, `wildfire`, `cyclone`, `explosion`, `bombing`, `hostage`, `nuclear emergency`, `mass shooting`, `famine`, and `derailment` were absent.
4. **Malayalam blind spot:** All 76 rules were English-only, causing every pure Malayalam headline from `KeralaNewsRepository` to score `21–31` (`LOW`).
5. **Uncapped High-impact stacking & global de-escalation:** Synonymous rules (`interest rate` + `rate cut`, `fed` + `central bank`) stacked uncapped, while `"no recession"` globally capped unrelated military/disaster stories at `60`.
6. **Age demotion & score-blind intra-tier sorting:** Articles `>= 48h` old received `-6` in `ImpactClassifier`, while `NewsFeedFilter.compute` ignored `impactScore` within `HIGH`/`MID`/`LOW`.
7. **Exact-title-only deduplication:** Cross-publisher reports of the same event with slightly different headlines appeared as separate cards.

---

## 2. Changes Implemented

### 2.1 `ImpactClassifier.kt` ([ImpactClassifier.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt))
- **Context-specific & idiom-guarded rules:**
  - Replaced standalone `"default"` with `(?:debt|sovereign|loan|government|payment|credit)\s+defaults?` (`+26`).
  - Added idiom guards (`warIdiomRegex`, `crashIdiomRegex`, `attackIdiomRegex`) to ignore `"price war"`, `"browser crash"`, `"heart attack"`, etc., unless a non-idiomatic match also appears.
- **Plurals & inflections:** Updated rules with non-capturing regexes (`attacks?|attacked|attacking`, `earthquakes?`, `missiles?|airstrikes?`, `wars?`, `strikes?|striking`, `protests?|protesters?|protesting`, `collaps(?:e|ed|es|ing)`, `floods?|flooding|flooded`).
- **Missing severe-event rules:** Added `flooding` (`+26`), `wildfire` (`+26`), `cyclone`/`typhoon` (`+28`), `explosion`/`blast` (`+26`), `bombing` (`+28`), `hostage` (`+26`), `nuclear emergency/crisis/strike/threat/leak/attack` (`+30`), `mass shooting`/`shooting` (`+24`), `famine` (`+28`), `train/plane/air/rail/ferry crash/disaster`/`derailment` (`+28`).
- **Malayalam rule sets (`highImpactMalayalamRules`, `midImpactMalayalamRules`, `lowImpactMalayalamRules`):**
  - Activated when `category == NewsCategory.MALAYALAM` or Malayalam Unicode (`\u0D00–\u0D7F`) is detected.
  - High: `റെഡ് അലർട്ട്` (`+32`), `ഉരുൾപൊട്ടൽ` (`+32`), `ഭൂകമ്പം` (`+30`), `പ്രളയം`/`വെള്ളപ്പൊക്കം` (`+28`), `ചുഴലിക്കാറ്റ്` (`+28`), `സ്ഫോടനം` (`+28`), `മഹാമാരി` (`+28`), `യുദ്ധം` (`+28`), `ദുരന്തം` (`+26`), `നിരോധനാജ്ഞ` (`+26`), `ഓറഞ്ച് അലർട്ട്` (`+24`), `അടിയന്തര` (`+24`), `തീപിടിത്തം` (`+24`), `ഹർത്താൽ`/`ബന്ദ്` (`+24`).
  - Mid: `അപകടം` (`+14` — intentionally Mid so routine traffic accidents do not inflate to High), `സമരം`/`പ്രതിഷേധം` (`+16`), `തിരഞ്ഞെടുപ്പ്` (`+16`), `ബജറ്റ്`/`സ്വർണവില`/`ഓഹരി` (`+16`), `യെല്ലോ അലർട്ട്`/`കനത്ത മഴ` (`+16`), `നിയമസഭ`/`മുഖ്യമന്ത്രി` (`+14`), `അറസ്റ്റ്`/`പോലീസ്` (`+14`), `അവധി`/`പരീക്ഷ` (`+14`).
  - Low: `സിനിമ` (`-14`), `താരം`/`നടി`/`നടൻ` (`-12`), `പാചകം`/`രുചി` (`-16`), `യാത്ര` (`-12`), `രാശിഫലം` (`-20`), `ലൈഫ്സ്റ്റൈൽ` (`-16`).

### 2.2 Scoring Architecture (`ImpactClassifier.kt`)
- **Synonym grouping & High cap:** Rules carry a `group` ID (e.g., `rates`, `central_bank`). Only the highest-scoring match per group counts, and total High-impact keyword bonus is capped at `HIGH_BONUS_CAP = 56` (Mid remains capped at `MID_BONUS_CAP = 24`).
- **Scoped de-escalation & speculation:**
  - `economicDeEscalationRegex` (`no recession`, `fears ease`, `ruled out`) no longer suppresses articles containing an `isSevereEvent` physical/security match (`missile`, `attack`, `earthquake`, etc.).
  - `speculationRegex` (`rumour`, `unconfirmed`, `speculation`, `analysts predict`, `might happen`) applies `-10` when no severe physical event is present.
- **Stable Impact vs. Freshness:** Removed all publication-age modifiers from `ImpactClassifier` (both the `-6` stale penalty and the temporary `+6`/`+3` breaking-news bonuses were removed in the final correction pass). Identical content, authority, and category always yield the exact same `score` and `ImpactLevel`.
- **Thresholds preserved:** `HIGH >= 65`, `MID 38..64`, `LOW 5..37`.

### 2.3 Sorting & Ranking ([NewsViewModel.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/NewsViewModel.kt#L445-L520))
- Added `NewsFeedFilter.effectiveRankScore(article, nowMillis)`:
  $$\text{rankScore} = \text{impactScore} - \min(24.0,\ \text{ageHours} \times 0.5)$$
  anchored to actual `System.currentTimeMillis()`, clamping negative article ages to `0` (so future timestamps receive no artificial boost) and applying the maximum `24.0` penalty to `publishedAtMillis <= 0L`.
- `GROUPED_BY_IMPACT` and `HIGH_IMPACT_FIRST` sort by `impactLevel.priority` desc → `effectiveRankScore` desc → `publishedAtMillis` desc → `id` asc.
- `LATEST_FIRST` sorts strictly chronologically (`publishedAtMillis` desc → `impactScore` desc → `id` asc).

### 2.4 Cross-Publisher Duplicate Event Detection ([ArticleDeduplicator.kt](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ArticleDeduplicator.kt))
- Wired into [`LiveNewsRepository.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/LiveNewsRepository.kt#L137-L140) and [`KeralaNewsRepository.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/KeralaNewsRepository.kt#L72-L75).
- Merges cross-publisher articles published within 6 hours when normalized non-stopword headline tokens (`>= 4` tokens) have Jaccard `>= 0.60` or overlap coefficient `>= 0.75`, keeping the higher-scored/newer item and preserving bookmark state.

---

## 3. Before / After Scoring Examples

The **After** column reflects the final age-independent `ImpactClassifier` formula (`12 + authority + cappedKeywordBonuses + categoryBonus`, with no recency modifier):

| Headline | Before Score & Level | After Score & Level | Reason for Change |
|---|---:|---:|---|
| *"App updates default dark theme settings"* (`TECH`, `auth=9`, `10m`) | `64` (**MID**) | `24` (**LOW**) | Standalone `"default"` removed; requires debt/sovereign context. |
| *"Retailers enter price war after browser crash fix"* (`GENERAL`, `auth=10`, `10m`) | `94` (**HIGH**) | `22` (**LOW**) | Idiom guards neutralize `"price war"` and `"browser crash"`. |
| *"Missile strikes and earthquakes hit region"* (`WORLD`, `auth=11`, `15m`) | `34` (**LOW**) | `100` (**HIGH**) | Plurals `strikes`, `earthquakes`, and `missile` now match (`103` clamped to `100`). |
| *"Severe flooding hits coastal towns"* (`WORLD`, `auth=12`, `10m`) | `37` (**LOW**) | `63` (**MID**) | Added `flood(s|ing|ed)` rule (`+26` + `+8` title); age-independent `MID` without secondary crisis terms. |
| *"Missile attack strikes port; economists say no recession expected"* (`WORLD`, `auth=12`, `10m`) | `60` (**MID**) | `100` (**HIGH**) | Economic de-escalation no longer suppresses `isSevereEvent` (`104` clamped to `100`). |
| *"വയനാട്ടിൽ ഉരുൾപൊട്ടൽ; ജില്ലയിൽ റെഡ് അലർട്ട് പ്രഖ്യാപിച്ചു"* (`MALAYALAM`, `auth=11`, `10m`) | `31` (**LOW**) | `79` (**HIGH**) | Malayalam disaster (`ഉരുൾപൊട്ടൽ`, `റെഡ് അലർട്ട്`) rules added (capped at `+56`). |
| *"ദേശീയപാതയിൽ വാഹനാപകടം; ഗതാഗത തടസ്സം"* (`MALAYALAM`, `auth=11`, `20m`) | `29` (**LOW**) | `41` (**MID**) | `അപകടം` classified as `MID` (`+14` + `+4` title), not `HIGH`. |
| *"പുതിയ സിനിമ വിശേഷങ്ങളും രുചിക്കൂട്ടുകളും"* (`MALAYALAM`, `auth=11`, `60m`) | `27` (**LOW**) | `5` (**LOW**) | Malayalam entertainment/recipe negative weights applied (`-7` clamped to `5`). |

---

## 4. Verification & Test Results

- Initial upgrade verification passed 45/45 unit tests (`./gradlew testDebugUnitTest`), `lintDebug`, and `assembleDebug`.
- Final correction pass verification (including decoupled scoring, Malayalam/English idiom guards, freshness ranking, and adversarial deduplication tests) is documented in [`IMPACT_CLASSIFICATION_FINAL_CORRECTION_REPORT.md`](file:///home/antigravity/LiveImpactNews/docs/IMPACT_CLASSIFICATION_FINAL_CORRECTION_REPORT.md).

---

## 5. Performance Observations & Remaining Limitations

- **Performance:** All `ImpactClassifier` regexes are compiled once at object initialization; parsing/classification executes on `Dispatchers.IO` and results remain cached in `SharedPreferences`. `NewsFeedFilter.compute` runs deterministically in `<1 ms` on ~330 cached articles.
- **Unchanged / Remaining Limitations:**
  - Cached RSS items are still re-parsed on network refresh when XML is fetched (preserving headline/summary updates).
  - Malayalam `ArticleDeduplicator` tokenization splits on whitespace and strips punctuation; heavily inflected Malayalam compound headlines across different publishers may not always meet the 4-token overlap threshold.
  - Physical-device runtime verification was not executed in this environment (no device/emulator attached).

---

## 6. Modified & Added Source Files

| File | Change |
|---|---|
| [`ImpactClassifier.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt) | Upgraded English/Malayalam rules, idiom guards, synonym caps, speculation/de-escalation scoping, stable impact scoring. |
| [`ArticleDeduplicator.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ArticleDeduplicator.kt) | Added cross-publisher duplicate event detection. |
| [`LiveNewsRepository.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/LiveNewsRepository.kt) | Wired `ArticleDeduplicator.deduplicate`. |
| [`KeralaNewsRepository.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/KeralaNewsRepository.kt) | Wired `ArticleDeduplicator.deduplicate`. |
| [`NewsViewModel.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/NewsViewModel.kt) | Added `effectiveRankScore` and deterministic impact+freshness sorting. |
| [`ImpactClassifierTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/ImpactClassifierTest.kt) | Added 16 new regression and integration unit tests. |
| [`IMPACT_CLASSIFICATION_UPGRADE_REPORT.md`](file:///home/antigravity/LiveImpactNews/docs/IMPACT_CLASSIFICATION_UPGRADE_REPORT.md) | Upgrade report. |
