# Impact Classification Severity Calibration & Timestamp Integrity Report — Live Impact News

**Project:** Live Impact News (`com.liveimpact.news`)  
**Date:** 2026-12-30  
**Target Files:**
- [`ImpactClassifier.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt)
- [`NewsViewModel.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/NewsViewModel.kt)
- [`ImpactClassifierTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/ImpactClassifierTest.kt)
- [`ImpactClassifierAdversarialTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/ImpactClassifierAdversarialTest.kt)

---

## 1. Confirmed Problems

1. **Under-scoring of standalone severe events (`ImpactClassifier.kt`):**
   - After decoupling publication-age bonuses (`+6` / `+3`), single-topic severe emergencies without secondary crisis keywords could fall into `MID` (`56–64`) because `HIGH` requires `>= 65`.
   - For example, *"Severe flooding hits coastal towns"* (`WORLD`, `auth=12`) scored `63` (`MID`), and *"Nuclear emergency declared at power facility"* or *"Fatal train derailment leaves 18 dead"* (`GENERAL`, `auth=10`) depended on additional keywords to reach `HIGH`.
2. **Future timestamp leakage in sorting (`NewsViewModel.kt`):**
   - Although `NewsFeedFilter.effectiveRankScore` clamped future timestamps to `nowMillis` (`safeNow`), `NewsFeedFilter.compute` still used `it.publishedAtMillis.coerceAtMost(safeNow)` directly as the primary sort key for `LATEST_FIRST` and tie-breaker for `GROUPED_BY_IMPACT` / `HIGH_IMPACT_FIRST`.
   - Consequently, an RSS item with a malformed future date (e.g., `+1 hour` or `Long.MAX_VALUE`) clamped to `safeNow` and **beat** genuinely current articles (`now - 1m`), dominating `LATEST_FIRST` and freshness-weighted impact ranking.

---

## 2. Severity-Floor Design & Rationale

