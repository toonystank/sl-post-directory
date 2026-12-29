package com.toonystank.slpostdirectory.data

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

@Immutable
data class PostageQuoteResult(
    val baseCost: Int = 0,
    val registrationFee: Int = 0,
    val arReceiptFee: Int = 0,
    val totalCost: Int = 0,
    val tierLabel: String = "",
    val maxWeight: Int? = null,
    val exceedsMaxWeight: Boolean = false,
    val error: String? = null,
)

@Immutable
data class DomesticServiceQuote(
    val service: PostalService,
    val result: PostageQuoteResult,
)

@Immutable
data class InternationalServiceQuote(
    val service: InternationalServiceMeta,
    val available: Boolean,
    val unavailableReason: String? = null,
    val shortUnavailableTag: String? = null,
    val result: PostageQuoteResult,
)

@Immutable
data class CodQuoteResult(
    val courierFee: Int = 0,
    val moneyOrderFee: Int = 0,
    val codServiceFee: Int = 50,
    val totalCost: Int = 0,
    val netRemittance: Int = 0,
    val tierLabel: String = "",
    val subPostOfficeWarning: Boolean = false,
    val error: String? = null,
)

@Immutable
data class ServiceTagline(
    val name: String,
    val shortName: String,
    val cardHint: String,
)

/**
 * Exact Kotlin port of Sri Lanka Post 2026 Tariff Calculator (src/lib/postage-rates.ts + calculator-ui.ts + country-search.ts)
 * with live /api/public/config rate-override synchronization and locale-safe formatting.
 */
