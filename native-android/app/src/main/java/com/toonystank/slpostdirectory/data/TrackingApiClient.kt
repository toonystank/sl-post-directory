package com.toonystank.slpostdirectory.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AutoDetectSummary(
    val pill: String,
    val tone: String, // idle | cod | slp | intl | batch
    val hint: String,
)

data class CaptchaChallenge(
    val imageDataUri: String,
    val token: String,
)

data class CodLookupItem(
    val barcode: String,
    val classification: String,
    val found: Boolean,
    val eligibleForSlp: Boolean,
    val result: UnifiedTrackingResult? = null,
)

data class CaptchaTrackOutcome(
    val status: String, // ok | invalid_captcha | not_found | error
    val result: UnifiedTrackingResult? = null,
    val nextCaptcha: CaptchaChallenge? = null,
    val message: String? = null,
)

object BarcodeClassifier {
    private val upuRegex = Regex("^[A-Z]{2}\\d{9}[A-Z]{2}$")
    private val validRegex = Regex("^(?=.*\\d{5,})[A-Z0-9]{8,20}$")
    private val outboundUpuRegex = Regex("^(?:E[A-Z]|L[A-Z]|CP|VV)$")

    fun parseBarcodes(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val cleaned = raw.trim().replace(Regex("^(track|tracking|parcel|status|barcode|check)\\s*[:#-]?\\s*", RegexOption.IGNORE_CASE), "")
        val seen = LinkedHashSet<String>()
        cleaned.split(Regex("[\\s,;|\\n\\r]+")).forEach { token ->
            val norm = token.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
            if (norm.length in 8..20 && validRegex.matches(norm)) {
                seen.add(norm)
                if (seen.size >= 20) return seen.toList()
            }
        }
        return seen.toList()
    }

    fun extractBarcodesFromOcrText(rawText: String): List<String> {
        val candidates = LinkedHashSet<String>()
        val upuMatches = Regex("""\b[A-Z]{2}\s*\d{3}\s*\d{3}\s*\d{3}\s*[A-Z]{2}\b""", RegexOption.IGNORE_CASE).findAll(rawText)
        for (m in upuMatches) {
            val clean = m.value.uppercase().replace(Regex("[^A-Z0-9]"), "")
            if (upuRegex.matches(clean)) candidates.add(clean)
        }
        if (candidates.isEmpty()) {
            val generic = Regex("""\b[A-Z]{2}\d{6,12}[A-Z]{0,2}\b""", RegexOption.IGNORE_CASE).findAll(rawText)
            for (m in generic) {
                val clean = m.value.uppercase().replace(Regex("[^A-Z0-9]"), "")
                if (validRegex.matches(clean)) candidates.add(clean)
            }
        }
        return candidates.toList()
    }

    fun classify(rawBarcode: String): String {
        val b = rawBarcode.trim().uppercase()
        if (b.startsWith("BD")) return "cod_only"
        if (upuRegex.matches(b) && (!b.endsWith("LK") || outboundUpuRegex.matches(b.take(2)))) {
            return "international"
        }
        if (b.startsWith("NA") || b.startsWith("BF")) return "slp_likely"
        return "cod_then_slp"
    }

    fun getLiveAutoDetect(barcodes: List<String>, rawInput: String): AutoDetectSummary {
        if (barcodes.isEmpty()) {
            return AutoDetectSummary(
                pill = "AUTO",
                tone = "idle",
                hint = if (rawInput.isNotBlank()) "Keep typing an 8–20 char barcode..." else "Auto-detects COD, SLP Courier & UPU Global barcodes",
            )
        }
        if (barcodes.size > 1) {
            return AutoDetectSummary("${barcodes.size} CODES", "batch", "Batch ready · auto-routing COD, SLP & UPU Global")
        }
        val code = barcodes.first()
        return when (classify(code)) {
            "cod_only" -> AutoDetectSummary("COD", "cod", "BD code → Instant COD lookup")
            "international" -> {
                val suffix = if (upuRegex.matches(code)) code.takeLast(2) else "INTL"
                AutoDetectSummary("UPU $suffix", "intl", "International UPU code → Built-in Global Track & Trace")
            }
            else -> AutoDetectSummary("COD→SLP", "slp", "${code.take(2)} detected → Checks COD first, then SLP Courier")
        }
    }
}

