package com.toonystank.slpostdirectory.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream

private val DIGITS_1_TO_5 = Regex("^\\d{1,5}$")

private class IndexedOffice(
    val record: PostOfficeRecord,
    val nameL: String,
    val codeL: String,
    val shortL: String,
    val divL: String,
    val rmscL: String,
    val typeL: String,
    val firstCharUpper: Char,
    val isDeliveryYes: Boolean,
    val isDeliveryNo: Boolean,
    val is24HourEffective: Boolean,
)

class OfficeRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedOffices: List<PostOfficeRecord>? = null

    @Volatile
    private var searchIndex: List<IndexedOffice> = emptyList()

    @Volatile
    private var bySlug: Map<String, PostOfficeRecord> = emptyMap()

    @Volatile
    private var cachedDivisions: List<String> = emptyList()

    @Volatile
    private var cachedTypes: List<String> = emptyList()

    @OptIn(ExperimentalSerializationApi::class)
    suspend fun loadOffices(): List<PostOfficeRecord> {
        cachedOffices?.let { return it }
        return withContext(Dispatchers.IO) {
            cachedOffices?.let { return@withContext it }
            // Stream decode directly from assets to avoid a multi-MB intermediate String copy on low-RAM devices
            val list = context.assets.open("offices.json").buffered(16 * 1024).use { stream ->
                json.decodeFromStream<List<PostOfficeRecord>>(stream)
            }
            val slugMap = HashMap<String, PostOfficeRecord>(list.size * 2)
            val divSet = HashSet<String>(64)
            val typeSet = HashSet<String>(16)
            val idx = ArrayList<IndexedOffice>(list.size)

            for (o in list) {
                slugMap[o.slug] = o
                val divTrim = o.division.trim()
                if (divTrim.isNotEmpty()) divSet.add(divTrim)
                val typeTrim = o.type.trim()
                if (typeTrim.isNotEmpty()) typeSet.add(typeTrim)

                val delL = o.delivery.trim().lowercase()
                val isDelYes = delL.startsWith("yes") || delL.startsWith("delivery")
                val isDelNo = delL.startsWith("no") || delL.startsWith("non")
                val firstCh = o.name.firstOrNull()?.uppercaseChar() ?: '\u0000'

                idx.add(
                    IndexedOffice(
                        record = o,
                        nameL = o.name.lowercase(),
                        codeL = o.postalCode.lowercase(),
                        shortL = o.shortCode.lowercase(),
                        divL = o.division.lowercase(),
                        rmscL = o.rmsc.lowercase(),
                        typeL = o.type.lowercase(),
                        firstCharUpper = firstCh,
                        isDeliveryYes = isDelYes,
                        isDeliveryNo = isDelNo,
                        is24HourEffective = o.is24Hour || o.operatingHours.contains("24 hour", ignoreCase = true),
                    ),
                )
            }

            bySlug = slugMap
            cachedDivisions = divSet.sorted()
            cachedTypes = typeSet.sorted()
            searchIndex = idx
            cachedOffices = list
            list
        }
    }

    fun getCachedOfficesSync(): List<PostOfficeRecord> = cachedOffices ?: emptyList()
    fun getBySlug(slug: String): PostOfficeRecord? = bySlug[slug]
    fun getDivisions(): List<String> = cachedDivisions
    fun getTypes(): List<String> = cachedTypes

    fun findByNameHint(hint: String): PostOfficeRecord? {
        val q = hint.trim().lowercase()
        if (q.length < 3) return null
        val idx = searchIndex
        if (idx.isEmpty()) return null
        return idx.firstOrNull { it.nameL == q }?.record
            ?: idx.firstOrNull { it.nameL.startsWith(q) }?.record
            ?: idx.firstOrNull { it.nameL.contains(q) }?.record
    }

    suspend fun searchAsync(
        query: String = "",
        mode: String = "name",
        letter: String? = null,
        division: String? = null,
        officeType: String? = null,
        deliveryFilter: String? = null,
        only24Hour: Boolean = false,
        limit: Int = 80,
    ): Pair<List<PostOfficeRecord>, Int> = withContext(Dispatchers.Default) {
        search(
            query = query,
            mode = mode,
            letter = letter,
            division = division,
            officeType = officeType,
            deliveryFilter = deliveryFilter,
            only24Hour = only24Hour,
            limit = limit,
        )
    }

    fun search(
        query: String = "",
        mode: String = "name", // "name" | "division" | "all"
        letter: String? = null,
        division: String? = null,
        officeType: String? = null,
        deliveryFilter: String? = null, // "yes" | "no" | null
        only24Hour: Boolean = false,
        limit: Int = 80,
    ): Pair<List<PostOfficeRecord>, Int> {
        val idx = searchIndex
        if (idx.isEmpty()) return emptyList<PostOfficeRecord>() to 0

        val q = query.trim().lowercase()
        val paddedDigits = if (q.isNotEmpty() && DIGITS_1_TO_5.matches(q)) q.padStart(5, '0') else null
        val letterChar = letter?.firstOrNull()?.uppercaseChar()
        val divFilterL = division?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val typeFilterL = officeType?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

        // Fast zero-sort path when query is empty (just filters + limit)
        if (q.isEmpty()) {
            val result = ArrayList<PostOfficeRecord>(minOf(limit, 128))
            var total = 0
            for (item in idx) {
                if (letterChar != null && item.firstCharUpper != letterChar) continue
                if (divFilterL != null && item.divL != divFilterL) continue
                if (typeFilterL != null && item.typeL != typeFilterL) continue
                if (only24Hour && !item.is24HourEffective) continue
                if (deliveryFilter == "yes" && !item.isDeliveryYes) continue
                if (deliveryFilter == "no" && !item.isDeliveryNo) continue
                total++
                if (result.size < limit) result.add(item.record)
            }
            return result to total
        }

        val scored = ArrayList<Pair<Int, PostOfficeRecord>>(128)
        for (item in idx) {
            if (letterChar != null && item.firstCharUpper != letterChar) continue
            if (divFilterL != null && item.divL != divFilterL) continue
            if (typeFilterL != null && item.typeL != typeFilterL) continue
            if (only24Hour && !item.is24HourEffective) continue
            if (deliveryFilter == "yes" && !item.isDeliveryYes) continue
            if (deliveryFilter == "no" && !item.isDeliveryNo) continue

            val score = when (mode) {
                "division" -> when {
                    item.divL == q -> 100
                    item.divL.startsWith(q) -> 80
                    item.divL.contains(q) -> 60
                    item.rmscL.contains(q) -> 40
                    else -> -1
                }
                "name" -> when {
                    item.codeL == q || (paddedDigits != null && item.codeL == paddedDigits) -> 120
                    item.shortL == q -> 110
                    item.nameL == q -> 105
                    item.nameL.startsWith(q) -> 90
                    item.codeL.startsWith(q) || (paddedDigits != null && item.codeL.startsWith(paddedDigits)) -> 85
                    item.nameL.contains(q) -> 65
                    item.divL.contains(q) -> 35
                    else -> -1
                }
                else -> when {
                    item.codeL == q || (paddedDigits != null && item.codeL == paddedDigits) -> 120
                    item.shortL == q -> 110
                    item.nameL == q -> 105
                    item.nameL.startsWith(q) -> 90
                    item.divL == q -> 85
                    item.codeL.startsWith(q) -> 80
                    item.nameL.contains(q) -> 65
                    item.divL.contains(q) -> 50
                    item.rmscL.contains(q) -> 35
                    else -> -1
                }
            }
            if (score >= 0) scored.add(score to item.record)
        }

        scored.sortWith(compareByDescending<Pair<Int, PostOfficeRecord>> { it.first }.thenBy { it.second.name })
        val total = scored.size
        val result = ArrayList<PostOfficeRecord>(minOf(limit, total))
        for (i in 0 until minOf(limit, total)) {
            result.add(scored[i].second)
        }
        return result to total
    }
}
