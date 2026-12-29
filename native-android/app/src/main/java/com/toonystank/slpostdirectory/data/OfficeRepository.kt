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
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.min

private val DIGITS_1_TO_5 = Regex("^\\d{1,5}$")
private val DIGITS_ONLY = Regex("^\\d+$")
private val NON_ALNUM_REGEX = Regex("[^a-z0-9]")
private val NON_ALNUM_RUN_REGEX = Regex("[^a-z0-9]+")
private val INITIALISM_REGEX = Regex("""\b([a-z])(?:\.?\s+(?=[a-z](?:\.|\b)))+""")
private val PAREN_REGEX = Regex("""\(([^)]+)\)""")
private val NOISE_WORDS_REGEX = Regex("""\b(sub\s+post\s+office|post\s*office|main|branch|sub)\b""", RegexOption.IGNORE_CASE)
private val GPO_REGEX = Regex("""\bg\.?\s*p\.?\s*o\.?\b""", RegexOption.IGNORE_CASE)
private val COLOMBO_WORD_REGEX = Regex("""\bcolombo\b""", RegexOption.IGNORE_CASE)
private val COLOMBO_ZONE_REGEX = Regex("""^(?:colombo|col|cmb)\s*0?([1-9]|1[0-5])$""")
private val HAS_INDIC_REGEX = Regex("""[\u0D80-\u0DFF\u0B80-\u0BFF]""")
private val SUB_QUALIFIER_REGEX = Regex(
    """\b(bazaar|bazzar|bazar|hospital|secretariat|courts?|branch|bus\s*stand|camp|university|rmsc|market|complex|administrative|council|station|estate|junction|jn|school|college|temple|town|sacred\s*city|rural|kachcheri|museum|factory|labour|corporation|fort|airport|air\s*port|i\s*p\s*z|ipz)\b""",
    RegexOption.IGNORE_CASE,
)
private val HARD_C_BEFORE_SOFT = Regex("c(?=[eiy])")
private val COLLAPSE_DUP = Regex("(.)\\1+")
private val SPACES_REGEX = Regex("\\s+")
private val PUNCT_TO_SPACE = Regex("[.,;:_-]+")

@Immutable
data class OfficeSuggestionHint(
    val term: String,
    val postalCode: String = "",
    val slug: String = "",
    val kind: String = "did_you_mean", // "did_you_mean" | "also_matches"
)

@Immutable
data class OfficeSearchResult(
    val offices: List<PostOfficeRecord>,
    val total: Int,
    val suggestions: List<OfficeSuggestionHint> = emptyList(),
    val topScore: Int = 0,
)

private data class RomanAlias(val target: String, val postalCode: String = "")

private val INDIC_PLACE_ALIASES = mapOf(
    "කොළඹ" to "Colombo", "கொழும்பு" to "Colombo",
    "ගම්පහ" to "Gampaha", "கம்பஹா" to "Gampaha",
    "කළුතර" to "Kalutara", "களுத்துறை" to "Kalutara",
    "මහනුවර" to "Kandy", "නුවර" to "Kandy", "கண்டி" to "Kandy",
    "මාතලේ" to "Matale", "மாத்தளை" to "Matale",
    "නුවරඑළිය" to "Nuwara Eliya", "නුවර එළිය" to "Nuwara Eliya", "நுவரெலியா" to "Nuwara Eliya",
    "ගාල්ල" to "Galle", "காலி" to "Galle",
    "මාතර" to "Matara", "மாத்தறை" to "Matara",
    "හම්බන්තොට" to "Hambantota", "அம்பாந்தோட்டை" to "Hambantota",
    "යාපනය" to "Jaffna", "யாழ்ப்பாணம்" to "Jaffna",
    "කිලිනොච්චිය" to "Kilinochchi", "කිලිනොච්චි" to "Kilinochchi", "கிளிநொச்சி" to "Kilinochchi",
    "මන්නාරම" to "Mannar", "மன்னார்" to "Mannar",
    "වවුනියාව" to "Vavuniya", "වවුනියා" to "Vavuniya", "வவுனியா" to "Vavuniya",
    "මුලතිව්" to "Mullaitivu", "முல்லைத்தீவு" to "Mullaitivu",
    "මඩකලපුව" to "Batticaloa", "மட்டக்களப்பு" to "Batticaloa",
    "අම්පාර" to "Ampara", "அம்பாறை" to "Ampara",
    "ත්‍රිකුණාමලය" to "Trincomalee", "திருக்கோணமலை" to "Trincomalee", "திருகோணமலை" to "Trincomalee",
    "කුරුණෑගල" to "Kurunegala", "குருநாகல்" to "Kurunegala",
    "පුත්තලම" to "Puttalam", "புத்தளம்" to "Puttalam",
    "අනුරාධපුරය" to "Anuradhapura", "අනුරාධපුර" to "Anuradhapura", "அனுராதபுரம்" to "Anuradhapura",
    "පොළොන්නරුව" to "Polonnaruwa", "பொலன்னறுவை" to "Polonnaruwa",
    "බදුල්ල" to "Badulla", "பதுளை" to "Badulla",
    "මොණරාගල" to "Monaragala", "මොනරාගල" to "Monaragala", "மொனராகலை" to "Monaragala",
    "රත්නපුර" to "Rathnapura", "රත්නපුරය" to "Rathnapura", "இரத்தினபுரி" to "Rathnapura",
    "කෑගල්ල" to "Kegalle", "கேகாலை" to "Kegalle",
    "මීගමුව" to "Negombo", "நீர்கொழும்பு" to "Negombo",
    "නුගේගොඩ" to "Nugegoda", "நுகேகொடை" to "Nugegoda",
    "දෙහිවල" to "Dehiwala", "தெஹிவளை" to "Dehiwala",
    "ගල්කිස්ස" to "Mount Lavinia", "கல்கிசை" to "Mount Lavinia",
    "මොරටුව" to "Moratuwa", "மொரட்டுவை" to "Moratuwa",
    "මහරගම" to "Maharagama", "மகரகம" to "Maharagama",
    "කැළණිය" to "Kelaniya", "කැලණිය" to "Kelaniya", "களனி" to "Kelaniya",
    "පානදුර" to "Panadura", "பாணந்துறை" to "Panadura",
    "පේරාදෙණිය" to "Peradeniya", "பேராதனை" to "Peradeniya",
    "කටුගස්තොට" to "Katugastota", "கட்டுகஸ்தோட்டை" to "Katugastota",
    "ගම්පොළ" to "Gampola", "ගම්පොල" to "Gampola", "கம்பளை" to "Gampola",
    "හලාවත" to "Chilaw", "சிலாபம்" to "Chilaw",
    "හැටන්" to "Hatton", "ஹட்டன்" to "Hatton",
    "බණ්ඩාරවෙල" to "Bandarawela", "பண்டாரவளை" to "Bandarawela",
    "ඇඹිලිපිටිය" to "Embilipitiya", "எம்பிலிப்பிட்டிய" to "Embilipitiya",
    "වැලඹොඩ" to "Welamboda", "වෙලඹොඩ" to "Welamboda",
    "වැලිමඩ" to "Welimada", "வெலிமடை" to "Welimada",
    "වැලිගම" to "Weligama", "வெலிகமை" to "Weligama",
    "වත්තල" to "Wattala", "வத்தளை" to "Wattala",
    "වේයන්ගොඩ" to "Veyangoda",
    "අවිස්සාවේල්ල" to "Awissawella", "அவிசாவளை" to "Awissawella",
    "හෝමාගම" to "Homagama", "ஹோமாகம" to "Homagama",
    "කඩවත" to "Kadawata",
    "කිරිබත්ගොඩ" to "Kiribathgoda",
    "පිළියන්දල" to "Piliyandala",
    "බත්තරමුල්ල" to "Battaramulla",
    "මාලබේ" to "Malambe",
    "කෝට්ටේ" to "Sri Jayawardhanapura",
    "මතුගම" to "Mathugama",
    "හොරණ" to "Horana",
    "බෙන්තොට" to "Bentota",
    "තංගල්ල" to "Tangalle", "தங்காலை" to "Tangalle",
    "දඹුල්ල" to "Dambulla", "தம்புள்ளை" to "Dambulla",
    "වැල්ලවත්ත" to "Wallawatta", "வெள்ளவத்தை" to "Wallawatta",
    "පිටකොටුව" to "Pettah", "புறக்கோட்டை" to "Pettah",
    "බොරැල්ල" to "Borella", "பொரள்ளை" to "Borella",
    "කොල්ලුපිටිය" to "Kollupitiya", "கொள்ளுப்பிட்டி" to "Kollupitiya",
    "මරදාන" to "Maradana", "மருதானை" to "Maradana",
    "කොටහේන" to "Kotahena", "கொட்டாஞ்சேனை" to "Kotahena",
    "ජා-ඇල" to "Ja-Ela", "ජා ඇල" to "Ja-Ela",
    "කඩුවෙල" to "Kaduwela",
    "නාවලපිටිය" to "Nawalapitiya", "நாவலப்பிட்டி" to "Nawalapitiya",
    "කඩුගන්නාව" to "Kadugannawa",
    "කල්මුනේ" to "Kalmunai", "கல்முனை" to "Kalmunai",
    "අක්කරපත්තුව" to "Akkaraipattu", "அக்கரைப்பற்று" to "Akkaraipattu",
    "චාවකච්චේරි" to "Chavakachcheri", "சாவகச்சேரி" to "Chavakachcheri",
    "පේදුරුතුඩුව" to "Point Pedro", "பருத்தித்துறை" to "Point Pedro",
    "කාත්තන්කුඩි" to "Kattankudy", "காத்தான்குடி" to "Kattankudy",
    "මහියංගණය" to "Mahiyangana",
    "මිහින්තලේ" to "Mihintale",
    "කටුනායක" to "Katunayake",
    "තිස්සමහාරාමය" to "Tissamaharama",
    "ශ්‍රී ජයවර්ධනපුර" to "Sri Jayawardhanapura",
)

