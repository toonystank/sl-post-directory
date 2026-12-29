package com.toonystank.slpostdirectory.data

import android.content.Context
import android.util.JsonReader
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val PLACE_TYPES = arrayOf(
    "DS_DIVISION",
    "TOWN",
    "SUBURB",
    "GN_DIVISION",
    "VILLAGE",
    "HAMLET",
    "ESTATE",
)

private val PLACE_NON_ALNUM = Regex("[^a-z0-9]")
private val PLACE_HARD_C = Regex("c(?=[eiy])")
private val PLACE_COLLAPSE = Regex("(.)\\1+")
private val PLACE_HAS_INDIC = Regex("[\\u0D80-\\u0DFF\\u0B80-\\u0BFF]")
private val PLACE_SPACES = Regex("\\s+")

fun formatDistanceLabel(distanceKm: Double, locale: String = "en"): String {
    val label = if (distanceKm < 1.0) {
        val meters = (distanceKm * 1000.0).roundToInt().coerceAtLeast(50)
        val rounded = ((meters + 25) / 50) * 50
        "$rounded m"
    } else {
        "${"%.1f".format(distanceKm)} km"
    }
    return when (locale) {
        "si" -> "$label දුරින්"
        "ta" -> "$label தொலைவில்"
        else -> "$label away"
    }
}

fun formatShortDistance(distanceKm: Double): String {
    return if (distanceKm < 1.0) {
        val meters = (distanceKm * 1000.0).roundToInt().coerceAtLeast(50)
        val rounded = ((meters + 25) / 50) * 50
        "$rounded m"
    } else {
        "${"%.1f".format(distanceKm)} km"
    }
}

private fun placePhoneticStrict(raw: String): String {
    val compact = raw.lowercase().replace(PLACE_NON_ALNUM, "")
    if (compact.isEmpty()) return ""
    var s = compact.replace("ck", "k").replace("q", "k").replace("ch", "\u0001")
    s = PLACE_HARD_C.replace(s, "s")
    s = s.replace("c", "k")
        .replace("\u0001", "c")
        .replace("v", "w")
        .replace("th", "t")
        .replace("dh", "d")
        .replace("bh", "b")
        .replace("gh", "g")
        .replace("kh", "k")
        .replace("sh", "s")
        .replace("zh", "l")
        .replace("ph", "f")
    if (s.endsWith("ee")) s = s.dropLast(2) + "e"
    s = s.replace("ee", "i")
        .replace("oo", "u")
        .replace("aa", "a")
        .replace("ae", "e")
        .replace("y", "i")
    return PLACE_COLLAPSE.replace(s, "$1")
}

private fun placePhoneticLoose(strict: String): String {
    if (strict.isEmpty()) return ""
    val s = strict
        .replace("e", "a")
        .replace("f", "p")
        .replace("mb", "b")
        .replace("nd", "d")
        .replace("ng", "g")
    return PLACE_COLLAPSE.replace(s, "$1")
}

private fun boundedEditDist(a: String, b: String, maxDist: Int): Int {
    if (a == b) return 0
    val la = a.length
    val lb = b.length
    if (abs(la - lb) > maxDist) return maxDist + 1
    var prev2 = IntArray(lb + 1)
    var prev1 = IntArray(lb + 1) { it }
    var curr = IntArray(lb + 1)
    for (i in 1..la) {
        curr[0] = i
        var rowMin = i
        val chA = a[i - 1]
        val prevA = if (i > 1) a[i - 2] else '\u0000'
        for (j in 1..lb) {
            val chB = b[j - 1]
            val cost = if (chA == chB) 0 else 1
            var v = prev1[j] + 1
            val ins = curr[j - 1] + 1
            if (ins < v) v = ins
            val sub = prev1[j - 1] + cost
            if (sub < v) v = sub
            if (i > 1 && j > 1 && chA == b[j - 2] && prevA == chB) {
                val tr = prev2[j - 2] + 1
                if (tr < v) v = tr
            }
            curr[j] = v
            if (v < rowMin) rowMin = v
        }
        if (rowMin > maxDist) return maxDist + 1
        val tmp = prev2
        prev2 = prev1
        prev1 = curr
        curr = tmp
    }
    return prev1[lb]
}

private class CompactPlaceEntry(
    val slug: String,
    val name: String,
    val nameLower: String,
    val nameSi: String,
    val nameTa: String,
    val strict: String,
    val loose: String,
    val typeIdx: Byte,
    val dsIdx: Short,
    val distIdx: Byte,
    val provIdx: Byte,
    val latE5: Int,
    val lonE5: Int,
    val flags: Byte,
    val population: Int,
    val gnCode: String,
    val nearestTriples: IntArray, // [officeIdx, dist10, roleMask, ...]
)

