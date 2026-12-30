package com.liveimpact.news.domain

import kotlin.math.min

data class ImpactAssessment(
    val level: ImpactLevel,
    val score: Int,
    val reason: String
)

object ImpactClassifier {

    private data class KeywordRule(
        val label: String,
        val regex: Regex,
        val weight: Int,
        val group: String = label,
        val isSevereEvent: Boolean = false
    )

    private fun enRule(
        label: String,
        pattern: String,
        weight: Int,
        group: String = label,
        isSevereEvent: Boolean = false
    ): KeywordRule = KeywordRule(
        label = label,
        regex = Regex("\\b(?:$pattern)\\b", RegexOption.IGNORE_CASE),
        weight = weight,
        group = group,
        isSevereEvent = isSevereEvent
    )

    private fun mlRule(
        label: String,
        pattern: String,
        weight: Int,
        group: String = label,
        isSevereEvent: Boolean = false
    ): KeywordRule = KeywordRule(
        label = label,
        regex = Regex("(?:$pattern)", RegexOption.IGNORE_CASE),
        weight = weight,
        group = group,
        isSevereEvent = isSevereEvent
    )

    private val warIdiomRegex = Regex(
        "\\b(?:price|bidding|turf|console|streaming|flame|culture|talent)\\s+wars?\\b",
        RegexOption.IGNORE_CASE
    )
    private val crashIdiomRegex = Regex(
        "\\b(?:browser|app|software|system|server|game|windows|macos|ios|android)\\s+crash(?:es|ed)?\\b",
        RegexOption.IGNORE_CASE
    )
    private val attackIdiomRegex = Regex(
        "\\b(?:heart|panic|anxiety|asthma)\\s+attacks?\\b",
        RegexOption.IGNORE_CASE
    )
    private val shootingIdiomRegex = Regex(
        "\\b(?:movie|film|tv|cinema|video|photo|location|scene)\\s+shootings?\\b",
        RegexOption.IGNORE_CASE
    )
    private val strikeIdiomRegex = Regex(
        "\\b(?:lightning|bowling|lucky|clock|gold)\\s+strikes?\\b",
        RegexOption.IGNORE_CASE
    )
    private val mlWarIdiomRegex = Regex(
        "(?:വ്യാപാര|ശീത|വില|വാക്)\\s*യുദ്ധ",
        RegexOption.IGNORE_CASE
    )
    private val mlEmergencyIdiomRegex = Regex(
        "അടിയന്തര\\s*(?:യോഗ|സമ്മേളന|അറ്റകുറ്റപ്പണി)",
        RegexOption.IGNORE_CASE
    )

