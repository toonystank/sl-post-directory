package com.toonystank.slpostdirectory.data

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

private val SMART_WEIGHT_REGEX = Regex("""(\d+(?:\.\d+)?)\s*(kg|g|grams?)\b""")
private val SMART_COD_AMT_REGEX = Regex("""\b(\d{1,3}(?:,\d{3})+|\d{3,})\b""")
private val SMART_SPACE_REGEX = Regex("""\s+""")
private val COUNTRY_ALIASES = mapOf(
    "uk" to "GB", "england" to "GB", "london" to "GB", "britain" to "GB",
    "usa" to "US", "us" to "US", "america" to "US",
    "uae" to "AE", "dubai" to "AE", "aus" to "AU", "aussie" to "AU",
)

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
data class SmartRatePreview(
    val kind: String, // "intl" | "cod" | "local"
    val countryCode: String? = null,
    val countryName: String? = null,
    val weightGrams: Int = 500,
    val codAmount: Int = 2500,
    val items: List<Pair<String, Int>> = emptyList(),
)

/**
 * Exact Kotlin port of Sri Lanka Post 2026 Tariff Calculator from src/lib/postage-rates.ts.
 */
class RatesEngine(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedBundle: RatesAssetBundle? = null

    @OptIn(ExperimentalSerializationApi::class)
    suspend fun loadBundle(): RatesAssetBundle {
        cachedBundle?.let { return it }
        return withContext(Dispatchers.IO) {
            cachedBundle?.let { return@withContext it }
            val bundle = context.assets.open("rates_2026.json").buffered(8 * 1024).use { stream ->
                json.decodeFromStream<RatesAssetBundle>(stream)
            }
            cachedBundle = bundle
            bundle
        }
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
            if (grams % 1000 == 0) "${grams / 1000}kg" else "${"%.2f".format(kg).trimEnd('0').trimEnd('.')}kg"
        }
        else -> "${grams}g"
    }

    fun formatMoney(lkr: Int, currency: String, lkrPerUsd: Double, plus: Boolean = false): String {
        val prefix = if (plus) "+" else ""
        return if (currency == "USD") {
            val usd = lkr / lkrPerUsd.coerceAtLeast(1.0)
            "$prefix$${"%.2f".format(usd)}"
        } else {
            "$prefix" + "Rs. %,d".format(lkr)
        }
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

        // Availability checks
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

    /**
     * Quick smart-search intent matcher for Home screen (e.g., "UK 500g", "Australia 2kg", "COD 5000").
     */
    fun parseSmartRateIntent(query: String): SmartRatePreview? {
        val bundle = cachedBundle ?: return null
        val q = query.trim().lowercase()
        if (q.length < 2) return null

        val weightMatch = SMART_WEIGHT_REGEX.find(q)
        val weightGrams = if (weightMatch != null) {
            val num = weightMatch.groupValues[1].toDoubleOrNull() ?: 500.0
            val unit = weightMatch.groupValues[2]
            if (unit.startsWith("k")) (num * 1000).toInt().coerceIn(10, 40000) else num.toInt().coerceIn(10, 40000)
        } else {
            500
        }

        if (q.contains("cod") || q.contains("cash on delivery")) {
            val amtMatch = SMART_COD_AMT_REGEX.find(q.replace(weightMatch?.value ?: "", ""))
            val amount = amtMatch?.groupValues?.get(1)?.replace(",", "")?.toLongOrNull()?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt() ?: 2500
            val cod = calculateCod(bundle, weightGrams, amount)
            if (cod.error == null) {
                return SmartRatePreview(
                    kind = "cod",
                    weightGrams = weightGrams,
                    codAmount = amount,
                    items = listOf("COD Total" to cod.totalCost, "Net Remittance" to cod.netRemittance),
                )
            }
        }

        val tokens = q.split(SMART_SPACE_REGEX)
        val aliasCode = tokens.firstNotNullOfOrNull { COUNTRY_ALIASES[it] }
        val country = (if (aliasCode != null) bundle.emsCountries.firstOrNull { it.code == aliasCode } else null)
            ?: bundle.emsCountries.firstOrNull { c ->
                val cl = c.name.lowercase()
                q.contains(cl) || (weightMatch != null && cl.startsWith(tokens.firstOrNull { it.length >= 3 && !it[0].isDigit() } ?: "---"))
            }

        if (country != null) {
            val quotes = calculateAllInternational(bundle, country, weightGrams, false)
                .filter { it.available && it.result.error == null && it.result.totalCost > 0 }
                .sortedBy { it.result.totalCost }
                .take(3)
            if (quotes.isNotEmpty()) {
                return SmartRatePreview(
                    kind = "intl",
                    countryCode = country.code,
                    countryName = country.name,
                    weightGrams = weightGrams,
                    items = quotes.map { it.service.shortName to it.result.totalCost },
                )
            }
        }

        if (weightMatch != null && (q.contains("local") || q.contains("letter") || q.contains("parcel") || q.contains("courier"))) {
            val quotes = calculateAllDomestic(bundle, weightGrams, false, false)
                .filter { it.result.error == null && it.result.totalCost > 0 }
                .take(3)
            return SmartRatePreview(
                kind = "local",
                weightGrams = weightGrams,
                items = quotes.map { it.service.shortName.ifBlank { it.service.name } to it.result.totalCost },
            )
        }

        return null
    }
}

fun countryFlagEmoji(iso2: String): String {
    val clean = iso2.trim().uppercase()
    if (clean.length != 2) return "🌐"
    val first = Character.codePointAt(clean, 0) - 0x41 + 0x1F1E6
    val second = Character.codePointAt(clean, 1) - 0x41 + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}