private val ROMANIZED_ALIASES = mapOf(
    "colombo 1" to RomanAlias("Colombo G. P. O.", "00100"),
    "colombo fort" to RomanAlias("Colombo G. P. O.", "00100"),
    "colombo 2" to RomanAlias("Slave Island", "00200"),
    "kompannaveediya" to RomanAlias("Slave Island", "00200"),
    "kompanna veediya" to RomanAlias("Slave Island", "00200"),
    "colombo 3" to RomanAlias("Kollupitiya", "00300"),
    "colpetty" to RomanAlias("Kollupitiya", "00300"),
    "colombo 4" to RomanAlias("Bambalapitiya", "00400"),
    "bamba" to RomanAlias("Bambalapitiya", "00400"),
    "colombo 5" to RomanAlias("Havelock Town", "00500"),
    "colombo 6" to RomanAlias("Wallawatta", "00600"),
    "wellawatta" to RomanAlias("Wallawatta", "00600"),
    "wellawatte" to RomanAlias("Wallawatta", "00600"),
    "welawatta" to RomanAlias("Wallawatta", "00600"),
    "welawatte" to RomanAlias("Wallawatta", "00600"),
    "vellawatta" to RomanAlias("Wallawatta", "00600"),
    "colombo 7" to RomanAlias("Cinnamon-Gardens", "00700"),
    "kurunduwatta" to RomanAlias("Cinnamon-Gardens", "00700"),
    "colombo 8" to RomanAlias("Borella", "00800"),
    "colombo 9" to RomanAlias("Dematagoda", "00900"),
    "colombo 10" to RomanAlias("Maradana", "01000"),
    "colombo 11" to RomanAlias("Pettah", "01100"),
    "pitakotuwa" to RomanAlias("Pettah", "01100"),
    "pitakotuva" to RomanAlias("Pettah", "01100"),
    "colombo 12" to RomanAlias("Colombo Courts", "01200"),
    "hulftsdorp" to RomanAlias("Colombo Courts", "01200"),
    "aluthkade" to RomanAlias("Colombo Courts", "01200"),
    "alutkade" to RomanAlias("Colombo Courts", "01200"),
    "colombo 13" to RomanAlias("Kotahena", "01300"),
    "colombo 14" to RomanAlias("Grandpass", "01400"),
    "colombo 15" to RomanAlias("Mutwal (Modara)", "01500"),
    "modara" to RomanAlias("Mutwal (Modara)", "01500"),
    "mutwal" to RomanAlias("Mutwal (Modara)", "01500"),
    "meegamuwa" to RomanAlias("Negombo", "11500"),
    "migamuwa" to RomanAlias("Negombo", "11500"),
    "neerkolumbu" to RomanAlias("Negombo", "11500"),
    "halawatha" to RomanAlias("Chilaw", "61000"),
    "halawata" to RomanAlias("Chilaw", "61000"),
    "silabam" to RomanAlias("Chilaw", "61000"),
    "mahanuwara" to RomanAlias("Kandy", "20000"),
    "nuwara" to RomanAlias("Kandy", "20000"),
    "senkadagala" to RomanAlias("Kandy", "20000"),
    "kolamba" to RomanAlias("Colombo"),
    "kolomba" to RomanAlias("Colombo"),
    "kolumbu" to RomanAlias("Colombo"),
    "cmb" to RomanAlias("Colombo"),
    "yapanaya" to RomanAlias("Jaffna", "40000"),
    "yapane" to RomanAlias("Jaffna", "40000"),
    "yalpanam" to RomanAlias("Jaffna", "40000"),
    "yazhpanam" to RomanAlias("Jaffna", "40000"),
    "madakalapuwa" to RomanAlias("Batticaloa", "30000"),
    "mattakkalappu" to RomanAlias("Batticaloa", "30000"),
    "batti" to RomanAlias("Batticaloa", "30000"),
    "trikunamalaya" to RomanAlias("Trincomalee", "31000"),
    "thirikunamalaya" to RomanAlias("Trincomalee", "31000"),
    "thirukonamalai" to RomanAlias("Trincomalee", "31000"),
    "trinco" to RomanAlias("Trincomalee", "31000"),
    "galkissa" to RomanAlias("Mount Lavinia", "10370"),
    "mt lavinia" to RomanAlias("Mount Lavinia", "10370"),
    "mtlavinia" to RomanAlias("Mount Lavinia", "10370"),
    "kotte" to RomanAlias("Sri Jayawardhanapura", "10100"),
    "sri jayewardenepura" to RomanAlias("Sri Jayawardhanapura", "10100"),
    "sri jayewardenepura kotte" to RomanAlias("Sri Jayawardhanapura", "10100"),
    "jayewardenepura" to RomanAlias("Sri Jayawardhanapura", "10100"),
    "jayawardenepura" to RomanAlias("Sri Jayawardhanapura", "10100"),
    "malabe" to RomanAlias("Malambe", "10155"),
    "cme" to RomanAlias("Central Mail Exchange", "01000"),
    "colombo cme" to RomanAlias("Central Mail Exchange", "01000"),
    "gpo" to RomanAlias("Colombo G. P. O.", "00100"),
    "colombo gpo" to RomanAlias("Colombo G. P. O.", "00100"),
    "mahiyanganaya" to RomanAlias("Mahiyangana", "90700"),
    "anuradhapuraya" to RomanAlias("Anuradhapura", "50000"),
    "ratnapuraya" to RomanAlias("Rathnapura", "70000"),
    "rathnapuraya" to RomanAlias("Rathnapura", "70000"),
    "vavuniyawa" to RomanAlias("Vavuniya", "43000"),
    "galla" to RomanAlias("Galle", "80000"),
    "bia" to RomanAlias("Katunayake", "11450"),
    "avissawella" to RomanAlias("Seethawaka (Awissawella)", "10700"),
    "awissawella" to RomanAlias("Seethawaka (Awissawella)", "10700"),
    "kilinochchiya" to RomanAlias("Kilinochchi", "44000"),
    "mannarama" to RomanAlias("Mannar", "41000"),
    "peduruthuduwa" to RomanAlias("Point Pedro", "40600"),
    "paruthithurai" to RomanAlias("Point Pedro", "40600"),
    "lkcmba" to RomanAlias("Central Mail Exchange", "01000"),
    "cmba" to RomanAlias("Central Mail Exchange", "01000"),
)