Added a context-aware minimum severity floor (`SEVERE_EVENT_FLOOR = 66`, preserving `HIGH >= 65`, `MID 38..64`, `LOW 5..37`) in [`ImpactClassifier.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/domain/ImpactClassifier.kt#L231-L396):

- **Covered Severe Categories (English & Malayalam):**
  1. **Severe flooding / flood disasters** (`severeFloodFloorRegex`): `severe/major/catastrophic/devastating/deadly/massive/extreme (flash) flood(s/ing/ed)`, `flash flood(s/ing/ed)`, `flood disaster/emergency/crisis/catastrophe`, `(മഹാ)പ്രളയം`.
  2. **Major earthquakes** (`severeEarthquakeFloorRegex` excluding `minorEarthquakeRegex`): `major/massive/powerful/strong/deadly/catastrophic earthquake(s)`, `magnitude 6–9 earthquake(s)`, `earthquake strikes/hits/rocks/devastates`, `(ശക്തമായ/വൻ/മാരകമായ) ഭൂകമ്പം`.
  3. **Major landslides** (`severeLandslideFloorRegex`): `major/massive/deadly/devastating/catastrophic/fatal landslide(s)`, `landslide kills/buries/sweeps/traps/destroys`, `ഉരുൾപൊട്ടൽ`.
  4. **Major cyclones / hurricanes / typhoons** (`severeCycloneFloorRegex`): `major/severe/super/category 3–5/catastrophic/deadly/destructive/intense cyclone/hurricane/typhoon`, `cyclone/hurricane/typhoon makes landfall/lashes/batters/strikes/hits/devastates`, `(തീവ്ര/അതിതീവ്ര/ശക്തമായ) ചുഴലിക്കാറ്റ്`.
  5. **Nuclear emergencies** (`severeNuclearFloorRegex`): `nuclear emergency/crisis/disaster/meltdown/leak/radiation/strike/attack`.
  6. **Confirmed major explosions** (`severeExplosionFloorRegex`): `major/massive/deadly/fatal/powerful/catastrophic explosion/blast`, `explosion/blast kills/injures/rocks/destroys/rips through`, `(വൻ/ശക്തമായ/മാരകമായ) സ്ഫോടനം`.
  7. **Mass-casualty incidents** (`massCasualtyFloorRegex`): `mass casualty/casualties/shooting(s)`, `dozens/hundreds/scores killed/dead/injured`, `10+ killed/dead/people died`, `കൂട്ടമരണം`, `നിരവധി പേർ മരിച്ചു`.
  8. **Major transport disasters** (`severeTransportDisasterFloorRegex`): `major/deadly/fatal/catastrophic train/plane/air/rail/ferry/bus crash/disaster`, `train/rail derailment kills/leaves N dead`, `plane crash`, `ferry sinking/capsizes/disaster`.
- **False-Positive Guards:**
  - `generalDeEscalationRegex` (`false alarm`, `crisis averted`, `war averted`, `no emergency`) blocks the floor.
  - `minorOrRoutineQualifierRegex` (`minor`, `small`, `light`, `localized`, `routine`, `drill`, `exercise`, `simulation`, `mock`, `brief`) and `historicalReferenceRegex` (`anniversary`, `remembering`, `documentary`, `years ago`, `ഓർമ്മ`, `വാർഷികം`, `ചരിത്ര`) suppress the floor unless a mass-casualty figure is present.
  - `minorEarthquakeRegex` (`minor/light/small/weak/micro earthquake`, `magnitude 1–4`) prevents minor tremors from reaching `HIGH`.
  - When `hasSevereFloorEvent` is true, `hasSeverePhysicalEvent` is set to `true` so unrelated economic de-escalation (`no recession`) and speculation penalties do not suppress the event.
  - No publication-age bonuses were restored, and synonym/group caps (`HIGH_BONUS_CAP = 56`, `MID_BONUS_CAP = 24`) remain unchanged.

---

## 3. Before / After Scoring Examples

| Headline | Before | After | Rationale |
|---|---:|---:|---|
| *"Severe flooding hits coastal towns"* (`WORLD`, `auth=12`) | `63` (**MID**) | `66` (**HIGH**) | Severe flooding floor applied (`SEVERE_EVENT_FLOOR = 66`). |
| *"Minor local flooding reported on side street"* (`GENERAL`, `auth=10`) | `56` (**MID**) | `56` (**MID**) | `Minor` qualifier blocks severe floor; stays below `HIGH`. |
| *"Magnitude 7.2 earthquake rocks island region"* (`GENERAL`, `auth=10`) | `60` (**MID**) | `66` (**HIGH**) | Major earthquake (`magnitude 6–9` + `rocks`) reaches `HIGH`. |
| *"Minor magnitude 3.1 earthquake felt near town"* (`GENERAL`, `auth=10`) | `60` (**MID**) | `60` (**MID**) | `Minor` + `magnitude 3.1` excluded by `minorEarthquakeRegex`. |
| *"Category 4 cyclone makes landfall along coast"* (`GENERAL`, `auth=10`) | `58` (**MID**) | `66` (**HIGH**) | Major cyclone (`Category 4` / `makes landfall`) reaches `HIGH`. |
| *"Weather office monitors seasonal storm formation"* (`GENERAL`, `auth=10`) | `22` (**LOW**) | `22` (**LOW**) | Routine weather reporting unaffected. |
| *"Major landslide buries mountain highway"* (`GENERAL`, `auth=10`) | `22` (**LOW**) | `66` (**HIGH**) | Major landslide floor reaches `HIGH`. |
| *"Remembering the 2018 landslide on its anniversary"* (`GENERAL`, `auth=10`) | `22` (**LOW**) | `22` (**LOW**) | Historical reference guard blocks floor. |
| *"Fatal train derailment leaves 18 dead"* (`GENERAL`, `auth=10`) | `58` (**MID**) | `66` (**HIGH**) | Major transport disaster + mass-casualty floor reaches `HIGH`. |
| *"സംസ്ഥാനത്ത് മഹാപ്രളയം; രക്ഷാപ്രവർത്തനം ഊർജ്ജിതം"* (`MALAYALAM`, `auth=11`) | `59` (**MID**) | `66` (**HIGH**) | Malayalam flood disaster (`മഹാപ്രളയം`) reaches `HIGH`. |

---

## 4. Timestamp Validation Strategy (`NewsViewModel.kt`)

Implemented `NewsFeedFilter.validatedTimestamp(publishedAtMillis, nowMillis)` in [`NewsViewModel.kt`](file:///home/antigravity/LiveImpactNews/app/src/main/java/com/liveimpact/news/ui/NewsViewModel.kt#L445-L520):

- **Explicit Clock-Skew Constant:** `MAX_FUTURE_CLOCK_SKEW_MILLIS = 5 * 60_000L` (5 minutes).
- **Validation Rules:**
  - `publishedAtMillis <= 0L` (zero, missing, or negative): returns `0L`.
  - `publishedAtMillis > safeNow`: computes `skew = publishedAtMillis - safeNow` (overflow-safe because `publishedAtMillis > safeNow >= 0`). If `skew <= 5 minutes`, clamps to `safeNow`; if `skew > 5 minutes` (including `Long.MAX_VALUE`), returns `0L` (treated as untrusted/missing).
  - `0L < publishedAtMillis <= safeNow`: returns `publishedAtMillis` unchanged, keeping valid chronology intact.
- **Sorting Behavior:**
  - `effectiveRankScore(article, nowMillis)` uses `validatedTimestamp` and applies `MAX_FRESHNESS_PENALTY` (`24.0`) whenever `validTs <= 0L`.
  - `LATEST_FIRST` sorts by `validatedTimestamp` desc → `impactScore` desc → `id` asc.
  - `GROUPED_BY_IMPACT` and `HIGH_IMPACT_FIRST` sort by `impactLevel.priority` desc → `effectiveRankScore` desc → `validatedTimestamp` desc → `id` asc.

---

## 5. Added & Updated Regression Tests

Added/updated in [`ImpactClassifierTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/ImpactClassifierTest.kt) and [`ImpactClassifierAdversarialTest.kt`](file:///home/antigravity/LiveImpactNews/app/src/test/java/com/liveimpact/news/ImpactClassifierAdversarialTest.kt):

- `severe flooding reaches HIGH without secondary keywords while routine local flooding does not`
- `major earthquake reaches HIGH while minor earthquake stays below HIGH`
- `major cyclone reaches HIGH while routine weather reporting does not`
- `major landslide reaches HIGH while historical landslide reference does not`
- `nuclear emergency, major explosion, mass casualty, and major transport disasters reach HIGH`
- `malayalam severe disaster and mixed headlines reach HIGH while equal validated timestamps sort deterministically`
- `future, zero, negative, and Long_MAX_VALUE timestamps are validated and cannot dominate sorting`
- Updated `ImpactClassifierTest.exact score calculation matches formula` (`Local flooding reported on coastal road` -> `63`, `MID`) and `ImpactClassifierAdversarialTest.verify exact scoring arithmetic for upgrade report examples` (`Ex 4` -> `66`, `HIGH`).

---

## 6. Build & Lint Results

Executed `./gradlew testDebugUnitTest lintDebug assembleDebug --no-daemon --max-workers=2`:

| Check | Outcome | Details |
|---|---|---|
| `./gradlew testDebugUnitTest` | **PASSED (61/61)** | 0 failures, 0 errors, 0 skipped across 8 test suites (`ImpactClassifierTest`: 18, `ImpactClassifierAdversarialTest`: 16, `ArticleExtractorTest`: 7, `RssNewsParserTest`: 7, `KeralaNewsRepositoryTest`: 5, `AdBlockEngineTest`: 3, `ArticleUrlPolicyTest`: 3, `MarketQuoteParserTest`: 2). |
| `./gradlew lintDebug` | **PASSED** | `BUILD SUCCESSFUL` (0 errors). |
| `./gradlew assembleDebug` | **PASSED** | Debug APK copied to [`LiveImpactNews-debug.apk`](file:///home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/3ecfc113-6ea9-4758-8648-b824a495253a/LiveImpactNews-debug.apk). |
| Debug APK SHA-256 | Verified | `644ba84519397c07222d28fbe0b31f33ebc604636dec12f355d20c3eebbb5076` |

---

## 7. Remaining Limitations

- **Rule-based qualifier boundaries:** Severe-event floors rely on explicit English/Malayalam severity and qualifier patterns; novel phrasing without recognized severity/casualty indicators will fall back to the standard additive formula.
- **No physical-device or emulator testing:** No Android device or emulator is attached in this build environment, so live UI rendering and runtime feed behavior on-device were not executed here.