    private val highImpactEnglishRules = listOf(
        enRule("breaking", "breaking", 28, group = "breaking"),
        enRule("emergency", "emergenc(?:y|ies)", 26, group = "emergency", isSevereEvent = true),
        enRule("urgent", "urgent(?:ly)?", 22, group = "urgent"),
        enRule("war", "wars?", 28, group = "war", isSevereEvent = true),
        enRule("ceasefire", "ceasefires?", 26, group = "ceasefire"),
        enRule("missile", "missiles?|airstrikes?", 28, group = "missile", isSevereEvent = true),
        enRule("attack", "attacks?|attacked|attacking", 26, group = "attack", isSevereEvent = true),
        enRule("explosion", "explosions?|blasts?", 26, group = "explosion", isSevereEvent = true),
        enRule("bombing", "bombings?|car\\s+bombs?", 28, group = "bombing", isSevereEvent = true),
        enRule("hostage", "hostages?", 26, group = "hostage", isSevereEvent = true),
        enRule("mass shooting", "mass\\s+shootings?|shootings?", 24, group = "shooting", isSevereEvent = true),
        enRule("nuclear", "nuclear\\s+(?:emergency|crisis|strike|threat|leak|attack)", 30, group = "nuclear", isSevereEvent = true),
        enRule("assassination", "assassinations?|assassinated", 32, group = "assassination", isSevereEvent = true),
        enRule("coup", "coups?", 30, group = "coup", isSevereEvent = true),
        enRule("sanctions", "sanctions?", 24, group = "sanctions"),
        enRule("crash", "crash(?:es|ed)?", 26, group = "market_crash"),
        enRule("collapse", "collaps(?:e|ed|es|ing)", 26, group = "collapse"),
        enRule("recession", "recessions?", 28, group = "recession"),
        enRule("inflation", "inflation", 24, group = "inflation"),
        enRule("interest rate", "interest\\s+rates?|rate\\s+cuts?|rate\\s+hikes?", 28, group = "rates"),
        enRule("central bank", "federal\\s+reserve|fed|central\\s+banks?|rbi|ecb", 24, group = "central_bank"),
        enRule("debt default", "(?:debt|sovereign|loan|government|payment|credit)\\s+defaults?", 26, group = "debt_default"),
        enRule("bankruptcy", "bankruptc(?:y|ies)", 26, group = "bankruptcy"),
        enRule("crisis", "cris(?:is|es)", 24, group = "crisis"),
        enRule("plunge", "plung(?:e|ed|es|ing)", 22, group = "plunge"),
        enRule("surge", "surg(?:e|ed|es|ing)", 18, group = "surge"),
        enRule("earthquake", "earthquakes?", 30, group = "earthquake", isSevereEvent = true),
        enRule("tsunami", "tsunamis?", 32, group = "tsunami", isSevereEvent = true),
        enRule("hurricane", "hurricanes?", 28, group = "cyclone", isSevereEvent = true),
        enRule("cyclone", "cyclones?|typhoons?", 28, group = "cyclone", isSevereEvent = true),
        enRule("flooding", "floods?|flooding|flooded|flash\\s+floods?", 26, group = "flood", isSevereEvent = true),
        enRule("wildfire", "wildfires?", 26, group = "wildfire", isSevereEvent = true),
        enRule("evacuation", "evacuations?|evacuated", 26, group = "evacuation", isSevereEvent = true),
        enRule("transport disaster", "(?:train|plane|air|rail|ferry)\\s+(?:crash|disaster)|derailments?", 28, group = "transport_disaster", isSevereEvent = true),
        enRule("famine", "famine", 28, group = "famine", isSevereEvent = true),
        enRule("cyberattack", "cyberattacks?|ransomware", 28, group = "cyberattack", isSevereEvent = true),
        enRule("data breach", "data\\s+breach(?:es)?", 25, group = "data_breach"),
        enRule("pandemic", "pandemics?|public\\s+health\\s+emergency", 30, group = "pandemic", isSevereEvent = true),
        enRule("outbreak", "outbreaks?", 24, group = "outbreak", isSevereEvent = true)
    )

    private val midImpactEnglishRules = listOf(
        enRule("election", "elections?", 18),
        enRule("parliament", "parliament", 15),
        enRule("policy", "polic(?:y|ies)", 15),
        enRule("tariff", "tariffs?", 18),
        enRule("trade deal", "trade\\s+deals?", 17),
        enRule("earnings", "earnings", 16),
        enRule("gdp", "gdp", 18),
        enRule("jobs report", "jobs\\s+reports?", 18),
        enRule("unemployment", "unemployment", 17),
        enRule("ipo", "ipos?", 15),
        enRule("acquisition", "acquisitions?", 16),
        enRule("merger", "mergers?", 16),
        enRule("regulation", "regulations?|regulatory", 15),
        enRule("antitrust", "antitrust", 16),
        enRule("lawsuit", "lawsuits?", 14),
        enRule("ai", "ai|artificial\\s+intelligence", 14, group = "ai"),
        enRule("semiconductor", "semiconductors?", 15),
        enRule("oil", "oil", 15),
        enRule("opec", "opec", 17),
        enRule("summit", "summits?", 15),
        enRule("treaty", "treat(?:y|ies)", 16),
        enRule("protest", "protests?|protesters?|protesting", 16, group = "protest"),
        enRule("strike", "strikes?|striking", 15, group = "strike"),
        enRule("launch", "launch(?:es|ed)?", 12),
        enRule("forecast", "forecasts?", 13),
        enRule("climate", "climate", 14)
    )

    private val lowImpactEnglishRules = listOf(
        enRule("review", "reviews?", -14),
        enRule("opinion", "opinions?", -16),
        enRule("podcast", "podcasts?", -18),
        enRule("newsletter", "newsletters?", -18),
        enRule("lifestyle", "lifestyle", -16),
        enRule("travel", "travel", -14),
        enRule("recipe", "recipes?", -20),
        enRule("movie", "movies?", -14),
        enRule("celebrity", "celebrity|celebrities", -16),
        enRule("entertainment", "entertainment", -12),
        enRule("horoscope", "horoscopes?", -22),
        enRule("quiz", "quiz(?:zes)?", -20),
        enRule("guide", "guides?", -12),
        enRule("tips", "tips", -12),
        enRule("weekend", "weekend", -12)
    )