private fun toSriLankanPhonetic(raw: String): String {
    val compact = raw.lowercase().replace(NON_ALNUM_REGEX, "")
    if (compact.isEmpty()) return ""
    var s = compact
        .replace("ck", "k")
        .replace("q", "k")
        .replace("ch", "\u0001")
    s = HARD_C_BEFORE_SOFT.replace(s, "s")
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
    if (s.endsWith("ee")) {
        s = s.dropLast(2) + "e"
    }
    s = s.replace("ee", "i")
        .replace("oo", "u")
        .replace("aa", "a")
        .replace("ae", "e")
        .replace("y", "i")
    return COLLAPSE_DUP.replace(s, "$1")
}

private fun toSriLankanPhoneticLoose(strict: String): String {
    if (strict.isEmpty()) return ""
    val s = strict
        .replace("e", "a")
        .replace("f", "p")
        .replace("mb", "b")
        .replace("nd", "d")
        .replace("ng", "g")
    return COLLAPSE_DUP.replace(s, "$1")
}

private fun extractTokens(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    val collapsed = INITIALISM_REGEX.replace(raw.lowercase()) { m ->
        m.value.replace(Regex("[\\s.]+"), "")
    }
    return NON_ALNUM_RUN_REGEX.replace(collapsed, " ")
        .trim()
        .split(' ')
        .filter { it.isNotEmpty() }
}

private fun cleanSearchTerm(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    var stripped = NOISE_WORDS_REGEX.replace(trimmed, " ").replace(SPACES_REGEX, " ").trim()
    if (GPO_REGEX.containsMatchIn(stripped) && !COLOMBO_WORD_REGEX.containsMatchIn(stripped)) {
        val noGpo = GPO_REGEX.replace(stripped, " ").replace(SPACES_REGEX, " ").trim()
        if (noGpo.length >= 2) stripped = noGpo
    }
    return stripped.ifEmpty { trimmed }
}

private fun resolveIndicAlias(term: String): String? {
    val cleaned = term.replace("\u200C", "").replace("\u200D", "").replace(SPACES_REGEX, " ").trim()
    if (cleaned.isEmpty()) return null
    INDIC_PLACE_ALIASES[cleaned]?.let { return it }
    if (cleaned.length >= 2) {
        var bestKey: String? = null
        var bestVal: String? = null
        for ((k, v) in INDIC_PLACE_ALIASES) {
            if (k.startsWith(cleaned) && (bestKey == null || k.length < bestKey.length)) {
                bestKey = k
                bestVal = v
            }
        }
        return bestVal
    }
    return null
}

private fun resolveRomanAlias(term: String): RomanAlias? {
    val norm = PUNCT_TO_SPACE.replace(term.lowercase(), " ").replace(SPACES_REGEX, " ").trim()
    if (norm.isEmpty()) return null
    ROMANIZED_ALIASES[norm]?.let { return it }
    COLOMBO_ZONE_REGEX.matchEntire(norm)?.let { m ->
        return ROMANIZED_ALIASES["colombo ${m.groupValues[1]}"]
    }
    return null
}