class TrackingApiClient(private val getBaseUrl: () -> String) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun baseUrl(): String = getBaseUrl().trim().trimEnd('/')

    suspend fun fetchExchangeRate(): Double? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/api/exchange-rate")
                .header("User-Agent", "LankaPostAndroid/2.0")
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching null
                val body = res.body?.string() ?: return@runCatching null
                val obj = json.parseToJsonElement(body).jsonObject
                obj["rate"]?.jsonPrimitive?.doubleOrNull
            }
        }.getOrNull()
    }

    suspend fun fetchHealth(): UpstreamHealthStatus? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}/api/track/health")
                .header("User-Agent", "LankaPostAndroid/2.0")
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching null
                val body = res.body?.string() ?: return@runCatching null
                val root = json.parseToJsonElement(body).jsonObject
                val cod = root["cod"]?.jsonObject
                val slp = root["slp"]?.jsonObject
                val upu = root["upu"]?.jsonObject
                UpstreamHealthStatus(
                    codOk = cod?.get("ok")?.jsonPrimitive?.booleanOrNull ?: true,
                    codSlow = cod?.get("slow")?.jsonPrimitive?.booleanOrNull ?: false,
                    slpOk = slp?.get("ok")?.jsonPrimitive?.booleanOrNull ?: true,
                    slpSlow = slp?.get("slow")?.jsonPrimitive?.booleanOrNull ?: false,
                    upuOk = upu?.get("ok")?.jsonPrimitive?.booleanOrNull ?: true,
                    upuSlow = upu?.get("slow")?.jsonPrimitive?.booleanOrNull ?: false,
                )
            }
        }.getOrNull()
    }

    suspend fun testConnection(urlOverride: String? = null): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val target = (urlOverride ?: baseUrl()).trim().trimEnd('/')
            val req = Request.Builder()
                .url("$target/api/exchange-rate")
                .header("User-Agent", "LankaPostAndroid/2.0")
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) "Connected (HTTP ${res.code})" else error("HTTP ${res.code}")
            }
        }
    }

    suspend fun trackCodBatch(barcodes: List<String>): Result<List<CodLookupItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("barcodes", JSONArray(barcodes)).toString()
            val req = Request.Builder()
                .url("${baseUrl()}/api/track/cod")
                .header("User-Agent", "LankaPostAndroid/2.0")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string() ?: error("Empty response")
                val root = json.parseToJsonElement(body).jsonObject
                val ok = root["success"]?.jsonPrimitive?.booleanOrNull == true
                if (!ok) {
                    error(root["error"]?.jsonPrimitive?.contentOrNull ?: "COD tracking failed (HTTP ${res.code})")
                }
                val itemsArr = root["items"]?.jsonArray ?: JsonArray(emptyList())
                itemsArr.map { elem ->
                    val o = elem.jsonObject
                    val resObj = o["result"] as? JsonObject
                    CodLookupItem(
                        barcode = o["barcode"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        classification = o["classification"]?.jsonPrimitive?.contentOrNull ?: "cod_then_slp",
                        found = o["found"]?.jsonPrimitive?.booleanOrNull == true,
                        eligibleForSlp = o["eligibleForSlp"]?.jsonPrimitive?.booleanOrNull == true,
                        result = resObj?.let { parseUnifiedResult(it) },
                    )
                }
            }
        }
    }

    suspend fun fetchCaptcha(service: String): Result<CaptchaChallenge> = withContext(Dispatchers.IO) {
        runCatching {
            val path = if (service == "upu") "/api/track/upu/captcha" else "/api/track/slp/captcha"
            val req = Request.Builder()
                .url("${baseUrl()}$path")
                .header("User-Agent", "LankaPostAndroid/2.0")
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string() ?: error("Empty CAPTCHA response")
                val root = json.parseToJsonElement(body).jsonObject
                val ok = root["success"]?.jsonPrimitive?.booleanOrNull == true
                val image = root["image"]?.jsonPrimitive?.contentOrNull
                val token = root["token"]?.jsonPrimitive?.contentOrNull
                if (!ok || image.isNullOrBlank() || token.isNullOrBlank()) {
                    error(root["error"]?.jsonPrimitive?.contentOrNull ?: "Unable to load security code")
                }
                CaptchaChallenge(image, token)
            }
        }
    }

    suspend fun submitCaptchaTrack(
        service: String, // "slp" | "upu"
        barcode: String,
        captcha: String,
        token: String,
    ): Result<CaptchaTrackOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val path = if (service == "upu") "/api/track/upu" else "/api/track/slp"
            val payload = JSONObject()
                .put("barcode", barcode)
                .put("captcha", captcha)
                .put("token", token)
                .toString()
            val req = Request.Builder()
                .url("${baseUrl()}$path")
                .header("User-Agent", "LankaPostAndroid/2.0")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string() ?: error("Empty tracking response")
                val root = json.parseToJsonElement(body).jsonObject
                val status = root["status"]?.jsonPrimitive?.contentOrNull ?: "error"
                val resultObj = root["result"] as? JsonObject
                val nextCapObj = root["nextCaptcha"] as? JsonObject
                val nextCaptcha = if (nextCapObj != null) {
                    val img = nextCapObj["image"]?.jsonPrimitive?.contentOrNull
                    val tok = nextCapObj["token"]?.jsonPrimitive?.contentOrNull
                    if (!img.isNullOrBlank() && !tok.isNullOrBlank()) CaptchaChallenge(img, tok) else null
                } else null
                CaptchaTrackOutcome(
                    status = status,
                    result = resultObj?.let { parseUnifiedResult(it) },
                    nextCaptcha = nextCaptcha,
                    message = root["error"]?.jsonPrimitive?.contentOrNull
                        ?: root["warningMessage"]?.jsonPrimitive?.contentOrNull,
                )
            }
        }
    }

    private fun parseUnifiedResult(obj: JsonObject): UnifiedTrackingResult {
        val svc = obj["service"]?.jsonPrimitive?.contentOrNull ?: "cod"
        val steps = (obj["steps"] as? JsonArray)?.map { s ->
            val so = s.jsonObject
            TrackingStep(
                label = so["label"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                detail = so["detail"]?.jsonPrimitive?.contentOrNull,
                state = so["state"]?.jsonPrimitive?.contentOrNull ?: "upcoming",
            )
        } ?: emptyList()

        val extras = (obj["extraFields"] as? JsonArray)?.map { f ->
            val fo = f.jsonObject
            TrackingExtraField(
                key = fo["key"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                label = fo["label"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                value = fo["value"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
        } ?: emptyList()

        val events = (obj["events"] as? JsonArray)?.map { e ->
            val eo = e.jsonObject
            TrackingEventItem(
                dateTime = eo["dateTime"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                title = eo["event"]?.jsonPrimitive?.contentOrNull
                    ?: eo["activity"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                location = listOfNotNull(
                    eo["location"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                    eo["country"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                remarks = eo["remarks"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
        } ?: emptyList()

        return UnifiedTrackingResult(
            service = svc,
            barcode = obj["barcode"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            statusLabel = obj["statusLabel"]?.jsonPrimitive?.contentOrNull ?: "Updated",
            statusCategory = obj["statusCategory"]?.jsonPrimitive?.contentOrNull ?: "in_transit",
            acceptingOffice = obj["acceptingOffice"]?.jsonPrimitive?.contentOrNull,
            dateAccepted = obj["dateAccepted"]?.jsonPrimitive?.contentOrNull,
            deliveryOffice = obj["deliveryOffice"]?.jsonPrimitive?.contentOrNull,
            receivedDate = obj["receivedDate"]?.jsonPrimitive?.contentOrNull,
            deliveredDate = obj["deliveredDate"]?.jsonPrimitive?.contentOrNull,
            settledOffice = obj["settledOffice"]?.jsonPrimitive?.contentOrNull,
            settledDate = obj["settledDate"]?.jsonPrimitive?.contentOrNull,
            originCountry = obj["originCountry"]?.jsonPrimitive?.contentOrNull,
            destinationCountry = obj["destinationCountry"]?.jsonPrimitive?.contentOrNull,
            mailClass = obj["mailClass"]?.jsonPrimitive?.contentOrNull,
            deliveryEstimate = obj["deliveryEstimate"]?.jsonPrimitive?.contentOrNull,
            extraFields = extras,
            events = events,
            steps = steps,
            checkedAt = obj["checkedAt"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
    }
}