    private val highImpactMalayalamRules = listOf(
        mlRule("റെഡ് അലർട്ട്", "റെഡ്\\s*അലർട്ട്|red\\s+alert", 32, group = "ml_red_alert", isSevereEvent = true),
        mlRule("ഓറഞ്ച് അലർട്ട്", "ഓറഞ്ച്\\s*അലർട്ട്|orange\\s+alert", 24, group = "ml_orange_alert", isSevereEvent = true),
        mlRule("ഉരുൾപൊട്ടൽ", "ഉരുൾപൊട്ടൽ|മണ്ണിടിച്ചിൽ", 32, group = "ml_landslide", isSevereEvent = true),
        mlRule("പ്രളയം", "പ്രളയ|വെള്ളപ്പൊക്ക", 28, group = "ml_flood", isSevereEvent = true),
        mlRule("ഭൂകമ്പം", "ഭൂകമ്പ", 30, group = "ml_quake", isSevereEvent = true),
        mlRule("ചുഴലിക്കാറ്റ്", "ചുഴലിക്കാറ്റ്|ന്യൂനമർദ", 28, group = "ml_cyclone", isSevereEvent = true),
        mlRule("സ്ഫോടനം", "സ്ഫോടന", 28, group = "ml_blast", isSevereEvent = true),
        mlRule("തീപിടിത്തം", "തീപിടിത്ത|തീപിടുത്ത", 24, group = "ml_fire", isSevereEvent = true),
        mlRule("ദുരന്തം", "ദുരന്ത", 26, group = "ml_disaster", isSevereEvent = true),
        mlRule("അടിയന്തരാവസ്ഥ", "അടിയന്തര", 24, group = "ml_emergency", isSevereEvent = true),
        mlRule("നിരോധനാജ്ഞ", "നിരോധനാജ്ഞ|കർഫ്യൂ", 26, group = "ml_curfew", isSevereEvent = true),
        mlRule("മഹാമാരി", "മഹാമാരി|പൊതുജനാരോഗ്യ", 28, group = "ml_health", isSevereEvent = true),
        mlRule("യുദ്ധം", "യുദ്ധ", 28, group = "ml_war", isSevereEvent = true),
        mlRule("ഹർത്താൽ", "ഹർത്താൽ|ബന്ദ്", 24, group = "ml_hartal")
    )

    private val midImpactMalayalamRules = listOf(
        mlRule("അപകടം", "അപകട|പകടം|പകടങ്ങ", 14, group = "ml_accident"),
        mlRule("സമരം", "സമരം|പ്രതിഷേധ", 16, group = "ml_protest"),
        mlRule("തിരഞ്ഞെടുപ്പ്", "തിരഞ്ഞെടുപ്പ", 16, group = "ml_election"),
        mlRule("നിയമസഭ", "നിയമസഭ|മന്ത്രിസഭ|മുഖ്യമന്ത്രി", 14, group = "ml_govt"),
        mlRule("ബജറ്റ്", "ബജറ്റ്|സാമ്പത്തിക|സ്വർണവില|ഓഹരി", 16, group = "ml_economy"),
        mlRule("യെല്ലോ അലർട്ട്", "യെല്ലോ\\s*അലർട്ട്|കനത്ത\\s*മഴ", 16, group = "ml_rain"),
        mlRule("അറസ്റ്റ്", "അറസ്റ്റ്|പോലീസ്|പൊലീസ്", 14, group = "ml_police"),
        mlRule("അവധി", "അവധി|പരീക്ഷ", 14, group = "ml_edu")
    )

    private val lowImpactMalayalamRules = listOf(
        mlRule("സിനിമ", "സിനിമ|ചലച്ചിത്ര", -14),
        mlRule("താരം", "താരം|നടി|നടൻ", -12),
        mlRule("പാചകം", "പാചക|രുചി", -16),
        mlRule("യാത്ര", "വിനോദസഞ്ചാര|യാത്രാ", -12),
        mlRule("രാശിഫലം", "രാശിഫലം|ജ്യോതിഷ", -20),
        mlRule("ലൈഫ്സ്റ്റൈൽ", "ലൈഫ്സ്റ്റൈൽ|ഫാഷൻ", -16)
    )