private fun boundedDamerauLevenshtein(a: String, b: String, maxDist: Int): Int {
    if (a == b) return 0
    val la = a.length
    val lb = b.length
    if (abs(la - lb) > maxDist) return maxDist + 1
    if (la == 0) return if (lb <= maxDist) lb else maxDist + 1
    if (lb == 0) return if (la <= maxDist) la else maxDist + 1

    var prev2 = IntArray(lb + 1)
    var prev1 = IntArray(lb + 1) { it }
    var curr = IntArray(lb + 1)

    for (i in 1..la) {
        curr[0] = i
        var rowMin = i
        val chA = a[i - 1]
        val prevChA = if (i > 1) a[i - 2] else '\u0000'
        for (j in 1..lb) {
            val chB = b[j - 1]
            val cost = if (chA == chB) 0 else 1
            var v = prev1[j] + 1
            val ins = curr[j - 1] + 1
            if (ins < v) v = ins
            val sub = prev1[j - 1] + cost
            if (sub < v) v = sub
            if (i > 1 && j > 1 && chA == b[j - 2] && prevChA == chB) {
                val trans = prev2[j - 2] + 1
                if (trans < v) v = trans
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

private fun bestPrefixEditDistance(query: String, target: String, maxDist: Int): Int {
    val qLen = query.length
    val tLen = target.length
    if (tLen == 0) return maxDist + 1
    var best = maxDist + 1
    if (qLen <= tLen) {
        val dSame = boundedDamerauLevenshtein(query, target.substring(0, qLen), maxDist)
        if (dSame < best) best = dSame
        if (best <= 1) return best
    }
    val minSlice = maxOf(1, qLen - maxDist)
    val maxSlice = min(tLen, qLen + maxDist)
    for (len in minSlice..maxSlice) {
        if (len == qLen) continue
        val d = boundedDamerauLevenshtein(query, target.substring(0, len), min(maxDist, best - 1))
        if (d < best) best = d
        if (best == 0) return 0
    }
    return best
}

private class IndexedOffice(
    val record: PostOfficeRecord,
    val nameL: String,
    val nameCompact: String,
    val phoneticStrict: String,
    val phoneticLoose: String,
    val tokens: List<String>,
    val tokensStrict: List<String>,
    val tokensLoose: List<String>,
    val parenStrict: List<String>,
    val parenLoose: List<String>,
    val codeL: String,
    val codeStripped: String,
    val shortL: String,
    val divL: String,
    val divCompact: String,
    val divStrict: String,
    val divLoose: String,
    val rmscL: String,
    val typeL: String,
    val firstCharUpper: Char,
    val isDeliveryYes: Boolean,
    val isDeliveryNo: Boolean,
    val is24HourEffective: Boolean,
    val officePriority: Int,
)

private data class PreparedQuery(
    val qLower: String,
    val qCompact: String,
    val qStrict: String,
    val qLoose: String,
    val qTokens: List<String>,
    val qTokensStrict: List<String>,
    val qTokensLoose: List<String>,
    val isNumeric: Boolean,
    val paddedDigits: String?,
    val strippedDigits: String?,
    val hasIndicAlias: Boolean,
    val aliasCompact: String,
    val aliasStrict: String,
    val aliasPostalCode: String,
)

private data class ScoredHit(
    val item: IndexedOffice,
    val score: Int,
    val matchKind: String, // "exact"|"code"|"alias"|"prefix"|"phonetic"|"contains"|"fuzzy"|"division"
    val isCorrection: Boolean,
)

class OfficeRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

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

    @Volatile
    private var cachedServices: List<String> = emptyList()

    private fun liveIndexFile(): File = File(context.filesDir, "offices_live_index_v5.json")

    @OptIn(ExperimentalSerializationApi::class)
    suspend fun loadOffices(): List<PostOfficeRecord> {
        cachedOffices?.let { return it }
        return withContext(Dispatchers.IO) {
            cachedOffices?.let { return@withContext it }
            val bundled = context.assets.open("offices.json").buffered(16 * 1024).use { stream ->
                json.decodeFromStream<List<PostOfficeRecord>>(stream)
            }
            val liveFile = liveIndexFile()
            val merged = if (liveFile.exists()) {
                runCatching {
                    decodeCompactIndex(liveFile.readText(), bundled)
                }.getOrNull()?.takeIf { it.isNotEmpty() } ?: bundled
            } else bundled
            rebuildIndex(merged)
            merged
        }
    }

    /**
     * Fetches live /api/offices/index (ETag-cached compact v5 tuple index) so Android automatically
     * reflects all 4,049+ live offices, fresh GPS pins, hours, and services without an APK rebuild.
     */
    suspend fun syncLiveIndex(baseUrl: String, prefs: AppPreferences): Int = withContext(Dispatchers.IO) {
        val current = loadOffices()
        runCatching {
            val url = "${baseUrl.trim().trimEnd('/')}/api/offices/index"
            val reqBuilder = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "LankaPostAndroid/3.0")
            val existingEtag = prefs.getOfficeIndexEtag()
            if (!existingEtag.isNullOrBlank() && liveIndexFile().exists()) {
                reqBuilder.header("If-None-Match", existingEtag)
            }
            httpClient.newCall(reqBuilder.build()).execute().use { res ->
                if (res.code == 304) return@runCatching current.size
                if (!res.isSuccessful) return@runCatching current.size
                val raw = res.body?.string() ?: return@runCatching current.size
                val decoded = decodeCompactIndex(raw, current)
                if (decoded.isEmpty()) return@runCatching current.size
                liveIndexFile().writeText(raw)
                prefs.setOfficeIndexSync(res.header("ETag"), decoded.size)
                rebuildIndex(decoded)
                decoded.size
            }
        }.getOrDefault(current.size)
    }

    private fun decodeCompactIndex(rawJson: String, fallbackList: List<PostOfficeRecord>): List<PostOfficeRecord> {
        val root = JSONObject(rawJson)
        val rows = root.optJSONArray("r") ?: return emptyList()
        if (rows.length() == 0) return emptyList()
        val divisions = jsonStringList(root.optJSONArray("d"))
        val types = jsonStringList(root.optJSONArray("t"))
        val servicesTbl = jsonStringList(root.optJSONArray("s"))
        val rmscTbl = jsonStringList(root.optJSONArray("m"))
        val hoursTbl = jsonStringList(root.optJSONArray("h"))
        val fallbackBySlug = fallbackList.associateBy { it.slug }

        val n = rows.length()
        val slugs = Array(n) { "" }
        val names = Array(n) { "" }
        val codes = Array(n) { "" }
        val shorts = Array(n) { "" }
        val dels = Array(n) { "" }
        val typStrs = Array(n) { "" }
        val ctrlIdx = IntArray(n) { -1 }

        for (i in 0 until n) {
            val row = rows.optJSONArray(i) ?: continue
            slugs[i] = row.optString(1)
            names[i] = row.optString(2)
            codes[i] = row.optString(3)
            val tIdx = row.optInt(5, -1)
            val flags = row.optInt(7, 0)
            val isSupra = (flags and (1 shl 3)) != 0
            typStrs[i] = when {
                tIdx in types.indices -> types[tIdx]
                isSupra -> "Supra Post Office"
                else -> "Post Office"
            }
            dels[i] = when {
                (flags and (1 shl 1)) != 0 -> "Delivery"
                (flags and (1 shl 2)) != 0 -> "Non-Delivery"
                else -> ""
            }
            shorts[i] = row.optString(9)
            ctrlIdx[i] = row.optInt(11, -1)
        }

        val childrenMap = HashMap<Int, MutableList<SubOfficeRecord>>()
        for (i in 0 until n) {
            val p = ctrlIdx[i]
            if (p in 0 until n) {
                childrenMap.getOrPut(p) { mutableListOf() }.add(
                    SubOfficeRecord(
                        slug = slugs[i],
                        name = names[i],
                        postalCode = codes[i],
                        shortCode = shorts[i],
                        delivery = dels[i],
                        type = typStrs[i],
                    )
                )
            }
        }

        val out = ArrayList<PostOfficeRecord>(n)
        for (i in 0 until n) {
            val row = rows.optJSONArray(i) ?: continue
            val slug = slugs[i]
            val fb = fallbackBySlug[slug]
            val dIdx = row.optInt(4, -1)
            val flags = row.optInt(7, 0)
            val is24h = (flags and 1) != 0
            val isSupra = (flags and (1 shl 3)) != 0
            val svcArr = row.optJSONArray(8)
            val svcs = buildList {
                if (svcArr != null) {
                    for (j in 0 until svcArr.length()) {
                        val si = svcArr.optInt(j, -1)
                        if (si in servicesTbl.indices) add(servicesTbl[si])
                    }
                }
            }
            val mIdx = row.optInt(10, -1)
            val hIdx = row.optInt(12, -1)
            val lat = if (!row.isNull(13)) row.optDouble(13).takeIf { !it.isNaN() } else fb?.latitude
            val lon = if (!row.isNull(14)) row.optDouble(14).takeIf { !it.isNaN() } else fb?.longitude
            val precCode = row.optInt(15, -1)
            val prec = when (precCode) {
                0 -> "EXACT_POI"
                1 -> "VILLAGE_CENTROID"
                2 -> "APPROX_CONTROLLING"
                else -> fb?.coordPrecision.orEmpty()
            }
            val p = ctrlIdx[i]
            out.add(
                PostOfficeRecord(
                    id = row.optString(0).ifBlank { fb?.id.orEmpty() },
                    slug = slug,
                    name = names[i],
                    postalCode = codes[i],
                    shortCode = shorts[i].ifBlank { fb?.shortCode.orEmpty() },
                    type = typStrs[i],
                    grade = if (isSupra) "Supra" else fb?.grade.orEmpty(),
                    division = if (dIdx in divisions.indices) divisions[dIdx] else fb?.division.orEmpty(),
                    dpmg = fb?.dpmg.orEmpty(),
                    rmsc = if (mIdx in rmscTbl.indices) rmscTbl[mIdx] else fb?.rmsc.orEmpty(),
                    delivery = dels[i].ifBlank { fb?.delivery.orEmpty() },
                    phone = row.optString(6).ifBlank { fb?.phone.orEmpty() },
                    fax = fb?.fax.orEmpty(),
                    operatingHours = if (hIdx in hoursTbl.indices) hoursTbl[hIdx] else fb?.operatingHours.orEmpty(),
                    is24Hour = is24h,
                    latitude = lat,
                    longitude = lon,
                    coordPrecision = prec,
                    services = svcs,
                    controllingSlug = if (p in 0 until n) slugs[p] else fb?.controllingSlug.orEmpty(),
                    controllingName = if (p in 0 until n) names[p] else fb?.controllingName.orEmpty(),
                    controllingCode = if (p in 0 until n) codes[p] else fb?.controllingCode.orEmpty(),
                    controllingShortCode = if (p in 0 until n) shorts[p] else fb?.controllingShortCode.orEmpty(),
                    controlledOffices = childrenMap[i]?.sortedBy { it.name } ?: fb?.controlledOffices.orEmpty(),
                )
            )
        }
        return out
    }

    private fun jsonStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { arr.optString(it) }
    }

    private fun rebuildIndex(list: List<PostOfficeRecord>) {
        val slugMap = HashMap<String, PostOfficeRecord>(list.size * 2)
        val divSet = HashSet<String>(64)
        val typeSet = HashSet<String>(16)
        val svcSet = HashSet<String>(16)
        val idx = ArrayList<IndexedOffice>(list.size)

        for (o in list) {
            slugMap[o.slug] = o
            val divTrim = o.division.trim()
            if (divTrim.isNotEmpty()) divSet.add(divTrim)
            val typeTrim = o.type.trim()
            if (typeTrim.isNotEmpty()) typeSet.add(typeTrim)
            if (o.grade.contains("supra", ignoreCase = true)) typeSet.add("Supra Post Office")
            o.services.forEach { if (it.isNotBlank()) svcSet.add(it.trim()) }

            val delL = o.delivery.trim().lowercase()
            val isDelYes = delL.startsWith("yes") || delL.startsWith("delivery")
            val isDelNo = delL.startsWith("no") || delL.startsWith("non")
            val firstCh = o.name.firstOrNull()?.uppercaseChar() ?: '\u0000'

            val nameTrim = o.name.trim()
            val nameL = nameTrim.lowercase()
            val tokens = extractTokens(nameTrim)
            val nameCompact = tokens.joinToString("")
            val phoneticStrict = toSriLankanPhonetic(nameCompact)
            val phoneticLoose = toSriLankanPhoneticLoose(phoneticStrict)
            val tokensStrict = tokens.map(::toSriLankanPhonetic).filter { it.isNotEmpty() }
            val tokensLoose = tokensStrict.map(::toSriLankanPhoneticLoose).filter { it.isNotEmpty() }
            val parens = PAREN_REGEX.findAll(nameTrim).map { it.groupValues[1].trim() }.filter { it.length >= 3 }.toList()
            val parenStrict = parens.map(::toSriLankanPhonetic).filter { it.isNotEmpty() }
            val parenLoose = parenStrict.map(::toSriLankanPhoneticLoose).filter { it.isNotEmpty() }

            val codeNorm = o.postalCode.trim().let { c ->
                if (DIGITS_1_TO_5.matches(c) && (c.toIntOrNull() ?: 0) > 0) c.padStart(5, '0') else c
            }
            val codeL = codeNorm.lowercase()
            val divL = divTrim.lowercase()
            val divCompact = divL.replace(NON_ALNUM_REGEX, "")
            val divStrict = toSriLankanPhonetic(divCompact)
            val divLoose = toSriLankanPhoneticLoose(divStrict)
            val typeL = typeTrim.lowercase()
            val isMain = typeL.isEmpty() || typeL == "post office" || typeL == "general post office" ||
                typeL == "supra post office" || o.grade.contains("supra", ignoreCase = true)
            val has5Digit = codeNorm.length == 5 && DIGITS_ONLY.matches(codeNorm)
            val hasQual = SUB_QUALIFIER_REGEX.containsMatchIn(nameTrim)
            val priority = when {
                isMain && has5Digit && !hasQual -> 0
                isMain && has5Digit -> 1
                has5Digit && typeL != "agency post office" -> 2
                else -> 3
            }

            idx.add(
                IndexedOffice(
                    record = o,
                    nameL = nameL,
                    nameCompact = nameCompact,
                    phoneticStrict = phoneticStrict,
                    phoneticLoose = phoneticLoose,
                    tokens = tokens,
                    tokensStrict = tokensStrict,
                    tokensLoose = tokensLoose,
                    parenStrict = parenStrict,
                    parenLoose = parenLoose,
                    codeL = codeL,
                    codeStripped = codeL.trimStart('0'),
                    shortL = o.shortCode.trim().lowercase(),
                    divL = divL,
                    divCompact = divCompact,
                    divStrict = divStrict,
                    divLoose = divLoose,
                    rmscL = o.rmsc.lowercase(),
                    typeL = typeL,
                    firstCharUpper = firstCh,
                    isDeliveryYes = isDelYes,
                    isDeliveryNo = isDelNo,
                    is24HourEffective = o.is24Hour || o.operatingHours.contains("24 hour", ignoreCase = true),
                    officePriority = priority,
                ),
            )
        }

        bySlug = slugMap
        cachedDivisions = divSet.sorted()
        cachedTypes = typeSet.sorted()
        cachedServices = svcSet.sorted()
        searchIndex = idx
        cachedOffices = list
    }

    fun getCachedOfficesSync(): List<PostOfficeRecord> = cachedOffices ?: emptyList()
    fun getBySlug(slug: String): PostOfficeRecord? = bySlug[slug]
    fun getDivisions(): List<String> = cachedDivisions
    fun getTypes(): List<String> = cachedTypes
    fun getServices(): List<String> = cachedServices

    /** Smart office-name hint resolver for Tracking cards (strips PO/(CO)/country suffixes, resolves IPS 5-digit codes & aliases). */
    fun findByNameHint(hint: String): PostOfficeRecord? {
        val raw = hint.trim()
        if (raw.length < 3) return null
        val beforeDot = raw.substringBefore("·").trim()
        val ipsDigits = Regex("""^[A-Z]{2,4}(\d{5})$""").find(beforeDot.uppercase())?.groupValues?.get(1)
        if (ipsDigits != null) {
            searchWithSuggestions(query = ipsDigits, mode = "name", limit = 1).offices.firstOrNull()?.let { return it }
        }
        val cleaned = beforeDot
            .replace(Regex("""^(?:PO|SPO|C\.?O\.?)\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\((?:CO|PO|SPO|SO|DO)\)\s*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+Post\s+Office$""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (cleaned.length < 3) return null
        return searchWithSuggestions(query = cleaned, mode = "name", limit = 1).offices.firstOrNull()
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
        val res = searchWithSuggestions(
            query = query,
            mode = mode,
            letter = letter,
            division = division,
            officeType = officeType,
            deliveryFilter = deliveryFilter,
            only24Hour = only24Hour,
            limit = limit,
        )
        res.offices to res.total
    }

    suspend fun searchWithSuggestionsAsync(
        query: String = "",
        mode: String = "name",
        letter: String? = null,
        division: String? = null,
        officeType: String? = null,
        deliveryFilter: String? = null,
        only24Hour: Boolean = false,
        serviceTag: String? = null,
        limit: Int = 80,
    ): OfficeSearchResult = withContext(Dispatchers.Default) {
        searchWithSuggestions(
            query = query,
            mode = mode,
            letter = letter,
            division = division,
            officeType = officeType,
            deliveryFilter = deliveryFilter,
            only24Hour = only24Hour,
            serviceTag = serviceTag,
            limit = limit,
        )
    }

    fun search(
        query: String = "",
        mode: String = "name",
        letter: String? = null,
        division: String? = null,
        officeType: String? = null,
        deliveryFilter: String? = null,
        only24Hour: Boolean = false,
        limit: Int = 80,
    ): Pair<List<PostOfficeRecord>, Int> {
        val res = searchWithSuggestions(
            query = query,
            mode = mode,
            letter = letter,
            division = division,
            officeType = officeType,
            deliveryFilter = deliveryFilter,
            only24Hour = only24Hour,
            limit = limit,
        )
        return res.offices to res.total
    }

    private fun prepareQuery(rawQuery: String): PreparedQuery {
        val trimmed = rawQuery.trim()
        val indicTarget = if (trimmed.isNotEmpty() && HAS_INDIC_REGEX.containsMatchIn(trimmed)) {
            resolveIndicAlias(trimmed)
        } else null
        val effective = indicTarget ?: trimmed
        val cleaned = cleanSearchTerm(effective)
        val roman = resolveRomanAlias(effective) ?: resolveRomanAlias(cleaned)
        val qLower = cleaned.lowercase()
        val qTokens = extractTokens(cleaned)
        val qCompact = qTokens.joinToString("")
        val qStrict = toSriLankanPhonetic(qCompact)
        val qLoose = toSriLankanPhoneticLoose(qStrict)
        val qTokensStrict = qTokens.map(::toSriLankanPhonetic).filter { it.isNotEmpty() }
        val qTokensLoose = qTokensStrict.map(::toSriLankanPhoneticLoose).filter { it.isNotEmpty() }
        val isNumeric = qLower.isNotEmpty() && DIGITS_ONLY.matches(qLower)
        val padded = if (isNumeric && qLower.length <= 5) qLower.padStart(5, '0') else null
        val stripped = if (isNumeric) qLower.trimStart('0').ifEmpty { qLower } else null

        val aliasCompact = roman?.target?.let { extractTokens(it).joinToString("") } ?: ""
        val aliasStrict = if (aliasCompact.isNotEmpty()) toSriLankanPhonetic(aliasCompact) else ""
        val aliasPostal = roman?.postalCode ?: ""

        return PreparedQuery(
            qLower = qLower,
            qCompact = qCompact,
            qStrict = qStrict,
            qLoose = qLoose,
            qTokens = qTokens,
            qTokensStrict = qTokensStrict,
            qTokensLoose = qTokensLoose,
            isNumeric = isNumeric,
            paddedDigits = padded,
            strippedDigits = stripped,
            hasIndicAlias = indicTarget != null,
            aliasCompact = aliasCompact,
            aliasStrict = aliasStrict,
            aliasPostalCode = aliasPostal,
        )
    }

    private fun scoreItem(item: IndexedOffice, pq: PreparedQuery, mode: String): ScoredHit? {
        val qLower = pq.qLower
        val qCompact = pq.qCompact
        val qStrict = pq.qStrict
        val qLoose = pq.qLoose

        if (mode == "division") {
            if (item.divL.isEmpty()) return null
            return when {
                item.divL == qLower || (qCompact.isNotEmpty() && item.divCompact == qCompact) ->
                    ScoredHit(item, 1000, "exact", false)
                qStrict.length >= 3 && item.divStrict == qStrict ->
                    ScoredHit(item, 900, "phonetic", item.divL != qLower)
                item.divL.startsWith(qLower) || (qCompact.length >= 2 && item.divCompact.startsWith(qCompact)) ->
                    ScoredHit(item, 800, "prefix", false)
                qStrict.length >= 3 && item.divStrict.startsWith(qStrict) ->
                    ScoredHit(item, 720, "phonetic", true)
                item.divL.contains(qLower) || (qCompact.length >= 3 && item.divCompact.contains(qCompact)) ->
                    ScoredHit(item, 600, "contains", false)
                qLoose.length >= 4 && (item.divLoose == qLoose || item.divLoose.startsWith(qLoose)) ->
                    ScoredHit(item, 560, "phonetic", true)
                item.rmscL.contains(qLower) ->
                    ScoredHit(item, 420, "contains", false)
                !pq.isNumeric && qStrict.length >= 4 -> {
                    val maxD = if (qStrict.length >= 7) 2 else 1
                    val d = bestPrefixEditDistance(qStrict, item.divStrict, maxD)
                    if (d <= maxD) ScoredHit(item, 480 - d * 50, "fuzzy", true) else null
                }
                else -> null
            }
        }

        // 1. Postal code & Short code exact
        val codeExact = item.codeL.isNotEmpty() && (
            item.codeL == qLower ||
                (pq.paddedDigits != null && item.codeL == pq.paddedDigits) ||
                (pq.strippedDigits != null && item.codeStripped.isNotEmpty() && item.codeStripped == pq.strippedDigits)
            )
        if (codeExact || (item.shortL.isNotEmpty() && item.shortL == qLower)) {
            return ScoredHit(item, 1000, "code", false)
        }

        // 2. Literal exact name / compact name
        if (item.nameL == qLower || (qCompact.length >= 2 && item.nameCompact == qCompact)) {
            return ScoredHit(item, 1000, if (pq.hasIndicAlias) "alias" else "exact", false)
        }

        // 3. Romanized / Colloquial / Colombo 01–15 alias
        if (pq.aliasCompact.isNotEmpty() || pq.aliasPostalCode.isNotEmpty()) {
            val codeHit = pq.aliasPostalCode.isNotEmpty() && item.codeL == pq.aliasPostalCode
            val nameHit = pq.aliasCompact.isNotEmpty() && (
                item.nameCompact == pq.aliasCompact ||
                    (pq.aliasStrict.isNotEmpty() && item.phoneticStrict == pq.aliasStrict)
                )
            if (codeHit && nameHit) return ScoredHit(item, 960, "alias", true)
            if (nameHit) return ScoredHit(item, 940, "alias", true)
            if (codeHit) return ScoredHit(item, 920, "alias", true)
            if (pq.aliasCompact.length >= 3 && (
                    item.nameCompact.startsWith(pq.aliasCompact) ||
                        (pq.aliasStrict.length >= 3 && item.phoneticStrict.startsWith(pq.aliasStrict))
                    )
            ) {
                return ScoredHit(item, 820, "alias", true)
            }
        }

        // 4. Exact Strict Sri Lankan Phonetic match ("velamboda" -> "Welamboda", "kaluthara" -> "Kalutara")
        if (!pq.isNumeric && qStrict.length >= 3) {
            if (item.phoneticStrict == qStrict || qStrict in item.parenStrict) {
                return ScoredHit(item, 880, "phonetic", true)
            }
        }

        // 5. Exact Loose Sri Lankan Phonetic match ("dehiwela" -> "Dehiwala", "kegala" -> "Kegalle")
        if (!pq.isNumeric && qLoose.length >= 4) {
            if (item.phoneticLoose == qLoose || qLoose in item.parenLoose) {
                return ScoredHit(item, 830, "phonetic", true)
            }
        }

        // 6. Literal Prefix / Postcode Prefix / Short Code Prefix / Exact Token
        val codePrefix = item.codeL.isNotEmpty() && (
            item.codeL.startsWith(qLower) ||
                (pq.paddedDigits != null && item.codeL.startsWith(pq.paddedDigits)) ||
                (pq.strippedDigits != null && item.codeStripped.startsWith(pq.strippedDigits))
            )
        val shortPrefix = item.shortL.isNotEmpty() && qLower.length >= 2 && item.shortL.startsWith(qLower)
        if (item.nameL.startsWith(qLower) || (qCompact.length >= 2 && item.nameCompact.startsWith(qCompact)) || codePrefix || shortPrefix) {
            return ScoredHit(item, 770, if (codePrefix || shortPrefix) "code" else "prefix", false)
        }
        if (!pq.isNumeric && qCompact.length >= 3 && qCompact in item.tokens) {
            return ScoredHit(item, 755, "prefix", false)
        }

        // 7. Strict Phonetic Prefix & Token ("velam" -> "Welamboda", "velisara" -> "Mahabage-Welisara")
        if (!pq.isNumeric && qStrict.length >= 3) {
            if (item.phoneticStrict.startsWith(qStrict)) return ScoredHit(item, 720, "phonetic", true)
            if (qStrict in item.tokensStrict) return ScoredHit(item, 710, "phonetic", true)
            if (qStrict.length >= 4 && item.tokensStrict.any { it.startsWith(qStrict) }) {
                return ScoredHit(item, 690, "phonetic", true)
            }
        }

        // 8. Multi-token match ("kandy south", "kottawa galle", "nuvara eliya")
        if (pq.qTokens.size >= 2) {
            var allMatched = true
            var nameHits = 0
            var usedPhonetic = false
            for (i in pq.qTokens.indices) {
                val qt = pq.qTokens[i]
                val qts = pq.qTokensStrict.getOrElse(i) { qt }
                val qtl = pq.qTokensLoose.getOrElse(i) { qts }
                when {
                    item.tokens.any { it == qt || it.startsWith(qt) } -> nameHits++
                    qts.length >= 2 && item.tokensStrict.any { it == qts || it.startsWith(qts) } -> {
                        nameHits++; usedPhonetic = true
                    }
                    qtl.length >= 4 && item.tokensLoose.any { it == qtl || (qtl.length >= 5 && it.startsWith(qtl)) } -> {
                        nameHits++; usedPhonetic = true
                    }
                    item.divL.contains(qt) || (qts.length >= 3 && item.divStrict.contains(qts)) -> Unit
                    qts.length >= 4 -> {
                        val maxD = if (qts.length >= 7) 2 else 1
                        if (item.tokensStrict.any { abs(it.length - qts.length) <= maxD && boundedDamerauLevenshtein(qts, it, maxD) <= maxD }) {
                            nameHits++; usedPhonetic = true
                        } else {
                            allMatched = false; break
                        }
                    }
                    else -> {
                        allMatched = false; break
                    }
                }
            }
            if (allMatched && nameHits > 0) {
                val sc = if (nameHits == pq.qTokens.size) {
                    if (usedPhonetic) 700 else 760
                } else {
                    if (usedPhonetic) 660 else 730
                }
                return ScoredHit(item, sc, if (usedPhonetic) "phonetic" else "contains", usedPhonetic)
            }
        }

        // 9. Loose Phonetic Prefix ("wellaw" -> "Wallawatta", "malab" -> "Malambe")
        if (!pq.isNumeric && qLoose.length >= 4) {
            if (item.phoneticLoose.startsWith(qLoose)) return ScoredHit(item, 650, "phonetic", true)
            if (qLoose in item.tokensLoose) return ScoredHit(item, 640, "phonetic", true)
        }

        // 10. Literal substring / postcode contains
        val codeContains = item.codeL.isNotEmpty() && (
            item.codeL.contains(qLower) || (pq.paddedDigits != null && item.codeL.contains(pq.paddedDigits))
            )
        if (item.nameL.contains(qLower) || (qCompact.length >= 3 && item.nameCompact.contains(qCompact)) || codeContains) {
            return ScoredHit(item, 590, if (codeContains) "code" else "contains", false)
        }
        if (!pq.isNumeric && qStrict.length >= 5 && item.phoneticStrict.contains(qStrict)) {
            return ScoredHit(item, 560, "phonetic", true)
        }

        // 11. Damerau-Levenshtein Fuzzy Match (scored by edit distance & length proximity)
        if (!pq.isNumeric && qStrict.length >= 4 && qStrict.none { it.isDigit() }) {
            val maxDist = if (qStrict.length >= 7) 2 else 1
            var bestDist = maxDist + 1
            var bestLenDiff = 99
            var isWholeWord = false

            if (abs(item.phoneticStrict.length - qStrict.length) <= maxDist) {
                val d = boundedDamerauLevenshtein(qStrict, item.phoneticStrict, maxDist)
                if (d < bestDist) {
                    bestDist = d
                    bestLenDiff = abs(item.phoneticStrict.length - qStrict.length)
                    isWholeWord = true
                }
            }
            if (bestDist > 1 && qLoose.length >= 5 && abs(item.phoneticLoose.length - qLoose.length) <= maxDist) {
                val d = boundedDamerauLevenshtein(qLoose, item.phoneticLoose, maxDist)
                if (d < bestDist) {
                    bestDist = d
                    bestLenDiff = abs(item.phoneticLoose.length - qLoose.length) + 1
                    isWholeWord = true
                }
            }
            if (bestDist > 1) {
                for (tok in item.tokensStrict) {
                    if (tok.length < 4 || abs(tok.length - qStrict.length) > maxDist) continue
                    val d = boundedDamerauLevenshtein(qStrict, tok, min(maxDist, bestDist - 1))
                    if (d < bestDist) {
                        bestDist = d
                        bestLenDiff = abs(tok.length - qStrict.length)
                        isWholeWord = true
                    }
                }
            }
            if (bestDist > 1 && item.phoneticStrict.length > qStrict.length) {
                val q0 = qStrict[0]
                val q1 = qStrict[1]
                val t0 = item.phoneticStrict[0]
                val t1 = if (item.phoneticStrict.length > 1) item.phoneticStrict[1] else '\u0000'
                if (q0 == t0 || q0 == t1 || q1 == t0) {
                    val prefMax = if (qStrict.length >= 8) 2 else 1
                    val d = bestPrefixEditDistance(qStrict, item.phoneticStrict, min(prefMax, bestDist - 1))
                    if (d < bestDist) {
                        bestDist = d
                        bestLenDiff = min(12, abs(item.phoneticStrict.length - qStrict.length))
                        isWholeWord = false
                    }
                }
            }
            if (bestDist <= maxDist) {
                val base = if (isWholeWord) 545 else 510
                val sameStart = if (item.phoneticStrict.isNotEmpty() && item.phoneticStrict[0] == qStrict[0]) 18 else 0
                val finalScore = base - (bestDist - 1) * 95 - min(25, bestLenDiff * 3) + sameStart
                return ScoredHit(item, finalScore, "fuzzy", true)
            }
        }

        // 12. Division / RMSC fallback (always below name matches!)
        if (item.divL.isNotEmpty()) {
            if (item.divL == qLower || (qCompact.length >= 3 && item.divCompact == qCompact)) {
                return ScoredHit(item, 340, "division", false)
            }
            if (qStrict.length >= 4 && item.divStrict == qStrict) {
                return ScoredHit(item, 330, "division", false)
            }
            if (item.divL.contains(qLower) || (qCompact.length >= 3 && item.divCompact.contains(qCompact))) {
                return ScoredHit(item, 310, "division", false)
            }
        }
        if (mode == "all" && item.rmscL.contains(qLower)) {
            return ScoredHit(item, 280, "division", false)
        }
        return null
    }

    private fun buildSuggestions(pq: PreparedQuery, ranked: List<ScoredHit>): List<OfficeSuggestionHint> {
        if (ranked.isEmpty() || pq.isNumeric || pq.qCompact.length < 3 || pq.qLower.length < 3) {
            return emptyList()
        }
        val top = ranked.first()
        if (top.matchKind == "code") return emptyList()

        fun startsLiterally(it: IndexedOffice): Boolean =
            it.nameL.startsWith(pq.qLower) || (pq.qCompact.length >= 2 && it.nameCompact.startsWith(pq.qCompact))

        val out = ArrayList<OfficeSuggestionHint>(2)
        val seen = HashSet<String>().apply {
            add(pq.qLower)
            add(pq.qCompact)
        }

        fun tryAdd(it: IndexedOffice, kind: String) {
            if (it.nameL in seen || it.nameCompact in seen) return
            for (ex in out) {
                val exL = ex.term.lowercase()
                if (it.nameL.startsWith("$exL ") || it.nameL.startsWith("$exL-") ||
                    exL.startsWith("${it.nameL} ") || exL.startsWith("${it.nameL}-")
                ) {
                    return
                }
            }
            seen.add(it.nameL)
            seen.add(it.nameCompact)
            out.add(OfficeSuggestionHint(term = it.record.name, postalCode = it.record.postalCode, slug = it.record.slug, kind = kind))
        }

        if (top.isCorrection && !startsLiterally(top.item)) {
            val maxGap = if (top.score >= 880) 0 else 40
            for (r in ranked.take(6)) {
                if (r.score < 460 || top.score - r.score > maxGap) break
                if (!r.isCorrection || startsLiterally(r.item)) continue
                tryAdd(r.item, "did_you_mean")
                if (out.size >= 2) break
            }
            return out
        }

        val minTwin = if (top.score >= 900) 880 else 720
        for (i in 1 until min(6, ranked.size)) {
            val r = ranked[i]
            if (r.score < minTwin) break
            if (r.matchKind != "phonetic" || startsLiterally(r.item)) continue
            if (top.score < 900 && r.item.officePriority > 0) continue
            if (top.score >= 900 && r.item.record.name.length > top.item.record.name.length + 3) continue
            tryAdd(r.item, "also_matches")
            break
        }
        return out
    }

    fun searchWithSuggestions(
        query: String = "",
        mode: String = "name", // "name" | "division" | "all"
        letter: String? = null,
        division: String? = null,
        officeType: String? = null,
        deliveryFilter: String? = null, // "yes" | "no" | null
        only24Hour: Boolean = false,
        serviceTag: String? = null,
        limit: Int = 80,
    ): OfficeSearchResult {
        val idx = searchIndex
        if (idx.isEmpty()) return OfficeSearchResult(emptyList(), 0)

        val trimmedQ = query.trim()
        val letterChar = letter?.firstOrNull()?.uppercaseChar()
        val divFilterL = division?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val typeFilterL = officeType?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val serviceFilterL = serviceTag?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

        fun matchesFilters(item: IndexedOffice): Boolean {
            if (letterChar != null && item.firstCharUpper != letterChar) return false
            if (divFilterL != null && item.divL != divFilterL) return false
            if (typeFilterL != null) {
                if (typeFilterL == "supra post office") {
                    if (item.typeL != "supra post office" && !item.record.grade.contains("supra", ignoreCase = true)) return false
                } else if (item.typeL != typeFilterL) return false
            }
            if (only24Hour && !item.is24HourEffective) return false
            if (deliveryFilter == "yes" && !item.isDeliveryYes) return false
            if (deliveryFilter == "no" && !item.isDeliveryNo) return false
            if (serviceFilterL != null && item.record.services.none { it.equals(serviceFilterL, ignoreCase = true) }) return false
            return true
        }

        // Fast zero-sort path when query is empty
        if (trimmedQ.isEmpty()) {
            val result = ArrayList<PostOfficeRecord>(minOf(limit, 128))
            var total = 0
            for (item in idx) {
                if (!matchesFilters(item)) continue
                total++
                if (result.size < limit) result.add(item.record)
            }
            return OfficeSearchResult(result, total)
        }

        val pq = prepareQuery(trimmedQ)
        if (pq.qLower.isEmpty()) return OfficeSearchResult(emptyList(), 0)

        val scored = ArrayList<ScoredHit>(128)
        for (item in idx) {
            if (!matchesFilters(item)) continue
            val hit = scoreItem(item, pq, mode)
            if (hit != null) scored.add(hit)
        }

        scored.sortWith(
            compareByDescending<ScoredHit> { it.score }
                .thenBy { it.item.officePriority }
                .thenBy { it.item.record.name.length }
                .thenBy { it.item.record.name },
        )

        val suggestions = if (mode != "division") buildSuggestions(pq, scored) else emptyList()
        val total = scored.size
        val result = ArrayList<PostOfficeRecord>(minOf(limit, total))
        for (i in 0 until minOf(limit, total)) {
            result.add(scored[i].item.record)
        }
        val topScore = scored.firstOrNull()?.score ?: 0
        return OfficeSearchResult(result, total, suggestions, topScore = topScore)
    }
}