class RatesEngine(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedBundle: RatesAssetBundle? = null

    @OptIn(ExperimentalSerializationApi::class)
    suspend fun loadBundle(prefs: AppPreferences? = null): RatesAssetBundle {
        cachedBundle?.let { return it }
        return withContext(Dispatchers.IO) {
            cachedBundle?.let { return@withContext it }
            val baseBundle = context.assets.open("rates_2026.json").buffered(8 * 1024).use { stream ->
                json.decodeFromStream<RatesAssetBundle>(stream)
            }
            val merged = prefs?.getCachedRateConfigJson()?.let { applyRateVariables(baseBundle, it) } ?: baseBundle
            cachedBundle = merged
            merged
        }
    }

    /**
     * Fetches live DB tariff overrides from /api/public/config so admin rate edits reflect on Android too.
     */
    suspend fun syncLiveConfig(baseUrl: String, prefs: AppPreferences): RatesAssetBundle {
        val current = loadBundle(prefs)
        return withContext(Dispatchers.IO) {
            runCatching {
                val url = "${baseUrl.trim().trimEnd('/')}/api/public/config"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "LankaPostAndroid/3.0")
                    .header("Accept", "application/json")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@runCatching current
                    val raw = res.body?.string() ?: return@runCatching current
                    val root = JSONObject(raw)
                    val varsArr = root.optJSONArray("rateVariables") ?: return@runCatching current
                    if (varsArr.length() == 0) return@runCatching current
                    val varsStr = varsArr.toString()
                    prefs.setCachedRateConfigJson(varsStr)
                    val updated = applyRateVariables(current, varsStr)
                    cachedBundle = updated
                    updated
                }
            }.getOrDefault(current)
        }
    }

    private fun applyRateVariables(base: RatesAssetBundle, varsJsonArray: String): RatesAssetBundle {
        return runCatching {
            val arr = org.json.JSONArray(varsJsonArray)
            var dom = base.domesticServices
            var zones = base.emsZones
            var countries = base.emsCountries
            var fees = base.extraFees
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val key = item.optString("key")
                val value = item.optString("value")
                if (value.isBlank()) continue
                runCatching {
                    when (key) {
                        "rates_domestic_services" -> {
                            val parsed = json.decodeFromString<List<PostalService>>(value)
                            if (parsed.isNotEmpty()) dom = parsed
                        }
                        "rates_ems_zones" -> {
                            val parsed = json.decodeFromString<List<EmsZone>>(value)
                            if (parsed.isNotEmpty()) zones = parsed
                        }
                        "rates_ems_countries" -> {
                            val parsed = json.decodeFromString<List<EmsCountry>>(value)
                            if (parsed.isNotEmpty()) countries = parsed
                        }
                        "rates_extra_fees" -> {
                            fees = json.decodeFromString<ExtraFees>(value)
                        }
                    }
                }
            }
            base.copy(
                domesticServices = dom,
                emsZones = zones,
                emsCountries = countries,
                extraFees = fees,
            )
        }.getOrDefault(base)
    }

    fun getBundleSync(): RatesAssetBundle? = cachedBundle

    private data class GroupRate(val base: Int, val step: Int)
    private data class GroupStepTable(
        val baseWeight: Int,
        val stepWeight: Int,
        val groups: Map<String, GroupRate>,
    )

    private val tdsGroupTiers: Map<String, List<WeightTier>> = mapOf(
        "A" to listOf(WeightTier(250, 1260), WeightTier(500, 2130), WeightTier(1000, 3900), WeightTier(2000, 7420)),
        "B" to listOf(WeightTier(250, 1380), WeightTier(500, 2380), WeightTier(1000, 4390), WeightTier(2000, 8410)),
        "C" to listOf(WeightTier(250, 1500), WeightTier(500, 2620), WeightTier(1000, 4860), WeightTier(2000, 9360)),
        "D" to listOf(WeightTier(250, 1620), WeightTier(500, 2865), WeightTier(1000, 5360), WeightTier(2000, 10350)),
        "E" to listOf(WeightTier(250, 1740), WeightTier(500, 3100), WeightTier(1000, 5830), WeightTier(2000, 11290)),
        "F" to listOf(WeightTier(250, 1860), WeightTier(500, 3340), WeightTier(1000, 6300), WeightTier(2000, 12240)),
        "G" to listOf(WeightTier(250, 2000), WeightTier(500, 3620), WeightTier(1000, 6870), WeightTier(2000, 13370)),
        "H" to listOf(WeightTier(250, 2570), WeightTier(500, 4765), WeightTier(1000, 9160), WeightTier(2000, 17950)),
    )

    private val groupStepTables: Map<String, GroupStepTable> = mapOf(
        "air_letter" to GroupStepTable(
            20, 10,
            mapOf(
                "A" to GroupRate(110, 35), "B" to GroupRate(120, 40), "C" to GroupRate(130, 40), "D" to GroupRate(140, 45),
                "E" to GroupRate(150, 50), "F" to GroupRate(160, 55), "G" to GroupRate(170, 60), "H" to GroupRate(210, 85),
            ),
        ),
        "air_printed" to GroupStepTable(
            20, 10,
            mapOf(
                "A" to GroupRate(105, 35), "B" to GroupRate(115, 40), "C" to GroupRate(120, 40), "D" to GroupRate(130, 45),
                "E" to GroupRate(140, 50), "F" to GroupRate(150, 55), "G" to GroupRate(160, 60), "H" to GroupRate(205, 85),
            ),
        ),
        "u_packet" to GroupStepTable(
            50, 50,
            mapOf(
                "A" to GroupRate(240, 170), "B" to GroupRate(260, 195), "C" to GroupRate(280, 215), "D" to GroupRate(300, 240),
                "E" to GroupRate(330, 260), "F" to GroupRate(350, 285), "G" to GroupRate(380, 310), "H" to GroupRate(480, 420),
            ),
        ),
        "air_parcel" to GroupStepTable(
            500, 500,
            mapOf(
                "A" to GroupRate(2600, 750), "B" to GroupRate(3100, 900), "C" to GroupRate(3500, 1050), "D" to GroupRate(3900, 1250),
                "E" to GroupRate(4400, 1450), "F" to GroupRate(4900, 1650), "G" to GroupRate(5400, 1850), "H" to GroupRate(6100, 2200),
            ),
        ),
        "sea_parcel" to GroupStepTable(
            1000, 1000,
            mapOf(
                "A" to GroupRate(2200, 600), "B" to GroupRate(2500, 700), "C" to GroupRate(2800, 800), "D" to GroupRate(3100, 900),
                "E" to GroupRate(3400, 1000), "F" to GroupRate(3700, 1100), "G" to GroupRate(4000, 1200), "H" to GroupRate(4400, 1350),
            ),
        ),
    )

    private val surfaceFixedTiers: Map<String, List<WeightTier>> = mapOf(
        "sea_letter" to listOf(
            WeightTier(20, 130), WeightTier(50, 240), WeightTier(100, 440),
            WeightTier(250, 1020), WeightTier(500, 1980), WeightTier(1000, 3920), WeightTier(2000, 7780),
        ),
        "sea_printed" to listOf(
            WeightTier(20, 120), WeightTier(50, 230), WeightTier(100, 410),
            WeightTier(250, 970), WeightTier(500, 1900), WeightTier(1000, 3760), WeightTier(2000, 7480),
        ),
    )

    fun formatWeight(grams: Int): String = when {
        grams <= 0 -> "0g"
        grams >= 1000 -> {
            val kg = grams / 1000.0
            if (grams % 1000 == 0) "${grams / 1000}kg"
            else "${String.format(Locale.US, "%.2f", kg).trimEnd('0').trimEnd('.')}kg"
        }
        else -> "${grams}g"
    }

    fun formatMoney(lkr: Int, currency: String, lkrPerUsd: Double, plus: Boolean = false): String {
        val prefix = if (plus) "+" else ""
        return if (currency == "USD") {
            val usd = lkr / lkrPerUsd.coerceAtLeast(1.0)
            "$prefix$${String.format(Locale.US, "%,.2f", usd)}"
        } else {
            "${prefix}Rs. ${String.format(Locale.US, "%,d", lkr)}"
        }
    }

    /** Matches src/lib/calculator-ui.ts stepWeight curve. */
    fun stepWeight(currentGrams: Int, up: Boolean, minG: Int = 10, maxG: Int = 40000): Int {
        val delta = when {
            currentGrams < 100 -> 10
            currentGrams < 500 -> 50
            currentGrams < 2000 -> 250
            else -> 500
        }
        val next = if (up) currentGrams + delta else currentGrams - delta
        return next.coerceIn(minG, maxG)
    }

    /** Matches src/lib/calculator-ui.ts stepCodAmount progressive curve. */
    fun stepCodAmount(currentAmount: Int, up: Boolean, minAmt: Int = 500, maxAmt: Int = 100000): Int {
        val delta = when {
            currentAmount < 5000 -> 500
            currentAmount < 25000 -> 1000
            else -> 5000
        }
        val next = if (up) currentAmount + delta else currentAmount - delta
        return next.coerceIn(minAmt, maxAmt)
    }

    /** Concise localized service hints matching Web's getServiceTagline(). */
    fun getServiceTagline(serviceId: String, locale: String, fallbackName: String = ""): ServiceTagline {
        val en = when (serviceId) {
            "ems" -> ServiceTagline("EMS Express", "EMS Express", "Express priority courier")
            "air_parcel" -> ServiceTagline("Air Parcel", "Air Parcel", "Standard air parcel")
            "air_letter" -> ServiceTagline("Air Letter", "Air Letter", "Standard airmail letter")
            "air_printed" -> ServiceTagline("Printed Matter", "Printed Matter", "Books & brochures")
            "u_packet" -> ServiceTagline("U-Packet", "U-Packet", "Tracked small packet")
            "tds" -> ServiceTagline("TDS Tracked", "TDS Tracked", "Priority tracked delivery")
            "sea_parcel" -> ServiceTagline("Sea Parcel", "Sea Parcel", "Economy sea parcel")
            "sea_letter" -> ServiceTagline("Sea Letter", "Sea Letter", "Economy surface letter")
            "sea_printed" -> ServiceTagline("Sea Printed", "Sea Printed", "Surface books & papers")
            "letter" -> ServiceTagline("Ordinary Letter", "Letter", "Sealed domestic mail")
            "open_article" -> ServiceTagline("Open Article", "Open Mail", "Printed matter & cards")
            "parcel" -> ServiceTagline("Domestic Parcel", "Parcel", "Islandwide parcel post")
            "courier", "speed_post" -> ServiceTagline("SLP Courier", "SLP Courier", "Tracked Speed Post")
            "state" -> ServiceTagline("State Service", "State Mail", "Official govt. mail")
            "newspaper" -> ServiceTagline("Newspaper", "Newspaper", "Registered press rate")
            "postcard" -> ServiceTagline("Postcard", "Postcard", "Flat-rate local card")
            "cod" -> ServiceTagline("Cash on Delivery", "COD", "SLP Courier + PMT")
            else -> ServiceTagline(fallbackName.ifBlank { serviceId }, fallbackName.ifBlank { serviceId }, "Sri Lanka Post")
        }
        if (locale == "si") {
            return when (serviceId) {
                "ems" -> ServiceTagline("EMS සීඝ්‍ර තැපැල්", "EMS සීඝ්‍ර", "වේගවත් විදේශ කුරියර්")
                "air_parcel" -> ServiceTagline("ගුවන් පාර්සල්", "ගුවන් පාර්සල්", "සාමාන්‍ය ගුවන් පාර්සල්")
                "air_letter" -> ServiceTagline("ගුවන් ලිපි", "ගුවන් ලිපි", "සාමාන්‍ය ගුවන් ලිපිය")
                "air_printed" -> ServiceTagline("මුද්‍රිත පත්‍රිකා", "මුද්‍රිත පත්‍රිකා", "පොත් සහ ප්‍රකාශන")
                "u_packet" -> ServiceTagline("U-පැකට්", "U-පැකට්", "ලුහුබැඳිය හැකි කුඩා පැකට්")
                "tds" -> ServiceTagline("TDS සේවාව", "TDS සේවාව", "ප්‍රමුඛතා ලුහුබැඳීම්")
                "sea_parcel" -> ServiceTagline("මුහුදු පාර්සල්", "මුහුදු පාර්සල්", "ලාභදායී මුහුදු පාර්සල්")
                "sea_letter" -> ServiceTagline("මුහුදු ලිපි", "මුහුදු ලිපි", "මුහුදු මගින් ලිපි")
                "sea_printed" -> ServiceTagline("මුහුදු මුද්‍රිත", "මුහුදු මුද්‍රිත", "මුහුදු පොත් සහ පත්‍රිකා")
                "letter" -> ServiceTagline("සාමාන්‍ය ලිපි", "ලිපි", "මුද්‍රා තැබූ දේශීය ලිපි")
                "open_article" -> ServiceTagline("විවෘත ලිපි", "විවෘත ලිපි", "මුද්‍රිත පත්‍රිකා සහ කාඩ්")
                "parcel" -> ServiceTagline("දේශීය පාර්සල්", "පාර්සල්", "දිවයින පුරා පාර්සල්")
                "courier", "speed_post" -> ServiceTagline("SLP කුරියර්", "SLP කුරියර්", "වේගවත් ලුහුබැඳීම් තැපැල්")
                "state" -> ServiceTagline("රාජ්‍ය සේවා", "රාජ්‍ය සේවා", "රජයේ නිල ලිපි")
                "newspaper" -> ServiceTagline("පුවත්පත්", "පුවත්පත්", "ලියාපදිංචි පුවත්පත්")
                "postcard" -> ServiceTagline("තැපැල්පත්", "තැපැල්පත්", "ස්ථාවර ගාස්තු කාඩ්පත")
                "cod" -> ServiceTagline("COD සේවාව", "COD", "SLP කුරියර් + PMT")
                else -> en
            }
        }
        if (locale == "ta") {
            return when (serviceId) {
                "ems" -> ServiceTagline("EMS விரைவு", "EMS விரைவு", "விரைவு சர்வதேச கூரியர்")
                "air_parcel" -> ServiceTagline("வான் பொதி", "வான் பொதி", "சாதாரண வான் பொதி")
                "air_letter" -> ServiceTagline("வான் கடிதம்", "வான் கடிதம்", "சாதாரண வான் கடிதம்")
                "air_printed" -> ServiceTagline("அச்சுப் பொருள்", "அச்சுப் பொருள்", "புத்தகங்கள் & வெளியீடு")
                "u_packet" -> ServiceTagline("U-பாக்கெட்", "U-பாக்கெட்", "கண்காணிப்பு சிறு பொதி")
                "tds" -> ServiceTagline("TDS சேவை", "TDS சேவை", "முன்னுரிமை கண்காணிப்பு")
                "sea_parcel" -> ServiceTagline("கடல் பொதி", "கடல் பொதி", "சிக்கன கடல் பொதி")
                "sea_letter" -> ServiceTagline("கடல் கடிதம்", "கடல் கடிதம்", "கடல் வழி கடிதம்")
                "sea_printed" -> ServiceTagline("கடல் அச்சு", "கடல் அச்சு", "கடல் புத்தகங்கள்")
                "letter" -> ServiceTagline("சாதாரண கடிதம்", "கடிதம்", "உள்நாட்டுக் கடிதம்")
                "open_article" -> ServiceTagline("திறந்த அஞ்சல்", "திறந்த அஞ்சல்", "அச்சு & வாழ்த்து அட்டை")
                "parcel" -> ServiceTagline("உள்நாட்டு பொதி", "பொதி", "தீவு முழுதும் பொதி")
                "courier", "speed_post" -> ServiceTagline("SLP கூரியர்", "SLP கூரியர்", "விரைவு தபால் சேவை")
                "state" -> ServiceTagline("அரச சேவை", "அரச சேவை", "அரச உத்தியோகபூர்வ அஞ்சல்")
                "newspaper" -> ServiceTagline("செய்தித்தாள்", "செய்தித்தாள்", "பதிவு செய்தித்தாள்")
                "postcard" -> ServiceTagline("அஞ்சல் அட்டை", "அஞ்சல் அட்டை", "நிலையான கட்டண அட்டை")
                "cod" -> ServiceTagline("COD சேவை", "COD", "SLP கூரியர் + PMT")
                else -> en
            }
        }
        return en
    }

    fun getLocalizedCountryName(code: String, fallbackName: String, locale: String): String {
        if (locale == "en") return fallbackName
        val map = if (locale == "si") COUNTRY_NAMES_SI else COUNTRY_NAMES_TA
        return map[code.uppercase(Locale.US)] ?: fallbackName
    }

    /**
     * Ranked country search matching src/lib/country-search.ts:
     * exact ISO/name, exact alias, prefix, word-start, localized SI/TA, and Levenshtein typo tolerance.
     */
    fun searchCountries(countries: List<EmsCountry>, rawQuery: String, locale: String): List<EmsCountry> {
        val q = rawQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) return countries.sortedBy { it.name }
        val qCompact = q.replace(Regex("[^a-z0-9]"), "")

        val scored = ArrayList<Pair<EmsCountry, Int>>()
        for (c in countries) {
            val nameL = c.name.lowercase(Locale.US)
            val codeL = c.code.lowercase(Locale.US)
            val locName = getLocalizedCountryName(c.code, c.name, locale).lowercase(Locale.US)
            val siName = (COUNTRY_NAMES_SI[c.code] ?: "").lowercase(Locale.US)
            val taName = (COUNTRY_NAMES_TA[c.code] ?: "").lowercase(Locale.US)
            val aliases = COUNTRY_SEARCH_ALIASES[c.code].orEmpty()

            var score = 0
            when {
                codeL == q || nameL == q || locName == q -> score = 100
                aliases.any { it == q || it == qCompact } -> score = 95
                nameL.startsWith(q) || locName.startsWith(q) -> score = 90
                nameL.split(' ').any { it.startsWith(q) } -> score = 82
                aliases.any { it.startsWith(q) || (qCompact.length >= 2 && it.startsWith(qCompact)) } -> score = 75
                nameL.contains(q) || siName.contains(q) || taName.contains(q) -> score = 65
                qCompact.length >= 3 && nameL.replace(" ", "").contains(qCompact) -> score = 60
                qCompact.length >= 4 -> {
                    val dist = countryEditDist(qCompact, nameL.replace(" ", ""))
                    if (dist <= 1) score = 50 else if (dist == 2 && nameL.length >= 6) score = 40
                }
            }
            if (score > 0) scored.add(c to score)
        }
        return scored.sortedWith(compareByDescending<Pair<EmsCountry, Int>> { it.second }.thenBy { it.first.name })
            .map { it.first }
    }

    private fun countryEditDist(a: String, b: String): Int {
        if (abs(a.length - b.length) > 2) return 99
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost)
            }
        }
        return dp[a.length][b.length]
    }

    private fun formatTierBracket(tiers: List<WeightTier>, idx: Int): String {
        val upper = formatWeight(tiers[idx].maxWeight)
        val lower = if (idx == 0) "0g" else formatWeight(tiers[idx - 1].maxWeight)
        return "$lower < W ≤ $upper"
    }

    private fun resolveGroup(country: EmsCountry): String = country.group ?: when (country.zoneId) {
        "zone_a" -> "A"
        "zone_b" -> "B"
        "zone_c" -> "E"
        else -> "H"
    }

    fun calculatePmtCommission(amount: Int): Pair<Int, String?> {
        if (amount <= 0) return 0 to "Enter a collection amount > 0"
        if (amount > 100_000) return 0 to "Max COD amount is Rs. 100,000"
        val fee = when {
            amount <= 2000 -> ceil(amount / 100.0).toInt() * 2
            amount <= 10000 -> 40 + ceil((amount - 2000) / 2000.0).toInt() * 10
            amount <= 50000 -> 80 + ceil((amount - 10000) / 40000.0).toInt() * 50
            else -> 130 + ceil((amount - 50000) / 50000.0).toInt() * 100
        }
        return fee to null
    }

    fun calculateCod(bundle: RatesAssetBundle, weightGrams: Int, collectAmount: Int): CodQuoteResult {
        val codFee = bundle.extraFees.cod
        val courier = bundle.domesticServices.firstOrNull { it.id == "courier" || it.id == "sp" }
            ?: return CodQuoteResult(error = "SLP Courier rates unavailable")
        if (weightGrams <= 0) return CodQuoteResult(error = "Enter weight > 0g")

        val sorted = courier.tiers.sortedBy { it.maxWeight }
        val idx = sorted.indexOfFirst { weightGrams <= it.maxWeight }
        if (idx == -1) {
            return CodQuoteResult(error = "Max COD weight is ${formatWeight(sorted.last().maxWeight)}")
        }
        val (moFee, moErr) = calculatePmtCommission(collectAmount)
        if (moErr != null) {
            return CodQuoteResult(courierFee = sorted[idx].price, codServiceFee = codFee, tierLabel = formatTierBracket(sorted, idx), error = moErr)
        }
        val courierFee = sorted[idx].price
        val total = courierFee + moFee + codFee
        return CodQuoteResult(
            courierFee = courierFee,
            moneyOrderFee = moFee,
            codServiceFee = codFee,
            totalCost = total,
            netRemittance = max(0, collectAmount - total),
            tierLabel = formatTierBracket(sorted, idx),
            subPostOfficeWarning = collectAmount > 25000,
        )
    }

    fun calculateDomestic(
        bundle: RatesAssetBundle,
        service: PostalService,
        weightGrams: Int,
        registered: Boolean,
        arReceipt: Boolean,
    ): PostageQuoteResult {
        if (weightGrams <= 0) return PostageQuoteResult(error = "Enter weight > 0g")
        val sorted = service.tiers.sortedBy { it.maxWeight }
        if (sorted.isEmpty()) return PostageQuoteResult(error = "No tiers")
        val maxAllowed = sorted.last().maxWeight

        val regFee = if (registered && service.supportsRegistration) bundle.extraFees.registeredPost else 0
        val arFee = if (arReceipt && service.supportsAr) bundle.extraFees.arReceipt else 0

        if (service.flatRate) {
            val base = sorted.first().price
            return PostageQuoteResult(base, regFee, arFee, base + regFee + arFee, "Flat rate", maxAllowed)
        }

        val idx = sorted.indexOfFirst { weightGrams <= it.maxWeight }
        if (idx == -1) {
            return PostageQuoteResult(maxWeight = maxAllowed, exceedsMaxWeight = true, error = "Max ${formatWeight(maxAllowed)}")
        }
        val base = sorted[idx].price
        return PostageQuoteResult(base, regFee, arFee, base + regFee + arFee, formatTierBracket(sorted, idx), maxAllowed)
    }

    fun calculateAllDomestic(
        bundle: RatesAssetBundle,
        weightGrams: Int,
        registered: Boolean,
        arReceipt: Boolean,
    ): List<DomesticServiceQuote> = bundle.domesticServices.map { svc ->
        DomesticServiceQuote(svc, calculateDomestic(bundle, svc, weightGrams, registered, arReceipt))
    }

    private fun calculateEms(bundle: RatesAssetBundle, country: EmsCountry, weightGrams: Int): PostageQuoteResult {
        val rawTiers = country.emsTiers?.takeIf { it.isNotEmpty() }
            ?: bundle.emsZones.firstOrNull { it.id == country.zoneId }?.tiers
            ?: return PostageQuoteResult(error = "EMS zone unavailable")
        val tiers = country.emsMaxWeight?.let { maxW -> rawTiers.filter { it.maxWeight <= maxW } } ?: rawTiers
        val sorted = tiers.sortedBy { it.maxWeight }
        val maxAllowed = sorted.lastOrNull()?.maxWeight ?: 30000
        val idx = sorted.indexOfFirst { weightGrams <= it.maxWeight }
        if (idx == -1) {
            return PostageQuoteResult(maxWeight = maxAllowed, exceedsMaxWeight = true, error = "Max ${formatWeight(maxAllowed)}")
        }
        val base = sorted[idx].price
        return PostageQuoteResult(base, 0, 0, base, formatTierBracket(sorted, idx), maxAllowed)
    }

    private fun calcStepBracket(
        weightGrams: Int,
        baseW: Int,
        basePrice: Int,
        stepW: Int,
        stepPrice: Int,
        maxW: Int,
    ): Pair<Int, String> {
        if (weightGrams <= baseW) return basePrice to "0g < W ≤ ${formatWeight(baseW)}"
        val steps = ceil((weightGrams - baseW).toDouble() / stepW).toInt()
        val prevUpper = baseW + (steps - 1) * stepW
        val upper = min(maxW, baseW + steps * stepW)
        return (basePrice + steps * stepPrice) to "${formatWeight(prevUpper)} < W ≤ ${formatWeight(upper)}"
    }

    fun calculateInternational(
        bundle: RatesAssetBundle,
        country: EmsCountry,
        service: InternationalServiceMeta,
        weightGrams: Int,
        registered: Boolean,
    ): InternationalServiceQuote {
        val effectiveMax = when (service.id) {
            "ems" -> country.emsMaxWeight ?: service.maxWeight
            "air_parcel" -> country.airParcelRate?.maxWeight ?: country.maxParcelWeight ?: service.maxWeight
            "sea_parcel" -> country.seaParcelRate?.maxWeight ?: country.maxParcelWeight ?: service.maxWeight
            else -> service.maxWeight
        }

        if (country.suspensionStatus == "suspended") {
            val reason = country.unavailableServices?.get(service.id) ?: country.restrictionNote ?: "Services suspended"
            return InternationalServiceQuote(service, false, reason, "Suspended", PostageQuoteResult(maxWeight = effectiveMax, error = reason))
        }
        country.unavailableServices?.get(service.id)?.let { reason ->
            return InternationalServiceQuote(service, false, reason, "Unavailable", PostageQuoteResult(maxWeight = effectiveMax, error = reason))
        }
        if (service.transport == "sea" && country.seaMailAvailable == false) {
            val reason = country.seaMailNote ?: "No bilateral Sea Mail route to ${country.name}."
            return InternationalServiceQuote(service, false, reason, "No Sea Route", PostageQuoteResult(maxWeight = effectiveMax, error = reason))
        }
        if (service.id == "u_packet" && country.uPacketAvailable == false) {
            val reason = country.uPacketNote ?: "No U-Packet agreement with ${country.name}."
            return InternationalServiceQuote(service, false, reason, "No U-Packet", PostageQuoteResult(maxWeight = effectiveMax, error = reason))
        }
        if (service.id == "tds" && country.tdsAvailable != true) {
            val reason = country.tdsNote ?: "TDS not active for ${country.name}."
            return InternationalServiceQuote(service, false, reason, "No TDS", PostageQuoteResult(maxWeight = effectiveMax, error = reason))
        }

        if (weightGrams <= 0) {
            return InternationalServiceQuote(service, true, result = PostageQuoteResult(maxWeight = effectiveMax, error = "Enter weight > 0g"))
        }
        if (service.id == "ems") {
            return InternationalServiceQuote(service, true, result = calculateEms(bundle, country, weightGrams))
        }
        if (weightGrams > effectiveMax) {
            return InternationalServiceQuote(
                service, true,
                result = PostageQuoteResult(maxWeight = effectiveMax, exceedsMaxWeight = true, error = "Max ${formatWeight(effectiveMax)}"),
            )
        }

        val foreignReg = if (registered && service.supportsRegistration) bundle.extraFees.foreignRegisteredPost else 0
        val group = resolveGroup(country)

        if (service.id == "tds") {
            val tiers = tdsGroupTiers[group] ?: tdsGroupTiers["H"]!!
            val idx = tiers.indexOfFirst { weightGrams <= it.maxWeight }.let { if (it == -1) tiers.lastIndex else it }
            val price = tiers[idx].price
            return InternationalServiceQuote(service, true, result = PostageQuoteResult(price, 0, 0, price, formatTierBracket(tiers, idx), effectiveMax))
        }

        if (service.id == "air_parcel" && country.airParcelRate != null) {
            val (price, label) = calcStepBracket(weightGrams, 500, country.airParcelRate.first500g, 500, country.airParcelRate.additional500g, effectiveMax)
            return InternationalServiceQuote(service, true, result = PostageQuoteResult(price, 0, 0, price, label, effectiveMax))
        }

        if (service.id == "sea_parcel" && country.seaParcelRate != null) {
            val (price, label) = calcStepBracket(weightGrams, 1000, country.seaParcelRate.first1000g, 1000, country.seaParcelRate.additional1000g, effectiveMax)
            return InternationalServiceQuote(service, true, result = PostageQuoteResult(price, 0, 0, price, label, effectiveMax))
        }

        surfaceFixedTiers[service.id]?.let { tiers ->
            val idx = tiers.indexOfFirst { weightGrams <= it.maxWeight }.let { if (it == -1) tiers.lastIndex else it }
            val price = tiers[idx].price
            return InternationalServiceQuote(service, true, result = PostageQuoteResult(price, foreignReg, 0, price + foreignReg, formatTierBracket(tiers, idx), effectiveMax))
        }

        val stepTable = groupStepTables[service.id]
            ?: return InternationalServiceQuote(service, false, "Unavailable", "Unavailable", PostageQuoteResult(error = "Unavailable"))
        val gr = stepTable.groups[group] ?: stepTable.groups["H"]!!
        val (price, label) = calcStepBracket(weightGrams, stepTable.baseWeight, gr.base, stepTable.stepWeight, gr.step, effectiveMax)
        return InternationalServiceQuote(service, true, result = PostageQuoteResult(price, foreignReg, 0, price + foreignReg, label, effectiveMax))
    }

    fun calculateAllInternational(
        bundle: RatesAssetBundle,
        country: EmsCountry,
        weightGrams: Int,
        registered: Boolean,
    ): List<InternationalServiceQuote> = bundle.internationalServices.map { svc ->
        calculateInternational(bundle, country, svc, weightGrams, registered)
    }

    companion object {
        val COUNTRY_SEARCH_ALIASES: Map<String, List<String>> = mapOf(
            "GB" to listOf("uk", "britain", "england", "scotland", "wales", "london", "great britain", "unitedkingdom"),
            "US" to listOf("usa", "america", "new york", "california", "unitedstates"),
            "AE" to listOf("uae", "dubai", "abu dhabi", "sharjah", "emirates"),
            "AU" to listOf("aus", "aussie", "sydney", "melbourne"),
            "NZ" to listOf("nz", "auckland", "newzealand"),
            "TW" to listOf("taiwan", "thaiwan", "taipei"),
            "KR" to listOf("korea", "seoul", "southkorea"),
            "JP" to listOf("japan", "tokyo", "osaka"),
            "CN" to listOf("china", "beijing", "shanghai"),
            "HK" to listOf("hk", "hongkong"),
            "SG" to listOf("sg", "singapore"),
            "MY" to listOf("malaysia", "kuala lumpur", "kl"),
            "TH" to listOf("thailand", "bangkok"),
            "IN" to listOf("india", "chennai", "mumbai", "delhi"),
            "SA" to listOf("saudi", "ksa", "riyadh", "jeddah"),
            "QA" to listOf("qatar", "doha"),
            "NL" to listOf("holland", "amsterdam", "netherlands"),
            "CH" to listOf("swiss", "zurich", "switzerland"),
            "DE" to listOf("germany", "deutschland", "berlin"),
            "FR" to listOf("france", "paris"),
            "IT" to listOf("italy", "rome", "milan"),
            "CA" to listOf("canada", "toronto", "vancouver"),
            "TR" to listOf("turkey", "turkiye", "istanbul"),
            "ZA" to listOf("southafrica"),
            "MV" to listOf("maldives", "male"),
            "PK" to listOf("pakistan", "karachi"),
            "BD" to listOf("bangladesh", "dhaka"),
        )

        val COUNTRY_NAMES_SI: Map<String, String> = mapOf(
            "GB" to "එක්සත් රාජධානිය", "US" to "ඇමරිකා එක්සත් ජනපදය", "AU" to "ඕස්ට්‍රේලියාව",
            "CA" to "කැනඩාව", "AE" to "එක්සත් අරාබි එමීර්", "JP" to "ජපානය",
            "TW" to "තායිවානය", "IN" to "ඉන්දියාව", "SG" to "සිංගප්පූරුව",
            "DE" to "ජර්මනිය", "FR" to "ප්‍රංශය", "IT" to "ඉතාලිය",
            "KR" to "දකුණු කොරියාව", "CN" to "චීනය", "MY" to "මැලේසියාව",
            "NZ" to "නවසීලන්තය", "QA" to "කටාර්", "SA" to "සෞදි අරාබිය",
            "MV" to "මාලදිවයින", "TH" to "තායිලන්තය", "CH" to "ස්විට්සර්ලන්තය",
            "NL" to "නෙදර්ලන්තය", "PK" to "පාකිස්ථානය", "BD" to "බංග්ලාදේශය",
            "KW" to "කුවේට්", "OM" to "ඕමාන්", "BH" to "බහරේන්",
        )

        val COUNTRY_NAMES_TA: Map<String, String> = mapOf(
            "GB" to "ஐக்கிய இராச்சியம்", "US" to "அமெரிக்கா", "AU" to "ஆஸ்திரேலியா",
            "CA" to "கனடா", "AE" to "ஐக்கிய அரபு அமீரகம்", "JP" to "ஜப்பான்",
            "TW" to "தைவான்", "IN" to "இந்தியா", "SG" to "சிங்கப்பூர்",
            "DE" to "ஜெர்மனி", "FR" to "பிரான்ஸ்", "IT" to "இத்தாலி",
            "KR" to "தென் கொரியா", "CN" to "சீனா", "MY" to "மலேசியா",
            "NZ" to "நியூசிலாந்து", "QA" to "கத்தார்", "SA" to "சவுதி அரேபியா",
            "MV" to "மாலத்தீவு", "TH" to "தாய்லாந்து", "CH" to "சுவிட்சர்லாந்து",
            "NL" to "நெதர்லாந்து", "PK" to "பாகிஸ்தான்", "BD" to "வங்காளதேசம்",
            "KW" to "குவைத்", "OM" to "ஓமான்", "BH" to "பஹ்ரைன்",
        )
    }
}

fun countryFlagEmoji(iso2: String): String {
    val clean = iso2.trim().uppercase(Locale.US)
    if (clean.length != 2) return "🌐"
    val first = Character.codePointAt(clean, 0) - 0x41 + 0x1F1E6
    val second = Character.codePointAt(clean, 1) - 0x41 + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}
