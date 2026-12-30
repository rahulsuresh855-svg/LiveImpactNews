# Audit Report: News Impact Classification & Sorting System

**Project:** Live Impact News  
**Package:** `com.liveimpact.news`  
**Audit Date:** 2026-12-30  
**Scope:** Static source-code and unit-test audit of impact scoring, HIGH/MID/LOW classification, sorting, caching, and performance. No source code, tests, or build files were modified.

---

## 1. Executive Summary

Live Impact News classifies articles at RSS/Atom parse time using a deterministic, rule-based heuristic in [`ImpactClassifier`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt#L11-L242), combining a base score (`12 + sourceAuthorityWeight`), English word-boundary keyword weights (34 High, 27 Mid capped at `+24`, 15 Low negative), a category bonus (`0` to `+6`), a recency adjustment (`-6` to `+8`), and a de-escalation damper (`min(score - 25, 60)`), clamped to `[5, 100]`.

**Key verified findings:**
1. **Intra-tier sorting ignores `impactScore`:** Within `HIGH`, `MID`, and `LOW`, [`NewsFeedFilter.compute`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/NewsViewModel.kt#L446-L498) sorts strictly by `impactLevel.priority` descending, then `publishedAtMillis` descending—meaning a newer `65`-score `HIGH` article always appears above an older `100`-score `HIGH` article.
2. **Plural and morphological blindness:** Word-boundary regexes (`\bkeyword\b`) miss common plurals and inflections such as `attacks`, `earthquakes`, `missiles`, `wars`, and `strikes`.
3. **Malayalam / non-English blind spot:** All 76 classification rules and 3 category-inference regexes are ASCII English only. Pure Malayalam headlines from `KeralaNewsRepository` receive zero keyword bonuses and always classify as `LOW` (`21–31`).
4. **Unbounded High-impact stacking & global de-escalation cap:** Distinct High-impact rules stack without cap (e.g., `interest rate` `+28` + `rate cut` `+28` = `+56` + title bonus `+16`), while any match in `deEscalationRegex` caps the entire article at `60` even if unrelated High-impact events appear in the same summary.
5. **Cached classification, main-thread sorting:** Classifications are persisted in `SharedPreferences` and not recomputed on cache load, though every network refresh re-parses and re-classifies up to 100 items per feed on `Dispatchers.IO`.

---

## 2. Actual Classification Algorithm

### 2.1 Execution Pipeline
1. **Feed fetch (`Dispatchers.IO`)**: [`LiveNewsRepository.fetchSingleFeed`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/LiveNewsRepository.kt#L166-L206) and [`KeralaNewsRepository.fetchSingleFeed`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/KeralaNewsRepository.kt#L106-L157) pass downloaded UTF-8 XML to [`RssNewsParser.parse`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/RssNewsParser.kt#L32-L77).
2. **Category inference**: [`RssNewsParser.parseElement`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/RssNewsParser.kt#L105-L117) calls [`ImpactClassifier.inferCategory`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt#L233-L241), counting regex matches in `"$title $summary"` across `MARKETS`, `TECH`, and `POLITICS`, falling back to `feed.defaultCategory`. *(Note: `KeralaNewsRepository` subsequently overrides `category = NewsCategory.MALAYALAM` and sets `keralaCategory` via [`KeralaCategoryClassifier`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/KeralaNewsModels.kt#L17-L78).)*
3. **Impact scoring**: `RssNewsParser.parseElement` calls [`ImpactClassifier.classify`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt#L139-L231).

### 2.2 Scoring Formula
For `text = "$title $summary"` (`ImpactClassifier.kt:147`):

1. **Base Score (`ImpactClassifier.kt:148`)**:
   $$\text{score} = 12 + \text{sourceAuthorityWeight}$$
   Configured authority weights (`LiveNewsRepository.kt:47-90`, `KeralaNewsRepository.kt:161-197`, `NewsViewModel.kt:275`):
   - `12`: BBC World, BBC Business, CNBC Markets
   - `11`: NPR News, Mathrubhumi, Asianet News
   - `10`: Al Jazeera, News18 Malayalam, Reporter Live
   - `9`: Tech & HN, Janmabhumi, Custom RSS feeds

2. **Keyword Matching & Word Boundaries (`ImpactClassifier.kt:19-28`)**:
   - Every keyword is compiled as `Regex("\\b${Regex.escape(trimmed)}\\b", RegexOption.IGNORE_CASE)`.
   - Case-insensitive (`IGNORE_CASE`).
   - Duplicate occurrences of the **same** keyword within an article are **ignored** because each rule uses a boolean `containsMatchIn(text)`.
   - Multiple **distinct** keywords in the same tier **do** stack.

3. **Tier Contributions (`ImpactClassifier.kt:154-177`)**:
   - **High-Impact Rules** (34 keywords, weights `18` to `32`, `ImpactClassifier.kt:30-67`):
     - If matched in `text`: `+= weight + (8 if matched in title else 0)`.
     - **No cap** on total High-impact bonus.
   - **Mid-Impact Rules** (27 keywords, weights `12` to `18`, `ImpactClassifier.kt:69-99`):
     - If matched in `text`: `midBonus += weight + (4 if matched in title else 0)`.
     - **Capped** at `min(24, midBonus)` (`ImpactClassifier.kt:170`).
   - **Low-Impact Rules** (15 negative keywords, weights `-12` to `-22`, `ImpactClassifier.kt:101-119`):
     - If matched in `text`: `+= weight` (no title bonus, uncapped across distinct rules).

4. **Category Bonus (`ImpactClassifier.kt:181-187`)**:
   - `MARKETS`: `+6`
   - `WORLD`: `+5`
   - `POLITICS`: `+4`
   - `TECH`: `+3`
   - `ALL`, `GENERAL`, `MALAYALAM`: `+0`

5. **Recency Adjustment (`ImpactClassifier.kt:189-195`)**:
   - `ageMinutes = ((nowMillis - publishedAtMillis).coerceAtLeast(0L)) / 60_000L`
   - `ageMinutes <= 30`: `+8`
   - `31 <= ageMinutes <= 120`: `+4`
   - `121 <= ageMinutes <= 2879`: `0`
   - `ageMinutes >= 2880` (48 hours): `-6`

6. **De-escalation Dampening (`ImpactClassifier.kt:121-124, 179, 197-199`)**:
   - `deEscalationRegex` matches `\b(no recession|fears ease|avoids? shutdown|false alarm|unlikely to|ruled out|eases? fears)\b` (case-insensitive).
   - If matched: `score = min(score - 25, 60)`.

7. **Clamping (`ImpactClassifier.kt:201, 228`)**:
   - `clampedScore = score.coerceIn(5, 100)` (minimum `5`, maximum `100`).

8. **Default Score When No Keywords Match**:
   - For a fresh (`<= 30m`) BBC World (`authority=12`, `WORLD=+5`) article with no matching keywords: `12 + 12 + 5 + 8 = 37` (**LOW**, 1 point below `MID`).
   - For a fresh (`<= 30m`) BBC Business / CNBC Markets (`authority=12`, `MARKETS=+6`) article with no matching keywords: `12 + 12 + 6 + 8 = 38` (**MID**).
   - For an older (`31–120m`) or lower-authority (`<= 11`) article with no keywords: `21–37` (**LOW**).

---

## 3. Exact Scoring Thresholds

From `ImpactClassifier.kt:201-207`:

| Impact Level | Minimum Score | Maximum Score | Classification Rules |
|---|---:|---:|---|
| **HIGH** | **65** | **100** | `clampedScore >= 65` (`ImpactClassifier.kt:204`). Priority = `3` (`NewsModels.kt:4`). |
| **MID** | **38** | **64** | `clampedScore in 38..64` (`clampedScore >= 38` after `< 65`, `ImpactClassifier.kt:205`). Priority = `2` (`NewsModels.kt:5`). |
| **LOW** | **5** | **37** | `clampedScore < 38`, floored at `5` via `coerceIn(5, 100)` (`ImpactClassifier.kt:201, 206`). Priority = `1` (`NewsModels.kt:6`). |

---

## 4. Sorting Algorithm & Execution Order

### 4.1 Repository-Level Merge & Deduplication
In [`LiveNewsRepository.fetchLiveNewsInternal`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/LiveNewsRepository.kt#L137-L141) and [`KeralaNewsRepository.fetchKeralaNewsInternal`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/KeralaNewsRepository.kt#L72-L86):
1. Combine `freshArticles + preservedFromFailed` (cached articles from temporarily failed feeds or bookmarked items).
2. Deduplicate by `id` (`SHA-256` prefix of normalized URL).
3. Deduplicate by `title.lowercase().trim()`.
4. Sort by `publishedAtMillis` descending.

### 4.2 ViewModel Filtering & Sorting Order
Executed in [`NewsFeedFilter.compute`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/NewsViewModel.kt#L446-L498):
1. **Pool selection**:
   - `selectedCategory == MALAYALAM` → `state.keralaArticles`.
   - `selectedCategory == ALL` with non-blank `searchQuery` or `bookmarksOnly` → `(state.allArticles + state.keralaArticles).distinctBy { it.id }`.
   - Otherwise → `state.allArticles`.
2. **Predicate filtering**: Applies `selectedImpact`, `selectedCategory`, `bookmarksOnly`, and `searchQuery` (`title`, `summary`, or `sourceName` case-insensitive substring).
3. **Sorting (`NewsViewModel.kt:475-483`)**:
   - If `selectedCategory == MALAYALAM` **or** `sortMode == SortMode.LATEST_FIRST`:
     `sortedByDescending { it.publishedAtMillis }`
   - Otherwise (`SortMode.GROUPED_BY_IMPACT` [default] or `SortMode.HIGH_IMPACT_FIRST`):
     `sortedWith(compareByDescending<NewsArticle> { it.impactLevel.priority }.thenByDescending { it.publishedAtMillis })`
4. **Grouping & UI Rendering (`NewsViewModel.kt:485`, `LiveNewsScreen.kt:553-600`)**:
   - `groupedArticles = sorted.groupBy { it.impactLevel }`.
   - In `GROUPED_BY_IMPACT` with `selectedImpact == null` (and not `MALAYALAM`), `LiveNewsScreen` renders three sections in fixed order: `HIGH`, `MID`, `LOW`.

### 4.3 Direct Answers to Sorting Questions
- **Are articles sorted by `impactScore`?** **No.** `impactScore` is used only to assign `impactLevel` (`HIGH`/`MID`/`LOW`) and is displayed in the badge; it is never referenced in any `Comparator`.
- **Are newer articles prioritized?** **Yes.** Within each `ImpactLevel` (and globally in `LATEST_FIRST` and `MALAYALAM`), items are ordered strictly by `publishedAtMillis` descending.
- **Does a higher `impactScore` always appear first?** **No.** A `HIGH` article with score `65` published 5 minutes ago appears above a `HIGH` article with score `100` published 10 minutes ago.
- **Does publication time override `impactScore`?** **Yes, within the same `ImpactLevel`.** Across different levels in `GROUPED_BY_IMPACT` / `HIGH_IMPACT_FIRST`, `impactLevel.priority` overrides publication time.
- **How are identical scores sorted?** By `publishedAtMillis` descending; if timestamps are also equal, Kotlin's `sortedWith` (TimSort) preserves repository merge order.
- **How are missing or invalid timestamps handled?** [`RssNewsParser.parse`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/RssNewsParser.kt#L54,L239-L284) assigns `undatedFallback = (nowMillis - 12 * 3_600_000L).coerceAtLeast(0L)` (12 hours prior to fetch). This yields `0` recency bonus and places undated items behind items newer than 12 hours.
- **Are old articles ever promoted over newer articles?** **Yes.** In `GROUPED_BY_IMPACT` and `HIGH_IMPACT_FIRST`, a 3-day-old `HIGH` article (even after the `-6` age penalty) ranks above a 1-minute-old `MID` or `LOW` article.
- **Does sorting differ between `All`, `High`, `Mid`, and `Low` impact filters?** Only by filtering: when `High`, `Mid`, or `Low` is selected, all remaining items share the same `impactLevel.priority`, so the sort reduces to `publishedAtMillis` descending.

---

## 5. Classification Examples

All 20 examples below are traced directly through `ImpactClassifier.classify` using `authorityWeight = 12` (BBC/CNBC baseline) and `ageMinutes = 10` (`+8` recency) unless stated otherwise. **Examples 1–5** correspond to existing unit tests in `ImpactClassifierTest.kt`; **Examples 6–20** are traced hypotheticals.

| # | Status | Example Headline (+ Summary Context) | Matched Keywords & Modifiers | Score | Final Category | Explanation |
|---|---|---|---|---:|---|---|
| 1 | **Existing Test** (`ImpactClassifierTest:13`) | *"Breaking: Federal Reserve announces emergency interest rate cut amid market crash fears"* + *"Central bank policymakers acted urgently as inflation and recession risks surge."* | Base `24` + `breaking` (`38`), `emergency` (`36`), `interest rate` (`36`), `rate cut` (`36`), `federal reserve` (`34`), `crash` (`36`), `central bank` (`26`), `inflation` (`24`), `recession` (`30`), `surge` (`18`) + `MARKETS` (`6`) + `<=30m` (`8`) → clamped | **100** | **HIGH** | Uncapped High-impact stacking saturates at `100`. |
| 2 | **Existing Test** (`ImpactClassifierTest:30`) | *"Tech giant reports quarterly earnings and new AI chip launch"* + *"Company leadership outlined its regulation and trade deal outlook."* (`auth=10`, `90m`) | Base `22` + Mid (`earnings` `20`, `ai` `18`, `launch` `16`, `regulation` `15`, `trade deal` `17` → capped `24`) + `TECH` (`3`) + `<=120m` (`4`) | **53** | **MID** | Mid-impact cap (`24`) prevents inflation to `HIGH`. |
| 3 | **Existing Test** (`ImpactClassifierTest:46`) | *"Weekend travel guide: best coffee recipes and podcast picks"* + *"A relaxing lifestyle opinion piece..."* (`auth=8`, `360m`) | Base `20` + Low (`weekend` `-12`, `travel` `-14`, `guide` `-12`, `podcast` `-18`, `lifestyle` `-16`, `opinion` `-16`) → `-68` → clamped | **5** | **LOW** | Negative Low-impact weights floor at `5`. |
| 4 | **Existing Test** (`ImpactClassifierTest:62`) | *"Software award winners announced as couple said orbit looks forward"* + *"Olive oil and stuffed peppers featured in default recipe guide."* (`auth=10`) | Base `22` + High (`default` `+24`) + Mid (`oil` `+15`) + Low (`recipe` `-20`, `guide` `-12`) + `GENERAL` (`0`) + `<=30m` (`8`) | **37** | **LOW** | `\b` blocks `award`/`said`/`orbit`; `recipe`+`guide` offset `default`+`oil`. |
| 5 | **Existing Test** (`ImpactClassifierTest:77`) | *"No recession expected as inflation fears ease, economists say"* + *"Analysts noted recession risks have been ruled out for now."* (`auth=10`, `60m`) | Base `22` + High (`recession` `38`, `inflation` `32`) + `MARKETS` (`6`) + `<=120m` (`4`) = `102` → de-escalated `min(102-25, 60)` | **60** | **MID** | `no recession` / `fears ease` / `ruled out` hard-cap score at `60`. |
| 6 | **Hypothetical** | *"Missile strike hits port city as war escalates"* (`WORLD`) | Base `24` + `war` (`38`), `missile` (`36`) + Mid (`strike` `19`) + `WORLD` (`5`) + `<=30m` (`8`) → `130` → clamped | **100** | **HIGH** | Military conflict triggers multiple High rules + title bonuses. |
| 7 | **Hypothetical** | *"Armed attackers target downtown station in overnight incident"* (`WORLD`) | Base `24` + `WORLD` (`5`) + `<=30m` (`8`) *(no match: `attackers` ≠ `attack`)* | **37** | **LOW** | **False negative:** `\battack\b` misses `attackers` / `attacks`. |
| 8 | **Hypothetical** | *"Tsunami warning issued after 7.8 earthquake off coast"* (`WORLD`) | Base `24` + `tsunami` (`40`), `earthquake` (`38`) + `WORLD` (`5`) + `<=30m` (`8`) → `115` → clamped | **100** | **HIGH** | Natural disaster keywords carry highest base weights (`30–32`). |
| 9 | **Hypothetical** | *"Severe flooding submerges 200 homes after monsoon cloudburst"* (`WORLD`) | Base `24` + `WORLD` (`5`) + `<=30m` (`8`) *(no `flood`/`flooding` rule)* | **37** | **LOW** | **False negative:** `flood` / `flooding` are absent from `highImpactRules`. |
| 10 | **Hypothetical** | *"Parliament debates new climate policy ahead of election"* (`POLITICS`) | Base `24` + Mid (`parliament` `19`, `climate` `18`, `policy` `19`, `election` `22` → capped `24`) + `POLITICS` (`4`) + `<=30m` (`8`) | **60** | **MID** | Standard political coverage caps Mid bonus at `24`. |
| 11 | **Hypothetical** | *"Inflation jumps as central bank warns of recession crisis"* (`MARKETS`) | Base `24` + `inflation` (`32`), `central bank` (`34`), `recession` (`38`), `crisis` (`34`) + `MARKETS` (`6`) + `<=30m` (`8`) → clamped | **100** | **HIGH** | Economic crisis terms combine above `65`. |
| 12 | **Hypothetical** | *"Tech stocks rally 1.2% on steady quarterly earnings"* (`MARKETS`) | Base `24` + Mid (`earnings` `20`) + `MARKETS` (`6`) + `<=30m` (`8`) | **58** | **MID** | Routine market movement lands cleanly in `MID`. |
| 13 | **Hypothetical** | *"Major retailer files for bankruptcy protection amid debt default"* (`MARKETS`) | Base `24` + `bankruptcy` (`34`), `default` (`32`) + `MARKETS` (`6`) + `<=30m` (`8`) → `104` → clamped | **100** | **HIGH** | Corporate bankruptcy + default hits maximum score. |
| 14 | **Hypothetical** | *"India defeats Sri Lanka by 17 runs in third T20"* (`GENERAL`, `auth=10`) | Base `22` + `GENERAL` (`0`) + `<=30m` (`8`) | **30** | **LOW** | Sports match without High/Mid keywords stays `LOW`. |
| 15 | **Hypothetical** | *"Open-source app updates default dark theme settings"* (`TECH`, `auth=9`) | Base `21` + High (`default` `32`) + `TECH` (`3`) + `<=30m` (`8`) | **64** | **MID** | **False positive:** `default` (`+24` + `+8` title) pushes routine UI news to `64` (1 pt from `HIGH`). |
| 16 | **Hypothetical** | *"Police arrest suspect in city bank robbery"* (`GENERAL`, `auth=10`) | Base `22` + `GENERAL` (`0`) + `<=30m` (`8`) | **30** | **LOW** | Local crime without `emergency`/`attack`/`crisis` scores `LOW`. |
| 17 | **Hypothetical** | *"WHO warns of viral outbreak as health emergency declared"* (`WORLD`) | Base `24` + `outbreak` (`32`), `emergency` (`36`) + `WORLD` (`5`) + `<=30m` (`8`) → `105` → clamped | **100** | **HIGH** | Health emergency triggers `outbreak` + `emergency`. |
| 18 | **Hypothetical** | *"Leaders sign historic peace treaty at Geneva summit"* (`WORLD`) | Base `24` + Mid (`treaty` `20`, `summit` `19` → capped `24`) + `WORLD` (`5`) + `<=30m` (`8`) | **61** | **MID** | Diplomatic treaty + summit without `war`/`ceasefire` lands in `MID`. |
| 19 | **Hypothetical** | *"Ceasefire agreement collapses as missile strikes resume"* (`WORLD`) | Base `24` + `ceasefire` (`36`), `missile` (`36`) + `WORLD` (`5`) + `<=30m` (`8`) → `109` → clamped | **100** | **HIGH** | Note: `collapses` does not match `\bcollapse\b`, `strikes` does not match `\bstrike\b`, but `ceasefire`+`missile` still reach `100`. |
| 20 | **Hypothetical** | *"കേരളത്തിൽ അതിശക്തമായ മഴ; റെഡ് അലർട്ട്"* (`MALAYALAM`, `auth=11`) | Base `23` + `MALAYALAM` (`0`) + `<=30m` (`8`) | **31** | **LOW** | **False negative:** Pure Malayalam red-alert weather news matches zero English rules. |

---

## 6. False Positives & False Negatives (Code-Verified)

1. **Routine articles inflated by ambiguous keywords (`default`, `surge`, `plunge`, `war`, `crash`)**:
   - `"default"` (`+24`, `ImpactClassifier.kt:56`) matches software/configuration defaults (`"default browser"`, `"default settings"`), pushing a `TECH` article (`auth=9`) to `64` (`MID`) or `MARKETS` (`auth=12`) to `67` (`HIGH`).
   - `"surge"` (`+18`, line 62) and `"war"` (`+30`, line 34) match sports/weather/marketing idioms (`"price war"`, `"ticket surge"`, `"heatwave surge"`).
2. **Serious events classified as `LOW` due to plural/tense mismatch**:
   - `\battack\b` (`ImpactClassifier.kt:37`) misses `attacks`, `attacked`, `attacker`.
   - `\bearthquake\b` (line 49) misses `earthquakes`; `\bmissile\b` (line 36) misses `missiles`; `\bcollapse\b` (line 39) misses `collapsed`, `collapses`; `\bprotest\b` (line 93) misses `protests`, `protesters`; `\bstrike\b` (line 94) misses `strikes`.
3. **Missing high-severity terms**:
   - `flood` / `flooding`, `wildfire`, `cyclone`, `explosion`, `bombing`, `hostage`, `nuclear`, `shooting`, `famine`, `derailment` do not appear in `highImpactRules`.
4. **All Malayalam news classified as `LOW`**:
   - Verified in `ImpactClassifier.kt:30-137`: 0 Malayalam keywords exist. Every pure Malayalam article from `KeralaNewsRepository` scores `21–31` (`LOW`).
5. **Negation & contextual ambiguity**:
   - Only 7 fixed phrases in `deEscalationRegex` (`ImpactClassifier.kt:122`) dampen scores. Phrases like `"war averted"`, `"no emergency"`, `"attack denied"`, or `"bankruptcy rumors false"` are not dampened.
   - Conversely, `deEscalationRegex` applies a **global** `min(score - 25, 60)` cap (`ImpactClassifier.kt:198`), so an article mentioning `"no recession"` alongside a real `"missile"` `"attack"` is forced down to `<= 60` (`MID`).
6. **Repeated keywords**:
   - Repeating the *same* keyword in an article does **not** inflate the score (`containsMatchIn` is boolean per rule, `ImpactClassifier.kt:155,164,173`). However, headlines using multiple *synonymous* High-impact keywords (`interest rate` + `rate cut`, or `war` + `attack` + `crisis`) stack uncapped.
7. **Old articles & cross-publisher duplicates**:
   - Old `HIGH` articles (`>= 48h` old, only `-6` penalty) stay `HIGH` and outrank brand-new `MID`/`LOW` articles in `GROUPED_BY_IMPACT`.
   - Cross-publisher deduplication (`LiveNewsRepository.kt:139`) only matches exact `title.lowercase().trim()`, so the same event reported with slightly different headlines by BBC, NPR, and Al Jazeera appears multiple times.

---

## 7. Existing Unit Test Audit

Inspected [`ImpactClassifierTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/ImpactClassifierTest.kt) (5 tests), [`RssNewsParserTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/RssNewsParserTest.kt) (lines 21–51), and [`KeralaNewsRepositoryTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/KeralaNewsRepositoryTest.kt#L212-L302):

- **Total dedicated classification tests in `ImpactClassifierTest.kt`:** **5**
  1. `breaking central bank rate cut is classified as HIGH impact` (verifies `HIGH`, `score >= 65`, reason contains `"High-impact"`).
  2. `policy or earnings update is classified as MID impact` (verifies `MID`, `score in 38..64`).
  3. `lifestyle or weekend review is classified as LOW impact` (verifies `LOW`, `score < 38`).
  4. `substring false positives like award software orbit and said do not inflate to HIGH` (verifies `\b` prevents `award`/`said`/`orbit` from reaching `HIGH`; note `"default"` in summary still matched `+24`!).
  5. `de-escalating headline dampens high impact score` (verifies `level != HIGH` and reason contains `"De-escalating"`).
- **Missing test scenarios**:
  - Exact boundary-value tests at `37` vs `38` (`LOW`/`MID`) and `64` vs `65` (`MID`/`HIGH`), and clamping bounds `5` and `100`.
  - Independent assertions on exact numeric `score` calculations (all existing tests only assert ranges `>= 65`, `in 38..64`, `< 38`).
  - Recency bonus/penalty tiers (`<=30m`, `<=120m`, `>=2880m`).
  - Mid-impact cap (`min(24, midBonus)`).
  - Duplicate keyword non-stacking vs. synonymous High-impact stacking.
  - `inferCategory` tie-breaking and fallback behavior.
  - Sorting verification for `SortMode.GROUPED_BY_IMPACT`, `HIGH_IMPACT_FIRST`, `LATEST_FIRST`, and intra-tier timestamp ordering.

---

## 8. Architecture & Performance Analysis

- **Classification frequency & caching**:
  - `ImpactClassifier.classify` runs **once per parsed RSS/Atom item** on `Dispatchers.IO` inside `RssNewsParser.parseElement`.
  - Results (`impactLevel`, `impactScore`, `impactReason`) are serialized to JSON in `SharedPreferences` (`NewsStorage.saveArticles` / `saveKeralaArticles`, up to 180 international + 150 Kerala articles). Loading from cache (`loadCachedArticles` / `loadCachedKeralaArticles`) does **not** reclassify.
  - **Overhead on refresh**: Every network refresh (`30s` / `60s` / `5m` / manual) re-downloads and re-parses up to 100 items per feed (`600` international + `500` Kerala items max), running all 76 compiled `Regex` rules + 3 `inferCategory` `findAll` scans on every item—even items already cached with identical URLs.
- **Sorting & main-thread work**:
  - [`NewsFeedFilter.compute`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/NewsViewModel.kt#L446-L498) runs synchronously inside `_uiState.update { ... }` on the **main thread** (`viewModelScope`). For `<= 330` cached items, filtering and TimSort take well under 1 ms, though `updateSearchQuery` runs un-debounced on every keystroke.
- **Recomposition**:
  - `NewsUiState` emits a new immutable `filteredArticles` / `groupedArticles` only on user action or fetch completion; 1-second countdown ticks are isolated in `_countdownSeconds` (`NewsViewModel.kt:94`), preventing list recomposition.

---

## 9. Identified Weaknesses Summary

1. `impactScore` is ignored when sorting within `HIGH`, `MID`, and `LOW` (`NewsViewModel.kt:479-482`).
2. `highImpactRules` lacks plurals/inflections (`attacks`, `earthquakes`, `missiles`, `wars`) and major disaster terms (`flood`, `wildfire`, `cyclone`, `explosion`).
3. Ambiguous High-impact word `"default"` (`+24`) inflates routine tech/app articles.
4. Zero Malayalam/non-English impact rules (`KeralaNewsRepository` stories all classify `LOW`).
5. Uncapped High-impact rule stacking vs. overly broad global `deEscalationRegex` cap (`60`).
6. No fuzzy/URL-canonical cross-publisher event deduplication.
7. Refresh re-classifies already-cached articles on every poll instead of skipping unchanged URLs.

---

## 10. Prioritized Recommendations (Not Implemented)

- **P0 (Critical Correctness):**
  - Fix intra-tier sorting or clarify contract: if higher impact scores should rank higher within a tier, sort by `impactLevel.priority` desc, then `impactScore` desc (or time-decayed score), then `publishedAtMillis` desc—or document clearly that `HIGH`/`MID`/`LOW` are strictly chronological buckets.
  - Replace `"default"` (`+24`) with context-specific phrases like `"debt default"`, `"sovereign default"`, `"loan default"` to eliminate routine tech false positives.
- **P1 (Important Classification Improvements):**
  - Support plurals/inflections in `highImpactRules` and `midImpactRules` (e.g., `attacks?`, `earthquakes?`, `missiles?`, `wars?`, `strikes?`, `protests?`) and add missing disaster/security terms (`flood(ing)?`, `wildfire`, `cyclone`, `explosion`, `bombing`).
  - Cap total High-impact keyword contribution (similar to `min(24, midBonus)`) and scope `deEscalationRegex` to economic/recession terms rather than globally capping unrelated military/disaster stories at `60`.
  - Add basic Malayalam high/mid-impact keywords (or `KeralaCategoryClassifier`-derived impact boosts for `WEATHER` red/orange alerts and `CRIME`/`POLITICS` breaking events) if impact badges are desired on Malayalam news.
- **P2 (Ranking & Relevance Improvements):**
  - Apply stronger age decay so stale `HIGH` stories (>24–48h) do not stay pinned above breaking `MID` stories indefinitely.
  - Skip re-parsing/re-classifying RSS items whose `id` is already present in `previousCached` with unchanged title/summary, and debounce `searchQuery` filtering (`150ms`) or move `NewsFeedFilter.compute` to `Dispatchers.Default` if feed sizes grow.
- **P3 (Optional Advanced Improvements):**
  - Add cross-publisher story clustering (token Jaccard / normalized headline similarity) so duplicate reports of the same breaking event collapse or group together.
  - Expand `ImpactClassifierTest.kt` with exact score assertions, boundary tests (`37`/`38`, `64`/`65`), recency tiers, and `NewsFeedFilter` sorting tests.

---

## 11. Source File References

| Component | File & Line Numbers |
|---|---|
| Impact scoring & category inference | [`ImpactClassifier.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt#L11-L242) |
| Impact levels & article model | [`NewsModels.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/NewsModels.kt#L3-L53) |
| RSS/Atom parsing & date fallback | [`RssNewsParser.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/RssNewsParser.kt#L32-L284) |
| International fetch & deduplication | [`LiveNewsRepository.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/LiveNewsRepository.kt#L47-L206) |
| Kerala Malayalam fetch & tagging | [`KeralaNewsRepository.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/KeralaNewsRepository.kt#L44-L197) |
| Kerala local keyword classifier | [`KeralaNewsModels.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/KeralaNewsModels.kt#L17-L78) |
| Persistence of cached classifications | [`NewsStorage.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/data/NewsStorage.kt#L19-L335) |
| ViewModel filtering & sorting | [`NewsViewModel.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/NewsViewModel.kt#L446-L498) |
| UI grouped & flat list rendering | [`LiveNewsScreen.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/LiveNewsScreen.kt#L553-L600) |
| Classification unit tests | [`ImpactClassifierTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/ImpactClassifierTest.kt#L1-L92) |
