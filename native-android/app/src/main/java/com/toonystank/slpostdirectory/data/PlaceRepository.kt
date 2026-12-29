package com.toonystank.slpostdirectory.data

import android.content.Context
import android.util.JsonReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream
import kotlin.math.atan2
import kotlin.math.cos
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

/**
 * Offline 66,533 Sri Lanka villages / GN / DS / towns repository backed by bundled
 * `places_compact.json.gz` (3.19 MB). Streams with Android's `JsonReader` so peak RAM
 * stays tiny and searches resolve in <15ms completely offline.
 */
class PlaceRepository(private val context: Context) {
    @Volatile private var loaded = false
    @Volatile private var districts: Array<String> = emptyArray()
    @Volatile private var dsDivisions: Array<String> = emptyArray()
    @Volatile private var provinces: Array<String> = emptyArray()
    @Volatile private var officeSlugs: Array<String> = emptyArray()
    @Volatile private var entries: List<CompactPlaceEntry> = emptyList()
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
                context.assets.open("places_compact.json.gz").use { rawStream ->
                    GZIPInputStream(rawStream, 32 * 1024).use { gz ->
                        JsonReader(InputStreamReader(gz, Charsets.UTF_8)).use { reader ->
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
            }

            val strictMap = HashMap<String, MutableList<CompactPlaceEntry>>(rows.size / 2)
            val looseMap = HashMap<String, MutableList<CompactPlaceEntry>>(rows.size / 2)
            for (e in rows) {
                if (e.strict.isNotEmpty()) {
                    strictMap.getOrPut(e.strict) { ArrayList(2) }.add(e)
                }
                if (e.loose.isNotEmpty()) {
                    looseMap.getOrPut(e.loose) { ArrayList(2) }.add(e)
                }
            }

            districts = dList.toTypedArray()
            dsDivisions = dsList.toTypedArray()
            provinces = prList.toTypedArray()
            officeSlugs = oList.toTypedArray()
            entries = rows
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

    suspend fun searchPlaces(
        rawQuery: String,
        officeRepo: OfficeRepository,
        limit: Int = 8,
    ): List<PlaceRecord> = withContext(Dispatchers.Default) {
        if (!loaded) return@withContext emptyList()
        val q = rawQuery.trim()
        if (q.length < 2) return@withContext emptyList()

        val isIndic = PLACE_HAS_INDIC.containsMatchIn(q)
        val scored = ArrayList<Pair<CompactPlaceEntry, Int>>(32)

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
            val qStrict = placePhoneticStrict(qLower)
            val qLoose = placePhoneticLoose(qStrict)
            val seen = HashSet<String>(64)

            // 1. Instant hash bucket hits (O(1))
            if (qStrict.isNotEmpty()) {
                byStrict[qStrict]?.forEach { e ->
                    if (seen.add(e.slug)) {
                        val base = if (e.nameLower == qLower) 1000 else 920
                        val trilingualBonus = if (e.nameSi.isNotEmpty() || e.nameTa.isNotEmpty()) 25 else 0
                        val gnBonus = if (e.gnCode.isNotEmpty()) 15 else 0
                        scored.add(e to (base + trilingualBonus + gnBonus))
                    }
                }
            }
            if (qLoose.length >= 4) {
                byLoose[qLoose]?.forEach { e ->
                    if (seen.add(e.slug)) {
                        scored.add(e to 850)
                    }
                }
            }

            // 2. Prefix / substring scan if we need more hits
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
                        val trilingualBonus = if (e.nameSi.isNotEmpty() || e.nameTa.isNotEmpty()) 15 else 0
                        scored.add(e to (score + trilingualBonus))
                        if (scored.size >= 80) break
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

        scored.take(limit).map { hydrate(it.first, officeRepo) }
    }

    /**
     * Offline GPS "Near Me" Haversine search across all geocoded Post Offices.
     */
    suspend fun findNearestOffices(
        lat: Double,
        lon: Double,
        offices: List<PostOfficeRecord>,
        limit: Int = 8,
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