    private val economicDeEscalationRegex = Regex(
        "\\b(?:no recession|fears ease|eases? fears|ruled out|unlikely to)\\b",
        RegexOption.IGNORE_CASE
    )
    private val generalDeEscalationRegex = Regex(
        "\\b(?:avoids? shutdown|false alarm|crisis averted|war averted|no emergency)\\b",
        RegexOption.IGNORE_CASE
    )
    private val speculationRegex = Regex(
        "\\b(?:rumou?rs?|unconfirmed|speculation|could potentially|might happen|analysts predict|talks of)\\b",
        RegexOption.IGNORE_CASE
    )
    private val malayalamScriptRegex = Regex("[\\u0D00-\\u0D7F]")

    private val marketsCategoryRegex = Regex(
        "\\b(?:stock|stocks|market|markets|fed|inflation|gdp|earnings|oil|crypto|rbi|sensex|nifty|nasdaq|dow)\\b",
        RegexOption.IGNORE_CASE
    )
    private val techCategoryRegex = Regex(
        "\\b(?:ai|artificial intelligence|software|chip|semiconductor|apple|google|microsoft|cyber|cyberattack|startup)\\b",
        RegexOption.IGNORE_CASE
    )
    private val politicsCategoryRegex = Regex(
        "\\b(?:election|parliament|senate|minister|president|bill|lawmakers|congress|white house)\\b",
        RegexOption.IGNORE_CASE
    )

    private val minorOrRoutineQualifierRegex = Regex(
        "\\b(?:minor|small|light|localized|localised|routine|drill|exercise|simulation|mock|brief)\\b",
        RegexOption.IGNORE_CASE
    )
    private val historicalReferenceRegex = Regex(
        "\\b(?:anniversary|remembering|memories|documentary|history\\s+of|years\\s+ago|decades\\s+ago|archive)\\b|(?:ഓർമ്മ|വാർഷികം|ചരിത്ര|വർഷം\\s+മുമ്പ്)",
        RegexOption.IGNORE_CASE
    )
    private val minorEarthquakeRegex = Regex(
        "\\b(?:minor|light|small|weak|micro)\\s+earthquakes?\\b|\\b(?:magnitude|m)\\s*[1-4](?:\\.\\d+)?\\b",
        RegexOption.IGNORE_CASE
    )
    private val severeFloodFloorRegex = Regex(
        "\\b(?:severe|major|catastrophic|devastating|deadly|massive|extreme)\\s+(?:flash\\s+)?flood(?:s|ing|ed)?\\b|\\bflash\\s+flood(?:s|ing|ed)?\\b|\\bflood\\s+(?:disaster|emergency|crisis|catastrophe)\\b|(?:മഹാ)?പ്രളയ(?:ം|ത്തിൽ|ത്തെ)",
        RegexOption.IGNORE_CASE
    )
    private val severeEarthquakeFloorRegex = Regex(
        "\\b(?:major|massive|powerful|strong|deadly|catastrophic|devastating)\\s+earthquakes?\\b|\\b(?:magnitude|m)\\s*[6-9](?:\\.\\d+)?\\s+earthquakes?\\b|\\bearthquakes?\\s+(?:of\\s+magnitude\\s+[6-9](?:\\.\\d+)?|strikes?|hits?|rocks?|devastates?)\\b|(?:ശക്തമായ|വൻ|മാരകമായ)\\s*ഭൂകമ്പ",
        RegexOption.IGNORE_CASE
    )
    private val severeLandslideFloorRegex = Regex(
        "\\b(?:major|massive|deadly|devastating|catastrophic|fatal)\\s+landslides?\\b|\\blandslides?\\s+(?:kills?|buries?|sweeps?|traps?|destroys?)\\b|ഉരുൾപൊട്ടൽ",
        RegexOption.IGNORE_CASE
    )
    private val severeCycloneFloorRegex = Regex(
        "\\b(?:major|severe|super|category\\s*[3-5]|catastrophic|deadly|destructive|intense)\\s+(?:cyclone|hurricane|typhoon)s?\\b|\\b(?:cyclone|hurricane|typhoon)\\s+(?:makes?\\s+landfall|lashes?|batters?|strikes?|hits?|devastates?)\\b|(?:തീവ്ര|അതിതീവ്ര|ശക്തമായ)\\s*ചുഴലിക്കാറ്റ്",
        RegexOption.IGNORE_CASE
    )
    private val severeNuclearFloorRegex = Regex(
        "\\bnuclear\\s+(?:emergency|crisis|disaster|meltdown|leak|radiation|strike|attack)\\b",
        RegexOption.IGNORE_CASE
    )
    private val severeExplosionFloorRegex = Regex(
        "\\b(?:major|massive|deadly|fatal|powerful|catastrophic)\\s+(?:explosion|blast)s?\\b|\\b(?:explosion|blast)s?\\s+(?:kills?|injures?|rocks?|destroys?|rips?\\s+through)\\b|(?:വൻ|ശക്തമായ|മാരകമായ)\\s*സ്ഫോടന",
        RegexOption.IGNORE_CASE
    )
    private val massCasualtyFloorRegex = Regex(
        "\\bmass\\s*(?:casualt(?:y|ies)|shooting)s?\\b|\\b(?:dozens|hundreds|scores)\\s+(?:killed|dead|injured)\\b|\\b(?:at\\s+least\\s+)?[1-9]\\d+\\s+(?:killed|dead|people\\s+died)\\b|കൂട്ടമരണം|നിരവധി\\s*പേർ\\s*മരിച്ചു",
        RegexOption.IGNORE_CASE
    )
    private val severeTransportDisasterFloorRegex = Regex(
        "\\b(?:major|deadly|fatal|catastrophic)\\s+(?:train|plane|air|rail|ferry|bus)\\s+(?:crash|disaster)\\b|\\b(?:train|rail)\\s+derailment\\s+(?:kills?|leaves?\\s+\\d+\\s+dead)\\b|\\bplane\\s+crash\\b|\\bferry\\s+(?:sinking|capsizes?|disaster)\\b",
        RegexOption.IGNORE_CASE
    )

