package com.toonystank.slpostdirectory.data

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.min

@Immutable
data class SmartQuoteChip(
    val serviceId: String,
    val shortName: String,
    val transport: String?, // "air" | "sea" | null
    val totalLkr: Int,
    val isCheapest: Boolean = false,
)

@Immutable
data class SmartToolAction(
    val label: String,
    val tone: String, // "blue" | "green" | "red" | "yellow" | "neutral"
    val target: String, // "calc:intl" | "calc:cod" | "calc:local" | "calc:intl:GB:500" | "track" | "track:CODE" | "scan" | "news" | "browse" | "browse:24h" | "query:TEXT"
)

@Immutable
data class SmartPredictChip(
    val id: String,
    val label: String,
    val meta: String? = null,
    val append: Boolean = false,
    val value: String,
    val primary: Boolean = false,
)

@Immutable
sealed interface NativeSmartIntent {
    @Immutable
    data class Tracking(
        val barcodes: List<String>,
        val primaryCode: String,
        val carrierBadge: String,
        val carrierTone: String, // "cod" | "slp" | "intl" | "batch"
        val hint: String,
    ) : NativeSmartIntent

    @Immutable
    data class Cod(
        val weightGrams: Int,
        val hasExplicitWeight: Boolean,
        val codAmount: Int,
        val hasExplicitAmount: Boolean = true,
        val quote: CodQuoteResult,
    ) : NativeSmartIntent

    @Immutable
    data class International(
        val countryCode: String,
        val countryName: String,
        val groupLabel: String,
        val matchedToken: String?,
        val isFuzzyMatch: Boolean,
        val weightGrams: Int,
        val hasExplicitWeight: Boolean,
        val transport: String, // "air" | "sea"
        val quotes: List<SmartQuoteChip>,
    ) : NativeSmartIntent

    @Immutable
    data class Domestic(
        val weightGrams: Int,
        val hasExplicitWeight: Boolean,
        val registered: Boolean,
        val preferredServiceId: String,
        val quotes: List<SmartQuoteChip>,
    ) : NativeSmartIntent

    @Immutable
    data class Tool(
        val toolId: String,
        val badge: String,
        val title: String,
        val subtitle: String,
        val tone: String, // "blue" | "green" | "red" | "yellow"
        val primaryLabel: String,
        val primaryTarget: String,
        val quickActions: List<SmartToolAction>,
    ) : NativeSmartIntent
}

/**
 * Full native Kotlin port of src/lib/smart-search.ts + src/lib/search-predictor.ts.
 * Supports fuzzy country matching, smart Air/EMS/Sea selection, COD, Local rates,
 * live tracking barcodes, general postal tool keywords ("rates", "postage", "ems",
 * "track", "holidays", "news", "24h"), and predictive next-word chips while keeping
 * post-office search as the default for town/office/postcode queries.
 */
object SmartSearchEngine {
    val WEIGHT_CHIPS_INTL = listOf(100, 250, 500, 1000, 2000, 5000)
    val WEIGHT_CHIPS_LOCAL = listOf(100, 250, 500, 1000, 2000)
    val WEIGHT_CHIPS_COD = listOf(250, 500, 1000, 2000, 5000)
    val COD_AMOUNT_CHIPS = listOf(1000, 2500, 5000, 10000)

