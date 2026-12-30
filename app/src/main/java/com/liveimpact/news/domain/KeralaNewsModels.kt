package com.liveimpact.news.domain

import java.util.Locale

enum class KeralaNewsCategory(val label: String) {
    ALL("എല്ലാ വാർത്തകളും"),
    THIRUVANANTHAPURAM("തിരുവനന്തപുരം"),
    KOCHI("കൊച്ചി"),
    POLITICS("രാഷ്ട്രീയം"),
    CRIME("കുറ്റകൃത്യങ്ങൾ"),
    BUSINESS("ബിസിനസ്"),
    EDUCATION("വിദ്യാഭ്യാസം"),
    WEATHER("കാലാവസ്ഥ"),
    SPORTS("കായികം")
}

object KeralaCategoryClassifier {

    private val thiruvananthapuramKeywords = listOf(
        "തിരുവനന്തപുര", "thiruvananthapuram", "trivandrum",
        "കഴക്കൂട്ടം", "കോവളം", "നെയ്യാറ്റിൻകര", "വർക്കല", "സെക്രട്ടേറിയറ്റ്"
    )

    private val kochiKeywords = listOf(
        "കൊച്ചി", "kochi", "എറണാകുള", "ernakulam",
        "കാക്കനാട്", "ആലുവ", "ഫോർട്ട് കൊച്ചി", "കൊച്ചി മെട്രോ"
    )

    private val crimeKeywords = listOf(
        "കുറ്റകൃത്യം", "കൊലപാതകം", "അറസ്റ്റ്", "പോലീസ്", "പൊലീസ്",
        "കേസ്", "മോഷണം", "തട്ടിപ്പ്", "പോക്സോ", "ലഹരി", "കഞ്ചാവ്",
        "പീഡനം", "പ്രതി", "വിചാരണ", "murder", "arrest", "police", "crime"
    )

    private val weatherKeywords = listOf(
        "കാലാവസ്ഥ", "മഴ", "യെല്ലോ അലർട്ട്", "ഓറഞ്ച് അലർട്ട്", "റെഡ് അലർട്ട്",
        "വെള്ളപ്പൊക്കം", "മണ്ണിടിച്ചിൽ", "ഇടിമിന്നൽ", "ന്യൂനമർദം", "ചക്രവാതച്ചുഴി",
        "rain", "weather", "monsoon"
    )

    private val educationKeywords = listOf(
        "വിദ്യാഭ്യാസം", "സ്കൂൾ", "കോളേജ്", "പരീക്ഷ", "യൂണിവേഴ്സിറ്റി",
        "സർവകലാശാല", "വിദ്യാർഥി", "കലോത്സവം", "അധ്യാപക", "അവധി",
        "പ്ലസ് വൺ", "പ്ലസ് ടു", "എസ്എസ്എൽസി", "education", "exam", "school"
    )

    private val sportsKeywords = listOf(
        "കായികം", "ക്രിക്കറ്റ്", "ഫുട്ബോൾ", "ബ്ലാസ്റ്റേഴ്സ്", "സന്തോഷ് ട്രോഫി",
        "ഒളിമ്പിക്സ്", "ചെസ്", "ഗോൾ", "സെഞ്ചുറി", "ടൂർണമെന്റ്",
        "cricket", "football", "sports"
    )

    private val businessKeywords = listOf(
        "ബിസിനസ്", "സാമ്പത്തിക", "ഓഹരി", "സ്വർണവില", "വ്യാപാരം",
        "ബാങ്ക്", "ജിഎസ്ടി", "നിക്ഷേപം", "ബജറ്റ്", "വിപണി",
        "business", "economy", "gold rate"
    )

    private val politicsKeywords = listOf(
        "രാഷ്ട്രീയം", "മുഖ്യമന്ത്രി", "പ്രതിപക്ഷ", "സിപിഎം", "സി.പി.എം",
        "കോൺഗ്രസ്", "ബിജെപി", "ബി.ജെ.പി", "നിയമസഭ", "മന്ത്രി",
        "തിരഞ്ഞെടുപ്പ്", "യുഡിഎഫ്", "എൽഡിഎഫ്", "സതീശൻ", "പിണറായി",
        "പാർലമെന്റ്", "രാഹുൽ ഗാന്ധി", "മോദി"
    )

    fun classify(title: String, summary: String): KeralaNewsCategory {
        val text = "$title $summary".lowercase(Locale.ROOT)
        return when {
            thiruvananthapuramKeywords.any { text.contains(it) } -> KeralaNewsCategory.THIRUVANANTHAPURAM
            kochiKeywords.any { text.contains(it) } -> KeralaNewsCategory.KOCHI
            weatherKeywords.any { text.contains(it) } -> KeralaNewsCategory.WEATHER
            crimeKeywords.any { text.contains(it) } -> KeralaNewsCategory.CRIME
            educationKeywords.any { text.contains(it) } -> KeralaNewsCategory.EDUCATION
            sportsKeywords.any { text.contains(it) } -> KeralaNewsCategory.SPORTS
            businessKeywords.any { text.contains(it) } -> KeralaNewsCategory.BUSINESS
            politicsKeywords.any { text.contains(it) } -> KeralaNewsCategory.POLITICS
            else -> KeralaNewsCategory.ALL
        }
    }
}