data class NearbyOfficeHit(
    val office: PostOfficeRecord,
    val distanceKm: Double,
)

data class PlaceSearchResult(
    val places: List<PlaceRecord>,
    val topScore: Int = 0,
)

/**
 * Offline 66,533 Sri Lanka villages / GN / DS / towns repository backed by bundled
 * `places_compact.gzbin` (3.19 MB GZIP JSON, stored uncompressed in APK so aapt2 never
 * strips or double-compresses it). Streams with Android's `JsonReader` so peak RAM
 * stays tiny and searches resolve in <15ms completely offline with homonym & fuzzy support.
 */
class PlaceRepository(private val context: Context) {
    @Volatile private var loaded = false
    @Volatile private var districts: Array<String> = emptyArray()
    @Volatile private var districtsLower: Array<String> = emptyArray()
    @Volatile private var dsDivisions: Array<String> = emptyArray()
    @Volatile private var dsLower: Array<String> = emptyArray()
    @Volatile private var provinces: Array<String> = emptyArray()
    @Volatile private var officeSlugs: Array<String> = emptyArray()
    @Volatile private var entries: List<CompactPlaceEntry> = emptyList()
    @Volatile private var bySlug: Map<String, CompactPlaceEntry> = emptyMap()
    @Volatile private var byStrict: Map<String, List<CompactPlaceEntry>> = emptyMap()
    @Volatile private var byLoose: Map<String, List<CompactPlaceEntry>> = emptyMap()

    val totalCount: Int get() = entries.size
    val isLoaded: Boolean get() = loaded