    private val PURE_POSTCODE = Regex("^\\d{5}$")
    private val WEIGHT_REGEX = Regex(
        """(?:^|\s)(\d+(?:\.\d+)?)\s*(kg|kgs|kilo|kilos|kilogram|kilograms|g|gm|gms|gram|grams|කි\.?ග්‍රෑ\.?|ග්‍රෑම්|கி\.?கி\.?|கிராம்)(?=\s|$)""",
        RegexOption.IGNORE_CASE,
    )
    private val COD_WORD = Regex("""\bcod\b""", RegexOption.IGNORE_CASE)
    private val COD_AMOUNT_REGEX = Regex("""\b(\d{1,3}(?:,\d{3})+|\d{3,})\b""")
    private val SEA_WORD = Regex("""\b(sea|surface|ship)\b""", RegexOption.IGNORE_CASE)
    private val REG_WORD = Regex("""\b(registered|reg)\b""", RegexOption.IGNORE_CASE)
    private val DOMESTIC_KEYWORD = Regex(
        """\b(letter|parcel|courier|slp|speed\s*post|registered|open\s*article|printed|postcard|newspaper|local|domestic)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val INTL_KEYWORD = Regex(
        """\b(international|overseas|abroad|foreign|ems|air\s*mail|airmail|sea\s*mail|seamail|u-?packet|tds)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val RATE_KEYWORD = Regex(
        """\b(rates?|postage|tariffs?|calculat\w*|prices?|costs?|fees?|shipping|how\s+much|charges?)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val TRACK_KEYWORD = Regex(
        """\b(track\w*|barcode|scan\w*|ocr|parcel\s+status|delivery\s+status|check\s+parcel|where\s+is)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val HOLIDAY_KEYWORD = Regex(
        """\b(holidays?|poya|working\s+hours?|opening\s+hours?|post\s+office\s+hours?|closed\s+today|open\s+today)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val NEWS_KEYWORD = Regex(
        """\b(news|alerts?|guides?|circulars?|updates?|notices?|blog|articles?)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val HOUR24_KEYWORD = Regex("""\b(24\s*h(ou)?rs?|24/7|open\s+24|night\s+post)\b""", RegexOption.IGNORE_CASE)
    private val DIRECTORY_EXACT = Regex("""^(post\s*codes?|zip\s*codes?|directory|post\s*offices?|all\s+offices?)$""", RegexOption.IGNORE_CASE)
    private val PARTIAL_TRACKING = Regex("""^[A-Z]{2}\d{5,14}[A-Z]?$""")
    private val BARE_NUMBER = Regex("""^\d{1,3}(\.\d)?$""")
    private val NON_ALPHA = Regex("[^a-z]")
    private val NON_ALNUM = Regex("[^a-z0-9]")
    private val SPACES = Regex("\\s+")

    private val STOP_WORDS = setOf(
        "to", "for", "in", "of", "post", "office", "postage", "rate", "rates", "price", "prices",
        "cost", "send", "shipping", "mail", "air", "sea", "ems", "parcel", "letter", "packet",
        "item", "weight", "kg", "kgs", "kilo", "kilos", "g", "gm", "gms", "gram", "grams",
        "cod", "rs", "lkr", "usd", "fee", "fees", "tariff", "tariffs", "calculator", "calculate",
        "island", "islands", "bay", "town", "road", "fort", "garden", "gardens", "estate",
        "junction", "street", "colony", "north", "south", "east", "west", "new", "old",
        "city", "bazaar", "market", "hospital", "courts", "station", "camp", "branch", "main", "sub",
    )

    private val SHORT_ALIASES = setOf("uk", "usa", "us", "uae", "aus", "nz", "hk", "sg", "ksa")

    private val SRI_LANKAN_PLACE_COUNTRY_EXCEPTIONS = setOf(
        "chinabay", "newzealandfarm", "scotlandestate", "karachchi", "karachi",
    )

    private val CONTEXTUAL_FOREIGN_CITY_ALIASES = mapOf(
        "karachi" to "PK",
        "male" to "MV",
    )

    private val COUNTRY_ALIASES = mapOf(
        "taiwan" to "TW", "thaiwan" to "TW", "thiwan" to "TW", "taipei" to "TW",
        "uk" to "GB", "britain" to "GB", "greatbritain" to "GB", "england" to "GB",
        "scotland" to "GB", "wales" to "GB", "london" to "GB", "unitedkingdom" to "GB",
        "usa" to "US", "us" to "US", "america" to "US", "unitedstates" to "US", "newyork" to "US", "california" to "US",
        "uae" to "AE", "dubai" to "AE", "abudhabi" to "AE", "sharjah" to "AE", "emirates" to "AE",
        "aus" to "AU", "aussie" to "AU", "astralia" to "AU", "austrailia" to "AU", "sydney" to "AU", "melbourne" to "AU",
        "nz" to "NZ", "newzealand" to "NZ", "auckland" to "NZ",
        "korea" to "KR", "southkorea" to "KR", "seoul" to "KR",
        "japan" to "JP", "jappan" to "JP", "tokyo" to "JP", "osaka" to "JP",
        "china" to "CN", "beijing" to "CN", "shanghai" to "CN",
        "hongkong" to "HK", "hk" to "HK",
        "singapore" to "SG", "singapoor" to "SG", "singapor" to "SG", "sg" to "SG",
        "malaysia" to "MY", "malasiya" to "MY", "malayasia" to "MY", "kualalumpur" to "MY",
        "thailand" to "TH", "tailand" to "TH", "bangkok" to "TH",
        "philippines" to "PH", "philipines" to "PH", "phillipines" to "PH", "manila" to "PH",
        "indonesia" to "ID", "jakarta" to "ID", "vietnam" to "VN",
        "india" to "IN", "chennai" to "IN", "mumbai" to "IN", "delhi" to "IN",
        "maldives" to "MV", "bangladesh" to "BD", "dhaka" to "BD",
        "pakistan" to "PK", "nepal" to "NP", "kathmandu" to "NP",
        "saudi" to "SA", "saudiarabia" to "SA", "riyadh" to "SA", "jeddah" to "SA", "ksa" to "SA",
        "qatar" to "QA", "quatar" to "QA", "doha" to "QA",
        "kuwait" to "KW", "oman" to "OM", "muscat" to "OM", "bahrain" to "BH",
        "jordan" to "JO", "lebanon" to "LB", "israel" to "IL", "egypt" to "EG", "cairo" to "EG",
        "canada" to "CA", "caneda" to "CA", "toronto" to "CA", "vancouver" to "CA",
        "germany" to "DE", "deutschland" to "DE", "berlin" to "DE",
        "france" to "FR", "paris" to "FR", "italy" to "IT", "rome" to "IT", "milan" to "IT",
        "netherlands" to "NL", "holland" to "NL", "amsterdam" to "NL",
        "switzerland" to "CH", "swiss" to "CH", "zurich" to "CH",
        "sweden" to "SE", "norway" to "NO", "denmark" to "DK", "finland" to "FI",
        "spain" to "ES", "madrid" to "ES", "portugal" to "PT", "poland" to "PL",
        "austria" to "AT", "belgium" to "BE", "ireland" to "IE", "dublin" to "IE",
        "greece" to "GR", "cyprus" to "CY", "turkey" to "TR", "turkiye" to "TR", "istanbul" to "TR",
        "russia" to "RU", "moscow" to "RU", "ukraine" to "UA", "brazil" to "BR",
        "southafrica" to "ZA", "kenya" to "KE",
    )

    private data class CountryMatch(
        val country: EmsCountry,
        val matchedToken: String,
        val isFuzzy: Boolean,
    )

    private fun normalizePhonetic(word: String): String {
        val clean = word.lowercase().replace(NON_ALPHA, "").replaceFirst(Regex("^thai"), "tai").replace("ph", "f")
        val sb = StringBuilder(clean.length)
        var prev = '\u0000'
        for (ch in clean) {
            if (ch != prev) {
                sb.append(ch)
                prev = ch
            }
        }
        return sb.toString()
    }

    private fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        val la = a.length
        val lb = b.length
        if (abs(la - lb) > 3) return 99
        val dp = Array(la + 1) { IntArray(lb + 1) }
        for (i in 0..la) dp[i][0] = i
        for (j in 0..lb) dp[0][j] = j
        for (i in 1..la) {
            for (j in 1..lb) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = min(best, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = best
            }
        }
        return dp[la][lb]
    }

    fun extractWeight(rawQuery: String): Pair<Int?, String> {
        val m = WEIGHT_REGEX.find(rawQuery) ?: return null to rawQuery
        val num = m.groupValues[1].toDoubleOrNull() ?: return null to rawQuery
        if (num <= 0.0) return null to rawQuery
        val unit = m.groupValues[2].lowercase()
        val isKg = unit.startsWith("k") || unit.contains("කි") || unit.contains("கி")
        val grams = (if (isKg) num * 1000.0 else num).toInt().coerceIn(10, 40000)
        val cleaned = rawQuery.replace(m.value, " ").replace(SPACES, " ").trim()
        return grams to cleaned
    }

    private fun matchCountry(
        queryText: String,
        bundle: RatesAssetBundle,
        hasRateContext: Boolean = false,
    ): CountryMatch? {
        val trimmed = queryText.trim()
        if (trimmed.length < 2) return null
        val lowerFull = trimmed.lowercase()
        val collapsed = lowerFull.replace(NON_ALNUM, "")

        // Guard Sri Lankan towns/estates that contain a foreign country/city name
        if (!hasRateContext && SRI_LANKAN_PLACE_COUNTRY_EXCEPTIONS.any { collapsed == it || collapsed.contains(it) }) {
            return null
        }

        // Check Sinhala / Tamil localized country names
        for ((code, siName) in RatesEngine.COUNTRY_NAMES_SI) {
            if (trimmed.contains(siName)) {
                bundle.emsCountries.firstOrNull { it.code == code }?.let { return CountryMatch(it, siName, false) }
            }
        }
        for ((code, taName) in RatesEngine.COUNTRY_NAMES_TA) {
            if (trimmed.contains(taName)) {
                bundle.emsCountries.firstOrNull { it.code == code }?.let { return CountryMatch(it, taName, false) }
            }
        }

        if (hasRateContext) {
            CONTEXTUAL_FOREIGN_CITY_ALIASES[collapsed]?.let { code ->
                bundle.emsCountries.firstOrNull { it.code == code }?.let { return CountryMatch(it, trimmed, false) }
            }
        }

        COUNTRY_ALIASES[collapsed]?.let { code ->
            val country = bundle.emsCountries.firstOrNull { it.code == code }
            if (country != null) {
                val exact = country.name.equals(trimmed, ignoreCase = true)
                val isFuzzy = !exact && collapsed.length >= 4 && collapsed !in SHORT_ALIASES
                return CountryMatch(country, trimmed, isFuzzy)
            }
        }

        for (c in bundle.emsCountries) {
            val cLower = c.name.lowercase()
            if (lowerFull == cLower) {
                return CountryMatch(c, c.name, false)
            }
            val idx = lowerFull.indexOf(cLower)
            if (idx != -1) {
                val before = if (idx > 0) lowerFull[idx - 1] else ' '
                val after = if (idx + cLower.length < lowerFull.length) lowerFull[idx + cLower.length] else ' '
                if (!before.isLetter() && !after.isLetter()) {
                    return CountryMatch(c, c.name, false)
                }
            }
        }

        val tokens = trimmed.split(SPACES).filter { it.isNotEmpty() }
        for (rawTok in tokens) {
            val clean = rawTok.lowercase().replace(NON_ALPHA, "")
            if (clean.isEmpty() || clean in STOP_WORDS) continue

            COUNTRY_ALIASES[clean]?.let { code ->
                val country = bundle.emsCountries.firstOrNull { it.code == code }
                if (country != null) {
                    val exact = country.name.equals(clean, ignoreCase = true)
                    return CountryMatch(country, rawTok, !exact && clean !in SHORT_ALIASES)
                }
            }

            if (clean.length >= 4) {
                val prefixHit = bundle.emsCountries.firstOrNull { it.name.lowercase().startsWith(clean) }
                if (prefixHit != null) return CountryMatch(prefixHit, rawTok, false)
            }

            if (clean.length >= 5) {
                val phonetic = normalizePhonetic(clean)
                var bestCountry: EmsCountry? = null
                var bestDist = 99
                for (c in bundle.emsCountries) {
                    for (cwRaw in c.name.lowercase().split(SPACES)) {
                        val cw = cwRaw.replace(NON_ALPHA, "")
                        if (cw.length < 4) continue
                        if (normalizePhonetic(cw) == phonetic) {
                            return CountryMatch(c, rawTok, cw != clean)
                        }
                        val d = editDistance(clean, cw)
                        val maxAllowed = if (cw.length >= 7) 2 else 1
                        if (d <= maxAllowed && d < bestDist) {
                            bestDist = d
                            bestCountry = c
                        }
                    }
                }
                if (bestCountry != null) return CountryMatch(bestCountry, rawTok, true)
            }
        }
        return null
    }

    fun shouldSuppressOfficeMatches(intent: NativeSmartIntent?): Boolean = when (intent) {
        null -> false
        is NativeSmartIntent.Tracking -> true
        is NativeSmartIntent.Cod -> true
        is NativeSmartIntent.Tool -> true
        is NativeSmartIntent.International -> intent.hasExplicitWeight || intent.quotes.isNotEmpty()
        is NativeSmartIntent.Domestic -> true
    }

    fun parseIntent(
        rawQuery: String,
        ratesEngine: RatesEngine,
        locale: String = "en",
        overrideWeightGrams: Int? = null,
        overrideCodAmount: Int? = null,
    ): NativeSmartIntent? {
        val trimmed = rawQuery.trim()
        if (trimmed.length < 2) return null

        // Pure 5-digit Sri Lankan postcodes always default to post-office lookup
        if (PURE_POSTCODE.matches(trimmed)) return null

        // 0. Tracking barcode(s)
        if (trimmed.length >= 8) {
            val codes = BarcodeClassifier.parseBarcodes(trimmed)
            if (codes.isNotEmpty()) {
                val detect = BarcodeClassifier.getLiveAutoDetect(codes, trimmed)
                return NativeSmartIntent.Tracking(
                    barcodes = codes,
                    primaryCode = codes.first(),
                    carrierBadge = detect.pill,
                    carrierTone = detect.tone,
                    hint = detect.hint,
                )
            }
        }

        val bundle = ratesEngine.getBundleSync()
        val (parsedWeight, cleaned) = extractWeight(trimmed)
        val hasExplicitWeight = parsedWeight != null
        val lower = trimmed.lowercase()

        // 1. COD intent ("cod", "cod 5000", "cod 1kg", "cash on delivery")
        val isCod = COD_WORD.containsMatchIn(lower) ||
            lower.contains("cash on delivery") ||
            lower.contains("භාණ්ඩ ලැබීමේදී") ||
            lower.contains("பெறும்போது பணம்")
        if (isCod && bundle != null) {
            val w = overrideWeightGrams ?: parsedWeight ?: 250
            val rawAmt = COD_AMOUNT_REGEX.find(cleaned)?.groupValues?.get(1)?.replace(",", "")
            val amtFromText = rawAmt?.toLongOrNull()?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt()
            val hasExplicitAmount = overrideCodAmount != null || amtFromText != null
            val amount = overrideCodAmount ?: amtFromText ?: 2500
            val quote = ratesEngine.calculateCod(bundle, w, amount)
            return NativeSmartIntent.Cod(
                weightGrams = w,
                hasExplicitWeight = hasExplicitWeight,
                codAmount = amount,
                hasExplicitAmount = hasExplicitAmount,
                quote = quote,
            )
        }

        // 2. International Country intent (matches web: 250g default, Cheapest Air + EMS Express + Best Sea Mail!)
        if (bundle != null) {
            val hasRateContext = hasExplicitWeight || RATE_KEYWORD.containsMatchIn(lower) || INTL_KEYWORD.containsMatchIn(lower)
            val cm = matchCountry(cleaned.ifEmpty { trimmed }, bundle, hasRateContext)
            if (cm != null) {
                val w = overrideWeightGrams ?: parsedWeight ?: 250
                val wantsSea = SEA_WORD.containsMatchIn(lower)
                val all = ratesEngine.calculateAllInternational(bundle, cm.country, w, false)
                val valid = all.filter { it.available && it.result.error == null && !it.result.exceedsMaxWeight && it.result.totalCost > 0 }
                val cheapestOverall = valid.minOfOrNull { it.result.totalCost }

                val airQuotes = valid.filter { it.service.transport == "air" }
                val seaQuotes = valid.filter { it.service.transport == "sea" }

                val picked = ArrayList<SmartQuoteChip>(3)
                fun addQuote(q: InternationalServiceQuote?) {
                    if (q == null || picked.any { it.serviceId == q.service.id }) return
                    picked.add(
                        SmartQuoteChip(
                            serviceId = q.service.id,
                            shortName = q.service.shortName,
                            transport = q.service.transport,
                            totalLkr = q.result.totalCost,
                            isCheapest = cheapestOverall != null && q.result.totalCost == cheapestOverall && valid.size > 1,
                        ),
                    )
                }

                // Slot 1: Cheapest Air (Air Letter / Printed Matter / U-Packet / Air Parcel)
                addQuote(airQuotes.minByOrNull { it.result.totalCost })
                // Slot 2: EMS Express (or 2nd air option)
                addQuote(airQuotes.firstOrNull { it.service.id == "ems" } ?: airQuotes.getOrNull(1))
                // Slot 3: Best Sea Mail (or 3rd air option)
                addQuote(seaQuotes.minByOrNull { it.result.totalCost } ?: airQuotes.getOrNull(2))

                val group = cm.country.group ?: "—"
                return NativeSmartIntent.International(
                    countryCode = cm.country.code,
                    countryName = cm.country.name,
                    groupLabel = "Group $group · ${cm.country.code}",
                    matchedToken = cm.matchedToken,
                    isFuzzyMatch = cm.isFuzzy,
                    weightGrams = w,
                    hasExplicitWeight = hasExplicitWeight,
                    transport = if (wantsSea) "sea" else "air",
                    quotes = picked,
                )
            }
        }

        // 3. Domestic / Local Rate intent ("local", "postal rates local", "500g letter", "2kg parcel", "slp courier")
        //    Guard against tracking phrases like "track parcel" or "parcel status" when no weight/rate is specified.
        val isTrackPhraseWithoutWeight = !hasExplicitWeight &&
            !RATE_KEYWORD.containsMatchIn(lower) &&
            (TRACK_KEYWORD.containsMatchIn(lower) || lower.contains("ලුහුබැඳ") || lower.contains("கண்காணி"))
        val hasDomKw = !isTrackPhraseWithoutWeight && DOMESTIC_KEYWORD.containsMatchIn(lower)
        if ((hasExplicitWeight || hasDomKw) && bundle != null) {
            val w = overrideWeightGrams ?: parsedWeight ?: if (lower.contains("parcel") || lower.contains("courier") || lower.contains("slp")) 1000 else 50
            val registered = REG_WORD.containsMatchIn(lower)
            val pref = when {
                lower.contains("courier") || lower.contains("slp") || lower.contains("speed") -> "courier"
                lower.contains("parcel") || w > 2000 -> "parcel"
                lower.contains("open") || lower.contains("printed") -> "open_article"
                lower.contains("postcard") -> "postcard"
                lower.contains("newspaper") -> "newspaper"
                else -> "letter"
            }
            val validDom = ratesEngine.calculateAllDomestic(bundle, w, registered, false)
                .filter { it.result.error == null && !it.result.exceedsMaxWeight && it.result.totalCost > 0 }
            val cheapest = validDom.minOfOrNull { it.result.totalCost }
            val chips = validDom.take(4).map { q ->
                SmartQuoteChip(
                    serviceId = q.service.id,
                    shortName = q.service.shortName.ifBlank { q.service.name },
                    transport = null,
                    totalLkr = q.result.totalCost,
                    isCheapest = cheapest != null && q.result.totalCost == cheapest && validDom.size > 1,
                )
            }
            return NativeSmartIntent.Domestic(
                weightGrams = w,
                hasExplicitWeight = hasExplicitWeight,
                registered = registered,
                preferredServiceId = pref,
                quotes = chips,
            )
        }

        // 4. Smart Postal Tool & General Keywords ("rates", "postage", "ems", "international", "track", "holidays", "news", "24h")
        if (INTL_KEYWORD.containsMatchIn(lower) || lower.contains("විදේශ") || lower.contains("வெளிநாட்டு")) {
            return NativeSmartIntent.Tool(
                toolId = "international",
                badge = "INTERNATIONAL",
                title = "Overseas & EMS Postage Rates",
                subtitle = "Type any country + weight (e.g. UK 500g, USA 1kg, Taiwan 5kg) or pick a destination:",
                tone = "blue",
                primaryLabel = "Open International Calculator",
                primaryTarget = "calc:intl",
                quickActions = listOf(
                    SmartToolAction("🇬🇧 UK 500g", "blue", "query:UK 500g"),
                    SmartToolAction("🇺🇸 USA 1kg", "blue", "query:USA 1kg"),
                    SmartToolAction("🇦🇺 Australia", "blue", "query:Australia 1kg"),
                    SmartToolAction("🇹🇼 Taiwan 5kg", "blue", "query:Taiwan 5kg"),
                ),
            )
        }

        if (RATE_KEYWORD.containsMatchIn(lower) || lower.contains("ගාස්තු") || lower.contains("கட்டணம்")) {
            return NativeSmartIntent.Tool(
                toolId = "rates",
                badge = "2026 TARIFF",
                title = "Sri Lanka Post Postage Rates",
                subtitle = "Choose a calculator below or type a destination & weight (e.g. UK 500g, COD 5000 1kg).",
                tone = "red",
                primaryLabel = "Open 2026 Postage Calculator",
                primaryTarget = "calc:intl",
                quickActions = listOf(
                    SmartToolAction("International", "blue", "calc:intl"),
                    SmartToolAction("COD Charges", "green", "calc:cod"),
                    SmartToolAction("Local Post", "yellow", "calc:local"),
                ),
            )
        }

        if (TRACK_KEYWORD.containsMatchIn(lower) || lower.contains("ලුහුබැඳ") || lower.contains("கண்காணி")) {
            return NativeSmartIntent.Tool(
                toolId = "track",
                badge = "TRACKING",
                title = "Track COD, SLP & UPU Parcels",
                subtitle = "Paste a tracking barcode (e.g. BD070817564LK) or scan your receipt slip with camera.",
                tone = "red",
                primaryLabel = "Open Parcel Tracker",
                primaryTarget = "track",
                quickActions = listOf(
                    SmartToolAction("Scan Slip", "yellow", "scan"),
                    SmartToolAction("Try COD", "green", "query:BD070817564LK"),
                    SmartToolAction("Try SLP", "red", "query:NA055922175LK"),
                ),
            )
        }

        if (HOLIDAY_KEYWORD.containsMatchIn(lower) || lower.contains("නිවාඩු") || lower.contains("පෝය") || lower.contains("விடுமுறை")) {
            val hol = HolidaysEngine.getUpcomingHoliday(locale)
            val holSub = if (hol.isTodayHoliday) {
                "Today is a Postal Holiday: ${hol.todayName}. Main 24-hour counters may operate reduced hours."
            } else {
                val next = hol.nextHolidayName?.let { "Next holiday: $it (${hol.nextHolidayDate})." } ?: ""
                "Normal Sri Lanka Post operations today. $next"
            }
            return NativeSmartIntent.Tool(
                toolId = "holidays",
                badge = "HOLIDAYS",
                title = "Postal Holidays & Counter Hours",
                subtitle = holSub,
                tone = "yellow",
                primaryLabel = "View Postal News & Holiday Ticker",
                primaryTarget = "news",
                quickActions = listOf(
                    SmartToolAction("News & Holidays", "yellow", "news"),
                    SmartToolAction("Browse Offices", "neutral", "browse"),
                ),
            )
        }

        if (NEWS_KEYWORD.containsMatchIn(lower) || lower.contains("පුවත්") || lower.contains("செய்திகள்")) {
            return NativeSmartIntent.Tool(
                toolId = "news",
                badge = "NEWS",
                title = "Postal News, Alerts & Guides",
                subtitle = "2026 tariff revisions, COD seller guides, postcode explainers, and service notices.",
                tone = "red",
                primaryLabel = "Open Postal News & Guides",
                primaryTarget = "news",
                quickActions = listOf(
                    SmartToolAction("All Guides & Alerts", "red", "news"),
                ),
            )
        }

        if (HOUR24_KEYWORD.containsMatchIn(lower)) {
            return NativeSmartIntent.Tool(
                toolId = "directory_24h",
                badge = "24-HOUR",
                title = "24-Hour Sri Lanka Post Offices",
                subtitle = "Browse Main Post Offices with round-the-clock counter and courier service.",
                tone = "blue",
                primaryLabel = "Show 24-Hour Post Offices",
                primaryTarget = "browse:24h",
                quickActions = listOf(
                    SmartToolAction("Colombo GPO", "neutral", "query:Colombo GPO"),
                    SmartToolAction("Kandy", "neutral", "query:Kandy"),
                ),
            )
        }

        if (DIRECTORY_EXACT.matches(lower)) {
            return NativeSmartIntent.Tool(
                toolId = "directory",
                badge = "4,036 OFFICES",
                title = "Post Office & Postcode Directory",
                subtitle = "Type any town, village, division, or 5-digit postcode (e.g. Nuwara Eliya, 22200, Galle).",
                tone = "red",
                primaryLabel = "Browse All 4,036 Offices",
                primaryTarget = "browse",
                quickActions = listOf(
                    SmartToolAction("Colombo GPO", "neutral", "query:Colombo GPO"),
                    SmartToolAction("Kandy", "neutral", "query:Kandy"),
                    SmartToolAction("Galle", "neutral", "query:Galle"),
                    SmartToolAction("Nuwara Eliya", "neutral", "query:Nuwara Eliya"),
                ),
            )
        }

        return null
    }

    /**
     * Generates contextual next-word / quick-complete tappable chips right under the input row.
     */
    fun predictChips(
        rawQuery: String,
        intent: NativeSmartIntent?,
    ): List<SmartPredictChip> {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Partial tracking code -> complete "LK"
        val upperClean = trimmed.uppercase().replace(Regex("[^A-Z0-9]"), "")
        if (intent !is NativeSmartIntent.Tracking && PARTIAL_TRACKING.matches(upperClean)) {
            val suffix = if (upperClean.endsWith("L")) "K" else "LK"
            val completed = "$upperClean$suffix"
            return listOf(SmartPredictChip("lk", completed, "Complete", append = false, value = completed, primary = true))
        }

        // Bare number (1..3 digits, never 5-digit postcode) -> quick weight & country chips
        if (BARE_NUMBER.matches(trimmed)) {
            val n = trimmed.toDoubleOrNull() ?: 0.0
            if (n > 0) {
                return if (n <= 30) {
                    listOf(
                        SmartPredictChip("kg", "${trimmed}kg", append = false, value = "${trimmed}kg", primary = true),
                        SmartPredictChip("g", "${trimmed}00g", append = false, value = "${trimmed}00g"),
                        SmartPredictChip("uk", "UK ${trimmed}kg", append = false, value = "UK ${trimmed}kg"),
                        SmartPredictChip("tw", "Taiwan ${trimmed}kg", append = false, value = "Taiwan ${trimmed}kg"),
                    )
                } else {
                    listOf(
                        SmartPredictChip("g", "${trimmed}g", append = false, value = "${trimmed}g", primary = true),
                        SmartPredictChip("let", "${trimmed}g letter", append = false, value = "${trimmed}g letter"),
                        SmartPredictChip("uk", "UK ${trimmed}g", append = false, value = "UK ${trimmed}g"),
                    )
                }
            }
        }

        val lower = trimmed.lowercase()
        val (parsedW, cleaned) = extractWeight(trimmed)

        return when (intent) {
            is NativeSmartIntent.Cod -> {
                val hasAmt = COD_AMOUNT_REGEX.containsMatchIn(cleaned)
                when {
                    !hasAmt && parsedW == null -> listOf(
                        SmartPredictChip("c5k", "5000", "LKR", append = true, value = "5000"),
                        SmartPredictChip("c25", "2500", "LKR", append = true, value = "2500"),
                        SmartPredictChip("c10k", "10000", "LKR", append = true, value = "10000"),
                        SmartPredictChip("c500g", "500g", append = true, value = "500g"),
                        SmartPredictChip("c1kg", "1kg", append = true, value = "1kg"),
                    )
                    !hasAmt -> listOf(
                        SmartPredictChip("ca1", "1500", "LKR", append = true, value = "1500"),
                        SmartPredictChip("ca2", "2500", "LKR", append = true, value = "2500"),
                        SmartPredictChip("ca5", "5000", "LKR", append = true, value = "5000"),
                        SmartPredictChip("ca10", "10000", "LKR", append = true, value = "10000"),
                    )
                    parsedW == null -> listOf(
                        SmartPredictChip("cw250", "250g", append = true, value = "250g"),
                        SmartPredictChip("cw500", "500g", append = true, value = "500g"),
                        SmartPredictChip("cw1k", "1kg", append = true, value = "1kg"),
                        SmartPredictChip("cw2k", "2kg", append = true, value = "2kg"),
                    )
                    else -> emptyList()
                }
            }
            is NativeSmartIntent.International -> {
                val hasTransport = lower.contains("ems") || lower.contains("sea") || lower.contains("air")
                if (!hasTransport) {
                    listOf(
                        SmartPredictChip("it-ems", "EMS", "Express", append = true, value = "EMS", primary = true),
                        SmartPredictChip("it-air", "Air Mail", append = true, value = "Air"),
                        SmartPredictChip("it-sea", "Sea Mail", append = true, value = "Sea"),
                    )
                } else emptyList()
            }
            is NativeSmartIntent.Domestic -> {
                if (!intent.registered) {
                    listOf(
                        SmartPredictChip("dt-reg", "Registered", "+Rs 60", append = true, value = "registered", primary = true),
                        SmartPredictChip("dt-slp", "SLP Courier", append = true, value = "SLP Courier"),
                        SmartPredictChip("dt-par", "Parcel", append = true, value = "parcel"),
                    )
                } else emptyList()
            }
            is NativeSmartIntent.Tool -> when (intent.toolId) {
                "rates" -> listOf(
                    SmartPredictChip("tr-uk", "UK 500g", "Intl", append = false, value = "UK 500g", primary = true),
                    SmartPredictChip("tr-usa", "USA 1kg", "Intl", append = false, value = "USA 1kg"),
                    SmartPredictChip("tr-cod", "COD 5000 1kg", "COD", append = false, value = "COD 5000 1kg"),
                    SmartPredictChip("tr-loc", "Local 500g", "Local", append = false, value = "Local 500g"),
                )
                "international" -> listOf(
                    SmartPredictChip("ti-uk", "UK 500g", append = false, value = "UK 500g", primary = true),
                    SmartPredictChip("ti-usa", "USA 1kg", append = false, value = "USA 1kg"),
                    SmartPredictChip("ti-au", "Australia 2kg", append = false, value = "Australia 2kg"),
                    SmartPredictChip("ti-ae", "Dubai 1kg", append = false, value = "Dubai 1kg"),
                )
                else -> emptyList()
            }
            else -> {
                if (lower.startsWith("rates") || lower.startsWith("postage")) {
                    listOf(
                        SmartPredictChip("fb-uk", "UK 500g", append = false, value = "UK 500g", primary = true),
                        SmartPredictChip("fb-cod", "COD 5000 1kg", append = false, value = "COD 5000 1kg"),
                        SmartPredictChip("fb-loc", "Local 500g", append = false, value = "Local 500g"),
                    )
                } else emptyList()
            }
        }
    }
}