    private const val HIGH_BONUS_CAP = 56
    private const val MID_BONUS_CAP = 24
    private const val SEVERE_EVENT_FLOOR = 66

    fun classify(
        title: String,
        summary: String,
        category: NewsCategory,
        sourceAuthorityWeight: Int,
        publishedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): ImpactAssessment {
        val text = "$title $summary"
        val isMalayalam = category == NewsCategory.MALAYALAM || malayalamScriptRegex.containsMatchIn(text)
        var score = 12 + sourceAuthorityWeight

        val highRules = if (isMalayalam) highImpactMalayalamRules + highImpactEnglishRules else highImpactEnglishRules
        val midRules = if (isMalayalam) midImpactMalayalamRules + midImpactEnglishRules else midImpactEnglishRules
        val lowRules = if (isMalayalam) lowImpactMalayalamRules + lowImpactEnglishRules else lowImpactEnglishRules

        val matchedHigh = mutableListOf<String>()
        val matchedMid = mutableListOf<String>()
        val matchedLow = mutableListOf<String>()
        var hasSeverePhysicalEvent = false

        val highGroupMax = LinkedHashMap<String, Int>()
        for (rule in highRules) {
            if (isRuleMatched(rule, title, text)) {
                val titleBonus = if (isRuleMatched(rule, title, title)) 8 else 0
                val pts = rule.weight + titleBonus
                val prev = highGroupMax[rule.group] ?: 0
                if (pts > prev) {
                    highGroupMax[rule.group] = pts
                }
                matchedHigh.add(rule.label)
                if (rule.isSevereEvent) hasSeverePhysicalEvent = true
            }
        }
        score += min(HIGH_BONUS_CAP, highGroupMax.values.sum())

        val midGroupMax = LinkedHashMap<String, Int>()
        for (rule in midRules) {
            if (isRuleMatched(rule, title, text)) {
                val titleBonus = if (isRuleMatched(rule, title, title)) 4 else 0
                val pts = rule.weight + titleBonus
                val prev = midGroupMax[rule.group] ?: 0
                if (pts > prev) {
                    midGroupMax[rule.group] = pts
                }
                matchedMid.add(rule.label)
            }
        }
        score += min(MID_BONUS_CAP, midGroupMax.values.sum())

        for (rule in lowRules) {
            if (rule.regex.containsMatchIn(text)) {
                score += rule.weight
                matchedLow.add(rule.label)
            }
        }

        score += when (category) {
            NewsCategory.MARKETS -> 6
            NewsCategory.WORLD -> 5
            NewsCategory.POLITICS -> 4
            NewsCategory.TECH -> 3
            else -> 0
        }

        val generalDeEscalated = generalDeEscalationRegex.containsMatchIn(text)
        val isMinorOrHistorical = (minorOrRoutineQualifierRegex.containsMatchIn(text) ||
            historicalReferenceRegex.containsMatchIn(text)) &&
            !massCasualtyFloorRegex.containsMatchIn(text)

        val hasSevereFloorEvent = !generalDeEscalated && !isMinorOrHistorical && (
            severeFloodFloorRegex.containsMatchIn(text) ||
                (severeEarthquakeFloorRegex.containsMatchIn(text) && !minorEarthquakeRegex.containsMatchIn(text)) ||
                severeLandslideFloorRegex.containsMatchIn(text) ||
                severeCycloneFloorRegex.containsMatchIn(text) ||
                severeNuclearFloorRegex.containsMatchIn(text) ||
                severeExplosionFloorRegex.containsMatchIn(text) ||
                massCasualtyFloorRegex.containsMatchIn(text) ||
                severeTransportDisasterFloorRegex.containsMatchIn(text)
            )
        if (hasSevereFloorEvent) {
            hasSeverePhysicalEvent = true
        }

        val isSpeculative = speculationRegex.containsMatchIn(text) && !hasSeverePhysicalEvent
        if (isSpeculative) {
            score -= 10
        }

        val econDeEscalated = economicDeEscalationRegex.containsMatchIn(text) && !hasSeverePhysicalEvent
        val deEscalated = generalDeEscalated || econDeEscalated
        if (deEscalated) {
            score = min(score - 25, 60)
        }

        if (hasSevereFloorEvent && score < SEVERE_EVENT_FLOOR) {
            score = SEVERE_EVENT_FLOOR
        }

        val clampedScore = score.coerceIn(5, 100)

        val level = when {
            clampedScore >= 65 -> ImpactLevel.HIGH
            clampedScore >= 38 -> ImpactLevel.MID
            else -> ImpactLevel.LOW
        }

        val reason = when {
            matchedLow.isNotEmpty() && level == ImpactLevel.LOW ->
                "Feature / routine topic (${matchedLow.distinct().take(2).joinToString(", ")})"
            deEscalated && matchedHigh.isNotEmpty() ->
                "De-escalating update (${matchedHigh.distinct().take(2).joinToString(", ")})"
            matchedHigh.isNotEmpty() ->
                "High-impact signals: ${matchedHigh.distinct().take(3).joinToString(", ")}"
            hasSevereFloorEvent ->
                "High-impact severe emergency"
            matchedMid.isNotEmpty() ->
                "Notable signals: ${matchedMid.distinct().take(3).joinToString(", ")}"
            matchedLow.isNotEmpty() ->
                "Feature / routine topic (${matchedLow.distinct().take(2).joinToString(", ")})"
            level == ImpactLevel.MID ->
                "Developing ${category.label.lowercase()} update"
            else ->
                "General ${category.label.lowercase()} coverage"
        }

        return ImpactAssessment(
            level = level,
            score = min(100, clampedScore),
            reason = reason
        )
    }