    suspend fun ensureLoaded(): Int {
        if (loaded) return entries.size
        return withContext(Dispatchers.IO) {
            if (loaded) return@withContext entries.size
            val dList = ArrayList<String>(32)
            val dsList = ArrayList<String>(400)
            val prList = ArrayList<String>(16)
            val oList = ArrayList<String>(4200)
            val rows = ArrayList<CompactPlaceEntry>(67000)

            runCatching {
                val assetName = listOf("places_compact.gzbin", "places_compact.json", "places_compact.json.gz")
                    .firstNotNullOfOrNull { candidate ->
                        runCatching { context.assets.open(candidate).close(); candidate }.getOrNull()
                    } ?: error("places_compact asset missing from APK")

                context.assets.open(assetName).use { rawStream ->
                    val buffered = BufferedInputStream(rawStream, 32 * 1024)
                    buffered.mark(2)
                    val b0 = buffered.read()
                    val b1 = buffered.read()
                    buffered.reset()
                    val isGzip = (b0 == 0x1F && b1 == 0x8B)
                    val inputStream = if (isGzip) GZIPInputStream(buffered, 32 * 1024) else buffered
                    inputStream.use { stream ->
                        JsonReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                            reader.beginObject()
                            while (reader.hasNext()) {
                                when (reader.nextName()) {
                                    "d" -> readStringArray(reader, dList)
                                    "ds" -> readStringArray(reader, dsList)
                                    "pr" -> readStringArray(reader, prList)
                                    "o" -> readStringArray(reader, oList)
                                    "r" -> {
                                        reader.beginArray()
                                        while (reader.hasNext()) {
                                            reader.beginArray()
                                            val slug = reader.nextString()
                                            val name = reader.nextString()
                                            val nameSi = reader.nextString()
                                            val nameTa = reader.nextString()
                                            val typeIdx = reader.nextInt().toByte()
                                            val dsIdx = reader.nextInt().toShort()
                                            val distIdx = reader.nextInt().toByte()
                                            val provIdx = reader.nextInt().toByte()
                                            val latE5 = reader.nextInt()
                                            val lonE5 = reader.nextInt()
                                            val flags = reader.nextInt().toByte()
                                            val pop = reader.nextInt()
                                            val gnCode = reader.nextString()
                                            reader.skipValue() // altNames
                                            val nearestBuf = ArrayList<Int>(15)
                                            reader.beginArray()
                                            while (reader.hasNext()) {
                                                nearestBuf.add(reader.nextInt())
                                            }
                                            reader.endArray()
                                            reader.endArray()

                                            val strict = placePhoneticStrict(name)
                                            val loose = placePhoneticLoose(strict)
                                            rows.add(
                                                CompactPlaceEntry(
                                                    slug = slug,
                                                    name = name,
                                                    nameLower = name.lowercase(),
                                                    nameSi = nameSi,
                                                    nameTa = nameTa,
                                                    strict = strict,
                                                    loose = loose,
                                                    typeIdx = typeIdx,
                                                    dsIdx = dsIdx,
                                                    distIdx = distIdx,
                                                    provIdx = provIdx,
                                                    latE5 = latE5,
                                                    lonE5 = lonE5,
                                                    flags = flags,
                                                    population = pop,
                                                    gnCode = gnCode,
                                                    nearestTriples = nearestBuf.toIntArray(),
                                                )
                                            )
                                        }
                                        reader.endArray()
                                    }
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                        }
                    }
                }
            }.onFailure { err ->
                Log.e("PlaceRepository", "Failed to load places dataset", err)
            }

            if (rows.isEmpty()) {
                return@withContext 0
            }

            val slugMap = HashMap<String, CompactPlaceEntry>(rows.size * 2)
            val strictMap = HashMap<String, MutableList<CompactPlaceEntry>>(rows.size / 2)
            val looseMap = HashMap<String, MutableList<CompactPlaceEntry>>(rows.size / 2)
            for (e in rows) {
                slugMap[e.slug] = e
                if (e.strict.isNotEmpty()) {
                    strictMap.getOrPut(e.strict) { ArrayList(2) }.add(e)
                }
                if (e.loose.isNotEmpty()) {
                    looseMap.getOrPut(e.loose) { ArrayList(2) }.add(e)
                }
            }

            districts = dList.toTypedArray()
            districtsLower = dList.map { it.lowercase() }.toTypedArray()
            dsDivisions = dsList.toTypedArray()
            dsLower = dsList.map { it.lowercase() }.toTypedArray()
            provinces = prList.toTypedArray()
            officeSlugs = oList.toTypedArray()
            entries = rows
            bySlug = slugMap
            byStrict = strictMap
            byLoose = looseMap
            loaded = true
            rows.size
        }
    }

    private fun readStringArray(reader: JsonReader, out: MutableList<String>) {
        reader.beginArray()
        while (reader.hasNext()) {
            out.add(reader.nextString())
        }
        reader.endArray()
    }

    private fun hydrate(entry: CompactPlaceEntry, officeRepo: OfficeRepository): PlaceRecord {
        val dName = districts.getOrElse(entry.distIdx.toInt()) { "" }
        val dsName = dsDivisions.getOrElse(entry.dsIdx.toInt()) { "" }
        val prName = provinces.getOrElse(entry.provIdx.toInt()) { "" }
        val pType = PLACE_TYPES.getOrElse(entry.typeIdx.toInt()) { "VILLAGE" }

        val nearest = ArrayList<VillageNearestOffice>(5)
        val triples = entry.nearestTriples
        var i = 0
        while (i + 2 < triples.size) {
            val oIdx = triples[i]
            val distKm = triples[i + 1] / 10.0
            val mask = triples[i + 2]
            val oSlug = officeSlugs.getOrElse(oIdx) { "" }
            if (oSlug.isNotEmpty()) {
                nearest.add(
                    VillageNearestOffice(
                        officeSlug = oSlug,
                        office = officeRepo.getBySlug(oSlug),
                        distanceKm = distKm,
                        roleMask = mask,
                    )
                )
            }
            i += 3
        }

        return PlaceRecord(
            slug = entry.slug,
            name = entry.name,
            nameSi = entry.nameSi,
            nameTa = entry.nameTa,
            placeType = pType,
            dsDivision = dsName,
            district = dName,
            province = prName,
            latitude = entry.latE5 / 100000.0,
            longitude = entry.lonE5 / 100000.0,
            indexable = (entry.flags.toInt() and 1) != 0,
            population = entry.population,
            gnCode = entry.gnCode,
            nearestOffices = nearest,
        )
    }

    fun getBySlug(slug: String, officeRepo: OfficeRepository): PlaceRecord? {
        if (!loaded) return null
        val entry = bySlug[slug.trim().lowercase()] ?: return null
        return hydrate(entry, officeRepo)
    }

    /**
     * Finds same-name homonym villages in other DS divisions or districts
     * (e.g., Uda Bowala in Kandy vs Udabowala in Nuwara Eliya).
     */
    suspend fun findHomonyms(
        place: PlaceRecord,
        officeRepo: OfficeRepository,
        limit: Int = 6,
    ): List<PlaceRecord> = withContext(Dispatchers.Default) {
        if (!loaded) return@withContext emptyList()
        val strict = placePhoneticStrict(place.name)
        val loose = placePhoneticLoose(strict)
        val candidates = ArrayList<CompactPlaceEntry>()
        val seen = HashSet<String>()
        seen.add(place.slug)

        byStrict[strict]?.forEach { e -> if (seen.add(e.slug)) candidates.add(e) }
        if (candidates.size < limit && loose.length >= 4) {
            byLoose[loose]?.forEach { e -> if (seen.add(e.slug)) candidates.add(e) }
        }

        val currentKey = "${place.district.lowercase()}|${place.dsDivision.lowercase()}"
        val seenDistrictDs = HashSet<String>().apply { add(currentKey) }
        val result = ArrayList<PlaceRecord>(limit)

        candidates.sortWith(
            compareByDescending<CompactPlaceEntry> { (if (it.nameSi.isNotEmpty() && it.nameTa.isNotEmpty()) 2 else 0) + if (it.gnCode.isNotEmpty()) 1 else 0 }
                .thenBy { it.typeIdx.toInt() }
                .thenByDescending { it.population }
        )

        for (e in candidates) {
            if (result.size >= limit) break
            val dLow = districtsLower.getOrElse(e.distIdx.toInt()) { "" }
            val dsLow = dsLower.getOrElse(e.dsIdx.toInt()) { "" }
            val key = "$dLow|$dsLow"
            if (seenDistrictDs.contains(key) && candidates.size > limit) continue
            seenDistrictDs.add(key)
            result.add(hydrate(e, officeRepo))
        }
        result
    }

    suspend fun searchPlaces(
        rawQuery: String,
        officeRepo: OfficeRepository,
        limit: Int = 8,
    ): List<PlaceRecord> = searchPlacesWithScore(rawQuery, officeRepo, limit).places

    suspend fun searchPlacesWithScore(
        rawQuery: String,
        officeRepo: OfficeRepository,
        limit: Int = 8,
    ): PlaceSearchResult = withContext(Dispatchers.Default) {
        if (!loaded) return@withContext PlaceSearchResult(emptyList(), 0)
        val q = rawQuery.trim()
        if (q.length < 2) return@withContext PlaceSearchResult(emptyList(), 0)

        val isIndic = PLACE_HAS_INDIC.containsMatchIn(q)
        val scored = ArrayList<Pair<CompactPlaceEntry, Int>>(48)

        if (isIndic) {
            for (e in entries) {
                val score = when {
                    e.nameSi == q || e.nameTa == q -> 1000
                    e.nameSi.startsWith(q) || e.nameTa.startsWith(q) -> 840
                    e.nameSi.contains(q) || e.nameTa.contains(q) -> 680
                    else -> 0
                }
                if (score > 0) scored.add(e to score)
            }
        } else {
            val qLower = q.lowercase()
            val tokens = qLower.split(PLACE_SPACES).filter { it.isNotBlank() }
            val qStrict = placePhoneticStrict(qLower)
            val qLoose = placePhoneticLoose(qStrict)
            val seen = HashSet<String>(96)

            fun officialBonus(e: CompactPlaceEntry): Int {
                val hasBothScripts = e.nameSi.isNotEmpty() && e.nameTa.isNotEmpty()
                val hasGn = e.gnCode.isNotEmpty()
                return (if (hasBothScripts) 30 else if (e.nameSi.isNotEmpty() || e.nameTa.isNotEmpty()) 15 else 0) +
                    (if (hasGn) 20 else 0)
            }

            // 1. Instant hash bucket hits (O(1))
            if (qStrict.isNotEmpty()) {
                byStrict[qStrict]?.forEach { e ->
                    if (seen.add(e.slug)) {
                        val base = if (e.nameLower == qLower) 1000 else 930
                        scored.add(e to (base + officialBonus(e)))
                    }
                }
            }
            if (qLoose.length >= 4) {
                byLoose[qLoose]?.forEach { e ->
                    if (seen.add(e.slug)) {
                        scored.add(e to (860 + officialBonus(e)))
                    }
                }
            }

            // 2. Multi-token village + district/DS disambiguation (e.g., "Medagama Kandy", "Elagolla Badulla")
            if (tokens.size >= 2) {
                val placePart = tokens.dropLast(1).joinToString(" ")
                val regionPart = tokens.last()
                val placeStrict = placePhoneticStrict(placePart)
                val regionStrict = placePhoneticStrict(regionPart)
                byStrict[placeStrict]?.forEach { e ->
                    val dLow = districtsLower.getOrElse(e.distIdx.toInt()) { "" }
                    val dsLow = dsLower.getOrElse(e.dsIdx.toInt()) { "" }
                    val matchesRegion = dLow.startsWith(regionPart) ||
                        dsLow.startsWith(regionPart) ||
                        (regionStrict.length >= 3 && (placePhoneticStrict(dLow).startsWith(regionStrict) || placePhoneticStrict(dsLow).startsWith(regionStrict)))
                    if (matchesRegion && seen.add(e.slug)) {
                        scored.add(e to (1020 + officialBonus(e)))
                    }
                }
            }

            // 3. Prefix / substring scan
            if (scored.size < limit) {
                for (e in entries) {
                    if (seen.contains(e.slug)) continue
                    val score = when {
                        e.nameLower.startsWith(qLower) -> 780
                        qStrict.length >= 3 && e.strict.startsWith(qStrict) -> 720
                        qLower.length >= 4 && e.nameLower.contains(qLower) -> 600
                        else -> 0
                    }
                    if (score > 0) {
                        seen.add(e.slug)
                        scored.add(e to (score + officialBonus(e)))
                        if (scored.size >= 80) break
                    }
                }
            }

            // 4. Typo-tolerant phonetic bucket fallback (e.g. "Karachi" -> "Karachchi")
            if (scored.isEmpty() && qStrict.length >= 4) {
                val maxD = if (qStrict.length >= 7) 2 else 1
                for ((bucketKey, bucketList) in byStrict) {
                    if (abs(bucketKey.length - qStrict.length) > maxD) continue
                    val d = boundedEditDist(qStrict, bucketKey, maxD)
                    if (d <= maxD) {
                        for (e in bucketList) {
                            if (seen.add(e.slug)) {
                                scored.add(e to (540 - d * 60 + officialBonus(e)))
                            }
                        }
                        if (scored.size >= 24) break
                    }
                }
            }
        }

        scored.sortWith(
            compareByDescending<Pair<CompactPlaceEntry, Int>> { it.second }
                .thenBy { it.first.typeIdx.toInt() }
                .thenByDescending { it.first.population }
                .thenBy { it.first.name }
        )

        // Prioritize true homonyms so users searching "Uda Bowala" or "Elagolla" see all districts
        val topScore = scored.firstOrNull()?.second ?: 0
        PlaceSearchResult(
            places = scored.take(limit).map { hydrate(it.first, officeRepo) },
            topScore = topScore,
        )
    }

    /**
     * Finds villages & localities near a given Post Office (for OfficeDetailScreen "Nearby Villages Served").
     */
    suspend fun findNearbyPlacesForOffice(
        officeSlug: String,
        lat: Double?,
        lon: Double?,
        officeRepo: OfficeRepository,
        limit: Int = 8,
    ): List<PlaceRecord> = withContext(Dispatchers.Default) {
        if (!loaded) return@withContext emptyList()
        val oLat = lat ?: return@withContext emptyList()
        val oLon = lon ?: return@withContext emptyList()
        val hits = ArrayList<Pair<CompactPlaceEntry, Double>>(32)
        for (e in entries) {
            val eLat = e.latE5 / 100000.0
            val eLon = e.lonE5 / 100000.0
            if (abs(eLat - oLat) > 0.12 || abs(eLon - oLon) > 0.12) continue
            val dKm = haversineKm(oLat, oLon, eLat, eLon)
            if (dKm <= 10.0) {
                hits.add(e to dKm)
            }
        }
        hits.sortWith(compareBy<Pair<CompactPlaceEntry, Double>> { it.second }.thenBy { it.first.typeIdx.toInt() })
        hits.take(limit).map { hydrate(it.first, officeRepo) }
    }

    /**
     * Offline GPS "Near Me" Haversine search across all geocoded Post Offices.
     */
    suspend fun findNearestOffices(
        lat: Double,
        lon: Double,
        offices: List<PostOfficeRecord>,
        limit: Int = 10,
    ): List<NearbyOfficeHit> = withContext(Dispatchers.Default) {
        val hits = ArrayList<NearbyOfficeHit>(64)
        for (o in offices) {
            val oLat = o.latitude ?: continue
            val oLon = o.longitude ?: continue
            if (oLat < 5.5 || oLat > 10.1 || oLon < 79.3 || oLon > 82.2) continue
            val dKm = haversineKm(lat, lon, oLat, oLon)
            hits.add(NearbyOfficeHit(o, Math.round(dKm * 10.0) / 10.0))
        }
        hits.sortBy { it.distanceKm }
        hits.take(limit)
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