    private fun isRuleMatched(rule: KeywordRule, title: String, target: String): Boolean {
        if (!rule.regex.containsMatchIn(target)) return false
        return when (rule.group) {
            "war" -> !warIdiomRegex.containsMatchIn(target) ||
                rule.regex.findAll(target).count() > warIdiomRegex.findAll(target).count()
            "market_crash" -> !crashIdiomRegex.containsMatchIn(target) ||
                rule.regex.findAll(target).count() > crashIdiomRegex.findAll(target).count()
            "attack" -> !attackIdiomRegex.containsMatchIn(target) ||
                rule.regex.findAll(target).count() > attackIdiomRegex.findAll(target).count()
            "shooting" -> !shootingIdiomRegex.containsMatchIn(target) ||
                rule.regex.findAll(target).count() > shootingIdiomRegex.findAll(target).count()
            "strike" -> !strikeIdiomRegex.containsMatchIn(target) ||
                rule.regex.findAll(target).count() > strikeIdiomRegex.findAll(target).count()
            "ml_war" -> !mlWarIdiomRegex.containsMatchIn(target) ||
                rule.regex.findAll(target).count() > mlWarIdiomRegex.findAll(target).count()
            "ml_emergency" -> !mlEmergencyIdiomRegex.containsMatchIn(target) ||
                rule.regex.findAll(target).count() > mlEmergencyIdiomRegex.findAll(target).count()
            else -> true
        }
    }

    fun inferCategory(title: String, summary: String, defaultCategory: NewsCategory): NewsCategory {
        val scores = mapOf(
            NewsCategory.MARKETS to marketsCategoryRegex.findAll("$title $summary").count(),
            NewsCategory.TECH to techCategoryRegex.findAll("$title $summary").count(),
            NewsCategory.POLITICS to politicsCategoryRegex.findAll("$title $summary").count()
        )
        val best = scores.maxByOrNull { it.value }
        return if (best != null && best.value > 0) best.key else defaultCategory
    }
}
